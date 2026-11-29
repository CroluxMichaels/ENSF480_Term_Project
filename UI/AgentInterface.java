package UI;

import Data.DatabaseConnection;
import Data.DatabaseConnection.AgentProfile;
import Data.DatabaseConnection.AgentTrip;
import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

public class AgentInterface {
    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private JFrame frame;
    private final JComboBox<String> customers = new JComboBox<>();
    private final JComboBox<AgentTrip> trips = new JComboBox<>();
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
        customers.setEnabled(false);
        displayTrip();
        trips.addActionListener(e -> displayTrip());
        payment.addActionListener(e -> showPayment());
        frame.add(new JScrollPane(page));
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(900, 570);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        run(() -> db.getAgentName(agent), name -> agentId.setText("Welcome, " + name));
        customers.addActionListener(e -> {
            if (customers.isEnabled() && customers.getSelectedItem() != null) loadCustomer();
        });
        searchCustomer.addActionListener(e -> findCustomer());
        lookup.addActionListener(e -> { if (searchCustomer.isEnabled()) findCustomer(); });
        preference.addActionListener(e -> {
            String customer = (String) customers.getSelectedItem();
            boolean enabled = news.isSelected();
            lockCustomer();
            run(() -> { db.setCustomerNews(agent, customer, enabled); return enabled; },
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

    private record CustomerData(AgentProfile profile, List<AgentTrip> trips) {}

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
        run(() -> db.findAssignedCustomers(agent, term), names -> {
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
        String name = (String) customers.getSelectedItem();
        lockCustomer();
        trips.removeAllItems();
        first.setText(""); last.setText(""); email.setText(""); phone.setText("");
        news.setSelected(false); saved.setText(""); details.setText("Loading customer…");
        run(() -> new CustomerData(db.getAgentProfile(agent, name), db.getAgentTrips(agent, name)), data -> {
            AgentProfile p = data.profile();
            first.setText(p.first()); last.setText(p.last()); email.setText(p.email());
            phone.setText(p.phone()); news.setSelected(p.news());
            saved.setText(p.savedTrip() == null ? "No saved template." : "Saved template: " + p.savedTrip());
            data.trips().forEach(trips::addItem);
            for (AgentTrip t : data.trips()) if (t.id()==newestBooking) trips.setSelectedItem(t);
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
        AgentTrip trip = (AgentTrip) trips.getSelectedItem();
        payment.setEnabled(trip != null && !trip.cancelled() && !trip.paid());
        phone.setEnabled(trip != null && !trip.cancelled());

        details.setText(trip == null ? "No booking selected." : "<html>Departure: " + trip.origin()
                + " &nbsp; " + trip.departure() + " UTC<br>Arrival: " + trip.destination()
                + " &nbsp; " + trip.arrival() + " UTC<br>Seat: " + trip.seat() + "</html>");
    }

    private void saveTemplate() {
        AgentTrip trip = (AgentTrip) trips.getSelectedItem();
        String customer = (String) customers.getSelectedItem(), number = phone.getText().trim();
        boolean preference = news.isSelected();
        lockCustomer();
        run(() -> { db.saveAgentTemplate(agent, customer, trip.id(), number, preference); return trip; },
                t -> {
                    newestBooking = t.id();
                    message("Template saved for booking #" + t.id() + ".");
                },
                this::loadCustomer);
    }

    private java.util.function.BiConsumer<String, AgentTrip> paymentHandler;

    public void setPaymentHandler(java.util.function.BiConsumer<String, AgentTrip> handler) {
        paymentHandler = handler;
    }

    private void showPayment() {
        AgentTrip t = (AgentTrip) trips.getSelectedItem();
        if (paymentHandler != null) {
            paymentHandler.accept((String) customers.getSelectedItem(), t);
            return;
        }
        JOptionPane.showMessageDialog(frame, "Customer: " + customers.getSelectedItem()
                        + "\nBooking #" + t.id() + "   " + t.flight() + "\nBooked fare: CAD " + t.fare()
                        + "\nStatus: " + (t.paid() ? "Paid" : "No approved payment"),
                "Payment handoff · awaiting payment screen", JOptionPane.PLAIN_MESSAGE);
    }

    private void showSchedule() {
        String customer = (String) customers.getSelectedItem();
        JDialog dialog = new JDialog(frame, "Manage Booking · " + customer, true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 5));
        JTextField date = field(form, "Departure date (YYYY-MM-DD, UTC)");
        JTextField origin = field(form, "From airport"), destination = field(form, "To airport");
        JTextField plane = field(form, "Airplane code (optional)"), flight = field(form, "Flight number (optional)");
        JButton search = new JButton("Search Flights"), back = new JButton("Back");
        DefaultListModel<DatabaseConnection.FlightChoice> model = new DefaultListModel<>();
        JList<DatabaseConnection.FlightChoice> result = new JList<>(model);
        result.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        result.setVisibleRowCount(6);
        JButton template = new JButton("Save as Template");
        AgentTrip activeBooking = (AgentTrip) trips.getSelectedItem();
        template.setEnabled(activeBooking != null && !activeBooking.cancelled());
        if (activeBooking != null) {
            template.setToolTipText("Save reservation #" + activeBooking.id() + " as a template");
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
            String day = date.getText().trim();
            try { LocalDate.parse(day); }
            catch (DateTimeParseException ex) { message("Use a departure date such as 2027-02-08."); return; }
            String from = origin.getText().trim(), to = destination.getText().trim();
            String tail = plane.getText().trim(), code = flight.getText().trim();
            search.setEnabled(false); model.clear(); status.setText("Searching…");
            run(() -> db.findBookableFlights(from,to,day,tail,code), matches -> {
                matches.forEach(model::addElement);
                status.setText(matches.isEmpty() ? "No matching flights." : "Select a flight to choose a seat.");
            }, () -> { search.setEnabled(true);
                if ("Searching…".equals(status.getText())) status.setText("Unable to load flights."); });
        });
        reserve.addActionListener(e -> {
            DatabaseConnection.FlightChoice selected = result.getSelectedValue();
            reserve.setEnabled(false); search.setEnabled(false); result.setEnabled(false); back.setEnabled(false);
            template.setEnabled(false);
            dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
            run(() -> db.getFreeSeats(selected.id()), seats -> {
                if (seats.isEmpty()) { message("This flight has no available seats."); return; }
                Integer seat = (Integer) JOptionPane.showInputDialog(dialog,
                        "Book for " + customer + "\n" + selected + "\nSelect a seat and press OK to book.",
                        "Confirm booking", JOptionPane.QUESTION_MESSAGE,null,seats.toArray(),seats.get(0));
                if (seat==null) return;
                dialog.dispose();
                lockCustomer();
                run(() -> db.bookForCustomer(agent,customer,selected,seat), id -> {
                    newestBooking=id;
                    message("Booking #" + id + " saved. Select Proceed to Payment when ready.");
                }, this::loadCustomer);
            }, () -> {
                reserve.setEnabled(result.getSelectedValue()!=null); search.setEnabled(true);
                result.setEnabled(true); back.setEnabled(true);
                template.setEnabled(activeBooking != null && !activeBooking.cancelled());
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



