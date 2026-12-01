package com.vicinc.gamedaytmbackend.controller;

import com.vicinc.gamedaytmbackend.dto.CastVoteRequest;
import com.vicinc.gamedaytmbackend.dto.CreateSubmissionRequest;
import com.vicinc.gamedaytmbackend.dto.PlayerActionRequest;
import com.vicinc.gamedaytmbackend.dto.PlayerActionResponse;
import com.vicinc.gamedaytmbackend.dto.PlayerDashboardResponse;
import com.vicinc.gamedaytmbackend.dto.RoundSubmissionDto;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import com.vicinc.gamedaytmbackend.service.PlayerService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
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

    public PlayerController(PlayerService playerService) {
        this.playerService = playerService;
    }

    @GetMapping("/me")
    public PlayerDashboardResponse getMe(@AuthenticationPrincipal AuthenticatedUser principal) {
        return playerService.getDashboard(principal);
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
