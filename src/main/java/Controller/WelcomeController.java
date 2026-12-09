package Controller;

import java.io.IOException;
import java.net.URL;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class WelcomeController {

    @FXML
    private StackPane welcomeRoot;

    @FXML
    private Button btnSettings;

    @FXML
    public void initialize() {
        if (btnSettings != null) {
            btnSettings.toFront();
        }
        ThemeManager.applyTheme(welcomeRoot);
        updateSettingsIconStyle();
    }

    @FXML
    private void handleToggleTheme(ActionEvent event) {
        ThemeManager.toggleTheme();
        ThemeManager.applyTheme(welcomeRoot);
        updateSettingsIconStyle();
    }

    private void updateSettingsIconStyle() {
        if (btnSettings == null) return;

        if (ThemeManager.isAlternateTheme()) {
            btnSettings.setStyle(
                    "-fx-background-color: #2563EB;" +
                            "-fx-text-fill: #FFFFFF;" +
                            "-fx-font-size: 15px;" +
                            "-fx-font-weight: bold;" +
                            "-fx-min-width: 38; -fx-min-height: 38;" +
                            "-fx-max-width: 38; -fx-max-height: 38;" +
                            "-fx-background-radius: 19;" +
                            "-fx-border-color: #BFDBFE;" +
                            "-fx-border-width: 1.5;" +
                            "-fx-border-radius: 19;" +
                            "-fx-cursor: hand;"
            );
        } else {
            btnSettings.setStyle(
                    "-fx-background-color: #1E293B;" +
                            "-fx-text-fill: #FFFFFF;" +
                            "-fx-font-size: 15px;" +
                            "-fx-font-weight: bold;" +
                            "-fx-min-width: 38; -fx-min-height: 38;" +
                            "-fx-max-width: 38; -fx-max-height: 38;" +
                            "-fx-background-radius: 19;" +
                            "-fx-border-color: #60A5FA;" +
                            "-fx-border-width: 1.5;" +
                            "-fx-border-radius: 19;" +
                            "-fx-cursor: hand;"
            );
        }
    }

    @FXML
    private void enterSystem(ActionEvent event) {
        try {
            URL fxmlUrl = getClass().getResource("/GUI/Login.fxml");
            if (fxmlUrl == null) {
                throw new IOException("FXML resource not found: /GUI/Login.fxml");
            }

            Parent root = FXMLLoader.load(fxmlUrl);
            ThemeManager.applyTheme(root);

            Stage stage = (Stage) ((Node) event.getSource())
                    .getScene().getWindow();

            Scene scene = stage.getScene();
            if (scene == null) {
                stage.setScene(new Scene(root));
            } else {
                scene.setRoot(root);
            }
            stage.show();

        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}