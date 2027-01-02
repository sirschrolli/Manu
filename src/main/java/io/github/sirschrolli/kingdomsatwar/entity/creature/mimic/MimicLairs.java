package io.github.sirschrolli.kingdomsatwar.entity.creature.mimic;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wo Mimiken lauern: nur in Bauwerken, und nur dort, wo ohnehin eine Truhe steht (gewünscht am 28.12.2026, damit sie nicht so auffallen; von 1.1
 * bis 1.1.3 stand mitunter mitten in einer Höhle eine Truhe). Kommt jemand in die Nähe eines Bauwerks, wird jede vierte noch volle Beutetruhe darin
 * zur Mimik (bis 1.1.5 jede achte); welche, sagt ihr Ort, und nie, während jemand hinsieht oder danebensteht. Sie gleicht der Truhe, die dort
 * stand, und trägt deren Beute im Bauch: Die fällt, wenn sie stirbt, und liegt in ihr, wenn man sie zähmt.
 *
 * <p>In Dörfern und Burgen, wo Leute wohnen, in den Horten der Bosse und in allem, was selbst eine Höhle ist, sind Truhen nur Truhen. In den
 * Dungeons entscheidet {@code DungeonBaneEvents}.
 *
 * <p>Seit 1.1.6 (29.12.2026: „Die Mimiken in der Java spawnen immer noch in Höhlen“) räumt {@link #onJoin} auf: Die aus den Höhlen von 1.1 bis
 * 1.1.3 waren in den Welten gespeichert und standen dort weiter.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class MimicLairs {
    /** Jede so vielte volle Truhe eines Bauwerks ist keine (bis 1.1.5 jede achte; alle, die es damals traf, trifft es weiter). */
    public static final int ODDS = 4;
    /** In diesem Umkreis darf keine zweite wilde Mimik sein (bis 1.1.5: 24). */
    public static final double CROWD = 16.0;
    /** So weit rund um einen Spieler wird nachgesehen (Chunks), und so nahe (Blöcke) darf dabei niemand an der Truhe sein. */
    private static final int CHUNKS = 3;
    private static final double NEAR = 8.0;
    /** Hier wohnen Leute, oder hier wartet ein Boss (dazu alle Dörfer und Drachenhorte, siehe {@link #honest}). */
    private static final Set<String> HONEST = Set.of("umbrer_village", "sea_village", "fae_market", "realm_castle", "realm_tower", "sea_dragon", "seal_circle",
            "trial_arena", "world_eater_hoard", "void_throne", "kraken_maw", "error_zone", "mirror");
    /** Bauwerke, die selbst Höhlen, Grotten oder Gruben sind: Hier stünde sie doch wieder in einer Höhle. */
    private static final Set<String> CAVES = Set.of("crystal_grotto", "frost_grotto", "brood_grotto", "witch_grotto", "smuggler_cove", "troll_den",
            "cyclops_isle", "crystal_mine", "gold_mine", "giant_bones", "volcano");

    private MimicLairs() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 7 || !player.isAlive() || player.isCreative()
                || player.isSpectator() || !(player.level() instanceof ServerLevel level) || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        var rules = level.getGameRules();
        if (rules.get(GameRules.SPAWN_MOBS) && rules.get(GameRules.SPAWN_MONSTERS)) {
            search(level, player);
        }
    }

    /**
     * Was von den Mimiken aus den Höhlen von 1.1 bis 1.1.3 noch in der Welt gespeichert ist, kommt gar nicht erst wieder hinein: wild, aus keiner
     * Truhe, von niemandem hingestellt, benannt oder festgehalten.
     */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity() instanceof Mimic mimic && !event.getLevel().isClientSide() && mimic.leftover()) {
            event.setCanceled(true);
        }
    }

    /** Sieht die Truhen rund um {@code player} durch: Aus denen, die es treffen soll, werden Mimiken. */
    public static void search(ServerLevel level, ServerPlayer player) {
        int cx = player.chunkPosition().x();
        int cz = player.chunkPosition().z();
        List<ChestBlockEntity> found = new ArrayList<>();
        for (int dx = -CHUNKS; dx <= CHUNKS; dx++) {
            for (int dz = -CHUNKS; dz <= CHUNKS; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    // (die Kammern mit einem Spawner mitten in den Höhlen sind keine Bauwerke, auch wenn eines sie streift)
                    if (entity instanceof ChestBlockEntity chest && chest.getLootTable() != null && chest.getLootTable() != BuiltInLootTables.SIMPLE_DUNGEON
                            && chosen(level, chest.getBlockPos())) {
                        found.add(chest);
                    }
                }
            }
        }
        for (ChestBlockEntity chest : found) {
            if (ready(level, chest, CROWD) && within(level, chest.getBlockPos()) && !rock(level, chest.getBlockPos())) {
                Mimic.lie(level, chest.getBlockPos().immutable(), chest);
            }
        }
    }

    /** Ist die Truhe an dieser Stelle eine Mimik? Das steht für jede Welt fest. */
    public static boolean chosen(ServerLevel level, BlockPos pos) {
        return RandomSource.create(Mth.getSeed(pos) ^ level.getSeed()).nextInt(ODDS) == 0;
    }

    /** Gehört die Stelle zu einem Bauwerk, in dem eine Mimik lauern darf? */
    public static boolean within(ServerLevel level, BlockPos pos) {
        boolean dark = level.getBrightness(LightLayer.SKY, pos) == 0;
        return level.structureManager().getStructureWithPieceAt(pos, structure -> !honest(name(structure), dark)).isValid();
    }

    /**
     * Steht die Truhe im Dunkeln auf gewachsenem Boden, und ist auch ringsum fast alles gewachsen (seit 1.1.7)? Dann sieht es dort aus wie in einer
     * Höhle, selbst wenn die Stelle zu einem Bauwerk gehört – so in den kleinen Erzkammern neben der Zwergenhalle.
     */
    public static boolean rock(ServerLevel level, BlockPos pos) {
        if (level.getBrightness(LightLayer.SKY, pos) > 0 || !grown(level.getBlockState(pos.below()))) {
            return false;
        }
        int solid = 0;
        int grown = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 3, 3))) {
            BlockState state = level.getBlockState(p);
            if (!p.equals(pos) && !state.getCollisionShape(level, p).isEmpty()) {
                solid++;
                grown += grown(state) ? 1 : 0;
            }
        }
        return grown * 100 >= solid * 85;
    }

    /** Was von selbst im Fels steckt: Stein, Erde, Sand, Kies, Erz und was sonst in Höhlen wächst. */
    private static boolean grown(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) || state.is(BlockTags.DIRT) || state.is(BlockTags.SUBSTRATE_OVERWORLD)
                || state.is(Tags.Blocks.GRAVELS) || state.is(Tags.Blocks.SANDS) || state.is(Tags.Blocks.ORES) || state.is(Tags.Blocks.END_STONES)
                || state.is(Blocks.CALCITE) || state.is(Blocks.SMOOTH_BASALT) || state.is(Blocks.AMETHYST_BLOCK) || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.CLAY) || state.is(Blocks.SCULK) || state.is(Blocks.MAGMA_BLOCK);
    }

    /** Gehört die Stelle zu irgendeinem Bauwerk? */
    static boolean anywhere(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, structure -> true).isValid();
    }

    private static String name(Holder<Structure> structure) {
        return structure.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
    }

    /**
     * Leute, ein Boss oder eine Höhle: Im Bauwerk {@code name} ist jede Truhe eine Truhe. {@code dark}: Kein Licht vom Himmel fällt dorthin; ein
     * zerfallenes Portal steht dann in einer Höhle.
     */
    public static boolean honest(String name, boolean dark) {
        return name.startsWith("village_") || name.endsWith("_dragon_lair") || HONEST.contains(name) || CAVES.contains(name)
                || dark && name.startsWith("ruined_portal");
    }

    /**
     * Die Truhe {@code chest} wird zur lauernden Mimik, wenn sie es kann ({@link #ready}); sonst bleibt sie, was sie ist ({@code null}). Ob sie in
     * einem Bauwerk steht, fragt hier niemand (für Tests).
     */
    public static @Nullable Mimic lurk(ServerLevel level, ChestBlockEntity chest, double crowd) {
        return ready(level, chest, crowd) ? Mimic.lie(level, chest.getBlockPos().immutable(), chest) : null;
    }

    /**
     * Könnte aus der Truhe jetzt eine Mimik werden: Sie ist noch voll, steht allein und trocken auf festem Boden, ginge auf, gerade sieht niemand hin
     * oder steht daneben, und im Umkreis {@code crowd} lauert keine zweite wilde.
     */
    private static boolean ready(ServerLevel level, ChestBlockEntity chest, double crowd) {
        BlockPos pos = chest.getBlockPos();
        BlockState state = level.getBlockState(pos);
        return !chest.isRemoved() && chest.getLootTable() != null && state.is(Blocks.CHEST) && state.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                && !state.getValue(ChestBlock.WATERLOGGED) && !ChestBlock.isChestBlockedAt(level, pos)
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && !noticed(level, pos)
                && level.getEntitiesOfClass(Mimic.class, new AABB(pos).inflate(crowd), m -> !m.isTame()).isEmpty();
    }

    /** Bekäme es jemand mit, wenn aus der Truhe dort eben eine andere wird (oder eine Mimik von dort verschwindet)? */
    static boolean noticed(ServerLevel level, BlockPos pos) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.blockPosition().closerThan(pos, 64.0)
                    && (player.blockPosition().closerThan(pos, NEAR) || seen(player, pos))) {
                return true;
            }
        }
        return false;
    }

    /** Hat {@code player} die Truhe vor Augen, und nichts steht dazwischen? */
    private static boolean seen(ServerPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3 target = Vec3.atCenterOf(pos);
        if (player.getViewVector(1.0f).dot(target.subtract(eye).normalize()) < 0.35) {
            return false;
        }
        BlockHitResult hit = player.level().clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }
}
