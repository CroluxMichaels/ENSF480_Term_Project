package Business;

import Data.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Locale;

public class FlightController {
    private static final String FLIGHT_DETAILS = """
            SELECT f.scheduled_flight_id, f.flight_designator, f.leaves_at, f.lands_at,
                   f.fare, f.seat_capacity, f.scheduled, ap.tail_number, ap.model_name,
                   a.carrier_code, a.carrier_name, f.origin, f.destination,
                   f.seat_capacity - COALESCE(b.booked_seats, 0) AS available_seats
            FROM flight f
            JOIN airplane ap ON f.tail_number = ap.tail_number
            JOIN airline a ON ap.carrier_code = a.carrier_code
            LEFT JOIN (
                SELECT scheduled_flight_id, COUNT(*) AS booked_seats
                FROM booking
                WHERE cancelled_at IS NULL
                GROUP BY scheduled_flight_id
            ) b ON b.scheduled_flight_id = f.scheduled_flight_id
            """;

    private final DatabaseConnection database = DatabaseConnection.getInstance();

    public ArrayList<Flight> searchFlights(String origin, String destination, LocalDate date,
                                           String airlineCode) throws SQLException {
        return search(origin, destination, date, airlineCode, "", "", false);
    }

    public ArrayList<Flight> getFlights() throws SQLException {
        return database.executeQuery(FLIGHT_DETAILS + " ORDER BY f.leaves_at, f.scheduled_flight_id",
                FlightController::mapFlights);
    }

    public int addFlight(String designator, Aircraft aircraft, Route route,
                         LocalDateTime departure, LocalDateTime arrival, BigDecimal fare,
                         int capacity, boolean scheduled) throws SQLException {
        String number = designator.strip().toUpperCase(Locale.ROOT);
        if (!number.matches("[A-Z0-9]{1,10}")) {
            throw new IllegalArgumentException("Enter a flight number of up to 10 letters or digits.");
        }
        if (!arrival.isAfter(departure) || departure.getYear() < 1000 || arrival.getYear() > 9999
                || departure.getNano() != 0 || arrival.getNano() != 0) {
            throw new IllegalArgumentException("Enter valid flight times to the second, with arrival after departure.");
        }
        if (fare.signum() < 0 || fare.compareTo(new BigDecimal("9999999.99")) > 0
                || fare.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Enter a fare between 0 and 9999999.99 with up to two decimal places.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Seat capacity must be greater than zero.");
        }
        String sql = """
                INSERT INTO flight (flight_designator, tail_number, origin, destination,
                                    leaves_at, lands_at, fare, seat_capacity, scheduled)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try {
            return database.insertAndGetId(sql, number, aircraft.getTailNumber(),
                    route.getOrigin(), route.getDestination(), departure, arrival, fare, capacity, scheduled);
        } catch (SQLException failure) {
            switch (failure.getErrorCode()) {
                case 1062 -> throw new SQLException("That flight number already has this departure time.", failure);
                case 1452 -> throw new SQLException("The selected route or aircraft no longer exists. Reopen the form.", failure);
                default -> throw failure;
            }
        }
    }

    public int removeFlight(int flightId) throws SQLException {
        try {
            return database.executeUpdate("DELETE FROM flight WHERE scheduled_flight_id = ?", flightId);
        } catch (SQLException failure) {
            if (failure.getErrorCode() == 1451) {
                throw new SQLException("This flight has booking records and cannot be removed.", failure);
            }
            throw failure;
        }
    }

    public ArrayList<Flight> findBookableFlights(String origin, String destination, LocalDate date,
                                                 String tail, String flightNumber) throws SQLException {
        return search(origin, destination, date, "", tail, flightNumber, true);
    }

    public ArrayList<Flight> findBookableFlights(String origin, String destination, LocalDate date,
                                                 String airline, String tail, String number) throws SQLException {
        return search(origin, destination, date, airline, tail, number, true);
    }

    private ArrayList<Flight> search(String origin, String destination, LocalDate date, String airlineCode,
                                     String tail, String flightNumber, boolean agentSearch) throws SQLException {
        StringBuilder query = new StringBuilder(FLIGHT_DETAILS).append("""
                WHERE f.leaves_at >= ? AND f.leaves_at < ? AND f.scheduled = TRUE
                """);
        // Parameters for the prepared statement
        ArrayList<Object> parameters = new ArrayList<>();

        parameters.add(Timestamp.valueOf(date.atStartOfDay()));
        parameters.add(Timestamp.valueOf(date.plusDays(1).atStartOfDay()));

        // Add the airline filter only when one was provided
        if (airlineCode != null && !airlineCode.isBlank()) {
            query.append("AND a.carrier_code = ? ");
            parameters.add(airlineCode);
        }
        if (!agentSearch || !origin.isBlank()) {
            query.append("AND f.origin = ? ");
            parameters.add(origin);
        }
        if (!agentSearch || !destination.isBlank()) {
            query.append("AND f.destination = ? ");
            parameters.add(destination);
        }
        if (agentSearch) {
            query.append("AND f.leaves_at > UTC_TIMESTAMP() ");
            if (!tail.isBlank()) {
                query.append("AND f.tail_number = ? ");
                parameters.add(tail);
            }
            if (!flightNumber.isBlank()) {
                query.append("AND f.flight_designator = ? ");
                parameters.add(flightNumber);
            }
            query.append("ORDER BY f.leaves_at, f.flight_designator");
        }
        return database.executeQuery(query.toString(), FlightController::mapFlights, parameters.toArray());
    }

    private static ArrayList<Flight> mapFlights(ResultSet rows) throws SQLException {
        ArrayList<Flight> flights = new ArrayList<>();
        while (rows.next()) {
            String carrierCode = rows.getString("carrier_code");
            Aircraft aircraft = new Aircraft(rows.getString("tail_number"), carrierCode,
                    rows.getString("model_name"));
            Route route = new Route(rows.getString("origin"), rows.getString("destination"));
            flights.add(new Flight(rows.getInt("scheduled_flight_id"), rows.getString("flight_designator"),
                    aircraft, route, carrierCode, rows.getString("carrier_name"),
                    rows.getObject("leaves_at", LocalDateTime.class),
                    rows.getObject("lands_at", LocalDateTime.class),
                    rows.getBigDecimal("fare"), rows.getInt("seat_capacity"), rows.getInt("available_seats"),
                    rows.getBoolean("scheduled")));
        }
        return flights;
    }
}
