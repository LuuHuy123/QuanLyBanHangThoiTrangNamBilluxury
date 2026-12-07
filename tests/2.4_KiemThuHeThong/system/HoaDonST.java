package system;

import GUI.MainFrame;
import GUI.HoaDonPanel;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.Window;
import java.sql.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** UI system tests; SQL is used only for isolated prerequisites, assertions and cleanup. */
class HoaDonST {
    static LoginST session;
    static MainFrame main;
    HoaDonPanel panel;
    String kh,sp,ncc,nv,phone,hd,marker;
    boolean ready;
    @BeforeAll static void start() throws Exception {
        LoginST.safeDatabase(); session=new LoginST();session.open();
        main=session.accepted("ST-HD-session","admin","ADMIN","Quản trị viên");
    }
    @AfterAll static void stop() throws Exception {if(session!=null)session.close();}
    static void exec(Connection c,String sql,Object... args) throws Exception {try(PreparedStatement p=SystemUI.bind(c,sql,args)){p.executeUpdate();}}
    @BeforeEach void setup() throws Exception {
        try(Connection c=SystemUI.db(); Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT TOP 1 maDinhDanh FROM NhanVien WHERE trangThai=N'Đang làm' ORDER BY maDinhDanh")){assertTrue(r.next());nv=r.getString(1);}
        String k=UUID.randomUUID().toString().replace("-","");marker="ST-HD-"+k;
        kh="KH-"+k.substring(0,6).toUpperCase();sp="SP-"+k.substring(6,12).toUpperCase();ncc="NCC-"+k.substring(12,18).toUpperCase();
        phone="098"+String.format(Locale.ROOT,"%07d",new Random().nextInt(10000000));
        String np="099"+String.format(Locale.ROOT,"%07d",new Random().nextInt(10000000));
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE maDinhDanh=? OR soDienThoai=?",kh,phone));
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM SanPham WHERE maSanPham=?",sp));
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM NhaCungCap WHERE maNCC=? OR soDienThoai=?",ncc,np));
        try(Connection c=SystemUI.db()) {c.setAutoCommit(false);try {
            exec(c,"INSERT INTO KhachHang(maDinhDanh,hoTen,soDienThoai,diemTichLuy) VALUES(?,?,?,50)",kh,marker,phone);
            exec(c,"INSERT INTO NhaCungCap(maNCC,tenCongTy,soDienThoai,email,diaChi,nguoiLienHe) VALUES(?,?,?,?,?,?)",ncc,marker,np,k+"@example.test","Ha Noi","Nguyen Van An");
            exec(c,"INSERT INTO SanPham(maSanPham,tenSanPham,giaNhap,giaBan,soLuongTon,loaiSanPham,thuongHieu,xuatXu,maNCC) VALUES(?,?,50000,100000,10,N'Ao',N'ST',N'Viet Nam',?)",sp,marker,ncc);
            exec(c,"INSERT INTO SanPhamKichCo(maSanPham,kichCo,soLuongTon) VALUES(?,'M',10)",sp);c.commit();ready=true;
        }catch(Exception e){c.rollback();throw e;}}
        SystemUI.click(main,"QUẢN LÝ HÓA ĐƠN");panel=LoginST.await(()->LoginST.components(main,HoaDonPanel.class,x->x.isShowing()).stream().findFirst().orElse(null),"invoice panel");
        SystemUI.click(panel,"Hiển thị tất cả");SystemUI.settled();SystemUI.click(panel,"Làm mới form");SystemUI.settled();
    }
    @AfterEach void cleanup() throws Exception {
        try {SystemUI.closeDialogs();} finally {if(ready)try(Connection c=SystemUI.db()){c.setAutoCommit(false);try{
            exec(c,"DELETE FROM PhieuTraHang WHERE maHoaDon IN (SELECT maHoaDon FROM HoaDon WHERE maKhachHang=?)",kh);
            exec(c,"DELETE FROM ChiTietHoaDon WHERE maHoaDon IN (SELECT maHoaDon FROM HoaDon WHERE maKhachHang=?)",kh);
            exec(c,"DELETE FROM HoaDon WHERE maKhachHang=?",kh);
            exec(c,"DELETE FROM SanPhamKichCo WHERE maSanPham=?",sp);exec(c,"DELETE FROM SanPham WHERE maSanPham=? AND maNCC=?",sp,ncc);
            exec(c,"DELETE FROM NhaCungCap WHERE maNCC=?",ncc);exec(c,"DELETE FROM KhachHang WHERE maDinhDanh=?",kh);c.commit();
        }catch(Exception e){c.rollback();throw e;}}}
    }
    // Read component references only, never business state or private business methods.
    <T> T control(String name,Class<T> type) throws Exception {var f=HoaDonPanel.class.getDeclaredField(name);f.setAccessible(true);return type.cast(f.get(panel));}
    void set(String name,String value) throws Exception {LoginST.edt(()->{JTextField t=control(name,JTextField.class);assertTrue(t.isShowing()&&t.isEditable(),name);t.setText(value);return null;});}
    JTable invoices() throws Exception {return control("tableHoaDon",JTable.class);}
    JTable cart() throws Exception {return control("tableChiTietTam",JTable.class);}
    int rows(JTable t) throws Exception{return LoginST.edt(t::getRowCount);}
    int row() throws Exception {JTable t=invoices();return LoginST.edt(()->{for(int i=0;i<t.getRowCount();i++)if(hd.equals(String.valueOf(t.getValueAt(i,0))))return i;return -1;});}
    void pick() throws Exception {int i=row();assertTrue(i>=0,"Fixture invoice absent from UI");SystemUI.select(invoices(),i);}
    JDialog notice(String code,String title,String message) throws Exception {JDialog d=NhanVienST.dialogTitle(title);LoginST.screenshot(d,code);String actual=LoginST.edt(()->String.join(" ",LoginST.components(d,JLabel.class,x->x.isShowing()).stream().map(JLabel::getText).filter(Objects::nonNull).toList()));assertTrue(actual.contains(message),"Actual dialog: "+actual);return d;}
    void close(String code,String title,String msg) throws Exception {SystemUI.dismiss(notice(code,title,msg),"Đóng");}
    void customer() throws Exception {set("txtMaKhachHang",phone);SystemUI.click(panel,"Tìm khách");SystemUI.settled();assertTrue(LoginST.edt(()->control("txtTenKhachHang",JTextField.class).getText().contains(marker)));set("txtMaNhanVien",nv);set("txtGhiChu",marker);}
    void fillProduct(int qty) throws Exception {set("txtMaSanPham",sp);set("txtKichCo","M");set("txtSoLuong",String.valueOf(qty));}
    void add(int qty) throws Exception {fillProduct(qty);SystemUI.click(panel,"Thêm sản phẩm");SystemUI.settled();assertEquals(1,rows(cart()));assertEquals(String.valueOf(qty),LoginST.edt(()->String.valueOf(cart().getValueAt(0,3))));}
    void absent() throws Exception {assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM HoaDon WHERE maKhachHang=?",kh));}
    void stock(int qty) throws Exception {assertEquals(qty,SystemUI.count("SELECT soLuongTon FROM SanPhamKichCo WHERE maSanPham=? AND kichCo='M'",sp));assertEquals(qty,SystemUI.count("SELECT soLuongTon FROM SanPham WHERE maSanPham=?",sp));}
    void points(int n) throws Exception {assertEquals(n,SystemUI.count("SELECT diemTichLuy FROM KhachHang WHERE maDinhDanh=?",kh));}
    void header(String state,int gross,int net,int used) throws Exception {assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM HoaDon WHERE maHoaDon=? AND maKhachHang=? AND trangThai=? AND tongTien=? AND thanhToan=? AND diemSuDung=?",hd,kh,state,gross,net,used));int i=row();assertTrue(i>=0);assertEquals(state,LoginST.edt(()->String.valueOf(invoices().getValueAt(i,9))));}
    void save(int qty,String code) throws Exception {customer();add(qty);stock(10);SystemUI.click(panel,"Thêm hóa đơn");close(code,"Thành công","Lưu hóa đơn mới thành công.");try(Connection c=SystemUI.db();PreparedStatement p=SystemUI.bind(c,"SELECT maHoaDon FROM HoaDon WHERE maKhachHang=?",kh);ResultSet r=p.executeQuery()){assertTrue(r.next());hd=r.getString(1);assertFalse(r.next());}header("Chờ thanh toán",qty*100000,qty*100000,0);assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM ChiTietHoaDon WHERE maHoaDon=? AND maSanPham=? AND kichCo='M' AND soLuong=? AND donGia=100000",hd,sp,qty));stock(10-qty);points(50);}
    void pay(int qty,boolean use,String code) throws Exception {pick();SystemUI.click(panel,"Xác nhận thanh toán");SystemUI.dismiss(notice(code+"-points","Sử dụng điểm tích lũy","Khách hàng hiện có 50 điểm."),use?"Đồng ý":"Hủy");close(code,"Thanh toán thành công","Xác nhận thanh toán thành công.");header("Đã thanh toán",qty*100000,qty*100000-(use?50000:0),use?50:0);points((use?0:50)+qty*10);stock(10-qty);}
    @Test @DisplayName("ST-HD-01 | Save pending invoice and reserve stock") void tc01() throws Exception {save(3,"ST-HD-01");LoginST.screenshot(main,"ST-HD-01-table");}
    @Test @DisplayName("ST-HD-02 | Empty cart rejected") void tc02() throws Exception {customer();SystemUI.click(panel,"Thêm hóa đơn");close("ST-HD-02","Lỗi thêm hóa đơn","Vui lòng thêm ít nhất một sản phẩm");absent();stock(10);}
    @Test @DisplayName("ST-HD-03 | Quantity zero rejected") void tc03() throws Exception {customer();fillProduct(0);SystemUI.click(panel,"Thêm sản phẩm");close("ST-HD-03","Lỗi thêm sản phẩm","Số lượng phải lớn hơn 0.");assertEquals(0,rows(cart()));absent();stock(10);}
    @Test @DisplayName("ST-HD-04 | Quantity beyond available inventory rejected") void tc04() throws Exception {customer();fillProduct(11);SystemUI.click(panel,"Thêm sản phẩm");close("ST-HD-04","Lỗi thêm sản phẩm","Số lượng vượt quá tồn kho");assertEquals(0,rows(cart()));absent();stock(10);}
    @Test @DisplayName("ST-HD-05 | Search, status filter and invoice details") void tc05() throws Exception {save(2,"ST-HD-05-setup");set("txtTimKiem",hd);SystemUI.click(panel,"Tìm kiếm");SystemUI.settled();assertEquals(1,rows(invoices()));pick();SystemUI.click(panel,"Chi tiết hóa đơn");JDialog d=NhanVienST.dialogTitle("Chi tiết hóa đơn");JTable t=LoginST.edt(()->SystemUI.only(d,JTable.class));assertEquals(1,rows(t));assertEquals(sp,LoginST.edt(()->String.valueOf(t.getValueAt(0,0))));assertEquals("2",LoginST.edt(()->String.valueOf(t.getValueAt(0,2))));LoginST.screenshot(d,"ST-HD-05-detail");SystemUI.dismiss(d,"Đóng");LoginST.edt(()->{control("cboTrangThaiLoc",JComboBox.class).setSelectedItem("Đã thanh toán");return null;});assertEquals(0,rows(invoices()));LoginST.edt(()->{control("cboTrangThaiLoc",JComboBox.class).setSelectedItem("Chờ xử lý");return null;});assertEquals(1,rows(invoices()));LoginST.screenshot(main,"ST-HD-05-filter");}
    @Test @DisplayName("ST-HD-06 | Payment without points and duplicate payment rejection") void tc06() throws Exception {save(3,"ST-HD-06-setup");pay(3,false,"ST-HD-06");pick();SystemUI.click(panel,"Xác nhận thanh toán");close("ST-HD-06-repeat","Không thể thanh toán","Chỉ hóa đơn chờ thanh toán");header("Đã thanh toán",300000,300000,0);stock(7);points(80);}
    @Test @DisplayName("ST-HD-07 | Payment with loyalty points") void tc07() throws Exception {save(3,"ST-HD-07-setup");pay(3,true,"ST-HD-07");LoginST.screenshot(main,"ST-HD-07-table");}
    @Test @DisplayName("ST-HD-08 | Cancel then delete pending invoice and release stock") void tc08() throws Exception {save(3,"ST-HD-08-setup");pick();SystemUI.click(panel,"Xóa hóa đơn");SystemUI.dismiss(notice("ST-HD-08-cancel","Xác nhận xóa",hd),"Hủy");header("Chờ thanh toán",300000,300000,0);stock(7);SystemUI.click(panel,"Xóa hóa đơn");SystemUI.dismiss(notice("ST-HD-08-confirm","Xác nhận xóa",hd),"Đồng ý");close("ST-HD-08","Thành công","Xóa hóa đơn thành công.");absent();stock(10);points(50);assertEquals(-1,row());}
    @Test @DisplayName("ST-HD-09 | Paid invoice cannot be edited or deleted") void tc09() throws Exception {save(3,"ST-HD-09-setup");pay(3,false,"ST-HD-09-pay");pick();SystemUI.click(panel,"Sửa hóa đơn");close("ST-HD-09-edit","Không thể sửa","Không thể sửa hóa đơn đã thanh toán");SystemUI.click(panel,"Xóa hóa đơn");close("ST-HD-09-delete","Không thể xóa","Không thể xóa hóa đơn đã thanh toán");header("Đã thanh toán",300000,300000,0);stock(7);}
    @Test @DisplayName("ST-HD-10 | Export paid invoice PDF through UI") void tc10() throws Exception {save(2,"ST-HD-10-setup");pay(2,false,"ST-HD-10-pay");pick();Set<Path> before=pdfs();SystemUI.click(panel,"In hóa đơn");long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(60);Set<Path> fresh=new HashSet<>();do{fresh=pdfs();fresh.removeAll(before);if(!fresh.isEmpty())break;Thread.sleep(100);}while(System.nanoTime()<deadline);assertEquals(1,fresh.size(),"New invoice PDF");Path p=fresh.iterator().next();try{SystemUI.settled();byte[] bytes=Files.readAllBytes(p);assertTrue(bytes.length>100&&new String(bytes,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-"));Path evidence=Path.of("out","system-evidence","ST-HD-10-invoice.pdf");Files.createDirectories(evidence.getParent());Files.copy(p,evidence,StandardCopyOption.REPLACE_EXISTING);SystemUI.settled();LoginST.screenshot(main,"ST-HD-10");}finally{Files.deleteIfExists(p);}}
    @Test @DisplayName("ST-HD-11 | Edit pending quantity and adjust reserved stock") void tc11() throws Exception {save(3,"ST-HD-11-setup");pick();SystemUI.select(cart(),0);set("txtSoLuong","5");SystemUI.click(panel,"Thêm sản phẩm");SystemUI.settled();header("Chờ thanh toán",500000,500000,0);stock(5);assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM ChiTietHoaDon WHERE maHoaDon=? AND maSanPham=? AND kichCo='M' AND soLuong=5",hd,sp));points(50);LoginST.screenshot(main,"ST-HD-11");}
    @Test @DisplayName("ST-HD-12 | Pending invoice PDF rejected") void tc12() throws Exception {save(2,"ST-HD-12-setup");pick();Set<Path> before=pdfs();SystemUI.click(panel,"In hóa đơn");JDialog d=NhanVienST.dialogTitle("Không thể in hóa đơn");LoginST.screenshot(d,"ST-HD-12");String msg=LoginST.edt(()->String.join(" ",LoginST.components(d,JLabel.class,x->x.isShowing()).stream().map(JLabel::getText).filter(Objects::nonNull).toList()));assertTrue(msg.contains("chưa thanh toán"),msg);SystemUI.dismiss(d,"Đã hiểu");assertEquals(before,pdfs());header("Chờ thanh toán",200000,200000,0);stock(8);}
    Set<Path> pdfs() throws Exception {Path root=Path.of("hoadon");Set<Path> result=new HashSet<>();if(Files.isDirectory(root))try(var stream=Files.walk(root)){stream.filter(Files::isRegularFile).filter(p->p.getFileName().toString().startsWith(hd+"_")&&p.toString().endsWith(".pdf")).forEach(result::add);}return result;}
    JDialog returnForm(String code) throws Exception {pick();SystemUI.click(panel,"Trả hàng");JDialog d=NhanVienST.dialogTitle("Trả hàng một phần");LoginST.screenshot(d,code+"-form");return d;}
    void returnQty(JDialog d,int qty,boolean defective) throws Exception {LoginST.edt(()->{SystemUI.only(d,JTextField.class).setText(String.valueOf(qty));if(defective)LoginST.components(d,JRadioButton.class,x->x.isShowing()&&"Sản phẩm bị lỗi".equals(x.getText())).get(0).doClick();return null;});SystemUI.click(d,"Xác nhận trả hàng");}
    void checkReturn(boolean restock) throws Exception {assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM PhieuTraHang WHERE maHoaDon=? AND maSanPham=? AND kichCo='M' AND soLuongTra=1 AND tienHoanTra=100000 AND congLaiTonKho=?",hd,sp,restock));header("Trả một phần hàng",300000,300000,0);stock(restock?8:7);int i=row();String value=LoginST.edt(()->String.valueOf(invoices().getValueAt(i,8)));assertEquals("200000",value.replaceAll("[^0-9]",""));}
    @Test @DisplayName("ST-TH-01 | Return one item and restock") void th01() throws Exception {save(3,"ST-TH-01-setup");pay(3,false,"ST-TH-01-pay");JDialog d=returnForm("ST-TH-01");returnQty(d,1,false);close("ST-TH-01","Thành công","Trả hàng một phần thành công.");checkReturn(true);LoginST.screenshot(main,"ST-TH-01-table");}
    @Test @DisplayName("ST-TH-02 | Defective return does not restock") void th02() throws Exception {save(3,"ST-TH-02-setup");pay(3,false,"ST-TH-02-pay");JDialog d=returnForm("ST-TH-02");returnQty(d,1,true);close("ST-TH-02","Thành công","Trả hàng một phần thành công.");checkReturn(false);}
    @Test @DisplayName("ST-TH-03 | Reject excessive quantity and cancel return") void th03() throws Exception {save(3,"ST-TH-03-setup");pay(3,false,"ST-TH-03-pay");JDialog d=returnForm("ST-TH-03");returnQty(d,4,false);close("ST-TH-03","Lỗi nhập liệu","Số lượng trả phải từ 1 đến 3.");SystemUI.dismiss(d,"Đóng");assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM PhieuTraHang WHERE maHoaDon=?",hd));header("Đã thanh toán",300000,300000,0);stock(7);}
    @Test @DisplayName("ST-TH-04 | Pending invoice return rejected") void th04() throws Exception {save(3,"ST-TH-04-setup");pick();SystemUI.click(panel,"Trả hàng");close("ST-TH-04","Không thể trả hàng","Chỉ có thể trả hàng với hóa đơn đã thanh toán.");assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM PhieuTraHang WHERE maHoaDon=?",hd));stock(7);}
}
