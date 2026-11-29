package Business;

import Data.DatabaseConnection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class CustomerController {
    private final DatabaseConnection database = DatabaseConnection.getInstance();

    public record CustomerMatch(String username, String firstName, String familyName) {}
    public record AgentProfile(String first, String last, String email, String phone,
                               boolean news, SavedTrip savedTrip) {}
    public record SavedTrip(Route route, LocalDateTime departure, LocalDateTime arrival, int seat) {}

    public AgentProfile getAgentProfile(String agent, String customer) throws SQLException {
        return database.executeQuery("""
                SELECT p.given_name, p.family_name, c.email_address,
                       t.phone, c.receives_news AS news, t.origin, t.destination,
                       t.leaves_at, t.lands_at, t.assigned_seat
                FROM agent_customer ac
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                JOIN customer c ON c.customer_account_id=p.account_id
                LEFT JOIN customer_trip_template t ON t.customer_account_id=p.account_id
                WHERE a.login_name=? AND p.login_name=?
                """, r -> {
            if (!r.next()) throw new SQLException("Customer assignment unavailable.");
            SavedTrip saved = r.getString("origin") == null ? null : new SavedTrip(
                    new Route(r.getString("origin"), r.getString("destination")),
                    r.getObject("leaves_at", LocalDateTime.class),
                    r.getObject("lands_at", LocalDateTime.class), r.getInt("assigned_seat"));
            return new AgentProfile(r.getString("given_name"),
                    r.getString("family_name"), r.getString("email_address"), r.getString("phone"),
                    r.getBoolean("news"), saved);
        }, agent, customer);
    }

    public String getAgentName(String username) throws SQLException {
        return database.executeQuery("SELECT CONCAT(given_name,' ',family_name) FROM person WHERE login_name=? AND role_name='AGENT'",
                r -> { if (!r.next()) throw new SQLException("Agent unavailable."); return r.getString(1); }, username);
    }

    public List<CustomerMatch> findAssignedCustomers(String agent, String term) throws SQLException {
        return database.executeQuery("""
                SELECT p.login_name, p.given_name, p.family_name FROM agent_customer ac
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                JOIN customer c ON c.customer_account_id=p.account_id
                WHERE a.login_name=? AND (LOCATE(?, CONCAT_WS(' ',p.given_name,p.family_name))>0
                    OR LOCATE(?,p.login_name)>0 OR LOCATE(?,c.email_address)>0)
                ORDER BY p.family_name,p.given_name,p.login_name
                """, r -> {
            List<CustomerMatch> matches = new ArrayList<>();
            while (r.next()) {
                matches.add(new CustomerMatch(r.getString("login_name"),
                        r.getString("given_name"), r.getString("family_name")));
            }
            return matches;
        }, agent, term, term, term);
    }

    public void setCustomerNews(String agent, String customer, boolean enabled) throws SQLException {
        int count = database.executeUpdate("""
                UPDATE customer c JOIN agent_customer ac ON ac.customer_account_id=c.customer_account_id
                JOIN person a ON a.account_id=ac.agent_account_id JOIN person p ON p.account_id=c.customer_account_id
                SET c.receives_news=? WHERE a.login_name=? AND p.login_name=?
                """, enabled, agent, customer);
        if (count == 0 && getAgentProfile(agent, customer).news() != enabled)
            throw new SQLException("Preference could not be saved.");
    }

}



