package integration;

import model.NhanVien;
import java.sql.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static integration.EmployeeSupplierFixtures.*;

class NhanVienIT {
    private static final String NAME="Nhan vien IT", ADDRESS="Ha Noi", BIRTH="01/01/1995", START="01/01/2020", ROLE="Nhân viên bán hàng";
    private String id, phone, email, cccd;

    @BeforeAll static void guard() throws SQLException { try (Connection c=TestDatabase.open()) {} }
    @BeforeEach void allocate() throws SQLException {
        for (int i=0;i<30;i++) {
            String k="NV-"+digits(6), p="099"+digits(7), e="it.nv."+digits(12)+"@example.com", d="0"+digits(11);
            if (count("SELECT COUNT(*) FROM dbo.NhanVien WHERE maDinhDanh=? OR soDienThoai=? OR email=? OR cccd=?",k,p,e,d)==0
                && count("SELECT COUNT(*) FROM dbo.NhanVienNghiViec WHERE maDinhDanh=? OR email=?",k,e)==0) {
                id=k; phone=p; email=e; cccd=d; return;
            }
        }
        throw new IllegalStateException("No unused employee fixture key");
    }
    @AfterEach void cleanup() throws SQLException {
        if(id==null) return;
        execute("DELETE FROM dbo.NhanVienNghiViec WHERE maDinhDanh=? AND email=? AND cccd=?",id,email,cccd);
        execute("DELETE FROM dbo.NhanVien WHERE maDinhDanh=? AND email=? AND cccd=?",id,email,cccd);
    }
    private NhanVien fixture() { return new NhanVien(id,NAME,phone,ADDRESS,BIRTH,START,email,cccd,ROLE,25000); }
    private void seed() throws SQLException {
        assertEquals(1,execute("INSERT INTO dbo.NhanVien (maDinhDanh,hoTen,soDienThoai,diaChi,ngaySinh,ngayVaoLam,email,cccd,chucVu,luong,trangThai) VALUES (?,?,?,?,?,?,?,?,?,?,?)",id,NAME,phone,ADDRESS,BIRTH,START,email,cccd,ROLE,25000,"Đang làm"));
    }
    private void verify(String name,double wage,String status) throws SQLException {
        row("SELECT hoTen,soDienThoai,diaChi,ngaySinh,ngayVaoLam,email,cccd,chucVu,luong,trangThai FROM dbo.NhanVien WHERE maDinhDanh=?",r->{
            assertEquals(name,r.getString("hoTen")); assertEquals(phone,r.getString("soDienThoai"));
            assertEquals(ADDRESS,r.getString("diaChi")); assertEquals(BIRTH,r.getString("ngaySinh")); assertEquals(START,r.getString("ngayVaoLam"));
            assertEquals(email,r.getString("email")); assertEquals(cccd,r.getString("cccd")); assertEquals(ROLE,r.getString("chucVu"));
            assertEquals(wage,r.getDouble("luong"),0.001); assertEquals(status,r.getString("trangThai"));
        },id);
    }
    private void verifyObject(NhanVien n) {
        assertNotNull(n); assertEquals(id,n.getMaDinhDanh()); assertEquals(NAME,n.getHoTen()); assertEquals(phone,n.getSoDienThoai());
        assertEquals(email,n.getEmail()); assertEquals(cccd,n.getCccd()); assertEquals(BIRTH,n.getNgaySinhText()); assertEquals(START,n.getNgayVaoLamText());
        assertEquals(25000,n.getLuong(),0.001);
    }
    @Test @DisplayName("IT-NV-01 | Insert employee and verify SQL row")
    void insert() throws SQLException { fixture().luuVaoSQL(); verify(NAME,25000,"Đang làm"); }
    @Test @DisplayName("IT-NV-02 | Read employee list from SQL")
    void read() throws SQLException { seed(); verifyObject(NhanVien.docTuSQL().stream().filter(n->id.equals(n.getMaDinhDanh())).findFirst().orElse(null)); }
    @Test @DisplayName("IT-NV-03 | Search employee by unique phone")
    void search() throws SQLException { seed(); var found=NhanVien.timKiemSQL(phone); assertEquals(1,found.size()); verifyObject(found.get(0)); }
    @Test @DisplayName("IT-NV-04 | Update employee and verify wage and absences")
    void update() throws SQLException { seed(); NhanVien n=fixture(); n.setHoTen("Nhan vien IT moi"); n.setLuong(30000); n.setSoCaNghi(2); n.capNhatSQL(); verify("Nhan vien IT moi",30000,"Đang làm"); row("SELECT soCaNghi FROM dbo.NhanVien WHERE maDinhDanh=?",r->assertEquals(2,r.getInt(1)),id); }
    @Test @DisplayName("IT-NV-05 | Reject duplicate employee and preserve original")
    void duplicate() throws SQLException {
        seed(); assertThrows(RuntimeException.class,()->fixture().luuVaoSQL());
        verify(NAME,25000,"Đang làm"); assertEquals(1,count("SELECT COUNT(*) FROM dbo.NhanVien WHERE soDienThoai=? OR email=? OR cccd=?",phone,email,cccd));
    }
    @Test @DisplayName("IT-NV-06 | Retire employee and archive exactly one record")
    void retire() throws SQLException {
        seed(); NhanVien.xoaKhoiSQL(id); verify(NAME,25000,"Đã nghỉ");
        row("SELECT hoTen,email,cccd,ngayNghi FROM dbo.NhanVienNghiViec WHERE maDinhDanh=?",r->{assertEquals(NAME,r.getString(1));assertEquals(email,r.getString(2));assertEquals(cccd,r.getString(3));assertNotNull(r.getTimestamp(4));},id);
        assertFalse(NhanVien.docTuSQL().stream().anyMatch(n->id.equals(n.getMaDinhDanh())));
    }
}
