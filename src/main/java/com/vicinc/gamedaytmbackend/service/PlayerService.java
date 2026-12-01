package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.CreateSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.PlayerDashboardResponse;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.RoundSubmissionRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerService {

    private final UserAccountRepository userAccountRepository;
    private final GameRoundRepository gameRoundRepository;
    private final RoundSubmissionRepository roundSubmissionRepository;

    public PlayerService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            RoundSubmissionRepository roundSubmissionRepository
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
    }

    @Transactional(readOnly = true)
    public PlayerDashboardResponse getDashboard(AuthenticatedUser principal) {
        UserAccount user = loadActiveUser(principal);

        List<UserAccount> leaderboard = userAccountRepository.findLeaderboard(Role.PLAYER);
        Integer rank = null;
        for (int i = 0; i < leaderboard.size(); i++) {
            if (leaderboard.get(i).getId().equals(user.getId())) {
                rank = i + 1;
                break;
            }
        }

        GameRound activeRoundEntity = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .orElse(null);

        GameRoundDto activeRound = activeRoundEntity != null ? DtoMapper.toGameRound(activeRoundEntity) : null;

        List<RoundSubmissionDto> mySubmissions = activeRoundEntity == null
                ? List.of()
                : roundSubmissionRepository
                        .findByRoundIdAndUserIdOrderByCreatedAtDesc(activeRoundEntity.getId(), user.getId())
                        .stream()
                        .map(DtoMapper::toSubmission)
                        .toList();

        RoundSubmissionDto latestSubmission = mySubmissions.isEmpty() ? null : mySubmissions.get(0);

        return new PlayerDashboardResponse(
                DtoMapper.toUserProfile(user),
                rank,
                leaderboard.size(),
                activeRound,
                latestSubmission,
                mySubmissions,
                principal.expiresAt()
        );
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

        boolean replaceExisting = request.replaceExisting() == null || request.replaceExisting();
        String trimmedContent = request.content().trim();
        String metadataJson = trimToNull(request.metadataJson());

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
                RoundSubmission saved = roundSubmissionRepository.save(latest);
                return DtoMapper.toSubmission(saved);
            }
        }

        RoundSubmission submission = new RoundSubmission();
        submission.setRound(round);
        submission.setUser(user);
        submission.setContent(trimmedContent);
        submission.setMetadataJson(metadataJson);
        RoundSubmission saved = roundSubmissionRepository.save(submission);
        return DtoMapper.toSubmission(saved);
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
