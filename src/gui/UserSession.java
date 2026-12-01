package gui;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Holds the authenticated user's profile and role for the active session,
 * and provides shared SHA-256 password hashing.
 */
public class UserSession {

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_CUSTOMER = "CUSTOMER";

    private final int userId;
    private final String fullName;
    private final String email;
    private final String phone;
    private final String role;

    public UserSession(int userId, String fullName, String email, String phone, String role) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.role = role == null ? ROLE_CUSTOMER : role.trim().toUpperCase();
    }

    public int getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getRole() {
        return role;
    }

    public boolean isAdmin() {
        return ROLE_ADMIN.equalsIgnoreCase(role);
    }

    public boolean isCustomer() {
        return ROLE_CUSTOMER.equalsIgnoreCase(role);
    }

    /**
     * Hashes a plaintext password using SHA-256 to match the existing users table format.
     */
    public static String hashPassword(String password) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] hash = md.digest(password.getBytes(StandardCharsets.UTF_8));

        StringBuilder result = new StringBuilder();
        for (byte b : hash) {
            result.append(String.format("%02x", b));
        }
        return result.toString();
    }
}
