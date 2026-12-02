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

        String rawTheme = request != null
                ? firstNonBlank(request.themeMode(), request.theme())
                : null;
        String themeKeyword = isFalsyThemeLiteral(rawTheme) ? null : rawTheme;
        boolean themeActive = Boolean.TRUE.equals(request != null ? request.themeActive() : null)
                || themeKeyword != null;
        boolean ignoreHistory = themeActive || (request != null && Boolean.TRUE.equals(request.ignoreHistory()));

        String rawCategory = request != null ? trimToNull(request.category()) : null;
        String categoryFilter = (rawCategory != null && ("ALL".equalsIgnoreCase(rawCategory) || "ANY".equalsIgnoreCase(rawCategory)))
                ? null
                : rawCategory;
        String tagsFilter = request != null ? trimToNull(request.tags()) : null;
        Set<UUID> explicitExcludes = (request != null && request.excludeTemplateIds() != null)
                ? new HashSet<>(request.excludeTemplateIds())
                : Set.of();

        List<GameTemplate> filtered = allTemplates.stream()
                .filter(t -> !explicitExcludes.contains(t.getId()))
                .filter(t -> categoryFilter == null || categoryFilter.equalsIgnoreCase(t.getCategory()))
                .filter(t -> tagsFilter == null || (t.getTags() != null
                        && t.getTags().toLowerCase(Locale.ROOT).contains(tagsFilter.toLowerCase(Locale.ROOT))))
                .toList();
        if (filtered.isEmpty()) {
            // Relax explicit exclusions first before dropping category/tag filter
            filtered = allTemplates.stream()
                    .filter(t -> categoryFilter == null || categoryFilter.equalsIgnoreCase(t.getCategory()))
                    .filter(t -> tagsFilter == null || (t.getTags() != null
                            && t.getTags().toLowerCase(Locale.ROOT).contains(tagsFilter.toLowerCase(Locale.ROOT))))
                    .toList();
        }
        if (filtered.isEmpty()) {
            filtered = allTemplates;
        }

        if (themeKeyword != null && !isTruthyThemeLiteral(themeKeyword)) {
            String lowerTheme = themeKeyword.toLowerCase(Locale.ROOT);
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
                .filter(r -> r.getStartedAt() != null
                        || "ACTIVE".equalsIgnoreCase(r.getStatus())
                        || "FINISHED".equalsIgnoreCase(r.getStatus()))
                .sorted(Comparator.comparing(
                        TemplateAndSmartPickService::roundRecencyInstant,
                        Comparator.reverseOrder()
                ))
                .limit(excludeLastN)
                .toList();

        Set<UUID> recentTemplateIds = new HashSet<>();
        Set<String> recentTitles = new HashSet<>();
        Set<String> recentCategories = new HashSet<>();
        List<String> excludedTitles = new ArrayList<>();
        List<String> excludedCategoriesList = new ArrayList<>();
        for (GameRound r : recentRounds) {
            if (r.getTemplateId() != null) {
                recentTemplateIds.add(r.getTemplateId());
            }
            if (r.getTitle() != null && !r.getTitle().isBlank()) {
                recentTitles.add(r.getTitle().trim().toLowerCase(Locale.ROOT));
                excludedTitles.add(r.getTitle().trim());
            }
            if (r.getCategory() != null && !r.getCategory().isBlank()) {
                String catUpper = r.getCategory().trim().toUpperCase(Locale.ROOT);
                if (recentCategories.add(catUpper)) {
                    excludedCategoriesList.add(catUpper);
                }
            }
        }

        boolean historyAvoided = false;
        List<GameTemplate> candidates = filtered;
        if (!ignoreHistory && excludeLastN > 0 && (!recentTemplateIds.isEmpty() || !recentTitles.isEmpty() || !recentCategories.isEmpty())) {
            // 1. Prefer avoiding BOTH recent games AND recent categories (unless host explicitly locked categoryFilter)
            if (categoryFilter == null && !recentCategories.isEmpty()) {
                List<GameTemplate> freshGameAndCategory = filtered.stream()
                        .filter(t -> isNotRecentGame(t, recentTemplateIds, recentTitles)
                                && (t.getCategory() == null
                                || !recentCategories.contains(t.getCategory().trim().toUpperCase(Locale.ROOT))))
                        .toList();
                if (!freshGameAndCategory.isEmpty()) {
                    candidates = freshGameAndCategory;
                    historyAvoided = true;
                }
            }

            // 2. Fallback: avoid recent games even if categories overlap
            if (!historyAvoided) {
                List<GameTemplate> freshGames = filtered.stream()
                        .filter(t -> isNotRecentGame(t, recentTemplateIds, recentTitles))
                        .toList();
                if (!freshGames.isEmpty()) {
                    candidates = freshGames;
                    historyAvoided = true;
                }
            }

            // 3. Final fallback: at minimum avoid repeating the single very last played game if >1 candidates exist
            if (!historyAvoided && !recentRounds.isEmpty() && filtered.size() > 1) {
                GameRound latest = recentRounds.get(0);
                UUID latestTplId = latest.getTemplateId();
                String latestTitle = latest.getTitle() != null ? latest.getTitle().trim().toLowerCase(Locale.ROOT) : null;
                List<GameTemplate> notLatest = filtered.stream()
                        .filter(t -> (latestTplId == null || !latestTplId.equals(t.getId()))
                                && (latestTitle == null || t.getTitle() == null || !latestTitle.equals(t.getTitle().trim().toLowerCase(Locale.ROOT))))
                        .toList();
                if (!notLatest.isEmpty()) {
                    candidates = notLatest;
                    historyAvoided = true;
                }
            }
        }

        List<GameTemplate> shuffledCandidates = new ArrayList<>(candidates);
        Collections.shuffle(shuffledCandidates, RANDOM);
        GameTemplate chosen = shuffledCandidates.get(0);
        return new SmartPickGameResponse(
                DtoMapper.toGameTemplate(chosen),
                historyAvoided,
                themeActive,
                excludedTitles,
                historyAvoided && categoryFilter == null ? excludedCategoriesList : List.of(),
                shuffledCandidates.size()
        );
    }

    @Transactional(readOnly = true)
    public SmartPickPlayersResponse smartPickPlayers(SmartPickPlayersRequest request) {
        int requestedCount = (request != null && request.count() != null && request.count() > 0)
                ? request.count()
                : 2;
        Set<UUID> manualExcludes = new HashSet<>();
        if (request != null && request.excludeUserIds() != null) {
            manualExcludes.addAll(request.excludeUserIds());
        }
        if (request != null && request.excludePlayerIds() != null) {
            manualExcludes.addAll(request.excludePlayerIds());
        }
        boolean prioritizeLessPlayed = request == null || request.prioritizeLessPlayed() == null
                || request.prioritizeLessPlayed();
        boolean excludeLastRound = request != null && request.excludeLastRound() != null
                ? request.excludeLastRound()
                : prioritizeLessPlayed;

        // Only active, activated PLAYER accounts (never HOST)
        List<UserAccount> eligiblePlayers = userAccountRepository.findLeaderboard(Role.PLAYER).stream()
                .filter(u -> u.getRole() == Role.PLAYER
                        && u.isActive()
                        && !Boolean.TRUE.equals(u.getPendingActivation())
                        && !manualExcludes.contains(u.getId()))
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

        Set<UUID> lastRoundPlayerIds = excludeLastRound
                ? findMostRecentRoundPlayerIds(eligiblePlayers)
                : Set.of();

        List<UserAccount> pool = new ArrayList<>(eligiblePlayers);
        Collections.shuffle(pool, RANDOM);

        if (prioritizeLessPlayed) {
            pool.sort(Comparator
                    .comparingInt((UserAccount u) -> lastRoundPlayerIds.contains(u.getId()) ? 1 : 0)
                    .thenComparingLong(u -> playCounts.getOrDefault(u.getId(), 0L)));
        } else if (excludeLastRound && !lastRoundPlayerIds.isEmpty()) {
            pool.sort(Comparator.comparingInt((UserAccount u) -> lastRoundPlayerIds.contains(u.getId()) ? 1 : 0));
        }

        int take = Math.min(requestedCount, pool.size());
        List<UserAccount> chosen = pool.subList(0, take);
        List<HostUserDto> dtos = chosen.stream().map(DtoMapper::toHostUser).toList();
        List<UUID> ids = chosen.stream().map(UserAccount::getId).toList();

        return new SmartPickPlayersResponse(dtos, ids, requestedCount, eligiblePlayers.size());
    }

    private Set<UUID> findMostRecentRoundPlayerIds(List<UserAccount> eligiblePlayers) {
        GameRound latest = gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc().stream()
                .filter(r -> r.getStartedAt() != null
                        || "ACTIVE".equalsIgnoreCase(r.getStatus())
                        || "FINISHED".equalsIgnoreCase(r.getStatus()))
                .max(Comparator.comparing(TemplateAndSmartPickService::roundRecencyInstant))
                .orElse(null);

        if (latest == null) {
            return Set.of();
        }

        Set<UUID> participants = new HashSet<>(JsonProfileHelper.parseUuidList(latest.getAssignedPlayerIdsJson()));
        roundScoreRepository.findAllByRoundIdWithUser(latest.getId()).stream()
                .map(rs -> rs.getUser() != null ? rs.getUser().getId() : null)
                .filter(id -> id != null)
                .forEach(participants::add);

        // If literally every eligible player participated in the last round, don't penalize everyone equally
        Set<UUID> eligibleIds = eligiblePlayers.stream().map(UserAccount::getId).collect(java.util.stream.Collectors.toSet());
        if (!eligibleIds.isEmpty() && participants.containsAll(eligibleIds)) {
            return Set.of();
        }
        return participants;
    }

    private static boolean isNotRecentGame(GameTemplate t, Set<UUID> recentTemplateIds, Set<String> recentTitles) {
        if (recentTemplateIds.contains(t.getId())) {
            return false;
        }
        return t.getTitle() == null || !recentTitles.contains(t.getTitle().trim().toLowerCase(Locale.ROOT));
    }

    private static Instant roundRecencyInstant(GameRound r) {
        if (r.getFinishedAt() != null) {
            return r.getFinishedAt();
        }
        if (r.getStartedAt() != null) {
            return r.getStartedAt();
        }
        return r.getCreatedAt() != null ? r.getCreatedAt() : Instant.EPOCH;
    }

    private static String firstNonBlank(String primary, String secondary) {
        String p = trimToNull(primary);
        return p != null ? p : trimToNull(secondary);
    }

    private static boolean isFalsyThemeLiteral(String value) {
        if (value == null) {
            return true;
        }
        String lower = value.trim().toLowerCase(Locale.ROOT);
        return lower.equals("false") || lower.equals("off") || lower.equals("none") || lower.equals("0");
    }

    private static boolean isTruthyThemeLiteral(String value) {
        if (value == null) {
            return false;
        }
        String lower = value.trim().toLowerCase(Locale.ROOT);
        return lower.equals("true") || lower.equals("on") || lower.equals("yes") || lower.equals("1");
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
