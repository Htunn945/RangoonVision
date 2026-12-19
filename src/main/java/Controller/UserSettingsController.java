package Controller;

import Database.DatabaseConnection;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
import java.util.prefs.Preferences;

public class UserSettingsController {

    private static final String DEFAULT_ROUTE = "YBS 65";
    private static final String DEFAULT_INTERVAL = "Every 10 sec";
    private static final String DEFAULT_THEME = "DARK";

    @FXML private AnchorPane appSettingsAnchorPane;
    @FXML private VBox appSettingsMainVBox;
    @FXML private ScrollPane appSettingsScrollPane;

    @FXML private Label lblSettingsStatus;
    @FXML private Label lblAvatarFallback;
    @FXML private ImageView ivSettingsAvatar;
    @FXML private Label lblSettingsUserName;
    @FXML private Label lblSettingsUserRole;
    @FXML private Button btnOpenProfileTab;

    @FXML private Label lblThemeHint;
    @FXML private Button btnToggleTheme;

    @FXML private ComboBox<String> cmbDefaultRoute;
    @FXML private ComboBox<String> cmbRefreshInterval;

    @FXML private Button btnSaveSettings;
    @FXML private Button btnResetSettings;
    @FXML private Button logoutBtn;

    private final Preferences prefs = Preferences.userNodeForPackage(UserSettingsController.class);
    private String currentTheme = DEFAULT_THEME;

    @FXML
    public void initialize() {
        setupComboBoxes();
        loadSavedSettings();
        refreshUserSummary();
        Platform.runLater(this::applyPopupThemeStyle);
    }

    private void setupComboBoxes() {
        configureDarkComboBox(cmbDefaultRoute, "YBS 65", "YBS 20", "YBS 21", "YBS 37", "YBS 58", "YBS 96");
        configureDarkComboBox(cmbRefreshInterval, "Every 5 sec", "Every 10 sec", "Every 15 sec", "Every 30 sec", "Every 60 sec");
    }

    private void configureDarkComboBox(ComboBox<String> comboBox, String... items) {
        if (comboBox == null) return;
        comboBox.getItems().setAll(items);

        comboBox.setButtonCell(createDarkListCell());
        comboBox.setCellFactory(listView -> createDarkListCell());
    }

