package Controller;

import javafx.scene.Parent;

public class ThemeManager {

    private static boolean alternateTheme = false;

    public static boolean isAlternateTheme() {
        return alternateTheme;
    }

    public static void toggleTheme() {
        alternateTheme = !alternateTheme;
    }

    public static void applyTheme(Parent root) {
        if (root == null) return;
        if (alternateTheme) {
            if (!root.getStyleClass().contains("alt-theme")) {
                root.getStyleClass().add("alt-theme");
            }
        } else {
            root.getStyleClass().remove("alt-theme");
        }
    }
}