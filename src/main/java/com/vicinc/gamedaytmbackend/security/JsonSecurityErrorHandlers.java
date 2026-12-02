package com.vicinc.gamedaytmbackend.security;

import com.vicinc.gamedaytmbackend.exception.GlobalExceptionHandler;
import com.vicinc.gamedaytmbackend.exception.GlobalExceptionHandler.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class JsonSecurityErrorHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(JsonSecurityErrorHandlers.class);

    private final ObjectMapper objectMapper;

    public JsonSecurityErrorHandlers(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        GlobalExceptionHandler.ActorContext actor = GlobalExceptionHandler.currentActor();
        log.warn("[SECURITY 401] {} {} (actor={}, role={}) -> {}",
                request.getMethod(),
                request.getRequestURI(),
                actor.username(),
                actor.role(),
                authException != null ? authException.getMessage() : "Authentication required");
        writeError(
                response,
                request,
                HttpStatus.UNAUTHORIZED,
                "Authenticatie vereist of sessie verlopen",
                Map.of("reason", "AUTHENTICATION_REQUIRED")
        );
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {
        GlobalExceptionHandler.ActorContext actor = GlobalExceptionHandler.currentActor();
        log.warn("[SECURITY 403] {} {} (actor={}, role={}) -> {}",
                request.getMethod(),
                request.getRequestURI(),
                actor.username(),
                actor.role(),
                accessDeniedException != null ? accessDeniedException.getMessage() : "Access denied");
        writeError(
                response,
                request,
                HttpStatus.FORBIDDEN,
                "Verboden: HOST-rol of extra rechten vereist",
                Map.of("reason", "ACCESS_DENIED", "actorRole", actor.role())
        );
    }

    private void writeError(
            HttpServletResponse response,
            HttpServletRequest request,
            HttpStatus status,
            String message,
            Object details
    ) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse body = new ErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI(),
                details,
                null
        );
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
