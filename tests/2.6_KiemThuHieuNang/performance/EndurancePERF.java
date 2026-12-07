package performance;

import java.sql.Connection;
import org.junit.jupiter.api.*;

/** Short, paced endurance test on the isolated test database. */
class EndurancePERF {
    @BeforeAll static void guard() throws Exception {try(Connection c=PerfMetrics.db()) {}}
    @Test @DisplayName("PERF-END-01 | 5 workers, 60 reads each, paced 3 seconds")
    void end01() throws Exception {ConcurrentLoadPERF.runLoad("PERF-END-01",5,60,3500,false,3,360);}
}
