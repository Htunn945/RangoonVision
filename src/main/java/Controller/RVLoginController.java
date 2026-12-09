package Controller;

import Database.DatabaseConnection;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;
import java.util.Properties;

public class RVLoginController {

    private static final long OTP_EXPIRY_MS = 2 * 60 * 1000L;

    @FXML private StackPane loginRoot;
    @FXML private Pane bgCanvasPane;
    @FXML private Canvas loginBgCanvas;
    @FXML private ImageView imgLogo;
    @FXML private Button btnBack;
    @FXML private VBox loginCard;

    @FXML private Label lblBadgeSub;
    @FXML private Button btnTabLogin;
    @FXML private Button btnTabSignUp;
    @FXML private Label lblFormTitle;
    @FXML private Label lblFormSubtitle;

    @FXML private VBox boxName;
    @FXML private TextField txtName;

    @FXML private VBox boxEmail;
    @FXML private TextField txtEmail;

    @FXML private VBox boxNrcPhone;
    @FXML private TextField txtNrcNo;
    @FXML private TextField txtPhone;

    @FXML private PasswordField txtPassword;
    @FXML private TextField txtPasswordVisible;
    @FXML private Button btnTogglePassword;

    @FXML private VBox boxConfirmPassword;
    @FXML private PasswordField txtConfirmPassword;
    @FXML private TextField txtConfirmPasswordVisible;
    @FXML private Button btnToggleConfirmPassword;

    @FXML private Hyperlink lnkForgotPassword;

    @FXML private Label lblMessage;
    @FXML private Button btnSubmit;

    private final LoginVisualHelper visualHelper = new LoginVisualHelper();
    private final SecureRandom secureRandom = new SecureRandom();

    private boolean isSignUpMode = false;
    private boolean passwordVisible = false;
    private boolean confirmPasswordVisible = false;

    private String pendingOtp;
    private String pendingSignUpEmail;
    private long otpSentMillis;
    private StackPane activeOtpOverlay;

    private static final String ACTIVE_TAB_STYLE =
            "-fx-background-color: #1D4ED8; -fx-text-fill: #FFFFFF; -fx-font-size: 12.5px; -fx-font-weight: bold; -fx-padding: 6 12 6 12; -fx-background-radius: 8; -fx-cursor: hand;";
    private static final String INACTIVE_TAB_STYLE =
            "-fx-background-color: transparent; -fx-text-fill: #93C5FD; -fx-font-size: 12.5px; -fx-font-weight: bold; -fx-padding: 6 12 6 12; -fx-background-radius: 8; -fx-cursor: hand;";

    @FXML
    public void initialize() {
        loadLogoFallback();
        syncPasswordFields();
        visualHelper.bindCanvasSize(loginRoot, loginBgCanvas);
        visualHelper.startCanvasAnimation(loginBgCanvas);
        switchToLoginMode(null);
    }

    private void loadLogoFallback() {
        if (imgLogo == null) return;
        if (imgLogo.getImage() == null || imgLogo.getImage().isError()) {
            String[] candidates = {
                    "/Images/logo1.jpg",
                    "/images/logo1.jpg",
                    "/GUI/logo1.jpg",
                    "/logo1.jpg"
            };
            for (String path : candidates) {
                URL url = getClass().getResource(path);
                if (url != null) {
                    imgLogo.setImage(new Image(url.toExternalForm()));
                    break;
                }
            }
        }
    }

