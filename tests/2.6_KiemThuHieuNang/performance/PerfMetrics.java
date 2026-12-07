package performance;

import database.DBConnection;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

final class PerfMetrics {
    static final Path DIR=Path.of("out","performance-evidence");
    static final int WARMUP=3, SAMPLES=20;
    @FunctionalInterface interface Action {void run() throws Exception;}
    static Connection db() throws SQLException {
        if(!"BiluxuryDB_Test".equals(System.getenv("DB_NAME"))) throw new IllegalStateException("Use BiluxuryDB_Test only");
        Connection c=DBConnection.getConnection();
        if(c==null) throw new SQLException("JDBC connection failed");
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT DB_NAME()")) {
            if(!r.next()||!"BiluxuryDB_Test".equals(r.getString(1))) throw new SQLException("Wrong database");
        } catch(SQLException e){c.close();throw e;}
        return c;
    }
    static Set<String> keys(String sql) throws SQLException {
        Set<String> out=new HashSet<>();
        try(Connection c=db();Statement s=c.createStatement();ResultSet r=s.executeQuery(sql)) {while(r.next()) out.add(r.getString(1));}
        if(out.isEmpty()) throw new IllegalStateException("Positive control is empty: "+sql);
        return out;
    }
    static double p95(double[] sorted) {return sorted[(int)Math.ceil(.95*sorted.length)-1];}
    static void measure(String id,double limit,Action a) throws Exception {
        measure(id,limit,()->{},a,()->{});
    }
    // Setup and cleanup are outside each measured operation.
    static void measure(String id,double limit,Action before,Action a,Action after) throws Exception {
        Files.createDirectories(DIR);
        for(int i=0;i<WARMUP;i++) {try{before.run();a.run();}finally{after.run();}}
        double[] times=new double[SAMPLES]; int errors=0; StringBuilder raw=new StringBuilder("sample,elapsed_ms,status\n");
        for(int i=0;i<SAMPLES;i++) {
            before.run();
            long start=System.nanoTime(); boolean ok=true;
            try{a.run();}catch(Exception|AssertionError e){ok=false;errors++;}
            times[i]=(System.nanoTime()-start)/1_000_000.0;
            after.run();
            raw.append(String.format(Locale.ROOT,"%d,%.3f,%s%n",i+1,times[i],ok?"OK":"ERROR"));
        }
        Files.writeString(DIR.resolve(id+"-samples.csv"),raw,StandardCharsets.UTF_8);
        Arrays.sort(times); double sum=Arrays.stream(times).sum(), avg=sum/SAMPLES, p=p95(times);
        boolean ok=errors==0&&p<=limit;
        String header="id,samples,warmup,min_ms,avg_ms,p95_ms,max_ms,successful_ops_per_sec,error_rate_pct,p95_limit_ms,status\n";
        String line=String.format(Locale.ROOT,"%s,%d,%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%.0f,%s%n",id,SAMPLES,WARMUP,times[0],avg,p,times[SAMPLES-1],(SAMPLES-errors)*1000.0/sum,errors*100.0/SAMPLES,limit,ok?"PASS":"FAIL");
        Files.writeString(DIR.resolve(id+"-summary.csv"),header+line,StandardCharsets.UTF_8);
        System.out.printf(Locale.ROOT,"[%s] n=%d avg=%.2f ms p95=%.2f ms max=%.2f ms errors=%d limit=%.0f ms%n",id,SAMPLES,avg,p,times[SAMPLES-1],errors,limit);
        assertEquals(0,errors,"Incorrect results or operation errors; see sample CSV");
        assertTrue(p<=limit,"P95 exceeds predeclared project target: "+p+" ms > "+limit+" ms");
    }
}
