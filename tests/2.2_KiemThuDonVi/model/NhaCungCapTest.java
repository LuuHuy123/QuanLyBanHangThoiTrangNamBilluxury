package model;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class NhaCungCapTest {
    private NhaCungCap ncc;

    @BeforeEach
    void setUp() { ncc = new NhaCungCap(); }

    @Test @DisplayName("UT-NCC-01 | Ma tu dong")
    void tc01() {
        assertTrue(ncc.getMaNCC().matches("NCC-[A-Z0-9]{6}"));
    }

    @Test @DisplayName("UT-NCC-02 | Ma chuan hoa")
    void tc02() {
        ncc.setMaNCC(" ncc-abc123 ");
        assertEquals("NCC-ABC123",ncc.getMaNCC());
    }

    @Test @DisplayName("UT-NCC-03 | Ma sai tien to")
    void tc03() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setMaNCC("NV-ABC123"));
    }

    @Test @DisplayName("UT-NCC-04 | Ma thieu ky tu")
    void tc04() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setMaNCC("NCC-12345"));
    }

    @Test @DisplayName("UT-NCC-05 | Ten cong ty chuan hoa")
    void tc05() {
        ncc.setTenCongTy("  Cong ty A  ");
        assertEquals("Cong ty A",ncc.getTenCongTy());
    }

    @Test @DisplayName("UT-NCC-06 | Ten cong ty rong")
    void tc06() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setTenCongTy("  "));
    }

    @Test @DisplayName("UT-NCC-07 | So dien thoai hop le")
    void tc07() {
        ncc.setSoDienThoai(" 0912345678 ");
        assertEquals("0912345678",ncc.getSoDienThoai());
    }

    @Test @DisplayName("UT-NCC-08 | So dien thoai thieu so")
    void tc08() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setSoDienThoai("091234567"));
    }

    @Test @DisplayName("UT-NCC-09 | So dien thoai sai tien to")
    void tc09() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setSoDienThoai("1912345678"));
    }

    @Test @DisplayName("UT-NCC-10 | Email chuan hoa")
    void tc10() {
        ncc.setEmail("  AN@EXAMPLE.COM ");
        assertEquals("an@example.com",ncc.getEmail());
    }

    @Test @DisplayName("UT-NCC-11 | Email sai dinh dang")
    void tc11() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setEmail("an.example.com"));
    }

    @Test @DisplayName("UT-NCC-12 | Dia chi 200 ky tu")
    void tc12() {
        String s="A".repeat(200);
        ncc.setDiaChi(s);
        assertEquals(s,ncc.getDiaChi());
    }

    @Test @DisplayName("UT-NCC-13 | Dia chi 201 ky tu")
    void tc13() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setDiaChi("A".repeat(201)));
    }

    @Test @DisplayName("UT-NCC-14 | Nguoi lien he hop le")
    void tc14() {
        ncc.setNguoiLienHe("  Nguyễn Văn An  ");
        assertEquals("Nguyễn Văn An",ncc.getNguoiLienHe());
    }

    @Test @DisplayName("UT-NCC-15 | Nguoi lien he chua so")
    void tc15() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setNguoiLienHe("An123"));
    }

    @Test @DisplayName("UT-NCC-16 | Mo ta null")
    void tc16() {
        ncc.setMoTa(null);
        assertEquals("",ncc.getMoTa());
    }

    @Test @DisplayName("UT-NCC-17 | Mo ta 500 ky tu")
    void tc17() {
        String s="A".repeat(500);
        ncc.setMoTa(s);
        assertEquals(s,ncc.getMoTa());
    }

    @Test @DisplayName("UT-NCC-18 | Mo ta 501 ky tu")
    void tc18() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setMoTa("A".repeat(501)));
    }

    @Test @DisplayName("UT-NCC-19 | Trang thai mac dinh va ngung hop tac")
    void tc19() {
        assertEquals("Đang hợp tác",ncc.getTrangThai());
        ncc.setTrangThai(" Ngừng hợp tác ");
        assertEquals("Ngừng hợp tác",ncc.getTrangThai());
        ncc.setTrangThai(null);
        assertEquals("Đang hợp tác",ncc.getTrangThai());
    }

    @Test @DisplayName("UT-NCC-20 | Trang thai khong hop le")
    void tc20() {
        assertThrows(IllegalArgumentException.class, () -> ncc.setTrangThai("Khác"));
        assertEquals("Đang hợp tác",ncc.getTrangThai());
    }
}
