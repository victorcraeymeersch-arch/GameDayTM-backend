package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.AdjustMonopolyRequest;
import com.vicinc.gamedaytmbackend.dto.AdjustPointsRequest;
import com.vicinc.gamedaytmbackend.dto.CreateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.CreateUserRequest;
import com.vicinc.gamedaytmbackend.dto.CustomActivityRequest;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.HostMutationResponse;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionResponse;
import com.vicinc.gamedaytmbackend.dto.TriggerPowerupRequest;
import com.vicinc.gamedaytmbackend.dto.UpdatePasswordRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateSecretMissionRequest;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.RoundSubmissionRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HostService {

    private final UserAccountRepository userAccountRepository;
    private final GameRoundRepository gameRoundRepository;
    private final RoundSubmissionRepository roundSubmissionRepository;
    private final ActivityLogService activityLogService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public HostService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            RoundSubmissionRepository roundSubmissionRepository,
            ActivityLogService activityLogService,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
        this.activityLogService = activityLogService;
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
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + userId));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        return DtoMapper.toHostUser(userAccountRepository.save(user));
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
                .map(DtoMapper::toGameRound)
                .toList();
    }

    @Transactional
    public GameRoundDto createRound(CreateRoundRequest request) {
        GameRound round = new GameRound();
        round.setTitle(request.title().trim());
        round.setCategory(request.category());
        round.setDescription(trimToNull(request.description()));
        round.setExternalUrl(trimToNull(request.externalUrl()));
        round.setBuiltInType(request.builtInType());
        round.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        round.setConfigJson(trimToNull(request.configJson()));
        round.setStatus(request.status());
        round.setSortOrder(request.sortOrder() != null ? request.sortOrder() : 0);

        boolean deactivateOthers = request.deactivateOtherActiveRounds() == null || request.deactivateOtherActiveRounds();
        if (RoundStatus.ACTIVE.name().equalsIgnoreCase(round.getStatus()) && deactivateOthers) {
            finishOtherActiveRounds(null);
        }

        GameRound saved = gameRoundRepository.save(round);
        if (RoundStatus.ACTIVE.name().equalsIgnoreCase(saved.getStatus())) {
            activityLogService.logRoundEvent(saved, ActivityActionType.ROUND_STARTED.name(), "Ronde gestart: " + saved.getTitle());
        } else if (RoundStatus.FINISHED.name().equalsIgnoreCase(saved.getStatus())) {
            activityLogService.logRoundEvent(saved, ActivityActionType.ROUND_FINISHED.name(), "Ronde afgerond: " + saved.getTitle());
        }

        return DtoMapper.toGameRound(saved);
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
        if (request.externalUrl() != null) {
            round.setExternalUrl(trimToNull(request.externalUrl()));
        }
        if (request.builtInType() != null && !request.builtInType().isBlank()) {
            round.setBuiltInType(request.builtInType());
        }
        if (request.scenarioPrompt() != null) {
            round.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        }
        if (request.configJson() != null) {
            round.setConfigJson(trimToNull(request.configJson()));
        }
        if (request.sortOrder() != null) {
            round.setSortOrder(request.sortOrder());
        }
        if (request.status() != null && !request.status().isBlank()) {
            round.setStatus(request.status());
        }

        boolean deactivateOthers = request.deactivateOtherActiveRounds() == null || request.deactivateOtherActiveRounds();
        if (RoundStatus.ACTIVE.name().equalsIgnoreCase(round.getStatus())
                && !RoundStatus.ACTIVE.name().equalsIgnoreCase(previousStatus)
                && deactivateOthers) {
            finishOtherActiveRounds(round.getId());
        }

        GameRound saved = gameRoundRepository.save(round);

        if (!saved.getStatus().equalsIgnoreCase(previousStatus)) {
            if (RoundStatus.ACTIVE.name().equalsIgnoreCase(saved.getStatus())) {
                activityLogService.logRoundEvent(saved, ActivityActionType.ROUND_STARTED.name(), "Ronde gestart: " + saved.getTitle());
            } else if (RoundStatus.FINISHED.name().equalsIgnoreCase(saved.getStatus())) {
                activityLogService.logRoundEvent(saved, ActivityActionType.ROUND_FINISHED.name(), "Ronde afgerond: " + saved.getTitle());
            } else {
                activityLogService.logRoundEvent(saved, ActivityActionType.GENERAL.name(), "Ronde status (" + saved.getStatus() + "): " + saved.getTitle());
            }
        }

        return DtoMapper.toGameRound(saved);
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

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
