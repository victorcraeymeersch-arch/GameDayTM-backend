package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.RoundScore;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.PlayerRoundStatDto;
import com.vicinc.gamedaytmbackend.dto.ScoreProgressionPointDto;
import com.vicinc.gamedaytmbackend.repository.ActivityLogRepository;
import com.vicinc.gamedaytmbackend.repository.RoundScoreRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class PlayerStatsService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Set<String> ROUND_LOG_ACTION_TYPES = Set.of(
            ActivityActionType.ROUND_SCORED.name(),
            ActivityActionType.BULK_SCORED.name(),
            ActivityActionType.AUTO_SCORED.name(),
            ActivityActionType.SUBMISSION_SCORED.name()
    );

    private final RoundScoreRepository roundScoreRepository;
    private final ActivityLogRepository activityLogRepository;

    public PlayerStatsService(
            RoundScoreRepository roundScoreRepository,
            ActivityLogRepository activityLogRepository
    ) {
        this.roundScoreRepository = roundScoreRepository;
        this.activityLogRepository = activityLogRepository;
    }

    public record PlayerStatsSummary(
            int roundsPlayed,
            int mvpCount,
            int winsCount,
            int bestRoundPoints,
            double averageRoundPoints,
            List<ScoreProgressionPointDto> scoreProgression,
            List<PlayerRoundStatDto> roundHistory
    ) {
    }

    @Transactional(readOnly = true)
    public PlayerStatsSummary buildStatsForUser(UserAccount user) {
        List<RoundScore> userRoundScores = roundScoreRepository.findAllByUserIdWithRound(user.getId());
        List<UUID> roundIds = userRoundScores.stream()
                .map(RoundScore::getRound)
                .filter(Objects::nonNull)
                .map(GameRound::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<UUID, List<RoundScore>> scoresByRound = new HashMap<>();
        if (!roundIds.isEmpty()) {
            List<RoundScore> allScoresForThoseRounds = roundScoreRepository.findAllByRoundIdsWithUser(roundIds);
            for (RoundScore rs : allScoresForThoseRounds) {
                if (rs.getRound() != null && rs.getRound().getId() != null) {
                    scoresByRound.computeIfAbsent(rs.getRound().getId(), k -> new ArrayList<>()).add(rs);
                }
            }
        }

        List<PlayerRoundStatDto> roundHistory = new ArrayList<>();
        Set<UUID> existingRoundIds = new HashSet<>();
        Set<String> existingRoundTitlesLower = new HashSet<>();
        int mvpCount = 0;
        int winsCount = 0;
        int bestRoundPoints = 0;
        int totalRoundPoints = 0;

        for (RoundScore myScore : userRoundScores) {
            GameRound round = myScore.getRound();
            if (round == null) {
                continue;
            }
            if (round.getId() != null) {
                existingRoundIds.add(round.getId());
            }
            if (round.getTitle() != null && !round.getTitle().isBlank()) {
                existingRoundTitlesLower.add(round.getTitle().trim().toLowerCase(Locale.ROOT));
            }

            int pts = safeInt(myScore.getPoints());
            boolean unplayedUpcomingAssignment = pts == 0
                    && "ASSIGNED".equalsIgnoreCase(myScore.getStatus())
                    && "UPCOMING".equalsIgnoreCase(round.getStatus());
            if (unplayedUpcomingAssignment) {
                continue;
            }

            List<RoundScore> roundScores = scoresByRound.getOrDefault(round.getId(), List.of());
            List<RoundScore> sorted = new ArrayList<>(roundScores);
            sorted.sort(Comparator
                    .comparingInt((RoundScore rs) -> safeInt(rs.getPoints())).reversed()
                    .thenComparing(
                            Comparator.comparingInt((RoundScore rs) -> rs.getSuggestedPoints() != null ? rs.getSuggestedPoints() : Integer.MIN_VALUE)
                                    .reversed()
                    ));

            Integer rankInRound = null;
            for (int i = 0; i < sorted.size(); i++) {
                if (sorted.get(i).getUser() != null && user.getId().equals(sorted.get(i).getUser().getId())) {
                    rankInRound = i + 1;
                    break;
                }
            }

            boolean isMvp = rankInRound != null && rankInRound == 1 && pts > 0;
            if (isMvp) {
                mvpCount++;
                winsCount++;
            } else if (rankInRound != null && rankInRound == 1 && !sorted.isEmpty() && pts > 0) {
                winsCount++;
            }
            if (pts > bestRoundPoints) {
                bestRoundPoints = pts;
            }
            totalRoundPoints += pts;

            Instant roundTimestamp = resolveRoundTimestamp(myScore, round);
            roundHistory.add(new PlayerRoundStatDto(
                    round.getId(),
                    round.getTitle(),
                    round.getCategory(),
                    round.getBuiltInType(),
                    round.getStatus(),
                    pts,
                    pts,
                    pts,
                    rankInRound,
                    sorted.size(),
                    isMvp,
                    round.getDurationSeconds(),
                    round.getStartedAt(),
                    round.getFinishedAt(),
                    roundTimestamp
            ));
        }

        roundHistory.sort(Comparator
                .comparing(PlayerRoundStatDto::timestamp, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(PlayerRoundStatDto::roundTitle, Comparator.nullsLast(String::compareToIgnoreCase)));

        int roundsPlayed = roundHistory.size();
        double averageRoundPoints = roundsPlayed > 0
                ? Math.round((totalRoundPoints * 10.0) / roundsPlayed) / 10.0
                : 0.0;

        List<ActivityLog> allLogs = activityLogRepository.findByTargetUserIdOrderByCreatedAtAsc(user.getId());
        List<ScoreProgressionPointDto> progression = buildProgression(
                user,
                roundHistory,
                allLogs,
                existingRoundIds,
                existingRoundTitlesLower
        );

        return new PlayerStatsSummary(
                roundsPlayed,
                mvpCount,
                winsCount,
                bestRoundPoints,
                averageRoundPoints,
                progression,
                roundHistory
        );
    }

    private List<ScoreProgressionPointDto> buildProgression(
            UserAccount user,
            List<PlayerRoundStatDto> roundHistory,
            List<ActivityLog> allLogs,
            Set<UUID> existingRoundIds,
            Set<String> existingRoundTitlesLower
    ) {
        int currentTotal = safeInt(user.getScore());

        Map<UUID, ActivityLog> logsById = new HashMap<>();
        for (ActivityLog log : allLogs) {
            if (log.getId() != null) {
                logsById.put(log.getId(), log);
            }
        }

        // Non-round undo actions pair with their undone original so both appear on the timeline and cancel out cleanly.
        Set<UUID> includedUndoneOriginalIds = new HashSet<>();
        List<ActivityLog> nonRoundUndoLogs = new ArrayList<>();
        for (ActivityLog log : allLogs) {
            if (safeInt(log.getPointsDelta()) == 0) {
                continue;
            }
            if (ActivityActionType.UNDO_ACTION.name().equalsIgnoreCase(log.getActionType())) {
                UUID undoneId = extractUuid(log.getMetadataJson(), "undoneActivityId");
                ActivityLog undoneOriginal = undoneId != null ? logsById.get(undoneId) : null;
                if (undoneOriginal != null && !isRoundScoreLogDuplicate(undoneOriginal, existingRoundIds, existingRoundTitlesLower)) {
                    includedUndoneOriginalIds.add(undoneOriginal.getId());
                    nonRoundUndoLogs.add(log);
                }
            }
        }

        List<TimelineCandidate> candidates = new ArrayList<>();
        int tieCounter = 0;
        int sumRounds = 0;
        int sumOtherLogs = 0;

        for (PlayerRoundStatDto stat : roundHistory) {
            int pts = stat.pointsDelta();
            sumRounds += pts;
            candidates.add(new TimelineCandidate(
                    stat.timestamp() != null ? stat.timestamp() : Instant.now(),
                    1,
                    tieCounter++,
                    stat.roundTitle() != null && !stat.roundTitle().isBlank() ? stat.roundTitle() : "Ronde",
                    pts,
                    stat.roundId(),
                    stat.roundTitle(),
                    stat.category() != null && !stat.category().isBlank() ? stat.category() : "ROUND",
                    "ROUND_SCORE"
            ));
        }

        for (ActivityLog log : allLogs) {
            int delta = safeInt(log.getPointsDelta());
            if (delta == 0) {
                continue;
            }
            if (ActivityActionType.UNDO_ACTION.name().equalsIgnoreCase(log.getActionType())) {
                continue;
            }
            if (isRoundScoreLogDuplicate(log, existingRoundIds, existingRoundTitlesLower)) {
                continue;
            }
            if (log.isUndone() && !includedUndoneOriginalIds.contains(log.getId())) {
                continue;
            }

            sumOtherLogs += delta;
            String actionType = log.getActionType() != null ? log.getActionType() : "GENERAL";
            boolean isStartLog = ActivityActionType.PLAYER_INVITED.name().equalsIgnoreCase(actionType)
                    || ActivityActionType.PLAYER_ACTIVATED.name().equalsIgnoreCase(actionType)
                    || (log.getDetail() != null && log.getDetail().toLowerCase(Locale.ROOT).contains("startscore"));

            String label = isStartLog
                    ? "Startpunten"
                    : ((log.getTitle() != null && !log.getTitle().isBlank()) ? log.getTitle() : actionType);
            String category = isStartLog ? "START" : resolveCategoryForAction(actionType);
            String source = isStartLog ? "INITIAL_SCORE" : actionType;
            int priority = isStartLog ? 0 : 1;

            candidates.add(new TimelineCandidate(
                    log.getCreatedAt() != null ? log.getCreatedAt() : Instant.now(),
                    priority,
                    tieCounter++,
                    label,
                    delta,
                    null,
                    null,
                    category,
                    source
            ));
        }

        for (ActivityLog undoLog : nonRoundUndoLogs) {
            int delta = safeInt(undoLog.getPointsDelta());
            sumOtherLogs += delta;
            String label = (undoLog.getTitle() != null && !undoLog.getTitle().isBlank())
                    ? undoLog.getTitle()
                    : "Ongedaan gemaakt";
            candidates.add(new TimelineCandidate(
                    undoLog.getCreatedAt() != null ? undoLog.getCreatedAt() : Instant.now(),
                    1,
                    tieCounter++,
                    label,
                    delta,
                    null,
                    null,
                    "UNDO",
                    ActivityActionType.UNDO_ACTION.name()
            ));
        }

        int unloggedStart = currentTotal - (sumRounds + sumOtherLogs);
        if (unloggedStart != 0) {
            Instant startTimestamp = user.getCreatedAt() != null ? user.getCreatedAt() : Instant.now();
            candidates.add(new TimelineCandidate(
                    startTimestamp,
                    0,
                    -1,
                    "Startpunten",
                    unloggedStart,
                    null,
                    null,
                    "START",
                    "INITIAL_SCORE"
            ));
        }

        candidates.sort(Comparator
                .comparing(TimelineCandidate::timestamp, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(TimelineCandidate::sortPriority)
                .thenComparingInt(TimelineCandidate::tieOrder));

        List<ScoreProgressionPointDto> points = new ArrayList<>(candidates.size());
        int running = 0;
        for (TimelineCandidate item : candidates) {
            running += item.pointsDelta();
            points.add(new ScoreProgressionPointDto(
                    item.timestamp(),
                    item.label(),
                    item.pointsDelta(),
                    running,
                    running,
                    item.roundId(),
                    item.roundTitle(),
                    item.category(),
                    item.source()
            ));
        }
        return points;
    }

    private static Instant resolveRoundTimestamp(RoundScore myScore, GameRound round) {
        if (round.getFinishedAt() != null) {
            return round.getFinishedAt();
        }
        if (myScore.getUpdatedAt() != null) {
            return myScore.getUpdatedAt();
        }
        if (round.getStartedAt() != null) {
            return round.getStartedAt();
        }
        return round.getCreatedAt() != null ? round.getCreatedAt() : Instant.now();
    }

    private static boolean isRoundScoreLogDuplicate(
            ActivityLog log,
            Set<UUID> existingRoundIds,
            Set<String> existingRoundTitlesLower
    ) {
        UUID roundId = extractUuid(log.getMetadataJson(), "roundId");
        if (roundId != null && existingRoundIds.contains(roundId)) {
            return true;
        }
        String actionType = log.getActionType() != null ? log.getActionType().trim().toUpperCase(Locale.ROOT) : "";
        if (ROUND_LOG_ACTION_TYPES.contains(actionType) && log.getTitle() != null) {
            String lowerTitle = log.getTitle().toLowerCase(Locale.ROOT);
            for (String roundTitleLower : existingRoundTitlesLower) {
                if (!roundTitleLower.isBlank() && lowerTitle.contains("(" + roundTitleLower + ")")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String resolveCategoryForAction(String actionType) {
        if (actionType == null) {
            return "BONUS";
        }
        return switch (actionType.toUpperCase(Locale.ROOT)) {
            case "SECRET_MISSION_UPDATED" -> "SECRET_MISSION";
            case "POWERUP_USED", "SABOTAGE_USED", "MINIGAME_BOOST", "MINIGAME_SABOTAGE" -> "POWERUP";
            case "POINTS_AWARDED", "POINTS_DEDUCTED" -> "HOST_BONUS";
            case "UNDO_ACTION" -> "UNDO";
            default -> "BONUS";
        };
    }

    private static UUID extractUuid(String metadataJson, String fieldName) {
        if (metadataJson == null || metadataJson.isBlank()) {
            return null;
        }
        try {
            JsonNode root = OBJECT_MAPPER.readTree(metadataJson);
            JsonNode field = root != null ? root.get(fieldName) : null;
            if (field == null || field.isNull()) {
                return null;
            }
            String text = field.asString(null);
            return (text != null && !text.isBlank()) ? UUID.fromString(text.trim()) : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private static int safeInt(Integer value) {
        return value != null ? value : 0;
    }

    private record TimelineCandidate(
            Instant timestamp,
            int sortPriority,
            int tieOrder,
            String label,
            int pointsDelta,
            UUID roundId,
            String roundTitle,
            String category,
            String source
    ) {
    }
}
