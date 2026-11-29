
package Data;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DatabaseConnection {

    private final String url;
    private final String user;
    private final String password;

    private DatabaseConnection() {
        url = "jdbc:mysql://localhost:3306/airlinedata";
        user = "root";
        password = "MySQL2024";
    }

    // Thread-safe Singleton initialization
    private static class Holder {
        private static final DatabaseConnection INSTANCE =
                new DatabaseConnection();
    }

    public static DatabaseConnection getInstance() {
        return Holder.INSTANCE;
    }

    public <T> T executeQuery(
            String query,
            ResultSetMapper<T> mapper,
            Object... parameters) throws SQLException {

        try (Connection conn =
                     DriverManager.getConnection(url, user, password);

             PreparedStatement pstmt =
                     conn.prepareStatement(query)) {

            // Bind all parameters
            for (int i = 0; i < parameters.length; i++) {
                pstmt.setObject(i + 1, parameters[i]);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                return mapper.map(rs);
            }
        }
    }

//    public java.util.List<String> getActivePromotions() throws SQLException {
//        String sql = """
//                SELECT offer_code, percent_off, news_message, ends_on
//                FROM promotion
//                WHERE CURRENT_DATE BETWEEN starts_on AND ends_on
//                ORDER BY ends_on, offer_code
//                """;
//
//        return executeQuery(sql, rows -> {
//            java.util.List<String> offers = new java.util.ArrayList<>();
//            while (rows.next()) {
//                String discount = rows.getBigDecimal("percent_off").stripTrailingZeros().toPlainString();
//                offers.add(discount + "% off   |   " + rows.getString("offer_code")
//                        + "\n" + rows.getString("news_message")
//                        + "\nValid through " + rows.getDate("ends_on"));
//            }
//            return offers;
//        });
//    }

//    public java.util.List<String> getCustomerBookings(String username) throws SQLException {
//        String sql = """
//                SELECT b.reservation_id, f.flight_designator, f.origin, f.destination,
//                       f.leaves_at, b.assigned_seat, b.booked_fare, b.cancelled_at
//                FROM booking b
//                JOIN person p ON p.account_id = b.customer_account_id
//                JOIN flight f ON f.scheduled_flight_id = b.scheduled_flight_id
//                WHERE p.login_name = ?
//                ORDER BY f.leaves_at DESC, b.reservation_id DESC
//                """;
//
//        return executeQuery(sql, rows -> {
//            java.util.List<String> bookings = new java.util.ArrayList<>();
//            while (rows.next()) {
//                String status = rows.getString("cancelled_at") == null ? "Booked" : "Cancelled";
//                bookings.add("Booking #" + rows.getInt("reservation_id") + "  |  " + status
//                        + "\nFlight " + rows.getString("flight_designator") + "   "
//                        + rows.getString("origin") + " → " + rows.getString("destination")
//                        + "\nDeparture (UTC): " + rows.getString("leaves_at")
//                        + "\nSeat: " + rows.getInt("assigned_seat")
//                        + "    Fare: CAD " + rows.getBigDecimal("booked_fare").toPlainString());
//            }
//            return bookings;
//        }, username);
//    }

    public int executeUpdate(
            String query,
            Object... parameters) throws SQLException {

        try (Connection conn =
                     DriverManager.getConnection(url, user, password);

             PreparedStatement pstmt =
                     conn.prepareStatement(query)) {

            for (int i = 0; i < parameters.length; i++) {
                pstmt.setObject(i + 1, parameters[i]);
            }

            return pstmt.executeUpdate();
        }
    }
    public java.util.List<String> getAssignedCustomers(String agentUsername) throws SQLException {
        String sql = """
                SELECT customer.login_name
                FROM agent_customer ac
                JOIN person agent ON agent.account_id = ac.agent_account_id
                JOIN person customer ON customer.account_id = ac.customer_account_id
                WHERE agent.login_name = ?
                ORDER BY customer.login_name
                """;
        return executeQuery(sql, rows -> {
            java.util.List<String> customers = new java.util.ArrayList<>();
            while (rows.next()) {
                customers.add(rows.getString("login_name"));
            }
            return customers;
        }, agentUsername);
    }

    public java.util.List<String> getCustomerBookings(String username) throws SQLException {
        return readBookings("WHERE p.login_name = ?", username);
    }

    public java.util.List<String> getAssignedCustomerBookings(String agent, String customer)
            throws SQLException {
        String filter = """
                JOIN agent_customer ac ON ac.customer_account_id = b.customer_account_id
                JOIN person agent ON agent.account_id = ac.agent_account_id
                WHERE agent.login_name = ? AND p.login_name = ?
                """;
        return readBookings(filter, agent, customer);
    }

    private java.util.List<String> readBookings(String filter, Object... parameters) throws SQLException {
        String sql = """
                SELECT b.reservation_id, f.flight_designator, f.origin, f.destination,
                       f.leaves_at, b.assigned_seat, b.booked_fare, b.cancelled_at
                FROM booking b
                JOIN person p ON p.account_id = b.customer_account_id
                JOIN flight f ON f.scheduled_flight_id = b.scheduled_flight_id
                """ + filter + " ORDER BY f.leaves_at DESC, b.reservation_id DESC";

        return executeQuery(sql, rows -> {
            java.util.List<String> bookings = new java.util.ArrayList<>();
            while (rows.next()) {
                String status = rows.getString("cancelled_at") == null ? "Booked" : "Cancelled";
                bookings.add("Booking #" + rows.getInt("reservation_id") + "  |  " + status
                        + "\nFlight " + rows.getString("flight_designator") + "   "
                        + rows.getString("origin") + " → " + rows.getString("destination")
                        + "\nDeparture (UTC): " + rows.getString("leaves_at")
                        + "\nSeat: " + rows.getInt("assigned_seat")
                        + "    Fare: CAD " + rows.getBigDecimal("booked_fare").toPlainString());
            }
            return bookings;
        }, parameters);
    }

    public record AgentProfile(int agentId, String first, String last, String email,
                               String phone, boolean news, String savedTrip) {}

    public record AgentTrip(int id, String flight, String origin, String destination,
                            String departure, String arrival, int seat, java.math.BigDecimal fare,
                            boolean cancelled, boolean paid) {
        public String toString() {
            return "#" + id + "   " + flight + "   " + origin + " → " + destination
                    + (cancelled ? "  (cancelled)" : "");
        }
    }

    public AgentProfile getAgentProfile(String agent, String customer) throws SQLException {
        return executeQuery("""
                SELECT a.account_id, p.given_name, p.family_name, c.email_address,
                       t.phone, c.receives_news AS news,
                       CONCAT(t.origin,' → ',t.destination,'   ',t.leaves_at,' – ',t.lands_at,
                              '   Seat ',t.assigned_seat) AS saved_trip
                FROM agent_customer ac
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                JOIN customer c ON c.customer_account_id=p.account_id
                LEFT JOIN customer_trip_template t ON t.customer_account_id=p.account_id
                WHERE a.login_name=? AND p.login_name=?
                """, r -> {
            if (!r.next()) throw new SQLException("Customer assignment unavailable.");
            return new AgentProfile(r.getInt("account_id"), r.getString("given_name"),
                    r.getString("family_name"), r.getString("email_address"), r.getString("phone"),
                    r.getBoolean("news"), r.getString("saved_trip"));
        }, agent, customer);
    }

    public java.util.List<AgentTrip> getAgentTrips(String agent, String customer) throws SQLException {
        return executeQuery("""
                SELECT b.reservation_id, f.flight_designator, f.origin, f.destination,
                       f.leaves_at, f.lands_at, b.assigned_seat, b.booked_fare, b.cancelled_at,
                       EXISTS (SELECT 1 FROM payment m WHERE m.paid_reservation=b.reservation_id) AS paid
                FROM booking b JOIN flight f ON f.scheduled_flight_id=b.scheduled_flight_id
                JOIN agent_customer ac ON ac.customer_account_id=b.customer_account_id
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                WHERE a.login_name=? AND p.login_name=?
                ORDER BY f.leaves_at DESC, b.reservation_id DESC
                """, r -> {
            java.util.List<AgentTrip> trips = new java.util.ArrayList<>();
            while (r.next()) trips.add(new AgentTrip(r.getInt("reservation_id"),
                    r.getString("flight_designator"), r.getString("origin"), r.getString("destination"),
                    r.getString("leaves_at"), r.getString("lands_at"), r.getInt("assigned_seat"),
                    r.getBigDecimal("booked_fare"), r.getString("cancelled_at") != null, r.getBoolean("paid")));
            return trips;
        }, agent, customer);
    }

    public void saveAgentTemplate(String agent, String customer, int booking, String phone,
                                  boolean news) throws SQLException {
        // The SELECT rechecks the assignment and uses the booked itinerary from MySQL.
        int count = executeUpdate("""
                INSERT INTO customer_trip_template
                  (customer_account_id,origin,destination,leaves_at,lands_at,assigned_seat,phone,receives_news)
                SELECT b.customer_account_id,f.origin,f.destination,f.leaves_at,f.lands_at,b.assigned_seat,?,?
                FROM booking b JOIN flight f ON f.scheduled_flight_id=b.scheduled_flight_id
                JOIN agent_customer ac ON ac.customer_account_id=b.customer_account_id
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                WHERE a.login_name=? AND p.login_name=? AND b.reservation_id=? AND b.cancelled_at IS NULL
                ON DUPLICATE KEY UPDATE origin=VALUES(origin),destination=VALUES(destination),
                  leaves_at=VALUES(leaves_at),lands_at=VALUES(lands_at),assigned_seat=VALUES(assigned_seat),
                  phone=VALUES(phone),receives_news=VALUES(receives_news)
                """, phone, news, agent, customer, booking);
        if (count == 0 && getAgentTrips(agent, customer).stream().noneMatch(t -> t.id()==booking && !t.cancelled()))
            throw new SQLException("Booking unavailable.");
    }

    public int getAgentId(String username) throws SQLException {
        return executeQuery("SELECT agent_account_id FROM agent JOIN person ON account_id=agent_account_id WHERE login_name=?",
                r -> { if (!r.next()) throw new SQLException("Unknown agent."); return r.getInt(1); }, username);
    }

    public java.util.List<String> searchAgentSchedule(String origin, String destination, String date,
                                                      String aircraft, String flight) throws SQLException {
        return executeQuery("""
                SELECT flight_designator,tail_number,origin,destination,leaves_at,lands_at,fare
                FROM flight WHERE scheduled=TRUE
                AND (?='' OR origin=?) AND (?='' OR destination=?)
                AND (?='' OR DATE(leaves_at)=?) AND (?='' OR tail_number=?)
                AND (?='' OR flight_designator=?)
                ORDER BY leaves_at, flight_designator
                """, r -> {
                    java.util.List<String> results = new java.util.ArrayList<>();
                    while (r.next()) results.add(r.getString("flight_designator") + "   |   Aircraft "
                            + r.getString("tail_number") + "   |   CAD " + r.getBigDecimal("fare")
                            + "\n" + r.getString("origin") + "   " + r.getString("leaves_at")
                            + " UTC  →  " + r.getString("destination") + "   " + r.getString("lands_at") + " UTC");
                    return results;
                }, origin, origin, destination, destination, date, date.isEmpty() ? null : date,
                aircraft, aircraft, flight, flight);
    }

    public String getAgentName(String username) throws SQLException {
        return executeQuery("SELECT CONCAT(given_name,' ',family_name) FROM person WHERE login_name=? AND role_name='AGENT'",
                r -> { if (!r.next()) throw new SQLException("Agent unavailable."); return r.getString(1); }, username);
    }

    public java.util.List<String> findAssignedCustomers(String agent, String term) throws SQLException {
        return executeQuery("""
                SELECT p.login_name FROM agent_customer ac
                JOIN person a ON a.account_id=ac.agent_account_id
                JOIN person p ON p.account_id=ac.customer_account_id
                JOIN customer c ON c.customer_account_id=p.account_id
                WHERE a.login_name=? AND (LOCATE(?, CONCAT_WS(' ',p.given_name,p.family_name))>0
                    OR LOCATE(?,p.login_name)>0 OR LOCATE(?,c.email_address)>0)
                ORDER BY p.family_name,p.given_name,p.login_name
                """, r -> {
            java.util.List<String> names = new java.util.ArrayList<>();
            while (r.next()) names.add(r.getString(1));
            return names;
        }, agent, term, term, term);
    }

    public void setCustomerNews(String agent, String customer, boolean enabled) throws SQLException {
        int count = executeUpdate("""
                UPDATE customer c JOIN agent_customer ac ON ac.customer_account_id=c.customer_account_id
                JOIN person a ON a.account_id=ac.agent_account_id JOIN person p ON p.account_id=c.customer_account_id
                SET c.receives_news=? WHERE a.login_name=? AND p.login_name=?
                """, enabled, agent, customer);
        if (count == 0 && getAgentProfile(agent, customer).news() != enabled)
            throw new SQLException("Preference could not be saved.");
    }

    public record FlightChoice(int id, String description, java.math.BigDecimal fare) {
        public String toString() { return description; }
    }

    public java.util.List<FlightChoice> findBookableFlights(String origin, String destination,
                                                            String day, String tail, String number) throws SQLException {
        return executeQuery("""
                SELECT scheduled_flight_id, flight_designator, origin, destination, leaves_at, lands_at, fare,tail_number
                FROM flight WHERE scheduled=TRUE AND leaves_at>UTC_TIMESTAMP()
                  AND DATE(leaves_at)=? AND (?='' OR origin=?) AND (?='' OR destination=?)
                  AND (?='' OR tail_number=?) AND (?='' OR flight_designator=?)
                ORDER BY leaves_at,flight_designator
                """, r -> {
            java.util.List<FlightChoice> flights = new java.util.ArrayList<>();
            while (r.next()) flights.add(new FlightChoice(r.getInt(1), r.getString(2) + "  "
                    + r.getString(3) + " → " + r.getString(4) + "  |  " + r.getString(5)
                    + " – " + r.getString(6) + " UTC  |  CAD " + r.getBigDecimal(7)
                    + "  |  " + r.getString(8), r.getBigDecimal(7)));
            return flights;
        }, day, origin, origin, destination, destination, tail, tail, number, number);
    }

    public java.util.List<Integer> getFreeSeats(int flight) throws SQLException {
        return executeQuery("""
                SELECT f.seat_capacity,b.occupied_seat FROM flight f LEFT JOIN booking b
                ON b.scheduled_flight_id=f.scheduled_flight_id AND b.occupied_seat IS NOT NULL
                WHERE f.scheduled_flight_id=? AND f.scheduled=TRUE AND f.leaves_at>UTC_TIMESTAMP()
                """, r -> {
            int capacity = 0;
            java.util.Set<Integer> taken = new java.util.HashSet<>();
            while (r.next()) { capacity = r.getInt(1); taken.add(r.getInt(2)); }
            java.util.List<Integer> free = new java.util.ArrayList<>();
            for (int seat=1; seat<=capacity; seat++) if (!taken.contains(seat)) free.add(seat);
            return free;
        }, flight);
    }

    public int bookForCustomer(String agent, String customer, FlightChoice flight, int seat) throws SQLException {
        String sql = """
                INSERT INTO booking(customer_account_id,scheduled_flight_id,assigned_seat,booked_fare,created_by)
                SELECT p.account_id,f.scheduled_flight_id,?,f.fare,a.account_id FROM agent_customer ac
                JOIN person a ON a.account_id=ac.agent_account_id JOIN person p ON p.account_id=ac.customer_account_id
                JOIN flight f ON f.scheduled_flight_id=?
                WHERE a.login_name=? AND p.login_name=? AND a.account_status='ACTIVE' AND p.account_status='ACTIVE'
                  AND f.scheduled=TRUE AND f.leaves_at>UTC_TIMESTAMP() AND ? BETWEEN 1 AND f.seat_capacity
                  AND f.fare=?
                """;
        try (Connection conn=DriverManager.getConnection(url,user,password);
             PreparedStatement stmt=conn.prepareStatement(sql,java.sql.Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1,seat); stmt.setInt(2,flight.id()); stmt.setString(3,agent);
            stmt.setString(4,customer); stmt.setInt(5,seat); stmt.setBigDecimal(6,flight.fare());
            if (stmt.executeUpdate()!=1) throw new SQLException("Customer or flight changed. Search again.");
            try (ResultSet keys=stmt.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
                throw new SQLException("Check the customer’s reservations before retrying.");
            }
        } catch (SQLException e) {
            if (e.getErrorCode()==1062) throw new SQLException("That seat was just taken. Select another seat.",e);
            throw e;
        }
    }




}



