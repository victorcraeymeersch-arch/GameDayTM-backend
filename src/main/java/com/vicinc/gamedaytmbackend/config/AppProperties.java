package com.vicinc.gamedaytmbackend.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gameday")
public class AppProperties {

    private String jwtSecret;
    private String hostAdminKey;
    private String allowedOrigins = "http://localhost:3000,http://localhost:5173,http://localhost:4173,http://127.0.0.1:5173";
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
            return List.of("http://localhost:3000", "http://localhost:5173");
        }
        return Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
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
