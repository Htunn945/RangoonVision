package Controller;

import Database.DatabaseConnection;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class UserProfileChangeController {

    private static final String EYE_OPEN_PATH =
            "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zm0 12.5a5 5 0 1 1 0-10 5 5 0 0 1 0 10zm0-8a3 3 0 1 0 0 6 3 3 0 0 0 0-6z";

    private static final String EYE_OFF_PATH =
            "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46C3.08 8.3 1.78 10.02 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2zm4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z";

    @FXML private ImageView imgProfile;
    @FXML private Button btnChangePhoto;
    @FXML private TextField txtUsername;
    @FXML private TextField txtEmail;
    @FXML private TextField txtPhone;

    @FXML private PasswordField txtPassword;
    @FXML private TextField txtPasswordVisible;
    @FXML private Button btnTogglePassword;
    @FXML private SVGPath iconEyePassword;

    @FXML private PasswordField txtConfirmPassword;
    @FXML private TextField txtConfirmPasswordVisible;
    @FXML private Button btnToggleConfirmPassword;
    @FXML private SVGPath iconEyeConfirmPassword;

    @FXML private Label lblStatus;
    @FXML private Button btnSaveChanges;
    @FXML private Button btnCancel;

    private final SecureRandom secureRandom = new SecureRandom();

    private int userId;
    private String selectedAvatarPath = "";
    private Runnable onSavedCallback;

    private boolean passwordVisible = false;
    private boolean confirmPasswordVisible = false;

    @FXML
    public void initialize() {
        if (imgProfile != null) {
            imgProfile.setClip(new Circle(32.0, 32.0, 32.0));
        }
        bindPair(txtPassword, txtPasswordVisible);
        bindPair(txtConfirmPassword, txtConfirmPasswordVisible);
    }

    private void bindPair(PasswordField hiddenField, TextField visibleField) {
        if (hiddenField == null || visibleField == null) return;

        hiddenField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.equals(visibleField.getText())) {
                visibleField.setText(newVal);
            }
        });
        visibleField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.equals(hiddenField.getText())) {
                hiddenField.setText(newVal);
            }
        });
    }

    @FXML
    void togglePasswordVisibility(ActionEvent event) {
        passwordVisible = !passwordVisible;
        applyVisibility(txtPassword, txtPasswordVisible, iconEyePassword, passwordVisible);
    }

    @FXML
    void toggleConfirmPasswordVisibility(ActionEvent event) {
        confirmPasswordVisible = !confirmPasswordVisible;
        applyVisibility(txtConfirmPassword, txtConfirmPasswordVisible, iconEyeConfirmPassword, confirmPasswordVisible);
    }

    private void applyVisibility(PasswordField hiddenField,
                                 TextField visibleField,
                                 SVGPath eyeIcon,
                                 boolean showPlain) {
        if (hiddenField == null || visibleField == null) return;

        if (showPlain) {
            visibleField.setText(hiddenField.getText());
            visibleField.setManaged(true);
            visibleField.setVisible(true);
            hiddenField.setManaged(false);
            hiddenField.setVisible(false);
            visibleField.requestFocus();
            visibleField.positionCaret(visibleField.getText().length());
            if (eyeIcon != null) {
                eyeIcon.setContent(EYE_OFF_PATH);
                eyeIcon.setFill(Color.web("#60A5FA"));
            }
        } else {
            hiddenField.setText(visibleField.getText());
            hiddenField.setManaged(true);
            hiddenField.setVisible(true);
            visibleField.setManaged(false);
            visibleField.setVisible(false);
            hiddenField.requestFocus();
            hiddenField.positionCaret(hiddenField.getText().length());
            if (eyeIcon != null) {
                eyeIcon.setContent(EYE_OPEN_PATH);
                eyeIcon.setFill(Color.web("#94A3B8"));
            }
        }
    }

    public void setInitialData(int userId,
                               String name,
                               String email,
                               String phone,
                               String avatarPath,
                               Runnable onSavedCallback) {
        this.userId = userId;
        this.selectedAvatarPath = avatarPath == null ? "" : avatarPath;
        this.onSavedCallback = onSavedCallback;

        if (txtUsername != null) txtUsername.setText(name == null ? "" : name);
        if (txtEmail != null) txtEmail.setText(email == null ? "" : email);
        if (txtPhone != null) txtPhone.setText(phone == null ? "" : phone);

        updatePreviewImage(this.selectedAvatarPath);
    }

    @FXML
    void handleChangePhoto(ActionEvent event) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Profile Photo");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif")
        );

        WindowOwnerHelper helper = new WindowOwnerHelper();
        Stage owner = helper.findStage(event, btnChangePhoto);
        File file = chooser.showOpenDialog(owner);
        if (file == null) return;

        try {
            Path avatarDir = Paths.get(System.getProperty("user.home"), "RangoonVision", "avatars");
            Files.createDirectories(avatarDir);
            String ext = getExtension(file.getName());
            Path dest = avatarDir.resolve("user_" + Math.max(0, userId) + "_" + System.currentTimeMillis() + ext);
            Files.copy(file.toPath(), dest, StandardCopyOption.REPLACE_EXISTING);

            selectedAvatarPath = dest.toAbsolutePath().toString();
            updatePreviewImage(selectedAvatarPath);
            if (lblStatus != null) lblStatus.setText("Photo selected. Click Save Changes to apply.");
        } catch (IOException e) {
            if (lblStatus != null) lblStatus.setText("Failed to copy image: " + e.getMessage());
        }
    }

    @FXML
    void handleSaveChanges(ActionEvent event) {
        String name = txtUsername != null ? txtUsername.getText().trim() : "";
        String email = txtEmail != null ? txtEmail.getText().trim() : "";
        String phone = txtPhone != null ? txtPhone.getText().trim() : "";
        String password = getPasswordValue();
        String confirmPassword = getConfirmPasswordValue();

        if (name.isEmpty()) {
            setError("Username cannot be empty.");
            return;
        }
        if (!password.isEmpty() && password.length() < 4) {
            setError("Password must be at least 4 characters.");
            return;
        }
        if (!password.isEmpty() && !password.equals(confirmPassword)) {
            setError("Password and Confirm Password do not match.");
            return;
        }
        if (userId <= 0) {
            setError("No logged-in user session found.");
            return;
        }

        boolean updated = updateUserInDatabase(name, email, phone, password, selectedAvatarPath);
        if (!updated) {
            setError("Failed to save profile changes to database.");
            return;
        }

        SessionManager.setSession(userId, name, SessionManager.getCurrentRole());
        if (onSavedCallback != null) {
            onSavedCallback.run();
        }
        closePopup(event);
    }

    private String getPasswordValue() {
        if (passwordVisible && txtPasswordVisible != null) {
            return txtPasswordVisible.getText();
        }
        return txtPassword != null ? txtPassword.getText() : "";
    }

    private String getConfirmPasswordValue() {
        if (confirmPasswordVisible && txtConfirmPasswordVisible != null) {
            return txtConfirmPasswordVisible.getText();
        }
        return txtConfirmPassword != null ? txtConfirmPassword.getText() : "";
    }

    private boolean updateUserInDatabase(String name,
                                         String email,
                                         String phone,
                                         String password,
                                         String avatarPath) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            Set<String> columns = getUsersColumns(conn);

            List<String> setClauses = new ArrayList<>();
            List<Object> params = new ArrayList<>();

            if (columns.contains("name")) {
                setClauses.add("name = ?");
                params.add(name);
            } else if (columns.contains("username")) {
                setClauses.add("username = ?");
                params.add(name);
            }

            if (columns.contains("email")) {
                setClauses.add("email = ?");
                params.add(email);
            }

            String phoneCol = findPhoneColumn(columns);
            if (phoneCol != null) {
                setClauses.add(phoneCol + " = ?");
                params.add(phone);
            }

            if (password != null && !password.isEmpty() && columns.contains("password")) {
                setClauses.add("password = ?");
                params.add(hashSaltedSha256(password));
            }

            String avatarCol = findAvatarColumn(columns);
            if (avatarCol != null) {
                setClauses.add(avatarCol + " = ?");
                params.add(avatarPath == null ? "" : avatarPath);
            }

            if (setClauses.isEmpty()) {
                return false;
            }

            String pkCol = columns.contains("user_id") ? "user_id" : "id";
            String sql = "UPDATE users SET " + String.join(", ", setClauses) + " WHERE " + pkCol + " = ?";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int idx = 1;
                for (Object param : params) {
                    ps.setObject(idx++, param);
                }
                ps.setInt(idx, userId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private String hashSaltedSha256(String plainPassword) {
        try {
            byte[] salt = new byte[16];
            secureRandom.nextBytes(salt);

            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            byte[] digest = md.digest(plainPassword.getBytes(StandardCharsets.UTF_8));

            return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    private Set<String> getUsersColumns(Connection conn) throws SQLException {
        Set<String> cols = new HashSet<>();
        DatabaseMetaData meta = conn.getMetaData();
        String catalog = conn.getCatalog();
        try (ResultSet rs = meta.getColumns(catalog, null, "users", null)) {
            while (rs.next()) {
                String col = rs.getString("COLUMN_NAME");
                if (col != null) {
                    cols.add(col.toLowerCase());
                }
            }
        }
        return cols;
    }

    private String findPhoneColumn(Set<String> cols) {
        if (cols.contains("phone_number")) return "phone_number";
        if (cols.contains("phone_no")) return "phone_no";
        if (cols.contains("phone")) return "phone";
        if (cols.contains("mobile")) return "mobile";
        return null;
    }

    private String findAvatarColumn(Set<String> cols) {
        if (cols.contains("avatar_path")) return "avatar_path";
        if (cols.contains("profile_image")) return "profile_image";
        if (cols.contains("photo_path")) return "photo_path";
        return null;
    }

    private void updatePreviewImage(String path) {
        if (imgProfile == null) return;
        if (path != null && !path.isBlank()) {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                imgProfile.setImage(new Image(f.toURI().toString(), 64, 64, false, true));
                return;
            }
        }
        imgProfile.setImage(null);
    }

    private String getExtension(String name) {
        int idx = name.lastIndexOf('.');
        return idx >= 0 ? name.substring(idx) : ".png";
    }

    private void setError(String msg) {
        if (lblStatus != null) {
            lblStatus.setText(msg);
        }
    }

    @FXML
    void clickCancel(ActionEvent event) {
        closePopup(event);
    }

    private void closePopup(ActionEvent event) {
        Node source = (event != null && event.getSource() instanceof Node node) ? node : btnCancel;
        if (source != null && source.getScene() != null && source.getScene().getWindow() instanceof Stage stage) {
            stage.close();
        }
    }

    private static final class WindowOwnerHelper {
        Stage findStage(ActionEvent event, Node fallback) {
            Node n = (event != null && event.getSource() instanceof Node node) ? node : fallback;
            if (n != null && n.getScene() != null && n.getScene().getWindow() instanceof Stage st) {
                return st;
            }
            return null;
        }
    }
}