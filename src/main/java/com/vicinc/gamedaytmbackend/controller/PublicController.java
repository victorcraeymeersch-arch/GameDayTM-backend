package com.vicinc.gamedaytmbackend.controller;

import com.vicinc.gamedaytmbackend.dto.PublicOverviewResponse;
import com.vicinc.gamedaytmbackend.dto.PublicRoundLiveResponse;
import com.vicinc.gamedaytmbackend.dto.PublicStreamResponse;
import com.vicinc.gamedaytmbackend.service.PublicService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final PublicService publicService;

    public PublicController(PublicService publicService) {
        this.publicService = publicService;
    }

    @GetMapping("/overview")
    public PublicOverviewResponse getOverview() {
        return publicService.getOverview();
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
}
