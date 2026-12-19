package Controller;

import Database.DatabaseConnection;
import javafx.animation.AnimationTimer;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RVDriverDashboardController {

    private record RouteEntry(String routeNo, String routeName) {
        String display() {
            return "YBS-" + routeNo + " • " + routeName;
        }
    }

    private static final class BgDot {
        double x;
        double y;
        double speed;
        BgDot(double x, double y, double speed) {
            this.x = x;
            this.y = y;
            this.speed = speed;
        }
    }

    private static final String COMBO_BASE =
            "-fx-background-color: #0B0F19; -fx-control-inner-background: #0B0F19; -fx-background-radius: 8; -fx-border-color: rgba(243, 152, 56, 0.45); -fx-border-radius: 8; -fx-padding: 4 8 4 8;";
    private static final String COMBO_HOVER =
            "-fx-background-color: #102B4E; -fx-control-inner-background: #102B4E; -fx-background-radius: 8; -fx-border-color: #F39838; -fx-border-radius: 8; -fx-padding: 4 8 4 8;";

    @FXML private BorderPane driverRoot;
    @FXML private StackPane centerStack;
    @FXML private Canvas bgCanvas;
    @FXML private ComboBox<String> cmbDriverRoute;
    @FXML private Label lblCurrentState;
    @FXML private Label lblStatusMsg;
    @FXML private Button btnStart;
    @FXML private Button btnMaintenance;
    @FXML private Button btnStop;
    @FXML private Button btnLogout;

    private final List<RouteEntry> routes = new ArrayList<>();
    private final List<BgDot> dots = new ArrayList<>();
    private final LoginVisualHelper visualHelper = new LoginVisualHelper();

    private AnimationTimer bgTimer;
    private long lastNanos = 0L;
    private double gridShift = 0.0;
    private String currentStateCode = "STOPPED";

    @FXML
    public void initialize() {
        ensureLiveStatusTable();
        loadRoutesFromDb();
        styleDarkComboBox(cmbDriverRoute);
        populateDropdown();
        setupButtonHovers();
        refreshSelectedRouteState();
        startBackgroundAnimation();
    }

    private void setupButtonHovers() {
        applyHover(
                btnStart,
                "-fx-background-color: #15803D; -fx-text-fill: #FFFFFF; -fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-cursor: hand;",
                "-fx-background-color: #22C55E; -fx-text-fill: #040B16; -fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-border-color: #FFFFFF; -fx-border-radius: 10; -fx-cursor: hand;"
        );
        applyHover(
                btnMaintenance,
                "-fx-background-color: #B45309; -fx-text-fill: #FFFBEB; -fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-cursor: hand;",
                "-fx-background-color: #F59E0B; -fx-text-fill: #040B16; -fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-border-color: #F1E194; -fx-border-radius: 10; -fx-cursor: hand;"
        );
        applyHover(
                btnStop,
                "-fx-background-color: #B91C1C; -fx-text-fill: #FFFFFF; -fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-cursor: hand;",
                "-fx-background-color: #EF4444; -fx-text-fill: #FFFFFF; -fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-border-color: #F1E194; -fx-border-radius: 10; -fx-cursor: hand;"
        );
        applyHover(
                btnLogout,
                "-fx-background-color: #5B0E14; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 8 14 8 14; -fx-background-radius: 8; -fx-cursor: hand;",
                "-fx-background-color: #88131E; -fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 8 14 8 14; -fx-background-radius: 8; -fx-border-color: #F39838; -fx-border-radius: 8; -fx-cursor: hand;"
        );
    }

    private void applyHover(Button btn, String normal, String hover) {
        if (btn == null) return;
        btn.setStyle(normal);
        btn.setOnMouseEntered(e -> {
            btn.setStyle(hover);
            btn.setScaleX(1.02);
            btn.setScaleY(1.02);
        });
        btn.setOnMouseExited(e -> {
            btn.setStyle(normal);
            btn.setScaleX(1.0);
            btn.setScaleY(1.0);
        });
    }

    private void styleDarkComboBox(ComboBox<String> combo) {
        if (combo == null) return;
        combo.setStyle(COMBO_BASE);
        combo.setOnMouseEntered(e -> combo.setStyle(COMBO_HOVER));
        combo.setOnMouseExited(e -> combo.setStyle(COMBO_BASE));

        combo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? combo.getPromptText() : item);
                setStyle("-fx-background-color: #0B0F19; -fx-text-fill: #F1E194; -fx-font-size: 13px; -fx-font-weight: bold;");
            }
        });

        combo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("-fx-background-color: #08142C;");
                } else {
                    setText(item);
                    String rowNormal = "-fx-background-color: #08142C; -fx-text-fill: #E2E8F0; -fx-font-size: 12.5px; -fx-font-weight: bold; -fx-padding: 8 12 8 12;";
                    String rowHover = "-fx-background-color: #163A6A; -fx-text-fill: #F39838; -fx-font-size: 12.5px; -fx-font-weight: bold; -fx-padding: 8 12 8 12;";
                    setStyle(isSelected() ? rowHover : rowNormal);
                    setOnMouseEntered(e -> setStyle(rowHover));
                    setOnMouseExited(e -> setStyle(isSelected() ? rowHover : rowNormal));
                }
            }
        });
    }

    private void startBackgroundAnimation() {
        if (bgCanvas == null || centerStack == null) return;
        bgCanvas.widthProperty().bind(centerStack.widthProperty());
        bgCanvas.heightProperty().bind(centerStack.heightProperty());

        dots.clear();
        for (int i = 0; i < 14; i++) {
            dots.add(new BgDot((i * 85) % 900, (i * 64) % 520, 20.0 + (i % 4) * 12.0));
        }

        bgTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastNanos == 0L) {
                    lastNanos = now;
                    return;
                }
                double dt = (now - lastNanos) / 1_000_000_000.0;
                lastNanos = now;

                double mult = "RUNNING".equals(currentStateCode) ? 1.7 : ("MAINTENANCE".equals(currentStateCode) ? 0.5 : 0.2);
                gridShift = (gridShift + 20.0 * mult * dt) % 48.0;

                double w = bgCanvas.getWidth();
                double h = bgCanvas.getHeight();
                if (w <= 10 || h <= 10) return;

                GraphicsContext gc = bgCanvas.getGraphicsContext2D();
                gc.setFill(Color.web("#040B16"));
                gc.fillRect(0, 0, w, h);

                Color accent = "RUNNING".equals(currentStateCode)
                        ? Color.web("#4ADE80")
                        : ("MAINTENANCE".equals(currentStateCode) ? Color.web("#FBBF24") : Color.web("#F39838"));

                gc.setStroke(Color.rgb(18, 38, 70, 0.45));
                gc.setLineWidth(1.0);
                for (double gx = gridShift; gx < w; gx += 48.0) gc.strokeLine(gx, 0, gx, h);
                for (double gy = 0; gy < h; gy += 48.0) gc.strokeLine(0, gy, w, gy);

                for (BgDot d : dots) {
                    d.x += d.speed * mult * dt;
                    if (d.x > w + 15) d.x = -15;
                    gc.setFill(accent.deriveColor(0, 1, 1, 0.30));
                    gc.fillOval(d.x - 3, d.y - 3, 6, 6);
                }
            }
        };
        bgTimer.start();
    }

    private void ensureLiveStatusTable() {
        String sql = """
                CREATE TABLE IF NOT EXISTS bus_live_status (
                    route_no VARCHAR(32) PRIMARY KEY,
                    route_name VARCHAR(160) NOT NULL,
                    driver_state VARCHAR(24) NOT NULL DEFAULT 'STOPPED',
                    progress DOUBLE NOT NULL DEFAULT 0.0,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                )
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement()) {
            st.execute(sql);
        } catch (SQLException ignored) {
        }
    }

    private void loadRoutesFromDb() {
        routes.clear();
        String sql = "SELECT route_number, route_name FROM routes ORDER BY route_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String no = safe(rs.getString("route_number"));
                String name = safe(rs.getString("route_name"));
                if (!no.isEmpty()) {
                    routes.add(new RouteEntry(no, name.isEmpty() ? "Route " + no : name));
                }
            }
        } catch (SQLException ignored) {
        }
        if (routes.isEmpty()) {
            routes.add(new RouteEntry("58", "Thakhin Mya Park - Sule - Thakhin Mya Park"));
        }
    }

    private void populateDropdown() {
        if (cmbDriverRoute == null) return;
        cmbDriverRoute.getItems().clear();
        for (RouteEntry r : routes) {
            cmbDriverRoute.getItems().add(r.display());
        }
        if (!routes.isEmpty()) {
            cmbDriverRoute.setValue(routes.get(0).display());
        }
        cmbDriverRoute.valueProperty().addListener((obs, o, n) -> refreshSelectedRouteState());
    }

    private RouteEntry selectedRoute() {
        String val = cmbDriverRoute != null ? cmbDriverRoute.getValue() : null;
        if (val != null) {
            for (RouteEntry r : routes) {
                if (r.display().equals(val)) return r;
            }
        }
        return routes.isEmpty() ? null : routes.get(0);
    }

    @FXML
    private void handleStart(ActionEvent event) {
        RouteEntry r = selectedRoute();
        if (r == null) return;
        saveDriverState(r, "RUNNING", 0.0);
        currentStateCode = "RUNNING";
        updateStateBadge("RUNNING", "#4ADE80");
        setStatus("Started YBS-" + r.routeNo + " (Simulated ETA live on User Map).", "#4ADE80");
    }

    @FXML
    private void handleMaintenance(ActionEvent event) {
        RouteEntry r = selectedRoute();
        if (r == null) return;
        saveDriverState(r, "MAINTENANCE", null);
        currentStateCode = "MAINTENANCE";
        updateStateBadge("MAINTENANCE", "#FBBF24");
        setStatus("YBS-" + r.routeNo + " set to MAINTENANCE.", "#FBBF24");
    }

    @FXML
    private void handleStop(ActionEvent event) {
        RouteEntry r = selectedRoute();
        if (r == null) return;
        saveDriverState(r, "STOPPED", 1.0);
        currentStateCode = "STOPPED";
        updateStateBadge("STOPPED (AT END)", "#F87171");
        setStatus("Stopped YBS-" + r.routeNo + " at route end.", "#F87171");
    }

    @FXML
    private void handleLogout(ActionEvent event) {
        if (bgTimer != null) bgTimer.stop();
        Node src = (event != null && event.getSource() instanceof Node n) ? n : driverRoot;
        visualHelper.smoothSwitchRoot(
                src,
                "/GUI/RVLogin.fxml",
                () -> setStatus("RVLogin.fxml not found.", "#F87171"),
                () -> setStatus("Failed to logout.", "#F87171")
        );
    }

    private void refreshSelectedRouteState() {
        RouteEntry r = selectedRoute();
        if (r == null) return;
        String sql = "SELECT driver_state FROM bus_live_status WHERE route_no = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, r.routeNo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String st = safe(rs.getString("driver_state")).toUpperCase(Locale.ROOT);
                    currentStateCode = st.isEmpty() ? "STOPPED" : st;
                    if ("RUNNING".equals(currentStateCode)) updateStateBadge("RUNNING", "#4ADE80");
                    else if ("MAINTENANCE".equals(currentStateCode)) updateStateBadge("MAINTENANCE", "#FBBF24");
                    else updateStateBadge("STOPPED", "#F87171");
                    return;
                }
            }
        } catch (SQLException ignored) {
        }
        currentStateCode = "STOPPED";
        updateStateBadge("STOPPED", "#94A3B8");
    }

    private void saveDriverState(RouteEntry route, String state, Double fixedProgress) {
        String sql = """
                INSERT INTO bus_live_status (route_no, route_name, driver_state, progress)
                VALUES (?, ?, ?, COALESCE(?, 0.0))
                ON DUPLICATE KEY UPDATE
                    route_name = VALUES(route_name),
                    driver_state = VALUES(driver_state),
                    progress = COALESCE(?, progress)
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, route.routeNo);
            ps.setString(2, route.routeName);
            ps.setString(3, state);
            if (fixedProgress == null) {
                ps.setNull(4, Types.DOUBLE);
                ps.setNull(5, Types.DOUBLE);
            } else {
                ps.setDouble(4, fixedProgress);
                ps.setDouble(5, fixedProgress);
            }
            ps.executeUpdate();
        } catch (SQLException ex) {
            ex.printStackTrace();
            setStatus("DB error: " + ex.getMessage(), "#F87171");
        }
    }

    private void updateStateBadge(String text, String colorHex) {
        if (lblCurrentState != null) {
            lblCurrentState.setText(text);
            lblCurrentState.setStyle("-fx-text-fill: " + colorHex + "; -fx-font-size: 15px; -fx-font-weight: bold;");
        }
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private void setStatus(String msg, String colorHex) {
        if (lblStatusMsg != null) {
            lblStatusMsg.setText(msg);
            lblStatusMsg.setStyle("-fx-text-fill: " + colorHex + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        }
    }
}