
package gui;

import javax.swing.*;
import java.awt.*;
import java.sql.*;

public class GroupExpenseFrame extends JFrame {

    JTextField groupNameField;
    JComboBox<String> packageBox;
    int[] packageIds = new int[100];

    public GroupExpenseFrame() {
        this(null);
    }

    public GroupExpenseFrame(MainDashboard dashboard) {
        if (MainDashboard.requireSession(this, dashboard, true) == null) {
            return;
        }

        setTitle("Create Travel Group");
        setSize(500, 350);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JLabel heading = new JLabel(
            "CREATE TRAVEL GROUP", SwingConstants.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 22));
        heading.setBorder(
            BorderFactory.createEmptyBorder(20, 10, 10, 10));

        add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridLayout(2, 2, 10, 15));
        form.setBorder(
            BorderFactory.createEmptyBorder(25, 30, 25, 30));

        groupNameField = new JTextField();
        packageBox = new JComboBox<>();

        form.add(new JLabel("Group Name:"));
        form.add(groupNameField);

        form.add(new JLabel("Select Package:"));
        form.add(packageBox);

        add(form, BorderLayout.CENTER);

        JButton createButton = new JButton("Create Group");
        JButton backButton = MainDashboard.createBackToHomeButton(this, dashboard);
        JButton closeButton = new JButton("Close");

        JPanel buttons = new JPanel();
        buttons.add(createButton);
        buttons.add(backButton);
        buttons.add(closeButton);

        add(buttons, BorderLayout.SOUTH);

        createButton.addActionListener(e -> createGroup());
        closeButton.addActionListener(e -> dispose());

        loadPackages();

        setVisible(true);
    }

    private void loadPackages() {

        packageBox.removeAllItems();

        String sql = "SELECT package_id, package_name " +
                     "FROM packages WHERE status = 'ACTIVE'";

        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                packageBox.addItem(
                    rs.getInt("package_id") + " - " +
                    rs.getString("package_name"));
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }

    private void createGroup() {

        String groupName = groupNameField.getText().trim();

        if (groupName.isEmpty() || packageBox.getSelectedItem() == null) {
            JOptionPane.showMessageDialog(this,
                "Enter group name and select a package.");
            return;
        }

        String selected = packageBox.getSelectedItem().toString();
        int packageId = Integer.parseInt(
            selected.substring(0, selected.indexOf(" - ")));

        String sql = "INSERT INTO trip_groups " +
                     "(package_id, group_name) VALUES (?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                 sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, packageId);
            ps.setString(2, groupName);

            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    JOptionPane.showMessageDialog(this,
                        "Travel Group Created Successfully!\n" +
                        "Group ID: " + rs.getInt(1) +
                        "\nGroup Name: " + groupName);

                    groupNameField.setText("");
                }
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                "Group creation failed: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GroupExpenseFrame());
    }
}
