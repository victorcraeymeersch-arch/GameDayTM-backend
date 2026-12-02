package com.vicinc.gamedaytmbackend.service;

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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerStatsService {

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
        int mvpCount = 0;
        int winsCount = 0;
        int bestRoundPoints = 0;
        int totalRoundPoints = 0;

        for (RoundScore myScore : userRoundScores) {
            GameRound round = myScore.getRound();
            if (round == null) {
                continue;
            }
            List<RoundScore> roundScores = scoresByRound.getOrDefault(round.getId(), List.of());
            List<RoundScore> sorted = new ArrayList<>(roundScores);
            sorted.sort(Comparator
                    .comparingInt((RoundScore rs) -> rs.getPoints() != null ? rs.getPoints() : 0).reversed()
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
            int pts = myScore.getPoints() != null ? myScore.getPoints() : 0;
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

            roundHistory.add(new PlayerRoundStatDto(
                    round.getId(),
                    round.getTitle(),
                    round.getCategory(),
                    round.getBuiltInType(),
                    round.getStatus(),
                    pts,
                    rankInRound,
                    sorted.size(),
                    isMvp,
                    round.getDurationSeconds(),
                    round.getStartedAt(),
                    round.getFinishedAt()
            ));
        }

        int roundsPlayed = roundHistory.size();
        double averageRoundPoints = roundsPlayed > 0
                ? Math.round((totalRoundPoints * 10.0) / roundsPlayed) / 10.0
                : 0.0;

        List<ActivityLog> logs = activityLogRepository.findByTargetUserIdAndUndoneFalseOrderByCreatedAtAsc(user.getId());
        List<ScoreProgressionPointDto> progression = buildProgression(user, roundHistory, logs);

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
            List<ActivityLog> logs
    ) {
        List<ScoreProgressionPointDto> points = new ArrayList<>();
        int currentTotal = user.getScore() != null ? user.getScore() : 0;

        List<ActivityLog> pointLogs = logs.stream()
                .filter(l -> l.getPointsDelta() != null && l.getPointsDelta() != 0)
                .toList();

        if (!pointLogs.isEmpty()) {
            int sumDeltas = pointLogs.stream().mapToInt(l -> l.getPointsDelta() != null ? l.getPointsDelta() : 0).sum();
            int baseScore = currentTotal - sumDeltas;
            if (user.getCreatedAt() != null) {
                points.add(new ScoreProgressionPointDto(
                        user.getCreatedAt(),
                        "Start",
                        baseScore,
                        baseScore,
                        null,
                        "ACCOUNT_CREATED"
                ));
            }
            int running = baseScore;
            for (ActivityLog log : pointLogs) {
                int delta = log.getPointsDelta() != null ? log.getPointsDelta() : 0;
                running += delta;
                String label = (log.getTitle() != null && !log.getTitle().isBlank())
                        ? log.getTitle()
                        : log.getActionType();
                points.add(new ScoreProgressionPointDto(
                        log.getCreatedAt() != null ? log.getCreatedAt() : Instant.now(),
                        label,
                        delta,
                        running,
                        null,
                        log.getActionType()
                ));
            }
            return points;
        }

        // Fallback from roundHistory if no point logs exist
        int running = 0;
        for (PlayerRoundStatDto stat : roundHistory) {
            running += stat.pointsEarned();
            Instant ts = stat.finishedAt() != null ? stat.finishedAt()
                    : (stat.startedAt() != null ? stat.startedAt() : Instant.now());
            points.add(new ScoreProgressionPointDto(
                    ts,
                    stat.roundTitle(),
                    stat.pointsEarned(),
                    running,
                    stat.roundId(),
                    "ROUND_SCORE"
            ));
        }

        if (points.isEmpty() && currentTotal != 0) {
            points.add(new ScoreProgressionPointDto(
                    user.getCreatedAt() != null ? user.getCreatedAt() : Instant.now(),
                    "Huidige stand",
                    currentTotal,
                    currentTotal,
                    null,
                    "SNAPSHOT"
            ));
        }
        return points;
    }
}
