package Business;

import Data.DatabaseConnection;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BookingController {
    private final DatabaseConnection database = DatabaseConnection.getInstance();

    public List<Booking> getCustomerBookings(String username) throws SQLException {
        String sql = """
                SELECT b.reservation_id, f.flight_designator, f.origin, f.destination,
                       f.leaves_at, f.lands_at, b.assigned_seat, b.booked_fare, b.cancelled_at,
                       EXISTS (SELECT 1 FROM payment m WHERE m.paid_reservation=b.reservation_id) AS paid
                FROM booking b
                JOIN person p ON p.account_id = b.customer_account_id
                JOIN flight f ON f.scheduled_flight_id = b.scheduled_flight_id
                WHERE p.login_name = ?
                ORDER BY f.leaves_at DESC, b.reservation_id DESC
                """;
        return database.executeQuery(sql, BookingController::mapBookings, username);
    }

    private static List<Booking> mapBookings(java.sql.ResultSet rows) throws SQLException {
        List<Booking> bookings = new ArrayList<>();
        while (rows.next()) {
            Timestamp cancelledTimestamp = rows.getTimestamp("cancelled_at");
            LocalDateTime cancelledAt = cancelledTimestamp == null ? null : cancelledTimestamp.toLocalDateTime();

            Booking booking = new Booking(
                    rows.getInt("reservation_id"),
                    rows.getString("flight_designator"),
                    new Route(rows.getString("origin"), rows.getString("destination")),
                    rows.getTimestamp("leaves_at").toLocalDateTime(),
                    rows.getInt("assigned_seat"),
                    rows.getBigDecimal("booked_fare"),
                    cancelledAt, rows.getTimestamp("lands_at").toLocalDateTime(), rows.getBoolean("paid")
            );

            bookings.add(booking);
        }
        return bookings;
    }

    public List<Booking> getAgentTrips(String agent, String customer) throws SQLException {
        return database.executeQuery("""
                SELECT b.reservation_id, f.flight_designator, f.origin, f.destination,
                       f.leaves_at, f.lands_at, b.assigned_seat, b.booked_fare, b.cancelled_at,
                       EXISTS (SELECT 1 FROM payment m WHERE m.paid_reservation=b.reservation_id) AS paid
                FROM booking b JOIN flight f ON f.scheduled_flight_id=b.scheduled_flight_id
                JOIN agent_customer ac ON ac.customer_account_id=b.customer_account_id
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                WHERE a.login_name=? AND p.login_name=?
                ORDER BY f.leaves_at DESC, b.reservation_id DESC
                """, BookingController::mapBookings, agent, customer);
    }

    public java.util.List<Integer> getFreeSeats(int flight) throws SQLException {
        return database.executeQuery("""
                SELECT f.seat_capacity,b.occupied_seat FROM flight f LEFT JOIN booking b
                ON b.scheduled_flight_id=f.scheduled_flight_id AND b.occupied_seat IS NOT NULL
                WHERE f.scheduled_flight_id=? AND f.scheduled=TRUE AND f.leaves_at>UTC_TIMESTAMP()
                """, r -> {
            int capacity = 0;
            java.util.Set<Integer> taken = new java.util.HashSet<>();
            while (r.next()) { capacity = r.getInt(1); taken.add(r.getInt(2)); }
            java.util.List<Integer> free = new java.util.ArrayList<>();
            for (int seat=1; seat<=capacity; seat++) if (!taken.contains(seat)) free.add(seat);
            return free;
        }, flight);
    }

    private static final String ACCESS = """
            owner.role_name = 'CUSTOMER' AND owner.account_status = 'ACTIVE'
            AND actor.account_status = 'ACTIVE'
            AND (actor.account_id = owner.account_id OR (
                actor.role_name = 'AGENT' AND EXISTS (
                    SELECT 1 FROM agent_customer ac WHERE ac.agent_account_id = actor.account_id
                        AND ac.customer_account_id = owner.account_id)))
            """;

    public int bookForCustomer(String actor, String customer, Flight flight, int seat) throws SQLException {
        String sql = """
                INSERT INTO booking(customer_account_id, scheduled_flight_id, assigned_seat, booked_fare, created_by)
                SELECT owner.account_id, f.scheduled_flight_id, ?, f.fare, actor.account_id
                FROM customer c JOIN person owner ON owner.account_id = c.customer_account_id
                JOIN person actor ON actor.login_name = ?
                JOIN flight f ON f.scheduled_flight_id = ?
                WHERE owner.login_name = ? AND f.scheduled = TRUE AND f.leaves_at > UTC_TIMESTAMP()
                  AND ? BETWEEN 1 AND f.seat_capacity AND f.fare = ? AND
                """ + ACCESS;
        try {
            return database.inTransaction(session ->
                    session.insert(sql, seat, actor, flight.getFlightId(), customer, seat, flight.getFare()));
        } catch (SQLException failure) {
            throw seatError(failure);
        }
    }

    public boolean cancelBooking(String actor, String customer, int reservationId) throws SQLException {
        return database.inTransaction(session -> {
            lockActiveBooking(session, actor, customer, reservationId);
            boolean wasPaid = hasApprovedPayment(session, reservationId);
            session.update("UPDATE booking SET cancelled_at = UTC_TIMESTAMP() WHERE reservation_id = ?", reservationId);
            return wasPaid;
        });
    }

    public java.math.BigDecimal modifyBooking(String actor, String customer, int reservationId, Flight flight, int seat)
            throws SQLException {
        try {
            return database.inTransaction(session -> {
                lockActiveBooking(session, actor, customer, reservationId);
                boolean wasPaid = hasApprovedPayment(session, reservationId);
                java.math.BigDecimal fare = session.query("""
                        SELECT target.fare
                        FROM booking b
                        JOIN flight original ON original.scheduled_flight_id = b.scheduled_flight_id
                        JOIN flight target ON target.scheduled_flight_id = ?
                            AND target.flight_designator = original.flight_designator
                            AND target.origin = original.origin AND target.destination = original.destination
                        WHERE b.reservation_id = ? AND target.scheduled = TRUE
                          AND target.leaves_at = ? AND target.leaves_at > UTC_TIMESTAMP()
                          AND ? BETWEEN 1 AND target.seat_capacity
                        FOR UPDATE
                        """, rows -> rows.next() ? rows.getBigDecimal(1) : null,
                        flight.getFlightId(), reservationId, flight.getDepartureTime(), seat);
                if (fare == null) {
                    throw new SQLException("The same flight or requested seat is unavailable.");
                }
                if (!wasPaid && fare.compareTo(flight.getFare()) != 0) {
                    throw new SQLException("The fare changed. Search again to review it.");
                }
                if (wasPaid) {
                    session.update("""
                            UPDATE booking SET scheduled_flight_id = ?, assigned_seat = ?
                            WHERE reservation_id = ?
                            """, flight.getFlightId(), seat, reservationId);
                } else {
                    session.update("""
                            UPDATE booking SET booked_fare = IF(scheduled_flight_id = ?, booked_fare, ?),
                                offer_code = IF(scheduled_flight_id = ?, offer_code, NULL),
                                scheduled_flight_id = ?, assigned_seat = ? WHERE reservation_id = ?
                            """, flight.getFlightId(), fare, flight.getFlightId(), flight.getFlightId(), seat, reservationId);
                }
                return session.query("SELECT booked_fare FROM booking WHERE reservation_id = ?", rows -> {
                    rows.next();
                    return rows.getBigDecimal(1);
                }, reservationId);
            });
        } catch (SQLException failure) {
            throw seatError(failure);
        }
    }

    static java.math.BigDecimal lockUnpaidBooking(DatabaseConnection.Session session, String actor,
                                                  String customer, int reservationId) throws SQLException {
        var fare = lockActiveBooking(session, actor, customer, reservationId);
        if (hasApprovedPayment(session, reservationId)) {
            throw new SQLException("This reservation is already paid.");
        }
        return fare;
    }

    private static java.math.BigDecimal lockActiveBooking(DatabaseConnection.Session session, String actor,
                                                          String customer, int reservationId) throws SQLException {
        java.math.BigDecimal fare = session.query("""
                SELECT b.booked_fare FROM booking b JOIN person owner ON owner.account_id = b.customer_account_id
                JOIN person actor ON actor.login_name = ?
                WHERE owner.login_name = ? AND b.reservation_id = ? AND b.cancelled_at IS NULL AND
                """ + ACCESS + " FOR UPDATE",
                rows -> rows.next() ? rows.getBigDecimal(1) : null, actor, customer, reservationId);
        if (fare == null) {
            throw new SQLException("This reservation is unavailable.");
        }
        return fare;
    }

    private static boolean hasApprovedPayment(DatabaseConnection.Session session, int reservationId)
            throws SQLException {
        return session.query("SELECT 1 FROM payment WHERE paid_reservation = ?",
                rows -> rows.next(), reservationId);
    }

    private SQLException seatError(SQLException failure) {
        if (failure.getErrorCode() == 1062) {
            return new SQLException("That seat was just taken. Select another seat.", failure);
        }
        return failure;
    }
}



