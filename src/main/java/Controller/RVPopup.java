package Controller;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

public final class RVPopup {

    private RVPopup() {
    }

    public static void showOverlay(StackPane hostRoot, String title, String message, boolean isError, Runnable onClosed) {
        if (hostRoot == null) return;

        hostRoot.getChildren().removeIf(n -> "rvPopupOverlay".equals(n.getId()));

        StackPane overlay = new StackPane();
        overlay.setId("rvPopupOverlay");
        overlay.setPickOnBounds(true);

        Region backdrop = new Region();
        backdrop.setStyle("-fx-background-color: rgba(2, 6, 15, 0.72);");

        String accentHex = isError ? "#F87171" : "#60A5FA";
        String borderHex = isError ? "rgba(248, 113, 113, 0.55)" : "rgba(96, 165, 250, 0.55)";
        String badgeText = isError ? "NOTICE • VALIDATION ALERT" : "RANGOON VISION • STATUS";

        VBox card = new VBox(8);
        card.setPrefWidth(350);
        card.setMaxWidth(360);
        card.setMinHeight(Region.USE_PREF_SIZE);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        card.setAlignment(Pos.CENTER_LEFT);
        StackPane.setAlignment(card, Pos.CENTER);

        card.setStyle(
                "-fx-background-color: linear-gradient(to bottom right, #08142C, #050E1F);" +
                        "-fx-background-radius: 14;" +
                        "-fx-border-color: " + borderHex + ";" +
                        "-fx-border-width: 1.4;" +
                        "-fx-border-radius: 14;" +
                        "-fx-padding: 16 18 14 18;"
        );
        card.setEffect(new DropShadow(24, Color.rgb(0, 0, 0, 0.78)));

        Label lblBadge = new Label(badgeText);
        lblBadge.setStyle(
                "-fx-text-fill: #93C5FD;" +
                        "-fx-font-size: 9.5px;" +
                        "-fx-font-weight: bold;"
        );

        Label lblTitle = new Label(title);
        lblTitle.setWrapText(true);
        lblTitle.setStyle(
                "-fx-text-fill: " + accentHex + ";" +
                        "-fx-font-size: 15px;" +
                        "-fx-font-weight: bold;"
        );

        Label lblMsg = new Label(message);
        lblMsg.setWrapText(true);
        lblMsg.setStyle(
                "-fx-text-fill: #E2E8F0;" +
                        "-fx-font-size: 12.5px;" +
                        "-fx-line-spacing: 2px;"
        );

        String defaultOkStyle =
                "-fx-background-color: linear-gradient(to right, #1D4ED8, #2563EB);" +
                        "-fx-text-fill: #FFFFFF;" +
                        "-fx-font-size: 12px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 6 18 6 18;" +
                        "-fx-background-radius: 8;" +
                        "-fx-border-color: #60A5FA;" +
                        "-fx-border-radius: 8;" +
                        "-fx-cursor: hand;";

        String hoverOkStyle =
                "-fx-background-color: linear-gradient(to right, #2563EB, #3B82F6);" +
                        "-fx-text-fill: #FFFFFF;" +
                        "-fx-font-size: 12px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 6 18 6 18;" +
                        "-fx-background-radius: 8;" +
                        "-fx-border-color: #FFFFFF;" +
                        "-fx-border-radius: 8;" +
                        "-fx-cursor: hand;";

        Button btnOk = new Button("OK");
        btnOk.setDefaultButton(true);
        btnOk.setStyle(defaultOkStyle);
        btnOk.setOnMouseEntered(e -> btnOk.setStyle(hoverOkStyle));
        btnOk.setOnMouseExited(e -> btnOk.setStyle(defaultOkStyle));

        HBox actionRow = new HBox(btnOk);
        actionRow.setAlignment(Pos.CENTER_RIGHT);
        actionRow.setStyle("-fx-padding: 4 0 0 0;");

        card.getChildren().addAll(lblBadge, lblTitle, lblMsg, actionRow);
        overlay.getChildren().addAll(backdrop, card);
        hostRoot.getChildren().add(overlay);

        btnOk.setOnAction(e -> closeOverlay(hostRoot, overlay, card, onClosed));
        backdrop.setOnMouseClicked(e -> closeOverlay(hostRoot, overlay, card, onClosed));
        card.setOnMouseClicked(javafx.event.Event::consume);

        overlay.setOpacity(0.0);
        card.setScaleX(0.93);
        card.setScaleY(0.93);

        FadeTransition fadeIn = new FadeTransition(Duration.millis(180), overlay);
        fadeIn.setFromValue(0.0);
        fadeIn.setToValue(1.0);
        fadeIn.setInterpolator(Interpolator.EASE_OUT);

        ScaleTransition scaleIn = new ScaleTransition(Duration.millis(180), card);
        scaleIn.setFromX(0.93);
        scaleIn.setFromY(0.93);
        scaleIn.setToX(1.0);
        scaleIn.setToY(1.0);
        scaleIn.setInterpolator(Interpolator.EASE_OUT);

        new ParallelTransition(fadeIn, scaleIn).play();
        btnOk.requestFocus();
    }

    private static void closeOverlay(StackPane hostRoot, StackPane overlay, VBox card, Runnable onClosed) {
        overlay.setDisable(true);

        FadeTransition fadeOut = new FadeTransition(Duration.millis(150), overlay);
        fadeOut.setFromValue(1.0);
        fadeOut.setToValue(0.0);

        ScaleTransition scaleOut = new ScaleTransition(Duration.millis(150), card);
        scaleOut.setToX(0.95);
        scaleOut.setToY(0.95);

        ParallelTransition out = new ParallelTransition(fadeOut, scaleOut);
        out.setOnFinished(ev -> {
            hostRoot.getChildren().remove(overlay);
            if (onClosed != null) {
                onClosed.run();
            }
        });
        out.play();
    }
}