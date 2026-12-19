package Controller;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

public class DualWindowDemo extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        Rectangle2D screenBounds = Screen.getPrimary().getVisualBounds();
        double halfWidth = screenBounds.getWidth() / 2.0;
        double fullHeight = screenBounds.getHeight();

        // 1) Left Window: Driver Dashboard
        Parent driverRoot = FXMLLoader.load(getClass().getResource("/GUI/RVDriverDashboard.fxml"));
        primaryStage.setTitle("Rangoon Vision • DRIVER CONSOLE (Live Control)");
        primaryStage.setScene(new Scene(driverRoot));
        primaryStage.setX(screenBounds.getMinX());
        primaryStage.setY(screenBounds.getMinY());
        primaryStage.setWidth(halfWidth);
        primaryStage.setHeight(fullHeight);
        primaryStage.show();

        // 2) Right Window: User Dashboard (Live Map)
        Parent userRoot = FXMLLoader.load(getClass().getResource("/GUI/RVUserDashboard.fxml"));
        Stage userStage = new Stage();
        userStage.setTitle("Rangoon Vision • PASSENGER LIVE MAP");
        userStage.setScene(new Scene(userRoot));
        userStage.setX(screenBounds.getMinX() + halfWidth);
        userStage.setY(screenBounds.getMinY());
        userStage.setWidth(halfWidth);
        userStage.setHeight(fullHeight);
        userStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}