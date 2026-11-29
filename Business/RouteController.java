package Business;

import Data.DatabaseConnection;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class RouteController {

    public List<Route> getRoutes() throws SQLException {

        String sql = """
                SELECT origin, destination
                FROM route
                """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeQuery(sql, rows -> {
            List<Route> routes = new ArrayList<>();
            while (rows.next()) {
                routes.add(new Route(rows.getString("origin"),
                        rows.getString("destination")));
            }
            return routes;
        });
    }

    public int addRoute(String origin, String destination) throws SQLException {
        String sql = """
                INSERT INTO route (origin, destination)
                VALUES (?, ?)
                """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeUpdate(sql, origin, destination);

    }

    public int removeAircraft(String origin, String destination) throws SQLException {
        String sql = """
                DELETE FROM route
                WHERE origin = ? AND destination = ?
        """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeUpdate(sql, origin, destination);
        }
    }
