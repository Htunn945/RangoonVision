package Controller;

import Database.DatabaseConnection;
import Service.LiveBusTrackerService;
import Service.LiveBusTrackerService.BusLivePoint;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import netscape.javascript.JSObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RVUserDashboardController {

    public record RouteItem(
            int routeId,
            String routeNumber,
            String routeName,
            String startLocation,
            String endLocation,
            int estimatedMinutes
    ) {}

    public record StopItem(
            int stopId,
            String stopName,
            double latitude,
            double longitude,
            String address
    ) {}

    public record UpcomingArrival(
            int tripId,
            String routeNumber,
            String destination,
            int etaMinutes,
            String delayLabel,
            String scheduledTime,
            String liveTime,
            int stopsAway
    ) {}

    public class StopBridge {
        public void selectStop(int stopId) {
            Platform.runLater(() -> {
                for (StopItem st : allStops) {
                    if (st.stopId() == stopId) {
                        selectedStop = st;
                        updateStopHeader();
                        renderArrivalsList();
                        break;
                    }
                }
            });
        }
    }

    @FXML private VBox routeFilterRail;
    @FXML private WebView mapWebView;
    @FXML private Label lblStopTitle;
    @FXML private Label lblStopMeta;
    @FXML private Label lblLastUpdated;
    @FXML private TextField txtSearchRoutes;
    @FXML private Label lblRouteSummary;
    @FXML private VBox arrivalsContainer;
    @FXML private Label lblFooterLeft;
    @FXML private Label lblFooterRight;

    private final LiveBusTrackerService trackerService = new LiveBusTrackerService();
    private final List<RouteItem> allRoutes = new ArrayList<>();
    private final List<StopItem> allStops = new ArrayList<>();
    private List<BusLivePoint> latestLivePoints = new ArrayList<>();

    private String selectedRouteNumber = null; // null = ALL
    private StopItem selectedStop = null;
    private boolean mapReady = false;

    @FXML
    public void initialize() {
        loadRoutesAndStops();
        buildRouteFilterButtons();
        initDarkMap();

        if (txtSearchRoutes != null) {
            txtSearchRoutes.textProperty().addListener((obs, oldVal, newVal) -> renderArrivalsList());
        }

        trackerService.start(3, this::onLiveBusUpdate, this::onTrackerError);
    }

    public void shutdown() {
        trackerService.stop();
    }

    private void loadRoutesAndStops() {
        allRoutes.clear();
        allStops.clear();

        String routeSql = """
                SELECT route_id, route_number, route_name, start_location, end_location, estimated_minutes
                FROM routes
                WHERE status = 'ACTIVE'
                ORDER BY CAST(route_number AS UNSIGNED), route_number
                """;

        String stopSql = """
                SELECT stop_id, stop_name, latitude, longitude, address
                FROM bus_stops
                ORDER BY stop_id
                """;

        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(routeSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    allRoutes.add(new RouteItem(
                            rs.getInt("route_id"),
                            rs.getString("route_number"),
                            rs.getString("route_name"),
                            rs.getString("start_location"),
                            rs.getString("end_location"),
                            rs.getInt("estimated_minutes")
                    ));
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(stopSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    allStops.add(new StopItem(
                            rs.getInt("stop_id"),
                            rs.getString("stop_name"),
                            rs.getDouble("latitude"),
                            rs.getDouble("longitude"),
                            rs.getString("address")
                    ));
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }

        if (!allStops.isEmpty()) {
            selectedStop = allStops.get(0);
            updateStopHeader();
        }
    }

    private void buildRouteFilterButtons() {
        if (routeFilterRail == null) return;
        routeFilterRail.getChildren().clear();

        Button btnAll = createRoutePill("ALL", null, "#F39838");
        routeFilterRail.getChildren().add(btnAll);

        String[] palette = {"#F39821", "#F1E194", "#5B0E14", "#38BDF8", "#F39838"};
        for (int i = 0; i < allRoutes.size(); i++) {
            RouteItem r = allRoutes.get(i);
            String color = palette[i % palette.length];
            routeFilterRail.getChildren().add(createRoutePill(r.routeNumber(), r.routeNumber(), color));
        }
    }

    private Button createRoutePill(String text, String routeNum, String accentHex) {
        Button pill = new Button(text);
        boolean active = (selectedRouteNumber == null && routeNum == null)
                || (routeNum != null && routeNum.equalsIgnoreCase(selectedRouteNumber));

        pill.setPrefWidth(48.0);
        pill.setPrefHeight(34.0);
        pill.setStyle(active
                ? "-fx-background-color: linear-gradient(to bottom right, #F39838, #F39821); -fx-text-fill: #040B16; -fx-font-weight: bold; -fx-font-size: 11.5px; -fx-background-radius: 10; -fx-border-color: #F1E194; -fx-border-width: 1.5; -fx-border-radius: 10; -fx-cursor: hand;"
                : "-fx-background-color: #0b0f19; -fx-text-fill: " + accentHex + "; -fx-font-weight: bold; -fx-font-size: 11.5px; -fx-background-radius: 10; -fx-border-color: rgba(243, 152, 56, 0.30); -fx-border-width: 1; -fx-border-radius: 10; -fx-cursor: hand;"
        );

        pill.setOnAction(e -> {
            selectedRouteNumber = routeNum;
            buildRouteFilterButtons();
            pushMapData();
            renderArrivalsList();
        });
        return pill;
    }

    private void initDarkMap() {
        if (mapWebView == null) return;
        WebEngine engine = mapWebView.getEngine();
        engine.setJavaScriptEnabled(true);
        engine.loadContent(buildMapHtml());

        engine.getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == javafx.concurrent.Worker.State.SUCCEEDED) {
                JSObject windowObj = (JSObject) engine.executeScript("window");
                windowObj.setMember("rvStopBridge", new StopBridge());
                mapReady = true;
                pushMapData();
            }
        });
    }

    private void onLiveBusUpdate(List<BusLivePoint> points) {
        this.latestLivePoints = points != null ? points : List.of();
        String nowStr = new SimpleDateFormat("h:mm:ss a", Locale.ENGLISH).format(new Date());
        if (lblLastUpdated != null) {
            lblLastUpdated.setText("Last updated: " + nowStr + " (live)");
        }
        pushMapData();
        renderArrivalsList();
    }

    private void onTrackerError(String errMsg) {
        if (lblLastUpdated != null) {
            lblLastUpdated.setText("Sync warning: " + errMsg);
        }
    }

    private void updateStopHeader() {
        if (selectedStop != null) {
            if (lblStopTitle != null) lblStopTitle.setText(selectedStop.stopName());
            if (lblStopMeta != null) lblStopMeta.setText("Stop #" + String.format("%06d", selectedStop.stopId()));
        } else {
            if (lblStopTitle != null) lblStopTitle.setText("Yangon YBS Live Hub");
            if (lblStopMeta != null) lblStopMeta.setText("All active stops");
        }
    }

    private void renderArrivalsList() {
        if (arrivalsContainer == null) return;
        arrivalsContainer.getChildren().clear();

        String query = txtSearchRoutes != null && txtSearchRoutes.getText() != null
                ? txtSearchRoutes.getText().trim().toLowerCase()
                : "";

        List<UpcomingArrival> items = buildUpcomingArrivals(query);

        if (lblRouteSummary != null) {
            String filterLabel = selectedRouteNumber == null ? "All YBS routes" : "Route YBS-" + selectedRouteNumber;
            lblRouteSummary.setText(filterLabel + " • " + items.size() + " live trips");
        }
        if (lblFooterLeft != null) {
            lblFooterLeft.setText(items.size() + " active departures");
        }
        if (lblFooterRight != null) {
            lblFooterRight.setText("3s real-time sync");
        }

        if (items.isEmpty()) {
            Label empty = new Label("No active YBS trips match the current filter.");
            empty.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 12px; -fx-padding: 16 4 16 4;");
            arrivalsContainer.getChildren().add(empty);
            return;
        }

        for (UpcomingArrival item : items) {
            arrivalsContainer.getChildren().add(createArrivalRow(item));
        }
    }

    private List<UpcomingArrival> buildUpcomingArrivals(String query) {
        List<UpcomingArrival> list = new ArrayList<>();
        SimpleDateFormat timeFmt = new SimpleDateFormat("h:mm a", Locale.ENGLISH);

        for (BusLivePoint pt : latestLivePoints) {
            if (selectedRouteNumber != null && !selectedRouteNumber.equalsIgnoreCase(pt.routeNumber())) {
                continue;
            }

            RouteItem matchedRoute = allRoutes.stream()
                    .filter(r -> r.routeNumber().equalsIgnoreCase(pt.routeNumber()))
                    .findFirst()
                    .orElse(null);

            String dest = matchedRoute != null ? matchedRoute.endLocation() : pt.routeName();
            String searchable = (pt.routeNumber() + " " + dest + " " + pt.busNumber()).toLowerCase();
            if (!query.isEmpty() && !searchable.contains(query)) {
                continue;
            }

            double distKm = selectedStop != null
                    ? haversineKm(pt.latitude(), pt.longitude(), selectedStop.latitude(), selectedStop.longitude())
                    : 2.5;
            double speedSafe = pt.speed() > 3.0 ? pt.speed() : 18.0;
            int etaMin = Math.max(1, (int) Math.round((distKm / speedSafe) * 60.0));
            int stopsAway = Math.max(1, (int) Math.round(distKm / 0.85));

            Date now = new Date();
            Date etaDate = new Date(now.getTime() + etaMin * 60_000L);
            Date schedDate = new Date(etaDate.getTime() - 2 * 60_000L);

            list.add(new UpcomingArrival(
                    pt.tripId(),
                    pt.routeNumber(),
                    dest,
                    etaMin,
                    etaMin <= 5 ? "+1 MIN" : null,
                    timeFmt.format(schedDate),
                    timeFmt.format(etaDate),
                    stopsAway
            ));
        }

        list.sort((a, b) -> Integer.compare(a.etaMinutes(), b.etaMinutes()));
        return list;
    }

    private HBox createArrivalRow(UpcomingArrival item) {
        HBox row = new HBox(10.0);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10.0, 10.0, 10.0, 10.0));
        row.setStyle("-fx-background-color: #0b0f19; -fx-background-radius: 10; -fx-border-color: rgba(243, 152, 56, 0.22); -fx-border-radius: 10;");

        Label badge = new Label("🚌 " + item.routeNumber());
        badge.setStyle("-fx-background-color: #5B0E14; -fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 4 8 4 8; -fx-background-radius: 6; -fx-border-color: rgba(243, 152, 56, 0.45); -fx-border-radius: 6;");

        VBox middle = new VBox(3.0);
        HBox.setHgrow(middle, Priority.ALWAYS);

        Label lblDest = new Label(item.destination());
        lblDest.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12.5px;");

        HBox subInfo = new HBox(8.0);
        subInfo.setAlignment(Pos.CENTER_LEFT);
        if (item.delayLabel() != null) {
            Label chip = new Label(item.delayLabel());
            chip.setStyle("-fx-background-color: rgba(243, 152, 33, 0.20); -fx-text-fill: #F39838; -fx-font-size: 9.5px; -fx-font-weight: bold; -fx-padding: 1 6 1 6; -fx-background-radius: 999;");
            subInfo.getChildren().add(chip);
        } else {
            Label dot = new Label("●");
            dot.setStyle("-fx-text-fill: #F39838; -fx-font-size: 9px;");
            subInfo.getChildren().add(dot);
        }
        Label lblTimes = new Label(item.scheduledTime() + " → " + item.liveTime());
        lblTimes.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 10.5px;");
        subInfo.getChildren().add(lblTimes);

        middle.getChildren().addAll(lblDest, subInfo);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.SOMETIMES);

        VBox right = new VBox(2.0);
        right.setAlignment(Pos.CENTER_RIGHT);

        Label lblEta = new Label(item.etaMinutes() + " min");
        lblEta.setStyle("-fx-text-fill: #F1E194; -fx-font-weight: bold; -fx-font-size: 12.5px;");

        Label lblStops = new Label(item.stopsAway() + (item.stopsAway() == 1 ? " stop away" : " stops away"));
        lblStops.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 10.5px;");

        right.getChildren().addAll(lblEta, lblStops);

        row.getChildren().addAll(badge, middle, spacer, right);
        return row;
    }

    private void pushMapData() {
        if (!mapReady || mapWebView == null) return;

        StringBuilder busesJson = new StringBuilder("[");
        for (BusLivePoint pt : latestLivePoints) {
            if (selectedRouteNumber != null && !selectedRouteNumber.equalsIgnoreCase(pt.routeNumber())) {
                continue;
            }
            if (busesJson.length() > 1) busesJson.append(",");
            busesJson.append("{")
                    .append("\"tripId\":").append(pt.tripId()).append(",")
                    .append("\"route\":\"").append(escapeJs(pt.routeNumber())).append("\",")
                    .append("\"bus\":\"").append(escapeJs(pt.busNumber())).append("\",")
                    .append("\"lat\":").append(pt.latitude()).append(",")
                    .append("\"lng\":").append(pt.longitude()).append(",")
                    .append("\"speed\":").append(pt.speed())
                    .append("}");
        }
        busesJson.append("]");

        StringBuilder stopsJson = new StringBuilder("[");
        for (StopItem st : allStops) {
            boolean isSelected = selectedStop != null && selectedStop.stopId() == st.stopId();
            if (stopsJson.length() > 1) stopsJson.append(",");
            stopsJson.append("{")
                    .append("\"id\":").append(st.stopId()).append(",")
                    .append("\"name\":\"").append(escapeJs(st.stopName())).append("\",")
                    .append("\"lat\":").append(st.latitude()).append(",")
                    .append("\"lng\":").append(st.longitude()).append(",")
                    .append("\"selected\":").append(isSelected)
                    .append("}");
        }
        stopsJson.append("]");

        String script = "if (window.rvUpdateMap) { window.rvUpdateMap(" + busesJson + ", " + stopsJson + "); }";
        Platform.runLater(() -> mapWebView.getEngine().executeScript(script));
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private String escapeJs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }

    private String buildMapHtml() {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8" />
                  <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
                  <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
                  <style>
                    html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #040B16; }
                    .bus-pill {
                      background: linear-gradient(135deg, #F39838, #F39821);
                      color: #040B16;
                      font-weight: 800;
                      font-size: 11px;
                      padding: 3px 8px;
                      border-radius: 999px;
                      border: 1.5px solid #F1E194;
                      white-space: nowrap;
                      box-shadow: 0 3px 10px rgba(0,0,0,0.75);
                    }
                    .stop-dot {
                      width: 11px;
                      height: 11px;
                      background: #38BDF8;
                      border: 2px solid #FFFFFF;
                      border-radius: 50%;
                      box-shadow: 0 0 8px rgba(56, 189, 248, 0.85);
                      cursor: pointer;
                    }
                    .stop-dot.selected {
                      width: 15px;
                      height: 15px;
                      background: #F39838;
                      border: 2.5px solid #F1E194;
                      box-shadow: 0 0 14px rgba(243, 152, 56, 0.95);
                    }
                  </style>
                </head>
                <body>
                  <div id="map"></div>
                  <script>
                    var map = L.map('map', { zoomControl: false }).setView([16.7989, 96.1450], 13);
                    L.tileLayer('https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png', {
                      attribution: '&copy; CARTO',
                      maxZoom: 19
                    }).addTo(map);

                    var busLayer = L.layerGroup().addTo(map);
                    var stopLayer = L.layerGroup().addTo(map);

                    window.rvUpdateMap = function(buses, stops) {
                      busLayer.clearLayers();
                      stopLayer.clearLayers();

                      (stops || []).forEach(function(st) {
                        var cls = st.selected ? 'stop-dot selected' : 'stop-dot';
                        var sz = st.selected ? 16 : 12;
                        var icon = L.divIcon({
                          className: '',
                          html: '<div class="' + cls + '"></div>',
                          iconSize: [sz, sz],
                          iconAnchor: [sz / 2, sz / 2]
                        });
                        var marker = L.marker([st.lat, st.lng], { icon: icon });
                        marker.on('click', function() {
                          if (window.rvStopBridge && window.rvStopBridge.selectStop) {
                            window.rvStopBridge.selectStop(st.id);
                          }
                        });
                        marker.bindPopup('<b>' + st.name + '</b>').addTo(stopLayer);
                      });

                      (buses || []).forEach(function(b) {
                        var icon = L.divIcon({
                          className: '',
                          html: '<div class="bus-pill">🚌 ' + b.route + '</div>',
                          iconSize: [50, 22],
                          iconAnchor: [25, 11]
                        });
                        L.marker([b.lat, b.lng], { icon: icon })
                          .bindPopup('<b>YBS-' + b.route + '</b> (' + b.bus + ')<br/>Speed: ' + b.speed + ' km/h')
                          .addTo(busLayer);
                      });
                    };
                  </script>
                </body>
                </html>
                """;
    }
}