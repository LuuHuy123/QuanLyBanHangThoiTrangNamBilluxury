package model;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

class NhanVienTest {
    private NhanVien nv;

    @BeforeEach
    void setUp() { nv = new NhanVien(); }

    private static String date(LocalDate d) { return d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")); }

    @Test @DisplayName("UT-NV-01 | Tuoi dung 18")
    void tc01() {
        nv.setNgaySinh(date(LocalDate.now().minusYears(18)));
        assertEquals(LocalDate.now().minusYears(18), nv.getNgaySinh());
    }

    @Test @DisplayName("UT-NV-02 | Tuoi duoi 18")
    void tc02() {
        assertThrows(IllegalArgumentException.class, () -> nv.setNgaySinh(date(LocalDate.now().minusYears(18).plusDays(1))));
    }

    @Test @DisplayName("UT-NV-03 | Ngay sinh tuong lai")
    void tc03() {
        assertThrows(IllegalArgumentException.class, () -> nv.setNgaySinh(date(LocalDate.now().plusDays(1))));
    }

    @Test @DisplayName("UT-NV-04 | Ngay sinh null")
    void tc04() {
        assertThrows(IllegalArgumentException.class, () -> nv.setNgaySinh(null));
    }

    @Test @DisplayName("UT-NV-05 | Ngay sinh sai dinh dang")
    void tc05() {
        assertThrows(IllegalArgumentException.class, () -> nv.setNgaySinh("2000-01-01"));
    }

    @Test @DisplayName("UT-NV-06 | Ngay sinh khong ton tai")
    void tc06() {
        assertThrows(IllegalArgumentException.class, () -> nv.setNgaySinh("31/02/2000"));
    }

    @Test @DisplayName("UT-NV-07 | Vao lam dung 18 tuoi")
    void tc07() {
        nv.setNgaySinh("01/01/2000");
        nv.setNgayVaoLam("01/01/2018");
        assertEquals(LocalDate.of(2018,1,1),nv.getNgayVaoLam());
    }

    @Test @DisplayName("UT-NV-08 | Vao lam truoc 18 tuoi")
    void tc08() {
        nv.setNgaySinh("01/01/2000");
        assertThrows(IllegalArgumentException.class, () -> nv.setNgayVaoLam("31/12/2017"));
    }

    @Test @DisplayName("UT-NV-09 | Vao lam trong tuong lai")
    void tc09() {
        assertThrows(IllegalArgumentException.class, () -> nv.setNgayVaoLam(date(LocalDate.now().plusDays(1))));
    }

    @Test @DisplayName("UT-NV-10 | Email chuan hoa")
    void tc10() {
        nv.setEmail("  AN@EXAMPLE.COM  ");
        assertEquals("an@example.com",nv.getEmail());
    }

    @Test @DisplayName("UT-NV-11 | Email sai dinh dang")
    void tc11() {
        assertThrows(IllegalArgumentException.class, () -> nv.setEmail("an.example.com"));
    }

    @Test @DisplayName("UT-NV-12 | Email vuot 150 ky tu")
    void tc12() {
        assertThrows(IllegalArgumentException.class, () -> nv.setEmail("a".repeat(139)+"@example.com"));
    }

    @Test @DisplayName("UT-NV-13 | CCCD hop le")
    void tc13() {
        nv.setCccd(" 012345678901 ");
        assertEquals("012345678901",nv.getCccd());
    }

    @Test @DisplayName("UT-NV-14 | CCCD thieu so")
    void tc14() {
        assertThrows(IllegalArgumentException.class, () -> nv.setCccd("01234567890"));
    }

    @Test @DisplayName("UT-NV-15 | CCCD khong bat dau bang 0")
    void tc15() {
        assertThrows(IllegalArgumentException.class, () -> nv.setCccd("112345678901"));
    }

    @Test @DisplayName("UT-NV-16 | Chuc vu rong")
    void tc16() {
        assertThrows(IllegalArgumentException.class, () -> nv.setChucVu("  "));
    }

    @Test @DisplayName("UT-NV-17 | Luong bang 0")
    void tc17() {
        nv.setLuong(0);
        assertEquals(0.0,nv.getLuong(),0.001);
    }

    @Test @DisplayName("UT-NV-18 | Luong am")
    void tc18() {
        nv.setLuong(1000);
        assertThrows(IllegalArgumentException.class, () -> nv.setLuong(-1));
        assertEquals(1000.0,nv.getLuong(),0.001);
    }

    @Test @DisplayName("UT-NV-19 | Luong NaN")
    void tc19() {
        nv.setLuong(1000);
        assertAll(() -> assertThrows(IllegalArgumentException.class, () -> nv.setLuong(Double.NaN)), () -> assertEquals(1000.0,nv.getLuong(),0.001));
    }

    @Test @DisplayName("UT-NV-20 | So ca nghi bang 0")
    void tc20() {
        nv.setSoCaNghi(0);
        assertEquals(0,nv.getSoCaNghi());
    }

    @Test @DisplayName("UT-NV-21 | So ca nghi am")
    void tc21() {
        assertThrows(IllegalArgumentException.class, () -> nv.setSoCaNghi(-1));
    }

    @Test @DisplayName("UT-NV-22 | Don gia ban hang duoi 1 nam")
    void tc22() {
        assertEquals(30000.0,NhanVien.tinhDonGiaTheoGio("Bán hàng",date(LocalDate.now())),0.001);
    }

    @Test @DisplayName("UT-NV-23 | Don gia kho dung 2 nam")
    void tc23() {
        assertEquals(42000.0,NhanVien.tinhDonGiaTheoGio("Kho",date(LocalDate.now().minusYears(2))),0.001);
    }

    @Test @DisplayName("UT-NV-24 | Don gia ke toan dung 5 nam")
    void tc24() {
        assertEquals(60000.0,NhanVien.tinhDonGiaTheoGio("Kế toán",date(LocalDate.now().minusYears(5))),0.001);
    }
}
