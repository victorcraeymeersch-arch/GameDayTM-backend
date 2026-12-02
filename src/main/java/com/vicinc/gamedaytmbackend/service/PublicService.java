package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.LeaderboardEntryDto;
import com.vicinc.gamedaytmbackend.dto.PublicOverviewResponse;
import com.vicinc.gamedaytmbackend.dto.PublicPlayerStatsResponse;
import com.vicinc.gamedaytmbackend.dto.PublicRoundLiveResponse;
import com.vicinc.gamedaytmbackend.dto.PublicStreamResponse;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.StreamSettingsDto;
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
    private final PlayerStatsService playerStatsService;
    private final StreamService streamService;

    public PublicService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            ActivityLogService activityLogService,
            RoundStandingsService roundStandingsService,
            PlayerStatsService playerStatsService,
            StreamService streamService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.activityLogService = activityLogService;
        this.roundStandingsService = roundStandingsService;
        this.playerStatsService = playerStatsService;
        this.streamService = streamService;
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntryDto> getLeaderboard(Integer limit) {
        List<UserAccount> players = userAccountRepository.findLeaderboard(Role.PLAYER);
        GameRound activeRound = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .orElse(null);
        List<RoundScoreDto> activeRoundStandings = activeRound != null
                ? roundStandingsService.getRoundLeaderboard(activeRound.getId())
                : List.of();
        List<LeaderboardEntryDto> full = buildLeaderboardWithRound(players, activeRoundStandings);
        if (limit != null && limit > 0 && limit < full.size()) {
            return full.subList(0, limit);
        }
        return full;
    }

    @Transactional(readOnly = true)
    public PublicPlayerStatsResponse getPlayerStats(UUID playerId) {
        UserAccount player = userAccountRepository.findById(playerId)
                .orElseThrow(() -> ApiException.notFound("Speler niet gevonden: " + playerId));
        if (player.getRole() != Role.PLAYER) {
            throw ApiException.notFound("Speler niet gevonden: " + playerId);
        }

        List<UserAccount> players = userAccountRepository.findLeaderboard(Role.PLAYER);
        Integer rank = null;
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).getId().equals(player.getId())) {
                rank = i + 1;
                break;
            }
        }

        PlayerStatsService.PlayerStatsSummary stats = playerStatsService.buildStatsForUser(player);
        Map<String, String> socialLinks = JsonProfileHelper.parseSocialLinks(player.getSocialLinksJson());
        Object gamePrefs = JsonProfileHelper.parseGamePreferences(player.getGamePreferencesJson());

        int totalScore = player.getScore() != null ? player.getScore() : 0;
        return new PublicPlayerStatsResponse(
                player.getId(),
                player.getId(),
                player.getPlayerNumber(),
                player.getUsername(),
                player.getDisplayName(),
                player.getAvatarColor(),
                player.getBadge(),
                rank,
                players.size(),
                totalScore,
                totalScore,
                totalScore,
                player.getAge(),
                player.getBio(),
                socialLinks,
                gamePrefs,
                gamePrefs,
                stats.roundsPlayed(),
                stats.mvpCount(),
                stats.winsCount(),
                stats.bestRoundPoints(),
                stats.averageRoundPoints(),
                stats.scoreProgression(),
                stats.scoreProgression(),
                stats.roundHistory(),
                stats.roundHistory(),
                player.getCreatedAt()
        );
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
        List<UUID> submittedUserIds = activeSnapshot != null ? activeSnapshot.submittedUserIds() : List.of();
        List<UUID> votedUserIds = activeSnapshot != null ? activeSnapshot.votedUserIds() : List.of();
        List<UUID> completedUserIds = activeSnapshot != null ? activeSnapshot.completedUserIds() : List.of();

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
                activeRoundVoteSummary,
                submittedUserIds,
                votedUserIds,
                completedUserIds
        );
    }

    @Transactional(readOnly = true)
    public PublicRoundLiveResponse getGameView(UUID roundId) {
        if (roundId != null) {
            return getRoundLive(roundId);
        }
        return getActiveRoundLive();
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
                .orElse(null);
        if (active == null) {
            List<UserAccount> players = userAccountRepository.findLeaderboard(Role.PLAYER);
            List<LeaderboardEntryDto> leaderboard = buildLeaderboardWithRound(players, List.of());
            return new PublicRoundLiveResponse(
                    false,
                    "NO_ACTIVE_ROUND",
                    "Er is momenteel geen actieve ronde",
                    null,
                    null,
                    List.of(),
                    leaderboard,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    0,
                    players.size(),
                    List.of(),
                    List.of(),
                    0L,
                    activityLogService.getStreamHighlights(),
                    Instant.now()
            );
        }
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
        List<UUID> submittedUserIds = snapshot != null ? snapshot.submittedUserIds() : List.of();
        List<UUID> votedUserIds = snapshot != null ? snapshot.votedUserIds() : List.of();
        List<UUID> completedUserIds = snapshot != null ? snapshot.completedUserIds() : List.of();
        List<LeaderboardEntryDto> topLeaderboard = buildLeaderboardWithRound(players, activeStandings);
        GameRoundDto activeRound = activeRoundEntity != null ? DtoMapper.toGameRound(activeRoundEntity, false) : null;
        List<ActivityLogDto> highlights = activityLogService.getStreamHighlights();

        int participantCount = snapshot != null ? snapshot.participatedCount() : 0;
        long totalVotes = snapshot != null ? snapshot.votes().size() : 0L;

        StreamSettingsDto streamConfig = streamService.getStreamSettings();

        return new PublicStreamResponse(
                topLeaderboard,
                topLeaderboard,
                activeRound,
                activeStandings,
                activeVoteSummary,
                submittedUserIds,
                votedUserIds,
                completedUserIds,
                highlights,
                highlights,
                players.size(),
                participantCount,
                totalVotes,
                Instant.now(),
                streamConfig.isLive(),
                streamConfig.mode(),
                streamConfig.streamTitle(),
                streamConfig.streamDescription(),
                streamConfig.youtubeUrl(),
                streamConfig.twitchUrl(),
                streamConfig.activeReplayId(),
                streamConfig.activeViewerCount(),
                streamConfig.displayViewerCount(),
                streamConfig.latestStream(),
                streamConfig.pastStreams()
        );
    }

    private PublicRoundLiveResponse toPublicRoundLive(GameRound round) {
        List<UserAccount> players = userAccountRepository.findLeaderboard(Role.PLAYER);
        RoundStandingsService.RoundLiveSnapshot snapshot = roundStandingsService.buildRoundSnapshot(round, players);
        List<RoundSubmissionDto> submissions = snapshot.submissions().stream()
                .map(DtoMapper::toSubmission)
                .toList();
        GameRoundDto roundDto = DtoMapper.toGameRound(round, false);
        List<LeaderboardEntryDto> leaderboard = buildLeaderboardWithRound(players, snapshot.roundLeaderboard());
        boolean isActive = RoundStatus.ACTIVE.name().equalsIgnoreCase(roundDto.status());
        return new PublicRoundLiveResponse(
                isActive,
                roundDto.status(),
                roundDto.title(),
                roundDto,
                roundDto,
                snapshot.roundLeaderboard(),
                leaderboard,
                snapshot.participants(),
                snapshot.submittedUserIds(),
                snapshot.votedUserIds(),
                snapshot.completedUserIds(),
                snapshot.participatedCount(),
                snapshot.totalPlayers(),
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
