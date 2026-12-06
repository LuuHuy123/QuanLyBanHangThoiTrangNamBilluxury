package integration;

import model.NhaCungCap;
import java.sql.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static integration.EmployeeSupplierFixtures.*;

class NhaCungCapIT {
    private static final String NAME="Nha cung cap IT", ADDRESS="Ha Noi", CONTACT="Nguyen Van An", DESC="Du lieu kiem thu", ACTIVE="Đang hợp tác", STOPPED="Ngừng hợp tác";
    private String id, phone, email;
    @BeforeAll static void guard() throws SQLException { try (Connection c=TestDatabase.open()) {} }
    @BeforeEach void allocate() throws SQLException {
        for(int i=0;i<30;i++) {
            String k="NCC-"+digits(6), p="099"+digits(7), e="it.ncc."+digits(12)+"@example.com";
            if(count("SELECT COUNT(*) FROM dbo.NhaCungCap WHERE maNCC=? OR soDienThoai=? OR email=?",k,p,e)==0) { id=k; phone=p; email=e; return; }
        }
        throw new IllegalStateException("No unused supplier fixture key");
    }
    @AfterEach void cleanup() throws SQLException { if(id!=null) execute("DELETE FROM dbo.NhaCungCap WHERE maNCC=? AND email=? AND soDienThoai=?",id,email,phone); }
    private NhaCungCap fixture() { return new NhaCungCap(id,NAME,phone,email,ADDRESS,CONTACT,DESC); }
    private void seed(String status) throws SQLException {
        assertEquals(1,execute("INSERT INTO dbo.NhaCungCap (maNCC,tenCongTy,soDienThoai,email,diaChi,nguoiLienHe,moTa,trangThai) VALUES (?,?,?,?,?,?,?,?)",id,NAME,phone,email,ADDRESS,CONTACT,DESC,status));
    }
    private void verify(String name,String desc,String status) throws SQLException {
        row("SELECT tenCongTy,soDienThoai,email,diaChi,nguoiLienHe,moTa,trangThai FROM dbo.NhaCungCap WHERE maNCC=?",r->{
            assertEquals(name,r.getString(1)); assertEquals(phone,r.getString(2)); assertEquals(email,r.getString(3)); assertEquals(ADDRESS,r.getString(4));
            assertEquals(CONTACT,r.getString(5)); assertEquals(desc,r.getString(6)); assertEquals(status,r.getString(7));
        },id);
    }
    private void verifyObject(NhaCungCap n) { assertNotNull(n); assertEquals(id,n.getMaNCC()); assertEquals(NAME,n.getTenCongTy()); assertEquals(phone,n.getSoDienThoai()); assertEquals(email,n.getEmail()); assertEquals(ADDRESS,n.getDiaChi()); assertEquals(CONTACT,n.getNguoiLienHe()); assertEquals(DESC,n.getMoTa()); assertEquals(ACTIVE,n.getTrangThai()); }
    @Test @DisplayName("IT-NCC-01 | Insert supplier and verify SQL row")
    void insert() throws SQLException { fixture().luuVaoSQL(); verify(NAME,DESC,ACTIVE); }
    @Test @DisplayName("IT-NCC-02 | Read supplier list from SQL")
    void read() throws SQLException { seed(ACTIVE); verifyObject(NhaCungCap.docTuSQL().stream().filter(n->id.equals(n.getMaNCC())).findFirst().orElse(null)); }
    @Test @DisplayName("IT-NCC-03 | Search supplier by unique email")
    void search() throws SQLException { seed(ACTIVE); var found=NhaCungCap.timKiemSQL(email); assertEquals(1,found.size()); verifyObject(found.get(0)); }
    @Test @DisplayName("IT-NCC-04 | Update supplier and verify SQL row")
    void update() throws SQLException { seed(ACTIVE); NhaCungCap n=fixture(); n.setTenCongTy("Nha cung cap IT moi"); n.setMoTa("Mo ta moi"); n.capNhatSQL(); verify("Nha cung cap IT moi","Mo ta moi",ACTIVE); }
    @Test @DisplayName("IT-NCC-05 | Stop supplier cooperation without deleting row")
    void stop() throws SQLException { seed(ACTIVE); NhaCungCap.xoaKhoiSQL(id); verify(NAME,DESC,STOPPED); }
    @Test @DisplayName("IT-NCC-06 | Resume supplier cooperation")
    void resume() throws SQLException { seed(STOPPED); NhaCungCap.capNhatTrangThaiSQL(id,ACTIVE); verify(NAME,DESC,ACTIVE); }
}
