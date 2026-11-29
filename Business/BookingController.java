package Business;

import Data.DatabaseConnection;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BookingController {
    public List<Booking> getCustomerBookings(String username) throws SQLException {
        String sql = """
                SELECT b.reservation_id, f.flight_designator, f.origin, f.destination,
                       f.leaves_at, b.assigned_seat, b.booked_fare, b.cancelled_at
                FROM booking b
                JOIN person p ON p.account_id = b.customer_account_id
                JOIN flight f ON f.scheduled_flight_id = b.scheduled_flight_id
                WHERE p.login_name = ?
                ORDER BY f.leaves_at DESC, b.reservation_id DESC
                """;
        DatabaseConnection connection = DatabaseConnection.getInstance();
        return connection.executeQuery(sql, rows -> {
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
                        cancelledAt
                );

                bookings.add(booking);
            }
            return bookings;
        }, username);
    }
}