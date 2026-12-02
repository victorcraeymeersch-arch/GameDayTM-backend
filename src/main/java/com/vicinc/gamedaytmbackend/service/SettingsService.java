package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.NameChangeRequest;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ChangeOwnPasswordRequest;
import com.vicinc.gamedaytmbackend.dto.ClearPersonalDataResponse;
import com.vicinc.gamedaytmbackend.dto.CreateNameChangeRequest;
import com.vicinc.gamedaytmbackend.dto.NameChangeRequestDto;
import com.vicinc.gamedaytmbackend.dto.SettingsProfileResponse;
import com.vicinc.gamedaytmbackend.dto.UpdateSettingsProfileRequest;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.NameChangeRequestRepository;
import com.vicinc.gamedaytmbackend.repository.RevokedTokenRepository;
import com.vicinc.gamedaytmbackend.repository.RoundScoreRepository;
import com.vicinc.gamedaytmbackend.repository.RoundSubmissionRepository;
import com.vicinc.gamedaytmbackend.repository.RoundVoteRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingsService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{2,64}$");

    private final UserAccountRepository userAccountRepository;
    private final NameChangeRequestRepository nameChangeRequestRepository;
    private final RoundVoteRepository roundVoteRepository;
    private final RoundScoreRepository roundScoreRepository;
    private final RoundSubmissionRepository roundSubmissionRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final ActivityLogService activityLogService;
    private final PasswordEncoder passwordEncoder;

    public SettingsService(
            UserAccountRepository userAccountRepository,
            NameChangeRequestRepository nameChangeRequestRepository,
            RoundVoteRepository roundVoteRepository,
            RoundScoreRepository roundScoreRepository,
            RoundSubmissionRepository roundSubmissionRepository,
            RevokedTokenRepository revokedTokenRepository,
            ActivityLogService activityLogService,
            PasswordEncoder passwordEncoder
    ) {
        this.userAccountRepository = userAccountRepository;
        this.nameChangeRequestRepository = nameChangeRequestRepository;
        this.roundVoteRepository = roundVoteRepository;
        this.roundScoreRepository = roundScoreRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.activityLogService = activityLogService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public SettingsProfileResponse getSettings(AuthenticatedUser principal) {
        UserAccount user = loadActiveUser(principal);
        return buildSettingsResponse(user, null);
    }

    @Transactional
    public SettingsProfileResponse updateProfile(
            AuthenticatedUser principal,
            UpdateSettingsProfileRequest request
    ) {
        if (request == null) {
            throw ApiException.badRequest("Settings payload is required");
        }
        UserAccount user = loadActiveUserForUpdate(principal);
        String responseMessage = "Profiel opgeslagen";

        if (request.username() != null && !request.username().isBlank()) {
            String normalized = request.username().trim().toLowerCase(Locale.ROOT);
            if (!USERNAME_PATTERN.matcher(normalized).matches()) {
                throw ApiException.badRequest("Gebruikersnaam moet 2-64 tekens bevatten (letters, cijfers, _, ., -)");
            }
            if (!normalized.equals(user.getUsername()) && userAccountRepository.existsByUsernameIgnoreCase(normalized)) {
                throw ApiException.conflict("Gebruikersnaam is al bezet: " + normalized);
            }
            user.setUsername(normalized);
        }

        if (request.email() != null) {
            String trimmedEmail = trimToNull(request.email());
            if (trimmedEmail != null && (!trimmedEmail.contains("@") || trimmedEmail.length() > 160)) {
                throw ApiException.badRequest("Ongeldig e-mailadres");
            }
            user.setEmail(trimmedEmail);
        }

        if (request.age() != null) {
            if (request.age() < 1 || request.age() > 120) {
                throw ApiException.badRequest("Leeftijd moet tussen 1 en 120 liggen");
            }
            user.setAge(request.age());
        }

        if (request.bio() != null) {
            user.setBio(trimToNull(request.bio()));
        }

        if (request.socialLinks() != null) {
            user.setSocialLinksJson(JsonProfileHelper.serializeSocialLinks(request.socialLinks()));
        }

        Object prefs = request.gamePreferences() != null ? request.gamePreferences() : request.gameExperience();
        if (prefs != null) {
            user.setGamePreferencesJson(JsonProfileHelper.serializeGamePreferences(prefs));
        }

        if (request.avatarColor() != null) {
            user.setAvatarColor(trimToNull(request.avatarColor()));
        }
        if (request.badge() != null) {
            user.setBadge(trimToNull(request.badge()));
        }
        if (request.secretMissionHidden() != null) {
            user.setSecretMissionHidden(request.secretMissionHidden());
        }

        // Handle displayName change rules
        if (request.displayName() != null && !request.displayName().isBlank()) {
            String requestedName = request.displayName().trim();
            if (requestedName.length() > 100) {
                throw ApiException.badRequest("Weergavenaam mag maximaal 100 tekens zijn");
            }
            if (!requestedName.equals(user.getDisplayName())) {
                if (user.getRole() == Role.HOST) {
                    user.setDisplayName(requestedName);
                } else {
                    if (!Boolean.TRUE.equals(user.getAllowNameChange())) {
                        throw ApiException.forbidden("Naamwijziging is niet toegestaan voor dit account. Vraag de Host om dit in te schakelen.");
                    }
                    upsertPendingNameChange(user, requestedName, request.nameChangeReason());
                    responseMessage = "Naamwijzigingsverzoek ingediend en wacht op goedkeuring van de Host";
                }
            }
        }

        UserAccount saved = userAccountRepository.save(user);
        return buildSettingsResponse(saved, responseMessage);
    }

    @Transactional
    public NameChangeRequestDto requestNameChange(
            AuthenticatedUser principal,
            CreateNameChangeRequest request
    ) {
        if (request == null || request.requestedDisplayName() == null || request.requestedDisplayName().isBlank()) {
            throw ApiException.badRequest("requestedDisplayName is verplicht");
        }
        UserAccount user = loadActiveUserForUpdate(principal);
        String newName = request.requestedDisplayName().trim();

        if (user.getRole() == Role.HOST) {
            String previousName = user.getDisplayName();
            user.setDisplayName(newName);
            userAccountRepository.save(user);
            NameChangeRequest autoApproved = new NameChangeRequest();
            autoApproved.setUser(user);
            autoApproved.setCurrentDisplayName(previousName);
            autoApproved.setRequestedDisplayName(newName);
            autoApproved.setReason(trimToNull(request.reason()));
            autoApproved.setStatus("APPROVED");
            autoApproved.setReviewedAt(Instant.now());
            return DtoMapper.toNameChangeRequest(nameChangeRequestRepository.save(autoApproved));
        }

        if (!Boolean.TRUE.equals(user.getAllowNameChange())) {
            throw ApiException.forbidden("Naamwijziging is niet toegestaan door de Host");
        }

        NameChangeRequest saved = upsertPendingNameChange(user, newName, request.reason());
        return DtoMapper.toNameChangeRequest(saved);
    }

    @Transactional
    public Map<String, Object> changeOwnPassword(
            AuthenticatedUser principal,
            ChangeOwnPasswordRequest request
    ) {
        UserAccount user = loadActiveUserForUpdate(principal);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Huidig wachtwoord klopt niet");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userAccountRepository.save(user);
        return Map.of(
                "message", "Wachtwoord succesvol gewijzigd",
                "username", user.getUsername()
        );
    }

    @Transactional
    public ClearPersonalDataResponse clearPersonalData(AuthenticatedUser principal) {
        UserAccount user = loadActiveUserForUpdate(principal);
        String previousName = user.getDisplayName();

        user.setAge(null);
        user.setBio(null);
        user.setSocialLinksJson(null);
        user.setGamePreferencesJson(null);
        user.setEmail(null);
        user.setDisplayName(generateRandomNickname(user));
        UserAccount saved = userAccountRepository.save(user);

        List<NameChangeRequest> pending = nameChangeRequestRepository.findPendingByUserId(saved.getId());
        for (NameChangeRequest req : pending) {
            req.setStatus("REJECTED");
            req.setHostNote("Persoonsgegevens gewist door gebruiker");
            req.setReviewedAt(Instant.now());
            nameChangeRequestRepository.save(req);
        }

        activityLogService.logEvent(
                saved.getId(),
                saved.getDisplayName(),
                ActivityActionType.PERSONAL_DATA_CLEARED.name(),
                "Persoonsgegevens gewist — " + saved.getDisplayName(),
                "Oude weergavenaam (" + previousName + "), leeftijd, bio, socials en e-mail zijn gewist; account en punten zijn behouden.",
                0,
                0,
                null
        );

        return new ClearPersonalDataResponse(
                "Persoonsgegevens zijn gewist en er is een willekeurige bijnaam ingesteld",
                buildSettingsResponse(saved, "Persoonsgegevens gewist")
        );
    }

    @Transactional
    public Map<String, Object> deleteOwnAccount(AuthenticatedUser principal) {
        UserAccount user = loadActiveUserForUpdate(principal);
        if (user.getRole() == Role.HOST && userAccountRepository.countByRole(Role.HOST) <= 1) {
            throw ApiException.conflict("Het laatste HOST-account kan niet worden verwijderd");
        }

        UUID userId = user.getId();
        String username = user.getUsername();
        String displayName = user.getDisplayName();

        roundVoteRepository.deleteByVoterOrTargetUserId(userId);
        roundScoreRepository.deleteByUserId(userId);
        roundSubmissionRepository.deleteByUserId(userId);
        nameChangeRequestRepository.deleteByUserId(userId);
        userAccountRepository.delete(user);

        if (principal.tokenId() != null && principal.expiresAt() != null
                && !revokedTokenRepository.existsByTokenId(principal.tokenId())) {
            revokedTokenRepository.save(new com.vicinc.gamedaytmbackend.domain.RevokedToken(
                    principal.tokenId(),
                    principal.expiresAt(),
                    Instant.now()
            ));
        }

        activityLogService.logEvent(
                null,
                displayName,
                ActivityActionType.PLAYER_REMOVED.name(),
                "Account verwijderd — " + displayName,
                "Gebruiker @" + username + " heeft het eigen account verwijderd",
                0,
                0,
                null
        );

        return Map.of(
                "message", "Je account is permanent verwijderd",
                "userId", userId,
                "username", username
        );
    }

    private NameChangeRequest upsertPendingNameChange(UserAccount user, String newName, String reason) {
        List<NameChangeRequest> existingPending = nameChangeRequestRepository.findPendingByUserId(user.getId());
        NameChangeRequest req = existingPending.isEmpty() ? new NameChangeRequest() : existingPending.get(0);
        req.setUser(user);
        req.setCurrentDisplayName(user.getDisplayName());
        req.setRequestedDisplayName(newName);
        req.setReason(trimToNull(reason));
        req.setStatus("PENDING");
        req.setReviewedAt(null);
        req.setHostNote(null);
        NameChangeRequest saved = nameChangeRequestRepository.save(req);

        activityLogService.logEvent(
                user.getId(),
                user.getDisplayName(),
                ActivityActionType.NAME_CHANGE_REQUESTED.name(),
                "Naamwijziging aangevraagd: " + user.getDisplayName() + " → " + newName,
                req.getReason(),
                0,
                0,
                null
        );
        return saved;
    }

    private SettingsProfileResponse buildSettingsResponse(UserAccount user, String message) {
        NameChangeRequestDto pending = nameChangeRequestRepository.findPendingByUserId(user.getId())
                .stream()
                .findFirst()
                .map(DtoMapper::toNameChangeRequest)
                .orElse(null);

        Object gamePrefs = JsonProfileHelper.parseGamePreferences(user.getGamePreferencesJson());
        return new SettingsProfileResponse(
                DtoMapper.toUserProfile(user),
                user.getEmail(),
                user.getAge(),
                user.getBio(),
                JsonProfileHelper.parseSocialLinks(user.getSocialLinksJson()),
                gamePrefs,
                gamePrefs,
                user.getAllowNameChange(),
                user.getSecretMissionHidden(),
                user.getAcceptedTerms(),
                user.getAcceptedTermsAt(),
                pending,
                message
        );
    }

    private static String generateRandomNickname(UserAccount user) {
        String[] adjectives = {"Snelle", "Stille", "Gouden", "Slimme", "Wilde", "Coole"};
        String[] nouns = {"Speler", "Vos", "Panda", "Uil", "Lynx", "Wolf"};
        String shortHex = UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
        int aIdx = Math.abs(shortHex.charAt(0)) % adjectives.length;
        int nIdx = Math.abs(shortHex.charAt(1)) % nouns.length;
        if (user.getPlayerNumber() != null) {
            return adjectives[aIdx] + " " + nouns[nIdx] + " #" + user.getPlayerNumber();
        }
        return adjectives[aIdx] + " " + nouns[nIdx] + " " + shortHex;
    }

    private UserAccount loadActiveUser(AuthenticatedUser principal) {
        if (principal == null || principal.userId() == null) {
            throw ApiException.unauthorized("Authenticated user session required");
        }
        UserAccount user = userAccountRepository.findById(principal.userId())
                .orElseThrow(() -> ApiException.unauthorized("User account not found"));
        if (!user.isActive()) {
            throw ApiException.unauthorized("User account is deactivated");
        }
        return user;
    }

    private UserAccount loadActiveUserForUpdate(AuthenticatedUser principal) {
        if (principal == null || principal.userId() == null) {
            throw ApiException.unauthorized("Authenticated user session required");
        }
        UserAccount user = userAccountRepository.findByIdForUpdate(principal.userId())
                .orElseThrow(() -> ApiException.unauthorized("User account not found"));
        if (!user.isActive()) {
            throw ApiException.unauthorized("User account is deactivated");
        }
        return user;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
