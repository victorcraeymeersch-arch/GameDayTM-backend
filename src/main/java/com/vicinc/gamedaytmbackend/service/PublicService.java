package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.LeaderboardEntryDto;
import com.vicinc.gamedaytmbackend.dto.PublicOverviewResponse;
import com.vicinc.gamedaytmbackend.dto.PublicRoundLiveResponse;
import com.vicinc.gamedaytmbackend.dto.PublicStreamResponse;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.VoteOptionSummaryDto;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicService {

    private final UserAccountRepository userAccountRepository;
    private final GameRoundRepository gameRoundRepository;
    private final ActivityLogService activityLogService;
    private final RoundStandingsService roundStandingsService;

    public PublicService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            ActivityLogService activityLogService,
            RoundStandingsService roundStandingsService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.activityLogService = activityLogService;
        this.roundStandingsService = roundStandingsService;
    }

    @Transactional(readOnly = true)
    public PublicOverviewResponse getOverview() {
        List<UserAccount> players = userAccountRepository.findLeaderboard(Role.PLAYER);
        List<GameRound> roundEntities = gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc();

        GameRound activeRoundEntity = findActiveRound(roundEntities);
        RoundStandingsService.RoundLiveSnapshot activeSnapshot = activeRoundEntity != null
                ? roundStandingsService.buildRoundSnapshot(activeRoundEntity, players)
                : null;

        List<RoundScoreDto> activeRoundStandings = activeSnapshot != null
                ? activeSnapshot.roundLeaderboard()
                : List.of();
        List<VoteOptionSummaryDto> activeRoundVoteSummary = activeSnapshot != null
                ? activeSnapshot.voteSummary()
                : List.of();

        List<LeaderboardEntryDto> leaderboard = buildLeaderboardWithRound(players, activeRoundStandings);
        List<GameRoundDto> rounds = roundEntities.stream()
                .map(r -> DtoMapper.toGameRound(r, false))
                .toList();
        GameRoundDto activeRound = activeRoundEntity != null ? DtoMapper.toGameRound(activeRoundEntity, false) : null;
        List<ActivityLogDto> recentActivity = activityLogService.getRecentActivity();

        return new PublicOverviewResponse(
                leaderboard,
                activeRound,
                rounds,
                recentActivity,
                activeRoundStandings,
                activeRoundVoteSummary
        );
    }

    @Transactional(readOnly = true)
    public PublicRoundLiveResponse getRoundLive(UUID roundId) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        return toPublicRoundLive(round);
    }

    @Transactional(readOnly = true)
    public PublicRoundLiveResponse getActiveRoundLive() {
        GameRound active = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("No active round right now"));
        return toPublicRoundLive(active);
    }

    @Transactional(readOnly = true)
    public PublicStreamResponse getStream() {
        List<UserAccount> players = userAccountRepository.findLeaderboard(Role.PLAYER);
        GameRound activeRoundEntity = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .orElse(null);

        RoundStandingsService.RoundLiveSnapshot snapshot = activeRoundEntity != null
                ? roundStandingsService.buildRoundSnapshot(activeRoundEntity, players)
                : null;

        List<RoundScoreDto> activeStandings = snapshot != null ? snapshot.roundLeaderboard() : List.of();
        List<VoteOptionSummaryDto> activeVoteSummary = snapshot != null ? snapshot.voteSummary() : List.of();
        List<LeaderboardEntryDto> topLeaderboard = buildLeaderboardWithRound(players, activeStandings);
        GameRoundDto activeRound = activeRoundEntity != null ? DtoMapper.toGameRound(activeRoundEntity, false) : null;
        List<ActivityLogDto> highlights = activityLogService.getStreamHighlights();

        int participantCount = snapshot == null ? 0 : (int) snapshot.participants().stream()
                .filter(p -> p.hasSubmitted() || p.hasVoted() || (p.roundPoints() != null && p.roundPoints() != 0) || p.suggestedPoints() != null)
                .count();
        long totalVotes = snapshot != null ? snapshot.votes().size() : 0L;

        return new PublicStreamResponse(
                topLeaderboard,
                activeRound,
                activeStandings,
                activeVoteSummary,
                highlights,
                players.size(),
                participantCount,
                totalVotes,
                Instant.now()
        );
    }

    private PublicRoundLiveResponse toPublicRoundLive(GameRound round) {
        RoundStandingsService.RoundLiveSnapshot snapshot = roundStandingsService.buildRoundSnapshot(round);
        List<RoundSubmissionDto> submissions = snapshot.submissions().stream()
                .map(DtoMapper::toSubmission)
                .toList();
        return new PublicRoundLiveResponse(
                DtoMapper.toGameRound(round, false),
                snapshot.roundLeaderboard(),
                snapshot.participants(),
                submissions,
                snapshot.voteSummary(),
                snapshot.votes().size(),
                activityLogService.getStreamHighlights(),
                Instant.now()
        );
    }

    private static GameRound findActiveRound(List<GameRound> rounds) {
        return rounds.stream()
                .filter(r -> RoundStatus.ACTIVE.name().equalsIgnoreCase(r.getStatus()))
                .findFirst()
                .orElse(null);
    }

    private static List<LeaderboardEntryDto> buildLeaderboardWithRound(
            List<UserAccount> players,
            List<RoundScoreDto> activeRoundStandings
    ) {
        Map<UUID, RoundScoreDto> roundScoreByUser = activeRoundStandings.stream()
                .filter(s -> s.userId() != null)
                .collect(Collectors.toMap(RoundScoreDto::userId, s -> s, (a, b) -> a));

        List<LeaderboardEntryDto> leaderboard = new ArrayList<>(players.size());
        for (int i = 0; i < players.size(); i++) {
            UserAccount player = players.get(i);
            RoundScoreDto rs = roundScoreByUser.get(player.getId());
            leaderboard.add(DtoMapper.toLeaderboardEntry(
                    player,
                    i + 1,
                    rs != null ? rs.points() : null,
                    rs != null ? rs.suggestedPoints() : null
            ));
        }
        return leaderboard;
    }
}
