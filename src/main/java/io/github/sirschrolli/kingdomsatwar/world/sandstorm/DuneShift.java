package io.github.sirschrolli.kingdomsatwar.world.sandstorm;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.DuneRuin;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

/**
 * Wandernde Dünen (seit 3.3.8): Wenn ein Sandsturm sich legt, hat der Wind die Dünen verschoben. Um jeden Spieler ({@value #RADIUS}
 * Chunks weit) liegt so manche zugedeckte {@link DuneRuin Dünenruine} wieder frei (zu zwei Dritteln), und über so manche freie ist
 * eine Düne gewandert (knapp zur Hälfte) – geformt vom Wind des Sturms: auf der Seite, aus der er kam, ein langer, sanfter Hang, auf
 * der anderen ein steiler. Wo gerade jemand steht, weht keine Düne hin.
 */
public final class DuneShift {
    /** Wie weit um jeden Spieler die Dünen wandern (Chunks). */
    public static final int RADIUS = 8;
    /** So wahrscheinlich wird eine zugedeckte Ruine frei. */
    static final float UNCOVER = 0.65f;
    /** So wahrscheinlich wird eine freie Ruine zugedeckt. */
    static final float COVER = 0.45f;

    private DuneShift() {}

    /**
     * Nach dem Sturm: Die Dünen um die Spieler wandern.
     *
     * @return wie viele Ruinen frei wurden oder verschwanden
     */
    public static int afterStorm(ServerLevel level) {
        return afterStorm(level, UNCOVER, COVER);
    }

    /**
     * Nach dem Sturm, mit eigenen Wahrscheinlichkeiten (für Tests: 1 und 1 – jede Ruine wechselt).
     *
     * @return wie viele Ruinen frei wurden oder verschwanden
     */
    public static int afterStorm(ServerLevel level, float uncover, float cover) {
        double wind = Sandstorm.wind(level.getGameTime());
        int changed = 0;
        for (SitePiece piece : ruinsNear(level)) {
            if (!loaded(level, DuneRuin.area(piece))) {
                continue;
            }
            boolean covered = covered(level, piece);
            boolean shift = covered ? level.getRandom().nextFloat() < uncover : level.getRandom().nextFloat() < cover && !occupied(level, piece);
            if (shift) {
                shift(level, piece, !covered, wind);
                changed++;
            }
        }
        if (changed > 0) {
            KingdomsAtWar.LOGGER.info("Der Sandsturm hat sich gelegt: {} Dünenruinen verändert", changed);
        }
        return changed;
    }

    /** Die Dünenruinen um die Spieler (deren erster Chunk geladen ist). */
    public static List<SitePiece> ruinsNear(ServerLevel level) {
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ModStructures.site(SiteKind.DUNE_RUIN));
        if (structure == null) {
            return List.of();
        }
        Map<BlockPos, SitePiece> found = new LinkedHashMap<>();
        for (ServerPlayer player : level.players()) {
            int cx = player.chunkPosition().x();
            int cz = player.chunkPosition().z();
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                    StructureStart start = chunk == null ? null : chunk.getStartForStructure(structure);
                    if (start == null || !start.isValid()) {
                        continue;
                    }
                    for (StructurePiece piece : start.getPieces()) {
                        if (piece instanceof SitePiece site && site.kind() == SiteKind.DUNE_RUIN) {
                            found.putIfAbsent(site.origin(), site);
                        }
                    }
                }
            }
        }
        return new ArrayList<>(found.values());
    }

    /** Sind alle Chunks des Bereichs geladen? */
    public static boolean loaded(ServerLevel level, BoundingBox box) {
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Liegt die Ruine unter einer Düne? */
    public static boolean covered(ServerLevel level, SitePiece piece) {
        return DuneRuin.covered(builder(level, piece, piece.seed()));
    }

    /** Steht jemand in der Ruine oder dicht daneben? Dann weht dort keine Düne hin. */
    static boolean occupied(ServerLevel level, SitePiece piece) {
        AABB area = AABB.of(DuneRuin.area(piece)).inflate(2.0);
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && area.intersects(player.getBoundingBox())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Deckt die Ruine zu ({@code cover}, eine Düne geformt vom Wind {@code wind} – Bogenmaß in Weltrichtung) oder trägt ihre Düne
     * fort. Wer beim Zudecken im Sand stünde, steht danach obenauf.
     */
    public static void shift(ServerLevel level, SitePiece piece, boolean cover, double wind) {
        VillageBuilder b = builder(level, piece, piece.seed() ^ level.getGameTime() * 0x9E3779B97F4A7C15L);
        if (cover) {
            DuneRuin.cover(b, wind - quarterTurns(piece.rotation()) * Math.PI / 2.0);
            lift(level, DuneRuin.area(piece));
        } else {
            DuneRuin.uncover(b);
        }
    }

    private static VillageBuilder builder(ServerLevel level, SitePiece piece, long seed) {
        return new VillageBuilder(level, DuneRuin.area(piece), piece.origin(), piece.rotation(), seed);
    }

    /** Um wie viele Vierteldrehungen (im Uhrzeigersinn) die Ruine gedreht ist. */
    private static int quarterTurns(Rotation rotation) {
        return switch (rotation) {
            case NONE -> 0;
            case CLOCKWISE_90 -> 1;
            case CLOCKWISE_180 -> 2;
            case COUNTERCLOCKWISE_90 -> 3;
        };
    }

    /** Was beim Zudecken im Flugsand steckt, steht danach obenauf. */
    private static void lift(ServerLevel level, BoundingBox box) {
        for (Entity entity : level.getEntities((Entity) null, AABB.of(box).inflate(1.0), e -> !e.isSpectator())) {
            BlockPos feet = BlockPos.containing(entity.getX(), entity.getY() + 0.05, entity.getZ());
            if (!level.getBlockState(feet).is(TempleGear.DRIFT_SAND.get())) {
                continue;
            }
            BlockPos.MutableBlockPos up = feet.mutable();
            while (up.getY() < box.maxY() + 2 && !level.getBlockState(up).isAir()) {
                up.move(Direction.UP);
            }
            entity.teleportTo(entity.getX(), up.getY(), entity.getZ());
        }
    }
}
