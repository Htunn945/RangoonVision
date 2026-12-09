package Controller;

import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.io.IOException;
import java.net.URL;

public class RVEnterController {

    @FXML
    private StackPane rootPane;

    @FXML
    private Canvas bgCanvas;

    @FXML
    private ImageView imgLogo;

    @FXML
    private VBox heroBox;

    @FXML
    private Circle liveDot;

    @FXML
    private Button btnEnterSystem;

    private AnimationTimer sceneAnimator;

    @FXML
    public void initialize() {
        loadLogoFallbackIfNeeded();

        rootPane.layoutBoundsProperty().addListener((obs, oldBounds, newBounds) -> {
            double w = newBounds.getWidth();
            double h = newBounds.getHeight();
            if (w > 0 && h > 0) {
                bgCanvas.setWidth(w);
                bgCanvas.setHeight(h);
            }
        });

        startPortalCanvasAnimation();
        playHeroEntrance();
        setupButtonHover();
    }

    private void loadLogoFallbackIfNeeded() {
        if (imgLogo == null) return;
        if (imgLogo.getImage() == null || imgLogo.getImage().isError()) {
            String[] candidatePaths = {
                    "/Images/logo1.jpg",
                    "/images/logo1.jpg",
                    "/GUI/logo1.jpg",
                    "/logo1.jpg"
            };
            for (String path : candidatePaths) {
                URL url = getClass().getResource(path);
                if (url != null) {
                    imgLogo.setImage(new Image(url.toExternalForm()));
                    break;
                }
            }
        }
    }

    private void startPortalCanvasAnimation() {
        if (liveDot != null) {
            FadeTransition blink = new FadeTransition(Duration.millis(950), liveDot);
            blink.setFromValue(0.35);
            blink.setToValue(1.0);
            blink.setInterpolator(Interpolator.EASE_BOTH);
            blink.setAutoReverse(true);
            blink.setCycleCount(Animation.INDEFINITE);
            blink.play();
        }

        sceneAnimator = new AnimationTimer() {
            private long startNano = -1;

            @Override
            public void handle(long now) {
                if (startNano < 0) startNano = now;
                double t = (now - startNano) / 1_000_000_000.0;
                drawYangonScene(t);
            }
        };
        sceneAnimator.start();
    }

    private void stopPortalCanvasAnimation() {
        if (sceneAnimator != null) {
            sceneAnimator.stop();
        }
    }

