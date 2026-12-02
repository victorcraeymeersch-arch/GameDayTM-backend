package com.vicinc.gamedaytmbackend.controller;

import com.vicinc.gamedaytmbackend.dto.LeaderboardEntryDto;
import com.vicinc.gamedaytmbackend.dto.PublicOverviewResponse;
import com.vicinc.gamedaytmbackend.dto.PublicPlayerStatsResponse;
import com.vicinc.gamedaytmbackend.dto.PublicRoundLiveResponse;
import com.vicinc.gamedaytmbackend.dto.PublicStreamResponse;
import com.vicinc.gamedaytmbackend.dto.StreamHeartbeatRequest;
import com.vicinc.gamedaytmbackend.dto.StreamHeartbeatResponse;
import com.vicinc.gamedaytmbackend.service.PublicService;
import com.vicinc.gamedaytmbackend.service.StreamService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final PublicService publicService;
    private final StreamService streamService;

    public PublicController(PublicService publicService, StreamService streamService) {
        this.publicService = publicService;
        this.streamService = streamService;
    }

    @GetMapping("/overview")
    public PublicOverviewResponse getOverview() {
        return publicService.getOverview();
    }

    @GetMapping("/leaderboard")
    public List<LeaderboardEntryDto> getLeaderboard(
            @RequestParam(value = "limit", required = false) Integer limit
    ) {
        return publicService.getLeaderboard(limit);
    }

    @GetMapping({"/players/{playerId}/stats", "/players/{playerId}"})
    public PublicPlayerStatsResponse getPlayerStats(@PathVariable UUID playerId) {
        return publicService.getPlayerStats(playerId);
    }

    @GetMapping("/game")
    public PublicRoundLiveResponse getPublicGame(
            @RequestParam(value = "roundId", required = false) UUID roundId,
            @RequestParam(value = "id", required = false) UUID id
    ) {
        return publicService.getGameView(roundId != null ? roundId : id);
    }

    @GetMapping("/rounds/active/live")
    public PublicRoundLiveResponse getActiveRoundLive() {
        return publicService.getActiveRoundLive();
    }

    @GetMapping("/rounds/{roundId}/live")
    public PublicRoundLiveResponse getRoundLive(@PathVariable UUID roundId) {
        return publicService.getRoundLive(roundId);
    }

    @GetMapping("/stream")
    public PublicStreamResponse getStream() {
        return publicService.getStream();
    }

    @PostMapping("/stream/heartbeat")
    public StreamHeartbeatResponse recordStreamHeartbeat(
            @RequestBody(required = false) StreamHeartbeatRequest request
    ) {
        return streamService.recordHeartbeat(request);
    }
}
