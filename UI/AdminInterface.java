package UI;

import Business.Aircraft;
import Business.AircraftController;
import Business.Flight;
import Business.FlightController;
import Business.Route;
import Business.RouteController;
import Business.RouteController.AirportDetails;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;

public class AdminInterface {
    private final FlightController flightController = new FlightController();
    private final RouteController routeController = new RouteController();
    private final AircraftController aircraftController = new AircraftController();

    private static final DateTimeFormatter TABLE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final List<JButton> actions = new ArrayList<>();
    private final JTable results = new JTable();
    private final JLabel status = new JLabel(" ");
    private final JButton removeFlight = new JButton("Remove Flight");
    private JFrame frame;
    private JPanel resultsPanel;
    private List<Flight> displayedFlights = List.of();
    private boolean busy;

    public void setupAdminUI(String adminName) {
        frame = new JFrame("Admin Dashboard");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JLabel title = new JLabel("Admin Dashboard");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));
        JPanel identity = new JPanel(new BorderLayout(0, 4));
        identity.add(title, BorderLayout.NORTH);
        identity.add(new JLabel("Welcome, " + adminName), BorderLayout.SOUTH);

        JButton logout = new JButton("Log Out");
        logout.addActionListener(event -> {
            new LoginInterface().SetupLoginUI();
            frame.dispose();
        });
        JPanel header = new JPanel(new BorderLayout());
        header.add(identity, BorderLayout.WEST);
        header.add(row(logout), BorderLayout.EAST);

        removeFlight.addActionListener(event -> removeSelectedFlight());
        removeFlight.setEnabled(false);
        JPanel sections = new JPanel(new GridLayout(1, 3, 14, 0));
        sections.add(actionSection("Flights", button("View All Flights", this::showFlights),
                button("Add Flight", this::addFlight), removeFlight));
        sections.add(actionSection("Routes", button("View Routes", this::showRoutes),
                button("Add Route", this::addRoute)));
        sections.add(actionSection("Aircraft", button("View Aircraft", this::showAircraft),
                button("Add Aircraft", this::addAircraft)));

        results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        results.setFillsViewportHeight(true);
        results.setRowHeight(24);
        results.getSelectionModel().addListSelectionListener(event -> updateRemoveButton());
        resultsPanel = new JPanel(new BorderLayout());
        resultsPanel.setBorder(sectionBorder("Flights"));
        resultsPanel.add(new JScrollPane(results), BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.add(sections, BorderLayout.NORTH);
        body.add(resultsPanel, BorderLayout.CENTER);

        JPanel page = new JPanel(new BorderLayout(0, 18));
        page.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        page.add(header, BorderLayout.NORTH);
        page.add(body, BorderLayout.CENTER);
        page.add(status, BorderLayout.SOUTH);
        frame.setContentPane(page);
        frame.setMinimumSize(new Dimension(900, 500));
        frame.setSize(1100, 590);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        showFlights();
    }

    private void showFlights() { showFlights(""); }

    private void showFlights(String message) {
        run(flightController::getFlights, flights -> {
            Object[][] rows = flights.stream().map(flight -> new Object[]{
                    flight.getFlightId(), flight.getFlightDesignator(), flight.getRoute().getOrigin(),
                    flight.getRoute().getDestination(), flight.getAircraft().getTailNumber(),
                    formatTime(flight.getDepartureTime()), formatTime(flight.getArrivalTime()),
                    flight.getFare(), flight.getAvailableSeats() + " / " + flight.getSeatCapacity(),
                    flight.isScheduled() ? "Scheduled" : "Unscheduled"
            }).toArray(Object[][]::new);
            showRows("Flights", new String[]{"ID", "Flight", "From", "To", "Aircraft", "Departure (UTC)",
                    "Arrival (UTC)", "Fare (CAD)", "Open / Total", "Status"}, rows, flights, message);
            results.getColumnModel().getColumn(5).setPreferredWidth(125);
            results.getColumnModel().getColumn(6).setPreferredWidth(125);
        });
    }

    private void showRoutes() { showRoutes(""); }

    private void showRoutes(String message) {
        run(routeController::getRoutes, routes -> showRows("Routes", new String[]{"Origin", "Destination"},
                routes.stream().map(route -> new Object[]{route.getOrigin(), route.getDestination()})
                        .toArray(Object[][]::new), List.of(), message));
    }

    private void showAircraft() { showAircraft(""); }

    private void showAircraft(String message) {
        run(aircraftController::getAircraft, aircraft -> showRows("Aircraft",
                new String[]{"Tail Number", "Airline Code", "Model"},
                aircraft.stream().map(plane -> new Object[]{plane.getTailNumber(), plane.getCarrierCode(),
                        plane.getModelName()}).toArray(Object[][]::new), List.of(), message));
    }

    private void showRows(String title, String[] columns, Object[][] rows, List<Flight> flights, String message) {
        displayedFlights = List.of();
        results.setModel(new DefaultTableModel(rows, columns) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        });
        displayedFlights = flights;
        resultsPanel.setBorder(sectionBorder(title));
        String total = rows.length == 0 ? "No records to display." : rows.length + " record(s).";
        status.setText(message.isEmpty() ? total : message + "  " + total);
        updateRemoveButton();
    }

    private void addFlight() {
        run(() -> new FlightOptions(routeController.getRoutes(), aircraftController.getAircraft()), options -> {
            if (options.routes().isEmpty() || options.aircraft().isEmpty()) {
                info("Add a route and an aircraft before creating a flight.");
                return;
            }
            JTextField number = new JTextField(18);
            JComboBox<Route> route = choices(options.routes(), Route::toString);
            JComboBox<Aircraft> aircraft = choices(options.aircraft(),
                    plane -> plane.getTailNumber() + " · " + plane.getModelName());
            JTextField departure = new JTextField(18);
            JTextField arrival = new JTextField(18);
            JTextField fare = new JTextField(18);
            JTextField capacity = new JTextField(18);
            JCheckBox scheduled = new JCheckBox("Available for booking", true);

            JPanel form = form();
            form.add(new JLabel("Flight number"));
            form.add(number);
            form.add(new JLabel("Route"));
            form.add(route);
            form.add(new JLabel("Aircraft"));
            form.add(aircraft);
            form.add(new JLabel("Departure UTC (YYYY-MM-DD HH:MM)"));
            form.add(departure);
            form.add(new JLabel("Arrival UTC (YYYY-MM-DD HH:MM)"));
            form.add(arrival);
            form.add(new JLabel("Fare (CAD)"));
            form.add(fare);
            form.add(new JLabel("Seat capacity"));
            form.add(capacity);
            form.add(new JLabel("Status"));
            form.add(scheduled);

            while (confirmForm("Add Flight", form)) {
                try {
                    LocalDateTime leavesAt = parseTime(departure.getText());
                    LocalDateTime landsAt = parseTime(arrival.getText());
                    BigDecimal price = new BigDecimal(fare.getText().strip());
                    int seats = Integer.parseInt(capacity.getText().strip());
                    String designator = number.getText();
                    Route selectedRoute = route.getItemAt(route.getSelectedIndex());
                    Aircraft selectedAircraft = aircraft.getItemAt(aircraft.getSelectedIndex());
                    boolean isScheduled = scheduled.isSelected();
                    run(() -> flightController.addFlight(designator, selectedAircraft, selectedRoute,
                                    leavesAt, landsAt, price, seats, isScheduled),
                            id -> showFlights("Flight added (#" + id + ")."));
                    return;
                } catch (DateTimeParseException e) {
                    info("Enter valid departure and arrival times in YYYY-MM-DD HH:MM format.");
                } catch (NumberFormatException e) {
                    info("Enter a numeric fare and a whole number for seat capacity.");
                }
            }
        });
    }

    private void removeSelectedFlight() {
        int row = results.getSelectedRow();
        if (row < 0 || row >= displayedFlights.size()) return;
        Flight flight = displayedFlights.get(row);
        int answer = JOptionPane.showConfirmDialog(frame,
                "Remove " + flight.getFlightDesignator() + " (#" + flight.getFlightId() + ")?",
                "Remove Flight", JOptionPane.YES_NO_OPTION);
        if (answer == JOptionPane.YES_OPTION) {
            run(() -> flightController.removeFlight(flight.getFlightId()), count ->
                    showFlights(count == 1 ? "Flight removed." : "That flight was already removed."));
        }
    }

    private void addRoute() {
        run(routeController::getAirportCodes, codes -> {
            JComboBox<String> origin = airportCodeField(codes);
            JComboBox<String> destination = airportCodeField(codes);
            if (codes.size() > 1) destination.setSelectedIndex(1);

            JPanel fields = form();
            fields.add(new JLabel("Origin airport code"));
            fields.add(origin);
            fields.add(new JLabel("Destination airport code"));
            fields.add(destination);

            JPanel routeForm = new JPanel(new BorderLayout(0, 8));
            routeForm.add(new JLabel("Select an airport or type a new three-letter code."), BorderLayout.NORTH);
            routeForm.add(fields, BorderLayout.CENTER);

            while (confirmForm("Add Route", routeForm)) {
                String from = typedAirportCode(origin);
                String to = typedAirportCode(destination);
                if (!from.matches("[A-Z]{3}") || !to.matches("[A-Z]{3}") || from.equals(to)) {
                    info("Enter two different three-letter airport codes.");
                    continue;
                }

                List<AirportDetails> newAirports = new ArrayList<>();
                if (!codes.contains(from)) {
                    AirportDetails airport = askForAirport(from);
                    if (airport == null) continue;
                    newAirports.add(airport);
                }
                if (!codes.contains(to)) {
                    AirportDetails airport = askForAirport(to);
                    if (airport == null) continue;
                    newAirports.add(airport);
                }

                run(() -> routeController.addRoute(from, to, newAirports), count ->
                        showRoutes(count == 1 ? "Route added: " + from + " to " + to + "."
                                : "The route was not added."));
                return;
            }
        });
    }

    private JComboBox<String> airportCodeField(List<String> codes) {
        JComboBox<String> box = new JComboBox<>(codes.toArray(String[]::new));
        box.setEditable(true);
        box.setPrototypeDisplayValue("Airport code");
        return box;
    }

    private String typedAirportCode(JComboBox<String> box) {
        Object item = box.getEditor().getItem();
        return item == null ? "" : item.toString().strip().toUpperCase(Locale.ROOT);
    }

    private AirportDetails askForAirport(String code) {
        JTextField city = new JTextField(18);
        JTextField name = new JTextField(18);
        JPanel fields = form();
        fields.add(new JLabel("City"));
        fields.add(city);
        fields.add(new JLabel("Airport name"));
        fields.add(name);
        while (confirmForm("Add Airport " + code, fields)) {
            String airportCity = city.getText().strip();
            String airportName = name.getText().strip();
            if (!airportCity.isEmpty() && airportCity.length() <= 80
                    && !airportName.isEmpty() && airportName.length() <= 120) {
                return new AirportDetails(code, airportCity, airportName);
            }
            info("Enter the city (up to 80 characters) and airport name (up to 120 characters).");
        }
        return null;
    }

    private void addAircraft() {
        run(aircraftController::getCarrierCodes, codes -> {
            if (codes.isEmpty()) {
                info("Add an airline to the database before adding aircraft.");
                return;
            }
            JTextField tail = new JTextField(18);
            JComboBox<String> carrier = new JComboBox<>(codes.toArray(String[]::new));
            JTextField model = new JTextField(18);
            JPanel form = form();
            form.add(new JLabel("Tail number"));
            form.add(tail);
            form.add(new JLabel("Airline code"));
            form.add(carrier);
            form.add(new JLabel("Aircraft model"));
            form.add(model);
            if (confirmForm("Add Aircraft", form)) {
                String tailNumber = tail.getText();
                String carrierCode = carrier.getItemAt(carrier.getSelectedIndex());
                String modelName = model.getText();
                run(() -> aircraftController.addAircraft(tailNumber, carrierCode, modelName),
                        count -> showAircraft("Aircraft added."));
            }
        });
    }

    private <T> void run(Callable<T> task, Consumer<T> success) {
        setBusy(true);
        status.setText("Working…");
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); }
            @Override protected void done() {
                if (!frame.isDisplayable()) return;
                try {
                    T value = get();
                    setBusy(false);
                    status.setText(" ");
                    success.accept(value);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setBusy(false);
                    status.setText("Request interrupted.");
                } catch (ExecutionException e) {
                    setBusy(false);
                    status.setText("Request failed.");
                    JOptionPane.showMessageDialog(frame, e.getCause().getMessage(), "Admin Dashboard",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy) {
        this.busy = busy;
        actions.forEach(button -> button.setEnabled(!busy));
        updateRemoveButton();
    }

    private void updateRemoveButton() {
        int row = results.getSelectedRow();
        removeFlight.setEnabled(!busy && row >= 0 && row < displayedFlights.size());
    }

    private JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> action.run());
        actions.add(button);
        return button;
    }

    private JPanel actionSection(String title, JButton... buttons) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(sectionBorder(title));
        JPanel buttonsPanel = new JPanel(new GridLayout(0, 1, 0, 5));
        for (JButton button : buttons) buttonsPanel.add(button);
        panel.add(buttonsPanel, BorderLayout.NORTH);
        return panel;
    }

    private Border sectionBorder(String title) {
        return BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(8, 12, 10, 12));
    }

    private JPanel row(JButton... buttons) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        for (JButton button : buttons) panel.add(button);
        return panel;
    }

    private JPanel form() { return new JPanel(new GridLayout(0, 2, 8, 8)); }

    private boolean confirmForm(String title, JPanel form) {
        return JOptionPane.showConfirmDialog(frame, form, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    private void info(String message) { JOptionPane.showMessageDialog(frame, message); }

    private <T> JComboBox<T> choices(List<T> values, Function<T, String> display) {
        JComboBox<T> box = new JComboBox<>();
        values.forEach(box::addItem);
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        box.setRenderer((list, value, index, selected, focused) -> renderer.getListCellRendererComponent(
                list, value == null ? "" : display.apply(value), index, selected, focused));
        return box;
    }

    private static LocalDateTime parseTime(String value) {
        return LocalDateTime.parse(value.strip().replace(' ', 'T'));
    }

    private static String formatTime(LocalDateTime time) {
        return time.format(TABLE_TIME);
    }

    private record FlightOptions(List<Route> routes, List<Aircraft> aircraft) {}
}
