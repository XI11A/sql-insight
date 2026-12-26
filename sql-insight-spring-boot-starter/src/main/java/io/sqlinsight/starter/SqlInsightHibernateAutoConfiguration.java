package io.sqlinsight.starter;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.interceptor.SqlInsightInspector;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

@AutoConfiguration(after = SqlInsightAutoConfiguration.class)
@Conditional(OnSqlInsightEnabledCondition.class)
@ConditionalOnClass({StatementInspector.class, HibernatePropertiesCustomizer.class})
@ConditionalOnProperty(name = "sql-insight.interception-mode", havingValue = "hibernate")
public class SqlInsightHibernateAutoConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(SqlInsightHibernateAutoConfiguration.class);
    private static final String STATEMENT_INSPECTOR_PROPERTY = "hibernate.session_factory.statement_inspector";

    @Bean
    @ConditionalOnMissingBean
    public SqlInsightInspector sqlInsightInspector(QueryCollector queryCollector,
                                                   QueryAnalyzer queryAnalyzer,
                                                   SqlInsightProperties properties) {
        return new SqlInsightInspector(
                queryCollector,
                queryAnalyzer,
                properties.getTracking().getIncludePackages(),
                properties.getTracking().getExcludePackages()
        );
    }

    @Bean
    public HibernatePropertiesCustomizer sqlInsightHibernatePropertiesCustomizer(SqlInsightInspector inspector) {
        return hibernateProperties -> {
            if (hibernateProperties.containsKey(STATEMENT_INSPECTOR_PROPERTY)) {
                logger.warn("Existing '{}' property found; skipping automatic SqlInsightInspector registration.",
                        STATEMENT_INSPECTOR_PROPERTY);
                return;
            }
            hibernateProperties.put(STATEMENT_INSPECTOR_PROPERTY, inspector);
        };
    }
}
