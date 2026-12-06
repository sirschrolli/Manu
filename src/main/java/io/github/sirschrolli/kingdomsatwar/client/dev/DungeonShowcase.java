package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonStyle;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code dungeon}, seit 3.2.5): je Art ein Dungeon (jeder in einer anderen Bauweise) – von der obersten Ebene die Ankunft
 * mit dem Tor zurück, zwei Kammern, ein Wachraum, eine Halle, die Spiegelkammer (in der Gruft treten Spiegelbilder aus dem Glas), die
 * Halle des Wächters mit dem schlafenden Wächter und zwei Fallenräume; in der Gruft auch der Fuß der Wendeltreppe eine Ebene tiefer;
 * dazu die vier Schlunde in der Oberwelt.
 */
final class DungeonShowcase {
    /** Die Schlunde in der Oberwelt (hoch über dem Land, auf einer Steinplatte). */
    private static final BlockPos GATES = new BlockPos(3700, 180, -5600);
    /** Die Nummern der vorgeführten Dungeons (weit weg von allem, was ein Spiel sonst anlegt). */
    private static final int FIRST = 60;
    /** Welche Bauweise je Art gezeigt wird. */
    private static final int[] BUILDS = {1, 1, 1, 2};
    /** Welche Fallen je Art (Spielart: 0 Stachelfeld, 1 Pfeilgalerie, 2 Düsen, 3 Abgrund). */
    private static final int[][] TRAPS = {{0, 3}, {2, 1}, {2, 3}, {3, 1}};

