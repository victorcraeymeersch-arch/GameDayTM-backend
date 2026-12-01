package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.LeaderboardEntryDto;
import com.vicinc.gamedaytmbackend.dto.PublicOverviewResponse;
import com.vicinc.gamedaytmbackend.repository.ActivityLogRepository;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicService {

    private final UserAccountRepository userAccountRepository;
    private final GameRoundRepository gameRoundRepository;
    private final ActivityLogRepository activityLogRepository;

    public PublicService(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            ActivityLogRepository activityLogRepository
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.activityLogRepository = activityLogRepository;
    }

    @Transactional(readOnly = true)
    public PublicOverviewResponse getOverview() {
        List<UserAccount> players = userAccountRepository.findLeaderboard(Role.PLAYER);
        List<LeaderboardEntryDto> leaderboard = new ArrayList<>(players.size());
        for (int i = 0; i < players.size(); i++) {
            leaderboard.add(DtoMapper.toLeaderboardEntry(players.get(i), i + 1));
        }

        List<GameRoundDto> rounds = gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc()
                .stream()
                .map(DtoMapper::toGameRound)
                .toList();

        GameRoundDto activeRound = rounds.stream()
                .filter(r -> r.status() == RoundStatus.ACTIVE)
                .findFirst()
                .orElse(null);

        List<ActivityLogDto> recentActivity = activityLogRepository.findTop30ByOrderByCreatedAtDesc()
                .stream()
                .map(DtoMapper::toActivityLog)
                .toList();

        return new PublicOverviewResponse(leaderboard, activeRound, rounds, recentActivity);
    }
}
