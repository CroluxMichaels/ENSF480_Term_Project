package Business;

import Data.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import Business.AircraftController;

public class FlightController {
    private DatabaseConnection database;
    public FlightController() {
        database = DatabaseConnection.getInstance();
    }
    public ArrayList<Flight> searchFlights(String origin, String destination, LocalDate date, String airlineCode) throws SQLException {
        return search(origin, destination, date, airlineCode, "", "", false);
    }

    public ArrayList<Flight> getFlights() throws SQLException{

        String sql = "SELECT * FROM flight";

        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeQuery(sql, rows -> {
            ArrayList<Flight> flights = new ArrayList<>();
            while (rows.next()) {
                Timestamp departure = rows.getTimestamp("leaves_at");
                Timestamp arrival = rows.getTimestamp("lands_at");

                Aircraft aircraft = new Aircraft(rows.getString("tail_number"), null,null);

                Route route = new Route(rows.getString("origin"), rows.getString("destination"));

                Flight flight = new Flight(
                        rows.getInt("scheduled_flight_id"),
                        rows.getString("flight_designator"),
                        aircraft,
                        route,
                        null,
                        null,
                        departure.toLocalDateTime(),
                        arrival.toLocalDateTime(),
                        rows.getBigDecimal("fare"),
                        rows.getInt("seat_capacity"),
                        0,
                        rows.getBoolean("scheduled")
                );

                flights.add(flight);
            }

            return flights;
        });
    }

    public int addFlight(int flight_id, String flight_designator, Aircraft aircraft,
    Route route, Timestamp departure, Timestamp arrival, BigDecimal fare, int capacity, boolean scheduled) throws SQLException {

        String sql = """
                 INSERT INTO airplane (scheduled_flight_id, flight_designator, tail_number, origin
                 , destination, leaves_at, lands_at, fare, seat_capacity, scheduled)
                 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeUpdate(sql, flight_id, flight_designator, aircraft.getTailNumber(), route.getOrigin()
        , route.getDestination(), departure, arrival, fare, capacity, scheduled);

    }

    public int removeFlight(int flight_id) throws SQLException {
        String sql = """
                DELETE FROM flight
                WHERE flight_id = ?
        """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeUpdate(sql, flight_id);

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
        StringBuilder query = new StringBuilder(
                "SELECT " +
                        "f.scheduled_flight_id, " +
                        "f.flight_designator, " +
                        "f.leaves_at, " +
                        "f.lands_at, " +
                        "f.fare, " +
                        "f.seat_capacity, " +
                        "f.seat_capacity - COALESCE(b.booked_seats, 0) AS available_seats, " +
                        "f.scheduled, " +
                        "ap.tail_number, " +
                        "ap.model_name, " +
                        "a.carrier_code, " +
                        "a.carrier_name, " +
                        "r.origin, " +
                        "r.destination " +

                        "FROM flight f " +

                        "JOIN airplane ap " +
                        "ON f.tail_number = ap.tail_number " +

                        "JOIN airline a " +
                        "ON ap.carrier_code = a.carrier_code " +

                        "JOIN route r " +
                        "ON f.origin = r.origin " +
                        "AND f.destination = r.destination " +

                        "LEFT JOIN ( " +
                        "SELECT scheduled_flight_id, COUNT(*) AS booked_seats " +
                        "FROM booking " +
                        "WHERE cancelled_at IS NULL " +
                        "GROUP BY scheduled_flight_id " +
                        ") b ON b.scheduled_flight_id = f.scheduled_flight_id " +

                        "WHERE f.leaves_at >= ? " +
                        "AND f.leaves_at < ? " +
                        "AND f.scheduled = TRUE "
        );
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
        // Execute the query and map the results into Flight objects
        return database.executeQuery(
                query.toString(),
                rs -> {
                    ArrayList<Flight> flights = new ArrayList<>();

                    while (rs.next()) {

                        Aircraft aircraft = new Aircraft(
                                rs.getString("tail_number"),
                                rs.getString("carrierCode"),
                                rs.getString("model_name")
                        );

                        Route route = new Route(
                                rs.getString("origin"),
                                rs.getString("destination")
                        );

                        Flight flight = new Flight(
                                rs.getInt("scheduled_flight_id"),
                                rs.getString("flight_designator"),
                                aircraft,
                                route,
                                rs.getString("carrier_code"),
                                rs.getString("carrier_name"),
                                rs.getTimestamp("leaves_at").toLocalDateTime(),
                                rs.getTimestamp("lands_at").toLocalDateTime(),
                                rs.getBigDecimal("fare"),
                                rs.getInt("seat_capacity"),
                                rs.getInt("available_seats"),
                                rs.getBoolean("scheduled")
                        );

                        flights.add(flight);
                    }

                    return flights;
                },
                parameters.toArray()
        );
    }
}



