package io.sqlinsight.core.interceptor;

import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.context.QueryContext;
import io.sqlinsight.core.context.QueryContextTracker;
import io.sqlinsight.core.model.QueryInfo;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Hibernate StatementInspector implementation for SQL Insight.
 * Note: StatementInspector runs before JDBC execution and cannot measure true DB execution time;
 * prefer DataSource proxy mode for execution timing.
 */
public class SqlInsightInspector implements StatementInspector {

    private static final Logger logger = LoggerFactory.getLogger(SqlInsightInspector.class);

    private final QueryCollector queryCollector;
    private final io.sqlinsight.core.analyzer.QueryAnalyzer queryAnalyzer;
    private final List<String> includePackages;
    private final List<String> excludePackages;

    public SqlInsightInspector(QueryCollector queryCollector, io.sqlinsight.core.analyzer.QueryAnalyzer queryAnalyzer) {
        this(queryCollector, queryAnalyzer, Collections.emptyList(), Collections.emptyList());
    }

    public SqlInsightInspector(QueryCollector queryCollector,
                               io.sqlinsight.core.analyzer.QueryAnalyzer queryAnalyzer,
                               List<String> includePackages,
                               List<String> excludePackages) {
        this.queryCollector = queryCollector;
        this.queryAnalyzer = queryAnalyzer;
        this.includePackages = includePackages != null ? List.copyOf(includePackages) : Collections.emptyList();
        this.excludePackages = excludePackages != null ? List.copyOf(excludePackages) : Collections.emptyList();
    }

    @Override
    public String inspect(String sql) {
        QueryContext.start(sql);

        if (QueryContext.isTrackingDisabled()) {
            return sql;
        }

        QueryInfo info = new QueryInfo();
        String maskedSql = QueryMasker.mask(sql);
        info.setSql(maskedSql);
        info.setExecutionTime(0L);
        info.setLabel(QueryContext.getCurrentLabel());
        info.setExecutedAt(LocalDateTime.now());

        if (QueryContext.getActiveMethodClass() != null) {
            info.setSourceClass(QueryContext.getActiveMethodClass());
            info.setSourceMethod(QueryContext.getActiveMethodName());
        } else {
            QueryContextTracker.populateSource(info, includePackages, excludePackages);
        }

        if (queryAnalyzer != null) {
            queryAnalyzer.analyze(info);
        }

        queryCollector.addQuery(info);
        logger.debug("Captured SQL query: {}", info.getSql());

        return sql;
    }
}
