package com.vicinc.gamedaytmbackend.controller;

import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.AdjustMonopolyRequest;
import com.vicinc.gamedaytmbackend.dto.AdjustPointsRequest;
import com.vicinc.gamedaytmbackend.dto.ApplySuggestedScoresRequest;
import com.vicinc.gamedaytmbackend.dto.BulkRoundScoresRequest;
import com.vicinc.gamedaytmbackend.dto.CloneRoundRequest;
import com.vicinc.gamedaytmbackend.dto.CreatePastStreamRequest;
import com.vicinc.gamedaytmbackend.dto.CreateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.CreateUserRequest;
import com.vicinc.gamedaytmbackend.dto.CustomActivityRequest;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.GameTemplateDto;
import com.vicinc.gamedaytmbackend.dto.GameTemplateRequest;
import com.vicinc.gamedaytmbackend.dto.HostMutationResponse;
import com.vicinc.gamedaytmbackend.dto.HostRoundLiveResponse;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.InvitePlayerRequest;
import com.vicinc.gamedaytmbackend.dto.InvitePlayerResponse;
import com.vicinc.gamedaytmbackend.dto.NameChangeRequestDto;
import com.vicinc.gamedaytmbackend.dto.PastGameSummaryDto;
import com.vicinc.gamedaytmbackend.dto.PastStreamDto;
import com.vicinc.gamedaytmbackend.dto.ReviewNameChangeRequest;
import com.vicinc.gamedaytmbackend.dto.RoundPointsRequest;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.RoundTimerRequest;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionResponse;
import com.vicinc.gamedaytmbackend.dto.SmartPickGameRequest;
import com.vicinc.gamedaytmbackend.dto.SmartPickGameResponse;
import com.vicinc.gamedaytmbackend.dto.SmartPickPlayersRequest;
import com.vicinc.gamedaytmbackend.dto.SmartPickPlayersResponse;
import com.vicinc.gamedaytmbackend.dto.StartRoundFromTemplateRequest;
import com.vicinc.gamedaytmbackend.dto.StreamSettingsDto;
import com.vicinc.gamedaytmbackend.dto.TriggerPowerupRequest;
import com.vicinc.gamedaytmbackend.dto.UpdatePasswordRequest;
import com.vicinc.gamedaytmbackend.dto.UpdatePlayerSettingsByHostRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateSecretMissionRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateStreamSettingsRequest;
import com.vicinc.gamedaytmbackend.dto.UpsertRoundScoreRequest;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import com.vicinc.gamedaytmbackend.service.HostService;
import com.vicinc.gamedaytmbackend.service.StreamService;
import com.vicinc.gamedaytmbackend.service.TemplateAndSmartPickService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/host")
public class HostController {

    private final HostService hostService;
    private final TemplateAndSmartPickService templateAndSmartPickService;
    private final StreamService streamService;

    public HostController(
            HostService hostService,
            TemplateAndSmartPickService templateAndSmartPickService,
            StreamService streamService
    ) {
        this.hostService = hostService;
        this.templateAndSmartPickService = templateAndSmartPickService;
        this.streamService = streamService;
    }

    @GetMapping({"/users", "/players"})
    public List<HostUserDto> listUsers(@RequestParam(value = "role", required = false) String role) {
        return hostService.listUsers(role);
    }

    @PostMapping({"/users", "/players"})
    @ResponseStatus(HttpStatus.CREATED)
    public HostUserDto createUser(@Valid @RequestBody CreateUserRequest request) {
        return hostService.createUser(request);
    }

    @PostMapping({"/users/invite", "/players/invite"})
    @ResponseStatus(HttpStatus.CREATED)
    public InvitePlayerResponse invitePlayer(@Valid @RequestBody InvitePlayerRequest request) {
        return hostService.invitePlayer(request);
    }

