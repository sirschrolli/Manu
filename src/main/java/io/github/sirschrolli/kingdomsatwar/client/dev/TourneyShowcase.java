package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.client.army.TourneyScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.knight.Bardings;
import io.github.sirschrolli.kingdomsatwar.knight.KnightLance;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import io.github.sirschrolli.kingdomsatwar.tourney.Joust;
import io.github.sirschrolli.kingdomsatwar.tourney.Lists;
import io.github.sirschrolli.kingdomsatwar.tourney.Ranking;
import io.github.sirschrolli.kingdomsatwar.tourney.TiltBlock;
import io.github.sirschrolli.kingdomsatwar.tourney.Tourney;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlock;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlockEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyKnightEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.Tournament;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung „Ritterturnier“ (3.0.5, {@code turnier}): ein Turnierplatz auf einer Wiese – die rot-weiße Schranke, die Bahnen aus
 * Erde, ringsum ein Zaun mit den Bannern der Reiche, im Norden eine Tribüne unter gestreiftem Baldachin, Zuschauer; an der Westecke
 * die Turniertafel. Das Fenster der Tafel mit der Rangliste; der Ritter reitet ein und wartet; im Sattel beim Herunterzählen; der
 * Ansturm; der Meisterstoß auf den Helm (Splitter, die Wertung); der Ritter auf einem Knie, sein Ross läuft weiter; Sieg; das Finale
 * gewonnen – Feuerwerk und der Herold; zuletzt die Rangliste mit dem Turniersieg.
 */
final class TourneyShowcase {
    private TourneyShowcase() {}

    /** Die Farbe des Spielers: Rot (Schabracke, Wimpel, Schild mit goldenem Kreuz). */
    private static final int RED = DyeColor.RED.getTextureDiffuseColor() & 0xFFFFFF;
    /** Die Schranken: 0 x des ersten Blocks, 1 Höhe, 2 z der Reihe, 3 fertig, 4 x des letzten Blocks. */
    private static final double[] L = new double[5];
    private static @Nullable BlockPos board;
    private static @Nullable UUID steed;
    /** Das Ross des Spielers galoppiert (Blöcke je Tick; 0 steht) bis zu diesem x. */
    private static volatile double gallop;
    private static volatile double gallopUntil;
    private static boolean serverHooked;
    /** Der Spieler zielt auf den Helm des Turnierritters (gerechnet mit den Stellen auf dem Server). */
    private static volatile boolean aiming;
    private static boolean clientHooked;

    // Was der Server jeden Tick festhält (das Spiel darf Blockobjekte des Servers nicht selbst fragen)
    private static volatile @Nullable Tourney snapshot;
    private static volatile double knightX = Double.NaN;
    private static volatile double playerX = Double.NaN;
    private static volatile float aimYaw;
    private static volatile float aimPitch;
    private static volatile boolean aimReady;
    /**
     * Die Welt anhalten, sobald … 1: der Ritter keine {@value #GAP} Blöcke mehr entfernt ist, 2: zwei Ticks nachdem der Stoß des
     * Spielers gezählt ist (dann ist der Ritter schon aus dem Sattel, die Splitter fliegen).
     */
    private static volatile int freezeWhen;
    private static final double GAP = 9.5;
    /** Die Welt bei dieser Spielzeit anhalten (0: nicht). */
    private static volatile long freezeTick;
    /**
     * Wie oft die Vorführung die Welt schon angehalten hat: Darauf wird gewartet – nicht darauf, dass der Zuschauer das Weiterlaufen
     * dazwischen bemerkt (hält sie gleich wieder an, sieht er es bei langsamem Zeichnen nie).
     */
    private static volatile int freezes;
    /** Wo der Turnierritter steht (auf dem Server, jeden Tick). */
    private static volatile @Nullable Vec3 knightPos;
    /** Wo sein Ross ist (auf dem Server, jeden Tick). */
    private static volatile @Nullable Vec3 horsePos;
    /** Die Kamera, wenn sie nicht beim Spieler ist. */
    private static @Nullable Marker eye;

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static @Nullable TourneyBoardBlockEntity boardEntity(ServerLevel level) {
        return board != null && level.getBlockEntity(board) instanceof TourneyBoardBlockEntity entity ? entity : null;
    }

    private static @Nullable Tourney tourney() {
        return snapshot;
    }

    /** Wie weit (längs) der Ritter noch vom Spieler ist – oder 999. */
    private static double gap() {
        double k = knightX;
        double p = playerX;
        return Double.isNaN(k) || Double.isNaN(p) ? 999.0 : Math.abs(k - p);
    }

