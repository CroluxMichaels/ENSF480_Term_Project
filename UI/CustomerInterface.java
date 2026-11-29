package UI;

import Business.*;
import Data.DatabaseConnection;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class CustomerInterface implements ActionListener {
    private JFrame frame;
    private JButton logoutButton;
    private JLabel statusLabel;
    private JButton searchButton;
    private JButton bookingsButton;
    private String username;

    public void setupCustomerUI(String username) {
        frame = new JFrame("Customer Menu");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        this.username = username;

        JLabel welcomeLabel = new JLabel("Welcome, " + username, SwingConstants.CENTER);
        welcomeLabel.setFont(welcomeLabel.getFont().deriveFont(Font.BOLD, 30f));
        searchButton = new JButton("Search Flights");
        bookingsButton = new JButton("My Bookings");
        logoutButton = new JButton("Log Out");
        statusLabel = new JLabel(" ", SwingConstants.CENTER);

        searchButton.addActionListener(this);
        bookingsButton.addActionListener(event -> showBookings(username));
        logoutButton.addActionListener(this);

        JPanel panel = new JPanel(new GridLayout(5, 1, 0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(24, 36, 24, 36));
        panel.add(welcomeLabel);
        panel.add(centerButton(searchButton));
        panel.add(centerButton(bookingsButton));
        panel.add(centerButton(logoutButton));
        panel.add(statusLabel);

        // Center the menu at its preferred size when the window grows.
        JPanel background = new JPanel(new GridBagLayout());
        JPanel menu = new JPanel(new BorderLayout());
        menu.add(panel, BorderLayout.NORTH);

        JTextPane promotions = new JTextPane();
        showPromotionText(promotions, "Loading promotions…");
        promotions.setEditable(false);
        promotions.setFont(statusLabel.getFont());
        promotions.setMargin(new Insets(6, 10, 6, 10));
        JScrollPane offersBox = new JScrollPane(promotions);
        offersBox.setPreferredSize(new Dimension(380, 120));
        Color promotionBackground = new Color(220, 238, 252);
        promotions.setBackground(promotionBackground);
        offersBox.getViewport().setBackground(promotionBackground);
        offersBox.setBorder(BorderFactory.createLineBorder(UIManager.getColor("controlShadow")));

        JLabel heading = new JLabel("Current promotions");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 16f));
        JPanel promotionsPanel = new JPanel(new BorderLayout(0, 6));
        promotionsPanel.add(heading, BorderLayout.NORTH);
        promotionsPanel.add(offersBox, BorderLayout.CENTER);
        menu.add(promotionsPanel, BorderLayout.SOUTH);
        background.add(menu);
        frame.add(background);
        frame.setMinimumSize(new Dimension(800, 800));
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        loadPromotions(promotions);
    }

    private void showPromotionText(JTextPane promotions, String text) {
        promotions.setText(text);
        SimpleAttributeSet alignment = new SimpleAttributeSet();
        StyleConstants.setAlignment(alignment, StyleConstants.ALIGN_CENTER);
        promotions.getStyledDocument().setParagraphAttributes(0, text.length(), alignment, false);
        promotions.setCaretPosition(0);
    }

    private void loadPromotions(JTextPane promotions) {
        new SwingWorker<List<Promotion>, Void>() {
            @Override
            protected List<Promotion> doInBackground() throws java.sql.SQLException {
                PromotionsController controller = new PromotionsController();
                return controller.getActivePromotions();
            }
            @Override
            protected void done() {
                try {
                    List<Promotion> offers = get();
                    if (offers.isEmpty()){
                        showPromotionText(promotions, "No active promotions right now.");
                    }
                    else {
                        StringBuilder text = new StringBuilder();
                        for (Promotion promotion: offers){
                            text.append(promotion.getOfferCode());
                            text.append("\n");
                            text.append(promotion.getPercentOff().stripTrailingZeros().toPlainString());
                            text.append("% off\n");
                            text.append(promotion.getNewsMessage());
                            text.append("\n");
                            text.append("Valid through ");
                            text.append(promotion.getEndsOn());
                            text.append("\n\n");
                        }
                        String offer = text.toString();
                        showPromotionText(promotions, offer);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showPromotionText(promotions, "Loading promotions was interrupted.");
                } catch (ExecutionException e) {
                    showPromotionText(promotions, "Unable to load promotions.");
                    e.printStackTrace();
                }
            }
        }.execute();
    }

    private void showBookings(String username) {
        JDialog dialog = new JDialog(frame, "My Bookings", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JLabel heading = new JLabel("My Bookings");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 24f));
        JTextArea details = new JTextArea("Loading your bookings…", 16, 44);
        details.setEditable(false);
        details.setFont(statusLabel.getFont());
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setMargin(new Insets(12, 14, 12, 14));

        JButton back = new JButton("Back to Customer Menu");
        back.addActionListener(event -> dialog.dispose());
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));
        panel.add(heading, BorderLayout.NORTH);
        panel.add(new JScrollPane(details), BorderLayout.CENTER);
        panel.add(centerButton(back), BorderLayout.SOUTH);
        dialog.add(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(frame);

        new SwingWorker<List<Booking>, Void>() {
            @Override
            protected List<Booking> doInBackground() throws java.sql.SQLException {
                BookingController controller = new BookingController();
                return controller.getCustomerBookings(username);
            }

            @Override
            protected void done() {
                try {
                    List<Booking> bookings = get();
                    if (bookings.isEmpty()) {
                        details.setText("You have no bookings yet.");
                    }
                    else {
                        StringBuilder text = new StringBuilder();
                        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

                        for (Booking booking: bookings){
                            text.append("Booking #");
                            text.append(booking.getId());
                            text.append(" | ");
                            text.append(booking.getCancelledAt() == null ? "Booked" : "Cancelled");
                            text.append("\nFlight ");
                            text.append(booking.getFlightDesignator());
                            text.append(" ");
                            text.append(booking.getRoute().getOrigin());
                            text.append(" → ");
                            text.append(booking.getRoute().getDestination());
                            text.append("\nDeparture (UTC): ");
                            text.append(booking.getDepartureTime().format(formatter));
                            text.append("\nSeat: ");
                            text.append(booking.getAssignedSeat());
                            text.append("   Fare: CAD ");
                            text.append(booking.getBookedFare().toPlainString());
                            text.append("\n\n");
                        }
                        details.setText(text.toString());
                    }
                    details.setCaretPosition(0);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    details.setText("Loading bookings was interrupted.");
                } catch (ExecutionException e) {
                    details.setText("Unable to load your bookings. Close this window and try again.");
                    e.printStackTrace();
                }
            }
        }.execute();
        dialog.setVisible(true);
    }

    private void searchUI() {
        JDialog searchDialog = new JDialog(frame, "Search Flights", false);
        searchDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        searchDialog.setLayout(new BorderLayout());

        // Create search interface components here
        JLabel originLabel = new JLabel("Origin");
        JTextField originText = new JTextField("Select departure airport...", 20);
        JLabel destinationLabel = new JLabel("Destination");
        JTextField destinationText = new JTextField("Select arrival airport...", 20);
        JLabel dateLabel = new JLabel("Departure date");
        JTextField dateText = new JTextField("YYYY-MM-DD", 20);
        JLabel airlineLabel = new JLabel("Airline Code");
        JTextField airlineText = new JTextField(20);
        originText.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                originText.setText("");
            }
        });
        destinationText.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                destinationText.setText("");
            }
        });
        dateText.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                dateText.setText("");
            }
        });
        JButton searchButton = new JButton("Search");
        JPanel searchPanel = new JPanel(new GridLayout(5, 2, 10, 10));
        JPanel resultsPanel = new JPanel(new BorderLayout());
        searchPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        searchPanel.add(originLabel);
        searchPanel.add(originText);
        searchPanel.add(destinationLabel);
        searchPanel.add(destinationText);
        searchPanel.add(dateLabel);
        searchPanel.add(dateText);
        searchPanel.add(airlineLabel);
        searchPanel.add(airlineText);
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        buttonPanel.add(searchButton);
        searchPanel.add(new JLabel());
        searchPanel.add(buttonPanel);
        searchDialog.add(searchPanel, BorderLayout.NORTH);
        searchDialog.add(resultsPanel,BorderLayout.CENTER);
        searchButton.addActionListener(event -> {
            String origin = originText.getText();
            String destination = destinationText.getText();
            LocalDate date = LocalDate.parse(dateText.getText());
            FlightController flightController = new FlightController();
            String airlineCode = null;
            if (!airlineText.getText().isBlank()){
                airlineCode = airlineText.getText();
            }
            try {
                ArrayList<Flight> flights = flightController.searchFlights(origin, destination, date, airlineCode);
                if (flights.isEmpty()){
                    resultsPanel.removeAll();
                    resultsPanel.add(new JLabel("No flights found", JLabel.CENTER));

                    resultsPanel.revalidate();
                    resultsPanel.repaint();
                    searchDialog.pack();
                    return;

                }
                // Display Flights code
                String[] columnNames = { "Flight number",
                        "Airline", "Origin", "Destination",
                        "Departure", "Arrival", "Available seats",
                        "Price"
                };
                DefaultTableModel model = new DefaultTableModel(columnNames, 0) {
                    @Override
                    public boolean isCellEditable(int row, int column){
                        return false;
                    }
                };
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
                for (Flight flight: flights){
                    Object[] row = {
                            flight.getFlightDesignator(),
                            flight.getAirlineName(),
                            flight.getRoute().getOrigin(),
                            flight.getRoute().getDestination(),
                            flight.getDepartureTime().format(formatter),
                            flight.getArrivalTime().format(formatter),
                            flight.getAvailableSeats(),
                            flight.getFare()
                    };
                    model.addRow(row);
                }
                JTable flightTable = new JTable(model);
                JScrollPane scrollPane = new JScrollPane(flightTable);
                scrollPane.setPreferredSize(new Dimension(800, 250));
                resultsPanel.removeAll();
                resultsPanel.add(scrollPane, BorderLayout.CENTER);
                resultsPanel.revalidate();
                resultsPanel.repaint();
                searchDialog.pack();

            } catch (SQLException e) {
                searchButton.setText("Database Error");
                e.printStackTrace();
            }
        });
        searchDialog.pack();
        searchDialog.setLocationRelativeTo(frame);
        searchDialog.setVisible(true);
    }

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
        } else if (event.getSource() == searchButton) {
            this.searchUI();
        }
        else {
            statusLabel.setText(event.getActionCommand() + " selected.");
        }
    }
}