    @PostMapping({
            "/users/{userId}/resend-activation",
            "/players/{userId}/resend-activation",
            "/users/{userId}/resend-invite",
            "/players/{userId}/resend-invite"
    })
    public InvitePlayerResponse resendActivation(@PathVariable UUID userId) {
        return hostService.resendActivation(userId);
    }

    @PatchMapping({
            "/users/{userId}/settings",
            "/players/{userId}/settings",
            "/users/{userId}/allow-name-change",
            "/players/{userId}/allow-name-change"
    })
    public HostUserDto updatePlayerSettings(
            @PathVariable UUID userId,
            @RequestBody UpdatePlayerSettingsByHostRequest request
    ) {
        return hostService.updatePlayerSettingsByHost(userId, request);
    }

    @GetMapping({"/name-change-requests", "/name-requests"})
    public List<NameChangeRequestDto> listNameChangeRequests(
            @RequestParam(value = "status", required = false) String status
    ) {
        return hostService.listNameChangeRequests(status);
    }

    @RequestMapping(
            value = {"/name-change-requests/{requestId}/approve", "/name-requests/{requestId}/approve"},
            method = {RequestMethod.POST, RequestMethod.PATCH}
    )
    public NameChangeRequestDto approveNameChangeRequest(
            @PathVariable UUID requestId,
            @RequestBody(required = false) ReviewNameChangeRequest request
    ) {
        return hostService.approveNameChangeRequest(requestId, request);
    }

    @RequestMapping(
            value = {"/name-change-requests/{requestId}/reject", "/name-requests/{requestId}/reject"},
            method = {RequestMethod.POST, RequestMethod.PATCH}
    )
    public NameChangeRequestDto rejectNameChangeRequest(
            @PathVariable UUID requestId,
            @RequestBody(required = false) ReviewNameChangeRequest request
    ) {
        return hostService.rejectNameChangeRequest(requestId, request);
    }

    @PostMapping({"/smart-pick-players", "/players/smart-pick", "/players/random"})
    public SmartPickPlayersResponse smartPickPlayers(
            @RequestBody(required = false) SmartPickPlayersRequest request
    ) {
        return templateAndSmartPickService.smartPickPlayers(request);
    }

    @RequestMapping(
            value = {
                    "/users/{userId}/password",
                    "/players/{userId}/password",
                    "/users/{userId}/reset-password",
                    "/players/{userId}/reset-password"
            },
            method = {RequestMethod.PATCH, RequestMethod.POST}
    )
    public Map<String, Object> updatePassword(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdatePasswordRequest request
    ) {
        HostUserDto updated = hostService.updatePassword(userId, request);
        return Map.of(
                "message", "Password updated successfully",
                "userId", updated.id(),
                "username", updated.username()
        );
    }

    @DeleteMapping({"/users/{userId}", "/players/{userId}"})
    public Map<String, Object> deleteUser(
            @PathVariable UUID userId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return hostService.deleteUser(userId, principal);
    }

    @RequestMapping(
            value = {"/users/{userId}/secret-mission", "/players/{userId}/secret-mission"},
            method = {RequestMethod.PATCH, RequestMethod.PUT}
    )
    public HostMutationResponse updateSecretMission(
            @PathVariable UUID userId,
            @RequestBody UpdateSecretMissionRequest request
    ) {
        return hostService.updateSecretMission(userId, request);
    }

    @RequestMapping(
            value = {"/users/{userId}/secret-mission/complete", "/players/{userId}/secret-mission/complete"},
            method = {RequestMethod.POST, RequestMethod.PATCH}
    )
    public HostMutationResponse completeSecretMission(
            @PathVariable UUID userId,
            @RequestBody(required = false) UpdateSecretMissionRequest request
    ) {
        return hostService.completeSecretMission(userId, request);
    }

    @PostMapping("/points")
    public HostMutationResponse adjustPoints(@Valid @RequestBody AdjustPointsRequest request) {
        return hostService.adjustPoints(request);
    }

    @PostMapping("/monopoly")
    public HostMutationResponse adjustMonopoly(@Valid @RequestBody AdjustMonopolyRequest request) {
        return hostService.adjustMonopoly(request);
    }

