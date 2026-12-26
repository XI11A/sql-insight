package io.sqlinsight.core.context;

import io.sqlinsight.core.model.QueryInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QueryContextTrackerTest {

    @Test
    void testPopulateSource() {
        QueryInfo info = new QueryInfo();
        MockService.simulateCall(info);

        assertNotNull(info.getSourceClass());
        assertTrue(info.getSourceClass().contains("MockService"));
        assertEquals("doServiceWork", info.getSourceMethod());
    }

    @Test
    void testIncludeAndExcludePackages() {
        QueryInfo included = new QueryInfo();
        QueryContextTracker.populateSource(
                included,
                java.util.List.of("io.sqlinsight.core.context.QueryContextTrackerTest"),
                java.util.Collections.emptyList()
        );
        assertNotNull(included.getSourceClass());
        assertEquals("testIncludeAndExcludePackages", included.getSourceMethod());

        QueryInfo excluded = new QueryInfo();
        MockService.simulateCallWithExclude(excluded);
        assertTrue(excluded.getSourceClass() == null || !excluded.getSourceClass().contains("MockService"));
    }

    // Naming it with 'Service' specifically matches the heuristic check in Tracker
    static class MockService {
        static void simulateCall(QueryInfo info) {
            doServiceWork(info);
        }

        static void doServiceWork(QueryInfo info) {
            QueryContextTracker.populateSource(info);
        }

        static void simulateCallWithExclude(QueryInfo info) {
            QueryContextTracker.populateSource(
                    info,
                    java.util.Collections.emptyList(),
                    java.util.List.of("io.sqlinsight.core.context.")
            );
        }
    }
}
