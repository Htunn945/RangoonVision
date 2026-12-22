package Controller;

import Database.DatabaseConnection;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Locale;
import java.util.ResourceBundle;

public class DriverDashboardController implements Initializable {

    private static final String DEFAULT_ROUTE_NO = "58";
    private static final String DEFAULT_ROUTE_NAME = "Thakhin Mya Park → Botataung";

    @FXML private BorderPane mainPane;
    @FXML private ImageView imgLogo;
    @FXML private ImageView ivDriverAvatar;
    @FXML private Label lblLogoTitle1;
    @FXML private Label lblAccountName;
    @FXML private Label lblAccountRole;
    @FXML private Label lblTripStatusHint;
    @FXML private Label lblActiveRouteBadge;

    @FXML private Button btnHome;
    @FXML private Button btnprofile;
    @FXML private ScrollPane DriverControlPane;
    @FXML private Button btnStart;
    @FXML private Button btnEnd;

    private Node defaultCenterContent;

    @Override
    public void initialize(URL arg0, ResourceBundle arg1) {
        if (mainPane != null) {
            defaultCenterContent = mainPane.getCenter();
            UserMainController.applyThemeTo(mainPane, getClass());
        }
        refreshDriverCard();
        // Login ဝင်ပြီး Dashboard စဖွင့်ချိန်မှာ Start Trip တန်းမဖြစ်အောင် STOPPED နဲ့ စထားမယ်
        applyTripButtonsState("STOPPED");
    }

    public void loadCenterView(String fxmlPath) {
        if (mainPane == null || fxmlPath == null || fxmlPath.isBlank()) return;
        URL url = getClass().getResource(fxmlPath);
        loadCenterUrl(url, fxmlPath);
    }

    private URL resolveFxml(String primaryPath, String fallbackPath) {
        URL url = getClass().getResource(primaryPath);
        if (url == null && fallbackPath != null) {
            url = getClass().getResource(fallbackPath);
        }
        return url;
    }

    private void loadCenterUrl(URL url, String label) {
        if (mainPane == null) return;
        if (url == null) {
            if (lblTripStatusHint != null) {
                lblTripStatusHint.setText("FXML not found: " + label);
            }
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(url);
            Parent view = loader.load();
            UserMainController.applyThemeTo(view, getClass());
            mainPane.setCenter(view);
        } catch (IOException e) {
            if (lblTripStatusHint != null) {
                lblTripStatusHint.setText("Failed to load: " + label);
            }
        }
    }

    @FXML
    void clickHome(ActionEvent event) {
        if (mainPane != null && defaultCenterContent != null) {
            if (defaultCenterContent instanceof Parent p) {
                UserMainController.applyThemeTo(p, getClass());
            }
            mainPane.setCenter(defaultCenterContent);
            refreshDriverCard();
            applyTripButtonsState("STOPPED");
            return;
        }
        URL url = resolveFxml("/GUI/DriverDashboardHome.fxml", "/view/DriverDashboardHome.fxml");
        loadCenterUrl(url, "DriverDashboardHome.fxml");
    }

    @FXML
    void clickprofile(ActionEvent event) {
        URL url = resolveFxml("/GUI/DriverProfile.fxml", "/view/DriverProfile.fxml");
        loadCenterUrl(url, "DriverProfile.fxml");
    }

    @FXML
    void clickStart(ActionEvent event) {
        updateBusLiveStatus("RUNNING", 0.0);
        applyTripButtonsState("RUNNING");
        if (lblTripStatusHint != null) {
            lblTripStatusHint.setText("Live trip started and synced with passenger map.");
        }
    }

    @FXML
    void clickEnd(ActionEvent event) {
        updateBusLiveStatus("STOPPED", 1.0);
        applyTripButtonsState("STOPPED");
        if (lblTripStatusHint != null) {
            lblTripStatusHint.setText("Trip finished. Status updated to STOPPED.");
        }
    }

    private void applyTripButtonsState(String state) {
        boolean running = "RUNNING".equalsIgnoreCase(state);

        if (btnStart != null) {
            btnStart.setDisable(running);
            btnStart.setText(running ? "✅ Trip Running..." : "🚀 Start Trip");
            btnStart.getStyleClass().remove("trip-active");
            if (running) {
                btnStart.getStyleClass().add("trip-active");
            }
        }

        if (btnEnd != null) {
            btnEnd.setDisable(!running);
            btnEnd.setText(!running ? "✅ Trip Ended" : "🛑 End Trip");
            btnEnd.getStyleClass().remove("trip-active");
            if (!running) {
                btnEnd.getStyleClass().add("trip-active");
            }
        }

        if (lblActiveRouteBadge != null) {
            lblActiveRouteBadge.setText("YBS " + DEFAULT_ROUTE_NO + " · " + (running ? "RUNNING" : "STOPPED"));
        }
    }

    private void updateBusLiveStatus(String state, double progress) {
        String updateSql = "UPDATE bus_live_status SET route_name = ?, driver_state = ?, progress = ?, updated_at = NOW() WHERE route_no = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(updateSql)) {
            ps.setString(1, DEFAULT_ROUTE_NAME);
            ps.setString(2, state);
            ps.setDouble(3, progress);
            ps.setString(4, DEFAULT_ROUTE_NO);
            int updated = ps.executeUpdate();
            if (updated == 0) {
                String insertSql = "INSERT INTO bus_live_status (route_no, route_name, driver_state, progress, updated_at) VALUES (?, ?, ?, ?, NOW())";
                try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                    ins.setString(1, DEFAULT_ROUTE_NO);
                    ins.setString(2, DEFAULT_ROUTE_NAME);
                    ins.setString(3, state);
                    ins.setDouble(4, progress);
                    ins.executeUpdate();
                }
            }
        } catch (SQLException ignored) {
        }
    }

    private void refreshDriverCard() {
        String name = SessionManager.getCurrentUsername();
        String role = SessionManager.getCurrentRole();

        if (lblAccountName != null && name != null && !name.isBlank()) {
            lblAccountName.setText(name.trim());
        }
        if (lblAccountRole != null) {
            lblAccountRole.setText((role == null || role.isBlank()) ? "Driver" : role.trim());
        }
        loadDriverAvatar(SessionManager.getCurrentUserId());
    }

    private void loadDriverAvatar(int userId) {
        if (ivDriverAvatar == null || userId <= 0) return;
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
                            ivDriverAvatar.setImage(new Image(f.toURI().toString(), 46, 46, false, true));
                        }
                    });
        } catch (IOException ignored) {
        }
    }
}