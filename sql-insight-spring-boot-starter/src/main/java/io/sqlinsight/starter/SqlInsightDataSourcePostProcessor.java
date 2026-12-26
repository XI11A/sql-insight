package io.sqlinsight.starter;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.interceptor.SqlInsightDataSource;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;

import javax.sql.DataSource;
import java.util.Collections;
import java.util.List;

public class SqlInsightDataSourcePostProcessor implements BeanPostProcessor {

    private final ObjectProvider<QueryCollector> queryCollectorProvider;
    private final ObjectProvider<QueryAnalyzer> queryAnalyzerProvider;
    private final ObjectProvider<SqlInsightProperties> propertiesProvider;

    public SqlInsightDataSourcePostProcessor(ObjectProvider<QueryCollector> queryCollectorProvider,
                                             ObjectProvider<QueryAnalyzer> queryAnalyzerProvider,
                                             ObjectProvider<SqlInsightProperties> propertiesProvider) {
        this.queryCollectorProvider = queryCollectorProvider;
        this.queryAnalyzerProvider = queryAnalyzerProvider;
        this.propertiesProvider = propertiesProvider;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof DataSource dataSource && !(bean instanceof SqlInsightDataSource)) {
            SqlInsightProperties properties = propertiesProvider.getIfAvailable();
            if (properties != null && properties.getDatasource().getExcludeBeans().contains(beanName)) {
                return bean;
            }
            QueryCollector collector = queryCollectorProvider.getIfAvailable();
            if (collector == null) {
                return bean;
            }
            QueryAnalyzer analyzer = queryAnalyzerProvider.getIfAvailable();
            List<String> includePackages = properties != null
                    ? properties.getTracking().getIncludePackages()
                    : Collections.emptyList();
            List<String> excludePackages = properties != null
                    ? properties.getTracking().getExcludePackages()
                    : Collections.emptyList();
            return new SqlInsightDataSource(dataSource, collector, analyzer, includePackages, excludePackages);
        }
        return bean;
    }
}
