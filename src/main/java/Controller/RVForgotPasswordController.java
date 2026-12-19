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
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.io.IOException;
import java.io.InputStream;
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

public class RVForgotPasswordController {

    private static final String PASSWORD_POLICY_REGEX =
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@#$%^&+=!*()_\\-]).{8,}$";
    private static final long OTP_EXPIRY_MS = 2 * 60 * 1000L;

    @FXML private StackPane forgotRoot;
    @FXML private Canvas forgotBgCanvas;
    @FXML private VBox forgotCard;
    @FXML private Button btnBackToLogin;
    @FXML private Circle stepDot;
    @FXML private Label lblStepBadge;
    @FXML private Label lblTitle;
    @FXML private Label lblSubtitle;

    @FXML private VBox boxEmailStep;
    @FXML private TextField txtEmail;
    @FXML private Button btnSendOtp;

    @FXML private VBox boxOtpStep;
    @FXML private TextField txtOtp;
    @FXML private Button btnResendOtp;
    @FXML private Button btnVerifyOtp;

    @FXML private VBox boxResetPasswordStep;
    @FXML private PasswordField txtNewPassword;
    @FXML private TextField txtNewPasswordVisible;
    @FXML private Button btnToggleNewPass;
    @FXML private PasswordField txtConfirmNewPassword;
    @FXML private TextField txtConfirmNewPasswordVisible;
    @FXML private Button btnToggleConfirmNewPass;

    @FXML private Label lblStatus;
    @FXML private Button btnChangePassword;

    private final LoginVisualHelper visualHelper = new LoginVisualHelper();
    private final SecureRandom secureRandom = new SecureRandom();

    private String generatedOtp;
    private String verifiedEmail;
    private long otpGeneratedMillis;

    private boolean isNewPassShown = false;
    private boolean isConfirmNewPassShown = false;

    @FXML
    public void initialize() {
        visualHelper.bindCanvasSize(forgotRoot, forgotBgCanvas);
        visualHelper.startCanvasAnimation(forgotBgCanvas);
        visualHelper.playCardEntrance(forgotCard);
        visualHelper.setupButtonHover(btnSendOtp);
        visualHelper.setupButtonHover(btnResendOtp);
        visualHelper.setupButtonHover(btnVerifyOtp);
        visualHelper.setupButtonHover(btnChangePassword);

        startDotPulse();
        bindPasswordPair(txtNewPassword, txtNewPasswordVisible);
        bindPasswordPair(txtConfirmNewPassword, txtConfirmNewPasswordVisible);
    }

    private void startDotPulse() {
        if (stepDot == null) return;
        FadeTransition blink = new FadeTransition(Duration.millis(950), stepDot);
        blink.setFromValue(0.35);
        blink.setToValue(1.0);
        blink.setInterpolator(Interpolator.EASE_BOTH);
        blink.setAutoReverse(true);
        blink.setCycleCount(Animation.INDEFINITE);
        blink.play();
    }

    private void bindPasswordPair(PasswordField hiddenField, TextField visibleField) {
        hiddenField.textProperty().addListener((obs, oldV, newV) -> {
            if (!visibleField.getText().equals(newV)) visibleField.setText(newV);
        });
        visibleField.textProperty().addListener((obs, oldV, newV) -> {
            if (!hiddenField.getText().equals(newV)) hiddenField.setText(newV);
        });
    }

    @FXML
    private void handleToggleNewPassword(ActionEvent event) {
        isNewPassShown = !isNewPassShown;
        togglePasswordField(txtNewPassword, txtNewPasswordVisible, btnToggleNewPass, isNewPassShown);
    }

    @FXML
    private void handleToggleConfirmNewPassword(ActionEvent event) {
        isConfirmNewPassShown = !isConfirmNewPassShown;
        togglePasswordField(txtConfirmNewPassword, txtConfirmNewPasswordVisible, btnToggleConfirmNewPass, isConfirmNewPassShown);
    }

    private void togglePasswordField(PasswordField hiddenField, TextField visibleField, Button toggleBtn, boolean show) {
        hiddenField.setManaged(!show);
        hiddenField.setVisible(!show);
        visibleField.setManaged(show);
        visibleField.setVisible(show);
        toggleBtn.setText(show ? "🙈" : "👁");
    }

