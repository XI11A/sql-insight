package io.sqlinsight.core.context;

import io.sqlinsight.core.model.QueryInfo;

import java.util.Collections;
import java.util.List;

public class QueryContextTracker {

    private static final List<String> DEFAULT_EXCLUDED_PREFIXES = List.of(
            "java.",
            "javax.",
            "jakarta.",
            "sun.",
            "jdk.",
            "org.springframework.",
            "org.hibernate.",
            "io.sqlinsight.core.interceptor.",
            "io.sqlinsight.starter.",
            "io.sqlinsight.dashboard.",
            "com.zaxxer."
    );
    private static final String TRACKER_CLASS_NAME = QueryContextTracker.class.getName();

    /**
     * Walks the stack trace to determine the primary source class and method
     * causing the SQL execution based on common application layer naming conventions.
     *
     * @param info QueryInfo object to populate
     */
    public static void populateSource(QueryInfo info) {
        populateSource(info, Collections.emptyList(), Collections.emptyList());
    }

    /**
     * Walks the stack trace using explicit include/exclude package prefixes before
     * falling back to layer naming conventions.
     *
     * @param info            QueryInfo object to populate
     * @param includePackages optional package prefixes to prioritize
     * @param excludePackages optional package prefixes to skip
     */
    public static void populateSource(QueryInfo info, List<String> includePackages, List<String> excludePackages) {
        if (info == null) {
            return;
        }
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        boolean hasIncludes = includePackages != null && !includePackages.isEmpty();

        for (StackTraceElement element : stackTrace) {
            String className = element.getClassName();
            if (TRACKER_CLASS_NAME.equals(className) || isProxyOrExplicitlyExcluded(className, excludePackages)) {
                continue;
            }

            if (hasIncludes) {
                for (String pkg : includePackages) {
                    if (pkg != null && !pkg.isEmpty() && className.startsWith(pkg)) {
                        info.setSourceClass(className);
                        info.setSourceMethod(element.getMethodName());
                        return;
                    }
                }
                continue;
            }

            if (isDefaultExcluded(className)) {
                continue;
            }

            String lowerClass = className.toLowerCase();
            if (lowerClass.contains("repository") ||
                lowerClass.contains("service") ||
                lowerClass.contains("controller") ||
                lowerClass.contains("dao")) {
                info.setSourceClass(className);
                info.setSourceMethod(element.getMethodName());
                return;
            }
        }
    }

    private static boolean isProxyOrExplicitlyExcluded(String className, List<String> excludePackages) {
        if (className.contains("$$") || className.contains("CGLIB") || className.contains("$Proxy")) {
            return true;
        }
        if (excludePackages != null) {
            for (String prefix : excludePackages) {
                if (prefix != null && !prefix.isEmpty() && className.startsWith(prefix)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isDefaultExcluded(String className) {
        for (String prefix : DEFAULT_EXCLUDED_PREFIXES) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
