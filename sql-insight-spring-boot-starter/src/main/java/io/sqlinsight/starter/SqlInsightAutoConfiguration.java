package io.sqlinsight.starter;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.metrics.MetricsEngine;
import io.sqlinsight.starter.aspect.SqlInsightAspect;
import io.sqlinsight.starter.aspect.SqlInsightRepositoryAspect;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

import javax.sql.DataSource;

@AutoConfiguration
@Conditional(OnSqlInsightEnabledCondition.class)
@EnableConfigurationProperties(SqlInsightProperties.class)
public class SqlInsightAutoConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(SqlInsightAutoConfiguration.class);

    @EventListener(ApplicationReadyEvent.class)
    public void printBanner(ApplicationReadyEvent event) {
        SqlInsightProperties properties = event.getApplicationContext().getBean(SqlInsightProperties.class);
        SqlInsightProperties.BannerMode mode = properties.getBanner().getMode();
        if (mode == SqlInsightProperties.BannerMode.OFF) {
            return;
        }

        String version = resolveVersion();
        logger.info("SQL Insight ({}) initialized successfully (interceptionMode={}, slowThreshold={}ms, maxQueries={}).",
                version,
                properties.getInterceptionMode(),
                properties.getSlowQueryThreshold(),
                properties.getMaxQueries());

        if (mode == SqlInsightProperties.BannerMode.CONSOLE) {
            String banner = "\n" +
                "\u001B[36m" +
                "************************************************************************\n" +
                "*                                                                      *\n" +
                "*   ____  ___  _      ___           _       _     _                    *\n" +
                "*  / ___|/ _ \\| |    |_ _|_ __  ___(_) __ _| |__ | |_                  *\n" +
                "*  \\___ \\ | | | |     | || '_ \\/ __| |/ _` | '_ \\| __|                 *\n" +
                "*   ___) | |_| | |___ | || | | \\__ \\ | (_| | | | | |_                  *\n" +
                "*  |____/\\__\\_\\|____|___|_| |_|___/_|\\__, |_|_| |_|\\__|                 *\n" +
                "*                                    |___/                             *\n" +
                "*                                                                      *\n" +
                String.format("*  :: SQL Insight ::                         %-25s *\n", "(" + version + ")") +
                "*  :: Developed by: Nivash Chandran ::                                 *\n" +
                "*                                                                      *\n" +
                "************************************************************************\n" +
                "\u001B[0m\n";
            System.out.println(banner);
            System.out.flush();
        }
    }

    private static String resolveVersion() {
        Package pkg = SqlInsightAutoConfiguration.class.getPackage();
        if (pkg != null && pkg.getImplementationVersion() != null && !pkg.getImplementationVersion().isBlank()) {
            return "v" + pkg.getImplementationVersion();
        }
        return "v1.0.0";
    }

    @Bean
    @ConditionalOnMissingBean
    public QueryCollector queryCollector(SqlInsightProperties properties) {
        return new QueryCollector(properties.getMaxQueries());
    }

    @Bean
    @ConditionalOnMissingBean
    public QueryAnalyzer queryAnalyzer(SqlInsightProperties properties) {
        QueryAnalyzer analyzer = new QueryAnalyzer();
        analyzer.setSlowQueryThreshold(properties.getSlowQueryThreshold());
        analyzer.setMaxPatterns(properties.getMaxPatterns());
        if (!properties.isDetectNplus1()) {
            analyzer.setNPlusOneThreshold(Integer.MAX_VALUE);
        } else {
            analyzer.setNPlusOneThreshold(properties.getnPlusOneThreshold());
        }
        return analyzer;
    }

    @Bean
    @ConditionalOnMissingBean
    public MetricsEngine metricsEngine(QueryCollector queryCollector, QueryAnalyzer queryAnalyzer) {
        return new MetricsEngine(queryCollector, queryAnalyzer);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(DataSource.class)
    @ConditionalOnProperty(name = "sql-insight.interception-mode", havingValue = "datasource", matchIfMissing = true)
    static class DataSourceInterceptionConfiguration {

        @Bean
        @ConditionalOnMissingBean
        public static SqlInsightDataSourcePostProcessor sqlInsightDataSourcePostProcessor(
                ObjectProvider<QueryCollector> queryCollectorProvider,
                ObjectProvider<QueryAnalyzer> queryAnalyzerProvider,
                ObjectProvider<SqlInsightProperties> propertiesProvider) {
            return new SqlInsightDataSourcePostProcessor(queryCollectorProvider, queryAnalyzerProvider, propertiesProvider);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({Aspect.class, ProceedingJoinPoint.class})
    static class AspectConfiguration {

        @Bean
        @ConditionalOnMissingBean
        public SqlInsightAspect sqlInsightAspect() {
            return new SqlInsightAspect();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = {
            "org.aspectj.lang.annotation.Aspect",
            "org.aspectj.lang.ProceedingJoinPoint",
            "org.springframework.data.repository.Repository"
    })
    @ConditionalOnProperty(name = "sql-insight.tracking.track-repositories", havingValue = "true", matchIfMissing = true)
    static class RepositoryAspectConfiguration {

        @Bean
        @ConditionalOnMissingBean
        public SqlInsightRepositoryAspect sqlInsightRepositoryAspect() {
            return new SqlInsightRepositoryAspect();
        }
    }
}
