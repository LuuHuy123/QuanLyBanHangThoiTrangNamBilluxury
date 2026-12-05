package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    private static final String SERVER_IP =
            System.getenv().getOrDefault("DB_HOST", "localhost");

    private static final String PORT =
            System.getenv().getOrDefault("DB_PORT", "1434");

    private static final String DATABASE_NAME =
            System.getenv().getOrDefault("DB_NAME", "BiluxuryDB");

    private static final String USER =
            System.getenv().getOrDefault("DB_USER", "sa");

    private static final String PASSWORD =
            System.getenv("DB_PASSWORD");


    private static final String URL =
            "jdbc:sqlserver://" + SERVER_IP + ":" + PORT + ";"
                    + "databaseName=" + DATABASE_NAME + ";"
                    + "encrypt=true;"
                    + "trustServerCertificate=true;"
                    + "loginTimeout=5;";

    public static Connection getConnection() {
        try {
            Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");

            Connection conn = DriverManager.getConnection(URL, USER, PASSWORD);
            return conn;

        } catch (ClassNotFoundException e) {
            System.out.println("Không tìm thấy JDBC Driver SQL Server.");
            System.out.println("Hãy kiểm tra file mssql-jdbc đã được thêm vào project chưa.");
            e.printStackTrace();
            return null;

        } catch (SQLException e) {
            System.out.println("Kết nối SQL Server thất bại.");
            System.out.println("Kiểm tra lại các thông tin sau:");
            System.out.println("- IP máy chủ: " + SERVER_IP);
            System.out.println("- Cổng SQL Server: " + PORT);
            System.out.println("- Tên database: " + DATABASE_NAME);
            System.out.println("- Tài khoản: " + USER);
            System.out.println("- Mật khẩu SQL Server");
            System.out.println("- SQL Server đã Start chưa");
            System.out.println("- Firewall đã mở cổng " + PORT + " chưa");
            e.printStackTrace();
            return null;
        }
    }

    public static void closeConnection(Connection conn) {
        try {
            if (conn != null && !conn.isClosed()) {
                conn.close();
                System.out.println("Đã đóng kết nối SQL Server.");
            }
        } catch (SQLException e) {
            System.out.println("Lỗi khi đóng kết nối SQL Server.");
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        Connection conn = getConnection();

        if (conn != null) {
            System.out.println("Kết nối SQL Server thành công!");
            closeConnection(conn);
        } else {
            System.out.println("Kết nối SQL Server thất bại!");
        }
    }
}