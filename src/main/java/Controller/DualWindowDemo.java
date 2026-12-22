package Controller;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class DualWindowDemo extends Application {

    private Stage userStage;

    @Override
    public void start(Stage primaryStage) throws Exception {
        // Optional test session so DriverProfile & sidebar account card populate during dual-window testing
        if (!SessionManager.isLoggedIn()) {
            SessionManager.setSession(1, "U Ba Tun", "batun.driver@gmail.com", "DRIVER");
        }

        Rectangle2D screenBounds = Screen.getPrimary().getVisualBounds();
        double halfWidth = screenBounds.getWidth() / 2.0;
        double fullHeight = screenBounds.getHeight();

        // 1) Left Window: Driver Dashboard
        Parent driverRoot = loadFxmlWithFallback(
                "/GUI/DriverDashboard.fxml",
                "/view/DriverDashboard.fxml"
        );
        UserMainController.applyThemeTo(driverRoot, getClass());

        primaryStage.setTitle("Rangoon Vision • DRIVER CONSOLE (Live Control)");
        primaryStage.setScene(new Scene(driverRoot));
        primaryStage.setX(screenBounds.getMinX());
        primaryStage.setY(screenBounds.getMinY());
        primaryStage.setWidth(halfWidth);
        primaryStage.setHeight(fullHeight);
        primaryStage.setOnCloseRequest(e -> {
            if (userStage != null) {
                userStage.close();
            }
            Platform.exit();
        });
        primaryStage.show();

        // 2) Right Window: User Dashboard (Live Map)
        Parent userRoot = loadFxmlWithFallback(
                "/GUI/UserDashboard.fxml",
                "/GUI/UserMain.fxml"
        );
        UserMainController.applyThemeTo(userRoot, getClass());

        userStage = new Stage();
        userStage.setTitle("Rangoon Vision • PASSENGER LIVE MAP");
        userStage.setScene(new Scene(userRoot));
        userStage.setX(screenBounds.getMinX() + halfWidth);
        userStage.setY(screenBounds.getMinY());
        userStage.setWidth(halfWidth);
        userStage.setHeight(fullHeight);
        userStage.setOnCloseRequest(e -> primaryStage.close());
        userStage.show();
    }

    private Parent loadFxmlWithFallback(String primaryPath, String fallbackPath) throws IOException {
        URL url = getClass().getResource(primaryPath);
        if (url == null && fallbackPath != null) {
            url = getClass().getResource(fallbackPath);
        }
        if (url == null) {
            throw new IOException("FXML not found. Tried: " + primaryPath + " and " + fallbackPath);
        }
        return FXMLLoader.load(url);
    }

    public static void main(String[] args) {
        launch(args);
    }
}