package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.RevokedToken;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivateAccountRequest;
import com.vicinc.gamedaytmbackend.dto.ActivationTokenInfoResponse;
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
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{2,64}$");

    private final UserAccountRepository userAccountRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final ActivityLogService activityLogService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserAccountRepository userAccountRepository,
            RevokedTokenRepository revokedTokenRepository,
            ActivityLogService activityLogService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.activityLogService = activityLogService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedUsername = request.username().trim().toLowerCase(Locale.ROOT);
        UserAccount user = userAccountRepository.findByUsernameIgnoreCase(normalizedUsername)
                .orElseThrow(() -> ApiException.unauthorized("Invalid username or password"));

        if (Boolean.TRUE.equals(user.getPendingActivation())) {
            throw ApiException.unauthorized("Je account is nog niet geactiveerd. Open eerst je uitnodigingslink.");
        }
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
    public ActivationTokenInfoResponse inspectActivationToken(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.badRequest("Activation token is required");
        }
        UserAccount user = userAccountRepository.findByActivationToken(token.trim())
                .orElseThrow(() -> ApiException.notFound("Ongeldige of reeds gebruikte activatielink"));

        boolean expired = user.getActivationTokenExpiresAt() != null
                && Instant.now().isAfter(user.getActivationTokenExpiresAt());
        return new ActivationTokenInfoResponse(
                !expired,
                expired,
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                user.getPlayerNumber(),
                user.getScore() != null ? user.getScore() : 0,
                user.getActivationTokenExpiresAt(),
                expired ? "Activatielink is verlopen; vraag de Host om een nieuwe link." : "Geldige activatielink"
        );
    }

    @Transactional
    public AuthResponse activateAccount(ActivateAccountRequest request) {
        if (request == null || request.token() == null || request.token().isBlank()) {
            throw ApiException.badRequest("Activation token is required");
        }
        if (!Boolean.TRUE.equals(request.acceptedTerms())) {
            throw ApiException.badRequest("Je moet akkoord gaan met de voorwaarden (acceptedTerms=true) om je account te activeren");
        }

        UserAccount user = userAccountRepository.findByActivationToken(request.token().trim())
                .orElseThrow(() -> ApiException.notFound("Ongeldige of reeds gebruikte activatielink"));

        if (user.getActivationTokenExpiresAt() != null && Instant.now().isAfter(user.getActivationTokenExpiresAt())) {
            throw ApiException.badRequest("Deze activatielink is verlopen. Vraag de Host om een nieuwe uitnodiging.");
        }

        if (request.username() != null && !request.username().isBlank()) {
            String normalizedUsername = request.username().trim().toLowerCase(Locale.ROOT);
            if (!USERNAME_PATTERN.matcher(normalizedUsername).matches()) {
                throw ApiException.badRequest("Ongeldige gebruikersnaam");
            }
            if (!normalizedUsername.equals(user.getUsername()) && userAccountRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
                throw ApiException.conflict("Gebruikersnaam is al in gebruik: " + normalizedUsername);
            }
            user.setUsername(normalizedUsername);
        }

        user.setDisplayName(request.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        if (request.age() != null) {
            if (request.age() < 1 || request.age() > 120) {
                throw ApiException.badRequest("Leeftijd moet tussen 1 en 120 liggen");
            }
            user.setAge(request.age());
        }
        if (request.bio() != null && !request.bio().isBlank()) {
            user.setBio(request.bio().trim());
        }

        int existingScore = user.getScore() != null ? user.getScore() : 0;
        Integer requestedScore = request.resolvedStartingScore();
        int addedOnActivation = 0;
        if (existingScore == 0 && requestedScore != null && requestedScore != 0) {
            user.setScore(requestedScore);
            addedOnActivation = requestedScore;
        } else if (user.getScore() == null) {
            user.setScore(0);
        }

        Instant now = Instant.now();
        user.setPendingActivation(false);
        user.setIsActive(true);
        user.setAcceptedTerms(true);
        user.setAcceptedTermsAt(now);
        user.setActivatedAt(now);
        user.setActivationToken(null);
        user.setActivationTokenExpiresAt(null);

        UserAccount saved = userAccountRepository.save(user);
        int finalScore = saved.getScore() != null ? saved.getScore() : 0;
        String detail = "@" + saved.getUsername() + " heeft de uitnodiging geaccepteerd en is toegetreden tot GameDay™!"
                + (finalScore != 0 ? " (Startscore: " + finalScore + " pts)" : "");

        activityLogService.logEvent(
                saved.getId(),
                saved.getDisplayName(),
                ActivityActionType.PLAYER_ACTIVATED.name(),
                "Speler geactiveerd: " + saved.getDisplayName(),
                detail,
                addedOnActivation,
                0,
                null
        );

        JwtService.GeneratedToken generated = jwtService.generateToken(saved);
        return new AuthResponse(
                generated.token(),
                generated.expiresAt(),
                DtoMapper.toUserProfile(saved)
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
