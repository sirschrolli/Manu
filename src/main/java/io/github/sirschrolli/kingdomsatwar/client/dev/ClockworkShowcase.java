package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.clockwork.SpringPlateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCollapse;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonStyle;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.BrassSentinelEntity;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.ClockmakerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Das Uhrwerk im Bild ({@code uhrwerk}, 3.3.6): das Zahnradtor auf einer Bergwiese vor schroffen, verschneiten Gipfeln, drinnen die drei
 * Bauweisen – der Uhrensaal mit seiner Uhrenkammer, der Kupferstollen mit seiner Dampfkammer, das Bronzewerk –, die Zahnradkammer (ein
 * Aufziehsoldat und ein Zahnradroller lauern Falko auf, eine Sprungfeder schleudert einen Soldaten hoch), der Messingwächter und der
 * Uhrmacher, wach und mit ihren Leisten, und die Beute: der Aufziehschlüssel in der Hand, die Taschenuhr, die Trophäe.
 */
final class ClockworkShowcase {
    /** Das Zahnradtor auf der Bergwiese (hoch über dem Land). */
    private static final BlockPos GATE = new BlockPos(8300, 150, -10700);
    /** Die Nummern der vorgeführten Dungeons: A (Bronzewerk, mit Gegnern, Wächter und Endgegner), B (Uhrensaal), C (Kupferstollen). */
    private static final int A = 996;
    private static final int B = 997;
    private static final int C = 998;

