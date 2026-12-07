package system;

import GUI.LoginFrame;
import GUI.MainFrame;
import database.DBConnection;
import model.TaiKhoan;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.sql.*;
import java.util.Locale;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Local session and data protection checks; no existing account passwords are changed. */
class SessionDataSEC {
    @BeforeAll static void guard() throws Exception { LoginST.safeDatabase(); }
    @AfterEach void close() throws Exception { new LoginST().close(); }

    static MainFrame login(LoginFrame f, boolean admin, String user, String password) throws Exception {
        LoginST.edt(()->{
            var cards=LoginST.components(f,JButton.class,b->b.getClass().getSimpleName().equals("RoleCardButton"));
            assertEquals(2,cards.size());cards.get(admin?0:1).doClick();
            var users=LoginST.components(f,JTextField.class,t->!(t instanceof JPasswordField)&&t.isShowing());
            var passwords=LoginST.components(f,JPasswordField.class,Component::isShowing);
            assertEquals(1,users.size());assertEquals(1,passwords.size());
            users.get(0).setText(user);passwords.get(0).setText(password);return null;
        });
        SystemUI.click(f,"Đăng nhập");
        Window response=LoginST.await(()->{
            MainFrame main=LoginST.showing(MainFrame.class);if(main!=null)return main;
            JDialog d=LoginST.dialog();return d!=null&&!"Đăng nhập thành công".equals(d.getTitle())?d:null;
        },"authenticated main window");
        assertTrue(response instanceof MainFrame,"Expected successful login; inspect local dialog if rejected");
        MainFrame main=(MainFrame)response;
        LoginST.await(()->f.isDisplayable()?null:Boolean.TRUE,"old login frame disposed");
        return main;
    }
    static LoginFrame open() throws Exception {
        return LoginST.edt(()->{LoginFrame f=new LoginFrame();f.setVisible(true);return f;});
    }
    static MainFrame demo(String role) throws Exception {
        String user=switch(role){case "ADMIN"->"admin";case "STAFF"->"banhang";default->throw new IllegalArgumentException(role);};
        return login(open(),role.equals("ADMIN"),user,LoginST.password(role));
    }
    static boolean hasLabel(Container c,String text) throws Exception {
        return LoginST.edt(()->!LoginST.components(c,JLabel.class,l->l.isShowing()&&text.equals(l.getText())).isEmpty());
    }
    static boolean hasButton(Container c,String text) throws Exception {
        return LoginST.edt(()->!LoginST.components(c,JButton.class,b->b.isShowing()&&text.equals(b.getText())).isEmpty());
    }
    static LoginFrame logout(MainFrame main) throws Exception {
        SystemUI.click(main,"ĐĂNG XUẤT");
        LoginFrame next=LoginST.await(()->LoginST.showing(LoginFrame.class),"fresh login after logout");
        assertFalse(LoginST.edt(main::isDisplayable),"Old privileged frame is not disposed");
        assertNull(LoginST.edt(()->LoginST.showing(MainFrame.class)),"Main frame still visible after logout");
        return next;
    }
    static int audit(String user,String action) throws Exception {
        return SystemUI.count("SELECT COUNT(*) FROM LichSuHoatDong WHERE taiKhoan=? AND hanhDong=?",user,action);
    }
    @Test @DisplayName("SEC-SESSION-01 | Logout disposes authenticated frame") void session01() throws Exception {
        MainFrame main=demo("ADMIN");assertTrue(hasLabel(main,"Quản trị viên"));
        LoginFrame next=logout(main);AuthPasswordSEC.capture(next,"SEC-SESSION-01");
        assertEquals("Chọn vai trò đăng nhập",LoginST.edt(next::getTitle));
    }
    @Test @DisplayName("SEC-SESSION-02 | New staff login does not inherit admin privileges") void session02() throws Exception {
        MainFrame admin=demo("ADMIN");assertTrue(hasButton(admin,"QUẢN LÝ NHÂN VIÊN"));
        LoginFrame next=logout(admin);MainFrame staff=login(next,false,"banhang",LoginST.password("STAFF"));
        AuthPasswordSEC.capture(staff,"SEC-SESSION-02");
        assertFalse(admin==staff,"Previous session frame reused");assertTrue(hasLabel(staff,"Nhân viên bán hàng"));
        assertTrue(hasLabel(staff,"banhang"));assertFalse(hasLabel(staff,"Quản trị viên"));
        assertFalse(hasButton(staff,"QUẢN LÝ NHÂN VIÊN"));assertFalse(hasButton(staff,"QUẢN LÝ NHÀ CUNG CẤP"));
    }
    @Test @DisplayName("SEC-SESSION-03 | Rejected login does not create successful session or audit event") void session03() throws Exception {
        AuthPasswordSEC fixture=new AuthPasswordSEC();
        try {fixture.setup();int before=audit(fixture.phone,"Đăng nhập hệ thống");
            fixture.denied("SEC-SESSION-03",false,fixture.phone,"invalid-"+UUID.randomUUID());
            assertNull(LoginST.edt(()->LoginST.showing(MainFrame.class)));assertEquals(before,audit(fixture.phone,"Đăng nhập hệ thống"));
        } finally {fixture.cleanup();}
    }
    @Test @DisplayName("SEC-DATA-01 | Login and logout audit events omit synthetic credentials") void data01() throws Exception {
        AuthPasswordSEC fixture=new AuthPasswordSEC();
        try {fixture.setup();int loginBefore=audit(fixture.phone,"Đăng nhập hệ thống");int logoutBefore=audit(fixture.phone,"Đăng xuất hệ thống");
            MainFrame main=login(open(),false,fixture.phone,fixture.password);assertTrue(hasLabel(main,"Nhân viên bán hàng"));
            assertEquals(loginBefore+1,audit(fixture.phone,"Đăng nhập hệ thống"));logout(main);
            assertEquals(logoutBefore+1,audit(fixture.phone,"Đăng xuất hệ thống"));
            assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM LichSuHoatDong WHERE taiKhoan=? AND (CHARINDEX(?,hanhDong)>0 OR CHARINDEX(?,hanhDong)>0)",fixture.phone,fixture.password,TaiKhoan.hashSHA256(fixture.password)),"Audit action contains credential material");
            System.out.println("[SEC-DATA-01] Login/logout audit events verified; credentials not printed");
        } finally {try {new LoginST().close();} finally {fixture.cleanup();}}
    }
    @Test @DisplayName("SEC-DATA-02 | Account text representation omits password and verifier") void data02() {
        String secret="T!"+UUID.randomUUID().toString().replace("-","");
        TaiKhoan tk=new TaiKhoan("sec_model",secret,"STAFF","Synthetic user");String text=tk.toString();
        assertFalse(text.contains(secret),"Account representation exposes password");assertFalse(text.contains(tk.getMatKhauHash()),"Account representation exposes verifier");
    }
    @Test @DisplayName("SEC-DATA-03 | Help dialog must not disclose plaintext demo credentials") void data03() throws Exception {
        MainFrame main=demo("ADMIN");SystemUI.click(main,"?");JDialog d=LoginST.await(LoginST::dialog,"administrator help dialog");
        String title=LoginST.edt(d::getTitle);
        String text=LoginST.edt(()->String.join("\n",LoginST.components(d,JLabel.class,Component::isShowing).stream().map(JLabel::getText).filter(java.util.Objects::nonNull).toList()));
        LoginST.edt(()->{d.dispose();return null;});SystemUI.settled();
        assertEquals("Tài khoản ngoại lệ",title,"Expected account help dialog");
        // Never save a screenshot or print any discovered credentials.
        boolean exposed=java.util.regex.Pattern.compile("(?im)\\b(?:admin|banhang|kho|ketoan)\\s*/\\s*[^\\s<]+").matcher(text).find();
        assertFalse(exposed,"Help dialog displays plaintext demo credential pairs; values withheld");
    }
    @Test @DisplayName("SEC-DATA-04 | JDBC principal is not sysadmin or database owner (hardening)") void data04() throws Exception {
        try(Connection c=SystemUI.db();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT IS_SRVROLEMEMBER('sysadmin'),IS_MEMBER('db_owner')")){
            assertTrue(r.next());int sys=r.getInt(1);assertFalse(r.wasNull(),"Cannot determine server role");int owner=r.getInt(2);assertFalse(r.wasNull(),"Cannot determine database role");
            assertTrue(sys==0&&owner==0,"Test connection uses elevated database/server privileges (environment hardening finding)");
        }
    }
    @Test @DisplayName("SEC-DATA-05 | JDBC config requires encryption and certificate verification (hardening)") void data05() throws Exception {
        // Inspect effective connection-string configuration; not a TLS handshake test.
        var f=DBConnection.class.getDeclaredField("URL");f.setAccessible(true);
        String url=((String)f.get(null)).toLowerCase(Locale.ROOT);
        assertTrue(url.contains("encrypt=true;"),"JDBC encryption is not explicitly enabled");
        assertFalse(url.contains("trustservercertificate=true;"),"Certificate validation bypass configured (environment hardening finding)");
    }
}