    /** Der Stoß des Spielers ist scharf: Kommt der Ritter in Reichweite, stößt der Spieler genau auf seinen Helm (auf dem Server). */
    private static volatile boolean stabArmed;

    /**
     * Die Kamera schwebt mit dem Auge bei (0..2) und schaut auf (3..5) – auf dem Server gesetzt, im Flug; die Stellen werden erst beim
     * Schritt ausgerechnet (vorher steht der Turnierplatz noch nicht).
     */
    private static Step hover(java.util.function.Supplier<double[]> where) {
        return Step.server(level -> {
            double[] w = where.get();
            ServerPlayer player = player(level);
            if (player.isPassenger()) {
                player.stopRiding();
            }
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            CaravanShowcase.look(player, w[0], w[1] - 1.62, w[2], w[3], w[4], w[5]);
        });
    }

    /**
     * Die Kamera an eigener Stelle – Auge (0..2), Ziel (3..5), erst beim Schritt ausgerechnet: Der Spieler bleibt, wo er ist (im
     * Sattel, die Lanze eingelegt), und ist selbst im Bild.
     */
    private static Step camera(java.util.function.Supplier<double[]> where) {
        return Step.once(minecraft -> {
            double[] w = where.get();
            if (eye == null || eye.level() != minecraft.level) {
                eye = new Marker(EntityTypes.MARKER, minecraft.level);
            }
            double dx = w[3] - w[0];
            double dy = w[4] - w[1];
            double dz = w[5] - w[2];
            float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
            eye.snapTo(w[0], w[1], w[2], yaw, pitch);
            eye.setOldPosAndRot();
            minecraft.setCameraEntity(eye);
        });
    }

    /** Die Kamera wieder beim Spieler. */
    private static Step ownEyes() {
        return Step.once(minecraft -> minecraft.setCameraEntity(minecraft.player));
    }

    /** Wartet, bis die Vorführung die Welt zum {@code n}-ten Mal angehalten hat und sie auch beim Zuschauer steht. */
    private static Step frozen(int n) {
        return Step.until(() -> freezes >= n && Minecraft.getInstance().level != null && Minecraft.getInstance().level.tickRateManager().isFrozen(), 600);
    }

    /** Die Welt läuft weiter – ohne zu warten, bis der Zuschauer es merkt (gleich danach hält sie wieder an, siehe {@link #frozen(int)}). */
    private static Step resume() {
        return Step.server(level -> level.getServer().tickRateManager().setFrozen(false));
    }

    /** Der Titel, der gerade zu sehen ist, bleibt stehen (das Spiel zählt ihn auch in der angehaltenen Welt herunter). */
    private static Step holdTitle() {
        return Step.once(minecraft -> minecraft.gui.hud.setTimes(0, 400, -1));
    }

    /** Die Maus oben links außerhalb des Fensters, {@code ticks} lang immer wieder gesetzt (beim Öffnen setzt das Spiel sie zur Mitte). */
    private static Step park(int ticks) {
        return (minecraft, t) -> {
            CaravanShowcase.hover(minecraft, -minecraft.getWindow().getGuiScaledWidth() / 2.0 + 8, -minecraft.getWindow().getGuiScaledHeight() / 2.0 + 8);
            return t >= ticks;
        };
    }

    /** Fliegen (für Blicke von oben) oder nicht. */
    private static Step fly(boolean flying) {
        return Step.server(level -> {
            ServerPlayer player = player(level);
            player.getAbilities().flying = flying;
            player.onUpdateAbilities();
        });
    }

