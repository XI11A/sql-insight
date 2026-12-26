package io.sqlinsight.starter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.BindResult;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ProdProfileEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String PROPERTY_SOURCE_NAME = "sqlInsightProdDefaults";
    private static final String DASHBOARD_ENABLED_PROPERTY = "sql-insight.dashboard-enabled";
    private static final String DISABLED_PROFILES_PROPERTY = "sql-insight.dashboard.disabled-profiles";

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Binder binder = Binder.get(environment);

        BindResult<Boolean> explicitSetting = binder.bind(DASHBOARD_ENABLED_PROPERTY, Boolean.class);
        if (explicitSetting.isBound()) {
            return;
        }

        List<String> disabledProfiles = binder
                .bind(DISABLED_PROFILES_PROPERTY, Bindable.listOf(String.class))
                .orElse(List.of("prod", "production"))
                .stream()
                .filter(p -> p != null && !p.isBlank())
                .toList();

        if (!disabledProfiles.isEmpty() && environment.acceptsProfiles(Profiles.of(disabledProfiles.toArray(String[]::new)))) {
            if (!environment.getPropertySources().contains(PROPERTY_SOURCE_NAME)) {
                Map<String, Object> defaults = new HashMap<>();
                defaults.put(DASHBOARD_ENABLED_PROPERTY, false);
                environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
            }
        }
    }
}
