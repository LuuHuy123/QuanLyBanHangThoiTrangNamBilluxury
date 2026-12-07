package performance;

import model.*;
import java.sql.*;
import java.util.*;
import java.util.function.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ResponseTimePERF {
    @BeforeAll static void guard() throws Exception {try(Connection c=PerfMetrics.db()) {}}
    static <T> void verify(List<T> rows,Function<T,String> key,Set<String> expected) {
        Set<String> actual=new HashSet<>();
        for(T row:rows) actual.add(key.apply(row));
        assertEquals(expected,actual,"Returned keys differ from independent SQL control");
        assertEquals(expected.size(),rows.size(),"Duplicate rows");
    }
    static <T> void all(String id,double ms,String sql,Supplier<List<T>> action,Function<T,String> key) throws Exception {
        Set<String> expected=PerfMetrics.keys(sql);
        PerfMetrics.measure(id,ms,()->verify(action.get(),key,expected));
    }
    @Test @DisplayName("PERF-RT-01 | JDBC connect and SELECT 1") void connection() throws Exception {
        PerfMetrics.measure("PERF-RT-01",1500,()->{try(Connection c=PerfMetrics.db();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT 1")){assertTrue(r.next());assertEquals(1,r.getInt(1));}});
    }
    @Test @DisplayName("PERF-RT-02 | Load customers") void customers() throws Exception {
        all("PERF-RT-02",1000,"SELECT maDinhDanh FROM KhachHang",KhachHang::docTuSQL,KhachHang::getMaDinhDanh);
    }
    @Test @DisplayName("PERF-RT-03 | Load active employees") void employees() throws Exception {
        all("PERF-RT-03",1500,"SELECT maDinhDanh FROM NhanVien WHERE ISNULL(trangThai,N'Đang làm')<>N'Đã nghỉ'",NhanVien::docTuSQL,NhanVien::getMaDinhDanh);
    }
    @Test @DisplayName("PERF-RT-04 | Load suppliers") void suppliers() throws Exception {
        all("PERF-RT-04",1000,"SELECT maNCC FROM NhaCungCap",NhaCungCap::docTuSQL,NhaCungCap::getMaNCC);
    }
    @Test @DisplayName("PERF-RT-05 | Load product variants") void products() throws Exception {
        all("PERF-RT-05",1500,"SELECT p.maSanPham+'|'+k.kichCo FROM SanPham p JOIN SanPhamKichCo k ON p.maSanPham=k.maSanPham",SanPham::docTuSQL,p->p.getMaSanPham()+"|"+p.getKichCo());
    }
    @Test @DisplayName("PERF-RT-06 | Load invoices with related data") void invoices() throws Exception {
        all("PERF-RT-06",2500,"SELECT maHoaDon FROM HoaDon",HoaDon::docTuSQL,HoaDon::getMaHoaDon);
    }
    @Test @DisplayName("PERF-RT-07 | Search customer by existing identifier") void customerSearch() throws Exception {
        String key=PerfMetrics.keys("SELECT TOP 1 maDinhDanh FROM KhachHang ORDER BY maDinhDanh").iterator().next();
        // Independent SQL uses the same public search specification, not the application's results.
        Set<String> expected=new HashSet<>();try(Connection c=PerfMetrics.db();PreparedStatement p=c.prepareStatement("SELECT maDinhDanh FROM KhachHang WHERE maDinhDanh LIKE ? OR hoTen LIKE ? OR soDienThoai LIKE ?")){for(int i=1;i<=3;i++)p.setString(i,"%"+key+"%");try(ResultSet r=p.executeQuery()){while(r.next())expected.add(r.getString(1));}}
        assertTrue(expected.contains(key));
        PerfMetrics.measure("PERF-RT-07",1000,()->verify(KhachHang.timKiemSQL(key),KhachHang::getMaDinhDanh,expected));
    }
    @Test @DisplayName("PERF-RT-08 | Search invoice by existing identifier") void invoiceSearch() throws Exception {
        String key=PerfMetrics.keys("SELECT TOP 1 maHoaDon FROM HoaDon ORDER BY maHoaDon").iterator().next();
        Set<String> expected=new HashSet<>();try(Connection c=PerfMetrics.db();PreparedStatement p=c.prepareStatement("SELECT maHoaDon FROM HoaDon WHERE maHoaDon LIKE ? OR maKhachHang LIKE ? OR maNhanVien LIKE ? OR trangThai LIKE ?")){for(int i=1;i<=4;i++)p.setString(i,"%"+key+"%");try(ResultSet r=p.executeQuery()){while(r.next())expected.add(r.getString(1));}}
        assertTrue(expected.contains(key));
        PerfMetrics.measure("PERF-RT-08",1500,()->verify(HoaDon.timKiemSQL(key),HoaDon::getMaHoaDon,expected));
    }
}
