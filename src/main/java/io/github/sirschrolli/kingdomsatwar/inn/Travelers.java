package io.github.sirschrolli.kingdomsatwar.inn;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Reisenden der Herbergen (seit 3.2.6, im Spiel seit 3.2.12; siehe {@link TravelerEntity}). Wenn die Sonne untergeht
 * ({@link #ARRIVE_FROM}–{@link #ARRIVE_UNTIL}), kehren an jedem Gästebuch in der Nähe eines Spielers ({@link #NEAR} Blöcke) Reisende ein:
 * einmal je Abend bis zu drei, nie mehr, als Gästebetten frei sind, und möglichst von verschiedener Art. Sie tauchen ungesehen ein Stück
 * die Straße hinunter auf ({@link #MIN_WALK}–{@link #MAX_WALK} Blöcke vom Gästebuch, am liebsten auf einem Weg), gehen in die Schankstube,
 * nehmen sich ein freies Gästebett und ziehen am Morgen weiter. Wer erst später am Abend in die Nähe kommt, findet sie schon im Haus –
 * sie sind ungesehen hereingekommen (bis {@link #LAST_ARRIVAL}).
 *
 * <p>Die Gästebücher sind Merkpunkte ({@link Inns#INN_POI}). Wer eines aufstellt, macht es dazu; die aus der Weltentstehung (die Herbergen
 * der Dörfer) und die aus älteren Welten werden es, sobald ihr Chunk lädt ({@link #index}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Travelers {
    /** So weit um ein Gästebett wird nach dem Reisenden gesucht, der es sich genommen hat. */
    static final double CLAIM_RANGE = 48.0;
    /** So oft (Ticks) schauen die Herbergen nach Gästen. */
    private static final int EVERY = 100;
    /** In diesem Umkreis um einen Spieler kehren Reisende ein (Blöcke). */
    public static final int NEAR = 64;
    /** Ab dieser Tageszeit kommen sie die Straße herauf … */
    public static final long ARRIVE_FROM = 11000L;
    /** … bis zu dieser; danach sind sie schon im Haus … */
    public static final long ARRIVE_UNTIL = 12400L;
    /** … und ab dieser kommt niemand mehr (bald ist Morgen). */
    public static final long LAST_ARRIVAL = 21000L;
    /** So weit vom Gästebuch tauchen sie auf (Blöcke). */
    public static final int MIN_WALK = 16;
    public static final int MAX_WALK = 30;
    /** Höchstens so viele Reisende je Herberge. */
    public static final int MAX_GUESTS = 3;
    /** Am Morgen ziehen sie weiter: frühestens so lange nach Tagesbeginn (Ticks) … */
    static final long LEAVE_FROM = 600L;
    /** … und bis zu so viel später. */
    static final int LEAVE_SPREAD = 1800;

    private Travelers() {}

    /** Hat ein Reisender dieses Gästebett für sich? */
    static boolean claimed(ServerLevel level, BlockPos bed) {
        return !level.getEntitiesOfClass(TravelerEntity.class, new AABB(bed).inflate(CLAIM_RANGE),
                traveler -> traveler.isAlive() && bed.equals(traveler.bed())).isEmpty();
    }

    /** Ein freier Platz zum Stehen nahe beim Gästebuch (in der Schankstube) – oder {@code null}. */
    static @Nullable BlockPos standNear(Level level, BlockPos register) {
        for (int r = 1; r <= 4; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = 0; dy >= -1; dy--) {
                        BlockPos pos = register.offset(dx, dy, dz);
                        if (TravelerEntity.standable(level, pos)) {
                            return pos;
                        }
                    }
                }
            }
        }
        return null;
    }

    // =====================================================================================
    // Was die Welt sich merkt
    // =====================================================================================

    /** Wann an welchem Gästebuch zuletzt Reisende einkehrten (Tag der Oberwelt) – je Abend nur einmal. */
    public static final class Arrivals {
        public static final Codec<Arrivals> CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG).xmap(Arrivals::new, arrivals -> arrivals.days);

        private final Map<String, Long> days = new HashMap<>();

        public Arrivals() {
        }

        private Arrivals(Map<String, Long> days) {
            this.days.putAll(days);
        }
    }

    private static String key(BlockPos register) {
        return register.getX() + "," + register.getY() + "," + register.getZ();
    }

    /** Der Tag (der Oberwelt), an dem zuletzt Reisende an diesem Gästebuch einkehrten – oder −1. */
    public static long lastArrival(ServerLevel level, BlockPos register) {
        Long day = level.getServer().overworld().getData(ModAttachments.INN_ARRIVALS).days.get(key(register));
        return day == null ? -1L : day;
    }

    /** Vergisst, wann hier zuletzt Reisende kamen (für Tests und die Vorführung). */
    public static void forget(ServerLevel level, BlockPos register) {
        Arrivals arrivals = level.getServer().overworld().getData(ModAttachments.INN_ARRIVALS);
        if (arrivals.days.remove(key(register)) != null) {
            level.getServer().overworld().setData(ModAttachments.INN_ARRIVALS, arrivals);
        }
    }

    private static void remember(ServerLevel level, BlockPos register, long day) {
        ServerLevel overworld = level.getServer().overworld();
        Arrivals arrivals = overworld.getData(ModAttachments.INN_ARRIVALS);
        arrivals.days.values().removeIf(old -> old < day - 1L);
        arrivals.days.put(key(register), day);
        overworld.setData(ModAttachments.INN_ARRIVALS, arrivals);
    }

    // =====================================================================================
    // Takt
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY != 41) {
            return;
        }
        ServerLevel overworld = server.overworld();
        long time = Math.floorMod(overworld.getOverworldClockTime(), 24000L);
        // (wer das Erscheinen von Wesen abgeschaltet hat, bekommt auch keine Gäste)
        if (time < ARRIVE_FROM || time >= LAST_ARRIVAL || !overworld.getGameRules().get(GameRules.SPAWN_MOBS)) {
            return;
        }
        Set<BlockPos> registers = new LinkedHashSet<>();
        for (ServerPlayer player : overworld.players()) {
            if (!player.isSpectator()) {
                registers.addAll(registers(overworld, player.blockPosition(), NEAR));
            }
        }
        for (BlockPos register : registers) {
            arrive(overworld, register, -1, false, time < ARRIVE_UNTIL);
        }
    }

    /** Die Gästebücher bis {@code radius} Blöcke (im Quadrat) um {@code center}. */
    public static List<BlockPos> registers(ServerLevel level, BlockPos center, int radius) {
        return level.getPoiManager().getInSquare(type -> type.is(Inns.INN_POI.getKey()), center, radius, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos).filter(pos -> level.getBlockState(pos).is(Inns.INN_REGISTER.get())).toList();
    }

    /** Die Reisenden, die heute in dieser Herberge übernachten (nicht die, die schon weiterziehen, und nicht die angeworbenen). */
    public static List<TravelerEntity> guests(ServerLevel level, BlockPos register) {
        return level.getEntitiesOfClass(TravelerEntity.class, new AABB(register).inflate(CLAIM_RANGE), traveler -> traveler.isAlive()
                && register.equals(traveler.register()) && !traveler.isLeaving() && !traveler.isEmployed());
    }

    /** Wie viele heute Abend kommen: meist einer oder zwei, manchmal drei, selten keiner. */
    static int roll(RandomSource random) {
        int r = random.nextInt(20);
        return r < 2 ? 0 : r < 9 ? 1 : r < 16 ? 2 : 3;
    }

    /**
     * Lässt Reisende an diesem Gästebuch einkehren – einmal je Abend: {@code count} viele (−1: wie es der Zufall will), aber nie mehr, als
     * Gästebetten frei sind und bis {@link #MAX_GUESTS} Gäste im Haus sind. Sie kommen die Straße herauf ({@code road}; abends vor
     * {@link #ARRIVE_UNTIL}) oder stehen schon in der Schankstube; beides nur, wo es niemand sieht ({@code anywhere}: auch dort, wo jemand
     * hinsieht). Findet keiner einen Platz, wird es später noch einmal versucht. Gibt die Neuankömmlinge zurück.
     */
    public static List<TravelerEntity> arrive(ServerLevel level, BlockPos register, int count, boolean anywhere, boolean road) {
        if (!level.getBlockState(register).is(Inns.INN_REGISTER.get()) || !loaded(level, register, road ? MAX_WALK + 2 : Inn.RANGE)) {
            return List.of();
        }
        long now = level.getOverworldClockTime();
        long day = Math.floorDiv(now, 24000L);
        if (lastArrival(level, register) >= day) {
            return List.of();
        }
        RandomSource random = level.getRandom();
        List<TravelerEntity> staying = guests(level, register);
        List<BlockPos> beds = new ArrayList<>(Inn.beds(level, register).stream().filter(bed -> Inn.free(level, bed)).toList());
        int wanted = Math.min(count >= 0 ? count : roll(random), Math.min(beds.size(), MAX_GUESTS - staying.size()));
        List<TravelerEntity> arrived = new ArrayList<>();
        if (wanted > 0) {
            // möglichst verschiedene Arten – auch neben denen, die schon da sind
            List<TravelerEntity.Kind> kinds = new ArrayList<>(List.of(TravelerEntity.Kind.values()));
            staying.forEach(guest -> kinds.remove(guest.kind()));
            Util.shuffle(kinds, random);
            long departure = (day + 1L) * 24000L + LEAVE_FROM + random.nextInt(LEAVE_SPREAD);
            for (int i = 0; i < wanted; i++) {
                BlockPos spot = road ? roadSpot(level, register, random, anywhere) : innSpot(level, register, random, anywhere);
                if (spot == null) {
                    break;
                }
                TravelerEntity.Kind kind = i < kinds.size() ? kinds.get(i)
                        : TravelerEntity.Kind.byIndex(random.nextInt(TravelerEntity.Kind.values().length));
                TravelerEntity traveler = spawn(level, register, spot, beds.remove(random.nextInt(beds.size())), kind, departure);
                if (traveler != null) {
                    arrived.add(traveler);
                }
            }
            if (arrived.isEmpty() && !anywhere) {
                return arrived;
            }
        }
        remember(level, register, day);
        return arrived;
    }

    /** Ein Reisender dieser Art kommt an {@code spot} an (mit Blick zum Gästebuch), nimmt sich das Gästebett und zieht am Morgen weiter. */
    public static @Nullable TravelerEntity spawn(ServerLevel level, BlockPos register, BlockPos spot, @Nullable BlockPos bed,
            TravelerEntity.Kind kind, long departure) {
        TravelerEntity traveler = Inns.TRAVELER.get().create(level, EntitySpawnReason.EVENT);
        if (traveler == null) {
            return null;
        }
        RandomSource random = level.getRandom();
        int variant = random.nextInt(TravelerEntity.VARIANTS);
        traveler.setup(kind, variant, TownNames.citizen(random, variant == TravelerEntity.VARIANTS - 1), register, bed, departure);
        float yaw = (float) Math.toDegrees(Math.atan2(register.getZ() - spot.getZ(), register.getX() - spot.getX())) - 90.0f;
        traveler.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0.0f);
        traveler.setYHeadRot(yaw);
        traveler.setYBodyRot(yaw);
        traveler.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.EVENT, null);
        level.addFreshEntity(traveler);
        return traveler;
    }

    // =====================================================================================
    // Wo sie auftauchen
    // =====================================================================================

    /** Ein Platz ein Stück die Straße hinunter: draußen auf festem Grund, nicht zu hoch oder zu tief, am liebsten auf einem Weg. */
    static @Nullable BlockPos roadSpot(ServerLevel level, BlockPos register, RandomSource random, boolean anywhere) {
        BlockPos best = null;
        for (int i = 0; i < 40; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int dist = MIN_WALK + random.nextInt(MAX_WALK - MIN_WALK + 1);
            int x = register.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = register.getZ() + (int) Math.round(Math.sin(angle) * dist);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            BlockState below = level.getBlockState(pos.below());
            if (Math.abs(pos.getY() - register.getY()) > 10 || !ground(below) || !TravelerEntity.standable(level, pos)
                    || !level.isPositionEntityTicking(pos) || !anywhere && TravelerEntity.seen(level, Vec3.atBottomCenterOf(pos))) {
                continue;
            }
            if (road(below)) {
                return pos;
            }
            if (best == null) {
                best = pos;
            }
        }
        return best;
    }

    /** Ein Platz in der Schankstube nahe beim Gästebuch (zufällig unter allen freien). */
    static @Nullable BlockPos innSpot(ServerLevel level, BlockPos register, RandomSource random, boolean anywhere) {
        List<BlockPos> spots = new ArrayList<>();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = 0; dy >= -1; dy--) {
                    BlockPos pos = register.offset(dx, dy, dz);
                    if ((dx != 0 || dz != 0) && TravelerEntity.standable(level, pos)
                            && (anywhere || !TravelerEntity.seen(level, Vec3.atBottomCenterOf(pos)))) {
                        spots.add(pos);
                        break;
                    }
                }
            }
        }
        return spots.isEmpty() ? null : spots.get(random.nextInt(spots.size()));
    }

    /** Fester Grund unter freiem Himmel – kein Dach. */
    private static boolean ground(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || road(state)
                || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.CLAY) || state.is(Blocks.TERRACOTTA) || state.is(Blocks.MUD);
    }

    /** Ein Weg oder eine Straße. */
    private static boolean road(BlockState state) {
        return state.is(Blocks.DIRT_PATH) || state.is(Blocks.GRAVEL) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.STONE_BRICKS) || state.is(Blocks.PACKED_MUD) || state.is(Blocks.COARSE_DIRT);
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
    // Die Gästebücher als Merkpunkte
    // =====================================================================================

    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            index(level, event.getChunk());
        }
    }

    /**
     * Macht jedes Gästebuch dieses Chunks zum Merkpunkt, das noch keiner ist: die aus der Weltentstehung (gebaut, bevor es den Chunk im
     * Spiel gab) und die aus Welten von vor 3.2.12. Schaut nur in die Abschnitte, deren Palette überhaupt ein Gästebuch enthalten kann.
     * Gibt zurück, wie viele neu dazukamen.
     */
    public static int index(ServerLevel level, LevelChunk chunk) {
        Block register = Inns.INN_REGISTER.get();
        LevelChunkSection[] sections = chunk.getSections();
        int added = 0;
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(register))) {
                continue;
            }
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (!section.getBlockState(x, y, z).is(register)) {
                            continue;
                        }
                        BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
                        PoiManager poi = level.getPoiManager();
                        if (!poi.existsAtPosition(Inns.INN_POI.getKey(), pos) && poi.getType(pos).isEmpty()) {
                            Holder<PoiType> type = level.registryAccess().lookupOrThrow(Registries.POINT_OF_INTEREST_TYPE)
                                    .getOrThrow(Inns.INN_POI.getKey());
                            poi.add(pos, type);
                            added++;
                        }
                    }
                }
            }
        }
        return added;
    }
}
