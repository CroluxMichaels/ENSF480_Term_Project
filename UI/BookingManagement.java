/*BookingManagement.java gives the customer and
agent screens one implementation of the booking workflow.
Both roles search for flights, choose seats, confirm changes, and
review payment totals. Sharing those dialogs keeps the steps consistent
and gives the team one place to fix a booking interaction.
*/


package UI;

import Business.Booking;
import Business.BookingController;
import Business.Flight;
import Business.FlightController;
import Business.PaymentController;
import Business.PaymentStrategy;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;

final class BookingManagement {
    private final BookingController bookings = new BookingController();
    private final FlightController flights = new FlightController();
    private final Window owner;
    private final String actor;
    private final String customer;

    BookingManagement(Window owner, String actor, String customer) {
        this.owner = owner;
        this.actor = actor;
        this.customer = customer;
    }

    void show() {
        JDialog dialog = dialog(owner, "My Bookings");
        JPanel panel = (JPanel) dialog.getContentPane();
        DefaultListModel<Booking> model = new DefaultListModel<>();
        JList<Booking> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(renderer(BookingManagement::bookingText));
        JScrollPane results = new JScrollPane(list);
        results.setPreferredSize(new Dimension(700, 240));
        panel.add(results, BorderLayout.CENTER);
        JLabel status = new JLabel(" ");
        Runnable refresh = () -> run(dialog, () -> bookings.getCustomerBookings(customer), rows -> {
            model.clear();
            rows.forEach(model::addElement);
            status.setText(rows.isEmpty() ? "You have no bookings yet." : "Select a reservation to manage it.");
        });

        JButton create = new JButton("Create Booking");
        JButton modify = new JButton("Modify Booking");
        JButton cancel = new JButton("Cancel Booking");
        JButton pay = new JButton("Proceed to Payment");
        Runnable selection = () -> {
            boolean editable = isUnpaid(list.getSelectedValue());
            modify.setEnabled(canCancel(list.getSelectedValue()));
            cancel.setEnabled(canCancel(list.getSelectedValue()));
            pay.setEnabled(editable);
        };
        list.addListSelectionListener(event -> selection.run());
        selection.run();
        BookingManagement actions = new BookingManagement(dialog, actor, customer);
        create.addActionListener(event -> actions.chooseFlight(null, id -> refresh.run()));
        modify.addActionListener(event -> actions.chooseFlight(list.getSelectedValue(), id -> refresh.run()));
        cancel.addActionListener(event -> actions.cancel(list.getSelectedValue(), refresh));
        pay.addActionListener(event -> actions.pay(list.getSelectedValue(), refresh));
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(status, BorderLayout.NORTH);
        footer.add(row(create, modify, cancel, pay), BorderLayout.SOUTH);
        panel.add(footer, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        SwingUtilities.invokeLater(refresh);
        dialog.setVisible(true);
    }

    void chooseFlight(Booking existing, Consumer<Integer> onSaved) {
        JDialog dialog = dialog(owner, existing == null ? "Create Booking" : "Modify Booking #" + existing.getId());
        JPanel panel = (JPanel) dialog.getContentPane();
        JPanel filters = new JPanel(new GridLayout(0, 2, 8, 5));
        JTextField origin = field(filters, "Origin airport");
        JTextField destination = field(filters, "Destination airport");
        JTextField date = field(filters, "Departure date (YYYY-MM-DD, UTC)");
        JTextField airline = field(filters, "Airline code");
        JTextField tail = field(filters, "Airplane tail number");
        JTextField number = field(filters, "Flight number");
        if (existing != null) {
            origin.setText(existing.getRoute().getOrigin());
            destination.setText(existing.getRoute().getDestination());
            date.setText(existing.getDepartureTime().toLocalDate().toString());
            number.setText(existing.getFlightDesignator());
            origin.setEditable(false);
            destination.setEditable(false);
            number.setEditable(false);
            airline.setEnabled(false);
            tail.setEnabled(false);
        }
        DefaultListModel<Flight> model = new DefaultListModel<>();
        JList<Flight> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(renderer(flight -> flightText(flight, existing)));
        JScrollPane results = new JScrollPane(list);
        results.setPreferredSize(new Dimension(790, 190));
        JButton search = new JButton("Search Flights");
        JButton select = new JButton("Choose Seat");
        select.setEnabled(false);
        JLabel status = new JLabel(existing == null ? "Enter a departure date. Other filters are optional."
                : "Search the current date to change seats, or enter a new date for the same flight.");
        list.addListSelectionListener(event -> select.setEnabled(list.getSelectedValue() != null));
        search.addActionListener(event -> {
            LocalDate day;
            try {
                day = LocalDate.parse(date.getText().trim());
            } catch (DateTimeParseException error) {
                status.setText("Enter a departure date in YYYY-MM-DD format.");
                return;
            }
            String from = origin.getText().trim(), to = destination.getText().trim();
            String carrier = airline.getText().trim(), airplane = tail.getText().trim(), code = number.getText().trim();
            model.clear();
            run(dialog, () -> flights.findBookableFlights(from, to, day, carrier, airplane, code), matches -> {
                matches.forEach(model::addElement);
                status.setText(matches.isEmpty()
                        ? (existing == null ? "No matching flights." : "This flight is unavailable on that date.")
                        : "Select a flight to choose a seat.");
            });
        });
        select.addActionListener(event -> {
            Flight flight = list.getSelectedValue();
            run(dialog, () -> bookings.getFreeSeats(flight.getFlightId()), freeSeats -> {
                java.util.List<Integer> seats = new java.util.ArrayList<>(freeSeats);
                if (existing != null && existing.getDepartureTime().equals(flight.getDepartureTime())
                        && existing.getAssignedSeat() <= flight.getSeatCapacity()
                        && !seats.contains(existing.getAssignedSeat())) {
                    seats.add(existing.getAssignedSeat());
                    seats.sort(Integer::compareTo);
                }
                if (seats.isEmpty()) {
                    status.setText("This flight has no available seats.");
                    return;
                }
                Integer preferredSeat = existing != null && seats.contains(existing.getAssignedSeat())
                        ? existing.getAssignedSeat() : seats.get(0);
                Integer seat = (Integer) JOptionPane.showInputDialog(dialog,
                        flightText(flight, existing) + "\nSelect a seat and press OK to save the booking.",
                        "Confirm Booking", JOptionPane.QUESTION_MESSAGE, null, seats.toArray(), preferredSeat);
                if (seat == null) return;
                run(dialog, () -> {
                    if (existing == null) {
                        int id = bookings.bookForCustomer(actor, customer, flight, seat);
                        return new Confirmation(id, flight.getFare());
                    }
                    var fare = bookings.modifyBooking(actor, customer, existing.getId(), flight, seat);
                    return new Confirmation(existing.getId(), fare);
                }, confirmation -> {
                    JOptionPane.showMessageDialog(dialog, "Reservation #" + confirmation.id() + " saved.\n"
                            + flight.getFlightDesignator() + " · " + flight.getDepartureTime() + " UTC\n"
                            + "Seat: " + seat + " · Booked fare: CAD " + confirmation.fare().toPlainString());
                    dialog.dispose();
                    onSaved.accept(confirmation.id());
                });
            });
        });
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(status, BorderLayout.NORTH);
        footer.add(row(search, select), BorderLayout.SOUTH);
        panel.add(filters, BorderLayout.NORTH);
        panel.add(results, BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(search);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private record Confirmation(int id, java.math.BigDecimal fare) {}

    void cancel(Booking booking, Runnable onCancelled) {
        int answer = JOptionPane.showConfirmDialog(owner, "Cancel reservation #" + booking.getId() + "?",
                "Cancel Booking", JOptionPane.YES_NO_OPTION);
        if (answer == JOptionPane.YES_OPTION) {
            run(owner, () -> bookings.cancelBooking(actor, customer, booking.getId()), wasPaid -> {
                String message = "Reservation #" + booking.getId() + " cancelled.";
                if (wasPaid) {
                    message += "\nRefund issued.";
                }
                JOptionPane.showMessageDialog(owner, message);
                onCancelled.run();
            });
        }
    }

    void pay(Booking booking, Runnable onApproved) {
        PaymentStrategy[] methods = {new PaymentStrategy.CreditCard(), new PaymentStrategy.DebitCard()};
        JComboBox<String> method = new JComboBox<>();
        for (PaymentStrategy strategy : methods) {
            method.addItem(strategy.label());
        }
        JLabel cardRule = new JLabel();
        Runnable updateRule = () -> cardRule.setText("Enter a 16-digit number starting with "
                + methods[method.getSelectedIndex()].requiredPrefix() + ".");
        method.addActionListener(event -> updateRule.run());
        updateRule.run();

        JPanel review = new JPanel(new GridLayout(0, 1, 0, 8));
        review.add(new JLabel("Reservation #" + booking.getId() + " · " + booking.getFlightDesignator()));
        review.add(new JLabel(booking.getRoute().getOrigin() + " → " + booking.getRoute().getDestination()
                + " · Seat " + booking.getAssignedSeat()));
        String total = booking.getBookedFare().toPlainString();
        JLabel price = new JLabel("Total due: CAD " + total);
        price.setFont(price.getFont().deriveFont(Font.BOLD));
        review.add(price);
        review.add(new JLabel("Payment method"));
        review.add(method);
        review.add(new JLabel("Enter reservation " + booking.getId() + " and amount " + total + " in the payment form."));
        review.add(cardRule);
        review.add(new JLabel("Use fictional details. Enter a current or future expiry (MM/YY) and a 3-digit CVV."));
        String[] options = {"Continue to Payment", "Back"};
        int choice = JOptionPane.showOptionDialog(owner, review, "Review Total",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        if (choice == 0) {
            openPayment(booking, methods[method.getSelectedIndex()], onApproved);
        }
    }

    private void openPayment(Booking booking, PaymentStrategy strategy, Runnable onApproved) {
        PaymentController.Checkout checkout = PaymentController.beginCheckout(actor, customer, booking, strategy);
        List<Frame> existing = java.util.Arrays.asList(Frame.getFrames());
        try {
            new PaymentInterface().setupPayUI();
            // The original payment setup creates its own JFrame and returns no window reference.
            JFrame paymentFrame = java.util.Arrays.stream(Frame.getFrames())
                    .filter(frame -> !existing.contains(frame))
                    .filter(frame -> frame instanceof JFrame)
                    .map(frame -> (JFrame) frame)
                    .findFirst().orElseThrow(() -> new IllegalStateException("Payment window could not be opened."));
            paymentFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            boolean modalOwner = owner instanceof Dialog dialog && dialog.isModal();
            Window dashboard = modalOwner ? owner.getOwner() : owner;
            dashboard.setEnabled(false);
            if (modalOwner) {
                owner.setVisible(false);
            }
            paymentFrame.setLocationRelativeTo(dashboard);
            paymentFrame.toFront();
            checkout.onAttempt(attempt -> SwingUtilities.invokeLater(() -> {
                if (!paymentFrame.isDisplayable()) return;
                if (attempt.approved()) {
                    showItinerary(paymentFrame, booking, attempt.id());
                    paymentFrame.dispose();
                } else {
                    showDeclined(paymentFrame, booking);
                }
            }));
            paymentFrame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent event) {
                    checkout.close();
                    dashboard.setEnabled(true);
                    if (modalOwner) {
                        SwingUtilities.invokeLater(() -> {
                            if (checkout.isApproved()) {
                                SwingUtilities.invokeLater(onApproved);
                            }
                            owner.setVisible(true);
                        });
                    } else {
                        owner.toFront();
                        if (checkout.isApproved()) {
                            onApproved.run();
                        }
                    }
                }
            });
        } catch (RuntimeException failure) {
            checkout.close();
            JOptionPane.showMessageDialog(owner, failure.getMessage(), "Payment", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showDeclined(JFrame paymentFrame, Booking booking) {
        String[] options = {"Try Again", "Save Flight"};
        int choice = JOptionPane.showOptionDialog(paymentFrame,
                "Payment declined. You can retry or keep reservation #" + booking.getId() + " unpaid.",
                "Payment Declined", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, options, options[0]);
        if (choice == 1) {
            JOptionPane.showMessageDialog(paymentFrame,
                    "Reservation #" + booking.getId() + " is saved. You can pay for it later.");
            paymentFrame.dispose();
        }
    }

    private void showItinerary(JFrame paymentFrame, Booking booking, int attemptId) {
        JDialog itinerary = dialog(paymentFrame, "Booking Confirmation");
        JPanel panel = (JPanel) itinerary.getContentPane();
        var dates = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        String ticket = "Payment approved\n\nReservation: #" + booking.getId()
                + "\nCustomer: " + customer
                + "\nFlight: " + booking.getFlightDesignator()
                + "\nOrigin: " + booking.getRoute().getOrigin()
                + "\nDestination: " + booking.getRoute().getDestination()
                + "\nDeparture: " + booking.getDepartureTime().format(dates) + " UTC"
                + "\nArrival: " + booking.getArrivalTime().format(dates) + " UTC"
                + "\nSeat: " + booking.getAssignedSeat()
                + "\nTotal paid: CAD " + booking.getBookedFare().toPlainString()
                + "\nPayment reference: #" + attemptId;
        JTextArea details = new JTextArea(ticket, 14, 38);
        details.setEditable(false);
        details.setCaretPosition(0);
        panel.add(new JScrollPane(details), BorderLayout.CENTER);

        JTextField email = new JTextField(24);
        JLabel emailLabel = new JLabel("Email address");
        emailLabel.setLabelFor(email);
        JButton send = new JButton("Send");
        send.addActionListener(event -> {
            String address = email.getText().trim();
            if (!address.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
                JOptionPane.showMessageDialog(itinerary, "Enter a valid email address.");
                return;
            }
            JOptionPane.showMessageDialog(itinerary, "Itinerary sent.");
        });
        JButton done = new JButton("Done");
        done.addActionListener(event -> itinerary.dispose());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING));
        actions.add(emailLabel);
        actions.add(email);
        actions.add(send);
        actions.add(done);
        panel.add(actions, BorderLayout.SOUTH);
        itinerary.pack();
        itinerary.setLocationRelativeTo(paymentFrame);
        itinerary.setVisible(true);
    }

    static boolean canCancel(Booking booking) {
        return booking != null && booking.getCancelledAt() == null;
    }

    static boolean isUnpaid(Booking booking) {
        return canCancel(booking) && !booking.getPaid();
    }

    private static JDialog dialog(Window owner, String title) {
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 18, 12, 18));
        dialog.setContentPane(panel);
        return dialog;
    }

