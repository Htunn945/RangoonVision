package Controller;

import Database.DatabaseConnection;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class DriverProfileController {

    @FXML private ScrollPane rootPane;
    @FXML private ImageView ivProfileAvatar;
    @FXML private Label lblDriverName;
    @FXML private Label lblDriverRole;
    @FXML private Label lblFeedback;

    @FXML private TextField txtLicenseNo;
    @FXML private TextField txtNrc;
    @FXML private TextField txtPhone;
    @FXML private TextField txtEmail;

    @FXML private Button btnSaveEmail;
    @FXML private Button logoutBtn;

    @FXML
    public void initialize() {
        if (rootPane != null) {
            UserMainController.applyThemeTo(rootPane, getClass());
        }
        loadDriverProfile();
        loadDriverAvatar(SessionManager.getCurrentUserId());
    }

    private void loadDriverProfile() {
        String sessionName = SessionManager.getCurrentUsername();
        String sessionRole = SessionManager.getCurrentRole();

        if (lblDriverName != null && sessionName != null && !sessionName.isBlank()) {
            lblDriverName.setText(sessionName.trim());
        }
        if (lblDriverRole != null) {
            String roleText = (sessionRole == null || sessionRole.isBlank()) ? "Driver" : sessionRole.trim();
            lblDriverRole.setText("Senior Bus Driver (" + roleText + " · YBS 58)");
        }

        int userId = SessionManager.getCurrentUserId();
        if (userId <= 0) return;

        try (Connection conn = DatabaseConnection.getConnection()) {
            Set<String> cols = getUsersColumns(conn);
            String pkCol = cols.contains("user_id") ? "user_id" : "id";

            StringBuilder select = new StringBuilder();
            String nameCol = cols.contains("name") ? "name" : null;
            String emailCol = cols.contains("email") ? "email" : null;
            String phoneCol = cols.contains("phone") ? "phone"
                    : cols.contains("phone_no") ? "phone_no" : null;
            String nrcCol = cols.contains("nrc") ? "nrc" : null;
            String licenseCol = cols.contains("license_no") ? "license_no"
                    : cols.contains("driver_license") ? "driver_license" : null;

            appendCol(select, nameCol);
            appendCol(select, emailCol);
            appendCol(select, phoneCol);
            appendCol(select, nrcCol);
            appendCol(select, licenseCol);

            if (select.length() == 0) return;

            String sql = "SELECT " + select + " FROM users WHERE " + pkCol + " = ? LIMIT 1";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        if (nameCol != null && lblDriverName != null) {
                            String v = rs.getString(nameCol);
                            if (v != null && !v.isBlank()) lblDriverName.setText(v.trim());
                        }
                        if (emailCol != null && txtEmail != null) {
                            String v = rs.getString(emailCol);
                            if (v != null) txtEmail.setText(v.trim());
                        }
                        if (phoneCol != null && txtPhone != null) {
                            String v = rs.getString(phoneCol);
                            if (v != null) txtPhone.setText(v.trim());
                        }
                        if (nrcCol != null && txtNrc != null) {
                            String v = rs.getString(nrcCol);
                            if (v != null) txtNrc.setText(v.trim());
                        }
                        if (licenseCol != null && txtLicenseNo != null) {
                            String v = rs.getString(licenseCol);
                            if (v != null) txtLicenseNo.setText(v.trim());
                        }
                    }
                }
            }
        } catch (SQLException ignored) {
        }
    }

    @FXML
    void handleSaveEmail(ActionEvent event) {
        String email = txtEmail != null && txtEmail.getText() != null ? txtEmail.getText().trim() : "";
        if (email.isEmpty() || !email.contains("@") || !email.contains(".")) {
            setFeedback("Please enter a valid email address.");
            return;
        }

        int userId = SessionManager.getCurrentUserId();
        if (userId <= 0) {
            setFeedback("Session not found. Please log in again.");
            return;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            Set<String> cols = getUsersColumns(conn);
            if (!cols.contains("email")) {
                setFeedback("Email column is not available in users table.");
                return;
            }
            String pkCol = cols.contains("user_id") ? "user_id" : "id";
            String sql = "UPDATE users SET email = ? WHERE " + pkCol + " = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, email);
                ps.setInt(2, userId);
                int rows = ps.executeUpdate();
                setFeedback(rows > 0 ? "Email updated successfully." : "No user record updated.");
            }
        } catch (SQLException e) {
            setFeedback("Failed to update email.");
        }
    }

    @FXML
    void handleLogout(ActionEvent event) {
        SessionManager.clear();
        try {
            URL loginUrl = getClass().getResource("/GUI/RVLogin.fxml");
            if (loginUrl == null) {
                loginUrl = getClass().getResource("/GUI/RVEnterSystem.fxml");
            }
            if (loginUrl != null) {
                Parent root = FXMLLoader.load(loginUrl);
                Node src = (event != null && event.getSource() instanceof Node n) ? n : logoutBtn;
                if (src != null && src.getScene() != null && src.getScene().getWindow() instanceof Stage stage) {
                    stage.setScene(new Scene(root));
                }
            }
        } catch (IOException e) {
            setFeedback("Unable to open login screen.");
        }
    }

    private void loadDriverAvatar(int userId) {
        if (ivProfileAvatar == null || userId <= 0) return;
        Path avatarDir = Paths.get(System.getProperty("user.home"), "RangoonVision", "avatars");
        if (!Files.isDirectory(avatarDir)) return;

        try (var stream = Files.list(avatarDir)) {
            String prefix = "user_" + userId + "_";
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).startsWith(prefix))
                    .sorted((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()))
                    .findFirst()
                    .ifPresent(path -> {
                        File f = path.toFile();
                        if (f.exists()) {
                            ivProfileAvatar.setImage(new Image(f.toURI().toString(), 75, 75, false, true));
                        }
                    });
        } catch (IOException ignored) {
        }
    }

    private void setFeedback(String message) {
        if (lblFeedback != null) {
            lblFeedback.setText(message);
        }
    }

    private void appendCol(StringBuilder sb, String col) {
        if (col == null) return;
        if (sb.length() > 0) sb.append(", ");
        sb.append(col);
    }

    private Set<String> getUsersColumns(Connection conn) throws SQLException {
        Set<String> cols = new HashSet<>();
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, "users", null)) {
            while (rs.next()) {
                String c = rs.getString("COLUMN_NAME");
                if (c != null) cols.add(c.toLowerCase(Locale.ROOT));
            }
        }
        return cols;
    }
}