    private DungeonShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
    }

    /** Ein Dungeon der Vorführung: Art, Samen, Nummer, Grundriss und die Kameras (Befehle mit Namen). */
    private record Show(DungeonTheme theme, long seed, int index, DungeonPlan plan, List<String[]> shots) {}

    static void dungeons(Deque<Step> steps) {
        Stage stage = new Stage();
        List<Show> shows = new ArrayList<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            long seed = pick(theme, BUILDS[theme.ordinal()], TRAPS[theme.ordinal()]);
            int index = FIRST + theme.ordinal();
            DungeonPlan plan = DungeonPlan.of(seed);
            shows.add(new Show(theme, seed, index, plan, cameras(theme, index, plan)));
        }
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 6000", "weather clear",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (GATES.getX() + 2000) + " " + (GATES.getY() + 6) + " " + GATES.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            long started = System.currentTimeMillis();
            try {
                build(level, shows, stage);
                KingdomsAtWar.LOGGER.info("[Showcase] Dungeons gebaut: {} ms", System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Dungeons: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(40));

        // die vier Eingänge in der Oberwelt, jeder schräg von vorn
        for (DungeonTheme theme : DungeonTheme.values()) {
            BlockPos at = entrance(theme);
            steps.add(Step.command(String.format(Locale.ROOT, "execute in minecraft:overworld run tp @s %s", look(
                    new Vec3(at.getX() + 6.5, at.getY() + 4.2, at.getZ() + 13.5), new Vec3(at.getX() + 0.5, at.getY() + 2.4, at.getZ() + 0.5)))));
            steps.add(Step.waitTicks(theme.ordinal() == 0 ? 60 : 25));
            steps.add(Step.waitForChunks(1500));
            steps.add(Step.waitTicks(15));
            steps.add(Step.screenshot("dungeon_eingang_" + theme.id()));
        }

        for (Show show : shows) {
            for (int k = 0; k < show.shots().size(); k++) {
                String[] shot = show.shots().get(k);
                int first = k;
                steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(shot[1])));
                steps.add(Step.waitTicks(first == 0 ? 60 : 30));
                steps.add(Step.waitForChunks(1500));
                steps.add(Step.waitTicks(shot[0].startsWith("falle") ? 37 : 15));
                steps.add(Step.screenshot("dungeon_" + show.theme().id() + "_" + shot[0]));
            }
        }
        steps.add(Step.quit());
    }

    /**
     * Ein Samen für diese Art, dessen Dungeon in der gewünschten Bauweise steht und oben eine Halle, eine Spiegelkammer, einen Wachraum,
     * zwei Kammern und die beiden gewünschten Fallen hat.
     */
    private static long pick(DungeonTheme theme, int build, int[] traps) {
        for (int k = 0; k < 20000; k++) {
            long seed = 0x5EED0000L + theme.ordinal() * 1_000_003L + k * 7919L;
            if (DungeonStyle.buildOf(seed) != build) {
                continue;
            }
            DungeonPlan plan = DungeonPlan.create(seed);
            boolean hall = false;
            boolean mirror = false;
            boolean guard = false;
            boolean trapA = false;
            boolean trapB = false;
            int chambers = 0;
            for (Room room : plan.rooms(0)) {
                hall |= room.kind == Kind.HALL;
                mirror |= room.kind == Kind.MIRROR;
                guard |= room.kind == Kind.GUARD;
                chambers += room.kind == Kind.CHAMBER ? 1 : 0;
                if (room.kind == Kind.TRAP) {
                    trapA |= Math.floorMod(room.variant, 4) == traps[0];
                    trapB |= Math.floorMod(room.variant, 4) == traps[1];
                }
            }
            if (hall && mirror && guard && chambers >= 2 && trapA && trapB && plan.stairs(0) != null) {
                return seed;
            }
        }
        return 0x5EED0000L;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    /** Wo der Eingang dieser Art steht (Fuß des Schlunds). */
    private static BlockPos entrance(DungeonTheme theme) {
        return GATES.offset(-48 + theme.ordinal() * 32, 0, 0);
    }

    private static void build(ServerLevel overworld, List<Show> shows, Stage stage) {
        // die Eingänge: ein Streifen Land, darauf die vier Tore nebeneinander
        fill(overworld, GATES.offset(-68, -5, -20), GATES.offset(68, -2, 24), Blocks.DIRT.defaultBlockState());
        fill(overworld, GATES.offset(-68, -1, -20), GATES.offset(68, -1, 24), Blocks.GRASS_BLOCK.defaultBlockState());
        fill(overworld, GATES.offset(-68, 0, -20), GATES.offset(68, 16, 24), Blocks.AIR.defaultBlockState());
        for (DungeonTheme theme : DungeonTheme.values()) {
            BlockPos at = entrance(theme);
            io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece piece = io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples.dungeon(at, theme);
            net.minecraft.world.level.levelgen.structure.BoundingBox all = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(
                    at.offset(-16, -10, -16), at.offset(16, 14, 16));
            piece.postProcess(overworld, overworld.structureManager(), overworld.getChunkSource().getGenerator(), overworld.getRandom(), all,
                    net.minecraft.world.level.ChunkPos.containing(at), at);
        }
        List<CompletableFuture<?>> pending = new ArrayList<>();
        lightOf(overworld, GATES, 72, pending);
        DungeonWorlds worlds = DungeonWorlds.of(overworld.getServer());
        ServerPlayer player = overworld.getServer().getPlayerList().getPlayers().getFirst();
        for (Show show : shows) {
            ServerLevel realm = DungeonWorlds.realm(overworld.getServer(), show.theme());
            if (realm == null) {
                continue;
            }
            DungeonWorlds.Dungeon dungeon = worlds.createAt(show.index(), overworld.dimension(), GATES, show.theme(), show.seed(), DungeonBane.CAT_EYES);
            DungeonWorlds.build(realm, dungeon, show.theme() == DungeonTheme.CRYPT ? 1 : 0);
            BlockPos corner = DungeonRealm.corner(show.index());
            int half = show.plan().grid * DungeonRealm.CELL / 2;
            lightOf(realm, corner.offset(half, DungeonRealm.TOP_Y, half), half + 8, pending);
            if (show.theme() == DungeonTheme.CRYPT) {
                images(realm, show, player);
            }
        }
        worlds.save(overworld.getServer());
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    /** In der Spiegelkammer der Gruft: zwei Spiegelbilder des Spielers, mit Schwert und Bogen, vor dem großen Spiegel. */
    private static void images(ServerLevel realm, Show show, ServerPlayer player) {
        Room mirror = first(show.plan(), Kind.MIRROR);
        if (mirror == null) {
            return;
        }
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        Direction wall = mirrorWall(show.plan(), mirror);
        BlockPos corner = DungeonRealm.corner(show.index());
        double cx = corner.getX() + mirror.i0 * DungeonRealm.CELL + 7.5;
        double cz = corner.getZ() + mirror.j0 * DungeonRealm.CELL + 7.5;
        double y0 = DungeonRealm.floorY(mirror.floor);
        Direction side = wall.getClockWise();
        ItemStack[] items = {new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.BOW)};
        for (int k = 0; k < 2; k++) {
            MirrorImageEntity image = ModEntities.MIRROR_IMAGE.get().create(realm, EntitySpawnReason.EVENT);
            if (image == null) {
                continue;
            }
            double s = k == 0 ? -1.6 : 1.6;
            image.snapTo(cx + wall.getStepX() * 1.8 + side.getStepX() * s, y0, cz + wall.getStepZ() * 1.8 + side.getStepZ() * s,
                    wall.getOpposite().toYRot() + (k == 0 ? 15.0f : -15.0f), 0.0f);
            image.mirror(player, items[k], -1);
            image.setNoAi(true);
            image.setYHeadRot(image.getYRot());
            image.setYBodyRot(image.getYRot());
            realm.addFreshEntity(image);
        }
    }

    private static Direction mirrorWall(DungeonPlan plan, Room room) {
        Direction[] order = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int k = 0; k < 4; k++) {
            Direction dir = order[Math.floorMod(room.variant + k, 4)];
            if (plan.link(room.floor, room.i0, room.j0, dir) == null) {
                return dir;
            }
        }
        return Direction.NORTH;
    }

    private static Room first(DungeonPlan plan, Kind kind) {
        for (Room room : plan.rooms(0)) {
            if (room.kind == kind) {
                return room;
            }
        }
        return null;
    }

    private static void lightOf(ServerLevel level, BlockPos center, int radius, List<CompletableFuture<?>> pending) {
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++) {
            for (int cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
    }

    /** Ein Torbogen aus Stein (fünf breit, fünf hoch), darin der Schlund der Art (drei mal drei). */
    private static void arch(ServerLevel level, BlockPos base, DungeonTheme theme) {
        BlockState frame = switch (theme) {
            case CRYPT -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
            case FORGE -> Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
            case ICE -> Blocks.PACKED_ICE.defaultBlockState();
            case SUNKEN -> Blocks.PRISMARINE_BRICKS.defaultBlockState();
        };
        BlockState gate = Dungeons.DUNGEON_GATE.get().defaultBlockState().setValue(DungeonGateBlock.AXIS, Direction.Axis.X)
                .setValue(DungeonGateBlock.THEME, theme);
        for (int dx = -2; dx <= 2; dx++) {
            for (int y = 0; y <= 4; y++) {
                boolean inner = Math.abs(dx) <= 1 && y >= 1 && y <= 3;
                level.setBlock(base.offset(dx, y, 0), inner ? gate : frame, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    // =====================================================================================
    // Kameras
    // =====================================================================================

    private static String look(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "%.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    /** Die Kameras eines Dungeons: Ankunft, zwei Kammern, Wachraum, Halle, Spiegelkammer, Wächterhalle, zwei Fallen (und die Treppe). */
    private static List<String[]> cameras(DungeonTheme theme, int index, DungeonPlan plan) {
        String dim = theme.level().identifier().toString();
        List<String[]> shots = new ArrayList<>();
        List<Room> chambers = new ArrayList<>();
        Room guard = null;
        Room hall = null;
        Room mirror = null;
        Room start = null;
        Room trapA = null;
        Room trapB = null;
        int[] traps = TRAPS[theme.ordinal()];
        for (Room room : plan.rooms(0)) {
            switch (room.kind) {
                case CHAMBER -> chambers.add(room);
                case GUARD -> guard = guard == null ? room : guard;
                case HALL -> hall = hall == null ? room : hall;
                case MIRROR -> mirror = mirror == null ? room : mirror;
                case START -> start = room;
                case TRAP -> {
                    if (trapA == null && Math.floorMod(room.variant, 4) == traps[0]) {
                        trapA = room;
                    } else if (trapB == null && Math.floorMod(room.variant, 4) == traps[1]) {
                        trapB = room;
                    }
                }
                default -> { }
            }
        }
        Room first = chambers.isEmpty() ? start : chambers.getFirst();
        Room second = first;
        for (Room room : chambers) {
            if (Math.floorMod(room.variant, 4) != Math.floorMod(first.variant, 4)) {
                second = room;
                break;
            }
        }
        BlockPos corner = DungeonRealm.corner(index);
        shots.add(new String[] {"ankunft", cell(dim, corner, start, 7.5, 3.6, 12.0, 7.5, 1.8, 1.0)});
        shots.add(new String[] {"kammer", cell(dim, corner, first, 7.5, 4.6, 1.6, 7.5, 0.3, 11.0)});
        shots.add(new String[] {"kammer2", cell(dim, corner, second, 1.6, 4.6, 7.5, 11.0, 0.3, 7.5)});
        shots.add(new String[] {"wache", cell(dim, corner, guard != null ? guard : first, 7.5, 4.6, 12.4, 7.5, 0.3, 3.0)});
        shots.add(new String[] {"halle", hall != null ? along(dim, corner, hall) : cell(dim, corner, first, 12.4, 4.6, 7.5, 3.0, 0.3, 7.5)});
        shots.add(new String[] {"spiegel", mirror != null ? mirrorShot(dim, corner, plan, mirror) : cell(dim, corner, second, 7.5, 4.6, 12.4, 7.5, 0.3, 3.0)});
        shots.add(new String[] {"waechter", lair(dim, corner, plan)});
        if (trapA != null) {
            shots.add(new String[] {"falle1", trapShot(dim, corner, trapA)});
        }
        if (trapB != null) {
            shots.add(new String[] {"falle2", trapShot(dim, corner, trapB)});
        }
        if (theme == DungeonTheme.CRYPT && plan.stairs(0) != null) {
            int[] s = plan.stairs(0);
            Room landing = plan.roomAt(1, s[0], s[1]);
            if (landing != null) {
                shots.add(new String[] {"treppe", cell(dim, corner, landing, 2.2, 5.2, 12.8, 7.5, 2.5, 7.0)});
            }
        }
        return shots;
    }

    /** Kamera in einem Feld des Raums (Versatz vom Nordwesteck des Felds), Blick auf einen Punkt desselben Felds. */
    private static String cell(String dim, BlockPos corner, Room room, double ex, double ey, double ez, double tx, double ty, double tz) {
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        return "execute in " + dim + " run tp @s " + look(new Vec3(x0 + ex, y0 + ey, z0 + ez), new Vec3(x0 + tx, y0 + ty, z0 + tz));
    }

    /** Ein Fallenraum von oben aus einer Ecke (eine große Falle der Länge nach). */
    private static String trapShot(String dim, BlockPos corner, Room room) {
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double x1 = corner.getX() + (room.i1 + 1) * DungeonRealm.CELL;
        double z1 = corner.getZ() + (room.j1 + 1) * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        Vec3 eye = new Vec3(x0 + 2.2, y0 + 5.6, z0 + 2.2);
        Vec3 target = new Vec3(x1 - 3.5, y0, z1 - 3.5);
        return "execute in " + dim + " run tp @s " + look(eye, target);
    }

    /** Eine Halle (zwei Felder) von einem Ende der Länge nach. */
    private static String along(String dim, BlockPos corner, Room room) {
        double x0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double z0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double y0 = DungeonRealm.floorY(room.floor);
        boolean alongX = room.width() > room.length();
        Vec3 eye = alongX ? new Vec3(x0 + 1.8, y0 + 5.0, z0 + 7.5) : new Vec3(x0 + 7.5, y0 + 5.0, z0 + 1.8);
        Vec3 target = alongX ? new Vec3(x0 + 26.0, y0 + 1.0, z0 + 7.5) : new Vec3(x0 + 7.5, y0 + 1.0, z0 + 26.0);
        return "execute in " + dim + " run tp @s " + look(eye, target);
    }

    /** Die Spiegelkammer: vor dem großen Spiegel, Blick darauf. */
    private static String mirrorShot(String dim, BlockPos corner, DungeonPlan plan, Room room) {
        Direction wall = mirrorWall(plan, room);
        double cx = corner.getX() + room.i0 * DungeonRealm.CELL + 7.5;
        double cz = corner.getZ() + room.j0 * DungeonRealm.CELL + 7.5;
        double y0 = DungeonRealm.floorY(room.floor);
        Vec3 mirror = new Vec3(cx + wall.getStepX() * 4.0, y0 + 1.6, cz + wall.getStepZ() * 4.0);
        Vec3 eye = new Vec3(cx - wall.getStepX() * 5.0, y0 + 3.4, cz - wall.getStepZ() * 5.0);
        return "execute in " + dim + " run tp @s " + look(eye, mirror);
    }

    /** Die Halle des Wächters: vom anderen Ende auf das Podest vor dem Gitter. */
    private static String lair(String dim, BlockPos corner, DungeonPlan plan) {
        Room room = plan.lair(0);
        DungeonPlan.GateSpot gate = plan.gate(0);
        if (room == null || gate == null) {
            return "say kein Wächter";
        }
        double y0 = DungeonRealm.floorY(0);
        double gx = corner.getX() + gate.i() * DungeonRealm.CELL + 7.5 + gate.dir().getStepX() * 7.0;
        double gz = corner.getZ() + gate.j() * DungeonRealm.CELL + 7.5 + gate.dir().getStepZ() * 7.0;
        double rx0 = corner.getX() + room.i0 * DungeonRealm.CELL;
        double rz0 = corner.getZ() + room.j0 * DungeonRealm.CELL;
        double rx1 = corner.getX() + (room.i1 + 1) * DungeonRealm.CELL;
        double rz1 = corner.getZ() + (room.j1 + 1) * DungeonRealm.CELL;
        double ex = gate.dir().getStepX() == 0 ? gx : gate.dir().getStepX() > 0 ? rx0 + 2.0 : rx1 - 2.0;
        double ez = gate.dir().getStepZ() == 0 ? gz : gate.dir().getStepZ() > 0 ? rz0 + 2.0 : rz1 - 2.0;
        return "execute in " + dim + " run tp @s " + look(new Vec3(ex, y0 + 5.0, ez), new Vec3(gx, y0 + 1.2, gz));
    }
}
