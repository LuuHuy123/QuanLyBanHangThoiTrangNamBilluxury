package system;

import GUI.MainFrame;
import GUI.SanPhamPanel;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.Window;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** System tests use visible Swing controls for the business action, SQL for isolated fixtures and assertions. */
class SanPhamST {
    static LoginST session;
    static MainFrame main;
    SanPhamPanel panel;
    String supplier, name, changed, key;
    boolean fixtureReady;
    @BeforeAll static void start() throws Exception {
        LoginST.safeDatabase(); session=new LoginST(); session.open();
        main=session.accepted("ST-SP-session","admin","ADMIN","Quản trị viên");
    }
    @AfterAll static void stop() throws Exception {if(session!=null)session.close();}
    @BeforeEach void setup() throws Exception {
        String token=UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
        supplier="STN"+token.substring(0,16); name="ST SP "+token; changed=name+" Sua";
        String phone; do {phone=NhanVienST.digits(10);} while(SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE soDienThoai=?",phone)!=0);
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE maNCC=?",supplier));
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE tenSanPham IN (?,?)",name,changed));
        try(Connection c=SystemUI.db(); PreparedStatement p=SystemUI.bind(c,"INSERT INTO NhaCungCap(maNCC,tenCongTy,soDienThoai,email,diaChi,nguoiLienHe,trangThai) VALUES(?,?,?,?,?,?,N'Đang hợp tác')",supplier,"ST NCC "+token,phone,token.toLowerCase(Locale.ROOT)+"@example.test","Ha Noi","Test Contact")){assertEquals(1,p.executeUpdate());}
        fixtureReady=true;
        SystemUI.click(main,"QUẢN LÝ SẢN PHẨM");
        panel=LoginST.await(()->LoginST.components(main,SanPhamPanel.class,x->x.isShowing()).stream().findFirst().orElse(null),"product panel");
        SystemUI.click(panel,"Hiển Thị Tất Cả"); SystemUI.settled();
        SystemUI.click(panel,"Làm Mới Form");SystemUI.settled();
    }
    @AfterEach void cleanup() throws Exception {
        SystemUI.closeDialogs();
        if(!fixtureReady)return;
        try(Connection c=SystemUI.db()) {
            c.setAutoCommit(false);
            try {
                String sub="SELECT maSanPham FROM SanPham WHERE maNCC=? AND tenSanPham IN (?,?)";
                for(String sql:List.of("DELETE FROM NhapHang WHERE maSanPham IN ("+sub+")", "DELETE FROM SanPhamKichCo WHERE maSanPham IN ("+sub+")", "DELETE FROM SanPham WHERE maNCC=? AND tenSanPham IN (?,?)")){
                    try(PreparedStatement p=SystemUI.bind(c,sql,supplier,name,changed)){p.executeUpdate();}
                }
                try(PreparedStatement p=SystemUI.bind(c,"DELETE FROM NhaCungCap WHERE maNCC=?",supplier)){p.executeUpdate();}
                c.commit();
            }catch(Exception e){c.rollback();throw e;}
        }
    }
    List<JTextField> fields(){var f=LoginST.components(panel,JTextField.class,x->x.isShowing());assertEquals(12,f.size(),"Search and 11 product fields");return f;}
    void fill(String n,String size,String price,String discount) throws Exception {
        LoginST.edt(()->{var f=fields();f.get(1).setText(n);f.get(2).setText(size);f.get(3).setText("cái");f.get(5).setText(price);f.get(7).setText("Ao");f.get(8).setText("ST Brand");f.get(9).setText("Viet Nam");f.get(10).setText(supplier);f.get(11).setText(discount);return null;});
    }
    JTable table() throws Exception{return LoginST.edt(()->SystemUI.only(panel,JTable.class));}
    int row(String size) throws Exception {JTable t=table();return LoginST.edt(()->{for(int i=0;i<t.getRowCount();i++)if(key.equals(String.valueOf(t.getValueAt(i,0)))&&size.equals(String.valueOf(t.getValueAt(i,2))))return i;return -1;});}
    void pick(String size) throws Exception {int i=row(size);assertTrue(i>=0,"Missing product size "+size);SystemUI.select(table(),i);}
    int stock(String size) throws Exception {try(Connection c=SystemUI.db();PreparedStatement p=SystemUI.bind(c,"SELECT soLuongTon FROM SanPhamKichCo WHERE maSanPham=? AND kichCo=?",key,size);ResultSet r=p.executeQuery()){assertTrue(r.next(),"Missing size "+size);return r.getInt(1);}}
    int receipts() throws Exception{return SystemUI.count("SELECT COUNT(*) FROM NhapHang WHERE maSanPham=?",key);}
    void total(int n) throws Exception{assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maSanPham=? AND soLuongTon=?",key,n));}
    void visibleStock(String size,int n) throws Exception {JTable t=table();int i=row(size);assertTrue(i>=0);assertEquals(String.valueOf(n),LoginST.edt(()->String.valueOf(t.getValueAt(i,6))));}
    void add(String code) throws Exception {
        fill(name,"M","200000","10");SystemUI.click(panel,"Thêm Sản Phẩm");
        SystemUI.dismiss(SystemUI.notice(code,"Thông báo","Thêm sản phẩm thành công!"),"OK");
        try(Connection c=SystemUI.db();PreparedStatement p=SystemUI.bind(c,"SELECT maSanPham FROM SanPham WHERE maNCC=? AND tenSanPham=?",supplier,name);ResultSet r=p.executeQuery()){assertTrue(r.next());key=r.getString(1);assertFalse(r.next());}
        assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maSanPham=? AND giaBan=200000 AND giamGiaBan=10 AND giaNhap=0",key));
        assertEquals(0,stock("M"));total(0);visibleStock("M",0);
    }
    void reject(String code,String n,String size,String price,String discount,String message) throws Exception {
        fill(n,size,price,discount);SystemUI.click(panel,"Thêm Sản Phẩm");SystemUI.dismiss(SystemUI.notice(code,"Lỗi nhập liệu",message),"Đóng");assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maNCC=?",supplier));
    }
    JDialog response(JDialog excluded,String code) throws Exception {
        JDialog d=LoginST.await(()->{for(Window w:Window.getWindows())if(w instanceof JDialog x && x!=excluded && x.isShowing())return x;return null;},"response to "+code);
        LoginST.screenshot(d,code);return d;
    }
    String message(JDialog d) throws Exception{return LoginST.edt(()->String.join(" ",LoginST.components(d,JLabel.class,x->x.isShowing()).stream().map(JLabel::getText).filter(Objects::nonNull).toList()));}
    void checkNotice(JDialog d,String title,String msg,String close) throws Exception {
        assertEquals(title,LoginST.edt(d::getTitle),"Actual dialog: "+message(d));assertTrue(message(d).contains(msg),"Actual dialog: "+message(d));SystemUI.dismiss(d,close);
    }
    JDialog receipt(String size,String qty,String price,String code) throws Exception {
        pick("M");SystemUI.click(panel,"Nhập Hàng");JDialog d=NhanVienST.dialogTitle("Nhập hàng");
        LoginST.edt(()->{var f=LoginST.components(d,JTextField.class,x->x.isShowing());assertEquals(7,f.size());assertFalse(f.get(0).isEditable());assertFalse(f.get(2).isEditable());f.get(4).setText(size);f.get(5).setText(qty);f.get(6).setText(price);return null;});
        LoginST.screenshot(d,code+"-form");SystemUI.click(d,"Xác nhận nhập");return d;
    }
    void receive(String size,int qty,String code) throws Exception {
        JDialog d=receipt(size,String.valueOf(qty),"90000",code);JDialog result=response(d,code);
        checkNotice(result,"Thông báo","Nhập hàng thành công!","OK");LoginST.await(()->d.isShowing()?null:Boolean.TRUE,"receipt closes");
        assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM NhapHang WHERE maSanPham=? AND kichCo=? AND soLuongNhap=? AND giaNhap=90000",key,size,qty));
        assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maSanPham=? AND giaNhap=90000 AND giaBan=200000",key));
    }
    void deleteConfirm(String code) throws Exception {
        SystemUI.click(panel,"Xóa Sản Phẩm");SystemUI.dismiss(SystemUI.notice(code+"-confirm","Xác nhận xóa/ngừng bán",key),"Đồng ý");SystemUI.dismiss(SystemUI.notice(code,"Thông báo","Xử lý sản phẩm thành công!"),"OK");
    }
    @Test @DisplayName("ST-SP-01 | Add product and verify initial stock") void tc01() throws Exception{add("ST-SP-01");LoginST.screenshot(main,"ST-SP-01-table");}
    @Test @DisplayName("ST-SP-02 | Missing product name") void tc02() throws Exception{reject("ST-SP-02","","M","200000","10","Vui lòng nhập đầy đủ thông tin sản phẩm.");}
    @Test @DisplayName("ST-SP-03 | Invalid price") void tc03() throws Exception{reject("ST-SP-03",name,"M","abc","10","Giá nhập và giá bán phải là số.");}
    @Test @DisplayName("ST-SP-04 | Discount outside range") void tc04() throws Exception{reject("ST-SP-04",name,"M","200000","101","Giảm giá bán phải từ 0 đến 100%.");}
    @Test @DisplayName("ST-SP-05 | Duplicate product name") void tc05() throws Exception{add("ST-SP-05-setup");fill(name,"M","200000","10");SystemUI.click(panel,"Thêm Sản Phẩm");SystemUI.dismiss(SystemUI.notice("ST-SP-05","Sản phẩm đã tồn tại","Sản phẩm hiện đã tồn tại"),"Đã hiểu");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maNCC=?",supplier));}
    @Test @DisplayName("ST-SP-06 | Search and reset product list") void tc06() throws Exception{add("ST-SP-06-setup");LoginST.edt(()->{fields().get(0).setText(key);return null;});SystemUI.click(panel,"Tìm Kiếm");SystemUI.settled();assertEquals(1,LoginST.edt(()->SystemUI.only(panel,JTable.class).getRowCount()));assertEquals(0,row("M"));LoginST.screenshot(main,"ST-SP-06");SystemUI.click(panel,"Hiển Thị Tất Cả");SystemUI.settled();assertEquals(SystemUI.count("SELECT COUNT(*) FROM SanPhamKichCo"),LoginST.edt(()->SystemUI.only(panel,JTable.class).getRowCount()));}
    @Test @DisplayName("ST-SP-07 | Update price and discount; stock fields read-only") void tc07() throws Exception{add("ST-SP-07-setup");pick("M");LoginST.edt(()->{assertFalse(fields().get(4).isEditable());assertFalse(fields().get(6).isEditable());assertFalse(fields().get(10).isEditable());return null;});fill(changed,"M","250000","20");SystemUI.click(panel,"Sửa Thông Tin");SystemUI.dismiss(SystemUI.notice("ST-SP-07","Thông báo","Sửa sản phẩm thành công!"),"OK");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maSanPham=? AND tenSanPham=? AND giaBan=250000 AND giamGiaBan=20 AND giaNhap=0",key,changed));total(0);visibleStock("M",0);LoginST.screenshot(main,"ST-SP-07-table");}
    @Test @DisplayName("ST-SP-08 | Receive existing size and update inventory") void tc08() throws Exception{add("ST-SP-08-setup");receive("M",7,"ST-SP-08");assertEquals(7,stock("M"));total(7);visibleStock("M",7);assertEquals(1,receipts());LoginST.screenshot(main,"ST-SP-08-table");}
    @Test @DisplayName("ST-SP-09 | Reject zero receipt quantity") void tc09() throws Exception{add("ST-SP-09-setup");JDialog d=receipt("M","0","90000","ST-SP-09");checkNotice(response(d,"ST-SP-09"),"Lỗi nhập hàng","Số lượng nhập phải lớn hơn 0.","Đóng");SystemUI.dismiss(d,"Hủy");assertEquals(0,receipts());total(0);assertEquals(0,stock("M"));}
    @Test @DisplayName("ST-SP-10 | Receive a new size for existing product") void tc10() throws Exception{add("ST-SP-10-setup");receive("L",4,"ST-SP-10");assertEquals(4,stock("L"));assertEquals(0,stock("M"));total(4);visibleStock("L",4);assertEquals(1,receipts());LoginST.screenshot(main,"ST-SP-10-table");}
    @Test @DisplayName("ST-SP-11 | Low stock threshold") void tc11() throws Exception{add("ST-SP-11-setup");receive("M",3,"ST-SP-11-receive");SystemUI.click(panel,"Sản Phẩm Sắp Hết");JDialog d=NhanVienST.dialogTitle("Sản phẩm sắp hết");LoginST.edt(()->{SystemUI.only(d,JTextField.class).setText("3");return null;});SystemUI.click(d,"Xem Kết Quả");LoginST.await(()->d.isShowing()?null:Boolean.TRUE,"low stock closes");visibleStock("M",3);assertEquals(SystemUI.count("SELECT COUNT(*) FROM SanPhamKichCo WHERE soLuongTon<=3 AND trangThai=N'Đang bán'"),LoginST.edt(()->SystemUI.only(panel,JTable.class).getRowCount()));LoginST.screenshot(main,"ST-SP-11");}
    @Test @DisplayName("ST-SP-12 | Delete unused product; stop and restore product with receipt") void tc12() throws Exception{add("ST-SP-12-setup");pick("M");SystemUI.click(panel,"Xóa Sản Phẩm");SystemUI.dismiss(SystemUI.notice("ST-SP-12-cancel","Xác nhận xóa/ngừng bán",key),"Hủy");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maSanPham=?",key));deleteConfirm("ST-SP-12-delete");assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maSanPham=?",key));assertEquals(-1,row("M"));add("ST-SP-12-recreate");receive("M",5,"ST-SP-12-receive");pick("M");deleteConfirm("ST-SP-12-stop");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM SanPhamKichCo WHERE maSanPham=? AND kichCo=N'M' AND trangThai=N'Ngừng bán' AND soLuongTon=0",key));assertEquals(1,receipts());pick("M");SystemUI.click(panel,"Khôi Phục Sản Phẩm");SystemUI.dismiss(SystemUI.notice("ST-SP-12-restore","Thông báo","Khôi phục sản phẩm thành công!"),"OK");assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM SanPhamKichCo WHERE maSanPham=? AND kichCo=N'M' AND trangThai=N'Đang bán' AND soLuongTon=0",key));total(0);assertEquals(1,receipts());LoginST.screenshot(main,"ST-SP-12-table");}
}
