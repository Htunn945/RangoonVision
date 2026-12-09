package Controller;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.stage.StageStyle;
import javafx.stage.Window;

public final class RVDialogUtil {

    private static final String DEFAULT_BRAND_TITLE = "Rangoon Vision";

    private static final String THEME_PANE_STYLE =
            "-fx-background-color: linear-gradient(to bottom right, #08142C, #050E1F);" +
                    "-fx-border-color: rgba(96, 165, 250, 0.55);" +
                    "-fx-border-width: 1.5;" +
                    "-fx-border-radius: 14;" +
                    "-fx-background-radius: 14;" +
                    "-fx-padding: 14;";

    private static final String THEME_HEADER_STYLE =
            "-fx-background-color: rgba(11, 29, 58, 0.85);" +
                    "-fx-background-radius: 10;" +
                    "-fx-padding: 10 14 10 14;";

    private static final String THEME_CONTENT_STYLE =
            "-fx-text-fill: #E2E8F0;" +
                    "-fx-font-size: 13px;" +
                    "-fx-line-spacing: 3px;";

    private static final String THEME_BUTTON_STYLE =
            "-fx-background-color: linear-gradient(to right, #1D4ED8, #2563EB);" +
                    "-fx-text-fill: #FFFFFF;" +
                    "-fx-font-size: 12.5px;" +
                    "-fx-font-weight: bold;" +
                    "-fx-padding: 7 18 7 18;" +
                    "-fx-background-radius: 8;" +
                    "-fx-border-color: #60A5FA;" +
                    "-fx-border-radius: 8;" +
                    "-fx-cursor: hand;";

    private RVDialogUtil() {
    }

    public static void showError(Window owner, String headerText, String contentText) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(DEFAULT_BRAND_TITLE);
        alert.setHeaderText(headerText);
        alert.setContentText(contentText);
        applyTheme(alert, owner, "#F87171");
        alert.showAndWait();
    }

    public static void showWarning(Window owner, String headerText, String contentText) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(DEFAULT_BRAND_TITLE);
        alert.setHeaderText(headerText);
        alert.setContentText(contentText);
        applyTheme(alert, owner, "#93C5FD");
        alert.showAndWait();
    }

    public static void showInfo(Window owner, String headerText, String contentText) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(DEFAULT_BRAND_TITLE);
        alert.setHeaderText(headerText);
        alert.setContentText(contentText);
        applyTheme(alert, owner, "#60A5FA");
        alert.showAndWait();
    }

    public static void showDuplicateEmailError(Window owner, String email) {
        showError(
                owner,
                "Email Already Registered",
                "The email address \"" + email + "\" is already registered in Rangoon Vision.\n" +
                        "Please sign in with this account or use a different email address."
        );
    }

    public static void showWeakPasswordError(Window owner) {
        showError(
                owner,
                "Password Security Requirements Not Met",
                "Your password must include all of the following:\n" +
                        "• At least 8 characters\n" +
                        "• At least 1 uppercase letter (A-Z)\n" +
                        "• At least 1 lowercase letter (a-z)\n" +
                        "• At least 1 number (0-9)\n" +
                        "• At least 1 special character (@#$%^&+=!*()_-)"
        );
    }

    public static void showPasswordMismatchError(Window owner) {
        showError(
                owner,
                "Password Mismatch",
                "New Password and Confirm New Password do not match.\n" +
                        "Please re-enter both passwords carefully."
        );
    }

    public static void showMissingPasswordError(Window owner) {
        showError(
                owner,
                "Missing Password",
                "Please enter both New Password and Confirm New Password."
        );
    }

    public static void showPasswordUpdatedInfo(Window owner) {
        showInfo(
                owner,
                "Password Updated",
                "Your password has been updated securely.\n" +
                        "You can now sign in with your new password."
        );
    }

    private static void applyTheme(Alert alert, Window owner, String headerColorHex) {
        if (owner != null) {
            alert.initOwner(owner);
        }

        try {
            alert.initStyle(StageStyle.UTILITY);
        } catch (IllegalStateException ignored) {
            // Ignore if dialog stage is already initialized
        }

        DialogPane pane = alert.getDialogPane();
        pane.setStyle(THEME_PANE_STYLE);

        Node headerPanel = pane.lookup(".header-panel");
        if (headerPanel != null) {
            headerPanel.setStyle(THEME_HEADER_STYLE);
        }

        pane.lookupAll(".header-panel .label").forEach(node -> {
            if (node instanceof Label lbl) {
                lbl.setStyle("-fx-text-fill: " + headerColorHex + "; -fx-font-size: 14.5px; -fx-font-weight: bold;");
            }
        });

        pane.lookupAll(".content.label").forEach(node -> {
            if (node instanceof Label lbl) {
                lbl.setStyle(THEME_CONTENT_STYLE);
            }
        });

        for (ButtonType buttonType : alert.getButtonTypes()) {
            Node buttonNode = pane.lookupButton(buttonType);
            if (buttonNode instanceof Button btn) {
                btn.setStyle(THEME_BUTTON_STYLE);
            }
        }
    }
}