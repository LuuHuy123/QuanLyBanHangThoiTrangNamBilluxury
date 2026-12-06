package integration;

import model.HoaDon;
import java.sql.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static integration.EmployeeSupplierFixtures.*;

class DoanhThuDataIT {
    private String hd, kh, sp, ncc, nv;
    private boolean fixtureReady;
    private static final int INITIAL_STOCK=10, INITIAL_POINTS=50;
    private static final double PRICE=100000;

    @BeforeAll static void guard() throws SQLException {
        try(Connection c=TestDatabase.open()) { }
    }
    @BeforeEach void setup() throws SQLException {
        // Existing employee is only referenced, never modified.
        try(Connection c=TestDatabase.open(); Statement s=c.createStatement();
            ResultSet r=s.executeQuery("SELECT TOP 1 maDinhDanh FROM dbo.NhanVien WHERE trangThai=N'Đang làm' ORDER BY maDinhDanh")) {
            assertTrue(r.next(), "Test database must contain an active employee"); nv=r.getString(1);
        }
        for(int i=0;i<30;i++) {
            String h="HD-"+digits(6), k="KH-"+digits(6), p="SP-"+digits(6), n="NCC-"+digits(6);
            String kp="098"+digits(7), np="099"+digits(7), email="it.dt."+digits(12)+"@example.com";
            if(count("SELECT COUNT(*) FROM dbo.HoaDon WHERE maHoaDon=?",h)!=0 ||
               count("SELECT COUNT(*) FROM dbo.KhachHang WHERE maDinhDanh=? OR soDienThoai=?",k,kp)!=0 ||
               count("SELECT COUNT(*) FROM dbo.SanPham WHERE maSanPham=?",p)!=0 ||
               count("SELECT COUNT(*) FROM dbo.NhaCungCap WHERE maNCC=? OR soDienThoai=? OR email=?",n,np,email)!=0) continue;
            hd=h; kh=k; sp=p; ncc=n;
            try(Connection c=TestDatabase.open()) {
                c.setAutoCommit(false);
                try {
                    update(c,"INSERT INTO dbo.KhachHang (maDinhDanh,hoTen,soDienThoai,diemTichLuy) VALUES (?,?,?,?)",kh,"Khach hang IT",kp,INITIAL_POINTS);
                    update(c,"INSERT INTO dbo.NhaCungCap (maNCC,tenCongTy,soDienThoai,email,diaChi,nguoiLienHe) VALUES (?,?,?,?,?,?)",ncc,"NCC IT doanh thu",np,email,"Ha Noi","Nguyen Van An");
                    update(c,"INSERT INTO dbo.SanPham (maSanPham,tenSanPham,giaNhap,giaBan,soLuongTon,loaiSanPham,thuongHieu,xuatXu,maNCC) VALUES (?,?,?,?,?,?,?,?,?)",sp,"San pham IT doanh thu",50000,PRICE,12,"Ao","IT","Viet Nam",ncc);
                    update(c,"INSERT INTO dbo.SanPhamKichCo (maSanPham,kichCo,soLuongTon) VALUES (?,?,?),(?,?,?)",sp,"M",INITIAL_STOCK,sp,"L",2);
                    c.commit(); fixtureReady=true; return;
                } catch(SQLException | RuntimeException e) { c.rollback(); throw e; }
            }
        }
        throw new IllegalStateException("Unable to allocate unique test fixture");
    }
    private static void update(Connection c,String sql,Object... args) throws SQLException {
        try(PreparedStatement p=bind(c,sql,args)) { p.executeUpdate(); }
    }
    @AfterEach void cleanup() throws SQLException {
        if(!fixtureReady) return;
        // Delete only rows associated with the unique fixture customer and product.
        try(Connection c=TestDatabase.open()) {
            c.setAutoCommit(false);
            try {
                update(c,"DELETE FROM dbo.PhieuTraHang WHERE maHoaDon=? AND EXISTS (SELECT 1 FROM dbo.HoaDon h WHERE h.maHoaDon=PhieuTraHang.maHoaDon AND h.maKhachHang=?)",hd,kh);
                update(c,"DELETE FROM dbo.ChiTietHoaDon WHERE maHoaDon=? AND EXISTS (SELECT 1 FROM dbo.HoaDon h WHERE h.maHoaDon=ChiTietHoaDon.maHoaDon AND h.maKhachHang=?)",hd,kh);
                update(c,"DELETE FROM dbo.HoaDon WHERE maHoaDon=? AND maKhachHang=?",hd,kh);
                update(c,"DELETE FROM dbo.SanPhamKichCo WHERE maSanPham=? AND EXISTS (SELECT 1 FROM dbo.SanPham p WHERE p.maSanPham=SanPhamKichCo.maSanPham AND p.maNCC=?)",sp,ncc);
                update(c,"DELETE FROM dbo.SanPham WHERE maSanPham=? AND maNCC=?",sp,ncc);
                update(c,"DELETE FROM dbo.NhaCungCap WHERE maNCC=?",ncc);
                update(c,"DELETE FROM dbo.KhachHang WHERE maDinhDanh=?",kh);
                c.commit();
            } catch(SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
    private HoaDon draft(int qty) {
        HoaDon h=new HoaDon(kh,nv); h.setMaHoaDon(hd); h.themSanPham(sp,"M",qty,PRICE); return h;
    }
    private HoaDon saved(int qty) { HoaDon h=draft(qty); h.luuVaoSQL(); return h; }
    private HoaDon paid(int qty,boolean usePoints) throws Exception { HoaDon h=saved(qty); h.xacNhanThanhToanSQL(usePoints); return h; }
    private HoaDon loaded() {
        return HoaDon.timKiemSQL(hd).stream().filter(x -> hd.equals(x.getMaHoaDon())).findFirst().orElseThrow();
    }
    private boolean inStatus(String status) {
        return HoaDon.locTheoTrangThaiSQL(status).stream().anyMatch(x -> hd.equals(x.getMaHoaDon()));
    }
    @Test @DisplayName("IT-DT-01 | Load paid invoice amounts and quantities for revenue data")
    void paidAmounts() throws Exception {
        paid(3,false); HoaDon h=loaded();
        assertEquals(HoaDon.TRANG_THAI_DA_THANH,h.getTrangThai());
        assertEquals(300000,h.getTongTien(),0.01); assertEquals(300000,h.getThanhToan(),0.01);
        assertEquals(3,h.getTongSoLuongSanPham());
        row("SELECT tongTien,thanhToan FROM dbo.HoaDon WHERE maHoaDon=?",r->{assertEquals(h.getTongTien(),r.getDouble(1),0.01);assertEquals(h.getThanhToan(),r.getDouble(2),0.01);},hd);
    }
    @Test @DisplayName("IT-DT-02 | Pending and cancelled invoices absent from paid-status data")
    void statusFilter() throws Exception {
        saved(3); assertTrue(inStatus(HoaDon.TRANG_THAI_CHO)); assertFalse(inStatus(HoaDon.TRANG_THAI_DA_THANH)); assertFalse(inStatus(HoaDon.TRANG_THAI_TRA_MOT_PHAN));
        HoaDon.huyHoaDonSQL(hd,"IT revenue cancel"); assertTrue(inStatus(HoaDon.TRANG_THAI_HUY)); assertFalse(inStatus(HoaDon.TRANG_THAI_DA_THANH)); assertFalse(inStatus(HoaDon.TRANG_THAI_TRA_MOT_PHAN));
    }
    @Test @DisplayName("IT-DT-03 | Reload return quantity, gross amount and refund from SQL")
    void returnData() throws Exception {
        paid(3,true); HoaDon.traHangMotPhanSQL(hd,sp,"M",1,"IT revenue return",true);
        HoaDon h=loaded(); assertEquals(HoaDon.TRANG_THAI_TRA_MOT_PHAN,h.getTrangThai());
        assertEquals(2,h.getTongSoLuongSanPhamSauTraHang()); assertEquals(200000,h.getTongTienSauTraHang(),0.01);
        assertEquals(83333,h.getTienHoanTra(),0.01);
        // Revenue uses the unrounded difference, unlike the rounded payment-display helper.
        assertEquals(166667,h.getThanhToan()-h.getTienHoanTra(),0.01);
        row("SELECT soLuongTra,tienHoanTra FROM dbo.PhieuTraHang WHERE maHoaDon=?",r->{assertEquals(1,r.getInt(1)); assertEquals(h.getTienHoanTra(),r.getDouble(2),0.01);},hd);
    }
    @Test @DisplayName("IT-DT-04 | Read payment date used for revenue grouping")
    void paymentDate() throws Exception {
        paid(1,false); HoaDon h=loaded(); assertNotNull(h.getNgayThanhToan());
        row("SELECT CAST(ngayThanhToan AS date) FROM dbo.HoaDon WHERE maHoaDon=?",r->{assertNotNull(r.getDate(1));assertEquals(r.getDate(1).toLocalDate(),h.getNgayThanhToan().toLocalDate());},hd);
    }
}
