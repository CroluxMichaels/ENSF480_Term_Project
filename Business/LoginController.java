package Business;

import Data.DatabaseConnection;
import java.sql.SQLException;
public class LoginController {

    public String logIn(String username, String password)
            throws SQLException {

        String query = """
            SELECT role_name
            FROM person
            WHERE login_name = ?
              AND login_password = ?
              AND account_status = 'ACTIVE'
            """;

        DatabaseConnection connection =
                DatabaseConnection.getInstance();

        return connection.executeQuery(query, rs -> {
            if (rs.next()) {
                return rs.getString("role_name").toLowerCase();
            }
            return "N/A";
        }, username, password);
    }

    public String getAdminName(String username) throws SQLException {
        String query = """
                SELECT given_name, family_name FROM person
                WHERE login_name = ? AND role_name = 'ADMIN' AND account_status = 'ACTIVE'
                """;
        return DatabaseConnection.getInstance().executeQuery(query, rows -> {
            if (!rows.next()) {
                throw new SQLException("The administrator account is unavailable.");
            }
            String name = (rows.getString("given_name") + " " + rows.getString("family_name")).strip();
            return name.isEmpty() ? username : name;
        }, username);
    }
}
