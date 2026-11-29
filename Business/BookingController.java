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

    public void saveAgentTemplate(String agent, String customer, int booking, String phone,
                                  boolean news) throws SQLException {
        // The SELECT rechecks the assignment and uses the booked itinerary from MySQL.
        int count = database.executeUpdate("""
                INSERT INTO customer_trip_template
                  (customer_account_id,origin,destination,leaves_at,lands_at,assigned_seat,phone,receives_news)
                SELECT b.customer_account_id,f.origin,f.destination,f.leaves_at,f.lands_at,b.assigned_seat,?,?
                FROM booking b JOIN flight f ON f.scheduled_flight_id=b.scheduled_flight_id
                JOIN agent_customer ac ON ac.customer_account_id=b.customer_account_id
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                WHERE a.login_name=? AND p.login_name=? AND b.reservation_id=? AND b.cancelled_at IS NULL
                ON DUPLICATE KEY UPDATE origin=VALUES(origin),destination=VALUES(destination),
                  leaves_at=VALUES(leaves_at),lands_at=VALUES(lands_at),assigned_seat=VALUES(assigned_seat),
                  phone=VALUES(phone),receives_news=VALUES(receives_news)
                """, phone, news, agent, customer, booking);
        if (count == 0 && getAgentTrips(agent, customer).stream().noneMatch(t -> t.getId() == booking && t.getCancelledAt() == null))
            throw new SQLException("Booking unavailable.");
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

    public int bookForCustomer(String agent, String customer, Flight flight, int seat) throws SQLException {
        String sql = """
                INSERT INTO booking(customer_account_id,scheduled_flight_id,assigned_seat,booked_fare,created_by)
                SELECT p.account_id,f.scheduled_flight_id,?,f.fare,a.account_id FROM agent_customer ac
                JOIN person a ON a.account_id=ac.agent_account_id JOIN person p ON p.account_id=ac.customer_account_id
                JOIN flight f ON f.scheduled_flight_id=?
                WHERE a.login_name=? AND p.login_name=? AND a.account_status='ACTIVE' AND p.account_status='ACTIVE'
                  AND f.scheduled=TRUE AND f.leaves_at>UTC_TIMESTAMP() AND ? BETWEEN 1 AND f.seat_capacity
                  AND f.fare=?
                """;
        try {
            return database.insertAndGetId(sql, seat, flight.getFlightId(), agent, customer, seat, flight.getFare());
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) {
                throw new SQLException("That seat was just taken. Select another seat.", e);
            }
            throw e;
        }
    }
}



