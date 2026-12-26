package io.sqlinsight.dashboard.config;

import io.sqlinsight.core.analyzer.QueryAnalyzer;
import io.sqlinsight.core.collector.QueryCollector;
import io.sqlinsight.core.metrics.MetricsEngine;
import io.sqlinsight.dashboard.controller.SqlInsightController;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Collections;
import java.util.List;

@AutoConfiguration(afterName = "io.sqlinsight.starter.SqlInsightAutoConfiguration")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({DispatcherServlet.class, WebMvcConfigurer.class})
@Conditional(OnDashboardEnabledCondition.class)
@ConditionalOnBean({MetricsEngine.class, QueryCollector.class, QueryAnalyzer.class})
public class SqlInsightDashboardAutoConfiguration implements WebMvcConfigurer {

    private final List<String> allowedCorsOrigins;

    public SqlInsightDashboardAutoConfiguration(Environment environment) {
        this.allowedCorsOrigins = Binder.get(environment)
                .bind("sql-insight.dashboard.cors.allowed-origins", Bindable.listOf(String.class))
                .orElse(Collections.emptyList())
                .stream()
                .filter(origin -> origin != null && !origin.isBlank())
                .toList();
    }

    @Bean
    @ConditionalOnMissingBean
    public SqlInsightController sqlInsightController(MetricsEngine metricsEngine,
                                                     QueryCollector queryCollector,
                                                     QueryAnalyzer queryAnalyzer) {
        return new SqlInsightController(metricsEngine, queryCollector, queryAnalyzer);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/sql-insight/**")
                .addResourceLocations("classpath:/META-INF/resources/sql-insight/");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/sql-insight").setViewName("forward:/sql-insight/index.html");
        registry.addViewController("/sql-insight/").setViewName("forward:/sql-insight/index.html");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!allowedCorsOrigins.isEmpty()) {
            registry.addMapping("/sql-insight/api/**")
                    .allowedOrigins(allowedCorsOrigins.toArray(String[]::new))
                    .allowedMethods("GET", "OPTIONS");
        }
    }
}
