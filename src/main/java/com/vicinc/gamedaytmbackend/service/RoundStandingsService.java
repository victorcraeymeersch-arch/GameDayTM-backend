package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundScore;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.RoundVote;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.RoundParticipantDto;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.VoteOptionSummaryDto;
import com.vicinc.gamedaytmbackend.repository.RoundScoreRepository;
import com.vicinc.gamedaytmbackend.repository.RoundSubmissionRepository;
import com.vicinc.gamedaytmbackend.repository.RoundVoteRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Shared read/aggregation service for per-round leaderboards, vote summaries, and live participants.
 * Uses single join-fetch queries per table to avoid N+1 database roundtrips.
 */
@Service
public class RoundStandingsService {

    private final RoundScoreRepository roundScoreRepository;
    private final RoundVoteRepository roundVoteRepository;
    private final RoundSubmissionRepository roundSubmissionRepository;
    private final UserAccountRepository userAccountRepository;

    public RoundStandingsService(
            RoundScoreRepository roundScoreRepository,
            RoundVoteRepository roundVoteRepository,
            RoundSubmissionRepository roundSubmissionRepository,
            UserAccountRepository userAccountRepository
    ) {
        this.roundScoreRepository = roundScoreRepository;
        this.roundVoteRepository = roundVoteRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
        this.userAccountRepository = userAccountRepository;
    }

    public record RoundLiveSnapshot(
            List<RoundScoreDto> roundLeaderboard,
            List<RoundParticipantDto> participants,
            List<UUID> submittedUserIds,
            List<UUID> votedUserIds,
            List<UUID> completedUserIds,
            int participatedCount,
            int totalPlayers,
            List<RoundSubmission> submissions,
            List<RoundVote> votes,
            List<VoteOptionSummaryDto> voteSummary
    ) {
    }

    @Transactional(readOnly = true)
    public RoundLiveSnapshot buildRoundSnapshot(GameRound round) {
        List<UserAccount> activePlayers = userAccountRepository.findLeaderboard(Role.PLAYER);
        return buildRoundSnapshot(round, activePlayers);
    }

    @Transactional(readOnly = true)
    public RoundLiveSnapshot buildRoundSnapshot(GameRound round, List<UserAccount> activePlayers) {
        UUID roundId = round.getId();
        List<RoundScore> rawScores = roundScoreRepository.findAllByRoundIdWithUser(roundId);
        List<RoundSubmission> submissions = roundSubmissionRepository.findAllByRoundIdWithUser(roundId);
        List<RoundVote> votes = roundVoteRepository.findAllByRoundIdWithUsers(roundId);

        List<RoundScoreDto> roundLeaderboard = toRankedRoundScores(rawScores);
        List<VoteOptionSummaryDto> voteSummary = summarizeVotes(votes, submissions);
        List<RoundParticipantDto> participants = buildParticipants(activePlayers, rawScores, submissions, votes);

        List<UUID> submittedUserIds = participants.stream()
                .filter(RoundParticipantDto::hasSubmitted)
                .map(RoundParticipantDto::userId)
                .toList();
        List<UUID> votedUserIds = participants.stream()
                .filter(RoundParticipantDto::hasVoted)
                .map(RoundParticipantDto::userId)
                .toList();
        List<UUID> completedUserIds = participants.stream()
                .filter(RoundParticipantDto::hasParticipated)
                .map(RoundParticipantDto::userId)
                .toList();

        return new RoundLiveSnapshot(
                roundLeaderboard,
                participants,
                submittedUserIds,
                votedUserIds,
                completedUserIds,
                completedUserIds.size(),
                activePlayers.size(),
                submissions,
                votes,
                voteSummary
        );
    }

    @Transactional(readOnly = true)
    public List<RoundScoreDto> getRoundLeaderboard(UUID roundId) {
        return toRankedRoundScores(roundScoreRepository.findAllByRoundIdWithUser(roundId));
    }

    @Transactional(readOnly = true)
    public List<VoteOptionSummaryDto> getVoteSummary(UUID roundId) {
        List<RoundVote> votes = roundVoteRepository.findAllByRoundIdWithUsers(roundId);
        if (votes.isEmpty()) {
            return List.of();
        }
        List<RoundSubmission> submissions = roundSubmissionRepository.findAllByRoundIdWithUser(roundId);
        return summarizeVotes(votes, submissions);
    }

