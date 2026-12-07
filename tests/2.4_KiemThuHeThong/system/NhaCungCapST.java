package system;

import GUI.MainFrame;
import GUI.NhaCungCapPanel;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NhaCungCapST {
    static LoginST session;
    static MainFrame main;
    NhaCungCapPanel panel;
    String phone,name,email,key;
    boolean fixtureReady;
    @BeforeAll static void start() throws Exception {LoginST.safeDatabase();session=new LoginST();session.open();main=session.accepted("ST-NCC-session","admin","ADMIN","Quản trị viên");}
    @AfterAll static void stop() throws Exception {if(session!=null)session.close();}
    @BeforeEach void setup() throws Exception {
        do {phone=NhanVienST.digits(10);}while(SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE soDienThoai=?",phone)!=0);
        name="ST NCC "+UUID.randomUUID().toString().replace("-","");email=name.replace(" ","").toLowerCase(Locale.ROOT)+"@example.test";
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE email=? OR tenCongTy IN (?,?)",email,name,name+" Sua"));fixtureReady=true;
        SystemUI.click(main,"QUẢN LÝ NHÀ CUNG CẤP");panel=LoginST.await(()->LoginST.components(main,NhaCungCapPanel.class,x->x.isShowing()).stream().findFirst().orElse(null),"supplier panel");SystemUI.click(panel,"Hiển Thị Tất Cả");SystemUI.settled();SystemUI.click(panel,"Làm Mới Form");SystemUI.settled();
    }
    @AfterEach void cleanup() throws Exception {SystemUI.closeDialogs();if(fixtureReady)try(Connection c=SystemUI.db();PreparedStatement p=SystemUI.bind(c,"DELETE FROM NhaCungCap WHERE email=? AND tenCongTy IN (?,?)",email,name,name+" Sua")){p.executeUpdate();}}
    List<JTextField> fields(){var f=LoginST.components(panel,JTextField.class,x->x.isShowing());assertEquals(7,f.size());return f;}
    void fill(String n,String p,String e) throws Exception {LoginST.edt(()->{var f=fields();String[] v={n,p,e,"Ha Noi","Nguyen Van Test","ST fixture"};for(int i=0;i<v.length;i++)f.get(i+1).setText(v[i]);return null;});}
    JTable table() throws Exception{return LoginST.edt(()->SystemUI.only(panel,JTable.class));}
    int row() throws Exception {JTable t=table();return LoginST.edt(()->{for(int i=0;i<t.getRowCount();i++)if(key.equals(String.valueOf(t.getValueAt(i,0))))return i;return -1;});}
    void pick() throws Exception{int i=row();assertTrue(i>=0);SystemUI.select(table(),i);}
    void add(String code) throws Exception {fill(name,phone,email);SystemUI.click(panel,"Thêm Nhà Cung Cấp");SystemUI.dismiss(SystemUI.notice(code,"Thông báo","Thêm nhà cung cấp thành công!"),"OK");try(Connection c=SystemUI.db();PreparedStatement p=SystemUI.bind(c,"SELECT maNCC FROM NhaCungCap WHERE email=? AND soDienThoai=?",email,phone);ResultSet r=p.executeQuery()){assertTrue(r.next());key=r.getString(1);assertFalse(r.next());}assertTrue(row()>=0);}
    void reject(String code,String n,String p,String e,String msg) throws Exception {fill(n,p,e);SystemUI.click(panel,"Thêm Nhà Cung Cấp");SystemUI.dismiss(SystemUI.notice(code,"Lỗi nhập liệu",msg),"Đóng");assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE soDienThoai=? OR email=? OR tenCongTy=?",phone,email,name));}
    @Test @DisplayName("ST-NCC-01 | Add supplier") void tc01() throws Exception {add("ST-NCC-01");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE maNCC=? AND trangThai=N'Đang hợp tác'",key));LoginST.screenshot(main,"ST-NCC-01-table");}
    @Test @DisplayName("ST-NCC-02 | Missing company name") void tc02() throws Exception {reject("ST-NCC-02","",phone,email,"Vui lòng nhập đầy đủ thông tin nhà cung cấp.");}
    @Test @DisplayName("ST-NCC-03 | Invalid phone and email") void tc03() throws Exception {reject("ST-NCC-03-phone",name,"123",email,"SĐT gồm 10 số");reject("ST-NCC-03-email",name,phone,"invalid","Email không hợp lệ.");}
    @Test @DisplayName("ST-NCC-04 | Duplicate company name") void tc04() throws Exception {add("ST-NCC-04-setup");fill(name.toUpperCase(Locale.ROOT),phone,email);SystemUI.click(panel,"Thêm Nhà Cung Cấp");SystemUI.dismiss(SystemUI.notice("ST-NCC-04","Nhà cung cấp đã tồn tại","NCC đã tồn tại"),"Đã hiểu");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE email=?",email));}
    @Test @DisplayName("ST-NCC-05 | Search and reset") void tc05() throws Exception {add("ST-NCC-05-setup");LoginST.edt(()->{fields().get(0).setText(phone);return null;});SystemUI.click(panel,"Tìm Kiếm");SystemUI.settled();assertEquals(1,LoginST.edt(()->SystemUI.only(panel,JTable.class).getRowCount()));assertEquals(0,row());LoginST.screenshot(main,"ST-NCC-05");SystemUI.click(panel,"Hiển Thị Tất Cả");SystemUI.settled();assertEquals(SystemUI.count("SELECT COUNT(*) FROM NhaCungCap"),LoginST.edt(()->SystemUI.only(panel,JTable.class).getRowCount()));}
    @Test @DisplayName("ST-NCC-06 | Edit supplier") void tc06() throws Exception {add("ST-NCC-06-setup");pick();fill(name+" Sua",phone,email);SystemUI.click(panel,"Sửa Thông Tin");SystemUI.dismiss(SystemUI.notice("ST-NCC-06","Thông báo","Sửa nhà cung cấp thành công!"),"OK");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE maNCC=? AND tenCongTy=?",key,name+" Sua"));assertTrue(row()>=0);LoginST.screenshot(main,"ST-NCC-06-table");}
    @Test @DisplayName("ST-NCC-07 | Stop cooperation and filter status") void tc07() throws Exception {add("ST-NCC-07-setup");pick();SystemUI.click(panel,"Ngừng Hợp Tác");SystemUI.dismiss(SystemUI.notice("ST-NCC-07-cancel","Xác nhận ngừng hợp tác",key),"Hủy");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE maNCC=? AND trangThai=N'Đang hợp tác'",key));SystemUI.click(panel,"Ngừng Hợp Tác");SystemUI.dismiss(SystemUI.notice("ST-NCC-07-confirm","Xác nhận ngừng hợp tác",key),"Đồng ý");SystemUI.dismiss(SystemUI.notice("ST-NCC-07","Thông báo","Đã chuyển nhà cung cấp sang trạng thái ngừng hợp tác!"),"OK");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE maNCC=? AND trangThai=N'Ngừng hợp tác'",key));LoginST.edt(()->{SystemUI.only(panel,JComboBox.class).setSelectedItem("Đang hợp tác");return null;});assertEquals(-1,row());LoginST.edt(()->{SystemUI.only(panel,JComboBox.class).setSelectedItem("Ngừng hợp tác");return null;});assertTrue(row()>=0);LoginST.screenshot(main,"ST-NCC-07-filter");}
    @Test @DisplayName("ST-NCC-08 | Receipt details and empty result") void tc08() throws Exception {add("ST-NCC-08-setup");pick();assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM NhapHang WHERE maNCC=?",key));SystemUI.click(panel,"Chi Tiết Nhập Hàng");JDialog d=NhanVienST.dialogTitle("Lọc chi tiết nhập hàng");LoginST.edt(()->{SystemUI.only(d,JTextField.class).setText("");return null;});SystemUI.click(d,"Xem");JDialog detail=NhanVienST.dialogTitle("Chi tiết nhập hàng nhà cung cấp");LoginST.screenshot(detail,"ST-NCC-08");LoginST.edt(()->{JTable t=SystemUI.only(detail,JTable.class);assertEquals(1,t.getRowCount());assertEquals(key,String.valueOf(t.getValueAt(0,0)));assertTrue(String.valueOf(t.getValueAt(0,3)).contains("Không có dữ liệu nhập hàng"));return null;});SystemUI.dismiss(detail,"Đóng");}
}
