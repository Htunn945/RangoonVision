package Controller;

import Database.DatabaseConnection;
import javafx.animation.AnimationTimer;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;
import java.util.Locale;

public class RVAdminDashboardController {

    private record RouteLineData(int routeId, String routeNo, String routeName, int busCount, int ongoingTrips) {}

    private static final String ROW_CARD_STYLE =
            "-fx-background-color: #0b0f19; -fx-background-radius: 10; -fx-border-color: rgba(243, 152, 56, 0.22); -fx-border-radius: 10;";
    private static final String INPUT_STYLE =
            "-fx-background-color: #0b0f19; -fx-text-fill: #FFFFFF; -fx-prompt-text-fill: #64748B; -fx-font-size: 12px; -fx-padding: 7 10 7 10; -fx-background-radius: 8; -fx-border-color: rgba(243, 152, 56, 0.35); -fx-border-radius: 8;";

    @FXML private BorderPane adminRoot;
    @FXML private Label lblPageTitle;
    @FXML private Label lblTotalUsers;
    @FXML private Label lblTotalBuses;
    @FXML private Label lblActiveTrips;
    @FXML private Label lblTotalRoutes;
    @FXML private Label lblStatusMsg;

    @FXML private Button btnNavMap;
    @FXML private Button btnNavLines;
    @FXML private Button btnNavUsers;
    @FXML private Button btnNavFleet;
    @FXML private Button btnNavTrips;
    @FXML private Button btnDualDemo;
    @FXML private Button btnToggleMove;
    @FXML private Button btnRefresh;
    @FXML private Button btnLogout;

    @FXML private TextField txtSearch;
    @FXML private StackPane pageStack;
    @FXML private VBox mapPage;
    @FXML private Canvas adminMapCanvas;
    @FXML private ScrollPane pageScroll;
    @FXML private VBox pageContainer;

    private String activePage = "MAP";
    private boolean motionEnabled = true;
    private long lastFrameNanos = 0L;
    private double simProgress = 0.0;
    private String liveDriverState = "STOPPED";

    private final LoginVisualHelper visualHelper = new LoginVisualHelper();
    private final SecureRandom secureRandom = new SecureRandom();
    private AnimationTimer moveTimer;
    private Stage activeDriverStage;
    private Stage activeUserStage;

    @FXML
    public void initialize() {
        if (adminRoot != null) {
            UserMainController.applyThemeTo(adminRoot, getClass());
        }
        setupCanvasMap();
        startMotionLoop();

        if (txtSearch != null) {
            txtSearch.textProperty().addListener((obs, oldV, newV) -> {
                if (!"MAP".equals(activePage)) {
                    renderCurrentPage();
                }
            });
        }

        refreshAll();
    }

    private void setupCanvasMap() {
        if (adminMapCanvas == null || mapPage == null) return;
        adminMapCanvas.widthProperty().bind(mapPage.widthProperty().subtract(16));
        adminMapCanvas.heightProperty().bind(mapPage.heightProperty().subtract(64));
        adminMapCanvas.widthProperty().addListener((obs, o, n) -> drawCanvasMap());
        adminMapCanvas.heightProperty().addListener((obs, o, n) -> drawCanvasMap());
    }

    private void startMotionLoop() {
        moveTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = now;
                    return;
                }
                double dt = (now - lastFrameNanos) / 1_000_000_000.0;
                lastFrameNanos = now;

                if (motionEnabled && "RUNNING".equalsIgnoreCase(liveDriverState)) {
                    simProgress += 0.035 * dt;
                    if (simProgress >= 1.0) simProgress = 0.0;
                }

