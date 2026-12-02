package com.vicinc.gamedaytmbackend.config;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gameday")
public class AppProperties {

    public static final String NETLIFY_FRONTEND_ORIGIN = "https://shimmering-wisp-762a8b.netlify.app";
    private static final List<String> DEFAULT_DEV_ORIGINS = List.of(
            "http://localhost:5173",
            "http://localhost:3000",
            "http://localhost:4173",
            "http://127.0.0.1:5173"
    );

    private String jwtSecret;
    private String hostAdminKey;
    private String allowedOrigins = NETLIFY_FRONTEND_ORIGIN + ",http://localhost:3000,http://localhost:5173,http://localhost:4173,http://127.0.0.1:5173";
    private String frontendUrl = NETLIFY_FRONTEND_ORIGIN;
    private String mailFrom = "noreply@gamedaytm.local";
    private String mailApiKey = "";
    private String mailApiUrl = "https://api.resend.com/emails";
    private long sessionDurationHours = 24;
    private Stream stream = new Stream();
    private Seed seed = new Seed();

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public String getHostAdminKey() {
        return hostAdminKey;
    }

    public void setHostAdminKey(String hostAdminKey) {
        this.hostAdminKey = hostAdminKey;
    }

    public String getAllowedOrigins() {
        return allowedOrigins;
    }

    public void setAllowedOrigins(String allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    public String getFrontendUrl() {
        String cleaned = sanitizeOrigin(frontendUrl);
        return cleaned.isEmpty() ? NETLIFY_FRONTEND_ORIGIN : cleaned;
    }

    public void setFrontendUrl(String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    public String getMailFrom() {
        return mailFrom;
    }

    public void setMailFrom(String mailFrom) {
        this.mailFrom = mailFrom;
    }

    public String getMailApiKey() {
        return mailApiKey;
    }

    public void setMailApiKey(String mailApiKey) {
        this.mailApiKey = mailApiKey;
    }

    public String getMailApiUrl() {
        return (mailApiUrl == null || mailApiUrl.isBlank()) ? "https://api.resend.com/emails" : mailApiUrl.trim();
    }

    public void setMailApiUrl(String mailApiUrl) {
        this.mailApiUrl = mailApiUrl;
    }

    public Stream getStream() {
        return stream;
    }

    public void setStream(Stream stream) {
        this.stream = stream != null ? stream : new Stream();
    }

    public List<String> getAllowedOriginList() {
        Set<String> origins = new LinkedHashSet<>();

        if (allowedOrigins != null && !allowedOrigins.isBlank()) {
            Arrays.stream(allowedOrigins.split("[,;\\s]+"))
                    .map(AppProperties::sanitizeOrigin)
                    .filter(s -> !s.isEmpty())
                    .forEach(origins::add);
        }

        if (origins.isEmpty()) {
            origins.add(NETLIFY_FRONTEND_ORIGIN);
            origins.addAll(DEFAULT_DEV_ORIGINS);
        } else if (!origins.contains("*")) {
            origins.add(NETLIFY_FRONTEND_ORIGIN);
        }

        return List.copyOf(origins);
    }

    public static String sanitizeOrigin(String rawOrigin) {
        if (rawOrigin == null) {
            return "";
        }
        String cleaned = rawOrigin.trim();
        while (!cleaned.isEmpty() && (cleaned.startsWith("[") || cleaned.startsWith("\"") || cleaned.startsWith("'"))) {
            cleaned = cleaned.substring(1).trim();
        }
        while (!cleaned.isEmpty() && (cleaned.endsWith("]") || cleaned.endsWith("\"") || cleaned.endsWith("'"))) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        while (cleaned.endsWith("/")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        return cleaned;
    }

    public long getSessionDurationHours() {
        return sessionDurationHours;
    }

    public void setSessionDurationHours(long sessionDurationHours) {
        this.sessionDurationHours = sessionDurationHours;
    }

    public Seed getSeed() {
        return seed;
    }

    public void setSeed(Seed seed) {
        this.seed = seed;
    }

    public static class Stream {
        private long viewerWindowSeconds = 90;

        public long getViewerWindowSeconds() {
            return viewerWindowSeconds > 0 ? viewerWindowSeconds : 90;
        }

        public void setViewerWindowSeconds(long viewerWindowSeconds) {
            this.viewerWindowSeconds = viewerWindowSeconds;
        }
    }

    public static class Seed {
        private boolean enabled = true;
        private String hostUsername = "host";
        private String hostPassword = "gameday-host";
        private String hostDisplayName = "GameMaster Host";
        private int defaultMonopolyCash = 1500;
        private String playerPassword = "";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getHostUsername() {
            return hostUsername;
        }

        public void setHostUsername(String hostUsername) {
            this.hostUsername = hostUsername;
        }

        public String getHostPassword() {
            return hostPassword;
        }

        public void setHostPassword(String hostPassword) {
            this.hostPassword = hostPassword;
        }

        public String getHostDisplayName() {
            return hostDisplayName;
        }

        public void setHostDisplayName(String hostDisplayName) {
            this.hostDisplayName = hostDisplayName;
        }

        public int getDefaultMonopolyCash() {
            return defaultMonopolyCash;
        }

        public void setDefaultMonopolyCash(int defaultMonopolyCash) {
            this.defaultMonopolyCash = defaultMonopolyCash;
        }

        public String getPlayerPassword() {
            return playerPassword;
        }

        public void setPlayerPassword(String playerPassword) {
            this.playerPassword = playerPassword;
        }
    }
}
