package Service;

import Database.DatabaseConnection;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class LiveBusTrackerService {

    public record BusLivePoint(
            int tripId,
            String busNumber,
            String plateNumber,
            String routeNumber,
            String routeName,
            double latitude,
            double longitude,
            double speed,
            Timestamp recordedAt
    ) {}

    private Timeline poller;
    private volatile boolean fetching = false;

    public void start(int intervalSeconds, Consumer<List<BusLivePoint>> onUpdate, Consumer<String> onError) {
        stop();

        // Run once immediately on start
        fetchAsync(onUpdate, onError);

        poller = new Timeline(new KeyFrame(Duration.seconds(Math.max(1, intervalSeconds)), event ->
                fetchAsync(onUpdate, onError)
        ));
        poller.setCycleCount(Timeline.INDEFINITE);
        poller.play();
    }

    public void stop() {
        if (poller != null) {
            poller.stop();
            poller = null;
        }
    }

    private void fetchAsync(Consumer<List<BusLivePoint>> onUpdate, Consumer<String> onError) {
        if (fetching) return;
        fetching = true;

        Thread worker = new Thread(() -> {
            String sql = """
                    SELECT
                        t.trip_id,
                        b.bus_number,
                        b.plate_number,
                        r.route_number,
                        r.route_name,
                        bl.latitude,
                        bl.longitude,
                        bl.speed,
                        bl.recorded_at
                    FROM trips t
                    JOIN buses b ON t.bus_id = b.bus_id
                    JOIN routes r ON t.route_id = r.route_id
                    JOIN bus_locations bl ON bl.trip_id = t.trip_id
                    INNER JOIN (
                        SELECT trip_id, MAX(recorded_at) AS latest_time
                        FROM bus_locations
                        GROUP BY trip_id
                    ) latest ON bl.trip_id = latest.trip_id AND bl.recorded_at = latest.latest_time
                    WHERE t.trip_status = 'ONGOING'
                    """;

            List<BusLivePoint> results = new ArrayList<>();
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    results.add(new BusLivePoint(
                            rs.getInt("trip_id"),
                            rs.getString("bus_number"),
                            rs.getString("plate_number"),
                            rs.getString("route_number"),
                            rs.getString("route_name"),
                            rs.getDouble("latitude"),
                            rs.getDouble("longitude"),
                            rs.getDouble("speed"),
                            rs.getTimestamp("recorded_at")
                    ));
                }

                Platform.runLater(() -> {
                    fetching = false;
                    if (onUpdate != null) onUpdate.accept(results);
                });

            } catch (SQLException ex) {
                Platform.runLater(() -> {
                    fetching = false;
                    if (onError != null) onError.accept(ex.getMessage());
                });
            }
        }, "rv-live-bus-poller");

        worker.setDaemon(true);
        worker.start();
    }
}