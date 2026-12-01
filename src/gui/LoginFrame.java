package gui;

import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Application entry point handling user authentication and new customer registration.
 */
public class LoginFrame extends JFrame {

    private static final String EMAIL_REGEX = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$";

    private JTextField emailField;
    private JPasswordField passwordField;

    public LoginFrame() {
        setTitle("Holiday Tour Package Booking System - Login");
        setSize(480, 340);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JLabel heading = new JLabel(
            "HOLIDAY TOUR BOOKING LOGIN", SwingConstants.CENTER
        );
        heading.setFont(new Font("Arial", Font.BOLD, 20));
        heading.setForeground(Color.WHITE);
        heading.setOpaque(true);
        heading.setBackground(new Color(25, 55, 90));
        heading.setBorder(BorderFactory.createEmptyBorder(18, 10, 18, 10));
        add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridLayout(2, 2, 12, 16));
        form.setBorder(BorderFactory.createEmptyBorder(30, 40, 20, 40));

        emailField = new JTextField();
        passwordField = new JPasswordField();

        form.add(new JLabel("Email:"));
        form.add(emailField);

        form.add(new JLabel("Password:"));
        form.add(passwordField);

        add(form, BorderLayout.CENTER);

        JButton loginButton = new JButton("Login");
        loginButton.setFont(new Font("Arial", Font.BOLD, 13));
        loginButton.setBackground(new Color(40, 100, 150));
        loginButton.setForeground(Color.WHITE);
        loginButton.setFocusPainted(false);

        JButton registerButton = new JButton("New Customer Registration");
        registerButton.setFont(new Font("Arial", Font.BOLD, 13));
        registerButton.setFocusPainted(false);

        JButton exitButton = new JButton("Exit");
        exitButton.setFocusPainted(false);

        JPanel buttons = new JPanel();
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 10, 18, 10));
        buttons.add(loginButton);
        buttons.add(registerButton);
        buttons.add(exitButton);
        add(buttons, BorderLayout.SOUTH);

        loginButton.addActionListener(e -> authenticate());
        registerButton.addActionListener(e -> openRegistrationDialog());
        exitButton.addActionListener(e -> System.exit(0));

        getRootPane().setDefaultButton(loginButton);
        setVisible(true);
    }

    private void authenticate() {
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (email.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Please enter both email and password.");
            return;
        }

        if (!email.matches(EMAIL_REGEX)) {
            JOptionPane.showMessageDialog(this,
                "Please enter a valid email address.");
            return;
        }

        String sql = "SELECT user_id, full_name, email, phone, role " +
                     "FROM users WHERE email = ? AND password_hash = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email);
            ps.setString(2, UserSession.hashPassword(password));

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    JOptionPane.showMessageDialog(this,
                        "Invalid email or password.",
                        "Login Failed",
                        JOptionPane.ERROR_MESSAGE);
                    return;
                }

                String dbRole = rs.getString("role");
                if (dbRole == null ||
                    (!UserSession.ROLE_ADMIN.equalsIgnoreCase(dbRole) &&
                     !UserSession.ROLE_CUSTOMER.equalsIgnoreCase(dbRole))) {
                    JOptionPane.showMessageDialog(this,
                        "Account role is invalid. Contact administrator.",
                        "Login Failed",
                        JOptionPane.ERROR_MESSAGE);
                    return;
                }

                UserSession session = new UserSession(
                    rs.getInt("user_id"),
                    rs.getString("full_name"),
                    rs.getString("email"),
                    rs.getString("phone"),
                    dbRole
                );

                dispose();
                new MainDashboard(session);
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Login error: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private void openRegistrationDialog() {
        JDialog dialog = new JDialog(this, "New Customer Registration", true);
        dialog.setSize(450, 340);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridLayout(5, 2, 10, 12));
        form.setBorder(BorderFactory.createEmptyBorder(20, 25, 10, 25));

        JTextField regName = new JTextField();
        JTextField regEmail = new JTextField();
        JTextField regPhone = new JTextField();
        JPasswordField regPass = new JPasswordField();
        JPasswordField regConfirm = new JPasswordField();

        form.add(new JLabel("Full Name:"));
        form.add(regName);
        form.add(new JLabel("Email:"));
        form.add(regEmail);
        form.add(new JLabel("Phone (max 15 chars):"));
        form.add(regPhone);
        form.add(new JLabel("Password (min 8 chars):"));
        form.add(regPass);
        form.add(new JLabel("Confirm Password:"));
        form.add(regConfirm);

        dialog.add(form, BorderLayout.CENTER);

        JButton submitBtn = new JButton("Register");
        JButton cancelBtn = new JButton("Cancel");

        JPanel btnPanel = new JPanel();
        btnPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 15, 10));
        btnPanel.add(submitBtn);
        btnPanel.add(cancelBtn);
        dialog.add(btnPanel, BorderLayout.SOUTH);

        cancelBtn.addActionListener(e -> dialog.dispose());

        submitBtn.addActionListener(e -> {
            String fullName = regName.getText().trim();
            String email = regEmail.getText().trim();
            String phone = regPhone.getText().trim();
            String pass = new String(regPass.getPassword());
            String confirm = new String(regConfirm.getPassword());

            if (fullName.isEmpty() || email.isEmpty() ||
                phone.isEmpty() || pass.isEmpty() || confirm.isEmpty()) {
                JOptionPane.showMessageDialog(dialog,
                    "Please fill in all fields.");
                return;
            }

            if (!email.matches(EMAIL_REGEX)) {
                JOptionPane.showMessageDialog(dialog,
                    "Please enter a valid email address.");
                return;
            }

            if (!phone.matches("^[0-9+\\-\\s]{7,15}$")) {
                JOptionPane.showMessageDialog(dialog,
                    "Enter a valid phone number (7 to 15 characters).");
                return;
            }

            if (pass.length() < 8) {
                JOptionPane.showMessageDialog(dialog,
                    "Password must contain at least 8 characters.");
                return;
            }

            if (!pass.equals(confirm)) {
                JOptionPane.showMessageDialog(dialog,
                    "Passwords do not match.");
                return;
            }

            if (registerCustomer(dialog, fullName, email, phone, pass)) {
                emailField.setText(email);
                passwordField.setText("");
                dialog.dispose();
            }
        });

        dialog.setVisible(true);
    }

    private boolean registerCustomer(Component parent, String fullName, String email,
                                     String phone, String password) {
        String checkSql = "SELECT user_id FROM users WHERE email = ?";
        String insertSql = "INSERT INTO users (full_name, email, password_hash, phone, role) " +
                           "VALUES (?, ?, ?, ?, 'CUSTOMER')";

        try (Connection con = DBConnection.getConnection()) {
            try (PreparedStatement checkPs = con.prepareStatement(checkSql)) {
                checkPs.setString(1, email);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next()) {
                        JOptionPane.showMessageDialog(parent,
                            "An account with this email already exists.");
                        return false;
                    }
                }
            }

            try (PreparedStatement insertPs = con.prepareStatement(insertSql)) {
                insertPs.setString(1, fullName);
                insertPs.setString(2, email);
                insertPs.setString(3, UserSession.hashPassword(password));
                insertPs.setString(4, phone);
                insertPs.executeUpdate();
            }

            JOptionPane.showMessageDialog(parent,
                "Registration successful! You can now log in as a Customer.");
            return true;

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(parent,
                "Registration failed: " + ex.getMessage(),
                "Database Error",
                JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(LoginFrame::new);
    }
}
