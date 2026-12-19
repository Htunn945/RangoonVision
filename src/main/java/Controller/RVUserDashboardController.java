package Controller;

import Database.DatabaseConnection;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class RVUserDashboardController {

    private record BusStopInfo(int index, String stopName, String address, double nx, double ny) {}

    private static final class RouteTracker {
        final String routeNo;
        final String routeName;
        final List<BusStopInfo> stops;
        final double secondsPerStop; // simulated travel time between consecutive stops
        double progress;           // 0.0 -> 1.0 across all stops
        String driverState;        // RUNNING | MAINTENANCE | STOPPED

        RouteTracker(String routeNo, String routeName, List<BusStopInfo> stops, double secondsPerStop) {
            this.routeNo = routeNo;
            this.routeName = routeName;
            this.stops = stops;
            this.secondsPerStop = secondsPerStop;
            this.progress = 0.0;
            this.driverState = "STOPPED";
        }

        String displayLabel() {
            return "YBS-" + routeNo + " • " + routeName;
        }
    }

    private static final String CARD_STYLE =
            "-fx-background-color: #0b0f19; -fx-background-radius: 10; -fx-border-color: rgba(243, 152, 56, 0.22); -fx-border-radius: 10;";
    private static final String COMBO_BASE =
            "-fx-background-color: #0B0F19; -fx-control-inner-background: #0B0F19; -fx-background-radius: 8; -fx-border-color: rgba(243, 152, 56, 0.45); -fx-border-radius: 8; -fx-padding: 4 8 4 8;";
    private static final String COMBO_HOVER =
            "-fx-background-color: #102B4E; -fx-control-inner-background: #102B4E; -fx-background-radius: 8; -fx-border-color: #F39838; -fx-border-radius: 8; -fx-padding: 4 8 4 8;";

    @FXML private BorderPane userRoot;
    @FXML private Label lblPageTitle;
    @FXML private Label lblAvailableLines;
    @FXML private Label lblOngoingBuses;
    @FXML private Label lblSavedLines;
    @FXML private Label lblStatusMsg;

    @FXML private Button btnNavMap;
    @FXML private Button btnNavLines;
    @FXML private Button btnNavSaved;
    @FXML private Button btnToggleMove;
    @FXML private Button btnRefresh;
    @FXML private Button btnLogout;

    @FXML private ComboBox<String> cmbRouteSelect;
    @FXML private TextField txtSearchRoute;
    @FXML private VBox mapSection;
    @FXML private Canvas userMapCanvas;
    @FXML private ScrollPane listScroll;
    @FXML private VBox listContainer;

    private String activeView = "MAP";
    private String selectedRouteNo = "58";
    private boolean userMotionEnabled = true;
    private boolean updatingDropdown = false;
    private long lastNanos = 0L;

    private final List<RouteTracker> routes = new ArrayList<>();
    private final Set<String> savedRouteNos = new HashSet<>();
    private final LoginVisualHelper visualHelper = new LoginVisualHelper();

    private AnimationTimer timer;
    private ScheduledExecutorService poller;

    @FXML
    public void initialize() {
        setupCanvas();
        loadRoutesAndStops();
        syncDriverStatesFromDb(true);
        styleDarkComboBox(cmbRouteSelect);
        populateDropdown();
        setupDropdownListener();
        setupHovers();
        startLoop();
        startPoller();

        if (txtSearchRoute != null) {
            txtSearchRoute.textProperty().addListener((obs, o, n) -> {
                if ("STOPS".equals(activeView) || "SAVED".equals(activeView)) {
                    renderListSection();
                }
            });
        }

        updateStats();
        switchView();
    }

    private void setupHovers() {
        applyHover(
                btnToggleMove,
                "-fx-background-color: #102B4E; -fx-text-fill: #4ADE80; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 6 12 6 12; -fx-background-radius: 7; -fx-cursor: hand;",
                "-fx-background-color: #163A6A; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 6 12 6 12; -fx-background-radius: 7; -fx-border-color: #4ADE80; -fx-border-radius: 7; -fx-cursor: hand;"
        );
        applyHover(
                btnRefresh,
                "-fx-background-color: #102B4E; -fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-font-size: 11.5px; -fx-padding: 9 12 9 12; -fx-background-radius: 8; -fx-cursor: hand;",
                "-fx-background-color: #163A6A; -fx-text-fill: #F39838; -fx-font-weight: bold; -fx-font-size: 11.5px; -fx-padding: 9 12 9 12; -fx-background-radius: 8; -fx-border-color: #F39838; -fx-border-radius: 8; -fx-cursor: hand;"
        );
        applyHover(
                btnLogout,
                "-fx-background-color: #5B0E14; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 11.5px; -fx-padding: 9 12 9 12; -fx-background-radius: 8; -fx-cursor: hand;",
                "-fx-background-color: #88131E; -fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-font-size: 11.5px; -fx-padding: 9 12 9 12; -fx-background-radius: 8; -fx-border-color: #F39838; -fx-border-radius: 8; -fx-cursor: hand;"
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
                setStyle("-fx-background-color: #0B0F19; -fx-text-fill: #F1E194; -fx-font-size: 12.5px; -fx-font-weight: bold;");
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
                    String rowNormal = "-fx-background-color: #08142C; -fx-text-fill: #E2E8F0; -fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 8 12 8 12;";
                    String rowHover = "-fx-background-color: #163A6A; -fx-text-fill: #F39838; -fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 8 12 8 12;";
                    setStyle(isSelected() ? rowHover : rowNormal);
                    setOnMouseEntered(e -> setStyle(rowHover));
                    setOnMouseExited(e -> setStyle(isSelected() ? rowHover : rowNormal));
                }
            }
        });
    }

    private void setupCanvas() {
        if (userMapCanvas == null || mapSection == null) return;
        userMapCanvas.widthProperty().bind(mapSection.widthProperty().subtract(12));
        userMapCanvas.heightProperty().bind(mapSection.heightProperty().subtract(56));
        userMapCanvas.widthProperty().addListener((obs, o, n) -> drawMap());
        userMapCanvas.heightProperty().addListener((obs, o, n) -> drawMap());
    }

    private RouteTracker activeRoute() {
        if (routes.isEmpty()) return null;
        for (RouteTracker r : routes) {
            if (r.routeNo.equalsIgnoreCase(selectedRouteNo)) return r;
        }
        return routes.get(0);
    }

    private void startLoop() {
        timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastNanos == 0L) {
                    lastNanos = now;
                    return;
                }
                double dt = (now - lastNanos) / 1_000_000_000.0;
                lastNanos = now;

                RouteTracker cur = activeRoute();
                if (userMotionEnabled && cur != null && "RUNNING".equalsIgnoreCase(cur.driverState)) {
                    int segments = Math.max(1, cur.stops.size() - 1);
                    double totalCycleSeconds = segments * cur.secondsPerStop;
                    cur.progress += dt / totalCycleSeconds;
                    if (cur.progress >= 1.0) {
                        cur.progress = 0.0; // loop back to start stop
                    }
                }

                if ("MAP".equals(activeView)) {
                    drawMap();
                }
            }
        };
        timer.start();
    }

    private void startPoller() {
        stopPoller();
        poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rv-user-eta-poller");
            t.setDaemon(true);
            return t;
        });

        poller.scheduleAtFixedRate(() -> {
            Map<String, String> stateMap = fetchDriverStates();
            Platform.runLater(() -> {
                applyStates(stateMap, false);
                if ("STOPS".equals(activeView)) {
                    renderStopsEtaList();
                }
            });
        }, 1500L, 1500L, TimeUnit.MILLISECONDS);
    }

    private void stopPoller() {
        if (poller != null && !poller.isShutdown()) {
            poller.shutdownNow();
            poller = null;
        }
    }

    private Map<String, String> fetchDriverStates() {
        Map<String, String> map = new HashMap<>();
        String sql = "SELECT route_no, driver_state FROM bus_live_status";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String rNo = safe(rs.getString("route_no"));
                String st = safe(rs.getString("driver_state")).toUpperCase(Locale.ROOT);
                if (!rNo.isEmpty()) map.put(rNo, st.isEmpty() ? "STOPPED" : st);
            }
        } catch (SQLException ignored) {
        }
        return map;
    }

    private void syncDriverStatesFromDb(boolean autoSelectRunning) {
        applyStates(fetchDriverStates(), autoSelectRunning);
    }

    private void applyStates(Map<String, String> map, boolean autoSelectRunning) {
        String firstRunning = null;
        for (RouteTracker r : routes) {
            String st = map.getOrDefault(r.routeNo, "STOPPED");
            r.driverState = st;
            if ("STOPPED".equals(st)) {
                r.progress = 1.0;
            } else if ("RUNNING".equals(st)) {
                if (r.progress >= 1.0) r.progress = 0.0;
                if (firstRunning == null) firstRunning = r.routeNo;
            }
        }
        if (autoSelectRunning && firstRunning != null) {
            selectedRouteNo = firstRunning;
        }
    }

    private void loadRoutesAndStops() {
        routes.clear();
        List<BusStopInfo> dbStops58 = fetchStopsForRoute58();
        List<BusStopInfo> stops58 = dbStops58.isEmpty() ? buildFallback28Stops() : dbStops58;

        routes.add(new RouteTracker("58", "Thakhin Mya Park - Sule - Thakhin Mya Park", stops58, 4.0));

        String sql = "SELECT route_number, route_name FROM routes WHERE route_number <> '58' ORDER BY route_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int offset = 1;
            while (rs.next()) {
                String rNo = safe(rs.getString("route_number"));
                String rName = safe(rs.getString("route_name"));
                if (!rNo.isEmpty()) {
                    routes.add(new RouteTracker(rNo, rName.isEmpty() ? "Route " + rNo : rName, shiftStops(stops58, offset), 4.5));
                    offset++;
                }
            }
        } catch (SQLException ignored) {
        }
    }

    private List<BusStopInfo> fetchStopsForRoute58() {
        List<String[]> raw = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection()) {
            Set<String> cols = getColumns(conn, "bus_stops");
            boolean hasRouteNo = cols.contains("route_no");
            boolean hasStopOrder = cols.contains("stop_order");

            String orderBy = hasStopOrder ? "stop_order ASC, stop_id ASC" : "stop_id ASC";
            String sql = hasRouteNo
                    ? "SELECT stop_name, address FROM bus_stops WHERE route_no = '58' ORDER BY " + orderBy
                    : "SELECT stop_name, address FROM bus_stops ORDER BY " + orderBy;

            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    raw.add(new String[]{safe(rs.getString("stop_name")), safe(rs.getString("address"))});
                }
            }
        } catch (SQLException ignored) {
        }

        if (raw.isEmpty()) return List.of();
        return mapStopsToLoopCoordinates(raw);
    }

    private Set<String> getColumns(Connection conn, String tableName) {
        Set<String> cols = new HashSet<>();
        try {
            DatabaseMetaData md = conn.getMetaData();
            try (ResultSet rs = md.getColumns(conn.getCatalog(), null, tableName, null)) {
                while (rs.next()) {
                    cols.add(rs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
                }
            }
        } catch (SQLException ignored) {
        }
        return cols;
    }

    private List<BusStopInfo> buildFallback28Stops() {
        List<String[]> raw = List.of(
                new String[]{"Thakhin Mya Park", "သခင်မြပန်းခြံ"},
                new String[]{"Kyaung Gyi Gate", "ကျုံးကြီးဂိတ်"},
                new String[]{"Kyee Li", "ကီလီ"},
                new String[]{"Maw Tin", "မော်တင်"},
                new String[]{"Nyaung Pin Lay Market", "ညောင်ပင်လေးဈေး"},
                new String[]{"Latha", "လသာ"},
                new String[]{"6-Storey Office", "၆ ထပ်ရုံး"},
                new String[]{"Pansodan", "ပန်းဆိုးတန်း"},
                new String[]{"General Post Office", "စာတိုက်ကြီး"},
                new String[]{"Bokalay Market", "ဘိုကလေးဈေး"},
                new String[]{"Botataung Pagoda", "ဗိုလ်တထောင်ဘုရား"},
                new String[]{"Botataung Market", "ဗိုလ်တထောင်ဈေး"},
                new String[]{"Linsadaung", "လင်းစဒေါင်း"},
                new String[]{"Thit Sar Jetty", "သီတာဆိပ်"},
                new String[]{"Masala Factory / Gandhi", "မဆလာစက် / ဂန္ဓီ"},
                new String[]{"50th Street", "လမ်း ၅၀"},
                new String[]{"46th Street", "လမ်း ၄၆"},
                new String[]{"Pansodan", "ပန်းဆိုးတန်း"},
                new String[]{"Bar Street", "ဘားလမ်း"},
                new String[]{"30th Street", "လမ်း ၃၀"},
                new String[]{"Kon Zay Tan", "ကုန်ဈေးတန်း"},
                new String[]{"Latha", "လသာ"},
                new String[]{"15th Street / Nyaung Pin Lay Market", "၁၅ လမ်း / ညောင်ပင်လေးဈေး"},
                new String[]{"San Pya", "စံပြ"},
                new String[]{"Kyee Li", "ကီလီ"},
                new String[]{"Kyaung Gyi Gate", "ကျုံးကြီးဂိတ်"},
                new String[]{"Bogyoke Junction", "ဗိုလ်ချုပ်ကွေ့"},
                new String[]{"Thakhin Mya Park", "သခင်မြပန်းခြံ"}
        );
        return mapStopsToLoopCoordinates(raw);
    }

    private List<BusStopInfo> mapStopsToLoopCoordinates(List<String[]> raw) {
        List<BusStopInfo> list = new ArrayList<>(raw.size());
        int n = Math.max(1, raw.size() - 1);
        for (int i = 0; i < raw.size(); i++) {
            double t = (double) i / n;
            double angle = t * Math.PI * 2.0;
            // Smooth downtown-to-east-loop path inside normalized [0.12 .. 0.88] canvas bounds
            double nx = 0.50 + 0.32 * Math.sin(angle);
            double ny = 0.50 - 0.30 * Math.cos(angle * 0.5);
            list.add(new BusStopInfo(i + 1, raw.get(i)[0], raw.get(i)[1], nx, ny));
        }
        return list;
    }

    private List<BusStopInfo> shiftStops(List<BusStopInfo> base, int shiftIdx) {
        List<BusStopInfo> copy = new ArrayList<>(base.size());
        double dx = (shiftIdx % 3) * 0.03;
        double dy = (shiftIdx % 3) * 0.025;
        for (BusStopInfo s : base) {
            copy.add(new BusStopInfo(
                    s.index(),
                    s.stopName(),
                    s.address(),
                    Math.max(0.10, Math.min(0.90, s.nx() + dx)),
                    Math.max(0.12, Math.min(0.88, s.ny() + dy))
            ));
        }
        return copy;
    }

    private void populateDropdown() {
        if (cmbRouteSelect == null) return;
        updatingDropdown = true;
        cmbRouteSelect.getItems().clear();
        for (RouteTracker r : routes) {
            cmbRouteSelect.getItems().add(r.displayLabel());
        }
        RouteTracker cur = activeRoute();
        if (cur != null) cmbRouteSelect.setValue(cur.displayLabel());
        updatingDropdown = false;
    }

    private void setupDropdownListener() {
        if (cmbRouteSelect == null) return;
        cmbRouteSelect.valueProperty().addListener((obs, oldV, newV) -> {
            if (updatingDropdown || newV == null) return;
            for (RouteTracker r : routes) {
                if (r.displayLabel().equals(newV)) {
                    selectedRouteNo = r.routeNo;
                    setStatus("Showing YBS-" + r.routeNo + " (" + r.stops.size() + " stops) • State: " + r.driverState, "#4ADE80");
                    break;
                }
            }
            if (!"MAP".equals(activeView)) {
                activeView = "MAP";
                switchView();
            } else {
                drawMap();
            }
        });
    }

    @FXML
    private void handleShowMap(ActionEvent event) {
        activeView = "MAP";
        switchView();
    }

    @FXML
    private void handleShowLines(ActionEvent event) {
        activeView = "STOPS";
        switchView();
    }

    @FXML
    private void handleShowSaved(ActionEvent event) {
        activeView = "SAVED";
        switchView();
    }

    @FXML
    private void handleToggleMove(ActionEvent event) {
        userMotionEnabled = !userMotionEnabled;
        if (btnToggleMove != null) {
            btnToggleMove.setText(userMotionEnabled ? "PAUSE SIMULATION" : "RESUME SIMULATION");
        }
        setStatus(userMotionEnabled ? "Simulated ETA & bus motion active." : "Simulated ETA paused.", "#F1E194");
    }

    @FXML
    private void handleRefresh(ActionEvent event) {
        loadRoutesAndStops();
        syncDriverStatesFromDb(false);
        populateDropdown();
        updateStats();
        switchView();
        setStatus("Reloaded stops & driver status.", "#F1E194");
    }

    @FXML
    private void handleLogout(ActionEvent event) {
        if (timer != null) timer.stop();
        stopPoller();
        Node src = (event != null && event.getSource() instanceof Node n) ? n : userRoot;
        visualHelper.smoothSwitchRoot(
                src,
                "/GUI/RVLogin.fxml",
                () -> setStatus("RVLogin.fxml not found.", "#F87171"),
                () -> setStatus("Failed to logout.", "#F87171")
        );
    }

    private void switchView() {
        styleNav(btnNavMap, "MAP".equals(activeView));
        styleNav(btnNavLines, "STOPS".equals(activeView));
        styleNav(btnNavSaved, "SAVED".equals(activeView));

        if (lblPageTitle != null) {
            switch (activeView) {
                case "STOPS" -> lblPageTitle.setText("ALL STOPS & SIMULATED ARRIVAL TIMES (ETA)");
                case "SAVED" -> lblPageTitle.setText("SAVED FAVORITE LINES");
                default -> lblPageTitle.setText("YBS LIVE CORRIDOR & SIMULATED ETA MAP");
            }
        }

        boolean showList = !"MAP".equals(activeView);
        if (mapSection != null) {
            mapSection.setVisible(!showList);
            mapSection.setManaged(!showList);
        }
        if (listScroll != null) {
            listScroll.setVisible(showList);
            listScroll.setManaged(showList);
        }

        if (showList) {
            renderListSection();
        } else {
            drawMap();
        }
    }

    private void styleNav(Button btn, boolean selected) {
        if (btn == null) return;
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.setStyle(selected
                ? "-fx-background-color: linear-gradient(to right, #F39838, #F39821); -fx-text-fill: #040B16; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 10 14 10 14; -fx-background-radius: 9; -fx-cursor: hand;"
                : "-fx-background-color: #0b0f19; -fx-text-fill: #CBD5E1; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 10 14 10 14; -fx-background-radius: 9; -fx-border-color: rgba(243, 152, 56, 0.24); -fx-border-radius: 9; -fx-cursor: hand;"
        );
    }

    private void renderListSection() {
        if ("SAVED".equals(activeView)) {
            renderSavedList();
        } else {
            renderStopsEtaList();
        }
    }

    private void renderStopsEtaList() {
        if (listContainer == null) return;
        listContainer.getChildren().clear();

        RouteTracker cur = activeRoute();
        if (cur == null || cur.stops.isEmpty()) return;

        String q = txtSearchRoute != null && txtSearchRoute.getText() != null
                ? txtSearchRoute.getText().trim().toLowerCase(Locale.ROOT)
                : "";

        int totalStops = cur.stops.size();
        double currentStopPos = cur.progress * Math.max(1, totalStops - 1);

        for (BusStopInfo s : cur.stops) {
            String hay = (s.stopName() + " " + s.address()).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !hay.contains(q)) continue;

            double stopCoord = s.index() - 1;
            double remainingStops = stopCoord - currentStopPos;
            if (remainingStops < 0) {
                remainingStops += Math.max(1, totalStops - 1);
            }

            int etaSec = (int) Math.round(remainingStops * cur.secondsPerStop);
            String etaText;
            if (!"RUNNING".equalsIgnoreCase(cur.driverState)) {
                etaText = cur.driverState;
            } else if (etaSec <= 1) {
                etaText = "ARRIVING NOW";
            } else {
                int mins = etaSec / 60;
                int secs = etaSec % 60;
                etaText = mins > 0 ? (mins + "m " + secs + "s") : (secs + "s");
            }

            HBox row = new HBox(12.0);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(9.0, 14.0, 9.0, 14.0));
            row.setStyle(CARD_STYLE);

            Label num = new Label("#" + s.index());
            num.setPrefWidth(42.0);
            num.setStyle("-fx-text-fill: #F39838; -fx-font-weight: bold; -fx-font-size: 12px;");

            VBox info = new VBox(2.0);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label l1 = new Label(s.stopName());
            l1.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12.5px;");
            Label l2 = new Label(s.address());
            l2.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11px;");
            info.getChildren().addAll(l1, l2);

            Label etaLbl = new Label("ETA: " + etaText);
            etaLbl.setStyle("-fx-text-fill: #4ADE80; -fx-font-weight: bold; -fx-font-size: 11.5px;");

            row.getChildren().addAll(num, info, etaLbl);
            listContainer.getChildren().add(row);
        }
    }

    private void renderSavedList() {
        if (listContainer == null) return;
        listContainer.getChildren().clear();

        for (RouteTracker r : routes) {
            boolean isSaved = savedRouteNos.contains(r.routeNo);
            HBox row = new HBox(12.0);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(10.0, 14.0, 10.0, 14.0));
            row.setStyle(CARD_STYLE);

            Label badge = new Label("YBS-" + r.routeNo);
            badge.setPrefWidth(82.0);
            badge.setStyle("-fx-background-color: rgba(243, 152, 56, 0.16); -fx-text-fill: #F39838; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 5 8 5 8; -fx-background-radius: 6;");

            VBox info = new VBox(2.0);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label l1 = new Label(r.routeName);
            l1.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12.5px;");
            Label l2 = new Label("Stops: " + r.stops.size() + "  •  State: " + r.driverState);
            l2.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11px;");
            info.getChildren().addAll(l1, l2);

            Button btnToggleSave = new Button(isSaved ? "★ SAVED" : "☆ SAVE");
            btnToggleSave.setStyle("-fx-background-color: #102B4E; -fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 6 10 6 10; -fx-background-radius: 7; -fx-cursor: hand;");
            btnToggleSave.setOnAction(ev -> {
                if (isSaved) savedRouteNos.remove(r.routeNo);
                else savedRouteNos.add(r.routeNo);
                updateStats();
                renderSavedList();
            });

            Button btnMap = new Button("MAP");
            btnMap.setStyle("-fx-background-color: linear-gradient(to right, #F39838, #F39821); -fx-text-fill: #040B16; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 6 12 6 12; -fx-background-radius: 7; -fx-cursor: hand;");
            btnMap.setOnAction(ev -> {
                selectedRouteNo = r.routeNo;
                populateDropdown();
                activeView = "MAP";
                switchView();
            });

            row.getChildren().addAll(badge, info, btnToggleSave, btnMap);
            listContainer.getChildren().add(row);
        }
    }

    private void drawMap() {
        if (userMapCanvas == null) return;
        double w = userMapCanvas.getWidth();
        double h = userMapCanvas.getHeight();
        if (w <= 30 || h <= 30) return;

        GraphicsContext gc = userMapCanvas.getGraphicsContext2D();
        gc.setFill(Color.web("#061022"));
        gc.fillRect(0, 0, w, h);

        gc.setStroke(Color.web("#0E2242"));
        gc.setLineWidth(1.0);
        for (double gx = 0; gx < w; gx += 48) gc.strokeLine(gx, 0, gx, h);
        for (double gy = 0; gy < h; gy += 48) gc.strokeLine(0, gy, w, gy);

        RouteTracker cur = activeRoute();
        if (cur == null || cur.stops.size() < 2) return;

        List<BusStopInfo> stops = cur.stops;
        gc.setStroke(Color.web("#F39838"));
        gc.setLineWidth(3.5);
        for (int i = 0; i < stops.size() - 1; i++) {
            gc.strokeLine(
                    stops.get(i).nx() * w, stops.get(i).ny() * h,
                    stops.get(i + 1).nx() * w, stops.get(i + 1).ny() * h
            );
        }

        for (int i = 0; i < stops.size(); i++) {
            BusStopInfo s = stops.get(i);
            double sx = s.nx() * w;
            double sy = s.ny() * h;

            gc.setFill(Color.web("#040B16"));
            gc.fillOval(sx - 4, sy - 4, 8, 8);
            gc.setStroke(Color.web("#38BDF8"));
            gc.setLineWidth(1.5);
            gc.strokeOval(sx - 4, sy - 4, 8, 8);

            if (i == 0 || i == stops.size() - 1 || i % 4 == 0) {
                gc.setFill(Color.web("#CBD5E1"));
                gc.fillText(s.index() + ". " + s.stopName(), sx + 6, sy - 5);
            }
        }

        double effProg = "STOPPED".equalsIgnoreCase(cur.driverState) ? 1.0 : Math.max(0.0, Math.min(0.999999, cur.progress));
        int segs = stops.size() - 1;
        double scaled = effProg * segs;
        int idx = (int) scaled;
        double frac = scaled - idx;

        BusStopInfo a = stops.get(idx);
        BusStopInfo b = stops.get(Math.min(idx + 1, stops.size() - 1));
        double bx = (a.nx() + (b.nx() - a.nx()) * frac) * w;
        double by = (a.ny() + (b.ny() - a.ny()) * frac) * h;

        int etaNextSec = (int) Math.round((1.0 - frac) * cur.secondsPerStop);
        String etaInfo = "RUNNING".equalsIgnoreCase(cur.driverState)
                ? ("Next: " + b.stopName() + " (~" + etaNextSec + "s)")
                : cur.driverState;

        Color busColor = "RUNNING".equalsIgnoreCase(cur.driverState)
                ? Color.web("#4ADE80")
                : ("MAINTENANCE".equalsIgnoreCase(cur.driverState) ? Color.web("#FBBF24") : Color.web("#F87171"));

        gc.setFill(busColor);
        gc.fillOval(bx - 7.5, by - 7.5, 15, 15);
        gc.setStroke(Color.web("#040B16"));
        gc.setLineWidth(2.0);
        gc.strokeOval(bx - 7.5, by - 7.5, 15, 15);

        gc.setFill(Color.WHITE);
        gc.fillText("YBS-" + cur.routeNo + " • " + etaInfo, bx + 12, by + 4);

        gc.setFill(Color.rgb(8, 20, 44, 0.92));
        gc.fillRoundRect(12, 12, 430, 28, 8, 8);
        gc.setFill(busColor);
        gc.fillText("YBS-" + cur.routeNo + " • Stops: " + stops.size() + " • State: " + cur.driverState, 22, 30);
    }

    private void updateStats() {
        if (lblAvailableLines != null) lblAvailableLines.setText(String.valueOf(routes.size()));
        RouteTracker cur = activeRoute();
        int totalStops = cur != null ? cur.stops.size() : 0;
        if (lblOngoingBuses != null) lblOngoingBuses.setText(String.valueOf(totalStops));
        if (lblSavedLines != null) lblSavedLines.setText(String.valueOf(savedRouteNos.size()));
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private void setStatus(String msg, String hex) {
        if (lblStatusMsg != null) {
            lblStatusMsg.setText(msg);
            lblStatusMsg.setStyle("-fx-text-fill: " + hex + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        }
    }
}