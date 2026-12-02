package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundScore;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.AdjustMonopolyRequest;
import com.vicinc.gamedaytmbackend.dto.AdjustPointsRequest;
import com.vicinc.gamedaytmbackend.dto.ApplySuggestedScoresRequest;
import com.vicinc.gamedaytmbackend.dto.BulkRoundScoresRequest;
import com.vicinc.gamedaytmbackend.dto.CreateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.CreateUserRequest;
import com.vicinc.gamedaytmbackend.dto.CustomActivityRequest;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.HostMutationResponse;
import com.vicinc.gamedaytmbackend.dto.HostRoundLiveResponse;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.RoundTimerRequest;
import com.vicinc.gamedaytmbackend.dto.RoundVoteDto;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionResponse;
import com.vicinc.gamedaytmbackend.dto.TriggerPowerupRequest;
import com.vicinc.gamedaytmbackend.dto.UpdatePasswordRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateSecretMissionRequest;
import com.vicinc.gamedaytmbackend.dto.UpsertRoundScoreRequest;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.ActivityLogRepository;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.RoundScoreRepository;
import com.vicinc.gamedaytmbackend.repository.RoundSubmissionRepository;
import com.vicinc.gamedaytmbackend.repository.RoundVoteRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import java.time.Instant;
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
    private final ActivityLogRepository activityLogRepository;
    private final ActivityLogService activityLogService;
    private final RoundStandingsService roundStandingsService;
    private final MinigameService minigameService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public HostService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            RoundSubmissionRepository roundSubmissionRepository,
            RoundScoreRepository roundScoreRepository,
            RoundVoteRepository roundVoteRepository,
            ActivityLogRepository activityLogRepository,
            ActivityLogService activityLogService,
            RoundStandingsService roundStandingsService,
            MinigameService minigameService,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
        this.roundScoreRepository = roundScoreRepository;
        this.roundVoteRepository = roundVoteRepository;
        this.activityLogRepository = activityLogRepository;
        this.activityLogService = activityLogService;
        this.roundStandingsService = roundStandingsService;
        this.minigameService = minigameService;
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

        UserAccount user = new UserAccount();
        user.setUsername(normalizedUsername);
        user.setDisplayName(request.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role() != null ? request.role() : Role.PLAYER);
        user.setAvatarColor(trimToNull(request.avatarColor()));
        user.setBadge(trimToNull(request.badge()));
        user.setScore(request.score() != null ? request.score() : 0);
        user.setMonopolyCash(request.monopolyCash() != null
                ? request.monopolyCash()
                : appProperties.getSeed().getDefaultMonopolyCash());
        user.setSecretMission(trimToNull(request.secretMission()));
        user.setSecretMissionStatus(request.secretMissionStatus());
        user.setMetadataJson(trimToNull(request.metadataJson()));
        user.setIsActive(true);

        return DtoMapper.toHostUser(userAccountRepository.save(user));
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
        if (request.secretMissionStatus() != null && !request.secretMissionStatus().isBlank()) {
            user.setSecretMissionStatus(request.secretMissionStatus());
        }

        int bonusPoints = safeInt(request.bonusPoints());
        if (bonusPoints != 0) {
            user.setScore(safeInt(user.getScore()) + bonusPoints);
        }

        UserAccount savedUser = userAccountRepository.save(user);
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
    public HostMutationResponse adjustPoints(AdjustPointsRequest request) {
        UserAccount user = userAccountRepository.findByIdForUpdate(request.userId())
                .orElseThrow(() -> ApiException.notFound("User not found: " + request.userId()));

        int delta = request.delta();
        user.setScore(safeInt(user.getScore()) + delta);
        UserAccount savedUser = userAccountRepository.save(user);

        ActivityLog savedLog = activityLogService.logPointsChange(
                savedUser,
                delta,
                request.reason(),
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
        UserAccount savedUser = userAccountRepository.save(user);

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
        boolean isSabotage = Boolean.TRUE.equals(request.isSabotage());
        int pointsDelta = safeInt(request.pointsDelta());
        int requestedMonopolyDelta = safeInt(request.monopolyDelta());
        int actualMonopolyDelta = 0;

        UserAccount savedUser = null;
        if (request.targetUserId() != null) {
            UserAccount target = userAccountRepository.findByIdForUpdate(request.targetUserId())
                    .orElseThrow(() -> ApiException.notFound("Target user not found: " + request.targetUserId()));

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
            savedUser = userAccountRepository.save(target);
        }

        ActivityLog savedLog = activityLogService.logPowerupOrSabotage(
                savedUser,
                isSabotage,
                request.actionType(),
                request.powerupName(),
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
        round.setBuiltInType(request.resolvedBuiltInType());
        round.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        round.setRules(trimToNull(request.rules()));
        round.setConfigJson(trimToNull(request.configJson()));
        round.setStatus(request.status());
        round.setSortOrder(request.sortOrder() != null ? request.sortOrder() : 0);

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
        }

        GameRound saved = gameRoundRepository.save(round);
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
        if (request.resolvedBuiltInType() != null && !request.resolvedBuiltInType().isBlank()) {
            round.setBuiltInType(request.resolvedBuiltInType());
        }
        if (request.scenarioPrompt() != null) {
            round.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        }
        if (request.rules() != null) {
            round.setRules(trimToNull(request.rules()));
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

        boolean deactivateOthers = request.deactivateOtherActiveRounds() == null || request.deactivateOtherActiveRounds();
        if (transitioningToActive && deactivateOthers) {
            finishOtherActiveRounds(round.getId());
        }

        if (transitioningToActive) {
            Instant now = Instant.now();
            round.setStartedAt(now);
            if (round.getDurationSeconds() != null && round.getDurationSeconds() > 0) {
                round.setEndsAt(now.plusSeconds(round.getDurationSeconds()));
            }
        }

        GameRound saved = gameRoundRepository.save(round);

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
        roundScoreRepository.save(updated);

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
        UserAccount savedUser = userAccountRepository.save(target);

        original.setUndone(true);
        activityLogRepository.save(original);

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
        compensating = activityLogRepository.save(compensating);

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

        int previousPoints = submission.getPointsAwarded() != null ? submission.getPointsAwarded() : 0;
        int newPoints = request.pointsAwarded();
        int delta = newPoints - previousPoints;

        user.setScore(safeInt(user.getScore()) + delta);
        UserAccount savedUser = userAccountRepository.save(user);

        submission.setPointsAwarded(newPoints);
        submission.setHostNote(trimToNull(request.hostNote()));
        submission.setScoredAt(Instant.now());
        RoundSubmission savedSubmission = roundSubmissionRepository.save(submission);

        // Keep RoundScore leaderboard synchronized with scored submission
        RoundScore roundScore = roundScoreRepository
                .findByRoundIdAndUserIdWithUser(submission.getRound().getId(), savedUser.getId())
                .orElseGet(() -> {
                    RoundScore rs = new RoundScore();
                    rs.setRound(submission.getRound());
                    rs.setUser(savedUser);
                    return rs;
                });
        roundScore.setPoints(newPoints);
        roundScore.setStatus("CONFIRMED");
        if (savedSubmission.getHostNote() != null) {
            roundScore.setNote(savedSubmission.getHostNote());
        }
        roundScoreRepository.save(roundScore);

        ActivityLog savedLog = activityLogService.logSubmissionScored(
                savedUser,
                submission.getRound(),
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

    private void finishOtherActiveRounds(UUID excludeRoundId) {
        List<GameRound> activeRounds = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.ACTIVE.name());
        for (GameRound other : activeRounds) {
            if (excludeRoundId == null || !other.getId().equals(excludeRoundId)) {
                other.setStatus(RoundStatus.FINISHED);
                gameRoundRepository.save(other);
                if (other.isAutoScoringEnabled()) {
                    minigameService.applySuggestedScores(other, false, "Automatische eindscore");
                }
                activityLogService.logRoundEvent(other, ActivityActionType.ROUND_FINISHED.name(), "Ronde afgerond: " + other.getTitle());
            }
        }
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
        String trimmed = trimToNull(rawUrl);
        if (trimmed == null) {
            return null;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://") || lower.startsWith("http://") || trimmed.startsWith("/")) {
            return trimmed;
        }
        throw ApiException.badRequest("Ongeldige URL: alleen http(s):// of relatieve paden zijn toegestaan");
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
