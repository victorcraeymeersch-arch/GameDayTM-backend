package com.vicinc.gamedaytmbackend.config;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundCategory;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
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
    private final ActivityLogService activityLogService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public DatabaseSeeder(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            ActivityLogService activityLogService,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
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

        int seededCount = 0;
        for (SeedPlayer sp : players) {
            if (userAccountRepository.findByUsernameIgnoreCase(sp.username()).isPresent()) {
                continue;
            }
            String rawPass = (overridePassword != null && !overridePassword.isBlank())
                    ? overridePassword
                    : sp.defaultPassword();

            UserAccount account = new UserAccount();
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
            account.setIsActive(true);
            userAccountRepository.save(account);
            seededCount++;
        }

        if (seededCount > 0) {
            log.info("Seeded {} PLAYER account(s)", seededCount);
        }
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
