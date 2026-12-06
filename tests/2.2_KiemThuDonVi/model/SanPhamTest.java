package model;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class SanPhamTest {
    private SanPham sp;
    @BeforeEach void setUp() { sp = new SanPham(); sp.setGiaNhap(100000); sp.setGiaBan(200000); sp.setSoLuongTon(10); }
    @Test @DisplayName("UT-SP-01 | Ma san pham chuan hoa")
    void tc01() {
        sp.setMaSanPham(" sp-000001 "); assertEquals("SP-000001", sp.getMaSanPham());
    }

    @Test @DisplayName("UT-SP-02 | Ma san pham sai")
    void tc02() {
        assertThrows(IllegalArgumentException.class, () -> sp.setMaSanPham("KH-000001"));
    }

    @Test @DisplayName("UT-SP-03 | Ten san pham rong")
    void tc03() {
        assertThrows(IllegalArgumentException.class, () -> sp.setTenSanPham("  "));
    }

    @Test @DisplayName("UT-SP-04 | Kich co chuan hoa")
    void tc04() {
        sp.setKichCo(" xl "); assertEquals("XL", sp.getKichCo());
    }

    @Test @DisplayName("UT-SP-05 | Kich co mac dinh")
    void tc05() {
        sp.setKichCo(null); assertEquals("M", sp.getKichCo());
    }

    @Test @DisplayName("UT-SP-06 | Kich co vuot 20 ky tu")
    void tc06() {
        assertThrows(IllegalArgumentException.class, () -> sp.setKichCo("A".repeat(21)));
    }

    @Test @DisplayName("UT-SP-07 | Kich co ky tu sai")
    void tc07() {
        assertThrows(IllegalArgumentException.class, () -> sp.setKichCo("M@"));
    }

    @Test @DisplayName("UT-SP-08 | Gia nhap am")
    void tc08() {
        assertThrows(IllegalArgumentException.class, () -> sp.setGiaNhap(-1)); assertEquals(100000, sp.getGiaNhap(), 0.0001);
    }

    @Test @DisplayName("UT-SP-09 | Gia ban bang 0")
    void tc09() {
        sp.setGiaBan(0); assertEquals(0, sp.getGiaBan(), 0.0001);
    }

    @Test @DisplayName("UT-SP-10 | Gia ban am")
    void tc10() {
        assertThrows(IllegalArgumentException.class, () -> sp.setGiaBan(-1)); assertEquals(200000, sp.getGiaBan(), 0.0001);
    }

    @Test @DisplayName("UT-SP-11 | Gia ban NaN")
    void tc11() {
        assertAll(() -> assertThrows(IllegalArgumentException.class, () -> sp.setGiaBan(Double.NaN)), () -> assertEquals(200000, sp.getGiaBan(), 0.0001));
    }

    @Test @DisplayName("UT-SP-12 | Giam gia 0 phan tram")
    void tc12() {
        sp.setGiamGiaBan(0); assertEquals(200000, sp.getGiaBanSauGiam(), 0.0001);
    }

    @Test @DisplayName("UT-SP-13 | Giam gia 100 phan tram")
    void tc13() {
        sp.setGiamGiaBan(100); assertEquals(0, sp.getGiaBanSauGiam(), 0.0001);
    }

    @Test @DisplayName("UT-SP-14 | Giam gia am")
    void tc14() {
        assertThrows(IllegalArgumentException.class, () -> sp.setGiamGiaBan(-1));
    }

    @Test @DisplayName("UT-SP-15 | Giam gia vuot 100")
    void tc15() {
        assertThrows(IllegalArgumentException.class, () -> sp.setGiamGiaBan(101));
    }

    @Test @DisplayName("UT-SP-16 | Gia sau giam va loi nhuan")
    void tc16() {
        sp.setGiamGiaBan(25); assertEquals(150000, sp.getGiaBanSauGiam(), 0.0001); assertEquals(50000, sp.tinhLoiNhuan(), 0.0001);
    }

    @Test @DisplayName("UT-SP-17 | Gia ban tu dong 35 phan tram")
    void tc17() {
        assertEquals(135000, sp.tinhGiaBanTuDong(), 0.0001); sp.apDungGiaBanTuDong(); assertEquals(135000, sp.getGiaBan(), 0.0001);
    }

    @Test @DisplayName("UT-SP-18 | Ton kho am")
    void tc18() {
        assertThrows(IllegalArgumentException.class, () -> sp.setSoLuongTon(-1)); assertEquals(10, sp.getSoLuongTon());
    }

    @Test @DisplayName("UT-SP-19 | Nhap them hop le")
    void tc19() {
        sp.nhapThem(5); assertEquals(15, sp.getSoLuongTon());
    }

    @Test @DisplayName("UT-SP-20 | Nhap them bang 0")
    void tc20() {
        assertThrows(IllegalArgumentException.class, () -> sp.nhapThem(0)); assertEquals(10, sp.getSoLuongTon());
    }

    @Test @DisplayName("UT-SP-21 | Xuat hang hop le")
    void tc21() {
        sp.xuatHang(3); assertEquals(7, sp.getSoLuongTon());
    }

    @Test @DisplayName("UT-SP-22 | Xuat bang ton kho")
    void tc22() {
        sp.xuatHang(10); assertEquals(0, sp.getSoLuongTon()); assertFalse(sp.conHang()); assertEquals("Hết hàng", sp.getTrangThaiHienThi());
    }

    @Test @DisplayName("UT-SP-23 | Xuat vuot ton kho")
    void tc23() {
        assertThrows(IllegalArgumentException.class, () -> sp.xuatHang(11)); assertEquals(10, sp.getSoLuongTon());
    }

    @Test @DisplayName("UT-SP-24 | Xuat bang 0")
    void tc24() {
        assertThrows(IllegalArgumentException.class, () -> sp.xuatHang(0)); assertEquals(10, sp.getSoLuongTon());
    }

    @Test @DisplayName("UT-SP-25 | Nhap gay tran so nguyen")
    void tc25() {
        sp.setSoLuongTon(Integer.MAX_VALUE); assertAll(() -> assertThrows(IllegalArgumentException.class, () -> sp.nhapThem(1)), () -> assertEquals(Integer.MAX_VALUE, sp.getSoLuongTon()));
    }

    @Test @DisplayName("UT-SP-26 | Ngung ban")
    void tc26() {
        sp.setTrangThai("Ngừng bán"); assertEquals("Ngừng bán", sp.getTrangThaiHienThi());
    }

}
