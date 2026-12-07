package system;

import GUI.LoginFrame;
import GUI.MainFrame;
import model.TaiKhoan;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.sql.*;
import java.nio.file.*;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;

/** Security tests against the local, explicitly selected test database only. */
class AuthPasswordSEC {
    String id, phone, card, email, accountId, password;
    boolean ready;
    LoginST ui;
    @BeforeAll static void guard() throws Exception { LoginST.safeDatabase(); }
    static String digits(int n) {StringBuilder b=new StringBuilder("0");for(int i=1;i<n;i++) b.append(ThreadLocalRandom.current().nextInt(10));return b.toString();}
    static void exec(Connection c,String sql,Object... args) throws Exception {try(PreparedStatement p=SystemUI.bind(c,sql,args)){p.executeUpdate();}}
    @BeforeEach void setup() throws Exception {
        String k=UUID.randomUUID().toString().replace("-","");
        do { id="NV-S"+UUID.randomUUID().toString().replace("-","").substring(0,5).toUpperCase(java.util.Locale.ROOT); }
        while(SystemUI.count("SELECT (SELECT COUNT(*) FROM NhanVien WHERE maDinhDanh=?)+(SELECT COUNT(*) FROM NhanVienNghiViec WHERE maDinhDanh=?)",id,id)!=0);
        accountId="TK-"+k.substring(10,18).toUpperCase(java.util.Locale.ROOT);email="sec-"+k+"@example.test";password="T!"+k.substring(0,14);
        do{phone=digits(10);}while(SystemUI.count("SELECT (SELECT COUNT(*) FROM NhanVien WHERE soDienThoai=?)+(SELECT COUNT(*) FROM TaiKhoan WHERE tenDangNhap=?)+(SELECT COUNT(*) FROM NhanVienNghiViec WHERE soDienThoai=?)+(SELECT COUNT(*) FROM LichSuHoatDong WHERE taiKhoan=?)",phone,phone,phone,phone)!=0);
        do{card=digits(12);}while(SystemUI.count("SELECT COUNT(*) FROM NhanVien WHERE cccd=?",card)!=0);
        assertEquals(0,SystemUI.count("SELECT (SELECT COUNT(*) FROM NhanVien WHERE maDinhDanh=? OR email=?)+(SELECT COUNT(*) FROM TaiKhoan WHERE maTaiKhoan=? OR email=?)",id,email,accountId,email));
        try(Connection c=SystemUI.db()){c.setAutoCommit(false);try{
            exec(c,"INSERT INTO NhanVien(maDinhDanh,hoTen,soDienThoai,diaChi,ngaySinh,ngayVaoLam,email,cccd,chucVu,luong,trangThai) VALUES(?,?,?,N'Ha Noi',N'01/01/1995',N'01/01/2025',?,?,N'Nhân viên bán hàng',25000,N'Đang làm')",id,"SEC Synthetic",phone,email,card);
            exec(c,"INSERT INTO TaiKhoan(maTaiKhoan,tenDangNhap,matKhau,vaiTro,hoTen,email,trangThai) VALUES(?,?,?,'STAFF',N'SEC Synthetic',?,1)",accountId,phone,TaiKhoan.hashSHA256(password),email);c.commit();ready=true;
        }catch(Exception e){c.rollback();throw e;}}
    }
    @AfterEach void cleanup() throws Exception {
        try{if(ui!=null)ui.close();}finally{if(ready)try(Connection c=SystemUI.db()){c.setAutoCommit(false);try{
            exec(c,"DELETE FROM LichSuHoatDong WHERE taiKhoan=?",phone);
            exec(c,"DELETE FROM LichLamNhanVien WHERE maNhanVien=?",id);
            exec(c,"DELETE FROM TaiKhoan WHERE tenDangNhap=? AND email=?",phone,email);
            exec(c,"DELETE FROM NhanVien WHERE maDinhDanh=? AND email=?",id,email);c.commit();
        }catch(Exception e){c.rollback();throw e;}}}
    }
    void lock() throws Exception {try(Connection c=SystemUI.db()){exec(c,"UPDATE TaiKhoan SET trangThai=0 WHERE maTaiKhoan=? AND email=?",accountId,email);}}
    int active() throws Exception{return SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE maTaiKhoan=? AND trangThai=1",accountId);}
    boolean hashUnchanged() throws Exception{return SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE maTaiKhoan=? AND matKhau=?",accountId,TaiKhoan.hashSHA256(password))==1;}
    static void capture(Window w,String code) throws Exception {
        Rectangle bounds=LoginST.edt(()->new Rectangle(w.getLocationOnScreen(),w.getSize()));
        Rectangle visible=bounds.intersection(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()));
        if(visible.isEmpty())throw new AssertionError("Evidence window outside desktop");
        Path dir=Path.of("out","security-evidence");Files.createDirectories(dir);
        ImageIO.write(new Robot().createScreenCapture(visible),"png",dir.resolve(code+".png").toFile());
    }
    void enter(boolean admin,String user,String pass) throws Exception{ui=new LoginST();ui.open();ui.enter(admin,user,pass);}
    // Observe all sequential modal responses (locked-account warning may be followed by another dialog).
    void denied(String code,boolean admin,String user,String pass) throws Exception {
        enter(admin,user,pass);boolean rejected=false;
        for(int i=0;i<5;i++){
            final boolean seen=rejected;
            Window response=LoginST.await(()->{MainFrame main=LoginST.showing(MainFrame.class);if(main!=null)return main;JDialog d=LoginST.dialog();if(d!=null)return d;return seen?LoginST.showing(LoginFrame.class):null;},"authentication response");
            if(response instanceof MainFrame){fail("Authentication unexpectedly opened main application");}
            if(response instanceof LoginFrame){assertTrue(rejected);return;}
            JDialog d=(JDialog)response;String title=LoginST.edt(d::getTitle);
            if("Đăng nhập thành công".equals(title)){capture(d,code+"-unexpected-success");LoginST.await(()->LoginST.showing(MainFrame.class),"unexpected main frame");fail("Authentication accepted credentials that should be rejected");}
            capture(d,code+"-"+(i+1));
            assertTrue(java.util.Set.of("Tài khoản bị khóa","Đăng nhập thất bại","Sai vai trò","Thiếu thông tin").contains(title),"Unexpected authentication dialog: "+title);
            SystemUI.dismiss(d,"Đã hiểu");rejected=true;
            // Barrier queued behind the modal callback. A subsequent modal will be observed in next iteration.
            SystemUI.settled();
        }
        fail("Too many authentication dialogs");
    }
    @Test @DisplayName("SEC-AUTH-01 | Locked account rejects its current password") void auth01() throws Exception {lock();denied("SEC-AUTH-01",false,phone,password);assertEquals(0,active());}
    @Test @DisplayName("SEC-AUTH-02 | Locked employee cannot use alternate identity credential") void auth02() throws Exception {lock();denied("SEC-AUTH-02",false,phone,card);assertEquals(0,active());assertTrue(hashUnchanged(),"Locked account credential must remain unchanged");}
    @Test @DisplayName("SEC-AUTH-03 | Old employee credential must not bypass changed password") void auth03() throws Exception {
        // Prepare the synthetic account with its former credential, then change it through the model.
        try(Connection c=SystemUI.db()){exec(c,"UPDATE TaiKhoan SET matKhau=? WHERE maTaiKhoan=? AND email=?",TaiKhoan.hashSHA256(card),accountId,email);}
        TaiKhoan account=TaiKhoan.docTuSQL().stream().filter(t->accountId.equals(t.getMaTaiKhoan())).findFirst().orElseThrow(()->new AssertionError("Synthetic account missing"));
        account.doiMatKhau(card,password);account.capNhatMatKhauSQL();
        assertTrue(hashUnchanged(),"New password verifier must be persisted before login probe");
        denied("SEC-AUTH-03",false,phone,card);assertTrue(hashUnchanged(),"Existing password must remain unchanged");
    }
    @Test @DisplayName("SEC-AUTH-04 | Staff cannot authenticate in administrator role") void auth04() throws Exception {denied("SEC-AUTH-04",true,phone,password);assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE maTaiKhoan=? AND vaiTro='STAFF'",accountId));}
    @Test @DisplayName("SEC-SQL-01 | SQL-like username is rejected as literal input") void sql01() throws Exception {denied("SEC-SQL-01",false,phone+"' OR '1'='1",password);assertTrue(hashUnchanged());}
    @Test @DisplayName("SEC-SQL-02 | SQL-like password is rejected as literal input") void sql02() throws Exception {denied("SEC-SQL-02",false,phone,"' OR '1'='1");assertTrue(hashUnchanged());}
    @Test @DisplayName("SEC-PWD-01 | Stored password is not plaintext") void pwd01() throws Exception {
        String user="sec"+id.substring(4);TaiKhoan t=new TaiKhoan(user,password,"STAFF","SEC Synthetic", "p-"+email);
        assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE maTaiKhoan=? OR tenDangNhap=?",t.getMaTaiKhoan(),user));
        try{t.luuVaoSQL();assertEquals(1,SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE maTaiKhoan=? AND tenDangNhap=? AND LEN(matKhau)=64",t.getMaTaiKhoan(),user));assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM TaiKhoan WHERE maTaiKhoan=? AND matKhau=?",t.getMaTaiKhoan(),password));}
        finally{try(Connection c=SystemUI.db()){exec(c,"DELETE FROM TaiKhoan WHERE maTaiKhoan=? AND tenDangNhap=? AND email=?",t.getMaTaiKhoan(),user,"p-"+email);}}
    }
    @Test @DisplayName("SEC-PWD-02 | Equal passwords must have distinct salted verifiers") void pwd02() throws Exception {
        // Two newly constructed real model accounts, never stored; don't print hash or secret.
        TaiKhoan a=new TaiKhoan("seca"+id.substring(4),password,"STAFF","SEC Synthetic A");
        TaiKhoan b=new TaiKhoan("secb"+id.substring(4),password,"STAFF","SEC Synthetic B");
        assertFalse(a.getMatKhauHash().equals(b.getMatKhauHash()),"Equal passwords produce identical verifiers (no per-account salt observed)");
    }
    @Test @DisplayName("SEC-PWD-03 | Password field masks typed characters") void pwd03() throws Exception {
        ui=new LoginST();ui.open();LoginFrame f=LoginST.edt(()->LoginST.showing(LoginFrame.class));
        LoginST.edt(()->{LoginST.components(f,JButton.class,b->b.getClass().getSimpleName().equals("RoleCardButton")).get(1).doClick();JPasswordField p=SystemUI.only(f,JPasswordField.class);p.setText(password);assertTrue(p.echoCharIsSet(),"Password not masked");return null;});capture(f,"SEC-PWD-03");
    }
    @Test @DisplayName("SEC-INPUT-01 | Overlong username rejected without login") void input01() throws Exception {denied("SEC-INPUT-01",false,"x".repeat(256),password);assertTrue(hashUnchanged());}
}
