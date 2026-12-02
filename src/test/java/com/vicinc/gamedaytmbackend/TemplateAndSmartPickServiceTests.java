package com.vicinc.gamedaytmbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.GameTemplate;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundScore;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.dto.SmartPickGameRequest;
import com.vicinc.gamedaytmbackend.dto.SmartPickGameResponse;
import com.vicinc.gamedaytmbackend.dto.SmartPickPlayersRequest;
import com.vicinc.gamedaytmbackend.dto.SmartPickPlayersResponse;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.GameTemplateRepository;
import com.vicinc.gamedaytmbackend.repository.RoundScoreRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import com.vicinc.gamedaytmbackend.service.TemplateAndSmartPickService;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TemplateAndSmartPickServiceTests {

    private GameTemplateRepository gameTemplateRepository;
    private GameRoundRepository gameRoundRepository;
    private UserAccountRepository userAccountRepository;
    private RoundScoreRepository roundScoreRepository;
    private TemplateAndSmartPickService service;

    @BeforeEach
    void setUp() {
        gameTemplateRepository = mock(GameTemplateRepository.class);
        gameRoundRepository = mock(GameRoundRepository.class);
        userAccountRepository = mock(UserAccountRepository.class);
        roundScoreRepository = mock(RoundScoreRepository.class);
        service = new TemplateAndSmartPickService(
                gameTemplateRepository,
                gameRoundRepository,
                userAccountRepository,
                roundScoreRepository
        );
    }

    @Test
    void smartPickGameAvoidsRecentGamesAndCategoriesUnlessThemeModeIsActive() {
        GameTemplate mc = template("Minecraft Lockout", "MINECRAFT", "minecraft,race");
        GameTemplate trivia = template("Trivia Duel", "WEB_MINIGAME", "quiz,fast");
        GameTemplate reaction = template("Reaction Speed", "WEB_MINIGAME", "reaction,fast");
        GameTemplate ai = template("Death by AI", "DISCORD_GAME", "party,ai");

        when(gameTemplateRepository.findAllByOrderByTitleAsc()).thenReturn(List.of(mc, trivia, reaction, ai));

        GameRound r1 = round("Trivia Duel", "WEB_MINIGAME", trivia.getId(), "FINISHED", Instant.now().minusSeconds(60));
        GameRound r2 = round("Minecraft Lockout", "MINECRAFT", mc.getId(), "ACTIVE", Instant.now().minusSeconds(10));
        when(gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc()).thenReturn(List.of(r1, r2));

        // With excludeLastN=2, both WEB_MINIGAME (including Reaction Speed!) and MINECRAFT should be avoided -> picks Death by AI
        SmartPickGameResponse response = service.smartPickGame(
                new SmartPickGameRequest(2, null, null, null, null, null, false, null)
        );
        assertThat(response.historyAvoided()).isTrue();
        assertThat(response.themeModeActive()).isFalse();
        assertThat(response.selectedTemplate().title()).isEqualTo("Death by AI");
        assertThat(response.excludedCategories()).containsExactlyInAnyOrder("WEB_MINIGAME", "MINECRAFT");

        // False-literal themeMode="false" must NOT enable theme mode
        SmartPickGameResponse nonTheme = service.smartPickGame(
                new SmartPickGameRequest(2, "false", null, false, "ALL", null, false, null)
        );
        assertThat(nonTheme.themeModeActive()).isFalse();
        assertThat(nonTheme.historyAvoided()).isTrue();
        assertThat(nonTheme.selectedTemplate().title()).isEqualTo("Death by AI");

        // Theme mode bypasses history avoidance and matches recent category/tag
        SmartPickGameResponse themed = service.smartPickGame(
                new SmartPickGameRequest(2, "quiz", null, null, null, null, null, null)
        );
        assertThat(themed.themeModeActive()).isTrue();
        assertThat(themed.selectedTemplate().title()).isEqualTo("Trivia Duel");

        // Boolean themeActive=true with category also works without ignoring matches
        SmartPickGameResponse boolThemed = service.smartPickGame(
                new SmartPickGameRequest(2, null, null, true, "MINECRAFT", null, false, null)
        );
        assertThat(boolThemed.themeModeActive()).isTrue();
        assertThat(boolThemed.selectedTemplate().title()).isEqualTo("Minecraft Lockout");
    }

    @Test
    void smartPickGameFallsBackGracefullyWhenAllCategoriesWerePlayedRecently() {
        GameTemplate t1 = template("Game One", "WEB_MINIGAME", "tag");
        GameTemplate t2 = template("Game Two", "DISCORD_GAME", "tag");
        when(gameTemplateRepository.findAllByOrderByTitleAsc()).thenReturn(List.of(t1, t2));

        GameRound r1 = round("Game One", "WEB_MINIGAME", t1.getId(), "FINISHED", Instant.now().minusSeconds(30));
        when(gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc()).thenReturn(List.of(r1));

        // Even if another category round finished earlier so all categories appear in recent rounds, still picks non-recent game
        GameRound r0 = round("Other Discord", "DISCORD_GAME", UUID.randomUUID(), "FINISHED", Instant.now().minusSeconds(120));
        when(gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc()).thenReturn(List.of(r1, r0));

        SmartPickGameResponse res = service.smartPickGame(
                new SmartPickGameRequest(2, null, null, null, null, null, false, null)
        );
        assertThat(res.historyAvoided()).isTrue();
        assertThat(res.selectedTemplate().title()).isEqualTo("Game Two");
    }

    @Test
    void smartPickPlayersExcludesHostPrioritizesLessPlayedAndVariesAmongTies() {
        UserAccount host = player("host", Role.HOST, true, false);
        UserAccount alex = player("alex", Role.PLAYER, true, false);
        UserAccount sam = player("sam", Role.PLAYER, true, false);
        UserAccount noah = player("noah", Role.PLAYER, true, false);
        UserAccount liam = player("liam", Role.PLAYER, true, false);
        UserAccount pending = player("pending", Role.PLAYER, false, true);

        // Even if repository returned HOST or pending defensively, service filters them out
        when(userAccountRepository.findLeaderboard(Role.PLAYER)).thenReturn(List.of(host, alex, sam, noah, liam, pending));

        // Most recent round used RoundScores (without assignedPlayerIdsJson) for alex & sam
        GameRound latest = round("Last Round", "WEB_MINIGAME", UUID.randomUUID(), "FINISHED", Instant.now().minusSeconds(20));
        when(gameRoundRepository.findAllByOrderBySortOrderAscCreatedAtAsc()).thenReturn(List.of(latest));

        RoundScore rsAlex = new RoundScore();
        rsAlex.setUser(alex);
        RoundScore rsSam = new RoundScore();
        rsSam.setUser(sam);
        when(roundScoreRepository.findAllByRoundIdWithUser(latest.getId())).thenReturn(List.of(rsAlex, rsSam));
        when(roundScoreRepository.countPlayedRoundsPerUser()).thenReturn(List.of(
                new Object[]{alex.getId(), 3L},
                new Object[]{sam.getId(), 2L}
        ));

        Set<List<UUID>> observedSelections = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            SmartPickPlayersResponse pick = service.smartPickPlayers(
                    new SmartPickPlayersRequest(1, null, null, true, true)
            );
            assertThat(pick.selectedPlayers()).hasSize(1);
            assertThat(pick.selectedPlayers().get(0).role()).isEqualTo(Role.PLAYER);
            assertThat(pick.selectedPlayerIds().get(0)).isIn(noah.getId(), liam.getId());
            observedSelections.add(pick.selectedPlayerIds());
        }
        // With 20 draws over 2 tied least-played candidates, both should be chosen at least once (2^-20 miss chance)
        assertThat(observedSelections).hasSize(2);
    }

    private static GameTemplate template(String title, String category, String tags) {
        GameTemplate t = new GameTemplate();
        t.setId(UUID.randomUUID());
        t.setTitle(title);
        t.setCategory(category);
        t.setTags(tags);
        return t;
    }

    private static GameRound round(String title, String category, UUID templateId, String status, Instant startedAt) {
        GameRound r = new GameRound();
        r.setId(UUID.randomUUID());
        r.setTitle(title);
        r.setCategory(category);
        r.setTemplateId(templateId);
        r.setStatus(status);
        r.setStartedAt(startedAt);
        r.setCreatedAt(startedAt);
        return r;
    }

    private static UserAccount player(String username, Role role, boolean active, boolean pending) {
        UserAccount u = new UserAccount();
        u.setId(UUID.randomUUID());
        u.setUsername(username);
        u.setDisplayName(username);
        u.setRole(role);
        u.setIsActive(active);
        u.setPendingActivation(pending);
        return u;
    }
}
