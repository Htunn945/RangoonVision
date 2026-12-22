package Controller;

import Database.DatabaseConnection;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;

import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.ResourceBundle;

public class DriverDashboardHomeController implements Initializable {

    private static final String DEFAULT_ROUTE_NO = "58";
    private static final String DEFAULT_ROUTE_NAME = "Thakhin Mya Park → Botataung";

    @FXML private ScrollPane rootPane;
    @FXML private Label lblStatusHint;
    @FXML private Label lblStatusBadge;
    @FXML private Button btnStart;
    @FXML private Button btnEnd;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        if (rootPane != null) {
            UserMainController.applyThemeTo(rootPane, getClass());
        }
        syncStateFromDb();
    }

    @FXML
    void clickStart(ActionEvent event) {
        updateBusLiveStatus("RUNNING", 0.0);
        applyTripButtonsState("RUNNING");
        if (lblStatusHint != null) {
            lblStatusHint.setText("Trip is now RUNNING and synced with passenger dashboard.");
        }
    }

    @FXML
    void clickEnd(ActionEvent event) {
        updateBusLiveStatus("STOPPED", 1.0);
        applyTripButtonsState("STOPPED");
        if (lblStatusHint != null) {
            lblStatusHint.setText("Trip ended. Status updated to STOPPED.");
        }
    }

    private void syncStateFromDb() {
        String state = "STOPPED";
        String sql = "SELECT driver_state FROM bus_live_status WHERE route_no = ? LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, DEFAULT_ROUTE_NO);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String dbState = rs.getString("driver_state");
                    if (dbState != null && !dbState.isBlank()) {
                        state = dbState.trim().toUpperCase(Locale.ROOT);
                    }
                }
            }
        } catch (SQLException ignored) {
        }
        applyTripButtonsState(state);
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

        if (lblStatusBadge != null) {
            lblStatusBadge.setText("YBS " + DEFAULT_ROUTE_NO + " · " + (running ? "RUNNING" : "STOPPED"));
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
}