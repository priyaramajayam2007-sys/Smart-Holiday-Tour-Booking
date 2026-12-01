
package gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.time.LocalDate;
import java.math.BigDecimal;

public class SharedExpenseFrame extends JFrame {

    JComboBox<String> groupBox, payerBox;
    JTextField titleField, amountField, dateField;
    JTextArea descriptionArea;
    JTable expenseTable;
    DefaultTableModel model;

    int[] groupIds, payerIds;

    public SharedExpenseFrame() {
        this(null);
    }

    public SharedExpenseFrame(MainDashboard dashboard) {
        if (MainDashboard.requireSession(this, dashboard, true) == null) {
            return;
        }

        setTitle("Shared Travel Expenses");
        setSize(850, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridLayout(7, 2, 8, 8));
        form.setBorder(BorderFactory.createTitledBorder("Add Shared Expense"));

        groupBox = new JComboBox<>();
        payerBox = new JComboBox<>();
        titleField = new JTextField();
        amountField = new JTextField();
        dateField = new JTextField(LocalDate.now().toString());
        descriptionArea = new JTextArea(2, 15);

        form.add(new JLabel("Travel Group:"));
        form.add(groupBox);
        form.add(new JLabel("Paid By:"));
        form.add(payerBox);
        form.add(new JLabel("Expense Title:"));
        form.add(titleField);
        form.add(new JLabel("Amount:"));
        form.add(amountField);
        form.add(new JLabel("Date (YYYY-MM-DD):"));
        form.add(dateField);
        form.add(new JLabel("Description:"));
        form.add(new JScrollPane(descriptionArea));

        JButton saveButton = new JButton("Save Expense");
        form.add(saveButton);

        add(form, BorderLayout.NORTH);

        model = new DefaultTableModel(
            new String[]{"ID", "Group", "Paid By", "Title", "Amount", "Date"}, 0
        );
        expenseTable = new JTable(model);
        add(new JScrollPane(expenseTable), BorderLayout.CENTER);

        JButton backButton = MainDashboard.createBackToHomeButton(this, dashboard);
        JPanel bottomPanel = new JPanel();
        bottomPanel.add(backButton);
        add(bottomPanel, BorderLayout.SOUTH);

        loadGroups();

        groupBox.addActionListener(e -> {
            loadPayers();
            loadExpenses();
        });

        saveButton.addActionListener(e -> saveExpense());

        setVisible(true);
    }

