package Controller;

public class SessionManager {

    private static int currentUserId = -1;
    private static String currentUsername = "UserName";
    private static String currentEmail = "";
    private static String currentRole = "Passenger";

    private SessionManager() {}

    public static void setSession(int userId, String username, String role) {
        setSession(userId, username, currentEmail, role);
    }

    public static void setSession(int userId, String username, String email, String role) {
        currentUserId = userId;
        currentUsername = (username == null || username.isBlank()) ? "UserName" : username.trim();
        currentEmail = (email == null) ? "" : email.trim();
        currentRole = (role == null || role.isBlank()) ? "Passenger" : role.trim();
    }

    public static void clear() {
        currentUserId = -1;
        currentUsername = "UserName";
        currentEmail = "";
        currentRole = "Passenger";
    }

    public static boolean isLoggedIn() {
        return currentUserId > 0;
    }

    public static boolean isDriver() {
        return currentRole != null && currentRole.trim().equalsIgnoreCase("DRIVER");
    }

    public static int getCurrentUserId() {
        return currentUserId;
    }

    public static String getCurrentUsername() {
        return currentUsername;
    }

    public static String getCurrentEmail() {
        return currentEmail;
    }

    public static String getCurrentRole() {
        return currentRole;
    }
}