
package gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class GroupMemberFrame extends JFrame {

    JComboBox<GroupItem> groupBox;
    JComboBox<BookingItem> bookingBox;
    DefaultTableModel model;
    JTable table;

    public GroupMemberFrame() {
        this(null);
    }

    public GroupMemberFrame(MainDashboard dashboard) {
        if (MainDashboard.requireSession(this, dashboard, true) == null) {
            return;
        }

        setTitle("Travel Group Members");
        setSize(850, 550);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JLabel heading = new JLabel(
            "GROUP MEMBER MANAGEMENT", SwingConstants.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 23));
        heading.setBorder(
            BorderFactory.createEmptyBorder(20, 10, 10, 10));

        add(heading, BorderLayout.NORTH);

        JPanel top = new JPanel(new GridLayout(2, 2, 10, 12));
        top.setBorder(
            BorderFactory.createEmptyBorder(15, 25, 15, 25));

        groupBox = new JComboBox<>();
        bookingBox = new JComboBox<>();

        top.add(new JLabel("Select Travel Group:"));
        top.add(groupBox);
        top.add(new JLabel("Select Customer Booking:"));
        top.add(bookingBox);

        JButton addButton = new JButton("Add Member");
        JButton refreshButton = new JButton("Refresh");
        JButton backButton = MainDashboard.createBackToHomeButton(this, dashboard);
        JButton closeButton = new JButton("Close");

        JPanel buttons = new JPanel();
        buttons.add(addButton);
        buttons.add(refreshButton);
        buttons.add(backButton);
        buttons.add(closeButton);

        JPanel upper = new JPanel(new BorderLayout());
        upper.add(top, BorderLayout.CENTER);
        upper.add(buttons, BorderLayout.SOUTH);

        add(upper, BorderLayout.NORTH);

        String[] columns = {
            "Member ID", "Customer ID", "Customer Name",
            "Booking ID", "Joined At"
        };

        model = new DefaultTableModel(columns, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table = new JTable(model);
        add(new JScrollPane(table), BorderLayout.CENTER);

        groupBox.addActionListener(e -> {
            loadBookings();
            loadMembers();
        });

        addButton.addActionListener(e -> addMember());

        refreshButton.addActionListener(e -> {
            loadBookings();
            loadMembers();
        });

        closeButton.addActionListener(e -> dispose());

        loadGroups();

        setVisible(true);
    }

    static class GroupItem {
        int id;
        int packageId;
        String name;

        GroupItem(int id, int packageId, String name) {
            this.id = id;
            this.packageId = packageId;
            this.name = name;
        }

        public String toString() {
            return id + " - " + name;
        }
    }

    static class BookingItem {
        int bookingId;
        int userId;
        String customerName;

        BookingItem(int bookingId, int userId, String customerName) {
            this.bookingId = bookingId;
            this.userId = userId;
            this.customerName = customerName;
        }

        public String toString() {
            return bookingId + " - " + customerName;
        }
    }

    private void loadGroups() {

        groupBox.removeAllItems();

        String sql = "SELECT group_id, package_id, group_name " +
                     "FROM trip_groups WHERE group_status = 'ACTIVE'";

        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                groupBox.addItem(new GroupItem(
                    rs.getInt("group_id"),
                    rs.getInt("package_id"),
                    rs.getString("group_name")
                ));
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }

        loadBookings();
        loadMembers();
    }

    private void loadBookings() {

        bookingBox.removeAllItems();

        GroupItem group = (GroupItem) groupBox.getSelectedItem();

        if (group == null) return;

        String sql =
            "SELECT b.booking_id, b.user_id, u.full_name " +
            "FROM bookings b " +
            "JOIN users u ON b.user_id = u.user_id " +
            "WHERE b.package_id = ? " +
            "AND b.booking_status = 'CONFIRMED' " +
            "AND NOT EXISTS (" +
            "SELECT 1 FROM group_members gm " +
            "WHERE gm.group_id = ? AND gm.user_id = b.user_id) " +
            "ORDER BY b.booking_id";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, group.packageId);
            ps.setInt(2, group.id);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    bookingBox.addItem(new BookingItem(
                        rs.getInt("booking_id"),
                        rs.getInt("user_id"),
                        rs.getString("full_name")
                    ));
                }
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    private void loadMembers() {

        model.setRowCount(0);

        GroupItem group = (GroupItem) groupBox.getSelectedItem();

        if (group == null) return;

        String sql =
            "SELECT gm.group_member_id, gm.user_id, " +
            "u.full_name, gm.booking_id, gm.joined_at " +
            "FROM group_members gm " +
            "JOIN users u ON gm.user_id = u.user_id " +
            "WHERE gm.group_id = ? " +
            "ORDER BY gm.group_member_id";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, group.id);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    model.addRow(new Object[]{
                        rs.getInt("group_member_id"),
                        rs.getInt("user_id"),
                        rs.getString("full_name"),
                        rs.getInt("booking_id"),
                        rs.getTimestamp("joined_at")
                    });
                }
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    private void addMember() {

        GroupItem group = (GroupItem) groupBox.getSelectedItem();
        BookingItem booking =
            (BookingItem) bookingBox.getSelectedItem();

        if (group == null || booking == null) {
            JOptionPane.showMessageDialog(this,
                "No eligible customer booking available.");
            return;
        }

        String sql =
            "INSERT INTO group_members " +
            "(group_id, user_id, booking_id) VALUES (?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, group.id);
            ps.setInt(2, booking.userId);
            ps.setInt(3, booking.bookingId);

            ps.executeUpdate();

            JOptionPane.showMessageDialog(this,
                "Member Added Successfully!\n" +
                "Customer: " + booking.customerName +
                "\nGroup: " + group.name);

            loadBookings();
            loadMembers();

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                "Unable to add member: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GroupMemberFrame());
    }
}
