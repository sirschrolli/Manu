package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Umzugsprobe, zweiter Teil ({@code tools/werkstatt/umzug}): öffnet mit {@code -Dkingdomsatwar.altwelt=ORDNER} eine Welt, die eine frühere Fassung der Mod gebaut hat, sieht sich in der
 * Siedlung, bei allen Blöcken und Wesen, an drei Burgen und in jeder Dimension um und speichert. Was dabei verlorenging, sagt danach der Vergleich der beiden Weltordner.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
final class MovedWorldShowcase {
    /** Der Ordner der alten Welt ({@code ""}: keine). */
    static final String FOLDER = System.getProperty("kingdomsatwar.altwelt", "");
    private static final String[] WORLDS = {"nether", "end", "schattenwelt", "leere", "abgrund", "feenreich", "urmeer"};
    private static volatile ChunkPos seat;
    private static volatile boolean ready;

    private MovedWorldShowcase() {}

    /** Minecraft fragt bei Welten mit eigenen Dimensionen einmal nach einer Sicherung: ohne weiter. */
    @SubscribeEvent
    static void onScreenInit(ScreenEvent.Init.Post event) {
        if (FOLDER.isBlank() || !(event.getScreen() instanceof BackupConfirmScreen)) {
            return;
        }
        for (GuiEventListener part : event.getListenersList()) {
            if (part instanceof Button button && button.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton"))) {
                Minecraft.getInstance().execute(() -> button.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0)));
            }
        }
    }

    /** Wer im Bericht fehlt, ist vielleicht nur gestorben oder abgezogen: Das steht im Protokoll. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!FOLDER.isBlank() && event.getEntity().level() instanceof ServerLevel level) {
            log("gestorben: " + event.getEntity().typeHolder().getRegisteredName() + " in " + level.dimension().identifier() + " bei " + event.getEntity().blockPosition() + " durch "
                    + event.getSource().getMsgId() + (event.getSource().getEntity() == null ? "" : " von " + event.getSource().getEntity().typeHolder().getRegisteredName()));
        }
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (!FOLDER.isBlank() && event.getLevel() instanceof ServerLevel && event.getEntity() instanceof LivingEntity gone && gone.getRemovalReason() == Entity.RemovalReason.DISCARDED) {
            log("verschwunden: " + gone.typeHolder().getRegisteredName() + " bei " + gone.blockPosition());
        }
    }

    static void check(Deque<Step> steps) {
        server(steps, level -> {
            ServerPlayer player = player(level);
            log("Spieler in " + player.level().dimension().identifier() + " bei " + player.blockPosition() + ", Leben " + player.getHealth());
            for (Town town : Towns.of(level.getServer()).all()) {
                log("Siedlung " + town.name() + ": " + town.buildings().size() + " Gebäude, " + town.residents().size() + " Leute, " + town.tier());
            }
        });
        steps.add(Step.hud(false));
        look(steps, "umzug_stadt", "40 195 75 150 38", 200);
        steps.add(tempo("Stadt"));
        look(steps, "umzug_bloecke", "230 205 72 180 50", 60);
        look(steps, "umzug_wesen", "-250 190 84 180 35", 60);
        steps.add(tempo("Wesen"));
        look(steps, "umzug_wesen_2", "-318 158 -20 -90 15", 20);
        for (Realm realm : new Realm[] {Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS}) {
            server(steps, level -> {
                seat = RealmWar.seatChunk(level, realm);
                log(realm.id() + " sitzt bei " + seat);
                if (seat != null) {
                    player(level).teleportTo(seat.getMiddleBlockX() - 62.5, 150.0, seat.getMiddleBlockZ() + 62.5);
                }
            });
            steps.add(Step.command("execute as @s at @s run tp @s ~ ~ ~ -135 32"));
            steps.add(Step.waitForChunks(900));
            steps.add(Step.waitTicks(160));
            server(steps, level -> {
                RealmCastlePiece piece = RealmWar.castle(level, realm);
                log("Burg " + realm.id() + ": " + (piece == null ? "nicht geladen" : piece.getBoundingBox() + ", Verteidiger " + RealmWar.defenders(level, piece).size()));
            });
            steps.add(Step.screenshot("umzug_burg_" + realm.id()));
        }
        for (String world : WORLDS) {
            steps.add(Step.command("gamemode creative"));
            steps.add(Step.command("kaw dim " + world));
            steps.add(Step.command("gamemode spectator"));
            steps.add(Step.waitTicks(40));
            steps.add(Step.waitForChunks(700));
            steps.add(Step.waitTicks(40));
            server(steps, level -> log("in " + player(level).level().dimension().identifier() + " bei " + player(level).blockPosition()));
            steps.add(Step.screenshot("umzug_" + world));
        }
        look(steps, "umzug_stadt_spaeter", "-40 195 75 -150 38", 400);
        server(steps, level -> {
            for (Town town : Towns.of(level.getServer()).all()) {
                log("Siedlung " + town.name() + " nach einer Weile: " + town.buildings().size() + " Gebäude, " + town.residents().size() + " Leute");
            }
            level.getServer().saveEverything(false, true, true);
        });
        steps.add(Step.waitTicks(40));
    }

    private static void look(Deque<Step> steps, String name, String spot, int wait) {
        steps.add(Step.command("execute in minecraft:overworld run tp @s " + spot));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(900));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.screenshot(name));
    }

    /** Zehn Sekunden zusehen: Bilder je Sekunde und wie lange der Server für einen Tick braucht (die alte Fassung hat an denselben Stellen gemessen). */
    private static Step tempo(String where) {
        int[] sum = new int[2];
        return (minecraft, ticks) -> {
            if (ticks % 20 == 0) {
                sum[0] += minecraft.getFps();
                sum[1]++;
            }
            if (ticks < 220) {
                return false;
            }
            log("Tempo " + where + ": " + sum[0] / Math.max(1, sum[1]) + " Bilder je Sekunde, "
                    + String.format(java.util.Locale.ROOT, "%.2f", minecraft.getSingleplayerServer().getAverageTickTimeNanos() / 1.0e6) + " ms je Tick");
            System.gc();
            log("Speicher " + where + ": " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory() >> 20) + " MB belegt, "
                    + java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime() / 1000 + " s seit dem Start");
            return true;
        };
    }

    private static void log(String what) {
        KingdomsAtWar.LOGGER.info("[Showcase] Umzug: {}", what);
    }

    private static void server(Deque<Step> steps, java.util.function.Consumer<ServerLevel> what) {
        steps.add(Step.once(minecraft -> ready = false));
        steps.add(Step.server(level -> {
            try {
                what.accept(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Umzug: gescheitert: {}", e.toString(), e);
            }
            ready = true;
        }));
        steps.add(Step.until(() -> ready, 3000));
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }
}
