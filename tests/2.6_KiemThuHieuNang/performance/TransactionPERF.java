package performance;

import model.HoaDon;
import java.sql.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Isolated sequential transaction timings. Only the application API is timed. */
class TransactionPERF {
    private static final double PRICE=100000;
    enum Kind { SAVE, PAY, PAY_POINTS, RETURN, CANCEL }
    static void require(boolean condition,String message) {if(!condition)throw new AssertionError(message);}
    static String digits(int n) {StringBuilder b=new StringBuilder();for(int i=0;i<n;i++)b.append(ThreadLocalRandom.current().nextInt(10));return b.toString();}
    static PreparedStatement bind(Connection c,String sql,Object... values) throws SQLException {
        PreparedStatement p=c.prepareStatement(sql);
        try{for(int i=0;i<values.length;i++)p.setObject(i+1,values[i]);return p;}catch(SQLException e){p.close();throw e;}
    }
    static void update(Connection c,String sql,Object... args) throws SQLException {try(PreparedStatement p=bind(c,sql,args)){p.executeUpdate();}}
    static int count(Connection c,String sql,Object... args) throws SQLException {try(PreparedStatement p=bind(c,sql,args);ResultSet r=p.executeQuery()){require(r.next(),"Missing count");return r.getInt(1);}}
    interface Check {void run(ResultSet r) throws SQLException;}
    static void row(Connection c,String sql,Check check,Object... args) throws SQLException {
        try(PreparedStatement p=bind(c,sql,args);ResultSet r=p.executeQuery()){require(r.next(),"Missing expected row");check.run(r);require(!r.next(),"Duplicate row");}
    }
    static void eq(double a,double b,String field){require(Math.abs(a-b)<0.01,"Mismatch: "+field);}
    static final class Fixture implements AutoCloseable {
        String hd,kh,sp,ncc,nv; boolean ready; HoaDon invoice;
        Fixture() throws SQLException {
            try(Connection c=PerfMetrics.db()) {
                try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT TOP 1 maDinhDanh FROM dbo.NhanVien WHERE trangThai=N'Đang làm' ORDER BY maDinhDanh")){require(r.next(),"Active employee required");nv=r.getString(1);}
                for(int i=0;i<30;i++){
                    String h="HD-"+digits(6), k="KH-"+digits(6), p="SP-"+digits(6), n="NCC-"+digits(6);
                    String kp="098"+digits(7), np="099"+digits(7), email="perf.txn."+digits(12)+"@example.com";
                    if(count(c,"SELECT COUNT(*) FROM dbo.HoaDon WHERE maHoaDon=?",h)!=0||count(c,"SELECT COUNT(*) FROM dbo.KhachHang WHERE maDinhDanh=? OR soDienThoai=?",k,kp)!=0||count(c,"SELECT COUNT(*) FROM dbo.SanPham WHERE maSanPham=?",p)!=0||count(c,"SELECT COUNT(*) FROM dbo.NhaCungCap WHERE maNCC=? OR soDienThoai=? OR email=?",n,np,email)!=0)continue;
                    hd=h;kh=k;sp=p;ncc=n;c.setAutoCommit(false);
                    try {
                        update(c,"INSERT INTO dbo.KhachHang (maDinhDanh,hoTen,soDienThoai,diemTichLuy) VALUES (?,?,?,?)",kh,"Khach hang PERF "+kh,kp,50);
                        update(c,"INSERT INTO dbo.NhaCungCap (maNCC,tenCongTy,soDienThoai,email,diaChi,nguoiLienHe) VALUES (?,?,?,?,?,?)",ncc,"NCC PERF "+ncc,np,email,"Ha Noi","Nguyen Van An");
                        update(c,"INSERT INTO dbo.SanPham (maSanPham,tenSanPham,giaNhap,giaBan,soLuongTon,loaiSanPham,thuongHieu,xuatXu,maNCC) VALUES (?,?,?,?,?,?,?,?,?)",sp,"San pham PERF "+sp,50000,PRICE,12,"Ao","PERF","Viet Nam",ncc);
                        update(c,"INSERT INTO dbo.SanPhamKichCo (maSanPham,kichCo,soLuongTon) VALUES (?,?,?),(?,?,?)",sp,"M",10,sp,"L",2);
                        c.commit();ready=true;return;
                    }catch(SQLException|RuntimeException e){c.rollback();throw e;}
                }
            }
            throw new IllegalStateException("Unable to allocate unique fixture");
        }
        void prepare(Kind kind) {
            invoice=new HoaDon(kh,nv);invoice.setMaHoaDon(hd);invoice.themSanPham(sp,"M",3,PRICE);
            if(kind==Kind.PAY_POINTS)invoice.setGiamGia(20000);
            if(kind!=Kind.SAVE)invoice.luuVaoSQL();
        }
        void action(Kind kind) throws Exception {
            switch(kind){
                case SAVE -> invoice.luuVaoSQL();
                case PAY -> invoice.xacNhanThanhToanSQL(false);
                case PAY_POINTS -> invoice.xacNhanThanhToanSQL(true);
                case RETURN -> HoaDon.traHangMotPhanSQL(hd,sp,"M",1,"PERF return",true);
                case CANCEL -> HoaDon.huyHoaDonSQL(hd,"PERF cancel");
            }
        }
        void verify(Kind kind) throws SQLException {
            String state=switch(kind){case SAVE->HoaDon.TRANG_THAI_CHO;case PAY,PAY_POINTS->HoaDon.TRANG_THAI_DA_THANH;case RETURN->HoaDon.TRANG_THAI_TRA_MOT_PHAN;case CANCEL->HoaDon.TRANG_THAI_HUY;};
            int m=kind==Kind.CANCEL?10:kind==Kind.RETURN?8:7;
            // RETURN starts from a paid invoice with no point redemption; source leaves earned points unchanged.
            int points=switch(kind){case SAVE,CANCEL->50;case PAY,RETURN->80;case PAY_POINTS->30;};
            boolean paid=kind==Kind.PAY||kind==Kind.PAY_POINTS||kind==Kind.RETURN;
            try(Connection c=PerfMetrics.db()){
                row(c,"SELECT trangThai,daTruTon,tongTien,thanhToan,diemSuDung,tienDoiDiem,ngayThanhToan FROM dbo.HoaDon WHERE maHoaDon=? AND maKhachHang=?",r->{
                    require(state.equals(r.getString(1)),"Invoice state");require(r.getBoolean(2)==(kind!=Kind.CANCEL),"Stock reservation flag");eq(300000,r.getDouble(3),"Gross");eq(kind==Kind.PAY_POINTS?230000:300000,r.getDouble(4),"Net");eq(kind==Kind.PAY_POINTS?50:0,r.getInt(5),"Used points");eq(kind==Kind.PAY_POINTS?50000:0,r.getDouble(6),"Point value");require((r.getTimestamp(7)!=null)==paid,"Payment timestamp");},hd,kh);
                row(c,"SELECT soLuong,donGia FROM dbo.ChiTietHoaDon WHERE maHoaDon=? AND maSanPham=? AND kichCo='M'",r->{eq(3,r.getInt(1),"Quantity");eq(PRICE,r.getDouble(2),"Unit price");},hd,sp);
                row(c,"SELECT soLuongTon FROM dbo.SanPhamKichCo WHERE maSanPham=? AND kichCo='M'",r->eq(m,r.getInt(1),"M stock"),sp);
                row(c,"SELECT soLuongTon FROM dbo.SanPhamKichCo WHERE maSanPham=? AND kichCo='L'",r->eq(2,r.getInt(1),"L stock"),sp);
                row(c,"SELECT soLuongTon FROM dbo.SanPham WHERE maSanPham=?",r->eq(m+2,r.getInt(1),"Total stock"),sp);
                row(c,"SELECT diemTichLuy FROM dbo.KhachHang WHERE maDinhDanh=?",r->eq(points,r.getInt(1),"Customer points"),kh);
                eq(kind==Kind.RETURN?1:0,count(c,"SELECT COUNT(*) FROM dbo.PhieuTraHang WHERE maHoaDon=?",hd),"Return count");
                if(kind==Kind.RETURN)row(c,"SELECT soLuongTra,tienGocTra,tienHoanTra,congLaiTonKho FROM dbo.PhieuTraHang WHERE maHoaDon=? AND maSanPham=?",r->{eq(1,r.getInt(1),"Return quantity");eq(PRICE,r.getDouble(2),"Return gross");eq(PRICE,r.getDouble(3),"Refund");require(r.getBoolean(4),"Restock flag");},hd,sp);
            }
        }
        public void close() throws SQLException {
            if(!ready)return;
            try(Connection c=PerfMetrics.db()){
                c.setAutoCommit(false);
                try{
                    update(c,"DELETE FROM dbo.PhieuTraHang WHERE maHoaDon=? AND EXISTS (SELECT 1 FROM dbo.HoaDon h WHERE h.maHoaDon=PhieuTraHang.maHoaDon AND h.maKhachHang=?)",hd,kh);
                    update(c,"DELETE FROM dbo.ChiTietHoaDon WHERE maHoaDon=? AND EXISTS (SELECT 1 FROM dbo.HoaDon h WHERE h.maHoaDon=ChiTietHoaDon.maHoaDon AND h.maKhachHang=?)",hd,kh);
                    update(c,"DELETE FROM dbo.HoaDon WHERE maHoaDon=? AND maKhachHang=?",hd,kh);
                    update(c,"DELETE FROM dbo.SanPhamKichCo WHERE maSanPham=? AND EXISTS (SELECT 1 FROM dbo.SanPham p WHERE p.maSanPham=SanPhamKichCo.maSanPham AND p.maNCC=?)",sp,ncc);
                    update(c,"DELETE FROM dbo.SanPham WHERE maSanPham=? AND maNCC=?",sp,ncc);
                    update(c,"DELETE FROM dbo.NhaCungCap WHERE maNCC=?",ncc);
                    update(c,"DELETE FROM dbo.KhachHang WHERE maDinhDanh=?",kh);
                    c.commit();ready=false;
                }catch(SQLException|RuntimeException e){c.rollback();throw e;}
            }
        }
    }
    record Sample(double elapsed,String status,String stage,String error){}
    static Sample sample(Kind kind) throws Exception {
        try(Fixture f=new Fixture()){
            f.prepare(kind);
            if(kind==Kind.RETURN)f.invoice.xacNhanThanhToanSQL(false);
            long start=System.nanoTime();
            try{f.action(kind);}catch(Exception|AssertionError e){return new Sample((System.nanoTime()-start)/1e6,"ERROR","operation",e.getClass().getSimpleName());}
            double elapsed=(System.nanoTime()-start)/1e6;
            try{f.verify(kind);}catch(Exception|AssertionError e){return new Sample(elapsed,"ERROR","validation",e.getClass().getSimpleName());}
            return new Sample(elapsed,"OK","none","none");
        }
    }
    static void run(String id,Kind kind,double limit) throws Exception {
        require(!ConcurrentLoadPERF.previousTimeout,"A previous load worker did not terminate; restart JVM before write tests");
        Files.createDirectories(PerfMetrics.DIR);
        for(int i=0;i<PerfMetrics.WARMUP;i++){
            Sample s=sample(kind);require(s.status().equals("OK"),"Warm-up failed: "+s.stage()+" / "+s.error());
        }
        List<Sample> samples=new ArrayList<>();
        StringBuilder raw=new StringBuilder("sample,elapsed_ms,status,failure_stage,error_type\n");
        Path rawPath=PerfMetrics.DIR.resolve(id+"-samples.csv");
        Files.writeString(rawPath,raw,StandardCharsets.UTF_8);
        for(int i=0;i<PerfMetrics.SAMPLES;i++){
            Sample s=sample(kind);samples.add(s);
            Files.writeString(rawPath,String.format(Locale.ROOT,"%d,%.3f,%s,%s,%s%n",i+1,s.elapsed(),s.status(),s.stage(),s.error()),StandardCharsets.UTF_8,StandardOpenOption.APPEND);
        }
        int n=samples.size(),success=(int)samples.stream().filter(s->s.status().equals("OK")).count();
        double[] t=samples.stream().mapToDouble(Sample::elapsed).sorted().toArray();double sum=Arrays.stream(t).sum(),p=PerfMetrics.p95(t);
        boolean pass=success==n&&p<=limit;
        String header="id,samples,warmup,min_ms,avg_ms,p95_ms,max_ms,successful_ops_per_sec,error_rate_pct,p95_limit_ms,status\n";
        String line=String.format(Locale.ROOT,"%s,%d,%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%.0f,%s%n",id,n,PerfMetrics.WARMUP,t[0],sum/n,p,t[n-1],success*1000.0/sum,(n-success)*100.0/n,limit,pass?"PASS":"FAIL");
        Files.writeString(PerfMetrics.DIR.resolve(id+"-summary.csv"),header+line,StandardCharsets.UTF_8);
        System.out.printf(Locale.ROOT,"[%s] n=%d avg=%.2f ms p95=%.2f ms max=%.2f ms errors=%d limit=%.0f ms%n",id,n,sum/n,p,t[n-1],n-success,limit);
        assertEquals(n,success,"Transaction or validation failed; inspect sample CSV");assertTrue(p<=limit,"P95 exceeds proposed threshold");
    }
    @BeforeAll static void guard() throws Exception {try(Connection c=PerfMetrics.db()) {}}
    @Test @DisplayName("PERF-TXN-01 | Save invoice and reserve stock") void save() throws Exception {run("PERF-TXN-01",Kind.SAVE,1500);}
    @Test @DisplayName("PERF-TXN-02 | Pay invoice without points") void pay() throws Exception {run("PERF-TXN-02",Kind.PAY,2000);}
    @Test @DisplayName("PERF-TXN-03 | Pay invoice with points and discount") void payPoints() throws Exception {run("PERF-TXN-03",Kind.PAY_POINTS,2000);}
    @Test @DisplayName("PERF-TXN-04 | Partial return with restocking") void returns() throws Exception {run("PERF-TXN-04",Kind.RETURN,2000);}
    @Test @DisplayName("PERF-TXN-05 | Cancel invoice and release stock") void cancel() throws Exception {run("PERF-TXN-05",Kind.CANCEL,1500);}
}
