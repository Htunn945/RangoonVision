package Controller;

import Database.DatabaseConnection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class AuthDAO {

    public static String hashPassword(String plainPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = md.digest(plainPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Password hashing failed", e);
        }
    }

    public static boolean isValidGmail(String email) {
        if (email == null) return false;
        String trimmed = email.trim().toLowerCase();
        return trimmed.matches("^[a-z0-9._%+-]+@gmail\\.com$");
    }

    public boolean emailExists(String email) throws SQLException {
        String sql = "SELECT user_id FROM users WHERE LOWER(email) = LOWER(?) LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean registerUser(String name, String email, String nrcNo,
                                String phoneNumber, String plainPassword, String role) throws SQLException {
        if (emailExists(email)) {
            return false;
        }
        String sql = """
                INSERT INTO users (name, email, nrc_no, phone_number, password_hash, role)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name.trim());
            ps.setString(2, email.trim().toLowerCase());
            ps.setString(3, (nrcNo == null || nrcNo.isBlank()) ? null : nrcNo.trim());
            ps.setString(4, (phoneNumber == null || phoneNumber.isBlank()) ? null : phoneNumber.trim());
            ps.setString(5, hashPassword(plainPassword));
            ps.setString(6, ("ADMIN".equalsIgnoreCase(role)) ? "ADMIN" : "USER");
            return ps.executeUpdate() > 0;
        }
    }

    public UserSession authenticate(String email, String plainPassword, String selectedRole) throws SQLException {
        String sql = """
                SELECT user_id, name, email, role, password_hash
                FROM users
                WHERE LOWER(email) = LOWER(?)
                LIMIT 1
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;

                String storedHash = rs.getString("password_hash");
                String inputHash = hashPassword(plainPassword);
                if (!storedHash.equalsIgnoreCase(inputHash)) {
                    return null;
                }

                String dbRole = rs.getString("role");
                if (selectedRole != null && !selectedRole.isBlank()
                        && !dbRole.equalsIgnoreCase(selectedRole.trim())) {
                    return null;
                }

                return new UserSession(
                        rs.getInt("user_id"),
                        rs.getString("name"),
                        rs.getString("email"),
                        dbRole
                );
            }
        }
    }

    public boolean updatePasswordByEmail(String email, String newPlainPassword) throws SQLException {
        String sql = "UPDATE users SET password_hash = ? WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, hashPassword(newPlainPassword));
            ps.setString(2, email.trim().toLowerCase());
            return ps.executeUpdate() > 0;
        }
    }

    public record UserSession(int userId, String name, String email, String role) {}
}