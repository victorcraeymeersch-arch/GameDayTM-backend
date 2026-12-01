package com.vicinc.gamedaytmbackend.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Translates Render/Neon-style DATABASE_URL (postgres:// or postgresql://) into a JDBC URL
 * with SSL enabled when connecting to non-local PostgreSQL instances.
 */
public class DatabaseUrlEnvironmentListener implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    private static final String PROPERTY_SOURCE_NAME = "gameDayDatabaseUrlOverride";

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        ConfigurableEnvironment env = event.getEnvironment();
        if (env.getPropertySources().contains(PROPERTY_SOURCE_NAME)) {
            return;
        }

        String rawDatabaseUrl = firstNonBlank(
                env.getProperty("DATABASE_URL"),
                env.getProperty("JDBC_DATABASE_URL")
        );
        if (rawDatabaseUrl == null) {
            return;
        }

        Map<String, Object> overrides = new LinkedHashMap<>();
        String trimmed = rawDatabaseUrl.trim();

        if (trimmed.startsWith("jdbc:")) {
            overrides.put("spring.datasource.url", trimmed);
        } else if (trimmed.startsWith("postgres://") || trimmed.startsWith("postgresql://")) {
            URI uri = URI.create(trimmed);
            String host = uri.getHost();
            int port = uri.getPort();
            String path = uri.getPath();
            String query = uri.getRawQuery();

            StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://");
            if (host != null) {
                jdbcUrl.append(host);
            }
            if (port > 0) {
                jdbcUrl.append(':').append(port);
            }
            if (path != null && !path.isBlank()) {
                jdbcUrl.append(path);
            }

            boolean isLocal = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);
            boolean hasSslMode = query != null && query.toLowerCase().contains("sslmode=");

            if (query != null && !query.isBlank()) {
                jdbcUrl.append('?').append(query);
                if (!isLocal && !hasSslMode) {
                    jdbcUrl.append("&sslmode=require");
                }
            } else if (!isLocal) {
                jdbcUrl.append("?sslmode=require");
            }

            overrides.put("spring.datasource.url", jdbcUrl.toString());

            String userInfo = uri.getRawUserInfo();
            if (userInfo != null && !userInfo.isBlank()) {
                String[] parts = userInfo.split(":", 2);
                String explicitUser = env.getProperty("DB_USERNAME");
                String explicitPass = env.getProperty("DB_PASSWORD");

                if ((explicitUser == null || explicitUser.isBlank()) && !parts[0].isBlank()) {
                    overrides.put("spring.datasource.username", URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
                }
                if ((explicitPass == null || explicitPass.isBlank()) && parts.length > 1) {
                    overrides.put("spring.datasource.password", URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
                }
            }
        } else {
            overrides.put("spring.datasource.url", trimmed);
        }

        String explicitUser = env.getProperty("DB_USERNAME");
        if (explicitUser != null && !explicitUser.isBlank()) {
            overrides.put("spring.datasource.username", explicitUser.trim());
        }
        String explicitPass = env.getProperty("DB_PASSWORD");
        if (explicitPass != null && !explicitPass.isBlank()) {
            overrides.put("spring.datasource.password", explicitPass);
        }

        if (!overrides.isEmpty()) {
            env.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, overrides));
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
