package integration;

import database.DBConnection;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;

final class TestDatabase {
    static final String NAME = "BiluxuryDB_Test";
    static void requireTestEnvironment() {
        if (!NAME.equals(System.getenv("DB_NAME"))) {
            throw new IllegalStateException("Set DB_NAME=BiluxuryDB_Test before running integration tests.");
        }
    }
    static Connection open() throws SQLException {
        requireTestEnvironment();
        Connection c = DBConnection.getConnection();
        assertNotNull(c, "DBConnection returned null");
        try {
            assertEquals(NAME, c.getCatalog(), "Unexpected JDBC catalog; stop testing");
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT DB_NAME()")) {
                assertTrue(r.next());
                assertEquals(NAME, r.getString(1), "Unexpected SQL database; stop testing");
            }
            return c;
        } catch (SQLException | RuntimeException | AssertionError e) {
            c.close();
            throw e;
        }
    }
    private TestDatabase() {}
}
