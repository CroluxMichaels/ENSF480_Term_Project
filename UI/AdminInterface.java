package UI;


import Business.*;
import Data.DatabaseConnection;

import java.awt.event.MouseListener;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class AdminInterface implements ActionListener, MouseListener {
    private JFrame frame;
    private JButton logoutButton;
    private JLabel tailNumberLabel;
    private JTextField tailNumberField;
    private JLabel carrierCodeLabel;
    private JTextField carrierCodeField;
    private JLabel modelNameLabel;
    private JTextField airplaneModelField;
    private JLabel originLabel;
    private JTextField originField;

    private JLabel destinationLabel;
    private JTextField destinationField;
    private JLabel statusLabel;
    private JLabel flightIdLabel;

    private JLabel flightDesignatorLabel;
    private JLabel leavesAtLabel;
    private JLabel landsAtLabel;
    private JLabel fareLabel;
    private JLabel seatCapacityLabel;
    private JLabel scheduledLabel;

    private JTextField flightIdField;
    private JTextField flightDesignatorField;
    private JTextField leavesAtField;
    private JTextField landsAtField;
    private JTextField fareField;
    private JTextField seatCapacityField;
    private JTextField scheduledField;

    private final AircraftController aircraftController = new AircraftController();
    private final RouteController routeController = new RouteController();

    public void setupAdminUI() {
        frame = new JFrame("Admin Menu");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JButton aircraftButton = new JButton("Manage Aircraft");
        JButton routesButton = new JButton("Manage Routes");
        JButton flightsButton = new JButton("Manage Flights");
        JButton addFlightButton = new JButton("Add Flight");
        JButton removeFlightButton = new JButton("Remove Flight");
        logoutButton = new JButton("Log Out");
        statusLabel = new JLabel(" ", SwingConstants.CENTER);

        tailNumberLabel = new JLabel("Tail Number");
        carrierCodeLabel = new JLabel("Carrier Code");
        modelNameLabel = new JLabel("Airplane Model (e.g A380)");
        tailNumberField = new JTextField("Enter Tail Number", 15);
        tailNumberField.addMouseListener(this);
        carrierCodeField = new JTextField("Enter Carrier Code", 15);
        carrierCodeField.addMouseListener(this);
        airplaneModelField = new JTextField("Enter Airplane Model", 15);
        modelNameLabel.addMouseListener(this);
        statusLabel = new JLabel("");
        statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        originLabel = new JLabel("Origin");
        originField = new JTextField("Enter Origin", 15);
        destinationLabel = new JLabel("Destination");
        destinationField = new JTextField("Enter Destination", 15);
        statusLabel = new JLabel("");
        statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        flightDesignatorLabel = new JLabel("Flight Designator");
        flightDesignatorField = new JTextField("Enter Flight Designator", 15);

        leavesAtLabel = new JLabel("Leaves At (YYYY-MM-DD HH:MM:SS)");
        leavesAtField = new JTextField("Enter Departure Date/Time", 15);

        landsAtLabel = new JLabel("Lands At (YYYY-MM-DD HH:MM:SS)");
        landsAtField = new JTextField("Enter Arrival Date/Time", 15);

        fareLabel = new JLabel("Fare");
        fareField = new JTextField("Enter Fare", 15);

        seatCapacityLabel = new JLabel("Seat Capacity");
        seatCapacityField = new JTextField("Enter Seat Capacity", 15);

        scheduledLabel = new JLabel("Scheduled (true/false)");
        scheduledField = new JTextField("true", 15);

        JPanel panel = new JPanel(new GridLayout(5, 1, 0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(24, 36, 24, 36));
        panel.add(centerButton(aircraftButton));
        panel.add(centerButton(routesButton));
        panel.add(centerButton(logoutButton));
        panel.add(statusLabel);

        JPanel background = new JPanel(new GridBagLayout());
        JPanel menu = new JPanel(new BorderLayout());
        menu.add(panel, BorderLayout.NORTH);

        JTextPane flights = new JTextPane();
        showFlightText(flights, "Loading flights…");
        flights.setEditable(false);
        flights.setFont(statusLabel.getFont());
        flights.setMargin(new Insets(6, 10, 6, 10));
        JScrollPane flightsBox = new JScrollPane(flights);
        flightsBox.setPreferredSize(new Dimension(380, 120));
        Color promotionBackground = new Color(220, 238, 252);
        flights.setBackground(promotionBackground);
        flightsBox.getViewport().setBackground(promotionBackground);
        flightsBox.setBorder(BorderFactory.createLineBorder(UIManager.getColor("controlShadow")));

        frame.add(flightsBox, BorderLayout.CENTER);
        frame.setSize(500, 300);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);

        JButton addButton = new JButton("Add");
        JButton deleteButton = new JButton("Delete");
        addButton.addActionListener(e -> addAircraft());
        deleteButton.addActionListener(e -> removeAircraft());
        aircraftButton.addActionListener(e -> showAircraft(flights));
        routesButton.addActionListener(this);
        flightsButton.addActionListener(this);
        addFlightButton.addActionListener(e -> addFlight());
        removeFlightButton.addActionListener(e -> removeFlight());
        logoutButton.addActionListener(this);

        JPanel tailNumberPanel = new JPanel();
        tailNumberPanel.add(tailNumberLabel);
        tailNumberPanel.add(tailNumberField);
        tailNumberPanel.setLayout(new FlowLayout());

        JPanel carrierCodePanel = new JPanel();
        carrierCodePanel.add(carrierCodeLabel);
        carrierCodePanel.add(carrierCodeField);
        carrierCodePanel.setLayout(new FlowLayout());

       JPanel modelNamePanel = new JPanel();
        modelNamePanel.add(modelNameLabel);
        modelNamePanel.add(airplaneModelField);
        modelNamePanel.setLayout(new FlowLayout());

        JPanel originPanel = new JPanel();
        originPanel.add(originLabel);
        originPanel.add(originField);
        originPanel.setLayout(new FlowLayout());

        JPanel destinationPanel = new JPanel();
        destinationPanel.add(destinationLabel);
        destinationPanel.add(destinationField);
        destinationPanel.setLayout(new FlowLayout());

        JPanel flightIdPanel = new JPanel();
        flightIdPanel.add(flightIdLabel);
        flightIdPanel.add(flightIdField);
        flightIdPanel.setLayout(new FlowLayout());

        JPanel flightDesignatorPanel = new JPanel();
        flightDesignatorPanel.add(flightDesignatorLabel);
        flightDesignatorPanel.add(flightDesignatorField);
        flightDesignatorPanel.setLayout(new FlowLayout());

        JPanel leavesAtPanel = new JPanel();
        leavesAtPanel.add(leavesAtLabel);
        leavesAtPanel.add(leavesAtField);
        leavesAtPanel.setLayout(new FlowLayout());

        JPanel landsAtPanel = new JPanel();
        landsAtPanel.add(landsAtLabel);
        landsAtPanel.add(landsAtField);
        landsAtPanel.setLayout(new FlowLayout());

        JPanel farePanel = new JPanel();
        farePanel.add(fareLabel);
        farePanel.add(fareField);
        farePanel.setLayout(new FlowLayout());

        JPanel seatCapacityPanel = new JPanel();
        seatCapacityPanel.add(seatCapacityLabel);
        seatCapacityPanel.add(seatCapacityField);
        seatCapacityPanel.setLayout(new FlowLayout());

        JPanel scheduledPanel = new JPanel();
        scheduledPanel.add(scheduledLabel);
        scheduledPanel.add(scheduledField);
        scheduledPanel.setLayout(new FlowLayout());

        JPanel actionPanel = new JPanel(new FlowLayout());
        actionPanel.add(addButton);
        actionPanel.add(deleteButton);

        JPanel fieldPanel = new JPanel();
        fieldPanel.setLayout(new BoxLayout(fieldPanel, BoxLayout.Y_AXIS));
        tailNumberPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, tailNumberPanel.getPreferredSize().height));
        carrierCodePanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, carrierCodePanel.getPreferredSize().height));
        modelNamePanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, modelNamePanel.getPreferredSize().height));
        originPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, originPanel.getPreferredSize().height));
        destinationPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, destinationPanel.getPreferredSize().height));
        fieldPanel.add(actionPanel);

        fieldPanel.add(Box.createVerticalGlue());
        fieldPanel.add(tailNumberPanel);
        fieldPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        fieldPanel.add(carrierCodePanel);
        fieldPanel.add(Box.createVerticalGlue());
        fieldPanel.add(modelNamePanel);
        fieldPanel.add(Box.createVerticalGlue());
        fieldPanel.add(modelNamePanel);
        fieldPanel.add(Box.createVerticalGlue());
        fieldPanel.add(originPanel);
        fieldPanel.add(Box.createVerticalGlue());
        fieldPanel.add(statusLabel);
        fieldPanel.add(Box.createVerticalGlue());
        fieldPanel.add(destinationPanel);
        fieldPanel.add(Box.createVerticalGlue());


        frame.add(fieldPanel);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void showFlightText(JTextPane flight, String text) {
        flight.setText(text);
        SimpleAttributeSet alignment = new SimpleAttributeSet();
        StyleConstants.setAlignment(alignment, StyleConstants.ALIGN_CENTER);
        flight.getStyledDocument().setParagraphAttributes(0, text.length(), alignment, false);
        flight.setCaretPosition(0);
        }

    private void showAircraftText(JTextPane aircraft, String text) {
            aircraft.setText(text);
            SimpleAttributeSet alignment = new SimpleAttributeSet();
            StyleConstants.setAlignment(alignment, StyleConstants.ALIGN_CENTER);
            aircraft.getStyledDocument().setParagraphAttributes(0, text.length(), alignment, false);
            aircraft.setCaretPosition(0);
       }

    private void showRouteText(JTextPane route, String text) {
        route.setText(text);
        SimpleAttributeSet alignment = new SimpleAttributeSet();
        StyleConstants.setAlignment(alignment, StyleConstants.ALIGN_CENTER);
        route.getStyledDocument().setParagraphAttributes(0, text.length(), alignment, false);
        route.setCaretPosition(0);
    }



    private void showFlights(JTextPane flights) {

        new SwingWorker<List<Flight>, Void>() {
            @Override
            protected List<Flight> doInBackground() throws java.sql.SQLException {
                FlightController controller = new FlightController();
                return controller.getFlights();
            }

            @Override
            protected void done() {
                try {
                    List<Flight> flight_list = get();
                    if (flight_list.isEmpty()){
                        showFlightText(flights, "no flights right now");
                    }
                    else {
                        StringBuilder text = new StringBuilder();
                        for (Flight flight: flight_list){
                            text.append(flight.getFlightId());
                            text.append("\n");
                            text.append(flight.getAircraft().getTailNumber());
                            text.append("\n");
                            text.append(flight.getFlightDesignator());
                            text.append("\n");
                            text.append(flight.getRoute());
                            text.append("\n");
                            text.append(flight.getAirlineCode());
                            text.append("\n");
                            text.append(flight.getAirlineName());
                            text.append("\n");
                            text.append(flight.getDepartureTime());
                            text.append("\n");
                            text.append(flight.getArrivalTime());
                            text.append("\n");
                            text.append(flight.getFare());
                            text.append("\n");
                            text.append(flight.getSeatCapacity());
                            text.append("\n");
                            text.append(flight.getAvailableSeats());
                            text.append("\n");
                            text.append(flight.isScheduled());
                            text.append("\n\n");
                        }
                        String individual_flight = text.toString();
                        showFlightText(flights, individual_flight);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showFlightText(flights, "flight search got interrupted");
                } catch (ExecutionException e) {
                    showFlightText(flights, "flight search had an error");
                    e.printStackTrace();
                }
            }
        }.execute();
    }

    private void showAircraft(JTextPane aircraft) {

        new SwingWorker<List<Aircraft>, Void>() {
            @Override
            protected List<Aircraft> doInBackground() throws java.sql.SQLException {
                AircraftController controller = new AircraftController();
                return controller.getAircraft();
            }

            @Override
            protected void done() {
                try {
                    List<Aircraft> aircraft_list = get();
                    if (aircraft_list.isEmpty()){
                        showAircraftText(aircraft, "No Aircraft Right Now");
                    }
                    else {
                        StringBuilder text = new StringBuilder();
                        for (Aircraft aircraft: aircraft_list){
                            text.append(aircraft.getTailNumber());
                            text.append("\n");
                            text.append(aircraft.getCarrierCode());
                            text.append("\n");
                            text.append(aircraft.getModelName());
                            text.append("\n\n");
                        }
                        String individual_flight = text.toString();
                        showFlightText(aircraft, individual_flight);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showAircraftText(aircraft,"Aircraft showing got interrupted."); //placeholder for now
                } catch (ExecutionException e) {
                    showAircraftText(aircraft,"Aircraft Error."); //placeholder for now
                    e.printStackTrace();
                }
            }
        }.execute();
    }

    private void showRoute(JTextPane route) {

        new SwingWorker<List<Route>, Void>() {
            @Override
            protected List<Route> doInBackground() throws java.sql.SQLException {
                RouteController controller = new RouteController();
                return controller.getRoutes();
            }

            @Override
            protected void done() {
                try {
                    List<Route> route_list = get();
                    if (route_list.isEmpty()){
                        showRouteText(route, "No Routes Right Now");
                    }
                    else {
                        StringBuilder text = new StringBuilder();
                        for (Route route: route_list){
                            text.append(route.getOrigin());
                            text.append("\n");
                            text.append(route.getDestination());
                            text.append("\n\n");
                        }
                        String individual_flight = text.toString();
                        showFlightText(route, individual_flight);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showRouteText(route,"Route showing got interrupted."); //placeholder for now
                } catch (ExecutionException e) {
                    showRouteText(route,"Route Error."); //placeholder for now
                    e.printStackTrace();
                }
            }
        }.execute();
    }

    private void addFlight() {

        FlightController flightController = new FlightController();

        int flightId = Integer.parseInt(flightIdField.getText());
        int seatCapacity = Integer.parseInt(seatCapacityField.getText());
        String flightDesignator = flightDesignatorField.getText();
        String tailNumber = tailNumberField.getText();
        String origin = originField.getText();
        String destination = destinationField.getText();
        Timestamp leavesAt = Timestamp.valueOf(leavesAtField.getText());
        Timestamp landsAt = Timestamp.valueOf(landsAtField.getText());
        BigDecimal fare = new BigDecimal(fareField.getText());
        boolean scheduled = Boolean.parseBoolean(scheduledField.getText());

        Aircraft aircraft = new Aircraft(tailNumber, null, null);

        Route route = new Route(origin, destination);

        try {
            flightController.addFlight(flightId, flightDesignator, aircraft,
                    route, leavesAt, landsAt, fare, seatCapacity, scheduled);;
            statusLabel.setText("flight added.");
        } catch (SQLException ex) {
            statusLabel.setText("Could not add flight.");
            ex.printStackTrace();
        }
    }

    private void removeFlight() {

        FlightController flightController = new FlightController();

        int flightId = Integer.parseInt(flightIdField.getText());


        try {
            flightController.removeFlight(flightId);
            statusLabel.setText("Flight removed.");
        } catch (SQLException ex) {
            statusLabel.setText("Could not remove flight.");
            ex.printStackTrace();
        }
    }

    private void addAircraft() {

        String tailNumber = tailNumberField.getText();
        String carrierCode = carrierCodeField.getText();
        String modelName = airplaneModelField.getText();
        try {
            aircraftController.addAircraft(tailNumber,carrierCode,modelName);
            statusLabel.setText("Airplane added.");
        } catch (SQLException ex) {
            statusLabel.setText("Could not add airplane.");
            ex.printStackTrace();
        }
    }


    private void removeAircraft() {

        String tailNumber = tailNumberField.getText();

        try {
            aircraftController.removeAircraft(tailNumber);
            statusLabel.setText("Airplane removed.");
        } catch (SQLException ex) {
            statusLabel.setText("Could not remove airplane.");
            ex.printStackTrace();
        }
    }

    private void addRoute() {

        String origin = originField.getText();
        String destination = destinationField.getText();
        try {
            routeController.addRoute(origin, destination);
            statusLabel.setText("Route added.");
        } catch (SQLException ex) {
            statusLabel.setText("Could not add Route.");
            ex.printStackTrace();
        }
    }


    private void removeRoute() {

        String origin = originField.getText();
        String destination = destinationField.getText();
        try {
            routeController.removeRoute(origin, destination);
            statusLabel.setText("Route added.");
        } catch (SQLException ex) {
            statusLabel.setText("Could not remove Route.");
            ex.printStackTrace();
        }
    }

    @Override
    public void mouseClicked(MouseEvent e) {}

    @Override
    public void mousePressed(MouseEvent e) {}

    @Override
    public void mouseReleased(MouseEvent e) {}

    @Override
    public void mouseEntered(MouseEvent e) {}

    @Override
    public void mouseExited(MouseEvent e) {}




    private JPanel centerButton(JButton button) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        row.add(button);
        return row;
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        if (event.getSource() == logoutButton) {
            LoginInterface login = new LoginInterface();
            login.SetupLoginUI();
            frame.dispose();
        } else {
            statusLabel.setText(event.getActionCommand() + " selected.");
        }
    }


    public static void main(String[] args){
        AdminInterface adminInterface = new AdminInterface();
        adminInterface.setupAdminUI();
    }
}