    @FXML
    private void handleSendOtp(ActionEvent event) {
        String email = txtEmail.getText() == null ? "" : txtEmail.getText().trim().toLowerCase();
        if (email.isEmpty()) {
            RVPopup.showOverlay(forgotRoot, "Missing Email",
                    "Please enter your registered email address.", true, null);
            return;
        }
        if (!email.matches("^[A-Za-z0-9+_.-]+@gmail\\.com$")) {
            RVPopup.showOverlay(forgotRoot, "Invalid Email Format",
                    "Please enter a valid email ending with gmail.com\n(Example: name@gmail.com).", true, null);
            return;
        }
        if (!isEmailRegistered(email)) {
            RVPopup.showOverlay(forgotRoot, "Email Not Found",
                    "No registered account found with: " + email, true, null);
            return;
        }

        generatedOtp = String.format("%06d", secureRandom.nextInt(1_000_000));
        otpGeneratedMillis = System.currentTimeMillis();
        verifiedEmail = email;

        setOtpButtonsDisabled(true);
        showStatus("Sending real-time OTP to " + email + "...", "#93C5FD");

        Task<Void> sendMailTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                sendOtpEmail(email, generatedOtp);
                return null;
            }
        };

        sendMailTask.setOnSucceeded(e -> {
            setOtpButtonsDisabled(false);
            lblStepBadge.setText("ACCOUNT RECOVERY • STEP 2 OF 3 (OTP)");
            lblSubtitle.setText("Enter the 6-digit OTP sent to " + email + " (valid for 2 mins).");
            setVisible(boxOtpStep, true);
            visualHelper.animateStepTransition(boxOtpStep);
            txtOtp.clear();
            txtOtp.requestFocus();
            showStatus("OTP sent to " + email + " (valid for 2 mins).", "#60A5FA");
        });

        sendMailTask.setOnFailed(e -> {
            setOtpButtonsDisabled(false);
            Throwable ex = sendMailTask.getException();
            RVPopup.showOverlay(forgotRoot, "Email Send Failed",
                    "Could not send OTP email to " + email + ":\n" +
                            (ex != null ? ex.getMessage() : "SMTP configuration error"), true, null);
        });

        Thread mailThread = new Thread(sendMailTask, "rv-forgot-otp-sender");
        mailThread.setDaemon(true);
        mailThread.start();
    }

    @FXML
    private void handleResendOtp(ActionEvent event) {
        if (verifiedEmail != null && !verifiedEmail.isBlank()) {
            txtEmail.setText(verifiedEmail);
        }
        handleSendOtp(event);
    }

    @FXML
    private void handleVerifyOtp(ActionEvent event) {
        String enteredOtp = txtOtp.getText() == null ? "" : txtOtp.getText().trim();
        if (enteredOtp.isEmpty()) {
            RVPopup.showOverlay(forgotRoot, "Missing OTP",
                    "Please enter the 6-digit OTP code.", true, null);
            return;
        }
        if (generatedOtp == null || System.currentTimeMillis() - otpGeneratedMillis > OTP_EXPIRY_MS) {
            RVPopup.showOverlay(forgotRoot, "OTP Expired",
                    "Your OTP code has expired after 2 minutes. Please click RESEND to get a new OTP.", true, null);
            return;
        }
        if (!enteredOtp.equals(generatedOtp)) {
            RVPopup.showOverlay(forgotRoot, "Invalid OTP",
                    "The OTP code you entered does not match.", true, null);
            return;
        }

        lblStepBadge.setText("ACCOUNT RECOVERY • STEP 3 OF 3 (NEW PASSWORD)");
        lblSubtitle.setText("OTP verified. Set your new password for " + verifiedEmail + ".");
        setVisible(boxEmailStep, false);
        setVisible(boxOtpStep, false);
        setVisible(boxResetPasswordStep, true);
        visualHelper.animateStepTransition(boxResetPasswordStep);
        showStatus("OTP verified! Enter a strong new password below.", "#60A5FA");
    }

    @FXML
    private void handleChangePassword(ActionEvent event) {
        if (verifiedEmail == null || verifiedEmail.isEmpty()) {
            RVPopup.showOverlay(forgotRoot, "Verification Required",
                    "Please verify your email and OTP first.", true, null);
            return;
        }

        String newPass = isNewPassShown ? txtNewPasswordVisible.getText() : txtNewPassword.getText();
        String confirmPass = isConfirmNewPassShown ? txtConfirmNewPasswordVisible.getText() : txtConfirmNewPassword.getText();

        if (newPass == null || newPass.isEmpty() || confirmPass == null || confirmPass.isEmpty()) {
            RVPopup.showOverlay(forgotRoot, "Missing Password",
                    "Please enter both New Password and Confirm New Password.", true, null);
            return;
        }
        if (!newPass.matches(PASSWORD_POLICY_REGEX)) {
            RVPopup.showOverlay(forgotRoot, "Password Security Not Met",
                    "New password must include:\n" +
                            "• At least 8 characters\n" +
                            "• At least 1 uppercase letter (A-Z)\n" +
                            "• At least 1 lowercase letter (a-z)\n" +
                            "• At least 1 number (0-9)\n" +
                            "• At least 1 special character (@#$%^&+=!*()_-)", true, null);
            return;
        }
        if (!newPass.equals(confirmPass)) {
            RVPopup.showOverlay(forgotRoot, "Password Mismatch",
                    "New Password and Confirm New Password do not match.", true, null);
            return;
        }

        if (updatePasswordInDatabase(verifiedEmail, newPass)) {
            RVPopup.showOverlay(forgotRoot, "Password Updated",
                    "Your password has been changed successfully. You can now sign in.",
                    false, this::navigateToLogin);
        }
    }

    @FXML
    private void handleBackToLogin(ActionEvent event) {
        navigateToLogin();
    }

    private void navigateToLogin() {
        setActionButtonsDisabled(true);
        visualHelper.smoothSwitchRoot(
                forgotRoot,
                "/GUI/RVLogin.fxml",
                () -> {
                    setActionButtonsDisabled(false);
                    RVPopup.showOverlay(forgotRoot, "Missing View", "RVLogin.fxml not found.", true, null);
                },
                () -> {
                    setActionButtonsDisabled(false);
                    RVPopup.showOverlay(forgotRoot, "Navigation Error", "Failed to open RVLogin.fxml.", true, null);
                }
        );
    }

    private boolean isEmailRegistered(String email) {
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        String sql = "SELECT user_id FROM users WHERE LOWER(TRIM(email)) = ? LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, cleanEmail);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            RVPopup.showOverlay(forgotRoot, "Database Error",
                    "Unable to query registered user:\n" + e.getMessage(), true, null);
            return false;
        }
    }

    private boolean updatePasswordInDatabase(String email, String plainNewPassword) {
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        String sql = "UPDATE users SET password = ? WHERE LOWER(TRIM(email)) = ?";
        String securedHash = hashPassword(plainNewPassword);

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, securedHash);
            pstmt.setString(2, cleanEmail);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            RVPopup.showOverlay(forgotRoot, "Database Error",
                    "Failed to update password in database:\n" + e.getMessage(), true, null);
            return false;
        }
    }

    private String hashPassword(String plainPassword) {
        try {
            byte[] salt = new byte[16];
            secureRandom.nextBytes(salt);

            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            byte[] hashed = md.digest(plainPassword.getBytes(StandardCharsets.UTF_8));

            return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not supported", e);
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

    private void sendOtpEmail(String recipientEmail, String otp) throws MessagingException {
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
        message.setSubject("Rangoon Vision — Password Reset OTP");
        message.setText(
                "Hello,\n\n" +
                        "Your 6-digit OTP code to reset your Rangoon Vision password is:\n\n" +
                        "OTP Code: " + otp + "\n\n" +
                        "This code is valid for 2 minutes. If you did not request this, please ignore this email.\n\n" +
                        "— Rangoon Vision Smart YBS Portal"
        );

        Transport.send(message);
    }

    private void setOtpButtonsDisabled(boolean disabled) {
        if (btnSendOtp != null) btnSendOtp.setDisable(disabled);
        if (btnResendOtp != null) btnResendOtp.setDisable(disabled);
    }

    private void setActionButtonsDisabled(boolean disabled) {
        if (btnBackToLogin != null) btnBackToLogin.setDisable(disabled);
        if (btnChangePassword != null) btnChangePassword.setDisable(disabled);
    }

    private void setVisible(Node node, boolean visible) {
        node.setManaged(visible);
        node.setVisible(visible);
    }

    private void showStatus(String text, String colorHex) {
        lblStatus.setText(text);
        lblStatus.setStyle("-fx-text-fill: " + colorHex + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        lblStatus.setManaged(true);
        lblStatus.setVisible(true);
    }
}