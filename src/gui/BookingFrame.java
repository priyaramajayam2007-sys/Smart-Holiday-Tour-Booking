
package gui;

import javax.swing.*;
import java.awt.*;
import java.sql.*;

public class BookingFrame extends JFrame {

    JComboBox<PackageItem> packageBox;
    JTextField nameField, emailField, phoneField, travellerField;
    JPasswordField passwordField;
    private UserSession session;

    public BookingFrame() {
        this(null);
    }

    public BookingFrame(MainDashboard dashboard) {
        this.session = MainDashboard.requireSession(this, dashboard, false);
        if (this.session == null) {
            return;
        }

        setTitle("Holiday Tour Booking");
        setSize(550, 500);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        JLabel heading = new JLabel(
            "BOOK YOUR HOLIDAY", SwingConstants.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 24));
        heading.setBorder(BorderFactory.createEmptyBorder(20, 5, 10, 5));
        add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridLayout(6, 2, 12, 15));
        form.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));

        nameField = new JTextField();
        emailField = new JTextField();
        phoneField = new JTextField();
        passwordField = new JPasswordField();
        travellerField = new JTextField();

        packageBox = new JComboBox<>();

        form.add(new JLabel("Customer Name:"));
        form.add(nameField);

        form.add(new JLabel("Email:"));
        form.add(emailField);

        form.add(new JLabel("Phone:"));
        form.add(phoneField);

        JLabel passwordLabel = new JLabel(
            session.isCustomer() ? "Account:" : "Password (new account):");
        form.add(passwordLabel);
        form.add(passwordField);

        if (session.isCustomer()) {
            nameField.setText(session.getFullName());
            nameField.setEditable(false);
            emailField.setText(session.getEmail());
            emailField.setEditable(false);
            phoneField.setText(session.getPhone() != null ? session.getPhone() : "");
            phoneField.setEditable(false);
            passwordField.setText("AUTHENTICATED");
            passwordField.setEnabled(false);
        }

        form.add(new JLabel("Select Package:"));
        form.add(packageBox);

        form.add(new JLabel("Number of Travellers:"));
        form.add(travellerField);

        add(form, BorderLayout.CENTER);

        JButton bookButton = new JButton("Confirm Booking");
        JButton backButton = MainDashboard.createBackToHomeButton(this, dashboard);
        JButton closeButton = new JButton("Close");

        JPanel buttons = new JPanel();
        buttons.add(bookButton);
        buttons.add(backButton);
        buttons.add(closeButton);

        add(buttons, BorderLayout.SOUTH);

        bookButton.addActionListener(e -> createBooking());
        closeButton.addActionListener(e -> dispose());

        loadPackages();

        setVisible(true);
    }

    static class PackageItem {
        int id;
        String name;
        double price;
        int slots;

        PackageItem(int id, String name, double price, int slots) {
            this.id = id;
            this.name = name;
            this.price = price;
            this.slots = slots;
        }

        public String toString() {
            return name + " - Rs. " + price +
                " (" + slots + " slots available)";
        }
    }

    private void loadPackages() {

        packageBox.removeAllItems();

        String sql = "SELECT package_id, package_name, " +
            "price_per_person, available_slots " +
            "FROM packages WHERE status = 'ACTIVE'";

        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                packageBox.addItem(new PackageItem(
                    rs.getInt("package_id"),
                    rs.getString("package_name"),
                    rs.getDouble("price_per_person"),
                    rs.getInt("available_slots")
                ));
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    private void createBooking() {

        PackageItem selected =
            (PackageItem) packageBox.getSelectedItem();

        if (selected == null || travellerField.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Please select a package and enter the number of travellers.");
            return;
        }

        String name = nameField.getText().trim();
        String email = emailField.getText().trim();
        String phone = phoneField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (session.isAdmin()) {
            if (name.isEmpty() || email.isEmpty() ||
                phone.isEmpty() || password.isEmpty()) {

                JOptionPane.showMessageDialog(this,
                    "Please fill in all fields and select a package.");
                return;
            }

            if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
                JOptionPane.showMessageDialog(this, "Enter a valid email.");
                return;
            }

            if (password.length() < 8) {
                JOptionPane.showMessageDialog(this,
                    "Password must contain at least 8 characters.");
                return;
            }
        }

        try {
            int travellers = Integer.parseInt(travellerField.getText().trim());

            if (travellers <= 0) {
                JOptionPane.showMessageDialog(this,
                    "Number of travellers must be positive.");
                return;
            }

            try (Connection con = DBConnection.getConnection()) {

                con.setAutoCommit(false);

                try {
                    int userId;

                    if (session.isCustomer()) {
                        userId = session.getUserId();
                    } else {
                        String findUser =
                            "SELECT user_id FROM users WHERE email = ?";

                        try (PreparedStatement ps =
                            con.prepareStatement(findUser)) {

                            ps.setString(1, email);

                            try (ResultSet rs = ps.executeQuery()) {
                                if (rs.next()) {
                                    userId = rs.getInt("user_id");
                                } else {
                                    String insertUser =
                                        "INSERT INTO users " +
                                        "(full_name, email, password_hash, phone, role) " +
                                        "VALUES (?, ?, ?, ?, 'CUSTOMER')";

                                    try (PreparedStatement addUser =
                                        con.prepareStatement(
                                            insertUser,
                                            Statement.RETURN_GENERATED_KEYS)) {

                                        addUser.setString(1, name);
                                        addUser.setString(2, email);
                                        addUser.setString(3,
                                            UserSession.hashPassword(password));
                                        addUser.setString(4, phone);
                                        addUser.executeUpdate();

                                        try (ResultSet keys =
                                            addUser.getGeneratedKeys()) {
                                            keys.next();
                                            userId = keys.getInt(1);
                                        }
                                    }
                                }
                            }
                        }
                    }

                    int available;
                    double price;

                    String lockPackage =
                        "SELECT price_per_person, available_slots " +
                        "FROM packages WHERE package_id = ? FOR UPDATE";

                    try (PreparedStatement ps =
                        con.prepareStatement(lockPackage)) {

                        ps.setInt(1, selected.id);

                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                throw new SQLException("Package not found.");
                            }

                            price = rs.getDouble("price_per_person");
                            available = rs.getInt("available_slots");
                        }
                    }

                    double total = price * travellers;

                    String status = travellers <= available
                        ? "CONFIRMED" : "WAITLISTED";

                    String insertBooking =
                        "INSERT INTO bookings " +
                        "(user_id, package_id, number_of_travellers, " +
                        "total_amount, booking_status) " +
                        "VALUES (?, ?, ?, ?, ?)";

                    int bookingId;

                    try (PreparedStatement ps =
                        con.prepareStatement(
                            insertBooking, Statement.RETURN_GENERATED_KEYS)) {

                        ps.setInt(1, userId);
                        ps.setInt(2, selected.id);
                        ps.setInt(3, travellers);
                        ps.setDouble(4, total);
                        ps.setString(5, status);
                        ps.executeUpdate();

                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            keys.next();
                            bookingId = keys.getInt(1);
                        }
                    }

                    if (status.equals("CONFIRMED")) {

                        String update =
                            "UPDATE packages SET available_slots = " +
                            "available_slots - ? WHERE package_id = ?";

                        try (PreparedStatement ps =
                            con.prepareStatement(update)) {
                            ps.setInt(1, travellers);
                            ps.setInt(2, selected.id);
                            ps.executeUpdate();
                        }

                    } else {

                        String queue =
                            "INSERT INTO booking_queue " +
                            "(booking_id, package_id, queue_position) " +
                            "SELECT ?, ?, COALESCE(MAX(queue_position), 0) + 1 " +
                            "FROM booking_queue WHERE package_id = ?";

                        try (PreparedStatement ps =
                            con.prepareStatement(queue)) {
                            ps.setInt(1, bookingId);
                            ps.setInt(2, selected.id);
                            ps.setInt(3, selected.id);
                            ps.executeUpdate();
                        }
                    }

                    con.commit();

                    JOptionPane.showMessageDialog(this,
                        "Booking ID: " + bookingId +
                        "\nPackage: " + selected.name +
                        "\nTotal Amount: Rs. " + total +
                        "\nStatus: " + status);

                    loadPackages();

                } catch (Exception e) {
                    con.rollback();
                    throw e;
                } finally {
                    con.setAutoCommit(true);
                }
            }

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this,
                "Enter a valid number of travellers.");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                "Booking failed: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new BookingFrame());
    }
}
