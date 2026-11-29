package Business;

import Data.DatabaseConnection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.function.Consumer;

public class PaymentController {
    // The existing Swing form submits on the same event thread that opens checkout.
    private static final ThreadLocal<Checkout> activeCheckout = new ThreadLocal<>();

    public record Attempt(int id, boolean approved) {}

    public static final class Checkout implements AutoCloseable {
        private final String actor;
        private final String customer;
        private final Booking booking;
        private final PaymentStrategy strategy;
        private boolean approved;
        private Consumer<Attempt> attemptListener = attempt -> {};

        public void onAttempt(Consumer<Attempt> listener) {
            attemptListener = listener;
        }

        private Checkout(String actor, String customer, Booking booking, PaymentStrategy strategy) {
            this.actor = actor;
            this.customer = customer;
            this.booking = booking;
            this.strategy = strategy;
        }

        public boolean isApproved() {
            return approved;
        }

        @Override
        public void close() {
            if (activeCheckout.get() == this) {
                activeCheckout.remove();
            }
        }
    }

    public static Checkout beginCheckout(String actor, String customer, Booking booking, PaymentStrategy strategy) {
        if (activeCheckout.get() != null) {
            throw new IllegalStateException("Close the current payment window first.");
        }
        Checkout checkout = new Checkout(actor, customer, booking, strategy);
        activeCheckout.set(checkout);
        return checkout;
    }

    public static int savePayment(Payment payment) throws SQLException {
        Checkout checkout = activeCheckout.get();
        DatabaseConnection database = DatabaseConnection.getInstance();
        if (checkout == null) {
            // Preserve the standalone form's simulation.
            return database.inTransaction(session -> session.insert("""
                    INSERT INTO payment (reservation_id, outcome, amount, tried_at) VALUES (?, ?, ?, ?)
                    """, payment.getReservationID(), payment.getStatus(), payment.getAmount(), payment.getPaymentDate()));
        }

        if (payment.getReservationID() != checkout.booking.getId() || !Double.isFinite(payment.getAmount())
                || BigDecimal.valueOf(payment.getAmount()).compareTo(checkout.booking.getBookedFare()) != 0) {
            throw new SQLException("Use the reservation number and total from the review screen.");
        }

        boolean approved = checkout.strategy.approve(payment);
        int attemptId = database.inTransaction(session -> {
            BigDecimal fare = BookingController.lockUnpaidBooking(session, checkout.actor,
                    checkout.customer, checkout.booking.getId());
            if (fare.compareTo(checkout.booking.getBookedFare()) != 0) {
                throw new SQLException("The fare changed. Reopen the booking to review the new total.");
            }
            boolean itineraryMatches = session.query("""
                    SELECT 1 FROM booking b JOIN flight f ON f.scheduled_flight_id = b.scheduled_flight_id
                    WHERE b.reservation_id = ? AND b.assigned_seat = ? AND f.flight_designator = ?
                      AND f.leaves_at = ? AND f.lands_at = ? AND f.origin = ? AND f.destination = ?
                    """, rows -> rows.next(), checkout.booking.getId(), checkout.booking.getAssignedSeat(),
                    checkout.booking.getFlightDesignator(), checkout.booking.getDepartureTime(),
                    checkout.booking.getArrivalTime(), checkout.booking.getRoute().getOrigin(),
                    checkout.booking.getRoute().getDestination());
            if (!itineraryMatches) {
                throw new SQLException("The itinerary changed. Reopen the booking before paying.");
            }
            return session.insert("""
                    INSERT INTO payment (reservation_id, outcome, amount) VALUES (?, ?, ?)
                    """, checkout.booking.getId(), approved ? "APPROVED" : "DECLINED", fare);
        });
        checkout.approved = approved;
        payment.setStatus(approved ? "APPROVED" : "DECLINED");
        checkout.attemptListener.accept(new Attempt(attemptId, approved));
        return attemptId;
    }

    public static String retrieveOutcome(int payID) throws SQLException{
        DatabaseConnection connection = DatabaseConnection.getInstance();
        String query = "SELECT outcome FROM payment WHERE trial_id = ?";
        return connection.executeQuery(query, rs -> {
            if (rs.next()) {
                return rs.getString("outcome");
            }
            return "N/A";
        }, payID);
    }

    public static double retrieveAmount(int payID) throws SQLException{
        DatabaseConnection connection = DatabaseConnection.getInstance();
        String query = "SELECT amount FROM payment WHERE trial_id = ?";
        return connection.executeQuery(query, rs -> {
            if (rs.next()) {
                return rs.getDouble("amount");
            }
            return -1.0;
        }, payID);
    }

    public static LocalDateTime retrieveDate(int payID) throws SQLException{
        DatabaseConnection connection = DatabaseConnection.getInstance();
        String query = "SELECT tried_at FROM payment WHERE trial_id = ?";
        return connection.executeQuery(query, rs -> {
            if (rs.next()) {
                return rs.getObject("tried_at", LocalDateTime.class);
            }
            return null;
        }, payID);
    }

}



