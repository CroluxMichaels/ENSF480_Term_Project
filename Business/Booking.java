package Business;

import java.sql.SQLException;
import Business.Payment;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Booking {
    private int id;
    private Aircraft aircraft;
    private Route route;
    private boolean paid;
    private String flightDesignator;
    private LocalDateTime departureTime;
    private LocalDateTime arrivalTime;

    public LocalDateTime getArrivalTime() {
        return arrivalTime;
    }

    private int assignedSeat;
    private BigDecimal bookedFare;
    private LocalDateTime cancelledAt;

    public int getId() {
        return id;
    }

    public Aircraft getAircraft() {
        return aircraft;
    }

    public Route getRoute(){
        return route;
    }

    public boolean getPaid(){
        return paid;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setAircraft(Aircraft aircraft) {
        this.aircraft = aircraft;
    }

    public void setRoute(Route route) {
        this.route = route;
    }

    public String getFlightDesignator() {
        return flightDesignator;
    }

    public LocalDateTime getDepartureTime() {
        return departureTime;
    }

    public int getAssignedSeat() {
        return assignedSeat;
    }

    public BigDecimal getBookedFare() {
        return bookedFare;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void paymentChecker(int payID) throws SQLException{
        String str = Payment.retrieveOutcome(payID);
        if (str == "APPROVED") paid = true;
        else paid = false;
        return;
    }

    public Booking(int id, Aircraft aircraft, Route route){
        this.id = id;
        this.aircraft = aircraft;
        this.route = route;
    }

    public Booking(int id, String flightDesignator, Route route,
                   LocalDateTime departureTime, int assignedSeat,
                   BigDecimal bookedFare, LocalDateTime cancelledAt) {

        this(id, flightDesignator, route, departureTime, assignedSeat, bookedFare, cancelledAt, null, false);
    }

    public Booking(int id, String flightDesignator, Route route, LocalDateTime departureTime,
                   int assignedSeat, BigDecimal bookedFare, LocalDateTime cancelledAt,
                   LocalDateTime arrivalTime, boolean paid) {
        this.arrivalTime = arrivalTime;
        this.paid = paid;
        this.id = id;
        this.flightDesignator = flightDesignator;
        this.route = route;
        this.departureTime = departureTime;
        this.assignedSeat = assignedSeat;
        this.bookedFare = bookedFare;
        this.cancelledAt = cancelledAt;
    }
}