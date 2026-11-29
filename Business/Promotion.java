package Business;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Promotion {

    private String offerCode;
    private BigDecimal percentOff;
    private String newsMessage;
    private LocalDate endsOn;

    public Promotion(String offerCode, BigDecimal percentOff,
                     String newsMessage, LocalDate endsOn) {
        this.offerCode = offerCode;
        this.percentOff = percentOff;
        this.newsMessage = newsMessage;
        this.endsOn = endsOn;
    }

    public String getOfferCode() {
        return offerCode;
    }

    public BigDecimal getPercentOff() {
        return percentOff;
    }

    public String getNewsMessage() {
        return newsMessage;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }
}