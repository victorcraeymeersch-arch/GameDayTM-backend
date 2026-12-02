package com.vicinc.gamedaytmbackend.controller;

import com.vicinc.gamedaytmbackend.dto.CastVoteRequest;
import com.vicinc.gamedaytmbackend.dto.CreateNameChangeRequest;
import com.vicinc.gamedaytmbackend.dto.CreateSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.NameChangeRequestDto;
import com.vicinc.gamedaytmbackend.dto.PlayerActionRequest;
import com.vicinc.gamedaytmbackend.dto.PlayerActionResponse;
import com.vicinc.gamedaytmbackend.dto.PlayerDashboardResponse;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.dto.UserProfileDto;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import com.vicinc.gamedaytmbackend.service.PlayerService;
import com.vicinc.gamedaytmbackend.service.SettingsService;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/player")
public class PlayerController {

    private final PlayerService playerService;
    private final SettingsService settingsService;

    public PlayerController(PlayerService playerService, SettingsService settingsService) {
        this.playerService = playerService;
        this.settingsService = settingsService;
    }

    @GetMapping("/me")
    public PlayerDashboardResponse getMe(@AuthenticationPrincipal AuthenticatedUser principal) {
        return playerService.getDashboard(principal);
    }

    @PatchMapping("/me/secret-mission-visibility")
    public UserProfileDto updateSecretMissionVisibility(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestBody Map<String, Boolean> body
    ) {
        boolean hidden = body != null && Boolean.TRUE.equals(body.get("hidden"));
        return playerService.updateSecretMissionVisibility(principal, hidden);
    }

    @PostMapping("/me/name-change-request")
    @ResponseStatus(HttpStatus.CREATED)
    public NameChangeRequestDto requestNameChange(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CreateNameChangeRequest request
    ) {
        return settingsService.requestNameChange(principal, request);
    }

    @PostMapping("/rounds/{roundId}/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    public RoundSubmissionDto submitForRound(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID roundId,
            @Valid @RequestBody CreateSubmissionRequest request
    ) {
        return playerService.submitForRound(principal, roundId, request);
    }

    @PostMapping("/rounds/{roundId}/action")
    public PlayerActionResponse performAction(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID roundId,
            @RequestBody PlayerActionRequest request
    ) {
        return playerService.performAction(principal, roundId, request);
    }

    @PostMapping("/rounds/{roundId}/vote")
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerActionResponse castVote(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID roundId,
            @RequestBody CastVoteRequest request
    ) {
        return playerService.castVote(principal, roundId, request);
    }
}