    static void tourney(Deque<Step> steps) {
        hook();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 3500", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative", "gamerule show_advancement_messages false"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(TourneyShowcase::build));
        steps.add(Step.until(() -> L[3] != 0, 6000));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[0] - 4.5, L[1] + 1.62, L[2] + 1.5, L[0] - 2.5, L[1] + 0.8, L[2] - 2.5)));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(60));

        // 1. das Fenster der Tafel: die Rangliste, melden
        steps.add(Step.hud(true));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.server(level -> {
            TourneyBoardBlockEntity entity = boardEntity(level);
            if (entity != null) {
                Tournament.open(level, player(level), entity, null, false);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TourneyScreen, 200));
        // die Maus beiseite (oben links, außerhalb des Fensters)
        steps.add(park(30));
        steps.add(Step.screenshot("turnier_fenster"));
        steps.add(Step.once(minecraft -> {
            if (!(minecraft.gui.screen() instanceof TourneyScreen screen) || !screen.press("join")) {
                KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: melden geht nicht");
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.hud(false));

        // 2. der Ritter reitet ein und wartet an seinem Ende: der Platz von Südwesten
        steps.add(Step.until(() -> tourney() != null && tourney().phase() == Tourney.Phase.READY, 600));
        steps.add(Step.waitTicks(20));
        // vom Ostende die Schranken entlang: links die Zuschauer am Zaun, rechts die Tribüne, vorn der wartende Ritter
        steps.add(hover(() -> new double[] {L[4] + 9.0, L[1] + 4.5, L[2] + 2.5, L[0] + 4.0, L[1] + 0.5, L[2] - 1.5}));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.screenshot("turnier_schranken"));

        // 3. im Sattel am westlichen Ende, Lanze und Schild – der Herold zählt herunter (vorher Ruhe: die Drei soll stehen bleiben;
        // im Überlebensmodus, denn im Kreativmodus reicht die Lanze weiter als im Spiel)
        steps.add(Step.hud(true));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(TourneyShowcase::mount));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = false;
            aiming = true;
        }));
        steps.add(Step.until(() -> tourney() != null && tourney().phase() == Tourney.Phase.COUNTDOWN, 400));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 2)));
        steps.add(Step.frozen());
        steps.add(Step.once(minecraft -> minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false)));
        steps.add(holdTitle());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("turnier_gang"));
        steps.add(Step.thaw());

        // 4. der Ansturm: beide sprengen an – die Lanze erst bei „Los!“ eingelegt (wer sie länger hält, dem sinkt sie wie jeder Speer)
        steps.add(Step.until(() -> tourney() != null && tourney().phase() == Tourney.Phase.CHARGE, 200));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        steps.add(Step.server(level -> {
            gallopUntil = L[4] + 6.0;
            gallop = 0.62;
            stabArmed = true;
        }));
        steps.add(Step.once(minecraft -> freezeWhen = 1));
        steps.add(frozen(1));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("turnier_ansturm_ich"));
        // von der Seite (über die Köpfe der Zuschauer am Südzaun): beide Ritter, die Lanzen eingelegt, dahinter die Tribüne
        steps.add(Step.hud(false));
        steps.add(camera(() -> {
            double middle = Double.isNaN(knightX) || Double.isNaN(playerX) ? L[0] + 12.0 : (knightX + playerX) / 2.0;
            return new double[] {middle - 0.5, L[1] + 5.2, L[2] + 10.5, middle, L[1] + 0.8, L[2]};
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("turnier_ansturm"));
        steps.add(ownEyes());
        steps.add(Step.hud(true));
        // ab hier in Zeitlupe (vier Ticks je Sekunde): So zeichnet der Zuschauer jeden Tick, auch wenn sein Rechner langsam ist –
        // sonst fände ihn das nächste Anhalten noch beim Stand vor dem Stoß
        steps.add(Step.server(level -> level.getServer().tickRateManager().setTickRate(4.0f)));
        steps.add(Step.once(minecraft -> freezeWhen = 2));
        steps.add(resume());

        // 5. der Meisterstoß auf den Helm: Splitter, der Ritter fliegt aus dem Sattel
        steps.add(frozen(2));
        steps.add(holdTitle());
        steps.add(Step.waitTicks(3));
        steps.add(Step.screenshot("turnier_treffer"));

        // 6. aus dem Sattel: der Ritter auf einem Knie, sein Ross läuft weiter (von der Seite, über die Schranke; dahinter die Tribüne)
        steps.add(Step.once(minecraft -> {
            aiming = false;
            minecraft.options.keyUse.setDown(false);
        }));
        steps.add(Step.server(level -> freezeTick = level.getGameTime() + 12));
        steps.add(resume());
        steps.add(frozen(3));
        steps.add(Step.hud(false));
        steps.add(camera(() -> {
            // quer zur Bahn von Süden: links das Ross, das weiterläuft, rechts der Ritter auf einem Knie, dahinter die Tribüne
            Vec3 k = knightPos != null ? knightPos : new Vec3(L[0] + 12.0, L[1], L[2] - 1.5);
            Vec3 h = horsePos != null ? horsePos : k.add(-5.0, 0.0, 1.5);
            KingdomsAtWar.LOGGER.info("[Showcase] Gestürzt bei {}, das Ross bei {}", k, h);
            double middle = (k.x + h.x) / 2.0;
            return new double[] {middle, L[1] + 2.4, L[2] + 4.5, middle, L[1] + 0.6, k.z};
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("turnier_sturz"));
        steps.add(ownEyes());
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.server(level -> level.getServer().tickRateManager().setTickRate(20.0f)));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.thaw());

        // 7. gewonnen: der Herold, die Menge jubelt
        steps.add(Step.until(() -> tourney() != null && tourney().phase() == Tourney.Phase.RESULT, 200));
        steps.add(Step.server(level -> gallop = 0.0));
        steps.add(Step.hud(true));
        steps.add(hover(() -> new double[] {L[0] + 8.5, L[1] + 2.2, L[2] + 3.6, L[0] + 13.0, L[1] + 2.2, L[2] - 8.0}));
        steps.add(Step.waitTicks(6));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 2)));
        steps.add(Step.frozen());
        steps.add(holdTitle());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("turnier_sieg"));
        steps.add(Step.thaw());

        // 8. das Finale gewonnen: Feuerwerk über den Schranken, der Herold verkündet den Turniersieger
        steps.add(Step.until(() -> tourney() != null && tourney().round() == 1, 400));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.server(level -> {
            TourneyBoardBlockEntity entity = boardEntity(level);
            if (entity != null && entity.tourney() != null) {
                Tournament.decideForTests(level, entity, true, 5, 3);   // die zweite Runde (die erste ist schon gewonnen)
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            TourneyBoardBlockEntity entity = boardEntity(level);
            if (entity != null && entity.tourney() != null) {
                Tournament.decideForTests(level, entity, true, 4, 2);   // das Finale
            }
            // die Raketen zerplatzen nach anderthalb bis zwei Sekunden (die höchste zuletzt)
            ShowcaseRunner.freezeAt(level.getGameTime() + 44);
        }));
        // steil nach oben, über die Tribüne hinweg: die Raketen, unten der Herold (der Titel „Sieg!“ ist schon im Bild davor)
        steps.add(hover(() -> new double[] {L[0] + 4.5, L[1] + 2.5, L[2] + 14.0, L[0] + 12.5, L[1] + 16.0, L[2] - 1.0}));
        steps.add(Step.frozen());
        steps.add(Step.once(minecraft -> minecraft.gui.hud.clearTitles()));
        steps.add(Step.once(minecraft -> minecraft.gui.openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod.MESSAGE)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("turnier_feuerwerk"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.thaw());

        // 9. die Rangliste mit dem Turniersieg
        steps.add(Step.waitTicks(40));
        steps.add(fly(false));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[0] - 4.5, L[1] + 1.62, L[2] + 1.5, L[0] - 2.5, L[1] + 0.8, L[2] - 2.5)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            TourneyBoardBlockEntity entity = boardEntity(level);
            if (entity != null) {
                Tournament.open(level, player(level), entity, null, false);
            }
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof TourneyScreen, 200));
        // die eigene Zeile mit der Krone (die Maus beiseite, sonst verdeckte der Hinweis sie)
        steps.add(park(30));
        steps.add(Step.screenshot("turnier_rangliste"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> Joust.alwaysUnhorse = false));

        // 10. in der Hand (zur Kontrolle): Schranke und Tafel – aus eigener Sicht, von vorn und von hinten (mit HUD: ohne zeigt das
        // Spiel die Hand nicht)
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Tourneys.TILT.get(), 16));
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Tourneys.TOURNEY_BOARD.get()));
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.once(minecraft -> DiplomacyShowcase.look(minecraft, L[0] + 2.5, L[1] + 1.62, L[2] + 3.5, L[0] + 8.5, L[1] + 1.0, L[2] + 0.5)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("turnier_hand_ich"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("turnier_hand_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("turnier_hand_hinten"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.waitTicks(60));
    }

    // =====================================================================================
    // Ross und Blick
    // =====================================================================================

    /**
     * Einmal: jeden Tick auf dem Server das Ross des Spielers führen, festhalten, wie das Turnier steht und wohin der Spieler zielen
     * muss (auf den Helm des Ritters), und im richtigen Augenblick die Welt anhalten; im Spiel den Blick dorthin richten.
     */
    private static void hook() {
        Joust.alwaysUnhorse = true;
        if (!serverHooked) {
            serverHooked = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre.class, event -> {
                ServerLevel level = event.getServer().overworld();
                if (gallop <= 0.0 || steed == null || level.tickRateManager().isFrozen() || !(level.getEntity(steed) instanceof FarmHorse horse)) {
                    return;
                }
                Vec3 next = horse.position().add(gallop, 0.0, 0.0);
                if (next.x >= gallopUntil) {
                    gallop = 0.0;
                    horse.setDeltaMovement(Vec3.ZERO);
                    return;
                }
                horse.setDeltaMovement(gallop, 0.0, 0.0);
                horse.setPos(next);
                horse.setYRot(-90.0f);
                horse.setYBodyRot(-90.0f);
                horse.setYHeadRot(-90.0f);
                horse.needsSync = true;
            });
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, event -> {
                ServerLevel level = event.getServer().overworld();
                if (event.getServer().getPlayerList().getPlayers().isEmpty()) {
                    return;
                }
                if (freezeTick > 0 && level.getGameTime() >= freezeTick && !level.tickRateManager().isFrozen()) {
                    freezeTick = 0;
                    event.getServer().tickRateManager().setFrozen(true);
                    freezes++;
                }
                TourneyBoardBlockEntity entity = boardEntity(level);
                Tourney t = entity == null ? null : entity.tourney();
                snapshot = t;
                ServerPlayer player = player(level);
                playerX = player.getX();
                TourneyKnightEntity knight = t != null && t.knight() != null && level.getEntity(t.knight()) instanceof TourneyKnightEntity k ? k : null;
                if (knight == null) {
                    knightX = Double.NaN;
                    aimReady = false;
                    return;
                }
                knightX = knight.getX();
                knightPos = knight.position();
                if (t.horse() != null && level.getEntity(t.horse()) != null) {
                    horsePos = level.getEntity(t.horse()).position();
                }
                Vec3 to = knight.getEyePosition().add(0.0, 0.05, 0.0).subtract(player.getEyePosition());
                aimYaw = (float) (-Math.atan2(to.x, to.z) * 180.0 / Math.PI);
                aimPitch = (float) (-Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * 180.0 / Math.PI);
                aimReady = true;
                double gapNow = Math.abs(knightX - playerX);
                if (stabArmed && t.phase() == Tourney.Phase.CHARGE && knight.isPassenger() && gapNow < 4.2 && gapNow > 2.0
                        && !level.tickRateManager().isFrozen()) {
                    // der Meisterstoß: genau auf den Helm, im Galopp (wie in den Spieltests)
                    stabArmed = false;
                    player.setYRot(aimYaw);
                    player.setXRot(aimPitch);
                    player.setYHeadRot(aimYaw);
                    if (!player.isUsingItem()) {
                        player.startUsingItem(InteractionHand.MAIN_HAND);
                    }
                    ItemStack lance = player.getMainHandItem();
                    var kinetic = lance.get(DataComponents.KINETIC_WEAPON);
                    if (kinetic != null) {
                        kinetic.damageEntities(lance, lance.getUseDuration(player) - (kinetic.delayTicks() + 2), player, EquipmentSlot.MAINHAND);
                    }
                    KingdomsAtWar.LOGGER.info("[Showcase] Stoß bei {}: {} Punkte", String.format(java.util.Locale.ROOT, "%.2f", gapNow), t.passPlayer());
                }
                if (freezeWhen != 0 && t.phase() == Tourney.Phase.CHARGE && !level.tickRateManager().isFrozen()) {
                    KingdomsAtWar.LOGGER.info("[Showcase] Tjost: Phase {}, Abstand {}, Stoß {}, Lanze {}, im Sattel {}", t.phase(),
                            String.format(java.util.Locale.ROOT, "%.2f", Math.abs(knightX - playerX)), t.passPlayer(), knight.isUsingItem(),
                            knight.isPassenger());
                }
                if (freezeWhen == 1 && Math.abs(knightX - playerX) < GAP) {
                    freezeWhen = 0;
                    event.getServer().tickRateManager().setFrozen(true);
                    freezes++;
                } else if (freezeWhen == 2 && t.passPlayer() >= 0) {
                    freezeWhen = 0;
                    freezeTick = level.getGameTime() + 2;
                }
            });
        }
        if (!clientHooked) {
            clientHooked = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Pre.class, event -> {
                Minecraft minecraft = Minecraft.getInstance();
                if (!aiming || !aimReady || minecraft.player == null) {
                    return;
                }
                float yaw = aimYaw;
                float pitch = aimPitch;
                minecraft.player.setYRot(yaw);
                minecraft.player.setXRot(pitch);
                minecraft.player.yRotO = yaw;
                minecraft.player.xRotO = pitch;
                minecraft.player.setYHeadRot(yaw);
            });
        }
    }

    /** Der Spieler sitzt am westlichen Ende auf seinem Schimmel (rote Schabracke), Lanze mit rotem Wimpel und Schild in der Hand. */
    private static void mount(ServerLevel level) {
        ServerPlayer player = player(level);
        TourneyBoardBlockEntity entity = boardEntity(level);
        if (entity == null || entity.tourney() == null) {
            KingdomsAtWar.LOGGER.info("[Showcase] FEHLER: kein Turnier");
            return;
        }
        Lists lists = entity.tourney().lists();
        // der Ritter wartet auf der Nordseite – der Spieler reitet auf der Südseite
        Vec3 at = lists.at(lists.stand(0), Lists.LANE);
        FarmHorse horse = ModEntities.FARM_HORSE.get().create(level, EntitySpawnReason.COMMAND);
        horse.snapTo(at.x, at.y, at.z, -90.0f, 0.0f);
        horse.setYHeadRot(-90.0f);
        horse.setYBodyRot(-90.0f);
        horse.setBreed(FarmHorse.Breed.SCHIMMEL);
        horse.setTamed(true);
        horse.setNoAi(true);
        horse.setPersistenceRequired();
        // ohne Sattel lenkt nicht der Spieler, sondern die Vorführung
        horse.setItemSlot(EquipmentSlot.BODY, Bardings.caparisoned(Knights.STEEL_BARDING.get(), RED));
        level.addFreshEntity(horse);
        steed = horse.getUUID();
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), -90.0f, 0.0f, true);
        player.startRiding(horse, true, true);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, KnightLance.withPennant(RED));
        player.getInventory().setSelectedSlot(0);
        ItemStack shield = new ItemStack(Items.SHIELD);
        shield.set(DataComponents.BASE_COLOR, DyeColor.RED);
        shield.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
                .addIfRegistered(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN), BannerPatterns.STRAIGHT_CROSS, DyeColor.YELLOW)
                .build());
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
    }

    // =====================================================================================
    // Der Turnierplatz
    // =====================================================================================

    private static VillagerEntity spectator(ServerLevel level, VillageProfession profession, int variant, double x, double y, double z, float yaw) {
        VillagerEntity villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
        villager.setProfession(profession);
        villager.setVariant(variant);
        villager.snapTo(x, y, z, yaw, 0.0f);
        villager.setYHeadRot(yaw);
        villager.setYBodyRot(yaw);
        villager.setNoAi(true);
        villager.setPersistenceRequired();
        level.addFreshEntity(villager);
        return villager;
    }

    /** Ein Banner des Reichs auf einem Zaunpfahl (zwei Pfosten hoch), mit Blick {@code yaw}. */
    private static void banner(ServerLevel level, BlockPos foot, Realm realm, float yaw) {
        level.setBlock(foot, Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(foot.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos top = foot.above(2);
        level.setBlock(top, realm.standingBanner().defaultBlockState().setValue(BannerBlock.ROTATION, RotationSegment.convertToSegment(yaw)),
                Block.UPDATE_ALL);
        if (level.getBlockEntity(top) instanceof BannerBlockEntity entity) {
            entity.applyComponentsFromItemStack(realm.banner(level.registryAccess()));
            entity.setChanged();
        }
    }

    /**
     * Eine weite, ebene Wiese (nach dem Gelände, wie es entsteht – ohne etwas zu laden): rings um eine Ebene die Stelle, an der ein
     * Feld von 96 × 64 Blöcken am wenigsten auf und ab geht und kein Wasser hat (nur in Ebenen, Sonnenblumenebenen und auf Almwiesen).
     */
    private static BlockPos field(ServerLevel level) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        BlockPos best = BlockPos.ZERO;
        int bestScore = Integer.MAX_VALUE;
        for (BlockPos origin : List.of(new BlockPos(-14000, 80, 9000), new BlockPos(6000, 80, 4000), new BlockPos(-3000, 80, -9000),
                new BlockPos(12000, 80, -2000))) {
            var found = level.findClosestBiome3d(h -> h.is(Biomes.PLAINS), origin, 6400, 32, 24);
            BlockPos near = found == null ? origin : found.getFirst();
            if (best == BlockPos.ZERO) {
                best = near;
            }
            for (int ox = -384; ox <= 384; ox += 64) {
            for (int oz = -384; oz <= 384; oz += 64) {
                BlockPos c = near.offset(ox, 0, oz);
                var biome = level.getBiome(c);
                if (!biome.is(Biomes.PLAINS) && !biome.is(Biomes.SUNFLOWER_PLAINS) && !biome.is(Biomes.MEADOW)) {
                    continue;
                }
                int min = Integer.MAX_VALUE;
                int max = Integer.MIN_VALUE;
                int water = 0;
                for (int dx = -64; dx <= 64; dx += 8) {
                    for (int dz = -40; dz <= 40; dz += 8) {
                        int floor = generator.getBaseHeight(c.getX() + dx, c.getZ() + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                        int surface = generator.getBaseHeight(c.getX() + dx, c.getZ() + dz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                        if (surface > floor) {
                            water++;
                        }
                        min = Math.min(min, floor);
                        max = Math.max(max, floor);
                    }
                }
                int score = (max - min) * 2 + water * 25;
                if (score < bestScore) {
                    bestScore = score;
                    best = c;
                }
            }
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Wiese für das Turnier bei {} (Unebenheit {})", best, bestScore);
        return best;
    }

    /**
     * Der Turnierplatz in einer ebenen Gegend der Ebenen: 24 Schranken von West nach Ost, die Bahnen aus grober Erde, ringsum ein
     * niedriger Zaun mit den Bannern der Reiche, im Norden die Tribüne unter rot-weißem Baldachin, Zuschauer auf beiden Seiten, an
     * der Westecke die Turniertafel. Dazu die Rangliste: die Reiche ringsum kennt der Spieler, die Ritter sind schon ein paar Tage
     * gegeneinander geritten.
     */
    private static void build(ServerLevel level) {
        MinecraftServer server = level.getServer();
        BlockPos center = field(level);
        int cx = center.getX();
        int cz = center.getZ();
        for (int x = (cx - 52) >> 4; x <= (cx + 52) >> 4; x++) {
            for (int z = (cz - 36) >> 4; z <= (cz + 36) >> 4; z++) {
                level.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
            }
        }
        java.util.Map<Integer, Integer> heights = new java.util.HashMap<>();
        for (int dx = -36; dx <= 36; dx += 2) {
            for (int dz = -18; dz <= 18; dz += 2) {
                heights.merge(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz), 1, Integer::sum);
            }
        }
        int y = heights.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).orElseThrow().getKey();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int flags = Block.UPDATE_CLIENTS;
        for (int dx = -46; dx <= 46; dx++) {
            for (int dz = -30; dz <= 30; dz++) {
                // zum Rand hin weich in das Gelände übergehen
                double edge = Math.max(Math.max(0, Math.abs(dx) - 38) / 8.0, Math.max(0, Math.abs(dz) - 22) / 8.0);
                int natural = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz);
                int target = edge <= 0.0 ? y : (int) Math.round(y + (natural - y) * Math.min(1.0, edge));
                for (int yy = target; yy <= Math.max(natural, target) + 16; yy++) {
                    level.setBlock(new BlockPos(cx + dx, yy, cz + dz), air, flags);
                }
                for (int yy = Math.min(natural, target) - 3; yy < target - 1; yy++) {
                    level.setBlock(new BlockPos(cx + dx, yy, cz + dz), dirt, flags);
                }
                level.setBlock(new BlockPos(cx + dx, target - 1, cz + dz), grass, flags);
            }
        }
        int x0 = cx - 12;
        int x1 = cx + 11;
        // die Bahnen aus grober Erde (an den Rändern etwas Gras), darunter die Schranke
        RandomSource random = RandomSource.create(305L);
        for (int x = x0 - 9; x <= x1 + 9; x++) {
            for (int z = cz - 3; z <= cz + 3; z++) {
                boolean rim = Math.abs(z - cz) == 3 || x == x0 - 9 || x == x1 + 9;
                if (!rim || random.nextFloat() < 0.6f) {
                    level.setBlock(new BlockPos(x, y - 1, z), (rim || random.nextFloat() < 0.15f ? Blocks.DIRT : Blocks.COARSE_DIRT).defaultBlockState(),
                            flags);
                }
            }
        }
        for (int x = x0; x <= x1; x++) {
            level.setBlock(new BlockPos(x, y, cz), Tourneys.TILT.get().defaultBlockState().setValue(TiltBlock.AXIS, Direction.Axis.X),
                    Block.UPDATE_ALL);
        }
        // der Zaun ringsum (an den Enden offen), alle sechs Blöcke ein Banner der Reiche
        Realm[] realms = Realm.values();
        int bannerIndex = 0;
        for (int x = x0 - 8; x <= x1 + 8; x++) {
            for (int z : new int[] {cz - 5, cz + 5}) {
                level.setBlock(new BlockPos(x, y, z), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            }
            if ((x - x0 + 8) % 6 == 0) {
                banner(level, new BlockPos(x, y, cz - 5), realms[bannerIndex % realms.length], 0.0f);
                banner(level, new BlockPos(x, y, cz + 5), realms[(bannerIndex + 2) % realms.length], 180.0f);
                bannerIndex++;
            }
        }
        // die Tribüne im Norden: drei Stufen, darüber ein rot-weiß gestreifter Baldachin auf Pfosten
        int tx0 = cx - 7;
        int tx1 = cx + 7;
        for (int x = tx0; x <= tx1; x++) {
            for (int step = 0; step < 3; step++) {
                int z = cz - 7 - step;
                for (int h = 0; h <= step; h++) {
                    level.setBlock(new BlockPos(x, y + h, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
                }
                level.setBlock(new BlockPos(x, y + step + 1, z), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH),
                        Block.UPDATE_ALL);
            }
            for (int z = cz - 10; z <= cz - 6; z++) {
                BlockState wool = ((x - tx0) / 2) % 2 == 0 ? Blocks.WOOL.red().defaultBlockState() : Blocks.WOOL.white().defaultBlockState();
                level.setBlock(new BlockPos(x, y + 6, z), wool, Block.UPDATE_ALL);
            }
        }
        for (int x : new int[] {tx0, tx1}) {
            for (int z : new int[] {cz - 6, cz - 10}) {
                for (int h = 0; h < 6; h++) {
                    BlockPos post = new BlockPos(x, y + h, z);
                    if (level.getBlockState(post).isAir() || level.getBlockState(post).is(Blocks.SPRUCE_STAIRS)) {
                        level.setBlock(post, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        // die Zuschauer: auf der Tribüne und hinter dem Zaun im Süden
        VillageProfession[] professions = VillageProfession.values();
        int n = 0;
        for (int x = tx0 + 1; x <= tx1 - 1; x += 2) {
            int step = n % 3;
            spectator(level, professions[(n * 5) % professions.length], n % 3, x + 0.5, y + step + 1.5, cz - 7 - step + 0.5, 0.0f);
            n++;
        }
        for (int x = x0 - 2; x <= x1 + 2; x += 3) {
            double z = cz + 6.5 + (n % 2) * 0.6;
            spectator(level, professions[(n * 3) % professions.length], (n + 1) % 3, x + 0.5 + (n % 2) * 0.4, y, z, 180.0f + (n % 3 - 1) * 12.0f);
            n++;
        }
        // die Tafel an der Westecke (die bemalte Seite nach Süden)
        BlockPos at = new BlockPos(x0 - 3, y, cz - 3);
        level.setBlock(at, Tourneys.TOURNEY_BOARD.get().defaultBlockState().setValue(TourneyBoardBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        board = at;
        // die Rangliste: die Reiche ringsum kennt der Spieler, die Ritter sind ein paar Tage geritten
        ServerPlayer player = player(level);
        List<String> seen = new ArrayList<>();
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                Realm realm = RealmMap.owner(level, new BlockPos(cx + i * 1400, y, cz + j * 1400));
                if (realm != null && !realm.great() && !seen.contains(realm.id())) {
                    seen.add(realm.id());
                }
            }
        }
        player.setData(ModAttachments.REALMS_SEEN, List.copyOf(seen));
        Ranking ranking = Ranking.of(server);
        ranking.ensureRoster(seen.stream().map(Realm::byId).toList());
        long day = PlayerRealms.day(server);
        for (int d = 12; d >= 1; d--) {
            ranking.newDay(day - d, RandomSource.create(77L + d));
        }
        ranking.forgetDay(player.getUUID());
        ranking.save(server);
        // ein erfahrener Held, die Erfolge des Turniers schon errungen: sonst schöben sich ihre Meldungen und eine neue Heldenstufe
        // mitten ins Turnier
        // (Stufe 6: noch ohne Heldenkraft – deren Zeichen stünde sonst neben der Schnellleiste)
        HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(6) + 200, player.getData(ModAttachments.HERO).talents(), 0));
        for (String path : new String[] {"kingdoms/joust", "kingdoms/unhorse", "kingdoms/tourney", "kingdoms/first_knight", "kingdoms/gold"}) {
            Achievements.grant(player, path);
        }
        player.teleportTo(level, x0 - 4.5, y, cz + 1.5, java.util.Set.of(), 180.0f, 0.0f, true);
        L[0] = x0;
        L[1] = y;
        L[2] = cz;
        L[4] = x1;
        L[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Turnierplatz bei {} {} {} ({} kleinere Reiche bekannt)", cx, y, cz, seen.size());
    }
}
