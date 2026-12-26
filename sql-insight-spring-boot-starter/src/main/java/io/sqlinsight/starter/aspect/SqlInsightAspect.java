package io.sqlinsight.starter.aspect;

import io.sqlinsight.annotations.QueryLabel;
import io.sqlinsight.annotations.QueryTrace;
import io.sqlinsight.annotations.SlowQueryAlert;
import io.sqlinsight.core.context.QueryContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

@Aspect
public class SqlInsightAspect {

    @Around("@annotation(queryTrace)")
    public Object trackQuery(ProceedingJoinPoint joinPoint, QueryTrace queryTrace) throws Throwable {
        String prevClass = QueryContext.getActiveMethodClass();
        String prevMethod = QueryContext.getActiveMethodName();
        String prevLabel = QueryContext.getCurrentLabel();

        QueryContext.startMethod(joinPoint.getSignature().getDeclaringTypeName(), joinPoint.getSignature().getName());
        boolean hasTraceLabel = queryTrace.value() != null && !queryTrace.value().isBlank();
        if (hasTraceLabel) {
            QueryContext.setLabel(queryTrace.value());
        }
        try {
            return joinPoint.proceed();
        } finally {
            if (hasTraceLabel) {
                QueryContext.setLabel(prevLabel);
            }
            QueryContext.restoreMethod(prevClass, prevMethod);
        }
    }

    @Around("@annotation(queryLabel)")
    public Object labelQuery(ProceedingJoinPoint joinPoint, QueryLabel queryLabel) throws Throwable {
        String prev = QueryContext.getCurrentLabel();
        QueryContext.setLabel(queryLabel.value());
        try {
            return joinPoint.proceed();
        } finally {
            QueryContext.setLabel(prev);
        }
    }

    @Around("@annotation(slowQueryAlert)")
    public Object overrideThreshold(ProceedingJoinPoint joinPoint, SlowQueryAlert slowQueryAlert) throws Throwable {
        Integer prev = QueryContext.getSlowQueryThresholdOverride();
        QueryContext.setSlowQueryThresholdOverride(slowQueryAlert.threshold());
        try {
            return joinPoint.proceed();
        } finally {
            QueryContext.setSlowQueryThresholdOverride(prev);
        }
    }

    @Around("@annotation(io.sqlinsight.annotations.DisableQueryTracking)")
    public Object disableTracking(ProceedingJoinPoint joinPoint) throws Throwable {
        boolean prev = QueryContext.isTrackingDisabled();
        QueryContext.setTrackingDisabled(true);
        try {
            return joinPoint.proceed();
        } finally {
            QueryContext.setTrackingDisabled(prev);
        }
    }
}
