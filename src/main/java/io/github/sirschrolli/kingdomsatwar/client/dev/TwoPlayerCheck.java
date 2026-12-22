package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.group.ComboHud;
import io.github.sirschrolli.kingdomsatwar.client.group.GroupClient;
import io.github.sirschrolli.kingdomsatwar.client.group.LobbyClient;
import io.github.sirschrolli.kingdomsatwar.client.group.LobbyScreen;
import io.github.sirschrolli.kingdomsatwar.client.group.StartChoiceScreen;
import io.github.sirschrolli.kingdomsatwar.client.intro.IntroScreen;
import io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay;
import io.github.sirschrolli.kingdomsatwar.network.GroupActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.GroupActionPayload.Action;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FileUtil;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.slf4j.Logger;

/**
 * Die Probe mit zwei echten Spielern an einem Server ({@code -Dkingdomsatwar.zuzweit=a} und {@code =b}): Zwei Spiele laufen nebeneinander
 * und spielen ein kleines Drehbuch. Wer zuerst kommt, wartet auf den anderen; im Warteraum geschieht ihnen nichts, sie schreiben sich, einer
 * ist bereit, der Gastgeber startet – und das Intro läuft auf beiden zugleich los (jeder schreibt ins Protokoll, wann seine Uhr begann).
 * Danach sehen beide die erste Kapitelkarte; a lädt b in seine Gruppe ein, sie schreiben sich, können einander nicht verletzen, fallen
 * beide einmal und helfen sich auf, bauen gegen einen Zombie eine Kombo auf und trennen sich.
 *
 * <p>Mit {@code =lan-a} und {@code =lan-b} (seit 1.0 Beta 18) gibt es keinen eigenen Server: a legt sich selbst eine Welt an, spielt erst
 * allein, betritt sie noch einmal und wählt „Gemeinsam“ – b kommt übers Netz dazu, sobald a den Port ins Protokoll geschrieben hat.
 *
 * <p>Verabredet wird sich über die Erfahrungsstufe des anderen ({@code /xp set}): Wer eine Stelle erreicht hat, setzt sie beim anderen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class TwoPlayerCheck {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static final List<String> HEARD = new ArrayList<>();
    private static boolean planned;
    private static int stepTicks;
    private static int problems;
    private static boolean guest;
    /** Hat dieser Spieler den Warteraum geführt? */
    private static boolean host;
    /** Nur im Heimnetz: der Ordner der eigenen Welt, und wie oft der Titelbildschirm schon da war. */
    private static String folder = "";
    private static int titles;

    private TwoPlayerCheck() {}

    private static String mode() {
        return System.getProperty("kingdomsatwar.zuzweit", "");
    }

    private static boolean enabled() {
        return !mode().isBlank();
    }

    /** Im Heimnetz legt sich der Gastgeber beim ersten Mal selbst eine flache Welt an und öffnet sie beim zweiten Mal wieder. */
    @SubscribeEvent
    static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!mode().equals("lan-a")) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getScreen() instanceof BackupConfirmScreen) {
            // Minecraft fragt bei Welten mit eigenen Dimensionen einmal nach einer Sicherung: ohne weiter
            for (GuiEventListener part : event.getListenersList()) {
                if (part instanceof Button button && button.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton"))) {
                    minecraft.execute(() -> button.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0)));
                }
            }
            return;
        }
        if (!(event.getScreen() instanceof TitleScreen title)) {
            return;
        }
        titles++;
        try {
            if (titles == 1) {
                folder = FileUtil.findAvailableName(minecraft.getLevelSource().getBaseDir(), "ZuZweit", "");
                LevelSettings settings = new LevelSettings("Unser Reich", GameType.SURVIVAL,
                        new LevelSettings.DifficultySettings(Difficulty.HARD, false, false), true, WorldDataConfiguration.DEFAULT);
                minecraft.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(20261222L, false, false),
                        WorldPresets::createTestWorldDimensions, title);
            } else if (titles == 2) {
                minecraft.execute(() -> minecraft.createWorldOpenFlows().openWorld(folder, () -> problem("Die Welt geht nicht wieder auf")));
            }
        } catch (IOException e) {
            problem("Die Welt ließ sich nicht anlegen: " + e);
        }
    }

    @SubscribeEvent
    static void onChat(ClientChatReceivedEvent event) {
        if (enabled()) {
            HEARD.add(event.getMessage().getString());
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        if (!enabled()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        if (!planned) {
            planned = true;
            guest = mode().endsWith("b");
            if (mode().startsWith("lan")) {
                planHome();
            } else {
                plan();
            }
            LOGGER.info("[ZZ] {} ist da, {} Schritte", minecraft.player.getName().getString(), STEPS.size());
        }
        Step step = STEPS.peek();
        if (step == null) {
            return;
        }
        stepTicks++;
        try {
            if (step.run(minecraft, stepTicks)) {
                STEPS.poll();
                stepTicks = 0;
            }
        } catch (RuntimeException e) {
            problems++;
            LOGGER.error("[ZZ] PROBLEM: Schritt schlug fehl", e);
            STEPS.poll();
            stepTicks = 0;
        }
    }

    // =====================================================================================
    // Bausteine
    // =====================================================================================

    private static void problem(String message) {
        problems++;
        LOGGER.warn("[ZZ] PROBLEM: {}", message);
    }

    private static void check(String what, boolean good) {
        if (good) {
            LOGGER.info("[ZZ] gut: {}", what);
        } else {
            problem(what);
        }
    }

    private static Step waitFor(String what, Predicate<Minecraft> condition, int maxTicks) {
        return (minecraft, ticks) -> {
            if (condition.test(minecraft)) {
                LOGGER.info("[ZZ] gut: {} (nach {} Ticks)", what, ticks);
                return true;
            }
            if (ticks >= maxTicks) {
                problem(what + " – nach " + maxTicks + " Ticks nicht geschehen");
                return true;
            }
            return false;
        };
    }

    private static Step pause(int ticks) {
        return (minecraft, passed) -> passed >= ticks;
    }

    /** Beide warten aufeinander. */
    private static void meet(int number) {
        STEPS.add(Step.command("xp set " + (guest ? "Dev" : "Gast") + " " + (200 + number) + " levels"));
        STEPS.add(waitFor("Treffpunkt " + number, minecraft -> minecraft.player.experienceLevel >= 200 + number, 6000));
    }

    private static void only(boolean forGuest, Step step) {
        if (guest == forGuest) {
            STEPS.add(step);
        }
    }

    private static Player other(Minecraft minecraft) {
        for (Player player : minecraft.level.players()) {
            if (player != minecraft.player) {
                return player;
            }
        }
        return null;
    }

    private static PlayerInfo otherInfo(Minecraft minecraft) {
        for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
            if (!info.getProfile().id().equals(minecraft.player.getUUID())) {
                return info;
            }
        }
        return null;
    }

    private static void hit(Minecraft minecraft, Entity target) {
        if (target != null) {
            minecraft.gameMode.attack(minecraft.player, target);
            minecraft.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        }
    }

    private static LivingEntity zombie(Minecraft minecraft) {
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof Zombie zombie && zombie.isAlive() && zombie.distanceTo(minecraft.player) < 5.0f) {
                return zombie;
            }
        }
        return null;
    }

    // =====================================================================================
    // Allein oder gemeinsam (seit 1.0 Beta 18)
    // =====================================================================================

    /** Diesen Schritt nur, wenn man gerade gefragt wird (wer als Zweiter kommt, landet gleich im Warteraum). */
    private static Step ifAsked(Step step) {
        return (minecraft, ticks) -> !(minecraft.gui.screen() instanceof StartChoiceScreen) || step.run(minecraft, ticks);
    }

    private static void question(String picture, boolean together) {
        STEPS.add(waitFor("Die Frage oder der Warteraum", minecraft -> minecraft.gui.screen() instanceof StartChoiceScreen
                || minecraft.gui.screen() instanceof LobbyScreen, 6000));
        STEPS.add(ifAsked(pause(30)));
        STEPS.add(ifAsked(Step.screenshot(picture)));
        STEPS.add(ifAsked(Step.once(minecraft -> {
            LOGGER.info("[ZZ] gefragt – {}", together ? "gemeinsam" : "allein");
            ((StartChoiceScreen) minecraft.gui.screen()).choose(together);
        })));
    }

    /** Beide am Feuer: nichts geschieht einem, der Chat geht, einer ist bereit, der Gastgeber startet, das Intro beginnt auf beiden zugleich. */
    private static void lobby(String name) {
        STEPS.add(waitFor("Beide sind im Warteraum", minecraft -> minecraft.gui.screen() instanceof LobbyScreen
                && LobbyClient.lobby().players().size() == 2, 12000));
        STEPS.add(pause(40));
        double[] before = new double[5];
        STEPS.add(Step.once(minecraft -> {
            host = LobbyClient.hosts();
            LOGGER.info("[ZZ] {}", host ? "Gastgeber" : "zu Gast");
            before[0] = minecraft.player.getX();
            before[1] = minecraft.player.getY();
            before[2] = minecraft.player.getZ();
            before[3] = minecraft.player.getHealth();
            before[4] = minecraft.level.getOverworldClockTime();
        }));
        only(false, Step.command("effect give @a minecraft:levitation 4 5 true"));
        only(false, Step.command("damage Dev 5 minecraft:cactus"));
        only(false, Step.command("damage Gast 5 minecraft:cactus"));
        STEPS.add(pause(60));
        STEPS.add(Step.once(minecraft -> {
            double moved = minecraft.player.position().distanceTo(new Vec3(before[0], before[1], before[2]));
            check("Man bleibt stehen (bewegt um %.3f)".formatted(moved), moved < 0.05);
            check("Niemand wird verletzt: " + minecraft.player.getHealth(), minecraft.player.getHealth() >= before[3]);
            long passed = minecraft.level.getOverworldClockTime() - (long) before[4];
            check("Die Uhr der Welt steht (" + passed + " Ticks vergangen)", Math.abs(passed) <= 1);
        }));
        only(false, Step.command("effect clear @a"));
        STEPS.add(Step.once(minecraft -> {
            if (host) {
                minecraft.player.connection.sendChat("Hallo am Feuer");
            }
        }));
        STEPS.add(waitFor("Die Nachricht steht im Warteraum", minecraft -> HEARD.stream().anyMatch(text -> text.contains("Hallo am Feuer")), 1200));
        STEPS.add(pause(10));
        STEPS.add(Step.screenshot(name + "1_warteraum"));

        // „Freunde einladen“ führt ins Pausenmenü – und von selbst zurück
        STEPS.add(Step.once(minecraft -> minecraft.gui.setScreen(new PauseScreen(true))));
        STEPS.add(pause(10));
        STEPS.add(Step.once(minecraft -> {
            check("Das Pausenmenü bleibt offen", minecraft.gui.screen() instanceof PauseScreen);
            minecraft.gui.setScreen(null);
        }));
        STEPS.add(waitFor("Zurück im Warteraum", minecraft -> minecraft.gui.screen() instanceof LobbyScreen, 100));

        STEPS.add(Step.once(minecraft -> {
            if (!host) {
                LobbyClient.send(LobbyActionPayload.Action.READY, true);
            }
        }));
        STEPS.add(waitFor("Alle sind bereit", minecraft -> LobbyClient.lobby().players().size() == 2
                && LobbyClient.lobby().players().stream().allMatch(LobbyPayload.Entry::ready), 2400));
        STEPS.add(pause(20));
        STEPS.add(Step.screenshot(name + "2_bereit"));
        STEPS.add(pause(40));
        STEPS.add(Step.once(minecraft -> {
            if (host && minecraft.gui.screen() instanceof LobbyScreen screen) {
                screen.pressStart();
            }
        }));
        STEPS.add(waitFor("Es zählt herunter", minecraft -> LobbyClient.countdown() >= 0.0f, 2400));
        STEPS.add(waitFor("Das Intro beginnt", minecraft -> minecraft.gui.screen() instanceof IntroScreen, 1200));
        for (int i = 1; i <= 2; i++) {
            int number = i;
            STEPS.add((minecraft, ticks) -> {
                if (minecraft.gui.screen() instanceof IntroScreen intro && intro.elapsed() >= 2.0 * number) {
                    // beide Spiele laufen auf demselben Rechner: Der Beginn ihrer Uhren lässt sich vergleichen
                    LOGGER.info("[ZZ] INTROUHR {} {}", number, System.currentTimeMillis() - Math.round(intro.elapsed() * 1000.0));
                    return true;
                }
                if (ticks > 400) {
                    problem("Das Intro läuft nicht");
                    return true;
                }
                return false;
            });
        }
        STEPS.add(Step.screenshot(name + "3_intro"));
        STEPS.add(pause(20));
        STEPS.add(Step.screen(minecraft -> null));
        STEPS.add(waitFor("Beide gehören von selbst zu einer Gruppe", minecraft -> GroupClient.group().members().size() == 2, 1200));
        STEPS.add(Step.once(minecraft -> check("Der Gastgeber führt sie an", GroupClient.leads() == host)));
        STEPS.add(Step.once(minecraft -> check("Der Warteraum ist zu", LobbyClient.lobby().phase() == LobbyPayload.Phase.NONE)));
    }

    /** Ohne eigenen Server: die Welt des einen, der andere kommt übers Netz dazu. */
    private static void planHome() {
        String name = guest ? "zz_lan_b_" : "zz_lan_a_";
        if (!guest) {
            // beim ersten Mal allein: Solange die Frage offen ist, steht das Spiel; danach kommt das Intro
            question(name + "0_frage", false);
            STEPS.add(waitFor("Allein: das Intro beginnt", minecraft -> minecraft.gui.screen() instanceof IntroScreen, 1200));
            STEPS.add(pause(30));
            STEPS.add(Step.screen(minecraft -> null));
            STEPS.add(pause(20));
            STEPS.add(Step.once(minecraft -> {
                check("Allein ist die Welt nicht offen", !minecraft.getSingleplayerServer().isPublished());
                check("Danach ist kein Fenster mehr offen", minecraft.gui.screen() == null);
                minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
            }));
            // beim zweiten Mal gemeinsam
            STEPS.add(waitFor("Die Frage kommt wieder", minecraft -> minecraft.gui.screen() instanceof StartChoiceScreen, 6000));
            STEPS.add(pause(20));
            long[] time = new long[1];
            STEPS.add(Step.once(minecraft -> {
                check("Das Spiel steht", minecraft.isPaused());
                time[0] = minecraft.getSingleplayerServer().overworld().getGameTime();
                minecraft.getSingleplayerServer().setUsesAuthentication(false);   // der Gast hat hier kein Konto
            }));
            STEPS.add(pause(40));
            STEPS.add(Step.once(minecraft -> check("Vor der Frage vergeht keine Zeit",
                    minecraft.getSingleplayerServer().overworld().getGameTime() == time[0])));
            question(name + "0_frage_2", true);
            STEPS.add(waitFor("Der Warteraum ist offen", minecraft -> minecraft.gui.screen() instanceof LobbyScreen, 1200));
            STEPS.add(waitFor("Die Welt ist offen", minecraft -> LobbyClient.lobby().port() > 0, 1200));
            STEPS.add(Step.once(minecraft -> LOGGER.info("[ZZ] PORT {}", LobbyClient.lobby().port())));
        }
        lobby(name);
        STEPS.add(pause(40));
        STEPS.add(Step.screenshot(name + "4_danach"));
        STEPS.add(Step.once(minecraft -> LOGGER.info("[ZZ] FERTIG – Probleme: {}", problems)));
        STEPS.add(pause(guest ? 20 : 160));
        STEPS.add(Step.once(Minecraft::stop));
    }

    // =====================================================================================
    // Das Drehbuch
    // =====================================================================================

    private static void plan() {
        String name = guest ? "zz_b_" : "zz_a_";
        question(name + "0_frage", true);
        lobby(name);
        // die Gruppe wieder auflösen: Gleich geht es darum, einander selbst einzuladen
        only(true, Step.once(minecraft -> ClientPacketDistributor.sendToServer(new GroupActionPayload(Action.LEAVE, minecraft.player.getUUID()))));
        STEPS.add(waitFor("Die Gruppe des Starts ist aufgelöst", minecraft -> GroupClient.group().members().isEmpty(), 1200));
        STEPS.add(waitFor("Die erste Kapitelkarte", minecraft -> ChapterCardOverlay.showsChapter(), 600));
        STEPS.add(pause(30));
        STEPS.add(Step.screenshot(name + "2_kapitel"));
        meet(1);
        only(false, Step.command("gamemode survival @a"));
        only(false, Step.command("gamerule advance_time false"));
        only(false, Step.command("gamerule spawn_mobs false"));
        only(false, Step.command("time set noon"));
        only(false, Step.command("weather clear"));
        only(false, Step.command("kill @e[type=!player]"));
        only(false, pause(30));
        only(false, Step.command("kill @e[type=!player]"));   // aus erschlagenen Schleimen werden kleine
        only(false, pause(30));
        only(false, Step.command("kill @e[type=!player]"));
        only(false, Step.command("effect give @a minecraft:instant_health 1 5 true"));
        only(false, Step.command("tp Dev 0.5 -60 0.5 0 30"));
        only(true, Step.command("tp Gast 0.5 -60 2.6 180 30"));
        STEPS.add(pause(40));
        meet(2);
        STEPS.add(waitFor("Man sieht den anderen", minecraft -> other(minecraft) != null, 600));

        // die Gruppe
        only(false, Step.once(minecraft -> ClientPacketDistributor.sendToServer(
                new GroupActionPayload(Action.INVITE, otherInfo(minecraft).getProfile().id()))));
        only(true, waitFor("Die Einladung kommt an", minecraft -> !GroupClient.group().invitations().isEmpty(), 1200));
        only(true, Step.once(minecraft -> ClientPacketDistributor.sendToServer(
                new GroupActionPayload(Action.ACCEPT, GroupClient.group().invitations().getFirst().from()))));
        STEPS.add(waitFor("Beide gehören zur Gruppe", minecraft -> GroupClient.group().members().size() == 2, 1200));
        STEPS.add(Step.once(minecraft -> check("Der Anführer stimmt", GroupClient.leads() != guest)));
        STEPS.add(pause(20));
        STEPS.add(Step.screenshot(name + "3_gruppe"));
        meet(3);

        // schreiben
        only(false, Step.once(minecraft -> ClientPacketDistributor.sendToServer(new GroupActionPayload(Action.CHAT, minecraft.player.getUUID()))));
        only(false, waitFor("Der Chat geht an die Gruppe", minecraft -> GroupClient.group().chat(), 1200));
        only(false, Step.once(minecraft -> minecraft.player.connection.sendChat("Hallo Gruppe")));
        STEPS.add(waitFor("Die Nachricht kommt an", minecraft -> HEARD.stream().anyMatch(text -> text.contains("Dev: Hallo Gruppe")), 1200));
        meet(4);

        // Freunde verletzen einander nicht
        only(false, Step.once(minecraft -> hit(minecraft, other(minecraft))));
        STEPS.add(pause(30));
        STEPS.add(Step.once(minecraft -> check("Niemand ist verletzt: " + minecraft.player.getHealth(),
                minecraft.player.getHealth() >= minecraft.player.getMaxHealth())));
        meet(5);

        // beide fallen je einmal und helfen einander auf
        down(false, name + "4_");
        meet(6);
        only(false, Step.command("effect clear @a"));
        STEPS.add(pause(20));
        down(true, name + "5_");
        meet(7);

        // die Kombo
        only(false, Step.command("effect give @a minecraft:resistance infinite 4 true"));
        only(false, Step.command("tp Dev -1.5 -60 0.5 -90 10"));
        only(true, Step.command("tp Gast 2.5 -60 0.5 90 10"));
        only(false, Step.command("summon kingdomsatwar:zombie 0.5 -60 0.5 {NoAI:1b,attributes:[{id:\"minecraft:max_health\",base:900.0d}],Health:900f}"));
        STEPS.add(waitFor("Der Zombie steht zwischen ihnen", minecraft -> zombie(minecraft) != null, 1200));
        meet(8);
        STEPS.add((minecraft, ticks) -> {
            if (ticks % 14 == (guest ? 8 : 1)) {
                hit(minecraft, zombie(minecraft));
            }
            if (ComboHud.highest() >= 4) {
                LOGGER.info("[ZZ] gut: Die Kombo wächst bis {} (nach {} Ticks)", ComboHud.highest(), ticks);
                return true;
            }
            if (ticks > 900) {
                problem("Die Kombo wächst nicht: höchstens " + ComboHud.highest());
                return true;
            }
            return false;
        });
        STEPS.add(Step.screenshot(name + "6_kombo"));
        // (der andere braucht vielleicht noch meine Hiebe)
        STEPS.add((minecraft, ticks) -> {
            if (ticks % 14 == (guest ? 8 : 1)) {
                hit(minecraft, zombie(minecraft));
            }
            return ticks > 120;
        });
        meet(9);
        only(false, Step.command("kill @e[type=!player]"));

        // die Trennung
        only(true, Step.once(minecraft -> ClientPacketDistributor.sendToServer(new GroupActionPayload(Action.LEAVE, minecraft.player.getUUID()))));
        STEPS.add(waitFor("Die Gruppe ist aufgelöst", minecraft -> GroupClient.group().members().isEmpty(), 1200));
        meet(10);
        STEPS.add(pause(20));
        STEPS.add(Step.once(minecraft -> LOGGER.info("[ZZ] FERTIG – Probleme: {}", problems)));
        STEPS.add(pause(guest ? 20 : 100));
        STEPS.add(Step.once(Minecraft::stop));
    }

    /** {@code guestFalls}: der Gast fällt, der andere hilft – oder umgekehrt. */
    private static void down(boolean guestFalls, String picture) {
        String fallen = guestFalls ? "Gast" : "Dev";
        only(guestFalls, Step.command("damage " + fallen + " 200 minecraft:cactus"));
        only(guestFalls, waitFor("Ich liege am Boden", minecraft -> GroupClient.down(minecraft.player.getUUID()) != null, 1200));
        only(guestFalls, pause(15));
        only(guestFalls, Step.screenshot(picture + "ich_liege"));
        only(!guestFalls, waitFor("Ich sehe ihn am Boden", minecraft -> other(minecraft) != null
                && GroupClient.down(other(minecraft).getUUID()) != null, 1200));
        // davor stellen und auf ihn hinabsehen
        only(!guestFalls, Step.command(guestFalls ? "tp Dev 0.5 -60 1.0 0 44" : "tp Gast 0.5 -60 2.1 180 44"));
        only(!guestFalls, pause(15));
        only(!guestFalls, Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        only(!guestFalls, pause(35));
        only(!guestFalls, Step.screenshot(picture + "ich_helfe"));
        only(!guestFalls, waitFor("Er steht wieder", minecraft -> other(minecraft) != null
                && GroupClient.down(other(minecraft).getUUID()) == null, 1200));
        only(!guestFalls, Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
        only(guestFalls, waitFor("Ich stehe wieder", minecraft -> GroupClient.down(minecraft.player.getUUID()) == null, 1800));
        only(guestFalls, pause(10));
        only(guestFalls, Step.once(minecraft -> check("Aufgestanden mit " + minecraft.player.getHealth() + " Leben",
                minecraft.player.isAlive() && minecraft.player.getHealth() >= 5.0f && minecraft.player.getForcedPose() == null)));
    }
}
