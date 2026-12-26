package io.sqlinsight.core.interceptor;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.context.QueryContext;
import io.sqlinsight.core.context.QueryContextTracker;
import io.sqlinsight.core.model.QueryInfo;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * A DataSource proxy that captures real JDBC execution timing and context.
 */
public class SqlInsightDataSource implements DataSource, AutoCloseable {

    private final DataSource delegate;
    private final QueryCollector queryCollector;
    private final QueryAnalyzer queryAnalyzer;
    private final List<String> includePackages;
    private final List<String> excludePackages;

    public SqlInsightDataSource(DataSource delegate, QueryCollector queryCollector, QueryAnalyzer queryAnalyzer) {
        this(delegate, queryCollector, queryAnalyzer, Collections.emptyList(), Collections.emptyList());
    }

    public SqlInsightDataSource(DataSource delegate,
                                QueryCollector queryCollector,
                                QueryAnalyzer queryAnalyzer,
                                List<String> includePackages,
                                List<String> excludePackages) {
        this.delegate = Objects.requireNonNull(delegate, "delegate DataSource must not be null");
        this.queryCollector = Objects.requireNonNull(queryCollector, "queryCollector must not be null");
        this.queryAnalyzer = queryAnalyzer;
        this.includePackages = includePackages != null ? List.copyOf(includePackages) : Collections.emptyList();
        this.excludePackages = excludePackages != null ? List.copyOf(excludePackages) : Collections.emptyList();
    }

    public DataSource getDelegate() {
        return delegate;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return wrapConnection(delegate.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return wrapConnection(delegate.getConnection(username, password));
    }

    @Override
    public void close() throws Exception {
        if (delegate instanceof AutoCloseable closeable) {
            closeable.close();
        }
    }

    private Connection wrapConnection(Connection connection) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class[]{Connection.class},
                new ConnectionHandler(connection)
        );
    }

    private class ConnectionHandler implements InvocationHandler {
        private final Connection delegate;

        public ConnectionHandler(Connection delegate) {
            this.delegate = delegate;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            try {
                Object result = method.invoke(delegate, args);
                String name = method.getName();
                String sqlArg = (args != null && args.length > 0 && args[0] instanceof String) ? (String) args[0] : null;
                if ("prepareStatement".equals(name) && result instanceof PreparedStatement ps) {
                    return wrapPreparedStatement(ps, sqlArg);
                }
                if ("prepareCall".equals(name) && result instanceof CallableStatement cs) {
                    return wrapCallableStatement(cs, sqlArg);
                }
                if ("createStatement".equals(name) && result instanceof Statement st) {
                    return wrapStatement(st);
                }
                return result;
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw e.getTargetException();
            }
        }
    }

    private PreparedStatement wrapPreparedStatement(PreparedStatement statement, String sql) {
        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class[]{PreparedStatement.class},
                new StatementHandler(statement, sql)
        );
    }

    private CallableStatement wrapCallableStatement(CallableStatement statement, String sql) {
        return (CallableStatement) Proxy.newProxyInstance(
                CallableStatement.class.getClassLoader(),
                new Class[]{CallableStatement.class},
                new StatementHandler(statement, sql)
        );
    }

    private Statement wrapStatement(Statement statement) {
        return (Statement) Proxy.newProxyInstance(
                Statement.class.getClassLoader(),
                new Class[]{Statement.class},
                new StatementHandler(statement, null)
        );
    }

    private class StatementHandler implements InvocationHandler {
        private final Statement delegate;
        private final String sql;
        private final List<String> batchedSql = new ArrayList<>();

        public StatementHandler(Statement delegate, String sql) {
            this.delegate = delegate;
            this.sql = sql;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            try {
                String methodName = method.getName();
                if ("addBatch".equals(methodName)) {
                    if (args != null && args.length > 0 && args[0] instanceof String batchSql) {
                        batchedSql.add(batchSql);
                    } else if (sql != null) {
                        batchedSql.add(sql);
                    }
                    return method.invoke(delegate, args);
                }
                if ("clearBatch".equals(methodName)) {
                    batchedSql.clear();
                    return method.invoke(delegate, args);
                }

                boolean isBatchExecute = "executeBatch".equals(methodName) || "executeLargeBatch".equals(methodName);
                boolean isExecute = methodName.startsWith("execute");
                String currentSql = sql;

                if (isBatchExecute) {
                    if (QueryContext.isTrackingDisabled()) {
                        batchedSql.clear();
                        return method.invoke(delegate, args);
                    }
                    String summarySql = sql != null
                            ? sql
                            : (batchedSql.isEmpty() ? null : String.join("; ", batchedSql));
                    batchedSql.clear();
                    if (summarySql == null) {
                        return method.invoke(delegate, args);
                    }
                    return invokeTimed(method, args, summarySql);
                }

                if (isExecute && currentSql == null && args != null && args.length > 0 && args[0] instanceof String s) {
                    currentSql = s;
                }

                if (isExecute && currentSql != null) {
                    if (QueryContext.isTrackingDisabled()) {
                        return method.invoke(delegate, args);
                    }
                    return invokeTimed(method, args, currentSql);
                }

                return method.invoke(delegate, args);
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw e.getTargetException();
            }
        }

        private Object invokeTimed(Method method, Object[] args, String executedSql) throws Throwable {
            long startNanos = System.nanoTime();
            try {
                return method.invoke(delegate, args);
            } finally {
                long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
                recordQuery(executedSql, durationMs);
            }
        }

        private void recordQuery(String executedSql, long duration) {
            QueryInfo info = new QueryInfo();
            info.setSql(QueryMasker.mask(executedSql));
            info.setExecutionTime(duration);
            info.setExecutedAt(LocalDateTime.now());
            info.setLabel(QueryContext.getCurrentLabel());

            // Priority 1: AOP captured method (precise)
            if (QueryContext.getActiveMethodClass() != null) {
                info.setSourceClass(QueryContext.getActiveMethodClass());
                info.setSourceMethod(QueryContext.getActiveMethodName());
            } else {
                // Priority 2: Use stack trace heuristics
                QueryContextTracker.populateSource(info, includePackages, excludePackages);
            }

            if (queryAnalyzer != null) {
                queryAnalyzer.analyze(info);
            }
            queryCollector.addQuery(info);
        }
    }

    // Boilerplate DataSource methods
    @Override public PrintWriter getLogWriter() throws SQLException { return delegate.getLogWriter(); }
    @Override public void setLogWriter(PrintWriter out) throws SQLException { delegate.setLogWriter(out); }
    @Override public void setLoginTimeout(int seconds) throws SQLException { delegate.setLoginTimeout(seconds); }
    @Override public int getLoginTimeout() throws SQLException { return delegate.getLoginTimeout(); }
    @Override public Logger getParentLogger() throws SQLFeatureNotSupportedException { return delegate.getParentLogger(); }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        if (iface.isInstance(this)) {
            return iface.cast(this);
        }
        if (iface.isInstance(delegate)) {
            return iface.cast(delegate);
        }
        return delegate.unwrap(iface);
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) throws SQLException {
        return iface.isInstance(this) || iface.isInstance(delegate) || delegate.isWrapperFor(iface);
    }
}
