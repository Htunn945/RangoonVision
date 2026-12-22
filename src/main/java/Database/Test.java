package Database;


import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

public class Test {

    public static void main(String[] args) {

        try (Connection con = DatabaseConnection.getConnection()) {

            System.out.println("Connected to Aiven Cloud!");

            Statement stmt = con.createStatement();

            ResultSet rs = stmt.executeQuery(
                    "SELECT DATABASE(), VERSION()"
            );

            if (rs.next()) {
                System.out.println("Database: " + rs.getString(1));
                System.out.println("MySQL Version: " + rs.getString(2));
            }

        } catch (Exception e) {
            System.out.println("Connection failed!");
            e.printStackTrace();
        }
    }
}
