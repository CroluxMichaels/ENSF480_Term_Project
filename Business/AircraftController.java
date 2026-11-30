package Business;

import Data.DatabaseConnection;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AircraftController {
    private final DatabaseConnection database = DatabaseConnection.getInstance();

    public List<Aircraft> getAircraft() throws SQLException {
        String sql = "SELECT tail_number, carrier_code, model_name FROM airplane ORDER BY tail_number";
        return database.executeQuery(sql, rows -> {
            List<Aircraft> aircraft = new ArrayList<>();
            while (rows.next()) {
                aircraft.add(new Aircraft(rows.getString("tail_number"), rows.getString("carrier_code"),
                        rows.getString("model_name")));
            }
            return aircraft;
        });
    }

    public List<String> getCarrierCodes() throws SQLException {
        return database.executeQuery("SELECT carrier_code FROM airline ORDER BY carrier_code", rows -> {
            List<String> codes = new ArrayList<>();
            while (rows.next()) codes.add(rows.getString("carrier_code"));
            return codes;
        });
    }

    public int addAircraft(String tailNumber, String carrierCode, String modelName) throws SQLException {
        String tail = tailNumber.strip().toUpperCase(Locale.ROOT);
        String carrier = carrierCode.strip().toUpperCase(Locale.ROOT);
        String model = modelName.strip();
        if (!tail.matches("[A-Z0-9-]{1,12}") || !carrier.matches("[A-Z0-9]{2}")
                || model.isEmpty() || model.length() > 80) {
            throw new IllegalArgumentException("Enter a valid tail number, select an airline, and enter a model (up to 80 characters).");
        }
        String sql = "INSERT INTO airplane (tail_number, carrier_code, model_name) VALUES (?, ?, ?)";
        try {
            return database.executeUpdate(sql, tail, carrier, model);
        } catch (SQLException failure) {
            switch (failure.getErrorCode()) {
                case 1062 -> throw new SQLException("That tail number already exists.", failure);
                case 1452 -> throw new SQLException("The selected airline no longer exists. Reopen the form.", failure);
                default -> throw failure;
            }
        }
    }

    public int removeAircraft(String tailNumber) throws SQLException {
        return database.executeUpdate("DELETE FROM airplane WHERE tail_number = ?", tailNumber);
    }
}
