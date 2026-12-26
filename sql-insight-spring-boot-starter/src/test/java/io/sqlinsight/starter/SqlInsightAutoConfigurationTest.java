package io.sqlinsight.starter;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.interceptor.SqlInsightDataSource;
import io.sqlinsight.core.interceptor.SqlInsightInspector;
import io.sqlinsight.core.metrics.MetricsEngine;
import io.sqlinsight.dashboard.config.SqlInsightDashboardAutoConfiguration;
import io.sqlinsight.dashboard.controller.SqlInsightController;
import io.sqlinsight.starter.aspect.SqlInsightAspect;
import io.sqlinsight.starter.aspect.SqlInsightRepositoryAspect;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.repository.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SqlInsightAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    AopAutoConfiguration.class,
                    SqlInsightAutoConfiguration.class,
                    SqlInsightHibernateAutoConfiguration.class,
                    SqlInsightWebAutoConfiguration.class,
                    SqlInsightDashboardAutoConfiguration.class
            ));

    @Test
    void registersDefaultBeansAndBacksOffDashboardInNonWebContext() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(QueryCollector.class);
            assertThat(context).hasSingleBean(QueryAnalyzer.class);
            assertThat(context).hasSingleBean(MetricsEngine.class);
            assertThat(context).hasSingleBean(SqlInsightDataSourcePostProcessor.class);
            assertThat(context).hasSingleBean(SqlInsightAspect.class);
            assertThat(context).hasSingleBean(SqlInsightRepositoryAspect.class);
            assertThat(context).doesNotHaveBean(SqlInsightInspector.class);
            assertThat(context).doesNotHaveBean(SqlInsightController.class);
        });
    }

    @Test
    void disabledGloballyRegistersNoBeansAndDoesNotCrashDashboardInWebContext() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        WebMvcAutoConfiguration.class,
                        AopAutoConfiguration.class,
                        SqlInsightAutoConfiguration.class,
                        SqlInsightHibernateAutoConfiguration.class,
                        SqlInsightWebAutoConfiguration.class,
                        SqlInsightDashboardAutoConfiguration.class
                ))
                .withPropertyValues("sql-insight.enabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(QueryCollector.class);
                    assertThat(context).doesNotHaveBean(QueryAnalyzer.class);
                    assertThat(context).doesNotHaveBean(MetricsEngine.class);
                    assertThat(context).doesNotHaveBean(SqlInsightController.class);
                    assertThat(context).doesNotHaveBean("sqlInsightContextCleanupFilter");
                });
    }

    @Test
    void worksWithoutHibernateOrSpringDataOrServletOnClasspath() {
        contextRunner
                .withClassLoader(new FilteredClassLoader(
                        StatementInspector.class,
                        Repository.class,
                        jakarta.servlet.Filter.class
                ))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(QueryCollector.class);
                    assertThat(context).hasSingleBean(SqlInsightAspect.class);
                    assertThat(context).doesNotHaveBean(SqlInsightRepositoryAspect.class);
                    assertThat(context).doesNotHaveBean(SqlInsightInspector.class);
                });
    }

    @Test
    void supportsHibernateInterceptionMode() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        DataSourceAutoConfiguration.class,
                        HibernateJpaAutoConfiguration.class,
                        SqlInsightAutoConfiguration.class,
                        SqlInsightHibernateAutoConfiguration.class
                ))
                .withPropertyValues(
                        "spring.datasource.url=jdbc:h2:mem:hibmode;DB_CLOSE_DELAY=-1",
                        "sql-insight.interception-mode=hibernate",
                        "sql-insight.banner.mode=off"
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(SqlInsightInspector.class);
                    assertThat(context).doesNotHaveBean(SqlInsightDataSourcePostProcessor.class);
                    assertThat(context.getBean(DataSource.class)).isNotInstanceOf(SqlInsightDataSource.class);
                });
    }

    @Test
    void wrapsDataSourceAndRespectsExclusions() {
        contextRunner
                .withUserConfiguration(MultiDataSourceConfig.class)
                .withPropertyValues(
                        "sql-insight.datasource.exclude-beans=excludedDataSource",
                        "sql-insight.banner.mode=off"
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean("primaryDataSource", DataSource.class))
                            .isInstanceOf(SqlInsightDataSource.class);
                    assertThat(context.getBean("excludedDataSource", DataSource.class))
                            .isNotInstanceOf(SqlInsightDataSource.class);
                });
    }

    @Test
    void honorsUserCustomBeansAndPropertyThresholds() {
        QueryCollector customCollector = new QueryCollector(42);
        contextRunner
                .withBean(QueryCollector.class, () -> customCollector)
                .withPropertyValues(
                        "sql-insight.slow-query-threshold=350",
                        "sql-insight.n-plus-one-threshold=9",
                        "sql-insight.max-patterns=250",
                        "sql-insight.tracking.track-repositories=false",
                        "sql-insight.banner.mode=log"
                )
                .run(context -> {
                    assertThat(context.getBean(QueryCollector.class)).isSameAs(customCollector);
                    QueryAnalyzer analyzer = context.getBean(QueryAnalyzer.class);
                    assertThat(analyzer.getSlowQueryThreshold()).isEqualTo(350);
                    assertThat(analyzer.getNPlusOneThreshold()).isEqualTo(9);
                    assertThat(analyzer.getMaxPatterns()).isEqualTo(250);
                    assertThat(context).doesNotHaveBean(SqlInsightRepositoryAspect.class);
                });
    }

    @Test
    void failsFastOnInvalidConfigurationValues() {
        contextRunner.withPropertyValues("sql-insight.max-queries=0")
                .run(context -> assertThat(context).hasFailed());

        contextRunner.withPropertyValues("sql-insight.slow-query-threshold=-1")
                .run(context -> assertThat(context).hasFailed());

        contextRunner.withPropertyValues("sql-insight.n-plus-one-threshold=0")
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    static class MultiDataSourceConfig {
        @Bean
        DataSource primaryDataSource() throws SQLException {
            DataSource ds = mock(DataSource.class);
            Connection conn = mock(Connection.class);
            org.mockito.Mockito.when(ds.getConnection()).thenReturn(conn);
            return ds;
        }

        @Bean
        DataSource excludedDataSource() {
            return mock(DataSource.class);
        }
    }
}
