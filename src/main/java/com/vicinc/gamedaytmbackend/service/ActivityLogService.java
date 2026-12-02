package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.repository.ActivityLogRepository;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Centrale ActivityLog-service die alle belangrijke speler-, ronde- en host-gebeurtenissen
 * consistent vastlegt voor het publieke leaderboard en de live activity feed.
 */
@Service
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @Transactional(readOnly = true)
    public List<ActivityLogDto> getRecentActivity() {
        return activityLogRepository.findTop30ByOrderByCreatedAtDesc()
                .stream()
                .map(DtoMapper::toActivityLog)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ActivityLogDto> getHostActivities(Integer limit) {
        int resolvedLimit = (limit == null || limit <= 0) ? 30 : Math.min(limit, 200);
        return activityLogRepository.findByOrderByCreatedAtDesc(PageRequest.of(0, resolvedLimit))
                .stream()
                .map(DtoMapper::toActivityLog)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ActivityLogDto> getStreamHighlights() {
        return activityLogRepository.findTop12ByOrderByCreatedAtDesc()
                .stream()
                .map(DtoMapper::toActivityLog)
                .toList();
    }

    @Transactional(readOnly = true)
    public long count() {
        return activityLogRepository.count();
    }

    @Transactional
    public ActivityLog logPointsChange(UserAccount user, int delta, String reason, String metadataJson) {
        String actionType = delta >= 0
                ? ActivityActionType.POINTS_AWARDED.name()
                : ActivityActionType.POINTS_DEDUCTED.name();
        return logEvent(
                user.getId(),
                user.getDisplayName(),
                actionType,
                formatSigned(delta) + " pts — " + user.getDisplayName(),
                trimToNull(reason),
                delta,
                0,
                metadataJson
        );
    }

    @Transactional
    public ActivityLog logMonopolyChange(UserAccount user, int actualDelta, String reason, String metadataJson) {
        String formattedCash = actualDelta >= 0 ? "+€" + actualDelta : "-€" + Math.abs(actualDelta);
        return logEvent(
                user.getId(),
                user.getDisplayName(),
                ActivityActionType.MONOPOLY_CHANGED.name(),
                "Monopoly " + formattedCash + " — " + user.getDisplayName(),
                trimToNull(reason),
                0,
                actualDelta,
                metadataJson
        );
    }

    @Transactional
    public ActivityLog logPowerupOrSabotage(
            UserAccount targetUser,
            boolean isSabotage,
            String customActionType,
            String powerupName,
            String description,
            int pointsDelta,
            int monopolyDelta,
            String metadataJson
    ) {
        String prefix = isSabotage ? "SABOTAGE: " : "POWERUP: ";
        String title = prefix + powerupName.trim()
                + (targetUser != null ? " -> " + targetUser.getDisplayName() : "");

        String detail = trimToNull(description);
        if (detail == null) {
            detail = (isSabotage ? "Sabotage" : "Powerup") + " geactiveerd door de Host";
        }

        String defaultActionType = isSabotage
                ? ActivityActionType.SABOTAGE_USED.name()
                : ActivityActionType.POWERUP_USED.name();
        String resolvedActionType = (customActionType != null && !customActionType.isBlank())
                ? customActionType
                : defaultActionType;

        return logEvent(
                targetUser != null ? targetUser.getId() : null,
                targetUser != null ? targetUser.getDisplayName() : null,
                resolvedActionType,
                title,
                detail,
                pointsDelta,
                monopolyDelta,
                metadataJson
        );
    }

    @Transactional
    public ActivityLog logSecretMissionUpdated(
            UserAccount user,
            String newStatus,
            int bonusPoints,
            String reason,
            String metadataJson
    ) {
        String normalizedStatus = newStatus != null ? newStatus.trim().toUpperCase(Locale.ROOT) : null;
        String detail;
        if (reason != null && !reason.isBlank()) {
            detail = reason.trim();
        } else if (normalizedStatus != null && !normalizedStatus.isBlank()) {
            detail = "Geheime opdracht status: " + normalizedStatus
                    + (bonusPoints != 0 ? " (" + formatSigned(bonusPoints) + " pts)" : "");
        } else {
            detail = "Geheime opdracht bijgewerkt door de Host";
        }

        String title;
        if ("COMPLETED".equals(normalizedStatus)) {
            title = "Geheime opdracht gehaald"
                    + (bonusPoints != 0 ? " (" + formatSigned(bonusPoints) + " pts)" : "")
                    + " — " + user.getDisplayName();
        } else {
            title = "Geheime opdracht"
                    + (bonusPoints != 0 ? " (" + formatSigned(bonusPoints) + " pts)" : "")
                    + " — " + user.getDisplayName();
        }

        return logEvent(
                user.getId(),
                user.getDisplayName(),
                ActivityActionType.SECRET_MISSION_UPDATED.name(),
                title,
                detail,
                bonusPoints,
                0,
                metadataJson
        );
    }

    @Transactional
    public ActivityLog logRoundEvent(GameRound round, String actionType, String title) {
        String detail = round.getDescription() != null ? round.getDescription() : round.getCategory();
        String safeConfig = RoundConfigSanitizer.sanitizeForAudience(round.getConfigJson(), round.getStatus(), false);
        return logEvent(
                null,
                null,
                actionType,
                title,
                detail,
                0,
                0,
                safeConfig
        );
    }

    @Transactional
    public ActivityLog logSubmissionScored(
            UserAccount user,
            GameRound round,
            UUID submissionId,
            int pointsAwarded,
            int scoreDelta,
            String hostNote,
            String metadataJson
    ) {
        String notePart = (hostNote != null && !hostNote.isBlank()) ? " — \"" + hostNote.trim() + "\"" : "";
        String enrichedMetadata = enrichRoundMetadata(metadataJson, round != null ? round.getId() : null, submissionId);
        return logEvent(
                user.getId(),
                user.getDisplayName(),
                ActivityActionType.SUBMISSION_SCORED.name(),
                formatSigned(scoreDelta) + " pts (" + round.getTitle() + ") — " + user.getDisplayName(),
                "Inzending beoordeeld met " + pointsAwarded + " pts" + notePart,
                scoreDelta,
                0,
                enrichedMetadata
        );
    }

    @Transactional
    public ActivityLog logRoundScoreChanged(
            UserAccount user,
            GameRound round,
            String actionType,
            int roundPoints,
            int scoreDelta,
            String note,
            String metadataJson
    ) {
        String resolvedAction = (actionType != null && !actionType.isBlank())
                ? actionType
                : ActivityActionType.ROUND_SCORED.name();
        String notePart = (note != null && !note.isBlank()) ? " — " + note.trim() : "";
        String enrichedMetadata = enrichRoundMetadata(metadataJson, round != null ? round.getId() : null, null);
        return logEvent(
                user.getId(),
                user.getDisplayName(),
                resolvedAction,
                formatSigned(scoreDelta) + " pts (" + round.getTitle() + ") — " + user.getDisplayName(),
                "Rondescore: " + roundPoints + " pts" + notePart,
                scoreDelta,
                0,
                enrichedMetadata
        );
    }

    private static String enrichRoundMetadata(String existingMetadataJson, UUID roundId, UUID submissionId) {
        if (roundId == null && submissionId == null) {
            return trimToNull(existingMetadataJson);
        }
        try {
            tools.jackson.databind.ObjectMapper mapper = new tools.jackson.databind.ObjectMapper();
            tools.jackson.databind.node.ObjectNode obj;
            String trimmed = trimToNull(existingMetadataJson);
            if (trimmed != null && trimmed.startsWith("{")) {
                tools.jackson.databind.JsonNode parsed = mapper.readTree(trimmed);
                obj = parsed.isObject() ? (tools.jackson.databind.node.ObjectNode) parsed : mapper.createObjectNode();
            } else {
                obj = mapper.createObjectNode();
                if (trimmed != null) {
                    obj.put("rawMetadata", trimmed);
                }
            }
            if (roundId != null && !obj.has("roundId")) {
                obj.put("roundId", roundId.toString());
            }
            if (submissionId != null && !obj.has("submissionId")) {
                obj.put("submissionId", submissionId.toString());
            }
            return mapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return trimToNull(existingMetadataJson);
        }
    }

    @Transactional
    public ActivityLog logEvent(
            UUID targetUserId,
            String targetDisplayName,
            String actionType,
            String title,
            String detail,
            Integer pointsDelta,
            Integer monopolyDelta,
            String metadataJson
    ) {
        ActivityLog log = new ActivityLog();
        log.setTargetUserId(targetUserId);
        log.setTargetDisplayName(targetDisplayName);
        log.setActionType(actionType);
        String resolvedTitle = trimToNull(title);
        log.setTitle(resolvedTitle != null ? resolvedTitle : log.getActionType());
        log.setDetail(trimToNull(detail));
        log.setPointsDelta(pointsDelta != null ? pointsDelta : 0);
        log.setMonopolyDelta(monopolyDelta != null ? monopolyDelta : 0);
        log.setMetadataJson(trimToNull(metadataJson));
        return activityLogRepository.save(log);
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
