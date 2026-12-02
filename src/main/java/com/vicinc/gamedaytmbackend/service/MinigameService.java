package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.RoundScore;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import com.vicinc.gamedaytmbackend.domain.RoundVote;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.CastVoteRequest;
import com.vicinc.gamedaytmbackend.dto.PlayerActionRequest;
import com.vicinc.gamedaytmbackend.dto.PlayerActionResponse;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.RoundVoteDto;
import com.vicinc.gamedaytmbackend.dto.VoteOptionSummaryDto;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.RoundScoreRepository;
import com.vicinc.gamedaytmbackend.repository.RoundSubmissionRepository;
import com.vicinc.gamedaytmbackend.repository.RoundVoteRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Core engine for built-in minigames (Reaction, Trivia Duel, Number Duel, Hot Take Vote, Wikipedia Race)
 * and synchronized per-round scoring -> main leaderboard updates.
 */
@Service
public class MinigameService {

    private static final List<Integer> DEFAULT_POINTS_SCALE = List.of(25, 18, 12, 8, 5);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final GameRoundRepository gameRoundRepository;
    private final UserAccountRepository userAccountRepository;
    private final RoundScoreRepository roundScoreRepository;
    private final RoundVoteRepository roundVoteRepository;
    private final RoundSubmissionRepository roundSubmissionRepository;
    private final RoundStandingsService roundStandingsService;
    private final ActivityLogService activityLogService;

    public MinigameService(
            GameRoundRepository gameRoundRepository,
            UserAccountRepository userAccountRepository,
            RoundScoreRepository roundScoreRepository,
            RoundVoteRepository roundVoteRepository,
            RoundSubmissionRepository roundSubmissionRepository,
            RoundStandingsService roundStandingsService,
            ActivityLogService activityLogService
    ) {
        this.gameRoundRepository = gameRoundRepository;
        this.userAccountRepository = userAccountRepository;
        this.roundScoreRepository = roundScoreRepository;
        this.roundVoteRepository = roundVoteRepository;
        this.roundSubmissionRepository = roundSubmissionRepository;
        this.roundStandingsService = roundStandingsService;
        this.activityLogService = activityLogService;
    }

    @Transactional
    public PlayerActionResponse handlePlayerAction(UserAccount player, UUID roundId, PlayerActionRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Action payload is required");
        }
        GameRound round = loadActiveRoundForPlay(roundId);
        String resolvedAction = resolveActionType(round, request);

