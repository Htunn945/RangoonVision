package Controller;

import javafx.animation.FadeTransition;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.util.Duration;

import java.io.IOException;
import java.net.URL;

public class LoginVisualHelper {

    private AnimationTimer animator;

    public void bindCanvasSize(Region root, Canvas canvas) {
        if (root == null || canvas == null) return;
        root.layoutBoundsProperty().addListener((obs, oldBounds, newBounds) -> {
            double w = newBounds.getWidth();
            double h = newBounds.getHeight();
            if (w > 0 && h > 0) {
                canvas.setWidth(w);
                canvas.setHeight(h);
            }
        });
    }

    public void startCanvasAnimation(Canvas canvas) {
        if (canvas == null) return;
        stopCanvasAnimation();

        animator = new AnimationTimer() {
            private long startNano = -1;

            @Override
            public void handle(long now) {
                if (startNano < 0) startNano = now;
                double t = (now - startNano) / 1_000_000_000.0;
                drawScene(canvas, t);
            }
        };
        animator.start();
    }

    public void stopCanvasAnimation() {
        if (animator != null) {
            animator.stop();
            animator = null;
        }
    }

    public void playCardEntrance(Node card) {
        if (card == null) return;
        card.setOpacity(0.0);
        card.setTranslateY(14.0);

        Platform.runLater(() -> {
            FadeTransition fade = new FadeTransition(Duration.millis(580), card);
            fade.setFromValue(0.0);
            fade.setToValue(1.0);
            fade.setInterpolator(Interpolator.EASE_BOTH);

            TranslateTransition slideUp = new TranslateTransition(Duration.millis(580), card);
            slideUp.setFromY(14.0);
            slideUp.setToY(0.0);
            slideUp.setInterpolator(Interpolator.EASE_OUT);

            new ParallelTransition(fade, slideUp).play();
        });
    }

    public void animateStepTransition(Node targetNode) {
        if (targetNode == null) return;
        targetNode.setOpacity(0.0);
        targetNode.setTranslateX(24.0);

        Platform.runLater(() -> {
            FadeTransition fade = new FadeTransition(Duration.millis(360), targetNode);
            fade.setFromValue(0.0);
            fade.setToValue(1.0);
            fade.setInterpolator(Interpolator.EASE_BOTH);

            TranslateTransition slide = new TranslateTransition(Duration.millis(360), targetNode);
            slide.setFromX(24.0);
            slide.setToX(0.0);
            slide.setInterpolator(Interpolator.EASE_OUT);

            new ParallelTransition(fade, slide).play();
        });
    }

    public void setupButtonHover(Button btn) {
        if (btn == null) return;
        btn.setOnMouseEntered(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(140), btn);
            st.setToX(1.02);
            st.setToY(1.02);
            st.setInterpolator(Interpolator.EASE_OUT);
            st.play();
        });
        btn.setOnMouseExited(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(140), btn);
            st.setToX(1.0);
            st.setToY(1.0);
            st.setInterpolator(Interpolator.EASE_OUT);
            st.play();
        });
    }

    private void drawScene(Canvas canvas, double t) {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 0 || h <= 0) return;

        GraphicsContext gc = canvas.getGraphicsContext2D();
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

        // 4. Shwedagon Pagoda Silhouette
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

    public void smoothSwitchRoot(Node sourceNode, String fxmlPath, Runnable onMissingResource, Runnable onFailure) {
        URL resource = getClass().getResource(fxmlPath);
        if (resource == null) {
            if (onMissingResource != null) onMissingResource.run();
            return;
        }
        if (sourceNode == null || sourceNode.getScene() == null) return;

        stopCanvasAnimation();
        Scene scene = sourceNode.getScene();
        Parent currentRoot = scene.getRoot();

        scene.setFill(Color.web("#040B16"));
        if (currentRoot instanceof Region region) {
            String base = region.getStyle() == null ? "" : region.getStyle();
            if (!base.contains("-fx-background-color")) {
                region.setStyle(base + "; -fx-background-color: #040B16;");
            }
        }

        FadeTransition fadeOut = new FadeTransition(Duration.millis(260), currentRoot);
        fadeOut.setFromValue(1.0);
        fadeOut.setToValue(0.08);
        fadeOut.setInterpolator(Interpolator.EASE_BOTH);

        fadeOut.setOnFinished(e -> {
            try {
                Parent nextRoot = FXMLLoader.load(resource);
                nextRoot.setOpacity(0.12);
                scene.setRoot(nextRoot);

                FadeTransition fadeIn = new FadeTransition(Duration.millis(320), nextRoot);
                fadeIn.setFromValue(0.12);
                fadeIn.setToValue(1.0);
                fadeIn.setInterpolator(Interpolator.EASE_OUT);
                fadeIn.play();
            } catch (IOException ex) {
                currentRoot.setOpacity(1.0);
                ex.printStackTrace();
                if (onFailure != null) onFailure.run();
            }
        });

        fadeOut.play();
    }
}