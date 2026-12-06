package integration;

import model.TaiKhoan;
import java.sql.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static integration.EmployeeSupplierFixtures.*;

class TaiKhoanIT {
    private static final String OLD = "FixtureOld!72", NEW = "FixtureNew!83";
    private TaiKhoan tk;
    private boolean created;

    @BeforeAll static void guard() throws SQLException {
        try (Connection c = TestDatabase.open()) { }
    }
    @BeforeEach void setup() throws SQLException {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        tk = new TaiKhoan("it_" + suffix, OLD, "STAFF", "Tai khoan IT", suffix + "@example.com");
        assertEquals(0, count("SELECT COUNT(*) FROM dbo.TaiKhoan WHERE maTaiKhoan=? OR tenDangNhap=?", tk.getMaTaiKhoan(), tk.getTenDangNhap()));
    }
    private void save() { tk.luuVaoSQL(); created = true; }
    @AfterEach void cleanup() throws SQLException {
        if (created) execute("DELETE FROM dbo.TaiKhoan WHERE maTaiKhoan=? AND tenDangNhap=?", tk.getMaTaiKhoan(), tk.getTenDangNhap());
    }
    @Test @DisplayName("IT-TK-01 | Create account and verify persisted hash and role")
    void insert() throws Exception {
        save();
        row("SELECT tenDangNhap,matKhau,vaiTro,hoTen,trangThai FROM dbo.TaiKhoan WHERE maTaiKhoan=?", r -> {
            assertEquals(tk.getTenDangNhap(), r.getString(1));
            assertEquals(TaiKhoan.hashSHA256(OLD), r.getString(2));
            assertFalse(OLD.equals(r.getString(2)));
            assertEquals("STAFF",r.getString(3)); assertEquals("Tai khoan IT",r.getString(4)); assertTrue(r.getBoolean(5));
        },tk.getMaTaiKhoan());
    }
    @Test @DisplayName("IT-TK-02 | Read account list and match SQL fixture")
    void read() throws Exception {
        save();
        TaiKhoan found = TaiKhoan.docTuSQL().stream().filter(t -> tk.getMaTaiKhoan().equals(t.getMaTaiKhoan())).findFirst().orElseThrow();
        assertEquals(tk.getTenDangNhap(),found.getTenDangNhap()); assertEquals(tk.getEmail(),found.getEmail()); assertEquals("STAFF",found.getVaiTro());
    }
    @Test @DisplayName("IT-TK-03 | Authenticate active account and persist last login")
    void login() throws Exception {
        save();
        TaiKhoan found = TaiKhoan.dangNhap(tk.getTenDangNhap(),OLD);
        assertNotNull(found); assertEquals(tk.getMaTaiKhoan(),found.getMaTaiKhoan()); assertTrue(found.isStaff());
        row("SELECT ngayDangNhapCuoi FROM dbo.TaiKhoan WHERE maTaiKhoan=?", r -> {assertNotNull(r.getString(1)); assertFalse(r.getString(1).isBlank());},tk.getMaTaiKhoan());
    }
    @Test @DisplayName("IT-TK-04 | Reject incorrect password without updating last login")
    void wrongPassword() throws Exception {
        save(); assertEquals(null,TaiKhoan.dangNhap(tk.getTenDangNhap(),"WrongFixture!91"));
        row("SELECT ngayDangNhapCuoi FROM dbo.TaiKhoan WHERE maTaiKhoan=?",r->assertEquals(null,r.getString(1)),tk.getMaTaiKhoan());
    }
    @Test @DisplayName("IT-TK-05 | Update account role and disable model login")
    void disable() throws Exception {
        save(); tk.setVaiTro("ACCOUNTANT"); tk.setTrangThai(false); tk.capNhatSQL();
        row("SELECT vaiTro,trangThai FROM dbo.TaiKhoan WHERE maTaiKhoan=?",r->{assertEquals("ACCOUNTANT",r.getString(1)); assertFalse(r.getBoolean(2));},tk.getMaTaiKhoan());
        assertEquals(null,TaiKhoan.dangNhap(tk.getTenDangNhap(),OLD));
    }
    @Test @DisplayName("IT-TK-06 | Reject duplicate username and preserve existing account")
    void duplicate() throws Exception {
        save(); TaiKhoan another = new TaiKhoan(tk.getTenDangNhap(),NEW,"ADMIN","Duplicate IT");
        assertThrows(IllegalArgumentException.class,another::luuVaoSQL);
        assertEquals(1,count("SELECT COUNT(*) FROM dbo.TaiKhoan WHERE tenDangNhap=?",tk.getTenDangNhap()));
        row("SELECT matKhau,vaiTro FROM dbo.TaiKhoan WHERE maTaiKhoan=?",r->{assertEquals(TaiKhoan.hashSHA256(OLD),r.getString(1)); assertEquals("STAFF",r.getString(2));},tk.getMaTaiKhoan());
    }
    @Test @DisplayName("IT-TK-07 | Change password, persist hash and authenticate with new password")
    void changePassword() throws Exception {
        save(); tk.doiMatKhau(OLD,NEW); tk.capNhatMatKhauSQL();
        row("SELECT matKhau FROM dbo.TaiKhoan WHERE maTaiKhoan=?",r->assertEquals(TaiKhoan.hashSHA256(NEW),r.getString(1)),tk.getMaTaiKhoan());
        assertEquals(null,TaiKhoan.dangNhap(tk.getTenDangNhap(),OLD)); assertNotNull(TaiKhoan.dangNhap(tk.getTenDangNhap(),NEW));
    }
    @Test @DisplayName("IT-TK-08 | Delete fixture account and reject subsequent login")
    void delete() throws Exception {
        save(); TaiKhoan.xoaKhoiSQL(tk.getMaTaiKhoan());
        assertEquals(0,count("SELECT COUNT(*) FROM dbo.TaiKhoan WHERE maTaiKhoan=?",tk.getMaTaiKhoan()));
        assertEquals(null,TaiKhoan.dangNhap(tk.getTenDangNhap(),OLD));
    }
}
