package App;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/GUI/RVDriverDashBoard.fxml"));
        Parent root = loader.load();

        // Window ကို Maximize / Resize လုပ်ရင် Background ပုံပါ လိုက်ကျယ်စေရန်
        if (root instanceof StackPane stackPane && !stackPane.getChildren().isEmpty()) {
            if (stackPane.getChildren().get(0) instanceof ImageView bgImage) {
                bgImage.fitWidthProperty().bind(stackPane.widthProperty());
                bgImage.fitHeightProperty().bind(stackPane.heightProperty());
            }
        }

        Scene scene = new Scene(root, 1280, 720);
        primaryStage.setTitle("Rangoon Vision - Smart YBS Transportation System");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}