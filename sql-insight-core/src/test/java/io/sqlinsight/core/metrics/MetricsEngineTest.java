package io.sqlinsight.core.metrics;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.model.QueryInfo;
import io.sqlinsight.core.model.QueryMetrics;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MetricsEngineTest {

    @Test
    void testGenerateMetrics() {
        QueryCollector collector = new QueryCollector(100);
        QueryAnalyzer analyzer = new QueryAnalyzer();
        analyzer.setNPlusOneThreshold(0); // Trigger detection on first occurrence for test
        MetricsEngine engine = new MetricsEngine(collector, analyzer);

        QueryInfo q1 = new QueryInfo();
        q1.setSql("SELECT * FROM users");
        q1.setExecutionTime(100);
        analyzer.analyze(q1);
        collector.addQuery(q1);

        QueryInfo q2 = new QueryInfo();
        q2.setSql("SELECT * FROM orders WHERE user_id = ?");
        q2.setSourceClass("OrderRepo");
        q2.setSourceMethod("findByUser");
        q2.setExecutionTime(300);
        analyzer.analyze(q2);
        collector.addQuery(q2);

        QueryMetrics metrics = engine.generateMetrics();

        assertEquals(2, metrics.getTotalQueries());
        assertEquals(200.0, metrics.getAvgExecutionTime());
        assertEquals(1, metrics.getSlowQueries());
        assertEquals(1, metrics.getNPlusOneWarnings());
    }

    @Test
    void testAverageRemainsAccurateAfterEviction() {
        QueryCollector collector = new QueryCollector(2);
        MetricsEngine engine = new MetricsEngine(collector, new QueryAnalyzer());

        for (int i = 0; i < 4; i++) {
            QueryInfo q = new QueryInfo();
            q.setSql("SELECT " + i);
            q.setExecutionTime(100);
            collector.addQuery(q);
        }

        QueryMetrics metrics = engine.generateMetrics();
        assertEquals(4, metrics.getTotalQueries());
        assertEquals(100.0, metrics.getAvgExecutionTime());
        assertEquals(2, collector.size());
    }
}
