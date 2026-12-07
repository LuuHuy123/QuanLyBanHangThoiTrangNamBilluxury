package system;

import GUI.*;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

/** Local authorization tests. No existing business records are edited or selected. */
class RoleAccessSEC {
    LoginST ui;
    MainFrame main;
    static final String DB="TỔNG QUAN HỆ THỐNG", NV="QUẢN LÝ NHÂN VIÊN", KH="QUẢN LÝ KHÁCH HÀNG", HD="QUẢN LÝ HÓA ĐƠN", HDREAD="XEM HÓA ĐƠN", SP="QUẢN LÝ SẢN PHẨM", SPREAD="XEM SẢN PHẨM", DT="QUẢN LÝ DOANH THU", NCC="QUẢN LÝ NHÀ CUNG CẤP";
    @BeforeAll static void guard() throws Exception { LoginST.safeDatabase(); }
    @AfterEach void cleanup() throws Exception { if(ui!=null) ui.close(); }
    void login(String role) throws Exception {
        String user=switch(role){case "ADMIN"->"admin";case "STAFF"->"banhang";case "WAREHOUSE"->"kho";case "ACCOUNTANT"->"ketoan";default->throw new IllegalArgumentException(role);};
        String label=switch(role){case "ADMIN"->"Quản trị viên";case "STAFF"->"Nhân viên bán hàng";case "WAREHOUSE"->"Nhân viên kho";default->"Kế toán";};
        ui=new LoginST();ui.open();ui.enter(role.equals("ADMIN"),user,LoginST.password(role));
        Window response=LoginST.await(()->{MainFrame m=LoginST.showing(MainFrame.class);if(m!=null)return m;JDialog d=LoginST.dialog();return d!=null&&!"Đăng nhập thành công".equals(d.getTitle())?d:null;},"demo role login "+role);
        assertTrue(response instanceof MainFrame,"Demo login failed for "+role);main=(MainFrame)response;
        assertTrue(LoginST.edt(()->!LoginST.components(main,JLabel.class,l->l.isShowing()&&label.equals(l.getText())).isEmpty()),"Incorrect role label");
    }
    Set<String> menus() throws Exception {return LoginST.edt(()->{Set<String> result=new TreeSet<>();for(JButton b:LoginST.components(main,JButton.class,x->x.isShowing()&&x.getClass().getSimpleName().equals("SidebarItem")))result.add(b.getText());return result;});}
    void menu(String code,String role,String... permitted) throws Exception {login(role);AuthPasswordSEC.capture(main,code);assertEquals(new TreeSet<>(Arrays.asList(permitted)),menus(),"Sidebar allowlist for "+role);}
    void open(String name) throws Exception {SystemUI.click(main,name);SystemUI.settled();}
    <T extends Component> T panel(Class<T> type) throws Exception {return LoginST.await(()->LoginST.components(main,type,Component::isShowing).stream().findFirst().orElse(null),"visible panel "+type.getSimpleName());}
    void buttons(Container root,boolean allowed,String... labels) throws Exception {for(String label:labels){boolean available=LoginST.edt(()->!LoginST.components(root,JButton.class,b->b.isShowing()&&b.isEnabled()&&label.equals(b.getText())).isEmpty());assertEquals(allowed,available,"Available action: "+label);}}
    int count(String table) throws Exception {return SystemUI.count("SELECT COUNT(*) FROM "+table);}
    void reject(Object target,String method,Class<?>[] types,Object[] args,String title,String code) throws Exception {
        // White-box defense-in-depth check, deliberately bypasses menu visibility in the local JVM only.
        Method m=target.getClass().getDeclaredMethod(method,types);m.setAccessible(true);
        // AppDialog calls getWindowAncestor(parent), which excludes parent itself.
        // For showPage(MainFrame), Swing can therefore use a shared owner frame.
        // Accept only a new, unique modal; still verify the exact denial title.
        boolean pageEntry = "showPage".equals(method) && target instanceof Window;
        Set<Window> existing=LoginST.edt(()->new HashSet<>(Arrays.asList(Window.getWindows())));
        FutureTask<Void> call=new FutureTask<>(()->{m.invoke(target,args);return null;});
        SwingUtilities.invokeLater(call);
        JDialog d=null;
        try {
            d=LoginST.await(()->{
                java.util.List<JDialog> candidates=new ArrayList<>();
                for(Window w:Window.getWindows()) {
                    if(!(w instanceof JDialog dialog) || !dialog.isShowing() || !dialog.isModal() || existing.contains(w)) continue;
                    boolean ownedByMain=false;
                    for(Window owner=w.getOwner();owner!=null;owner=owner.getOwner()) {
                        if(owner==main) {ownedByMain=true;break;}
                    }
                    if(pageEntry || ownedByMain) candidates.add(dialog);
                }
                if(candidates.size()>1) throw new AssertionError("Ambiguous authorization dialogs: "+code+" / "+method);
                if(candidates.size()==1) return candidates.get(0);
                if(call.isDone()) {
                    call.get();
                    throw new AssertionError("No authorization dialog: "+code+" / "+method);
                }
                return null;
            },"new authorization response "+code+" / "+method);
            final JDialog response=d;
            // Let the modal event loop enter before pressing the real acknowledgement button.
            Thread.sleep(250);
            String observed=LoginST.edt(response::getTitle);
            AuthPasswordSEC.capture(response,code);
            assertEquals(title,observed,"Action must be refused by authorization check, not by input validation: "+code+" / "+method);
            JButton ack=LoginST.edt(()->LoginST.components(response,JButton.class,b->b.isShowing()&&b.isEnabled()&&Set.of("Đã hiểu","Đóng").contains(b.getText())).stream().findFirst().orElseThrow(()->new AssertionError("Missing acknowledgement button: "+code)));
            SwingUtilities.invokeLater(ack::doClick);
            LoginST.await(()->!response.isShowing()?Boolean.TRUE:null,"authorization dialog closes: "+code+" / "+method);
            try {call.get(30,TimeUnit.SECONDS);} catch(TimeoutException ex) {
                throw new AssertionError("Authorization dialog closed but handler did not return: "+code+" / "+method,ex);
            }
            SystemUI.settled();
        } finally {
            if(d!=null) {
                final JDialog response=d;
                LoginST.edt(()->{if(response.isDisplayable())response.dispose();return null;});
            }
        }
    }
    Component visiblePage() throws Exception {
        var field=MainFrame.class.getDeclaredField("contentPanel");field.setAccessible(true);
        return LoginST.edt(()->{
            JPanel content=(JPanel)field.get(main);
            java.util.List<Component> visible=Arrays.stream(content.getComponents()).filter(Component::isVisible).toList();
            assertEquals(1,visible.size(),"Expected exactly one active page");
            return visible.get(0);
        });
    }
    void forbiddenPages(String role,String code,String... pages) throws Exception {
        login(role);Set<String> before=menus();Component original=visiblePage();
        for(String page:pages){
            reject(main,"showPage",new Class<?>[]{String.class},new Object[]{page},"Không có quyền",code+"-"+page);
            assertEquals(before,menus(),"Menu changed after denied navigation");
            assertTrue(original==visiblePage(),"Active page changed after denied navigation: "+page);
        }
    }
    void forbidden(Container p,String method,String code,boolean event) throws Exception {reject(p,method,event?new Class<?>[]{ActionEvent.class}:new Class<?>[0],event?new Object[]{new ActionEvent(p,ActionEvent.ACTION_PERFORMED,"SEC-local")}:new Object[0],"Không đủ quyền",code);}
    @Test @DisplayName("SEC-RBAC-01 | ADMIN sidebar allowlist") void r01() throws Exception {menu("SEC-RBAC-01","ADMIN",DB,NV,KH,HD,SP,DT,NCC);}
    @Test @DisplayName("SEC-RBAC-02 | STAFF sidebar allowlist") void r02() throws Exception {menu("SEC-RBAC-02","STAFF",DB,KH,HD,SPREAD,DT);}
    @Test @DisplayName("SEC-RBAC-03 | WAREHOUSE sidebar allowlist") void r03() throws Exception {menu("SEC-RBAC-03","WAREHOUSE",DB,SP,NCC);}
    @Test @DisplayName("SEC-RBAC-04 | ACCOUNTANT sidebar allowlist") void r04() throws Exception {menu("SEC-RBAC-04","ACCOUNTANT",DB,NV,HDREAD,DT);}
    @Test @DisplayName("SEC-RBAC-05 | STAFF page-entry authorization") void r05() throws Exception {forbiddenPages("STAFF","SEC-RBAC-05","NhanVien","NhaCungCap");}
    @Test @DisplayName("SEC-RBAC-06 | WAREHOUSE page-entry authorization") void r06() throws Exception {forbiddenPages("WAREHOUSE","SEC-RBAC-06","NhanVien","KhachHang","HoaDon","DoanhThu");}
    @Test @DisplayName("SEC-RBAC-07 | ACCOUNTANT page-entry authorization") void r07() throws Exception {forbiddenPages("ACCOUNTANT","SEC-RBAC-07","KhachHang","HangHoa","NhaCungCap");}
    @Test @DisplayName("SEC-RBAC-08 | STAFF cannot mutate products") void r08() throws Exception {login("STAFF");open(SPREAD);SanPhamPanel p=panel(SanPhamPanel.class);AuthPasswordSEC.capture(main,"SEC-RBAC-08-ui");buttons(p,false,"Thêm Sản Phẩm","Sửa Thông Tin","Xóa Sản Phẩm","Nhập Hàng","Khôi Phục Sản Phẩm");int n=count("SanPham"),h=count("NhapHang");forbidden(p,"xuLyThem","SEC-RBAC-08-add",true);forbidden(p,"xuLySua","SEC-RBAC-08-edit",true);forbidden(p,"xuLyNhapHang","SEC-RBAC-08-import",false);assertEquals(n,count("SanPham"));assertEquals(h,count("NhapHang"));}
    @Test @DisplayName("SEC-RBAC-09 | STAFF cannot delete customer or invoice") void r09() throws Exception {login("STAFF");open(KH);KhachHangPanel p=panel(KhachHangPanel.class);buttons(p,true,"Thêm Khách Hàng","Sửa Thông Tin");buttons(p,false,"Xóa Khách Hàng");int k=count("KhachHang");forbidden(p,"xuLyXoaKhachHang","SEC-RBAC-09-customer",true);assertEquals(k,count("KhachHang"));open(HD);HoaDonPanel h=panel(HoaDonPanel.class);buttons(h,true,"Thêm hóa đơn","Xác nhận thanh toán");int n=count("HoaDon");SystemUI.click(h,"Xóa hóa đơn");JDialog d=LoginST.await(LoginST::dialog,"invoice deletion refusal");AuthPasswordSEC.capture(d,"SEC-RBAC-09-invoice");String t=LoginST.edt(d::getTitle);LoginST.edt(()->{d.dispose();return null;});SystemUI.settled();assertEquals("Không đủ quyền",t);assertEquals(n,count("HoaDon"));}
    @Test @DisplayName("SEC-RBAC-10 | WAREHOUSE can receive stock but cannot delete products") void r10() throws Exception {login("WAREHOUSE");open(SP);SanPhamPanel p=panel(SanPhamPanel.class);AuthPasswordSEC.capture(main,"SEC-RBAC-10-ui");buttons(p,true,"Thêm Sản Phẩm","Sửa Thông Tin","Nhập Hàng","Khôi Phục Sản Phẩm");buttons(p,false,"Xóa Sản Phẩm");int n=count("SanPham");forbidden(p,"xuLyXoa","SEC-RBAC-10-delete",true);assertEquals(n,count("SanPham"));}
    @Test @DisplayName("SEC-RBAC-11 | WAREHOUSE supplier read-only") void r11() throws Exception {login("WAREHOUSE");open(NCC);NhaCungCapPanel p=panel(NhaCungCapPanel.class);AuthPasswordSEC.capture(main,"SEC-RBAC-11-ui");buttons(p,true,"Chi Tiết Nhập Hàng");buttons(p,false,"Thêm Nhà Cung Cấp","Sửa Thông Tin","Ngừng Hợp Tác");int n=count("NhaCungCap");forbidden(p,"xuLyThem","SEC-RBAC-11-add",true);forbidden(p,"xuLySua","SEC-RBAC-11-edit",true);forbidden(p,"xuLyXoa","SEC-RBAC-11-stop",true);assertEquals(n,count("NhaCungCap"));}
    @Test @DisplayName("SEC-RBAC-12 | ACCOUNTANT invoice read-only") void r12() throws Exception {login("ACCOUNTANT");open(HDREAD);HoaDonPanel p=panel(HoaDonPanel.class);AuthPasswordSEC.capture(main,"SEC-RBAC-12-ui");buttons(p,true,"Chi tiết hóa đơn","In hóa đơn");buttons(p,false,"Thêm hóa đơn","Sửa hóa đơn","Xác nhận thanh toán","Xóa hóa đơn","Trả hàng");int n=count("HoaDon");forbidden(p,"xuLyLuuMoi","SEC-RBAC-12-add",true);for(String method:new String[]{"xuLyLuuSua","xuLyThanhToan","xuLyXoaHoaDon","xuLyTraHang"})forbidden(p,method,"SEC-RBAC-12-"+method,false);assertEquals(n,count("HoaDon"));}
    @Test @DisplayName("SEC-RBAC-13 | ACCOUNTANT personnel controls restricted to attendance") void r13() throws Exception {login("ACCOUNTANT");open(NV);NhanVienPanel p=panel(NhanVienPanel.class);AuthPasswordSEC.capture(main,"SEC-RBAC-13");buttons(p,true,"Sửa Ca Nghỉ","Xem Ngày Làm");buttons(p,false,"Thêm Nhân Viên","Sửa Thông Tin","Xóa Nhân Viên","Chi Tiết Ngày Làm");for(String field:new String[]{"txtHoTen","txtSoDienThoai","txtEmail","txtCccd","txtLuong","txtSoCaNghi"}){var f=NhanVienPanel.class.getDeclaredField(field);f.setAccessible(true);assertEquals(field.equals("txtSoCaNghi"),LoginST.edt(()->((JTextField)f.get(p)).isEditable()),field);}}
    @Test @DisplayName("SEC-RBAC-14 | STAFF revenue interface restricted to today") void r14() throws Exception {login("STAFF");open(DT);AuthPasswordSEC.capture(main,"SEC-RBAC-14");buttons(main,true,"Nhân viên bán hàng chỉ được xem doanh thu ngày hôm nay");buttons(main,false,"Lọc khoảng","Hiển thị tất cả","Biểu đồ");}
}
