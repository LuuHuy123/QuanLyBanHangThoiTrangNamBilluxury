package performance;

import model.*;
import java.sql.Connection;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Bounded, read-only concurrent application-model workload on the test database. */
class ConcurrentLoadPERF {
    record Work(String name, PerfMetrics.Action action) {}
    record Sample(int worker,int sequence,String operation,double ms,String status,double startSeconds) {}
    static volatile boolean previousTimeout;
    @BeforeAll static void guard() throws Exception {try(Connection c=PerfMetrics.db()) {}}

    static List<Work> workload(boolean invoiceOnly) throws Exception {
        Set<String> invoices=Set.copyOf(PerfMetrics.keys("SELECT maHoaDon FROM HoaDon"));
        Work hd=new Work("invoice_list",()->ResponseTimePERF.verify(HoaDon.docTuSQL(),HoaDon::getMaHoaDon,invoices));
        if(invoiceOnly)return List.of(hd);
        Set<String> customers=Set.copyOf(PerfMetrics.keys("SELECT maDinhDanh FROM KhachHang"));
        Set<String> products=Set.copyOf(PerfMetrics.keys("SELECT p.maSanPham+'|'+k.kichCo FROM SanPham p JOIN SanPhamKichCo k ON p.maSanPham=k.maSanPham"));
        Set<String> suppliers=Set.copyOf(PerfMetrics.keys("SELECT maNCC FROM NhaCungCap"));
        return List.of(new Work("customer_list",()->ResponseTimePERF.verify(KhachHang.docTuSQL(),KhachHang::getMaDinhDanh,customers)),
            new Work("product_variants",()->ResponseTimePERF.verify(SanPham.docTuSQL(),p->p.getMaSanPham()+"|"+p.getKichCo(),products)),
            new Work("supplier_list",()->ResponseTimePERF.verify(NhaCungCap.docTuSQL(),NhaCungCap::getMaNCC,suppliers)),hd);
    }
    static void runLoad(String id,int workers,int iterations,double limit,boolean invoices) throws Exception {
        runLoad(id,workers,iterations,limit,invoices,0,120);
    }
    static void runLoad(String id,int workers,int iterations,double limit,boolean invoices,int pauseSeconds,int timeoutSeconds) throws Exception {
        assertTrue(!previousTimeout,"Previous workload did not terminate; restart JVM before continuing");
        try(Connection c=PerfMetrics.db()){}
        List<Work> work=workload(invoices);
        for(Work w:work)for(int i=0;i<3;i++)w.action().run();
        Files.createDirectories(PerfMetrics.DIR);
        var samples=new ConcurrentLinkedQueue<Sample>();
        CountDownLatch ready=new CountDownLatch(workers),start=new CountDownLatch(1);
        ExecutorService pool=Executors.newFixedThreadPool(workers,r->{Thread t=new Thread(r,"billuxury-perf-worker");t.setDaemon(true);return t;});
        List<Future<?>> jobs=new ArrayList<>();
        long begin=0,end=0; boolean completed=false;
        long[] epoch={0}; // Published to workers by the start latch.
        try {
            for(int n=0;n<workers;n++) {
                final int worker=n;
                jobs.add(pool.submit(()->{
                    ready.countDown();start.await();
                    for(int i=0;i<iterations;i++) {
                        if(Thread.currentThread().isInterrupted())break;
                        Work w=work.get((i+worker)%work.size());
                        long t=System.nanoTime();String status="OK";
                        try{w.action().run();}catch(Exception|AssertionError e){status="ERROR_"+e.getClass().getSimpleName();}
                        samples.add(new Sample(worker+1,i+1,w.name(),(System.nanoTime()-t)/1_000_000.0,status,(t-epoch[0])/1e9));
                        if(pauseSeconds>0 && i+1<iterations)TimeUnit.SECONDS.sleep(pauseSeconds);
                    }
                    return null;
                }));
            }
            if(!ready.await(10,TimeUnit.SECONDS))throw new TimeoutException("Worker startup");
            begin=System.nanoTime();epoch[0]=begin;start.countDown();
            long deadline=begin+TimeUnit.SECONDS.toNanos(timeoutSeconds);
            for(Future<?> f:jobs)f.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
            end=System.nanoTime(); completed=true;
        } catch(TimeoutException e) {end=System.nanoTime();System.out.println("["+id+"] Workload timed out");}
        finally {
            if(!completed)for(Future<?> f:jobs)f.cancel(true);
            pool.shutdownNow();
            if(!pool.awaitTermination(10,TimeUnit.SECONDS))previousTimeout=true;
        }
        List<Sample> rows=new ArrayList<>(samples);rows.sort(Comparator.comparingInt(Sample::worker).thenComparingInt(Sample::sequence));
        StringBuilder raw=new StringBuilder("worker,sequence,operation,elapsed_ms,status,start_seconds\n");
        for(Sample s:rows)raw.append(String.format(Locale.ROOT,"%d,%d,%s,%.3f,%s,%.3f%n",s.worker(),s.sequence(),s.operation(),s.ms(),s.status(),s.startSeconds()));
        Files.writeString(PerfMetrics.DIR.resolve(id+"-samples.csv"),raw,StandardCharsets.UTF_8);
        int planned=workers*iterations,success=(int)rows.stream().filter(s->s.status().equals("OK")).count();
        double[] times=rows.stream().mapToDouble(Sample::ms).sorted().toArray();
        double min=times.length==0?Double.NaN:times[0],max=times.length==0?Double.NaN:times[times.length-1];
        double avg=Arrays.stream(times).average().orElse(Double.NaN),p=times.length==0?Double.NaN:PerfMetrics.p95(times);
        double seconds=begin==0?Double.NaN:(end-begin)/1e9;
        boolean pass=completed&&!previousTimeout&&success==planned&&p<=limit;
        String header="id,workers,planned_ops,completed_ops,warmup,min_ms,avg_ms,p95_ms,max_ms,successful_ops_per_sec,error_rate_pct,p95_limit_ms,status,wall_seconds,failed_ops,incomplete_ops\n";
        String line=String.format(Locale.ROOT,"%s,%d,%d,%d,%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%.0f,%s,%.3f,%d,%d%n",id,workers,planned,rows.size(),3*work.size(),min,avg,p,max,success/seconds,100.0*(planned-success)/planned,limit,pass?"PASS":"FAIL",seconds,rows.size()-success,planned-rows.size());
        Files.writeString(PerfMetrics.DIR.resolve(id+"-summary.csv"),header+line,StandardCharsets.UTF_8);
        StringBuilder by=new StringBuilder("operation,completed_ops,successful_ops,avg_ms,p95_ms,max_ms\n");
        for(Work w:work){List<Sample> sub=rows.stream().filter(s->s.operation().equals(w.name())).toList();double[] a=sub.stream().mapToDouble(Sample::ms).sorted().toArray();by.append(String.format(Locale.ROOT,"%s,%d,%d,%.3f,%.3f,%.3f%n",w.name(),a.length,sub.stream().filter(s->s.status().equals("OK")).count(),Arrays.stream(a).average().orElse(Double.NaN),a.length==0?Double.NaN:PerfMetrics.p95(a),a.length==0?Double.NaN:a[a.length-1]));}
        Files.writeString(PerfMetrics.DIR.resolve(id+"-operations.csv"),by,StandardCharsets.UTF_8);
        if(pauseSeconds>0){
            // Equal-count sequence phases per worker; not fixed wall-clock windows.
            StringBuilder phases=new StringBuilder("phase,first_sequence,last_sequence,planned_ops,completed_ops,successful_ops,avg_ms,p95_ms,max_ms,first_start_seconds,last_end_seconds\n");
            for(int low=1;low<=iterations;low+=20){
                final int lo=low,hi=Math.min(iterations,low+19);
                List<Sample> sub=rows.stream().filter(s->s.sequence()>=lo&&s.sequence()<=hi).toList();
                double[] a=sub.stream().mapToDouble(Sample::ms).sorted().toArray();
                phases.append(String.format(Locale.ROOT,"%d,%d,%d,%d,%d,%d,%.3f,%.3f,%.3f,%.3f,%.3f%n",(lo-1)/20+1,lo,hi,workers*(hi-lo+1),a.length,sub.stream().filter(s->s.status().equals("OK")).count(),Arrays.stream(a).average().orElse(Double.NaN),a.length==0?Double.NaN:PerfMetrics.p95(a),a.length==0?Double.NaN:a[a.length-1],sub.stream().mapToDouble(Sample::startSeconds).min().orElse(Double.NaN),sub.stream().mapToDouble(s->s.startSeconds()+s.ms()/1000).max().orElse(Double.NaN)));
            }
            Files.writeString(PerfMetrics.DIR.resolve(id+"-phases.csv"),phases,StandardCharsets.UTF_8);
        }
        System.out.printf(Locale.ROOT,"[%s] workers=%d completed=%d/%d avg=%.2f ms p95=%.2f ms throughput=%.2f ops/s failed=%d incomplete=%d limit=%.0f ms%n",id,workers,rows.size(),planned,avg,p,success/seconds,rows.size()-success,planned-rows.size(),limit);
        assertTrue(completed&&!previousTimeout,"Concurrent workload timed out or worker did not terminate; inspect CSV");
        assertEquals(planned,success,"Incorrect results or incomplete operations; inspect CSV");
        assertTrue(p<=limit,"P95 exceeds proposed target: "+p+" ms > "+limit+" ms");
    }
    @Test @DisplayName("PERF-LOAD-01 | Mixed read workload, 1 worker") void load01() throws Exception {runLoad("PERF-LOAD-01",1,20,2500,false);}
    @Test @DisplayName("PERF-LOAD-02 | Mixed read workload, 5 workers") void load02() throws Exception {runLoad("PERF-LOAD-02",5,20,3500,false);}
    @Test @DisplayName("PERF-LOAD-03 | Mixed read workload, 10 workers") void load03() throws Exception {runLoad("PERF-LOAD-03",10,20,5000,false);}
    @Test @DisplayName("PERF-LOAD-04 | Invoice list workload, 5 workers") void load04() throws Exception {runLoad("PERF-LOAD-04",5,10,5000,true);}
}
