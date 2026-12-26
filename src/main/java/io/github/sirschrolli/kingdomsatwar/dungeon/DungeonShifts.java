package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Flüche, die das Gemäuer selbst verändern (seit 3.2.5): Bröckelnder Boden, Steinschlag, Versiegelte Hallen und Wandernde Mauern.
 * Was sie anrichten, liest sich aus der Welt (Gitter in den Bögen, Mauern in den Durchgängen) – so übersteht alles einen Neustart,
 * und kein Raum bleibt für immer verschlossen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonShifts {
    /** Bröckelnder Boden: wann die Platte nach dem Knirschen wegbricht und wann sie wiederkommt (Ticks). */
    public static final int CRUMBLE_DELAY = 14;
    public static final int CRUMBLE_BACK = 140;
    /** Steinschlag: so lange rieselt vorher Staub. */
    static final int ROCK_WARNING = 16;
    /** Höchstens so lange bleibt eine Halle versiegelt (falls ein Gegner unerreichbar feststeckt). */
    static final int SEAL_MAX = 1800;
    /** Alle drei Minuten verschieben sich die Mauern. */
    static final long SHIFT = 3600;

    /** Räume, deren Türen zufallen können. */
    private static final Set<Kind> SEALABLE = EnumSet.of(Kind.CHAMBER, Kind.GUARD, Kind.TRAP, Kind.TREASURE, Kind.SHRINE, Kind.HALL, Kind.MIRROR);
    /** Räume, zwischen denen eine Mauer aufgehen kann (Gänge sind aus vollem Stein; die besonderen Räume bleiben, wie sie sind). */
    private static final Set<Kind> WANDER = EnumSet.of(Kind.CHAMBER, Kind.GUARD, Kind.TRAP, Kind.TREASURE, Kind.SHRINE, Kind.HALL);
    /** Räume, deren Durchgänge nie zugehen. */
    private static final Set<Kind> FIXED = EnumSet.of(Kind.START, Kind.STAIRS, Kind.LANDING, Kind.LAIR, Kind.BOSS, Kind.VAULT, Kind.SECRET,
            Kind.MIRROR);

    /** Wo der Spieler beim letzten Blick stand (vor zehn Ticks). */
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    /** Steine, die gleich fallen (erst rieselt Staub). */
    private record Warning(ServerLevel level, BlockPos pos, BlockState rock, long at) {}
    private static final List<Warning> WARNINGS = new ArrayList<>();
    /** Fallende Steine – für den Aufschlag. */
    private record Rock(FallingBlockEntity entity, BlockState state, Vec3[] last) {}
    private static final List<Rock> ROCKS = new ArrayList<>();
    /** Seit wann ein Raum (Dungeon, Raum) versiegelt sein will. */
    private static final Map<Long, Long> SEALED_SINCE = new HashMap<>();
    /** Je Dungeon und Ebene: die Verschiebung, die schon steht. */
    private static final Map<Long, Long> SHIFTED = new HashMap<>();

    private DungeonShifts() {}

    static void forget(ServerPlayer player) {
        LAST.remove(player.getUUID());
    }

    /** Für die Spiele der Tests: alles vergessen. */
    public static void reset() {
        LAST.clear();
        SPRUNG.clear();
        WARNINGS.clear();
        ROCKS.clear();
        SEALED_SINCE.clear();
        SHIFTED.clear();
    }

    /** Aus {@link DungeonBaneEvents#tick} (alle zehn Ticks). */
    static void tick(DungeonBane bane, ServerPlayer player) {
        Vec3 last = LAST.put(player.getUUID(), player.position());
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(player.level().getServer()).at(player);
        if (dungeon == null) {
            return;
        }
        switch (bane) {
            case CRUMBLING_GROUND -> crumble(player, dungeon, last);
            case CAVE_IN -> caveIn(player, dungeon, last);
            case SEALED_HALLS -> seal(player.level(), dungeon, player);
            case WANDERING_WALLS -> wander(player.level(), dungeon, DungeonRealm.floorOf(player.getY() + 0.1));
            case FALSE_DOORS -> spring(player, dungeon);
            default -> { }
        }
    }

    // =====================================================================================
    // Falsche Türen
    // =====================================================================================

    /** Stacheln, die gleich wieder einfahren (wo, wann). */
    private record Sprung(ServerLevel level, List<BlockPos> spikes, long at) {}
    private static final List<Sprung> SPRUNG = new ArrayList<>();

    /** Wer in die Kammer hinter einer falschen Tür tritt (dort ist kein Raum), unter dem schnellen die Stacheln hervor. */
    private static void spring(ServerPlayer player, DungeonWorlds.Dungeon dungeon) {
        ServerLevel level = player.level();
        BlockPos feet = player.blockPosition();
        BlockState state = level.getBlockState(feet);
        if (!(state.getBlock() instanceof DungeonSpikesBlock) || state.getValue(DungeonSpikesBlock.EXTENDED) || room(dungeon, player) != null) {
            return;
        }
        List<BlockPos> spikes = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-3, 0, -3), feet.offset(3, 0, 3))) {
            BlockState spike = level.getBlockState(pos);
            if (spike.getBlock() instanceof DungeonSpikesBlock && !spike.getValue(DungeonSpikesBlock.EXTENDED)) {
                level.setBlock(pos, spike.setValue(DungeonSpikesBlock.EXTENDED, true), Block.UPDATE_CLIENTS);
                spikes.add(pos.immutable());
            }
        }
        level.playSound(null, feet, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.0f, 0.6f);
        SPRUNG.add(new Sprung(level, spikes, level.getGameTime() + 50));
    }

    private static @Nullable Room room(DungeonWorlds.Dungeon dungeon, Entity entity) {
        return DungeonRealm.room(dungeon.plan(), dungeon.index(), entity.getX(), entity.getY() + 0.1, entity.getZ());
    }

    // =====================================================================================
    // Bröckelnder Boden
    // =====================================================================================

    /** Wer läuft, unter dem knirscht es hin und wieder – kurz darauf brechen die Platten weg (eine flache Grube), später kommen sie wieder. */
    private static void crumble(ServerPlayer player, DungeonWorlds.Dungeon dungeon, @Nullable Vec3 last) {
        RandomSource random = player.getRandom();
        if (!player.onGround() || last == null || last.distanceToSqr(player.position()) < 0.6 || random.nextFloat() > 0.3f) {
            return;
        }
        Room room = room(dungeon, player);
        if (room == null || room.kind == Kind.START || room.kind == Kind.STAIRS || room.kind == Kind.LANDING || room.kind == Kind.VAULT) {
            return;
        }
        int y = DungeonRealm.floorY(room.floor) - 1;
        if (player.getBlockY() != y + 1) {
            return;
        }
        ServerLevel level = player.level();
        BlockPos center = BlockPos.containing(player.getX(), y, player.getZ());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && random.nextFloat() > 0.45f) {
                    continue;
                }
                breakPlate(level, center.offset(dx, 0, dz));
            }
        }
    }

    /** Lässt diese Bodenplatte knirschen und kurz darauf wegbrechen (wenn sie es kann); {@code true}, wenn ja. */
    public static boolean breakPlate(ServerLevel level, BlockPos pos) {
        if (!plate(level, pos)) {
            return false;
        }
        long now = level.getGameTime();
        DungeonTraps.crumbleLater(level, pos, level.getBlockState(pos), now + CRUMBLE_DELAY, now + CRUMBLE_DELAY + CRUMBLE_BACK);
        return true;
    }

    /** Kann diese Bodenplatte wegbrechen? Ein voller Block ohne Inhalt, darunter fester Grund (die Grube bleibt flach), darüber frei. */
    public static boolean plate(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isCollisionShapeFullBlock(level, pos) && !state.hasBlockEntity() && !(state.getBlock() instanceof DungeonSpikesBlock)
                && level.getBlockState(pos.below()).isCollisionShapeFullBlock(level, pos.below()) && level.getBlockState(pos.above()).isAir();
    }

    // =====================================================================================
    // Steinschlag
    // =====================================================================================

    /** Hin und wieder löst sich ein Stein aus der Decke – dort, wo man gleich sein wird. Vorher rieselt Staub. */
    private static void caveIn(ServerPlayer player, DungeonWorlds.Dungeon dungeon, @Nullable Vec3 last) {
        RandomSource random = player.getRandom();
        if (random.nextInt(14) != 0) {
            return;
        }
        ServerLevel level = player.level();
        Vec3 ahead = last == null ? player.position() : player.position().add(player.position().subtract(last).scale(1.2));
        BlockPos feet = BlockPos.containing(ahead.x + (random.nextDouble() - 0.5) * 2.0, player.getY() + 0.1, ahead.z + (random.nextDouble() - 0.5) * 2.0);
        if (!level.getBlockState(feet).isAir()) {
            feet = player.blockPosition();
        }
        BlockPos top = null;
        for (int dy = 1; dy <= 12; dy++) {
            BlockPos p = feet.above(dy);
            if (!level.getBlockState(p).isAir()) {
                top = p;
                break;
            }
        }
        if (top == null || top.getY() - feet.getY() < 3) {
            return;
        }
        dropRock(level, top.below(), dungeon.theme());
    }

    /** Hier löst sich gleich ein Stein (erst rieselt Staub, dann fällt er). */
    public static void dropRock(ServerLevel level, BlockPos start, DungeonTheme theme) {
        WARNINGS.add(new Warning(level, start.immutable(), rock(theme), level.getGameTime() + ROCK_WARNING));
        level.playSound(null, start, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.7f, 0.5f);
    }

    /** Woraus die Steine sind, die fallen. */
    private static BlockState rock(DungeonTheme theme) {
        return switch (theme) {
            case CRYPT -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            case FORGE -> Blocks.BLACKSTONE.defaultBlockState();
            case ICE -> Blocks.PACKED_ICE.defaultBlockState();
            case SUNKEN -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case TOMB -> Blocks.SANDSTONE.defaultBlockState();
            case NEST -> Blocks.PACKED_MUD.defaultBlockState();
            case FUNGAL -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case CLOCKWORK -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        };
    }

    /** Die Stacheln hinter der falschen Tür fahren wieder ein. */
    private static void retract(Sprung sprung) {
        for (BlockPos pos : sprung.spikes()) {
            BlockState spike = sprung.level().getBlockState(pos);
            if (spike.getBlock() instanceof DungeonSpikesBlock) {
                sprung.level().setBlock(pos, spike.setValue(DungeonSpikesBlock.EXTENDED, false), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Bevor die Welt schließt (seit 1.0 Beta 16): Ausgefahrene Stacheln fahren ein – sonst stünden sie für immer. */
    @SubscribeEvent
    static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        SPRUNG.forEach(DungeonShifts::retract);
        SPRUNG.clear();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!SPRUNG.isEmpty()) {
            SPRUNG.removeIf(sprung -> {
                if (sprung.level().getGameTime() < sprung.at()) {
                    return false;
                }
                retract(sprung);
                return true;
            });
        }
        if (!WARNINGS.isEmpty()) {
            Iterator<Warning> it = WARNINGS.iterator();
            while (it.hasNext()) {
                Warning warning = it.next();
                ServerLevel level = warning.level();
                long now = level.getGameTime();
                BlockPos pos = warning.pos();
                if (now >= warning.at()) {
                    it.remove();
                    if (level.getBlockState(pos).isAir()) {
                        FallingBlockEntity rock = FallingBlockEntity.fall(level, pos, warning.rock());
                        rock.setHurtsEntities(1.0f, 6);
                        rock.disableDrop();
                        ROCKS.add(new Rock(rock, warning.rock(), new Vec3[] {rock.position()}));
                    }
                } else if (now % 2 == 0) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, warning.rock()), pos.getX() + 0.5, pos.getY() + 0.9,
                            pos.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0.0);
                }
            }
        }
        if (!ROCKS.isEmpty()) {
            Iterator<Rock> it = ROCKS.iterator();
            while (it.hasNext()) {
                Rock rock = it.next();
                if (rock.entity().isRemoved()) {
                    it.remove();
                    Vec3 at = rock.last()[0];
                    if (rock.entity().level() instanceof ServerLevel level) {
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, rock.state()), at.x, at.y + 0.3, at.z, 24, 0.35, 0.2, 0.35, 0.1);
                        level.playSound(null, BlockPos.containing(at), rock.state().getSoundType().getBreakSound(), SoundSource.BLOCKS, 1.0f, 0.7f);
                    }
                } else {
                    rock.last()[0] = rock.entity().position();
                }
            }
        }
    }

    // =====================================================================================
    // Versiegelte Hallen
    // =====================================================================================

    /** Ein Bogen eines Raums zu seinem Nachbarn. */
    private record Door(int i, int j, Direction dir, @Nullable Room other) {}

    private static List<Door> doors(DungeonPlan plan, Room room) {
        List<Door> doors = new ArrayList<>();
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int ni = i + dir.getStepX();
                    int nj = j + dir.getStepZ();
                    if (!room.covers(ni, nj) && plan.link(room.floor, i, j, dir) == Link.ARCH) {
                        doors.add(new Door(i, j, dir, plan.roomAt(room.floor, ni, nj)));
                    }
                }
            }
        }
        return doors;
    }

    /** Der Innenraum eines Raums (Weltkoordinaten). */
    private static AABB inside(DungeonWorlds.Dungeon dungeon, Room room) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(room.floor);
        return new AABB(corner.getX() + DungeonBuilder.x0(room) + 1, y0 - 1, corner.getZ() + DungeonBuilder.z0(room) + 1,
                corner.getX() + DungeonBuilder.x1(room), y0 + DungeonBuilder.height(room), corner.getZ() + DungeonBuilder.z1(room));
    }

    /** Wie viele Gegner des Dungeons in diesem Raum noch stehen. */
    static int foes(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room) {
        return level.getEntitiesOfClass(Mob.class, inside(dungeon, room), m -> m.isAlive() && m.entityTags().contains(DungeonFurnisher.MOB_TAG)).size();
    }

    private static boolean occupied(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room) {
        return !level.getEntitiesOfClass(ServerPlayer.class, inside(dungeon, room), p -> p.isAlive() && !p.isCreative() && !p.isSpectator()).isEmpty();
    }

    /** Will dieser Raum gerade versiegelt sein? Gegner darin, ein Spieler darin – und noch nicht zu lange. */
    private static boolean wants(ServerLevel level, DungeonWorlds.Dungeon dungeon, @Nullable Room room) {
        if (room == null || !SEALABLE.contains(room.kind)) {
            return false;
        }
        long key = (long) dungeon.index() << 20 | room.id;
        if (!occupied(level, dungeon, room) || foes(level, dungeon, room) == 0) {
            SEALED_SINCE.remove(key);
            return false;
        }
        long now = level.getGameTime();
        long since = SEALED_SINCE.computeIfAbsent(key, k -> now);
        return now - since < SEAL_MAX;
    }

    /**
     * Versiegelte Hallen: Steht in dem Raum, in dem der Spieler ist, noch ein Gegner, fallen Gitter in alle Bögen; liegt der letzte, heben
     * sie sich. Jeder Bogen gehört zu zwei Räumen – er bleibt zu, solange einer der beiden versiegelt sein will.
     */
    public static void seal(ServerLevel level, DungeonWorlds.Dungeon dungeon, ServerPlayer player) {
        Room room = room(dungeon, player);
        if (room == null) {
            return;
        }
        boolean here = wants(level, dungeon, room);
        Map<Integer, Boolean> others = new HashMap<>();
        for (Door door : doors(dungeon.plan(), room)) {
            Room other = door.other();
            boolean want = here || other != null && others.computeIfAbsent(other.id, id -> wants(level, dungeon, other));
            List<BlockPos> hole = DungeonBuilder.opening(dungeon.index(), room.floor, door.i(), door.j(), door.dir(), Link.ARCH);
            boolean barred = false;
            for (BlockPos pos : hole) {
                barred |= level.getBlockState(pos).is(Blocks.IRON_BARS);
            }
            BlockPos middle = hole.get(hole.size() / 2);
            if (want && !barred) {
                if (!level.getEntitiesOfClass(LivingEntity.class, box(hole).inflate(0.2), Entity::isAlive).isEmpty()) {
                    continue;
                }
                for (BlockPos pos : hole) {
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Block.updateFromNeighbourShapes(Blocks.IRON_BARS.defaultBlockState(), level, pos), Block.UPDATE_ALL);
                    }
                }
                level.playSound(null, middle, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.2f, 0.6f);
                level.playSound(null, middle, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.8f, 0.6f);
            } else if (!want && barred) {
                for (BlockPos pos : hole) {
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.IRON_BARS)) {
                        level.levelEvent(2001, pos, Block.getId(state));
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                level.playSound(null, middle, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.2f, 0.7f);
            }
        }
    }

    private static AABB box(List<BlockPos> positions) {
        AABB box = new AABB(positions.getFirst());
        for (BlockPos pos : positions) {
            box = box.minmax(new AABB(pos));
        }
        return box;
    }

    // =====================================================================================
    // Wandernde Mauern
    // =====================================================================================

    /** Eine Mauer zwischen zwei Feldern (oder ein Bogen darin). */
    private record Wall(int i, int j, Direction dir, Room a, Room b) {}

    /** Alle drei Minuten verschieben sich auf jeder Ebene, auf der jemand ist, die Gänge: ein, zwei Mauern gehen auf, ein, zwei Bögen zu. */
    static void wander(ServerLevel level, DungeonWorlds.Dungeon dungeon, int floor) {
        if (floor < 0 || floor >= dungeon.floorsBuilt()) {
            return;
        }
        long epoch = level.getGameTime() / SHIFT;
        long key = (long) dungeon.index() << 8 | floor;
        Long done = SHIFTED.get(key);
        if (done != null && done == epoch) {
            return;
        }
        if (shift(level, dungeon, floor, epoch)) {
            SHIFTED.put(key, epoch);
        }
    }

    /** Stellt die Mauern einer Ebene so, wie sie in dieser Zeit stehen sollen; {@code false}, wenn jemand im Weg stand (gleich nochmal). */
    public static boolean shift(ServerLevel level, DungeonWorlds.Dungeon dungeon, int floor, long epoch) {
        DungeonPlan plan = dungeon.plan();
        List<Wall> walls = new ArrayList<>();
        List<Wall> arches = new ArrayList<>();
        for (int i = 0; i < plan.grid; i++) {
            for (int j = 0; j < plan.grid; j++) {
                for (Direction dir : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                    Room a = plan.roomAt(floor, i, j);
                    Room b = plan.roomAt(floor, i + dir.getStepX(), j + dir.getStepZ());
                    if (a == null || b == null || a == b) {
                        continue;
                    }
                    Link link = plan.link(floor, i, j, dir);
                    // (nie eine Mauer zu einer Brücke hin auf: dahinter ist nur der Abgrund)
                    if (link == null && WANDER.contains(a.kind) && WANDER.contains(b.kind) && a.form != DungeonForms.Form.BRIDGE
                            && b.form != DungeonForms.Form.BRIDGE) {
                        walls.add(new Wall(i, j, dir, a, b));
                    } else if (link == Link.ARCH && !FIXED.contains(a.kind) && !FIXED.contains(b.kind)) {
                        arches.add(new Wall(i, j, dir, a, b));
                    }
                }
            }
        }
        RandomSource random = RandomSource.create(dungeon.seed() ^ (floor + 1) * 0x9E3779B97F4A7C15L ^ epoch * 0xC2B2AE3D27D4EB4FL);
        Util.shuffle(walls, random);
        Util.shuffle(arches, random);
        Set<Wall> open = new HashSet<>(walls.subList(0, Math.min(2, walls.size())));
        Set<Wall> closed = new HashSet<>();
        for (Wall arch : arches) {
            if (closed.size() >= 2) {
                break;
            }
            closed.add(arch);
            if (!connected(plan, floor, closed)) {
                closed.remove(arch);
            }
        }
        DungeonStyle style = DungeonStyle.of(dungeon.theme(), dungeon.seed());
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        boolean done = true;
        for (Wall wall : walls) {
            List<BlockPos> hole = DungeonBuilder.breach(dungeon.index(), floor, wall.i(), wall.j(), wall.dir());
            boolean isOpen = allAir(level, hole);
            boolean want = open.contains(wall);
            if (want && !isOpen && allWall(level, style, corner, hole) && clearAround(level, hole, wall.dir())) {
                carve(level, hole);
            } else if (!want && isOpen) {
                if (blocked(level, hole)) {
                    done = false;
                } else {
                    build(level, style, corner, hole);
                }
            }
        }
        for (Wall arch : arches) {
            List<BlockPos> hole = DungeonBuilder.opening(dungeon.index(), floor, arch.i(), arch.j(), arch.dir(), Link.ARCH);
            boolean isClosed = allWall(level, style, corner, hole);
            boolean want = closed.contains(arch);
            if (want && !isClosed && allAir(level, hole)) {
                if (blocked(level, hole)) {
                    done = false;
                } else {
                    build(level, style, corner, hole);
                }
            } else if (!want && isClosed) {
                carve(level, hole);
            }
        }
        return done;
    }

    /** Ist jeder Raum der Ebene vom Eingang aus noch zu erreichen, wenn diese Bögen zu sind? (Geheimtüren und Gitter zählen als Wege.) */
    private static boolean connected(DungeonPlan plan, int floor, Set<Wall> closed) {
        List<Room> rooms = plan.rooms(floor);
        Room start = null;
        for (Room room : rooms) {
            if (room.kind == Kind.START || room.kind == Kind.LANDING) {
                start = room;
                break;
            }
        }
        if (start == null) {
            return true;
        }
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<Room> queue = new ArrayDeque<>();
        seen.add(start.id);
        queue.add(start);
        while (!queue.isEmpty()) {
            Room room = queue.poll();
            for (int i = room.i0; i <= room.i1; i++) {
                for (int j = room.j0; j <= room.j1; j++) {
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        Link link = plan.link(floor, i, j, dir);
                        if (link == null || link == Link.ARCH && shut(closed, i, j, dir)) {
                            continue;
                        }
                        Room next = plan.roomAt(floor, i + dir.getStepX(), j + dir.getStepZ());
                        if (next != null && seen.add(next.id)) {
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return seen.size() == rooms.size();
    }

    private static boolean shut(Set<Wall> closed, int i, int j, Direction dir) {
        for (Wall wall : closed) {
            if (wall.i() == i && wall.j() == j && wall.dir() == dir
                    || wall.i() + wall.dir().getStepX() == i && wall.j() + wall.dir().getStepZ() == j && wall.dir().getOpposite() == dir) {
                return true;
            }
        }
        return false;
    }

    private static boolean allAir(ServerLevel level, List<BlockPos> hole) {
        for (BlockPos pos : hole) {
            if (!level.getBlockState(pos).isAir()) {
                return false;
            }
        }
        return true;
    }

    /** Steht dort überall genau das Mauerwerk, das der Bau dort hinsetzen würde? */
    private static boolean allWall(ServerLevel level, DungeonStyle style, BlockPos corner, List<BlockPos> hole) {
        for (BlockPos pos : hole) {
            if (!level.getBlockState(pos).equals(style.wall(pos.getX() - corner.getX(), pos.getY(), pos.getZ() - corner.getZ()))) {
                return false;
            }
        }
        return true;
    }

    /** Ist vor und hinter dem Durchbruch frei (kein Regal, keine Truhe an der Mauer)? */
    private static boolean clearAround(ServerLevel level, List<BlockPos> hole, Direction normal) {
        for (BlockPos pos : hole) {
            if (!level.getBlockState(pos.relative(normal)).isAir() || !level.getBlockState(pos.relative(normal.getOpposite())).isAir()) {
                return false;
            }
        }
        return true;
    }

    private static boolean blocked(ServerLevel level, List<BlockPos> hole) {
        return !level.getEntitiesOfClass(LivingEntity.class, box(hole).inflate(0.3), Entity::isAlive).isEmpty();
    }

    private static void carve(ServerLevel level, List<BlockPos> hole) {
        for (BlockPos pos : hole) {
            BlockState state = level.getBlockState(pos);
            if (pos.equals(hole.get(hole.size() / 2)) || level.getRandom().nextInt(3) == 0) {
                level.levelEvent(2001, pos, Block.getId(state));
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.playSound(null, hole.get(hole.size() / 2), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.4f, 0.4f);
    }

    private static void build(ServerLevel level, DungeonStyle style, BlockPos corner, List<BlockPos> hole) {
        for (BlockPos pos : hole) {
            BlockState state = style.wall(pos.getX() - corner.getX(), pos.getY(), pos.getZ() - corner.getZ());
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (pos.equals(hole.get(hole.size() / 2))) {
                level.levelEvent(2001, pos, Block.getId(state));
            }
        }
        level.playSound(null, hole.get(hole.size() / 2), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.4f, 0.4f);
    }
}
