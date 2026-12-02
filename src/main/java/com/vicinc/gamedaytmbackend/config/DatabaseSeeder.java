package com.vicinc.gamedaytmbackend.config;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.GameTemplate;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundCategory;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import com.vicinc.gamedaytmbackend.domain.StreamSettings;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.GameTemplateRepository;
import com.vicinc.gamedaytmbackend.repository.StreamSettingsRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import com.vicinc.gamedaytmbackend.service.ActivityLogService;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(10)
public class DatabaseSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final UserAccountRepository userAccountRepository;
    private final GameRoundRepository gameRoundRepository;
    private final GameTemplateRepository gameTemplateRepository;
    private final StreamSettingsRepository streamSettingsRepository;
    private final ActivityLogService activityLogService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public DatabaseSeeder(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            GameTemplateRepository gameTemplateRepository,
            StreamSettingsRepository streamSettingsRepository,
            ActivityLogService activityLogService,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.gameTemplateRepository = gameTemplateRepository;
        this.streamSettingsRepository = streamSettingsRepository;
        this.activityLogService = activityLogService;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.Seed seed = appProperties.getSeed();
        if (!seed.isEnabled()) {
            log.info("Database seeder is disabled (SEED_ENABLED=false)");
            return;
        }

        seedHostAccount(seed);
        seedDefaultPlayers(seed);
        seedStreamSettings();
        seedStarterTemplates();
        seedStarterRounds();
    }

    private void seedHostAccount(AppProperties.Seed seed) {
        String hostUsername = seed.getHostUsername().trim().toLowerCase(Locale.ROOT);
        if (userAccountRepository.findByUsernameIgnoreCase(hostUsername).isPresent()) {
            return;
        }

        UserAccount host = new UserAccount();
        host.setUsername(hostUsername);
        host.setDisplayName(seed.getHostDisplayName());
        host.setPasswordHash(passwordEncoder.encode(seed.getHostPassword()));
        host.setRole(Role.HOST);
        host.setAvatarColor("#F59E0B");
        host.setBadge("HOST");
        host.setScore(0);
        host.setMonopolyCash(0);
        host.setSecretMission("Leid het weekend in goede banen en strooi met chaos!");
        host.setSecretMissionStatus(SecretMissionStatus.ACTIVE);
        host.setIsActive(true);
        userAccountRepository.save(host);

        log.info("Seeded HOST account '{}'", hostUsername);
    }

    private void seedDefaultPlayers(AppProperties.Seed seed) {
        int startingCash = seed.getDefaultMonopolyCash();
        String overridePassword = seed.getPlayerPassword();

        List<SeedPlayer> players = List.of(
                new SeedPlayer(
                        "alex",
                        "Alex",
                        "alex123",
                        "#3B82F6",
                        "⚔️",
                        0,
                        startingCash,
                        "Laat iemand anders vrijwillig een slechte ruil accepteren tijdens Monopoly zonder dat ze doorhebben dat jij het stuurde."
                ),
                new SeedPlayer(
                        "sam",
                        "Sam",
                        "sam123",
                        "#10B981",
                        "🎲",
                        0,
                        startingCash,
                        "Gebruik het woord 'strategisch' minstens 5 keer in één ronde zonder dat iemand je erop aanspreekt."
                ),
                new SeedPlayer(
                        "noah",
                        "Noah",
                        "noah123",
                        "#8B5CF6",
                        "🧠",
                        0,
                        startingCash,
                        "Eindig in de top 2 van een mini-game ronde terwijl je doet alsof je nog steeds de spelregels aan het lezen bent."
                ),
                new SeedPlayer(
                        "liam",
                        "Liam",
                        "liam123",
                        "#EF4444",
                        "🔥",
                        0,
                        startingCash,
                        "Voorspel hardop wie de volgende ronde wint voordat hij begint — als je gelijk hebt, claim je deze opdracht!"
                ),
                new SeedPlayer(
                        "mila",
                        "Mila",
                        "mila123",
                        "#EC4899",
                        "⚡",
                        0,
                        startingCash,
                        "Overtuig de Host om iemand anders een grappige mini-sabotage of waarschuwing te geven."
                )
        );

        Integer currentMaxNum = userAccountRepository.findMaxPlayerNumberByRole(Role.PLAYER);
        int nextPlayerNumber = (currentMaxNum != null ? currentMaxNum : 0) + 1;
        int seededCount = 0;
        for (SeedPlayer sp : players) {
            if (userAccountRepository.findByUsernameIgnoreCase(sp.username()).isPresent()) {
                continue;
            }
            String rawPass = (overridePassword != null && !overridePassword.isBlank())
                    ? overridePassword
                    : sp.defaultPassword();

            UserAccount account = new UserAccount();
            account.setPlayerNumber(nextPlayerNumber++);
            account.setUsername(sp.username());
            account.setDisplayName(sp.displayName());
            account.setPasswordHash(passwordEncoder.encode(rawPass));
            account.setRole(Role.PLAYER);
            account.setAvatarColor(sp.avatarColor());
            account.setBadge(sp.badge());
            account.setScore(sp.startingScore());
            account.setMonopolyCash(sp.startingMonopolyCash());
            account.setSecretMission(sp.secretMission());
            account.setSecretMissionStatus(SecretMissionStatus.ACTIVE);
            account.setAllowNameChange(false);
            account.setSecretMissionHidden(false);
            account.setPendingActivation(false);
            account.setAcceptedTerms(true);
            account.setIsActive(true);
            userAccountRepository.save(account);
            seededCount++;
        }

        if (seededCount > 0) {
            log.info("Seeded {} PLAYER account(s)", seededCount);
        }
    }

    private void seedStreamSettings() {
        if (streamSettingsRepository.findByConfigKey(StreamSettings.DEFAULT_KEY).isPresent()) {
            return;
        }
        StreamSettings settings = new StreamSettings();
        settings.setConfigKey(StreamSettings.DEFAULT_KEY);
        settings.setMode("OFFLINE_REPLAY");
        settings.setStreamTitle("GameDay™ Weekend Stream");
        settings.setStreamDescription("Bekijk de livestream op YouTube of Twitch, of kies een eerdere GameDay™ stream als heruitzending.");
        settings.setYoutubeUrl(StreamSettings.DEFAULT_YOUTUBE_URL);
        settings.setTwitchUrl(StreamSettings.DEFAULT_TWITCH_URL);
        settings.setViewerBoost(0);
        streamSettingsRepository.save(settings);
        log.info("Seeded default StreamSettings");
    }

    private void seedStarterTemplates() {
        if (gameTemplateRepository.count() > 0) {
            return;
        }
        List<SeedTemplate> templates = List.of(
                new SeedTemplate(
                        "Minecraft Lockout",
                        RoundCategory.MINECRAFT.name(),
                        BuiltInRoundType.NONE.name(),
                        "Voltooi als eerste 5 van de 25 opdrachten op de Lockout-bingokaart. Snelheid en slimme routes winnen!",
                        "Geen cheats/creative. De Host bevestigt de behaalde opdrachten en eindstand.",
                        null,
                        "Wie maakt als eerste een 5-opdracht lijn?",
                        "{\"1st\":30,\"2nd\":20,\"3rd\":10}",
                        "{\"targetTasks\":5,\"boardSize\":25}",
                        1800,
                        "minecraft,bingo,race"
                ),
                new SeedTemplate(
                        "Death by AI",
                        RoundCategory.DISCORD_GAME.name(),
                        BuiltInRoundType.DEATH_BY_AI.name(),
                        "Bedenk het creatiefste of meest absurde overlevingsplan voor het ramp-scenario.",
                        "Iedereen dient één plan in voordat de Host of groep gaat stemmen.",
                        null,
                        "Een horde losgeslagen AI-koelkasten blokkeert de uitgang en eist het WiFi-wachtwoord.",
                        "{\"1st\":25,\"2nd\":15,\"3rd\":10}",
                        "{\"maxLength\":5000,\"allowEditBeforeScoring\":true}",
                        300,
                        "party,ai,creativity"
                ),
                new SeedTemplate(
                        "Wikipedia Race",
                        RoundCategory.CUSTOM_GAME.name(),
                        BuiltInRoundType.WIKIPEDIA_RACE.name(),
                        "Klik vanaf het startartikel naar het doelartikel via alleen interne Wikipedia-links.",
                        "Geen Ctrl+F en geen zoekbalk toegestaan!",
                        "https://nl.wikipedia.org/wiki/Kaassouffl%C3%A9",
                        "Start: Kaassoufflé -> Doel: Apolloprogramma.",
                        "{\"1st\":25,\"2nd\":15,\"3rd\":10}",
                        "{\"startArticle\":\"Kaassoufflé\",\"targetArticle\":\"Apolloprogramma\"}",
                        240,
                        "race,speed,knowledge"
                ),
                new SeedTemplate(
                        "Reaction Speed Test",
                        RoundCategory.WEB_MINIGAME.name(),
                        BuiltInRoundType.REACTION_TEST.name(),
                        "Klik zo snel mogelijk zodra het scherm groen wordt. Laagste reactietijd wint!",
                        "Automatische score op basis van reactietijd (ms).",
                        null,
                        "Wacht op het groene signaal en klik direct!",
                        "{\"1st\":25,\"2nd\":18,\"3rd\":12}",
                        "{\"attempts\":1}",
                        90,
                        "minigame,reaction,fast"
                ),
                new SeedTemplate(
                        "Trivia Duel",
                        RoundCategory.WEB_MINIGAME.name(),
                        BuiltInRoundType.TRIVIA.name(),
                        "Beantwoord de meerkeuzevraag zo snel en goed mogelijk!",
                        "Goed antwoord levert direct punten op.",
                        null,
                        "Kies het juiste antwoord binnen de tijd.",
                        "{\"correct\":15}",
                        "{\"question\":\"Wat is de hoofdstad van Nederland?\",\"options\":[\"Amsterdam\",\"Rotterdam\",\"Utrecht\",\"Den Haag\"],\"correctAnswer\":\"Amsterdam\",\"pointsPerCorrect\":15}",
                        60,
                        "minigame,quiz,trivia"
                ),
                new SeedTemplate(
                        "Hot Take Stemmen",
                        RoundCategory.WEB_MINIGAME.name(),
                        BuiltInRoundType.HOT_TAKE_VOTE.name(),
                        "Deel je heetste mening en stem op de beste (of ergste) inzending van een andere speler.",
                        "Niet op jezelf stemmen!",
                        null,
                        "Wat is de meest controversiële gaming-mening waar je achter staat?",
                        "{\"1st\":20,\"perVote\":5}",
                        "{\"pointsPerVote\":5}",
                        180,
                        "minigame,vote,social"
                )
        );

        for (SeedTemplate st : templates) {
            GameTemplate template = new GameTemplate();
            template.setTitle(st.title());
            template.setCategory(st.category());
            template.setBuiltInType(st.builtInType());
            template.setDescription(st.description());
            template.setRules(st.rules());
            template.setGameUrl(st.gameUrl());
            template.setScenarioPrompt(st.scenarioPrompt());
            template.setPointsDistributionJson(st.pointsDistributionJson());
            template.setConfigJson(st.configJson());
            template.setDefaultDurationSeconds(st.defaultDurationSeconds());
            template.setScoreMultiplier(1);
            template.setAutoScoringEnabled(!BuiltInRoundType.NONE.name().equals(st.builtInType()));
            template.setTags(st.tags());
            gameTemplateRepository.save(template);
        }
        log.info("Seeded {} starter GameTemplate(s)", templates.size());
    }

    private void seedStarterRounds() {
        boolean hasExistingRounds = gameRoundRepository.count() > 0;
        boolean hasActiveRound = gameRoundRepository.existsByStatus(RoundStatus.ACTIVE.name());

        List<SeedRound> starterRounds = List.of(
                new SeedRound(
                        "Minecraft Lockout",
                        RoundCategory.MINECRAFT.name(),
                        "Voltooi als eerste 5 van de 25 opdrachten op de Lockout-bingokaart. Snelheid en slimme routes winnen!",
                        null,
                        BuiltInRoundType.NONE.name(),
                        "Puntenverdeling: 1e plek +30 pts, 2e plek +20 pts, 3e plek +10 pts.",
                        "{\"targetTasks\":5,\"boardSize\":25}",
                        (!hasExistingRounds && !hasActiveRound) ? RoundStatus.ACTIVE.name() : RoundStatus.UPCOMING.name(),
                        1
                ),
                new SeedRound(
                        "Monopoly Speed Round",
                        RoundCategory.BOARDGAME.name(),
                        "Snelle Monopoly-ronde met live Host-events, sabotagekaarten en bonusgeld op het leaderboard.",
                        null,
                        BuiltInRoundType.NONE.name(),
                        "Duur: 45 minuten. Hoogste totale vermogen (cash + bezittingen) wint +35 pts!",
                        "{\"durationMinutes\":45,\"startingCash\":1500}",
                        RoundStatus.UPCOMING.name(),
                        2
                ),
                new SeedRound(
                        "Death by AI",
                        RoundCategory.DISCORD_GAME.name(),
                        "Bedenk het creatiefste (of meest absurde) overlevingsplan voor het ramp-scenario. De Host deelt de punten uit!",
                        null,
                        BuiltInRoundType.DEATH_BY_AI.name(),
                        "Een horde losgeslagen AI-koelkasten blokkeert de uitgang van jullie vakantiehuisje en eist het WiFi-wachtwoord. Hoe overleef je de komende 10 minuten?",
                        "{\"maxLength\":5000,\"allowEditBeforeScoring\":true}",
                        RoundStatus.UPCOMING.name(),
                        3
                ),
                new SeedRound(
                        "Wikipedia Race",
                        RoundCategory.CUSTOM_GAME.name(),
                        "Klik vanaf het startartikel naar het doelartikel via alleen interne Wikipedia-links (geen Ctrl+F, geen zoekbalk!).",
                        "https://nl.wikipedia.org/wiki/Kaassouffl%C3%A9",
                        BuiltInRoundType.WIKIPEDIA_RACE.name(),
                        "Start: Kaassoufflé -> Doel: Apolloprogramma. Dien je tijd én gevolgde klik-route in!",
                        "{\"startArticle\":\"Kaassoufflé\",\"targetArticle\":\"Apolloprogramma\"}",
                        RoundStatus.UPCOMING.name(),
                        4
                )
        );

        int seededCount = 0;
        for (SeedRound sr : starterRounds) {
            if (gameRoundRepository.existsByTitleIgnoreCase(sr.title())) {
                continue;
            }
            GameRound round = new GameRound();
            round.setTitle(sr.title());
            round.setCategory(sr.category());
            round.setDescription(sr.description());
            round.setExternalUrl(sr.externalUrl());
            round.setBuiltInType(sr.builtInType());
            round.setScenarioPrompt(sr.scenarioPrompt());
            round.setConfigJson(sr.configJson());
            round.setStatus(sr.status());
            round.setSortOrder(sr.sortOrder());
            if (RoundStatus.ACTIVE.name().equalsIgnoreCase(sr.status())) {
                round.setStartedAt(java.time.Instant.now());
            }
            gameRoundRepository.save(round);
            seededCount++;
        }

        if (!hasExistingRounds && activityLogService.count() == 0) {
            activityLogService.logEvent(
                    null,
                    null,
                    ActivityActionType.ROUND_STARTED.name(),
                    "GameDay™ Weekend Gestart!",
                    "Welkom bij GameDay™! Ronde 1 (Minecraft Lockout) staat nu live.",
                    0,
                    0,
                    "{\"seeded\":true}"
            );
        }

        if (seededCount > 0) {
            log.info("Seeded {} starter GameRound(s)", seededCount);
        }
    }

    private record SeedTemplate(
            String title,
            String category,
            String builtInType,
            String description,
            String rules,
            String gameUrl,
            String scenarioPrompt,
            String pointsDistributionJson,
            String configJson,
            Integer defaultDurationSeconds,
            String tags
    ) {
    }

    private record SeedPlayer(
            String username,
            String displayName,
            String defaultPassword,
            String avatarColor,
            String badge,
            int startingScore,
            int startingMonopolyCash,
            String secretMission
    ) {
    }

    private record SeedRound(
            String title,
            String category,
            String description,
            String externalUrl,
            String builtInType,
            String scenarioPrompt,
            String configJson,
            String status,
            int sortOrder
    ) {
    }
}
