package io.github.sirschrolli.kingdomsatwar.sky;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.network.MeteorShowerPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Sternschnuppen und Meteoriten (seit 2.4.2): In manchen klaren Nächten ziehen Sternschnuppen über den Himmel – im Sommer in
 * fast jeder dritten Nacht, im Frühling und Herbst seltener, im Winter kaum, nie in einer Blutmondnacht und nicht in den
 * ersten Nächten einer Welt. In solchen Nächten fällt manchmal ein Meteorit in der Nähe eines Spielers vom Himmel (höchstens
 * {@value #MAX_IMPACTS} je Spieler und Nacht): ein glühender Brocken mit Feuerschweif, der 60 bis 150 Blöcke entfernt
 * einschlägt – auf freiem, natürlichem Land, nie in Wasser, Wald oder Bauten. Er schlägt einen kleinen Krater mit verbranntem
 * Grund und Glut; in seiner Mitte liegt der Meteorit (drei bis fünf Blöcke), aus dem sich Meteoreisen gewinnen lässt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Meteorites {
    /** Von dieser Tageszeit … */
    public static final long START = 13000L;
    /** … bis zu dieser fallen Sternschnuppen. */
    public static final long END = 22800L;
    /** Frühestens an diesem Tag. */
    public static final long FIRST_DAY = 3L;
    /** Mit dieser Wahrscheinlichkeit je Sekunde und Spieler fällt in einer Sternschnuppennacht ein Meteorit. */
    static final float IMPACT_CHANCE = 0.0025f;
    /** Höchstens so viele Meteoriten je Spieler und Nacht. */
    static final int MAX_IMPACTS = 2;
    /** So viele Ticks fällt ein Meteorit. */
    static final int FALL_TICKS = 70;
    /** Radius des Kraters (dahinter der Wall). */
    static final int CRATER = 4;
    /** So weit hört und erfährt man vom Einschlag. */
    static final double HEARD = 260.0;

    private static long forcedDay = -1L;
    /** Für Tests: die Uhr, die gelten soll (−1: die der Welt). */
    public static long testClock = -1L;
    private static boolean showering;
    private static final Map<UUID, Integer> IMPACTS = new HashMap<>();
    /**
     * Die Einschläge, die kommen: wo und wann (Spielzeit), und welcher fallende Meteorit dazugehört. Der Einschlag geschieht
     * pünktlich, auch wenn der Meteorit selbst gerade in einem ruhenden Teil der Welt hängt.
     */
    /** Ein Meteorit im Fall: wohin, wann er einschlägt (bzw. wann sein Lichtblitz verloschen ist) und ob er schon einschlug. */
    private record Pending(BlockPos target, long at, UUID meteorite, boolean struck) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    private Meteorites() {}

    // =====================================================================================
    // Wann
    // =====================================================================================

    /** Wie oft in dieser Jahreszeit Sternschnuppen fallen (je Nacht). */
    public static float chance(Season season) {
        return switch (season) {
            case SUMMER -> 0.30f;
            case SPRING, AUTUMN -> 0.12f;
            case WINTER -> 0.06f;
        };
    }

    /** Fallen in der Nacht des Tages {@code day} Sternschnuppen (für jede Welt fest)? */
    public static boolean scheduled(long seed, long day) {
        if (day < FIRST_DAY || BloodMoon.scheduled(seed, day)) {
            return false;
        }
        long h = seed ^ day * 0xC2B2AE3D27D4EB4FL ^ 0x5DEECE66DL;
        h ^= h >>> 31;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 29;
        float roll = (h >>> 40) / (float) (1L << 24);
        return roll < chance(Seasons.of(day));
    }

    static long clock(Level level) {
        return testClock >= 0 ? testClock : level.getOverworldClockTime();
    }

    public static boolean night(long clock) {
        long t = Math.floorMod(clock, 24000L);
        return t >= START && t < END;
    }

    /** Fallen gerade Sternschnuppen über der Oberwelt (nachts, bei klarem Himmel, nicht unter dem Blutmond)? */
    public static boolean active(Level level) {
        if (!(level instanceof ServerLevel server) || level.dimension() != Level.OVERWORLD) {
            return false;
        }
        long clock = clock(level);
        long day = Math.floorDiv(clock, 24000L);
        return night(clock) && (day == forcedDay || scheduled(server.getSeed(), day)) && !level.isRaining() && !BloodMoon.active(level);
    }

    /** Ruft für diese (am Tag: die kommende) Nacht Sternschnuppen herbei oder schickt die herbeigerufenen fort. */
    public static void force(ServerLevel level, boolean on) {
        forcedDay = on ? Math.floorDiv(clock(level), 24000L) : -1L;
    }

    // =====================================================================================
    // Der Lauf der Nacht
    // =====================================================================================

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        reset();
    }

    /** Für Tests: alles zurück. */
    public static void reset() {
        forcedDay = -1L;
        testClock = -1L;
        showering = false;
        IMPACTS.clear();
        PENDING.clear();
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (!PENDING.isEmpty()) {
            land(level);
        }
        if (level.getGameTime() % 20L != 7L) {
            return;
        }
        boolean now = active(level);
        if (now != showering) {
            showering = now;
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                ModNetwork.send(player, new MeteorShowerPayload(now));
            }
            if (now) {
                for (ServerPlayer player : level.players()) {
                    io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.meteor.shower").withStyle(ChatFormatting.GRAY,
                            ChatFormatting.ITALIC));
                    Achievements.grant(player, "adventure/meteor_shower");
                }
                KingdomsAtWar.LOGGER.info("[Sternschnuppen] Es fallen Sternschnuppen (Tag {})", Math.floorDiv(clock(level), 24000L));
            } else {
                IMPACTS.clear();
                if (forcedDay >= 0 && Math.floorDiv(clock(level), 24000L) >= forcedDay && !night(clock(level))) {
                    forcedDay = -1L;
                }
            }
        }
        if (now) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && IMPACTS.getOrDefault(player.getUUID(), 0) < MAX_IMPACTS
                        && level.getRandom().nextFloat() < IMPACT_CHANCE && fall(level, player, 60, 150)) {
                    IMPACTS.merge(player.getUUID(), 1, Integer::sum);
                }
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.send(player, new MeteorShowerPayload(active(player.level().getServer().overworld())));
        }
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.send(player, new MeteorShowerPayload(active(player.level().getServer().overworld())));
        }
    }

    // =====================================================================================
    // Der Meteorit
    // =====================================================================================

    /**
     * Lässt einen Meteoriten {@code near} bis {@code far} Blöcke von {@code player} entfernt fallen, wo freies, natürliches Land
     * ist – er kommt von der Seite des Spielers her (so bleibt er im Teil der Welt, der sich regt). Gibt zurück, ob einer fällt.
     */
    public static boolean fall(ServerLevel level, ServerPlayer player, int near, int far) {
        BlockPos target = find(level, player.blockPosition(), near, far, level.getRandom());
        if (target == null) {
            return false;
        }
        double toward = Math.atan2(player.getZ() - (target.getZ() + 0.5), player.getX() - (target.getX() + 0.5));
        fall(level, target, toward + (level.getRandom().nextDouble() - 0.5) * 2.0);
        return true;
    }

    /** Lässt einen Meteoriten auf {@code target} fallen, aus einer zufälligen Richtung. */
    public static MeteoriteEntity fall(ServerLevel level, BlockPos target, RandomSource random) {
        return fall(level, target, random.nextDouble() * Math.PI * 2.0);
    }

    /** Lässt einen Meteoriten auf {@code target} fallen: schräg aus dem Himmel, aus der Richtung {@code angle} (im Bogenmaß). */
    public static MeteoriteEntity fall(ServerLevel level, BlockPos target, double angle) {
        Vec3 from = Vec3.atBottomCenterOf(target).add(Math.cos(angle) * 45.0, 100.0, Math.sin(angle) * 45.0);
        MeteoriteEntity meteorite = MeteoriteEntity.falling(level, from, target, FALL_TICKS);
        level.addFreshEntity(meteorite);
        PENDING.add(new Pending(target.immutable(), level.getGameTime() + FALL_TICKS, meteorite.getUUID(), false));
        KingdomsAtWar.LOGGER.info("[Sternschnuppen] Ein Meteorit fällt auf {}", target);
        return meteorite;
    }

    /** Die Meteoriten, deren Zeit gekommen ist, schlagen ein; ist ihr Lichtblitz verloschen, verschwinden sie. */
    static void land(ServerLevel level) {
        long now = level.getGameTime();
        List<Pending> due = new ArrayList<>();
        PENDING.removeIf(pending -> {
            if (pending.at() <= now) {
                due.add(pending);
                return true;
            }
            return false;
        });
        for (Pending pending : due) {
            if (pending.struck()) {
                if (level.getEntity(pending.meteorite()) instanceof MeteoriteEntity meteorite) {
                    meteorite.discard();
                }
            } else {
                strike(level, pending.target(), level.getRandom());
                PENDING.add(new Pending(pending.target(), now + MeteoriteEntity.GLOW_TICKS + 2, pending.meteorite(), true));
            }
        }
    }

    /** Eine Stelle für den Einschlag: auf freiem, natürlichem Land, das geladen ist. */
    static @Nullable BlockPos find(ServerLevel level, BlockPos around, int near, int far, RandomSource random) {
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = near + random.nextDouble() * (far - near);
            int x = (int) Math.floor(around.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(around.getZ() + Math.sin(angle) * distance);
            if (!level.hasChunksAt(x - 10, z - 10, x + 10, z + 10)) {
                continue;
            }
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
            if (site(level, top)) {
                return top;
            }
        }
        return null;
    }

    /** Was ein Meteorit umpflügen darf: Erde, Gras, Sand, Kies, Stein, Schnee, Pflanzen am Boden – nichts Gebautes. */
    static boolean natural(BlockState state) {
        return state.isAir() || state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.SANDSTONE) || state.is(BlockTags.TERRACOTTA)
                || state.canBeReplaced() && state.getFluidState().isEmpty() && !state.is(BlockTags.LEAVES);
    }

    /**
     * Taugt die Stelle (die Luft über dem Boden) für einen Einschlag? Eben genug (höchstens drei Blöcke auf und ab), ringsum nur
     * natürlicher Boden, kein Wasser, keine Bäume.
     */
    public static boolean site(ServerLevel level, BlockPos top) {
        if (!level.getFluidState(top).isEmpty() || !level.getFluidState(top.below()).isEmpty() || !natural(level.getBlockState(top.below()))
                || level.getBlockState(top.below()).isAir()) {
            return false;
        }
        int reach = CRATER + 3;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > reach * reach) {
                    continue;
                }
                BlockPos column = top.offset(dx, 0, dz);
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
                if (Math.abs(h - top.getY()) > 3) {
                    return false;
                }
                for (int y = h - 5; y <= h + 2; y++) {
                    BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
                    BlockState state = level.getBlockState(pos);
                    if (!natural(state) || !level.getFluidState(pos).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Der Einschlag: eine Druckwelle (ohne Blöcke zu zerstören), Donner, Feuer und Rauch, dann der Krater mit dem Meteoriten in
     * der Mitte. Wer in der Nähe ist, erfährt, wo er einschlug. Gibt die Blöcke des Meteoriten zurück.
     */
    public static List<BlockPos> strike(ServerLevel level, BlockPos target, RandomSource random) {
        Vec3 at = Vec3.atBottomCenterOf(target);
        level.explode(null, at.x, at.y + 0.5, at.z, 3.0f, false, Level.ExplosionInteraction.NONE);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 10.0f, 0.55f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 6.0f, 0.6f);
        level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFC880), true, true, at.x, at.y + 1.5, at.z, 3, 0.4, 0.4, 0.4, 0.0);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, at.x, at.y + 1.0, at.z, 2, 0.8, 0.3, 0.8, 0.0);
        level.sendParticles(ParticleTypes.FLAME, true, true, at.x, at.y + 1.0, at.z, 60, 2.0, 1.2, 2.0, 0.12);
        level.sendParticles(ParticleTypes.LAVA, true, true, at.x, at.y + 0.5, at.z, 40, 1.8, 0.6, 1.8, 0.0);
        level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, at.x, at.y + 0.5, at.z, 16, 1.4, 0.3, 1.4, 0.03);
        // die Druckwelle wirft ringsum Staub vom Boden auf
        BlockState ground = level.getBlockState(target.below());
        if (!ground.isAir()) {
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.DUST_PILLAR, ground);
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI * 2.0 / 24;
                level.sendParticles(dust, true, true, at.x + Math.cos(a) * (CRATER + 1.0), at.y + 0.3, at.z + Math.sin(a) * (CRATER + 1.0), 6, 0.5, 0.1,
                        0.5, 0.08);
            }
        }
        List<BlockPos> core = site(level, target) ? crater(level, target, random) : List.of();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) < HEARD * HEARD) {
                io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.meteor.impact", Bounties.direction(player.blockPosition(), target))
                        .withStyle(ChatFormatting.GOLD));
            }
        }
        return core;
    }

    /**
     * Der Krater: eine flache Mulde (in der Mitte drei, vier Blöcke tief) mit verbranntem Grund, Glut und Feuer, ringsum ein
     * Wall aus Auswurf; in der Mitte der Meteorit aus drei bis fünf Blöcken. Gibt die Blöcke des Meteoriten zurück.
     */
    public static List<BlockPos> crater(ServerLevel level, BlockPos target, RandomSource random) {
        BlockState[] scorched = {Blocks.COARSE_DIRT.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(), Blocks.BASALT.defaultBlockState(),
                Blocks.GRAVEL.defaultBlockState(), Blocks.COARSE_DIRT.defaultBlockState()};
        BlockState[] ejecta = {Blocks.COARSE_DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(), Blocks.GRAVEL.defaultBlockState()};
        int floor = target.getY();
        for (int dx = -CRATER - 2; dx <= CRATER + 2; dx++) {
            for (int dz = -CRATER - 2; dz <= CRATER + 2; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > CRATER + 1.6) {
                    continue;
                }
                int x = target.getX() + dx;
                int z = target.getZ() + dz;
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                // Pflanzen und Schnee über dem Boden fort (von oben nach unten, damit nichts liegen bleibt)
                for (int y = h + 1; y >= h; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.getBlockState(pos).isAir() && natural(level.getBlockState(pos))) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
                int ground = h - 1;
                if (r <= CRATER) {
                    int depth = (int) Math.round(2.6 * (1.0 - (r / CRATER) * (r / CRATER))) + (r < 1.5 ? 1 : 0);
                    for (int y = ground; y > ground - depth; y--) {
                        level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    }
                    BlockPos bottom = new BlockPos(x, ground - depth, z);
                    boolean glow = r < 2.6 && random.nextInt(5) == 0;
                    level.setBlock(bottom, glow ? Blocks.MAGMA_BLOCK.defaultBlockState() : scorched[random.nextInt(scorched.length)], 3);
                    if (!glow && r > 1.4 && random.nextInt(4) == 0) {
                        level.setBlock(bottom.above(), Blocks.FIRE.defaultBlockState(), 3);
                    }
                    if (dx == 0 && dz == 0) {
                        floor = bottom.getY();
                    }
                } else if (random.nextInt(4) != 0) {
                    // der Wall: Auswurf auf dem Boden
                    level.setBlock(new BlockPos(x, h, z), ejecta[random.nextInt(ejecta.length)], 3);
                }
            }
        }
        // der Meteorit in der Mitte, halb im Grund: zwei Blöcke übereinander, daneben eins bis drei mehr (auf dem Grund ringsum)
        List<BlockPos> core = new ArrayList<>();
        BlockPos center = new BlockPos(target.getX(), floor, target.getZ());
        core.add(center);
        core.add(center.above());
        int[][] around = {{1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}};
        int size = 3 + random.nextInt(3);
        List<int[]> spots = new ArrayList<>(List.of(around));
        while (core.size() < size && !spots.isEmpty()) {
            int[] o = spots.remove(random.nextInt(spots.size()));
            core.add(center.offset(o[0], o[1], o[2]));
        }
        for (BlockPos pos : core) {
            level.setBlock(pos, Sky.METEORITE.get().defaultBlockState(), 3);
            if (level.getBlockState(pos.above()).is(Blocks.FIRE)) {
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        return core;
    }
}
