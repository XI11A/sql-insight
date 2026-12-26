package io.sqlinsight.core.collector;

import io.sqlinsight.core.model.QueryInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public class QueryCollector {
    private final ConcurrentLinkedQueue<QueryInfo> queries = new ConcurrentLinkedQueue<>();
    private final AtomicInteger count = new AtomicInteger(0);
    private final AtomicLong totalSessionQueries = new AtomicLong(0);
    private final AtomicLong totalSessionExecutionTime = new AtomicLong(0);
    private volatile int maxQueries = 1000;

    public QueryCollector() {
    }

    public QueryCollector(int maxQueries) {
        setMaxQueries(maxQueries);
    }

    public void addQuery(QueryInfo queryInfo) {
        if (queryInfo == null) {
            return;
        }
        queries.add(queryInfo);
        totalSessionQueries.incrementAndGet();
        totalSessionExecutionTime.addAndGet(Math.max(0L, queryInfo.getExecutionTime()));
        int currentSize = count.incrementAndGet();

        while (currentSize > maxQueries) {
            if (queries.poll() != null) {
                currentSize = count.decrementAndGet();
            } else {
                break;
            }
        }
    }

    public long getTotalSessionQueries() {
        return totalSessionQueries.get();
    }

    public long getTotalSessionExecutionTime() {
        return totalSessionExecutionTime.get();
    }

    public List<QueryInfo> getQueries() {
        return new ArrayList<>(queries);
    }

    public List<QueryInfo> getSlowQueries() {
        return queries.stream()
            .filter(QueryInfo::isSlowQuery)
            .collect(Collectors.toList());
    }

    public void clear() {
        queries.clear();
        count.set(0);
    }

    public int size() {
        return count.get();
    }

    public int getMaxQueries() {
        return maxQueries;
    }

    public void setMaxQueries(int maxQueries) {
        if (maxQueries < 1) {
            throw new IllegalArgumentException("maxQueries must be >= 1");
        }
        this.maxQueries = maxQueries;
        int currentSize = count.get();
        while (currentSize > maxQueries) {
            if (queries.poll() != null) {
                currentSize = count.decrementAndGet();
            } else {
                break;
            }
        }
    }
}
