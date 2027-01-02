package io.github.sirschrolli.kingdomsatwar.volcano;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.VolcanoShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.Volcanic;
import io.github.sirschrolli.kingdomsatwar.story.Moments;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Volcano;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Vulkanausbruch (seit 3.7.1): Die Vulkane in der Nähe der Spieler (die {@link Volcano Bauwerke}, alle zehn Sekunden in den geladenen
 * Chunks um jeden Spieler gesucht) brechen im Schnitt jeden fünften Tag aus, zu einer festen Stunde, die Samen, Ort und Tag bestimmen – aber
 * nur, wenn jemand in der Nähe ist. Ein Ausbruch dauert zwei Minuten:
 *
 * <ol>
 *   <li><b>Grollen</b> ({@value #RUMBLE} Takte): Der Berg grollt, die Erde bebt (die Kamera der Spieler in der Nähe wackelt), aus dem Krater
 *       steigt Rauch.</li>
 *   <li><b>Ausbruch</b> ({@value #ERUPT} Takte): Eine Lavafontäne, eine hohe Rauchsäule, alle halbe Sekunde eine
 *       {@link LavaBombEntity Lavabombe} in hohem Bogen; ringsum fällt Asche – auf den Boden als {@link FreshAshBlock frische Asche}, auf
 *       Felder als Dünger.</li>
 *   <li><b>Abklingen</b> ({@value #CALM} Takte): der Rauch wird dünner. Danach blüht das Land unter der Asche.</li>
 * </ol>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Volcanoes {
    public static final int RUMBLE = 400;
    public static final int ERUPT = 1600;
    public static final int CALM = 400;
    public static final int DURATION = RUMBLE + ERUPT + CALM;
    /** Im Schnitt jeden so vielten Tag bricht ein Vulkan aus. */
    public static final int EVERY = 5;
    /** Frühestens an diesem Tag. */
    public static final long FIRST_DAY = 2L;
    /** So weit um jeden Spieler (in Chunks) sucht man Vulkane. */
    static final int SCAN = 10;
    /** So weit (Blöcke vom Krater) fliegen die Lavabomben. */
    public static final int BOMB_MIN = 10;
    public static final int BOMB_MAX = 40;
    /** So weit fällt Asche. */
    public static final int ASH_RADIUS = 60;
    /** So viele Flecken Asche alle vier Takte (über den ganzen Ausbruch gut ein Fünftel des Landes ringsum). */
    static final int ASH_PER_STEP = 5;
    /** So weit hört man ihn, sieht man den Titel, bebt die Erde (abnehmend). */
    static final double HEARD = 160.0;
    static final double SHAKE = 96.0;

    /** Die Krater der Vulkane bei den Spielern (die Mitte des Kraterbodens). */
    private static final List<BlockPos> KNOWN = new ArrayList<>();
    private static long scanned = -100_000L;
    /** Ein Ausbruch, den jemand herbeigerufen hat: welcher Krater und ab wann (Spielzeit). */
    private static @Nullable BlockPos forced;
    private static long forcedAt;
    /** Für Tests: die Uhr, die gelten soll (−1: die der Welt). */
    public static long testClock = -1L;
    /** Was über einen Ausbruch schon gesagt ist (Krater und Beginn). */
    private static final Set<String> TOLD = new HashSet<>();
    /** Wer einen Ausbruch erlebt (je Krater). */
    private static final Map<BlockPos, Set<UUID>> WITNESSES = new HashMap<>();
    /** Der zuletzt gespielte Schritt je Krater (damit eine stehende Uhr den Ausbruch anhält, statt ihn zu wiederholen). */
    private static final Map<BlockPos, Integer> LAST = new HashMap<>();

    private Volcanoes() {}

    // =====================================================================================
    // Wann
    // =====================================================================================

    /** Wann (Tageszeit) der Vulkan mit diesem Krater an diesem Tag ausbricht – oder −1, wenn nicht. Zwischen 7 und 1 Uhr. */
    public static long start(long seed, BlockPos crater, long day) {
        if (day < FIRST_DAY) {
            return -1L;
        }
        long h = seed ^ crater.asLong() * 0x9E3779B97F4A7C15L ^ day * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        if (Math.floorMod(h, (long) EVERY) != 0L) {
            return -1L;
        }
        return 1000L + Math.floorMod(h >>> 8, 18000L);
    }

    static long clock(Level level) {
        return testClock >= 0 ? testClock : level.getOverworldClockTime();
    }

    /** Wie weit der Ausbruch dieses Vulkans gerade ist (Takte seit Beginn) – oder −1, wenn er ruht. */
    public static int phase(ServerLevel level, BlockPos crater) {
        if (crater.equals(forced)) {
            long t = level.getGameTime() - forcedAt;
            if (t >= 0 && t < DURATION) {
                return (int) t;
            }
        }
        long clock = clock(level);
        long t = Math.floorMod(clock, 24000L);
        long start = start(level.getSeed(), crater, Math.floorDiv(clock, 24000L));
        return start >= 0 && t >= start && t < start + DURATION ? (int) (t - start) : -1;
    }

    /** Lässt den Vulkan mit diesem Krater jetzt ausbrechen. */
    public static void force(ServerLevel level, BlockPos crater) {
        force(level, crater, 0);
    }

    /** Wie {@link #force(ServerLevel, BlockPos)}, aber gleich bei diesem Schritt (für Vorführungen). */
    public static void force(ServerLevel level, BlockPos crater, int phase) {
        forced = crater.immutable();
        forcedAt = level.getGameTime() - phase;
        if (!KNOWN.contains(forced)) {
            KNOWN.add(forced);
        }
    }

    /** Der nächste bekannte Krater bei {@code pos} (null: keiner in der Nähe). */
    public static @Nullable BlockPos nearest(ServerLevel level, BlockPos pos) {
        scan(level);
        BlockPos best = null;
        for (BlockPos crater : KNOWN) {
            if (best == null || crater.distSqr(pos) < best.distSqr(pos)) {
                best = crater;
            }
        }
        return best;
    }

    // =====================================================================================
    // Der Lauf
    // =====================================================================================

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        reset();
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        long now = level.getGameTime();
        if (now - scanned >= 200L) {
            scan(level);
        }
        if (now % 2L != 0L) {
            return;
        }
        for (BlockPos crater : List.copyOf(KNOWN)) {
            int phase = phase(level, crater);
            // steht die Uhr (advance_time aus), steht auch der Ausbruch – sonst flöge alle zwei Takte eine Bombe
            if (phase >= 0 && !Integer.valueOf(phase).equals(LAST.put(crater, phase))) {
                erupt(level, crater, phase);
            }
        }
    }

    /** Sucht die Vulkane in den geladenen Chunks um die Spieler. */
    static void scan(ServerLevel level) {
        scanned = level.getGameTime();
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ModStructures.site(SiteKind.VOLCANO));
        if (structure == null) {
            return;
        }
        Set<BlockPos> found = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            int cx = player.chunkPosition().x();
            int cz = player.chunkPosition().z();
            for (int dx = -SCAN; dx <= SCAN; dx++) {
                for (int dz = -SCAN; dz <= SCAN; dz++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                    StructureStart start = chunk == null ? null : chunk.getStartForStructure(structure);
                    if (start == null || !start.isValid()) {
                        continue;
                    }
                    for (StructurePiece piece : start.getPieces()) {
                        if (piece instanceof SitePiece site && site.kind() == SiteKind.VOLCANO) {
                            found.add(Volcano.crater(site));
                        }
                    }
                }
            }
        }
        // ein herbeigerufener Ausbruch bleibt bekannt, bis er vorbei ist
        if (forced != null && level.getGameTime() - forcedAt < DURATION) {
            found.add(forced);
        }
        KNOWN.clear();
        KNOWN.addAll(found);
    }

    /** Ein Schritt (alle zwei Takte) des Ausbruchs dieses Vulkans. */
    public static void erupt(ServerLevel level, BlockPos crater, int phase) {
        Vec3 top = Vec3.atCenterOf(crater).add(0.0, 1.0, 0.0);
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(top) < HEARD * HEARD) {
                near.add(player);
            }
        }
        if (near.isEmpty()) {
            return;
        }
        RandomSource random = level.getRandom();
        String key = crater.asLong() + "@" + (level.getGameTime() - phase);
        if (phase < RUMBLE) {
            // ---- das Grollen
            if (TOLD.add(key + ":rumble")) {
                for (ServerPlayer player : near) {
                    io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.volcano.rumble").withStyle(ChatFormatting.GOLD));
                    Moments.always(player, "eruption");
                }
            }
            if (phase % 40 < 2) {
                level.playSound(null, top.x, top.y, top.z, SoundEvents.AMBIENT_BASALT_DELTAS_MOOD, SoundSource.AMBIENT, 6.0f, 0.5f);
                shake(near, top, 0.35f);
            }
            level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, top.x, top.y, top.z, 3, 1.8, 0.6, 1.8, 0.04);
            plume(level, top, random, 1, 1.5, 0.06);
            return;
        }
        if (phase < RUMBLE + ERUPT) {
            // ---- der Ausbruch
            if (TOLD.add(key + ":erupt")) {
                Set<UUID> witnesses = WITNESSES.computeIfAbsent(crater, c -> new HashSet<>());
                for (ServerPlayer player : near) {
                    witnesses.add(player.getUUID());
                    if (io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
                        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 30));
                        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.kingdomsatwar.volcano")
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
                        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.kingdomsatwar.volcano.subtitle")
                                .withStyle(ChatFormatting.GOLD)));
                    }
                }
                level.playSound(null, top.x, top.y, top.z, SoundEvents.GENERIC_EXPLODE, SoundSource.AMBIENT, 10.0f, 0.45f);
                shake(near, top, 1.0f);
            }
            float peak = 1.0f - Math.abs((phase - RUMBLE) / (float) ERUPT - 0.4f) * 1.4f;
            // die Fontäne (Lavaspritzer, ein Strahl aus Flammen) und die Rauchsäule
            level.sendParticles(ParticleTypes.LAVA, true, true, top.x, top.y + 0.5, top.z, 5, 1.6, 1.2, 1.6, 0.0);
            for (int k = 0; k < 6; k++) {
                level.sendParticles(ParticleTypes.FLAME, true, true, top.x + (random.nextDouble() - 0.5) * 2.4, top.y + 0.3,
                        top.z + (random.nextDouble() - 0.5) * 2.4, 0, (random.nextDouble() - 0.5) * 0.12, 0.35 + random.nextDouble() * 0.25,
                        (random.nextDouble() - 0.5) * 0.12, 1.0);
            }
            level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, top.x, top.y + 2.0, top.z, 5, 2.2, 1.5, 2.2, 0.12);
            plume(level, top, random, 3, 2.2, 0.13);
            if (phase % 40 < 2) {
                level.playSound(null, top.x, top.y, top.z, SoundEvents.AMBIENT_BASALT_DELTAS_ADDITIONS, SoundSource.AMBIENT, 6.0f, 0.6f);
                level.playSound(null, top.x, top.y, top.z, SoundEvents.LAVA_AMBIENT, SoundSource.AMBIENT, 6.0f, 0.5f);
                shake(near, top, 0.5f + 0.3f * Math.max(0.0f, peak));
            }
            // die Lavabomben: alle halbe Sekunde eine, auf dem Höhepunkt zwei
            if (phase % 10 < 2) {
                int count = peak > 0.6f && random.nextBoolean() ? 2 : 1;
                for (int k = 0; k < count; k++) {
                    bomb(level, crater, random);
                }
            }
            // die Asche: auf den Boden, auf die Felder, und um die Spieler in der Luft
            if (phase % 4 < 2) {
                for (int k = 0; k < ASH_PER_STEP; k++) {
                    ash(level, crater, random);
                }
                for (ServerPlayer player : near) {
                    if (player.distanceToSqr(top.x, player.getY(), top.z) < (ASH_RADIUS + 16.0) * (ASH_RADIUS + 16.0)) {
                        level.sendParticles(player, ParticleTypes.ASH, true, false, player.getX(), player.getY() + 6.0, player.getZ(), 40, 10.0, 5.0,
                                10.0, 0.0);
                        level.sendParticles(player, ParticleTypes.WHITE_ASH, true, false, player.getX(), player.getY() + 5.0, player.getZ(), 14, 9.0,
                                4.0, 9.0, 0.0);
                    }
                }
            }
            return;
        }
        // ---- das Abklingen
        level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, top.x, top.y + 1.0, top.z, 2, 1.6, 1.0, 1.6, 0.06);
        if (phase % 4 < 2) {
            plume(level, top, random, 1, 1.8, 0.08);
        }
        if (phase >= DURATION - 2 && TOLD.add(key + ":calm")) {
            Set<UUID> witnesses = WITNESSES.getOrDefault(crater, Set.of());
            for (ServerPlayer player : near) {
                io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.volcano.calm").withStyle(ChatFormatting.GREEN));
                if (witnesses.contains(player.getUUID()) && player.isAlive()) {
                    Achievements.grant(player, "adventure/eruption");
                }
            }
            WITNESSES.remove(crater);
        }
    }

    /**
     * Rauch, der als Säule aufsteigt: einzelne Teilchen des Signalfeuers mit einer Geschwindigkeit nach oben (Anzahl 0 – dann gilt die
     * Richtung; sonst schwebten sie nur um den Krater). Sie leben gut eine Viertelminute und steigen dabei 20 bis 40 Blöcke.
     */
    private static void plume(ServerLevel level, Vec3 top, RandomSource random, int count, double spread, double rise) {
        for (int k = 0; k < count; k++) {
            double x = top.x + (random.nextDouble() - 0.5) * 2.0 * spread;
            double z = top.z + (random.nextDouble() - 0.5) * 2.0 * spread;
            level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, x, top.y + random.nextDouble(), z, 0,
                    (random.nextDouble() - 0.5) * 0.02, rise * (0.8 + random.nextDouble() * 0.4), (random.nextDouble() - 0.5) * 0.02, 1.0);
        }
    }

    /** Die Erde bebt für die Spieler in der Nähe (je ferner, desto schwächer). */
    private static void shake(List<ServerPlayer> near, Vec3 top, float strength) {
        for (ServerPlayer player : near) {
            double distance = Math.sqrt(player.distanceToSqr(top));
            if (distance < SHAKE) {
                ModNetwork.send(player, new VolcanoShakePayload(strength * (float) (1.0 - distance / SHAKE)));
            }
        }
    }

    /** Eine Lavabombe aus dem Krater auf einen Fleck 10 bis 40 Blöcke entfernt (nur in geladenem Land). */
    static void bomb(ServerLevel level, BlockPos crater, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = BOMB_MIN + random.nextDouble() * (BOMB_MAX - BOMB_MIN);
        int x = (int) Math.floor(crater.getX() + 0.5 + Math.cos(angle) * distance);
        int z = (int) Math.floor(crater.getZ() + 0.5 + Math.sin(angle) * distance);
        if (!level.isLoaded(new BlockPos(x, crater.getY(), z))) {
            return;
        }
        BlockPos target = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        Vec3 from = Vec3.atCenterOf(crater).add(0.0, 1.5, 0.0);
        float apex = 14.0f + (float) distance * 0.45f + random.nextFloat() * 6.0f;
        int ticks = 34 + (int) (distance * 0.9) + random.nextInt(8);
        level.addFreshEntity(LavaBombEntity.thrown(level, from, target, ticks, apex));
        if (random.nextInt(3) == 0) {
            level.playSound(null, from.x, from.y, from.z, SoundEvents.FIRECHARGE_USE, SoundSource.AMBIENT, 4.0f, 0.5f);
        }
    }

    /**
     * Ein Hauch Asche auf einen Fleck 8 bis {@value #ASH_RADIUS} Blöcke vom Krater: auf natürlichen, festen Boden als frische Asche, auf ein
     * Feld als Dünger (das Korn wächst ein Stück).
     */
    public static void ash(ServerLevel level, BlockPos crater, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = 8.0 + Math.sqrt(random.nextDouble()) * (ASH_RADIUS - 8.0);
        int x = (int) Math.floor(crater.getX() + 0.5 + Math.cos(angle) * distance);
        int z = (int) Math.floor(crater.getZ() + 0.5 + Math.sin(angle) * distance);
        if (!level.isLoaded(new BlockPos(x, crater.getY(), z))) {
            return;
        }
        BlockPos spot = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        BlockState here = level.getBlockState(spot);
        if (here.getBlock() instanceof CropBlock) {
            BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), level, spot, null);
            return;
        }
        BlockPos below = spot.below();
        BlockState ground = level.getBlockState(below);
        if ((here.isAir() || here.canBeReplaced()) && here.getFluidState().isEmpty() && LavaBombEntity.natural(ground)
                && ground.isFaceSturdy(level, below, Direction.UP)) {
            level.setBlock(spot, Volcanic.FRESH_ASH.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Für Tests und beim Start: alles zurück. */
    public static void reset() {
        KNOWN.clear();
        scanned = -100_000L;
        forced = null;
        forcedAt = 0L;
        testClock = -1L;
        TOLD.clear();
        WITNESSES.clear();
        LAST.clear();
    }

    /** Für Tests: die bekannten Krater. */
    public static List<BlockPos> known() {
        return List.copyOf(KNOWN);
    }
}
