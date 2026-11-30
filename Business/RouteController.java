package Business;

import Data.DatabaseConnection;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RouteController {
    private final DatabaseConnection database = DatabaseConnection.getInstance();

    public List<Route> getRoutes() throws SQLException {
        return database.executeQuery("SELECT origin, destination FROM route ORDER BY origin, destination",
                rows -> {
                    List<Route> routes = new ArrayList<>();
                    while (rows.next()) {
                        routes.add(new Route(rows.getString("origin"), rows.getString("destination")));
                    }
                    return routes;
                });
    }

    public List<String> getAirportCodes() throws SQLException {
        return database.executeQuery("SELECT code FROM airport ORDER BY code", rows -> {
            List<String> codes = new ArrayList<>();
            while (rows.next()) codes.add(rows.getString("code"));
            return codes;
        });
    }

    public record AirportDetails(String code, String city, String name) {}

    public int addRoute(String origin, String destination) throws SQLException {
        return addRoute(origin, destination, List.of());
    }

    public int addRoute(String origin, String destination, List<AirportDetails> newAirports) throws SQLException {
        String from = origin.strip().toUpperCase(Locale.ROOT);
        String to = destination.strip().toUpperCase(Locale.ROOT);
        if (!from.matches("[A-Z]{3}") || !to.matches("[A-Z]{3}") || from.equals(to)) {
            throw new IllegalArgumentException("Enter two different three-letter airport codes.");
        }
        for (AirportDetails airport : newAirports) {
            if ((!airport.code().equals(from) && !airport.code().equals(to))
                    || airport.city().isBlank() || airport.city().length() > 80
                    || airport.name().isBlank() || airport.name().length() > 120) {
                throw new IllegalArgumentException("Enter a city and airport name for each new airport.");
            }
        }
        String routeSql = "INSERT INTO route (origin, destination) VALUES (?, ?)";
        try {
            if (newAirports.isEmpty()) {
                return database.executeUpdate(routeSql, from, to);
            }

            return database.inTransaction(session -> {
                String airportSql = """
                        INSERT INTO airport (code, city, airport_name) VALUES (?, ?, ?)
                        ON DUPLICATE KEY UPDATE code = airport.code
                        """;
                for (AirportDetails airport : newAirports) {
                    session.update(airportSql, airport.code(), airport.city(), airport.name());
                }
                return session.update(routeSql, from, to);
            });
        } catch (SQLException failure) {
            switch (failure.getErrorCode()) {
                case 1062 -> throw new SQLException("That route already exists.", failure);
                case 1452 -> throw new SQLException("An airport could not be found. Reopen Add Route and try again.", failure);
                default -> throw failure;
            }
        }
    }

    public int removeRoute(String origin, String destination) throws SQLException {
        return database.executeUpdate("DELETE FROM route WHERE origin = ? AND destination = ?",
                origin, destination);
    }
}
