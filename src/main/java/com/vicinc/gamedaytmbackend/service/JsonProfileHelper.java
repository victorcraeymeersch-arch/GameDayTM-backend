package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.exception.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public final class JsonProfileHelper {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private JsonProfileHelper() {
    }

    public static Map<String, String> parseSocialLinks(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> raw = MAPPER.readValue(json, new TypeReference<>() {});
            if (raw == null || raw.isEmpty()) {
                return Map.of();
            }
            Map<String, String> cleaned = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : raw.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    continue;
                }
                String key = entry.getKey().trim();
                String val = entry.getValue().toString().trim();
                if (!key.isEmpty() && !val.isEmpty()) {
                    cleaned.put(key, val);
                }
            }
            return Map.copyOf(cleaned);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    public static String serializeSocialLinks(Map<String, String> socialLinks) {
        if (socialLinks == null || socialLinks.isEmpty()) {
            return null;
        }
        Map<String, String> cleaned = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : socialLinks.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String key = entry.getKey().trim();
            String val = entry.getValue().trim();
            if (key.isEmpty() || val.isEmpty()) {
                continue;
            }
            if (key.length() > 40) {
                throw ApiException.badRequest("Social link platform key is too long: " + key);
            }
            if (val.length() > 400) {
                throw ApiException.badRequest("Social link value is too long for " + key);
            }
            String lower = val.toLowerCase(Locale.ROOT);
            if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("vbscript:")) {
                throw ApiException.badRequest("Ongeldige social link voor " + key);
            }
            cleaned.put(key, val);
        }
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(cleaned);
        } catch (Exception ex) {
            throw ApiException.badRequest("Invalid socialLinks format");
        }
    }

    public static Object parseGamePreferences(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(json);
            if (node == null || node.isNull()) {
                return null;
            }
            return MAPPER.treeToValue(node, Object.class);
        } catch (Exception ex) {
            return json;
        }
    }

    public static String serializeGamePreferences(Object prefs) {
        if (prefs == null) {
            return null;
        }
        if (prefs instanceof String str) {
            String trimmed = str.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        try {
            return MAPPER.writeValueAsString(prefs);
        } catch (Exception ex) {
            throw ApiException.badRequest("Invalid gamePreferences format");
        }
    }

    public static List<UUID> parseUuidList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> raw = MAPPER.readValue(json, new TypeReference<>() {});
            if (raw == null || raw.isEmpty()) {
                return List.of();
            }
            Set<UUID> result = new LinkedHashSet<>();
            for (String s : raw) {
                if (s != null && !s.isBlank()) {
                    try {
                        result.add(UUID.fromString(s.trim()));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            return List.copyOf(result);
        } catch (Exception ex) {
            return List.of();
        }
    }

    public static String serializeUuidList(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        List<UUID> deduped = new ArrayList<>(new LinkedHashSet<>(ids.stream().filter(id -> id != null).toList()));
        if (deduped.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(deduped);
        } catch (Exception ex) {
            throw ApiException.badRequest("Invalid playerIds list");
        }
    }

    public static String validateSafeUrl(String rawUrl) {
        if (rawUrl == null) {
            return null;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://") || lower.startsWith("http://") || trimmed.startsWith("/")) {
            return trimmed;
        }
        throw ApiException.badRequest("Ongeldige URL: alleen http(s):// of relatieve paden zijn toegestaan");
    }
}
