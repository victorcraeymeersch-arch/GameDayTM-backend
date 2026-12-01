package com.vicinc.gamedaytmbackend.security;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final String DEFAULT_DEV_SECRET = "gameday-tm-dev-secret-change-in-production-env!";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final ObjectMapper objectMapper;
    private final byte[] hmacKey;
    private final Duration sessionDuration;

    public record GeneratedToken(
            String token,
            String tokenId,
            Instant issuedAt,
            Instant expiresAt
    ) {
    }

    public record JwtClaims(
            UUID userId,
            String tokenId,
            String username,
            Role role,
            Instant issuedAt,
            Instant expiresAt
    ) {
    }

    public JwtService(AppProperties appProperties, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        String configuredSecret = appProperties.getJwtSecret();
        if (configuredSecret == null || configuredSecret.isBlank()) {
            log.warn("JWT_SECRET / SESSION_SECRET is not configured! Using development fallback secret.");
            configuredSecret = DEFAULT_DEV_SECRET;
        }
        this.hmacKey = sha256(configuredSecret.getBytes(StandardCharsets.UTF_8));
        long hours = appProperties.getSessionDurationHours() > 0 ? appProperties.getSessionDurationHours() : 24L;
        this.sessionDuration = Duration.ofHours(hours);
    }

    public GeneratedToken generateToken(UserAccount user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(sessionDuration);
        String tokenId = UUID.randomUUID().toString();

        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", user.getId().toString());
        payload.put("jti", tokenId);
        payload.put("username", user.getUsername());
        payload.put("role", user.getRole().name());
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", expiresAt.getEpochSecond());

        String headerPart = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(header));
        String payloadPart = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(payload));
        String signingInput = headerPart + "." + payloadPart;
        String signaturePart = URL_ENCODER.encodeToString(sign(signingInput));

        return new GeneratedToken(signingInput + "." + signaturePart, tokenId, now, expiresAt);
    }

    public Optional<JwtClaims> parseAndValidate(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }

        try {
            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSig = sign(signingInput);
            byte[] actualSig = URL_DECODER.decode(parts[2]);

            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                return Optional.empty();
            }

            byte[] headerBytes = URL_DECODER.decode(parts[0]);
            JsonNode headerNode = objectMapper.readTree(headerBytes);
            if (!"HS256".equals(headerNode.path("alg").asString())) {
                return Optional.empty();
            }

            byte[] payloadBytes = URL_DECODER.decode(parts[1]);
            JsonNode payloadNode = objectMapper.readTree(payloadBytes);

            long expSeconds = payloadNode.path("exp").asLong(-1);
            if (expSeconds <= 0) {
                return Optional.empty();
            }
            Instant expiresAt = Instant.ofEpochSecond(expSeconds);
            if (!expiresAt.isAfter(Instant.now())) {
                return Optional.empty();
            }

            long iatSeconds = payloadNode.path("iat").asLong(0);
            Instant issuedAt = Instant.ofEpochSecond(iatSeconds);
            UUID userId = UUID.fromString(payloadNode.path("sub").asString());
            String tokenId = payloadNode.path("jti").asString("");
            String username = payloadNode.path("username").asString("");
            Role role = Role.valueOf(payloadNode.path("role").asString());

            if (tokenId.isBlank() || username.isBlank()) {
                return Optional.empty();
            }

            return Optional.of(new JwtClaims(userId, tokenId, username, role, issuedAt, expiresAt));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private byte[] sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute HS256 JWT signature", ex);
        }
    }

    private static byte[] sha256(byte[] input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
