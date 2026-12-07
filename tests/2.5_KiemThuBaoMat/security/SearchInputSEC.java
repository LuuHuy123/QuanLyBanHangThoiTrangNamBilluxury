package system;

import GUI.MainFrame;
import GUI.KhachHangPanel;
import model.*;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.sql.*;
import java.util.*;
import java.util.function.Function;
import static org.junit.jupiter.api.Assertions.*;

/** Authorized local test DB only. Search checks are read-only; form checks use unique synthetic data. */
class SearchInputSEC {
    @BeforeAll static void guard() throws Exception { LoginST.safeDatabase(); }
    static String firstKey(String sql) throws Exception {
        try(Connection c=SystemUI.db(); PreparedStatement p=c.prepareStatement(sql); ResultSet r=p.executeQuery()) {
            assertTrue(r.next(), "Positive control missing in test database");
            String key=r.getString(1); assertNotNull(key); return key;
        }
    }
    static <T> void searchCheck(String label,String sql,Function<String,List<T>> search,Function<T,String> id) throws Exception {
        String key=firstKey(sql);
        List<T> positive=search.apply(key);
        assertTrue(positive.stream().anyMatch(x->key.equals(id.apply(x))), "Positive control failed: "+label);
        // Quote and a unique marker are data, not SQL syntax. No destructive SQL is used.
        String token="SEC'"+UUID.randomUUID().toString().replace("-", "");
        List<T> result=search.apply(token);
        assertTrue(result.isEmpty(), "Search with nonexistent quoted token returned unrelated rows: "+label);
        // Read-only boolean-expression probe; never execute it directly as a query.
        String probe=token+"' OR '1'='1";
        assertTrue(search.apply(probe).isEmpty(), "Unexpected search rows: "+label);
        assertTrue(search.apply(key).stream().anyMatch(x->key.equals(id.apply(x))), "Positive control after probe failed: "+label);
        System.out.println("[SEC] "+label+": positive controls and quoted-input probes completed");
    }
    @Test @DisplayName("SEC-SQL-03 | Customer search treats quotes as input") void sql03() throws Exception {
        searchCheck("KhachHang","SELECT TOP 1 maDinhDanh FROM KhachHang ORDER BY maDinhDanh",KhachHang::timKiemSQL,KhachHang::getMaDinhDanh);
    }
    @Test @DisplayName("SEC-SQL-04 | Employee search treats quotes as input") void sql04() throws Exception {
        searchCheck("NhanVien","SELECT TOP 1 maDinhDanh FROM NhanVien WHERE ISNULL(trangThai,N'Đang làm')<>N'Đã nghỉ' ORDER BY maDinhDanh",NhanVien::timKiemSQL,NhanVien::getMaDinhDanh);
    }
    @Test @DisplayName("SEC-SQL-05 | Supplier search treats quotes as input") void sql05() throws Exception {
        searchCheck("NhaCungCap","SELECT TOP 1 maNCC FROM NhaCungCap ORDER BY maNCC",NhaCungCap::timKiemSQL,NhaCungCap::getMaNCC);
    }
    @Test @DisplayName("SEC-SQL-06 | Product search treats quotes as input") void sql06() throws Exception {
        searchCheck("SanPham","SELECT TOP 1 maSanPham FROM SanPhamKichCo ORDER BY maSanPham",SanPham::timKiemSQL,SanPham::getMaSanPham);
    }
    @Test @DisplayName("SEC-SQL-07 | Invoice search treats quotes as input") void sql07() throws Exception {
        searchCheck("HoaDon","SELECT TOP 1 maHoaDon FROM HoaDon ORDER BY maHoaDon",HoaDon::timKiemSQL,HoaDon::getMaHoaDon);
    }
    void rejectCustomer(String code,String name,String points,String message) throws Exception {
        String phone;
        do {phone="09"+String.format(Locale.ROOT,"%08d",new Random().nextInt(100000000));}
        while(SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE soDienThoai=?",phone)!=0);
        final String uniquePhone=phone;
        LoginST ui=new LoginST();
        try {
            ui.open(); MainFrame main=ui.accepted(code+"-setup","admin","ADMIN","Quản trị viên");
            SystemUI.click(main,"QUẢN LÝ KHÁCH HÀNG");
            KhachHangPanel panel=LoginST.await(()->LoginST.components(main,KhachHangPanel.class,p->p.isShowing()).stream().findFirst().orElse(null),"customer panel");
            SystemUI.click(panel,"Làm Mới Form"); SystemUI.settled();
            LoginST.edt(()->{
                var f=LoginST.components(panel,JTextField.class,x->x.isShowing());
                assertEquals(4,f.size(),"Expected customer search and three form fields");
                f.get(1).setText(name); f.get(2).setText(uniquePhone); f.get(3).setText(points);return null;
            });
            AuthPasswordSEC.capture(main,code+"-form");
            SystemUI.click(panel,"Thêm Khách Hàng");
            JDialog d=LoginST.await(LoginST::dialog,"customer validation response");
            AuthPasswordSEC.capture(d,code);
            assertEquals("Lỗi nhập liệu",LoginST.edt(d::getTitle));
            String text=LoginST.edt(()->String.join(" ",LoginST.components(d,JLabel.class,x->x.isShowing()).stream().map(JLabel::getText).filter(Objects::nonNull).toList()));
            assertTrue(text.contains(message),"Actual dialog: "+text);
            SystemUI.dismiss(d,"Đóng");
            assertEquals(0,SystemUI.count("SELECT COUNT(*) FROM KhachHang WHERE soDienThoai=?",uniquePhone),"Rejected input must not create a record");
        } finally {
            try { ui.close(); } finally {
                // Phone checked absent before test; cleanup only that synthetic row.
                try(Connection c=SystemUI.db(); PreparedStatement p=SystemUI.bind(c,"DELETE FROM KhachHang WHERE soDienThoai=?",uniquePhone)){p.executeUpdate();}
            }
        }
    }
    static String name(){return "SEC Customer "+UUID.randomUUID().toString().replace("-", "");}
    @Test @DisplayName("SEC-INPUT-02 | Reject integer overflow in loyalty points") void input02() throws Exception {
        rejectCustomer("SEC-INPUT-02",name(),"2147483648","Điểm tích lũy phải là số nguyên");
    }
    @Test @DisplayName("SEC-INPUT-03 | Reject fractional loyalty points") void input03() throws Exception {
        rejectCustomer("SEC-INPUT-03",name(),"1.5","Điểm tích lũy phải là số nguyên");
    }
    @Test @DisplayName("SEC-INPUT-04 | Reject customer name longer than 100 characters") void input04() throws Exception {
        rejectCustomer("SEC-INPUT-04",name()+"A".repeat(101),"0","Tên khách hàng phải từ 2 đến 100 ký tự");
    }
    @Test @DisplayName("SEC-INPUT-05 | Reject markup characters in customer name") void input05() throws Exception {
        rejectCustomer("SEC-INPUT-05",name()+" <tag>","0","Tên khách hàng chỉ được chứa chữ cái, số và khoảng trắng");
    }
}
