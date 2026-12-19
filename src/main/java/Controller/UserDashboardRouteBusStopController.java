package Controller;

import Database.DatabaseConnection;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class UserDashboardRouteBusStopController {

    @FXML
    private AnchorPane favAnchorPane;

    @FXML
    private VBox favMainVBox;

    @FXML
    private Button btnBackToRoutes;

    @FXML
    private Label lblStopsTitle;

    @FXML
    private Label lblStopsSubtitle;

    @FXML
    private ScrollPane BusStopsScrollPane;

    @FXML
    private VBox favListContainer;

    private Runnable onBackCallback;
    private final Map<String, List<String>> routeStopsMap = new HashMap<>();

    @FXML
    public void initialize() {
        routeStopsMap.put("YBS 88", Arrays.asList("Yangon International Airport", "8 Mile", "Hledan", "Sule / City Center"));
        routeStopsMap.put("YBS 11", Arrays.asList("South Dagon", "Thaketa", "Pazundaung", "Sule"));
        routeStopsMap.put("YBS 20", Arrays.asList("North Dagon", "Kaba Aye", "Yankin", "Kyauktada"));
        routeStopsMap.put("YBS 37", Arrays.asList("Hlaing Tharyar", "Insein", "Hledan", "Sule"));
        routeStopsMap.put("YBS 58", Arrays.asList("Shwe Pyi Thar", "8 Mile", "Mayangone", "Sule"));
        routeStopsMap.put("YBS 72", Arrays.asList("Thaketa", "Dawbon", "Pazundaung", "Bogyoke Market"));
        routeStopsMap.put("YBS 96", Arrays.asList("Mingalardon", "Shwe Pyi Thar", "Hlaing", "Insein"));
        routeStopsMap.put("YBS 112", Arrays.asList("Dagon Seikkan", "Thaketa", "Botahtaung", "Sule"));
    }

    public void setRouteData(String routeCode, Runnable onBackCallback) {
        this.onBackCallback = onBackCallback;

        String normalizedCode = normalizeRouteCode(routeCode);
        List<String> stops = loadStopsFromDb(normalizedCode);
        if (stops.isEmpty()) {
            stops = routeStopsMap.getOrDefault(
                    normalizedCode,
                    Collections.singletonList("No bus stops found for " + normalizedCode)
            );
        }

        boolean isEmptyPlaceholder = stops.size() == 1 && stops.get(0).startsWith("No bus stops found");

        if (lblStopsTitle != null) {
            lblStopsTitle.setText(normalizedCode + " — Bus Stops");
        }
        if (lblStopsSubtitle != null) {
            lblStopsSubtitle.setText(isEmptyPlaceholder
                    ? "Route stop data not available yet"
                    : stops.size() + " stops along this route");
        }

        if (favListContainer != null) {
            favListContainer.getChildren().clear();
            for (int i = 0; i < stops.size(); i++) {
                HBox stopCard = new HBox(12.0);
                stopCard.setAlignment(Pos.CENTER_LEFT);
                stopCard.setMaxWidth(Double.MAX_VALUE);
                stopCard.setPadding(new Insets(12.0, 16.0, 12.0, 16.0));
                stopCard.getStyleClass().add("item-card");

                if (!isEmptyPlaceholder) {
                    Label indexBadge = new Label("#" + (i + 1));
                    indexBadge.setMinWidth(38.0);
                    indexBadge.setStyle("-fx-font-weight: bold; -fx-text-fill: #F39838;");
                    stopCard.getChildren().add(indexBadge);
                }

                Label stopLabel = new Label(stops.get(i));
                stopLabel.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(stopLabel, Priority.ALWAYS);
                stopLabel.getStyleClass().add("route-code");

                stopCard.getChildren().add(stopLabel);
                favListContainer.getChildren().add(stopCard);
            }
        }

        if (BusStopsScrollPane != null) {
            BusStopsScrollPane.setVvalue(0.0);
        }

        if (favAnchorPane != null) {
            UserMainController.applyThemeTo(favAnchorPane, getClass());
        }
    }

    private List<String> loadStopsFromDb(String normalizedCode) {
        List<String> dbStops = new ArrayList<>();
        String sql = "SELECT stop_name FROM bus_stops WHERE LOWER(REPLACE(route_no, ' ', '')) = LOWER(REPLACE(?, ' ', '')) ORDER BY stop_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalizedCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString("stop_name");
                    if (name != null && !name.isBlank()) {
                        dbStops.add(name.trim());
                    }
                }
            }
        } catch (SQLException ignored) {
            // Fallback to in-memory map if column/table differs
        }
        return dbStops;
    }

    private String normalizeRouteCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Route";
        }
        String cleaned = raw.trim().replaceAll("\\s+", " ");
        String upper = cleaned.toUpperCase(Locale.ROOT);
        if (upper.startsWith("YBS") && upper.length() > 3 && upper.charAt(3) != ' ') {
            return "YBS " + upper.substring(3).trim();
        }
        return upper;
    }

    @FXML
    private void handleBack() {
        if (onBackCallback != null) {
            onBackCallback.run();
        }
    }
}