    private void syncPasswordFields() {
        txtPassword.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!txtPasswordVisible.getText().equals(newVal)) {
                txtPasswordVisible.setText(newVal);
            }
        });
        txtPasswordVisible.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!txtPassword.getText().equals(newVal)) {
                txtPassword.setText(newVal);
            }
        });

        txtConfirmPassword.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!txtConfirmPasswordVisible.getText().equals(newVal)) {
                txtConfirmPasswordVisible.setText(newVal);
            }
        });
        txtConfirmPasswordVisible.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!txtConfirmPassword.getText().equals(newVal)) {
                txtConfirmPassword.setText(newVal);
            }
        });
    }

    private String getCurrentPassword() {
        return passwordVisible ? txtPasswordVisible.getText() : txtPassword.getText();
    }

    private String getCurrentConfirmPassword() {
        return confirmPasswordVisible ? txtConfirmPasswordVisible.getText() : txtConfirmPassword.getText();
    }

    @FXML
    private void switchToLoginMode(ActionEvent event) {
        isSignUpMode = false;
        btnTabLogin.setStyle(ACTIVE_TAB_STYLE);
        btnTabSignUp.setStyle(INACTIVE_TAB_STYLE);

        lblBadgeSub.setText("SMART YBS PORTAL • SIGN IN");
        lblFormTitle.setText("Welcome Back");
        lblFormSubtitle.setText("Sign in with your @gmail.com account to access YBS tracker.");
        btnSubmit.setText("SIGN IN TO SYSTEM  →");

        setVisibleManaged(boxName, false);
        setVisibleManaged(boxNrcPhone, false);
        setVisibleManaged(boxConfirmPassword, false);
        clearMessage();
    }

    @FXML
    private void switchToSignUpMode(ActionEvent event) {
        isSignUpMode = true;
        btnTabSignUp.setStyle(ACTIVE_TAB_STYLE);
        btnTabLogin.setStyle(INACTIVE_TAB_STYLE);

        lblBadgeSub.setText("SMART YBS PORTAL • SIGN UP");
        lblFormTitle.setText("Create Account");
        lblFormSubtitle.setText("Verify your @gmail.com with OTP to register as USER.");
        btnSubmit.setText("SEND OTP & SIGN UP  →");

        setVisibleManaged(boxName, true);
        setVisibleManaged(boxNrcPhone, true);
        setVisibleManaged(boxConfirmPassword, true);
        clearMessage();
    }

    @FXML
    private void handleTogglePassword(ActionEvent event) {
        passwordVisible = !passwordVisible;
        txtPassword.setVisible(!passwordVisible);
        txtPassword.setManaged(!passwordVisible);
        txtPasswordVisible.setVisible(passwordVisible);
        txtPasswordVisible.setManaged(passwordVisible);
        btnTogglePassword.setText(passwordVisible ? "🙈" : "👁");
    }

    @FXML
    private void handleToggleConfirmPassword(ActionEvent event) {
        confirmPasswordVisible = !confirmPasswordVisible;
        txtConfirmPassword.setVisible(!confirmPasswordVisible);
        txtConfirmPassword.setManaged(!confirmPasswordVisible);
        txtConfirmPasswordVisible.setVisible(confirmPasswordVisible);
        txtConfirmPasswordVisible.setManaged(confirmPasswordVisible);
        btnToggleConfirmPassword.setText(confirmPasswordVisible ? "🙈" : "👁");
    }

    @FXML
    private void handleForgotPassword(ActionEvent event) {
        navigateTo(event, "/GUI/RVForgotPassword.fxml", "RVForgotPassword.fxml not found.");
    }

    @FXML
    private void handleBackToEnter(ActionEvent event) {
        navigateTo(event, "/GUI/RVEnterSystem.fxml", "RVEnterSystem.fxml not found.");
    }

    @FXML
    private void handleSubmit(ActionEvent event) {
        String rawEmail = txtEmail.getText() == null ? "" : txtEmail.getText().trim();
        String email = rawEmail.toLowerCase();
        String password = getCurrentPassword() == null ? "" : getCurrentPassword();

        if (!isValidGmail(email)) {
            showError("Please enter a valid @gmail.com email address (e.g. name@gmail.com).");
            return;
        }
        if (password.length() < 4) {
            showError("Password must be at least 4 characters.");
            return;
        }

        try {
            if (isSignUpMode) {
                startSignUpWithOtp(rawEmail, email, password);
            } else {
                handleSignIn(event, email, password);
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            showError("Database error: " + ex.getMessage());
        }
    }

    private void startSignUpWithOtp(String rawEmail, String email, String password) throws SQLException {
        String name = txtName.getText() == null ? "" : txtName.getText().trim();
        String nrcNo = txtNrcNo.getText() == null ? "" : txtNrcNo.getText().trim();
        String phone = txtPhone.getText() == null ? "" : txtPhone.getText().trim();
        String confirmPass = getCurrentConfirmPassword() == null ? "" : getCurrentConfirmPassword();

        if (name.isEmpty()) {
            showError("Full name is required.");
            return;
        }
        if (!password.equals(confirmPass)) {
            showError("Passwords do not match.");
            return;
        }
        if (emailExists(email)) {
            showError(rawEmail + " already exist.");
            return;
        }

        sendSignUpOtpAndOpenWindow(name, email, nrcNo, phone, password);
    }

    private void sendSignUpOtpAndOpenWindow(String name, String email, String nrcNo, String phone, String password) {
        pendingOtp = String.format("%06d", secureRandom.nextInt(1_000_000));
        pendingSignUpEmail = email;
        otpSentMillis = System.currentTimeMillis();

        btnSubmit.setDisable(true);
        showSuccess("Sending 6-digit OTP to " + email + "...");

        Task<Void> sendOtpTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                sendSignUpOtpEmail(email, pendingOtp);
                return null;
            }
        };

        sendOtpTask.setOnSucceeded(e -> {
            btnSubmit.setDisable(false);
            showSuccess("OTP sent to " + email + " (valid for 2 minutes). Please confirm below.");
            showOtpConfirmWindow(name, email, nrcNo, phone, password);
        });

        sendOtpTask.setOnFailed(e -> {
            btnSubmit.setDisable(false);
            Throwable ex = sendOtpTask.getException();
            if (ex != null) {
                ex.printStackTrace();
            }
            showError("Failed to send OTP to " + email + ": " +
                    (ex != null && ex.getMessage() != null ? ex.getMessage() : "SMTP configuration error"));
        });

        Thread t = new Thread(sendOtpTask, "rv-signup-otp-sender");
        t.setDaemon(true);
        t.start();
    }

    private void showOtpConfirmWindow(String name, String email, String nrcNo, String phone, String password) {
        closeOtpConfirmWindow();

        StackPane backdrop = new StackPane();
        backdrop.setStyle("-fx-background-color: rgba(2, 6, 15, 0.78);");
        backdrop.setPickOnBounds(true);
        backdrop.prefWidthProperty().bind(loginRoot.widthProperty());
        backdrop.prefHeightProperty().bind(loginRoot.heightProperty());
        StackPane.setAlignment(backdrop, Pos.CENTER);

        VBox modalCard = new VBox(12.0);
        modalCard.setMaxWidth(410.0);
        modalCard.setMaxHeight(Region.USE_PREF_SIZE);
        modalCard.setAlignment(Pos.CENTER_LEFT);
        modalCard.setPadding(new Insets(22.0, 24.0, 22.0, 24.0));
        modalCard.setStyle(
                "-fx-background-color: #08142C; " +
                        "-fx-background-radius: 16; " +
                        "-fx-border-color: rgba(96, 165, 250, 0.55); " +
                        "-fx-border-radius: 16; " +
                        "-fx-border-width: 1.2;"
        );
        modalCard.setEffect(new DropShadow(26.0, 0.0, 10.0, Color.rgb(0, 0, 0, 0.75)));

        Label lblTag = new Label("EMAIL VERIFICATION • OTP CONFIRM");
        lblTag.setStyle("-fx-text-fill: #60A5FA; -fx-font-size: 10.5px; -fx-font-weight: bold;");

        Label lblHeading = new Label("Confirm Your OTP");
        lblHeading.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 20px; -fx-font-weight: bold;");

        Label lblInfo = new Label("Enter the 6-digit OTP sent to:\n" + email + " (expires in 2 mins)");
        lblInfo.setWrapText(true);
        lblInfo.setStyle("-fx-text-fill: #CBD5E1; -fx-font-size: 12.5px;");

        TextField txtOtpInput = new TextField();
        txtOtpInput.setPromptText("Enter 6-digit OTP (e.g. 123456)");
        txtOtpInput.setStyle(
                "-fx-background-color: #050E1F; " +
                        "-fx-text-fill: #FFFFFF; " +
                        "-fx-prompt-text-fill: #64748B; " +
                        "-fx-font-size: 15px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-padding: 9 12 9 12; " +
                        "-fx-background-radius: 9; " +
                        "-fx-border-color: rgba(59, 130, 246, 0.45); " +
                        "-fx-border-radius: 9;"
        );

        Label lblOtpFeedback = new Label();
        lblOtpFeedback.setManaged(false);
        lblOtpFeedback.setVisible(false);
        lblOtpFeedback.setWrapText(true);
        lblOtpFeedback.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;");

        Button btnResend = new Button("RESEND OTP");
        btnResend.setStyle(
                "-fx-background-color: rgba(15, 35, 71, 0.9); " +
                        "-fx-text-fill: #93C5FD; " +
                        "-fx-font-size: 11.5px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-padding: 7 12 7 12; " +
                        "-fx-background-radius: 8; " +
                        "-fx-border-color: rgba(59, 130, 246, 0.40); " +
                        "-fx-border-radius: 8; " +
                        "-fx-cursor: hand;"
        );
        btnResend.setOnAction(ev -> {
            pendingOtp = String.format("%06d", secureRandom.nextInt(1_000_000));
            otpSentMillis = System.currentTimeMillis();
            btnResend.setDisable(true);
            lblOtpFeedback.setManaged(true);
            lblOtpFeedback.setVisible(true);
            lblOtpFeedback.setStyle("-fx-text-fill: #93C5FD; -fx-font-size: 12px; -fx-font-weight: bold;");
            lblOtpFeedback.setText("Resending OTP to " + email + "...");

            Task<Void> resendTask = new Task<>() {
                @Override
                protected Void call() throws Exception {
                    sendSignUpOtpEmail(email, pendingOtp);
                    return null;
                }
            };
            resendTask.setOnSucceeded(s -> {
                btnResend.setDisable(false);
                lblOtpFeedback.setStyle("-fx-text-fill: #4ADE80; -fx-font-size: 12px; -fx-font-weight: bold;");
                lblOtpFeedback.setText("New OTP sent! Check your inbox.");
            });
            resendTask.setOnFailed(f -> {
                btnResend.setDisable(false);
                lblOtpFeedback.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;");
                lblOtpFeedback.setText("Failed to resend OTP.");
            });
            Thread rt = new Thread(resendTask, "rv-signup-otp-resend");
            rt.setDaemon(true);
            rt.start();
        });

        Button btnCancel = new Button("CANCEL");
        btnCancel.setStyle(
                "-fx-background-color: transparent; " +
                        "-fx-text-fill: #94A3B8; " +
                        "-fx-font-size: 12px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-padding: 8 14 8 14; " +
                        "-fx-background-radius: 8; " +
                        "-fx-border-color: rgba(148, 163, 184, 0.35); " +
                        "-fx-border-radius: 8; " +
                        "-fx-cursor: hand;"
        );
        btnCancel.setOnAction(ev -> {
            pendingOtp = null;
            pendingSignUpEmail = null;
            closeOtpConfirmWindow();
            showError("Sign up cancelled. Account was not created.");
        });

        Button btnConfirmSignUp = new Button("CONFIRM & SIGN UP");
        btnConfirmSignUp.setStyle(
                "-fx-background-color: linear-gradient(to right, #1D4ED8, #2563EB); " +
                        "-fx-text-fill: #FFFFFF; " +
                        "-fx-font-size: 12.5px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-padding: 8 16 8 16; " +
                        "-fx-background-radius: 8; " +
                        "-fx-border-color: #60A5FA; " +
                        "-fx-border-radius: 8; " +
                        "-fx-cursor: hand;"
        );
        btnConfirmSignUp.setOnAction(ev -> {
            String entered = txtOtpInput.getText() == null ? "" : txtOtpInput.getText().trim();
            if (entered.isEmpty()) {
                lblOtpFeedback.setManaged(true);
                lblOtpFeedback.setVisible(true);
                lblOtpFeedback.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;");
                lblOtpFeedback.setText("Please enter the 6-digit OTP code.");
                return;
            }
            if (pendingOtp == null || !email.equals(pendingSignUpEmail) ||
                    System.currentTimeMillis() - otpSentMillis > OTP_EXPIRY_MS) {
                lblOtpFeedback.setManaged(true);
                lblOtpFeedback.setVisible(true);
                lblOtpFeedback.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;");
                lblOtpFeedback.setText("OTP expired after 2 minutes. Click RESEND OTP.");
                return;
            }
            if (!entered.equals(pendingOtp)) {
                lblOtpFeedback.setManaged(true);
                lblOtpFeedback.setVisible(true);
                lblOtpFeedback.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;");
                lblOtpFeedback.setText("Invalid OTP code. Please try again.");
                return;
            }

            try {
                if (emailExists(email)) {
                    String currentEmailText = txtEmail.getText() == null ? email : txtEmail.getText().trim();
                    lblOtpFeedback.setManaged(true);
                    lblOtpFeedback.setVisible(true);
                    lblOtpFeedback.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;");
                    lblOtpFeedback.setText(currentEmailText + " already exist.");
                    return;
                }

                if (registerUserAsUserRole(name, email, nrcNo, phone, password)) {
                    pendingOtp = null;
                    pendingSignUpEmail = null;
                    closeOtpConfirmWindow();

                    EmailNotifier.notifyAdminNewUser(name, email, nrcNo, phone);
                    switchToLoginMode(null);
                    txtName.clear();
                    txtNrcNo.clear();
                    txtPhone.clear();
                    txtEmail.setText(email);
                    txtPassword.clear();
                    txtPasswordVisible.clear();
                    txtConfirmPassword.clear();
                    txtConfirmPasswordVisible.clear();
                    showSuccess("OTP verified! Account created. You can sign in now.");
                } else {
                    lblOtpFeedback.setManaged(true);
                    lblOtpFeedback.setVisible(true);
                    lblOtpFeedback.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;");
                    lblOtpFeedback.setText("Failed to save account in database.");
                }
            } catch (SQLException sqlEx) {
                sqlEx.printStackTrace();
                lblOtpFeedback.setManaged(true);
                lblOtpFeedback.setVisible(true);
                lblOtpFeedback.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;");
                lblOtpFeedback.setText("Database error: " + sqlEx.getMessage());
            }
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox actionRow = new HBox(8.0, btnResend, spacer, btnCancel, btnConfirmSignUp);
        actionRow.setAlignment(Pos.CENTER_RIGHT);

        modalCard.getChildren().addAll(lblTag, lblHeading, lblInfo, txtOtpInput, lblOtpFeedback, actionRow);
        backdrop.getChildren().add(modalCard);
        StackPane.setAlignment(modalCard, Pos.CENTER);

        activeOtpOverlay = backdrop;
        loginRoot.getChildren().add(activeOtpOverlay);
        backdrop.toFront();
        txtOtpInput.requestFocus();
    }

    private void closeOtpConfirmWindow() {
        if (activeOtpOverlay != null) {
            loginRoot.getChildren().remove(activeOtpOverlay);
            activeOtpOverlay = null;
        }
    }

    private Properties loadSmtpConfig() {
        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");

        try (InputStream input = getClass().getResourceAsStream("/config/mail.properties")) {
            if (input != null) {
                props.load(input);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        String envHost = System.getenv("RV_SMTP_HOST");
        String envPort = System.getenv("RV_SMTP_PORT");
        String envUser = System.getenv("RV_SMTP_EMAIL");
        String envPass = System.getenv("RV_SMTP_APP_PASSWORD");

        if (envHost != null && !envHost.isBlank()) props.setProperty("mail.smtp.host", envHost.trim());
        if (envPort != null && !envPort.isBlank()) props.setProperty("mail.smtp.port", envPort.trim());
        if (envUser != null && !envUser.isBlank()) props.setProperty("mail.smtp.username", envUser.trim());
        if (envPass != null && !envPass.isBlank()) props.setProperty("mail.smtp.password", envPass.trim());

        return props;
    }

    private void sendSignUpOtpEmail(String recipientEmail, String otp) throws MessagingException {
        Properties props = loadSmtpConfig();
        String senderEmail = props.getProperty("mail.smtp.username", "").trim();
        String appPassword = props.getProperty("mail.smtp.password", "").trim();

        if (senderEmail.isEmpty() || appPassword.isEmpty()) {
            throw new MessagingException("SMTP credentials not configured in /config/mail.properties or environment variables.");
        }

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(senderEmail, appPassword);
            }
        });

        Message message = new MimeMessage(session);
        message.setFrom(new InternetAddress(senderEmail));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail));
        message.setSubject("Rangoon Vision — Sign Up OTP Verification");
        message.setText(
                "Hello,\n\n" +
                        "Your 6-digit OTP code to verify your email and complete Rangoon Vision sign up is:\n\n" +
                        "OTP Code: " + otp + "\n\n" +
                        "This code is valid for 2 minutes. If you did not request this account, ignore this email.\n\n" +
                        "— Rangoon Vision Smart YBS Portal"
        );

        Transport.send(message);
    }

    private void handleSignIn(ActionEvent event, String email, String password) throws SQLException {
        String role = authenticateAndGetRole(email, password);
        if (role == null) {
            showError("Invalid @gmail.com or password.");
            return;
        }

        String normalizedRole = role.trim().toUpperCase();
        System.out.println("[RVLogin] email=" + email + ", role=" + normalizedRole);

        String targetFxml = switch (normalizedRole) {
            case "ADMIN" -> "/GUI/RVAdminDashboard.fxml";
            case "DRIVER" -> "/GUI/RVDriverDashboard.fxml";
            default -> "/GUI/RVUserDashboard.fxml";
        };

        navigateTo(event, targetFxml,
                "Logged in as " + normalizedRole + ". Create " + targetFxml + " to open this dashboard.");
    }

    private boolean isValidGmail(String email) {
        return email != null && email.matches("^[a-z0-9._%+-]+@gmail\\.com$");
    }

    private boolean emailExists(String email) throws SQLException {
        String sql = "SELECT user_id FROM users WHERE LOWER(TRIM(email)) = ? LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean registerUserAsUserRole(String name, String email, String nrcNo, String phone, String plainPassword) throws SQLException {
        String sql = """
                INSERT INTO users (name, email, nrc_no, phone_number, password, role)
                VALUES (?, ?, ?, ?, ?, 'USER')
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, email.trim().toLowerCase());
            ps.setString(3, nrcNo.isEmpty() ? null : nrcNo);
            ps.setString(4, phone.isEmpty() ? null : phone);
            ps.setString(5, hashSha256(plainPassword));
            return ps.executeUpdate() > 0;
        }
    }

    private String authenticateAndGetRole(String email, String plainPassword) throws SQLException {
        String sql = "SELECT password, role FROM users WHERE LOWER(TRIM(email)) = ? LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                String dbHash = rs.getString("password");
                if (dbHash != null && verifyPassword(plainPassword, dbHash.trim())) {
                    String dbRole = rs.getString("role");
                    return dbRole == null ? "USER" : dbRole.trim();
                }
                return null;
            }
        }
    }

    private boolean verifyPassword(String plainPassword, String storedHash) {
        if (storedHash.contains(":")) {
            String[] parts = storedHash.split(":", 2);
            try {
                byte[] salt = Base64.getDecoder().decode(parts[0]);
                byte[] expected = Base64.getDecoder().decode(parts[1]);

                MessageDigest md = MessageDigest.getInstance("SHA-256");
                md.update(salt);
                byte[] actual = md.digest(plainPassword.getBytes(StandardCharsets.UTF_8));
                return MessageDigest.isEqual(actual, expected);
            } catch (Exception ex) {
                return false;
            }
        }
        return storedHash.equalsIgnoreCase(hashSha256(plainPassword));
    }

    private String hashSha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Error hashing password", e);
        }
    }

    private void navigateTo(ActionEvent event, String fxmlPath, String fallbackMsg) {
        closeOtpConfirmWindow();
        Node source = (event != null && event.getSource() instanceof Node n) ? n : loginRoot;
        visualHelper.smoothSwitchRoot(
                source,
                fxmlPath,
                () -> showSuccess(fallbackMsg),
                () -> showError("Failed to open view: " + fxmlPath)
        );
    }

    private void setVisibleManaged(Node node, boolean show) {
        if (node != null) {
            node.setVisible(show);
            node.setManaged(show);
        }
    }

    private void showError(String msg) {
        lblMessage.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #F87171;");
        lblMessage.setText(msg);
        setVisibleManaged(lblMessage, true);
    }

    private void showSuccess(String msg) {
        lblMessage.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #4ADE80;");
        lblMessage.setText(msg);
        setVisibleManaged(lblMessage, true);
    }

    private void clearMessage() {
        lblMessage.setText("");
        setVisibleManaged(lblMessage, false);
    }
}