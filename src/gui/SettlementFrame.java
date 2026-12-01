package gui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin-only module for calculating group member net balances from shared expenses,
 * allocated splits, and COMPLETED settlements, and recording full or partial settlements.
 */
public class SettlementFrame extends JFrame {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private UserSession session;

    JComboBox<String> groupBox;
    JComboBox<String> fromBox, toBox;
    JTextField amountField;
    JTable table;
    DefaultTableModel model;

    private JTable balanceTable;
    private DefaultTableModel balanceModel;
    private JTextArea summaryArea;
    private JLabel statusLabel;
    private boolean isPopulatingGroups = false;

    int[] groupIds;
    int[] memberIds;

    public SettlementFrame() {
        this(null);
    }

    public SettlementFrame(MainDashboard dashboard) {
        this.session = MainDashboard.requireSession(this, dashboard, true);
        if (this.session == null) {
            return;
        }

        setTitle("Travel Settlement Management");
        setSize(980, 720);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // North: Heading, Group selection, and Record Settlement form
        JPanel northPanel = new JPanel(new BorderLayout(8, 8));
        northPanel.setBorder(BorderFactory.createEmptyBorder(12, 16, 4, 16));

        JLabel heading = new JLabel(
            "TRAVEL SETTLEMENT MANAGEMENT", SwingConstants.CENTER
        );
        heading.setFont(new Font("Arial", Font.BOLD, 22));
        northPanel.add(heading, BorderLayout.NORTH);

        JPanel groupPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        groupPanel.add(new JLabel("Travel Group:"));
        groupBox = new JComboBox<>();
        groupBox.setPreferredSize(new Dimension(260, 26));
        groupPanel.add(groupBox);

        JButton refreshButton = new JButton("Refresh");
        groupPanel.add(refreshButton);

        statusLabel = new JLabel(" ");
        statusLabel.setForeground(new Color(40, 90, 140));
        groupPanel.add(statusLabel);

        JPanel form = new JPanel(new GridLayout(4, 2, 10, 6));
        form.setBorder(BorderFactory.createTitledBorder("Record Settlement (Full or Partial)"));

        fromBox = new JComboBox<>();
        toBox = new JComboBox<>();
        amountField = new JTextField();
        JButton saveButton = new JButton("Record Payment");

        form.add(new JLabel("Paid By (Sender / Debtor):"));
        form.add(fromBox);
        form.add(new JLabel("Received By (Receiver / Creditor):"));
        form.add(toBox);
        form.add(new JLabel("Settlement Amount (Rs.):"));
        form.add(amountField);
        form.add(new JLabel("Action:"));
        form.add(saveButton);

        JLabel noteLabel = new JLabel(
            "Note: COMPLETED settlements adjust member net balances (supporting partial payments). " +
            "Individual split statuses (PAID/PENDING) remain managed separately in Expense Shares."
        );
        noteLabel.setFont(new Font("Arial", Font.ITALIC, 11));
        noteLabel.setForeground(new Color(70, 70, 70));
        noteLabel.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));

        JPanel controlsWrapper = new JPanel(new BorderLayout(6, 6));
        controlsWrapper.add(groupPanel, BorderLayout.NORTH);
        controlsWrapper.add(form, BorderLayout.CENTER);
        controlsWrapper.add(noteLabel, BorderLayout.SOUTH);

        northPanel.add(controlsWrapper, BorderLayout.CENTER);
        add(northPanel, BorderLayout.NORTH);

        // Center: Member Balances + Suggested Settlements (top) and Settlement History (bottom)
        balanceModel = new DefaultTableModel(
            new String[]{
                "Member", "Paid Expenses", "Allocated Shares",
                "Completed Sent", "Completed Received", "Net Balance", "Balance Status"
            }, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        balanceTable = new JTable(balanceModel);
        JScrollPane balanceScroll = new JScrollPane(balanceTable);
        balanceScroll.setBorder(BorderFactory.createTitledBorder("Member Net Balances"));

        summaryArea = new JTextArea(4, 40);
        summaryArea.setEditable(false);
        summaryArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        summaryArea.setBackground(new Color(248, 250, 252));
        JScrollPane summaryScroll = new JScrollPane(summaryArea);
        summaryScroll.setBorder(BorderFactory.createTitledBorder("Who Owes Whom & Suggested Settlements"));

        JPanel balancesPanel = new JPanel(new BorderLayout(6, 6));
        balancesPanel.add(balanceScroll, BorderLayout.CENTER);
        balancesPanel.add(summaryScroll, BorderLayout.SOUTH);

        model = new DefaultTableModel(
            new String[]{"ID", "From User", "To User", "Amount", "Status"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(model);
        JScrollPane historyScroll = new JScrollPane(table);
        historyScroll.setBorder(BorderFactory.createTitledBorder("Settlement History"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, balancesPanel, historyScroll);
        splitPane.setDividerLocation(270);
        splitPane.setResizeWeight(0.6);
        splitPane.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
        add(splitPane, BorderLayout.CENTER);

        // South: Back to Home and Close
        JButton backButton = MainDashboard.createBackToHomeButton(this, dashboard);
        JButton closeButton = new JButton("Close");
        closeButton.addActionListener(e -> dispose());

        JPanel bottomPanel = new JPanel();
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(2, 10, 10, 10));
        bottomPanel.add(backButton);
        bottomPanel.add(closeButton);
        add(bottomPanel, BorderLayout.SOUTH);

        // Listeners
        groupBox.addActionListener(e -> {
            if (!isPopulatingGroups) {
                refreshSelectedGroupData();
            }
        });
        refreshButton.addActionListener(e -> reloadAll());
        saveButton.addActionListener(e -> saveSettlement());

        loadGroups();
        setVisible(true);
    }

    static class MemberBalance {
        final int userId;
        final String fullName;
        BigDecimal totalPaid = ZERO;
        BigDecimal totalShares = ZERO;
        BigDecimal completedSent = ZERO;
        BigDecimal completedReceived = ZERO;

        MemberBalance(int userId, String fullName) {
            this.userId = userId;
            this.fullName = fullName;
        }

        BigDecimal getNetBalance() {
            return totalPaid
                .subtract(totalShares)
                .add(completedSent)
                .subtract(completedReceived)
                .setScale(2, RoundingMode.HALF_UP);
        }
    }

    private void reloadAll() {
        int currentGroupId = getSelectedGroupId();
        loadGroups(currentGroupId);
    }

    private int getSelectedGroupId() {
        int idx = groupBox.getSelectedIndex();
        if (groupIds == null || idx < 0 || idx >= groupIds.length) {
            return -1;
        }
        return groupIds[idx];
    }

    void loadGroups() {
        loadGroups(-1);
    }

    private void loadGroups(int selectGroupId) {
        isPopulatingGroups = true;
        try {
            groupBox.removeAllItems();
            fromBox.removeAllItems();
            toBox.removeAllItems();
            balanceModel.setRowCount(0);
            model.setRowCount(0);
            summaryArea.setText("");
            memberIds = new int[0];

            ArrayList<Integer> ids = new ArrayList<>();
            String sql = "SELECT group_id, group_name FROM trip_groups " +
                         "WHERE group_status = 'ACTIVE' ORDER BY group_id DESC";

            try (Connection con = DBConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    ids.add(rs.getInt("group_id"));
                    groupBox.addItem(rs.getString("group_name"));
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                    "Failed to load groups: " + ex.getMessage(),
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE);
                groupIds = new int[0];
                return;
            }

            groupIds = ids.stream().mapToInt(Integer::intValue).toArray();

            if (groupIds.length == 0) {
                statusLabel.setText("No active travel groups found.");
                summaryArea.setText("No active travel groups available.");
                return;
            }

            int indexToSelect = 0;
            for (int i = 0; i < groupIds.length; i++) {
                if (groupIds[i] == selectGroupId) {
                    indexToSelect = i;
                    break;
                }
            }
            groupBox.setSelectedIndex(indexToSelect);
            statusLabel.setText(" ");
        } finally {
            isPopulatingGroups = false;
        }

        refreshSelectedGroupData();
    }

    private void refreshSelectedGroupData() {
        loadMembers();
        loadBalancesAndSuggestions();
        loadSettlements();
    }

    void loadMembers() {
        fromBox.removeAllItems();
        toBox.removeAllItems();
        memberIds = new int[0];

        int groupId = getSelectedGroupId();
        if (groupId < 0) return;

        String sql = "SELECT DISTINCT u.user_id, u.full_name " +
                     "FROM group_members gm " +
                     "JOIN users u ON gm.user_id = u.user_id " +
                     "WHERE gm.group_id = ? " +
                     "ORDER BY u.full_name, u.user_id";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, groupId);
            ArrayList<Integer> ids = new ArrayList<>();

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt("user_id"));
                    String name = rs.getString("full_name");
                    fromBox.addItem(name);
                    toBox.addItem(name);
                }
            }

            memberIds = ids.stream().mapToInt(Integer::intValue).toArray();

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Failed to load group members: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Calculates net balances for all members of a group using:
     * Net Balance = (Total Paid - Total Allocated Shares) + Completed Sent - Completed Received.
     */
    private Map<Integer, MemberBalance> calculateGroupBalances(Connection con, int groupId) throws SQLException {
        Map<Integer, MemberBalance> balances = new LinkedHashMap<>();

        String membersSql =
            "SELECT DISTINCT u.user_id, u.full_name " +
            "FROM group_members gm " +
            "JOIN users u ON gm.user_id = u.user_id " +
            "WHERE gm.group_id = ? " +
            "ORDER BY u.full_name, u.user_id";

        try (PreparedStatement ps = con.prepareStatement(membersSql)) {
            ps.setInt(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int userId = rs.getInt("user_id");
                    balances.put(userId, new MemberBalance(userId, rs.getString("full_name")));
                }
            }
        }

        String paidSql =
            "SELECT paid_by, COALESCE(SUM(amount), 0) AS total_paid " +
            "FROM shared_expenses " +
            "WHERE group_id = ? " +
            "GROUP BY paid_by";

        try (PreparedStatement ps = con.prepareStatement(paidSql)) {
            ps.setInt(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MemberBalance mb = balances.get(rs.getInt("paid_by"));
                    if (mb != null) {
                        mb.totalPaid = rs.getBigDecimal("total_paid")
                            .setScale(2, RoundingMode.HALF_UP);
                    }
                }
            }
        }

        String sharesSql =
            "SELECT es.user_id, COALESCE(SUM(es.share_amount), 0) AS total_shares " +
            "FROM expense_splits es " +
            "JOIN shared_expenses se ON es.expense_id = se.expense_id " +
            "WHERE se.group_id = ? " +
            "GROUP BY es.user_id";

        try (PreparedStatement ps = con.prepareStatement(sharesSql)) {
            ps.setInt(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MemberBalance mb = balances.get(rs.getInt("user_id"));
                    if (mb != null) {
                        mb.totalShares = rs.getBigDecimal("total_shares")
                            .setScale(2, RoundingMode.HALF_UP);
                    }
                }
            }
        }

        String settlementsSql =
            "SELECT from_user, to_user, amount " +
            "FROM settlements " +
            "WHERE group_id = ? AND settlement_status = 'COMPLETED'";

        try (PreparedStatement ps = con.prepareStatement(settlementsSql)) {
            ps.setInt(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int fromUser = rs.getInt("from_user");
                    int toUser = rs.getInt("to_user");
                    BigDecimal amt = rs.getBigDecimal("amount")
                        .setScale(2, RoundingMode.HALF_UP);

                    MemberBalance sender = balances.get(fromUser);
                    if (sender != null) {
                        sender.completedSent = sender.completedSent.add(amt);
                    }

                    MemberBalance receiver = balances.get(toUser);
                    if (receiver != null) {
                        receiver.completedReceived = receiver.completedReceived.add(amt);
                    }
                }
            }
        }

        return balances;
    }

    private void loadBalancesAndSuggestions() {
        balanceModel.setRowCount(0);
        summaryArea.setText("");

        int groupId = getSelectedGroupId();
        if (groupId < 0) return;

        try (Connection con = DBConnection.getConnection()) {
            Map<Integer, MemberBalance> balances = calculateGroupBalances(con, groupId);

            if (balances.isEmpty()) {
                statusLabel.setText("No members found in this group.");
                summaryArea.setText("Add members to this travel group before calculating balances.");
                return;
            }

            List<MemberBalance> debtors = new ArrayList<>();
            List<MemberBalance> creditors = new ArrayList<>();

            for (MemberBalance mb : balances.values()) {
                BigDecimal net = mb.getNetBalance();
                String statusText;
                int cmp = net.compareTo(ZERO);
                if (cmp < 0) {
                    statusText = "Owes Rs. " + net.abs().toPlainString();
                    debtors.add(mb);
                } else if (cmp > 0) {
                    statusText = "Receives Rs. " + net.toPlainString();
                    creditors.add(mb);
                } else {
                    statusText = "Settled";
                }

                balanceModel.addRow(new Object[]{
                    mb.fullName,
                    mb.totalPaid,
                    mb.totalShares,
                    mb.completedSent,
                    mb.completedReceived,
                    net,
                    statusText
                });
            }

            summaryArea.setText(buildSettlementSummary(debtors, creditors));
            summaryArea.setCaretPosition(0);

            if (debtors.isEmpty() && creditors.isEmpty()) {
                statusLabel.setText("All group members are settled.");
            } else {
                statusLabel.setText("Outstanding balances calculated.");
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Failed to calculate member balances: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private String buildSettlementSummary(List<MemberBalance> debtors, List<MemberBalance> creditors) {
        if (debtors.isEmpty() && creditors.isEmpty()) {
            return "All members are settled (no pending group balances).";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Debtors (Owe): ");
        if (debtors.isEmpty()) {
            sb.append("None");
        } else {
            for (int i = 0; i < debtors.size(); i++) {
                MemberBalance d = debtors.get(i);
                if (i > 0) sb.append(", ");
                sb.append(d.fullName).append(" (Rs. ")
                  .append(d.getNetBalance().abs().toPlainString()).append(")");
            }
        }

        sb.append("\nCreditors (Receive): ");
        if (creditors.isEmpty()) {
            sb.append("None");
        } else {
            for (int i = 0; i < creditors.size(); i++) {
                MemberBalance c = creditors.get(i);
                if (i > 0) sb.append(", ");
                sb.append(c.fullName).append(" (Rs. ")
                  .append(c.getNetBalance().toPlainString()).append(")");
            }
        }

        // Compute suggested transfers without mutating MemberBalance objects
        class Entry {
            final String name;
            BigDecimal amount;
            Entry(String name, BigDecimal amount) {
                this.name = name;
                this.amount = amount;
            }
        }

        List<Entry> dList = new ArrayList<>();
        for (MemberBalance d : debtors) {
            dList.add(new Entry(d.fullName, d.getNetBalance().abs()));
        }
        List<Entry> cList = new ArrayList<>();
        for (MemberBalance c : creditors) {
            cList.add(new Entry(c.fullName, c.getNetBalance()));
        }

        dList.sort(Comparator.comparing((Entry e) -> e.amount).reversed());
        cList.sort(Comparator.comparing((Entry e) -> e.amount).reversed());

        sb.append("\nSuggested Settlements: ");
        int i = 0, j = 0;
        boolean any = false;
        while (i < dList.size() && j < cList.size()) {
            Entry d = dList.get(i);
            Entry c = cList.get(j);
            BigDecimal pay = d.amount.min(c.amount).setScale(2, RoundingMode.HALF_UP);
            if (pay.compareTo(ZERO) > 0) {
                if (any) sb.append(" | ");
                sb.append(d.name).append(" -> ").append(c.name)
                  .append(": Rs. ").append(pay.toPlainString());
                any = true;
            }
            d.amount = d.amount.subtract(pay).setScale(2, RoundingMode.HALF_UP);
            c.amount = c.amount.subtract(pay).setScale(2, RoundingMode.HALF_UP);
            if (d.amount.compareTo(ZERO) <= 0) i++;
            if (c.amount.compareTo(ZERO) <= 0) j++;
        }
        if (!any) {
            sb.append("None");
        }

        return sb.toString();
    }

    void saveSettlement() {
        if (session == null || !session.isAdmin()) {
            JOptionPane.showMessageDialog(this,
                "Access denied. Administrator privileges are required.");
            return;
        }

        int groupId = getSelectedGroupId();
        if (groupId < 0 ||
            fromBox.getSelectedIndex() < 0 ||
            toBox.getSelectedIndex() < 0 ||
            memberIds == null || memberIds.length == 0) {
            JOptionPane.showMessageDialog(this,
                "Select a group and both members.");
            return;
        }

        int fromId = memberIds[fromBox.getSelectedIndex()];
        int toId = memberIds[toBox.getSelectedIndex()];

        if (fromId == toId) {
            JOptionPane.showMessageDialog(this,
                "Sender and receiver must be different.");
            return;
        }

        String rawAmount = amountField.getText().trim();
        if (rawAmount.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Enter a settlement amount.");
            return;
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(rawAmount).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this,
                "Enter a valid numeric settlement amount.");
            return;
        }

        if (amount.compareTo(ZERO) <= 0) {
            JOptionPane.showMessageDialog(this,
                "Enter an amount greater than zero.");
            return;
        }

        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);

            try {
                // Serialize concurrent settlements on the selected group
                String lockGroupSql = "SELECT group_id FROM trip_groups WHERE group_id = ? FOR UPDATE";
                try (PreparedStatement lockPs = con.prepareStatement(lockGroupSql)) {
                    lockPs.setInt(1, groupId);
                    try (ResultSet lockRs = lockPs.executeQuery()) {
                        if (!lockRs.next()) {
                            throw new IllegalStateException("Selected travel group does not exist.");
                        }
                    }
                }

                // Recalculate live balances from database inside the transaction
                Map<Integer, MemberBalance> balances = calculateGroupBalances(con, groupId);

                MemberBalance sender = balances.get(fromId);
                MemberBalance receiver = balances.get(toId);

                if (sender == null || receiver == null) {
                    throw new IllegalStateException(
                        "Both sender and receiver must belong to the selected travel group.");
                }

                BigDecimal senderNet = sender.getNetBalance();
                BigDecimal receiverNet = receiver.getNetBalance();

                if (senderNet.compareTo(ZERO) >= 0) {
                    throw new IllegalStateException(
                        sender.fullName + " does not owe money (current net balance: Rs. " +
                        senderNet.toPlainString() + ").");
                }

                if (receiverNet.compareTo(ZERO) <= 0) {
                    throw new IllegalStateException(
                        receiver.fullName + " is not owed money (current net balance: Rs. " +
                        receiverNet.toPlainString() + ").");
                }

                BigDecimal senderOwes = senderNet.abs();
                if (amount.compareTo(senderOwes) > 0) {
                    throw new IllegalStateException(
                        "Amount Rs. " + amount.toPlainString() + " exceeds what " +
                        sender.fullName + " owes (Rs. " + senderOwes.toPlainString() + ").");
                }

                if (amount.compareTo(receiverNet) > 0) {
                    throw new IllegalStateException(
                        "Amount Rs. " + amount.toPlainString() + " exceeds what " +
                        receiver.fullName + " should receive (Rs. " + receiverNet.toPlainString() + ").");
                }

                String insertSql =
                    "INSERT INTO settlements " +
                    "(group_id, from_user, to_user, amount, settlement_status) " +
                    "VALUES (?, ?, ?, ?, 'COMPLETED')";

                try (PreparedStatement ps = con.prepareStatement(insertSql)) {
                    ps.setInt(1, groupId);
                    ps.setInt(2, fromId);
                    ps.setInt(3, toId);
                    ps.setBigDecimal(4, amount);
                    ps.executeUpdate();
                }

                con.commit();

                JOptionPane.showMessageDialog(this,
                    "Settlement of Rs. " + amount.toPlainString() + " recorded from " +
                    sender.fullName + " to " + receiver.fullName + "!");

                amountField.setText("");
                refreshSelectedGroupData();

            } catch (IllegalStateException ex) {
                con.rollback();
                JOptionPane.showMessageDialog(this,
                    ex.getMessage(),
                    "Invalid Settlement",
                    JOptionPane.WARNING_MESSAGE);
            } catch (Exception ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Failed to record settlement: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    void loadSettlements() {
        model.setRowCount(0);

        int groupId = getSelectedGroupId();
        if (groupId < 0) return;

        String sql = "SELECT s.settlement_id, u1.full_name AS sender, " +
            "u2.full_name AS receiver, s.amount, s.settlement_status " +
            "FROM settlements s " +
            "JOIN users u1 ON s.from_user=u1.user_id " +
            "JOIN users u2 ON s.to_user=u2.user_id " +
            "WHERE s.group_id=? ORDER BY s.settlement_id DESC";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, groupId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal amt = rs.getBigDecimal("amount");
                    if (amt != null) {
                        amt = amt.setScale(2, RoundingMode.HALF_UP);
                    }
                    model.addRow(new Object[]{
                        rs.getInt("settlement_id"),
                        rs.getString("sender"),
                        rs.getString("receiver"),
                        amt,
                        rs.getString("settlement_status")
                    });
                }
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Failed to load settlement history: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(SettlementFrame::new);
    }
}
