package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.GameTemplate;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.GameTemplateDto;
import com.vicinc.gamedaytmbackend.dto.GameTemplateRequest;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.SmartPickGameRequest;
import com.vicinc.gamedaytmbackend.dto.SmartPickGameResponse;
import com.vicinc.gamedaytmbackend.dto.SmartPickPlayersRequest;
import com.vicinc.gamedaytmbackend.dto.SmartPickPlayersResponse;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.GameTemplateRepository;
import com.vicinc.gamedaytmbackend.repository.RoundScoreRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TemplateAndSmartPickService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final GameTemplateRepository gameTemplateRepository;
    private final GameRoundRepository gameRoundRepository;
    private final UserAccountRepository userAccountRepository;
    private final RoundScoreRepository roundScoreRepository;

    public TemplateAndSmartPickService(
            GameTemplateRepository gameTemplateRepository,
            GameRoundRepository gameRoundRepository,
            UserAccountRepository userAccountRepository,
            RoundScoreRepository roundScoreRepository
    ) {
        this.gameTemplateRepository = gameTemplateRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.userAccountRepository = userAccountRepository;
        this.roundScoreRepository = roundScoreRepository;
    }

    @Transactional(readOnly = true)
    public List<GameTemplateDto> listTemplates() {
        return gameTemplateRepository.findAllByOrderByTitleAsc()
                .stream()
                .map(DtoMapper::toGameTemplate)
                .toList();
    }

    @Transactional(readOnly = true)
    public GameTemplate getTemplateEntity(UUID templateId) {
        return gameTemplateRepository.findById(templateId)
                .orElseThrow(() -> ApiException.notFound("Game template not found: " + templateId));
    }

    @Transactional
    public GameTemplateDto createTemplate(GameTemplateRequest request) {
        GameTemplate template = new GameTemplate();
        applyTemplateFields(template, request);
        return DtoMapper.toGameTemplate(gameTemplateRepository.save(template));
    }

    @Transactional
    public GameTemplateDto updateTemplate(UUID templateId, GameTemplateRequest request) {
        GameTemplate template = getTemplateEntity(templateId);
        applyTemplateFields(template, request);
        return DtoMapper.toGameTemplate(gameTemplateRepository.save(template));
    }

    @Transactional
    public Map<String, Object> deleteTemplate(UUID templateId) {
        GameTemplate template = getTemplateEntity(templateId);
        gameTemplateRepository.delete(template);
        return Map.of("message", "Game template deleted", "templateId", templateId);
    }

    @Transactional
    public GameTemplateDto saveRoundAsTemplate(GameRound round) {
        GameTemplate template = new GameTemplate();
        template.setTitle(round.getTitle());
        template.setCategory(round.getCategory());
        template.setBuiltInType(round.getBuiltInType());
        template.setDescription(round.getDescription());
        template.setRules(round.getRules());
        template.setGameUrl(round.getExternalUrl());
        template.setScenarioPrompt(round.getScenarioPrompt());
        template.setPointsDistributionJson(round.getPointsDistributionJson());
        template.setConfigJson(round.getConfigJson());
        template.setDefaultDurationSeconds(round.getDurationSeconds());
        template.setScoreMultiplier(round.getEffectiveScoreMultiplier());
        template.setAutoScoringEnabled(round.isAutoScoringEnabled());
        // Intentionally never copies playerIds, lobbyUrl, or roomCode
        return DtoMapper.toGameTemplate(gameTemplateRepository.save(template));
    }

    @Transactional(readOnly = true)
    public SmartPickGameResponse smartPickGame(SmartPickGameRequest request) {
        List<GameTemplate> allTemplates = gameTemplateRepository.findAllByOrderByTitleAsc();
        if (allTemplates.isEmpty()) {
            throw ApiException.notFound("Geen game-templates beschikbaar voor Smart Pick");
        }

        int excludeLastN = (request != null && request.excludeLastN() != null && request.excludeLastN() >= 0)
                ? request.excludeLastN()
                : 3;
        String themeMode = request != null ? trimToNull(request.themeMode()) : null;
        String categoryFilter = request != null ? trimToNull(request.category()) : null;
        String tagsFilter = request != null ? trimToNull(request.tags()) : null;
        boolean themeActive = themeMode != null;
        boolean ignoreHistory = themeActive || (request != null && Boolean.TRUE.equals(request.ignoreHistory()));

        List<GameTemplate> filtered = allTemplates.stream()
                .filter(t -> categoryFilter == null || categoryFilter.equalsIgnoreCase(t.getCategory()))
                .filter(t -> tagsFilter == null || (t.getTags() != null
                        && t.getTags().toLowerCase(Locale.ROOT).contains(tagsFilter.toLowerCase(Locale.ROOT))))
                .toList();
        if (filtered.isEmpty()) {
            filtered = allTemplates;
        }

        if (themeActive) {
            String lowerTheme = themeMode.toLowerCase(Locale.ROOT);
            List<GameTemplate> themeMatches = filtered.stream()
                    .filter(t -> (t.getCategory() != null && t.getCategory().toLowerCase(Locale.ROOT).contains(lowerTheme))
                            || (t.getTags() != null && t.getTags().toLowerCase(Locale.ROOT).contains(lowerTheme))
                            || (t.getTitle() != null && t.getTitle().toLowerCase(Locale.ROOT).contains(lowerTheme)))
                    .toList();
            if (!themeMatches.isEmpty()) {
                filtered = themeMatches;
            }
        }

        List<GameRound> recentRounds = gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc()
                .stream()
                .filter(r -> r.getStartedAt() != null || "ACTIVE".equalsIgnoreCase(r.getStatus()) || "FINISHED".equalsIgnoreCase(r.getStatus()))
                .sorted(Comparator.comparing(
                        (GameRound r) -> r.getStartedAt() != null ? r.getStartedAt()
                                : (r.getCreatedAt() != null ? r.getCreatedAt() : Instant.EPOCH),
                        Comparator.reverseOrder()
                ))
                .limit(excludeLastN)
                .toList();

        Set<UUID> recentTemplateIds = new HashSet<>();
        Set<String> recentTitles = new HashSet<>();
        List<String> excludedTitles = new ArrayList<>();
        for (GameRound r : recentRounds) {
            if (r.getTemplateId() != null) {
                recentTemplateIds.add(r.getTemplateId());
            }
            if (r.getTitle() != null && !r.getTitle().isBlank()) {
                recentTitles.add(r.getTitle().trim().toLowerCase(Locale.ROOT));
                excludedTitles.add(r.getTitle().trim());
            }
        }

        boolean historyAvoided = false;
        List<GameTemplate> candidates = filtered;
        if (!ignoreHistory && excludeLastN > 0 && (!recentTemplateIds.isEmpty() || !recentTitles.isEmpty())) {
            List<GameTemplate> nonRecent = filtered.stream()
                    .filter(t -> !recentTemplateIds.contains(t.getId())
                            && (t.getTitle() == null || !recentTitles.contains(t.getTitle().trim().toLowerCase(Locale.ROOT))))
                    .toList();
            if (!nonRecent.isEmpty()) {
                candidates = nonRecent;
                historyAvoided = true;
            }
        }

        GameTemplate chosen = candidates.get(RANDOM.nextInt(candidates.size()));
        return new SmartPickGameResponse(
                DtoMapper.toGameTemplate(chosen),
                historyAvoided,
                themeActive,
                excludedTitles,
                candidates.size()
        );
    }

    @Transactional(readOnly = true)
    public SmartPickPlayersResponse smartPickPlayers(SmartPickPlayersRequest request) {
        int requestedCount = (request != null && request.count() != null && request.count() > 0)
                ? request.count()
                : 2;
        Set<UUID> manualExcludes = (request != null && request.excludeUserIds() != null)
                ? new HashSet<>(request.excludeUserIds())
                : Set.of();
        boolean prioritizeLessPlayed = request == null || request.prioritizeLessPlayed() == null
                || request.prioritizeLessPlayed();

        // Only active, activated PLAYER accounts (never HOST)
        List<UserAccount> eligiblePlayers = userAccountRepository.findLeaderboard(Role.PLAYER).stream()
                .filter(u -> u.getRole() == Role.PLAYER && !manualExcludes.contains(u.getId()))
                .toList();

        if (eligiblePlayers.isEmpty()) {
            throw ApiException.notFound("Geen actieve spelers beschikbaar om te kiezen");
        }

        Map<UUID, Long> playCounts = new HashMap<>();
        for (Object[] row : roundScoreRepository.countPlayedRoundsPerUser()) {
            if (row[0] instanceof UUID uid && row[1] instanceof Number cnt) {
                playCounts.put(uid, cnt.longValue());
            }
        }

        Set<UUID> lastRoundPlayerIds = findMostRecentRoundPlayerIds();

        List<UserAccount> pool = new ArrayList<>(eligiblePlayers);
        Collections.shuffle(pool, RANDOM);

        if (prioritizeLessPlayed) {
            pool.sort(Comparator
                    .comparingInt((UserAccount u) -> lastRoundPlayerIds.contains(u.getId()) ? 1 : 0)
                    .thenComparingLong(u -> playCounts.getOrDefault(u.getId(), 0L)));
        }

        int take = Math.min(requestedCount, pool.size());
        List<UserAccount> chosen = pool.subList(0, take);
        List<HostUserDto> dtos = chosen.stream().map(DtoMapper::toHostUser).toList();
        List<UUID> ids = chosen.stream().map(UserAccount::getId).toList();

        return new SmartPickPlayersResponse(dtos, ids, requestedCount, eligiblePlayers.size());
    }

    private Set<UUID> findMostRecentRoundPlayerIds() {
        return gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc().stream()
                .filter(r -> r.getStartedAt() != null || "ACTIVE".equalsIgnoreCase(r.getStatus()) || "FINISHED".equalsIgnoreCase(r.getStatus()))
                .sorted(Comparator.comparing(
                        (GameRound r) -> r.getStartedAt() != null ? r.getStartedAt()
                                : (r.getCreatedAt() != null ? r.getCreatedAt() : Instant.EPOCH),
                        Comparator.reverseOrder()
                ))
                .findFirst()
                .map(r -> Set.copyOf(JsonProfileHelper.parseUuidList(r.getAssignedPlayerIdsJson())))
                .orElse(Set.of());
    }

    private void applyTemplateFields(GameTemplate template, GameTemplateRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw ApiException.badRequest("Template titel is verplicht");
        }
        template.setTitle(request.title().trim());
        template.setCategory(request.category());
        template.setBuiltInType(request.resolvedBuiltInType());
        template.setDescription(trimToNull(request.description()));
        template.setRules(trimToNull(request.rules()));
        template.setGameUrl(JsonProfileHelper.validateSafeUrl(request.resolvedUrl()));
        template.setScenarioPrompt(trimToNull(request.scenarioPrompt()));
        template.setPointsDistributionJson(trimToNull(request.pointsDistributionJson()));
        template.setConfigJson(trimToNull(request.configJson()));
        if (request.defaultDurationSeconds() != null && request.defaultDurationSeconds() > 0) {
            template.setDefaultDurationSeconds(request.defaultDurationSeconds());
        } else {
            template.setDefaultDurationSeconds(null);
        }
        if (request.scoreMultiplier() != null) {
            if (request.scoreMultiplier() < 1 || request.scoreMultiplier() > 10) {
                throw ApiException.badRequest("scoreMultiplier moet tussen 1 en 10 liggen");
            }
            template.setScoreMultiplier(request.scoreMultiplier());
        } else if (template.getScoreMultiplier() == null) {
            template.setScoreMultiplier(1);
        }
        if (request.autoScoringEnabled() != null) {
            template.setAutoScoringEnabled(request.autoScoringEnabled());
        } else {
            template.setAutoScoringEnabled(!BuiltInRoundType.NONE.name().equals(template.getBuiltInType()));
        }
        template.setTags(trimToNull(request.tags()));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
