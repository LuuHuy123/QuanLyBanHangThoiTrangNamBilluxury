package integration;

import java.sql.*;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import static org.junit.jupiter.api.Assertions.*;

final class EmployeeSupplierFixtures {
    static String digits(int n) {
        StringBuilder s = new StringBuilder();
        for (int i=0;i<n;i++) s.append(ThreadLocalRandom.current().nextInt(10));
        return s.toString();
    }
    static PreparedStatement bind(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement p = c.prepareStatement(sql);
        try { for (int i=0;i<args.length;i++) p.setObject(i+1,args[i]); return p; }
        catch (SQLException e) { p.close(); throw e; }
    }
    static int execute(String sql, Object... args) throws SQLException {
        try (Connection c=TestDatabase.open(); PreparedStatement p=bind(c,sql,args)) { return p.executeUpdate(); }
    }
    static int count(String sql, Object... args) throws SQLException {
        try (Connection c=TestDatabase.open(); PreparedStatement p=bind(c,sql,args); ResultSet r=p.executeQuery()) {
            assertTrue(r.next()); return r.getInt(1);
        }
    }
    static void row(String sql, RowCheck check, Object... args) throws SQLException {
        try (Connection c=TestDatabase.open(); PreparedStatement p=bind(c,sql,args); ResultSet r=p.executeQuery()) {
            assertTrue(r.next(), "Fixture row not found"); check.check(r); assertFalse(r.next(), "Unexpected duplicate row");
        }
    }
    interface RowCheck { void check(ResultSet r) throws SQLException; }
    private EmployeeSupplierFixtures() {}
}
