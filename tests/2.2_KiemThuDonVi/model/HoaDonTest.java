package model;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class HoaDonTest {
    private HoaDon hd;
    @BeforeEach void setUp() { hd = new HoaDon("KH-000001", "NV-000001"); }
    private void add() { hd.themSanPham("SP-000001", "M", 2, 100000); }
    @Test @DisplayName("UT-HD-01 | Hoa don moi")
    void tc01() {
        assertEquals(HoaDon.TRANG_THAI_CHO, hd.getTrangThai()); assertEquals(0, hd.getTongTien(), 0.0001);
    }

    @Test @DisplayName("UT-HD-02 | Them san pham hop le")
    void tc02() {
        add(); assertEquals(2, hd.getTongSoLuongSanPham()); assertEquals(200000, hd.getTongTien(), 0.0001);
    }

    @Test @DisplayName("UT-HD-03 | Them cung ma va size")
    void tc03() {
        add(); hd.themSanPham("SP-000001", "M", 3, 100000); assertEquals(1, hd.getChiTiet().size()); assertEquals(5, hd.getTongSoLuongSanPham()); assertEquals(500000, hd.getTongTien(), 0.0001);
    }

    @Test @DisplayName("UT-HD-04 | Cung ma khac size")
    void tc04() {
        add(); hd.themSanPham("SP-000001", "L", 1, 120000); assertEquals(2, hd.getChiTiet().size()); assertEquals(320000, hd.getTongTien(), 0.0001);
    }

    @Test @DisplayName("UT-HD-05 | So luong bang 0")
    void tc05() {
        assertThrows(IllegalArgumentException.class, () -> hd.themSanPham("SP-000001", "M", 0, 100000)); assertTrue(hd.getChiTiet().isEmpty());
    }

    @Test @DisplayName("UT-HD-06 | So luong am")
    void tc06() {
        assertThrows(IllegalArgumentException.class, () -> hd.themSanPham("SP-000001", "M", -1, 100000));
    }

    @Test @DisplayName("UT-HD-07 | Don gia bang 0")
    void tc07() {
        assertThrows(IllegalArgumentException.class, () -> hd.themSanPham("SP-000001", "M", 1, 0));
    }

    @Test @DisplayName("UT-HD-08 | Don gia am")
    void tc08() {
        assertThrows(IllegalArgumentException.class, () -> hd.themSanPham("SP-000001", "M", 1, -1));
    }

    @Test @DisplayName("UT-HD-09 | Don gia NaN")
    void tc09() {
        assertAll(() -> assertThrows(IllegalArgumentException.class, () -> hd.themSanPham("SP-000001", "M", 1, Double.NaN)), () -> assertTrue(hd.getChiTiet().isEmpty()));
    }

    @Test @DisplayName("UT-HD-10 | Ma san pham rong")
    void tc10() {
        assertThrows(IllegalArgumentException.class, () -> hd.themSanPham("", "M", 1, 100000));
    }

    @Test @DisplayName("UT-HD-11 | Size rong")
    void tc11() {
        assertThrows(IllegalArgumentException.class, () -> hd.themSanPham("SP-000001", "", 1, 100000));
    }

    @Test @DisplayName("UT-HD-12 | Cap nhat so luong")
    void tc12() {
        add(); hd.capNhatSoLuong("SP-000001", "M", 3); assertEquals(300000, hd.getTongTien(), 0.0001);
    }

    @Test @DisplayName("UT-HD-13 | Cap nhat so luong 0")
    void tc13() {
        add(); assertThrows(IllegalArgumentException.class, () -> hd.capNhatSoLuong("SP-000001", "M", 0)); assertEquals(2, hd.getTongSoLuongSanPham());
    }

    @Test @DisplayName("UT-HD-14 | Xoa san pham")
    void tc14() {
        add(); hd.xoaSanPham("SP-000001", "M"); assertTrue(hd.getChiTiet().isEmpty()); assertEquals(0, hd.getTongTien(), 0.0001);
    }

    @Test @DisplayName("UT-HD-15 | Xoa san pham khong co")
    void tc15() {
        assertThrows(IllegalArgumentException.class, () -> hd.xoaSanPham("SP-000001", "M"));
    }

    @Test @DisplayName("UT-HD-16 | Giam gia vuot tong")
    void tc16() {
        add(); assertThrows(IllegalArgumentException.class, () -> hd.setGiamGia(200001));
    }

    @Test @DisplayName("UT-HD-17 | Giam gia am")
    void tc17() {
        add(); assertThrows(IllegalArgumentException.class, () -> hd.setGiamGia(-1));
    }

    @Test @DisplayName("UT-HD-18 | Thanh toan sau giam")
    void tc18() {
        add(); hd.setGiamGia(20001); assertEquals(180000, hd.getThanhToan(), 0.0001);
    }

    @Test @DisplayName("UT-HD-19 | Lam tron tien thanh toan")
    void tc19() {
        assertEquals(2000, HoaDon.lamTronTienThanhToan(1001), 0.0001);
    }

    @Test @DisplayName("UT-HD-20 | Doi diem trong so diem hien co")
    void tc20() {
        add(); hd.tinhDiemDoiTamThoi(30, true); assertEquals(30, hd.getDiemSuDung()); assertEquals(30000, hd.getTienDoiDiem(), 0.0001); assertEquals(170000, hd.getThanhToan(), 0.0001);
    }

    @Test @DisplayName("UT-HD-21 | Doi diem khong vuot tien can tra")
    void tc21() {
        add(); hd.tinhDiemDoiTamThoi(300, true); assertEquals(200, hd.getDiemSuDung()); assertEquals(0, hd.getThanhToan(), 0.0001);
    }

    @Test @DisplayName("UT-HD-22 | Khong dung diem")
    void tc22() {
        add(); hd.tinhDiemDoiTamThoi(30, true); hd.tinhDiemDoiTamThoi(30, false); assertEquals(0, hd.getDiemSuDung()); assertEquals(200000, hd.getThanhToan(), 0.0001);
    }

    @Test @DisplayName("UT-HD-23 | Diem cong theo so san pham")
    void tc23() {
        add(); hd.xacNhanThanhToan(); assertEquals(20, hd.getDiemCongSauThanhToan());
    }

    @Test @DisplayName("UT-HD-24 | Thanh toan hoa don rong")
    void tc24() {
        assertThrows(IllegalStateException.class, () -> hd.xacNhanThanhToan());
    }

    @Test @DisplayName("UT-HD-25 | Xac nhan thanh toan")
    void tc25() {
        add(); hd.xacNhanThanhToan(); assertEquals(HoaDon.TRANG_THAI_DA_THANH, hd.getTrangThai()); assertNotNull(hd.getNgayThanhToan());
    }

    @Test @DisplayName("UT-HD-26 | Thanh toan lap lai")
    void tc26() {
        add(); hd.xacNhanThanhToan(); assertThrows(IllegalStateException.class, () -> hd.xacNhanThanhToan());
    }

    @Test @DisplayName("UT-HD-27 | Them hang sau thanh toan")
    void tc27() {
        add(); hd.xacNhanThanhToan(); assertThrows(IllegalStateException.class, () -> hd.themSanPham("SP-000002", 1, 100000)); assertEquals(2, hd.getTongSoLuongSanPham());
    }

    @Test @DisplayName("UT-HD-28 | Huy hoa don cho")
    void tc28() {
        hd.huyHoaDon(); assertEquals(HoaDon.TRANG_THAI_HUY, hd.getTrangThai());
    }

    @Test @DisplayName("UT-HD-29 | Huy hoa don da thanh toan")
    void tc29() {
        add(); hd.xacNhanThanhToan(); assertThrows(IllegalStateException.class, () -> hd.huyHoaDon()); assertEquals(HoaDon.TRANG_THAI_DA_THANH, hd.getTrangThai());
    }

    @Test @DisplayName("UT-HD-30 | Huy hoa don hai lan")
    void tc30() {
        hd.huyHoaDon(); assertThrows(IllegalStateException.class, () -> hd.huyHoaDon());
    }

}
