package io.sqlinsight.starter;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "sql-insight")
public class SqlInsightProperties implements InitializingBean {

    private boolean enabled = true;
    private boolean dashboardEnabled = true;
    private int slowQueryThreshold = 200;
    private int maxQueries = 1000;
    private boolean detectNplus1 = true;
    private int nPlusOneThreshold = 5;
    private int maxPatterns = 5000;
    private InterceptionMode interceptionMode = InterceptionMode.DATASOURCE;
    private final Banner banner = new Banner();
    private final Datasource datasource = new Datasource();
    private final Tracking tracking = new Tracking();
    private final Dashboard dashboard = new Dashboard();

    @Override
    public void afterPropertiesSet() {
        if (slowQueryThreshold < 0) {
            throw new IllegalArgumentException("sql-insight.slow-query-threshold must be >= 0, got: " + slowQueryThreshold);
        }
        if (maxQueries < 1) {
            throw new IllegalArgumentException("sql-insight.max-queries must be >= 1, got: " + maxQueries);
        }
        if (nPlusOneThreshold < 1) {
            throw new IllegalArgumentException("sql-insight.n-plus-one-threshold must be >= 1, got: " + nPlusOneThreshold);
        }
        if (maxPatterns < 1) {
            throw new IllegalArgumentException("sql-insight.max-patterns must be >= 1, got: " + maxPatterns);
        }
        if (interceptionMode == null) {
            throw new IllegalArgumentException("sql-insight.interception-mode must not be null");
        }
        if (banner.getMode() == null) {
            throw new IllegalArgumentException("sql-insight.banner.mode must not be null");
        }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public boolean isDashboardEnabled() { return dashboardEnabled; }
    public void setDashboardEnabled(boolean dashboardEnabled) { this.dashboardEnabled = dashboardEnabled; }

    public int getSlowQueryThreshold() { return slowQueryThreshold; }
    public void setSlowQueryThreshold(int slowQueryThreshold) { this.slowQueryThreshold = slowQueryThreshold; }

    public int getMaxQueries() { return maxQueries; }
    public void setMaxQueries(int maxQueries) { this.maxQueries = maxQueries; }

    public boolean isDetectNplus1() { return detectNplus1; }
    public void setDetectNplus1(boolean detectNplus1) { this.detectNplus1 = detectNplus1; }

    public int getnPlusOneThreshold() { return nPlusOneThreshold; }
    public void setnPlusOneThreshold(int nPlusOneThreshold) { this.nPlusOneThreshold = nPlusOneThreshold; }

    public int getMaxPatterns() { return maxPatterns; }
    public void setMaxPatterns(int maxPatterns) { this.maxPatterns = maxPatterns; }

    public InterceptionMode getInterceptionMode() { return interceptionMode; }
    public void setInterceptionMode(InterceptionMode interceptionMode) { this.interceptionMode = interceptionMode; }

    public Banner getBanner() { return banner; }
    public Datasource getDatasource() { return datasource; }
    public Tracking getTracking() { return tracking; }
    public Dashboard getDashboard() { return dashboard; }

    public enum InterceptionMode {
        DATASOURCE,
        HIBERNATE,
        NONE
    }

    public enum BannerMode {
        CONSOLE,
        LOG,
        OFF
    }

    public static class Banner {
        private BannerMode mode = BannerMode.CONSOLE;

        public BannerMode getMode() { return mode; }
        public void setMode(BannerMode mode) { this.mode = mode; }
    }

    public static class Datasource {
        private List<String> excludeBeans = new ArrayList<>();

        public List<String> getExcludeBeans() { return excludeBeans; }
        public void setExcludeBeans(List<String> excludeBeans) {
            this.excludeBeans = excludeBeans != null ? excludeBeans : new ArrayList<>();
        }
    }

    public static class Tracking {
        private boolean trackRepositories = true;
        private List<String> includePackages = new ArrayList<>();
        private List<String> excludePackages = new ArrayList<>();

        public boolean isTrackRepositories() { return trackRepositories; }
        public void setTrackRepositories(boolean trackRepositories) { this.trackRepositories = trackRepositories; }

        public List<String> getIncludePackages() { return includePackages; }
        public void setIncludePackages(List<String> includePackages) {
            this.includePackages = includePackages != null ? includePackages : new ArrayList<>();
        }

        public List<String> getExcludePackages() { return excludePackages; }
        public void setExcludePackages(List<String> excludePackages) {
            this.excludePackages = excludePackages != null ? excludePackages : new ArrayList<>();
        }
    }

    public static class Dashboard {
        private List<String> disabledProfiles = new ArrayList<>(List.of("prod", "production"));
        private final Cors cors = new Cors();

        public List<String> getDisabledProfiles() { return disabledProfiles; }
        public void setDisabledProfiles(List<String> disabledProfiles) {
            this.disabledProfiles = disabledProfiles != null ? disabledProfiles : new ArrayList<>();
        }

        public Cors getCors() { return cors; }
    }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();

        public List<String> getAllowedOrigins() { return allowedOrigins; }
        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins != null ? allowedOrigins : new ArrayList<>();
        }
    }
}
