package com.vicinc.gamedaytmbackend.controller;

import com.vicinc.gamedaytmbackend.dto.ActivityLogDto;
import com.vicinc.gamedaytmbackend.dto.AdjustMonopolyRequest;
import com.vicinc.gamedaytmbackend.dto.AdjustPointsRequest;
import com.vicinc.gamedaytmbackend.dto.ApplySuggestedScoresRequest;
import com.vicinc.gamedaytmbackend.dto.BulkRoundScoresRequest;
import com.vicinc.gamedaytmbackend.dto.CreateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.CreateUserRequest;
import com.vicinc.gamedaytmbackend.dto.CustomActivityRequest;
import com.vicinc.gamedaytmbackend.dto.GameRoundDto;
import com.vicinc.gamedaytmbackend.dto.HostMutationResponse;
import com.vicinc.gamedaytmbackend.dto.HostRoundLiveResponse;
import com.vicinc.gamedaytmbackend.dto.HostUserDto;
import com.vicinc.gamedaytmbackend.dto.RoundScoreDto;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.RoundTimerRequest;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.ScoreSubmissionResponse;
import com.vicinc.gamedaytmbackend.dto.TriggerPowerupRequest;
import com.vicinc.gamedaytmbackend.dto.UpdatePasswordRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateRoundRequest;
import com.vicinc.gamedaytmbackend.dto.UpdateSecretMissionRequest;
import com.vicinc.gamedaytmbackend.dto.UpsertRoundScoreRequest;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import com.vicinc.gamedaytmbackend.service.HostService;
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

    public HostController(HostService hostService) {
        this.hostService = hostService;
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

    @PatchMapping({"/users/{userId}/secret-mission", "/players/{userId}/secret-mission"})
    public HostMutationResponse updateSecretMission(
            @PathVariable UUID userId,
            @RequestBody UpdateSecretMissionRequest request
    ) {
        return hostService.updateSecretMission(userId, request);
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

    @PostMapping("/activity")
    @ResponseStatus(HttpStatus.CREATED)
    public ActivityLogDto logCustomActivity(@Valid @RequestBody CustomActivityRequest request) {
        return hostService.logCustomActivity(request);
    }

    @PostMapping("/activity/{activityId}/undo")
    public HostMutationResponse undoActivity(@PathVariable UUID activityId) {
        return hostService.undoActivity(activityId);
    }

    @PostMapping("/undo-last")
    public HostMutationResponse undoLastActivity() {
        return hostService.undoLastActivity();
    }

    @GetMapping("/rounds")
    public List<GameRoundDto> listRounds() {
        return hostService.listRounds();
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
}
