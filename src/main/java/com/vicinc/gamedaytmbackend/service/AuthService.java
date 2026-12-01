package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.RevokedToken;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.AuthMeResponse;
import com.vicinc.gamedaytmbackend.dto.AuthResponse;
import com.vicinc.gamedaytmbackend.dto.LoginRequest;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.RevokedTokenRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import com.vicinc.gamedaytmbackend.security.JwtService;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserAccountRepository userAccountRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserAccountRepository userAccountRepository,
            RevokedTokenRepository revokedTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedUsername = request.username().trim().toLowerCase(Locale.ROOT);
        UserAccount user = userAccountRepository.findByUsernameIgnoreCase(normalizedUsername)
                .orElseThrow(() -> ApiException.unauthorized("Invalid username or password"));

        if (!user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid username or password");
        }

        JwtService.GeneratedToken generated = jwtService.generateToken(user);
        return new AuthResponse(
                generated.token(),
                generated.expiresAt(),
                DtoMapper.toUserProfile(user)
        );
    }

    @Transactional(readOnly = true)
    public AuthMeResponse me(AuthenticatedUser principal) {
        if (principal == null || principal.userId() == null) {
            throw ApiException.unauthorized("Valid session token required");
        }

        UserAccount user = userAccountRepository.findById(principal.userId())
                .orElseThrow(() -> ApiException.unauthorized("User account no longer exists"));

        if (!user.isActive()) {
            throw ApiException.unauthorized("User account is deactivated");
        }

        return new AuthMeResponse(principal.expiresAt(), DtoMapper.toUserProfile(user));
    }

    @Transactional
    public void logout(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return;
        }
        String token = authorizationHeader.substring("Bearer ".length()).trim();
        jwtService.parseAndValidate(token).ifPresent(claims -> {
            if (!revokedTokenRepository.existsByTokenId(claims.tokenId())) {
                revokedTokenRepository.save(new RevokedToken(
                        claims.tokenId(),
                        claims.expiresAt(),
                        Instant.now()
                ));
            }
            revokedTokenRepository.deleteExpired(Instant.now());
        });
    }
}
