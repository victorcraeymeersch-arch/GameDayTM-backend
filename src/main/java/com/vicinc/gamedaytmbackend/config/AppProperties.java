package com.vicinc.gamedaytmbackend.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gameday")
public class AppProperties {

    private String jwtSecret;
    private String hostAdminKey;
    private String allowedOrigins = "https://shimmering-wisp-762a8b.netlify.app,http://localhost:3000,http://localhost:5173,http://localhost:4173,http://127.0.0.1:5173";
    private long sessionDurationHours = 24;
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

    public List<String> getAllowedOriginList() {
        if (allowedOrigins == null || allowedOrigins.isBlank()) {
            return List.of(
                    "https://shimmering-wisp-762a8b.netlify.app",
                    "http://localhost:3000",
                    "http://localhost:5173"
            );
        }
        List<String> parsed = Arrays.stream(allowedOrigins.split(","))
                .map(AppProperties::sanitizeOrigin)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();

        return parsed.isEmpty()
                ? List.of("https://shimmering-wisp-762a8b.netlify.app", "http://localhost:3000", "http://localhost:5173")
                : parsed;
    }

    public static String sanitizeOrigin(String rawOrigin) {
        if (rawOrigin == null) {
            return "";
        }
        String cleaned = rawOrigin.trim();
        // Strip accidental JSON-array brackets or surrounding quotes
        while (!cleaned.isEmpty() && (cleaned.startsWith("[") || cleaned.startsWith("\"") || cleaned.startsWith("'"))) {
            cleaned = cleaned.substring(1).trim();
        }
        while (!cleaned.isEmpty() && (cleaned.endsWith("]") || cleaned.endsWith("\"") || cleaned.endsWith("'"))) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        // Strip trailing slashes so origin matches browser Origin header (no path/slash)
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
