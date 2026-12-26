package io.sqlinsight.dashboard.config;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.metrics.MetricsEngine;
import io.sqlinsight.dashboard.controller.SqlInsightController;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class SqlInsightDashboardAutoConfigurationTest {

    private final WebApplicationContextRunner webRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    WebMvcAutoConfiguration.class,
                    SqlInsightDashboardAutoConfiguration.class
            ))
            .withBean(QueryCollector.class, () -> new QueryCollector(100))
            .withBean(QueryAnalyzer.class, QueryAnalyzer::new)
            .withBean(MetricsEngine.class, () -> new MetricsEngine(new QueryCollector(100), new QueryAnalyzer()));

    @Test
    void registersControllerInServletWebContextByDefault() {
        webRunner.run(context -> {
            assertThat(context).hasSingleBean(SqlInsightController.class);
            assertThat(context).hasSingleBean(SqlInsightDashboardAutoConfiguration.class);
        });
    }

    @Test
    void backsOffWhenCoreDisabledEvenIfDashboardPropertyMissing() {
        webRunner.withPropertyValues("sql-insight.enabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SqlInsightController.class);
                });
    }

    @Test
    void backsOffWhenDashboardDisabledWithRelaxedName() {
        webRunner.withPropertyValues("sql-insight.dashboardEnabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SqlInsightController.class);
                });
    }

    @Test
    void backsOffWhenCoreBeansMissing() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        WebMvcAutoConfiguration.class,
                        SqlInsightDashboardAutoConfiguration.class
                ))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SqlInsightController.class);
                });
    }

    @Test
    void backsOffInNonWebApplicationContext() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(SqlInsightDashboardAutoConfiguration.class))
                .withBean(QueryCollector.class, () -> new QueryCollector(100))
                .withBean(QueryAnalyzer.class, QueryAnalyzer::new)
                .withBean(MetricsEngine.class, () -> new MetricsEngine(new QueryCollector(100), new QueryAnalyzer()))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SqlInsightController.class);
                });
    }
}
