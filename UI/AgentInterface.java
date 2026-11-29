package UI;

import Business.Booking;
import Business.BookingController;
import Business.CustomerController;
import Business.CustomerController.AgentProfile;
import Business.CustomerController.CustomerMatch;
import Business.CustomerController.SavedTrip;
import Business.Flight;
import Business.FlightController;
import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

public class AgentInterface {
    private final CustomerController customerController = new CustomerController();
    private final BookingController bookingController = new BookingController();
    private final FlightController flightController = new FlightController();
    private JFrame frame;
    private final JComboBox<CustomerMatch> customers = new JComboBox<>();
    private final JComboBox<Booking> trips = new JComboBox<>();
    private final JLabel first = new JLabel(), last = new JLabel(), email = new JLabel();
    private final JLabel agentId = new JLabel(), saved = new JLabel(), details = new JLabel();
    private final JTextField phone = new JTextField(15);
    private final JCheckBox news = new JCheckBox("Receive promotions");
    private final JButton payment = new JButton("Proceed to Payment");
    private final JButton manage = new JButton("Manage Booking");
    private final JButton searchCustomer = new JButton("Find Customer");
    private final JButton preference = new JButton("Save Preference");
    private final JTextField lookup = new JTextField(20);
    private String agent;
    private int newestBooking;

    public void setupAgentUI(String username) {
        agent = username;
        frame = new JFrame("Agent Dashboard");
        JPanel page = buildDashboard();
        customers.setRenderer(renderer((CustomerMatch c) -> c.firstName() + " " + c.familyName()
                + " (" + c.username() + ")"));
        trips.setRenderer(renderer((Booking b) -> "#" + b.getId() + "   " + b.getFlightDesignator()
                + "   " + b.getRoute().getOrigin() + " → " + b.getRoute().getDestination()
                + (b.getCancelledAt() == null ? "" : "  (cancelled)")));
        customers.setEnabled(false);
        displayTrip();
        trips.addActionListener(e -> displayTrip());
        payment.addActionListener(e -> showPayment());
        frame.add(new JScrollPane(page));
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(900, 570);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        run(() -> customerController.getAgentName(agent), name -> agentId.setText("Welcome, " + name));
        customers.addActionListener(e -> {
            if (customers.isEnabled() && customers.getSelectedItem() != null) loadCustomer();
        });
        searchCustomer.addActionListener(e -> findCustomer());
        lookup.addActionListener(e -> { if (searchCustomer.isEnabled()) findCustomer(); });
        preference.addActionListener(e -> {
            String customer = ((CustomerMatch) customers.getSelectedItem()).username();
            boolean enabled = news.isSelected();
            lockCustomer();
            run(() -> { customerController.setCustomerNews(agent, customer, enabled); return enabled; },
                    value -> message("Notification preference saved."), this::loadCustomer);
        });
        lockCustomer();
        searchCustomer.setEnabled(true);
        details.setText("Find a customer to view their reservations.");
    }

