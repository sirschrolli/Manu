package io.github.sirschrolli.kingdomsatwar.siege;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Courage;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Einstürzende Mauern (seit 2.0, Teil 10): Schlägt man in die Mauer einer Reichsburg ein Loch, das breiter ist, als das Mauerwerk darüber trägt, bricht alles darüber
 * zusammen. Unten bleibt ein Schutthaufen liegen, über den man in die Burg steigt: die Bresche. Zieht wieder Ruhe ein, mauern die Reiche sie nach ein paar Tagen zu.
 *
 * <p>Seine Wahl: „Nur an Burgen der Reiche“ – Siedlungen der Spieler und alles andere stürzen nie ein.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WallCollapse {
    /** So viele Blöcke weit trägt Mauerwerk frei über ein Loch. */
    private static final int SPAN = 2;
    /** Das Stück Mauer, das nach einem Treffer geprüft wird: so weit zur Seite, nach unten und nach oben. */
    private static final int WIDE = 9;
    private static final int DOWN = 7;
    private static final int UP = 24;
    private static final int MOST = 640;
    /** Weniger als so viele Blöcke bröckeln nur. */
    private static final int BREACH = 24;
    /** So lange rieselt es, bevor es kracht; dann fällt es, und dann liegt der Schutt. */
    private static final int WARNING = 12;
    private static final int LANDS = WARNING + 15;
    /** Nach drei ruhigen Tagen mauert das Reich die Bresche wieder zu. */
    private static final long REPAIRS = 72_000L;
    private static final int FAR = 1_000_000;

    private WallCollapse() {}

    // =====================================================================================
    // Was an den Burgen zu Bruch ging
    // =====================================================================================

    /** In dieser Burg herrscht jetzt ein anderes Reich (seit 2.0): Ihre Mauern sind noch genauso kaputt. */
    public static void succeed(ServerLevel level, Realm old, Realm now) {
        Damage damage = scars(level).castles.remove(old.id());
        if (damage != null) {
            scars(level).castles.put(now.id(), damage);
            save(level);
        }
    }

    /** Der Schaden an einer Burg: was wo einmal stand, und wann sie zuletzt getroffen wurde. */
    static final class Damage {
        private static final Codec<Damage> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("last").forGetter(d -> d.last),
                BlockState.CODEC.listOf().fieldOf("states").forGetter(d -> List.copyOf(new java.util.LinkedHashSet<>(d.was.values()))),
                Codec.LONG_STREAM.fieldOf("at").forGetter(d -> d.was.keySet().stream().mapToLong(Long::longValue)),
                Codec.INT_STREAM.fieldOf("what").forGetter(d -> {
                    List<BlockState> states = List.copyOf(new java.util.LinkedHashSet<>(d.was.values()));
                    Map<BlockState, Integer> number = new HashMap<>();
                    for (int k = 0; k < states.size(); k++) {
                        number.put(states.get(k), k);
                    }
                    return d.was.values().stream().mapToInt(number::get);
                })).apply(i, Damage::new));

        long last;
        final Map<Long, BlockState> was = new LinkedHashMap<>();

        Damage() {}

        private Damage(long last, List<BlockState> states, LongStream at, IntStream what) {
            this.last = last;
            long[] places = at.toArray();
            int[] numbers = what.toArray();
            for (int i = 0; i < Math.min(places.length, numbers.length); i++) {
                if (numbers[i] >= 0 && numbers[i] < states.size()) {
                    this.was.put(places[i], states.get(numbers[i]));
                }
            }
        }
    }

    /** Der Schaden an allen Burgen (an der Oberwelt gespeichert). */
    public static final class Scars {
        public static final Codec<Scars> CODEC = Codec.unboundedMap(Codec.STRING, Damage.CODEC).xmap(Scars::new, s -> s.castles);

        final Map<String, Damage> castles = new HashMap<>();

        public Scars() {}

        private Scars(Map<String, Damage> castles) {
            this.castles.putAll(castles);
        }
    }

    private static Scars scars(ServerLevel level) {
        return level.getData(ModAttachments.CASTLE_SCARS);
    }

    private static void save(ServerLevel level) {
        level.setData(ModAttachments.CASTLE_SCARS, scars(level));
    }

    /** Eine Burg: wem sie gehört und wo sie steht. */
    record Site(Realm realm, BoundingBox box) {}

    private static @Nullable Site lastCastle;
    /** (für Tests und Vorführungen) Hier steht eine Burg, auch wenn die Welt keine kennt. */
    private static @Nullable Site devCastle;

    /** (für Tests und Vorführungen) Bis zum nächsten Aufruf gilt dieser Kasten als Burg dieses Reichs. */
    public static void devCastle(@Nullable Realm realm, @Nullable BoundingBox box) {
        devCastle = realm == null || box == null ? null : new Site(realm, box);
    }

    /** Die Burg an dieser Stelle, wenn sie noch einem Reich gehört. */
    static @Nullable Site castle(ServerLevel level, BlockPos pos) {
        if (level != level.getServer().overworld()) {
            return null;
        }
        if (devCastle != null && devCastle.box.isInside(pos)) {
            return devCastle;
        }
        if (lastCastle == null || !lastCastle.box.isInside(pos)) {
            RealmCastlePiece piece = RealmWar.castleAt(level, pos);
            lastCastle = piece == null ? null : new Site(piece.realm(), piece.getBoundingBox());
        }
        return lastCastle == null || RealmState.of(level).isConquered(lastCastle.realm) ? null : lastCastle;
    }

    /** Dieser Block einer Burg geht gerade zu Bruch: So stand er einmal da. */
    static void remember(ServerLevel level, BlockPos pos, BlockState state) {
        Site castle = castle(level, pos);
        if (castle != null) {
            Damage damage = scars(level).castles.computeIfAbsent(castle.realm().id(), id -> new Damage());
            damage.was.putIfAbsent(pos.asLong(), state);
            damage.last = level.getGameTime();
            save(level);
        }
    }

    // =====================================================================================
    // Was trägt, was fällt
    // =====================================================================================

    /** Ein Ausschnitt der Mauer als Würfel aus vollen und leeren Zellen. */
    static final class Window {
        final int x0;
        final int y0;
        final int z0;
        final int w;
        final int h;
        final int d;

        Window(int x0, int y0, int z0, int x1, int y1, int z1) {
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.w = x1 - x0 + 1;
            this.h = y1 - y0 + 1;
            this.d = z1 - z0 + 1;
        }

        int at(int x, int y, int z) {
            return (y * this.d + z) * this.w + x;
        }

        int size() {
            return this.w * this.h * this.d;
        }

        BlockPos pos(int cell) {
            int x = cell % this.w;
            int z = cell / this.w % this.d;
            return new BlockPos(this.x0 + x, this.y0 + cell / (this.w * this.d), this.z0 + z);
        }
    }

    /**
     * Wie weit jede volle Zelle zur Seite reichen muss, bis etwas sie trägt: Senkrecht trägt Stein beliebig weit, waagerecht kostet jeder Block einen Schritt. Getragen wird
     * von der untersten Schicht und vom Mauerwerk am Rand des Ausschnitts.
     */
    static int[] reach(Window window, boolean[] solid) {
        int[] cost = new int[window.size()];
        Arrays.fill(cost, FAR);
        ArrayDeque<Integer> open = new ArrayDeque<>();
        for (int y = 0; y < window.h; y++) {
            for (int z = 0; z < window.d; z++) {
                for (int x = 0; x < window.w; x++) {
                    int cell = window.at(x, y, z);
                    if (solid[cell] && (y == 0 || x == 0 || z == 0 || x == window.w - 1 || z == window.d - 1)) {
                        cost[cell] = 0;
                        open.add(cell);
                    }
                }
            }
        }
        while (!open.isEmpty()) {
            int cell = open.pollFirst();
            int x = cell % window.w;
            int z = cell / window.w % window.d;
            int y = cell / (window.w * window.d);
            int now = cost[cell];
            step(window, solid, cost, open, x, y + 1, z, now, 0);
            step(window, solid, cost, open, x + 1, y, z, now, 1);
            step(window, solid, cost, open, x - 1, y, z, now, 1);
            step(window, solid, cost, open, x, y, z + 1, now, 1);
            step(window, solid, cost, open, x, y, z - 1, now, 1);
            step(window, solid, cost, open, x, y - 1, z, now, 1);
        }
        return cost;
    }

    private static void step(Window window, boolean[] solid, int[] cost, ArrayDeque<Integer> open, int x, int y, int z, int now, int more) {
        if (x < 0 || y < 0 || z < 0 || x >= window.w || y >= window.h || z >= window.d) {
            return;
        }
        int cell = window.at(x, y, z);
        if (solid[cell] && cost[cell] > now + more) {
            cost[cell] = now + more;
            if (more == 0) {
                open.addFirst(cell);
            } else {
                open.addLast(cell);
            }
        }
    }

    /** Welche Zellen jetzt fallen: Sie trugen sich vorher ({@code was}) und haben nach dem Loch ({@code now}) keinen Halt mehr. {@code now} verliert sie dabei. */
    static Set<Integer> loose(Window window, boolean[] was, boolean[] now) {
        int[] before = reach(window, was);
        Set<Integer> falls = new HashSet<>();
        for (int round = 0; round < 6; round++) {
            int[] after = reach(window, now);
            int found = 0;
            for (int cell = 0; cell < now.length; cell++) {
                if (now[cell] && after[cell] > SPAN && (after[cell] >= before[cell] + 2 || after[cell] >= FAR && before[cell] < FAR)) {
                    falls.add(cell);
                    found++;
                }
            }
            if (found == 0) {
                break;
            }
            for (int cell : falls) {
                now[cell] = false;
            }
        }
        return falls;
    }

    private static boolean holds(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.getCollisionShape(level, pos).isEmpty() && !SiegeImpacts.isBrush(state);
    }

    /** Nach einem Einschlag bei {@code at}: Hält die Mauer darüber noch? Gibt zurück, wie viele Blöcke fallen. */
    static int after(ServerLevel level, Vec3 at, Vec3 dir, @Nullable Entity causing) {
        BlockPos c = BlockPos.containing(at);
        Site castle = castle(level, c);
        Damage damage = castle == null ? null : scars(level).castles.get(castle.realm().id());
        if (damage == null) {
            return 0;
        }
        BoundingBox box = castle.box();
        Window window = new Window(c.getX() - WIDE, Math.max(level.getMinY(), c.getY() - DOWN), c.getZ() - WIDE, c.getX() + WIDE, Math.min(box.maxY(), c.getY() + UP), c.getZ() + WIDE);
        if (window.h < 4 || !level.isLoaded(c)) {
            return 0;
        }
        boolean[] was = new boolean[window.size()];
        boolean[] now = new boolean[window.size()];
        for (int cell = 0; cell < now.length; cell++) {
            BlockPos pos = window.pos(cell);
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            now[cell] = holds(level, pos, state);
            BlockState once = damage.was.get(pos.asLong());
            was[cell] = once == null ? now[cell] : holds(level, pos, once);
        }
        SiegeImpacts.Protection protection = SiegeImpacts.Protection.at(level, at);
        Set<Integer> cells = loose(window, was, now);
        List<BlockPos> falls = new ArrayList<>();
        for (int cell : cells) {
            BlockPos pos = window.pos(cell);
            BlockState state = level.getBlockState(pos);
            if (box.isInside(pos) && SiegeImpacts.breakable(level, pos, state, 1200.0f) && !protection.covers(pos)) {
                falls.add(pos);
            }
        }
        if (falls.isEmpty()) {
            return 0;
        }
        falls.sort(Comparator.comparingInt(BlockPos::getY));
        if (falls.size() > MOST) {
            falls = new ArrayList<>(falls.subList(0, MOST));
        }
        RUNNING.add(new Fall(castle.realm(), falls, c, dir, causing == null ? null : causing.getUUID(), level.getGameTime()));
        return falls.size();
    }

    // =====================================================================================
    // Der Einsturz
    // =====================================================================================

    private static final class Fall {
        final Realm realm;
        final List<BlockPos> cells;
        final BlockPos at;
        final Vec3 dir;
        final @Nullable UUID causing;
        final long since;
        final Map<Long, Integer> columns = new HashMap<>();
        final List<BlockState> stone = new ArrayList<>();
        final List<Heap> heap = new ArrayList<>();
        int laid;

        Fall(Realm realm, List<BlockPos> cells, BlockPos at, Vec3 dir, @Nullable UUID causing, long since) {
            this.realm = realm;
            this.cells = cells;
            this.at = at;
            this.dir = dir;
            this.causing = causing;
            this.since = since;
            for (BlockPos pos : cells) {
                this.columns.merge(BlockPos.asLong(pos.getX(), 0, pos.getZ()), pos.getY(), Math::min);
            }
        }

        boolean breach() {
            return this.cells.size() >= BREACH;
        }
    }

    private record Heap(BlockPos pos, BlockState state) {}

    private static final List<Fall> RUNNING = new ArrayList<>();

    /** (für Tests und beim Verlassen einer Welt) */
    public static void clear() {
        RUNNING.clear();
        lastCastle = null;
    }

    public static boolean running() {
        return !RUNNING.isEmpty();
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (!RUNNING.isEmpty()) {
            for (Fall fall : List.copyOf(RUNNING)) {
                if (run(level, fall, (int) (level.getGameTime() - fall.since))) {
                    RUNNING.remove(fall);
                }
            }
        }
        if (level.getGameTime() % 400 == 91) {
            repair(level, false);
        }
    }

    private static boolean run(ServerLevel level, Fall fall, int t) {
        RandomSource random = level.getRandom();
        Vec3 mid = middle(fall);
        if (t < WARNING) {
            // es knirscht und rieselt
            for (int i = 0; i < 4; i++) {
                BlockPos pos = fall.cells.get(random.nextInt(fall.cells.size()));
                BlockState state = level.getBlockState(pos);
                if (!state.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 6, 0.4, 0.1, 0.4, 0.02);
                    level.sendParticles(io.github.sirschrolli.kingdomsatwar.registry.ModParticles.STONE_DUST.get(), pos.getX() + 0.5, pos.getY() - 0.2, pos.getZ() + 0.5, 1, 0.4, 0.1, 0.4, 0.01);
                }
            }
            if (t == 0) {
                SiegeImpacts.sound(level, mid, ModSounds.WALL_CREAK.get(), 1.0f, 0.92f + random.nextFloat() * 0.14f);
            }
            return false;
        }
        if (t == WARNING) {
            drop(level, fall, mid);
            return false;
        }
        if (t < LANDS) {
            if (t % 2 == 0) {
                dust(level, fall, 5);
            }
            return false;
        }
        if (!fall.breach()) {
            return true;
        }
        if (t == LANDS) {
            SiegeImpacts.shake(level, mid, 1.2f, 18, 40.0);
            dust(level, fall, 40);
            plan(level, fall);
        }
        // der Schutt türmt sich auf
        int until = Math.min(fall.heap.size(), Mth.ceil(fall.heap.size() * (t - LANDS + 1) / 7.0f));
        for (; fall.laid < until; fall.laid++) {
            Heap one = fall.heap.get(fall.laid);
            BlockState there = level.getBlockState(one.pos);
            if (!there.canBeReplaced() || !level.getEntitiesOfClass(Player.class, new AABB(one.pos)).isEmpty()) {
                continue;
            }
            remember(level, one.pos, there);
            level.setBlock(one.pos, one.state, Block.UPDATE_ALL);
            for (LivingEntity on : level.getEntitiesOfClass(LivingEntity.class, new AABB(one.pos))) {
                on.setPos(on.getX(), one.pos.getY() + 1.0, on.getZ());
            }
        }
        if (t % 2 == 0) {
            dust(level, fall, 10);
        }
        if (t < LANDS + 12) {
            return false;
        }
        opened(level, fall, mid);
        return true;
    }

    private static Vec3 middle(Fall fall) {
        double x = 0.0;
        double z = 0.0;
        for (long column : fall.columns.keySet()) {
            x += BlockPos.getX(column) + 0.5;
            z += BlockPos.getZ(column) + 0.5;
        }
        int n = fall.columns.size();
        return new Vec3(x / n, fall.cells.getFirst().getY() + 1.0, z / n);
    }

    /** Alles, was keinen Halt mehr hat, bricht auf einmal los. */
    private static void drop(ServerLevel level, Fall fall, Vec3 mid) {
        RandomSource random = level.getRandom();
        int shown = 0;
        float share = Math.min(1.0f, 110.0f / fall.cells.size());
        AABB area = null;
        for (BlockPos pos : fall.cells) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            remember(level, pos, state);
            if (state.isCollisionShapeFullBlock(level, pos) && !state.hasBlockEntity()) {
                fall.stone.add(state);
            }
            area = area == null ? new AABB(pos) : area.minmax(new AABB(pos));
            if (!state.hasBlockEntity() && random.nextFloat() < share && shown < 130) {
                FallingBlockEntity chunk = FallingBlockEntity.fall(level, pos, state);
                chunk.disableDrop();
                chunk.setHurtsEntities(1.5f, 12);
                Vec3 out = new Vec3(pos.getX() + 0.5 - mid.x, 0.0, pos.getZ() + 0.5 - mid.z).scale(0.02);
                chunk.setDeltaMovement(out.x - fall.dir.x * 0.05 + (random.nextDouble() - 0.5) * 0.09, -0.05 - random.nextDouble() * 0.12, out.z - fall.dir.z * 0.05 + (random.nextDouble() - 0.5) * 0.09);
                shown++;
            } else {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // was nur noch an den gefallenen Steinen hing (Fackeln, Banner, Ranken)
        for (BlockPos pos : fall.cells) {
            for (Direction side : Direction.values()) {
                BlockPos beside = pos.relative(side);
                BlockState state = level.getBlockState(beside);
                if (!state.isAir() && !state.canSurvive(level, beside)) {
                    remember(level, beside, state);
                    level.destroyBlock(beside, false);
                }
            }
        }
        if (fall.breach()) {
            SiegeImpacts.sound(level, mid, ModSounds.WALL_COLLAPSE.get(), 1.0f, 0.95f + random.nextFloat() * 0.1f);
        } else {
            SiegeImpacts.sound(level, mid, SoundEvents.GRAVEL_BREAK, 3.0f, 0.5f);
            SiegeImpacts.sound(level, mid, SoundEvents.DEEPSLATE_BRICKS_BREAK, 2.0f, 0.5f);
        }
        SiegeImpacts.shake(level, mid, 0.8f, 16, 34.0);
        if (area != null) {
            for (LivingEntity on : level.getEntitiesOfClass(LivingEntity.class, area.inflate(0.6, 2.0, 0.6), LivingEntity::isAlive)) {
                on.push((random.nextDouble() - 0.5) * 0.3, 0.1, (random.nextDouble() - 0.5) * 0.3);
                on.needsSync = true;
            }
        }
        dust(level, fall, 16);
    }

    private static void dust(ServerLevel level, Fall fall, int count) {
        RandomSource random = level.getRandom();
        List<Long> columns = List.copyOf(fall.columns.keySet());
        for (int i = 0; i < count; i++) {
            long column = columns.get(random.nextInt(columns.size()));
            double x = BlockPos.getX(column) + random.nextDouble() * 3.0 - 1.0;
            double z = BlockPos.getZ(column) + random.nextDouble() * 3.0 - 1.0;
            double y = fall.columns.get(column) + random.nextDouble() * 2.5 - 1.5;
            if (i % 6 == 0) {
                Blasts.rubble(level, new Vec3(x, y + 0.4, z), new Vec3(1.6, 1.0, 1.6), count > 8 ? 1.0f : 0.5f,
                        fall.stone.isEmpty() ? Blocks.STONE_BRICKS.defaultBlockState() : fall.stone.get(random.nextInt(fall.stone.size())));
            }
        }
    }

    /** Wohin der Schutt fällt: in das Loch und als Rampe nach beiden Seiten, gerade so steil, dass man hinaufkommt. */
    private static void plan(ServerLevel level, Fall fall) {
        RandomSource random = level.getRandom();
        // der Boden der Bresche: So hoch steht die Mauer unter dem Loch noch
        List<Integer> stumps = new ArrayList<>();
        for (Map.Entry<Long, Integer> column : fall.columns.entrySet()) {
            stumps.add(floor(level, BlockPos.getX(column.getKey()), column.getValue(), BlockPos.getZ(column.getKey())));
        }
        stumps.sort(null);
        int sill = stumps.get(stumps.size() * 2 / 3) + 1;
        int reach = 9;
        int x0 = fall.columns.keySet().stream().mapToInt(BlockPos::getX).min().orElse(0) - reach;
        int x1 = fall.columns.keySet().stream().mapToInt(BlockPos::getX).max().orElse(0) + reach;
        int z0 = fall.columns.keySet().stream().mapToInt(BlockPos::getZ).min().orElse(0) - reach;
        int z1 = fall.columns.keySet().stream().mapToInt(BlockPos::getZ).max().orElse(0) + reach;
        SiegeImpacts.Protection protection = SiegeImpacts.Protection.at(level, Vec3.atCenterOf(fall.at));
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double near = Double.MAX_VALUE;
                for (long column : fall.columns.keySet()) {
                    near = Math.min(near, Math.hypot(BlockPos.getX(column) - x, BlockPos.getZ(column) - z));
                }
                double high = sill + 0.9 - near * 0.52 + (random.nextDouble() - 0.5) * 0.5;
                int ground = floor(level, x, sill + 1, z);
                if (near > reach || sill - ground > 12 || high < ground + 0.5) {
                    continue;
                }
                int full = Mth.floor(high) - ground;
                for (int i = 1; i <= full; i++) {
                    lay(level, fall, protection, new BlockPos(x, ground + i, z), rubble(fall, random));
                }
                if (high - Mth.floor(high) >= 0.4) {
                    lay(level, fall, protection, new BlockPos(x, ground + full + 1, z), slab(rubble(fall, random)));
                }
            }
        }
        fall.heap.sort(Comparator.comparingInt(one -> one.pos.getY()));
    }

    private static void lay(ServerLevel level, Fall fall, SiegeImpacts.Protection protection, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).canBeReplaced() && !protection.covers(pos)) {
            fall.heap.add(new Heap(pos, state));
        }
    }

    /** Die oberste feste Schicht unter {@code y} (höchstens vierzehn Blöcke tiefer). */
    private static int floor(ServerLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        for (int i = 0; i < 14; i++) {
            pos.setY(y - i);
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() && !state.getCollisionShape(level, pos).isEmpty()) {
                return y - i;
            }
        }
        return y - 14;
    }

    private static BlockState rubble(Fall fall, RandomSource random) {
        float roll = random.nextFloat();
        if (fall.stone.isEmpty() || roll < 0.3f) {
            return Blocks.COBBLESTONE.defaultBlockState();
        }
        return roll < 0.38f ? Blocks.GRAVEL.defaultBlockState() : roll < 0.45f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : fall.stone.get(random.nextInt(fall.stone.size()));
    }

    private static final Map<Block, BlockState> SLABS = new HashMap<>();

    /** Die Stufe aus demselben Stein (gibt es keine, eine aus Bruchstein). */
    static BlockState slab(BlockState full) {
        return SLABS.computeIfAbsent(full.getBlock(), block -> {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            String path = id.getPath().replace("cracked_", "").replace("mossy_cobblestone", "mossy_cobblestone");
            for (String name : List.of(path + "_slab", path.endsWith("s") ? path.substring(0, path.length() - 1) + "_slab" : path + "_slab", path.replace("_planks", "_slab"))) {
                Block found = BuiltInRegistries.BLOCK.getValue(id.withPath(name));
                if (found instanceof SlabBlock) {
                    return found.defaultBlockState();
                }
            }
            return Blocks.COBBLESTONE_SLAB.defaultBlockState();
        });
    }

    /** Die Bresche ist offen: Die Verteidiger erschrecken, die Belagerer jubeln. */
    private static void opened(ServerLevel level, Fall fall, Vec3 mid) {
        Entity causing = fall.causing == null ? null : level.getEntity(fall.causing);
        Courage.shock(level, mid, 20.0, 34.0f, causing);
        UUID lord = causing instanceof io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity soldier ? soldier.getOwnerId() : fall.causing;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(mid) < 80.0 * 80.0 && RealmState.of(level).atWar(fall.realm, player.getUUID())) {
                player.sendSystemMessage(Component.translatable("siege.kingdomsatwar.breach", fall.realm.shortName()).withStyle(ChatFormatting.GOLD));
                if (player.getUUID().equals(lord)) {
                    Achievements.grant(player, "kingdoms/breach");
                }
            }
        }
        KingdomsAtWar.LOGGER.info("Bresche in der Burg von {} bei {}: {} Blöcke gefallen, {} Schutt", fall.realm.id(), fall.at.toShortString(), fall.cells.size(), fall.heap.size());
    }

    // =====================================================================================
    // Wiederaufbau
    // =====================================================================================

    /** Nach drei ruhigen Tagen (und wenn niemand zusieht) steht die Mauer wieder. {@code now}: sofort, für Tests. */
    static int repair(ServerLevel level, boolean now) {
        Scars scars = scars(level);
        if (scars.castles.isEmpty()) {
            return 0;
        }
        int laid = 0;
        for (Map.Entry<String, Damage> one : List.copyOf(scars.castles.entrySet())) {
            Realm realm = Realm.byId(one.getKey());
            Damage damage = one.getValue();
            if (realm == null || damage.was.isEmpty()) {
                scars.castles.remove(one.getKey());
                save(level);
                continue;
            }
            if (RealmState.of(level).isConquered(realm)) {
                continue;                                                                           // (jetzt ist es die Burg eines Spielers: Er baut selbst oder gibt es in Auftrag, mend)
            }
            if (!now && level.getGameTime() - damage.last < REPAIRS) {
                continue;
            }
            List<Long> done = new ArrayList<>();
            for (Map.Entry<Long, BlockState> block : damage.was.entrySet()) {
                BlockPos pos = BlockPos.of(block.getKey());
                if (!level.isLoaded(pos)) {
                    continue;
                }
                if (!now && level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 48.0, false) != null) {
                    break;
                }
                level.setBlock(pos, block.getValue(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                done.add(block.getKey());
                if (++laid >= 1500 && !now) {
                    break;
                }
            }
            if (!done.isEmpty()) {
                done.forEach(damage.was::remove);
                if (damage.was.isEmpty()) {
                    scars.castles.remove(one.getKey());
                }
                save(level);
            }
        }
        return laid;
    }

    /**
     * Die Maurer des neuen Herrn bessern seine eroberte Burg aus (höchstens {@code most} Blöcke): von unten nach oben, und nur, wo nichts anderes gebaut wurde – dort liegt Schutt oder nichts.
     * Gibt zurück, wie viele Blöcke wieder stehen.
     */
    public static int mend(ServerLevel level, Realm realm, int most) {
        Scars scars = scars(level);
        Damage damage = scars.castles.get(realm.id());
        if (damage == null || most <= 0) {
            return 0;
        }
        int laid = 0;
        List<Long> order = new ArrayList<>(damage.was.keySet());
        order.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        for (Long key : order) {
            BlockPos pos = BlockPos.of(key);
            if (laid >= most) {
                break;
            }
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState now = level.getBlockState(pos);
            BlockState then = damage.was.get(key);
            // (Truhen, Betten, Tische: Das hat jemand hingestellt)
            if (level.getBlockEntity(pos) == null && (now.isAir() || now.canBeReplaced() || then.isAir() || now.is(then.getBlock()))) {
                level.setBlock(pos, then, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                laid++;
            }
            damage.was.remove(key);
        }
        if (damage.was.isEmpty()) {
            scars.castles.remove(realm.id());
        }
        save(level);
        return laid;
    }

    /** Wie viele Blöcke an der Burg dieses Reichs fehlen oder zu viel sind. */
    public static int damage(ServerLevel level, Realm realm) {
        Damage damage = scars(level).castles.get(realm.id());
        return damage == null ? 0 : damage.was.size();
    }
}
