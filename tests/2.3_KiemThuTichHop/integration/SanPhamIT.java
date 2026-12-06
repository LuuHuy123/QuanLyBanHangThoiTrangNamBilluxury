package integration;

import model.SanPham;
import java.sql.*;
import java.util.List;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static integration.EmployeeSupplierFixtures.*;

class SanPhamIT {
    private static final String NAME = "San pham kiem thu IT", ACTIVE = "Đang bán", STOP = "Ngừng bán";
    private String id, supplier, email, phone;

    @BeforeAll static void guard() throws SQLException {
        try (Connection c = TestDatabase.open()) { }
    }
    @BeforeEach void allocate() throws SQLException {
        for (int i=0; i<30; i++) {
            String p="SP-"+digits(6), s="NCC-"+digits(6), e="it.sp."+digits(12)+"@example.com", t="099"+digits(7);
            if (count("SELECT COUNT(*) FROM dbo.SanPham WHERE maSanPham=?", p)==0 &&
                count("SELECT COUNT(*) FROM dbo.NhaCungCap WHERE maNCC=? OR email=? OR soDienThoai=?", s,e,t)==0) {
                id=p; supplier=s; email=e; phone=t; break;
            }
        }
        if(id==null) throw new IllegalStateException("No unused fixture key");
        execute("INSERT INTO dbo.NhaCungCap (maNCC,tenCongTy,soDienThoai,email,diaChi,nguoiLienHe,moTa) VALUES (?,?,?,?,?,?,?)",
                supplier,"NCC kiem thu IT",phone,email,"Ha Noi","Nguyen Van An","Fixture IT");
    }
    @AfterEach void cleanup() throws SQLException {
        if(id==null) return;
        // Only fixture keys; do not touch the existing product or supplier data.
        try(Connection c=TestDatabase.open()) {
            c.setAutoCommit(false);
            try {
                for(String sql : new String[]{
                    "DELETE FROM dbo.NhapHang WHERE maSanPham=? AND maNCC=?",
                    "DELETE FROM dbo.SanPhamKichCo WHERE maSanPham=? AND EXISTS (SELECT 1 FROM dbo.SanPham p WHERE p.maSanPham=SanPhamKichCo.maSanPham AND p.maNCC=?)",
                    "DELETE FROM dbo.SanPham WHERE maSanPham=? AND maNCC=?"}) {
                    try(PreparedStatement p=bind(c,sql,id,supplier)) { p.executeUpdate(); }
                }
                try(PreparedStatement p=bind(c,"DELETE FROM dbo.NhaCungCap WHERE maNCC=? AND email=? AND soDienThoai=?",supplier,email,phone)) { p.executeUpdate(); }
                c.commit();
            } catch(SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
    private SanPham fixture(int stock) {
        return new SanPham(id,NAME,"M","cai",100000,200000,0,stock,"Ao","IT","Viet Nam",supplier,"Fixture IT");
    }
    private SanPham seed(int stock) throws Exception {
        SanPham sp=fixture(stock); sp.luuVaoSQL(); return sp;
    }
    private void verifyStock(int n, String status) throws SQLException {
        row("SELECT soLuongTon, trangThai FROM dbo.SanPhamKichCo WHERE maSanPham=? AND kichCo='M'",r->{assertEquals(n,r.getInt(1)); assertEquals(status,r.getString(2));},id);
        row("SELECT soLuongTon FROM dbo.SanPham WHERE maSanPham=?",r->assertEquals(n,r.getInt(1)),id);
    }
    private SanPham find(List<SanPham> all) {
        return all.stream().filter(p->id.equals(p.getMaSanPham()) && "M".equals(p.getKichCo())).findFirst().orElseThrow();
    }
    private void verifyObject(SanPham p,int n) {
        assertEquals(NAME,p.getTenSanPham()); assertEquals(n,p.getSoLuongTon()); assertEquals(supplier,p.getMaNCC());
        assertEquals(200000,p.getGiaBan(),0.01);
    }
    private void receive(int qty,double price,String name) throws Exception {
        SanPham.nhapHangSQL("12/2026",supplier,"Nguyen Van An",id,name,"M",qty,price);
    }
    private int receipts() throws SQLException { return count("SELECT COUNT(*) FROM dbo.NhapHang WHERE maSanPham=?",id); }
    @Test @DisplayName("IT-SP-01 | Insert product and size; verify both SQL tables")
    void insert() throws Exception {
        fixture(10).luuVaoSQL(); verifyStock(10,ACTIVE);
        row("SELECT tenSanPham,giaNhap,giaBan,maNCC FROM dbo.SanPham WHERE maSanPham=?",r->{assertEquals(NAME,r.getString(1));assertEquals(100000,r.getDouble(2),0.01);assertEquals(200000,r.getDouble(3),0.01);assertEquals(supplier,r.getString(4));},id);
    }
    @Test @DisplayName("IT-SP-02 | Read product list and compare with fixture")
    void read() throws Exception { seed(10); verifyObject(find(SanPham.docTuSQL()),10); }
    @Test @DisplayName("IT-SP-03 | Search product by unique ID")
    void search() throws Exception { seed(10); verifyObject(find(SanPham.timKiemSQL(id)),10); }
    @Test @DisplayName("IT-SP-04 | Update selling price and discount")
    void update() throws Exception {
        SanPham sp=seed(10); sp.setGiaBan(250000); sp.setGiamGiaBan(10); sp.capNhatSQL();
        row("SELECT giaBan,giamGiaBan FROM dbo.SanPham WHERE maSanPham=?",r->{assertEquals(250000,r.getDouble(1),0.01);assertEquals(10,r.getDouble(2),0.01);},id); verifyStock(10,ACTIVE);
    }
    @Test @DisplayName("IT-SP-05 | Update size stock and synchronize total stock")
    void stock() throws Exception { SanPham sp=seed(10); sp.nhapThem(5); sp.capNhatSoLuongSQL(); verifyStock(15,ACTIVE); }
    @Test @DisplayName("IT-SP-06 | Low-stock threshold includes boundary, excludes higher stock")
    void lowStock() throws Exception {
        SanPham sp=seed(5); verifyObject(find(SanPham.timHangSapHetSQL(5)),5);
        sp.nhapThem(1); sp.capNhatSoLuongSQL(); verifyStock(6,ACTIVE);
        assertFalse(SanPham.timHangSapHetSQL(5).stream().anyMatch(p->id.equals(p.getMaSanPham())));
    }
    @Test @DisplayName("IT-SP-07 | Receive stock and verify receipt, supplier and total")
    void receiveStock() throws Exception {
        seed(10); receive(5,120000,NAME); verifyStock(15,ACTIVE);
        row("SELECT maNCC,kichCo,soLuongNhap,giaNhap FROM dbo.NhapHang WHERE maSanPham=?",r->{assertEquals(supplier,r.getString(1));assertEquals("M",r.getString(2));assertEquals(5,r.getInt(3));assertEquals(120000,r.getDouble(4),0.01);},id);
        row("SELECT giaNhap FROM dbo.SanPham WHERE maSanPham=?",r->assertEquals(120000,r.getDouble(1),0.01),id);
    }
    @Test @DisplayName("IT-SP-08 | Reject zero receipt quantity without changing SQL data")
    void rejectZero() throws Exception {
        seed(10); assertThrows(IllegalArgumentException.class,()->receive(0,120000,NAME)); verifyStock(10,ACTIVE); assertEquals(0,receipts());
    }
    @Test @DisplayName("IT-SP-09 | Roll back receipt and product update after SQL stock overflow")
    void rollback() throws Exception {
        seed(Integer.MAX_VALUE);
        assertThrows(SQLException.class,()->receive(1,120000,"IT changed name"));
        verifyStock(Integer.MAX_VALUE,ACTIVE); assertEquals(0,receipts());
        row("SELECT tenSanPham,giaNhap FROM dbo.SanPham WHERE maSanPham=?",r->{assertEquals(NAME,r.getString(1));assertEquals(100000,r.getDouble(2),0.01);},id);
    }
    @Test @DisplayName("IT-SP-10 | Delete product without transaction history")
    void deleteUnused() throws Exception {
        seed(10); SanPham.xoaKhoiSQL(id,"M");
        assertEquals(0,count("SELECT COUNT(*) FROM dbo.SanPham WHERE maSanPham=?",id));
        assertEquals(0,count("SELECT COUNT(*) FROM dbo.SanPhamKichCo WHERE maSanPham=?",id));
    }
    @Test @DisplayName("IT-SP-11 | Stop selling product with transaction history")
    void stopWithHistory() throws Exception {
        seed(10); receive(1,100000,NAME); SanPham.xoaKhoiSQL(id,"M"); verifyStock(0,STOP); assertEquals(1,receipts());
    }
    @Test @DisplayName("IT-SP-12 | Restore selling status without inventing stock")
    void restore() throws Exception {
        seed(10); receive(1,100000,NAME); SanPham.xoaKhoiSQL(id,"M"); verifyStock(0,STOP);
        SanPham.khoiPhucSanPhamSQL(id,"M"); verifyStock(0,ACTIVE); assertEquals(1,receipts());
    }
}
