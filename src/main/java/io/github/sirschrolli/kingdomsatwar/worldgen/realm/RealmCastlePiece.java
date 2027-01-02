package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Baut eine Stammburg Chunk für Chunk: zuerst wird der Bauplatz eingeebnet (Fundament bis zum Gelände, darüber alles
 * freigeräumt, ringsum ein sanfter Übergang ins Gelände), dann setzt {@link RealmCastle} die Burg darauf.
 *
 * <p>Seit 3.2.1 formt schon die Welt selbst das Gelände um jede Burg (wie bei den Dörfern, siehe {@link #getBeardifierBox}): unter
 * dem Bauplatz wächst der Boden bis zur Hofhöhe an, darüber weicht er zurück, und ringsum läuft er mit Gras, Erde und Stein der Gegend
 * aus – statt aufgeschütteter Hügel und abgetragener Stufen.
 */
public class RealmCastlePiece extends StructurePiece implements net.neoforged.neoforge.common.world.PieceBeardifierModifier {
    private final Realm realm;
    /** Der Bauplan nach der Größe des Sitzes (folgt aus dem Reich). */
    private final CastlePlan plan;
    private final BlockPos center;
    private final Rotation rotation;
    private final long seed;
    /** Das Klima am Sitz (seit 3.0): danach wählt ein kleineres Reich seine Bauweise. */
    private final CastleStyle.Climate climate;

    public RealmCastlePiece(Realm realm, BlockPos center, Rotation rotation, long seed) {
        this(realm, center, rotation, seed, CastleStyle.Climate.TEMPERATE);
    }

    public RealmCastlePiece(Realm realm, BlockPos center, Rotation rotation, long seed, CastleStyle.Climate climate) {
        super(ModStructures.REALM_CASTLE_PIECE.get(), 0, makeBox(center, CastlePlan.of(realm)));
        this.realm = realm;
        this.plan = CastlePlan.of(realm);
        this.center = center;
        this.rotation = rotation;
        this.seed = seed;
        this.climate = climate;
    }

    public RealmCastlePiece(CompoundTag tag) {
        super(ModStructures.REALM_CASTLE_PIECE.get(), tag);
        this.realm = Realm.byId(tag.getStringOr("Realm", Realm.EISENMARK.id()));
        this.plan = CastlePlan.of(this.realm);
        this.center = new BlockPos(tag.getIntOr("CX", 0), tag.getIntOr("CY", 64), tag.getIntOr("CZ", 0));
        this.rotation = Rotation.values()[Math.floorMod(tag.getIntOr("Rot", 0), Rotation.values().length)];
        this.seed = tag.getLongOr("Seed", 0L);
        this.climate = CastleStyle.Climate.byOrdinal(tag.getIntOr("Climate", 0));
    }

    private static BoundingBox makeBox(BlockPos center, CastlePlan plan) {
        int r = plan.reach();
        return new BoundingBox(center.getX() - r, center.getY() - 26, center.getZ() - r, center.getX() + r, center.getY() + plan.height() + 4,
                center.getZ() + r);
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
    }

    /** Das Reich, das heute in dieser Burg herrscht (gebaut hat sie vielleicht ein anderes, das es nicht mehr gibt). */
    public Realm realm() {
        return io.github.sirschrolli.kingdomsatwar.war.fall.Successions.now(this.realm);
    }

    /** Der Bauplan dieser Burg (Banner, Thron, Schatztruhe, Posten). */
    public CastlePlan plan() {
        return this.plan;
    }

    /** Mitte des Burghofs (oberste Schicht des Bodens). */
    public BlockPos center() {
        return this.center;
    }

    public Rotation rotation() {
        return this.rotation;
    }

    /** Die Bauweise dieser Burg. */
    public CastleStyle style() {
        return CastleStyle.of(this.realm, this.climate);
    }

    /** Der Blick nach Süden in Burgkoordinaten als Gierwinkel der Welt (0° ist Süden). */
    public float southYaw() {
        return switch (this.rotation) {
            case NONE -> 0.0f;
            case CLOCKWISE_90 -> 90.0f;
            case CLOCKWISE_180 -> 180.0f;
            case COUNTERCLOCKWISE_90 -> 270.0f;
        };
    }

    /** Weltlage eines Punktes in den Koordinaten der Burg. */
    public BlockPos world(BlockPos local) {
        return this.center.offset(local.rotate(this.rotation));
    }

    // =====================================================================================
    // Gelände (seit 3.2.1): die Welt wächst der Burg entgegen
    // =====================================================================================

    /**
     * Der Bauplatz für das Gelände der Welt: Über ihm (ab der Schicht über dem Hof) weicht der Boden zurück, unter ihm wächst er bis
     * zur Hofhöhe an, und an den Rändern läuft er natürlich ins Umland aus. Bei den kleineren Burgen zwei Schritte über Mauern und
     * Türme hinaus, damit vor den Mauern ein ebener Saum bleibt.
     */
    @Override
    public BoundingBox getBeardifierBox() {
        int r = this.plan.platform() + (this.plan.adaptsTerrain() ? 2 : 0);
        int y = this.center.getY() + 1;
        return new BoundingBox(this.center.getX() - r, y, this.center.getZ() - r, this.center.getX() + r, y + this.plan.height(),
                this.center.getZ() + r);
    }

    @Override
    public TerrainAdjustment getTerrainAdjustment() {
        return TerrainAdjustment.BEARD_THIN;
    }

    @Override
    public int getGroundLevelDelta() {
        return 0;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        if (!this.plan.adaptsTerrain()) {
            this.prepareGround(level, chunkBB);
        }
        VillageBuilder builder = new VillageBuilder(level, chunkBB, this.center, this.rotation, this.seed);
        // die kleineren Reiche haben kargere Truhen (es gibt viele davon), Reiche mit kargen Vorräten wenig zu essen
        this.plan.build(builder, this.realm(), this.style(), this.climate,
                this.realm.great() ? ModLootTables.REALM_TREASURY : ModLootTables.REALM_LESSER_TREASURY,
                this.realm.great() ? ModLootTables.REALM_ARMORY : ModLootTables.REALM_LESSER_ARMORY,
                this.realm.has(Realm.Trait.HUNGRY) ? ModLootTables.REALM_MEAGRE_STORES : ModLootTables.REALM_STORES);
        builder.finish();
        this.spawnGarrison(level, chunkBB);
        // seit 3.0.2: der Gesandte neben dem Herrscher
        if (chunkBB.isInside(this.world(this.plan.envoy()))) {
            io.github.sirschrolli.kingdomsatwar.war.Diplomacy.spawnEnvoy(level, this);
        }
    }

    /** Die Besatzung: auf jeden Posten in diesem Chunk ein Krieger des Reichs. */
    private void spawnGarrison(WorldGenLevel level, BoundingBox chunkBB) {
        RandomSource random = RandomSource.create(this.seed ^ chunkBB.minX() * 341873128712L ^ chunkBB.minZ() * 132897987541L);
        Realm realm = this.realm();
        for (RealmCastle.Post post : this.plan.garrison(realm)) {
            BlockPos pos = this.world(new BlockPos(post.x(), post.y(), post.z()));
            if (!chunkBB.isInside(pos)) {
                continue;
            }
            // seit 2.0 stehen auf den Posten auch die Lieblingstruppen des Reichs
            WarriorRole role = io.github.sirschrolli.kingdomsatwar.war.Muster.post(realm, post.role(), random);
            RealmWarriorEntity warrior = ModEntities.REALM_WARRIORS.get(role).get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (warrior == null) {
                continue;
            }
            warrior.setRealm(realm);
            // Herrscher und Ritter schauen zum Eingang des Saals (in Burgkoordinaten nach Süden), die anderen irgendwohin
            float yaw = role == WarriorRole.LORD || role == WarriorRole.KNIGHT || role == WarriorRole.GUARD ? this.southYaw() : random.nextFloat() * 360.0f;
            warrior.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
            warrior.setYHeadRot(yaw);
            warrior.setYBodyRot(yaw);
            warrior.setPost(pos, this.center);
            warrior.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
            warrior.setPersistenceRequired();
            level.addFreshEntityWithPassengers(warrior);
        }
    }

    // =====================================================================================
    // Bauplatz
    // =====================================================================================

    private void prepareGround(WorldGenLevel level, BoundingBox chunkBB) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int floor = this.center.getY();
        for (int x = chunkBB.minX(); x <= chunkBB.maxX(); x++) {
            for (int z = chunkBB.minZ(); z <= chunkBB.maxZ(); z++) {
                int lx = Math.abs(x - this.center.getX());
                int lz = Math.abs(z - this.center.getZ());
                double qx = Math.max(0, lx - this.plan.platform());
                double qz = Math.max(0, lz - this.plan.platform());
                double outside = Math.sqrt(qx * qx + qz * qz);
                if (outside > this.plan.blend()) {
                    continue;
                }
                int ground = groundY(level, pos, x, z, floor);
                BlockState top = level.getBlockState(pos.set(x, ground, z));
                BlockState surface = surfaceFor(top);
                if (outside <= 0.0) {
                    this.platformColumn(level, pos, x, z, ground, surface);
                } else {
                    double t = smooth(Mth.clamp(outside / this.plan.blend(), 0.0, 1.0));
                    int target = (int) Math.round(Mth.lerp(t, floor, ground));
                    this.blendColumn(level, pos, x, z, ground, target, surface);
                }
            }
        }
    }

    /** Bauplatz: bis zur Hofhöhe auffüllen, darüber freiräumen. */
    private void platformColumn(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int z, int ground, BlockState surface) {
        int floor = this.center.getY();
        for (int y = floor + 1; y <= floor + this.plan.height() + 4; y++) {
            if (!level.getBlockState(pos.set(x, y, z)).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        int bottom = Math.max(level.getMinY() + 1, Math.min(ground, floor) - 2);
        for (int y = floor - 1; y >= bottom; y--) {
            BlockState old = level.getBlockState(pos.set(x, y, z));
            if (y < ground && VillageBuilder.isSolidGround(old)) {
                break;
            }
            level.setBlock(pos, floor - y <= 3 ? belowFor(surface) : Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        level.setBlock(pos.set(x, floor, z), surface, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Übergang: vom Bauplatz sanft zur ursprünglichen Geländehöhe. */
    private void blendColumn(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int z, int ground, int target, BlockState surface) {
        if (target < ground) {
            for (int y = target + 1; y <= ground + 24; y++) {
                if (!level.getBlockState(pos.set(x, y, z)).isAir()) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
            level.setBlock(pos.set(x, target, z), surface, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        } else if (target > ground) {
            for (int y = ground + 1; y < target; y++) {
                level.setBlock(pos.set(x, y, z), belowFor(surface), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            // Pflanzen über dem alten Boden fort, damit nichts im neuen Hang steckt
            for (int y = target + 1; y <= target + 3; y++) {
                BlockState old = level.getBlockState(pos.set(x, y, z));
                if (!old.isAir() && !old.is(BlockTags.LOGS) && !old.is(BlockTags.LEAVES)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
            level.setBlock(pos.set(x, target, z), surface, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** Oberste feste Bodenschicht (ohne Bäume, Pflanzen und Wasser). */
    private static int groundY(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int z, int floor) {
        int top = Math.min(level.getMaxY() - 1, floor + 48);
        int bottom = Math.max(level.getMinY() + 1, floor - 40);
        for (int y = top; y > bottom; y--) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (VillageBuilder.isSolidGround(state)) {
                return y;
            }
        }
        return floor - 1;
    }

    private static BlockState surfaceFor(BlockState top) {
        if (top.is(Blocks.SAND) || top.is(Blocks.RED_SAND) || top.is(Blocks.PODZOL) || top.is(Blocks.COARSE_DIRT) || top.is(Blocks.SNOW_BLOCK)
                || top.is(Blocks.MUD) || top.is(Blocks.MOSS_BLOCK)) {
            return top;
        }
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    private static BlockState belowFor(BlockState surface) {
        if (surface.is(Blocks.SAND) || surface.is(Blocks.RED_SAND)) {
            return Blocks.SANDSTONE.defaultBlockState();
        }
        return Blocks.DIRT.defaultBlockState();
    }

    private static double smooth(double t) {
        return t * t * (3.0 - 2.0 * t);
    }
}
