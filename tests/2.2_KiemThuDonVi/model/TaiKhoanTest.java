package model;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class TaiKhoanTest {
    private TaiKhoan tk;
    @BeforeEach void setUp() { tk = new TaiKhoan("test_user", "Abc123", "STAFF", "Test User"); }
    @Test @DisplayName("UT-TK-01 | Ten dang nhap chuan hoa")
    void tc01() {
        tk.setTenDangNhap(" TEST_USER "); assertEquals("test_user", tk.getTenDangNhap());
    }

    @Test @DisplayName("UT-TK-02 | Ten dang nhap 3 ky tu")
    void tc02() {
        assertThrows(IllegalArgumentException.class, () -> tk.setTenDangNhap("abc"));
    }

    @Test @DisplayName("UT-TK-03 | Ten dang nhap 4 ky tu")
    void tc03() {
        tk.setTenDangNhap("abcd"); assertEquals("abcd", tk.getTenDangNhap());
    }

    @Test @DisplayName("UT-TK-04 | Ten dang nhap 30 ky tu")
    void tc04() {
        tk.setTenDangNhap("a".repeat(30)); assertEquals(30, tk.getTenDangNhap().length());
    }

    @Test @DisplayName("UT-TK-05 | Ten dang nhap 31 ky tu")
    void tc05() {
        assertThrows(IllegalArgumentException.class, () -> tk.setTenDangNhap("a".repeat(31)));
    }

    @Test @DisplayName("UT-TK-06 | Ten dang nhap ky tu sai")
    void tc06() {
        assertThrows(IllegalArgumentException.class, () -> tk.setTenDangNhap("ab@cd"));
    }

    @Test @DisplayName("UT-TK-07 | Ten dang nhap null")
    void tc07() {
        assertThrows(IllegalArgumentException.class, () -> tk.setTenDangNhap(null));
    }

    @Test @DisplayName("UT-TK-08 | Mat khau 5 ky tu")
    void tc08() {
        assertThrows(IllegalArgumentException.class, () -> tk.setMatKhauThuan("Ab123"));
    }

    @Test @DisplayName("UT-TK-09 | Mat khau 6 ky tu")
    void tc09() {
        tk.setMatKhauThuan("Abc456"); assertEquals(TaiKhoan.hashSHA256("Abc456"), tk.getMatKhauHash());
    }

    @Test @DisplayName("UT-TK-10 | Mat khau trang")
    void tc10() {
        assertThrows(IllegalArgumentException.class, () -> tk.setMatKhauThuan("      "));
    }

    @Test @DisplayName("UT-TK-11 | SHA256 gia tri tham chieu")
    void tc11() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", TaiKhoan.hashSHA256("abc"));
    }

    @Test @DisplayName("UT-TK-12 | Vai tro admin")
    void tc12() {
        tk.setVaiTro(" quản lý "); assertTrue(tk.isAdmin()); assertFalse(tk.isStaff());
    }

    @Test @DisplayName("UT-TK-13 | Vai tro staff")
    void tc13() {
        tk.setVaiTro("staff"); assertTrue(tk.isStaff()); assertFalse(tk.isAdmin());
    }

    @Test @DisplayName("UT-TK-14 | Vai tro kho")
    void tc14() {
        tk.setVaiTro("kho"); assertTrue(tk.isWarehouse()); assertFalse(tk.isAccountant());
    }

    @Test @DisplayName("UT-TK-15 | Vai tro ke toan")
    void tc15() {
        tk.setVaiTro("kế toán"); assertTrue(tk.isAccountant()); assertFalse(tk.isWarehouse());
    }

    @Test @DisplayName("UT-TK-16 | Vai tro khong hop le")
    void tc16() {
        assertThrows(IllegalArgumentException.class, () -> tk.setVaiTro("GUEST")); assertTrue(tk.isStaff());
    }

    @Test @DisplayName("UT-TK-17 | Email chuan hoa")
    void tc17() {
        tk.setEmail(" TEST@EXAMPLE.COM "); assertEquals("test@example.com", tk.getEmail());
    }

    @Test @DisplayName("UT-TK-18 | Email sai dinh dang")
    void tc18() {
        assertThrows(IllegalArgumentException.class, () -> tk.setEmail("test@"));
    }

    @Test @DisplayName("UT-TK-19 | Doi mat khau hop le")
    void tc19() {
        tk.doiMatKhau("Abc123", "Def456"); assertEquals(TaiKhoan.hashSHA256("Def456"), tk.getMatKhauHash());
    }

    @Test @DisplayName("UT-TK-20 | Doi mat khau cu sai")
    void tc20() {
        assertThrows(IllegalArgumentException.class, () -> tk.doiMatKhau("Wrong1", "Def456")); assertEquals(TaiKhoan.hashSHA256("Abc123"), tk.getMatKhauHash());
    }

    @Test @DisplayName("UT-TK-21 | Mat khau moi trung cu")
    void tc21() {
        assertThrows(IllegalArgumentException.class, () -> tk.doiMatKhau("Abc123", "Abc123"));
    }

    @Test @DisplayName("UT-TK-22 | Mat khau moi qua ngan")
    void tc22() {
        assertThrows(IllegalArgumentException.class, () -> tk.doiMatKhau("Abc123", "Ab123"));
    }

    @Test @DisplayName("UT-TK-23 | Reset mat khau hop le")
    void tc23() {
        tk.resetMatKhau("New123"); assertEquals(TaiKhoan.hashSHA256("New123"), tk.getMatKhauHash());
    }

    @Test @DisplayName("UT-TK-24 | Reset mat khau qua ngan")
    void tc24() {
        assertThrows(IllegalArgumentException.class, () -> tk.resetMatKhau("12345"));
    }

    @Test @DisplayName("UT-TK-25 | Reset mat khau toan khoang trang")
    void tc25() {
        assertAll(() -> assertThrows(IllegalArgumentException.class, () -> tk.resetMatKhau("      ")), () -> assertEquals(TaiKhoan.hashSHA256("Abc123"), tk.getMatKhauHash()));
    }

    @Test @DisplayName("UT-TK-26 | Doi mat khau toan khoang trang")
    void tc26() {
        assertAll(() -> assertThrows(IllegalArgumentException.class, () -> tk.doiMatKhau("Abc123", "      ")), () -> assertEquals(TaiKhoan.hashSHA256("Abc123"), tk.getMatKhauHash()));
    }

}
