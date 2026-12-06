package integration;

import database.DBConnection;
import java.sql.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class DBConnectionIT {
    @BeforeAll static void guard() throws SQLException {
        try (Connection c = TestDatabase.open()) { }
    }
    @Test @DisplayName("IT-DB-01 | JDBC connection and SELECT 1")
    void connect() throws SQLException {
        try (Connection c = TestDatabase.open(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT 1")) {
            assertTrue(c.isValid(5));
            assertTrue(r.next());
            assertEquals(1, r.getInt(1));
        }
    }
    @Test @DisplayName("IT-DB-02 | Correct test database")
    void catalog() throws SQLException {
        try (Connection c = TestDatabase.open(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT DB_NAME()")) {
            assertTrue(r.next());
            assertEquals(TestDatabase.NAME, r.getString(1));
            System.out.println("Connected database: " + r.getString(1));
        }
    }
    @Test @DisplayName("IT-DB-03 | Close JDBC connection")
    void close() throws SQLException {
        try (Connection c = TestDatabase.open()) {
            DBConnection.closeConnection(c);
            assertTrue(c.isClosed());
        }
    }
}
