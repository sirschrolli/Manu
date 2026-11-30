package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmLocator;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Die Stammburg eines Reichs. Wo sie steht, bestimmt {@link RealmCastlePlacement}; welches Reich dort herrscht, liest sie
 * bei {@link RealmLocator} nach. Der Hof liegt auf der mittleren Geländehöhe des Bauplatzes, das Tor zeigt zum
 * Weltursprung (von dort kommen die Spieler). Gebaut wird sie von {@link RealmCastlePiece}.
 */
public class RealmCastleStructure extends Structure {
    public static final MapCodec<RealmCastleStructure> CODEC = simpleCodec(RealmCastleStructure::new);

    public RealmCastleStructure(Structure.StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        Realm realm = RealmLocator.at(context.randomState(), chunk.x(), chunk.z());
        if (realm == null) {
            // der Sitz eines kleineren Reichs (seit 3.0)
            realm = RealmMap.realmAt(context.randomState(), chunk.x(), chunk.z());
        }
        if (realm == null) {
            // von Hand gesetzt (/place): ein Reich nach dem Ort
            realm = Realm.values()[Math.floorMod(chunk.x() * 31 + chunk.z() * 17, Realm.values().length)];
        }
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        // die Höhe des Hofs: der Median des Geländes auf dem Bauplatz
        int half = Math.max(8, CastlePlan.of(realm.seat()).platform() - 6) / 8 * 8;
        int side = half / 8 * 2 + 1;
        int[] heights = new int[side * side];
        int n = 0;
        for (int dx = -half; dx <= half; dx += 8) {
            for (int dz = -half; dz <= half; dz += 8) {
                heights[n++] = context.chunkGenerator().getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
            }
        }
        Arrays.sort(heights, 0, n);
        int floor = Math.max(heights[n / 2] - 1, context.chunkGenerator().getSeaLevel() + 1);
        BlockPos center = new BlockPos(x, floor, z);
        Rotation rotation = facingOrigin(x, z);
        long seed = context.random().nextLong();
        Realm chosen = realm;
        // das Klima am Sitz: danach baut ein kleineres Reich (Lehm in der Steppe, Schiefer im Norden …)
        CastleStyle.Climate climate = CastleStyle.Climate.of(context.biomeResolver()
                .getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(floor + 1), QuartPos.fromBlock(z)).value());
        return Optional.of(new Structure.GenerationStub(center,
                builder -> builder.addPiece(new RealmCastlePiece(chosen, center, rotation, seed, climate))));
    }

    /** Die Drehung, mit der das Tor (eigene Koordinaten: Süden) zum Weltursprung zeigt. */
    static Rotation facingOrigin(int x, int z) {
        int dx = -x;
        int dz = -z;
        if (Math.abs(dz) >= Math.abs(dx)) {
            return dz >= 0 ? Rotation.NONE : Rotation.CLOCKWISE_180;
        }
        return dx > 0 ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.REALM_CASTLE.get();
    }
}
