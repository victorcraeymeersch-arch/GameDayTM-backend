package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.PastStream;
import com.vicinc.gamedaytmbackend.domain.StreamSettings;
import com.vicinc.gamedaytmbackend.domain.StreamViewerHeartbeat;
import com.vicinc.gamedaytmbackend.dto.CreatePastStreamRequest;
import com.vicinc.gamedaytmbackend.dto.PastStreamDto;
import com.vicinc.gamedaytmbackend.dto.StreamHeartbeatRequest;
import com.vicinc.gamedaytmbackend.dto.StreamHeartbeatResponse;
import com.vicinc.gamedaytmbackend.dto.StreamSettingsDto;
import com.vicinc.gamedaytmbackend.dto.UpdateStreamSettingsRequest;
import com.vicinc.gamedaytmbackend.exception.ApiException;
import com.vicinc.gamedaytmbackend.repository.PastStreamRepository;
import com.vicinc.gamedaytmbackend.repository.StreamSettingsRepository;
import com.vicinc.gamedaytmbackend.repository.StreamViewerHeartbeatRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StreamService {

    private static final Set<String> VALID_MODES = Set.of(
            "LIVE_YOUTUBE",
            "LIVE_TWITCH",
            "LIVE_BOTH",
            "OFFLINE_REPLAY",
            "OFFLINE"
    );

    private final StreamSettingsRepository streamSettingsRepository;
    private final PastStreamRepository pastStreamRepository;
    private final StreamViewerHeartbeatRepository heartbeatRepository;
    private final ActivityLogService activityLogService;
    private final AppProperties appProperties;

    public StreamService(
            StreamSettingsRepository streamSettingsRepository,
            PastStreamRepository pastStreamRepository,
            StreamViewerHeartbeatRepository heartbeatRepository,
            ActivityLogService activityLogService,
            AppProperties appProperties
    ) {
        this.streamSettingsRepository = streamSettingsRepository;
        this.pastStreamRepository = pastStreamRepository;
        this.heartbeatRepository = heartbeatRepository;
        this.activityLogService = activityLogService;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public StreamSettingsDto getStreamSettings() {
        StreamSettings settings = getOrBuildDefaultSettings();
        long activeViewers = countActiveViewers();
        List<PastStreamDto> pastStreams = pastStreamRepository
                .findAllByOrderByIsLatestDescStreamedAtDescCreatedAtDesc()
                .stream()
                .map(DtoMapper::toPastStream)
                .toList();
        PastStreamDto latestStream = pastStreams.stream()
                .filter(ps -> Boolean.TRUE.equals(ps.isLatest()))
                .findFirst()
                .orElse(pastStreams.isEmpty() ? null : pastStreams.get(0));
        return DtoMapper.toStreamSettings(settings, activeViewers, latestStream, pastStreams);
    }

    @Transactional
    public StreamSettingsDto updateStreamSettings(UpdateStreamSettingsRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Stream settings body is required");
        }
        StreamSettings settings = getOrCreatePersistentSettings();

        if (request.mode() != null && !request.mode().isBlank()) {
            String normalized = request.mode().trim().toUpperCase(Locale.ROOT);
            if (!VALID_MODES.contains(normalized)) {
                throw ApiException.badRequest("Ongeldige stream mode: " + request.mode()
                        + ". Verwacht LIVE_YOUTUBE, LIVE_TWITCH, LIVE_BOTH of OFFLINE_REPLAY");
            }
            settings.setMode("OFFLINE".equals(normalized) ? "OFFLINE_REPLAY" : normalized);
        }
        if (request.streamTitle() != null) {
            settings.setStreamTitle(trimToNull(request.streamTitle()));
        }
        if (request.streamDescription() != null) {
            settings.setStreamDescription(trimToNull(request.streamDescription()));
        }
        if (request.youtubeUrl() != null) {
            String url = JsonProfileHelper.validateSafeUrl(request.youtubeUrl());
            settings.setYoutubeUrl(url != null ? url : StreamSettings.DEFAULT_YOUTUBE_URL);
        }
        if (request.twitchUrl() != null) {
            String url = JsonProfileHelper.validateSafeUrl(request.twitchUrl());
            settings.setTwitchUrl(url != null ? url : StreamSettings.DEFAULT_TWITCH_URL);
        }
        if (request.activeReplayId() != null) {
            if (!pastStreamRepository.existsById(request.activeReplayId())) {
                throw ApiException.notFound("Replay niet gevonden: " + request.activeReplayId());
            }
            settings.setActiveReplayId(request.activeReplayId());
        }
        if (request.viewerBoost() != null) {
            if (request.viewerBoost() < 0) {
                throw ApiException.badRequest("viewerBoost kan niet negatief zijn");
            }
            settings.setViewerBoost(request.viewerBoost());
        }

        StreamSettings saved = streamSettingsRepository.save(settings);
        activityLogService.logEvent(
                null,
                null,
                ActivityActionType.STREAM_UPDATED.name(),
                "Stream status bijgewerkt: " + saved.getMode(),
                saved.getStreamTitle(),
                0,
                0,
                null
        );
        return getStreamSettings();
    }

    @Transactional(readOnly = true)
    public List<PastStreamDto> listPastStreams() {
        return pastStreamRepository.findAllByOrderByIsLatestDescStreamedAtDescCreatedAtDesc()
                .stream()
                .map(DtoMapper::toPastStream)
                .toList();
    }

    @Transactional
    public PastStreamDto createPastStream(CreatePastStreamRequest request) {
        if (request == null) {
            throw ApiException.badRequest("Past stream payload is required");
        }
        boolean markAsLatest = Boolean.TRUE.equals(request.isLatest());
        if (markAsLatest) {
            clearLatestFlags();
        }

        PastStream ps = new PastStream();
        ps.setTitle(request.title().trim());
        ps.setDescription(trimToNull(request.description()));
        ps.setPlatform(request.platform());
        ps.setVideoUrl(JsonProfileHelper.validateSafeUrl(request.videoUrl()));
        ps.setYoutubeUrl(JsonProfileHelper.validateSafeUrl(request.youtubeUrl()));
        ps.setTwitchUrl(JsonProfileHelper.validateSafeUrl(request.twitchUrl()));
        ps.setThumbnailUrl(JsonProfileHelper.validateSafeUrl(request.thumbnailUrl()));
        if (request.durationSeconds() != null && request.durationSeconds() >= 0) {
            ps.setDurationSeconds(request.durationSeconds());
        }
        ps.setIsLatest(markAsLatest);
        ps.setStreamedAt(request.streamedAt() != null ? request.streamedAt() : Instant.now());

        PastStream saved = pastStreamRepository.save(ps);
        if (markAsLatest) {
            StreamSettings settings = getOrCreatePersistentSettings();
            settings.setActiveReplayId(saved.getId());
            streamSettingsRepository.save(settings);
        }
        return DtoMapper.toPastStream(saved);
    }

    @Transactional
    public PastStreamDto updatePastStream(UUID replayId, CreatePastStreamRequest request) {
        PastStream ps = pastStreamRepository.findById(replayId)
                .orElseThrow(() -> ApiException.notFound("Past stream not found: " + replayId));

        if (request.title() != null && !request.title().isBlank()) {
            ps.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            ps.setDescription(trimToNull(request.description()));
        }
        if (request.platform() != null && !request.platform().isBlank()) {
            ps.setPlatform(request.platform());
        }
        if (request.videoUrl() != null) {
            ps.setVideoUrl(JsonProfileHelper.validateSafeUrl(request.videoUrl()));
        }
        if (request.youtubeUrl() != null) {
            ps.setYoutubeUrl(JsonProfileHelper.validateSafeUrl(request.youtubeUrl()));
        }
        if (request.twitchUrl() != null) {
            ps.setTwitchUrl(JsonProfileHelper.validateSafeUrl(request.twitchUrl()));
        }
        if (request.thumbnailUrl() != null) {
            ps.setThumbnailUrl(JsonProfileHelper.validateSafeUrl(request.thumbnailUrl()));
        }
        if (request.durationSeconds() != null) {
            ps.setDurationSeconds(Math.max(0, request.durationSeconds()));
        }
        if (request.streamedAt() != null) {
            ps.setStreamedAt(request.streamedAt());
        }
        if (Boolean.TRUE.equals(request.isLatest())) {
            clearLatestFlags();
            ps.setIsLatest(true);
            StreamSettings settings = getOrCreatePersistentSettings();
            settings.setActiveReplayId(ps.getId());
            streamSettingsRepository.save(settings);
        } else if (Boolean.FALSE.equals(request.isLatest())) {
            ps.setIsLatest(false);
        }
        return DtoMapper.toPastStream(pastStreamRepository.save(ps));
    }

    @Transactional
    public Map<String, Object> deletePastStream(UUID replayId) {
        PastStream ps = pastStreamRepository.findById(replayId)
                .orElseThrow(() -> ApiException.notFound("Past stream not found: " + replayId));
        pastStreamRepository.delete(ps);
        StreamSettings settings = streamSettingsRepository.findByConfigKey(StreamSettings.DEFAULT_KEY).orElse(null);
        if (settings != null && replayId.equals(settings.getActiveReplayId())) {
            settings.setActiveReplayId(null);
            streamSettingsRepository.save(settings);
        }
        return Map.of("message", "Past stream deleted", "id", replayId);
    }

    @Transactional
    public StreamHeartbeatResponse recordHeartbeat(StreamHeartbeatRequest request) {
        String sessionId = (request != null && request.viewerSessionId() != null && !request.viewerSessionId().isBlank())
                ? request.viewerSessionId().trim()
                : UUID.randomUUID().toString();
        if (sessionId.length() > 128) {
            sessionId = sessionId.substring(0, 128);
        }

        Instant now = Instant.now();
        StreamViewerHeartbeat heartbeat = heartbeatRepository.findByViewerSessionId(sessionId)
                .orElse(new StreamViewerHeartbeat(sessionId, now));
        heartbeat.setLastSeenAt(now);
        heartbeatRepository.save(heartbeat);

        // Opportunistic cleanup for stale heartbeats older than 24h
        heartbeatRepository.deleteStaleBefore(now.minusSeconds(86_400));

        long activeViewerCount = countActiveViewers();
        StreamSettings settings = getOrBuildDefaultSettings();
        int boost = settings.getViewerBoost() != null ? settings.getViewerBoost() : 0;

        return new StreamHeartbeatResponse(
                sessionId,
                activeViewerCount,
                boost,
                activeViewerCount + boost,
                now
        );
    }

    @Transactional(readOnly = true)
    public long countActiveViewers() {
        long window = appProperties.getStream().getViewerWindowSeconds();
        Instant cutoff = Instant.now().minusSeconds(window);
        return heartbeatRepository.countByLastSeenAtAfter(cutoff);
    }

    private StreamSettings getOrBuildDefaultSettings() {
        return streamSettingsRepository.findByConfigKey(StreamSettings.DEFAULT_KEY)
                .orElseGet(StreamSettings::new);
    }

    private StreamSettings getOrCreatePersistentSettings() {
        return streamSettingsRepository.findByConfigKey(StreamSettings.DEFAULT_KEY)
                .orElseGet(() -> streamSettingsRepository.save(new StreamSettings()));
    }

    private void clearLatestFlags() {
        List<PastStream> all = pastStreamRepository.findAll();
        for (PastStream existing : all) {
            if (Boolean.TRUE.equals(existing.getIsLatest())) {
                existing.setIsLatest(false);
                pastStreamRepository.save(existing);
            }
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
