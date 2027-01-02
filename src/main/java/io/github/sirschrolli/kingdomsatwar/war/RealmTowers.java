package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Die Wachtürme an den Grenzen der Reiche (seit 3.0.1). Wo eine Grenze eine Linie des Rasters von {@value #GRID} Blöcken kreuzt,
 * steht bei etwa jeder zweiten Kreuzung ein Wachturm – auf der Seite eines der beiden Reiche, zehn bis fünfzehn Blöcke ins Land
 * hinein, gebaut in dessen Bauweise ({@code RealmTowerPiece}), nie bei einer Burg, einem Dorf oder einem Drachennest. Oben hält ein
 * Bogenschütze Wache: Sieht er einen Feind seines Reichs, läutet er die Glocke, und eine Streife zieht aus ({@link #sendPatrol}).
 */
public final class RealmTowers {
    /** Abstand der Linien des Rasters, an denen Wachtürme stehen können. */
    public static final int GRID = 256;
    /** So viele Chunks breit ist ein Feld des Rasters. */
    private static final int CHUNKS = GRID / 16;

    private RealmTowers() {}

    /** Ein Wachturm: das Reich, die Mitte des Turms, wohin es von der Grenze ins Land geht (dorthin zeigt die Tür) und ein Startwert. */
    public record Site(Realm realm, int x, int z, Direction inward, long seed) {}

    /** Wo kein Turm stehen soll (bei Burgen, Dörfern, Nestern). */
    @FunctionalInterface
    public interface Blocked {
        boolean at(int x, int z);
    }

    /** Der Wachturm, dessen Grenzkreuzung in diesem Chunk liegt (oder {@code null}). */
    public static @Nullable Site at(ChunkGeneratorStructureState state, int chunkX, int chunkZ) {
        return at((x, z) -> RealmMap.ownerAtGeneration(state, x, z), state.getLevelSeed(), chunkX, chunkZ,
                (x, z) -> RealmMap.nearSeat(state, x, z, 200) || RealmMap.nearLandmark(state, x, z) || RealmMap.nearVillage(state, x, z, 96)
                        || nearSite(state, x, z));
    }

    /**
     * Entsteht nahe ein anderes Bauwerk der Mod (seit 1.0 Beta 11: beim Durchgehen aller Bauwerke stand ein Wachturm so dicht am
     * Wasser-Magierturm, dass dessen Gemäuer seine Tür zustellte)? Gezählt wird der Chunk, in dem ein Bauwerk beginnt: höchstens zwei
     * Chunks entfernt – bei den Magiertürmen vier, sie suchen sich ihren Platz bis zu zwei Chunks neben diesem Chunk. Ohne die
     * Wachtürme selbst – deren Lage hängt an dieser Frage.
     */
    private static boolean nearSite(ChunkGeneratorStructureState state, int x, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        for (var set : state.possibleStructureSets()) {
            var key = set.unwrapKey().orElse(null);
            if (key == null || !io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.MODID.equals(key.identifier().getNamespace())
                    || key.equals(io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures.REALM_TOWERS)) {
                continue;
            }
            int range = key.identifier().getPath().equals("mage_towers") ? 4 : 2;
            if (state.hasStructureChunkInRange(set, chunkX, chunkZ, range)) {
                return true;
            }
        }
        return false;
    }

    /** Wie {@link #at(ChunkGeneratorStructureState, int, int)}, mit gegebenem Land (für Tests). */
    public static @Nullable Site at(RealmBorders.Owners owners, long seed, int chunkX, int chunkZ, Blocked blocked) {
        boolean vertical = Math.floorMod(chunkX, CHUNKS) == 0;
        boolean horizontal = Math.floorMod(chunkZ, CHUNKS) == 0;
        if (!vertical && !horizontal) {
            return null;
        }
        Site site = vertical ? crossing(owners, seed, blocked, true, chunkX * 16, chunkZ * 16) : null;
        if (site == null && horizontal) {
            site = crossing(owners, seed, blocked, false, chunkZ * 16, chunkX * 16);
        }
        return site;
    }

    private static Realm owner(RealmBorders.Owners owners, boolean vertical, int fixed, int t) {
        return vertical ? owners.at(fixed, t) : owners.at(t, fixed);
    }

    /** Kreuzt die Grenze die Linie {@code fixed} zwischen {@code start} und {@code start + 16}? Dann vielleicht ein Turm. */
    private static @Nullable Site crossing(RealmBorders.Owners owners, long seed, Blocked blocked, boolean vertical, int fixed, int start) {
        Realm before = owner(owners, vertical, fixed, start);
        Realm after = owner(owners, vertical, fixed, start + 16);
        if (before == after) {
            return null;
        }
        int lo = start;
        int hi = start + 16;
        while (hi - lo > 1) {
            int mid = Math.floorDiv(lo + hi, 2);
            if (owner(owners, vertical, fixed, mid) == before) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        long hash = mix(seed, fixed, lo, vertical);
        if ((hash & 1L) == 0L) {
            return null;   // nur etwa an jeder zweiten Kreuzung steht ein Turm
        }
        boolean first = (hash >>> 1 & 1L) == 0L;
        Realm realm = first ? before : owner(owners, vertical, fixed, hi);
        int depth = 10 + (int) Math.floorMod(hash >>> 2, 6L);
        int across = (int) Math.floorMod(hash >>> 6, 9L) - 4;
        int t = first ? lo - depth : hi + depth;
        int x = vertical ? fixed + across : t;
        int z = vertical ? t : fixed + across;
        if (owners.at(x, z) != realm || blocked.at(x, z)) {
            return null;
        }
        Direction inward = vertical ? (first ? Direction.NORTH : Direction.SOUTH) : (first ? Direction.WEST : Direction.EAST);
        return new Site(realm, x, z, inward, hash);
    }

    private static long mix(long seed, int fixed, int t, boolean vertical) {
        long h = seed ^ 0x7A3D_9E1B_44C5_0F17L ^ (vertical ? 0x5DEECE66DL : 0L);
        h ^= (long) fixed * 0x9E3779B97F4A7C15L;
        h = Long.rotateLeft(h, 31) * 0xBF58476D1CE4E5B9L;
        h ^= (long) t * 0x94D049BB133111EBL;
        h ^= h >>> 29;
        return h * 0x2545F4914F6CDD1DL;
    }

    // =====================================================================================
    // Die Streife
    // =====================================================================================

    /** Wer mit der Streife geht: ein Bergfried schickt zwei, eine Burg drei, eine Festung vier; ein großes Heer einen mehr. */
    public static List<WarriorRole> patrol(Realm realm) {
        int size = switch (realm.seat()) {
            case KEEP -> 2;
            case CASTLE -> 3;
            default -> 4;
        };
        if (realm.has(Realm.Trait.HOST)) {
            size++;
        }
        List<WarriorRole> out = new ArrayList<>();
        out.add(realm.has(Realm.Trait.CAVALRY) ? WarriorRole.LANCER : WarriorRole.FOOTMAN);
        // seit 2.0 geht ein Späher mit (er bläst ins Horn), dazu eine Lieblingstruppe des Reichs
        WarriorRole liked = Muster.favourites(realm).getFirst();
        WarriorRole[] rest = {realm.has(Realm.Trait.MARKSMEN) ? WarriorRole.LONGBOWMAN : WarriorRole.ARCHER, liked, WarriorRole.SCOUT, WarriorRole.CROSSBOWMAN};
        for (int i = 0; out.size() < size; i++) {
            out.add(rest[i % rest.length]);
        }
        return out;
    }

    /** Die Streife zieht aus: am Fuß des Turms, mit Blick auf den Feind, der sie jagt. Gibt zurück, wie viele es sind. */
    public static int sendPatrol(ServerLevel level, RealmWarriorEntity watchman, LivingEntity target) {
        BlockPos base = watchman.castle() != null ? watchman.castle() : watchman.blockPosition();
        Realm realm = watchman.realm();
        long now = level.getGameTime();
        RandomSource random = level.getRandom();
        int count = 0;
        for (WarriorRole role : patrol(realm)) {
            BlockPos at = foot(level, base, random);
            if (at == null) {
                continue;
            }
            RealmWarriorEntity warrior = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.EVENT);
            if (warrior == null) {
                continue;
            }
            warrior.setRealm(realm);
            float yaw = (float) (Mth.atan2(target.getZ() - at.getZ(), target.getX() - at.getX()) * Mth.RAD_TO_DEG) - 90.0f;
            warrior.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0f);
            warrior.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
            warrior.joinPatrol(at, target, now + RealmWarriorEntity.PATROL_TIME);
            warrior.setPersistenceRequired();
            level.addFreshEntity(warrior);
            warrior.setTarget(target);
            count++;
        }
        return count;
    }

    /** Ein Platz am Fuß des Turms (drei bis sechs Blöcke von seiner Mitte): fester, trockener Boden, zwei Blöcke frei. */
    private static @Nullable BlockPos foot(ServerLevel level, BlockPos base, RandomSource random) {
        for (int i = 0; i < 16; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = 4.0 + random.nextDouble() * 3.0;
            BlockPos pos = base.offset((int) Math.round(Math.cos(angle) * distance), 0, (int) Math.round(Math.sin(angle) * distance));
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
            if (Math.abs(top.getY() - base.getY()) > 6) {
                continue;
            }
            var below = level.getBlockState(top.below());
            if (below.getFluidState().isEmpty() && !below.getCollisionShape(level, top.below()).isEmpty()
                    && level.getBlockState(top).getCollisionShape(level, top).isEmpty()
                    && level.getBlockState(top.above()).getCollisionShape(level, top.above()).isEmpty()) {
                return top;
            }
        }
        return null;
    }
}
