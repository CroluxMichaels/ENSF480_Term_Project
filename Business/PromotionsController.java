package Business;

import Data.DatabaseConnection;

import java.sql.SQLException;
import java.util.List;
import java.util.ArrayList;

public class PromotionsController {
    public List<Promotion> getActivePromotions() throws SQLException {
        String sql = """
                SELECT offer_code, percent_off, news_message, ends_on
                FROM promotion
                WHERE CURRENT_DATE BETWEEN starts_on AND ends_on
                ORDER BY ends_on, offer_code
                """;
        DatabaseConnection connection = DatabaseConnection.getInstance();

        return connection.executeQuery(sql, rows -> {
            List<Promotion> offers = new ArrayList<>();
            while (rows.next()) {
                offers.add(new Promotion(rows.getString("offer_code"), rows.getBigDecimal("percent_off"),
                        rows.getString("news_message"), rows.getDate("ends_on").toLocalDate()));
            }
            return offers;
        });
    }
}
