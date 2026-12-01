package com.vicinc.gamedaytmbackend.config;

import com.vicinc.gamedaytmbackend.domain.ActivityActionType;
import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import com.vicinc.gamedaytmbackend.domain.BuiltInRoundType;
import com.vicinc.gamedaytmbackend.domain.GameRound;
import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.RoundCategory;
import com.vicinc.gamedaytmbackend.domain.RoundStatus;
import com.vicinc.gamedaytmbackend.domain.SecretMissionStatus;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import com.vicinc.gamedaytmbackend.repository.ActivityLogRepository;
import com.vicinc.gamedaytmbackend.repository.GameRoundRepository;
import com.vicinc.gamedaytmbackend.repository.UserAccountRepository;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DatabaseSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final UserAccountRepository userAccountRepository;
    private final GameRoundRepository gameRoundRepository;
    private final ActivityLogRepository activityLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public DatabaseSeeder(
            UserAccountRepository userAccountRepository,
            GameRoundRepository gameRoundRepository,
            ActivityLogRepository activityLogRepository,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.gameRoundRepository = gameRoundRepository;
        this.activityLogRepository = activityLogRepository;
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
        if (userAccountRepository.countByRole(Role.PLAYER) > 0) {
            return;
        }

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
        }

        log.info("Seeded {} default PLAYER accounts", players.size());
    }

    private void seedStarterRounds() {
        if (gameRoundRepository.count() > 0) {
            return;
        }

        GameRound r1 = new GameRound();
        r1.setTitle("Minecraft Lockout");
        r1.setCategory(RoundCategory.MINECRAFT);
        r1.setDescription("Voltooi als eerste 5 van de 25 opdrachten op de Lockout-bingokaart. Snelheid en slimme routes winnen!");
        r1.setBuiltInType(BuiltInRoundType.NONE);
        r1.setScenarioPrompt("Puntenverdeling: 1e plek +30 pts, 2e plek +20 pts, 3e plek +10 pts.");
        r1.setStatus(RoundStatus.ACTIVE);
        r1.setSortOrder(1);

        GameRound r2 = new GameRound();
        r2.setTitle("Monopoly Speed Round");
        r2.setCategory(RoundCategory.BOARDGAME);
        r2.setDescription("Snelle Monopoly-ronde met live Host-events, sabotagekaarten en bonusgeld op het leaderboard.");
        r2.setBuiltInType(BuiltInRoundType.NONE);
        r2.setScenarioPrompt("Duur: 45 minuten. Hoogste totale vermogen (cash + bezittingen) wint +35 pts!");
        r2.setStatus(RoundStatus.UPCOMING);
        r2.setSortOrder(2);

        GameRound r3 = new GameRound();
        r3.setTitle("Death by AI");
        r3.setCategory(RoundCategory.DISCORD_GAME);
        r3.setDescription("Bedenk het creatiefste (of meest absurde) overlevingsplan voor het ramp-scenario. De Host deelt de punten uit!");
        r3.setBuiltInType(BuiltInRoundType.DEATH_BY_AI);
        r3.setScenarioPrompt("Een horde losgeslagen AI-koelkasten blokkeert de uitgang van jullie vakantiehuisje en eist het WiFi-wachtwoord. Hoe overleef je de komende 10 minuten?");
        r3.setStatus(RoundStatus.UPCOMING);
        r3.setSortOrder(3);

        GameRound r4 = new GameRound();
        r4.setTitle("Wikipedia Race");
        r4.setCategory(RoundCategory.CUSTOM_GAME);
        r4.setDescription("Klik vanaf het startartikel naar het doelartikel via alleen interne Wikipedia-links (geen Ctrl+F, geen zoekbalk!).");
        r4.setExternalUrl("https://nl.wikipedia.org/wiki/Kaassouffl%C3%A9");
        r4.setBuiltInType(BuiltInRoundType.WIKIPEDIA_RACE);
        r4.setScenarioPrompt("Start: Kaassoufflé -> Doel: Apolloprogramma. Dien je tijd én gevolgde klik-route in!");
        r4.setStatus(RoundStatus.UPCOMING);
        r4.setSortOrder(4);

        gameRoundRepository.saveAll(List.of(r1, r2, r3, r4));

        if (activityLogRepository.count() == 0) {
            ActivityLog welcome = new ActivityLog();
            welcome.setActionType(ActivityActionType.ROUND_STARTED);
            welcome.setTitle("GameDay™ Weekend Gestart!");
            welcome.setDetail("Welkom bij GameDay™! Ronde 1 (Minecraft Lockout) staat nu live.");
            welcome.setPointsDelta(0);
            welcome.setMonopolyDelta(0);
            activityLogRepository.save(welcome);
        }

        log.info("Seeded 4 starter GameRounds");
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
}
