package performance;

import java.sql.Connection;
import org.junit.jupiter.api.*;

/** Bounded high-load read tests; no writes, no claim of saturation. */
class StressPERF {
    @BeforeAll static void guard() throws Exception {try(Connection c=PerfMetrics.db()) {}}
    @Test @DisplayName("PERF-STRESS-01 | Mixed reads, 20 workers")
    void stress01() throws Exception {ConcurrentLoadPERF.runLoad("PERF-STRESS-01",20,20,7500,false,0,180);}
    @Test @DisplayName("PERF-STRESS-02 | Mixed reads, 30 workers")
    void stress02() throws Exception {ConcurrentLoadPERF.runLoad("PERF-STRESS-02",30,20,10000,false,0,180);}
}
