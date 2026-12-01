package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.AdjustMonopolyRequest;
import com.vicinc.gamedaytmbackend.dto.AdjustPointsRequest;
import com.vicinc.gamedaytmbackend.dto.CreateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.CreateUserRequest;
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
import com.vicinc.gamedaytmbackend.repository.ActivityLogRepository;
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
    private final ActivityLogRepository activityLogRepository;
    private final RoundSubmissionRepository roundSubmissionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public HostService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            ActivityLogRepository activityLogRepository,
            RoundSubmissionRepository roundSubmissionRepository,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.activityLogRepository = activityLogRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public List<HostUserDto> listUsers() {
        return userAccountRepository.findAllOrderedForHost()
                .stream()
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
        user.setSecretMissionStatus(SecretMissionStatus.ACTIVE);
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
        UserAccount user = userAccountRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> ApiException.notFound("User not found: " + userId));

        if (request.secretMission() != null) {
            user.setSecretMission(trimToNull(request.secretMission()));
        }
        if (request.secretMissionStatus() != null) {
            user.setSecretMissionStatus(request.secretMissionStatus());
        }

        int bonusPoints = request.bonusPoints() != null ? request.bonusPoints() : 0;
        if (bonusPoints != 0) {
            user.setScore(user.getScore() + bonusPoints);
        }

        UserAccount savedUser = userAccountRepository.save(user);

        String detail;
        if (request.reason() != null && !request.reason().isBlank()) {
            detail = request.reason().trim();
        } else if (request.secretMissionStatus() != null) {
            detail = "Geheime opdracht status: " + request.secretMissionStatus()
                    + (bonusPoints != 0 ? " (" + formatSigned(bonusPoints) + " pts)" : "");
        } else {
            detail = "Geheime opdracht bijgewerkt door de Host";
        }

        ActivityLog log = new ActivityLog();
        log.setTargetUserId(savedUser.getId());
        log.setTargetDisplayName(savedUser.getDisplayName());
        log.setActionType(ActivityActionType.SECRET_MISSION_UPDATED);
        log.setTitle("Geheime opdracht — " + savedUser.getDisplayName());
        log.setDetail(detail);
        log.setPointsDelta(bonusPoints);
        log.setMonopolyDelta(0);

        ActivityLog savedLog = activityLogRepository.save(log);
        return new HostMutationResponse(DtoMapper.toHostUser(savedUser), DtoMapper.toActivityLog(savedLog));
    }

    @Transactional
    public HostMutationResponse adjustPoints(AdjustPointsRequest request) {
        UserAccount user = userAccountRepository.findByIdForUpdate(request.userId())
                .orElseThrow(() -> ApiException.notFound("User not found: " + request.userId()));

        int delta = request.delta();
        user.setScore(user.getScore() + delta);
        UserAccount savedUser = userAccountRepository.save(user);

        ActivityLog log = new ActivityLog();
        log.setTargetUserId(savedUser.getId());
        log.setTargetDisplayName(savedUser.getDisplayName());
        log.setActionType(delta >= 0 ? ActivityActionType.POINTS_AWARDED : ActivityActionType.POINTS_DEDUCTED);
        log.setTitle(formatSigned(delta) + " pts — " + savedUser.getDisplayName());
        log.setDetail(request.reason().trim());
        log.setPointsDelta(delta);
        log.setMonopolyDelta(0);

        ActivityLog savedLog = activityLogRepository.save(log);
        return new HostMutationResponse(DtoMapper.toHostUser(savedUser), DtoMapper.toActivityLog(savedLog));
    }

    @Transactional
    public HostMutationResponse adjustMonopoly(AdjustMonopolyRequest request) {
        UserAccount user = userAccountRepository.findByIdForUpdate(request.userId())
                .orElseThrow(() -> ApiException.notFound("User not found: " + request.userId()));

        int current = user.getMonopolyCash();
        boolean allowNegative = Boolean.TRUE.equals(request.allowNegative());
        int updated = allowNegative ? current + request.delta() : Math.max(0, current + request.delta());
        int actualDelta = updated - current;

        user.setMonopolyCash(updated);
        UserAccount savedUser = userAccountRepository.save(user);

        String formattedCash = actualDelta >= 0 ? "+€" + actualDelta : "-€" + Math.abs(actualDelta);
        ActivityLog log = new ActivityLog();
        log.setTargetUserId(savedUser.getId());
        log.setTargetDisplayName(savedUser.getDisplayName());
        log.setActionType(ActivityActionType.MONOPOLY_CHANGED);
        log.setTitle("Monopoly " + formattedCash + " — " + savedUser.getDisplayName());
        log.setDetail(request.reason().trim());
        log.setPointsDelta(0);
        log.setMonopolyDelta(actualDelta);

        ActivityLog savedLog = activityLogRepository.save(log);
        return new HostMutationResponse(DtoMapper.toHostUser(savedUser), DtoMapper.toActivityLog(savedLog));
    }

    @Transactional
    public HostMutationResponse triggerPowerup(TriggerPowerupRequest request) {
        boolean isSabotage = Boolean.TRUE.equals(request.isSabotage());
        int pointsDelta = request.pointsDelta() != null ? request.pointsDelta() : 0;
        int requestedMonopolyDelta = request.monopolyDelta() != null ? request.monopolyDelta() : 0;
        int actualMonopolyDelta = 0;

        UserAccount savedUser = null;
        if (request.targetUserId() != null) {
            UserAccount target = userAccountRepository.findByIdForUpdate(request.targetUserId())
                    .orElseThrow(() -> ApiException.notFound("Target user not found: " + request.targetUserId()));

            if (pointsDelta != 0) {
                target.setScore(target.getScore() + pointsDelta);
            }
            if (requestedMonopolyDelta != 0) {
                int current = target.getMonopolyCash();
                int updated = Boolean.TRUE.equals(request.allowNegativeMonopoly())
                        ? current + requestedMonopolyDelta
                        : Math.max(0, current + requestedMonopolyDelta);
                actualMonopolyDelta = updated - current;
                target.setMonopolyCash(updated);
            }
            savedUser = userAccountRepository.save(target);
        }

        String prefix = isSabotage ? "SABOTAGE: " : "POWERUP: ";
        String title = prefix + request.powerupName().trim()
                + (savedUser != null ? " -> " + savedUser.getDisplayName() : "");

        String detail = trimToNull(request.description());
        if (detail == null) {
            detail = (isSabotage ? "Sabotage" : "Powerup") + " geactiveerd door de Host";
        }

        ActivityLog log = new ActivityLog();
        log.setTargetUserId(savedUser != null ? savedUser.getId() : null);
        log.setTargetDisplayName(savedUser != null ? savedUser.getDisplayName() : null);
        log.setActionType(isSabotage ? ActivityActionType.SABOTAGE_USED : ActivityActionType.POWERUP_USED);
        log.setTitle(title);
        log.setDetail(detail);
        log.setPointsDelta(pointsDelta);
        log.setMonopolyDelta(actualMonopolyDelta);

        ActivityLog savedLog = activityLogRepository.save(log);
        return new HostMutationResponse(
                savedUser != null ? DtoMapper.toHostUser(savedUser) : null,
                DtoMapper.toActivityLog(savedLog)
        );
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
        RoundStatus status = request.status() != null ? request.status() : RoundStatus.UPCOMING;
        boolean deactivateOthers = request.deactivateOtherActiveRounds() == null || request.deactivateOtherActiveRounds();

        if (status == RoundStatus.ACTIVE && deactivateOthers) {
            finishOtherActiveRounds(null);
        }

        GameRound round = new GameRound();
        round.setTitle(request.title().trim());
        round.setCategory(request.category());
        round.setDescription(trimToNull(request.description()));
        round.setExternalUrl(trimToNull(request.externalUrl()));
        round.setBuiltInType(request.builtInType() != null ? request.builtInType() : BuiltInRoundType.NONE);
        round.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        round.setStatus(status);
        round.setSortOrder(request.sortOrder() != null ? request.sortOrder() : 0);

        GameRound saved = gameRoundRepository.save(round);
        if (status == RoundStatus.ACTIVE) {
            logRoundEvent(saved, ActivityActionType.ROUND_STARTED, "Ronde gestart: " + saved.getTitle());
        } else if (status == RoundStatus.FINISHED) {
            logRoundEvent(saved, ActivityActionType.ROUND_FINISHED, "Ronde afgerond: " + saved.getTitle());
        }

        return DtoMapper.toGameRound(saved);
    }

    @Transactional
    public GameRoundDto updateRound(UUID roundId, UpdateRoundRequest request) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));

        RoundStatus previousStatus = round.getStatus();

        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw ApiException.badRequest("Round title cannot be blank");
            }
            round.setTitle(request.title().trim());
        }
        if (request.category() != null) {
            round.setCategory(request.category());
        }
        if (request.description() != null) {
            round.setDescription(trimToNull(request.description()));
        }
        if (request.externalUrl() != null) {
            round.setExternalUrl(trimToNull(request.externalUrl()));
        }
        if (request.builtInType() != null) {
            round.setBuiltInType(request.builtInType());
        }
        if (request.scenarioPrompt() != null) {
            round.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        }
        if (request.sortOrder() != null) {
            round.setSortOrder(request.sortOrder());
        }
        if (request.status() != null) {
            round.setStatus(request.status());
        }

        boolean deactivateOthers = request.deactivateOtherActiveRounds() == null || request.deactivateOtherActiveRounds();
        if (round.getStatus() == RoundStatus.ACTIVE && previousStatus != RoundStatus.ACTIVE && deactivateOthers) {
            finishOtherActiveRounds(round.getId());
        }

        GameRound saved = gameRoundRepository.save(round);

        if (saved.getStatus() != previousStatus) {
            if (saved.getStatus() == RoundStatus.ACTIVE) {
                logRoundEvent(saved, ActivityActionType.ROUND_STARTED, "Ronde gestart: " + saved.getTitle());
            } else if (saved.getStatus() == RoundStatus.FINISHED) {
                logRoundEvent(saved, ActivityActionType.ROUND_FINISHED, "Ronde afgerond: " + saved.getTitle());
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

        user.setScore(user.getScore() + delta);
        UserAccount savedUser = userAccountRepository.save(user);

        submission.setPointsAwarded(newPoints);
        submission.setHostNote(trimToNull(request.hostNote()));
        submission.setScoredAt(Instant.now());
        RoundSubmission savedSubmission = roundSubmissionRepository.save(submission);

        String roundTitle = submission.getRound().getTitle();
        String notePart = savedSubmission.getHostNote() != null ? " — \"" + savedSubmission.getHostNote() + "\"" : "";

        ActivityLog log = new ActivityLog();
        log.setTargetUserId(savedUser.getId());
        log.setTargetDisplayName(savedUser.getDisplayName());
        log.setActionType(ActivityActionType.SUBMISSION_SCORED);
        log.setTitle(formatSigned(delta) + " pts (" + roundTitle + ") — " + savedUser.getDisplayName());
        log.setDetail("Inzending beoordeeld met " + newPoints + " pts" + notePart);
        log.setPointsDelta(delta);
        log.setMonopolyDelta(0);

        ActivityLog savedLog = activityLogRepository.save(log);

        return new ScoreSubmissionResponse(
                DtoMapper.toSubmission(savedSubmission),
                DtoMapper.toHostUser(savedUser),
                DtoMapper.toActivityLog(savedLog)
        );
    }

    private void finishOtherActiveRounds(UUID excludeRoundId) {
        List<GameRound> activeRounds = gameRoundRepository.findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.ACTIVE);
        for (GameRound other : activeRounds) {
            if (excludeRoundId == null || !other.getId().equals(excludeRoundId)) {
                other.setStatus(RoundStatus.FINISHED);
                gameRoundRepository.save(other);
                logRoundEvent(other, ActivityActionType.ROUND_FINISHED, "Ronde afgerond: " + other.getTitle());
            }
        }
    }

    private void logRoundEvent(GameRound round, ActivityActionType type, String title) {
        ActivityLog log = new ActivityLog();
        log.setActionType(type);
        log.setTitle(title);
        log.setDetail(round.getDescription() != null ? round.getDescription() : round.getCategory().name());
        log.setPointsDelta(0);
        log.setMonopolyDelta(0);
        activityLogRepository.save(log);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String formatSigned(int value) {
        return value >= 0 ? "+" + value : String.valueOf(value);
    }
}
