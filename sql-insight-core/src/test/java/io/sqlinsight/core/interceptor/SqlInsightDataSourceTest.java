package io.sqlinsight.core.interceptor;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.context.QueryContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.Closeable;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SqlInsightDataSourceTest {

    @AfterEach
    void tearDown() {
        QueryContext.clear();
    }

    @Test
    void testCloseDelegatesToAutoCloseableDataSource() throws Exception {
        CloseableDataSource delegate = mock(CloseableDataSource.class);
        SqlInsightDataSource wrapper = new SqlInsightDataSource(delegate, new QueryCollector(10), new QueryAnalyzer());

        wrapper.close();
        verify(delegate).close();
    }

    @Test
    void testUnwrapAndIsWrapperFor() throws Exception {
        CloseableDataSource delegate = mock(CloseableDataSource.class);
        SqlInsightDataSource wrapper = new SqlInsightDataSource(delegate, new QueryCollector(10), new QueryAnalyzer());

        assertTrue(wrapper.isWrapperFor(SqlInsightDataSource.class));
        assertTrue(wrapper.isWrapperFor(CloseableDataSource.class));
        assertSame(wrapper, wrapper.unwrap(SqlInsightDataSource.class));
        assertSame(delegate, wrapper.unwrap(CloseableDataSource.class));
        assertSame(delegate, wrapper.getDelegate());
    }

    @Test
    void testPreparedStatementCallableAndBatchTracking() throws Exception {
        DataSource delegate = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement ps = mock(PreparedStatement.class);
        CallableStatement cs = mock(CallableStatement.class);
        Statement st = mock(Statement.class);

        when(delegate.getConnection()).thenReturn(connection);
        when(connection.prepareStatement("SELECT * FROM users WHERE id = 1")).thenReturn(ps);
        when(connection.prepareCall("{call get_user(1)}")).thenReturn(cs);
        when(connection.createStatement()).thenReturn(st);
        when(ps.executeQuery()).thenReturn(null);
        when(cs.execute()).thenReturn(true);
        when(st.executeBatch()).thenReturn(new int[]{1, 1});

        QueryCollector collector = new QueryCollector(20);
        SqlInsightDataSource wrapper = new SqlInsightDataSource(delegate, collector, new QueryAnalyzer());
        Connection conn = wrapper.getConnection();

        PreparedStatement wrappedPs = conn.prepareStatement("SELECT * FROM users WHERE id = 1");
        wrappedPs.executeQuery();

        CallableStatement wrappedCs = conn.prepareCall("{call get_user(1)}");
        wrappedCs.execute();

        Statement wrappedSt = conn.createStatement();
        wrappedSt.addBatch("INSERT INTO logs VALUES (1)");
        wrappedSt.addBatch("INSERT INTO logs VALUES (2)");
        wrappedSt.executeBatch();

        assertEquals(3, collector.size());
        assertEquals("SELECT * FROM users WHERE id = ?", collector.getQueries().get(0).getSql());
        assertEquals("{call get_user(?)}", collector.getQueries().get(1).getSql());
        assertTrue(collector.getQueries().get(2).getSql().contains("INSERT INTO logs"));
    }

    interface CloseableDataSource extends DataSource, Closeable {
    }
}
