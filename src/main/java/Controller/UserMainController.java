package Controller;

import Database.DatabaseConnection;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class UserMainController implements Initializable {

    private record BusStopRow(int order, String name, String address) {}

    private record UpcomingBusItem(String routeNo, String routeName, String state, double progress, int etaMinutes) {}

    private static final String MODAL_CARD_STYLE =
            "-fx-background-color: #08142C; -fx-background-radius: 20; -fx-border-color: rgba(96, 165, 250, 0.55); -fx-border-radius: 20; -fx-border-width: 1.5;";
    private static final String MODAL_CLOSE_STYLE =
            "-fx-background-color: linear-gradient(to right, #1D4ED8, #2563EB); -fx-text-fill: #FFFFFF; -fx-font-size: 12.5px; -fx-font-weight: bold; -fx-padding: 8 18 8 18; -fx-background-radius: 9; -fx-border-color: #60A5FA; -fx-border-radius: 9; -fx-cursor: hand;";

    @FXML private BorderPane mainPane;
    @FXML private ImageView imgView;
    @FXML private ImageView imgAvatar;
    @FXML private Label lblLogoTitle1;
    @FXML private Label lblAccountName;
    @FXML private Label lblGreeting;

    @FXML private Button btnprofile;
    @FXML private ScrollPane homepane;
    @FXML private TextField txtsearch;
    @FXML private Button btnmode;
    @FXML private Button btnHome;
    @FXML private Button btnRoute;
    @FXML private Button btnSetting;
    @FXML private Button btnLogout;

    @FXML private Label lblActiveRouteNum;
    @FXML private Label lblLiveBadge;
    @FXML private Label lblActiveRouteName;
    @FXML private Label lblActiveEta;
    @FXML private Label lblActiveStatus;
    @FXML private Label lblDetailSubtitle;
    @FXML private Label lblStopsCount;
    @FXML private Label lblUpdatedCaption;

    @FXML private StackPane mapPreviewPane;
    @FXML private Canvas miniMapCanvas;
    @FXML private VBox vboxTimelineStops;
    @FXML private VBox upcomingBusesContainer;

    private static boolean currentDarkMode = false;
    private boolean isDark = currentDarkMode;
    private Node defaultHomePane;
    private List<Button> navButtons;

    private final List<BusStopRow> allStops = new ArrayList<>();
    private final List<BusStopRow> activeRouteStops = new ArrayList<>();
    private final List<UpcomingBusItem> upcomingList = new ArrayList<>();

    private String activeRouteNo = "58";
    private String activeRouteName = "Thakhin Mya Park → Botataung";
    private volatile String activeDriverState = "STOPPED";
    private volatile double activeProgress = 0.0;
    private final double secondsPerStop = 4.0;
    private String activeSearchQuery = "";

    private Canvas modalMapCanvas;
    private AnimationTimer simTimer;
    private ScheduledExecutorService poller;
    private long lastNanos = 0L;
    private long lastListRefreshMs = 0L;

    public static boolean isDarkMode() {
        return currentDarkMode;
    }

    public static String getActiveStylesheetUrl(Class<?> clazz) {
        String path = currentDarkMode ? "/RVModel/desgin2.css" : "/RVModel/desgin.css";
        URL url = clazz.getResource(path);
        return url != null ? url.toExternalForm() : "";
    }

    public static void applyThemeTo(Parent target, Class<?> clazz) {
        if (target == null) return;
        URL lightRes = clazz.getResource("/RVModel/desgin.css");
        URL darkRes = clazz.getResource("/RVModel/desgin2.css");
        String lightUrl = lightRes != null ? lightRes.toExternalForm() : null;
        String darkUrl = darkRes != null ? darkRes.toExternalForm() : null;
        String activeUrl = currentDarkMode ? darkUrl : lightUrl;

        if (lightUrl != null) target.getStylesheets().remove(lightUrl);
        if (darkUrl != null) target.getStylesheets().remove(darkUrl);
        if (activeUrl != null && !target.getStylesheets().contains(activeUrl)) {
            target.getStylesheets().add(activeUrl);
        }
    }

    private void applyCurrentTheme(Parent target) {
        applyThemeTo(target, getClass());
    }

    public void setLoggedInUser(String username) {
        String clean = (username == null || username.isBlank())
                ? SessionManager.getCurrentUsername()
                : username.trim();

        if (lblAccountName != null) lblAccountName.setText(clean);
        if (lblGreeting != null) lblGreeting.setText("Hello, " + clean);
        loadSidebarAvatar(SessionManager.getCurrentUserId(), clean);
    }

    private void refreshUsernameFromDb() {
        int userId = SessionManager.getCurrentUserId();
        if (userId <= 0) {
            setLoggedInUser(SessionManager.getCurrentUsername());
            return;
        }

        String sql = "SELECT name FROM users WHERE user_id = ? LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String dbName = rs.getString("name");
                    SessionManager.setSession(userId, dbName, SessionManager.getCurrentEmail(), SessionManager.getCurrentRole());
                    setLoggedInUser(dbName);
                    return;
                }
            }
        } catch (SQLException ignored) {
        }
        setLoggedInUser(SessionManager.getCurrentUsername());
    }

    private void loadSidebarAvatar(int userId, String displayName) {
        if (imgAvatar == null) return;

        String avatarPath = findAvatarPathForUser(userId, displayName);
        if (avatarPath != null && !avatarPath.isBlank()) {
            File f = new File(avatarPath);
            if (f.exists() && f.isFile()) {
                imgAvatar.setImage(new Image(f.toURI().toString(), 44, 44, false, true));
                return;
            }
        }

        URL fallbackUrl = getClass().getResource("/Images/logo1.jpg");
        if (fallbackUrl != null) {
            imgAvatar.setImage(new Image(fallbackUrl.toExternalForm(), 44, 44, false, true));
        } else {
            imgAvatar.setImage(null);
        }
    }

    private String findAvatarPathForUser(int userId, String displayName) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            Set<String> cols = getUsersColumns(conn);
            String avatarCol = cols.contains("avatar_path") ? "avatar_path"
                    : cols.contains("profile_image") ? "profile_image"
                    : cols.contains("photo_path") ? "photo_path" : null;

            if (avatarCol != null) {
                if (userId > 0) {
                    String pkCol = cols.contains("user_id") ? "user_id" : "id";
                    String sql = "SELECT " + avatarCol + " FROM users WHERE " + pkCol + " = ? LIMIT 1";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setInt(1, userId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                String val = rs.getString(1);
                                if (val != null && !val.isBlank()) return val.trim();
                            }
                        }
                    }
                }
                if (cols.contains("name") && displayName != null && !displayName.isBlank()) {
                    String sql = "SELECT " + avatarCol + " FROM users WHERE LOWER(TRIM(name)) = ? LIMIT 1";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setString(1, displayName.trim().toLowerCase(Locale.ROOT));
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                String val = rs.getString(1);
                                if (val != null && !val.isBlank()) return val.trim();
                            }
                        }
                    }
                }
            }
        } catch (SQLException ignored) {
        }

        Path avatarDir = Paths.get(System.getProperty("user.home"), "RangoonVision", "avatars");
        if (Files.isDirectory(avatarDir)) {
            try (var stream = Files.list(avatarDir)) {
                String prefix = userId > 0 ? "user_" + userId + "_" : "";
                return stream
                        .filter(Files::isRegularFile)
                        .filter(p -> {
                            String fn = p.getFileName().toString().toLowerCase(Locale.ROOT);
                            return !prefix.isEmpty() && fn.startsWith(prefix);
                        })
                        .sorted((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()))
                        .map(p -> p.toAbsolutePath().toString())
                        .findFirst()
                        .orElse("");
            } catch (IOException ignored) {
                return "";
            }
        }
        return "";
    }

    private Set<String> getUsersColumns(Connection conn) throws SQLException {
        Set<String> cols = new HashSet<>();
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, "users", null)) {
            while (rs.next()) {
                String c = rs.getString("COLUMN_NAME");
                if (c != null) cols.add(c.toLowerCase());
            }
        }
        return cols;
    }

    public void loadCenterView(String fxmlPath) throws IOException {
        URL fxmlUrl = getClass().getResource(fxmlPath);
        if (fxmlUrl == null) {
            if (lblUpdatedCaption != null) lblUpdatedCaption.setText("View not found: " + fxmlPath);
            return;
        }
        FXMLLoader loader = new FXMLLoader(fxmlUrl);
        Parent view = loader.load();
        applyCurrentTheme(view);
        mainPane.setCenter(view);
        refreshUsernameFromDb();
    }

    @FXML
    void clickmode(ActionEvent event) {
        isDark = !currentDarkMode;
        currentDarkMode = isDark;

        URL lightRes = getClass().getResource("/RVModel/desgin.css");
        URL darkRes = getClass().getResource("/RVModel/desgin2.css");
        String lightUrl = lightRes != null ? lightRes.toExternalForm() : null;
        String darkUrl = darkRes != null ? darkRes.toExternalForm() : null;
        String activeUrl = isDark ? darkUrl : lightUrl;

        applyCurrentTheme(mainPane);

        if (mainPane.getCenter() instanceof Parent currentCenter) {
            applyCurrentTheme(currentCenter);
        }

        Scene scene = mainPane.getScene();
        if (scene != null) {
            if (lightUrl != null) scene.getStylesheets().remove(lightUrl);
            if (darkUrl != null) scene.getStylesheets().remove(darkUrl);
            if (activeUrl != null && !scene.getStylesheets().contains(activeUrl)) {
                scene.getStylesheets().add(activeUrl);
            }
        }

        if (btnmode != null) btnmode.setText(isDark ? "☀ Light" : "☀ Dark");
        redrawAllMaps();
    }

    @FXML
    void clickprofile(ActionEvent event) throws IOException {
        loadCenterView("/GUI/UserProfile.fxml");
        setActiveNav(btnprofile);
    }

    @FXML
    void clickHome(ActionEvent event) {
        if (defaultHomePane != null) {
            if (defaultHomePane instanceof Parent homeParent) applyCurrentTheme(homeParent);
            mainPane.setCenter(defaultHomePane);
        }
        setActiveNav(btnHome);
        refreshUsernameFromDb();
        renderTimelineStops();
        renderUpcomingBuses();
        redrawAllMaps();
    }

    @FXML
    void clickRoute(ActionEvent event) throws IOException {
        loadCenterView("/GUI/UserDashboard_Route.fxml");
        setActiveNav(btnRoute);
    }

    @FXML
    void clicksetting(ActionEvent event) throws IOException {
        loadCenterView("/GUI/UserSettings.fxml");
        setActiveNav(btnSetting);
    }

    @FXML
    void clicksearch(ActionEvent event) {
        String q = txtsearch != null && txtsearch.getText() != null
                ? txtsearch.getText().trim().toLowerCase(Locale.ROOT)
                : "";
        activeSearchQuery = q;

        if (q.isEmpty()) {
            rebuildActiveRouteStops();
            updateHeroCard();
            renderTimelineStops();
            renderUpcomingBuses();
            redrawAllMaps();
            return;
        }

        String normalizedQuery = normalizeRouteNo(q).toLowerCase(Locale.ROOT);
        UpcomingBusItem matchedRoute = null;

        for (UpcomingBusItem item : upcomingList) {
            String rNo = item.routeNo().toLowerCase(Locale.ROOT);
            String rName = item.routeName().toLowerCase(Locale.ROOT);
            if (rNo.equals(normalizedQuery)
                    || ("ybs " + rNo).equals(q)
                    || ("ybs" + rNo).equals(q)
                    || rName.contains(q)
                    || rNo.contains(normalizedQuery)) {
                matchedRoute = item;
                break;
            }
        }

        if (matchedRoute != null) {
            selectRoute(matchedRoute);
        } else {
            if (!normalizedQuery.isEmpty()) {
                activeRouteNo = normalizedQuery.toUpperCase(Locale.ROOT);
                activeRouteName = "YBS " + activeRouteNo + " Route";
            }
            rebuildActiveRouteStops();
            updateHeroCard();
            renderTimelineStops();
            renderUpcomingBuses();
            redrawAllMaps();
        }
    }

    private void selectRoute(UpcomingBusItem item) {
        activeRouteNo = normalizeRouteNo(item.routeNo());
        activeRouteName = item.routeName().isEmpty() ? ("YBS " + activeRouteNo + " Route") : item.routeName();
        activeDriverState = normalizeDriverState(item.state());
        activeProgress = clamp01(item.progress());
        rebuildActiveRouteStops();
        updateHeroCard();
        renderTimelineStops();
        renderUpcomingBuses();
        redrawAllMaps();
    }

    @FXML
    void clickLogout(ActionEvent event) {
        stopTimers();
        SessionManager.clear();
        try {
            URL loginUrl = getClass().getResource("/GUI/RVLogin.fxml");
            if (loginUrl != null && mainPane.getScene() != null) {
                Parent loginRoot = FXMLLoader.load(loginUrl);
                mainPane.getScene().setRoot(loginRoot);
            } else if (mainPane.getScene() != null && mainPane.getScene().getWindow() instanceof Stage st) {
                st.close();
            }
        } catch (IOException ignored) {
        }
    }

    @Override
    public void initialize(URL arg0, ResourceBundle arg1) {
        isDark = currentDarkMode;
        if (btnmode != null) {
            btnmode.setText(isDark ? "☀ Light" : "☀ Dark");
        }

        defaultHomePane = mainPane.getCenter();
        if (defaultHomePane instanceof Parent homeParent) applyCurrentTheme(homeParent);
        applyCurrentTheme(mainPane);

        if (imgAvatar != null) {
            imgAvatar.setClip(new Circle(22.0, 22.0, 22.0));
        }

        navButtons = List.of(btnHome, btnRoute, btnprofile, btnSetting);
        setActiveNav(btnHome);

        refreshUsernameFromDb();
        loadStopsFromDbOrFallback();
        syncStatusFromDb();
        rebuildActiveRouteStops();

        wireMapClickToOpenModal();
        wireSearchLiveFilter();

        updateHeroCard();
        renderTimelineStops();
        renderUpcomingBuses();
        redrawAllMaps();

        startSimulationLoop();
        startStatusPoller();
    }

    private void setActiveNav(Button active) {
        if (navButtons == null) return;
        for (Button b : navButtons) {
            if (b == null) continue;
            b.getStyleClass().remove("nav-btn-active");
            if (b == active && !b.getStyleClass().contains("nav-btn-active")) {
                b.getStyleClass().add("nav-btn-active");
            }
        }
    }

    private void wireSearchLiveFilter() {
        if (txtsearch == null) return;
        txtsearch.textProperty().addListener((obs, oldVal, newVal) -> {
            activeSearchQuery = newVal == null ? "" : newVal.trim().toLowerCase(Locale.ROOT);
            renderTimelineStops();
            renderUpcomingBuses();
        });
    }

    private void wireMapClickToOpenModal() {
        if (mapPreviewPane != null) {
            mapPreviewPane.setStyle(mapPreviewPane.getStyle() + "; -fx-cursor: hand;");
            mapPreviewPane.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY) {
                    openMapModalWindow();
                }
            });
        }
        if (miniMapCanvas != null) {
            miniMapCanvas.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY) {
                    e.consume();
                    openMapModalWindow();
                }
            });
        }
    }

    private void openMapModalWindow() {
        Node targetToBlur = mainPane != null ? mainPane : homepane;
        GaussianBlur blurEffect = new GaussianBlur(12);

        try {
            Stage popupStage = new Stage();
            popupStage.setTitle("YBS " + activeRouteNo + " Route Map");
            popupStage.initModality(Modality.APPLICATION_MODAL);
            popupStage.initStyle(StageStyle.TRANSPARENT);

            if (mainPane != null && mainPane.getScene() != null) {
                Window ownerWindow = mainPane.getScene().getWindow();
                popupStage.initOwner(ownerWindow);
            }

            if (targetToBlur != null) {
                targetToBlur.setEffect(blurEffect);
            }

            VBox modalCard = new VBox(12.0);
            modalCard.setPrefWidth(1160.0);
            modalCard.setPadding(new Insets(20.0, 24.0, 20.0, 24.0));
            modalCard.setStyle(MODAL_CARD_STYLE);
            modalCard.setEffect(new DropShadow(30.0, 0.0, 12.0, Color.rgb(0, 0, 0, 0.85)));

            HBox header = new HBox(10.0);
            header.setAlignment(Pos.CENTER_LEFT);

            VBox titleBox = new VBox(2.0);
            Label lblTag = new Label("POINT-TO-POINT ROUTE MAP • ALL BUS STOPS");
            lblTag.setStyle("-fx-text-fill: #60A5FA; -fx-font-size: 10.5px; -fx-font-weight: bold;");

            Label lblTitle = new Label("YBS " + activeRouteNo + " — " + activeRouteName);
            lblTitle.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 19px; -fx-font-weight: bold;");

            Label lblSub = new Label(activeRouteStops.size() + " stops  •  Status: " + activeDriverState);
            lblSub.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11.5px;");
            titleBox.getChildren().addAll(lblTag, lblTitle, lblSub);

            Region headerSpacer = new Region();
            HBox.setHgrow(headerSpacer, Priority.ALWAYS);

            Button btnCloseTop = new Button("✕");
            btnCloseTop.setStyle("-fx-background-color: rgba(255,255,255,0.08); -fx-text-fill: #E2E8F0; -fx-font-size: 13px; -fx-font-weight: bold; -fx-background-radius: 50; -fx-min-width: 32; -fx-min-height: 32; -fx-cursor: hand;");
            btnCloseTop.setOnAction(e -> popupStage.close());

            header.getChildren().addAll(titleBox, headerSpacer, btnCloseTop);

            int count = Math.max(2, activeRouteStops.size());
            double canvasW = Math.max(1112.0, count * 92.0);
            modalMapCanvas = new Canvas(canvasW, 430.0);

            StackPane canvasHolder = new StackPane(modalMapCanvas);
            canvasHolder.setStyle("-fx-background-color: #050E1F; -fx-background-radius: 14; -fx-border-color: rgba(96, 165, 250, 0.30); -fx-border-radius: 14;");
            canvasHolder.setPadding(new Insets(4.0));

            ScrollPane mapScroll = new ScrollPane(canvasHolder);
            mapScroll.setFitToHeight(true);
            mapScroll.setPrefViewportHeight(448.0);
            mapScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");

            HBox footer = new HBox(10.0);
            footer.setAlignment(Pos.CENTER_RIGHT);

            Label legendLbl = new Label("START  ●  Bus Stop  ●  Passed  ●  Live Bus  →  END");
            legendLbl.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11px;");

            Region footerSpacer = new Region();
            HBox.setHgrow(footerSpacer, Priority.ALWAYS);

            Button btnClose = new Button("CLOSE MAP");
            btnClose.setStyle(MODAL_CLOSE_STYLE);
            btnClose.setOnAction(e -> popupStage.close());

            footer.getChildren().addAll(legendLbl, footerSpacer, btnClose);

            modalCard.getChildren().addAll(header, mapScroll, footer);

            StackPane popupRoot = new StackPane(modalCard);
            popupRoot.setPadding(new Insets(18.0));
            popupRoot.setStyle("-fx-background-color: transparent;");
            popupRoot.setOnMouseClicked(e -> {
                if (e.getTarget() == popupRoot) {
                    popupStage.close();
                }
            });

            UserMainController.applyThemeTo(popupRoot, getClass());

            Scene scene = new Scene(popupRoot);
            scene.setFill(Color.TRANSPARENT);

            popupStage.setScene(scene);
            popupStage.setResizable(false);

            drawPointToPointRouteMap(modalMapCanvas);
            popupStage.showAndWait();
        } finally {
            modalMapCanvas = null;
            if (targetToBlur != null) {
                targetToBlur.setEffect(null);
            }
        }
    }

    private void loadStopsFromDbOrFallback() {
        allStops.clear();
        String sql = "SELECT stop_name, address FROM bus_stops ORDER BY stop_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int order = 1;
            while (rs.next()) {
                allStops.add(new BusStopRow(
                        order++,
                        safe(rs.getString("stop_name")),
                        safe(rs.getString("address"))
                ));
            }
        } catch (SQLException ignored) {
        }

        if (allStops.isEmpty()) {
            List<String[]> fallback = List.of(
                    new String[]{"Thakhin Mya Park", "သခင်မြပန်းခြံ"},
                    new String[]{"Kyaung Gyi Gate", "ကျုံးကြီးဂိတ်"},
                    new String[]{"Kyee Li", "ကီလီ"},
                    new String[]{"Maw Tin", "မော်တင်"},
                    new String[]{"Nyaung Pin Lay Market", "ညောင်ပင်လေးဈေး"},
                    new String[]{"Latha", "လသာ"},
                    new String[]{"6-Storey Office", "၆ ထပ်ရုံး"},
                    new String[]{"Pansodan", "ပန်းဆိုးတန်း"},
                    new String[]{"General Post Office", "စာတိုက်ကြီး"},
                    new String[]{"Bokalay Market", "ဘိုကလေးဈေး"},
                    new String[]{"Botataung Pagoda", "ဗိုလ်တထောင်ဘုရား"},
                    new String[]{"Botataung Market", "ဗိုလ်တထောင်ဈေး"},
                    new String[]{"Linsadaung", "လင်းစဒေါင်း"},
                    new String[]{"Thit Sar Jetty", "သီတာဆိပ်"},
                    new String[]{"Masala Factory / Gandhi", "မဆလာစက် / ဂန္ဓီ"},
                    new String[]{"50th Street", "လမ်း ၅၀"},
                    new String[]{"46th Street", "လမ်း ၄၆"},
                    new String[]{"Pansodan", "ပန်းဆိုးတန်း"},
                    new String[]{"Bar Street", "ဘားလမ်း"},
                    new String[]{"30th Street", "လမ်း ၃၀"},
                    new String[]{"Kon Zay Tan", "ကုန်ဈေးတန်း"},
                    new String[]{"Latha", "လသာ"},
                    new String[]{"15th Street / Nyaung Pin Lay Market", "၁၅ လမ်း / ညောင်ပင်လေးဈေး"},
                    new String[]{"San Pya", "စံပြ"},
                    new String[]{"Kyee Li", "ကီလီ"},
                    new String[]{"Kyaung Gyi Gate", "ကျုံးကြီးဂိတ်"},
                    new String[]{"Bogyoke Junction", "ဗိုလ်ချုပ်ကွေ့"},
                    new String[]{"Thakhin Mya Park", "သခင်မြပန်းခြံ"}
            );
            for (int i = 0; i < fallback.size(); i++) {
                allStops.add(new BusStopRow(i + 1, fallback.get(i)[0], fallback.get(i)[1]));
            }
        }
    }

    private void rebuildActiveRouteStops() {
        activeRouteStops.clear();
        activeRouteStops.addAll(allStops);
    }

    private void syncStatusFromDb() {
        List<UpcomingBusItem> fetched = new ArrayList<>();
        String targetRoute = normalizeRouteNo(activeRouteNo);

        String sql = "SELECT route_no, route_name, driver_state, progress FROM bus_live_status ORDER BY updated_at DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            UpcomingBusItem chosen = null;
            while (rs.next()) {
                String rNo = normalizeRouteNo(rs.getString("route_no"));
                String rName = safe(rs.getString("route_name"));
                String st = normalizeDriverState(rs.getString("driver_state"));
                double prog = clamp01(rs.getDouble("progress"));
                int etaMin = "RUNNING".equals(st)
                        ? Math.max(1, (int) Math.ceil(((1.0 - prog) * Math.max(1, activeRouteStops.size() - 1) * secondsPerStop) / 60.0))
                        : 0;

                UpcomingBusItem item = new UpcomingBusItem(rNo, rName, st, prog, etaMin);
                fetched.add(item);

                if (rNo.equals(targetRoute)) {
                    chosen = item;
                } else if (chosen == null && ("RUNNING".equals(st) || "58".equals(rNo))) {
                    chosen = item;
                }
            }

            upcomingList.clear();
            upcomingList.addAll(fetched);

            if (chosen != null) {
                String prevState = activeDriverState;
                activeRouteNo = chosen.routeNo();
                if (!chosen.routeName().isEmpty()) {
                    activeRouteName = chosen.routeName();
                }
                activeDriverState = chosen.state();

                if ("RUNNING".equals(chosen.state())) {
                    if (!"RUNNING".equals(prevState) || (chosen.progress() == 0.0 && activeProgress >= 0.99)) {
                        activeProgress = chosen.progress();
                    }
                } else {
                    activeProgress = "STOPPED".equals(chosen.state()) ? 1.0 : chosen.progress();
                }
            } else {
                activeDriverState = "STOPPED";
            }
        } catch (SQLException e) {
            activeDriverState = "STOPPED";
            if (upcomingList.isEmpty()) {
                upcomingList.add(new UpcomingBusItem(targetRoute, activeRouteName, "STOPPED", activeProgress, 0));
            }
        }
    }

    private void startSimulationLoop() {
        stopSimulationLoop();
        simTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastNanos == 0L) {
                    lastNanos = now;
                    return;
                }
                double dt = (now - lastNanos) / 1_000_000_000.0;
                lastNanos = now;
                if (dt > 0.25) dt = 0.25;

                boolean isRunning = "RUNNING".equals(activeDriverState);
                if (isRunning && activeRouteStops.size() > 1) {
                    double totalSec = (activeRouteStops.size() - 1) * secondsPerStop;
                    activeProgress += dt / totalSec;
                    if (activeProgress >= 1.0) {
                        activeProgress = 0.0;
                    }
                } else if ("STOPPED".equals(activeDriverState)) {
                    activeProgress = 1.0;
                }

                redrawAllMaps();
                updateHeroCard();

                long nowMs = System.currentTimeMillis();
                if (nowMs - lastListRefreshMs >= 2000L && mainPane.getCenter() == defaultHomePane) {
                    lastListRefreshMs = nowMs;
                    renderTimelineStops();
                }
            }
        };
        simTimer.start();
    }

    private void stopSimulationLoop() {
        if (simTimer != null) {
            simTimer.stop();
            simTimer = null;
        }
    }

    private void startStatusPoller() {
        stopPoller();
        poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rv-usermain-poller");
            t.setDaemon(true);
            return t;
        });
        poller.scheduleAtFixedRate(() -> {
            syncStatusFromDb();
            Platform.runLater(() -> {
                updateHeroCard();
                renderUpcomingBuses();
                redrawAllMaps();
            });
        }, 1500L, 1500L, TimeUnit.MILLISECONDS);
    }

    private void stopPoller() {
        if (poller != null && !poller.isShutdown()) {
            poller.shutdownNow();
            poller = null;
        }
    }

    private void stopTimers() {
        stopSimulationLoop();
        stopPoller();
    }

    private void updateHeroCard() {
        if (lblActiveRouteNum != null) lblActiveRouteNum.setText("YBS " + activeRouteNo);
        if (lblActiveRouteName != null) lblActiveRouteName.setText(activeRouteName);
        if (lblDetailSubtitle != null) lblDetailSubtitle.setText("YBS " + activeRouteNo + "  ·  " + activeRouteName);
        if (lblStopsCount != null) lblStopsCount.setText(activeRouteStops.size() + " stops");

        String state = normalizeDriverState(activeDriverState);
        if (lblActiveStatus != null) lblActiveStatus.setText(state);
        if (lblLiveBadge != null) {
            lblLiveBadge.setText("RUNNING".equals(state) ? "LIVE" : state);
        }

        if (lblActiveEta != null) {
            if (!"RUNNING".equals(state)) {
                lblActiveEta.setText("MAINTENANCE".equals(state) ? "HOLD" : "END");
            } else {
                double remStops = Math.max(0.0, (1.0 - activeProgress) * Math.max(1, activeRouteStops.size() - 1));
                int etaSec = (int) Math.round(remStops * secondsPerStop);
                int mins = etaSec / 60;
                int secs = etaSec % 60;
                lblActiveEta.setText(mins > 0 ? (mins + "m " + secs + "s") : (secs + "s"));
            }
        }
    }

    private void renderTimelineStops() {
        if (vboxTimelineStops == null) return;
        vboxTimelineStops.getChildren().clear();

        double currentPos = activeProgress * Math.max(1, activeRouteStops.size() - 1);
        boolean isRunning = "RUNNING".equals(activeDriverState);

        for (BusStopRow s : activeRouteStops) {
            String hay = (s.name() + " " + s.address()).toLowerCase(Locale.ROOT);
            boolean matchesSearch = activeSearchQuery.isEmpty()
                    || activeSearchQuery.contains(activeRouteNo.toLowerCase(Locale.ROOT))
                    || hay.contains(activeSearchQuery);
            if (!matchesSearch) continue;

            double diff = (s.order() - 1) - currentPos;
            if (diff < 0) diff += Math.max(1, activeRouteStops.size() - 1);

            String etaLabel;
            if (!isRunning) {
                etaLabel = "MAINTENANCE".equals(activeDriverState) ? "HOLD" : "STOPPED";
            } else if (Math.abs(diff) < 0.75) {
                etaLabel = "LIVE";
            } else {
                int sec = (int) Math.round(diff * secondsPerStop);
                etaLabel = sec >= 60 ? ((sec / 60) + "m") : (sec + "s");
            }

            HBox row = new HBox(10.0);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(6.0, 10.0, 6.0, 10.0));

            Label lblOrder = new Label(String.format(Locale.US, "%02d", s.order()));
            lblOrder.setStyle("-fx-text-fill: #60A5FA; -fx-font-weight: bold; -fx-font-size: 11px;");

            VBox info = new VBox(1.0);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label name = new Label(s.name());
            name.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 12px; -fx-font-weight: bold;");
            Label addr = new Label(s.address());
            addr.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 10.5px;");
            info.getChildren().addAll(name, addr);

            Label eta = new Label(etaLabel);
            eta.setStyle(isRunning
                    ? "-fx-text-fill: #4ADE80; -fx-font-size: 11px; -fx-font-weight: bold;"
                    : "-fx-text-fill: #F39838; -fx-font-size: 11px; -fx-font-weight: bold;");

            row.getChildren().addAll(lblOrder, info, eta);
            vboxTimelineStops.getChildren().add(row);
        }
    }

    private void renderUpcomingBuses() {
        if (upcomingBusesContainer == null) return;
        upcomingBusesContainer.getChildren().clear();

        for (UpcomingBusItem item : upcomingList) {
            if (!activeSearchQuery.isEmpty()) {
                String hay = (item.routeNo() + " " + item.routeName() + " " + item.state()).toLowerCase(Locale.ROOT);
                if (!hay.contains(activeSearchQuery)) continue;
            }

            HBox card = new HBox(10.0);
            card.setAlignment(Pos.CENTER_LEFT);
            card.setPadding(new Insets(8.0, 12.0, 8.0, 12.0));
            card.setStyle("-fx-background-color: rgba(15, 23, 42, 0.72); -fx-background-radius: 10; -fx-cursor: hand;");
            card.setOnMouseClicked(e -> selectRoute(item));

            Label badge = new Label("YBS " + item.routeNo());
            badge.setStyle("-fx-text-fill: #F39838; -fx-font-weight: bold; -fx-font-size: 12px;");

            VBox info = new VBox(1.0);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label title = new Label(item.routeName().isEmpty() ? ("YBS " + item.routeNo() + " Route") : item.routeName());
            title.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 12px; -fx-font-weight: bold;");
            Label state = new Label(item.state());
            state.setStyle("RUNNING".equals(item.state())
                    ? "-fx-text-fill: #4ADE80; -fx-font-size: 10.5px;"
                    : "-fx-text-fill: #94A3B8; -fx-font-size: 10.5px;");
            info.getChildren().addAll(title, state);

            Label eta = new Label("RUNNING".equals(item.state()) ? (item.etaMinutes() + " min") : "IDLE");
            eta.setStyle("-fx-text-fill: #E2E8F0; -fx-font-size: 11px; -fx-font-weight: bold;");

            card.getChildren().addAll(badge, info, eta);
            upcomingBusesContainer.getChildren().add(card);
        }
    }

    private void redrawAllMaps() {
        if (miniMapCanvas != null) {
            drawPointToPointRouteMap(miniMapCanvas);
        }
        if (modalMapCanvas != null) {
            drawPointToPointRouteMap(modalMapCanvas);
        }
    }

    private void drawPointToPointRouteMap(Canvas canvas) {
        if (canvas == null) return;
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 20 || h <= 20) return;

        GraphicsContext gc = canvas.getGraphicsContext2D();
        LinearGradient bgGrad = new LinearGradient(
                0, 0, 0, h, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#061022")),
                new Stop(1, Color.web("#0B1B36"))
        );
        gc.setFill(bgGrad);
        gc.fillRect(0, 0, w, h);

        int count = Math.max(2, activeRouteStops.size());
        double padX = 56.0;
        double lineY = h * 0.56;
        double usableW = Math.max(40.0, w - padX * 2.0);
        double stepX = usableW / (count - 1);

        gc.setStroke(Color.web("#334155"));
        gc.setLineWidth(5.0);
        gc.strokeLine(padX, lineY, padX + usableW, lineY);

        double busX = padX + usableW * clamp01(activeProgress);
        gc.setStroke("RUNNING".equals(activeDriverState) ? Color.web("#4ADE80") : Color.web("#F39838"));
        gc.setLineWidth(5.0);
        gc.strokeLine(padX, lineY, busX, lineY);

        for (int i = 0; i < count; i++) {
            double x = padX + i * stepX;
            boolean passed = x <= busX;
            gc.setFill(passed ? Color.web("#60A5FA") : Color.web("#94A3B8"));
            gc.fillOval(x - 4.5, lineY - 4.5, 9, 9);
        }

        gc.setFill("RUNNING".equals(activeDriverState) ? Color.web("#22C55E") : Color.web("#F59E0B"));
        gc.fillOval(busX - 10, lineY - 10, 20, 20);
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(2.0);
        gc.strokeOval(busX - 10, lineY - 10, 20, 20);

        gc.setFont(Font.font("System", FontWeight.BOLD, 12));
        gc.setFill(Color.web("#F1E194"));
        gc.fillText("YBS " + activeRouteNo + " • " + activeDriverState, 16, 26);
    }

    private String normalizeRouteNo(String raw) {
        if (raw == null) return "58";
        String cleaned = raw.trim().toUpperCase(Locale.ROOT).replace("YBS", "").trim();
        return cleaned.isEmpty() ? "58" : cleaned;
    }

    private String normalizeDriverState(String raw) {
        if (raw == null || raw.isBlank()) return "STOPPED";
        String up = raw.trim().toUpperCase(Locale.ROOT);
        if ("RUNNING".equals(up) || "MAINTENANCE".equals(up) || "STOPPED".equals(up)) {
            return up;
        }
        return "STOPPED";
    }

    private double clamp01(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0.0;
        return Math.max(0.0, Math.min(1.0, v));
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }
}