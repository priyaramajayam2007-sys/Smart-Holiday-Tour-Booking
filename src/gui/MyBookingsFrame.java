
package gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class MyBookingsFrame extends JFrame {

    JTable table;
    DefaultTableModel model;
    private UserSession session;

    public MyBookingsFrame() {
        this(null);
    }

    public MyBookingsFrame(MainDashboard dashboard) {
        this.session = MainDashboard.requireSession(this, dashboard, false);
        if (this.session == null) {
            return;
        }

        setTitle(session.isAdmin() ? "All Bookings" : "My Bookings");
        setSize(950, 500);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        JLabel heading = new JLabel(
            session.isAdmin() ? "BOOKING MANAGEMENT" : "MY BOOKINGS",
            SwingConstants.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 24));
        heading.setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 10));
        add(heading, BorderLayout.NORTH);

        String[] columns = {
            "Booking ID", "Customer", "Package",
            "Travellers", "Total Amount", "Status"
        };

        model = new DefaultTableModel(columns, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table = new JTable(model);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JButton refresh = new JButton("Refresh");
        JButton cancel = new JButton("Cancel Booking");
        JButton back = MainDashboard.createBackToHomeButton(this, dashboard);
        JButton close = new JButton("Close");

        JPanel buttons = new JPanel();
        buttons.add(refresh);
        buttons.add(cancel);
        buttons.add(back);
        buttons.add(close);

        add(buttons, BorderLayout.SOUTH);

        refresh.addActionListener(e -> loadBookings());
        cancel.addActionListener(e -> cancelBooking());
        close.addActionListener(e -> dispose());

        loadBookings();
        setVisible(true);
    }

    private void loadBookings() {

        model.setRowCount(0);

        String baseSql =
            "SELECT b.booking_id, u.full_name, p.package_name, " +
            "b.number_of_travellers, b.total_amount, b.booking_status " +
            "FROM bookings b " +
            "JOIN users u ON b.user_id = u.user_id " +
            "JOIN packages p ON b.package_id = p.package_id ";

        String sql = session.isAdmin()
            ? baseSql + "ORDER BY b.booking_id DESC"
            : baseSql + "WHERE b.user_id = ? ORDER BY b.booking_id DESC";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            if (!session.isAdmin()) {
                ps.setInt(1, session.getUserId());
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    model.addRow(new Object[]{
                        rs.getInt("booking_id"),
                        rs.getString("full_name"),
                        rs.getString("package_name"),
                        rs.getInt("number_of_travellers"),
                        rs.getDouble("total_amount"),
                        rs.getString("booking_status")
                    });
                }
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    private void cancelBooking() {

        int row = table.getSelectedRow();

        if (row == -1) {
            JOptionPane.showMessageDialog(this,
                "Please select a booking first.");
            return;
        }

        int bookingId = (int) model.getValueAt(row, 0);

        int confirm = JOptionPane.showConfirmDialog(this,
            "Are you sure you want to cancel this booking?",
            "Confirm Cancellation",
            JOptionPane.YES_NO_OPTION);

        if (confirm != JOptionPane.YES_OPTION) return;

        String sql = session.isAdmin()
            ? "SELECT package_id, number_of_travellers, booking_status FROM bookings WHERE booking_id = ? FOR UPDATE"
            : "SELECT package_id, number_of_travellers, booking_status FROM bookings WHERE booking_id = ? AND user_id = ? FOR UPDATE";

        try (Connection con = DBConnection.getConnection()) {

            con.setAutoCommit(false);

            try {
                int packageId;
                int travellers;
                String status;

                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, bookingId);
                    if (!session.isAdmin()) {
                        ps.setInt(2, session.getUserId());
                    }

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Booking not found or access denied.");
                        }

                        packageId = rs.getInt("package_id");
                        travellers = rs.getInt("number_of_travellers");
                        status = rs.getString("booking_status");
                    }
                }

                if (status.equals("CANCELLED")) {
                    throw new SQLException("Booking is already cancelled.");
                }

                if (status.equals("CONFIRMED")) {
                    String updateSlots =
                        "UPDATE packages SET available_slots = " +
                        "LEAST(max_capacity, available_slots + ?) " +
                        "WHERE package_id = ?";

                    try (PreparedStatement ps =
                        con.prepareStatement(updateSlots)) {
                        ps.setInt(1, travellers);
                        ps.setInt(2, packageId);
                        ps.executeUpdate();
                    }
                }

                String updateBooking = session.isAdmin()
                    ? "UPDATE bookings SET booking_status = 'CANCELLED' WHERE booking_id = ?"
                    : "UPDATE bookings SET booking_status = 'CANCELLED' WHERE booking_id = ? AND user_id = ?";

                try (PreparedStatement ps =
                    con.prepareStatement(updateBooking)) {
                    ps.setInt(1, bookingId);
                    if (!session.isAdmin()) {
                        ps.setInt(2, session.getUserId());
                    }
                    ps.executeUpdate();
                }

                String updateQueue =
                    "UPDATE booking_queue SET queue_status = 'CANCELLED' " +
                    "WHERE booking_id = ? AND queue_status = 'WAITING'";

                try (PreparedStatement ps =
                    con.prepareStatement(updateQueue)) {
                    ps.setInt(1, bookingId);
                    ps.executeUpdate();
                }

                con.commit();

                JOptionPane.showMessageDialog(this,
                    "Booking Cancelled Successfully!");

                loadBookings();

            } catch (Exception e) {
                con.rollback();
                JOptionPane.showMessageDialog(this, e.getMessage());
            } finally {
                con.setAutoCommit(true);
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MyBookingsFrame());
    }
}
