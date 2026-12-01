
import gui.DBConnection;
import java.sql.Connection;

public class DBConnectionTest {

    public static void main(String[] args) {
        try (Connection con = DBConnection.getConnection()) {
            System.out.println("Database Connected Successfully!");
            System.out.println("Holiday Booking Database is Ready!");
        } catch (Exception e) {
            System.out.println("Database Connection Failed!");
            e.printStackTrace();
        }
    }
}