    private ListCell<String> createDarkListCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("-fx-background-color: #0B1933;");
                } else {
                    setText(item);
                    setStyle(
                            "-fx-background-color: #0B1933;" +
                                    "-fx-text-fill: #E2E8F0;" +
                                    "-fx-padding: 7 10 7 10;"
                    );
                }
            }
        };
    }

    private void applyPopupThemeStyle() {
        if (appSettingsAnchorPane == null || appSettingsAnchorPane.getScene() == null) return;
        Scene scene = appSettingsAnchorPane.getScene();
        boolean isLight = "LIGHT".equalsIgnoreCase(currentTheme);

        String popupBg = isLight ? "#FFFFFF" : "#0B1933";
        String textColor = isLight ? "#0F172A" : "#E2E8F0";
        String hoverBg = isLight ? "#E2E8F0" : "#1D4ED8";
        String borderColor = isLight ? "rgba(15, 23, 42, 0.20)" : "rgba(96, 165, 250, 0.35)";

        String cssDataUri = "data:text/css," + java.net.URLEncoder.encode(
                ".combo-box-popup .list-view { -fx-background-color: " + popupBg + "; -fx-border-color: " + borderColor + "; -fx-border-radius: 8; -fx-background-radius: 8; }" +
                        ".combo-box-popup .list-cell { -fx-background-color: " + popupBg + "; -fx-text-fill: " + textColor + "; }" +
                        ".combo-box-popup .list-cell:hover, .combo-box-popup .list-cell:selected { -fx-background-color: " + hoverBg + "; -fx-text-fill: #FFFFFF; }",
                StandardCharsets.UTF_8
        );

        scene.getStylesheets().removeIf(s -> s.startsWith("data:text/css,"));
        scene.getStylesheets().add(cssDataUri);
    }

    private void loadSavedSettings() {
        String savedRoute = prefs.get("default_route", DEFAULT_ROUTE);
        String savedInterval = prefs.get("gps_refresh_interval", DEFAULT_INTERVAL);
        currentTheme = prefs.get("theme_mode", DEFAULT_THEME);

        if (cmbDefaultRoute != null) {
            cmbDefaultRoute.setValue(savedRoute);
        }
        if (cmbRefreshInterval != null) {
            cmbRefreshInterval.setValue(savedInterval);
        }
        applyThemeUi();
    }

    private void applyThemeUi() {
        boolean isLight = "LIGHT".equalsIgnoreCase(currentTheme);
        if (btnToggleTheme != null) {
            btnToggleTheme.setText(isLight ? "Light Mode" : "Dark Navy");
        }
        if (appSettingsAnchorPane != null) {
            appSettingsAnchorPane.getStyleClass().removeAll("theme-dark", "theme-light");
            appSettingsAnchorPane.getStyleClass().add(isLight ? "theme-light" : "theme-dark");
        }
        applyPopupThemeStyle();
    }

    private void refreshUserSummary() {
        int userId = SessionManager.getCurrentUserId();
        String name = SessionManager.getCurrentUsername();
        String role = SessionManager.getCurrentRole();

        String displayName = (name == null || name.isBlank()) ? "Pyae Moe Nyein" : name.trim();
        String displayRole = (role == null || role.isBlank()) ? "Passenger" : role.trim();

        if (lblSettingsUserName != null) {
            lblSettingsUserName.setText(displayName);
        }
        if (lblSettingsUserRole != null) {
            lblSettingsUserRole.setText(displayRole + " · Update profile photo or details");
        }

        String avatarPath = findAvatarPathForUser(userId, displayName);
        updateAvatarPreview(avatarPath);
    }

    private String findAvatarPathForUser(int userId, String displayName) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            Set<String> cols = getUsersColumns(conn);
            String avatarCol = cols.contains("avatar_path") ? "avatar_path"
                    : cols.contains("profile_image") ? "profile_image"
                    : cols.contains("photo_path") ? "photo_path" : null;

            if (avatarCol != null) {
                if (userId > 0) {
                    String pkCol = cols.contains("user_id") ? "user_id" : "id";
                    String byIdSql = "SELECT " + avatarCol + " FROM users WHERE " + pkCol + " = ? LIMIT 1";
                    try (PreparedStatement ps = conn.prepareStatement(byIdSql)) {
                        ps.setInt(1, userId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                String val = rs.getString(1);
                                if (val != null && !val.isBlank()) return val.trim();
                            }
                        }
                    }
                }
                if (cols.contains("name")) {
                    String byNameSql = "SELECT " + avatarCol + " FROM users WHERE LOWER(TRIM(name)) = ? LIMIT 1";
                    try (PreparedStatement ps = conn.prepareStatement(byNameSql)) {
                        ps.setString(1, displayName.toLowerCase(Locale.ROOT));
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                String val = rs.getString(1);
                                if (val != null && !val.isBlank()) return val.trim();
                            }
                        }
                    }
                }
            }
        } catch (SQLException ignored) {
            // Fall back to local folder scan
        }

        Path avatarDir = Paths.get(System.getProperty("user.home"), "RangoonVision", "avatars");
        if (Files.isDirectory(avatarDir)) {
            try (var stream = Files.list(avatarDir)) {
                String prefix = userId > 0 ? "user_" + userId + "_" : "pyae_moe_nyein";
                return stream
                        .filter(Files::isRegularFile)
                        .filter(p -> {
                            String fn = p.getFileName().toString().toLowerCase(Locale.ROOT);
                            return fn.startsWith(prefix.toLowerCase(Locale.ROOT)) || fn.contains("pyae");
                        })
                        .sorted((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()))
                        .map(p -> p.toAbsolutePath().toString())
                        .findFirst()
                        .orElse("");
            } catch (IOException ignored) {
                return "";
            }
        }
        return "";
    }

    private Set<String> getUsersColumns(Connection conn) throws SQLException {
        Set<String> cols = new HashSet<>();
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, "users", null)) {
            while (rs.next()) {
                String c = rs.getString("COLUMN_NAME");
                if (c != null) cols.add(c.toLowerCase());
            }
        }
        return cols;
    }

    private void updateAvatarPreview(String path) {
        if (ivSettingsAvatar == null) return;
        if (path != null && !path.isBlank()) {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                ivSettingsAvatar.setImage(new Image(f.toURI().toString(), 58, 58, false, true));
                if (lblAvatarFallback != null) lblAvatarFallback.setVisible(false);
                return;
            }
        }
        ivSettingsAvatar.setImage(null);
        if (lblAvatarFallback != null) lblAvatarFallback.setVisible(true);
    }

    @FXML
    void handleToggleTheme(ActionEvent event) {
        currentTheme = "DARK".equalsIgnoreCase(currentTheme) ? "LIGHT" : "DARK";
        prefs.put("theme_mode", currentTheme);
        applyThemeUi();
        setStatus("Theme switched to " + ("LIGHT".equals(currentTheme) ? "Light Mode" : "Dark Navy") + ".");
    }

    @FXML
    void handleOpenProfile(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/GUI/UserProfileChange.fxml"));
            Parent root = loader.load();

            UserProfileChangeController controller = loader.getController();
            if (controller != null) {
                int userId = SessionManager.getCurrentUserId();
                String name = SessionManager.getCurrentUsername();
                String avatarPath = findAvatarPathForUser(userId, name);
                controller.setInitialData(
                        userId,
                        name,
                        SessionManager.getCurrentEmail(),
                        "",
                        avatarPath,
                        this::refreshUserSummary
                );
            }

            Stage dialog = new Stage();
            dialog.setTitle("Edit Profile");
            dialog.initModality(Modality.WINDOW_MODAL);
            Node source = (event != null && event.getSource() instanceof Node n) ? n : btnOpenProfileTab;
            if (source != null && source.getScene() != null) {
                dialog.initOwner(source.getScene().getWindow());
            }
            dialog.setScene(new Scene(root));
            dialog.showAndWait();
            refreshUserSummary();
        } catch (IOException e) {
            e.printStackTrace();
            setStatus("Failed to open Edit Profile: " + e.getMessage());
        }
    }

    @FXML
    void handleSaveSettings(ActionEvent event) {
        String route = (cmbDefaultRoute != null && cmbDefaultRoute.getValue() != null)
                ? cmbDefaultRoute.getValue()
                : DEFAULT_ROUTE;
        String interval = (cmbRefreshInterval != null && cmbRefreshInterval.getValue() != null)
                ? cmbRefreshInterval.getValue()
                : DEFAULT_INTERVAL;

        prefs.put("default_route", route);
        prefs.put("gps_refresh_interval", interval);
        prefs.put("theme_mode", currentTheme);
        setStatus("Settings saved (" + route + " · " + interval + ").");
    }

    @FXML
    void handleResetSettings(ActionEvent event) {
        currentTheme = DEFAULT_THEME;
        prefs.put("default_route", DEFAULT_ROUTE);
        prefs.put("gps_refresh_interval", DEFAULT_INTERVAL);
        prefs.put("theme_mode", DEFAULT_THEME);

        if (cmbDefaultRoute != null) cmbDefaultRoute.setValue(DEFAULT_ROUTE);
        if (cmbRefreshInterval != null) cmbRefreshInterval.setValue(DEFAULT_INTERVAL);
        applyThemeUi();
        setStatus("Reset to default settings.");
    }

    @FXML
    void handleLogout(ActionEvent event) {
        SessionManager.clear();
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/GUI/RVEnterSystem.fxml"));
            Parent root = loader.load();
            Node source = (event != null && event.getSource() instanceof Node n) ? n : logoutBtn;
            if (source != null && source.getScene() != null && source.getScene().getWindow() instanceof Stage stage) {
                stage.setScene(new Scene(root));
            }
        } catch (IOException e) {
            e.printStackTrace();
            setStatus("Failed to log out: " + e.getMessage());
        }
    }

    private void setStatus(String message) {
        if (lblSettingsStatus != null) {
            lblSettingsStatus.setText(message);
        }
    }
}