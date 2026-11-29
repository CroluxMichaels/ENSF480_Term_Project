package Business;

import Data.DatabaseConnection;

import java.sql.SQLException;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.ArrayList;

public class AircraftController {

    public List<Aircraft> getAircraft() throws SQLException {
        String sql = """
                SELECT tail_number, carrier_code, model_name
                FROM airplane
                """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeQuery(sql, rows -> {
            List<Aircraft> aircraft = new ArrayList<>();
            while (rows.next()) {
                aircraft.add(new Aircraft(rows.getString("tail_number"),
                        rows.getString("carrier_code"),
                        rows.getString("model_name")));
            }
            return aircraft;
        });
    }

    public int addAircraft(String tail_number, String carrier_code, String model_name) throws SQLException {

        if (carrier_code == null || !carrier_code.matches("[A-Za-z0-9]{2}")) {
            return -1;
        }

        String sql = """
                 INSERT INTO airplane (tail_number, carrier_code, model_name)
                 VALUES (?, ?, ?)
                """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeUpdate(sql, tail_number, carrier_code, model_name);

    }

    public int removeAircraft(String tail_number) throws SQLException {
        String sql = """
                DELETE FROM airplane
                WHERE tail_number = ?
        """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeUpdate(sql, tail_number);

    }
}