    @PostMapping("/powerups")
    public HostMutationResponse triggerPowerup(@Valid @RequestBody TriggerPowerupRequest request) {
        return hostService.triggerPowerup(request);
    }

    @GetMapping({"/activities", "/activity"})
    public List<ActivityLogDto> listActivities(
            @RequestParam(value = "limit", required = false) Integer limit
    ) {
        return hostService.listActivities(limit);
    }

    @PostMapping("/activity")
    @ResponseStatus(HttpStatus.CREATED)
    public ActivityLogDto logCustomActivity(@Valid @RequestBody CustomActivityRequest request) {
        return hostService.logCustomActivity(request);
    }

    @PostMapping({"/activity/{activityId}/undo", "/activities/{activityId}/undo"})
    public HostMutationResponse undoActivity(@PathVariable UUID activityId) {
        return hostService.undoActivity(activityId);
    }

    @PostMapping("/undo-last")
    public HostMutationResponse undoLastActivity() {
        return hostService.undoLastActivity();
    }

    @GetMapping("/templates")
    public List<GameTemplateDto> listTemplates() {
        return templateAndSmartPickService.listTemplates();
    }

    @PostMapping("/templates")
    @ResponseStatus(HttpStatus.CREATED)
    public GameTemplateDto createTemplate(@Valid @RequestBody GameTemplateRequest request) {
        return templateAndSmartPickService.createTemplate(request);
    }

