package performance;

import GUI.LoginFrame;
import GUI.MainFrame;
import javax.swing.*;
import java.awt.*;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Predicate;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Measures real Swing actions on the EDT, with bounded waits and independent SQL controls. */
class UiResponsePERF {
    LoginFrame login;
    MainFrame main;
    static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/yyyy");
    @BeforeAll static void guard() throws Exception {
        assertTrue(!GraphicsEnvironment.isHeadless(),"Visible Windows desktop required");
        try(Connection c=PerfMetrics.db()){}
    }
    static <T> T edt(Callable<T> c) throws Exception {
        FutureTask<T> t=new FutureTask<>(c);SwingUtilities.invokeLater(t);return t.get(45,TimeUnit.SECONDS);
    }
    static <T> T await(Callable<T> probe,String msg) throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(60);
        do {T value=edt(probe);if(value!=null)return value;Thread.sleep(15);}while(System.nanoTime()<end);
        throw new AssertionError("Timeout: "+msg);
    }
    static <T extends Component> List<T> components(Container root,Class<T> type,Predicate<T> p){
        List<T> result=new ArrayList<>();for(Component c:root.getComponents()){
            if(type.isInstance(c)&&p.test(type.cast(c)))result.add(type.cast(c));
            if(c instanceof Container child)result.addAll(components(child,type,p));
        }return result;
    }
    static <T extends Window> T showing(Class<T> type){for(Window w:Window.getWindows())if(type.isInstance(w)&&w.isShowing())return type.cast(w);return null;}
    static JButton button(Container root,String label){return components(root,JButton.class,b->b.isShowing()&&label.equals(b.getText())).stream().findFirst().orElseThrow(()->new AssertionError("Missing button: "+label));}
    static void click(Container root,String label) throws Exception {JButton b=edt(()->button(root,label));assertTrue(edt(b::isEnabled));SwingUtilities.invokeLater(b::doClick);}
    static void checkDialogs(){JDialog d=showing(JDialog.class);if(d!=null)throw new AssertionError("Unexpected dialog: "+d.getTitle());}
    static void paint(MainFrame f) throws Exception {edt(()->{f.getRootPane().paintImmediately(0,0,f.getRootPane().getWidth(),f.getRootPane().getHeight());Toolkit.getDefaultToolkit().sync();return null;});}
    static String password(){String p=System.getenv("ST_PASSWORD_ADMIN");if(p==null||p.isEmpty())p=System.getenv("ST_DEMO_PASSWORD");if(p==null||p.isEmpty())throw new IllegalStateException("Set demo ADMIN password");return p;}
    void prepareLogin() throws Exception {
        login=edt(()->{LoginFrame f=new LoginFrame();f.setVisible(true);return f;});
        edt(()->{var cards=components(login,JButton.class,b->b.getClass().getSimpleName().equals("RoleCardButton"));assertEquals(2,cards.size());cards.get(0).doClick();
            var users=components(login,JTextField.class,t->!(t instanceof JPasswordField));var passes=components(login,JPasswordField.class,t->true);assertEquals(1,users.size());assertEquals(1,passes.size());users.get(0).setText("admin");passes.get(0).setText(password());return null;});
    }
    void loginAction() throws Exception {
        click(login,"Đăng nhập");main=await(()->{MainFrame f=showing(MainFrame.class);if(f!=null)return f;JDialog d=showing(JDialog.class);if(d!=null&&!"Đăng nhập thành công".equals(d.getTitle()))throw new AssertionError("Login rejected: "+d.getTitle());return null;},"main frame");
        assertTrue(edt(()->components(main,JLabel.class,l->l.isShowing()&&"Quản trị viên".equals(l.getText())).size()>0));assertTrue(edt(()->!login.isShowing()));paint(main);
    }
    static boolean flag(Object obj,String field) throws Exception {var f=obj.getClass().getDeclaredField(field);f.setAccessible(true);return f.getBoolean(obj);}
    void waitEmployee() throws Exception {if(main==null)return;await(()->{var panels=components(main,JPanel.class,p->p.getClass().getSimpleName().equals("NhanVienPanel"));for(JPanel p:panels)if(flag(p,"dangTaiNhanVienNen")||flag(p,"dangCapNhatLuongNen"))return null;return Boolean.TRUE;},"employee background work");}
    void cleanup() throws Exception {
        try {
            edt(()->{for(Window w:Window.getWindows())if(w instanceof JDialog&&w.isShowing())w.dispose();return null;});
            MainFrame f=edt(()->showing(MainFrame.class));if(f!=null){main=f;waitEmployee();click(f,"ĐĂNG XUẤT");await(()->!f.isShowing()&&showing(LoginFrame.class)!=null?Boolean.TRUE:null,"logout");}
        }finally{
            MainFrame old=main;
            edt(()->{if(old!=null)for(String name:List.of("refreshTimer","dashboardRefreshTimer")){var field=MainFrame.class.getDeclaredField(name);field.setAccessible(true);if(field.get(old) instanceof javax.swing.Timer t)t.stop();}
                for(Window w:Window.getWindows())if(w.isDisplayable())w.dispose();return null;});main=null;login=null;
        }
    }
    void openAdmin() throws Exception {prepareLogin();loginAction();waitEmployee();}
    void page(String label) throws Exception {click(main,label);edt(()->{checkDialogs();return null;});}
    JTable table(String header) throws Exception {return await(()->{checkDialogs();return components(main,JTable.class,t->t.isShowing()&&t.getColumnCount()>0&&header.equals(t.getColumnName(0))).stream().findFirst().orElse(null);},"table "+header);}
    Set<String> rows(JTable table,int... cols) throws Exception {return edt(()->{Set<String> keys=new HashSet<>();for(int i=0;i<table.getRowCount();i++){StringJoiner j=new StringJoiner("|");for(int c:cols)j.add(String.valueOf(table.getValueAt(i,c)));assertTrue(keys.add(j.toString()),"Duplicate table key");}return keys;});}
    void nav(String id,double limit,String label,String header,String sql,boolean employee,int... cols) throws Exception {
        Set<String> expected=PerfMetrics.keys(sql);
        try{openAdmin();PerfMetrics.measure(id,limit,()->{waitEmployee();page("TỔNG QUAN HỆ THỐNG");},()->{page(label);JTable t=table(header);if(employee)waitEmployee();assertEquals(expected,rows(t,cols));paint(main);},()->{});}finally{cleanup();}
    }
    @Test @DisplayName("PERF-UI-01 | Admin login to visible main window") void loginTime() throws Exception {
        try{PerfMetrics.measure("PERF-UI-01",5000,this::prepareLogin,this::loginAction,this::cleanup);}finally{if(main!=null||login!=null)cleanup();}
    }
    @Test @DisplayName("PERF-UI-02 | Open customer list") void customers() throws Exception {nav("PERF-UI-02",2000,"QUẢN LÝ KHÁCH HÀNG","Mã KH","SELECT maDinhDanh FROM KhachHang",false,0);}
    @Test @DisplayName("PERF-UI-03 | Open employee list and complete background refresh") void employees() throws Exception {nav("PERF-UI-03",10000,"QUẢN LÝ NHÂN VIÊN","Mã NV","SELECT maDinhDanh FROM NhanVien WHERE ISNULL(trangThai,N'Đang làm')<>N'Đã nghỉ'",true,0);}
    @Test @DisplayName("PERF-UI-04 | Open supplier list") void suppliers() throws Exception {nav("PERF-UI-04",2000,"QUẢN LÝ NHÀ CUNG CẤP","Mã NCC","SELECT maNCC FROM NhaCungCap",false,0);}
    @Test @DisplayName("PERF-UI-05 | Open product list") void products() throws Exception {nav("PERF-UI-05",2500,"QUẢN LÝ SẢN PHẨM","Mã SP","SELECT maSanPham+'|'+kichCo FROM SanPhamKichCo",false,0,2);}
    @Test @DisplayName("PERF-UI-06 | Open preloaded invoice list") void invoices() throws Exception {nav("PERF-UI-06",2500,"QUẢN LÝ HÓA ĐƠN","Mã HĐ","SELECT maHoaDon FROM HoaDon",false,0);}
    @Test @DisplayName("PERF-UI-07 | Filter revenue for existing paid invoice date") void revenue() throws Exception {
        LocalDate date;int count;
        try(Connection c=PerfMetrics.db();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT TOP 1 CAST(COALESCE(ngayThanhToan,ngayLap) AS date),COUNT(*) FROM HoaDon WHERE trangThai IN (N'Đã thanh toán',N'Trả một phần hàng') GROUP BY CAST(COALESCE(ngayThanhToan,ngayLap) AS date) ORDER BY 1")){assertTrue(r.next());date=r.getDate(1).toLocalDate();count=r.getInt(2);}
        String day=DATE.format(date);int expected=count;
        try{openAdmin();page("QUẢN LÝ DOANH THU");JTable t=table("Ngày");PerfMetrics.measure("PERF-UI-07",2500,()->{click(main,"Hiển thị tất cả");edt(()->{checkDialogs();var fields=components(main,JTextField.class,Component::isShowing);assertEquals(2,fields.size());fields.get(0).setText(day);fields.get(1).setText(day);return null;});},()->{click(main,"Lọc khoảng");edt(()->{checkDialogs();assertEquals(1,t.getRowCount());assertEquals(day,String.valueOf(t.getValueAt(0,0)));assertEquals(expected,Integer.parseInt(String.valueOf(t.getValueAt(0,1))));return null;});paint(main);},()->{});}finally{cleanup();}
    }
}
