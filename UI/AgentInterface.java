package UI;

import Business.Booking;
import Business.BookingController;
import Business.CustomerController;
import Business.CustomerController.AgentProfile;
import Business.CustomerController.CustomerMatch;
import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

public class AgentInterface {
    private final CustomerController customerController = new CustomerController();
    private final BookingController bookingController = new BookingController();
    private JFrame frame;
    private final JComboBox<CustomerMatch> customers = new JComboBox<>();
    private final DefaultListModel<Booking> reservations = new DefaultListModel<>();
    private final JList<Booking> trips = new JList<>(reservations);
    private final JLabel first = new JLabel(), last = new JLabel(), email = new JLabel();
    private final JLabel agentId = new JLabel(), details = new JLabel();
    private final JCheckBox news = new JCheckBox("Receive promotions");
    private final JButton payment = new JButton("Proceed to Payment");
    private final JButton create = new JButton("Create Booking");
    private final JButton edit = new JButton("Edit Profile");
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
        trips.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        trips.setVisibleRowCount(6);
        trips.setCellRenderer(renderer((Booking booking) -> "#" + booking.getId() + "   "
                + booking.getFlightDesignator() + "   " + booking.getRoute().getOrigin()
                + " → " + booking.getRoute().getDestination() + "   ·   " + reservationStatus(booking)));
        customers.setEnabled(false);
        displayTrip();
        trips.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) displayTrip();
        });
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

        manage.addActionListener(e -> manageReservation());
        create.addActionListener(e -> bookingActions(frame).chooseFlight(null, this::refreshBooking));
        edit.addActionListener(e -> profileForm(false));
        JButton newProfile = new JButton("Add Customer");
        newProfile.addActionListener(e -> profileForm(true));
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
        customer.add(row(searchCustomer, newProfile, edit));
        customer.add(labeled("Matches", customers));
        customer.add(labeled("First name", first));
        customer.add(labeled("Family name", last));
        customer.add(labeled("Email", email));

        JPanel booking = section("Reservations");
        trips.getAccessibleContext().setAccessibleName("Reservations");
        JScrollPane reservationList = new JScrollPane(trips);
        reservationList.setAlignmentX(Component.LEFT_ALIGNMENT);
        reservationList.setPreferredSize(new Dimension(390, 132));
        booking.add(reservationList);
        booking.add(details);
        booking.add(row(create, manage, payment));

        JPanel columns = new JPanel(new GridLayout(1, 2, 16, 0));
        columns.add(customer);
        columns.add(booking);
        JPanel preferences = section("Customer preferences");
        preferences.add(row(news, preference));

        JPanel sections = new JPanel(new BorderLayout(0, 14));
        sections.add(columns, BorderLayout.NORTH);
        sections.add(preferences, BorderLayout.SOUTH);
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
        create.setEnabled(false);
        edit.setEnabled(false);
        manage.setEnabled(false);
        news.setEnabled(false);
        preference.setEnabled(false);
        payment.setEnabled(false);
    }

    private void findCustomer() {
        String term = lookup.getText().trim();
        if (term.isEmpty()) { message("Enter a first name, family name, username or email."); return; }
        lockCustomer();
        customers.removeAllItems(); reservations.clear();
        first.setText(""); last.setText(""); email.setText("");
        news.setSelected(false); details.setText("Searching…");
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
        reservations.clear();
        first.setText(""); last.setText(""); email.setText("");
        news.setSelected(false); details.setText("Loading customer…");
        run(() -> new CustomerData(customerController.getAgentProfile(agent, name), bookingController.getAgentTrips(agent, name)), data -> {
            AgentProfile p = data.profile();
            first.setText(p.first()); last.setText(p.last()); email.setText(p.email());
            news.setSelected(p.news());
            data.trips().forEach(reservations::addElement);
            for (Booking booking : data.trips()) {
                if (booking.getId() == newestBooking) {
                    trips.setSelectedValue(booking, true);
                    break;
                }
            }
            newestBooking = 0;
            trips.setEnabled(!data.trips().isEmpty());
            create.setEnabled(true);
            edit.setEnabled(true);
            news.setEnabled(true);
            preference.setEnabled(true);
            displayTrip();
            if (reservations.isEmpty()) {
                details.setText("This customer has no reservations.");
            }
        }, () -> {
            customers.setEnabled(true);
            searchCustomer.setEnabled(true);
            if ("Loading customer…".equals(details.getText())) details.setText("Unable to load customer.");
        });
    }

    private String reservationStatus(Booking booking) {
        if (booking.getCancelledAt() != null) {
            return "Cancelled";
        }
        return booking.getPaid() ? "Paid" : "Unpaid";
    }

    private void displayTrip() {
        Booking trip = trips.getSelectedValue();
        boolean manageable = trips.isEnabled() && BookingManagement.isUnpaid(trip);
        manage.setEnabled(trips.isEnabled() && BookingManagement.canCancel(trip));
        payment.setEnabled(manageable);

        details.setText(trip == null ? "Select a reservation to view its details." : "<html>"
                + reservationStatus(trip) + "<br>Departure: " + trip.getRoute().getOrigin()
                + " &nbsp; " + trip.getDepartureTime() + " UTC<br>Arrival: " + trip.getRoute().getDestination()
                + " &nbsp; " + trip.getArrivalTime() + " UTC<br>Seat: " + trip.getAssignedSeat()
                + " &nbsp; · &nbsp; Fare: CAD " + trip.getBookedFare().toPlainString() + "</html>");
    }

    private BookingManagement bookingActions(Window owner) {
        return new BookingManagement(owner, agent, ((CustomerMatch) customers.getSelectedItem()).username());
    }

    private void refreshBooking(int id) {
        newestBooking = id;
        loadCustomer();
    }

    private void showPayment() {
        Booking booking = trips.getSelectedValue();
        bookingActions(frame).pay(booking, () -> refreshBooking(booking.getId()));
    }

    private void manageReservation() {
        Booking booking = trips.getSelectedValue();
        if (!BookingManagement.canCancel(booking)) return;
        String[] options = {"Modify Booking", "Cancel Booking", "Back"};
        int choice = JOptionPane.showOptionDialog(frame, "Reservation #" + booking.getId(),
                "Manage Existing Booking", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, options, options[0]);
        if (choice < 0) return;
        switch (options[choice]) {
            case "Modify Booking" -> bookingActions(frame).chooseFlight(booking, this::refreshBooking);
            case "Cancel Booking" -> bookingActions(frame).cancel(booking, () -> refreshBooking(booking.getId()));

        }
    }

    private void profileForm(boolean creating) {
        CustomerMatch selected = (CustomerMatch) customers.getSelectedItem();
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
        JTextField givenName = new JTextField(creating ? "" : first.getText(), 16);
        JTextField familyName = new JTextField(creating ? "" : last.getText(), 16);
        JTextField emailAddress = new JTextField(creating ? "" : email.getText(), 16);
        form.add(new JLabel("First name")); form.add(givenName);
        form.add(new JLabel("Family name")); form.add(familyName);
        form.add(new JLabel("Email")); form.add(emailAddress);
        JTextField login = new JTextField(16);
        JPasswordField password = new JPasswordField(16);
        if (creating) {
            form.add(new JLabel("Username")); form.add(login);
            form.add(new JLabel("Password")); form.add(password);
        }
        JCheckBox receivesNews = new JCheckBox("Receive promotions", !creating && news.isSelected());
        form.add(new JLabel("Preferences")); form.add(receivesNews);
        if (JOptionPane.showConfirmDialog(frame, form, creating ? "Add Customer" : "Edit Customer Profile",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        String username = creating ? login.getText().trim() : selected.username();
        String given = givenName.getText().trim(), family = familyName.getText().trim();
        String address = emailAddress.getText().trim();
        char[] secret = password.getPassword();
        String loginPassword = new String(secret);
        java.util.Arrays.fill(secret, (char) 0);
        password.setText("");
        boolean wantsNews = receivesNews.isSelected();
        BookingManagement.run(frame, () -> {
            if (creating) {
                customerController.createProfile(agent, username, given, family, address, loginPassword, wantsNews);
            } else {
                customerController.editProfile(agent, username, given, family, address, wantsNews);
            }
            return new CustomerMatch(username, given, family);
        }, match -> {
            customers.setEnabled(false);
            if (creating) {
                customers.removeAllItems();
                lookup.setText(username);
            } else {
                int index = customers.getSelectedIndex();
                customers.insertItemAt(match, index);
                customers.removeItemAt(index + 1);
            }
            if (creating) customers.addItem(match);
            customers.setSelectedItem(match);
            loadCustomer();
        });
    }

    private <T> ListCellRenderer<T> renderer(java.util.function.Function<T, String> format) {
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        return (list, value, index, selected, focused) -> renderer.getListCellRendererComponent(
                list, value == null ? "" : format.apply(value), index, selected, focused);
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






