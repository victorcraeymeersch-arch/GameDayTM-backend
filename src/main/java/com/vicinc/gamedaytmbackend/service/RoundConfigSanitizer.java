package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Recursively strips host-only secret fields (such as trivia correctAnswer or secret number target)
 * from round configJson when exposing rounds to public or player views before the round finishes.
 */
public final class RoundConfigSanitizer {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> SECRET_KEYS_LOWER = Set.of(
            "correctanswer",
            "correctoption",
            "correctchoice",
            "correctchoicekey",
            "correctindex",
            "answer",
            "answerkey",
            "targetnumber",
            "secretnumber",
            "secretword",
            "secret",
            "solution",
            "winningoption",
            "hostsecret"
    );

    private RoundConfigSanitizer() {
    }

    public static String sanitizeForAudience(String configJson, String roundStatus, boolean hostView) {
        if (hostView || configJson == null || configJson.isBlank()) {
            return configJson;
        }
        if (RoundStatus.FINISHED.name().equalsIgnoreCase(roundStatus)) {
            return configJson;
        }
        try {
            JsonNode root = MAPPER.readTree(configJson);
            if (root == null) {
                return configJson;
            }
            JsonNode sanitized = stripSecrets(root.deepCopy());
            return MAPPER.writeValueAsString(sanitized);
        } catch (Exception ex) {
            return configJson;
        }
    }

    private static JsonNode stripSecrets(JsonNode node) {
        if (node instanceof ObjectNode obj) {
            Iterator<Map.Entry<String, JsonNode>> fields = obj.properties().iterator();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                if (SECRET_KEYS_LOWER.contains(entry.getKey().toLowerCase())) {
                    fields.remove();
                } else {
                    stripSecrets(entry.getValue());
                }
            }
        } else if (node instanceof ArrayNode arr) {
            for (JsonNode child : arr) {
                stripSecrets(child);
            }
        }
        return node;
    }
}
