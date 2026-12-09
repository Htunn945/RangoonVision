package Controller;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EmailNotifier {

    private static final String ADMIN_EMAIL = "kanerthemage@gmail.com";

    private static final ExecutorService MAIL_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "rv-signup-notifier");
        t.setDaemon(true);
        return t;
    });

    private static Properties loadSmtpConfig() {
        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");

        try (InputStream input = EmailNotifier.class.getResourceAsStream("/config/mail.properties")) {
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

    public static void notifyAdminNewUser(String newUserName, String newUserEmail,
                                          String nrcNo, String phoneNumber) {
        MAIL_EXECUTOR.submit(() -> {
            Properties props = loadSmtpConfig();
            String senderEmail = props.getProperty("mail.smtp.username", "").trim();
            String appPassword = props.getProperty("mail.smtp.password", "").trim();

            if (senderEmail.isEmpty() || appPassword.isEmpty()) {
                System.err.println("SMTP credentials not configured in /config/mail.properties or environment variables.");
                return;
            }

            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(senderEmail, appPassword);
                }
            });

            try {
                Message message = new MimeMessage(session);
                message.setFrom(new InternetAddress(senderEmail));
                message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(ADMIN_EMAIL));
                message.setSubject("[Rangoon Vision] New USER Account Registered");

                String body = "New user registered on Rangoon Vision:\n\n"
                        + "Name         : " + newUserName + "\n"
                        + "Email        : " + newUserEmail + "\n"
                        + "NRC No       : " + (nrcNo == null || nrcNo.isBlank() ? "-" : nrcNo) + "\n"
                        + "Phone Number : " + (phoneNumber == null || phoneNumber.isBlank() ? "-" : phoneNumber) + "\n"
                        + "Role         : USER\n";

                message.setText(body);
                Transport.send(message);
            } catch (MessagingException ex) {
                System.err.println("Failed to send admin notification email: " + ex.getMessage());
            }
        });
    }
}