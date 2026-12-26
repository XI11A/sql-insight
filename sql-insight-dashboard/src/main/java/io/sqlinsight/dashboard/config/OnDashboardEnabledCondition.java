package io.sqlinsight.dashboard.config;

import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

class OnDashboardEnabledCondition extends SpringBootCondition {

    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
        Binder binder = Binder.get(context.getEnvironment());
        boolean coreEnabled = binder.bind("sql-insight.enabled", Boolean.class).orElse(true);
        if (!coreEnabled) {
            return ConditionOutcome.noMatch("sql-insight.enabled is false");
        }
        boolean dashboardEnabled = binder.bind("sql-insight.dashboard-enabled", Boolean.class).orElse(true);
        if (!dashboardEnabled) {
            return ConditionOutcome.noMatch("sql-insight.dashboard-enabled is false");
        }
        return ConditionOutcome.match("sql-insight and dashboard are enabled");
    }
}