                if ("MAP".equals(activePage)) {
                    drawCanvasMap();
                }
            }
        };
        moveTimer.start();
    }

    private URL resolveFxml(String primaryPath, String fallbackPath) {
        URL url = getClass().getResource(primaryPath);
        if (url == null && fallbackPath != null) {
            url = getClass().getResource(fallbackPath);
        }
        return url;
    }

    @FXML
    private void handleOpenDualDemo(ActionEvent event) {
        try {
            Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
            double halfW = bounds.getWidth() / 2.0;
            double fullH = bounds.getHeight();

            closeExistingDemoStages();

            URL driverUrl = resolveFxml("/GUI/DriverDashboard.fxml", "/view/DriverDashboard.fxml");
            if (driverUrl == null) {
                setStatus("DriverDashboard.fxml not found in /GUI or /view.", "#F87171");
                return;
            }

            URL userUrl = resolveFxml("/GUI/UserDashboard.fxml", "/GUI/UserMain.fxml");
            if (userUrl == null) {
                setStatus("UserDashboard.fxml / UserMain.fxml not found in /GUI.", "#F87171");
                return;
            }

            Parent driverRoot = FXMLLoader.load(driverUrl);
            UserMainController.applyThemeTo(driverRoot, getClass());
            Stage driverStage = new Stage();
            driverStage.setTitle("Rangoon Vision • DRIVER CONSOLE");
            driverStage.setScene(new Scene(driverRoot));
            driverStage.setX(bounds.getMinX());
            driverStage.setY(bounds.getMinY());
            driverStage.setWidth(halfW);
            driverStage.setHeight(fullH);
            driverStage.setOnCloseRequest(e -> activeDriverStage = null);
            driverStage.show();
            activeDriverStage = driverStage;

            FXMLLoader userLoader = new FXMLLoader(userUrl);
            Parent userRoot = userLoader.load();
            if (userLoader.getController() instanceof UserMainController userCtrl) {
                userCtrl.setLoggedInUser(SessionManager.getCurrentUsername());
            }
            UserMainController.applyThemeTo(userRoot, getClass());
            Stage userStage = new Stage();
            userStage.setTitle("Rangoon Vision • PASSENGER LIVE MAP");
            userStage.setScene(new Scene(userRoot));
            userStage.setX(bounds.getMinX() + halfW);
            userStage.setY(bounds.getMinY());
            userStage.setWidth(halfW);
            userStage.setHeight(fullH);
            userStage.setOnCloseRequest(e -> activeUserStage = null);
            userStage.show();
            activeUserStage = userStage;

            setStatus("Opened Dual Demo Windows (Left: Driver, Right: User Live Map).", "#4ADE80");
        } catch (IOException ex) {
            ex.printStackTrace();
            setStatus("Failed to open dual demo windows: " + ex.getMessage(), "#F87171");
        }
    }

    private void closeExistingDemoStages() {
        if (activeDriverStage != null) {
            activeDriverStage.close();
            activeDriverStage = null;
        }
        if (activeUserStage != null) {
            activeUserStage.close();
            activeUserStage = null;
        }
    }

    @FXML private void handleShowMapPage(ActionEvent event) { activePage = "MAP"; switchPageView(); }
    @FXML private void handleShowLinesPage(ActionEvent event) { activePage = "LINES"; switchPageView(); }
    @FXML private void handleShowUsersPage(ActionEvent event) { activePage = "USERS"; switchPageView(); }
    @FXML private void handleShowFleetPage(ActionEvent event) { activePage = "FLEET"; switchPageView(); }
    @FXML private void handleShowTripsPage(ActionEvent event) { activePage = "TRIPS"; switchPageView(); }

    @FXML
    private void handleToggleMove(ActionEvent event) {
        motionEnabled = !motionEnabled;
        if (btnToggleMove != null) {
            btnToggleMove.setText(motionEnabled ? "PAUSE ADMIN VIEW" : "RESUME ADMIN VIEW");
        }
        setStatus(motionEnabled ? "Admin corridor simulation active." : "Admin corridor simulation paused.", "#F1E194");
    }

    @FXML
    private void handleRefresh(ActionEvent event) {
        refreshAll();
    }

    @FXML
    private void handleLogout(ActionEvent event) {
        if (moveTimer != null) moveTimer.stop();
        closeExistingDemoStages();
        SessionManager.clear();
        Node source = (event != null && event.getSource() instanceof Node n) ? n : adminRoot;
        visualHelper.smoothSwitchRoot(
                source,
                "/GUI/RVLogin.fxml",
                () -> setStatus("RVLogin.fxml not found.", "#F87171"),
                () -> setStatus("Failed to logout.", "#F87171")
        );
    }

    private void switchPageView() {
        updateLeftNavStyles();
        if (lblPageTitle != null) {
            switch (activePage) {
                case "LINES" -> lblPageTitle.setText("BUS LINES DIRECTORY");
                case "USERS" -> lblPageTitle.setText("USERS & DRIVER ACCOUNTS");
                case "FLEET" -> lblPageTitle.setText("BUS FLEET MANAGEMENT");
                case "TRIPS" -> lblPageTitle.setText("LIVE & SCHEDULED TRIPS");
                default -> lblPageTitle.setText("ADMIN CORRIDOR OVERVIEW");
            }
        }

        boolean isMap = "MAP".equals(activePage);
        if (mapPage != null) {
            mapPage.setVisible(isMap);
            mapPage.setManaged(isMap);
        }
        if (pageScroll != null) {
            pageScroll.setVisible(!isMap);
            pageScroll.setManaged(!isMap);
        }

        if (isMap) drawCanvasMap();
        else renderCurrentPage();
    }

    private void refreshAll() {
        loadStats();
        syncAdminStateFromDb();
        switchPageView();
        setStatus("Refreshed admin overview.", "#F1E194");
    }

    private void syncAdminStateFromDb() {
        String sql = "SELECT driver_state, progress FROM bus_live_status WHERE route_no = '58' LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                liveDriverState = safe(rs.getString("driver_state")).toUpperCase(Locale.ROOT);
                simProgress = Math.max(0.0, Math.min(1.0, rs.getDouble("progress")));
            }
        } catch (SQLException ignored) {
        }
    }

    private void loadStats() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            if (lblTotalUsers != null) lblTotalUsers.setText(String.valueOf(countTable(conn, "SELECT COUNT(*) FROM users")));
            if (lblTotalBuses != null) lblTotalBuses.setText(String.valueOf(countTable(conn, "SELECT COUNT(*) FROM buses")));
            if (lblActiveTrips != null) lblActiveTrips.setText(String.valueOf(countTable(conn, "SELECT COUNT(*) FROM trips WHERE trip_status = 'ONGOING'")));
            if (lblTotalRoutes != null) lblTotalRoutes.setText(String.valueOf(countTable(conn, "SELECT COUNT(*) FROM routes")));
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void updateLeftNavStyles() {
        styleLeftNavButton(btnNavMap, "MAP".equals(activePage));
        styleLeftNavButton(btnNavLines, "LINES".equals(activePage));
        styleLeftNavButton(btnNavUsers, "USERS".equals(activePage));
        styleLeftNavButton(btnNavFleet, "FLEET".equals(activePage));
        styleLeftNavButton(btnNavTrips, "TRIPS".equals(activePage));
    }

    private void styleLeftNavButton(Button btn, boolean selected) {
        if (btn == null) return;
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.setStyle(selected
                ? "-fx-background-color: linear-gradient(to right, #F39838, #F39821); -fx-text-fill: #040B16; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 10 14 10 14; -fx-background-radius: 9; -fx-cursor: hand;"
                : "-fx-background-color: #0b0f19; -fx-text-fill: #CBD5E1; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 10 14 10 14; -fx-background-radius: 9; -fx-border-color: rgba(243, 152, 56, 0.24); -fx-border-radius: 9; -fx-cursor: hand;"
        );
    }

    private void drawCanvasMap() {
        if (adminMapCanvas == null) return;
        double w = adminMapCanvas.getWidth();
        double h = adminMapCanvas.getHeight();
        if (w <= 30 || h <= 30) return;

        GraphicsContext gc = adminMapCanvas.getGraphicsContext2D();
        gc.setFill(Color.web("#061022"));
        gc.fillRect(0, 0, w, h);

        gc.setStroke(Color.web("#0E2242"));
        gc.setLineWidth(1.0);
        for (double gx = 0; gx < w; gx += 48) gc.strokeLine(gx, 0, gx, h);
        for (double gy = 0; gy < h; gy += 48) gc.strokeLine(0, gy, w, gy);

        double startX = w * 0.15;
        double endX = w * 0.85;
        double midY = h * 0.50;

        gc.setStroke(Color.web("#F39838"));
        gc.setLineWidth(4.0);
        gc.strokeLine(startX, midY, endX, midY);

        double bx = startX + (endX - startX) * simProgress;
        gc.setFill(Color.web("#4ADE80"));
        gc.fillOval(bx - 7, midY - 7, 14, 14);

        gc.setFill(Color.rgb(8, 20, 44, 0.92));
        gc.fillRoundRect(12, 12, 390, 28, 8, 8);
        gc.setFill(Color.web("#F1E194"));
        gc.fillText("YBS-58 Corridor • Driver State: " + liveDriverState, 22, 30);
    }

    private void renderCurrentPage() {
        if (pageContainer == null) return;
        pageContainer.getChildren().clear();

        String filter = txtSearch != null && txtSearch.getText() != null
                ? txtSearch.getText().trim().toLowerCase(Locale.ROOT)
                : "";

        switch (activePage) {
            case "LINES" -> renderBusLinesPage(filter);
            case "USERS" -> renderUsersAndCreateDriverPage(filter);
            case "FLEET" -> renderFleetPage(filter);
            case "TRIPS" -> renderTripsPage(filter);
            default -> {}
        }
    }

    private void renderBusLinesPage(String filter) {
        Label lbl = new Label("YBS Bus Lines (Default Focus: YBS-58 • 28 Stops)");
        lbl.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 14px; -fx-font-weight: bold;");
        pageContainer.getChildren().add(lbl);

        String sql = """
                SELECT r.route_id, r.route_number, r.route_name,
                       COUNT(DISTINCT t.bus_id) AS bus_count,
                       SUM(CASE WHEN t.trip_status = 'ONGOING' THEN 1 ELSE 0 END) AS ongoing_trips
                FROM routes r
                LEFT JOIN trips t ON r.route_id = t.route_id
                GROUP BY r.route_id, r.route_number, r.route_name
                ORDER BY r.route_number ASC
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                RouteLineData line = new RouteLineData(
                        rs.getInt("route_id"),
                        safe(rs.getString("route_number")),
                        safe(rs.getString("route_name")),
                        rs.getInt("bus_count"),
                        rs.getInt("ongoing_trips")
                );
                if (!filter.isEmpty() && !(line.routeNo() + " " + line.routeName()).toLowerCase(Locale.ROOT).contains(filter)) continue;

                HBox row = new HBox(12.0);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(10.0, 14.0, 10.0, 14.0));
                row.setStyle(ROW_CARD_STYLE);

                Label badge = new Label("YBS-" + line.routeNo());
                badge.setStyle("-fx-text-fill: #F39838; -fx-font-weight: bold; -fx-font-size: 12px;");

                VBox info = new VBox(2.0);
                HBox.setHgrow(info, Priority.ALWAYS);
                Label l1 = new Label(line.routeName());
                l1.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12.5px;");
                Label l2 = new Label("Buses: " + line.busCount() + "  •  Ongoing Trips: " + line.ongoingTrips());
                l2.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11px;");
                info.getChildren().addAll(l1, l2);

                row.getChildren().addAll(badge, info);
                pageContainer.getChildren().add(row);
            }
        } catch (SQLException ignored) {
        }
    }

    private void renderUsersAndCreateDriverPage(String filter) {
        Label createHeader = new Label("Create New DRIVER Account");
        createHeader.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 14px; -fx-font-weight: bold;");

        VBox createCard = new VBox(8.0);
        createCard.setPadding(new Insets(12.0));
        createCard.setStyle(ROW_CARD_STYLE);

        HBox row1 = new HBox(8.0);
        TextField txtDriverName = new TextField();
        txtDriverName.setPromptText("Driver Full Name");
        txtDriverName.setPrefWidth(180.0);
        txtDriverName.setStyle(INPUT_STYLE);

        TextField txtDriverEmail = new TextField();
        txtDriverEmail.setPromptText("driver@gmail.com");
        txtDriverEmail.setPrefWidth(220.0);
        txtDriverEmail.setStyle(INPUT_STYLE);

        PasswordField txtDriverPass = new PasswordField();
        txtDriverPass.setPromptText("Password (min 4 chars)");
        txtDriverPass.setPrefWidth(170.0);
        txtDriverPass.setStyle(INPUT_STYLE);

        row1.getChildren().addAll(txtDriverName, txtDriverEmail, txtDriverPass);

        HBox row2 = new HBox(8.0);
        TextField txtDriverNrc = new TextField();
        txtDriverNrc.setPromptText("NRC No (optional)");
        txtDriverNrc.setPrefWidth(180.0);
        txtDriverNrc.setStyle(INPUT_STYLE);

        TextField txtDriverPhone = new TextField();
        txtDriverPhone.setPromptText("Phone Number (optional)");
        txtDriverPhone.setPrefWidth(170.0);
        txtDriverPhone.setStyle(INPUT_STYLE);

        Button btnCreateDriver = new Button("+ CREATE DRIVER");
        btnCreateDriver.setStyle("-fx-background-color: linear-gradient(to right, #F39838, #F39821); -fx-text-fill: #040B16; -fx-font-weight: bold; -fx-font-size: 11.5px; -fx-padding: 7 14 7 14; -fx-background-radius: 8; -fx-cursor: hand;");
        btnCreateDriver.setOnAction(ev -> createDriverAccount(
                txtDriverName.getText(), txtDriverEmail.getText(), txtDriverPass.getText(),
                txtDriverNrc.getText(), txtDriverPhone.getText(),
                txtDriverName, txtDriverEmail, txtDriverPass, txtDriverNrc, txtDriverPhone
        ));

        row2.getChildren().addAll(txtDriverNrc, txtDriverPhone, btnCreateDriver);
        createCard.getChildren().addAll(row1, row2);
        pageContainer.getChildren().addAll(createHeader, createCard);

        String sql = "SELECT user_id, name, email, phone_number, role FROM users ORDER BY user_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("user_id");
                String name = safe(rs.getString("name"));
                String email = safe(rs.getString("email"));
                String phone = safe(rs.getString("phone_number"));
                String role = safe(rs.getString("role")).toUpperCase(Locale.ROOT);

                if (!filter.isEmpty() && !(id + " " + name + " " + email + " " + role).toLowerCase(Locale.ROOT).contains(filter)) continue;

                HBox row = new HBox(12.0);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(10.0, 14.0, 10.0, 14.0));
                row.setStyle(ROW_CARD_STYLE);

                Label lblId = new Label("#" + id);
                lblId.setStyle("-fx-text-fill: #F39838; -fx-font-weight: bold; -fx-font-size: 12px;");

                VBox info = new VBox(2.0);
                HBox.setHgrow(info, Priority.ALWAYS);
                Label l1 = new Label(name + "  •  " + email);
                l1.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12.5px;");
                Label l2 = new Label("Phone: " + (phone.isEmpty() ? "-" : phone) + "  |  Role: " + role);
                l2.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11px;");
                info.getChildren().addAll(l1, l2);

                ComboBox<String> cmbRole = new ComboBox<>();
                cmbRole.getItems().addAll("ADMIN", "DRIVER", "USER");
                cmbRole.setValue(role.isEmpty() ? "USER" : role);
                cmbRole.setStyle("-fx-background-color: #102B4E; -fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-font-size: 11.5px; -fx-background-radius: 7;");
                cmbRole.setCellFactory(lv -> new ListCell<>() {
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        setText(empty || item == null ? null : item);
                        setStyle(empty || item == null
                                ? "-fx-background-color: #08142C;"
                                : "-fx-background-color: #08142C; -fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-padding: 6 10 6 10;");
                    }
                });

                Button btnSave = new Button("UPDATE ROLE");
                btnSave.setStyle("-fx-background-color: #102B4E; -fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 6 12 6 12; -fx-background-radius: 7; -fx-cursor: hand;");
                btnSave.setOnAction(ev -> updateUserRole(id, email, cmbRole.getValue()));

                row.getChildren().addAll(lblId, info, cmbRole, btnSave);
                pageContainer.getChildren().add(row);
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void createDriverAccount(
            String rawName, String rawEmail, String rawPassword, String rawNrc, String rawPhone,
            TextField txtName, TextField txtEmail, PasswordField txtPass, TextField txtNrc, TextField txtPhone
    ) {
        String name = safe(rawName);
        String email = safe(rawEmail).toLowerCase(Locale.ROOT);
        String password = rawPassword == null ? "" : rawPassword;
        String nrc = safe(rawNrc);
        String phone = safe(rawPhone);

        if (name.isEmpty() || !email.matches("^[a-z0-9._%+-]+@gmail\\.com$") || password.length() < 4) {
            setStatus("Provide valid Driver Name, @gmail.com, and 4+ char password.", "#F87171");
            return;
        }

        String insertSql = "INSERT INTO users (name, email, nrc_no, phone_number, password, role) VALUES (?, ?, ?, ?, ?, 'DRIVER')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, nrc.isEmpty() ? null : nrc);
            ps.setString(4, phone.isEmpty() ? null : phone);
            ps.setString(5, hashSaltedSha256(password));
            if (ps.executeUpdate() > 0) {
                txtName.clear();
                txtEmail.clear();
                txtPass.clear();
                txtNrc.clear();
                txtPhone.clear();
                setStatus("Created DRIVER account: " + email, "#4ADE80");
                loadStats();
                renderCurrentPage();
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            setStatus("Failed to create driver: " + ex.getMessage(), "#F87171");
        }
    }

    private String hashSaltedSha256(String plainPassword) {
        try {
            byte[] salt = new byte[16];
            secureRandom.nextBytes(salt);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            byte[] hashed = md.digest(plainPassword.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not supported", e);
        }
    }

    private void updateUserRole(int userId, String email, String newRole) {
        if (newRole == null || newRole.isBlank()) return;
        String sql = "UPDATE users SET role = ? WHERE user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newRole.trim().toUpperCase(Locale.ROOT));
            ps.setInt(2, userId);
            if (ps.executeUpdate() > 0) {
                setStatus("Updated " + email + " role to " + newRole + ".", "#4ADE80");
                loadStats();
                renderCurrentPage();
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void renderFleetPage(String filter) {
        Label header = new Label("YBS Bus Fleet");
        header.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 14px; -fx-font-weight: bold;");
        pageContainer.getChildren().add(header);

        String sql = "SELECT bus_id, bus_number, plate_number, capacity, status FROM buses ORDER BY bus_id DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String busNo = safe(rs.getString("bus_number"));
                String plate = safe(rs.getString("plate_number"));
                int cap = rs.getInt("capacity");
                String status = safe(rs.getString("status"));
                if (!filter.isEmpty() && !(busNo + " " + plate + " " + status).toLowerCase(Locale.ROOT).contains(filter)) continue;

                HBox row = new HBox(12.0);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(10.0, 14.0, 10.0, 14.0));
                row.setStyle(ROW_CARD_STYLE);

                Label lblBus = new Label("🚌 " + busNo + "  (" + plate + ")");
                lblBus.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12.5px;");
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                Label lblMeta = new Label("Seats: " + cap + "  •  Status: " + status);
                lblMeta.setStyle("-fx-text-fill: #F1E194; -fx-font-size: 11.5px; -fx-font-weight: bold;");
                row.getChildren().addAll(lblBus, sp, lblMeta);
                pageContainer.getChildren().add(row);
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void renderTripsPage(String filter) {
        Label header = new Label("Live & Scheduled Trips");
        header.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 14px; -fx-font-weight: bold;");
        pageContainer.getChildren().add(header);

        String sql = """
                SELECT t.trip_id, b.bus_number, r.route_number, r.route_name, t.trip_status, t.start_time
                FROM trips t
                LEFT JOIN buses b ON t.bus_id = b.bus_id
                LEFT JOIN routes r ON t.route_id = r.route_id
                ORDER BY t.trip_id DESC
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int tripId = rs.getInt("trip_id");
                String busNo = safe(rs.getString("bus_number"));
                String routeNo = safe(rs.getString("route_number"));
                String routeName = safe(rs.getString("route_name"));
                String status = safe(rs.getString("trip_status"));
                if (!filter.isEmpty() && !(tripId + " " + busNo + " " + routeNo + " " + status).toLowerCase(Locale.ROOT).contains(filter)) continue;

                HBox row = new HBox(12.0);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(10.0, 14.0, 10.0, 14.0));
                row.setStyle(ROW_CARD_STYLE);

                Label l1 = new Label("Trip #" + tripId + "  •  YBS-" + routeNo + " (" + routeName + ")  •  " + status);
                l1.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12.5px;");
                row.getChildren().add(l1);
                pageContainer.getChildren().add(row);
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private int countTable(Connection conn, String sql) {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException ignored) {
        }
        return 0;
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private void setStatus(String text, String colorHex) {
        if (lblStatusMsg != null) {
            lblStatusMsg.setText(text);
            lblStatusMsg.setStyle("-fx-text-fill: " + colorHex + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        }
    }
}