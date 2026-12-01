
package gui;

import java.sql.Connection;
import java.sql.DriverManager;

public class DBConnection {

    private static final String DEFAULT_HOST = "localhost";
    private static final String DEFAULT_PORT = "3306";
    private static final String DEFAULT_DB = "holiday_booking";
    private static final String DEFAULT_USER = "root";

    public static Connection getConnection() throws Exception {
        String url = getConfig("DB_URL", null);
        if (url == null || url.isEmpty()) {
            String host = getConfig("DB_HOST", DEFAULT_HOST);
            String port = getConfig("DB_PORT", DEFAULT_PORT);
            String dbName = getConfig("DB_NAME", DEFAULT_DB);
            url = "jdbc:mysql://" + host + ":" + port + "/" + dbName +
                  "?allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=UTC";
        }
        String user = getConfig("DB_USER", DEFAULT_USER);
        String password = getConfig("DB_PASSWORD", null);
        if (password == null || password.isEmpty()) {
            throw new IllegalStateException(
                "Database password is not configured. Set the DB_PASSWORD environment variable or -DDB_PASSWORD system property."
            );
        }
        return DriverManager.getConnection(url, user, password);
    }

    private static String getConfig(String key, String defaultValue) {
        String prop = System.getProperty(key);
        if (prop != null && !prop.trim().isEmpty()) {
            return prop.trim();
        }
        String env = System.getenv(key);
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        return defaultValue;
    }
}
