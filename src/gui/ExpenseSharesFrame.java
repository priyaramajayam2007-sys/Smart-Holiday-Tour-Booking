package gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;

/**
 * Admin-only module to view individual member expense splits for a travel group
 * and update payment statuses (PENDING / PAID) in expense_splits.
 */
public class ExpenseSharesFrame extends JFrame {

    private UserSession session;

    private JComboBox<GroupItem> groupBox;
    private JTable expenseTable;
    private DefaultTableModel expenseModel;
    private JTable sharesTable;
    private DefaultTableModel sharesModel;

    private JLabel totalExpenseLabel;
    private JLabel totalPaidLabel;
    private JLabel totalPendingLabel;
    private JLabel statusInfoLabel;
    private boolean isPopulatingGroups = false;

    public ExpenseSharesFrame() {
        this(null);
    }

    public ExpenseSharesFrame(MainDashboard dashboard) {
        this.session = MainDashboard.requireSession(this, dashboard, true);
        if (this.session == null) {
            return;
        }

        setTitle("Individual Member Expense Shares");
        setSize(950, 650);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Top section: heading + group selection
        JPanel northPanel = new JPanel(new BorderLayout(8, 8));
        northPanel.setBorder(BorderFactory.createEmptyBorder(15, 20, 5, 20));

        JLabel heading = new JLabel(
            "EXPENSE SHARES MANAGEMENT", SwingConstants.CENTER
        );
        heading.setFont(new Font("Arial", Font.BOLD, 22));
        northPanel.add(heading, BorderLayout.NORTH);

        JPanel groupPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 8));
        groupPanel.add(new JLabel("Select Travel Group:"));

        groupBox = new JComboBox<>();
        groupBox.setPreferredSize(new Dimension(280, 28));
        groupPanel.add(groupBox);

        JButton refreshBtn = new JButton("Refresh");
        groupPanel.add(refreshBtn);

        statusInfoLabel = new JLabel(" ");
        statusInfoLabel.setForeground(new Color(40, 90, 140));
        groupPanel.add(statusInfoLabel);

        northPanel.add(groupPanel, BorderLayout.SOUTH);
        add(northPanel, BorderLayout.NORTH);

        // Center section: Shared Expenses table (top) + Member Shares table (bottom)
        expenseModel = new DefaultTableModel(
            new String[]{"Expense ID", "Expense Title", "Paid By", "Total Amount", "Date"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        expenseTable = new JTable(expenseModel);
        expenseTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane expenseScroll = new JScrollPane(expenseTable);
        expenseScroll.setBorder(BorderFactory.createTitledBorder("Shared Expenses in Selected Group"));

        sharesModel = new DefaultTableModel(
            new String[]{
                "Split ID", "Member ID", "Member Name",
                "Expense Title", "Total Expense", "Individual Share", "Payment Status"
            }, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        sharesTable = new JTable(sharesModel);
        sharesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane sharesScroll = new JScrollPane(sharesTable);
        sharesScroll.setBorder(BorderFactory.createTitledBorder("Individual Member Shares"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, expenseScroll, sharesScroll);
        splitPane.setDividerLocation(180);
        splitPane.setResizeWeight(0.35);
        splitPane.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));
        add(splitPane, BorderLayout.CENTER);

        // Bottom section: Summary totals + Action buttons + Back to Home
        JPanel southPanel = new JPanel(new BorderLayout(8, 8));
        southPanel.setBorder(BorderFactory.createEmptyBorder(5, 20, 15, 20));

        JPanel summaryPanel = new JPanel(new GridLayout(1, 3, 15, 5));
        summaryPanel.setBorder(BorderFactory.createTitledBorder("Selected Expense Summary"));

        totalExpenseLabel = new JLabel("Total Expense: Rs. 0.00", SwingConstants.CENTER);
        totalExpenseLabel.setFont(new Font("Arial", Font.BOLD, 13));

        totalPaidLabel = new JLabel("Total Paid: Rs. 0.00", SwingConstants.CENTER);
        totalPaidLabel.setFont(new Font("Arial", Font.BOLD, 13));
        totalPaidLabel.setForeground(new Color(25, 120, 60));

        totalPendingLabel = new JLabel("Total Pending: Rs. 0.00", SwingConstants.CENTER);
        totalPendingLabel.setFont(new Font("Arial", Font.BOLD, 13));
        totalPendingLabel.setForeground(new Color(180, 75, 30));

        summaryPanel.add(totalExpenseLabel);
        summaryPanel.add(totalPaidLabel);
        summaryPanel.add(totalPendingLabel);

        southPanel.add(summaryPanel, BorderLayout.NORTH);

        JPanel buttons = new JPanel();
        JButton markPaidBtn = new JButton("Mark as PAID");
        JButton markPendingBtn = new JButton("Mark as PENDING");
        JButton backBtn = MainDashboard.createBackToHomeButton(this, dashboard);
        JButton closeBtn = new JButton("Close");

        buttons.add(markPaidBtn);
        buttons.add(markPendingBtn);
        buttons.add(backBtn);
        buttons.add(closeBtn);

        southPanel.add(buttons, BorderLayout.SOUTH);
        add(southPanel, BorderLayout.SOUTH);

        // Listeners
        groupBox.addActionListener(e -> {
            if (!isPopulatingGroups) {
                loadExpenses();
            }
        });

        expenseTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadMemberShares();
            }
        });

        refreshBtn.addActionListener(e -> reloadCurrentView());
        markPaidBtn.addActionListener(e -> updateShareStatus("PAID"));
        markPendingBtn.addActionListener(e -> updateShareStatus("PENDING"));
        closeBtn.addActionListener(e -> dispose());

        loadGroups();
        setVisible(true);
    }

    static class GroupItem {
        final int groupId;
        final String groupName;

        GroupItem(int groupId, String groupName) {
            this.groupId = groupId;
            this.groupName = groupName;
        }

        @Override
        public String toString() {
            return groupId + " - " + groupName;
        }
    }

    private void reloadCurrentView() {
        GroupItem selectedGroup = (GroupItem) groupBox.getSelectedItem();
        int selectedGroupId = selectedGroup != null ? selectedGroup.groupId : -1;
        int selectedExpenseId = getSelectedExpenseId();
        loadGroups(selectedGroupId);
        selectExpenseById(selectedExpenseId);
    }

    private void loadGroups() {
        loadGroups(-1);
    }

    private void loadGroups(int selectGroupId) {
        isPopulatingGroups = true;
        try {
            groupBox.removeAllItems();
            expenseModel.setRowCount(0);
            sharesModel.setRowCount(0);
            resetSummary();

            String sql = "SELECT group_id, group_name FROM trip_groups " +
                         "WHERE group_status = 'ACTIVE' ORDER BY group_id DESC";

            ArrayList<GroupItem> groups = new ArrayList<>();
            try (Connection con = DBConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    groups.add(new GroupItem(
                        rs.getInt("group_id"),
                        rs.getString("group_name")
                    ));
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                    "Failed to load travel groups: " + ex.getMessage(),
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (groups.isEmpty()) {
                statusInfoLabel.setText("No active travel groups found.");
                return;
            }

            int indexToSelect = 0;
            for (int i = 0; i < groups.size(); i++) {
                GroupItem item = groups.get(i);
                groupBox.addItem(item);
                if (item.groupId == selectGroupId) {
                    indexToSelect = i;
                }
            }
            groupBox.setSelectedIndex(indexToSelect);
            statusInfoLabel.setText(" ");
        } finally {
            isPopulatingGroups = false;
        }
        loadExpenses();
    }

    private void loadExpenses() {
        expenseModel.setRowCount(0);
        sharesModel.setRowCount(0);
        resetSummary();

        GroupItem group = (GroupItem) groupBox.getSelectedItem();
        if (group == null) {
            return;
        }

        String sql = "SELECT se.expense_id, se.expense_title, u.full_name AS paid_by_name, " +
                     "se.amount, se.expense_date " +
                     "FROM shared_expenses se " +
                     "JOIN users u ON se.paid_by = u.user_id " +
                     "WHERE se.group_id = ? " +
                     "ORDER BY se.expense_id DESC";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, group.groupId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal amount = rs.getBigDecimal("amount");
                    if (amount != null) {
                        amount = amount.setScale(2, RoundingMode.HALF_UP);
                    }
                    expenseModel.addRow(new Object[]{
                        rs.getInt("expense_id"),
                        rs.getString("expense_title"),
                        rs.getString("paid_by_name"),
                        amount,
                        rs.getDate("expense_date")
                    });
                }
            }

            if (expenseModel.getRowCount() == 0) {
                statusInfoLabel.setText("No shared expenses recorded for this group.");
            } else {
                statusInfoLabel.setText("Select an expense below to view member shares.");
                expenseTable.setRowSelectionInterval(0, 0);
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Failed to load shared expenses: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadMemberShares() {
        sharesModel.setRowCount(0);
        resetSummary();

        int selectedRow = expenseTable.getSelectedRow();
        if (selectedRow < 0) {
            return;
        }

        int expenseId = (int) expenseModel.getValueAt(selectedRow, 0);
        BigDecimal selectedExpenseAmount = (BigDecimal) expenseModel.getValueAt(selectedRow, 3);
        if (selectedExpenseAmount == null) {
            selectedExpenseAmount = BigDecimal.ZERO;
        }
        selectedExpenseAmount = selectedExpenseAmount.setScale(2, RoundingMode.HALF_UP);

        String sql = "SELECT es.split_id, u.user_id, u.full_name, se.expense_title, " +
                     "se.amount AS total_amount, es.share_amount, es.payment_status " +
                     "FROM expense_splits es " +
                     "JOIN shared_expenses se ON es.expense_id = se.expense_id " +
                     "JOIN users u ON es.user_id = u.user_id " +
                     "WHERE es.expense_id = ? " +
                     "ORDER BY u.full_name, es.split_id";

        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalPending = BigDecimal.ZERO;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, expenseId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal totalAmt = rs.getBigDecimal("total_amount")
                        .setScale(2, RoundingMode.HALF_UP);
                    BigDecimal shareAmt = rs.getBigDecimal("share_amount")
                        .setScale(2, RoundingMode.HALF_UP);
                    String status = rs.getString("payment_status");

                    if ("PAID".equalsIgnoreCase(status)) {
                        totalPaid = totalPaid.add(shareAmt);
                    } else {
                        totalPending = totalPending.add(shareAmt);
                    }

                    sharesModel.addRow(new Object[]{
                        rs.getInt("split_id"),
                        rs.getInt("user_id"),
                        rs.getString("full_name"),
                        rs.getString("expense_title"),
                        totalAmt,
                        shareAmt,
                        status
                    });
                }
            }

            totalExpenseLabel.setText("Total Expense: Rs. " + selectedExpenseAmount.toPlainString());
            totalPaidLabel.setText("Total Paid: Rs. " + totalPaid.setScale(2, RoundingMode.HALF_UP).toPlainString());
            totalPendingLabel.setText("Total Pending: Rs. " + totalPending.setScale(2, RoundingMode.HALF_UP).toPlainString());

            if (sharesModel.getRowCount() == 0) {
                statusInfoLabel.setText("No individual split records found for the selected expense.");
            } else {
                statusInfoLabel.setText("Showing " + sharesModel.getRowCount() + " member share(s).");
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Failed to load member shares: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateShareStatus(String targetStatus) {
        if (session == null || !session.isAdmin()) {
            JOptionPane.showMessageDialog(this,
                "Access denied. Administrator privileges are required.");
            return;
        }

        int row = sharesTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this,
                "Please select a member share row first.");
            return;
        }

        int splitId = (int) sharesModel.getValueAt(row, 0);
        String memberName = String.valueOf(sharesModel.getValueAt(row, 2));
        String currentStatus = String.valueOf(sharesModel.getValueAt(row, 6));

        if (targetStatus.equalsIgnoreCase(currentStatus)) {
            JOptionPane.showMessageDialog(this,
                memberName + "'s share is already marked as " + targetStatus + ".");
            return;
        }

        String checkSql = "SELECT payment_status FROM expense_splits WHERE split_id = ?";
        String updateSql = "UPDATE expense_splits SET payment_status = ? WHERE split_id = ?";

        try (Connection con = DBConnection.getConnection()) {
            try (PreparedStatement checkPs = con.prepareStatement(checkSql)) {
                checkPs.setInt(1, splitId);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (!rs.next()) {
                        JOptionPane.showMessageDialog(this,
                            "Selected share record no longer exists.");
                        loadMemberShares();
                        return;
                    }
                    String dbStatus = rs.getString("payment_status");
                    if (targetStatus.equalsIgnoreCase(dbStatus)) {
                        JOptionPane.showMessageDialog(this,
                            memberName + "'s share is already marked as " + targetStatus + ".");
                        loadMemberShares();
                        return;
                    }
                }
            }

            try (PreparedStatement updatePs = con.prepareStatement(updateSql)) {
                updatePs.setString(1, targetStatus);
                updatePs.setInt(2, splitId);
                int updated = updatePs.executeUpdate();
                if (updated == 0) {
                    JOptionPane.showMessageDialog(this,
                        "No record was updated.");
                    return;
                }
            }

            loadMemberShares();
            selectShareBySplitId(splitId);

            JOptionPane.showMessageDialog(this,
                "Updated " + memberName + "'s share status to " + targetStatus + ".");

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Failed to update payment status: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private int getSelectedExpenseId() {
        int row = expenseTable.getSelectedRow();
        return row >= 0 ? (int) expenseModel.getValueAt(row, 0) : -1;
    }

    private void selectExpenseById(int expenseId) {
        if (expenseId < 0) {
            return;
        }
        for (int i = 0; i < expenseModel.getRowCount(); i++) {
            if ((int) expenseModel.getValueAt(i, 0) == expenseId) {
                expenseTable.setRowSelectionInterval(i, i);
                return;
            }
        }
    }

    private void selectShareBySplitId(int splitId) {
        for (int i = 0; i < sharesModel.getRowCount(); i++) {
            if ((int) sharesModel.getValueAt(i, 0) == splitId) {
                sharesTable.setRowSelectionInterval(i, i);
                return;
            }
        }
    }

    private void resetSummary() {
        totalExpenseLabel.setText("Total Expense: Rs. 0.00");
        totalPaidLabel.setText("Total Paid: Rs. 0.00");
        totalPendingLabel.setText("Total Pending: Rs. 0.00");
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(ExpenseSharesFrame::new);
    }
}