    private static JTextField field(JPanel panel, String caption) {
        JTextField field = new JTextField(16);
        JLabel label = new JLabel(caption);
        label.setLabelFor(field);
        panel.add(label);
        panel.add(field);
        return field;
    }

    private static JPanel row(JButton... buttons) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEADING));
        for (JButton button : buttons) panel.add(button);
        return panel;
    }

    private static <T> ListCellRenderer<T> renderer(Function<T, String> format) {
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        return (list, value, index, selected, focused) -> renderer.getListCellRendererComponent(
                list, value == null ? "" : format.apply(value), index, selected, focused);
    }

    private static String flightText(Flight flight, Booking existing) {
        var fare = existing != null && existing.getPaid() ? existing.getBookedFare() : flight.getFare();
        return flight.getFlightDesignator() + " · " + flight.getAirlineName() + " · "
                + flight.getRoute().getOrigin() + " → " + flight.getRoute().getDestination()
                + " · " + flight.getDepartureTime() + " → " + flight.getArrivalTime() + " UTC"
                + " · " + flight.getAvailableSeats() + " seats · CAD " + fare;
    }

    private static String bookingText(Booking booking) {
        String status = booking.getCancelledAt() != null ? "Cancelled" : booking.getPaid() ? "Paid" : "Unpaid";
        return "#" + booking.getId() + " · " + status + " · " + booking.getFlightDesignator()
                + " · " + booking.getRoute().getOrigin() + " → " + booking.getRoute().getDestination()
                + " · " + booking.getDepartureTime() + " UTC · Seat " + booking.getAssignedSeat()
                + " · CAD " + booking.getBookedFare();
    }

    static <T> void run(Window owner, Callable<T> work, Consumer<T> onDone) {
        JDialog busy = dialog(owner, "Please wait");
        busy.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        busy.add(new JLabel("Working…"), BorderLayout.CENTER);
        busy.pack();
        busy.setLocationRelativeTo(owner);

        SwingWorker<T, Void> worker = new SwingWorker<>() {
            protected T doInBackground() throws Exception {
                return work.call();
            }

            protected void done() {
                busy.dispose();
                try {
                    onDone.accept(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException error) {
                    JOptionPane.showMessageDialog(owner, error.getCause().getMessage(),
                            "Request failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
        busy.setVisible(true);
    }
}



