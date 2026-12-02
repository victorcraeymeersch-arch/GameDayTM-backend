package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.CastVoteRequest;
import com.vicinc.gamedaytmbackend.dto.CreateSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.LeaderboardEntryDto;
import com.vicinc.gamedaytmbackend.dto.NameChangeRequestDto;
import com.vicinc.gamedaytmbackend.dto.PlayerActionRequest;
import com.vicinc.gamedaytmbackend.dto.PlayerActionResponse;
import com.vicinc.gamedaytmbackend.dto.PlayerDashboardResponse;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.RoundVoteDto;
import com.vicinc.gamedaytmbackend.dto.UserProfileDto;
import com.vicinc.gamedaytmbackend.dto.VoteOptionSummaryDto;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.NameChangeRequestRepository;
import com.vicinc.gamedaytmbackend.repository.RoundSubmissionRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerService {

    private final UserAccountRepository userAccountRepository;
    private final GameRoundRepository gameRoundRepository;
    private final RoundSubmissionRepository roundSubmissionRepository;
    private final NameChangeRequestRepository nameChangeRequestRepository;
    private final RoundStandingsService roundStandingsService;
    private final ActivityLogService activityLogService;
    private final MinigameService minigameService;
    private final PlayerStatsService playerStatsService;

    public PlayerService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            RoundSubmissionRepository roundSubmissionRepository,
            NameChangeRequestRepository nameChangeRequestRepository,
            RoundStandingsService roundStandingsService,
            ActivityLogService activityLogService,
            MinigameService minigameService,
            PlayerStatsService playerStatsService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
        this.nameChangeRequestRepository = nameChangeRequestRepository;
        this.roundStandingsService = roundStandingsService;
        this.activityLogService = activityLogService;
        this.minigameService = minigameService;
        this.playerStatsService = playerStatsService;
    }

    @Transactional(readOnly = true)
    public PlayerDashboardResponse getDashboard(AuthenticatedUser principal) {
        UserAccount user = loadActiveUser(principal);

        List<UserAccount> leaderboardUsers = userAccountRepository.findLeaderboard(Role.PLAYER);
        Integer rank = null;
        for (int i = 0; i < leaderboardUsers.size(); i++) {
            if (leaderboardUsers.get(i).getId().equals(user.getId())) {
                rank = i + 1;
                break;
            }
        }

        GameRound activeRoundEntity = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .orElse(null);

        GameRoundDto activeRound = activeRoundEntity != null
                ? DtoMapper.toGameRound(activeRoundEntity, false)
                : null;

        RoundStandingsService.RoundLiveSnapshot snapshot = activeRoundEntity != null
                ? roundStandingsService.buildRoundSnapshot(activeRoundEntity, leaderboardUsers)
                : null;

        List<RoundSubmissionDto> mySubmissions = snapshot == null
                ? List.of()
                : snapshot.submissions().stream()
                        .filter(s -> s.getUser() != null && user.getId().equals(s.getUser().getId()))
                        .sorted(Comparator.comparing(RoundSubmission::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                        .map(DtoMapper::toSubmission)
                        .toList();

        RoundSubmissionDto latestSubmission = mySubmissions.isEmpty() ? null : mySubmissions.get(0);

        List<RoundScoreDto> activeRoundStandings = snapshot != null
                ? snapshot.roundLeaderboard()
                : List.of();
        RoundScoreDto myRoundScore = activeRoundStandings.stream()
                .filter(s -> user.getId().equals(s.userId()))
                .findFirst()
                .orElse(null);

        RoundVoteDto myVote = snapshot == null
                ? null
                : snapshot.votes().stream()
                        .filter(v -> v.getVoter() != null && user.getId().equals(v.getVoter().getId()))
                        .findFirst()
                        .map(DtoMapper::toRoundVote)
                        .orElse(null);

        List<VoteOptionSummaryDto> activeRoundVoteSummary = snapshot != null
                ? snapshot.voteSummary()
                : List.of();
        List<UUID> submittedUserIds = snapshot != null ? snapshot.submittedUserIds() : List.of();
        List<UUID> votedUserIds = snapshot != null ? snapshot.votedUserIds() : List.of();
        List<UUID> completedUserIds = snapshot != null ? snapshot.completedUserIds() : List.of();

        Map<UUID, RoundScoreDto> roundScoreByUser = activeRoundStandings.stream()
                .filter(s -> s.userId() != null)
                .collect(Collectors.toMap(RoundScoreDto::userId, s -> s, (a, b) -> a));

        List<LeaderboardEntryDto> leaderboard = new ArrayList<>(leaderboardUsers.size());
        for (int i = 0; i < leaderboardUsers.size(); i++) {
            UserAccount p = leaderboardUsers.get(i);
            RoundScoreDto rs = roundScoreByUser.get(p.getId());
            leaderboard.add(DtoMapper.toLeaderboardEntry(
                    p,
                    i + 1,
                    rs != null ? rs.points() : null,
                    rs != null ? rs.suggestedPoints() : null
            ));
        }

        List<ActivityLogDto> recentActivity = activityLogService.getStreamHighlights();
        PlayerStatsService.PlayerStatsSummary myStats = playerStatsService.buildStatsForUser(user);
        NameChangeRequestDto pendingNameChange = nameChangeRequestRepository.findPendingByUserId(user.getId())
                .stream()
                .findFirst()
                .map(DtoMapper::toNameChangeRequest)
                .orElse(null);

        UserProfileDto userProfile = DtoMapper.toUserProfile(user);
        return new PlayerDashboardResponse(
                userProfile,
                userProfile.score(),
                userProfile.totalScore(),
                rank,
                leaderboardUsers.size(),
                activeRound,
                latestSubmission,
                mySubmissions,
                myRoundScore,
                myVote,
                activeRoundStandings,
                activeRoundVoteSummary,
                submittedUserIds,
                votedUserIds,
                completedUserIds,
                leaderboard,
                recentActivity,
                principal.expiresAt(),
                myStats.scoreProgression(),
                myStats.scoreProgression(),
                myStats.roundHistory(),
                myStats.roundHistory(),
                pendingNameChange
        );
    }

    @Transactional
    public UserProfileDto updateSecretMissionVisibility(AuthenticatedUser principal, boolean hidden) {
        UserAccount user = loadActiveUser(principal);
        user.setSecretMissionHidden(hidden);
        return DtoMapper.toUserProfile(userAccountRepository.save(user));
    }

    @Transactional
    public RoundSubmissionDto submitForRound(
            AuthenticatedUser principal,
            UUID roundId,
            CreateSubmissionRequest request
    ) {
        UserAccount user = loadActiveUser(principal);
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));

        if (!RoundStatus.ACTIVE.name().equalsIgnoreCase(round.getStatus())) {
            throw ApiException.badRequest("Submissions are only allowed when the round status is ACTIVE");
        }
        if (round.getEndsAt() != null && Instant.now().isAfter(round.getEndsAt())) {
            throw ApiException.badRequest("The timer for this round has expired");
        }

        boolean replaceExisting = request.replaceExisting() == null || request.replaceExisting();
        String trimmedContent = request.content().trim();
        String metadataJson = trimToNull(request.metadataJson());

        RoundSubmission saved;
        if (replaceExisting) {
            List<RoundSubmission> existing = roundSubmissionRepository
                    .findByRoundIdAndUserIdOrderByCreatedAtDesc(round.getId(), user.getId());
            if (!existing.isEmpty()) {
                RoundSubmission latest = existing.get(0);
                if (latest.getScoredAt() != null) {
                    throw ApiException.conflict("Your submission for this round has already been scored by the host");
                }
                latest.setContent(trimmedContent);
                if (metadataJson != null) {
                    latest.setMetadataJson(metadataJson);
                }
                saved = roundSubmissionRepository.save(latest);
                minigameService.onSubmissionCreated(round, user, saved.getMetadataJson());
                return DtoMapper.toSubmission(saved);
            }
        }

        RoundSubmission submission = new RoundSubmission();
        submission.setRound(round);
        submission.setUser(user);
        submission.setContent(trimmedContent);
        submission.setMetadataJson(metadataJson);
        saved = roundSubmissionRepository.save(submission);
        minigameService.onSubmissionCreated(round, user, saved.getMetadataJson());
        return DtoMapper.toSubmission(saved);
    }

    @Transactional
    public PlayerActionResponse performAction(
            AuthenticatedUser principal,
            UUID roundId,
            PlayerActionRequest request
    ) {
        UserAccount user = loadActiveUser(principal);
        return minigameService.handlePlayerAction(user, roundId, request);
    }

    @Transactional
    public PlayerActionResponse castVote(
            AuthenticatedUser principal,
            UUID roundId,
            CastVoteRequest request
    ) {
        UserAccount user = loadActiveUser(principal);
        return minigameService.castVote(user, roundId, request);
    }

    private UserAccount loadActiveUser(AuthenticatedUser principal) {
        if (principal == null || principal.userId() == null) {
            throw ApiException.unauthorized("Player session required");
        }
        UserAccount user = userAccountRepository.findById(principal.userId())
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
