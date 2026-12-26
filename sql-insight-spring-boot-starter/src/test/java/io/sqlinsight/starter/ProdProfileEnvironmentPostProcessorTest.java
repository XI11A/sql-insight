package io.sqlinsight.starter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProdProfileEnvironmentPostProcessorTest {

    private final ProdProfileEnvironmentPostProcessor postProcessor = new ProdProfileEnvironmentPostProcessor();

    @Test
    void disablesDashboardInProdAndProductionProfilesByDefault() {
        MockEnvironment prodEnv = new MockEnvironment().withProperty("spring.profiles.active", "prod");
        prodEnv.setActiveProfiles("prod");
        postProcessor.postProcessEnvironment(prodEnv, new SpringApplication());
        assertThat(prodEnv.getProperty("sql-insight.dashboard-enabled", Boolean.class)).isFalse();

        MockEnvironment productionEnv = new MockEnvironment();
        productionEnv.setActiveProfiles("production");
        postProcessor.postProcessEnvironment(productionEnv, new SpringApplication());
        assertThat(productionEnv.getProperty("sql-insight.dashboard-enabled", Boolean.class)).isFalse();
    }

    @Test
    void respectsExplicitOverrideEvenWithCamelCaseProperty() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.getPropertySources().addFirst(new MapPropertySource("user", Map.of("sql-insight.dashboardEnabled", "true")));

        postProcessor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getPropertySources().contains("sqlInsightProdDefaults")).isFalse();
    }

    @Test
    void supportsCustomDisabledProfiles() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("staging");
        env.getPropertySources().addFirst(new MapPropertySource("user", Map.of("sql-insight.dashboard.disabled-profiles", "staging,prod")));

        postProcessor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("sql-insight.dashboard-enabled", Boolean.class)).isFalse();
    }

    @Test
    void leavesDashboardEnabledInDevProfile() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");

        postProcessor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getPropertySources().contains("sqlInsightProdDefaults")).isFalse();
    }
}
