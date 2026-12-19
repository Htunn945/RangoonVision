package Controller;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class UserDashboardRouteController implements Initializable {

    @FXML
    private StackPane routeViewContainer;

    @FXML
    private VBox mainContentVBox;

    @FXML
    private TextField searchField;

    @FXML
    private ScrollPane routeScrollPane;

    @FXML
    private VBox routeListContainer;

    private final List<VBox> allRouteCards = new ArrayList<>();
    private Label emptyStateLabel;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        if (routeListContainer != null) {
            for (Node child : routeListContainer.getChildren()) {
                if (child instanceof VBox card && card.getStyleClass().contains("item-card")) {
                    allRouteCards.add(card);
                }
            }
        }

        emptyStateLabel = new Label("No matching bus routes found.");
        emptyStateLabel.getStyleClass().add("subtitle");
        emptyStateLabel.setPadding(new Insets(16.0, 8.0, 16.0, 8.0));

        if (searchField != null) {
            searchField.textProperty().addListener((obs, oldVal, newVal) -> filterRouteCards(newVal));
        }
    }

    private void filterRouteCards(String query) {
        if (routeListContainer == null) {
            return;
        }

        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Node> filtered = new ArrayList<>();

        for (VBox card : allRouteCards) {
            if (normalized.isEmpty() || matchesCard(card, normalized)) {
                filtered.add(card);
            }
        }

        if (filtered.isEmpty()) {
            emptyStateLabel.setText("No bus routes found for \"" + query.trim() + "\".");
            filtered.add(emptyStateLabel);
        }

        routeListContainer.getChildren().setAll(filtered);
    }

    private boolean matchesCard(VBox card, String query) {
        String code = extractRouteCode(card).toLowerCase(Locale.ROOT);
        String name = extractRouteName(card).toLowerCase(Locale.ROOT);
        String compactQuery = query.replaceAll("\\s+", "");
        String compactCode = code.replaceAll("\\s+", "");

        return code.contains(query)
                || name.contains(query)
                || compactCode.contains(compactQuery);
    }

    @FXML
    void closeStopsPane(ActionEvent event) {
        showRoutesList();
    }

    @FXML
    void clickRouteCard(MouseEvent event) {
        VBox clickedCard = findParentCard(event.getSource());
        if (clickedCard == null) {
            return;
        }

        String routeCode = extractRouteCode(clickedCard);

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/GUI/UserDashboard_Route_BusStop.fxml"));
            Parent busStopsPane = loader.load();

            UserMainController.applyThemeTo(busStopsPane, getClass());

            UserDashboardRouteBusStopController stopsController = loader.getController();
            stopsController.setRouteData(routeCode, this::showRoutesList);

            routeViewContainer.getChildren().setAll(busStopsPane);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void showRoutesList() {
        UserMainController.applyThemeTo(mainContentVBox, getClass());
        routeViewContainer.getChildren().setAll(mainContentVBox);
        filterRouteCards(searchField != null ? searchField.getText() : "");
    }

    private VBox findParentCard(Object source) {
        if (!(source instanceof Node)) {
            return null;
        }
        Node current = (Node) source;
        while (current != null) {
            if (current instanceof VBox card && card.getStyleClass().contains("item-card")) {
                return card;
            }
            current = current.getParent();
        }
        return null;
    }

    private String extractRouteCode(VBox card) {
        for (Node child : card.getChildren()) {
            if (child instanceof Label label && label.getStyleClass().contains("route-code")) {
                return label.getText().trim();
            }
        }
        return "Route";
    }

    private String extractRouteName(VBox card) {
        for (Node child : card.getChildren()) {
            if (child instanceof Label label && label.getStyleClass().contains("route-name")) {
                return label.getText().trim();
            }
        }
        return "";
    }
}