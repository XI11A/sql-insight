# Configuration Guide

SQL Insight provides properties to customize its behavior reliably across environments. All properties are prefixed with `sql-insight`.

## Available Properties

| Property | Description | Default |
|----------|-------------|---------|
| `sql-insight.enabled` | Global switch to enable/disable SQL Insight (including dashboard). | `true` |
| `sql-insight.dashboard-enabled` | Enable/disable the REST API and UI dashboard. | `true` |
| `sql-insight.slow-query-threshold` | Threshold in ms (`>= 0`) to mark a query as slow. | `200` |
| `sql-insight.max-queries` | Maximum number of recent queries (`>= 1`) kept in memory. | `1000` |
| `sql-insight.detect-nplus1` | Enable/disable N+1 query detection. | `true` |
| `sql-insight.n-plus-one-threshold` | Repeated pattern count (`>= 1`) before flagging N+1. | `5` |
| `sql-insight.max-patterns` | Maximum number of normalized N+1 patterns (`>= 1`) cached in memory. | `5000` |
| `sql-insight.interception-mode` | SQL capture strategy: `datasource`, `hibernate`, or `none`. | `datasource` |
| `sql-insight.banner.mode` | Startup banner mode: `console`, `log`, or `off`. | `console` |
| `sql-insight.datasource.exclude-beans` | `DataSource` bean names to exclude from wrapping. | `[]` |
| `sql-insight.tracking.track-repositories` | Auto-track Spring Data repositories via AOP. | `true` |
| `sql-insight.tracking.include-packages` | Stack-trace package prefixes to prioritize for source resolution. | `[]` |
| `sql-insight.tracking.exclude-packages` | Stack-trace package prefixes to skip during source resolution. | `[]` |
| `sql-insight.dashboard.disabled-profiles` | Spring profiles where the dashboard is automatically disabled. | `prod, production` |
| `sql-insight.dashboard.cors.allowed-origins` | Explicit CORS allowed origins for `/sql-insight/api/**` (`GET` only; disabled when empty). | `[]` |

## Example Configurations

### YAML (application.yml)

```yaml
sql-insight:
  enabled: true
  dashboard-enabled: true
  slow-query-threshold: 150
  max-queries: 2000
  n-plus-one-threshold: 5
  max-patterns: 5000
  interception-mode: datasource
  banner:
    mode: log
  tracking:
    include-packages:
      - com.example.myapp
```

### Properties (application.properties)

```properties
sql-insight.enabled=true
sql-insight.dashboard-enabled=true
sql-insight.slow-query-threshold=150
sql-insight.max-queries=2000
sql-insight.banner.mode=log
```

## Spring Security Integration

If your application uses Spring Security, explicitly permit or restrict access to the SQL Insight paths in your `SecurityFilterChain` configuration:

```java
@Bean
public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/sql-insight/**").permitAll() // Or .hasRole("ADMIN")
            .anyRequest().authenticated()
        );
    return http.build();
}
```

## Production Profile Auto-Disable

By default, the dashboard is **automatically disabled** when the `prod` or `production` Spring profile is active (configurable via `sql-insight.dashboard.disabled-profiles`).
To intentionally enable the dashboard in those profiles, explicitly set `sql-insight.dashboard-enabled=true` (or `SQL_INSIGHT_DASHBOARD_ENABLED=true`).

## Performance & Memory Bounds

SQL Insight bounds both recent query storage (`sql-insight.max-queries`) and N+1 pattern tracking (`sql-insight.max-patterns`).
Spring Data JPA repositories are automatically tracked via AOP when Spring Data is present, and `ThreadLocal` query context is automatically cleared at the end of every HTTP request.