    public List<RoundScoreDto> toRankedRoundScores(List<RoundScore> rawScores) {
        List<RoundScore> sorted = new ArrayList<>(rawScores);
        sorted.sort(Comparator
                .comparingInt((RoundScore rs) -> rs.getPoints() != null ? rs.getPoints() : 0).reversed()
                .thenComparing(
                        Comparator.comparingInt((RoundScore rs) -> rs.getSuggestedPoints() != null ? rs.getSuggestedPoints() : Integer.MIN_VALUE)
                                .reversed()
                )
                .thenComparing(rs -> rs.getUser() != null && rs.getUser().getDisplayName() != null
                        ? rs.getUser().getDisplayName().toLowerCase()
                        : ""));

        List<RoundScoreDto> result = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            result.add(DtoMapper.toRoundScore(sorted.get(i), i + 1));
        }
        return result;
    }

    public List<VoteOptionSummaryDto> summarizeVotes(List<RoundVote> votes, List<RoundSubmission> submissions) {
        if (votes == null || votes.isEmpty()) {
            return List.of();
        }
        Map<UUID, RoundSubmission> submissionById = submissions.stream()
                .filter(s -> s.getId() != null)
                .collect(Collectors.toMap(RoundSubmission::getId, s -> s, (a, b) -> a));

        record BucketKey(String key, String label, UUID targetUserId, UUID submissionId) {
        }

        Map<String, BucketKey> bucketMeta = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();

        for (RoundVote vote : votes) {
            String key;
            String label;
            UUID targetUserId = vote.getTargetUser() != null ? vote.getTargetUser().getId() : null;
            UUID submissionId = vote.getSubmissionId();

            if (submissionId != null) {
                key = "SUB:" + submissionId;
                RoundSubmission sub = submissionById.get(submissionId);
                if (sub != null && sub.getUser() != null) {
                    label = sub.getUser().getDisplayName();
                    if (targetUserId == null) {
                        targetUserId = sub.getUser().getId();
                    }
                } else {
                    String idStr = submissionId.toString();
                    label = "Inzending " + idStr.substring(0, Math.min(6, idStr.length()));
                }
            } else if (vote.getTargetUser() != null) {
                key = "USER:" + vote.getTargetUser().getId();
                label = vote.getTargetUser().getDisplayName();
            } else if (vote.getChoiceKey() != null && !vote.getChoiceKey().isBlank()) {
                key = vote.getChoiceKey().trim();
                label = vote.getChoiceKey().trim();
            } else {
                key = "OTHER";
                label = "Overig";
            }

            bucketMeta.putIfAbsent(key, new BucketKey(key, label, targetUserId, submissionId));
            counts.merge(key, 1L, Long::sum);
        }

        long total = votes.size();
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(entry -> {
                    BucketKey meta = bucketMeta.get(entry.getKey());
                    long count = entry.getValue();
                    double pct = total > 0 ? Math.round((count * 1000.0) / total) / 10.0 : 0.0;
                    return new VoteOptionSummaryDto(
                            meta.key(),
                            meta.label(),
                            meta.targetUserId(),
                            meta.submissionId(),
                            count,
                            pct
                    );
                })
                .toList();
    }

    private List<RoundParticipantDto> buildParticipants(
            List<UserAccount> activePlayers,
            List<RoundScore> scores,
            List<RoundSubmission> submissions,
            List<RoundVote> votes
    ) {
        Map<UUID, RoundScore> scoreByUser = scores.stream()
                .filter(s -> s.getUser() != null && s.getUser().getId() != null)
                .collect(Collectors.toMap(s -> s.getUser().getId(), s -> s, (a, b) -> a));

        Set<UUID> submittedUserIds = submissions.stream()
                .filter(s -> s.getUser() != null && s.getUser().getId() != null)
                .map(s -> s.getUser().getId())
                .collect(Collectors.toSet());

        Set<UUID> votedUserIds = votes.stream()
                .filter(v -> v.getVoter() != null && v.getVoter().getId() != null)
                .map(v -> v.getVoter().getId())
                .collect(Collectors.toSet());

        List<RoundParticipantDto> participants = new ArrayList<>(activePlayers.size());
        for (UserAccount player : activePlayers) {
            RoundScore rs = scoreByUser.get(player.getId());
            boolean submitted = submittedUserIds.contains(player.getId());
            boolean voted = votedUserIds.contains(player.getId());
            Integer roundPoints = rs != null && rs.getPoints() != null ? rs.getPoints() : 0;
            Integer suggestedPoints = rs != null ? rs.getSuggestedPoints() : null;
            String status = rs != null ? rs.getStatus() : (submitted || voted ? "PARTICIPATED" : "WAITING");
            boolean participated = submitted || voted || roundPoints != 0 || suggestedPoints != null
                    || (status != null && !"WAITING".equalsIgnoreCase(status) && !"PENDING".equalsIgnoreCase(status));

            participants.add(new RoundParticipantDto(
                    player.getId(),
                    player.getUsername(),
                    player.getDisplayName(),
                    player.getAvatarColor(),
                    player.getBadge(),
                    submitted,
                    voted,
                    participated,
                    roundPoints,
                    suggestedPoints,
                    rs != null ? rs.getMetricLabel() : null,
                    status
            ));
        }
        return participants;
    }
}
