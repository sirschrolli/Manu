package io.github.sirschrolli.kingdomsatwar.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.entity.villager.DungeonTrader;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Stände der Dungeonhändler (seit 3.2.9): Kommt ein Spieler in die Nähe eines Dorfs (kein Vampirdorf), baut sich dort am Rand des
 * Dorfplatzes ein Dungeonhändler einen Stand auf – auch in älteren Welten. Der Stand ist dunkel: eine Theke aus zwei Fässern und einer
 * Platte aus Schwarzeiche, darauf ein Schädel, eine Seelenlaterne und violette Kerzen; neben dem Händler zwei hohe Pfosten mit je einer
 * Seelenlaterne, darauf ein Sonnensegel aus schwarzer und violetter Wolle mit einem Vordach über den Kunden. Der Stand blickt zur Mitte des
 * Platzes, an der schönsten Stelle (vorn offen, kein Baum daneben). Wo er keinen Platz findet (ebener, fester Boden, darüber frei, keine
 * Tür und möglichst kein Weg), steht der Händler ohne Stand in der Nähe der Mitte.
 *
 * <p>Wo jedes Dorf seinen Händler hat, steht in der Oberwelt ({@link Stands}); fehlt er (nach {@code /kill}), stellt sich ein neuer an
 * denselben Platz – aber erst, wenn die Wesen ringsum geladen sind (so stehen nie zwei da).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonTraders {
    /** So oft (Ticks) schaut jeder Spieler nach Dörfern ringsum. */
    private static final int EVERY = 60;
    /** In diesem Umkreis um einen Spieler (Blöcke) bekommt ein Dorf seinen Händler. */
    private static final int NEAR = 80;
    /** Wo der Stand stehen darf: Ring um die Mitte des Platzes (Blöcke). */
    private static final int MIN_RING = 4;
    private static final int MAX_RING = 13;
    /** In diesem Umkreis um seinen Platz zählt ein Händler als „da“. */
    private static final double PRESENT = 12.0;

    private DungeonTraders() {}

    // =====================================================================================
    // Was die Welt sich merkt
    // =====================================================================================

    /** Der Platz eines Händlers: wo er hinter der Theke steht, wohin er blickt, ob er einen Stand hat. */
    public record Stand(BlockPos home, Direction facing, boolean stall) {
        static final Codec<Stand> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("home").forGetter(Stand::home),
                Direction.CODEC.fieldOf("facing").forGetter(Stand::facing),
                Codec.BOOL.optionalFieldOf("stall", true).forGetter(Stand::stall)
        ).apply(instance, Stand::new));
    }

    /** Die Plätze aller Dorfhändler (je Dorf einer, nach dem Startchunk des Dorfs). */
    public static final class Stands {
        public static final Codec<Stands> CODEC = Codec.unboundedMap(Codec.STRING, Stand.CODEC).xmap(Stands::new, s -> s.stands);

        private final Map<String, Stand> stands = new HashMap<>();

        public Stands() {
        }

        private Stands(Map<String, Stand> stands) {
            this.stands.putAll(stands);
        }
    }

    private static Stands stands(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.DUNGEON_TRADERS);
    }

    private static void save(ServerLevel level, Stands stands) {
        level.getServer().overworld().setData(ModAttachments.DUNGEON_TRADERS, stands);
    }

    private static String key(BlockPos center) {
        ChunkPos chunk = VillageLocator.startChunk(center);
        return chunk.x() + "," + chunk.z();
    }

    /** Der gemerkte Platz des Händlers im Dorf um {@code center} (oder {@code null}). */
    public static @Nullable Stand stand(ServerLevel level, BlockPos center) {
        return stands(level).stands.get(key(center));
    }

    /** Vergisst den Platz (nur für Tests und Befehle: Stand und Händler bleiben, wie sie sind). */
    public static void forget(ServerLevel level, BlockPos center) {
        Stands stands = stands(level);
        if (stands.stands.remove(key(center)) != null) {
            save(level, stands);
        }
    }

    // =====================================================================================
    // Takt
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY != 23) {
            return;
        }
        ServerLevel overworld = server.overworld();
        for (ServerPlayer player : overworld.players()) {
            if (player.isSpectator()) {
                continue;
            }
            for (VillageLocator.Found village : VillageLocator.within(overworld, player.blockPosition(), NEAR)) {
                if (!village.night()) {
                    settle(overworld, village.center());
                }
            }
        }
    }

    /**
     * Sorgt dafür, dass im Dorf um {@code center} (die Mitte des Dorfplatzes) ein Dungeonhändler steht: beim ersten Mal sucht er sich
     * einen Platz und baut seinen Stand auf; fehlt er später, tritt ein neuer an seinen Platz. Gibt den Händler zurück (oder {@code
     * null}, solange die Gegend nicht geladen ist).
     */
    public static @Nullable DungeonTrader settle(ServerLevel level, BlockPos center) {
        Stands stands = stands(level);
        String key = key(center);
        Stand stand = stands.stands.get(key);
        if (stand == null) {
            if (!loaded(level, center, MAX_RING + 3)) {
                return null;
            }
            stand = place(level, center);
            if (stand == null) {
                return null;
            }
            if (stand.stall()) {
                build(level, stand.home(), stand.facing());
            }
            stands.stands.put(key, stand);
            save(level, stands);
        }
        if (!loaded(level, stand.home(), (int) PRESENT + 2)) {
            return null;
        }
        List<DungeonTrader> present = level.getEntitiesOfClass(DungeonTrader.class, new AABB(stand.home()).inflate(PRESENT));
        if (!present.isEmpty()) {
            return present.getFirst();
        }
        DungeonTrader trader = ModEntities.DUNGEON_TRADER.get().create(level, EntitySpawnReason.STRUCTURE);
        if (trader == null) {
            return null;
        }
        int variant = level.getRandom().nextInt(DungeonTrader.VARIANTS);
        trader.setup(variant, TownNames.citizen(level.getRandom(), variant == DungeonTrader.VARIANTS - 1), stand.home());
        float yaw = stand.facing().toYRot();
        trader.snapTo(stand.home().getX() + 0.5, stand.home().getY(), stand.home().getZ() + 0.5, yaw, 0.0f);
        trader.setYHeadRot(yaw);
        trader.setYBodyRot(yaw);
        trader.finalizeSpawn(level, level.getCurrentDifficultyAt(stand.home()), EntitySpawnReason.STRUCTURE, null);
        level.addFreshEntity(trader);
        return trader;
    }

    /** Sind die Chunks (samt ihren Wesen) im Umkreis von {@code radius} Blöcken geladen? */
    private static boolean loaded(ServerLevel level, BlockPos pos, int radius) {
        for (int cx = (pos.getX() - radius) >> 4; cx <= (pos.getX() + radius) >> 4; cx++) {
            for (int cz = (pos.getZ() - radius) >> 4; cz <= (pos.getZ() + radius) >> 4; cz++) {
                if (!level.hasChunk(cx, cz) || !level.areEntitiesLoaded(ChunkPos.pack(cx, cz))) {
                    return false;
                }
            }
        }
        return true;
    }

    // =====================================================================================
    // Der Platz
    // =====================================================================================

    /**
     * Ein Platz für den Stand am Rand des Dorfplatzes, der Stand blickt zur Mitte: der schönste unter allen, die passen (Ring um Ring von
     * innen nach außen, zuerst ohne Wegeboden, dann mit) – vor ihm offen, kein Baum, der ihn bedrängt, und nicht weit von der Mitte. Findet
     * sich keiner, ein Platz ohne Stand nah der Mitte.
     */
    static @Nullable Stand place(ServerLevel level, BlockPos center) {
        for (boolean roads : new boolean[] {false, true}) {
            Stand best = null;
            double bestScore = -Double.MAX_VALUE;
            for (int r = MIN_RING + 1; r <= MAX_RING; r++) {
                int steps = Math.max(12, r * 6);
                for (int i = 0; i < steps; i++) {
                    double angle = i * Math.PI * 2.0 / steps + r * 0.37;
                    int x = center.getX() + (int) Math.round(Math.cos(angle) * r);
                    int z = center.getZ() + (int) Math.round(Math.sin(angle) * r);
                    BlockPos home = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                    if (Math.abs(home.getY() - center.getY()) > 2) {
                        continue;
                    }
                    Direction facing = Direction.getApproximateNearest(center.getX() - x, 0, center.getZ() - z);
                    if (facing.getAxis().isVertical()) {
                        continue;
                    }
                    if (fits(level, home, facing, roads)) {
                        double score = openness(level, home, facing) - r * 0.4;
                        if (score > bestScore) {
                            bestScore = score;
                            best = new Stand(home, facing, true);
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        // ohne Stand: fester Boden, zwei Blöcke frei
        for (int r = MIN_RING; r <= MAX_RING; r++) {
            for (int i = 0; i < 16; i++) {
                double angle = i * Math.PI / 8.0;
                int x = center.getX() + (int) Math.round(Math.cos(angle) * r);
                int z = center.getZ() + (int) Math.round(Math.sin(angle) * r);
                BlockPos home = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (Math.abs(home.getY() - center.getY()) <= 2 && ground(level, home.below(), true) && free(level, home) && free(level, home.above())) {
                    Direction facing = Direction.getApproximateNearest(center.getX() - x, 0, center.getZ() - z);
                    return new Stand(home, facing.getAxis().isVertical() ? Direction.SOUTH : facing, false);
                }
            }
        }
        // (nirgends fester Boden – ein Dorf auf Stelzen über dem Wasser): dann eben mitten auf dem Platz, damit nicht jedes Mal gesucht wird
        return new Stand(new BlockPos(center.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ()),
                center.getZ()), Direction.SOUTH, false);
    }

    /**
     * Passt der Stand hierher? {@code home}: wo der Händler steht (die Füße); vor ihm ({@code facing}) die Theke, davor der Platz der
     * Kunden. Hinter-, Theken- und Kundenreihe je drei breit: eben, fester Boden (Hinter- und Thekenreihe), darüber vier Blöcke frei;
     * ringsum keine Tür; ohne {@code roads} auch kein Wegeboden darunter.
     */
    static boolean fits(ServerLevel level, BlockPos home, Direction facing, boolean roads) {
        Direction side = facing.getClockWise();
        for (int d = 0; d <= 2; d++) {
            for (int w = -1; w <= 1; w++) {
                BlockPos at = home.relative(facing, d).relative(side, w);
                if (d <= 1 && !ground(level, at.below(), roads)) {
                    return false;
                }
                if (d == 2 && !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) {
                    return false;
                }
                for (int dy = 0; dy <= 3; dy++) {
                    if (!free(level, at.above(dy))) {
                        return false;
                    }
                }
            }
        }
        // keine Tür in der Nähe (der Stand versperrte sie) – und hinter dem Händler ein Block Luft (er soll nicht an der Wand kleben)
        for (int d = -2; d <= 3; d++) {
            for (int w = -2; w <= 2; w++) {
                for (int dy = 0; dy <= 1; dy++) {
                    if (level.getBlockState(home.relative(facing, d).relative(side, w).above(dy)).getBlock() instanceof DoorBlock) {
                        return false;
                    }
                }
            }
        }
        return free(level, home.relative(facing.getOpposite())) && free(level, home.relative(facing.getOpposite()).above());
    }

    /**
     * Wie schön der Platz ist: Vor der Kundenreihe soll der Platz offen sein (fünf breit, drei tief: ebener Boden, frei darüber – dort
     * kommen die Kunden, von dort sieht man den Stand), und kein Baum soll ihn bedrängen (Stämme und Laub ringsum zählen dagegen).
     */
    static double openness(ServerLevel level, BlockPos home, Direction facing) {
        Direction side = facing.getClockWise();
        double score = 0.0;
        for (int d = 3; d <= 5; d++) {
            for (int w = -2; w <= 2; w++) {
                BlockPos column = home.relative(facing, d).relative(side, w);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
                // (die erste Reihe eben – dort tritt man an die Theke –, dahinter darf es eine Stufe hinauf oder hinab gehen)
                if (Math.abs(y - home.getY()) <= (d == 3 ? 0 : 1) && free(level, column.atY(y)) && free(level, column.atY(y + 1))) {
                    score += 1.0;
                }
            }
        }
        for (int d = -2; d <= 4; d++) {
            for (int w = -3; w <= 3; w++) {
                for (int dy = 0; dy <= 4; dy++) {
                    BlockState state = level.getBlockState(home.relative(facing, d).relative(side, w).above(dy));
                    if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) {
                        score -= 0.5;
                    }
                }
            }
        }
        return score;
    }

    /** Fester, ebener Boden (kein Laub, keine Flüssigkeit, kein Ackerland); ohne {@code roads} auch kein Weg aus Pfad, Kies oder Grobem Erdreich. */
    private static boolean ground(ServerLevel level, BlockPos pos, boolean roads) {
        BlockState state = level.getBlockState(pos);
        if (!state.isFaceSturdy(level, pos, Direction.UP) || state.is(BlockTags.LEAVES) || !state.getFluidState().isEmpty()
                || state.is(Blocks.FARMLAND)) {
            return false;
        }
        return roads || !(state.is(Blocks.DIRT_PATH) || state.is(Blocks.GRAVEL) || state.is(Blocks.COARSE_DIRT));
    }

    /** Frei (Luft oder etwas, das weichen darf: Gras, Blumen, Schnee). */
    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    // =====================================================================================
    // Der Stand
    // =====================================================================================

    /** Baut den Stand um {@code home} (Blick nach {@code facing}). */
    static void build(ServerLevel level, BlockPos home, Direction facing) {
        Direction side = facing.getClockWise();
        // erst frei räumen (Gras, Blumen) – drei Reihen, vier hoch
        for (int d = 0; d <= 2; d++) {
            for (int w = -1; w <= 1; w++) {
                for (int dy = 0; dy <= 3; dy++) {
                    set(level, home.relative(facing, d).relative(side, w).above(dy), Blocks.AIR.defaultBlockState());
                }
            }
        }
        // die Theke: Fass – Platte – Fass (die Fässer liegen, der Deckel zum Kunden), darauf Schädel, Kerzen und Seelenlaterne
        BlockPos counter = home.relative(facing);
        set(level, counter.relative(side, -1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing));
        set(level, counter, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        set(level, counter.relative(side, 1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing));
        // (der Schädel blickt die Kunden an: gemessen wird, wohin sein Hinterkopf zeigt)
        set(level, counter.relative(side, -1).above(), Blocks.SKELETON_SKULL.defaultBlockState()
                .setValue(SkullBlock.ROTATION, RotationSegment.convertToSegment(facing.getOpposite())));
        set(level, counter.above(), Blocks.DYED_CANDLE.purple().defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        set(level, counter.relative(side, 1).above(), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        // die Pfosten neben dem Händler, zwei hoch, obenauf je eine Seelenlaterne – auf ihnen ruht das Sonnensegel
        for (int w = -1; w <= 1; w += 2) {
            set(level, home.relative(side, w), Blocks.DARK_OAK_FENCE.defaultBlockState());
            set(level, home.relative(side, w).above(), Blocks.DARK_OAK_FENCE.defaultBlockState());
            set(level, home.relative(side, w).above(2), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
        // das Sonnensegel über Händler und Theke, schwarz und violett gewürfelt – so hoch, dass man den Händler darunter ganz sieht
        for (int d = 0; d <= 1; d++) {
            for (int w = -1; w <= 1; w++) {
                Block wool = (w + d) % 2 == 0 ? Blocks.WOOL.black() : Blocks.WOOL.purple();
                set(level, home.relative(facing, d).relative(side, w).above(3), wool.defaultBlockState());
            }
        }
        // das Vordach über den Kunden
        for (int w = -1; w <= 1; w++) {
            set(level, home.relative(facing, 2).relative(side, w).above(3),
                    Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }
}
