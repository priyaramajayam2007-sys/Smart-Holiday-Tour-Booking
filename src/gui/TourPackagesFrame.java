
package gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class TourPackagesFrame extends JFrame {

    JTable table;
    DefaultTableModel model;
    private UserSession session;

    public TourPackagesFrame() {
        this(null);
    }

    public TourPackagesFrame(MainDashboard dashboard) {
        this.session = MainDashboard.requireSession(this, dashboard, false);
        if (this.session == null) {
            return;
        }

        setTitle(session.isAdmin() ? "Tour Package Management" : "Available Tour Packages");
        setSize(900, 550);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        JLabel heading = new JLabel(
            "AVAILABLE TOUR PACKAGES", SwingConstants.CENTER
        );
        heading.setFont(new Font("Arial", Font.BOLD, 24));
        heading.setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 10));
        add(heading, BorderLayout.NORTH);

        String[] columns = {
            "ID", "Package Name", "Destination",
            "Days", "Price", "Available Slots"
        };

        model = new DefaultTableModel(columns, 0);
        table = new JTable(model);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel();

        JButton addButton = new JButton("Add Package");
        JButton refreshButton = new JButton("Refresh");
        JButton backButton = MainDashboard.createBackToHomeButton(this, dashboard);
        JButton closeButton = new JButton("Close");

        if (session.isAdmin()) {
            buttons.add(addButton);
        }
        buttons.add(refreshButton);
        buttons.add(backButton);
        buttons.add(closeButton);

        add(buttons, BorderLayout.SOUTH);

        addButton.addActionListener(e -> addPackage());
        refreshButton.addActionListener(e -> loadPackages());
        closeButton.addActionListener(e -> dispose());

        loadPackages();

        setVisible(true);
    }

    private void loadPackages() {

        model.setRowCount(0);

        String sql = session.isAdmin()
            ? "SELECT package_id, package_name, destination_summary, duration_days, price_per_person, available_slots FROM packages"
            : "SELECT package_id, package_name, destination_summary, duration_days, price_per_person, available_slots FROM packages WHERE status = 'ACTIVE'";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                model.addRow(new Object[]{
                    rs.getInt("package_id"),
                    rs.getString("package_name"),
                    rs.getString("destination_summary"),
                    rs.getInt("duration_days"),
                    rs.getDouble("price_per_person"),
                    rs.getInt("available_slots")
                });
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    private void addPackage() {
        if (session == null || !session.isAdmin()) {
            JOptionPane.showMessageDialog(this,
                "Access denied. Only administrators can add tour packages.");
            return;
        }

        try {
            String name = JOptionPane.showInputDialog(
                this, "Enter Package Name:");

            if (name == null || name.trim().isEmpty()) return;

            String destination = JOptionPane.showInputDialog(
                this, "Enter Destination:");

            if (destination == null || destination.trim().isEmpty()) return;

            int days = Integer.parseInt(
                JOptionPane.showInputDialog(this, "Enter Duration (days):"));

            double price = Double.parseDouble(
                JOptionPane.showInputDialog(this, "Enter Price per Person:"));

            int capacity = Integer.parseInt(
                JOptionPane.showInputDialog(this, "Enter Maximum Capacity:"));

            if (days <= 0 || price <= 0 || capacity <= 0) {
                JOptionPane.showMessageDialog(this,
                    "Please enter positive values.");
                return;
            }

            String sql = "INSERT INTO packages " +
                "(package_name, destination_summary, duration_days, " +
                "price_per_person, max_capacity, available_slots) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

            try (Connection con = DBConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, name);
                ps.setString(2, destination);
                ps.setInt(3, days);
                ps.setDouble(4, price);
                ps.setInt(5, capacity);
                ps.setInt(6, capacity);

                ps.executeUpdate();

                JOptionPane.showMessageDialog(this,
                    "Tour Package Added Successfully!");

                loadPackages();
            }

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this,
                "Please enter valid numbers.");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TourPackagesFrame());
    }
}