    @RequestMapping(value = "/templates/{templateId}", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public GameTemplateDto updateTemplate(
            @PathVariable UUID templateId,
            @Valid @RequestBody GameTemplateRequest request
    ) {
        return templateAndSmartPickService.updateTemplate(templateId, request);
    }

    @DeleteMapping("/templates/{templateId}")
    public Map<String, Object> deleteTemplate(@PathVariable UUID templateId) {
        return templateAndSmartPickService.deleteTemplate(templateId);
    }

    @PostMapping("/templates/{templateId}/start")
    @ResponseStatus(HttpStatus.CREATED)
    public GameRoundDto startRoundFromTemplate(
            @PathVariable UUID templateId,
            @RequestBody(required = false) StartRoundFromTemplateRequest request
    ) {
        return hostService.startRoundFromTemplate(templateId, request);
    }

    @PostMapping({"/rounds/smart-pick-game", "/rounds/smart-pick", "/rounds/random", "/templates/smart-pick"})
    public SmartPickGameResponse smartPickGame(
            @RequestBody(required = false) SmartPickGameRequest request
    ) {
        return templateAndSmartPickService.smartPickGame(request);
    }

    @GetMapping("/rounds")
    public List<GameRoundDto> listRounds() {
        return hostService.listRounds();
    }

    @GetMapping({"/rounds/past", "/rounds/history"})
    public List<PastGameSummaryDto> listPastGames() {
        return hostService.listPastGames();
    }

    @PostMapping("/rounds")
    @ResponseStatus(HttpStatus.CREATED)
    public GameRoundDto createRound(@Valid @RequestBody CreateRoundRequest request) {
        return hostService.createRound(request);
    }

    @PatchMapping("/rounds/{roundId}")
    public GameRoundDto updateRound(
            @PathVariable UUID roundId,
            @RequestBody UpdateRoundRequest request
    ) {
        return hostService.updateRound(roundId, request);
    }

    @PostMapping("/rounds/{roundId}/clone")
    @ResponseStatus(HttpStatus.CREATED)
    public GameRoundDto cloneRound(
            @PathVariable UUID roundId,
            @RequestBody(required = false) CloneRoundRequest request
    ) {
        return hostService.cloneRound(roundId, request);
    }

    @PostMapping("/rounds/{roundId}/save-as-template")
    @ResponseStatus(HttpStatus.CREATED)
    public GameTemplateDto saveRoundAsTemplate(@PathVariable UUID roundId) {
        return templateAndSmartPickService.saveRoundAsTemplate(hostService.getRoundEntity(roundId));
    }

    @DeleteMapping("/rounds/{roundId}")
    public Map<String, Object> deleteRound(@PathVariable UUID roundId) {
        return hostService.deleteRound(roundId);
    }

    @GetMapping("/rounds/{roundId}/live")
    public HostRoundLiveResponse getRoundLive(@PathVariable UUID roundId) {
        return hostService.getRoundLive(roundId);
    }

    @PostMapping("/rounds/{roundId}/timer")
    public GameRoundDto setRoundTimer(
            @PathVariable UUID roundId,
            @RequestBody(required = false) RoundTimerRequest request
    ) {
        return hostService.setRoundTimer(roundId, request);
    }

    @PostMapping("/rounds/{roundId}/scores")
    public List<RoundScoreDto> upsertRoundScore(
            @PathVariable UUID roundId,
            @Valid @RequestBody UpsertRoundScoreRequest request
    ) {
        return hostService.upsertRoundScore(roundId, request);
    }

    @PostMapping("/rounds/{roundId}/bulk-scores")
    public List<RoundScoreDto> bulkRoundScores(
            @PathVariable UUID roundId,
            @Valid @RequestBody BulkRoundScoresRequest request
    ) {
        return hostService.bulkRoundScores(roundId, request);
    }

    @PostMapping("/rounds/{roundId}/points")
    public List<RoundScoreDto> awardRoundPoints(
            @PathVariable UUID roundId,
            @RequestBody RoundPointsRequest request
    ) {
        return hostService.awardRoundPoints(roundId, request);
    }

    @PostMapping({"/rounds/{roundId}/apply-suggested", "/rounds/{roundId}/auto-score"})
    public List<RoundScoreDto> applySuggestedScores(
            @PathVariable UUID roundId,
            @RequestBody(required = false) ApplySuggestedScoresRequest request
    ) {
        return hostService.applySuggestedScores(roundId, request);
    }

    @GetMapping("/rounds/{roundId}/submissions")
    public List<RoundSubmissionDto> getRoundSubmissions(@PathVariable UUID roundId) {
        return hostService.getRoundSubmissions(roundId);
    }

    @PostMapping("/submissions/{submissionId}/score")
    public ScoreSubmissionResponse scoreSubmission(
            @PathVariable UUID submissionId,
            @Valid @RequestBody ScoreSubmissionRequest request
    ) {
        return hostService.scoreSubmission(submissionId, request);
    }

    @GetMapping("/stream")
    public StreamSettingsDto getStreamSettings() {
        return streamService.getStreamSettings();
    }

    @RequestMapping(value = "/stream", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public StreamSettingsDto updateStreamSettings(@RequestBody UpdateStreamSettingsRequest request) {
        return streamService.updateStreamSettings(request);
    }

    @GetMapping({"/stream/replays", "/stream/past-streams"})
    public List<PastStreamDto> listPastStreams() {
        return streamService.listPastStreams();
    }

    @PostMapping({"/stream/replays", "/stream/past-streams"})
    @ResponseStatus(HttpStatus.CREATED)
    public PastStreamDto createPastStream(@Valid @RequestBody CreatePastStreamRequest request) {
        return streamService.createPastStream(request);
    }

    @RequestMapping(
            value = {"/stream/replays/{replayId}", "/stream/past-streams/{replayId}"},
            method = {RequestMethod.PATCH, RequestMethod.PUT}
    )
    public PastStreamDto updatePastStream(
            @PathVariable UUID replayId,
            @RequestBody CreatePastStreamRequest request
    ) {
        return streamService.updatePastStream(replayId, request);
    }

    @DeleteMapping({"/stream/replays/{replayId}", "/stream/past-streams/{replayId}"})
    public Map<String, Object> deletePastStream(@PathVariable UUID replayId) {
        return streamService.deletePastStream(replayId);
    }
}
