package system;

import GUI.MainFrame;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.sql.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.text.DecimalFormat;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DoanhThuST {
    static LoginST session;
    static MainFrame main;
    Container panel;
    static final DateTimeFormatter F=DateTimeFormatter.ofPattern("dd/MM/yyyy");
    record Totals(int invoices,int qty,double gross,double net) {
        Totals plus(Totals x){return new Totals(invoices+x.invoices,qty+x.qty,gross+x.gross,net+x.net);}
    }
    static final Totals ZERO=new Totals(0,0,0,0);
    @BeforeAll static void start() throws Exception {LoginST.safeDatabase();session=new LoginST();session.open();main=session.accepted("ST-DT-session","admin","ADMIN","Quản trị viên");}
    @AfterAll static void stop() throws Exception {if(session!=null)session.close();}
    @BeforeEach void setup() throws Exception {open(main);reset();}
    @AfterEach void cleanup() throws Exception {SystemUI.closeDialogs();}
    void open(MainFrame frame) throws Exception {
        SystemUI.click(frame,"QUẢN LÝ DOANH THU");
        panel=LoginST.await(()->LoginST.components(frame,JPanel.class,p->p.isShowing()&&p.getClass().getSimpleName().equals("DoanhThuPanel")).stream().findFirst().orElse(null),"revenue panel");
    }
    static String money(double x){return new DecimalFormat("#,###").format(x)+" VNĐ";}
    static LocalDate today() throws Exception {try(Connection c=SystemUI.db();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT CAST(GETDATE() AS date)")){assertTrue(r.next());return r.getDate(1).toLocalDate();}}
    // Aggregate independently at invoice level; returns are subtracted once per invoice.
    static NavigableMap<LocalDate,Totals> expected(LocalDate lo,LocalDate hi) throws Exception {
        String sql="""
            SELECT CAST(COALESCE(h.ngayThanhToan,h.ngayLap) AS date),
              COALESCE(d.qty,0)-COALESCE(r.qty,0),COALESCE(d.gross,0)-COALESCE(r.gross,0),h.thanhToan-COALESCE(r.refund,0)
            FROM HoaDon h
            OUTER APPLY (SELECT SUM(soLuong) qty,SUM(soLuong*donGia) gross FROM ChiTietHoaDon WHERE maHoaDon=h.maHoaDon) d
            OUTER APPLY (SELECT SUM(soLuongTra) qty,SUM(tienGocTra) gross,SUM(tienHoanTra) refund FROM PhieuTraHang WHERE maHoaDon=h.maHoaDon) r
            WHERE h.trangThai IN (N'Đã thanh toán',N'Trả một phần hàng')
            """;
        NavigableMap<LocalDate,Totals> m=new TreeMap<>();
        try(Connection c=SystemUI.db();Statement s=c.createStatement();ResultSet rs=s.executeQuery(sql)){
            while(rs.next()){LocalDate day=rs.getDate(1).toLocalDate();if(lo!=null&&day.isBefore(lo)||hi!=null&&day.isAfter(hi))continue;
                m.merge(day,new Totals(1,rs.getInt(2),rs.getDouble(3),Math.max(0,rs.getDouble(4))),Totals::plus);}
        }return m;
    }
    List<JTextField> fields(){var f=LoginST.components(panel,JTextField.class,Component::isShowing);assertEquals(2,f.size());return f;}
    void input(String lo,String hi) throws Exception {LoginST.edt(()->{var f=fields();f.get(0).setText(lo);f.get(1).setText(hi);return null;});SystemUI.click(panel,"Lọc khoảng");}
    void filter(LocalDate lo,LocalDate hi) throws Exception {input(lo==null?"":F.format(lo),hi==null?"":F.format(hi));SystemUI.settled();}
    void reset() throws Exception {SystemUI.click(panel,"Hiển thị tất cả");SystemUI.settled();}
    JTable table() throws Exception {return LoginST.edt(()->SystemUI.only(panel,JTable.class));}
    List<List<String>> displayed() throws Exception {return LoginST.edt(()->{JTable t=SystemUI.only(panel,JTable.class);List<List<String>> a=new ArrayList<>();for(int i=0;i<t.getRowCount();i++){List<String> row=new ArrayList<>();for(int j=0;j<5;j++)row.add(String.valueOf(t.getValueAt(i,j)));a.add(row);}return a;});}
    static List<String> values(LocalDate d,Totals t){return List.of(F.format(d),String.valueOf(t.invoices()),String.valueOf(t.qty()),money(t.gross()),money(t.net()));}
    void verify(LocalDate lo,LocalDate hi,String code,Window frame) throws Exception {
        var m=expected(lo,hi);List<List<String>> wanted=new ArrayList<>();Totals total=ZERO;for(var e:m.entrySet()){wanted.add(values(e.getKey(),e.getValue()));total=total.plus(e.getValue());}
        String count="Số kết quả tìm được: "+m.size()+" ngày | "+total.invoices()+" hóa đơn | "+total.qty()+" sản phẩm";
        String amount=": "+money(total.net());
        LoginST.screenshot(frame,code);assertEquals(wanted,displayed(),"Revenue rows");
        assertTrue(LoginST.edt(()->LoginST.components(panel,JLabel.class,l->l.isShowing()&&count.equals(l.getText())).size()==1),count);
        assertTrue(LoginST.edt(()->LoginST.components(panel,JLabel.class,l->l.isShowing()&&l.getText()!=null&&l.getText().startsWith("Tổng doanh thu ")&&l.getText().endsWith(amount)).size()==1),amount);
    }
    LocalDate existing() throws Exception {var m=expected(null,null);assertFalse(m.isEmpty(),"Seed data requires paid invoices");return m.firstKey();}
    @Test @DisplayName("ST-DT-01 | All daily revenue rows and totals") void tc01() throws Exception {verify(null,null,"ST-DT-01",main);}
    @Test @DisplayName("ST-DT-02 | Inclusive date range and reset") void tc02() throws Exception {LocalDate d=existing();filter(d,d.plusDays(7));verify(d,d.plusDays(7),"ST-DT-02-range",main);reset();verify(null,null,"ST-DT-02-reset",main);assertTrue(LoginST.edt(()->fields().stream().allMatch(f->f.getText().isEmpty())));}
    @Test @DisplayName("ST-DT-03 | One-sided date filters") void tc03() throws Exception {LocalDate d=existing();filter(d,null);verify(d,null,"ST-DT-03-from",main);filter(null,d);verify(null,d,"ST-DT-03-to",main);}
    @Test @DisplayName("ST-DT-04 | Empty date range") void tc04() throws Exception {LocalDate d=existing().minusDays(1);filter(d,d);verify(d,d,"ST-DT-04",main);assertTrue(displayed().isEmpty());}
    @Test @DisplayName("ST-DT-05 | Reject malformed and reversed ranges") void tc05() throws Exception {var before=displayed();input("abc","01/01/2025");SystemUI.dismiss(SystemUI.notice("ST-DT-05-format","Sai định dạng","Ngày lọc chưa đúng định dạng"),"Đóng");assertEquals(before,displayed());input("02/01/2025","01/01/2025");SystemUI.dismiss(SystemUI.notice("ST-DT-05-reversed","Sai định dạng","Ngày lọc chưa đúng định dạng"),"Đóng");assertEquals(before,displayed());}
    JDialog detail(LocalDate day) throws Exception {JTable t=table();int i=LoginST.edt(()->{for(int j=0;j<t.getRowCount();j++)if(F.format(day).equals(t.getValueAt(j,0)))return j;return -1;});assertTrue(i>=0);SwingUtilities.invokeLater(()->{t.setRowSelectionInterval(i,i);Rectangle r=t.getCellRect(i,0,true);t.scrollRectToVisible(r);t.dispatchEvent(new MouseEvent(t,MouseEvent.MOUSE_CLICKED,System.currentTimeMillis(),0,r.x+3,r.y+3,1,false,MouseEvent.BUTTON1));});return NhanVienST.dialogTitle("Chi tiết doanh thu");}
    @Test @DisplayName("ST-DT-06 | Daily detail reconciles with database") void tc06() throws Exception {LocalDate d=existing();filter(d,d);Totals t=expected(d,d).get(d);JDialog dlg=detail(d);LoginST.screenshot(dlg,"ST-DT-06");List<String> labels=LoginST.edt(()->LoginST.components(dlg,JLabel.class,Component::isShowing).stream().map(JLabel::getText).toList());assertTrue(labels.containsAll(List.of(F.format(d),String.valueOf(t.invoices()),money(t.gross()),"Doanh thu thực: "+money(t.net()))),"Daily detail values: "+labels);SystemUI.dismiss(dlg,"Đóng");}
    // Read the displayed chart component's backing data, never invoke its private business methods.
    static Object field(Object obj,String name) throws Exception {var f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);}
    void chart(JDialog d,boolean annual,LocalDate lo,LocalDate hi,String code) throws Exception {
        Map<String,Double> want=new LinkedHashMap<>();for(var e:expected(lo,hi).entrySet()){LocalDate day=e.getKey();String key=annual?String.valueOf(day.getYear()):day.format(DateTimeFormatter.ofPattern("MM/yyyy"));want.merge(key,e.getValue().net(),Double::sum);}
        Map<String,Double> actual=LoginST.edt(()->{JPanel p=LoginST.components(d,JPanel.class,x->x.isShowing()&&x.getClass().getSimpleName().equals("RevenueChartPanel")).get(0);Map<String,Double> m=new LinkedHashMap<>();for(Object point:(List<?>)field(p,"data")){String key=(String)field(point,"label");assertNull(m.put(key,((Number)field(point,"value")).doubleValue()));}return m;});
        LoginST.screenshot(d,code);assertEquals(want.keySet(),actual.keySet());for(String key:want.keySet())assertTrue(Math.abs(want.get(key)-actual.get(key))<0.01,"Chart amount "+key);}
    @Test @DisplayName("ST-DT-07 | Monthly and annual chart data") void tc07() throws Exception {LocalDate lo=existing(),hi=lo.plusMonths(2);filter(lo,hi);SystemUI.click(panel,"Biểu đồ");JDialog d=NhanVienST.dialogTitle("Biểu đồ doanh thu");chart(d,false,lo,hi,"ST-DT-07-month");LoginST.edt(()->{SystemUI.only(d,JComboBox.class).setSelectedItem("Theo năm");return null;});chart(d,true,lo,hi,"ST-DT-07-year");SystemUI.dismiss(d,"Đóng");}
    Set<Path> pdfs(Path dir,String prefix) throws Exception {Set<Path> result=new HashSet<>();if(Files.isDirectory(dir))try(var paths=Files.list(dir)){paths.filter(Files::isRegularFile).filter(p->p.getFileName().toString().startsWith(prefix)&&p.toString().endsWith(".pdf")).forEach(result::add);}return result;}
    void export(Container root,LocalDate d,String prefix,String code) throws Exception {Path dir=Path.of("doanhthu",d.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")));Set<Path> old=pdfs(dir,prefix);SystemUI.click(root,"Xuất doanh thu");JDialog success=NhanVienST.dialogTitle("Xuất doanh thu thành công");LoginST.screenshot(success,code+"-notice");LoginST.await(()->success.isShowing()?null:Boolean.TRUE,"export success closes");Set<Path> fresh=pdfs(dir,prefix);fresh.removeAll(old);assertEquals(1,fresh.size(),"Exactly one new export");Path p=fresh.iterator().next();try{byte[] bytes=Files.readAllBytes(p);String pdf=new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1);assertTrue(bytes.length>100&&pdf.startsWith("%PDF-")&&pdf.trim().endsWith("%%EOF"),"Complete PDF");Path evidence=Path.of("out","system-evidence",code+".pdf");Files.createDirectories(evidence.getParent());Files.copy(p,evidence,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(p);}}
    @Test @DisplayName("ST-DT-08 | Export range and daily PDF") void tc08() throws Exception {LocalDate d=existing();filter(d,d);verify(d,d,"ST-DT-08-source",main);export(panel,d,"doanh_thu_tong_hop_","ST-DT-08-range");JDialog dlg=detail(d);export(dlg,d,"doanh_thu_"+d.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))+"_","ST-DT-08-day");SystemUI.dismiss(dlg,"Đóng");}
}