    private void drawYangonScene(double t) {
        double w = bgCanvas.getWidth();
        double h = bgCanvas.getHeight();
        if (w <= 0 || h <= 0) return;

        GraphicsContext gc = bgCanvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        // 1. Deep Dark Navy Sky
        LinearGradient sky = new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.web("#030812")),
                new Stop(0.55, Color.web("#081730")),
                new Stop(1.0, Color.web("#040B16")));
        gc.setFill(sky);
        gc.fillRect(0, 0, w, h);

        // 2. Subtle Telemetry Grid
        gc.setStroke(Color.rgb(59, 130, 246, 0.06));
        gc.setLineWidth(1.0);
        for (double gx = 0; gx < w; gx += 60) {
            gc.strokeLine(gx, 0, gx, h);
        }
        for (double gy = 0; gy < h; gy += 60) {
            gc.strokeLine(0, gy, w, gy);
        }

        double horizonY = h * 0.74;

        // 3. Horizon Blue Glow
        RadialGradient horizonGlow = new RadialGradient(0, 0, 0.5, 0.72, 0.55, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.rgb(37, 99, 235, 0.32)),
                new Stop(1.0, Color.TRANSPARENT));
        gc.setFill(horizonGlow);
        gc.fillRect(0, 0, w, h);

        // 4. Shwedagon Pagoda Silhouette (Navy & Royal Blue Tone)
        double px = w * 0.22;
        gc.setFill(Color.web("#0A1933"));
        gc.fillPolygon(
                new double[]{px - 75, px - 55, px - 38, px - 14, px - 3, px, px + 3, px + 14, px + 38, px + 55, px + 75},
                new double[]{horizonY, horizonY - 22, horizonY - 50, horizonY - 115, horizonY - 155, horizonY - 175, horizonY - 155, horizonY - 115, horizonY - 50, horizonY - 22, horizonY},
                11
        );
        gc.setStroke(Color.rgb(96, 165, 250, 0.25));
        gc.setLineWidth(1.2);
        gc.strokePolyline(
                new double[]{px - 38, px - 14, px, px + 14, px + 38},
                new double[]{horizonY - 50, horizonY - 115, horizonY - 175, horizonY - 115, horizonY - 50},
                5
        );

        // 5. Yangon Skyline Buildings
        gc.setFill(Color.web("#071326"));
        double[][] buildings = {
                {0.02, 0.14, 0.06}, {0.09, 0.20, 0.05}, {0.32, 0.17, 0.07},
                {0.41, 0.24, 0.06}, {0.49, 0.15, 0.08}, {0.59, 0.22, 0.06},
                {0.67, 0.18, 0.07}, {0.84, 0.25, 0.07}, {0.92, 0.16, 0.07}
        };
        for (double[] b : buildings) {
            double bx = w * b[0];
            double bh = h * b[1];
            double bw = w * b[2];
            gc.fillRect(bx, horizonY - bh, bw, bh);
            gc.setStroke(Color.rgb(59, 130, 246, 0.16));
            gc.strokeRect(bx, horizonY - bh, bw, bh);

            gc.setFill(Color.rgb(96, 165, 250, 0.22));
            for (double wy = horizonY - bh + 12; wy < horizonY - 14; wy += 16) {
                for (double wx = bx + 8; wx < bx + bw - 10; wx += 14) {
                    gc.fillRect(wx, wy, 5, 7);
                }
            }
            gc.setFill(Color.web("#071326"));
        }

        // 6. Road Surface & Moving Lane Markings
        LinearGradient road = new LinearGradient(0, horizonY, 0, h, false, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.web("#061021")),
                new Stop(1.0, Color.web("#02060D")));
        gc.setFill(road);
        gc.fillRect(0, horizonY, w, h - horizonY);

        gc.setStroke(Color.web("#3B82F6"));
        gc.setLineWidth(2.0);
        gc.strokeLine(0, horizonY, w, horizonY);

        gc.setStroke(Color.rgb(147, 197, 253, 0.35));
        gc.setLineWidth(2.5);
        double laneY = horizonY + (h - horizonY) * 0.52;
        double dashOffset = (t * 140) % 90;
        for (double lx = -dashOffset; lx < w; lx += 90) {
            gc.strokeLine(lx, laneY, lx + 45, laneY);
        }

        // 7. Animated Blue GPS Light Trails
        drawLightTrail(gc, w, horizonY + 26, t, 340, 220, Color.web("#60A5FA"), 2.5);
        drawLightTrail(gc, w, horizonY + 46, t + 1.4, 460, 280, Color.web("#3B82F6"), 3.0);
        drawLightTrail(gc, w, laneY + 28, t + 0.7, 290, 180, Color.web("#93C5FD"), 2.0);

        // 8. Animated YBS Bus with GPS Radar Pulse
        double busCycle = w + 420;
        double busX = ((t * 75) % busCycle) - 260;
        double busY = horizonY - 46;
        drawYBSBus(gc, busX, busY, t);
    }

    private void drawLightTrail(GraphicsContext gc, double screenW, double y, double t, double speed, double length, Color color, double width) {
        double x = ((t * speed) % (screenW + length)) - length;
        LinearGradient trailGrad = new LinearGradient(x, y, x + length, y, false, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.TRANSPARENT),
                new Stop(0.75, color),
                new Stop(1.0, Color.WHITE));
        gc.setStroke(trailGrad);
        gc.setLineWidth(width);
        gc.strokeLine(x, y, x + length, y);
    }

    private void drawYBSBus(GraphicsContext gc, double x, double y, double t) {
        double bw = 220;
        double bh = 62;

        LinearGradient beam = new LinearGradient(x + bw, y + bh - 14, x + bw + 150, y + bh - 10, false, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.rgb(147, 197, 253, 0.55)),
                new Stop(1.0, Color.TRANSPARENT));
        gc.setFill(beam);
        gc.fillPolygon(
                new double[]{x + bw, x + bw + 150, x + bw + 150, x + bw},
                new double[]{y + bh - 20, y + bh - 34, y + bh + 6, y + bh - 10},
                4
        );

        LinearGradient bodyGrad = new LinearGradient(x, y, x, y + bh, false, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.web("#1E3A8A")),
                new Stop(0.6, Color.web("#0F2347")),
                new Stop(1.0, Color.web("#09152B")));
        gc.setFill(bodyGrad);
        gc.fillRoundRect(x, y, bw, bh, 14, 14);

        gc.setFill(Color.web("#3B82F6"));
        gc.fillRect(x + 4, y + 34, bw - 8, 5);
        gc.setFill(Color.WHITE);
        gc.fillRect(x + 4, y + 39, bw - 8, 2);

        gc.setStroke(Color.web("#60A5FA"));
        gc.setLineWidth(1.4);
        gc.strokeRoundRect(x, y, bw, bh, 14, 14);

        gc.setFill(Color.rgb(147, 197, 253, 0.80));
        for (int i = 0; i < 5; i++) {
            gc.fillRoundRect(x + 14 + (i * 34), y + 9, 27, 19, 4, 4);
        }
        gc.fillRoundRect(x + 186, y + 9, 24, 24, 5, 5);

        drawWheel(gc, x + 44, y + bh);
        drawWheel(gc, x + 174, y + bh);

        double pulse = (t * 1.4) % 1.0;
        double radarRadius = 8 + pulse * 36;
        gc.setStroke(Color.rgb(96, 165, 250, 1.0 - pulse));
        gc.setLineWidth(1.5);
        gc.strokeOval(x + bw / 2 - radarRadius, y - 8 - radarRadius, radarRadius * 2, radarRadius * 2);

        gc.setFill(Color.WHITE);
        gc.fillOval(x + bw / 2 - 3, y - 11, 6, 6);
    }

    private void drawWheel(GraphicsContext gc, double cx, double cy) {
        gc.setFill(Color.web("#030812"));
        gc.fillOval(cx - 13, cy - 13, 26, 26);
        gc.setStroke(Color.web("#60A5FA"));
        gc.setLineWidth(2.0);
        gc.strokeOval(cx - 13, cy - 13, 26, 26);
        gc.setFill(Color.web("#93C5FD"));
        gc.fillOval(cx - 5, cy - 5, 10, 10);
    }

    private void playHeroEntrance() {
        if (heroBox != null) {
            heroBox.setOpacity(0.0);
            heroBox.setTranslateY(16.0);

            Platform.runLater(() -> {
                FadeTransition fade = new FadeTransition(Duration.millis(750), heroBox);
                fade.setFromValue(0.0);
                fade.setToValue(1.0);
                fade.setInterpolator(Interpolator.EASE_BOTH);

                TranslateTransition slideUp = new TranslateTransition(Duration.millis(750), heroBox);
                slideUp.setFromY(16.0);
                slideUp.setToY(0.0);
                slideUp.setInterpolator(Interpolator.EASE_OUT);

                new ParallelTransition(fade, slideUp).play();
            });
        }
    }

    private void setupButtonHover() {
        String defaultStyle = "-fx-background-color: linear-gradient(to right, #1D4ED8, #2563EB); -fx-text-fill: #FFFFFF; -fx-font-size: 16px; -fx-font-weight: bold; -fx-padding: 15 40 15 40; -fx-background-radius: 30; -fx-border-color: #60A5FA; -fx-border-radius: 30; -fx-border-width: 1.3; -fx-cursor: hand;";
        String hoverStyle   = "-fx-background-color: linear-gradient(to right, #2563EB, #3B82F6); -fx-text-fill: #FFFFFF; -fx-font-size: 16px; -fx-font-weight: bold; -fx-padding: 15 40 15 40; -fx-background-radius: 30; -fx-border-color: #FFFFFF; -fx-border-radius: 30; -fx-border-width: 1.6; -fx-cursor: hand;";

        btnEnterSystem.setOnMouseEntered(e -> {
            btnEnterSystem.setStyle(hoverStyle);
            ScaleTransition st = new ScaleTransition(Duration.millis(160), btnEnterSystem);
            st.setToX(1.04);
            st.setToY(1.04);
            st.setInterpolator(Interpolator.EASE_OUT);
            st.play();
        });

        btnEnterSystem.setOnMouseExited(e -> {
            btnEnterSystem.setStyle(defaultStyle);
            ScaleTransition st = new ScaleTransition(Duration.millis(160), btnEnterSystem);
            st.setToX(1.0);
            st.setToY(1.0);
            st.setInterpolator(Interpolator.EASE_OUT);
            st.play();
        });
    }

    @FXML
    private void handleEnterSystem(ActionEvent event) {
        stopPortalCanvasAnimation();
        if (btnEnterSystem != null) {
            btnEnterSystem.setDisable(true);
        }
        Node src = (event != null && event.getSource() instanceof Node n) ? n : rootPane;
        smoothDarkSwitchRoot(src, "/GUI/RVLogin.fxml");
    }

    private void smoothDarkSwitchRoot(Node sourceNode, String fxmlPath) {
        if (sourceNode == null || sourceNode.getScene() == null) return;
        Scene currentScene = sourceNode.getScene();
        Parent currentRoot = currentScene.getRoot();
        if (currentRoot == null) return;

        currentScene.setFill(Color.web("#030812"));
        if (currentRoot instanceof Region region) {
            String existingStyle = region.getStyle() == null ? "" : region.getStyle();
            if (!existingStyle.contains("-fx-background-color")) {
                region.setStyle(existingStyle + "; -fx-background-color: #030812;");
            }
        }

        FadeTransition fadeOut = new FadeTransition(Duration.millis(420), currentRoot);
        fadeOut.setFromValue(1.0);
        fadeOut.setToValue(0.08);
        fadeOut.setInterpolator(Interpolator.EASE_BOTH);

        fadeOut.setOnFinished(e -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
                Parent nextPage = loader.load();

                currentScene.setFill(Color.web("#030812"));
                if (nextPage instanceof Region nextRegion) {
                    String nextStyle = nextRegion.getStyle() == null ? "" : nextRegion.getStyle();
                    if (!nextStyle.contains("-fx-background-color")) {
                        nextRegion.setStyle(nextStyle + "; -fx-background-color: #030812;");
                    }
                }

                nextPage.setOpacity(0.12);
                currentScene.setRoot(nextPage);

                FadeTransition fadeIn = new FadeTransition(Duration.millis(480), nextPage);
                fadeIn.setFromValue(0.12);
                fadeIn.setToValue(1.0);
                fadeIn.setInterpolator(Interpolator.EASE_OUT);
                fadeIn.play();

            } catch (IOException ex) {
                currentRoot.setOpacity(1.0);
                if (btnEnterSystem != null) {
                    btnEnterSystem.setDisable(false);
                }
                ex.printStackTrace();
                if (currentRoot instanceof StackPane host) {
                    RVPopup.showOverlay(host, "Navigation Error",
                            "Could not load view (" + fxmlPath + "):\n" + ex.getMessage(), true, null);
                }
            }
        });

        fadeOut.play();
    }
}