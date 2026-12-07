package system;

import GUI.MainFrame;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.sql.*;
import java.text.DecimalFormat;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class DashboardST {
    static LoginST session;
    static MainFrame main;
    @BeforeAll static void start() throws Exception {
        LoginST.safeDatabase(); session=new LoginST();session.open();
        main=session.accepted("ST-DB-session","admin","ADMIN","Quản trị viên");
    }
    @AfterAll static void stop() throws Exception {if(session!=null)session.close();}
    @AfterEach void clear() throws Exception {SystemUI.closeDialogs();}
    static final String TODAY="""
        SELECT COALESCE(SUM(CASE WHEN h.thanhToan-COALESCE(t.refund,0)>0 THEN h.thanhToan-COALESCE(t.refund,0) ELSE 0 END),0), COUNT(*)
        FROM HoaDon h LEFT JOIN (SELECT maHoaDon,SUM(tienHoanTra) refund FROM PhieuTraHang GROUP BY maHoaDon) t ON h.maHoaDon=t.maHoaDon
        WHERE h.trangThai IN (N'Đã thanh toán',N'Trả một phần hàng')
        AND CONVERT(date,COALESCE(h.ngayThanhToan,h.ngayLap))=CONVERT(date,GETDATE())
        """;
    static final String LOW="SELECT COUNT(*) FROM SanPhamKichCo WHERE trangThai=N'Đang bán' AND soLuongTon<=5";
    static String money(double n){return new DecimalFormat("#,###").format(n)+"đ";}
    JLabel label(String text){return LoginST.components(main,JLabel.class,l->l.isShowing()&&text.equals(l.getText())).stream().findFirst().orElseThrow(()->new AssertionError("Label missing: "+text));}
    void metric(String title,String expected,String code) throws Exception {
        // The dashboard may refresh every five seconds. Resolve both labels on the EDT.
        String actual=LoginST.edt(()->{
            JLabel l=label(title);Container card=l.getParent().getParent();
            java.util.List<JLabel> vals=LoginST.components(card,JLabel.class,x->x.isShowing()&&x.getFont().getSize()==25);
            assertEquals(1,vals.size(),"Dashboard value for "+title);return vals.get(0).getText();
        });
        LoginST.screenshot(main,code);assertEquals(expected,actual,title);
    }
    @Test @DisplayName("ST-DB-01 | Today's net revenue") void tc01() throws Exception {
        try(Connection c=SystemUI.db();Statement s=c.createStatement();ResultSet r=s.executeQuery(TODAY)){assertTrue(r.next());metric("DOANH THU HÔM NAY",money(r.getDouble(1)),"ST-DB-01");}
    }
    @Test @DisplayName("ST-DB-02 | Today's paid invoice count") void tc02() throws Exception {
        try(Connection c=SystemUI.db();Statement s=c.createStatement();ResultSet r=s.executeQuery(TODAY)){assertTrue(r.next());metric("HÓA ĐƠN HÔM NAY",r.getInt(2)+" đơn","ST-DB-02");}
    }
    @Test @DisplayName("ST-DB-03 | Low stock count") void tc03() throws Exception {metric("CẢNH BÁO HẾT HÀNG",SystemUI.count(LOW)+" sản phẩm","ST-DB-03");}
    @Test @DisplayName("ST-DB-04 | Active product models") void tc04() throws Exception {metric("SẢN PHẨM KINH DOANH",SystemUI.count("SELECT COUNT(DISTINCT maSanPham) FROM SanPhamKichCo WHERE trangThai=N'Đang bán'")+" mẫu","ST-DB-04");}
    void openList(String title) throws Exception {
        // Resolve the button in the same header as its label, not by the ambiguous text alone.
        JButton b=LoginST.edt(()->LoginST.button(label(title).getParent(),"Xem tất cả"));LoginST.click(b);
    }
    Map<String,String> sqlRows(String sql,boolean low) throws Exception {
        Map<String,String> m=new HashMap<>();try(Connection c=SystemUI.db();Statement s=c.createStatement();ResultSet r=s.executeQuery(sql)){
            while(r.next()){
                String key=r.getString(1)+(low?"|"+r.getString(3):"");
                String value=low?r.getString(2)+"|"+r.getInt(4)+"|"+r.getString(5):r.getString(2)+"|"+r.getInt(3)+"|"+money(r.getDouble(4));
                assertNull(m.put(key,value),"Duplicate SQL key "+key);
            }
        }return m;
    }
    void list(String code,String label,String prefix,String sql,boolean low) throws Exception {
        Map<String,String> expected=sqlRows(sql,low);openList(label);
        JDialog d=LoginST.await(LoginST::dialog,"dashboard list");LoginST.screenshot(d,code);
        assertTrue(LoginST.edt(d::getTitle).startsWith(prefix));
        Map<String,String> actual=LoginST.edt(()->{
            JTable t=SystemUI.only(d,JTable.class);Map<String,String> m=new HashMap<>();
            for(int i=0;i<t.getRowCount();i++){
                String key=t.getValueAt(i,0)+(low?"|"+t.getValueAt(i,2):"");
                String value=low?t.getValueAt(i,1)+"|"+t.getValueAt(i,3)+"|"+t.getValueAt(i,4):t.getValueAt(i,1)+"|"+t.getValueAt(i,2)+"|"+t.getValueAt(i,3);
                assertNull(m.put(key,value),"Duplicate UI key "+key);
            }return m;
        });
        assertEquals(expected,actual);SystemUI.dismiss(d,"Đóng");
    }
    @Test @DisplayName("ST-DB-05 | Low stock detail list") void tc05() throws Exception {
        list("ST-DB-05","!  Cảnh báo tồn kho","Tất cả sản phẩm sắp hết", """
            SELECT p.maSanPham,p.tenSanPham,k.kichCo,k.soLuongTon,k.trangThai FROM SanPham p JOIN SanPhamKichCo k ON p.maSanPham=k.maSanPham WHERE k.trangThai=N'Đang bán' AND k.soLuongTon<=5
            """,true);
    }
    @Test @DisplayName("ST-DB-06 | Best seller detail list") void tc06() throws Exception {
        list("ST-DB-06","Sản phẩm bán chạy","Tất cả sản phẩm bán chạy", """
            SELECT p.maSanPham,p.tenSanPham,SUM(ct.soLuong-COALESCE(t.qty,0)),SUM(ct.soLuong*ct.donGia-COALESCE(t.amount,0))
            FROM HoaDon h JOIN ChiTietHoaDon ct ON h.maHoaDon=ct.maHoaDon JOIN SanPham p ON p.maSanPham=ct.maSanPham
            OUTER APPLY (SELECT SUM(r.soLuongTra) qty,SUM(r.tienGocTra) amount FROM PhieuTraHang r WHERE r.maHoaDon=ct.maHoaDon AND r.maSanPham=ct.maSanPham AND COALESCE(r.kichCo,'M')=COALESCE(ct.kichCo,'M')) t
            WHERE h.trangThai IN (N'Đã thanh toán',N'Trả một phần hàng') GROUP BY p.maSanPham,p.tenSanPham HAVING SUM(ct.soLuong-COALESCE(t.qty,0))>100
            """,false);
    }
}
