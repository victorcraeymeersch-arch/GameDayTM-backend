package com.vicinc.gamedaytmbackend;

import com.vicinc.gamedaytmbackend.config.DatabaseSeeder;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GameDayIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DatabaseSeeder databaseSeeder;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private GameRoundRepository gameRoundRepository;

    @Test
    void healthEndpointAndCorsPreflightWorkWithoutAuth() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("GameDayTM-backend"));

        mockMvc.perform(options("/api/public/overview")
                        .header(HttpHeaders.ORIGIN, "https://shimmering-wisp-762a8b.netlify.app")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, X-Host-Key, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://shimmering-wisp-762a8b.netlify.app"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("GET")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Authorization")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("X-Host-Key")));

        // Public overview must return 200 OK with CORS headers even if an invalid/stale Bearer token is sent
        mockMvc.perform(get("/api/public/overview")
                        .header(HttpHeaders.ORIGIN, "https://shimmering-wisp-762a8b.netlify.app")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-or-stale-token"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://shimmering-wisp-762a8b.netlify.app"));

        // Error responses (401) must also include CORS headers
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.ORIGIN, "https://shimmering-wisp-762a8b.netlify.app"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://shimmering-wisp-762a8b.netlify.app"));
    }

    @Test
    void seederIsIdempotentAndPublicOverviewHidesSecretMissions() throws Exception {
        long userCountBefore = userAccountRepository.count();
        long roundCountBefore = gameRoundRepository.count();

        databaseSeeder.run(new DefaultApplicationArguments());

        assertThat(userAccountRepository.count()).isEqualTo(userCountBefore);
        assertThat(gameRoundRepository.count()).isEqualTo(roundCountBefore);
        assertThat(userAccountRepository.countByRole(Role.PLAYER)).isGreaterThanOrEqualTo(5);
        assertThat(userAccountRepository.countByRole(Role.HOST)).isGreaterThanOrEqualTo(1);

        MvcResult result = mockMvc.perform(get("/api/public/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard", hasSize(greaterThanOrEqualTo(5))))
                .andExpect(jsonPath("$.activeRound.title").value("Minecraft Lockout"))
                .andExpect(jsonPath("$.rounds", hasSize(greaterThanOrEqualTo(4))))
                .andExpect(jsonPath("$.recentActivity", hasSize(greaterThanOrEqualTo(1))))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("secretMission");
        assertThat(body).doesNotContain("passwordHash");
    }

    @Test
    void authLogin24HourSessionMeAndLogoutRevocationWork() throws Exception {
        // Case-insensitive login
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "ALEX", "password": "alex123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.username").value("alex"))
                .andExpect(jsonPath("$.user.role").value("PLAYER"))
                .andExpect(jsonPath("$.user.secretMission").isNotEmpty())
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = loginJson.get("token").asString();
        Instant expiresAt = Instant.parse(loginJson.get("expiresAt").asString());
        long hoursUntilExpiry = ChronoUnit.HOURS.between(Instant.now(), expiresAt);
        assertThat(hoursUntilExpiry).isBetween(23L, 24L);

        // /api/auth/me succeeds with valid token
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("alex"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty());

        // /api/auth/me fails without token
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // Invalid password returns 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "alex", "password": "wrong"}
                                """))
                .andExpect(status().isUnauthorized());

        // Logout revokes token
        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        // Reusing revoked token returns 401
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void playerCannotAccessHostEndpointsAndHostKeyWorks() throws Exception {
        String playerToken = loginAndGetToken("sam", "sam123");
        String hostToken = loginAndGetToken("host", "gameday-host");

        // Player accessing /api/host/users and /api/host/players gets 403 Forbidden
        mockMvc.perform(get("/api/host/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + playerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/host/players")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + playerToken))
                .andExpect(status().isForbidden());

        // Unauthenticated accessing /api/host/** gets 401 Unauthorized
        mockMvc.perform(get("/api/host/users"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/host/players"))
                .andExpect(status().isUnauthorized());

        // Wrong X-Host-Key returns 401
        mockMvc.perform(get("/api/host/players")
                        .header("X-Host-Key", "wrong-key"))
                .andExpect(status().isUnauthorized());

        // Valid X-Host-Key works for both /users and /players
        mockMvc.perform(get("/api/host/users")
                        .header("X-Host-Key", "test-host-admin-key-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem("alex")));

        mockMvc.perform(get("/api/host/players")
                        .header("X-Host-Key", "test-host-admin-key-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem("alex")))
                .andExpect(jsonPath("$[*].username", hasItem("host")));

        // Valid HOST JWT works on /api/host/players and supports optional ?role=PLAYER filter
        mockMvc.perform(get("/api/host/players?role=PLAYER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem("alex")))
                .andExpect(jsonPath("$[*].username", not(hasItem("host"))));

        // Invalid role filter, invalid UUID, unknown route, and unsupported method return 400/404/405 instead of 500
        mockMvc.perform(get("/api/host/players?role=WIZARD")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/host/rounds/not-a-uuid/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/host/players/not-a-uuid/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"1234\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/host/does-not-exist")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void fullHostGodModeAndPlayerSubmissionFlowWorks() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");

        // 1. Create a new friend account
        MvcResult createUserRes = mockMvc.perform(post("/api/host/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "bram",
                                  "displayName": "Bram",
                                  "password": "9999",
                                  "avatarColor": "#14B8A6",
                                  "badge": "🚀",
                                  "score": 5,
                                  "monopolyCash": 2000,
                                  "secretMission": "Win een ronde met precies 1 punt verschil"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("bram"))
                .andExpect(jsonPath("$.score").value(5))
                .andExpect(jsonPath("$.monopolyCash").value(2000))
                .andReturn();

        UUID bramId = UUID.fromString(objectMapper.readTree(createUserRes.getResponse().getContentAsString())
                .get("id").asString());

        // Duplicate username returns 409
        mockMvc.perform(post("/api/host/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "BRAM",
                                  "displayName": "Bram 2",
                                  "password": "1234"
                                }
                                """))
                .andExpect(status().isConflict());

        // 2. Reset password & login with new password
        mockMvc.perform(patch("/api/host/users/" + bramId + "/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password": "newpass"}
                                """))
                .andExpect(status().isOk());

        String bramToken = loginAndGetToken("bram", "newpass");

        // 3. Adjust points (+20) and monopoly (-2500 floored at 0)
        mockMvc.perform(post("/api/host/points")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId": "%s", "delta": 20, "reason": "1e bij Minecraft Lockout"}
                                """.formatted(bramId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.score").value(25))
                .andExpect(jsonPath("$.activityLog.actionType").value("POINTS_AWARDED"))
                .andExpect(jsonPath("$.activityLog.pointsDelta").value(20));

        mockMvc.perform(post("/api/host/monopoly")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId": "%s", "delta": -2500, "reason": "Belastingaanslag", "allowNegative": false}
                                """.formatted(bramId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.monopolyCash").value(0))
                .andExpect(jsonPath("$.activityLog.monopolyDelta").value(-2000));

        // 4. Trigger sabotage powerup
        mockMvc.perform(post("/api/host/powerups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetUserId": "%s",
                                  "isSabotage": true,
                                  "powerupName": "Freeze Ray",
                                  "description": "Verliest 5 punten door bevriezing!",
                                  "pointsDelta": -5
                                }
                                """.formatted(bramId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.score").value(20))
                .andExpect(jsonPath("$.activityLog.actionType").value("SABOTAGE_USED"));

        // 5. Update secret mission with bonus points
        mockMvc.perform(patch("/api/host/users/" + bramId + "/secret-mission")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"secretMissionStatus": "COMPLETED", "bonusPoints": 15}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.score").value(35))
                .andExpect(jsonPath("$.user.secretMissionStatus").value("COMPLETED"));

        // 6. Create & activate a Death by AI round
        MvcResult roundRes = mockMvc.perform(post("/api/host/rounds")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Death by AI: Koelkast Opstand",
                                  "category": "DISCORD_GAME",
                                  "description": "Overleef de AI-koelkasten!",
                                  "builtInType": "DEATH_BY_AI",
                                  "scenarioPrompt": "De koelkasten hebben de deur geblokkeerd.",
                                  "status": "UPCOMING",
                                  "sortOrder": 10
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID deathRoundId = UUID.fromString(objectMapper.readTree(roundRes.getResponse().getContentAsString())
                .get("id").asString());

        // Submitting to UPCOMING round fails with 400
        mockMvc.perform(post("/api/player/rounds/" + deathRoundId + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bramToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content": "Ik trek de stekker eruit"}
                                """))
                .andExpect(status().isBadRequest());

        // Activate Death by AI round
        mockMvc.perform(patch("/api/host/rounds/" + deathRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "ACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Player submits & updates submission before scoring
        MvcResult subRes = mockMvc.perform(post("/api/player/rounds/" + deathRoundId + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bramToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content": "Ik geef ze het verkeerde WiFi-wachtwoord en vlucht via het raam!"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("Ik geef ze het verkeerde WiFi-wachtwoord en vlucht via het raam!"))
                .andReturn();

        UUID submissionId = UUID.fromString(objectMapper.readTree(subRes.getResponse().getContentAsString())
                .get("id").asString());

        // Player dashboard shows rank #1 (35 pts), activeRound, and mySubmission
        mockMvc.perform(get("/api/player/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bramToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rank").value(1))
                .andExpect(jsonPath("$.activeRound.id").value(deathRoundId.toString()))
                .andExpect(jsonPath("$.mySubmission.id").value(submissionId.toString()));

        // Host lists submissions & scores submission (+12 pts -> 35 + 12 = 47)
        mockMvc.perform(get("/api/host/rounds/" + deathRoundId + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("bram"));

        mockMvc.perform(post("/api/host/submissions/" + submissionId + "/score")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pointsAwarded": 12, "hostNote": "Geniaal vluchtplan!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submission.pointsAwarded").value(12))
                .andExpect(jsonPath("$.submission.hostNote").value("Geniaal vluchtplan!"))
                .andExpect(jsonPath("$.user.score").value(47));

        // Re-scoring submission adjusts by delta (15 - 12 = +3 -> 50)
        mockMvc.perform(post("/api/host/submissions/" + submissionId + "/score")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pointsAwarded": 15, "hostNote": "Toch 15 punten waard!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.score").value(50));

        // Player cannot overwrite already-scored submission
        mockMvc.perform(post("/api/player/rounds/" + deathRoundId + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bramToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content": "Poging tot aanpassen na scoren"}
                                """))
                .andExpect(status().isConflict());

        // Public overview shows Bram at #1 with 50 pts and recentActivity without leaking secretMission
        MvcResult overviewRes = mockMvc.perform(get("/api/public/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard[0].username").value("bram"))
                .andExpect(jsonPath("$.leaderboard[0].score").value(50))
                .andExpect(jsonPath("$.activeRound.id").value(deathRoundId.toString()))
                .andExpect(jsonPath("$.recentActivity[0].actionType", not("")))
                .andReturn();

        assertThat(overviewRes.getResponse().getContentAsString())
                .doesNotContain("Win een ronde met precies 1 punt verschil");
    }

    @Test
    void extensibleTypesMetadataJsonAndCustomActivityWorkWithoutSchemaChanges() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        String playerToken = loginAndGetToken("alex", "alex123");

        // 1. Creating a round with omitted optional fields falls back to defaults (CUSTOM, NONE, UPCOMING)
        mockMvc.perform(post("/api/host/rounds")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Vrije Keuze Mini-Game"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("CUSTOM"))
                .andExpect(jsonPath("$.builtInType").value("NONE"))
                .andExpect(jsonPath("$.status").value("UPCOMING"));

        // 2. Creating a round with brand-new future category, builtInType, and configJson succeeds
        MvcResult customRoundRes = mockMvc.perform(post("/api/host/rounds")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Trivia Blitz Finale",
                                  "category": "QUIZ_ARENA",
                                  "builtInType": "TRIVIA_BLITZ",
                                  "status": "ACTIVE",
                                  "configJson": "{\\"secondsPerQuestion\\":15,\\"doublePointsFinal\\":true}",
                                  "sortOrder": 99
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("QUIZ_ARENA"))
                .andExpect(jsonPath("$.builtInType").value("TRIVIA_BLITZ"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.configJson").value("{\"secondsPerQuestion\":15,\"doublePointsFinal\":true}"))
                .andReturn();

        UUID customRoundId = UUID.fromString(objectMapper.readTree(customRoundRes.getResponse().getContentAsString())
                .get("id").asString());

        // 3. Player can submit with optional metadataJson
        mockMvc.perform(post("/api/player/rounds/" + customRoundId + "/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + playerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "Antwoord B: De Eiffeltoren",
                                  "metadataJson": "{\\"responseTimeMs\\":1420,\\"confidence\\":0.95}"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.metadataJson").value("{\"responseTimeMs\":1420,\"confidence\":0.95}"));

        // 4. Player cannot call POST /api/host/activity (403 Forbidden)
        mockMvc.perform(post("/api/host/activity")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + playerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "actionType": "WHEEL_SPIN",
                                  "title": "Illegal Spin"
                                }
                                """))
                .andExpect(status().isForbidden());

        // 5. Host can log a brand-new custom actionType + metadataJson
        mockMvc.perform(post("/api/host/activity")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "actionType": "WHEEL_SPIN",
                                  "title": "Rad van Fortuin gedraaid!",
                                  "detail": "Dubbele punten actief voor de volgende ronde",
                                  "metadataJson": "{\\"multiplier\\":2,\\"wheelSegment\\":\\"DOUBLE_XP\\"}"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.actionType").value("WHEEL_SPIN"))
                .andExpect(jsonPath("$.metadataJson").value("{\"multiplier\":2,\"wheelSegment\":\"DOUBLE_XP\"}"));

        // 6. Re-running seeder never overwrites existing modified user score or active custom round
        var alexBefore = userAccountRepository.findByUsernameIgnoreCase("alex").orElseThrow();
        int originalScore = alexBefore.getScore();
        alexBefore.setScore(999);
        userAccountRepository.save(alexBefore);

        try {
            databaseSeeder.run(new DefaultApplicationArguments());

            var alexAfter = userAccountRepository.findByUsernameIgnoreCase("alex").orElseThrow();
            assertThat(alexAfter.getScore()).isEqualTo(999);

            mockMvc.perform(get("/api/public/overview"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeRound.id").value(customRoundId.toString()))
                    .andExpect(jsonPath("$.recentActivity[0].actionType").value("WHEEL_SPIN"));
        } finally {
            var alexRestore = userAccountRepository.findByUsernameIgnoreCase("alex").orElseThrow();
            alexRestore.setScore(originalScore);
            userAccountRepository.save(alexRestore);
        }
    }

    @Test
    void minigamesLiveViewsHostDeleteResetAndUndoWork() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        String samToken = loginAndGetToken("sam", "sam123");

        var samInitial = userAccountRepository.findByUsernameIgnoreCase("sam").orElseThrow();
        int samOriginalScore = samInitial.getScore();
        UUID originalActiveRoundId = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(com.vicinc.gamedaytmbackend.domain.RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .map(com.vicinc.gamedaytmbackend.domain.GameRound::getId)
                .orElse(null);

        UUID triviaRoundId = null;
        UUID reactionRoundId = null;
        UUID voteRoundId = null;

        try {
            // 1. Unsafe javascript: URL is rejected with 400
            mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Bad XSS Round",
                                      "embedUrl": "javascript:alert(1)"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            // 2. Create temporary player, reset password via POST /players/{id}/reset-password (newPassword), verify login
            MvcResult tempUserRes = mockMvc.perform(post("/api/host/players")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "tempplayer",
                                      "displayName": "Temp Player",
                                      "password": "init123"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            UUID tempId = UUID.fromString(objectMapper.readTree(tempUserRes.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(post("/api/host/players/" + tempId + "/reset-password")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"newPassword": "reset456"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("tempplayer"));

            // Unknown user password reset -> 404
            mockMvc.perform(post("/api/host/players/" + UUID.randomUUID() + "/reset-password")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"newPassword": "reset456"}
                                    """))
                    .andExpect(status().isNotFound());

            String tempToken = loginAndGetToken("tempplayer", "reset456");

            // 3. Create TRIVIA_DUEL round with secret correctAnswer in configJson & timer
            MvcResult triviaRes = mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Trivia Duel Ronde",
                                      "category": "WEB_MINIGAME",
                                      "mode": "TRIVIA_DUEL",
                                      "status": "ACTIVE",
                                      "durationSeconds": 120,
                                      "configJson": "{\\"question\\":\\"Hoofdstad van Nederland?\\",\\"options\\":[\\"Rotterdam\\",\\"Amsterdam\\"],\\"correctAnswer\\":\\"Amsterdam\\",\\"pointsPerCorrect\\":15}"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.mode").value("TRIVIA_DUEL"))
                    .andExpect(jsonPath("$.autoScoringEnabled").value(true))
                    .andExpect(jsonPath("$.remainingSeconds").isNumber())
                    .andReturn();
            triviaRoundId = UUID.fromString(objectMapper.readTree(triviaRes.getResponse().getContentAsString()).get("id").asString());

            // Public live & player endpoints must strip correctAnswer while ACTIVE, while host live keeps it
            MvcResult publicLiveBefore = mockMvc.perform(get("/api/public/rounds/" + triviaRoundId + "/live"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.round.id").value(triviaRoundId.toString()))
                    .andReturn();
            assertThat(publicLiveBefore.getResponse().getContentAsString()).doesNotContain("correctAnswer");
            assertThat(publicLiveBefore.getResponse().getContentAsString()).doesNotContain("secretMission");

            MvcResult hostLiveTrivia = mockMvc.perform(get("/api/host/rounds/" + triviaRoundId + "/live")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andReturn();
            assertThat(hostLiveTrivia.getResponse().getContentAsString()).contains("correctAnswer");

            // Temp player submits correct trivia answer -> auto-awarded 15 pts
            mockMvc.perform(post("/api/player/rounds/" + triviaRoundId + "/action")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"actionType": "TRIVIA_ANSWER", "answer": "Amsterdam"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.autoAwarded").value(true))
                    .andExpect(jsonPath("$.awardedPoints").value(15))
                    .andExpect(jsonPath("$.roundScore.points").value(15));

            // 4. Create REACTION_SCORE round -> players submit ms -> host applies suggested scores
            MvcResult reactionRes = mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Reaction Speed Test",
                                      "category": "WEB_MINIGAME",
                                      "mode": "REACTION_SCORE",
                                      "status": "ACTIVE",
                                      "autoScoringEnabled": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            reactionRoundId = UUID.fromString(objectMapper.readTree(reactionRes.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(post("/api/player/rounds/" + reactionRoundId + "/action")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"actionType": "REACTION_SCORE", "reactionTimeMs": 215}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.roundScore.suggestedPoints").value(25));

            mockMvc.perform(post("/api/player/rounds/" + reactionRoundId + "/action")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + samToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"actionType": "REACTION_SCORE", "reactionTimeMs": 340}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.roundScore.suggestedPoints").value(18));

            mockMvc.perform(post("/api/host/rounds/" + reactionRoundId + "/apply-suggested")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].username").value("tempplayer"))
                    .andExpect(jsonPath("$[0].points").value(25))
                    .andExpect(jsonPath("$[1].username").value("sam"))
                    .andExpect(jsonPath("$[1].points").value(18));

            // 5. HOT_TAKE_VOTE with anti-double-voting and anti-self-vote
            MvcResult voteRoundRes = mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Hot Take Finale",
                                      "category": "WEB_MINIGAME",
                                      "mode": "HOT_TAKE_VOTE",
                                      "status": "ACTIVE"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            voteRoundId = UUID.fromString(objectMapper.readTree(voteRoundRes.getResponse().getContentAsString()).get("id").asString());

            UUID samId = samInitial.getId();

            // Self-vote blocked (400)
            mockMvc.perform(post("/api/player/rounds/" + voteRoundId + "/vote")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + samToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"targetUserId\":\"" + samId + "\"}"))
                    .andExpect(status().isBadRequest());

            // Valid vote by tempplayer for Sam
            mockMvc.perform(post("/api/player/rounds/" + voteRoundId + "/vote")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"targetUserId\":\"" + samId + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.voteSummary[0].votes").value(1));

            // Double vote by tempplayer blocked (409)
            mockMvc.perform(post("/api/player/rounds/" + voteRoundId + "/vote")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"targetUserId\":\"" + samId + "\"}"))
                    .andExpect(status().isConflict());

            // 6. Stream view & active live view return 200 without auth and never leak secrets
            MvcResult streamRes = mockMvc.perform(get("/api/public/stream"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeRound.id").value(voteRoundId.toString()))
                    .andExpect(jsonPath("$.topLeaderboard").isArray())
                    .andExpect(jsonPath("$.highlights").isArray())
                    .andReturn();
            assertThat(streamRes.getResponse().getContentAsString()).doesNotContain("secretMission");
            assertThat(streamRes.getResponse().getContentAsString()).doesNotContain("passwordHash");

            mockMvc.perform(get("/api/public/rounds/active/live"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalVotes").value(1));

            // 7. Bulk scores & Undo last host mutation
            UUID noahId = userAccountRepository.findByUsernameIgnoreCase("noah").orElseThrow().getId();
            int noahBefore = userAccountRepository.findById(noahId).orElseThrow().getScore();

            mockMvc.perform(post("/api/host/rounds/" + voteRoundId + "/bulk-scores")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "scores": [
                                        {"userId": "%s", "points": 10, "note": "Goede argumentatie"}
                                      ],
                                      "reason": "Hot Take bonus"
                                    }
                                    """.formatted(noahId)))
                    .andExpect(status().isOk());

            assertThat(userAccountRepository.findById(noahId).orElseThrow().getScore()).isEqualTo(noahBefore + 10);

            mockMvc.perform(post("/api/host/undo-last")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activityLog.actionType").value("UNDO_ACTION"));

            assertThat(userAccountRepository.findById(noahId).orElseThrow().getScore()).isEqualTo(noahBefore);

            // 8. Delete tempplayer AFTER they created submissions, scores, and votes (verifies FK-safe cleanup)
            mockMvc.perform(delete("/api/host/players/" + tempId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("tempplayer"));

            assertThat(userAccountRepository.findById(tempId)).isEmpty();
        } finally {
            // Restore Sam's score and original active round for test-order independence
            var samRestore = userAccountRepository.findByUsernameIgnoreCase("sam").orElseThrow();
            samRestore.setScore(samOriginalScore);
            userAccountRepository.save(samRestore);

            for (UUID createdRoundId : new UUID[]{triviaRoundId, reactionRoundId, voteRoundId}) {
                if (createdRoundId != null) {
                    mockMvc.perform(delete("/api/host/rounds/" + createdRoundId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
                }
            }
            if (originalActiveRoundId != null) {
                mockMvc.perform(patch("/api/host/rounds/" + originalActiveRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"));
            }
        }
    }

    @Test
    void publicGameEndpointReactionTestScoreMultiplierAndProgressWork() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        String alexToken = loginAndGetToken("alex", "alex123");
        UUID alexId = userAccountRepository.findByUsernameIgnoreCase("alex").orElseThrow().getId();

        UUID originalActiveRoundId = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(com.vicinc.gamedaytmbackend.domain.RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .map(com.vicinc.gamedaytmbackend.domain.GameRound::getId)
                .orElse(null);

        UUID reactionTestRoundId = null;

        try {
            // 1. Create a REACTION_TEST round with scoreMultiplier=2 and explicit rules
            MvcResult created = mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Dubbele Reactie Test",
                                      "category": "WEB_MINIGAME",
                                      "mode": "REACTION_TEST",
                                      "rules": "Klik zodra het scherm groen wordt! Dubbele punten actief.",
                                      "scoreMultiplier": 2,
                                      "status": "ACTIVE"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.mode").value("REACTION_TEST"))
                    .andExpect(jsonPath("$.scoreMultiplier").value(2))
                    .andExpect(jsonPath("$.rules").value("Klik zodra het scherm groen wordt! Dubbele punten actief."))
                    .andExpect(jsonPath("$.autoScoringEnabled").value(true))
                    .andReturn();
            reactionTestRoundId = UUID.fromString(objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asString());

            // 2. Player sends REACTION_TEST action using frontend alias "reactionMs" -> suggested 25 * 2 = 50
            mockMvc.perform(post("/api/player/rounds/" + reactionTestRoundId + "/action")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + alexToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"actionType": "REACTION_TEST", "reactionMs": 190}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.actionType").value("REACTION_TEST"))
                    .andExpect(jsonPath("$.roundScore.suggestedPoints").value(50));

            // 3. GET /api/public/game returns active round, leaderboard with id+userId, completedUserIds, no secrets
            MvcResult gameRes = mockMvc.perform(get("/api/public/game"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasActiveRound").value(true))
                    .andExpect(jsonPath("$.round.id").value(reactionTestRoundId.toString()))
                    .andExpect(jsonPath("$.activeRound.scoreMultiplier").value(2))
                    .andExpect(jsonPath("$.completedUserIds", hasItem(alexId.toString())))
                    .andExpect(jsonPath("$.participatedCount").value(greaterThanOrEqualTo(1)))
                    .andExpect(jsonPath("$.leaderboard[0].userId").isNotEmpty())
                    .andReturn();
            assertThat(gameRes.getResponse().getContentAsString()).doesNotContain("secretMission");

            // 4. GET /api/public/game?roundId=... also works cleanly
            mockMvc.perform(get("/api/public/game?roundId=" + reactionTestRoundId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.round.id").value(reactionTestRoundId.toString()));

            // 5. Finish the active round -> GET /api/public/game & /api/public/rounds/active/live return 200 with NO_ACTIVE_ROUND
            mockMvc.perform(patch("/api/host/rounds/" + reactionTestRoundId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "FINISHED", "autoScoringEnabled": false}
                                    """))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/public/game"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasActiveRound").value(false))
                    .andExpect(jsonPath("$.status").value("NO_ACTIVE_ROUND"))
                    .andExpect(jsonPath("$.leaderboard", hasSize(greaterThanOrEqualTo(5))));

            mockMvc.perform(get("/api/public/rounds/active/live"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasActiveRound").value(false))
                    .andExpect(jsonPath("$.status").value("NO_ACTIVE_ROUND"));
        } finally {
            if (reactionTestRoundId != null) {
                mockMvc.perform(delete("/api/host/rounds/" + reactionTestRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
            if (originalActiveRoundId != null) {
                mockMvc.perform(patch("/api/host/rounds/" + originalActiveRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"));
            }
        }
    }

    @Test
    void publicStatsStreamHeartbeatsAndHostDashboardWork() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        UUID alexId = userAccountRepository.findByUsernameIgnoreCase("alex").orElseThrow().getId();
        UUID hostId = userAccountRepository.findByUsernameIgnoreCase("host").orElseThrow().getId();
        UUID replayId = null;

        try {
            // 1. Public leaderboard supports ?limit and exposes playerNumber without leaking HOST or secrets
            MvcResult limitedRes = mockMvc.perform(get("/api/public/leaderboard?limit=3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)))
                    .andExpect(jsonPath("$[0].playerNumber").isNumber())
                    .andExpect(jsonPath("$[*].username", not(hasItem("host"))))
                    .andReturn();
            assertThat(limitedRes.getResponse().getContentAsString()).doesNotContain("secretMission");

            // 2. Public player stats returns progression + roundHistory without leaking email or secretMission
            MvcResult statsRes = mockMvc.perform(get("/api/public/players/" + alexId + "/stats"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.userId").value(alexId.toString()))
                    .andExpect(jsonPath("$.playerNumber").isNumber())
                    .andExpect(jsonPath("$.rank").isNumber())
                    .andExpect(jsonPath("$.scoreProgression").isArray())
                    .andExpect(jsonPath("$.roundHistory").isArray())
                    .andReturn();
            String statsBody = statsRes.getResponse().getContentAsString();
            assertThat(statsBody).doesNotContain("secretMission");
            assertThat(statsBody).doesNotContain("passwordHash");
            assertThat(statsBody).doesNotContain("activationToken");

            // Host is excluded from public player stats
            mockMvc.perform(get("/api/public/players/" + hostId + "/stats"))
                    .andExpect(status().isNotFound());

            // 3. Stream configuration defaults + anonymous viewer heartbeat + replay creation
            mockMvc.perform(get("/api/public/stream"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.youtubeUrl").value(containsString("UCpWJZw_9IhkxYit9y1lpvHQ")))
                    .andExpect(jsonPath("$.twitchUrl").value(containsString("vicsoffyt")))
                    .andExpect(jsonPath("$.streamMode").value("OFFLINE_REPLAY"))
                    .andExpect(jsonPath("$.isLive").value(false));

            String s1 = "viewer-" + UUID.randomUUID();
            String s2 = "viewer-" + UUID.randomUUID();
            mockMvc.perform(post("/api/public/stream/heartbeat")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"viewerSessionId\":\"" + s1 + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.viewerSessionId").value(s1))
                    .andExpect(jsonPath("$.activeViewerCount").value(greaterThanOrEqualTo(1)));

            mockMvc.perform(post("/api/public/stream/heartbeat")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"viewerSessionId\":\"" + s2 + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeViewerCount").value(greaterThanOrEqualTo(2)));

            MvcResult replayRes = mockMvc.perform(post("/api/host/stream/replays")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Weekend Finale Replay",
                                      "platform": "YOUTUBE",
                                      "videoUrl": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                                      "durationSeconds": 5400,
                                      "isLatest": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.isLatest").value(true))
                    .andReturn();
            replayId = UUID.fromString(objectMapper.readTree(replayRes.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(patch("/api/host/stream")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "mode": "LIVE_BOTH",
                                      "streamTitle": "GameDay Finale Live!",
                                      "viewerBoost": 10
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isLive").value(true))
                    .andExpect(jsonPath("$.mode").value("LIVE_BOTH"))
                    .andExpect(jsonPath("$.viewerBoost").value(10));

            mockMvc.perform(get("/api/public/stream"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isLive").value(true))
                    .andExpect(jsonPath("$.streamMode").value("LIVE_BOTH"))
                    .andExpect(jsonPath("$.displayViewerCount").value(greaterThanOrEqualTo(12)))
                    .andExpect(jsonPath("$.latestStream.id").value(replayId.toString()))
                    .andExpect(jsonPath("$.pastStreams", hasSize(greaterThanOrEqualTo(1))));

            // 4. HOST can access their own /api/player/me dashboard and toggle secretMissionHidden
            mockMvc.perform(get("/api/player/me")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.role").value("HOST"))
                    .andExpect(jsonPath("$.leaderboard[*].username", not(hasItem("host"))));

            mockMvc.perform(patch("/api/player/me/secret-mission-visibility")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"hidden\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.secretMissionHidden").value(true));
        } finally {
            mockMvc.perform(patch("/api/player/me/secret-mission-visibility")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"hidden\":false}"));
            mockMvc.perform(patch("/api/host/stream")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"mode\":\"OFFLINE_REPLAY\",\"viewerBoost\":0}"));
            if (replayId != null) {
                mockMvc.perform(delete("/api/host/stream/replays/" + replayId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
        }
    }

    @Test
    void templatesSmartPickPastGamesDurationAndCloneWork() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        UUID alexId = userAccountRepository.findByUsernameIgnoreCase("alex").orElseThrow().getId();
        UUID samId = userAccountRepository.findByUsernameIgnoreCase("sam").orElseThrow().getId();
        int alexBefore = userAccountRepository.findById(alexId).orElseThrow().getScore();

        UUID originalActiveRoundId = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(com.vicinc.gamedaytmbackend.domain.RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .map(com.vicinc.gamedaytmbackend.domain.GameRound::getId)
                .orElse(null);

        UUID templateId = null;
        UUID savedTemplateId = null;
        UUID startedRoundId = null;
        UUID clonedRoundId = null;

        try {
            // 1. Starter templates are seeded; host can create & update a template
            mockMvc.perform(get("/api/host/templates")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(6))));

            MvcResult tplRes = mockMvc.perform(post("/api/host/templates")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Skribbl Blitz",
                                      "category": "CUSTOM_GAME",
                                      "builtInType": "EMBED_URL",
                                      "gameUrl": "https://skribbl.io",
                                      "defaultDurationSeconds": 180,
                                      "pointsDistributionJson": "{\\"1st\\":25,\\"2nd\\":15}",
                                      "tags": "drawing,party,fast"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title").value("Skribbl Blitz"))
                    .andReturn();
            templateId = UUID.fromString(objectMapper.readTree(tplRes.getResponse().getContentAsString()).get("id").asString());

            // 2. Smart pick players never returns HOST and respects count
            mockMvc.perform(post("/api/host/smart-pick-players")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"count\":2,\"prioritizeLessPlayed\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.selectedPlayers", hasSize(2)))
                    .andExpect(jsonPath("$.selectedPlayerIds", hasSize(2)))
                    .andExpect(jsonPath("$.selectedPlayers[*].role", not(hasItem("HOST"))));

            // 3. Start round from template with lobbyUrl, roomCode, and assigned playerIds
            MvcResult startedRes = mockMvc.perform(post("/api/host/templates/" + templateId + "/start")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "lobbyUrl": "https://skribbl.io/?room123",
                                      "roomCode": "ROOM123",
                                      "playerIds": ["%s", "%s"]
                                    }
                                    """.formatted(alexId, samId)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.lobbyUrl").value("https://skribbl.io/?room123"))
                    .andExpect(jsonPath("$.roomCode").value("ROOM123"))
                    .andExpect(jsonPath("$.assignedPlayerIds", hasSize(2)))
                    .andExpect(jsonPath("$.startedAt").isNotEmpty())
                    .andReturn();
            startedRoundId = UUID.fromString(objectMapper.readTree(startedRes.getResponse().getContentAsString()).get("id").asString());

            // Award points to Alex in that round, then finish it -> tracks duration & MVP
            mockMvc.perform(post("/api/host/rounds/" + startedRoundId + "/scores")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"userId": "%s", "points": 25, "note": "Beste tekenaar"}
                                    """.formatted(alexId)))
                    .andExpect(status().isOk());

            mockMvc.perform(patch("/api/host/rounds/" + startedRoundId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"FINISHED\",\"autoScoringEnabled\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.finishedAt").isNotEmpty())
                    .andExpect(jsonPath("$.durationSeconds").isNumber());

            mockMvc.perform(get("/api/host/rounds/past")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].round.id").value(startedRoundId.toString()))
                    .andExpect(jsonPath("$[0].roundMvp.userId").value(alexId.toString()))
                    .andExpect(jsonPath("$[0].roundMvp.points").value(25));

            // 4. Save round as template does NOT copy roomCode/lobbyUrl/players
            MvcResult savedTplRes = mockMvc.perform(post("/api/host/rounds/" + startedRoundId + "/save-as-template")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title").value("Skribbl Blitz"))
                    .andReturn();
            String savedTplBody = savedTplRes.getResponse().getContentAsString();
            assertThat(savedTplBody).doesNotContain("ROOM123");
            savedTemplateId = UUID.fromString(objectMapper.readTree(savedTplBody).get("id").asString());

            // 5. Smart pick game avoids recently played title unless themeMode is set
            mockMvc.perform(post("/api/host/rounds/smart-pick-game")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"excludeLastN\":3}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.historyAvoided").value(true))
                    .andExpect(jsonPath("$.selectedTemplate.title").value(not("Skribbl Blitz")));

            mockMvc.perform(post("/api/host/rounds/smart-pick-game")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"themeMode\":\"drawing\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.themeModeActive").value(true))
                    .andExpect(jsonPath("$.selectedTemplate.title").value("Skribbl Blitz"));

            // 6. Clone round creates a fresh round with optional overrides
            MvcResult cloneRes = mockMvc.perform(post("/api/host/rounds/" + startedRoundId + "/clone")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Skribbl Blitz Rematch\",\"roomCode\":\"REMATCH1\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title").value("Skribbl Blitz Rematch"))
                    .andExpect(jsonPath("$.roomCode").value("REMATCH1"))
                    .andReturn();
            clonedRoundId = UUID.fromString(objectMapper.readTree(cloneRes.getResponse().getContentAsString()).get("id").asString());
        } finally {
            var alexRestore = userAccountRepository.findById(alexId).orElseThrow();
            alexRestore.setScore(alexBefore);
            userAccountRepository.save(alexRestore);

            for (UUID rId : new UUID[]{clonedRoundId, startedRoundId}) {
                if (rId != null) {
                    mockMvc.perform(delete("/api/host/rounds/" + rId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
                }
            }
            for (UUID tId : new UUID[]{savedTemplateId, templateId}) {
                if (tId != null) {
                    mockMvc.perform(delete("/api/host/templates/" + tId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
                }
            }
            if (originalActiveRoundId != null) {
                mockMvc.perform(patch("/api/host/rounds/" + originalActiveRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"));
            }
        }
    }

    @Test
    void inviteActivationTermsNameChangeApprovalAndSettingsWork() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        UUID invitedUserId = null;

        try {
            // 1. Host invites a player via email/link -> pendingActivation=true, cannot login yet
            MvcResult inviteRes = mockMvc.perform(post("/api/host/players/invite")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "eva_test",
                                      "displayName": "Eva",
                                      "email": "eva@example.com",
                                      "allowNameChange": false
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.user.pendingActivation").value(true))
                    .andExpect(jsonPath("$.activationToken").isNotEmpty())
                    .andExpect(jsonPath("$.activationUrl").value(containsString("/activate?token=")))
                    .andReturn();

            JsonNode inviteJson = objectMapper.readTree(inviteRes.getResponse().getContentAsString());
            invitedUserId = UUID.fromString(inviteJson.get("user").get("id").asString());
            String activationToken = inviteJson.get("activationToken").asString();

            // Inspect token before activation
            mockMvc.perform(get("/api/auth/activate?token=" + activationToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valid").value(true))
                    .andExpect(jsonPath("$.username").value("eva_test"))
                    .andExpect(jsonPath("$.playerNumber").isNumber());

            // Activation without acceptedTerms=true fails with 400
            mockMvc.perform(post("/api/auth/activate")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "token": "%s",
                                      "displayName": "Eva Nieuw",
                                      "password": "evaPassword123",
                                      "acceptedTerms": false
                                    }
                                    """.formatted(activationToken)))
                    .andExpect(status().isBadRequest());

            // Activation with acceptedTerms=true returns valid 24h JWT + activates account
            MvcResult actRes = mockMvc.perform(post("/api/auth/activate")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "token": "%s",
                                      "displayName": "Eva Pro",
                                      "password": "evaPassword123",
                                      "age": 23,
                                      "bio": "Altijd klaar voor Trivia",
                                      "acceptedTerms": true
                                    }
                                    """.formatted(activationToken)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token").isNotEmpty())
                    .andExpect(jsonPath("$.user.displayName").value("Eva Pro"))
                    .andExpect(jsonPath("$.user.acceptedTerms").value(true))
                    .andReturn();

            String evaToken = objectMapper.readTree(actRes.getResponse().getContentAsString()).get("token").asString();

            // 2. Player edits profile fields via /api/settings/profile
            mockMvc.perform(patch("/api/settings/profile")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + evaToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "age": 24,
                                      "bio": "Minecraft en Quiz fan",
                                      "socialLinks": {"twitch": "https://twitch.tv/evapro", "discord": "evapro#1234"},
                                      "gamePreferences": {"favoriteGames": ["Minecraft", "Trivia"], "experience": "Pro"}
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.age").value(24))
                    .andExpect(jsonPath("$.socialLinks.twitch").value("https://twitch.tv/evapro"));

            // Reflected on public player stats (without leaking email)
            MvcResult evaStats = mockMvc.perform(get("/api/public/players/" + invitedUserId + "/stats"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.age").value(24))
                    .andExpect(jsonPath("$.bio").value("Minecraft en Quiz fan"))
                    .andExpect(jsonPath("$.socialLinks.twitch").value("https://twitch.tv/evapro"))
                    .andReturn();
            assertThat(evaStats.getResponse().getContentAsString()).doesNotContain("eva@example.com");

            // 3. Name change blocked (403) when allowNameChange=false
            mockMvc.perform(post("/api/settings/name-change-request")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + evaToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"requestedDisplayName\":\"Eva X\",\"reason\":\"Wil nieuwe naam\"}"))
                    .andExpect(status().isForbidden());

            // Host enables allowNameChange=true -> Player submits -> Host approves
            mockMvc.perform(patch("/api/host/players/" + invitedUserId + "/settings")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"allowNameChange\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.allowNameChange").value(true));

            MvcResult reqRes = mockMvc.perform(post("/api/settings/name-change-request")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + evaToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"requestedDisplayName\":\"Eva X\",\"reason\":\"Show naam\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andReturn();
            UUID nameReqId = UUID.fromString(objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(get("/api/host/name-change-requests?status=PENDING")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItem(nameReqId.toString())));

            mockMvc.perform(post("/api/host/name-change-requests/" + nameReqId + "/approve")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"hostNote\":\"Akkoord!\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("APPROVED"));

            assertThat(userAccountRepository.findById(invitedUserId).orElseThrow().getDisplayName()).isEqualTo("Eva X");

            // 4. Player password change validates currentPassword
            mockMvc.perform(post("/api/settings/password")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + evaToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"wrongPass\",\"newPassword\":\"newPass123\"}"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(post("/api/settings/password")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + evaToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"evaPassword123\",\"newPassword\":\"newPass123\"}"))
                    .andExpect(status().isOk());

            loginAndGetToken("eva_test", "newPass123");

            // 5. Clear personal data wipes personal fields & picks random nickname
            mockMvc.perform(post("/api/settings/clear-personal-data")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + evaToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.profile.age").isEmpty())
                    .andExpect(jsonPath("$.profile.bio").isEmpty())
                    .andExpect(jsonPath("$.profile.email").isEmpty())
                    .andExpect(jsonPath("$.profile.user.displayName").value(not("Eva X")));

            // 6. Last HOST cannot delete own account (409)
            mockMvc.perform(delete("/api/settings/account")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isConflict());

            // 7. Player can delete own account -> token immediately unusable
            mockMvc.perform(delete("/api/settings/account")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + evaToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/settings/me")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + evaToken))
                    .andExpect(status().isUnauthorized());

            assertThat(userAccountRepository.findById(invitedUserId)).isEmpty();
            invitedUserId = null;
        } finally {
            if (invitedUserId != null && userAccountRepository.existsById(invitedUserId)) {
                mockMvc.perform(delete("/api/host/players/" + invitedUserId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
        }
    }

    @Test
    void startingPointsSecretMissionPointsAndHostAliasesWork() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        UUID alexId = userAccountRepository.findByUsernameIgnoreCase("alex").orElseThrow().getId();
        int alexBefore = userAccountRepository.findById(alexId).orElseThrow().getScore();

        UUID invitedWithStartPointsId = null;
        UUID createdDirectWithStartPointsId = null;
        UUID createdRoundId = null;

        try {
            // 1. Invite player with startingPoints=5 preserves 5 before & after activation (even if activate sends score:0)
            MvcResult inviteRes = mockMvc.perform(post("/api/host/players/invite")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "bram_start",
                                      "displayName": "Bram Start",
                                      "email": "bram@gameday.test",
                                      "startingPoints": 5,
                                      "allowNameChange": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.user.score").value(5))
                    .andReturn();
            JsonNode inviteJson = objectMapper.readTree(inviteRes.getResponse().getContentAsString());
            invitedWithStartPointsId = UUID.fromString(inviteJson.get("user").get("id").asString());
            String activationToken = inviteJson.get("activationToken").asString();

            mockMvc.perform(get("/api/auth/activate")
                            .param("token", activationToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(5));

            MvcResult activateRes = mockMvc.perform(post("/api/auth/activate")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "token": "%s",
                                      "displayName": "Bram Geactiveerd",
                                      "password": "bramPassword123",
                                      "acceptedTerms": true,
                                      "score": 0
                                    }
                                    """.formatted(activationToken)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(5))
                    .andReturn();
            String bramToken = objectMapper.readTree(activateRes.getResponse().getContentAsString()).get("token").asString();

            // 2. Direct player creation with initialScore=5 keeps 5 points
            MvcResult directRes = mockMvc.perform(post("/api/host/players")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "nina_start",
                                      "displayName": "Nina Start",
                                      "password": "ninaPassword123",
                                      "initialScore": 5
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.score").value(5))
                    .andReturn();
            createdDirectWithStartPointsId = UUID.fromString(objectMapper.readTree(directRes.getResponse().getContentAsString()).get("id").asString());

            // 3. Complete secret mission awards bonus points and writes ActivityLog
            mockMvc.perform(post("/api/host/players/" + invitedWithStartPointsId + "/secret-mission/complete")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"pointsDelta\":12,\"reason\":\"Opdracht live gehaald!\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(17))
                    .andExpect(jsonPath("$.user.secretMissionStatus").value("COMPLETED"))
                    .andExpect(jsonPath("$.activityLog.pointsDelta").value(12));

            mockMvc.perform(patch("/api/host/players/" + invitedWithStartPointsId + "/secret-mission")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"COMPLETED\",\"pointsDelta\":3}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(20));

            // 4. GET /api/host/activities returns recent logs instead of 404
            mockMvc.perform(get("/api/host/activities")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .param("limit", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));

            // 5. GET /api/host/name-requests & POST /approve alias work
            MvcResult reqRes = mockMvc.perform(post("/api/settings/name-change-request")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + bramToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"requestedDisplayName\":\"Bram Kampioen\"}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            UUID nameReqId = UUID.fromString(objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(get("/api/host/name-requests")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .param("status", "PENDING"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id=='" + nameReqId + "')]").isNotEmpty());

            mockMvc.perform(post("/api/host/name-requests/" + nameReqId + "/approve")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("APPROVED"));

            // 6. POST /api/host/rounds/{roundId}/points awards absolute and delta points in a round
            MvcResult roundRes = mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Round Points Test",
                                      "category": "CUSTOM",
                                      "status": "UPCOMING"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            createdRoundId = UUID.fromString(objectMapper.readTree(roundRes.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(post("/api/host/rounds/" + createdRoundId + "/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"userId\":\"" + alexId + "\",\"points\":10,\"reason\":\"Ronde punten test\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.userId=='" + alexId + "')].points", hasItem(10)));

            mockMvc.perform(post("/api/host/rounds/" + createdRoundId + "/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"playerId\":\"" + alexId + "\",\"delta\":5,\"reason\":\"Bonus ronde punten\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.userId=='" + alexId + "')].points", hasItem(15)));

            assertThat(userAccountRepository.findById(alexId).orElseThrow().getScore()).isEqualTo(alexBefore + 15);
        } finally {
            var alexRestore = userAccountRepository.findById(alexId).orElseThrow();
            alexRestore.setScore(alexBefore);
            userAccountRepository.save(alexRestore);

            if (createdRoundId != null) {
                mockMvc.perform(delete("/api/host/rounds/" + createdRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
            for (UUID uid : new UUID[]{invitedWithStartPointsId, createdDirectWithStartPointsId}) {
                if (uid != null && userAccountRepository.existsById(uid)) {
                    mockMvc.perform(delete("/api/host/players/" + uid)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
                }
            }
        }
    }

    @Test
    void pointsStaySynchronizedAcrossHostOverviewStreamStatsAndPlayerDashboard() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        UUID originalActiveRoundId = gameRoundRepository
                .findByStatusOrderBySortOrderAscCreatedAtAsc(com.vicinc.gamedaytmbackend.domain.RoundStatus.ACTIVE.name())
                .stream()
                .findFirst()
                .map(com.vicinc.gamedaytmbackend.domain.GameRound::getId)
                .orElse(null);

        UUID syncPlayerId = null;
        UUID syncRoundId = null;

        try {
            // Create a dedicated active player starting with 5 points
            MvcResult createRes = mockMvc.perform(post("/api/host/players")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "sync_speler",
                                      "displayName": "Sync Speler",
                                      "password": "syncPassword123",
                                      "startingPoints": 5
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.score").value(5))
                    .andExpect(jsonPath("$.totalScore").value(5))
                    .andExpect(jsonPath("$.points").value(5))
                    .andReturn();
            syncPlayerId = UUID.fromString(objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asString());
            String syncToken = loginAndGetToken("sync_speler", "syncPassword123");

            // 1. Loose points via alias payload (playerId + points, omitted reason): 5 + 10 = 15
            mockMvc.perform(post("/api/host/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"playerId": "%s", "points": 10}
                                    """.formatted(syncPlayerId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(15))
                    .andExpect(jsonPath("$.user.totalScore").value(15));

            // 2. Powerup points: 15 + 7 = 22
            mockMvc.perform(post("/api/host/powerups")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"userId": "%s", "powerupName": "Turbo Boost", "points": 7}
                                    """.formatted(syncPlayerId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(22));

            // 3. Create ACTIVE round & award round points: +18 -> 40 total, 18 in round
            MvcResult roundRes = mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Sync Finale Ronde",
                                      "category": "CUSTOM",
                                      "status": "ACTIVE"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            syncRoundId = UUID.fromString(objectMapper.readTree(roundRes.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(post("/api/host/rounds/" + syncRoundId + "/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"userId": "%s", "points": 18, "reason": "Ronde winnaar"}
                                    """.formatted(syncPlayerId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].userId").value(syncPlayerId.toString()))
                    .andExpect(jsonPath("$[0].points").value(18))
                    .andExpect(jsonPath("$[0].playerTotalScore").value(40));

            // Verify EVERY view returns the exact same live score = 40 & activeRoundPoints = 18
            mockMvc.perform(get("/api/host/players?role=PLAYER")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id=='" + syncPlayerId + "')].score", hasItem(40)))
                    .andExpect(jsonPath("$[?(@.id=='" + syncPlayerId + "')].totalScore", hasItem(40)));

            mockMvc.perform(get("/api/public/overview"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.leaderboard[?(@.userId=='" + syncPlayerId + "')].score", hasItem(40)))
                    .andExpect(jsonPath("$.leaderboard[?(@.userId=='" + syncPlayerId + "')].totalScore", hasItem(40)))
                    .andExpect(jsonPath("$.leaderboard[?(@.userId=='" + syncPlayerId + "')].points", hasItem(40)))
                    .andExpect(jsonPath("$.leaderboard[?(@.userId=='" + syncPlayerId + "')].activeRoundPoints", hasItem(18)))
                    .andExpect(jsonPath("$.activeRoundStandings[?(@.userId=='" + syncPlayerId + "')].points", hasItem(18)))
                    .andExpect(jsonPath("$.activeRoundStandings[?(@.userId=='" + syncPlayerId + "')].playerTotalScore", hasItem(40)));

            mockMvc.perform(get("/api/public/leaderboard"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.userId=='" + syncPlayerId + "')].score", hasItem(40)))
                    .andExpect(jsonPath("$[?(@.userId=='" + syncPlayerId + "')].totalScore", hasItem(40)));

            mockMvc.perform(get("/api/public/stream"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.topLeaderboard[?(@.userId=='" + syncPlayerId + "')].score", hasItem(40)))
                    .andExpect(jsonPath("$.leaderboard[?(@.userId=='" + syncPlayerId + "')].score", hasItem(40)))
                    .andExpect(jsonPath("$.leaderboard[?(@.userId=='" + syncPlayerId + "')].totalScore", hasItem(40)))
                    .andExpect(jsonPath("$.recentActivity").isArray());

            mockMvc.perform(get("/api/public/players/" + syncPlayerId + "/stats"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(40))
                    .andExpect(jsonPath("$.totalScore").value(40))
                    .andExpect(jsonPath("$.points").value(40))
                    .andExpect(jsonPath("$.scoreProgression[-1].cumulativeScore").value(40));

            mockMvc.perform(get("/api/player/me")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + syncToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(40))
                    .andExpect(jsonPath("$.totalScore").value(40))
                    .andExpect(jsonPath("$.user.score").value(40))
                    .andExpect(jsonPath("$.user.totalScore").value(40))
                    .andExpect(jsonPath("$.myRoundScore.points").value(18))
                    .andExpect(jsonPath("$.leaderboard[?(@.userId=='" + syncPlayerId + "')].score", hasItem(40)));

            // 4. Undo last round point mutation -> both UserAccount.score (40->22) and RoundScore.points (18->0) revert together!
            mockMvc.perform(post("/api/host/undo-last")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(22));

            mockMvc.perform(get("/api/public/overview"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.leaderboard[?(@.userId=='" + syncPlayerId + "')].score", hasItem(22)))
                    .andExpect(jsonPath("$.activeRoundStandings[?(@.userId=='" + syncPlayerId + "')].points", hasItem(0)));

            mockMvc.perform(get("/api/player/me")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + syncToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(22))
                    .andExpect(jsonPath("$.myRoundScore.points").value(0));
        } finally {
            if (syncRoundId != null) {
                mockMvc.perform(delete("/api/host/rounds/" + syncRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
            if (syncPlayerId != null && userAccountRepository.existsById(syncPlayerId)) {
                mockMvc.perform(delete("/api/host/players/" + syncPlayerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
            if (originalActiveRoundId != null) {
                mockMvc.perform(patch("/api/host/rounds/" + originalActiveRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"));
            }
        }
    }

    @Test
    void structuredErrorResponsesReturnDetailsWithoutLeakingSecrets() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        String samToken = loginAndGetToken("sam", "sam123");

        // 400 Bad Request (missing required userId on /api/host/points)
        mockMvc.perform(post("/api/host/points")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\": 5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/api/host/points"))
                .andExpect(jsonPath("$.details.reason").isNotEmpty());

        // 400 Validation failed (with fieldErrors and details)
        mockMvc.perform(post("/api/host/rounds")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/host/rounds"))
                .andExpect(jsonPath("$.details.reason").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors").isMap());

        // 401 Unauthorized
        mockMvc.perform(get("/api/host/players"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/host/players"))
                .andExpect(jsonPath("$.details.reason").value("AUTHENTICATION_REQUIRED"));

        // 403 Forbidden
        mockMvc.perform(get("/api/host/players")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + samToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/host/players"))
                .andExpect(jsonPath("$.details.reason").value("ACCESS_DENIED"));

        // 404 Not Found
        UUID unknownId = UUID.randomUUID();
        mockMvc.perform(get("/api/public/players/" + unknownId + "/stats"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/public/players/" + unknownId + "/stats"))
                .andExpect(jsonPath("$.details.reason").value("NOT_FOUND"));

        // 409 Conflict (duplicate username)
        MvcResult conflictRes = mockMvc.perform(post("/api/host/players")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alex",
                                  "displayName": "Alex Dupe",
                                  "password": "secretPasswordValue"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/api/host/players"))
                .andExpect(jsonPath("$.details.reason").value("CONFLICT"))
                .andReturn();
        assertThat(conflictRes.getResponse().getContentAsString()).doesNotContain("secretPasswordValue");
        assertThat(conflictRes.getResponse().getContentAsString()).doesNotContain("at com.vicinc.");
    }

    @Test
    void completePlayerGraphHistoryIncludesStartRoundsSecretMissionAndNonRoundUndo() throws Exception {
        String hostToken = loginAndGetToken("host", "gameday-host");
        UUID graphPlayerId = null;
        UUID round1Id = null;
        UUID round2Id = null;
        UUID originalActiveRoundId = gameRoundRepository.findByStatusOrderBySortOrderAscCreatedAtAsc("ACTIVE")
                .stream()
                .map(com.vicinc.gamedaytmbackend.domain.GameRound::getId)
                .findFirst()
                .orElse(null);

        try {
            // 1. Invite player with 5 start points & secret mission (no SMTP/Resend in test -> NOT_CONFIGURED, never throws)
            MvcResult inviteRes = mockMvc.perform(post("/api/host/players/invite")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "graphplayer",
                                      "displayName": "Graph Player",
                                      "email": "graphplayer@example.com",
                                      "startingPoints": 5,
                                      "secretMission": "Lach hard tijdens de quiz"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.emailSent").value(false))
                    .andExpect(jsonPath("$.emailStatus").value("NOT_CONFIGURED"))
                    .andExpect(jsonPath("$.emailMessage").isNotEmpty())
                    .andExpect(jsonPath("$.activationUrl").value(containsString("/activate?token=")))
                    .andExpect(jsonPath("$.user.emailStatus").value("NOT_CONFIGURED"))
                    .andExpect(jsonPath("$.user.activationUrl").value(containsString("/activate?token=")))
                    .andReturn();

            JsonNode inviteJson = objectMapper.readTree(inviteRes.getResponse().getContentAsString());
            graphPlayerId = UUID.fromString(inviteJson.get("user").get("id").asString());

            // 2. Resend invite via POST /api/host/players/{id}/resend-invite -> generates fresh activation link + emailStatus
            MvcResult resendRes = mockMvc.perform(post("/api/host/players/" + graphPlayerId + "/resend-invite")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.emailSent").value(false))
                    .andExpect(jsonPath("$.emailStatus").value("NOT_CONFIGURED"))
                    .andExpect(jsonPath("$.emailMessage").isNotEmpty())
                    .andExpect(jsonPath("$.activationUrl").value(containsString("/activate?token=")))
                    .andReturn();
            String freshToken = objectMapper.readTree(resendRes.getResponse().getContentAsString())
                    .get("activationToken")
                    .asString();

            // Activate player (must preserve 5 starting points)
            MvcResult activateRes = mockMvc.perform(post("/api/auth/activate")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "token": "%s",
                                      "displayName": "Graph Player",
                                      "password": "graphPassword123",
                                      "acceptedTerms": true
                                    }
                                    """.formatted(freshToken)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(5))
                    .andReturn();
            String playerToken = objectMapper.readTree(activateRes.getResponse().getContentAsString()).get("token").asString();

            // Resend-invite after activation should cleanly return 409 Conflict
            mockMvc.perform(post("/api/host/players/" + graphPlayerId + "/resend-invite")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isConflict());

            // 3. Round 1 (+12 pts)
            MvcResult r1Res = mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Trivia Duel 1",
                                      "category": "QUIZ",
                                      "builtInType": "TRIVIA",
                                      "status": "ACTIVE"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            round1Id = UUID.fromString(objectMapper.readTree(r1Res.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(post("/api/host/rounds/" + round1Id + "/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "playerId": "%s",
                                      "points": 12
                                    }
                                    """.formatted(graphPlayerId)))
                    .andExpect(status().isOk());

            // 4. Round 2 (+8 pts, updated once from 6 to 8 so ROUND_SCORED logs must NOT double-count!)
            MvcResult r2Res = mockMvc.perform(post("/api/host/rounds")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Reaction Sprint",
                                      "category": "MINIGAME",
                                      "builtInType": "REACTION_TEST",
                                      "status": "ACTIVE"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            round2Id = UUID.fromString(objectMapper.readTree(r2Res.getResponse().getContentAsString()).get("id").asString());

            mockMvc.perform(post("/api/host/rounds/" + round2Id + "/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "playerId": "%s",
                                      "points": 6
                                    }
                                    """.formatted(graphPlayerId)))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/host/rounds/" + round2Id + "/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "playerId": "%s",
                                      "points": 8
                                    }
                                    """.formatted(graphPlayerId)))
                    .andExpect(status().isOk());

            // 5. Secret mission (+5 pts -> 5 + 12 + 8 + 5 = 30)
            mockMvc.perform(post("/api/host/players/" + graphPlayerId + "/secret-mission/complete")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "bonusPoints": 5,
                                      "reason": "Opdracht geweldig uitgevoerd"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(30));

            // 6. Loose host bonus (+7 pts -> 37) and immediately undo it (37 -> 30), then permanent +3 bonus (30 -> 33)
            mockMvc.perform(post("/api/host/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "userId": "%s",
                                      "delta": 7,
                                      "reason": "Foutje bonus"
                                    }
                                    """.formatted(graphPlayerId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(37));

            mockMvc.perform(post("/api/host/undo-last")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(30));

            mockMvc.perform(post("/api/host/points")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "userId": "%s",
                                      "delta": 3,
                                      "reason": "Fair play bonus"
                                    }
                                    """.formatted(graphPlayerId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.score").value(33));

            // 7. Verify public stats & player/me graph data:
            // Timeline items: Startpunten (+5 -> 5), Trivia Duel 1 (+12 -> 17), Reaction Sprint (+8 -> 25),
            // Secret mission (+5 -> 30), Foutje bonus (+7 -> 37), Ongedaan gemaakt (-7 -> 30), Fair play (+3 -> 33).
            MvcResult statsRes = mockMvc.perform(get("/api/public/players/" + graphPlayerId + "/stats"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(33))
                    .andExpect(jsonPath("$.roundsPlayed").value(2))
                    .andExpect(jsonPath("$.roundBreakdown.length()").value(2))
                    .andExpect(jsonPath("$.roundBreakdown[0].roundTitle").value("Trivia Duel 1"))
                    .andExpect(jsonPath("$.roundBreakdown[0].pointsDelta").value(12))
                    .andExpect(jsonPath("$.roundBreakdown[1].roundTitle").value("Reaction Sprint"))
                    .andExpect(jsonPath("$.roundBreakdown[1].pointsDelta").value(8))
                    .andExpect(jsonPath("$.scoreHistory.length()").value(7))
                    .andExpect(jsonPath("$.scoreHistory[0].label").value("Startpunten"))
                    .andExpect(jsonPath("$.scoreHistory[0].pointsDelta").value(5))
                    .andExpect(jsonPath("$.scoreHistory[0].cumulativeScore").value(5))
                    .andExpect(jsonPath("$.scoreHistory[-1].cumulativeScore").value(33))
                    .andReturn();

            JsonNode statsJson = objectMapper.readTree(statsRes.getResponse().getContentAsString());
            assertThat(statsJson.get("scoreProgression")).isEqualTo(statsJson.get("scoreHistory"));
            assertThat(statsJson.get("roundHistory")).isEqualTo(statsJson.get("roundBreakdown"));

            int runningCheck = 0;
            for (JsonNode point : statsJson.get("scoreHistory")) {
                runningCheck += point.get("pointsDelta").asInt();
                assertThat(point.get("cumulativeScore").asInt()).isEqualTo(runningCheck);
            }
            assertThat(runningCheck).isEqualTo(33);

            // Player /me returns identical scoreHistory & roundBreakdown
            MvcResult meRes = mockMvc.perform(get("/api/player/me")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + playerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(33))
                    .andExpect(jsonPath("$.scoreHistory.length()").value(7))
                    .andExpect(jsonPath("$.roundBreakdown.length()").value(2))
                    .andReturn();

            JsonNode meJson = objectMapper.readTree(meRes.getResponse().getContentAsString());
            assertThat(meJson.get("scoreHistory").get(6).get("cumulativeScore").asInt()).isEqualTo(33);
        } finally {
            if (round2Id != null) {
                mockMvc.perform(delete("/api/host/rounds/" + round2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
            if (round1Id != null) {
                mockMvc.perform(delete("/api/host/rounds/" + round1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
            if (graphPlayerId != null && userAccountRepository.existsById(graphPlayerId)) {
                mockMvc.perform(delete("/api/host/players/" + graphPlayerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken));
            }
            if (originalActiveRoundId != null) {
                mockMvc.perform(patch("/api/host/rounds/" + originalActiveRoundId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"));
            }
        }
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "%s", "password": "%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asString();
    }
}
