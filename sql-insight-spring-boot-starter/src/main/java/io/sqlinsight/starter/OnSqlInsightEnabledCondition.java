package io.sqlinsight.starter;

import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

class OnSqlInsightEnabledCondition extends SpringBootCondition {

    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
        boolean enabled = Binder.get(context.getEnvironment())
                .bind("sql-insight.enabled", Boolean.class)
                .orElse(true);
        if (enabled) {
            return ConditionOutcome.match("sql-insight.enabled is true");
        }
        return ConditionOutcome.noMatch("sql-insight.enabled is false");
    }
}
