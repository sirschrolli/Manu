package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.logging.LogUtils;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.group.ComboHud;
import io.github.sirschrolli.kingdomsatwar.client.group.GroupClient;
import io.github.sirschrolli.kingdomsatwar.client.intro.IntroScreen;
import io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay;
import io.github.sirschrolli.kingdomsatwar.network.GroupActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.GroupActionPayload.Action;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.slf4j.Logger;

/**
 * Die Probe mit zwei echten Spielern an einem Server ({@code -Dkingdomsatwar.zuzweit=a} und {@code =b}): Zwei Spiele laufen nebeneinander
 * und spielen ein kleines Drehbuch. Beide sehen das Intro und die erste Kapitelkarte; a lädt b in seine Gruppe ein, sie schreiben sich,
 * können einander nicht verletzen, fallen beide einmal und helfen sich auf, bauen gegen einen Zombie eine Kombo auf und trennen sich.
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

    private TwoPlayerCheck() {}

    private static boolean enabled() {
        return !System.getProperty("kingdomsatwar.zuzweit", "").isBlank();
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
            guest = System.getProperty("kingdomsatwar.zuzweit", "").equals("b");
            plan();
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
    // Das Drehbuch
    // =====================================================================================

    private static void plan() {
        String name = guest ? "zz_b_" : "zz_a_";
        STEPS.add(waitFor("Beide Spieler sind da", minecraft -> minecraft.getConnection().getOnlinePlayers().size() == 2, 6000));
        STEPS.add(waitFor("Das Intro beginnt", minecraft -> minecraft.gui.screen() instanceof IntroScreen, 2400));
        STEPS.add(pause(60));
        STEPS.add(Step.screenshot(name + "1_intro"));
        STEPS.add(Step.screen(minecraft -> null));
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
