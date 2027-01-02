package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Baut einen Wachturm ({@link RealmWatchtower}) Chunk für Chunk und stellt die Turmwache auf die Plattform: einen Bogenschützen
 * des Reichs, der die Glocke des Turms kennt (seit 3.0.1).
 */
public class RealmTowerPiece extends StructurePiece {
    /** Der Entwurf des Turms: eckig mit überstehender Plattform und Zeltdach, oder rund mit Zinnenkranz und Kegeldach. */
    public enum Design { SQUARE, ROUND }

    private final Realm realm;
    private final BlockPos center;
    private final Rotation rotation;
    private final long seed;
    private final CastleStyle.Climate climate;
    private final Design design;

    public RealmTowerPiece(Realm realm, BlockPos center, Rotation rotation, long seed, CastleStyle.Climate climate, Design design) {
        super(ModStructures.REALM_TOWER_PIECE.get(), 0, makeBox(center));
        this.realm = realm;
        this.center = center;
        this.rotation = rotation;
        this.seed = seed;
        this.climate = climate;
        this.design = design;
    }

    public RealmTowerPiece(CompoundTag tag) {
        super(ModStructures.REALM_TOWER_PIECE.get(), tag);
        this.realm = Realm.byId(tag.getStringOr("Realm", Realm.EISENMARK.id()));
        this.center = new BlockPos(tag.getIntOr("CX", 0), tag.getIntOr("CY", 64), tag.getIntOr("CZ", 0));
        this.rotation = Rotation.values()[Math.floorMod(tag.getIntOr("Rot", 0), Rotation.values().length)];
        this.seed = tag.getLongOr("Seed", 0L);
        this.climate = CastleStyle.Climate.byOrdinal(tag.getIntOr("Climate", 0));
        this.design = Design.values()[Math.floorMod(tag.getIntOr("Design", 0), Design.values().length)];
    }

    private static BoundingBox makeBox(BlockPos center) {
        return new BoundingBox(center.getX() - 6, center.getY() - 24, center.getZ() - 6, center.getX() + 6, center.getY() + 32, center.getZ() + 6);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Realm", this.realm.id());
        tag.putInt("CX", this.center.getX());
        tag.putInt("CY", this.center.getY());
        tag.putInt("CZ", this.center.getZ());
        tag.putInt("Rot", this.rotation.ordinal());
        tag.putLong("Seed", this.seed);
        tag.putInt("Climate", this.climate.ordinal());
        tag.putInt("Design", this.design.ordinal());
    }

    public Realm realm() {
        return io.github.sirschrolli.kingdomsatwar.war.fall.Successions.now(this.realm);
    }

    public BlockPos center() {
        return this.center;
    }

    public Design design() {
        return this.design;
    }

    /** Wie hoch die Plattform über dem Boden des Turms liegt. */
    public int platform() {
        return RealmWatchtower.height(this.design, this.seed);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        VillageBuilder builder = new VillageBuilder(level, chunkBB, this.center, this.rotation, this.seed);
        new RealmWatchtower(builder, this.realm(), CastleStyle.of(this.realm, this.climate), this.design, this.seed).build();
        builder.finish();
        BlockPos local = RealmWatchtower.post(this.design, this.seed);
        BlockPos post = builder.world(local.getX(), local.getY(), local.getZ());
        if (!chunkBB.isInside(post)) {
            return;
        }
        BlockPos bellLocal = RealmWatchtower.bell(this.design, this.seed);
        RealmWarriorEntity watchman = ModEntities.REALM_WARRIORS.get(WarriorRole.ARCHER).get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (watchman == null) {
            return;
        }
        watchman.setRealm(this.realm());
        // er schaut über die Grenze (in eigenen Koordinaten nach Norden)
        float yaw = switch (this.rotation) {
            case NONE -> 180.0f;
            case CLOCKWISE_90 -> 270.0f;
            case CLOCKWISE_180 -> 0.0f;
            case COUNTERCLOCKWISE_90 -> 90.0f;
        };
        watchman.snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, yaw, 0.0f);
        watchman.setYHeadRot(yaw);
        watchman.setYBodyRot(yaw);
        watchman.setPost(post, this.center);
        watchman.setWatch(builder.world(bellLocal.getX(), bellLocal.getY(), bellLocal.getZ()));
        watchman.finalizeSpawn(level, level.getCurrentDifficultyAt(post), EntitySpawnReason.STRUCTURE, null);
        watchman.setPersistenceRequired();
        level.addFreshEntityWithPassengers(watchman);
    }
}
