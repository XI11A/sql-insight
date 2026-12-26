package io.sqlinsight.starter.aspect;

import io.sqlinsight.core.context.QueryContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

@Aspect
public class SqlInsightRepositoryAspect {

    @Around("execution(* org.springframework.data.repository.Repository+.*(..))")
    public Object trackRepositoryCall(ProceedingJoinPoint joinPoint) throws Throwable {
        String prevClass = QueryContext.getActiveMethodClass();
        String prevMethod = QueryContext.getActiveMethodName();
        QueryContext.startMethod(joinPoint.getSignature().getDeclaringTypeName(), joinPoint.getSignature().getName());
        try {
            return joinPoint.proceed();
        } finally {
            QueryContext.restoreMethod(prevClass, prevMethod);
        }
    }
}
