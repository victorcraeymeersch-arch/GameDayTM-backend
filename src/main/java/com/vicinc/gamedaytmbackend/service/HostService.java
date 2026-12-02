package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.GameTemplate;
import com.vicinc.gamedaytmbackend.domain.NameChangeRequest;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundScore;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.AdjustMonopolyRequest;
import com.vicinc.gamedaytmbackend.dto.AdjustPointsRequest;
import com.vicinc.gamedaytmbackend.dto.ApplySuggestedScoresRequest;
import com.vicinc.gamedaytmbackend.dto.BulkRoundScoresRequest;
import com.vicinc.gamedaytmbackend.dto.CloneRoundRequest;
import com.vicinc.gamedaytmbackend.dto.CreateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.CreateUserRequest;
import com.vicinc.gamedaytmbackend.dto.CustomActivityRequest;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.HostMutationResponse;
import com.vicinc.gamedaytmbackend.dto.HostRoundLiveResponse;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.InvitePlayerRequest;
import com.vicinc.gamedaytmbackend.dto.InvitePlayerResponse;
import com.vicinc.gamedaytmbackend.dto.NameChangeRequestDto;
import com.vicinc.gamedaytmbackend.dto.PastGameSummaryDto;
import com.vicinc.gamedaytmbackend.dto.ReviewNameChangeRequest;
import com.vicinc.gamedaytmbackend.dto.RoundPointsRequest;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.RoundTimerRequest;
import com.vicinc.gamedaytmbackend.dto.RoundVoteDto;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionResponse;
import com.vicinc.gamedaytmbackend.dto.StartRoundFromTemplateRequest;
import com.vicinc.gamedaytmbackend.dto.TriggerPowerupRequest;
import com.vicinc.gamedaytmbackend.dto.UpdatePasswordRequest;
import com.vicinc.gamedaytmbackend.dto.UpdatePlayerSettingsByHostRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateSecretMissionRequest;
import com.vicinc.gamedaytmbackend.dto.UpsertRoundScoreRequest;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.ActivityLogRepository;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.NameChangeRequestRepository;
import com.vicinc.gamedaytmbackend.repository.RoundScoreRepository;
import com.vicinc.gamedaytmbackend.repository.RoundSubmissionRepository;
import com.vicinc.gamedaytmbackend.repository.RoundVoteRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HostService {

    private static final SecureRandom TOKEN_RANDOM = new SecureRandom();

    private static final Set<String> AUTO_SCORABLE_MODES = Set.of(
            BuiltInRoundType.HOT_TAKE_VOTE.name(),
            BuiltInRoundType.TRIVIA_DUEL.name(),
            BuiltInRoundType.TRIVIA.name(),
            BuiltInRoundType.REACTION_SCORE.name(),
            BuiltInRoundType.REACTION_TEST.name(),
            BuiltInRoundType.NUMBER_DUEL.name()
    );

    private final UserAccountRepository userAccountRepository;
    private final GameRoundRepository gameRoundRepository;
    private final RoundSubmissionRepository roundSubmissionRepository;
    private final RoundScoreRepository roundScoreRepository;
    private final RoundVoteRepository roundVoteRepository;
    private final NameChangeRequestRepository nameChangeRequestRepository;
    private final ActivityLogRepository activityLogRepository;
    private final ActivityLogService activityLogService;
    private final RoundStandingsService roundStandingsService;
    private final MinigameService minigameService;
    private final TemplateAndSmartPickService templateAndSmartPickService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public HostService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            RoundSubmissionRepository roundSubmissionRepository,
            RoundScoreRepository roundScoreRepository,
            RoundVoteRepository roundVoteRepository,
            NameChangeRequestRepository nameChangeRequestRepository,
            ActivityLogRepository activityLogRepository,
            ActivityLogService activityLogService,
            RoundStandingsService roundStandingsService,
            MinigameService minigameService,
            TemplateAndSmartPickService templateAndSmartPickService,
            EmailService emailService,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
        this.roundScoreRepository = roundScoreRepository;
        this.roundVoteRepository = roundVoteRepository;
        this.nameChangeRequestRepository = nameChangeRequestRepository;
        this.activityLogRepository = activityLogRepository;
        this.activityLogService = activityLogService;
        this.roundStandingsService = roundStandingsService;
        this.minigameService = minigameService;
        this.templateAndSmartPickService = templateAndSmartPickService;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public List<HostUserDto> listUsers() {
        return listUsers(null);
    }

    @Transactional(readOnly = true)
    public List<HostUserDto> listUsers(String roleFilter) {
        Role parsedRole = parseOptionalRole(roleFilter);
        return userAccountRepository.findAllOrderedForHost()
                .stream()
                .filter(user -> user != null && (parsedRole == null || parsedRole == user.getRole()))
                .map(DtoMapper::toHostUser)
                .toList();
    }

    @Transactional
    public HostUserDto createUser(CreateUserRequest request) {
        String normalizedUsername = request.username().trim().toLowerCase(Locale.ROOT);
        if (userAccountRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw ApiException.conflict("Username already exists: " + normalizedUsername);
        }

        Role role = request.role() != null ? request.role() : Role.PLAYER;
        boolean inviteFlow = (request.password() == null || request.password().isBlank())
                || Boolean.TRUE.equals(request.sendInvite());
        String email = trimToNull(request.email());

        if (inviteFlow && (request.password() == null || request.password().isBlank()) && email == null) {
            throw ApiException.badRequest("Password is required when not inviting via email");
        }
        if (request.password() != null && !request.password().isBlank() && request.password().length() < 3) {
            throw ApiException.badRequest("Password must be at least 3 characters");
        }

        UserAccount user = new UserAccount();
        user.setPlayerNumber(nextPlayerNumber(role));
        user.setUsername(normalizedUsername);
        user.setDisplayName(request.displayName().trim());
        user.setEmail(email);
        user.setRole(role);
        user.setAvatarColor(trimToNull(request.avatarColor()));
        user.setBadge(trimToNull(request.badge()));
        user.setAge(request.age());
        user.setBio(trimToNull(request.bio()));
        int startingScore = request.resolvedStartingScore() != null ? request.resolvedStartingScore() : 0;
        user.setScore(startingScore);
        user.setMonopolyCash(request.monopolyCash() != null
                ? request.monopolyCash()
                : appProperties.getSeed().getDefaultMonopolyCash());
        user.setSecretMission(trimToNull(request.secretMission()));
        user.setSecretMissionStatus(request.secretMissionStatus());
        user.setMetadataJson(trimToNull(request.metadataJson()));
        user.setAllowNameChange(Boolean.TRUE.equals(request.allowNameChange()));
        user.setSecretMissionHidden(false);

        if (request.password() != null && !request.password().isBlank() && !Boolean.TRUE.equals(request.sendInvite())) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
            user.setPendingActivation(false);
            user.setIsActive(true);
            user.setAcceptedTerms(true);
            user.setAcceptedTermsAt(Instant.now());
            UserAccount savedDirect = userAccountRepository.save(user);
            if (startingScore != 0) {
                activityLogService.logPointsChange(
                        savedDirect,
                        startingScore,
                        "Startscore bij aanmaken van speler",
                        null
                );
            }
            return DtoMapper.toHostUser(savedDirect);
        }

        // Pending activation invite flow
        String token = generateActivationToken();
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setPendingActivation(true);
        user.setIsActive(false);
        user.setAcceptedTerms(false);
        user.setActivationToken(token);
        user.setActivationTokenExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));

        UserAccount saved = userAccountRepository.save(user);
        String activationUrl = buildActivationUrl(token);
        EmailService.EmailDispatchResult mailResult = emailService.sendActivationInvite(
                saved.getEmail(),
                saved.getDisplayName(),
                saved.getUsername(),
                activationUrl
        );
        String createInviteDetail = startingScore != 0
                ? "@" + saved.getUsername() + " wacht op activatie (startscore: " + startingScore + " pts)"
                : "@" + saved.getUsername() + " wacht op activatie";
        activityLogService.logEvent(
                saved.getId(),
                saved.getDisplayName(),
                ActivityActionType.PLAYER_INVITED.name(),
                "Speler uitgenodigd — " + saved.getDisplayName(),
                createInviteDetail,
                startingScore,
                0,
                null
        );
        return DtoMapper.toHostUser(saved, mailResult.emailStatus(), mailResult.statusMessage(), activationUrl);
    }

    @Transactional
    public InvitePlayerResponse invitePlayer(InvitePlayerRequest request) {
        String normalizedUsername = request.username().trim().toLowerCase(Locale.ROOT);
        if (userAccountRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw ApiException.conflict("Username already exists: " + normalizedUsername);
        }

        String token = generateActivationToken();
        Instant expiresAt = Instant.now().plus(7, ChronoUnit.DAYS);
        int startingScore = request.resolvedStartingScore() != null ? request.resolvedStartingScore() : 0;

        UserAccount user = new UserAccount();
        user.setPlayerNumber(nextPlayerNumber(Role.PLAYER));
        user.setUsername(normalizedUsername);
        user.setDisplayName(request.displayName().trim());
        user.setEmail(request.email().trim());
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setRole(Role.PLAYER);
        user.setAvatarColor(trimToNull(request.avatarColor()));
        user.setBadge(trimToNull(request.badge()));
        user.setScore(startingScore);
        user.setMonopolyCash(request.monopolyCash() != null
                ? request.monopolyCash()
                : appProperties.getSeed().getDefaultMonopolyCash());
        user.setSecretMission(trimToNull(request.secretMission()));
        user.setAllowNameChange(Boolean.TRUE.equals(request.allowNameChange()));
        user.setSecretMissionHidden(false);
        user.setPendingActivation(true);
        user.setIsActive(false);
        user.setAcceptedTerms(false);
        user.setActivationToken(token);
        user.setActivationTokenExpiresAt(expiresAt);

        UserAccount saved = userAccountRepository.save(user);
        String activationUrl = buildActivationUrl(token);
        EmailService.EmailDispatchResult mailResult = emailService.sendActivationInvite(
                saved.getEmail(),
                saved.getDisplayName(),
                saved.getUsername(),
                activationUrl
        );

        String inviteDetail = startingScore != 0
                ? "Uitnodiging aangemaakt voor @" + saved.getUsername() + " (startscore: " + startingScore + " pts)"
                : "Uitnodiging aangemaakt voor @" + saved.getUsername();
        activityLogService.logEvent(
                saved.getId(),
                saved.getDisplayName(),
                ActivityActionType.PLAYER_INVITED.name(),
                "Speler uitgenodigd — " + saved.getDisplayName(),
                inviteDetail,
                startingScore,
                0,
                null
        );

        HostUserDto userDto = DtoMapper.toHostUser(
                saved,
                mailResult.emailStatus(),
                mailResult.statusMessage(),
                activationUrl
        );
        return new InvitePlayerResponse(
                userDto,
                token,
                activationUrl,
                expiresAt,
                mailResult.sent(),
                mailResult.emailStatus(),
                mailResult.statusMessage(),
                mailResult.statusMessage()
        );
    }

    @Transactional
    public InvitePlayerResponse resendActivation(UUID userId) {
        UserAccount user = userAccountRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + userId));
        if (!Boolean.TRUE.equals(user.getPendingActivation()) && Boolean.TRUE.equals(user.getAcceptedTerms()) && user.isActive()) {
            throw ApiException.conflict("Deze speler is al geactiveerd");
        }

        String token = generateActivationToken();
        Instant expiresAt = Instant.now().plus(7, ChronoUnit.DAYS);
        user.setPendingActivation(true);
        user.setIsActive(false);
        user.setActivationToken(token);
        user.setActivationTokenExpiresAt(expiresAt);

        UserAccount saved = userAccountRepository.save(user);
        String activationUrl = buildActivationUrl(token);
        EmailService.EmailDispatchResult mailResult = emailService.sendActivationInvite(
                saved.getEmail(),
                saved.getDisplayName(),
                saved.getUsername(),
                activationUrl
        );

        HostUserDto userDto = DtoMapper.toHostUser(
                saved,
                mailResult.emailStatus(),
                mailResult.statusMessage(),
                activationUrl
        );
        return new InvitePlayerResponse(
                userDto,
                token,
                activationUrl,
                expiresAt,
                mailResult.sent(),
                mailResult.emailStatus(),
                mailResult.statusMessage(),
                mailResult.statusMessage()
        );
    }

    @Transactional
    public HostUserDto updatePlayerSettingsByHost(UUID userId, UpdatePlayerSettingsByHostRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Request body is required");
        }
        UserAccount user = userAccountRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + userId));
        if (request.allowNameChange() != null) {
            user.setAllowNameChange(request.allowNameChange());
        }
        if (request.isActive() != null) {
            user.setIsActive(request.isActive());
        }
        if (request.secretMissionHidden() != null) {
            user.setSecretMissionHidden(request.secretMissionHidden());
        }
        if (request.email() != null) {
            user.setEmail(trimToNull(request.email()));
        }
        if (request.avatarColor() != null) {
            user.setAvatarColor(trimToNull(request.avatarColor()));
        }
        if (request.badge() != null) {
            user.setBadge(trimToNull(request.badge()));
        }
        if (request.displayName() != null && !request.displayName().isBlank()) {
            user.setDisplayName(request.displayName().trim());
        }
        return DtoMapper.toHostUser(userAccountRepository.save(user));
    }

    @Transactional(readOnly = true)
    public List<NameChangeRequestDto> listNameChangeRequests(String status) {
        List<NameChangeRequest> requests = (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim()))
                ? nameChangeRequestRepository.findAllWithUserOrdered()
                : nameChangeRequestRepository.findByStatusWithUser(status.trim());
        return requests.stream().map(DtoMapper::toNameChangeRequest).toList();
    }

    @Transactional
    public NameChangeRequestDto approveNameChangeRequest(UUID requestId, ReviewNameChangeRequest review) {
        NameChangeRequest req = nameChangeRequestRepository.findByIdWithUser(requestId)
                .orElseThrow(() -> ApiException.notFound("Naamwijzigingsverzoek niet gevonden: " + requestId));
        if (!"PENDING".equalsIgnoreCase(req.getStatus())) {
            throw ApiException.conflict("Dit verzoek is al afgehandeld met status " + req.getStatus());
        }

        UserAccount user = userAccountRepository.findByIdForUpdate(req.getUser().getId())
                .orElseThrow(() -> ApiException.notFound("Speler niet meer gevonden"));

        String oldName = user.getDisplayName();
        user.setDisplayName(req.getRequestedDisplayName());
        userAccountRepository.save(user);

        req.setStatus("APPROVED");
        req.setHostNote(review != null ? trimToNull(review.hostNote()) : null);
        req.setReviewedAt(Instant.now());
        NameChangeRequest saved = nameChangeRequestRepository.save(req);

        activityLogService.logEvent(
                user.getId(),
                user.getDisplayName(),
                ActivityActionType.NAME_CHANGE_APPROVED.name(),
                "Naamwijziging goedgekeurd: " + oldName + " → " + user.getDisplayName(),
                saved.getHostNote(),
                0,
                0,
                null
        );
        return DtoMapper.toNameChangeRequest(saved);
    }

    @Transactional
    public NameChangeRequestDto rejectNameChangeRequest(UUID requestId, ReviewNameChangeRequest review) {
        NameChangeRequest req = nameChangeRequestRepository.findByIdWithUser(requestId)
                .orElseThrow(() -> ApiException.notFound("Naamwijzigingsverzoek niet gevonden: " + requestId));
        if (!"PENDING".equalsIgnoreCase(req.getStatus())) {
            throw ApiException.conflict("Dit verzoek is al afgehandeld met status " + req.getStatus());
        }

        req.setStatus("REJECTED");
        req.setHostNote(review != null ? trimToNull(review.hostNote()) : null);
        req.setReviewedAt(Instant.now());
        NameChangeRequest saved = nameChangeRequestRepository.save(req);

        UserAccount user = req.getUser();
        activityLogService.logEvent(
                user != null ? user.getId() : null,
                user != null ? user.getDisplayName() : null,
                ActivityActionType.NAME_CHANGE_REJECTED.name(),
                "Naamwijziging afgewezen: " + req.getRequestedDisplayName(),
                saved.getHostNote(),
                0,
                0,
                null
        );
        return DtoMapper.toNameChangeRequest(saved);
    }

    @Transactional
    public HostUserDto updatePassword(UUID userId, UpdatePasswordRequest request) {
        String rawPassword = request != null ? request.resolvedPassword() : null;
        if (rawPassword == null || rawPassword.isBlank() || rawPassword.length() < 3 || rawPassword.length() > 128) {
            throw ApiException.badRequest("Password must be between 3 and 128 characters");
        }
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + userId));
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        return DtoMapper.toHostUser(userAccountRepository.save(user));
    }

    @Transactional
    public Map<String, Object> deleteUser(UUID userId, AuthenticatedUser actor) {
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + userId));

        if (actor != null && actor.userId() != null && actor.userId().equals(userId)) {
            throw ApiException.badRequest("Je kunt je eigen ingelogde host-account niet verwijderen");
        }
        if (user.getRole() == Role.HOST && userAccountRepository.countByRole(Role.HOST) <= 1) {
            throw ApiException.conflict("Het laatste HOST-account kan niet worden verwijderd");
        }

        // Remove all FK-linked child records cleanly before deleting UserAccount
        roundVoteRepository.deleteByVoterOrTargetUserId(userId);
        roundScoreRepository.deleteByUserId(userId);
        roundSubmissionRepository.deleteByUserId(userId);
        nameChangeRequestRepository.deleteByUserId(userId);
        userAccountRepository.delete(user);

        activityLogService.logEvent(
                null,
                user.getDisplayName(),
                ActivityActionType.PLAYER_REMOVED.name(),
                "Speler verwijderd — " + user.getDisplayName(),
                "Account @" + user.getUsername() + " verwijderd door de Host",
                0,
                0,
                null
        );

        return Map.of(
                "message", "User deleted successfully",
                "userId", userId,
                "username", user.getUsername()
        );
    }

    @Transactional
    public HostMutationResponse updateSecretMission(UUID userId, UpdateSecretMissionRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Request body is required");
        }
        UserAccount user = userAccountRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + userId));

        if (request.secretMission() != null) {
            user.setSecretMission(trimToNull(request.secretMission()));
        }
        String resolvedStatus = request.resolvedStatus();
        if (resolvedStatus != null) {
            user.setSecretMissionStatus(resolvedStatus);
        }

        int bonusPoints = safeInt(request.resolvedBonusPoints());
        if (bonusPoints != 0) {
            user.setScore(safeInt(user.getScore()) + bonusPoints);
        }

        UserAccount savedUser = userAccountRepository.saveAndFlush(user);
        ActivityLog savedLog = activityLogService.logSecretMissionUpdated(
                savedUser,
                savedUser.getSecretMissionStatus(),
                bonusPoints,
                request.reason(),
                request.metadataJson()
        );
        return new HostMutationResponse(DtoMapper.toHostUser(savedUser), DtoMapper.toActivityLog(savedLog));
    }

    @Transactional
    public HostMutationResponse completeSecretMission(UUID userId, UpdateSecretMissionRequest request) {
        UserAccount user = userAccountRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + userId));

        if (request != null && request.secretMission() != null) {
            user.setSecretMission(trimToNull(request.secretMission()));
        }
        user.setSecretMissionStatus(SecretMissionStatus.COMPLETED);

        int bonusPoints = (request != null && request.resolvedBonusPoints() != null)
                ? request.resolvedBonusPoints()
                : 10;
        if (bonusPoints != 0) {
            user.setScore(safeInt(user.getScore()) + bonusPoints);
        }

        String reason = request != null && request.reason() != null && !request.reason().isBlank()
                ? request.reason().trim()
                : "Geheime opdracht gehaald (" + (bonusPoints >= 0 ? "+" + bonusPoints : bonusPoints) + " pts)";

        UserAccount savedUser = userAccountRepository.saveAndFlush(user);
        ActivityLog savedLog = activityLogService.logSecretMissionUpdated(
                savedUser,
                SecretMissionStatus.COMPLETED.name(),
                bonusPoints,
                reason,
                request != null ? request.metadataJson() : null
        );
        return new HostMutationResponse(DtoMapper.toHostUser(savedUser), DtoMapper.toActivityLog(savedLog));
    }

    @Transactional(readOnly = true)
    public List<ActivityLogDto> listActivities(Integer limit) {
        return activityLogService.getHostActivities(limit);
    }

    @Transactional
    public HostMutationResponse adjustPoints(AdjustPointsRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Request body is required");
        }
        UUID targetUserId = request.resolvedUserId();
        if (targetUserId == null) {
            throw ApiException.badRequest("userId (of playerId) is verplicht");
        }
        Integer resolvedDelta = request.resolvedDelta();
        if (resolvedDelta == null) {
            throw ApiException.badRequest("delta (of points/pointsDelta) is verplicht");
        }
        UserAccount user = userAccountRepository.findByIdForUpdate(targetUserId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + targetUserId));

        int delta = resolvedDelta;
        user.setScore(safeInt(user.getScore()) + delta);
        UserAccount savedUser = userAccountRepository.saveAndFlush(user);

        ActivityLog savedLog = activityLogService.logPointsChange(
                savedUser,
                delta,
                request.resolvedReason(),
                request.metadataJson()
        );
        return new HostMutationResponse(DtoMapper.toHostUser(savedUser), DtoMapper.toActivityLog(savedLog));
    }

    @Transactional
    public HostMutationResponse adjustMonopoly(AdjustMonopolyRequest request) {
        UserAccount user = userAccountRepository.findByIdForUpdate(request.userId())
                .orElseThrow(() -> ApiException.notFound("User not found: " + request.userId()));

        int current = safeInt(user.getMonopolyCash());
        boolean allowNegative = Boolean.TRUE.equals(request.allowNegative());
        int updated = allowNegative ? current + request.delta() : Math.max(0, current + request.delta());
        int actualDelta = updated - current;

        user.setMonopolyCash(updated);
        UserAccount savedUser = userAccountRepository.saveAndFlush(user);

        ActivityLog savedLog = activityLogService.logMonopolyChange(
                savedUser,
                actualDelta,
                request.reason(),
                request.metadataJson()
        );
        return new HostMutationResponse(DtoMapper.toHostUser(savedUser), DtoMapper.toActivityLog(savedLog));
    }

    @Transactional
    public HostMutationResponse triggerPowerup(TriggerPowerupRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Request body is required");
        }
        String powerupName = request.resolvedPowerupName();
        if (powerupName == null) {
            throw ApiException.badRequest("powerupName is required");
        }
        boolean isSabotage = Boolean.TRUE.equals(request.isSabotage());
        int pointsDelta = safeInt(request.resolvedPointsDelta());
        int requestedMonopolyDelta = safeInt(request.monopolyDelta());
        int actualMonopolyDelta = 0;

        UUID targetUserId = request.resolvedTargetUserId();
        UserAccount savedUser = null;
        if (targetUserId != null) {
            UserAccount target = userAccountRepository.findByIdForUpdate(targetUserId)
                    .orElseThrow(() -> ApiException.notFound("Target user not found: " + targetUserId));

            if (pointsDelta != 0) {
                target.setScore(safeInt(target.getScore()) + pointsDelta);
            }
            if (requestedMonopolyDelta != 0) {
                int current = safeInt(target.getMonopolyCash());
                int updated = Boolean.TRUE.equals(request.allowNegativeMonopoly())
                        ? current + requestedMonopolyDelta
                        : Math.max(0, current + requestedMonopolyDelta);
                actualMonopolyDelta = updated - current;
                target.setMonopolyCash(updated);
            }
            savedUser = userAccountRepository.saveAndFlush(target);
        }

        ActivityLog savedLog = activityLogService.logPowerupOrSabotage(
                savedUser,
                isSabotage,
                request.actionType(),
                powerupName,
                request.description(),
                pointsDelta,
                actualMonopolyDelta,
                request.metadataJson()
        );
        return new HostMutationResponse(
                savedUser != null ? DtoMapper.toHostUser(savedUser) : null,
                DtoMapper.toActivityLog(savedLog)
        );
    }

    @Transactional
    public ActivityLogDto logCustomActivity(CustomActivityRequest request) {
        UserAccount target = null;
        if (request.targetUserId() != null) {
            target = userAccountRepository.findById(request.targetUserId())
                    .orElseThrow(() -> ApiException.notFound("Target user not found: " + request.targetUserId()));
        }

        ActivityLog savedLog = activityLogService.logEvent(
                target != null ? target.getId() : null,
                target != null ? target.getDisplayName() : null,
                request.actionType(),
                request.title(),
                request.detail(),
                request.pointsDelta(),
                request.monopolyDelta(),
                request.metadataJson()
        );
        return DtoMapper.toActivityLog(savedLog);
    }

    @Transactional(readOnly = true)
    public List<GameRoundDto> listRounds() {
        return gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc()
                .stream()
                .map(r -> DtoMapper.toGameRound(r, true))
                .toList();
    }

    @Transactional
    public GameRoundDto createRound(CreateRoundRequest request) {
        GameRound round = new GameRound();
        round.setTitle(request.title().trim());
        round.setCategory(request.category());
        round.setDescription(trimToNull(request.description()));
        round.setExternalUrl(validateSafeUrl(request.resolvedUrl()));
        round.setLobbyUrl(validateSafeUrl(request.lobbyUrl()));
        round.setRoomCode(trimToNull(request.roomCode()));
        round.setBuiltInType(request.resolvedBuiltInType());
        round.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        round.setRules(trimToNull(request.rules()));
        round.setPointsDistributionJson(trimToNull(request.pointsDistributionJson()));
        round.setConfigJson(trimToNull(request.configJson()));
        round.setStatus(request.status());
        round.setSortOrder(request.sortOrder() != null ? request.sortOrder() : 0);
        round.setTemplateId(request.templateId());
        round.setAssignedPlayerIdsJson(JsonProfileHelper.serializeUuidList(request.playerIds()));

        boolean autoScoring = request.autoScoringEnabled() != null
                ? request.autoScoringEnabled()
                : AUTO_SCORABLE_MODES.contains(round.getBuiltInType());
        round.setAutoScoringEnabled(autoScoring);
        round.setScoreMultiplier(validateMultiplier(request.scoreMultiplier()));

        if (request.durationSeconds() != null && request.durationSeconds() > 0) {
            round.setDurationSeconds(request.durationSeconds());
        }

        boolean deactivateOthers = request.deactivateOtherActiveRounds() == null || request.deactivateOtherActiveRounds();
        if (RoundStatus.ACTIVE.name().equalsIgnoreCase(round.getStatus())) {
            if (deactivateOthers) {
                finishOtherActiveRounds(null);
            }
            Instant now = Instant.now();
            round.setStartedAt(now);
            if (round.getDurationSeconds() != null && round.getDurationSeconds() > 0) {
                round.setEndsAt(now.plusSeconds(round.getDurationSeconds()));
            }
        } else if (RoundStatus.FINISHED.name().equalsIgnoreCase(round.getStatus())) {
            round.setFinishedAt(Instant.now());
        }

        if (Boolean.TRUE.equals(request.saveAsTemplate()) && round.getTemplateId() == null) {
            var createdTemplate = templateAndSmartPickService.saveRoundAsTemplate(round);
            round.setTemplateId(createdTemplate.id());
        }

        GameRound saved = gameRoundRepository.save(round);
        syncAssignedPlayers(saved, request.playerIds());

        if (RoundStatus.ACTIVE.name().equalsIgnoreCase(saved.getStatus())) {
            activityLogService.logRoundEvent(saved, ActivityActionType.ROUND_STARTED.name(), "Ronde gestart: " + saved.getTitle());
        } else if (RoundStatus.FINISHED.name().equalsIgnoreCase(saved.getStatus())) {
            activityLogService.logRoundEvent(saved, ActivityActionType.ROUND_FINISHED.name(), "Ronde afgerond: " + saved.getTitle());
        }

        return DtoMapper.toGameRound(saved, true);
    }

    @Transactional
    public GameRoundDto updateRound(UUID roundId, UpdateRoundRequest request) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));

        String previousStatus = round.getStatus();

        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw ApiException.badRequest("Round title cannot be blank");
            }
            round.setTitle(request.title().trim());
        }
        if (request.category() != null && !request.category().isBlank()) {
            round.setCategory(request.category());
        }
        if (request.description() != null) {
            round.setDescription(trimToNull(request.description()));
        }
        if (request.resolvedUrl() != null) {
            round.setExternalUrl(validateSafeUrl(request.resolvedUrl()));
        }
        if (request.lobbyUrl() != null) {
            round.setLobbyUrl(validateSafeUrl(request.lobbyUrl()));
        }
        if (request.roomCode() != null) {
            round.setRoomCode(trimToNull(request.roomCode()));
        }
        if (request.resolvedBuiltInType() != null && !request.resolvedBuiltInType().isBlank()) {
            round.setBuiltInType(request.resolvedBuiltInType());
        }
        if (request.scenarioPrompt() != null) {
            round.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        }
        if (request.rules() != null) {
            round.setRules(trimToNull(request.rules()));
        }
        if (request.pointsDistributionJson() != null) {
            round.setPointsDistributionJson(trimToNull(request.pointsDistributionJson()));
        }
        if (request.configJson() != null) {
            round.setConfigJson(trimToNull(request.configJson()));
        }
        if (request.sortOrder() != null) {
            round.setSortOrder(request.sortOrder());
        }
        if (request.autoScoringEnabled() != null) {
            round.setAutoScoringEnabled(request.autoScoringEnabled());
        }
        if (request.scoreMultiplier() != null) {
            round.setScoreMultiplier(validateMultiplier(request.scoreMultiplier()));
        }
        if (request.playerIds() != null) {
            round.setAssignedPlayerIdsJson(JsonProfileHelper.serializeUuidList(request.playerIds()));
        }
        if (request.durationSeconds() != null) {
            if (request.durationSeconds() <= 0) {
                round.setDurationSeconds(null);
                round.setEndsAt(null);
            } else {
                round.setDurationSeconds(request.durationSeconds());
            }
        }
        if (request.status() != null && !request.status().isBlank()) {
            round.setStatus(request.status());
        }

        boolean transitioningToActive = RoundStatus.ACTIVE.name().equalsIgnoreCase(round.getStatus())
                && !RoundStatus.ACTIVE.name().equalsIgnoreCase(previousStatus);
        boolean transitioningToFinished = RoundStatus.FINISHED.name().equalsIgnoreCase(round.getStatus())
                && !RoundStatus.FINISHED.name().equalsIgnoreCase(previousStatus);

        boolean deactivateOthers = request.deactivateOtherActiveRounds() == null || request.deactivateOtherActiveRounds();
        if (transitioningToActive && deactivateOthers) {
            finishOtherActiveRounds(round.getId());
        }

        if (transitioningToActive) {
            Instant now = Instant.now();
            round.setStartedAt(now);
            round.setFinishedAt(null);
            if (round.getDurationSeconds() != null && round.getDurationSeconds() > 0) {
                round.setEndsAt(now.plusSeconds(round.getDurationSeconds()));
            }
        } else if (transitioningToFinished) {
            markRoundFinishedTiming(round);
        }

        GameRound saved = gameRoundRepository.save(round);
        if (request.playerIds() != null) {
            syncAssignedPlayers(saved, request.playerIds());
        }

        if (!saved.getStatus().equalsIgnoreCase(previousStatus)) {
            if (RoundStatus.ACTIVE.name().equalsIgnoreCase(saved.getStatus())) {
                activityLogService.logRoundEvent(saved, ActivityActionType.ROUND_STARTED.name(), "Ronde gestart: " + saved.getTitle());
            } else if (RoundStatus.FINISHED.name().equalsIgnoreCase(saved.getStatus())) {
                if (saved.isAutoScoringEnabled()) {
                    minigameService.applySuggestedScores(saved, false, "Automatische eindscore");
                }
                activityLogService.logRoundEvent(saved, ActivityActionType.ROUND_FINISHED.name(), "Ronde afgerond: " + saved.getTitle());
            } else {
                activityLogService.logRoundEvent(saved, ActivityActionType.GENERAL.name(), "Ronde status (" + saved.getStatus() + "): " + saved.getTitle());
            }
        }

        return DtoMapper.toGameRound(saved, true);
    }

    @Transactional
    public GameRoundDto startRoundFromTemplate(UUID templateId, StartRoundFromTemplateRequest request) {
        GameTemplate template = templateAndSmartPickService.getTemplateEntity(templateId);
        String effectiveTitle = (request != null && request.title() != null && !request.title().isBlank())
                ? request.title().trim()
                : template.getTitle();
        String effectiveDesc = (request != null && request.description() != null)
                ? request.description()
                : template.getDescription();
        String effectiveGameUrl = (request != null && request.gameUrl() != null)
                ? request.gameUrl()
                : template.getGameUrl();
        String effectivePointsDist = (request != null && request.pointsDistributionJson() != null)
                ? request.pointsDistributionJson()
                : template.getPointsDistributionJson();
        Integer effectiveDuration = (request != null && request.durationSeconds() != null)
                ? request.durationSeconds()
                : template.getDefaultDurationSeconds();
        Integer effectiveMultiplier = (request != null && request.scoreMultiplier() != null)
                ? request.scoreMultiplier()
                : template.getScoreMultiplier();
        Boolean effectiveAuto = (request != null && request.autoScoringEnabled() != null)
                ? request.autoScoringEnabled()
                : template.getAutoScoringEnabled();
        String targetStatus = (request != null && request.status() != null && !request.status().isBlank())
                ? request.status()
                : RoundStatus.ACTIVE.name();

        CreateRoundRequest createReq = new CreateRoundRequest(
                effectiveTitle,
                template.getCategory(),
                effectiveDesc,
                effectiveGameUrl,
                null,
                effectiveGameUrl,
                request != null ? request.lobbyUrl() : null,
                request != null ? request.roomCode() : null,
                template.getBuiltInType(),
                template.getBuiltInType(),
                template.getScenarioPrompt(),
                template.getRules(),
                effectivePointsDist,
                template.getConfigJson(),
                targetStatus,
                0,
                effectiveAuto,
                effectiveMultiplier,
                effectiveDuration,
                request != null ? request.deactivateOtherActiveRounds() : Boolean.TRUE,
                request != null ? request.playerIds() : null,
                template.getId(),
                Boolean.FALSE
        );
        return createRound(createReq);
    }

    @Transactional
    public GameRoundDto cloneRound(UUID roundId, CloneRoundRequest request) {
        GameRound source = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));

        String title = (request != null && request.title() != null && !request.title().isBlank())
                ? request.title().trim()
                : source.getTitle();
        String gameUrl = (request != null && request.gameUrl() != null) ? request.gameUrl() : source.getExternalUrl();
        String pointsDist = (request != null && request.pointsDistributionJson() != null)
                ? request.pointsDistributionJson()
                : source.getPointsDistributionJson();
        Integer duration = (request != null && request.durationSeconds() != null)
                ? request.durationSeconds()
                : source.getDurationSeconds();
        Integer multiplier = (request != null && request.scoreMultiplier() != null)
                ? request.scoreMultiplier()
                : source.getEffectiveScoreMultiplier();
        String status = (request != null && request.status() != null && !request.status().isBlank())
                ? request.status()
                : RoundStatus.ACTIVE.name();

        CreateRoundRequest createReq = new CreateRoundRequest(
                title,
                source.getCategory(),
                source.getDescription(),
                gameUrl,
                null,
                gameUrl,
                request != null ? request.lobbyUrl() : null,
                request != null ? request.roomCode() : null,
                source.getBuiltInType(),
                source.getBuiltInType(),
                source.getScenarioPrompt(),
                source.getRules(),
                pointsDist,
                source.getConfigJson(),
                status,
                source.getSortOrder(),
                source.isAutoScoringEnabled(),
                multiplier,
                duration,
                request != null ? request.deactivateOtherActiveRounds() : Boolean.TRUE,
                request != null ? request.playerIds() : null,
                source.getTemplateId(),
                Boolean.FALSE
        );
        return createRound(createReq);
    }

    @Transactional(readOnly = true)
    public List<PastGameSummaryDto> listPastGames() {
        List<GameRound> finishedRounds = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.FINISHED.name())
                .stream()
                .sorted(Comparator.comparing(
                        (GameRound r) -> r.getFinishedAt() != null ? r.getFinishedAt()
                                : (r.getStartedAt() != null ? r.getStartedAt() : r.getCreatedAt()),
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();

        if (finishedRounds.isEmpty()) {
            return List.of();
        }

        List<UUID> roundIds = finishedRounds.stream().map(GameRound::getId).toList();
        List<RoundScore> allScores = roundScoreRepository.findAllByRoundIdsWithUser(roundIds);
        Map<UUID, List<RoundScore>> scoresByRound = allScores.stream()
                .filter(rs -> rs.getRound() != null && rs.getRound().getId() != null)
                .collect(java.util.stream.Collectors.groupingBy(rs -> rs.getRound().getId()));

        return finishedRounds.stream().map(round -> {
            List<RoundScoreDto> leaderboard = roundStandingsService.toRankedRoundScores(
                    scoresByRound.getOrDefault(round.getId(), List.of())
            );
            RoundScoreDto mvp = leaderboard.stream()
                    .filter(s -> s.points() != null && s.points() > 0)
                    .findFirst()
                    .orElse(leaderboard.isEmpty() ? null : leaderboard.get(0));
            return new PastGameSummaryDto(
                    DtoMapper.toGameRound(round, true),
                    round.getDurationSeconds(),
                    mvp,
                    leaderboard,
                    leaderboard.size()
            );
        }).toList();
    }

    @Transactional
    public Map<String, Object> deleteRound(UUID roundId) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        roundVoteRepository.deleteByRoundId(roundId);
        roundScoreRepository.deleteByRoundId(roundId);
        roundSubmissionRepository.deleteByRoundId(roundId);
        gameRoundRepository.delete(round);
        return Map.of("message", "Round deleted successfully", "roundId", roundId);
    }

    @Transactional(readOnly = true)
    public HostRoundLiveResponse getRoundLive(UUID roundId) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        RoundStandingsService.RoundLiveSnapshot snapshot = roundStandingsService.buildRoundSnapshot(round);
        List<RoundSubmissionDto> submissions = snapshot.submissions().stream()
                .map(DtoMapper::toSubmission)
                .toList();
        List<RoundVoteDto> votes = snapshot.votes().stream()
                .map(DtoMapper::toRoundVote)
                .toList();

        return new HostRoundLiveResponse(
                DtoMapper.toGameRound(round, true),
                snapshot.roundLeaderboard(),
                snapshot.participants(),
                snapshot.submittedUserIds(),
                snapshot.votedUserIds(),
                snapshot.completedUserIds(),
                snapshot.participatedCount(),
                snapshot.totalPlayers(),
                submissions,
                votes,
                snapshot.voteSummary(),
                Instant.now()
        );
    }

    @Transactional
    public GameRoundDto setRoundTimer(UUID roundId, RoundTimerRequest request) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        if (request == null || Boolean.TRUE.equals(request.clearTimer())
                || (request.durationSeconds() != null && request.durationSeconds() <= 0)) {
            round.setDurationSeconds(null);
            round.setEndsAt(null);
        } else {
            int seconds = request.durationSeconds() != null ? request.durationSeconds() : 60;
            if (seconds > 86_400) {
                throw ApiException.badRequest("Timer duration cannot exceed 86400 seconds");
            }
            Instant now = Instant.now();
            if (round.getStartedAt() == null) {
                round.setStartedAt(now);
            }
            round.setDurationSeconds(seconds);
            round.setEndsAt(now.plusSeconds(seconds));
        }
        return DtoMapper.toGameRound(gameRoundRepository.save(round), true);
    }

    @Transactional
    public List<RoundScoreDto> upsertRoundScore(UUID roundId, UpsertRoundScoreRequest request) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        UserAccount user = userAccountRepository.findById(request.userId())
                .orElseThrow(() -> ApiException.notFound("User not found: " + request.userId()));

        int points = Boolean.TRUE.equals(request.applyMultiplier())
                ? request.points() * round.getEffectiveScoreMultiplier()
                : request.points();
        boolean override = request.overrideSuggested() == null || request.overrideSuggested();
        RoundScore updated = minigameService.applyConfirmedRoundPoints(
                round,
                user,
                points,
                override,
                override ? "OVERRIDDEN" : "CONFIRMED",
                request.note(),
                ActivityActionType.ROUND_SCORED.name(),
                request.metadataJson()
        );
        if (request.rawMetric() != null) {
            updated.setRawMetric(request.rawMetric());
        }
        if (request.metricLabel() != null) {
            updated.setMetricLabel(trimToNull(request.metricLabel()));
        }
        roundScoreRepository.saveAndFlush(updated);

        return roundStandingsService.getRoundLeaderboard(roundId);
    }

    @Transactional
    public List<RoundScoreDto> bulkRoundScores(UUID roundId, BulkRoundScoresRequest request) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        int multiplier = Boolean.TRUE.equals(request.applyMultiplier()) ? round.getEffectiveScoreMultiplier() : 1;
        for (BulkRoundScoresRequest.ScoreEntry entry : request.scores()) {
            UserAccount user = userAccountRepository.findById(entry.userId())
                    .orElseThrow(() -> ApiException.notFound("User not found: " + entry.userId()));
            String note = entry.note() != null ? entry.note() : request.reason();
            minigameService.applyConfirmedRoundPoints(
                    round,
                    user,
                    entry.points() * multiplier,
                    true,
                    "CONFIRMED",
                    note,
                    ActivityActionType.BULK_SCORED.name(),
                    null
            );
        }
        return roundStandingsService.getRoundLeaderboard(roundId);
    }

    @Transactional
    public List<RoundScoreDto> awardRoundPoints(UUID roundId, RoundPointsRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Request body is required");
        }
        if (request.scores() != null && !request.scores().isEmpty()) {
            return bulkRoundScores(roundId, new BulkRoundScoresRequest(
                    request.scores(),
                    request.resolvedNote(),
                    request.applyMultiplier()
            ));
        }

        UUID targetUserId = request.resolvedUserId();
        if (targetUserId == null) {
            throw ApiException.badRequest("userId (of playerId) of scores is verplicht");
        }
        if (request.points() == null && request.resolvedDelta() == null) {
            throw ApiException.badRequest("Geef points of delta/pointsDelta mee");
        }

        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        UserAccount user = userAccountRepository.findById(targetUserId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + targetUserId));

        int multiplier = Boolean.TRUE.equals(request.applyMultiplier()) ? round.getEffectiveScoreMultiplier() : 1;
        int targetPoints;
        if (request.points() != null) {
            targetPoints = request.points() * multiplier;
        } else {
            int existingRoundPoints = roundScoreRepository.findByRoundIdAndUserIdWithUser(roundId, targetUserId)
                    .map(rs -> safeInt(rs.getPoints()))
                    .orElse(0);
            targetPoints = existingRoundPoints + (request.resolvedDelta() * multiplier);
        }

        boolean override = request.overrideSuggested() == null || request.overrideSuggested();
        RoundScore updated = minigameService.applyConfirmedRoundPoints(
                round,
                user,
                targetPoints,
                override,
                override ? "OVERRIDDEN" : "CONFIRMED",
                request.resolvedNote(),
                ActivityActionType.ROUND_SCORED.name(),
                request.metadataJson()
        );
        if (request.rawMetric() != null) {
            updated.setRawMetric(request.rawMetric());
        }
        if (request.metricLabel() != null) {
            updated.setMetricLabel(trimToNull(request.metricLabel()));
        }
        roundScoreRepository.saveAndFlush(updated);

        return roundStandingsService.getRoundLeaderboard(roundId);
    }

    @Transactional
    public List<RoundScoreDto> applySuggestedScores(UUID roundId, ApplySuggestedScoresRequest request) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        boolean includeOverridden = request != null && Boolean.TRUE.equals(request.includeOverridden());
        String reason = request != null ? request.reason() : null;
        return minigameService.applySuggestedScores(round, includeOverridden, reason);
    }

    @Transactional
    public HostMutationResponse undoLastActivity() {
        ActivityLog latestReversible = activityLogRepository.findTop30ByOrderByCreatedAtDesc()
                .stream()
                .filter(log -> !log.isUndone()
                        && log.getTargetUserId() != null
                        && (safeInt(log.getPointsDelta()) != 0 || safeInt(log.getMonopolyDelta()) != 0))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Geen omkeerbare punten- of Monopoly-acties gevonden"));
        return undoActivity(latestReversible.getId());
    }

    @Transactional
    public HostMutationResponse undoActivity(UUID activityId) {
        ActivityLog original = activityLogRepository.findById(activityId)
                .orElseThrow(() -> ApiException.notFound("Activity log not found: " + activityId));

        if (original.isUndone()) {
            throw ApiException.conflict("Deze actie is al ongedaan gemaakt");
        }
        int pointsToReverse = -safeInt(original.getPointsDelta());
        int monopolyToReverse = -safeInt(original.getMonopolyDelta());
        if (original.getTargetUserId() == null || (pointsToReverse == 0 && monopolyToReverse == 0)) {
            throw ApiException.badRequest("Deze log-actie bevat geen omkeerbare punten- of Monopoly-mutatie");
        }

        UserAccount target = userAccountRepository.findByIdForUpdate(original.getTargetUserId())
                .orElseThrow(() -> ApiException.notFound("Doelspeler bestaat niet meer: " + original.getTargetUserId()));

        target.setScore(safeInt(target.getScore()) + pointsToReverse);
        target.setMonopolyCash(Math.max(0, safeInt(target.getMonopolyCash()) + monopolyToReverse));
        UserAccount savedUser = userAccountRepository.saveAndFlush(target);

        if (pointsToReverse != 0) {
            UUID roundId = extractUuidFromMetadata(original.getMetadataJson(), "roundId");
            if (roundId != null) {
                roundScoreRepository.findByRoundIdAndUserIdWithUser(roundId, savedUser.getId())
                        .ifPresent(rs -> {
                            int reversedRoundPoints = safeInt(rs.getPoints()) + pointsToReverse;
                            rs.setPoints(reversedRoundPoints);
                            if (reversedRoundPoints == 0 && rs.getSuggestedPoints() == null) {
                                rs.setStatus("PENDING");
                            }
                            roundScoreRepository.saveAndFlush(rs);
                        });
            }
            UUID submissionId = extractUuidFromMetadata(original.getMetadataJson(), "submissionId");
            if (submissionId != null) {
                roundSubmissionRepository.findById(submissionId)
                        .ifPresent(sub -> {
                            if (sub.getPointsAwarded() != null) {
                                int updatedSubPts = sub.getPointsAwarded() + pointsToReverse;
                                sub.setPointsAwarded(updatedSubPts == 0 ? null : updatedSubPts);
                                if (updatedSubPts == 0) {
                                    sub.setScoredAt(null);
                                }
                                roundSubmissionRepository.saveAndFlush(sub);
                            }
                        });
            }
        }

        original.setUndone(true);
        activityLogRepository.saveAndFlush(original);

        String originalLabel = original.getTitle() != null ? original.getTitle() : original.getActionType();
        ActivityLog compensating = activityLogService.logEvent(
                savedUser.getId(),
                savedUser.getDisplayName(),
                ActivityActionType.UNDO_ACTION.name(),
                "Ongedaan gemaakt: " + originalLabel,
                "Host maakte eerdere wijziging ongedaan (" + pointsToReverse + " pts)",
                pointsToReverse,
                monopolyToReverse,
                "{\"undoneActivityId\":\"" + original.getId() + "\"}"
        );
        compensating.setUndone(true);
        compensating = activityLogRepository.saveAndFlush(compensating);

        return new HostMutationResponse(DtoMapper.toHostUser(savedUser), DtoMapper.toActivityLog(compensating));
    }

    @Transactional(readOnly = true)
    public List<RoundSubmissionDto> getRoundSubmissions(UUID roundId) {
        if (!gameRoundRepository.existsById(roundId)) {
            throw ApiException.notFound("Round not found: " + roundId);
        }
        return roundSubmissionRepository.findAllByRoundIdWithUser(roundId)
                .stream()
                .map(DtoMapper::toSubmission)
                .toList();
    }

    @Transactional
    public ScoreSubmissionResponse scoreSubmission(UUID submissionId, ScoreSubmissionRequest request) {
        RoundSubmission submission = roundSubmissionRepository.findByIdWithUserAndRound(submissionId)
                .orElseThrow(() -> ApiException.notFound("Submission not found: " + submissionId));

        UserAccount user = userAccountRepository.findByIdForUpdate(submission.getUser().getId())
                .orElseThrow(() -> ApiException.notFound("Submitting user not found"));

        RoundScore existingRoundScore = roundScoreRepository
                .findByRoundIdAndUserIdWithUser(submission.getRound().getId(), user.getId())
                .orElse(null);
        int previousPoints = existingRoundScore != null
                ? safeInt(existingRoundScore.getPoints())
                : (submission.getPointsAwarded() != null ? submission.getPointsAwarded() : 0);
        int newPoints = request.pointsAwarded();
        int delta = newPoints - previousPoints;

        minigameService.applyConfirmedRoundPoints(
                submission.getRound(),
                user,
                newPoints,
                false,
                "CONFIRMED",
                trimToNull(request.hostNote()),
                ActivityActionType.SUBMISSION_SCORED.name(),
                request.metadataJson(),
                false
        );

        submission.setPointsAwarded(newPoints);
        submission.setHostNote(trimToNull(request.hostNote()));
        submission.setScoredAt(Instant.now());
        RoundSubmission savedSubmission = roundSubmissionRepository.saveAndFlush(submission);
        UserAccount savedUser = userAccountRepository.findById(user.getId()).orElse(user);

        ActivityLog savedLog = activityLogService.logSubmissionScored(
                savedUser,
                submission.getRound(),
                savedSubmission.getId(),
                newPoints,
                delta,
                savedSubmission.getHostNote(),
                request.metadataJson()
        );

        return new ScoreSubmissionResponse(
                DtoMapper.toSubmission(savedSubmission),
                DtoMapper.toHostUser(savedUser),
                DtoMapper.toActivityLog(savedLog)
        );
    }

    private static UUID extractUuidFromMetadata(String metadataJson, String fieldName) {
        if (metadataJson == null || metadataJson.isBlank()) {
            return null;
        }
        try {
            tools.jackson.databind.JsonNode node = new tools.jackson.databind.ObjectMapper()
                    .readTree(metadataJson)
                    .get(fieldName);
            if (node == null || node.isNull()) {
                return null;
            }
            String text = node.asString(null);
            return (text != null && !text.isBlank()) ? UUID.fromString(text.trim()) : null;
        } catch (Exception ex) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public GameRound getRoundEntity(UUID roundId) {
        return gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
    }

    private void finishOtherActiveRounds(UUID excludeRoundId) {
        List<GameRound> activeRounds = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.ACTIVE.name());
        for (GameRound other : activeRounds) {
            if (excludeRoundId == null || !other.getId().equals(excludeRoundId)) {
                other.setStatus(RoundStatus.FINISHED);
                markRoundFinishedTiming(other);
                gameRoundRepository.save(other);
                if (other.isAutoScoringEnabled()) {
                    minigameService.applySuggestedScores(other, false, "Automatische eindscore");
                }
                activityLogService.logRoundEvent(other, ActivityActionType.ROUND_FINISHED.name(), "Ronde afgerond: " + other.getTitle());
            }
        }
    }

    private static void markRoundFinishedTiming(GameRound round) {
        Instant now = Instant.now();
        if (round.getFinishedAt() == null) {
            round.setFinishedAt(now);
        }
        if (round.getStartedAt() != null) {
            long elapsed = Math.max(0L, Duration.between(round.getStartedAt(), round.getFinishedAt()).getSeconds());
            round.setDurationSeconds((int) Math.min(Integer.MAX_VALUE, elapsed));
        }
    }

    private void syncAssignedPlayers(GameRound round, List<UUID> playerIds) {
        if (playerIds == null || playerIds.isEmpty()) {
            return;
        }
        for (UUID uid : playerIds) {
            if (uid == null) {
                continue;
            }
            if (roundScoreRepository.findByRoundIdAndUserIdWithUser(round.getId(), uid).isPresent()) {
                continue;
            }
            UserAccount player = userAccountRepository.findById(uid)
                    .orElseThrow(() -> ApiException.notFound("Speler niet gevonden: " + uid));
            if (player.getRole() != Role.PLAYER) {
                continue;
            }
            RoundScore rs = new RoundScore();
            rs.setRound(round);
            rs.setUser(player);
            rs.setPoints(0);
            rs.setStatus("ASSIGNED");
            roundScoreRepository.save(rs);
        }
    }

    private Integer nextPlayerNumber(Role role) {
        if (role != Role.PLAYER) {
            return null;
        }
        Integer max = userAccountRepository.findMaxPlayerNumberByRole(Role.PLAYER);
        return (max != null ? max : 0) + 1;
    }

    private static String generateActivationToken() {
        byte[] bytes = new byte[24];
        TOKEN_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String buildActivationUrl(String token) {
        return appProperties.getFrontendUrl() + "/activate?token=" + token;
    }

    private static Role parseOptionalRole(String roleFilter) {
        if (roleFilter == null || roleFilter.isBlank()) {
            return null;
        }
        try {
            return Role.valueOf(roleFilter.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("Invalid role filter: " + roleFilter + ". Expected PLAYER or HOST");
        }
    }

    private static int safeInt(Integer value) {
        return value != null ? value : 0;
    }

    private static String validateSafeUrl(String rawUrl) {
        return JsonProfileHelper.validateSafeUrl(rawUrl);
    }

    private static int validateMultiplier(Integer value) {
        if (value == null) {
            return 1;
        }
        if (value < 1 || value > 10) {
            throw ApiException.badRequest("scoreMultiplier moet tussen 1 en 10 liggen");
        }
        return value;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
