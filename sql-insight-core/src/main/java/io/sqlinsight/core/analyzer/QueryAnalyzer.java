package io.sqlinsight.core.analyzer;

import io.sqlinsight.core.context.QueryContext;
import io.sqlinsight.core.model.QueryInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public class QueryAnalyzer {

    private static final Logger logger = LoggerFactory.getLogger(QueryAnalyzer.class);
    private static final long THROUGHPUT_WINDOW_MS = 10_000L;
    private static final int MAX_TIMESTAMPS_BEFORE_PRUNE = 2_048;

    private volatile int slowQueryThreshold = 200;

    // N+1 Tracking (SourceMethod:NormalizedPattern -> Stats)
    private final Map<String, PatternStats> patternOccurrences = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<String> patternOrder = new ConcurrentLinkedQueue<>();
    private volatile int nPlusOneThreshold = 5;
    private volatile int maxPatterns = 5000;

    // Throughput Tracking
    private final List<Long> executedTimestamps = Collections.synchronizedList(new ArrayList<>());

    public QueryAnalyzer() {
    }

    public void setSlowQueryThreshold(int slowQueryThreshold) {
        if (slowQueryThreshold < 0) {
            throw new IllegalArgumentException("slowQueryThreshold must be >= 0");
        }
        this.slowQueryThreshold = slowQueryThreshold;
    }

    public int getSlowQueryThreshold() {
        return slowQueryThreshold;
    }

    public void setNPlusOneThreshold(int threshold) {
        if (threshold < 0) {
            throw new IllegalArgumentException("nPlusOneThreshold must be >= 0");
        }
        this.nPlusOneThreshold = threshold;
    }

    public int getNPlusOneThreshold() {
        return nPlusOneThreshold;
    }

    public void setMaxPatterns(int maxPatterns) {
        if (maxPatterns < 1) {
            throw new IllegalArgumentException("maxPatterns must be >= 1");
        }
        this.maxPatterns = maxPatterns;
    }

    public int getMaxPatterns() {
        return maxPatterns;
    }

    public void analyze(QueryInfo queryInfo) {
        if (queryInfo == null) {
            return;
        }
        // Slow Query Detection
        int currentThreshold = slowQueryThreshold;
        Integer override = QueryContext.getSlowQueryThresholdOverride();
        if (override != null) {
            currentThreshold = override;
        }

        if (queryInfo.getExecutionTime() > currentThreshold) {
            queryInfo.setSlowQuery(true);
            logger.debug("Slow query detected ({}ms > {}ms): {}", queryInfo.getExecutionTime(), currentThreshold, queryInfo.getSql());
        }

        // Output Timestamps for throughput
        long now = System.currentTimeMillis();
        synchronized (executedTimestamps) {
            executedTimestamps.add(now);
            if (executedTimestamps.size() > MAX_TIMESTAMPS_BEFORE_PRUNE) {
                long windowStart = now - THROUGHPUT_WINDOW_MS;
                executedTimestamps.removeIf(t -> t < windowStart);
            }
        }

        // N+1 Detection
        if (queryInfo.getSourceMethod() != null) {
            String pattern = normalize(queryInfo.getSql());
            String sourceClass = queryInfo.getSourceClass() != null ? queryInfo.getSourceClass() : "Unknown";
            String sourceMethod = sourceClass + "." + queryInfo.getSourceMethod();
            String hashKey = sourceMethod + ":" + pattern;

            PatternStats stats = patternOccurrences.computeIfAbsent(hashKey, k -> {
                patternOrder.add(k);
                return new PatternStats(pattern, sourceMethod);
            });
            evictExcessPatterns();
            int count = stats.increment();

            if (count > nPlusOneThreshold) {
                queryInfo.setnPlusOneDetected(true);
                logger.warn("N+1 query pattern detected (count={}) in {}: {}", count, sourceMethod, pattern);
            }
        }
    }

    private void evictExcessPatterns() {
        while (patternOccurrences.size() > maxPatterns) {
            String oldestKey = patternOrder.poll();
            if (oldestKey == null) {
                break;
            }
            patternOccurrences.remove(oldestKey);
        }
    }

    private String normalize(String sql) {
        if (sql == null) return "";
        return sql.replaceAll("\\?", "PARAM").trim();
    }

    public List<NPlusOnePattern> getNPlusOnePatterns() {
        List<NPlusOnePattern> results = new ArrayList<>();
        for (PatternStats stats : patternOccurrences.values()) {
            if (stats.getCount() > nPlusOneThreshold) {
                results.add(new NPlusOnePattern(stats.getPattern(), stats.getCount(), stats.getSourceMethod()));
            }
        }
        return results;
    }

    public double getQueriesPerSecond() {
        long now = System.currentTimeMillis();
        long windowStart = now - THROUGHPUT_WINDOW_MS;

        synchronized (executedTimestamps) {
            executedTimestamps.removeIf(t -> t < windowStart);
            if (executedTimestamps.isEmpty()) return 0.0;
            return executedTimestamps.size() / 10.0;
        }
    }

    public static class NPlusOnePattern {
        private final String queryPattern;
        private final int occurrences;
        private final String sourceMethod;

        public NPlusOnePattern(String queryPattern, int occurrences, String sourceMethod) {
            this.queryPattern = queryPattern;
            this.occurrences = occurrences;
            this.sourceMethod = sourceMethod;
        }

        public String getQueryPattern() { return queryPattern; }
        public int getOccurrences() { return occurrences; }
        public String getSourceMethod() { return sourceMethod; }
    }

    private static class PatternStats {
        private final String pattern;
        private final String sourceMethod;
        private final AtomicInteger count = new AtomicInteger(0);

        public PatternStats(String pattern, String sourceMethod) {
            this.pattern = pattern;
            this.sourceMethod = sourceMethod;
        }

        public int increment() { return count.incrementAndGet(); }
        public int getCount() { return count.get(); }
        public String getPattern() { return pattern; }
        public String getSourceMethod() { return sourceMethod; }
    }
}
