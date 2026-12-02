package com.vicinc.gamedaytmbackend.security;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.repository.RevokedTokenRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String HOST_KEY_HEADER = "X-Host-Key";

    private final JwtService jwtService;
    private final UserAccountRepository userAccountRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final AppProperties appProperties;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserAccountRepository userAccountRepository,
            RevokedTokenRepository revokedTokenRepository,
            AppProperties appProperties
    ) {
        this.jwtService = jwtService;
        this.userAccountRepository = userAccountRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.appProperties = appProperties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return isPublicPath(request.getServletPath()) || isPublicPath(request.getRequestURI());
    }

    private static boolean isPublicPath(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        return path.equals("/api/health")
                || path.startsWith("/api/health/")
                || path.equals("/api/public")
                || path.startsWith("/api/public/")
                || path.equals("/api/auth/login")
                || path.equals("/api/auth/activate")
                || path.startsWith("/api/auth/activate/")
                || path.equals("/error");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
                String token = authHeader.substring(BEARER_PREFIX.length()).trim();
                authenticateWithJwt(token, request);
            } else {
                String hostKey = request.getHeader(HOST_KEY_HEADER);
                if (hostKey != null && isValidHostKey(hostKey) && isHostEndpoint(request)) {
                    AuthenticatedUser principal = AuthenticatedUser.hostKeyPrincipal();
                    var auth = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_HOST"))
                    );
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private void authenticateWithJwt(String token, HttpServletRequest request) {
        Optional<JwtService.JwtClaims> maybeClaims = jwtService.parseAndValidate(token);
        if (maybeClaims.isEmpty()) {
            return;
        }
        JwtService.JwtClaims claims = maybeClaims.get();
        if (revokedTokenRepository.existsByTokenId(claims.tokenId())) {
            return;
        }
        Optional<UserAccount> maybeUser = userAccountRepository.findById(claims.userId());
        if (maybeUser.isEmpty() || !maybeUser.get().isActive()) {
            return;
        }
        UserAccount user = maybeUser.get();
        Role effectiveRole = user.getRole() != null ? user.getRole() : Role.PLAYER;
        AuthenticatedUser principal = new AuthenticatedUser(
                user.getId(),
                user.getUsername(),
                effectiveRole,
                claims.expiresAt(),
                claims.tokenId(),
                false
        );
        var auth = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + effectiveRole.name()))
        );
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private boolean isValidHostKey(String providedKey) {
        String configuredKey = appProperties.getHostAdminKey();
        if (configuredKey == null || configuredKey.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                configuredKey.getBytes(StandardCharsets.UTF_8),
                providedKey.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static boolean isHostEndpoint(HttpServletRequest request) {
        return isHostPath(request.getServletPath()) || isHostPath(request.getRequestURI());
    }

    private static boolean isHostPath(String path) {
        return path != null && (path.equals("/api/host") || path.startsWith("/api/host/"));
    }
}
