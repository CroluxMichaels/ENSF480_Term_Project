package Business;

import Data.DatabaseConnection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CustomerController {
    private final DatabaseConnection database = DatabaseConnection.getInstance();

    public record CustomerMatch(String username, String firstName, String familyName) {}
    public record AgentProfile(String first, String last, String email, boolean news) {}

    public AgentProfile getAgentProfile(String agent, String customer) throws SQLException {
        return database.executeQuery("""
                SELECT p.given_name, p.family_name, c.email_address, c.receives_news
                FROM agent_customer ac
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                JOIN customer c ON c.customer_account_id=p.account_id
                WHERE a.login_name=? AND p.login_name=?
                """, r -> {
            if (!r.next()) throw new SQLException("Customer assignment unavailable.");
            return new AgentProfile(r.getString("given_name"), r.getString("family_name"),
                    r.getString("email_address"), r.getBoolean("receives_news"));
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


    public void createProfile(String agent, String username, String first, String last,
                              String email, String password, boolean receivesNews) throws SQLException {
        validateProfile(first, last, email);
        if (username.isBlank() || username.length() > 80 || password.isBlank() || password.length() > 20) {
            throw new SQLException("Enter a username up to 80 characters and a password up to 20 characters.");
        }
        try {
            database.inTransaction(session -> {
                int agentId = session.query("""
                        SELECT agent_account_id FROM agent JOIN person ON account_id = agent_account_id
                        WHERE login_name = ? AND role_name = 'AGENT' AND account_status = 'ACTIVE'
                        """, rows -> rows.next() ? rows.getInt(1) : 0, agent);
                if (agentId == 0) {
                    throw new SQLException("Your agent account is unavailable.");
                }
                int id = session.insert("""
                        INSERT INTO person(login_name, given_name, family_name, login_password, role_name)
                        VALUES (?, ?, ?, ?, 'CUSTOMER')
                        """, username, first, last, password);
                session.update("INSERT INTO customer(customer_account_id, email_address, receives_news) VALUES (?, ?, ?)",
                        id, email, receivesNews);
                session.update("INSERT INTO agent_customer(agent_account_id, customer_account_id) VALUES (?, ?)", agentId, id);
                return null;
            });
        } catch (SQLException failure) {
            throw profileError(failure);
        }
    }

    public void editProfile(String agent, String customer, String first, String last, String email,
                            boolean receivesNews) throws SQLException {
        validateProfile(first, last, email);
        try {
            database.inTransaction(session -> {
                int id = session.query("""
                        SELECT c.customer_account_id FROM customer c
                        JOIN agent_customer ac ON ac.customer_account_id = c.customer_account_id
                        JOIN person a ON a.account_id = ac.agent_account_id
                        JOIN person p ON p.account_id = c.customer_account_id
                        WHERE a.login_name = ? AND p.login_name = ? AND a.role_name = 'AGENT'
                          AND a.account_status = 'ACTIVE' FOR UPDATE
                        """, rows -> rows.next() ? rows.getInt(1) : 0, agent, customer);
                if (id == 0) {
                    throw new SQLException("This customer is unavailable.");
                }
                session.update("UPDATE person SET given_name = ?, family_name = ? WHERE account_id = ?", first, last, id);
                session.update("UPDATE customer SET email_address = ?, receives_news = ? WHERE customer_account_id = ?",
                        email, receivesNews, id);
                return null;
            });
        } catch (SQLException failure) {
            throw profileError(failure);
        }
    }

    private void validateProfile(String first, String last, String email) throws SQLException {
        if (first.isBlank() || first.length() > 60 || last.isBlank() || last.length() > 60
                || email.length() > 150 || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new SQLException("Enter both names and a valid email address.");
        }
    }

    private SQLException profileError(SQLException failure) {
        if (failure.getErrorCode() == 1062) {
            return new SQLException("That username or email is already in use.", failure);
        }
        return failure;
    }

}



