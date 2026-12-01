package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmTowers;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Ein Wachturm an der Grenze eines Reichs (seit 3.0.1). Wo er steht, sagt {@link RealmTowers}; er sitzt auf der mittleren Höhe des
 * Geländes (am Hang mit hohem Sockel), nie im Wasser und nie auf einem Steilhang. Gebaut wird er in der Bauweise seines Reichs – nach
 * dem Klima an dessen Sitz, wie die Burg – von {@link RealmTowerPiece}; seine Tür zeigt ins Land.
 */
public class RealmTowerStructure extends Structure {
    public static final MapCodec<RealmTowerStructure> CODEC = simpleCodec(RealmTowerStructure::new);

    public RealmTowerStructure(Structure.StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        ChunkGeneratorStructureState state = RealmMap.stateOf(context.randomState());
        ChunkPos chunk = context.chunkPos();
        RealmTowers.Site site = state == null ? null : RealmTowers.at(state, chunk.x(), chunk.z());
        if (site == null) {
            return Optional.empty();
        }
        ChunkGenerator generator = context.chunkGenerator();
        int[] heights = new int[9];
        int n = 0;
        for (int dx = -3; dx <= 3; dx += 3) {
            for (int dz = -3; dz <= 3; dz += 3) {
                int x = site.x() + dx;
                int z = site.z() + dz;
                int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
                if (surface != floor || surface <= generator.getSeaLevel() + 1) {
                    return Optional.empty();   // Wasser
                }
                heights[n++] = surface;
            }
        }
        Arrays.sort(heights);
        if (heights[8] - heights[0] > 7) {
            return Optional.empty();   // zu steil
        }
        BlockPos center = new BlockPos(site.x(), heights[4], site.z());
        // die Bauweise nach dem Klima am Sitz des Reichs (wie seine Burg)
        BlockPos seat = RealmMap.seatAtGeneration(state, site.realm());
        BlockPos climateAt = seat != null ? seat : center;
        CastleStyle.Climate climate = CastleStyle.Climate.of(context.biomeResolver()
                .getNoiseBiome(QuartPos.fromBlock(climateAt.getX()), QuartPos.fromBlock(generator.getSeaLevel() + 8),
                        QuartPos.fromBlock(climateAt.getZ())).value());
        Rotation rotation = doorFacing(site.inward());
        int design = (int) Math.floorMod(site.seed() >>> 11, (long) RealmTowerPiece.Design.values().length);
        long seed = site.seed() ^ context.random().nextLong();
        return Optional.of(new Structure.GenerationStub(center, builder -> builder.addPiece(
                new RealmTowerPiece(site.realm(), center, rotation, seed, climate, RealmTowerPiece.Design.values()[design]))));
    }

    /** Die Drehung, mit der die Tür (eigene Koordinaten: Süden) in Richtung {@code inward} zeigt. */
    static Rotation doorFacing(Direction inward) {
        return switch (inward) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.REALM_TOWER.get();
    }
}