    private ClockworkShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        final long[] seeds = new long[3];
        final DungeonPlan[] plans = new DungeonPlan[3];
        volatile DungeonWorlds.Dungeon full;
        // (nur Nummer und Ort: Wird ihr Abschnitt entladen, ist das alte Objekt nicht mehr der Endgegner – er wird jedes Mal frisch
        // nachgeschlagen)
        volatile java.util.UUID guardId;
        volatile java.util.UUID makerId;
        volatile Vec3 guardAt;
        volatile Vec3 makerAt;
        /** Von welcher Seite man den Uhrmacher frei sah (dorthin blickt seine Trophäe). */
        volatile Vec3 makerDir;
        volatile ServerPlayer brunhild;
        volatile ServerPlayer falko;
        /** Die Sprungfeder in der Zahnradkammer. */
        volatile BlockPos plate;
    }

    static void uhrwerk(Deque<Step> steps) {
        Stage stage = new Stage();
        // die Samen: A ein Bronzewerk mit möglichst wenigen Ebenen, oben einer Zahnradkammer und einem Messingwächter; B ein Uhrensaal mit
        // einer Uhrenkammer ohne Säulen und einer Halle; C ein Kupferstollen (gemauert, keine Höhlen) mit einer hohen Dampfkammer – dort
        // fliegt der Soldat von der Sprungfeder
        stage.seeds[0] = pick(0, 0, false, 3, true, null);
        stage.seeds[1] = pick(2, 2, true, 0, false, PLAIN);
        stage.seeds[2] = pick(1, 4, false, 0, false, HIGH);
        for (int k = 0; k < 3; k++) {
            stage.plans[k] = DungeonPlan.of(stage.seeds[k]);
            KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk: Samen {} = {}", k, stage.seeds[k]);
        }
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 5000", "weather clear",
                "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (GATE.getX() + 2000) + " " + (GATE.getY() + 6) + " " + GATE.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            long started = System.currentTimeMillis();
            try {
                build(level, stage);
                KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk gebaut: {} ms", System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Uhrwerk: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(40));

        // ---- das Zahnradtor auf der Bergwiese
        shot(steps, "uhrwerk_tor", "execute in minecraft:overworld run tp @s " + look(new Vec3(GATE.getX() + 2.5, GATE.getY() + 6.0,
                GATE.getZ() + 24.5), new Vec3(GATE.getX() + 0.5, GATE.getY() + 6.5, GATE.getZ() - 4.0)), 60);
        shot(steps, "uhrwerk_tor_schraeg", "execute in minecraft:overworld run tp @s " + look(new Vec3(GATE.getX() + 12.5, GATE.getY() + 5.0,
                GATE.getZ() + 17.5), new Vec3(GATE.getX() + 0.5, GATE.getY() + 4.5, GATE.getZ() - 1.5)), 25);
        shot(steps, "uhrwerk_tor_nah", "execute in minecraft:overworld run tp @s " + look(new Vec3(GATE.getX() - 6.5, GATE.getY() + 3.2,
                GATE.getZ() + 10.5), new Vec3(GATE.getX() + 0.5, GATE.getY() + 2.6, GATE.getZ() - 1.0)), 25);

        // ---- die drei Bauweisen: der Uhrensaal mit seiner Uhrenkammer (das große Zifferblatt hängt an der stillen Wand – von allen vier
        // Seiten), der Kupferstollen mit seiner Dampfkammer, das Bronzewerk
        String dim = DungeonTheme.CLOCKWORK.level().identifier().toString();
        Room clocks = first(stage.plans[1], Kind.CHAMBER, 2, true, PLAIN);
        if (clocks != null) {
            shot(steps, "uhrwerk_uhrenkammer_n", cell(dim, B, clocks, 7.0, 2.4, 12.6, 7.0, 2.0, 1.0), 40);
            shot(steps, "uhrwerk_uhrenkammer_s", cell(dim, B, clocks, 7.0, 2.4, 1.4, 7.0, 2.0, 13.0), 20);
            shot(steps, "uhrwerk_uhrenkammer_w", cell(dim, B, clocks, 12.6, 2.4, 7.0, 1.0, 2.0, 7.0), 20);
            shot(steps, "uhrwerk_uhrenkammer_o", cell(dim, B, clocks, 1.4, 2.4, 7.0, 13.0, 2.0, 7.0), 20);
        }
        Room saal = first(stage.plans[1], Kind.HALL, -1, false, null);
        if (saal != null) {
            hallShot(steps, stage, "uhrwerk_uhrensaal", B, saal);
        }
        Room steam = first(stage.plans[2], Kind.CHAMBER, 4, true, HIGH);
        if (steam != null) {
            shot(steps, "uhrwerk_dampfkammer", cell(dim, C, steam, 7.0, 2.6, 12.6, 7.0, 1.2, 3.0), 30);
            shot(steps, "uhrwerk_dampfkammer2", cell(dim, C, steam, 12.6, 2.6, 7.0, 3.0, 1.2, 7.0), 20);
        }
        Room stollen = first(stage.plans[2], Kind.HALL, -1, false, null);
        if (stollen != null) {
            hallShot(steps, stage, "uhrwerk_kupferstollen", C, stollen);
        }
        Room werk = first(stage.plans[0], Kind.HALL, -1, false, null);
        if (werk != null) {
            hallShot(steps, stage, "uhrwerk_bronzewerk", A, werk);
        }

        // ---- die Zahnradkammer: ein Aufziehsoldat und ein Zahnradroller lauern Falko auf
        Room gears = first(stage.plans[0], Kind.CHAMBER, 0, true, null);
        if (gears != null) {
            steps.add(Step.server(level -> stageGears(level, stage, gears)));
            shot(steps, "uhrwerk_kammer", cell(dim, A, gears, 10.2, 2.3, 3.2, 7.0, 1.0, 8.2), 30);
        }
        // ---- in der hohen Dampfkammer schleudert eine Sprungfeder einen Aufziehsoldaten hoch (die Welt hält an, während er fliegt)
        if (steam != null) {
            steps.add(Step.server(level -> placeForSpring(level, stage, C, steam)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.waitForChunks(600));
            for (int k = 0; k < 2; k++) {
                int at = k == 0 ? 5 : 9;
                String name = k == 0 ? "uhrwerk_feder" : "uhrwerk_feder2";
                steps.add(Step.server(level -> spring(level, stage, at)));
                steps.add(Step.frozen());
                steps.add(Step.waitTicks(6));
                steps.add(Step.screenshot(name));
                steps.add(Step.thaw());
                steps.add(Step.waitTicks(40));
            }
        }

        // ---- der Messingwächter, wach und mit Leiste – dann sein Sägeriss (erst hin, damit seine Gegend samt ihm geladen ist)
        steps.add(Step.server(level -> banish(level, stage, gears == null ? null : center(A, gears))));
        steps.add(Step.hud(true));
        approach(steps, stage, false);
        steps.add(Step.server(level -> stageBoss(level, stage, false)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("uhrwerk_waechter"));
        // (für den Sägeriss tritt Brunhild zur Seite: So läuft die Spur quer durchs Bild, und man sieht die Zahnräder von vorn)
        steps.add(Step.server(level -> aside(level, stage)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> art(level, stage, false, "saw_rift", stage.brunhild, 26)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("uhrwerk_waechter_kunst"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> art(level, stage, false, "steam_vents", stage.falko, 28)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("uhrwerk_waechter_kunst2"));
        steps.add(Step.thaw());

        // ---- der Uhrmacher in seiner Halle – dann der Zahnradregen (der Wächter geht vorher, samt seinen Rollern)
        steps.add(Step.server(level -> banish(level, stage, stage.guardAt)));
        approach(steps, stage, true);
        steps.add(Step.server(level -> stageBoss(level, stage, true)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
        steps.add(Step.screenshot("uhrwerk_uhrmacher"));
        // der Zahnradregen: die Welt hält an, als die ersten Zahnräder stecken und die nächsten noch fallen
        steps.add(Step.server(level -> art(level, stage, true, "cog_rain", stage.falko, 24)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("uhrwerk_uhrmacher_kunst"));
        steps.add(Step.thaw());
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getServer().overworld().getGameTime() + 7)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("uhrwerk_uhrmacher_kunst_b"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(50));
        // der Zeitstillstand: eine goldene Blase um Brunhild
        steps.add(Step.server(level -> art(level, stage, true, "time_stop", stage.brunhild, 30)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("uhrwerk_uhrmacher_kunst2"));
        steps.add(Step.thaw());

        // ---- die Beute: der Uhrmacher ist gefallen – Trophäe, Aufziehschlüssel, Taschenuhr
        steps.add(Step.server(level -> loot(level, stage)));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        // (bis er gefallen ist und die Meldungen – neue Gegend, Erfolg – wieder verschwunden sind)
        steps.add(Step.waitTicks(140));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("uhrwerk_beute"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("uhrwerk_beute_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("uhrwerk_beute_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
        steps.add(Step.server(level -> {
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                if (guest != null) {
                    ShowcaseGuest.leave(level, guest);
                }
            }
        }));
        steps.add(Step.quit());
    }

    private static void shot(Deque<Step> steps, String name, String command, int wait) {
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(command)));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    /** Hohe Kammern ohne Säulen in der Mitte (dort hat ein fliegender Soldat Platz). */
    private static final java.util.Set<DungeonForms.Form> HIGH = java.util.EnumSet.of(DungeonForms.Form.TALL, DungeonForms.Form.CROSS_VAULT,
            DungeonForms.Form.BARREL_VAULT, DungeonForms.Form.ARCADE);
    /** Kammern ohne frei stehende Säulen, Galerien oder Schutt (dort verstellt nichts den Blick). */
    private static final java.util.Set<DungeonForms.Form> PLAIN = java.util.EnumSet.of(DungeonForms.Form.BOX, DungeonForms.Form.TALL,
            DungeonForms.Form.CROSS_VAULT, DungeonForms.Form.BARREL_VAULT, DungeonForms.Form.ARCADE, DungeonForms.Form.BEAMS);

    /**
     * Ein Samen für das Uhrwerk: in der Bauweise {@code build} (−1: egal), nicht als Höhle, oben eine Kammer mit Einrichtung
     * {@code furnish} (nicht in der Mitte bebaut, in einer der Formen {@code forms}), {@code hall}: dazu eine Halle; höchstens
     * {@code maxFloors} Ebenen (0: egal); {@code sentinel}: auf einer der Ebenen wacht ein Messingwächter (nicht der Kettenfürst oder der
     * Minotaurus).
     */
    private static long pick(int build, int furnish, boolean hall, int maxFloors, boolean sentinel, java.util.Set<DungeonForms.Form> forms) {
        long best = 0x3360_0000L;
        int bestFloors = Integer.MAX_VALUE;
        for (int k = 0; k < 20000; k++) {
            long seed = 0x3360_0000L + (build + 2) * 1_000_003L + k * 7919L;
            if (build >= 0 && DungeonStyle.buildOf(seed) != build) {
                continue;
            }
            DungeonPlan plan = DungeonPlan.of(seed);
            if (plan.grid > 13 || maxFloors > 0 && plan.floors > maxFloors || plan.shape == io.github.sirschrolli.kingdomsatwar.dungeon.DungeonShape.CAVES) {
                continue;
            }
            if (first(plan, Kind.CHAMBER, furnish, true, forms) == null || hall && first(plan, Kind.HALL, -1, false, null) == null) {
                continue;
            }
            if (sentinel && !sentinelGuards(seed, plan)) {
                continue;
            }
            if (maxFloors == 0) {
                return seed;
            }
            if (plan.floors < bestFloors) {
                bestFloors = plan.floors;
                best = seed;
                if (plan.floors <= 2) {
                    return seed;
                }
            }
        }
        return best;
    }

    /**
     * Wacht auf einer der Ebenen (alle außer der letzten) ein Messingwächter? (Die Wächter des Uhrwerks wechseln sich ab: Messingwächter,
     * Kettenfürst, Messingwächter, Minotaurus – verschoben um den Samen, wie im Einrichter.)
     */
    private static boolean sentinelGuards(long seed, DungeonPlan plan) {
        int shift = (int) Math.floorMod(seed >>> 13, 4L);
        for (int floor = 0; floor < plan.floors - 1; floor++) {
            if ((floor + shift) % 4 % 2 == 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Der erste Raum dieser Art auf der obersten Ebene ({@code furnish} ≥ 0: mit dieser Einrichtung; {@code open}: ohne Mittelbau;
     * {@code forms}: in einer dieser Formen, {@code null}: egal).
     */
    private static Room first(DungeonPlan plan, Kind kind, int furnish, boolean open, java.util.Set<DungeonForms.Form> forms) {
        for (Room room : plan.rooms(0)) {
            if (room.kind != kind || room.cells() != 1 && kind == Kind.CHAMBER) {
                continue;
            }
            if (furnish >= 0 && Math.floorMod(room.furnish, DungeonForms.furnishings(kind)) != furnish) {
                continue;
            }
            if (open && room.form.center || forms != null && !forms.contains(room.form)) {
                continue;
            }
            return room;
        }
        return null;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    /** Die Gipfel hinter dem Tor: Mitte (x, z, vom Tor aus), Höhe, Halbmesser. */
    private static final double[][] PEAKS = {
            {-30.0, -56.0, 36.0, 22.0}, {2.0, -70.0, 48.0, 28.0}, {32.0, -58.0, 34.0, 20.0}, {-12.0, -44.0, 20.0, 12.0}, {17.0, -42.0, 18.0, 11.0},
            {-52.0, -40.0, 22.0, 16.0}, {54.0, -40.0, 20.0, 15.0}, {-62.0, -8.0, 16.0, 14.0}, {64.0, -6.0, 14.0, 13.0}};

    private static void build(ServerLevel overworld, Stage stage) {
        RandomSource random = RandomSource.create(3306L);
        // die Bergwiese: Erde, obenauf Gras – nur selten ein Fleck Stein, Kies oder grobe Erde
        fill(overworld, GATE.offset(-72, -6, -96), GATE.offset(72, -2, 40), Blocks.DIRT.defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(GATE.offset(-72, -1, -96), GATE.offset(72, -1, 40))) {
            double x = pos.getX() - GATE.getX();
            double z = pos.getZ() - GATE.getZ();
            double n = Math.sin(x * 0.29 + 0.7) + Math.cos(z * 0.33 - 1.1) + Math.sin((x - z) * 0.17) + 0.4 * (random.nextDouble() - 0.5);
            BlockState ground = n > 2.35 ? Blocks.STONE.defaultBlockState() : n < -2.45 ? Blocks.GRAVEL.defaultBlockState()
                    : n < -2.2 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
            overworld.setBlock(pos, ground, Block.UPDATE_CLIENTS);
        }
        fill(overworld, GATE.offset(-34, 0, -30), GATE.offset(34, 20, 30), Blocks.AIR.defaultBlockState());
        // die Gipfel hinter dem Tor und zu den Seiten: Stein, an den Flanken Andesit und Tuff, unten Gras, oben Schnee
        for (int x = -72; x <= 72; x++) {
            for (int z = -96; z <= 40; z++) {
                if (z > -27 && Math.abs(x) < 46) {
                    continue;
                }
                double height = 0.0;
                for (double[] peak : PEAKS) {
                    double d = Math.sqrt((x - peak[0]) * (x - peak[0]) + (z - peak[1]) * (z - peak[1])) / peak[3];
                    if (d < 1.0) {
                        height = Math.max(height, peak[2] * Math.pow(1.0 - d, 1.15));
                    }
                }
                // (schroff: Grate und Rinnen)
                height += 1.6 * Math.sin(x * 0.41 + z * 0.23) + 1.1 * Math.cos(x * 0.19 - z * 0.37);
                int top = (int) Math.round(height);
                if (top <= 0) {
                    continue;
                }
                for (int y = 0; y < top; y++) {
                    double r = random.nextDouble();
                    BlockState rock = r < 0.12 ? Blocks.ANDESITE.defaultBlockState() : r < 0.18 ? Blocks.TUFF.defaultBlockState()
                            : Blocks.STONE.defaultBlockState();
                    overworld.setBlock(GATE.offset(x, y, z), rock, Block.UPDATE_CLIENTS);
                }
                BlockState cap;
                if (top >= 15) {
                    cap = Blocks.SNOW_BLOCK.defaultBlockState();
                } else if (top >= 11) {
                    cap = random.nextInt(3) == 0 ? Blocks.SNOW_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState();
                } else if (top >= 5) {
                    int r = random.nextInt(6);
                    cap = r < 2 ? Blocks.STONE.defaultBlockState() : r < 3 ? Blocks.GRAVEL.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
                } else {
                    cap = Blocks.GRASS_BLOCK.defaultBlockState();
                }
                overworld.setBlock(GATE.offset(x, top - 1, z), cap, Block.UPDATE_CLIENTS);
                if (top >= 13) {
                    overworld.setBlock(GATE.offset(x, top, z), Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        SitePiece gate = SiteSamples.dungeon(GATE, DungeonTheme.CLOCKWORK);
        gate.postProcess(overworld, overworld.structureManager(), overworld.getChunkSource().getGenerator(), overworld.getRandom(),
                BoundingBox.fromCorners(GATE.offset(-18, -12, -26), GATE.offset(18, 16, 16)), ChunkPos.containing(GATE), GATE);
        // Fichten zu beiden Seiten und an den Hängen (nicht vor dem Tor und nicht auf dem Hügel), dazwischen Felsbrocken
        var features = overworld.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.FEATURE);
        List<BlockPos> trees = new ArrayList<>();
        for (int k = 0; k < 1500 && trees.size() < 64; k++) {
            int x = random.nextInt(140) - 70;
            int z = random.nextInt(130) - 92;
            if (Math.abs(x) < 18 && z > -28 && z < 26) {
                continue;
            }
            BlockPos at = surface(overworld, GATE.offset(x, 0, z));
            if (at == null || at.getY() - GATE.getY() > 12 || trees.stream().anyMatch(t -> t.distSqr(at) < 25.0)
                    || !overworld.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                continue;
            }
            if (features.getOrThrow(net.minecraft.data.worldgen.features.TreeFeatures.SPRUCE).value().place(overworld,
                    overworld.getChunkSource().getGenerator(), random, at)) {
                trees.add(at);
            }
        }
        for (int k = 0; k < 7; k++) {
            int x = (random.nextBoolean() ? 1 : -1) * (14 + random.nextInt(26));
            int z = random.nextInt(50) - 26;
            BlockPos at = surface(overworld, GATE.offset(x, 0, z));
            if (at != null && at.getY() - GATE.getY() <= 2) {
                features.getOrThrow(net.minecraft.data.worldgen.features.MiscOverworldFeatures.FOREST_ROCK).value().place(overworld,
                        overworld.getChunkSource().getGenerator(), random, at);
            }
        }
        // Blumen der Bergwiese und Gras (nicht auf dem Weg)
        BlockState[] flowers = {Blocks.CORNFLOWER.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.ALLIUM.defaultBlockState(),
                Blocks.DANDELION.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState()};
        for (int k = 0; k < 1100; k++) {
            int x = random.nextInt(120) - 60;
            int z = random.nextInt(68) - 28;
            if (Math.abs(x) < 4 && z > -2) {
                continue;
            }
            BlockPos at = GATE.offset(x, 0, z);
            if (!overworld.getBlockState(at).isAir() || !overworld.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                continue;
            }
            int r = random.nextInt(10);
            BlockState plant = r < 5 ? Blocks.SHORT_GRASS.defaultBlockState() : r < 6 ? Blocks.FERN.defaultBlockState() : flowers[random.nextInt(flowers.length)];
            overworld.setBlock(at, plant, Block.UPDATE_CLIENTS);
        }

        List<CompletableFuture<?>> pending = new ArrayList<>();
        lightOf(overworld, GATE.offset(0, 0, -28), 76, pending);
        ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), DungeonTheme.CLOCKWORK);
        if (realm == null) {
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        int[] indices = {A, B, C};
        for (int k = 0; k < 3; k++) {
            DungeonWorlds.Dungeon dungeon = worlds.createAt(indices[k], overworld.dimension(), GATE.offset(200 + k * 40, 0, 0), DungeonTheme.CLOCKWORK,
                    stage.seeds[k], DungeonBane.CAT_EYES);
            DungeonPlan plan = dungeon.plan();
            if (k == 0) {
                // mit allem: Gegner, Wächter, Endgegner (die gewöhnlichen Gegner gehen wieder)
                DungeonWorlds.build(realm, dungeon, plan.floors - 1);
                stage.full = dungeon;
            } else {
                DungeonWorlds.buildBare(realm, dungeon, 0);
            }
            BlockPos corner = DungeonRealm.corner(dungeon.index());
            int half = plan.grid * DungeonRealm.CELL / 2;
            lightOf(realm, corner.offset(half, DungeonRealm.TOP_Y, half), half + 8, pending);
            KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk {}: Bauweise {}, {}", dungeon.index(), DungeonStyle.buildOf(stage.seeds[k]),
                    plan.describe());
        }
        worlds.save(overworld.getServer());
        DungeonWorlds.Dungeon full = stage.full;
        if (full != null) {
            BlockPos corner = DungeonRealm.corner(full.index());
            int size = full.plan().grid * DungeonRealm.CELL;
            AABB box = new AABB(corner.getX(), DungeonRealm.floorY(full.plan().floors - 1) - 8, corner.getZ(), corner.getX() + size + 1,
                    DungeonRealm.floorY(0) + 20, corner.getZ() + size + 1);
            for (Mob mob : realm.getEntitiesOfClass(Mob.class, box)) {
                if (mob instanceof BrassSentinelEntity sentinel && stage.guardId == null) {
                    stage.guardId = sentinel.getUUID();
                    stage.guardAt = sentinel.position();
                } else if (mob instanceof ClockmakerEntity maker && stage.makerId == null) {
                    stage.makerId = maker.getUUID();
                    stage.makerAt = maker.position();
                } else if (mob.entityTags().contains(DungeonFurnisher.MOB_TAG) && !mob.entityTags().contains(DungeonFurnisher.BOSS_TAG)) {
                    mob.discard();
                }
            }
            KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk: Messingwächter bei {}, Uhrmacher bei {}", stage.guardAt, stage.makerAt);
            Vec3 arrival = Vec3.atBottomCenterOf(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder.arrival(full.index(), full.plan()));
            stage.brunhild = ShowcaseGuest.join(realm, "Brunhild", arrival.add(1.5, 0.0, 2.0), 0.0f, new ItemStack(Items.IRON_SWORD),
                    GameType.SURVIVAL);
            stage.falko = ShowcaseGuest.join(realm, "Falko", arrival.add(-1.5, 0.0, 2.0), 0.0f, new ItemStack(Items.BOW), GameType.SURVIVAL);
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                guest.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 900, 4, false, false));
                guest.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                guest.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** Der oberste freie Platz über festem Boden bei dieser Säule (vom Tor bis 40 darüber); {@code null}: keiner. */
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        for (int y = 40; y >= -1; y--) {
            BlockPos pos = new BlockPos(column.getX(), GATE.getY() + y, column.getZ());
            if (level.getBlockState(pos).isAir() && !level.getBlockState(pos.below()).isAir()) {
                return pos;
            }
        }
        return null;
    }

    /** Die Mitte eines Raums von A (auf seinem Boden). */
    private static Vec3 center(int index, Room room) {
        BlockPos corner = DungeonRealm.corner(index);
        return new Vec3(corner.getX() + room.i0 * DungeonRealm.CELL + 7.0, DungeonRealm.floorY(room.floor),
                corner.getZ() + room.j0 * DungeonRealm.CELL + 7.0);
    }

    /**
     * In der Zahnradkammer: Falko steht im Raum, ein Aufziehsoldat rückt ihm auf den Leib, ein Zahnradroller kommt von der Seite; zwischen
     * ihnen liegt eine Sprungfeder.
     */
    private static void stageGears(ServerLevel level, Stage stage, Room room) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
        if (realm == null) {
            return;
        }
        BlockPos corner = DungeonRealm.corner(A);
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        // (im Kreativmodus beachten ihn die Gegner nicht: So greift keiner an, bevor wir es wollen)
        if (stage.falko != null) {
            stage.falko.setGameMode(GameType.CREATIVE);
            place(realm, stage.falko, new Vec3(x0 + 9.6, y0, z0 + 10.6), 150.0f);
            stage.falko.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        }
        spawn(realm, ModEntities.CLOCKWORK_SOLDIER::get, new Vec3(x0 + 8.4, y0, z0 + 7.4), 25.0f);
        spawn(realm, ModEntities.GEAR_ROLLER::get, new Vec3(x0 + 5.4, y0, z0 + 8.6), 300.0f);
        // die Sprungfeder: links vorn in der Kammer
        plateIn(realm, A, room);
        tp(level, self(level, stage), new Vec3(x0 + 10.2, y0 + 2.3, z0 + 3.2), new Vec3(x0 + 7.0, y0 + 1.0, z0 + 8.2));
    }

    /** Legt eine Sprungfeder links vorn in die Kammer, wo der Boden trägt und darüber Platz ist ({@code null}: nirgends). */
    private static BlockPos plateIn(ServerLevel realm, int index, Room room) {
        BlockPos corner = DungeonRealm.corner(index);
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        for (double[] spot : new double[][] {{4.5, 5.0}, {5.0, 4.5}, {4.0, 6.0}, {6.0, 4.0}, {3.5, 5.5}, {5.5, 3.5}, {4.5, 7.5}, {7.5, 4.5}}) {
            BlockPos pos = BlockPos.containing(x0 + spot[0], y0 + 0.1, z0 + spot[1]);
            if (realm.getBlockState(pos).isAir() && realm.getBlockState(pos.above()).isAir() && realm.getBlockState(pos.above(2)).isAir()
                    && realm.getBlockState(pos.above(3)).isAir() && realm.getBlockState(pos.below()).isFaceSturdy(realm, pos.below(), Direction.UP)) {
                realm.setBlock(pos, ClockworkGear.SPRING_PLATE.get().defaultBlockState(), Block.UPDATE_ALL);
                KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk: Sprungfeder in {} bei {}", index, pos);
                return pos;
            }
        }
        return null;
    }

    /**
     * Für den Sprung: Falko tritt zur Seite (er sieht zu), die Kamera steht schräg gegenüber der Feder, etwas tiefer, und blickt über sie
     * hinauf – dorthin, wo der Soldat gleich fliegt.
     */
    private static void placeForSpring(ServerLevel level, Stage stage, int index, Room room) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
        if (realm == null) {
            return;
        }
        BlockPos plate = plateIn(realm, index, room);
        stage.plate = plate;
        if (plate == null) {
            return;
        }
        if (stage.falko != null) {
            stage.falko.setGameMode(GameType.CREATIVE);
            stage.falko.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        }
        BlockPos corner = DungeonRealm.corner(index);
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        place(realm, stage.falko, new Vec3(x0 + 11.2, y0, z0 + 5.4), 90.0f);
        Vec3 target = new Vec3(plate.getX() + 2.6, y0 + 3.0, plate.getZ() + 1.2);
        Vec3 eye = null;
        for (double[] c : new double[][] {{5.6, 2.0, 12.6}, {4.6, 2.0, 12.4}, {6.6, 2.2, 12.6}, {5.6, 1.7, 11.6}, {3.6, 2.0, 12.0},
                {7.6, 2.0, 12.0}, {5.6, 2.4, 10.6}}) {
            Vec3 e = new Vec3(x0 + c[0], y0 + c[1], z0 + c[2]);
            if (free(realm, e) && free(realm, e.add(0.0, -0.6, 0.0)) && sees(realm, e, target)) {
                eye = e;
                break;
            }
        }
        if (eye == null) {
            eye = new Vec3(x0 + 7.0, y0 + 2.2, z0 + 11.0);
        }
        tp(level, self(level, stage), eye, target);
    }

    /**
     * Ein Aufziehsoldat tritt auf die Sprungfeder: Sie schleudert ihn hoch und quer durch die Kammer; {@code freeze} Ticks später hält die
     * Welt an (er hängt in der Luft).
     */
    private static void spring(ServerLevel level, Stage stage, int freeze) {
        // (auch wenn keine Feder liegt: sonst wartete der nächste Schritt vergeblich auf die angehaltene Welt)
        ShowcaseRunner.freezeAt(level.getServer().overworld().getGameTime() + freeze);
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
        BlockPos plate = stage.plate;
        if (realm == null || plate == null) {
            return;
        }
        // (die Feder ist gespannt – war sie es noch nicht, jetzt)
        BlockState state = ClockworkGear.SPRING_PLATE.get().defaultBlockState();
        realm.setBlock(plate, state, Block.UPDATE_ALL);
        // (mit eigenem Willen, sonst flöge er nicht; er blickt quer durch die Kammer, nach Osten – dorthin fliegt er)
        Mob soldier = ModEntities.CLOCKWORK_SOLDIER.get().create(realm, EntitySpawnReason.COMMAND);
        if (soldier == null) {
            return;
        }
        soldier.snapTo(plate.getX() + 0.5, plate.getY() + 0.25, plate.getZ() + 0.5, -70.0f, 0.0f);
        soldier.setYHeadRot(-70.0f);
        soldier.setYBodyRot(-70.0f);
        soldier.setPersistenceRequired();
        realm.addFreshEntity(soldier);
        SpringPlateBlock.launch(realm, plate, state, soldier);
    }

    /** Brunhild tritt neben den Wächter (quer zum Blick der Kamera, auf festen Boden). */
    private static void aside(ServerLevel level, Stage stage) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
        if (realm == null || stage.brunhild == null) {
            return;
        }
        Mob boss = boss(realm, stage, false);
        ServerPlayer self = self(level, stage);
        if (boss == null || self == null) {
            return;
        }
        Vec3 toCamera = self.position().subtract(boss.position()).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 side = new Vec3(toCamera.z, 0.0, -toCamera.x);
        for (double reach : new double[] {6.5, 5.5, 7.5, 4.5}) {
            for (int sign : new int[] {1, -1}) {
                Vec3 spot = ground(realm, boss.position().add(side.scale(sign * reach)).add(toCamera.scale(1.5)));
                if (spot != null && sees(realm, boss.position().add(0.0, 1.0, 0.0), spot.add(0.0, 1.0, 0.0))) {
                    float yaw = (float) (Math.atan2(-sign * side.z, -sign * side.x) * 180.0 / Math.PI) - 90.0f;
                    place(realm, stage.brunhild, spot, yaw);
                    return;
                }
            }
        }
    }

    /** Ein Wesen ohne eigenen Willen, mit Blick nach {@code yaw}. */
    private static Mob spawn(ServerLevel realm, Supplier<? extends EntityType<? extends Mob>> type, Vec3 at, float yaw) {
        Mob mob = type.get().create(realm, EntitySpawnReason.COMMAND);
        if (mob == null) {
            return null;
        }
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        realm.addFreshEntity(mob);
        return mob;
    }

    /** Erst hin, über den Endgegner: Seine Gegend wird geladen – und mit ihr er selbst. */
    private static void approach(Deque<Step> steps, Stage stage, boolean maker) {
        steps.add(Step.server(level -> {
            Vec3 at = maker ? stage.makerAt : stage.guardAt;
            if (at != null) {
                tp(level, self(level, stage), at.add(0.0, 3.0, 0.0), at.add(1.0, 0.0, 0.0));
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
    }

    /** Der Endgegner, frisch nachgeschlagen: unter seiner Nummer, sonst der nächste seiner Art bei seinem Ort ({@code null}: keiner). */
    private static Mob boss(ServerLevel realm, Stage stage, boolean maker) {
        java.util.UUID id = maker ? stage.makerId : stage.guardId;
        Class<? extends Mob> type = maker ? ClockmakerEntity.class : BrassSentinelEntity.class;
        if (id != null && realm.getEntity(id) instanceof Mob mob && type.isInstance(mob) && mob.isAlive()) {
            return mob;
        }
        Vec3 near = maker ? stage.makerAt : stage.guardAt;
        if (near == null) {
            return null;
        }
        List<? extends Mob> found = realm.getEntitiesOfClass(type, AABB.ofSize(near, 80.0, 30.0, 80.0), e -> e.isAlive());
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Alle Gegner um diesen Ort gehen (ohne Tod und Beute). */
    private static void banish(ServerLevel level, Stage stage, Vec3 near) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
        if (realm == null || near == null) {
            return;
        }
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, AABB.ofSize(near, 60.0, 20.0, 60.0))) {
            mob.discard();
        }
        for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
            if (guest != null) {
                guest.setGameMode(GameType.SURVIVAL);
                guest.removeEffect(MobEffects.SLOWNESS);
                guest.removeEffect(MobEffects.WEAKNESS);
            }
        }
    }

    /**
     * Ein Endgegner erwacht; die beiden Gefährten stehen vor ihm, die Kamera hinter ihnen – dort, von wo man ihn und beide frei sieht
     * (zuerst von der Mitte seiner Halle her, sonst aus einer anderen Richtung, auch schräg). Er selbst bleibt stehen, wo er ist (sonst
     * ginge er hinter eine Säule); seine Künste wirkt er weiter.
     */
    private static void stageBoss(ServerLevel level, Stage stage, boolean maker) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
        if (realm == null || stage.full == null) {
            return;
        }
        Mob boss = boss(realm, stage, maker);
        if (boss == null) {
            KingdomsAtWar.LOGGER.warn("[Showcase] Uhrwerk: kein {} gefunden", maker ? "Uhrmacher" : "Messingwächter");
            return;
        }
        Vec3 at = boss.position();
        Room room = roomAt(stage.full.plan(), at);
        BlockPos corner = DungeonRealm.corner(A);
        // die Halle (innen, mit Abstand zu den Wänden)
        double rx0 = at.x - 6.0;
        double rx1 = at.x + 6.0;
        double rz0 = at.z - 6.0;
        double rz1 = at.z + 6.0;
        Vec3 toCenter = Vec3.directionFromRotation(0.0f, boss.getYRot());
        if (room != null) {
            rx0 = corner.getX() + room.i0 * DungeonRealm.CELL + 2.0;
            rx1 = corner.getX() + (room.i1 + 1) * DungeonRealm.CELL - 2.0;
            rz0 = corner.getZ() + room.j0 * DungeonRealm.CELL + 2.0;
            rz1 = corner.getZ() + (room.j1 + 1) * DungeonRealm.CELL - 2.0;
            Vec3 d = new Vec3((rx0 + rx1) / 2.0 - at.x, 0.0, (rz0 + rz1) / 2.0 - at.z);
            if (d.lengthSqr() >= 4.0) {
                toCenter = d;
            }
        }
        // (beide sind gut drei Blöcke groß: die Kamera etwas über ihrer Brust, der Blick auf ihre Augen)
        double[] heights = {4.2, 3.4, 2.7};
        double height = heights[0];
        double look = 2.4;
        Vec3 head = at.add(0.0, look, 0.0);
        Vec3 dir = null;
        Vec3 eye = null;
        Vec3[] guests = null;
        // (je Richtung der weiteste freie Platz in der Halle, notfalls etwas tiefer; am besten weit weg und von vorn: Der Wächter blickt
        // vom Podest den Läufer hinab in seine Halle. Verdeckt ihn von dort eine Säule halb, tritt er auf seinem Podest einen Schritt zur
        // Seite.)
        Vec3 front = maker ? toCenter : facing(realm, boss);
        List<Vec3> order = directions(front);
        double[] box = {rx0, rx1, rz0, rz1};
        Vec3 lateral = new Vec3(front.z, 0.0, -front.x).normalize();
        StringBuilder why = new StringBuilder();
        View view = null;
        // (der Wächter darf dafür von seinem Podest den Läufer hinab treten oder einen Schritt zur Seite – nie in eine Säule)
        double[][] moves = maker ? new double[][] {{0.0, 0.0}}
                : new double[][] {{0.0, 0.0}, {0.0, 1.0}, {0.0, -1.0}, {2.0, 0.0}, {3.0, 0.0}, {2.0, 1.0}, {2.0, -1.0}, {4.0, 0.0}};
        Vec3 ahead = front.normalize();
        for (double[] move : moves) {
            why.append(String.format(Locale.ROOT, " {Schritt %.0f/%.0f}", move[0], move[1]));
            Vec3 spot = move[0] == 0.0 && move[1] == 0.0 ? at : settle(realm, boss, at.add(ahead.scale(move[0])).add(lateral.scale(move[1])), at);
            if (spot == null) {
                why.append(" kein Platz");
                continue;
            }
            View v = view(realm, boss, spot, look, heights, order, box, 7.5, why);
            double penalty = 0.3 * move[0] + 0.6 * Math.abs(move[1]);
            if (v != null && (view == null || v.score() - penalty > view.score())) {
                view = new View(v.dir(), v.eye(), v.guests(), v.score() - penalty, spot);
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk: Blicke auf {}:{}", boss.getName().getString(), why);
        if (view != null) {
            dir = view.dir();
            eye = view.eye();
            guests = view.guests();
            if (view.spot().distanceToSqr(at) > 0.01) {
                at = view.spot();
                head = at.add(0.0, look, 0.0);
                boss.teleportTo(at.x, at.y, at.z);
            }
        }
        if (dir == null) {
            // (nirgends ganz frei: die Hauptachse zur Mitte der Halle)
            dir = directions(toCenter).getFirst();
            Vec3 side = new Vec3(dir.z, 0.0, -dir.x);
            Vec3 far = at.add(dir.scale(11.0));
            eye = new Vec3(Math.clamp(far.x, rx0, rx1), at.y + height, Math.clamp(far.z, rz0, rz1));
            guests = new Vec3[] {at.add(dir.scale(4.2)).add(side.scale(1.6)), at.add(dir.scale(4.8)).add(side.scale(-1.7))};
            KingdomsAtWar.LOGGER.warn("[Showcase] Uhrwerk: kein freier Blick auf {}", boss.getName().getString());
        }
        if (maker) {
            stage.makerDir = dir;
        }
        float toBoss = (float) (Math.atan2(dir.z, dir.x) * 180.0 / Math.PI) + 90.0f;
        place(realm, stage.brunhild, guests[0], toBoss);
        place(realm, stage.falko, guests[1], toBoss);
        if (stage.falko != null) {
            stage.falko.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        }
        boss.setYRot(toBoss + 180.0f);
        boss.setYHeadRot(toBoss + 180.0f);
        boss.setYBodyRot(toBoss + 180.0f);
        AttributeInstance speed = boss.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.0);
        }
        boss.getNavigation().stop();
        if (boss instanceof MiniBoss mini) {
            mini.miniBoss().wake(realm, stage.brunhild);
            // (keine Kunst von selbst, bis wir sie rufen)
            mini.miniBoss().hold(600);
        }
        tp(level, self(level, stage), eye, head);
        KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk: {} bei {}, Raum {}, Blick aus {} ({})", boss.getName().getString(), at,
                room == null ? "?" : room.kind, eye, dir);
    }

    /** Ein Blick auf den Endgegner: aus welcher Richtung, von wo, wo die Gefährten stehen, wie gut – und wo er dafür steht. */
    private record View(Vec3 dir, Vec3 eye, Vec3[] guests, double score, Vec3 spot) {}

    /**
     * Der beste Blick auf den Endgegner, wenn er bei {@code at} steht ({@code null}: keiner frei): je Richtung der weiteste freie Platz
     * in der Halle (innerhalb {@code box}: x0, x1, z0, z1), in einer der Höhen; man sieht ihn ganz – Kopf, Schultern, Hüften – und beide
     * Gefährten vor ihm.
     */
    private static View view(ServerLevel realm, Mob boss, Vec3 at, double look, double[] heights, List<Vec3> order, double[] box, double maxReach,
            StringBuilder why) {
        double tall = boss.getBbHeight();
        double wide = Math.max(0.75, boss.getBbWidth() / 2.0 + 0.3);
        Vec3 head = at.add(0.0, look, 0.0);
        View best = null;
        // (zur Not ein Blick, bei dem man ihn ganz sieht, aber einen der Gefährten nicht)
        View backup = null;
        for (int n = 0; n < order.size(); n++) {
            Vec3 d = order.get(n);
            Vec3 side = new Vec3(d.z, 0.0, -d.x);
            Vec3 g1 = ground(realm, at.add(d.scale(4.2)).add(side.scale(1.6)));
            Vec3 g2 = ground(realm, at.add(d.scale(4.8)).add(side.scale(-1.7)));
            why.append(String.format(Locale.ROOT, " [%.1f %.1f]", d.x, d.z));
            if (g1 == null || g2 == null) {
                why.append(" kein Stand");
                continue;
            }
            Vec3[] body = {head, at.add(0.0, tall * 0.85, 0.0), at.add(side.scale(wide)).add(0.0, tall * 0.65, 0.0),
                    at.add(side.scale(-wide)).add(0.0, tall * 0.65, 0.0), at.add(side.scale(wide * 0.7)).add(0.0, tall * 0.35, 0.0),
                    at.add(side.scale(-wide * 0.7)).add(0.0, tall * 0.35, 0.0)};
            boolean found = false;
            String reason = " außerhalb";
            for (double reach = maxReach; reach >= 5.0 && !found; reach -= 0.5) {
                for (double h : heights) {
                    Vec3 e = at.add(d.scale(reach)).add(0.0, h, 0.0);
                    if (e.x < box[0] || e.x > box[1] || e.z < box[2] || e.z > box[3]) {
                        break;
                    }
                    if (!free(realm, e)) {
                        reason = " im Block";
                        continue;
                    }
                    boolean all = true;
                    for (Vec3 point : body) {
                        all &= sees(realm, e, point);
                    }
                    if (!all) {
                        reason = " verdeckt";
                        continue;
                    }
                    if (!sees(realm, e, g1.add(0.0, 1.5, 0.0)) || !sees(realm, e, g2.add(0.0, 1.5, 0.0))) {
                        reason = " Gäste verdeckt";
                        if (backup == null) {
                            backup = new View(d, e, new Vec3[] {g1, g2}, Math.min(reach, 9.0) - 0.75 * n - 0.4 * (heights[0] - h) - 2.5, at);
                        }
                        continue;
                    }
                    // (weiter als neun Blöcke bringt nichts mehr; dann zählt die Richtung, und höher ist besser)
                    double score = Math.min(reach, 9.0) - 0.75 * n - 0.4 * (heights[0] - h);
                    why.append(String.format(Locale.ROOT, " %.1f/%.1f", reach, h));
                    if (best == null || score > best.score()) {
                        best = new View(d, e, new Vec3[] {g1, g2}, score, at);
                    }
                    found = true;
                    break;
                }
            }
            if (!found) {
                why.append(reason);
            }
        }
        return best != null ? best : backup;
    }

    /**
     * Wo der Endgegner bei {@code spot} steht: auf dem Boden dort (so hoch wie bei {@code at} oder bis zu zwei Blöcke tiefer – vom Podest
     * herab), mit Platz, so breit und hoch, wie er ist (beide sind groß: Steckte er auch nur mit der Schulter in einer Säule, erstickte
     * er); {@code null}: dort nicht.
     */
    private static Vec3 settle(ServerLevel realm, Mob boss, Vec3 spot, Vec3 at) {
        for (int dy = 0; dy <= 2; dy++) {
            double y = Math.floor(at.y + 0.1) - dy;
            BlockPos feet = BlockPos.containing(spot.x, y + 0.1, spot.z);
            BlockState below = realm.getBlockState(feet.below());
            if (below.getCollisionShape(realm, feet.below()).isEmpty() || below.is(ClockworkGear.SPRING_PLATE.get())) {
                continue;
            }
            if (realm.noCollision(boss, boss.getDimensions(boss.getPose()).makeBoundingBox(spot.x, y, spot.z))) {
                return new Vec3(spot.x, y, spot.z);
            }
            return null;
        }
        return null;
    }

    /**
     * Wohin der Wächter von seinem Podest blickt: den Läufer hinab, der vor dem Podest in die Halle führt (sonst wohin er schaut, auf die
     * nächste Achse gedreht).
     */
    private static Vec3 facing(ServerLevel realm, Mob boss) {
        Vec3 at = boss.position();
        Vec3 bestDir = null;
        int most = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            int carpets = 0;
            for (int k = 2; k <= 7; k++) {
                BlockPos pos = BlockPos.containing(at.x + direction.getStepX() * k, at.y - 1.0, at.z + direction.getStepZ() * k);
                if (realm.getBlockState(pos).is(net.minecraft.tags.BlockTags.WOOL_CARPETS)) {
                    carpets++;
                }
            }
            if (carpets > most) {
                most = carpets;
                bestDir = new Vec3(direction.getStepX(), 0.0, direction.getStepZ());
            }
        }
        if (bestDir != null) {
            return bestDir;
        }
        Vec3 look = Vec3.directionFromRotation(0.0f, boss.getYRot());
        return Math.abs(look.x) > Math.abs(look.z) ? new Vec3(Math.signum(look.x), 0.0, 0.0) : new Vec3(0.0, 0.0, Math.signum(look.z));
    }

    /** Die Blickrichtungen, die beste zuerst: zur Mitte der Halle hin, dann nach und nach davon weg (die Achsen und schräg). */
    private static List<Vec3> directions(Vec3 toCenter) {
        Vec3 c = toCenter.normalize();
        double r = Math.sqrt(0.5);
        List<Vec3> all = new ArrayList<>(List.of(new Vec3(1.0, 0.0, 0.0), new Vec3(-1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0),
                new Vec3(0.0, 0.0, -1.0), new Vec3(r, 0.0, r), new Vec3(r, 0.0, -r), new Vec3(-r, 0.0, r), new Vec3(-r, 0.0, -r)));
        all.sort(java.util.Comparator.comparingDouble(d -> -d.dot(c)));
        return all;
    }

    /** Der Raum des Plans, in dem dieser Punkt liegt ({@code null}: in keinem). */
    private static Room roomAt(DungeonPlan plan, Vec3 at) {
        int floor = DungeonRealm.floorOf(at.y);
        if (floor < 0 || floor >= plan.floors) {
            return null;
        }
        BlockPos corner = DungeonRealm.corner(A);
        double i = (at.x - corner.getX()) / DungeonRealm.CELL;
        double j = (at.z - corner.getZ()) / DungeonRealm.CELL;
        for (Room room : plan.rooms(floor)) {
            if (i >= room.i0 && i < room.i1 + 1 && j >= room.j0 && j < room.j1 + 1) {
                return room;
            }
        }
        return null;
    }

    /** Wo ein Gast bei {@code pos} steht: auf dem Boden darunter (höchstens drei Blöcke tiefer); {@code null}: dort nicht (nie auf einer Sprungfeder). */
    private static Vec3 ground(ServerLevel realm, Vec3 pos) {
        BlockPos p = BlockPos.containing(pos.x, pos.y + 1.0, pos.z);
        for (int k = 0; k < 5; k++, p = p.below()) {
            BlockState below = realm.getBlockState(p.below());
            if (open(realm, p) && open(realm, p.above()) && !below.getCollisionShape(realm, p.below()).isEmpty()
                    && !below.is(ClockworkGear.SPRING_PLATE.get()) && !realm.getBlockState(p).is(ClockworkGear.SPRING_PLATE.get())) {
                return new Vec3(pos.x, p.getY(), pos.z);
            }
        }
        return null;
    }

    private static boolean open(ServerLevel realm, BlockPos pos) {
        return realm.getBlockState(pos).getCollisionShape(realm, pos).isEmpty();
    }

    /** Die Kamera steht hier nicht in einem Block. */
    private static boolean free(ServerLevel realm, Vec3 eye) {
        return open(realm, BlockPos.containing(eye)) && realm.getBlockState(BlockPos.containing(eye)).getFluidState().isEmpty();
    }

    /** Nichts im Weg zwischen den beiden Punkten. */
    private static boolean sees(ServerLevel realm, Vec3 from, Vec3 to) {
        return realm.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty())).getType()
                == HitResult.Type.MISS;
    }

    /** Eine Kunst des Endgegners gegen einen der Gefährten; {@code freeze} Ticks später hält die Welt an. */
    private static void art(ServerLevel level, Stage stage, boolean maker, String id, ServerPlayer target, int freeze) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
        if (realm != null && boss(realm, stage, maker) instanceof MiniBoss mini && target != null) {
            boolean ok = mini.miniBoss().force(realm, id, target);
            KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk: {} wirkt {}: {}", maker ? "Uhrmacher" : "Messingwächter", id, ok);
        }
        // (auch wenn nichts gewirkt wird: sonst wartete der nächste Schritt vergeblich auf die angehaltene Welt)
        ShowcaseRunner.freezeAt(level.getServer().overworld().getGameTime() + freeze);
    }

    /** Der Uhrmacher ist gefallen: Auf dem Boden steht seine Trophäe, und Dev hält den Aufziehschlüssel und die Taschenuhr. */
    private static void loot(ServerLevel level, Stage stage) {
        ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
        if (realm == null || stage.full == null) {
            return;
        }
        Mob maker = boss(realm, stage, true);
        Vec3 at = maker != null ? maker.position()
                : stage.makerAt != null ? stage.makerAt : Vec3.atBottomCenterOf(DungeonRealm.cellCenter(A, stage.full.plan().floors - 1, 1, 1));
        // (zu der Seite hin, von der aus man ihn eben frei sah)
        Vec3 dir = stage.makerDir != null ? stage.makerDir : new Vec3(0.0, 0.0, 1.0);
        // er fällt wirklich (sonst holt ihn der Dungeon zurück) – und seine Automaten gehen mit ihm
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, AABB.ofSize(at, 60.0, 20.0, 60.0))) {
            if (mob instanceof ClockmakerEntity) {
                mob.kill(realm);
            }
            if (mob.isAlive()) {
                mob.discard();
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Uhrwerk: Uhrmacher bei {} gefallen: {}", at, maker == null ? "nicht gefunden" : !maker.isAlive());
        DungeonCollapse.conquered(realm, stage.full);
        // die Trophäe dort, wo er stand, zum Betrachter gedreht
        BlockPos spot = BlockPos.containing(at.add(dir.scale(1.0)));
        Direction facing = Direction.getApproximateNearest(dir.x, 0.0, dir.z);
        realm.setBlock(spot, DungeonSpoils.CLOCKMAKER_TROPHY.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing),
                Block.UPDATE_ALL);
        ServerPlayer self = self(level, stage);
        self.setGameMode(GameType.SURVIVAL);
        self.getInventory().clearContent();
        self.removeAllEffects();
        self.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 600, 4, false, false));
        self.getAbilities().mayfly = true;
        self.getAbilities().flying = true;
        self.onUpdateAbilities();
        self.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DungeonSpoils.WIND_KEY.get()));
        self.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AccessoryItems.get(Accessory.POCKET_WATCH)));
        self.getInventory().add(new ItemStack(DungeonSpoils.CLOCKMAKER_TROPHY.get()));
        Vec3 eye = at.add(dir.scale(3.9)).add(0.0, 1.62, 0.0);
        tp(level, self, eye, at.add(dir.scale(1.0)).add(0.0, 0.45, 0.0));
        // die Gefährten ein Stück weiter weg (sie stören den Blick nicht)
        place(realm, stage.brunhild, at.add(dir.scale(3.0)).add(new Vec3(dir.z, 0.0, -dir.x).scale(2.4)), 0.0f);
        place(realm, stage.falko, at.add(dir.scale(3.4)).add(new Vec3(dir.z, 0.0, -dir.x).scale(-2.6)), 0.0f);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Stellt einen Gast an eine andere Stelle (im Uhrwerk), mit Blick nach {@code yaw}. */
    private static void place(ServerLevel realm, ServerPlayer guest, Vec3 pos, float yaw) {
        if (guest == null) {
            return;
        }
        guest.teleportTo(realm, pos.x, pos.y, pos.z, java.util.Set.of(), yaw, 0.0f, true);
        guest.setYHeadRot(yaw);
        guest.setYBodyRot(yaw);
    }

    private static void tp(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 target) {
        String command = String.format(Locale.ROOT, "execute in %s run tp %s %s", DungeonTheme.CLOCKWORK.level().identifier(),
                player.getScoreboardName(), look(eye, target));
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static String look(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "%.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    /** Kamera in einem Feld des Raums (Versatz vom Nordwesteck des Felds), Blick auf einen Punkt desselben Felds. */
    private static String cell(String dim, int index, Room room, double ex, double ey, double ez, double tx, double ty, double tz) {
        BlockPos corner = DungeonRealm.corner(index);
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        return "execute in " + dim + " run tp @s " + look(new Vec3(x0 + ex, y0 + ey, z0 + ez), new Vec3(x0 + tx, y0 + ty, z0 + tz));
    }

    /**
     * Eine Halle von einem Ende der Länge nach: Die Kamera steht am Ende in der Mitte, etwas erhöht – steckte sie dort in einer Säule
     * oder einem Bogen, rückt sie Schritt für Schritt tiefer in die Halle, zur Seite und tiefer, bis sie frei steht und frei blickt.
     */
    private static void hallShot(Deque<Step> steps, Stage stage, String name, int index, Room room) {
        steps.add(Step.server(level -> {
            ServerLevel realm = DungeonWorlds.realm(level.getServer(), DungeonTheme.CLOCKWORK);
            if (realm == null) {
                return;
            }
            BlockPos corner = DungeonRealm.corner(index);
            double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
            double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
            double y0 = DungeonRealm.floorY(room.floor);
            boolean alongX = room.width() > room.length();
            double far = Math.max(room.width(), room.length()) * DungeonRealm.CELL - 2.0;
            Vec3 eye = null;
            Vec3 target = null;
            search:
            for (double forward = 1.8; forward <= 8.0; forward += 1.0) {
                for (double side : new double[] {7.0, 5.5, 8.5, 4.0, 10.0}) {
                    for (double up : new double[] {4.2, 3.4, 2.6}) {
                        Vec3 e = alongX ? new Vec3(x0 + forward, y0 + up, z0 + side) : new Vec3(x0 + side, y0 + up, z0 + forward);
                        Vec3 t = alongX ? new Vec3(x0 + far, y0 + 1.0, z0 + 7.0) : new Vec3(x0 + 7.0, y0 + 1.0, z0 + far);
                        Vec3 mid = e.add(t).scale(0.5);
                        if (free(realm, e) && free(realm, e.add(0.0, -0.6, 0.0)) && sees(realm, e, mid)) {
                            eye = e;
                            target = t;
                            break search;
                        }
                    }
                }
            }
            if (eye == null) {
                KingdomsAtWar.LOGGER.warn("[Showcase] Uhrwerk: kein freier Blick in die Halle von {}", index);
                eye = new Vec3(x0 + 7.0, y0 + 2.6, z0 + 7.0);
                target = alongX ? new Vec3(x0 + far, y0 + 1.0, z0 + 7.0) : new Vec3(x0 + 7.0, y0 + 1.0, z0 + far);
            }
            tp(level, self(level, stage), eye, target);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    private static void lightOf(ServerLevel level, BlockPos center, int radius, List<CompletableFuture<?>> pending) {
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++) {
            for (int cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }
}
