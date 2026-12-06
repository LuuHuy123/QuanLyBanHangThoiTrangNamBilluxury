package integration;

import model.KhachHang;
import java.sql.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class KhachHangIT {
    private String id, phone;
    private static final String NAME = "Khach hang IT";
    @BeforeAll static void guard() throws SQLException {
        try (Connection c = TestDatabase.open()) { }
    }
    @BeforeEach void allocate() throws SQLException {
        // Reserve a fresh fixture key and phone in the isolated test database.
        for (int i = 0; i < 30; i++) {
            String candidate = "KH-" + (800000 + new Random().nextInt(200000));
            String number = "099" + String.format(Locale.ROOT, "%07d", new Random().nextInt(10000000));
            try (Connection c = TestDatabase.open(); PreparedStatement p = c.prepareStatement(
                    "SELECT COUNT(*) FROM dbo.KhachHang WHERE maDinhDanh=? OR soDienThoai=?")) {
                p.setString(1, candidate); p.setString(2, number);
                try (ResultSet r = p.executeQuery()) {
                    r.next();
                    if (r.getInt(1) == 0) { id = candidate; phone = number; return; }
                }
            }
        }
        throw new IllegalStateException("Could not allocate an unused test fixture");
    }
    @AfterEach void cleanup() throws SQLException {
        if (id == null || phone == null) return;
        try (Connection c = TestDatabase.open(); PreparedStatement p = c.prepareStatement(
                "DELETE FROM dbo.KhachHang WHERE maDinhDanh=? AND soDienThoai=?")) {
            p.setString(1, id); p.setString(2, phone); p.executeUpdate();
        }
    }
    private KhachHang fixture() { return new KhachHang(id, NAME, phone, 100); }
    private void seed() throws SQLException {
        // Independent SQL fixture, so tests of read/update/delete do not depend on the application's insert.
        try (Connection c = TestDatabase.open(); PreparedStatement p = c.prepareStatement(
                "INSERT INTO dbo.KhachHang (maDinhDanh,hoTen,soDienThoai,diemTichLuy) VALUES (?,?,?,?)")) {
            p.setString(1,id); p.setString(2,NAME); p.setString(3,phone); p.setInt(4,100);
            assertEquals(1,p.executeUpdate());
        }
    }
    private void assertRow(String expectedName, int points) throws SQLException {
        try (Connection c = TestDatabase.open(); PreparedStatement p = c.prepareStatement(
                "SELECT hoTen,soDienThoai,diemTichLuy FROM dbo.KhachHang WHERE maDinhDanh=?")) {
            p.setString(1,id);
            try (ResultSet r = p.executeQuery()) {
                assertTrue(r.next(), "Expected customer row in SQL Server");
                assertEquals(expectedName,r.getString(1));
                assertEquals(phone,r.getString(2));
                assertEquals(points,r.getInt(3));
                assertFalse(r.next());
            }
        }
    }
    private void assertCustomer(KhachHang k) {
        assertNotNull(k);
        assertEquals(id,k.getMaDinhDanh()); assertEquals(NAME,k.getHoTen());
        assertEquals(phone,k.getSoDienThoai()); assertEquals(100,k.getDiemTichLuy());
    }
    @Test @DisplayName("IT-KH-01 | Insert customer and verify SQL row")
    void insert() throws SQLException {
        fixture().luuVaoSQL(); assertRow(NAME,100);
    }
    @Test @DisplayName("IT-KH-02 | Read customer list from SQL")
    void read() throws SQLException {
        seed();
        KhachHang k = KhachHang.docTuSQL().stream().filter(x -> id.equals(x.getMaDinhDanh())).findFirst().orElse(null);
        assertCustomer(k);
    }
    @Test @DisplayName("IT-KH-03 | Find customer by phone")
    void search() throws SQLException {
        seed(); assertCustomer(KhachHang.timTheoSoDienThoaiSQL(phone));
    }
    @Test @DisplayName("IT-KH-04 | Update customer and verify SQL row")
    void update() throws SQLException {
        seed(); KhachHang k = fixture(); k.setHoTen("Khach hang IT moi");
        k.capNhatSQL(); assertRow("Khach hang IT moi",100);
    }
    @Test @DisplayName("IT-KH-05 | Add loyalty points and verify SQL row")
    void points() throws Exception {
        seed(); KhachHang.congDiemTichLuySQL(id,50); assertRow(NAME,150);
    }
    @Test @DisplayName("IT-KH-06 | Delete customer and verify SQL row is absent")
    void delete() throws SQLException {
        seed(); KhachHang.xoaKhoiSQL(id);
        try (Connection c = TestDatabase.open(); PreparedStatement p = c.prepareStatement(
                "SELECT COUNT(*) FROM dbo.KhachHang WHERE maDinhDanh=?")) {
            p.setString(1,id);
            try (ResultSet r = p.executeQuery()) { assertTrue(r.next()); assertEquals(0,r.getInt(1)); }
        }
    }
}
