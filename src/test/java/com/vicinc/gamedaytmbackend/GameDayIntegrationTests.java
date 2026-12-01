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
