package gui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Modern role-based main dashboard with live MySQL summary cards,
 * grouped module navigation cards, session display, Logout, and Exit controls.
 */
public class MainDashboard extends JFrame {

    private static final Color NAVY_HEADER = new Color(22, 50, 79);
    private static final Color CANVAS_BG = new Color(241, 245, 249);
    private static final Color CARD_BG = Color.WHITE;
    private static final Color CARD_HOVER_BG = new Color(240, 247, 255);
    private static final Color CARD_BORDER = new Color(203, 213, 225);
    private static final Color TEXT_PRIMARY = new Color(15, 23, 42);
    private static final Color TEXT_MUTED = new Color(100, 116, 139);

    private static final Color ACCENT_TEAL = new Color(13, 148, 136);
    private static final Color ACCENT_BLUE = new Color(37, 99, 235);
    private static final Color ACCENT_INDIGO = new Color(99, 102, 241);
    private static final Color ACCENT_AMBER = new Color(217, 119, 6);
    private static final Color ACCENT_ROSE = new Color(220, 38, 38);
    private static final Color ACCENT_SLATE = new Color(71, 85, 105);

    private UserSession session;

    private JLabel activePackagesValueLabel;
    private JLabel totalBookingsValueLabel;
    private JLabel activeGroupsValueLabel;
    private JLabel sharedExpensesValueLabel;
    private JLabel summaryStatusLabel;

    public MainDashboard() {
        SwingUtilities.invokeLater(LoginFrame::new);
        dispose();
    }

    public MainDashboard(UserSession session) {
        if (session == null) {
            SwingUtilities.invokeLater(LoginFrame::new);
            dispose();
            return;
        }
        this.session = session;

        setTitle("Holiday Tour Package Booking System");
        setSize(1060, 720);
        setMinimumSize(new Dimension(820, 580));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(CANVAS_BG);

        add(createHeaderPanel(), BorderLayout.NORTH);
        add(createScrollableBody(), BorderLayout.CENTER);

        refreshSummaryCards();
        setVisible(true);
    }

