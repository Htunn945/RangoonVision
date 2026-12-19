package Controller;

import Database.DatabaseConnection;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.AnchorPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ResourceBundle;

public class UserProfileController implements Initializable {

    @FXML private AnchorPane profileAnchorPane;
    @FXML private ScrollPane profileScrollPane;
    @FXML private ImageView imgProfile;

    @FXML private Label lblHeaderName;
    @FXML private Label lblHeaderEmail;
    @FXML private Label lblUserRole;
    @FXML private Button btnEditProfile;

    @FXML private Label lblUsername;
    @FXML private Label lblEmail;
    @FXML private Label lblPhone;
    @FXML private Label lblJoinedDate;
    @FXML private Button logoutBtn;

    private String currentName = "";
    private String currentEmail = "";
    private String currentPhone = "";
    private String currentRole = "Passenger Account";
    private String currentJoinedDate = "-";
    private String currentAvatarPath = "";

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        if (imgProfile != null) {
            Circle clip = new Circle(38.0, 38.0, 38.0);
            imgProfile.setClip(clip);
        }
        loadProfileFromDatabase();
    }

    public void loadProfileFromDatabase() {
        int userId = SessionManager.getCurrentUserId();
        String sessionUser = SessionManager.getCurrentUsername();

        currentName = (sessionUser == null || sessionUser.isBlank()) ? "User Name" : sessionUser.trim();
        currentEmail = "-";
        currentPhone = "-";
        currentRole = (SessionManager.getCurrentRole() == null || SessionManager.getCurrentRole().isBlank())
                ? "Passenger Account"
                : SessionManager.getCurrentRole().trim();
        currentJoinedDate = "-";
        currentAvatarPath = "";

        if (userId > 0) {
            String sql = "SELECT * FROM users WHERE user_id = ? LIMIT 1";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        currentName = firstNonBlank(getOptionalString(rs, "name"), getOptionalString(rs, "username"), currentName);
                        currentEmail = firstNonBlank(getOptionalString(rs, "email"), "-");
                        currentPhone = firstNonBlank(getOptionalString(rs, "phone"), getOptionalString(rs, "phone_number"), "-");
                        currentRole = firstNonBlank(getOptionalString(rs, "role"), currentRole);
                        currentJoinedDate = firstNonBlank(
                                getOptionalString(rs, "created_at"),
                                getOptionalString(rs, "joined_date"),
                                "-"
                        );
                        currentAvatarPath = firstNonBlank(
                                getOptionalString(rs, "avatar_path"),
                                getOptionalString(rs, "profile_image"),
                                ""
                        );
                        SessionManager.setSession(userId, currentName, currentRole);
                    }
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }

        renderProfileLabels();
    }

    private void renderProfileLabels() {
        if (lblHeaderName != null) lblHeaderName.setText(currentName);
        if (lblUsername != null) lblUsername.setText(currentName);
        if (lblHeaderEmail != null) lblHeaderEmail.setText(currentEmail);
        if (lblEmail != null) lblEmail.setText(currentEmail);
        if (lblPhone != null) lblPhone.setText(currentPhone);
        if (lblUserRole != null) lblUserRole.setText(currentRole);
        if (lblJoinedDate != null) lblJoinedDate.setText(currentJoinedDate);

        if (imgProfile != null) {
            if (currentAvatarPath != null && !currentAvatarPath.isBlank()) {
                File f = new File(currentAvatarPath);
                if (f.exists() && f.isFile()) {
                    imgProfile.setImage(new Image(f.toURI().toString(), 76, 76, false, true));
                    return;
                }
            }
            imgProfile.setImage(null);
        }
    }

    @FXML
    void clickEditProfile(ActionEvent event) {
        Node targetToBlur = profileAnchorPane != null ? profileAnchorPane : profileScrollPane;
        GaussianBlur blurEffect = new GaussianBlur(12);

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/GUI/UserProfileChange.fxml"));
            Parent popupRoot = loader.load();

            UserMainController.applyThemeTo(popupRoot, getClass());

            UserProfileChangeController changeController = loader.getController();
            changeController.setInitialData(
                    SessionManager.getCurrentUserId(),
                    currentName,
                    "-".equals(currentEmail) ? "" : currentEmail,
                    "-".equals(currentPhone) ? "" : currentPhone,
                    currentAvatarPath,
                    this::loadProfileFromDatabase
            );

            Stage popupStage = new Stage();
            popupStage.setTitle("Edit Profile");
            popupStage.initModality(Modality.APPLICATION_MODAL);
            popupStage.initStyle(StageStyle.TRANSPARENT);

            if (event.getSource() instanceof Node sourceNode && sourceNode.getScene() != null) {
                Window ownerWindow = sourceNode.getScene().getWindow();
                popupStage.initOwner(ownerWindow);
            }

            if (targetToBlur != null) {
                targetToBlur.setEffect(blurEffect);
            }

            Scene scene = new Scene(popupRoot);
            scene.setFill(Color.TRANSPARENT);

            String lightUrl = getClass().getResource("/RVModel/desgin.css").toExternalForm();
            String darkUrl = getClass().getResource("/RVModel/desgin2.css").toExternalForm();
            scene.getStylesheets().add(UserMainController.isDarkMode() ? darkUrl : lightUrl);

            popupStage.setScene(scene);
            popupStage.setResizable(false);
            popupStage.showAndWait();
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            if (targetToBlur != null) {
                targetToBlur.setEffect(null);
            }
        }
    }

    @FXML
    void handleLogout(ActionEvent event) {
        SessionManager.clear();
        try {
            URL loginUrl = getClass().getResource("/GUI/RVLogin.fxml");
            if (loginUrl != null && profileAnchorPane != null && profileAnchorPane.getScene() != null) {
                Parent loginRoot = FXMLLoader.load(loginUrl);
                profileAnchorPane.getScene().setRoot(loginRoot);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String getOptionalString(ResultSet rs, String column) {
        try {
            return rs.getString(column);
        } catch (SQLException ignored) {
            return null;
        }
    }

    private String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a.trim();
        return (b == null) ? "" : b.trim();
    }

    private String firstNonBlank(String a, String b, String c) {
        if (a != null && !a.isBlank()) return a.trim();
        if (b != null && !b.isBlank()) return b.trim();
        return (c == null) ? "" : c.trim();
    }
}