        return switch (resolvedAction) {
            case "VOTE", "HOT_TAKE_VOTE" -> castVote(
                    player,
                    round,
                    new CastVoteRequest(request.targetUserId(), request.submissionId(), request.choiceKey(), request.metadataJson())
            );
            case "REACTION_SCORE", "REACTION_TEST", "REACTION" -> handleReactionScore(player, round, request, resolvedAction);
            case "TRIVIA_DUEL", "TRIVIA_ANSWER", "TRIVIA" -> handleTriviaAnswer(player, round, request, resolvedAction);
            case "NUMBER_DUEL", "NUMBER_GUESS", "NUMBER" -> handleNumberGuess(player, round, request);
            case "WIKIPEDIA_RACE" -> handleTimedRaceAction(player, round, request);
            case "DEATH_BY_AI" -> handleDeathByAiAction(player, round, request);
            default -> handleGenericParticipation(player, round, resolvedAction, request);
        };
    }

    @Transactional
    public PlayerActionResponse castVote(UserAccount voter, UUID roundId, CastVoteRequest request) {
        GameRound round = loadActiveRoundForPlay(roundId);
        return castVote(voter, round, request);
    }

    private PlayerActionResponse castVote(UserAccount voter, GameRound round, CastVoteRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Vote payload is required");
        }
        if (roundVoteRepository.existsByRoundIdAndVoterId(round.getId(), voter.getId())) {
            throw ApiException.conflict("Je hebt al gestemd in deze ronde (dubbel stemmen niet toegestaan)");
        }

        JsonNode config = parseConfig(round.getConfigJson());
        boolean allowSelfVote = config.path("allowSelfVote").asBoolean(false);

        UserAccount targetUser = null;
        UUID submissionId = request.submissionId();
        if (submissionId != null) {
            RoundSubmission submission = roundSubmissionRepository.findByIdWithUserAndRound(submissionId)
                    .orElseThrow(() -> ApiException.notFound("Submission not found: " + submissionId));
            if (!submission.getRound().getId().equals(round.getId())) {
                throw ApiException.badRequest("Submission does not belong to this round");
            }
            targetUser = submission.getUser();
        } else if (request.targetUserId() != null) {
            targetUser = userAccountRepository.findById(request.targetUserId())
                    .orElseThrow(() -> ApiException.notFound("Target player not found: " + request.targetUserId()));
        }

        String choiceKey = trimToNull(request.choiceKey());
        if (targetUser == null && submissionId == null && choiceKey == null) {
            throw ApiException.badRequest("Geef een targetUserId, submissionId of choiceKey mee om te stemmen");
        }

        if (!allowSelfVote && targetUser != null && targetUser.getId().equals(voter.getId())) {
            throw ApiException.badRequest("Je kunt niet op jezelf stemmen in deze ronde");
        }

        RoundVote vote = new RoundVote();
        vote.setRound(round);
        vote.setVoter(voter);
        vote.setTargetUser(targetUser);
        vote.setSubmissionId(submissionId);
        vote.setChoiceKey(choiceKey);
        vote.setMetadataJson(trimToNull(request.metadataJson()));
        RoundVote savedVote = roundVoteRepository.save(vote);

        // Ensure voter is recorded as participant in round scores if not already present
        ensureParticipantScoreRow(round, voter);

        // Recalculate suggested points for voted targets
        recalculateVoteSuggestedPoints(round, config);

        List<RoundScoreDto> leaderboard = roundStandingsService.getRoundLeaderboard(round.getId());
        List<VoteOptionSummaryDto> voteSummary = roundStandingsService.getVoteSummary(round.getId());
        RoundScoreDto myScore = findScoreDtoForUser(leaderboard, voter.getId());

        return new PlayerActionResponse(
                "VOTE",
                "Stem opgeslagen!",
                false,
                null,
                myScore,
                DtoMapper.toRoundVote(savedVote),
                null,
                leaderboard,
                voteSummary
        );
    }

    private PlayerActionResponse handleReactionScore(
            UserAccount player,
            GameRound round,
            PlayerActionRequest request,
            String resolvedAction
    ) {
        Integer ms = request.resolvedReactionTimeMs();
        if (ms == null || ms < 50 || ms > 60_000) {
            throw ApiException.badRequest("reactionTimeMs moet tussen 50 en 60000 ms liggen");
        }

        RoundScore score = findOrCreateRoundScore(round, player);
        if (score.getRawMetric() == null || ms < score.getRawMetric()) {
            score.setRawMetric(ms.doubleValue());
            score.setMetricLabel(ms + " ms");
            if (!"OVERRIDDEN".equalsIgnoreCase(score.getStatus()) && !"CONFIRMED".equalsIgnoreCase(score.getStatus())) {
                score.setStatus("SUGGESTED");
            }
            if (request.metadataJson() != null) {
                score.setMetadataJson(trimToNull(request.metadataJson()));
            }
            roundScoreRepository.save(score);
        }

        JsonNode config = parseConfig(round.getConfigJson());
        recalculateRankedMetricSuggestedPoints(round, config, true);

        List<RoundScoreDto> leaderboard = roundStandingsService.getRoundLeaderboard(round.getId());
        RoundScoreDto myScore = findScoreDtoForUser(leaderboard, player.getId());
        String responseType = "REACTION_TEST".equalsIgnoreCase(resolvedAction)
                || "REACTION_TEST".equalsIgnoreCase(round.getBuiltInType())
                ? "REACTION_TEST"
                : "REACTION_SCORE";
        return new PlayerActionResponse(
                responseType,
                "Reactietijd geregistreerd: " + ms + " ms",
                false,
                null,
                myScore,
                null,
                null,
                leaderboard,
                List.of()
        );
    }

    private PlayerActionResponse handleTriviaAnswer(
            UserAccount player,
            GameRound round,
            PlayerActionRequest request,
            String resolvedAction
    ) {
        String answer = trimToNull(request.answer() != null ? request.answer()
                : (request.choiceKey() != null ? request.choiceKey() : request.resolvedContent()));
        if (answer == null) {
            throw ApiException.badRequest("answer is required for " + resolvedAction);
        }

        RoundSubmission savedSubmission = saveOrUpdateActionSubmission(round, player, answer, request.metadataJson());
        RoundScore score = findOrCreateRoundScore(round, player);

        JsonNode config = parseConfig(round.getConfigJson());
        String correctAnswer = firstNonBlankText(config, "correctAnswer", "correctOption", "correctChoice", "answer");
        int basePointsPerCorrect = config.path("pointsPerCorrect").asInt(15);
        int pointsPerCorrect = basePointsPerCorrect * round.getEffectiveScoreMultiplier();

        boolean autoAwarded = false;
        Integer awardedPoints = null;
        String message;

        if (correctAnswer != null) {
            boolean correct = correctAnswer.equalsIgnoreCase(answer);
            int suggested = correct ? pointsPerCorrect : 0;
            score.setRawMetric(correct ? 1.0 : 0.0);
            score.setMetricLabel(correct ? "Goed (" + answer + ")" : "Fout (" + answer + ")");
            score.setSuggestedPoints(suggested);

            if (round.isAutoScoringEnabled() && !"OVERRIDDEN".equalsIgnoreCase(score.getStatus())) {
                score = applyConfirmedRoundPoints(
                        round,
                        player,
                        suggested,
                        false,
                        "AUTO_SCORED",
                        correct ? "Trivia goed beantwoord" : "Trivia antwoord verwerkt",
                        ActivityActionType.AUTO_SCORED.name(),
                        request.metadataJson()
                );
                autoAwarded = true;
                awardedPoints = suggested;
                savedSubmission.setPointsAwarded(suggested);
                savedSubmission.setScoredAt(Instant.now());
                roundSubmissionRepository.save(savedSubmission);
            } else {
                if (!"OVERRIDDEN".equalsIgnoreCase(score.getStatus())) {
                    score.setStatus("SUGGESTED");
                }
                roundScoreRepository.save(score);
            }
            message = correct ? "Juiste antwoord! Voorstel: +" + suggested + " pts" : "Antwoord opgeslagen!";
        } else {
            score.setMetricLabel("Antwoord: " + answer);
            score.setStatus("PARTICIPATED");
            roundScoreRepository.save(score);
            message = "Antwoord ingediend voor host-beoordeling";
        }

        List<RoundScoreDto> leaderboard = roundStandingsService.getRoundLeaderboard(round.getId());
        RoundScoreDto myScore = findScoreDtoForUser(leaderboard, player.getId());
        String responseType = "TRIVIA".equalsIgnoreCase(round.getBuiltInType()) ? "TRIVIA" : "TRIVIA_DUEL";
        return new PlayerActionResponse(
                responseType,
                message,
                autoAwarded,
                awardedPoints,
                myScore,
                null,
                DtoMapper.toSubmission(savedSubmission),
                leaderboard,
                List.of()
        );
    }

    private PlayerActionResponse handleNumberGuess(UserAccount player, GameRound round, PlayerActionRequest request) {
        Integer guess = request.resolvedNumber();
        if (guess == null) {
            throw ApiException.badRequest("number is required for NUMBER_DUEL");
        }

        RoundSubmission savedSubmission = saveOrUpdateActionSubmission(round, player, String.valueOf(guess), request.metadataJson());
        RoundScore score = findOrCreateRoundScore(round, player);

        JsonNode config = parseConfig(round.getConfigJson());
        JsonNode targetNode = config.get("targetNumber");
        if (targetNode == null || !targetNode.isNumber()) {
            targetNode = config.get("secretNumber");
        }
        if (targetNode != null && targetNode.isNumber()) {
            double target = targetNode.asDouble();
            double distance = Math.abs(guess - target);
            score.setRawMetric(distance);
            score.setMetricLabel("Gok: " + guess + " (afwijking " + Math.round(distance) + ")");
            if (!"OVERRIDDEN".equalsIgnoreCase(score.getStatus()) && !"CONFIRMED".equalsIgnoreCase(score.getStatus())) {
                score.setStatus("SUGGESTED");
            }
            roundScoreRepository.save(score);
            recalculateRankedMetricSuggestedPoints(round, config, true);
        } else {
            score.setRawMetric(guess.doubleValue());
            score.setMetricLabel("Gok: " + guess);
            score.setStatus("PARTICIPATED");
            roundScoreRepository.save(score);
        }

        List<RoundScoreDto> leaderboard = roundStandingsService.getRoundLeaderboard(round.getId());
        RoundScoreDto myScore = findScoreDtoForUser(leaderboard, player.getId());
        return new PlayerActionResponse(
                "NUMBER_DUEL",
                "Getal opgeslagen: " + guess,
                false,
                null,
                myScore,
                null,
                DtoMapper.toSubmission(savedSubmission),
                leaderboard,
                List.of()
        );
    }

    private PlayerActionResponse handleTimedRaceAction(UserAccount player, GameRound round, PlayerActionRequest request) {
        Double timeSec = request.resolvedTimeSeconds() != null
                ? request.resolvedTimeSeconds()
                : extractNumericFromMetadata(request.metadataJson(), "timeSeconds");
        String content = trimToNull(request.resolvedContent());
        if (content == null && timeSec != null) {
            content = String.format(Locale.US, "%.2fs", timeSec);
        }
        if (content == null) {
            throw ApiException.badRequest("Geef een resultaat (content of timeSeconds/value) mee");
        }

        RoundSubmission saved = saveOrUpdateActionSubmission(round, player, content, request.metadataJson());
        if (timeSec != null && timeSec > 0) {
            recordRaceMetric(round, player, timeSec, String.format(Locale.US, "%.1fs", timeSec));
        } else {
            ensureParticipantScoreRow(round, player);
        }

        List<RoundScoreDto> leaderboard = roundStandingsService.getRoundLeaderboard(round.getId());
        RoundScoreDto myScore = findScoreDtoForUser(leaderboard, player.getId());
        return new PlayerActionResponse(
                "WIKIPEDIA_RACE",
                "Race-inzending opgeslagen!",
                false,
                null,
                myScore,
                null,
                DtoMapper.toSubmission(saved),
                leaderboard,
                List.of()
        );
    }

    private PlayerActionResponse handleDeathByAiAction(UserAccount player, GameRound round, PlayerActionRequest request) {
        String content = trimToNull(request.resolvedContent());
        if (content == null) {
            throw ApiException.badRequest("Inhoud (content/answer) is verplicht voor DEATH_BY_AI");
        }
        RoundSubmission saved = saveOrUpdateActionSubmission(round, player, content, request.metadataJson());
        RoundScore score = findOrCreateRoundScore(round, player);
        if ("PENDING".equalsIgnoreCase(score.getStatus())) {
            score.setStatus("PARTICIPATED");
            score.setMetricLabel("Ingezonden");
        }
        roundScoreRepository.save(score);

        List<RoundScoreDto> leaderboard = roundStandingsService.getRoundLeaderboard(round.getId());
        return new PlayerActionResponse(
                "DEATH_BY_AI",
                "Overlevingsplan opgeslagen!",
                false,
                null,
                findScoreDtoForUser(leaderboard, player.getId()),
                null,
                DtoMapper.toSubmission(saved),
                leaderboard,
                List.of()
        );
    }

    private PlayerActionResponse handleGenericParticipation(
            UserAccount player,
            GameRound round,
            String actionType,
            PlayerActionRequest request
    ) {
        String content = trimToNull(request.resolvedContent());
        RoundSubmissionDto submissionDto = null;
        if (content != null) {
            submissionDto = DtoMapper.toSubmission(saveOrUpdateActionSubmission(round, player, content, request.metadataJson()));
        }
        RoundScore score = findOrCreateRoundScore(round, player);
        if (request.value() != null) {
            score.setRawMetric(request.value());
            score.setMetricLabel(String.valueOf(request.value()));
        }
        if ("PENDING".equalsIgnoreCase(score.getStatus())) {
            score.setStatus("PARTICIPATED");
        }
        roundScoreRepository.save(score);

        List<RoundScoreDto> leaderboard = roundStandingsService.getRoundLeaderboard(round.getId());
        return new PlayerActionResponse(
                actionType,
                "Actie opgeslagen",
                false,
                null,
                findScoreDtoForUser(leaderboard, player.getId()),
                null,
                submissionDto,
                leaderboard,
                List.of()
        );
    }

    @Transactional
    public void onSubmissionCreated(GameRound round, UserAccount user, String metadataJson) {
        Double timeSec = extractNumericFromMetadata(metadataJson, "timeSeconds");
        if (timeSec != null && timeSec > 0) {
            recordRaceMetric(round, user, timeSec, String.format(Locale.US, "%.1fs", timeSec));
        } else {
            ensureParticipantScoreRow(round, user);
        }
    }

    private void recordRaceMetric(GameRound round, UserAccount user, double timeSeconds, String label) {
        RoundScore score = findOrCreateRoundScore(round, user);
        score.setRawMetric(timeSeconds);
        score.setMetricLabel(label);
        if (!"OVERRIDDEN".equalsIgnoreCase(score.getStatus()) && !"CONFIRMED".equalsIgnoreCase(score.getStatus())) {
            score.setStatus("SUGGESTED");
        }
        roundScoreRepository.save(score);
        recalculateRankedMetricSuggestedPoints(round, parseConfig(round.getConfigJson()), true);
    }

    @Transactional
    public RoundScore applyConfirmedRoundPoints(
            GameRound round,
            UserAccount user,
            int newPoints,
            boolean markOverridden,
            String statusLabel,
            String note,
            String actionType,
            String metadataJson
    ) {
        return applyConfirmedRoundPoints(round, user, newPoints, markOverridden, statusLabel, note, actionType, metadataJson, true);
    }

    @Transactional
    public RoundScore applyConfirmedRoundPoints(
            GameRound round,
            UserAccount user,
            int newPoints,
            boolean markOverridden,
            String statusLabel,
            String note,
            String actionType,
            String metadataJson,
            boolean writeActivityLog
    ) {
        UserAccount lockedUser = userAccountRepository.findByIdForUpdate(user.getId())
                .orElseThrow(() -> ApiException.notFound("User not found: " + user.getId()));

        RoundScore score = findOrCreateRoundScore(round, lockedUser);
        int previousPoints = score.getPoints() != null ? score.getPoints() : 0;
        int delta = newPoints - previousPoints;

        score.setPoints(newPoints);
        if (markOverridden) {
            score.setStatus("OVERRIDDEN");
        } else if (statusLabel != null && !statusLabel.isBlank()) {
            score.setStatus(statusLabel);
        } else {
            score.setStatus("CONFIRMED");
        }
        if (note != null) {
            score.setNote(trimToNull(note));
        }
        if (metadataJson != null) {
            score.setMetadataJson(trimToNull(metadataJson));
        }
        RoundScore savedScore = roundScoreRepository.saveAndFlush(score);

        if (delta != 0) {
            int currentTotal = lockedUser.getScore() != null ? lockedUser.getScore() : 0;
            lockedUser.setScore(currentTotal + delta);
            userAccountRepository.saveAndFlush(lockedUser);
            if (writeActivityLog) {
                activityLogService.logRoundScoreChanged(
                        lockedUser,
                        round,
                        actionType,
                        newPoints,
                        delta,
                        note,
                        metadataJson
                );
            }
        }

        return savedScore;
    }

    @Transactional
    public List<RoundScoreDto> applySuggestedScores(GameRound round, boolean includeOverridden, String reason) {
        List<RoundScore> scores = roundScoreRepository.findAllByRoundIdWithUser(round.getId());
        for (RoundScore rs : scores) {
            if (rs.getSuggestedPoints() == null) {
                continue;
            }
            if (!includeOverridden && "OVERRIDDEN".equalsIgnoreCase(rs.getStatus())) {
                continue;
            }
            int suggested = rs.getSuggestedPoints();
            int current = rs.getPoints() != null ? rs.getPoints() : 0;
            if (suggested == current && "AUTO_SCORED".equalsIgnoreCase(rs.getStatus())) {
                continue;
            }
            String note = (reason != null && !reason.isBlank())
                    ? reason
                    : (rs.getMetricLabel() != null ? rs.getMetricLabel() : "Automatische rondescore");
            applyConfirmedRoundPoints(
                    round,
                    rs.getUser(),
                    suggested,
                    false,
                    "AUTO_SCORED",
                    note,
                    ActivityActionType.AUTO_SCORED.name(),
                    rs.getMetadataJson()
            );
        }
        return roundStandingsService.getRoundLeaderboard(round.getId());
    }

    private void recalculateVoteSuggestedPoints(GameRound round, JsonNode config) {
        List<RoundVote> votes = roundVoteRepository.findAllByRoundIdWithUsers(round.getId());
        if (votes.isEmpty()) {
            return;
        }
        int pointsPerVote = config.path("pointsPerVote").asInt(5) * round.getEffectiveScoreMultiplier();
        Map<UUID, UserAccount> targetUserById = new HashMap<>();
        Map<UUID, Long> votesByTargetUser = new HashMap<>();
        for (RoundVote v : votes) {
            if (v.getTargetUser() != null) {
                UUID targetId = v.getTargetUser().getId();
                targetUserById.putIfAbsent(targetId, v.getTargetUser());
                votesByTargetUser.merge(targetId, 1L, Long::sum);
            }
        }
        if (votesByTargetUser.isEmpty()) {
            return;
        }
        Map<UUID, RoundScore> existingByUser = new HashMap<>();
        for (RoundScore rs : roundScoreRepository.findAllByRoundIdWithUser(round.getId())) {
            if (rs.getUser() != null) {
                existingByUser.put(rs.getUser().getId(), rs);
            }
        }

        List<RoundScore> toSave = new ArrayList<>(votesByTargetUser.size());
        for (Map.Entry<UUID, Long> entry : votesByTargetUser.entrySet()) {
            UserAccount target = targetUserById.get(entry.getKey());
            if (target == null) {
                continue;
            }
            RoundScore score = existingByUser.computeIfAbsent(target.getId(), id -> {
                RoundScore created = new RoundScore();
                created.setRound(round);
                created.setUser(target);
                created.setPoints(0);
                created.setStatus("PENDING");
                return created;
            });
            long voteCount = entry.getValue();
            score.setRawMetric((double) voteCount);
            score.setMetricLabel(voteCount + (voteCount == 1 ? " stem" : " stemmen"));
            score.setSuggestedPoints((int) (voteCount * pointsPerVote));
            if (!"OVERRIDDEN".equalsIgnoreCase(score.getStatus()) && !"CONFIRMED".equalsIgnoreCase(score.getStatus())) {
                score.setStatus("SUGGESTED");
            }
            toSave.add(score);
        }
        roundScoreRepository.saveAll(toSave);
    }

    private void recalculateRankedMetricSuggestedPoints(GameRound round, JsonNode config, boolean lowerIsBetter) {
        List<RoundScore> all = roundScoreRepository.findAllByRoundIdWithUser(round.getId());
        List<RoundScore> ranked = all.stream()
                .filter(rs -> rs.getRawMetric() != null)
                .sorted(lowerIsBetter
                        ? Comparator.comparingDouble(RoundScore::getRawMetric)
                        : Comparator.comparingDouble(RoundScore::getRawMetric).reversed())
                .toList();

        List<Integer> scale = extractPointsScale(config);
        int multiplier = round.getEffectiveScoreMultiplier();
        List<RoundScore> toSave = new ArrayList<>(ranked.size());
        for (int i = 0; i < ranked.size(); i++) {
            RoundScore rs = ranked.get(i);
            int basePts = i < scale.size() ? scale.get(i) : 0;
            rs.setSuggestedPoints(basePts * multiplier);
            if (!"OVERRIDDEN".equalsIgnoreCase(rs.getStatus()) && !"CONFIRMED".equalsIgnoreCase(rs.getStatus())) {
                rs.setStatus("SUGGESTED");
            }
            toSave.add(rs);
        }
        roundScoreRepository.saveAll(toSave);
    }

    private RoundSubmission saveOrUpdateActionSubmission(
            GameRound round,
            UserAccount user,
            String content,
            String metadataJson
    ) {
        List<RoundSubmission> existing = roundSubmissionRepository
                .findByRoundIdAndUserIdOrderByCreatedAtDesc(round.getId(), user.getId());
        if (!existing.isEmpty()) {
            RoundSubmission latest = existing.get(0);
            if (latest.getScoredAt() != null) {
                throw ApiException.conflict("Je inzending voor deze ronde is al beoordeeld");
            }
            latest.setContent(content);
            if (metadataJson != null && !metadataJson.isBlank()) {
                latest.setMetadataJson(metadataJson.trim());
            }
            return roundSubmissionRepository.save(latest);
        }
        RoundSubmission submission = new RoundSubmission();
        submission.setRound(round);
        submission.setUser(user);
        submission.setContent(content);
        submission.setMetadataJson(trimToNull(metadataJson));
        return roundSubmissionRepository.save(submission);
    }

    private void ensureParticipantScoreRow(GameRound round, UserAccount user) {
        if (roundScoreRepository.findByRoundIdAndUserIdWithUser(round.getId(), user.getId()).isEmpty()) {
            RoundScore rs = new RoundScore();
            rs.setRound(round);
            rs.setUser(user);
            rs.setPoints(0);
            rs.setStatus("PARTICIPATED");
            roundScoreRepository.save(rs);
        }
    }

    private RoundScore findOrCreateRoundScore(GameRound round, UserAccount user) {
        return roundScoreRepository.findByRoundIdAndUserIdWithUser(round.getId(), user.getId())
                .orElseGet(() -> {
                    RoundScore created = new RoundScore();
                    created.setRound(round);
                    created.setUser(user);
                    created.setPoints(0);
                    created.setStatus("PENDING");
                    return created;
                });
    }

    private GameRound loadActiveRoundForPlay(UUID roundId) {
        GameRound round = gameRoundRepository.findById(roundId)
                .orElseThrow(() -> ApiException.notFound("Round not found: " + roundId));
        if (!RoundStatus.ACTIVE.name().equalsIgnoreCase(round.getStatus())) {
            throw ApiException.badRequest("Acties zijn alleen toegestaan wanneer de ronde ACTIVE is");
        }
        if (round.getEndsAt() != null && Instant.now().isAfter(round.getEndsAt())) {
            throw ApiException.badRequest("De timer voor deze ronde is afgelopen");
        }
        return round;
    }

    private static String resolveActionType(GameRound round, PlayerActionRequest request) {
        if (request.actionType() != null && !request.actionType().isBlank()) {
            return request.actionType().trim().toUpperCase(Locale.ROOT);
        }
        if (round.getBuiltInType() != null && !round.getBuiltInType().isBlank()
                && !BuiltInRoundType.NONE.name().equalsIgnoreCase(round.getBuiltInType())) {
            return round.getBuiltInType().trim().toUpperCase(Locale.ROOT);
        }
        return "CUSTOM";
    }

    private static List<Integer> extractPointsScale(JsonNode config) {
        JsonNode scaleNode = config.get("pointsScale");
        if (scaleNode != null && scaleNode.isArray() && !scaleNode.isEmpty()) {
            List<Integer> custom = new ArrayList<>();
            for (JsonNode n : scaleNode) {
                if (n.isNumber()) {
                    custom.add(n.asInt());
                }
            }
            if (!custom.isEmpty()) {
                return custom;
            }
        }
        return DEFAULT_POINTS_SCALE;
    }

    private static JsonNode parseConfig(String configJson) {
        if (configJson == null || configJson.isBlank()) {
            return MAPPER.createObjectNode();
        }
        try {
            return MAPPER.readTree(configJson);
        } catch (Exception ex) {
            return MAPPER.createObjectNode();
        }
    }

    private static Double extractNumericFromMetadata(String metadataJson, String fieldName) {
        if (metadataJson == null || metadataJson.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(metadataJson).get(fieldName);
            return (node != null && node.isNumber()) ? node.asDouble() : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private static RoundScoreDto findScoreDtoForUser(List<RoundScoreDto> scores, UUID userId) {
        return scores.stream()
                .filter(s -> userId.equals(s.userId()))
                .findFirst()
                .orElse(null);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String firstNonBlankText(JsonNode node, String... fieldNames) {
        if (node == null || fieldNames == null) {
            return null;
        }
        for (String name : fieldNames) {
            JsonNode child = node.get(name);
            if (child != null && !child.isNull()) {
                String value = trimToNull(child.asString(null));
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }
}