    private JPanel buildDashboard() {
        JPanel page = new JPanel(new BorderLayout(0, 22));
        page.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        JLabel title = new JLabel("Agent Dashboard");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));
        agentId.setText("Welcome, " + agent);
        JPanel identity = new JPanel(new BorderLayout(0, 4));
        identity.add(title, BorderLayout.NORTH);
        identity.add(agentId, BorderLayout.SOUTH);

        manage.addActionListener(e -> showSchedule());
        JButton logout = new JButton("Log Out");
        logout.addActionListener(e -> {
            new LoginInterface().SetupLoginUI();
            frame.dispose();
        });
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.add(identity, BorderLayout.WEST);
        header.add(row(logout), BorderLayout.EAST);
        page.add(header, BorderLayout.NORTH);

        JPanel customer = section("Customer");
        customer.add(labeled("Name or email", lookup));
        customer.add(row(searchCustomer));
        customer.add(labeled("Matches", customers));
        customer.add(labeled("First name", first));
        customer.add(labeled("Family name", last));
        customer.add(labeled("Email", email));
        customer.add(labeled("Phone", phone));

        JPanel booking = section("Booking");
        booking.add(labeled("Reservation", trips));
        booking.add(details);
        booking.add(row(manage, payment));

        JPanel columns = new JPanel(new GridLayout(1, 2, 16, 0));
        columns.add(customer);
        columns.add(booking);
        JPanel template = section("Customer profile");
        template.add(saved);
        template.add(row(news, preference));

        JPanel sections = new JPanel(new BorderLayout(0, 14));
        sections.add(columns, BorderLayout.NORTH);
        sections.add(template, BorderLayout.SOUTH);
        JPanel body = new JPanel(new BorderLayout());
        body.add(sections, BorderLayout.NORTH);
        page.add(body, BorderLayout.CENTER);
        return page;
    }

    private JPanel section(String title) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(8, 12, 10, 12)));
        return panel;
    }

    private JPanel labeled(String caption, JComponent value) {
        JLabel label = new JLabel(caption);
        label.setLabelFor(value);
        label.setPreferredSize(new Dimension(114, label.getPreferredSize().height));
        JPanel line = new JPanel(new BorderLayout(8, 0));
        line.setAlignmentX(Component.LEFT_ALIGNMENT);
        line.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        line.add(label, BorderLayout.WEST);
        line.add(value, BorderLayout.CENTER);
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, line.getPreferredSize().height));
        return line;
    }

    private JPanel row(Component... items) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 4));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (Component item : items) row.add(item);
        return row;
    }

    private record CustomerData(AgentProfile profile, List<Booking> trips) {}

    private void lockCustomer() {
        customers.setEnabled(false);
        searchCustomer.setEnabled(false);
        trips.setEnabled(false);
        manage.setEnabled(false);
        phone.setEnabled(false);
        news.setEnabled(false);
        preference.setEnabled(false);
        payment.setEnabled(false);
    }

    private void findCustomer() {
        String term = lookup.getText().trim();
        if (term.isEmpty()) { message("Enter a first name, family name, username or email."); return; }
        lockCustomer();
        customers.removeAllItems(); trips.removeAllItems();
        first.setText(""); last.setText(""); email.setText(""); phone.setText("");
        saved.setText(""); news.setSelected(false); details.setText("Searching…");
        run(() -> customerController.findAssignedCustomers(agent, term), names -> {
            names.forEach(customers::addItem);
            if (names.isEmpty()) details.setText("No assigned customers match your search.");
            else loadCustomer();
        }, () -> {
            if (customers.getItemCount()==0) {
                searchCustomer.setEnabled(true);
                if ("Searching…".equals(details.getText())) details.setText("Customer lookup failed.");
            }
        });
    }

    private void loadCustomer() {
        String name = ((CustomerMatch) customers.getSelectedItem()).username();
        lockCustomer();
        trips.removeAllItems();
        first.setText(""); last.setText(""); email.setText(""); phone.setText("");
        news.setSelected(false); saved.setText(""); details.setText("Loading customer…");
        run(() -> new CustomerData(customerController.getAgentProfile(agent, name), bookingController.getAgentTrips(agent, name)), data -> {
            AgentProfile p = data.profile();
            first.setText(p.first()); last.setText(p.last()); email.setText(p.email());
            phone.setText(p.phone()); news.setSelected(p.news());
            SavedTrip template = p.savedTrip();
            saved.setText(template == null ? "No saved template." : "Saved template: "
                    + template.route().getOrigin() + " → " + template.route().getDestination()
                    + "   " + template.departure() + " – " + template.arrival()
                    + "   Seat " + template.seat());
            data.trips().forEach(trips::addItem);
            for (Booking t : data.trips()) if (t.getId()==newestBooking) trips.setSelectedItem(t);
            newestBooking = 0;
            trips.setEnabled(!data.trips().isEmpty());
            manage.setEnabled(true); news.setEnabled(true); preference.setEnabled(true);
            displayTrip();
        }, () -> {
            customers.setEnabled(true);
            searchCustomer.setEnabled(true);
            if ("Loading customer…".equals(details.getText())) details.setText("Unable to load customer.");
        });
    }

    private void displayTrip() {
        Booking trip = (Booking) trips.getSelectedItem();
        payment.setEnabled(trip != null && trip.getCancelledAt() == null && !trip.getPaid());
        phone.setEnabled(trip != null && trip.getCancelledAt() == null);

        details.setText(trip == null ? "No booking selected." : "<html>Departure: " + trip.getRoute().getOrigin()
                + " &nbsp; " + trip.getDepartureTime() + " UTC<br>Arrival: " + trip.getRoute().getDestination()
                + " &nbsp; " + trip.getArrivalTime() + " UTC<br>Seat: " + trip.getAssignedSeat() + "</html>");
    }

    private void saveTemplate() {
        Booking trip = (Booking) trips.getSelectedItem();
        String customer = ((CustomerMatch) customers.getSelectedItem()).username(), number = phone.getText().trim();
        boolean preference = news.isSelected();
        lockCustomer();
        run(() -> { bookingController.saveAgentTemplate(agent, customer, trip.getId(), number, preference); return trip; },
                t -> {
                    newestBooking = t.getId();
                    message("Template saved for booking #" + t.getId() + ".");
                },
                this::loadCustomer);
    }

    private java.util.function.BiConsumer<String, Booking> paymentHandler;

    public void setPaymentHandler(java.util.function.BiConsumer<String, Booking> handler) {
        paymentHandler = handler;
    }

    private void showPayment() {
        Booking t = (Booking) trips.getSelectedItem();
        if (paymentHandler != null) {
            paymentHandler.accept(((CustomerMatch) customers.getSelectedItem()).username(), t);
            return;
        }
        JOptionPane.showMessageDialog(frame, "Customer: " + customers.getSelectedItem()
                        + "\nBooking #" + t.getId() + "   " + t.getFlightDesignator() + "\nBooked fare: CAD " + t.getBookedFare()
                        + "\nStatus: " + (t.getPaid() ? "Paid" : "No approved payment"),
                "Payment handoff · awaiting payment screen", JOptionPane.PLAIN_MESSAGE);
    }

    private void showSchedule() {
        String customer = ((CustomerMatch) customers.getSelectedItem()).username();
        JDialog dialog = new JDialog(frame, "Manage Booking · " + customer, true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 5));
        JTextField date = field(form, "Departure date (YYYY-MM-DD, UTC)");
        JTextField origin = field(form, "From airport"), destination = field(form, "To airport");
        JTextField plane = field(form, "Airplane code (optional)"), flight = field(form, "Flight number (optional)");
        JButton search = new JButton("Search Flights"), back = new JButton("Back");
        DefaultListModel<Flight> model = new DefaultListModel<>();
        JList<Flight> result = new JList<>(model);
        result.setCellRenderer(renderer(this::flightSummary));
        result.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        result.setVisibleRowCount(6);
        JButton template = new JButton("Save as Template");
        Booking activeBooking = (Booking) trips.getSelectedItem();
        template.setEnabled(activeBooking != null && activeBooking.getCancelledAt() == null);
        if (activeBooking != null) {
            template.setToolTipText("Save reservation #" + activeBooking.getId() + " as a template");
        }
        template.addActionListener(e -> {
            if (phone.getText().trim().length() > 32) {
                message("Enter a phone number of at most 32 characters.");
                return;
            }
            dialog.dispose();
            saveTemplate();
        });
        JButton reserve = new JButton("Choose Seat");
        reserve.setEnabled(false);
        JLabel status = new JLabel("Enter a departure date to find flights.");
        result.addListSelectionListener(e -> reserve.setEnabled(result.getSelectedValue()!=null));
        search.addActionListener(e -> {
            LocalDate day;
            try { day = LocalDate.parse(date.getText().trim()); }
            catch (DateTimeParseException ex) { message("Use a departure date such as 2027-02-08."); return; }
            String from = origin.getText().trim(), to = destination.getText().trim();
            String tail = plane.getText().trim(), code = flight.getText().trim();
            search.setEnabled(false); model.clear(); status.setText("Searching…");
            run(() -> flightController.findBookableFlights(from,to,day,tail,code), matches -> {
                matches.forEach(model::addElement);
                status.setText(matches.isEmpty() ? "No matching flights." : "Select a flight to choose a seat.");
            }, () -> { search.setEnabled(true);
                if ("Searching…".equals(status.getText())) status.setText("Unable to load flights."); });
        });
        reserve.addActionListener(e -> {
            Flight selected = result.getSelectedValue();
            reserve.setEnabled(false); search.setEnabled(false); result.setEnabled(false); back.setEnabled(false);
            template.setEnabled(false);
            dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
            run(() -> bookingController.getFreeSeats(selected.getFlightId()), seats -> {
                if (seats.isEmpty()) { message("This flight has no available seats."); return; }
                Integer seat = (Integer) JOptionPane.showInputDialog(dialog,
                        "Book for " + customer + "\n" + flightSummary(selected) + "\nSelect a seat and press OK to book.",
                        "Confirm booking", JOptionPane.QUESTION_MESSAGE,null,seats.toArray(),seats.get(0));
                if (seat==null) return;
                dialog.dispose();
                lockCustomer();
                run(() -> bookingController.bookForCustomer(agent,customer,selected,seat), id -> {
                    newestBooking=id;
                    message("Booking #" + id + " saved. Select Proceed to Payment when ready.");
                }, this::loadCustomer);
            }, () -> {
                reserve.setEnabled(result.getSelectedValue()!=null); search.setEnabled(true);
                result.setEnabled(true); back.setEnabled(true);
                template.setEnabled(activeBooking != null && activeBooking.getCancelledAt() == null);
                dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
            });
        });
        back.addActionListener(e -> dialog.dispose());
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 18, 12, 18));
        panel.add(form, BorderLayout.NORTH); panel.add(new JScrollPane(result), BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(status, BorderLayout.NORTH);
        footer.add(row(search, reserve, template, back), BorderLayout.SOUTH);
        panel.add(footer, BorderLayout.SOUTH);
        dialog.add(panel); dialog.getRootPane().setDefaultButton(search);
        dialog.pack(); dialog.setLocationRelativeTo(frame); dialog.setVisible(true);
    }

    private String flightSummary(Flight flight) {
        return flight.getFlightDesignator() + "   " + flight.getRoute().getOrigin()
                + " → " + flight.getRoute().getDestination() + "  |  " + flight.getDepartureTime()
                + " – " + flight.getArrivalTime() + " UTC  |  CAD " + flight.getFare()
                + "  |  " + flight.getAircraft().getTailNumber();
    }

    private <T> ListCellRenderer<T> renderer(java.util.function.Function<T, String> format) {
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        return (list, value, index, selected, focused) -> renderer.getListCellRendererComponent(
                list, value == null ? "" : format.apply(value), index, selected, focused);
    }

    private JTextField field(JPanel panel, String caption) {
        JTextField input = new JTextField(16);
        JLabel label = new JLabel(caption); label.setLabelFor(input);
        panel.add(label); panel.add(input); return input;
    }

    private void message(String text) { JOptionPane.showMessageDialog(frame, text); }

    private <T> void run(Callable<T> task, Consumer<T> success) {
        run(task, success, () -> {});
    }

    private <T> void run(Callable<T> task, Consumer<T> success, Runnable finished) {
        new SwingWorker<T, Void>() {
            protected T doInBackground() throws Exception { return task.call(); }
            protected void done() {
                if (!frame.isDisplayable()) return;
                try { success.accept(get()); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                catch (ExecutionException e) { message("Database request failed: " + e.getCause().getMessage()); }
                finally { finished.run(); }
            }
        }.execute();
    }
}






