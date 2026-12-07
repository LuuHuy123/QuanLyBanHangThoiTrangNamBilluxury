package system;

import GUI.MainFrame;
import GUI.NhanVienPanel;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.Window;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NhanVienST {
    static LoginST session;
    static MainFrame main;
    NhanVienPanel panel;
    String phone,cccd,email,name,key;
    boolean fixtureReady;
    @BeforeAll static void start() throws Exception {
        LoginST.safeDatabase(); session=new LoginST(); session.open();
        main=session.accepted("ST-NV-session","admin","ADMIN","Quản trị viên");
    }
    @AfterAll static void stop() throws Exception {if(session!=null)session.close();}
    static String digits(int n){StringBuilder b=new StringBuilder("0");for(int i=1;i<n;i++)b.append(new Random().nextInt(10));return b.toString();}
    @BeforeEach void setup() throws Exception {
        do {phone=digits(10);} while(SystemUI.count("SELECT (SELECT COUNT(*) FROM NhanVien WHERE soDienThoai=?)+(SELECT COUNT(*) FROM TaiKhoan WHERE tenDangNhap=?)+(SELECT COUNT(*) FROM NhanVienNghiViec WHERE soDienThoai=?)",phone,phone,phone)!=0);
        do {cccd=digits(12);} while(SystemUI.count("SELECT COUNT(*) FROM NhanVien WHERE cccd=?",cccd)!=0);
        email="stnv"+UUID.randomUUID().toString().replace("-","")+"@example.test";name="ST Nhan Vien "+phone;
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM NhanVien WHERE email=?",email));fixtureReady=true;
        SystemUI.click(main,"QUẢN LÝ NHÂN VIÊN");
        panel=LoginST.await(()->LoginST.components(main,NhanVienPanel.class,x->x.isShowing()).stream().findFirst().orElse(null),"employee panel");
        idle();SystemUI.click(panel,"Hiển Thị Tất Cả");idle();SystemUI.click(panel,"Làm Mới Form");SystemUI.settled();
    }
    // Read only worker flags, exclusively to avoid races with SwingWorker refreshes.
    boolean busy(String name) throws Exception {var f=NhanVienPanel.class.getDeclaredField(name);f.setAccessible(true);return f.getBoolean(panel);}
    void idle() throws Exception {SystemUI.settled();LoginST.await(()->!busy("dangTaiNhanVienNen")&&!busy("dangCapNhatLuongNen")?Boolean.TRUE:null,"employee refresh and payroll");}
    @AfterEach void cleanup() throws Exception {
        SystemUI.closeDialogs();if(panel!=null)idle();if(!fixtureReady)return;
        try(Connection c=SystemUI.db()) {
            c.setAutoCommit(false);
            try {
                for(String sql:List.of("DELETE FROM LichLamNhanVien WHERE maNhanVien IN (SELECT maDinhDanh FROM NhanVien WHERE email=?)","DELETE FROM NhanVienNghiViec WHERE email=?","DELETE FROM NhanVien WHERE email=?"))try(PreparedStatement p=SystemUI.bind(c,sql,email)){p.executeUpdate();}
                try(PreparedStatement p=SystemUI.bind(c,"DELETE FROM TaiKhoan WHERE tenDangNhap=? AND email=?",phone,email)){p.executeUpdate();}
                c.commit();
            } catch(Exception e){c.rollback();throw e;}
        }
    }
    List<JTextField> fields(){var f=LoginST.components(panel,JTextField.class,x->x.isShowing());assertEquals(10,f.size(),"Employee fields");return f;}
    List<JComboBox> combos(){var f=LoginST.components(panel,JComboBox.class,x->x.isShowing());assertEquals(2,f.size());return f;}
    void fill(String n,String p,String birth,String mail,String card,String role,String leave) throws Exception {
        LoginST.edt(()->{var f=fields();String[] v={n,p,"Ha Noi",birth,"01/01/2025",mail,card};for(int i=0;i<v.length;i++)f.get(i+1).setText(v[i]);combos().get(1).setSelectedItem(role);f.get(9).setText(leave);return null;});
    }
    void valid() throws Exception {fill(name,phone,"01/01/1995",email,cccd,"Nhân viên bán hàng","0");}
    JTable table() throws Exception{return LoginST.edt(()->SystemUI.only(panel,JTable.class));}
    int row() throws Exception {JTable t=table();return LoginST.edt(()->{for(int i=0;i<t.getRowCount();i++)if(key.equals(String.valueOf(t.getValueAt(i,0))))return i;return -1;});}
    void pick() throws Exception {int i=row();assertTrue(i>=0,"Employee not displayed");SystemUI.select(table(),i);}
    void add(String code) throws Exception {
        valid();SystemUI.click(panel,"Thêm Nhân Viên");SystemUI.dismiss(SystemUI.notice(code,"Thông báo","Thêm nhân viên thành công!"),"OK");
        try(Connection c=SystemUI.db();PreparedStatement p=SystemUI.bind(c,"SELECT maDinhDanh FROM NhanVien WHERE email=? AND soDienThoai=?",email,phone);ResultSet r=p.executeQuery()){assertTrue(r.next());key=r.getString(1);assertFalse(r.next());}
        assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE tenDangNhap=? AND email=? AND vaiTro='STAFF' AND trangThai=1 AND LEN(matKhau)=64",phone,email));
        assertTrue(row()>=0);
    }
    void reject(String code,String msg) throws Exception {
        SystemUI.click(panel,"Thêm Nhân Viên");SystemUI.dismiss(SystemUI.notice(code,"Lỗi nhập liệu",msg),"Đóng");
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM NhanVien WHERE email=?",email));assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE tenDangNhap=?",phone));
    }
    @Test @DisplayName("ST-NV-01 | Add employee and automatic account") void tc01() throws Exception {add("ST-NV-01");LoginST.screenshot(main,"ST-NV-01-table");}
    @Test @DisplayName("ST-NV-02 | Required name") void tc02() throws Exception {valid();LoginST.edt(()->{fields().get(1).setText("");return null;});reject("ST-NV-02","Vui lòng nhập đầy đủ thông tin nhân viên.");}
    @Test @DisplayName("ST-NV-03 | Invalid phone") void tc03() throws Exception {valid();LoginST.edt(()->{fields().get(2).setText("123");return null;});reject("ST-NV-03","Sdt gồm 10 chữ số");}
    @Test @DisplayName("ST-NV-04 | Underage employee") void tc04() throws Exception {valid();LoginST.edt(()->{fields().get(4).setText(java.time.LocalDate.now().minusYears(10).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));return null;});reject("ST-NV-04","Nhân viên phải đủ 18 tuổi.");}
    @Test @DisplayName("ST-NV-05 | Invalid email and negative absence") void tc05() throws Exception {valid();LoginST.edt(()->{fields().get(6).setText("invalid");return null;});reject("ST-NV-05-email","Email không hợp lệ.");valid();LoginST.edt(()->{fields().get(9).setText("-1");return null;});reject("ST-NV-05-absence","Số ca nghỉ phải là số nguyên >= 0.");}
    @Test @DisplayName("ST-NV-06 | Search and edit employee role") void tc06() throws Exception {
        add("ST-NV-06-setup");LoginST.edt(()->{fields().get(0).setText(phone);return null;});SystemUI.click(panel,"Tìm Kiếm");SystemUI.settled();assertEquals(1,LoginST.edt(()->SystemUI.only(panel,JTable.class).getRowCount()));pick();
        fill(name+" Sua",phone,"01/01/1995",email,cccd,"Nhân viên kho","2");SystemUI.click(panel,"Sửa Thông Tin");SystemUI.dismiss(SystemUI.notice("ST-NV-06","Thông báo","Sửa thông tin nhân viên thành công!"),"OK");
        assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhanVien WHERE maDinhDanh=? AND hoTen=? AND chucVu=N'Nhân viên kho' AND soCaNghi=2",key,name+" Sua"));assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE tenDangNhap=? AND vaiTro='WAREHOUSE'",phone));assertTrue(row()>=0);LoginST.screenshot(main,"ST-NV-06-table");
    }
    static JDialog dialogTitle(String title) throws Exception {return LoginST.await(()->{for(Window w:Window.getWindows())if(w instanceof JDialog d && d.isShowing() && title.equals(d.getTitle()))return d;return null;},title);}
    @Test @DisplayName("ST-NV-07 | Save work schedule") void tc07() throws Exception {
        add("ST-NV-07-setup");pick();SystemUI.click(panel,"Chi Tiết Ngày Làm");JDialog d=dialogTitle("Chi tiết ngày làm - "+name);
        LoginST.edt(()->{var boxes=LoginST.components(d,JCheckBox.class,x->x.isShowing());assertEquals(21,boxes.size());for(int i=0;i<3;i++)if(boxes.get(i).isSelected()!=(i==0))boxes.get(i).doClick();return null;});LoginST.screenshot(d,"ST-NV-07-schedule");SystemUI.click(d,"Lưu Lịch Làm");JDialog done=dialogTitle("Thông báo");LoginST.screenshot(done,"ST-NV-07");SystemUI.dismiss(done,"OK");LoginST.await(()->d.isShowing()?null:Boolean.TRUE,"schedule dialog close");
        assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM LichLamNhanVien WHERE maNhanVien=? AND thuLam=N'Thứ 2' AND ca1=1 AND ca2=0 AND ca3=0 AND soGio=5",key));
    }
    @Test @DisplayName("ST-NV-08 | Cancel then resign employee and lock account") void tc08() throws Exception {
        add("ST-NV-08-setup");pick();SystemUI.click(panel,"Xóa Nhân Viên");SystemUI.dismiss(SystemUI.notice("ST-NV-08-cancel","Xác nhận xóa",key),"Hủy");assertTrue(row()>=0);SystemUI.click(panel,"Xóa Nhân Viên");SystemUI.dismiss(SystemUI.notice("ST-NV-08-confirm","Xác nhận xóa",key),"Đồng ý");SystemUI.dismiss(SystemUI.notice("ST-NV-08","Thông báo","Đã cho nhân viên nghỉ việc"),"OK");
        assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhanVien WHERE maDinhDanh=? AND trangThai=N'Đã nghỉ'",key));assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhanVienNghiViec WHERE maDinhDanh=?",key));assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE tenDangNhap=? AND trangThai=0",phone));assertEquals(-1,row());
    }
}
