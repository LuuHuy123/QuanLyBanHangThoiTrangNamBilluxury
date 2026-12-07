package system;

import GUI.MainFrame;
import GUI.KhachHangPanel;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class KhachHangST {
    static LoginST session;
    static MainFrame main;
    KhachHangPanel panel;
    String phone,name,changed;
    @BeforeAll static void start() throws Exception {
        LoginST.safeDatabase(); session=new LoginST(); session.open();
        main=session.accepted("ST-KH-session","admin","ADMIN","Quản trị viên");
    }
    @AfterAll static void stop() throws Exception { if(session!=null) session.close(); }
    @BeforeEach void setup() throws Exception {
        do {phone="09"+String.format(Locale.ROOT,"%08d",new Random().nextInt(100000000));}
        while(SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE soDienThoai=?",phone)!=0);
        name="ST Khach Hang "+UUID.randomUUID().toString().replace("-", ""); changed=name+" Sua";
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE hoTen IN (?,?)",name,changed));
        SystemUI.click(main,"QUẢN LÝ KHÁCH HÀNG");
        panel=LoginST.await(()->LoginST.components(main,KhachHangPanel.class,p->p.isShowing()).stream().findFirst().orElse(null),"customer panel");
        SystemUI.settled(); SystemUI.click(panel,"Làm Mới Form"); SystemUI.settled();
    }
    @AfterEach void cleanup() throws Exception {
        SystemUI.closeDialogs();
        if(name!=null) try(Connection c=SystemUI.db(); PreparedStatement p=SystemUI.bind(c,"DELETE FROM KhachHang WHERE hoTen IN (?,?)",name,changed)) {p.executeUpdate();}
    }
    java.util.List<JTextField> fields(){
        var f=LoginST.components(panel,JTextField.class,t->t.isShowing());
        assertEquals(4,f.size(),"Expected search, name, phone, points"); return f;
    }
    void fill(String n,String p,String pts) throws Exception {
        LoginST.edt(()->{var f=fields();f.get(1).setText(n); f.get(2).setText(p);f.get(3).setText(pts);return null;});
    }
    JTable table() throws Exception {return LoginST.edt(()->SystemUI.only(panel,JTable.class));}
    String id() throws Exception {
        try(Connection c=SystemUI.db(); PreparedStatement p=SystemUI.bind(c,"SELECT maDinhDanh FROM KhachHang WHERE soDienThoai=?",phone);ResultSet r=p.executeQuery()){
            assertTrue(r.next(),"Customer missing from DB");String id=r.getString(1);assertFalse(r.next(),"Duplicate customer");return id;
        }
    }
    void verify(String expected,int pts) throws Exception {
        assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE soDienThoai=? AND hoTen=? AND diemTichLuy=?",phone,expected,pts));
    }
    int row(String id) throws Exception {
        JTable t=table(); return LoginST.edt(()->{for(int i=0;i<t.getRowCount();i++) if(id.equals(String.valueOf(t.getValueAt(i,0))))return i;return -1;});
    }
    void add(String code) throws Exception {
        fill(name,phone,"15"); SystemUI.click(panel,"Thêm Khách Hàng");
        SystemUI.dismiss(SystemUI.notice(code,"Thông báo","Thêm khách hàng thành công!"),"OK"); verify(name,15);
        assertTrue(row(id())>=0,"New customer not displayed");
    }
    void search(String term) throws Exception {
        LoginST.edt(()->{fields().get(0).setText(term);return null;});SystemUI.click(panel,"Tìm Kiếm");SystemUI.settled();
    }
    void reject(String code,String n,String p,String pts,String title,String message,String close) throws Exception {
        fill(n,p,pts);SystemUI.click(panel,"Thêm Khách Hàng");SystemUI.dismiss(SystemUI.notice(code,title,message),close);
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE soDienThoai=? OR hoTen=?",phone,name));
    }
    @Test @DisplayName("ST-KH-01 | Add customer and verify UI and SQL") void tc01() throws Exception {add("ST-KH-01");LoginST.screenshot(main,"ST-KH-01-table");}
    @Test @DisplayName("ST-KH-02 | Missing name") void tc02() throws Exception {reject("ST-KH-02","",phone,"0","Lỗi nhập liệu","Vui lòng nhập đầy đủ thông tin khách hàng.","Đóng");}
    @Test @DisplayName("ST-KH-03 | Invalid phone") void tc03() throws Exception {reject("ST-KH-03",name,phone.substring(1),"0","Lỗi nhập liệu","Sdt gồm 10 chữ số","Đóng");}
    @Test @DisplayName("ST-KH-04 | Negative points") void tc04() throws Exception {reject("ST-KH-04",name,phone,"-1","Lỗi nhập liệu","Điểm tích lũy không được âm.","Đóng");}
    @Test @DisplayName("ST-KH-05 | Duplicate phone") void tc05() throws Exception {
        add("ST-KH-05-setup");fill(changed,phone,"0");SystemUI.click(panel,"Thêm Khách Hàng");
        SystemUI.dismiss(SystemUI.notice("ST-KH-05","Khách hàng đã tồn tại","Số điện thoại đã tồn tại."),"Đã hiểu");
        verify(name,15);assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE soDienThoai=?",phone));
    }
    @Test @DisplayName("ST-KH-06 | Search by phone and reset") void tc06() throws Exception {
        add("ST-KH-06-setup");String key=id();search(phone);assertEquals(1,LoginST.edt(()->tableModelRows()));assertEquals(0,row(key));LoginST.screenshot(main,"ST-KH-06");
        SystemUI.click(panel,"Hiển Thị Tất Cả");SystemUI.settled();assertEquals(SystemUI.count("SELECT COUNT(*) FROM KhachHang"),LoginST.edt(()->tableModelRows()));
    }
    int tableModelRows(){return SystemUI.only(panel,JTable.class).getRowCount();}
    @Test @DisplayName("ST-KH-07 | Edit name and loyalty points") void tc07() throws Exception {
        add("ST-KH-07-setup");String key=id();SystemUI.select(table(),row(key));fill(changed,phone,"40");SystemUI.click(panel,"Sửa Thông Tin");
        SystemUI.dismiss(SystemUI.notice("ST-KH-07","Thông báo","Sửa thông tin khách hàng thành công!"),"OK");verify(changed,40);
        JTable t=table();int i=row(key);assertTrue(i>=0);assertEquals(changed,LoginST.edt(()->String.valueOf(t.getValueAt(i,1))));assertEquals("40",LoginST.edt(()->String.valueOf(t.getValueAt(i,3))));LoginST.screenshot(main,"ST-KH-07-table");
    }
    @Test @DisplayName("ST-KH-08 | Cancel delete then confirm delete") void tc08() throws Exception {
        add("ST-KH-08-setup");String key=id();SystemUI.select(table(),row(key));SystemUI.click(panel,"Xóa Khách Hàng");SystemUI.dismiss(SystemUI.notice("ST-KH-08-cancel","Xác nhận xóa",key),"Hủy");verify(name,15);
        SystemUI.click(panel,"Xóa Khách Hàng");SystemUI.dismiss(SystemUI.notice("ST-KH-08-confirm","Xác nhận xóa",key),"Đồng ý");SystemUI.dismiss(SystemUI.notice("ST-KH-08","Thông báo","Xóa khách hàng thành công!"),"OK");
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE maDinhDanh=?",key));assertEquals(-1,row(key));
    }
}
