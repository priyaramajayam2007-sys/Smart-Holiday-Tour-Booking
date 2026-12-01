
package gui;

import javax.swing.*;
import java.awt.*;

public class MainFrame extends JFrame {

    public MainFrame() {

        setTitle("Holiday Tour Package Booking System");
        setSize(1000, 650);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Header
        JPanel header = new JPanel();
        header.setBackground(new Color(25, 55, 95));
        header.setPreferredSize(new Dimension(1000, 85));

        JLabel title = new JLabel("HOLIDAY TOUR BOOKING SYSTEM");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Arial", Font.BOLD, 26));

        header.add(title);
        add(header, BorderLayout.NORTH);

        // Sidebar
        JPanel sidebar = new JPanel();
        sidebar.setBackground(new Color(35, 45, 65));
        sidebar.setLayout(new GridLayout(5, 1, 10, 10));
        sidebar.setPreferredSize(new Dimension(220, 500));

        String[] menu = {
            "Dashboard",
            "Tour Packages",
            "My Bookings",
            "Expense Split",
            "Logout"
        };

        for (String item : menu) {
            JButton button = new JButton(item);
            button.setFont(new Font("Arial", Font.BOLD, 15));
            sidebar.add(button);
        }

        add(sidebar, BorderLayout.WEST);

        // Dashboard content
        JPanel content = new JPanel();
        content.setBackground(new Color(240, 245, 250));
        content.setLayout(new GridLayout(2, 2, 20, 20));
        content.setBorder(BorderFactory.createEmptyBorder(50, 50, 50, 50));

        String[] cards = {
            "Explore Tour Packages",
            "Book Your Holiday",
            "Manage Bookings",
            "Split Group Expenses"
        };

        for (String card : cards) {
            JLabel label = new JLabel(card, SwingConstants.CENTER);
            label.setFont(new Font("Arial", Font.BOLD, 19));
            label.setOpaque(true);
            label.setBackground(Color.WHITE);
            label.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
            content.add(label);
        }

        add(content, BorderLayout.CENTER);

        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MainFrame());
    }
}
