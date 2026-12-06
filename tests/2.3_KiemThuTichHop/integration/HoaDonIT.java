package integration;

import model.HoaDon;
import java.sql.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static integration.EmployeeSupplierFixtures.*;

class HoaDonIT {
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
            String kp="098"+digits(7), np="099"+digits(7), email="it.hd."+digits(12)+"@example.com";
            if(count("SELECT COUNT(*) FROM dbo.HoaDon WHERE maHoaDon=?",h)!=0 ||
               count("SELECT COUNT(*) FROM dbo.KhachHang WHERE maDinhDanh=? OR soDienThoai=?",k,kp)!=0 ||
               count("SELECT COUNT(*) FROM dbo.SanPham WHERE maSanPham=?",p)!=0 ||
               count("SELECT COUNT(*) FROM dbo.NhaCungCap WHERE maNCC=? OR soDienThoai=? OR email=?",n,np,email)!=0) continue;
            hd=h; kh=k; sp=p; ncc=n;
            try(Connection c=TestDatabase.open()) {
                c.setAutoCommit(false);
                try {
                    update(c,"INSERT INTO dbo.KhachHang (maDinhDanh,hoTen,soDienThoai,diemTichLuy) VALUES (?,?,?,?)",kh,"Khach hang IT",kp,INITIAL_POINTS);
                    update(c,"INSERT INTO dbo.NhaCungCap (maNCC,tenCongTy,soDienThoai,email,diaChi,nguoiLienHe) VALUES (?,?,?,?,?,?)",ncc,"NCC IT hoa don",np,email,"Ha Noi","Nguyen Van An");
                    update(c,"INSERT INTO dbo.SanPham (maSanPham,tenSanPham,giaNhap,giaBan,soLuongTon,loaiSanPham,thuongHieu,xuatXu,maNCC) VALUES (?,?,?,?,?,?,?,?,?)",sp,"San pham IT hoa don",50000,PRICE,12,"Ao","IT","Viet Nam",ncc);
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
    private void stock(int m,int l) throws SQLException {
        row("SELECT soLuongTon FROM dbo.SanPhamKichCo WHERE maSanPham=? AND kichCo='M'",r->assertEquals(m,r.getInt(1)),sp);
        row("SELECT soLuongTon FROM dbo.SanPhamKichCo WHERE maSanPham=? AND kichCo='L'",r->assertEquals(l,r.getInt(1)),sp);
        row("SELECT soLuongTon FROM dbo.SanPham WHERE maSanPham=?",r->assertEquals(m+l,r.getInt(1)),sp);
    }
    private void points(int expected) throws SQLException {
        row("SELECT diemTichLuy FROM dbo.KhachHang WHERE maDinhDanh=?",r->assertEquals(expected,r.getInt(1)),kh);
    }
    private void header(String state,boolean held,double gross,double net,int used) throws SQLException {
        row("SELECT trangThai,daTruTon,tongTien,thanhToan,diemSuDung,tienDoiDiem,coSuDungDiem FROM dbo.HoaDon WHERE maHoaDon=?",r->{
            assertEquals(state,r.getString(1)); assertEquals(held,r.getBoolean(2)); assertEquals(gross,r.getDouble(3),0.01);
            assertEquals(net,r.getDouble(4),0.01); assertEquals(used,r.getInt(5)); assertEquals(used*1000.0,r.getDouble(6),0.01); assertEquals(used>0,r.getBoolean(7));
        },hd);
    }
    private void detail(String size,int qty) throws SQLException {
        row("SELECT soLuong,donGia FROM dbo.ChiTietHoaDon WHERE maHoaDon=? AND maSanPham=? AND kichCo=?",r->{assertEquals(qty,r.getInt(1));assertEquals(PRICE,r.getDouble(2),0.01);},hd,sp,size);
    }
    private void absent() throws SQLException {
        assertEquals(0,count("SELECT COUNT(*) FROM dbo.HoaDon WHERE maHoaDon=?",hd));
        assertEquals(0,count("SELECT COUNT(*) FROM dbo.ChiTietHoaDon WHERE maHoaDon=?",hd));
    }
    private void returns(int expected) throws SQLException { assertEquals(expected,count("SELECT COUNT(*) FROM dbo.PhieuTraHang WHERE maHoaDon=?",hd)); }
    private void returnOne(boolean restock) throws Exception { HoaDon.traHangMotPhanSQL(hd,sp,"M",1,"IT return",restock); }
    @Test @DisplayName("IT-HD-01 | Save pending invoice, details and reserved stock")
    void savePending() throws Exception {
        saved(3); header(HoaDon.TRANG_THAI_CHO,true,300000,300000,0); detail("M",3); stock(7,2); points(50);
    }
    @Test @DisplayName("IT-HD-02 | Search invoice and load persisted details")
    void search() throws Exception {
        saved(3); HoaDon h=HoaDon.timKiemSQL(hd).stream().filter(x->hd.equals(x.getMaHoaDon())).findFirst().orElseThrow();
        assertEquals(kh,h.getMaKhachHang()); assertEquals(nv,h.getMaNhanVien()); assertEquals(3,h.getTongSoLuongSanPham());
        assertEquals(300000,h.getTongTien(),0.01); assertEquals(HoaDon.TRANG_THAI_CHO,h.getTrangThai()); stock(7,2);
    }
    @Test @DisplayName("IT-HD-03 | Update pending invoice and adjust reserved stock")
    void edit() throws Exception {
        HoaDon h=saved(3); h.capNhatSoLuong(sp,"M",5); h.capNhatSQL();
        header(HoaDon.TRANG_THAI_CHO,true,500000,500000,0); detail("M",5); stock(5,2); points(50);
    }
    @Test @DisplayName("IT-HD-04 | Reject oversized order and roll back header, details and stock")
    void saveRollback() throws Exception {
        HoaDon h=draft(3); h.themSanPham(sp,"L",3,PRICE);
        assertThrows(RuntimeException.class,h::luuVaoSQL); absent(); stock(10,2); points(50);
    }
    @Test @DisplayName("IT-HD-05 | Reject oversized edit and restore original invoice and stock")
    void editRollback() throws Exception {
        HoaDon h=saved(3); h.capNhatSoLuong(sp,"M",11);
        assertThrows(RuntimeException.class,h::capNhatSQL);
        header(HoaDon.TRANG_THAI_CHO,true,300000,300000,0); detail("M",3); stock(7,2); points(50);
    }
    @Test @DisplayName("IT-HD-06 | Pay without points; do not deduct reserved stock twice")
    void payWithoutPoints() throws Exception {
        paid(3,false); header(HoaDon.TRANG_THAI_DA_THANH,true,300000,300000,0); stock(7,2); points(80);
        row("SELECT ngayThanhToan FROM dbo.HoaDon WHERE maHoaDon=?",r->assertNotNull(r.getTimestamp(1),"Payment timestamp"),hd);
    }
    @Test @DisplayName("IT-HD-07 | Pay using points and discount; persist amount and balance")
    void payWithPoints() throws Exception {
        HoaDon h=draft(3); h.setGiamGia(20000); h.luuVaoSQL(); h.xacNhanThanhToanSQL(true);
        header(HoaDon.TRANG_THAI_DA_THANH,true,300000,230000,50); stock(7,2); points(30);
    }
    @Test @DisplayName("IT-HD-08 | Reject repeat payment without changing stock or points")
    void duplicatePay() throws Exception {
        HoaDon h=paid(3,false); assertThrows(Exception.class,()->h.xacNhanThanhToanSQL(false));
        header(HoaDon.TRANG_THAI_DA_THANH,true,300000,300000,0); stock(7,2); points(80);
    }
    @Test @DisplayName("IT-HD-09 | Cancel pending invoice and release reservation")
    void cancel() throws Exception {
        saved(3); HoaDon.huyHoaDonSQL(hd,"IT cancel"); header(HoaDon.TRANG_THAI_HUY,false,300000,300000,0); stock(10,2); points(50);
    }
    @Test @DisplayName("IT-HD-10 | Delete pending invoice and release reservation")
    void deletePending() throws Exception {
        saved(3); HoaDon.xoaKhoiSQL(hd); absent(); stock(10,2); points(50);
    }
    @Test @DisplayName("IT-HD-11 | Reject deletion of paid invoice")
    void deletePaid() throws Exception {
        paid(3,false); assertThrows(RuntimeException.class,()->HoaDon.xoaKhoiSQL(hd));
        header(HoaDon.TRANG_THAI_DA_THANH,true,300000,300000,0); detail("M",3); stock(7,2); points(80);
    }
    @Test @DisplayName("IT-HD-12 | Partial return with restocking and proportional refund")
    void partialReturn() throws Exception {
        paid(3,true); returnOne(true); header(HoaDon.TRANG_THAI_TRA_MOT_PHAN,true,300000,250000,50); stock(8,2); returns(1);
        row("SELECT soLuongTra,tienGocTra,tienHoanTra,congLaiTonKho FROM dbo.PhieuTraHang WHERE maHoaDon=? AND maSanPham=?",r->{assertEquals(1,r.getInt(1));assertEquals(100000,r.getDouble(2),0.01);assertEquals(83333,r.getDouble(3),0.01);assertTrue(r.getBoolean(4));},hd,sp);
        HoaDon.HangTraHang line=HoaDon.layDanhSachHangCoTheTraSQL(hd).stream().filter(x->sp.equals(x.getMaSanPham())).findFirst().orElseThrow();
        assertEquals(2,line.getSoLuongConLai());
    }
    @Test @DisplayName("IT-HD-13 | Reject return exceeding remaining purchased quantity")
    void excessiveReturn() throws Exception {
        paid(3,false); returnOne(true);
        assertThrows(IllegalStateException.class,()->HoaDon.traHangMotPhanSQL(hd,sp,"M",3,"IT excessive",true));
        returns(1); stock(8,2); header(HoaDon.TRANG_THAI_TRA_MOT_PHAN,true,300000,300000,0);
    }
    @Test @DisplayName("IT-HD-14 | Reject returns on an unpaid invoice")
    void unpaidReturn() throws Exception {
        saved(3); assertThrows(IllegalStateException.class,()->returnOne(true)); returns(0); stock(7,2); points(50);
        header(HoaDon.TRANG_THAI_CHO,true,300000,300000,0);
    }
}