    private JPanel createHeaderPanel() {
        JPanel headerPanel = new JPanel(new BorderLayout(15, 10));
        headerPanel.setBackground(NAVY_HEADER);
        headerPanel.setBorder(BorderFactory.createEmptyBorder(18, 28, 18, 28));

        // Left: Application title and subtitle
        JPanel titleBox = new JPanel();
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        titleBox.setOpaque(false);

        JLabel titleLabel = new JLabel("HOLIDAY TOUR PACKAGE BOOKING SYSTEM");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 21));
        titleLabel.setForeground(Color.WHITE);

        JLabel subtitleLabel = new JLabel(
            session.isAdmin()
                ? "Administrator Control Center"
                : "Customer Travel & Booking Portal"
        );
        subtitleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        subtitleLabel.setForeground(new Color(186, 210, 235));

        titleBox.add(titleLabel);
        titleBox.add(Box.createVerticalStrut(3));
        titleBox.add(subtitleLabel);

        // Right: User name, role badge, Refresh, Logout, Exit
        JPanel userControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        userControls.setOpaque(false);

        JLabel userNameLabel = new JLabel(session.getFullName());
        userNameLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        userNameLabel.setForeground(Color.WHITE);

        JLabel roleBadge = new JLabel(session.getRole());
        roleBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        roleBadge.setForeground(Color.WHITE);
        roleBadge.setOpaque(true);
        roleBadge.setBackground(session.isAdmin() ? ACCENT_AMBER : ACCENT_TEAL);
        roleBadge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));

        JButton refreshBtn = createHeaderButton("Refresh", new Color(46, 86, 128));
        refreshBtn.addActionListener(e -> refreshSummaryCards());

        JButton logoutBtn = createHeaderButton("Logout", ACCENT_ROSE);
        logoutBtn.addActionListener(e -> logout());

        JButton exitBtn = createHeaderButton("Exit", ACCENT_SLATE);
        exitBtn.addActionListener(e -> System.exit(0));

        userControls.add(userNameLabel);
        userControls.add(roleBadge);
        userControls.add(Box.createHorizontalStrut(6));
        userControls.add(refreshBtn);
        userControls.add(logoutBtn);
        userControls.add(exitBtn);

        headerPanel.add(titleBox, BorderLayout.WEST);
        headerPanel.add(userControls, BorderLayout.EAST);

        return headerPanel;
    }

    private JButton createHeaderButton(String text, Color bgColor) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setBackground(bgColor);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JScrollPane createScrollableBody() {
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(CANVAS_BG);
        body.setBorder(BorderFactory.createEmptyBorder(22, 28, 28, 28));

        // Overview Header + Status
        JPanel overviewHeader = new JPanel(new BorderLayout());
        overviewHeader.setOpaque(false);
        overviewHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        overviewHeader.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel overviewTitle = new JLabel("Live System Overview");
        overviewTitle.setFont(new Font("Segoe UI", Font.BOLD, 16));
        overviewTitle.setForeground(TEXT_PRIMARY);

        summaryStatusLabel = new JLabel(" ");
        summaryStatusLabel.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        summaryStatusLabel.setForeground(TEXT_MUTED);

        overviewHeader.add(overviewTitle, BorderLayout.WEST);
        overviewHeader.add(summaryStatusLabel, BorderLayout.EAST);

        body.add(overviewHeader);
        body.add(Box.createVerticalStrut(12));

        // 4 Live Summary Cards
        JPanel summaryGrid = new JPanel(new GridLayout(1, 4, 16, 16));
        summaryGrid.setOpaque(false);
        summaryGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        summaryGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        activePackagesValueLabel = new JLabel("--");
        totalBookingsValueLabel = new JLabel("--");
        activeGroupsValueLabel = new JLabel("--");
        sharedExpensesValueLabel = new JLabel("--");

        summaryGrid.add(createSummaryCard(
            "Active Packages",
            activePackagesValueLabel,
            "Available for booking",
            ACCENT_TEAL
        ));
        summaryGrid.add(createSummaryCard(
            "Total Bookings",
            totalBookingsValueLabel,
            session.isAdmin() ? "All customer bookings" : "Your recorded bookings",
            ACCENT_BLUE
        ));
        summaryGrid.add(createSummaryCard(
            "Active Groups",
            activeGroupsValueLabel,
            "Ongoing travel groups",
            ACCENT_INDIGO
        ));
        summaryGrid.add(createSummaryCard(
            "Total Shared Expenses",
            sharedExpensesValueLabel,
            "Recorded group expenses",
            ACCENT_AMBER
        ));

        body.add(summaryGrid);
        body.add(Box.createVerticalStrut(26));

        // Navigation Section 1: Tours & Bookings
        body.add(createSectionLabel("Tours & Bookings"));
        body.add(Box.createVerticalStrut(12));

        JPanel toursGrid = new JPanel(new GridLayout(0, 3, 18, 18));
        toursGrid.setOpaque(false);
        toursGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        if (session.isAdmin()) {
            toursGrid.add(createNavCard(
                "TP",
                "Manage Tour Packages",
                "View all packages and add new holiday packages with pricing and capacity.",
                ACCENT_TEAL,
                () -> new TourPackagesFrame(this)
            ));
            toursGrid.add(createNavCard(
                "BK",
                "Book a Tour",
                "Create confirmed or waitlisted bookings for new or existing customers.",
                ACCENT_BLUE,
                () -> new BookingFrame(this)
            ));
            toursGrid.add(createNavCard(
                "MB",
                "My Bookings",
                "Inspect all customer bookings and handle booking cancellations.",
                ACCENT_INDIGO,
                () -> new MyBookingsFrame(this)
            ));
        } else {
            toursGrid.add(createNavCard(
                "TP",
                "View Tour Packages",
                "Browse active tour packages, destinations, prices, and available slots.",
                ACCENT_TEAL,
                () -> new TourPackagesFrame(this)
            ));
            toursGrid.add(createNavCard(
                "BK",
                "Book a Tour",
                "Reserve spots on an active package using your logged-in profile.",
                ACCENT_BLUE,
                () -> new BookingFrame(this)
            ));
            toursGrid.add(createNavCard(
                "MB",
                "My Bookings",
                "View your booking history, statuses, and cancel eligible bookings.",
                ACCENT_INDIGO,
                () -> new MyBookingsFrame(this)
            ));
        }

        toursGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 155));
        body.add(toursGrid);

        // Navigation Section 2: Group & Expense Administration (ADMIN only)
        if (session.isAdmin()) {
            body.add(Box.createVerticalStrut(24));
            body.add(createSectionLabel("Group Travel, Shared Expenses & Settlements"));
            body.add(Box.createVerticalStrut(12));

            JPanel adminGrid = new JPanel(new GridLayout(0, 3, 18, 18));
            adminGrid.setOpaque(false);
            adminGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

            adminGrid.add(createNavCard(
                "TG",
                "Create Travel Group",
                "Create active travel groups linked to tour packages.",
                ACCENT_TEAL,
                () -> new GroupExpenseFrame(this)
            ));
            adminGrid.add(createNavCard(
                "GM",
                "Manage Group Members",
                "Add customers with confirmed bookings to travel groups.",
                ACCENT_BLUE,
                () -> new GroupMemberFrame(this)
            ));
            adminGrid.add(createNavCard(
                "SE",
                "Shared Expenses",
                "Record group expenses and automatically split shares equally.",
                ACCENT_INDIGO,
                () -> new SharedExpenseFrame(this)
            ));
            adminGrid.add(createNavCard(
                "ES",
                "Expense Shares",
                "Inspect individual member shares and update PAID / PENDING status.",
                ACCENT_AMBER,
                () -> new ExpenseSharesFrame(this)
            ));
            adminGrid.add(createNavCard(
                "SM",
                "Settlement Management",
                "View net member balances and record full or partial settlements.",
                ACCENT_ROSE,
                () -> new SettlementFrame(this)
            ));

            adminGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 320));
            body.add(adminGrid);
        }

        body.add(Box.createVerticalGlue());

        JScrollPane scrollPane = new JScrollPane(body);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        return scrollPane;
    }

    private JLabel createSectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.BOLD, 16));
        label.setForeground(TEXT_PRIMARY);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private JPanel createSummaryCard(String title, JLabel valueLabel, String subtitle, Color accent) {
        RoundedPanel card = new RoundedPanel(14, CARD_BG, CARD_BORDER);
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JPanel topStripe = new JPanel();
        topStripe.setBackground(accent);
        topStripe.setPreferredSize(new Dimension(10, 4));

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        titleLbl.setForeground(TEXT_MUTED);

        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 28));
        valueLabel.setForeground(accent);

        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        subLbl.setForeground(TEXT_MUTED);

        content.add(titleLbl);
        content.add(Box.createVerticalStrut(4));
        content.add(valueLabel);
        content.add(Box.createVerticalStrut(2));
        content.add(subLbl);

        card.add(topStripe, BorderLayout.NORTH);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private JPanel createNavCard(String badgeText, String title, String description,
                                 Color accent, Runnable action) {
        RoundedPanel card = new RoundedPanel(14, CARD_BG, CARD_BORDER);
        card.setLayout(new BorderLayout(12, 8));
        card.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        card.setPreferredSize(new Dimension(280, 135));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        // Left colored badge
        JLabel badge = new JLabel(badgeText, SwingConstants.CENTER);
        badge.setFont(new Font("Segoe UI", Font.BOLD, 14));
        badge.setForeground(Color.WHITE);
        badge.setOpaque(true);
        badge.setBackground(accent);
        badge.setPreferredSize(new Dimension(44, 44));

        JPanel badgeWrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        badgeWrapper.setOpaque(false);
        badgeWrapper.add(badge);

        // Center text
        JPanel textPanel = new JPanel();
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));
        textPanel.setOpaque(false);

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 15));
        titleLbl.setForeground(TEXT_PRIMARY);
        titleLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JTextArea descArea = new JTextArea(description);
        descArea.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        descArea.setForeground(TEXT_MUTED);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        descArea.setEditable(false);
        descArea.setFocusable(false);
        descArea.setOpaque(false);
        descArea.setBorder(null);
        descArea.setAlignmentX(Component.LEFT_ALIGNMENT);

        textPanel.add(titleLbl);
        textPanel.add(Box.createVerticalStrut(6));
        textPanel.add(descArea);

        // Bottom open link hint
        JLabel actionHint = new JLabel("Open Module  >");
        actionHint.setFont(new Font("Segoe UI", Font.BOLD, 12));
        actionHint.setForeground(accent);

        card.add(badgeWrapper, BorderLayout.WEST);
        card.add(textPanel, BorderLayout.CENTER);
        card.add(actionHint, BorderLayout.SOUTH);

        MouseAdapter hoverAndClick = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                card.setCardColors(CARD_HOVER_BG, accent);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (card.getMousePosition() == null) {
                    card.setCardColors(CARD_BG, CARD_BORDER);
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                action.run();
            }
        };

        card.addMouseListener(hoverAndClick);
        descArea.addMouseListener(hoverAndClick);
        titleLbl.addMouseListener(hoverAndClick);
        badge.addMouseListener(hoverAndClick);
        actionHint.addMouseListener(hoverAndClick);

        return card;
    }

    /**
     * Queries live COUNT(*) totals from MySQL for the four summary cards.
     * Falls back safely to "--" if the database is unreachable.
     */
    public void refreshSummaryCards() {
        if (session == null) {
            return;
        }

        boolean hadError = false;

        try (Connection con = DBConnection.getConnection()) {
            String activePkg = queryCount(con, "SELECT COUNT(*) FROM packages WHERE status = 'ACTIVE'", null);
            String bookings = session.isAdmin()
                ? queryCount(con, "SELECT COUNT(*) FROM bookings", null)
                : queryCount(con, "SELECT COUNT(*) FROM bookings WHERE user_id = ?", session.getUserId());
            String activeGrp = queryCount(con, "SELECT COUNT(*) FROM trip_groups WHERE group_status = 'ACTIVE'", null);
            String expenses = queryCount(con, "SELECT COUNT(*) FROM shared_expenses", null);

            if (activePkg == null || bookings == null || activeGrp == null || expenses == null) {
                hadError = true;
            }

            activePackagesValueLabel.setText(activePkg != null ? activePkg : "--");
            totalBookingsValueLabel.setText(bookings != null ? bookings : "--");
            activeGroupsValueLabel.setText(activeGrp != null ? activeGrp : "--");
            sharedExpensesValueLabel.setText(expenses != null ? expenses : "--");
        } catch (Exception ex) {
            hadError = true;
            activePackagesValueLabel.setText("--");
            totalBookingsValueLabel.setText("--");
            activeGroupsValueLabel.setText("--");
            sharedExpensesValueLabel.setText("--");
        }

        if (summaryStatusLabel != null) {
            summaryStatusLabel.setText(
                hadError ? "Database unavailable (showing fallback values)" : "Live metrics from MySQL"
            );
        }
    }

    private String queryCount(Connection con, String sql, Integer intParam) {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            if (intParam != null) {
                ps.setInt(1, intParam);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return String.valueOf(rs.getInt(1));
                }
            }
        } catch (Exception ex) {
            return null;
        }
        return "0";
    }

    public UserSession getSession() {
        return session;
    }

    private void logout() {
        this.session = null;
        dispose();
        new LoginFrame();
    }

    /**
     * Verifies an active authenticated session (and ADMIN role when required).
     * Returns null and handles redirect/cleanup if access is denied.
     */
    public static UserSession requireSession(JFrame frame, MainDashboard dashboard, boolean adminOnly) {
        UserSession active = dashboard != null ? dashboard.getSession() : null;
        if (active == null) {
            JOptionPane.showMessageDialog(null,
                "Please log in first to access this module.",
                "Authentication Required",
                JOptionPane.WARNING_MESSAGE);
            frame.dispose();
            new LoginFrame();
            return null;
        }
        if (adminOnly && !active.isAdmin()) {
            JOptionPane.showMessageDialog(dashboard,
                "Access denied. Administrator privileges are required.",
                "Access Denied",
                JOptionPane.ERROR_MESSAGE);
            frame.dispose();
            dashboard.setVisible(true);
            dashboard.toFront();
            return null;
        }
        return active;
    }

    /**
     * Attaches dashboard return navigation and window-closing behavior to a module frame,
     * and returns a clearly visible "Back to Home" button.
     */
    public static JButton createBackToHomeButton(JFrame frame, MainDashboard dashboard) {
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            private boolean restored = false;

            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                if (dashboard != null) {
                    dashboard.setVisible(false);
                }
            }

            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                if (dashboard != null && !restored) {
                    restored = true;
                    dashboard.refreshSummaryCards();
                    dashboard.setVisible(true);
                    dashboard.toFront();
                    dashboard.requestFocus();
                }
            }
        });

        JButton backButton = new JButton("Back to Home");
        backButton.setFont(new Font("Segoe UI", Font.BOLD, 13));
        backButton.setBackground(new Color(40, 100, 150));
        backButton.setForeground(Color.WHITE);
        backButton.setFocusPainted(false);

        backButton.addActionListener(e -> {
            frame.dispose();
            if (dashboard == null) {
                new LoginFrame();
            }
        });

        return backButton;
    }

    /**
     * Lightweight rounded card panel with subtle border and hover support.
     */
    private static class RoundedPanel extends JPanel {
        private final int radius;
        private Color fillColor;
        private Color borderColor;

        RoundedPanel(int radius, Color fillColor, Color borderColor) {
            this.radius = radius;
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            setOpaque(false);
        }

        void setCardColors(Color fillColor, Color borderColor) {
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                g2.setColor(fillColor);
                g2.fillRoundRect(0, 0, w - 1, h - 1, radius, radius);
                g2.setColor(borderColor);
                g2.drawRoundRect(0, 0, w - 1, h - 1, radius, radius);
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(LoginFrame::new);
    }
}