    void loadGroups() {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                 "SELECT group_id, group_name FROM trip_groups WHERE group_status='ACTIVE'");
             ResultSet rs = ps.executeQuery()) {

            groupBox.removeAllItems();
            java.util.ArrayList<Integer> ids = new java.util.ArrayList<>();

            while (rs.next()) {
                ids.add(rs.getInt("group_id"));
                groupBox.addItem(rs.getString("group_name"));
            }

            groupIds = ids.stream().mapToInt(Integer::intValue).toArray();

            if (groupBox.getItemCount() > 0) {
                loadPayers();
                loadExpenses();
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    void loadPayers() {
        payerBox.removeAllItems();

        if (groupBox.getSelectedIndex() < 0) return;

        int groupId = groupIds[groupBox.getSelectedIndex()];

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
            	 "SELECT DISTINCT u.user_id, u.full_name " +
                 "FROM group_members gm JOIN users u ON gm.user_id=u.user_id " +
                 "WHERE gm.group_id=?")) {

            ps.setInt(1, groupId);

            try (ResultSet rs = ps.executeQuery()) {
                java.util.ArrayList<Integer> ids = new java.util.ArrayList<>();

                while (rs.next()) {
                    ids.add(rs.getInt("user_id"));
                    payerBox.addItem(rs.getString("full_name"));
                }

                payerIds = ids.stream().mapToInt(Integer::intValue).toArray();
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }


void saveExpense() {
    try {
        if (groupBox.getSelectedIndex() < 0 ||
            payerBox.getSelectedIndex() < 0) {
            JOptionPane.showMessageDialog(this,
                "Select a group and payer first.");
            return;
        }

        String title = titleField.getText().trim();

        if (title.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Enter expense title.");
            return;
        }

        BigDecimal amount = new BigDecimal(amountField.getText().trim())
                .setScale(2, java.math.RoundingMode.HALF_UP);

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            JOptionPane.showMessageDialog(this,
                "Amount must be greater than zero.");
            return;
        }

        Date date = Date.valueOf(dateField.getText().trim());

        int groupId = groupIds[groupBox.getSelectedIndex()];
        int payerId = payerIds[payerBox.getSelectedIndex()];

        try (Connection con = DBConnection.getConnection()) {

            con.setAutoCommit(false);

            try {
                // Insert the expense
                String expenseSql =
                    "INSERT INTO shared_expenses " +
                    "(group_id, paid_by, expense_title, amount, expense_date, description) " +
                    "VALUES (?, ?, ?, ?, ?, ?)";

                int expenseId;

                try (PreparedStatement ps = con.prepareStatement(
                        expenseSql, Statement.RETURN_GENERATED_KEYS)) {

                    ps.setInt(1, groupId);
                    ps.setInt(2, payerId);
                    ps.setString(3, title);
                    ps.setBigDecimal(4, amount);
                    ps.setDate(5, date);
                    ps.setString(6, descriptionArea.getText().trim());

                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Expense ID not generated.");
                        }
                        expenseId = keys.getInt(1);
                    }
                }

                // Get all group members
                java.util.ArrayList<Integer> members =
                    new java.util.ArrayList<>();

                String memberSql =
                    "SELECT DISTINCT user_id FROM group_members WHERE group_id=?";

                try (PreparedStatement ps = con.prepareStatement(memberSql)) {
                    ps.setInt(1, groupId);

                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            members.add(rs.getInt("user_id"));
                        }
                    }
                }

                if (members.isEmpty()) {
                    throw new SQLException("No members found in this group.");
                }

                // Divide amount equally in paise
                long totalPaise = amount
                    .movePointRight(2)
                    .longValueExact();

                long baseShare = totalPaise / members.size();
                long remainder = totalPaise % members.size();

                String splitSql =
                    "INSERT INTO expense_splits " +
                    "(expense_id, user_id, share_amount, payment_status) " +
                    "VALUES (?, ?, ?, 'PENDING')";

                try (PreparedStatement ps = con.prepareStatement(splitSql)) {

                    for (int i = 0; i < members.size(); i++) {
                        long sharePaise = baseShare;

                        if (i < remainder) {
                            sharePaise++;
                        }

                        BigDecimal share = BigDecimal.valueOf(sharePaise, 2);

                        ps.setInt(1, expenseId);
                        ps.setInt(2, members.get(i));
                        ps.setBigDecimal(3, share);
                        ps.addBatch();
                    }

                    ps.executeBatch();
                }

                con.commit();

                JOptionPane.showMessageDialog(this,
                    "Expense saved and divided among " +
                    members.size() + " members!");

                titleField.setText("");
                amountField.setText("");
                descriptionArea.setText("");

                loadExpenses();

            } catch (Exception ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }

    } catch (IllegalArgumentException ex) {
        JOptionPane.showMessageDialog(this,
            "Enter a valid amount and date (YYYY-MM-DD).");
    } catch (Exception ex) {
        JOptionPane.showMessageDialog(this, ex.getMessage());
    }
}

    void loadExpenses() {
        model.setRowCount(0);

        if (groupBox.getSelectedIndex() < 0) return;

        int groupId = groupIds[groupBox.getSelectedIndex()];

        String sql = "SELECT se.expense_id, tg.group_name, u.full_name, "  +
            "se.expense_title, se.amount, se.expense_date " +
            "FROM shared_expenses se " +
            "JOIN trip_groups tg ON se.group_id=tg.group_id " +
            "JOIN users u ON se.paid_by=u.user_id " +
            "WHERE se.group_id=? ORDER BY se.expense_id DESC";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, groupId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    model.addRow(new Object[]{
                        rs.getInt("expense_id"),
                        rs.getString("group_name"),
                        rs.getString("full_name"),
                        rs.getString("expense_title"),
                        rs.getDouble("amount"),
                        rs.getDate("expense_date")
                    });
                }
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(SharedExpenseFrame::new);
    }
}
