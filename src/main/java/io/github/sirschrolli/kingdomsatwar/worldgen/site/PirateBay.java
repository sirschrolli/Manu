package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Piratenbucht (seit 3.1.3): ein Schlupfwinkel an einem flachen Strand. Ein Bohlenweg auf Pfählen zieht am Ufer entlang, von ihm
 * führt ein Steg mit Laternen hinaus aufs Wasser, an dem eine Schaluppe festgemacht ist. Am Bohlenweg stehen die Schenke (Theke,
 * Fässer voller Rum, Tische), das Haus des Kapitäns (Koje, Kartentisch, die Truhe mit der Beute) und die Unterkunft der Mannschaft;
 * am Ende ein hoher Ausguck mit Glocke, einer Kanone und der Piratenflagge. Dazwischen Palmen, Fässer, ein Lagerfeuer. Hier hausen
 * Piraten mit ihrem Kapitän – und nachts kommen immer wieder welche dazu.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Block über dem Wasser (der Wasserspiegel liegt bei y = −1, der Bohlenweg und die
 * Fußböden bei y = 0); das Meer liegt vorn (+z), das Land hinten (−z); der Steg beginnt bei (0, 0, 0).
 */
final class PirateBay {
    /** Der Bohlenweg: x von −WALK bis WALK, z von −4 bis −1. */
    static final int WALK = 16;
    /** Der Steg reicht bis hierher, sein Kopf ist breiter. */
    static final int PIER = 16;
    /** Die Häuser: x0, z0, x1, z1 (z1 ist die Vorderwand mit der Tür, zum Bohlenweg hin). */
    static final int[] TAVERN = {-15, -12, -6, -5};
    static final int[] CAPTAIN_HOUSE = {6, -11, 13, -5};
    static final int[] BUNKS = {-3, -10, 3, -5};
    /** Der Ausguck am Ostende. */
    static final int TOWER_X = 16;
    static final int TOWER_Z = -3;
    static final int TOWER_TOP = 8;
    /** Die Schaluppe: ihre Mittellinie (x) – sie liegt längsseits am Steg. */
    static final int SLOOP_X = 4;
    static final BlockPos CAPTAIN = new BlockPos(10, 1, -8);
    static final BlockPos TAVERN_CHEST = new BlockPos(-10, 1, -11);
    static final BlockPos CAPTAIN_CHEST = new BlockPos(12, 1, -8);
    /** Die Piraten: hinter der Theke und davor in der Schenke, auf dem Steg, auf der Schaluppe, im Ausguck, in der Unterkunft. */
    static final int[][] CREW = {{-12, 1, -10}, {-13, 1, -8}, {0, 1, 9}, {SLOOP_X, 1, 9}, {TOWER_X + 1, TOWER_TOP + 1, TOWER_Z},
            {-1, 1, -8}};

    private PirateBay() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int sea = terrain.seaLevel();
        int start = Math.floorMod((int) (seed >>> 7), 4);
        for (int k = 0; k < 4; k++) {
            Rotation rotation = Rotation.values()[(start + k) % 4];
            BlockPos origin = new BlockPos(x, sea, z);
            if (fits(terrain, origin, rotation, sea) && terrain.valid(x, sea, z)) {
                return Kit.stub(piece(origin, rotation, seed));
            }
        }
        return Optional.empty();
    }

    /** Vorn genug Wasser für Steg und Schaluppe, am Steg flacher Strand oder Flachwasser, hinten flaches Land (keine Klippe). */
    static boolean fits(SiteTerrain terrain, BlockPos origin, Rotation rotation, int sea) {
        for (int[] p : new int[][] {{-4, 15}, {0, 18}, {SLOOP_X, 14}, {SLOOP_X, 7}}) {
            BlockPos q = origin.offset(new BlockPos(p[0], 0, p[1]).rotate(rotation));
            if (terrain.waterDepth(q.getX(), q.getZ()) < 3) {
                return false;
            }
        }
        BlockPos shore = origin.offset(new BlockPos(0, 0, -1).rotate(rotation));
        if (terrain.ground(shore.getX(), shore.getZ()) > sea + 1) {
            return false;
        }
        for (int[] p : new int[][] {{-12, -9}, {-3, -8}, {10, -8}, {TOWER_X, -4}, {0, -13}}) {
            BlockPos q = origin.offset(new BlockPos(p[0], 0, p[1]).rotate(rotation));
            int ground = terrain.ground(q.getX(), q.getZ());
            if (terrain.water(q.getX(), q.getZ()) || ground < sea - 1 || ground > sea + 4) {
                return false;
            }
        }
        return true;
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.PIRATE_BAY, 0, origin, rotation, seed, new int[0], box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        return SitePiece.box(origin, rotation, -22, -16, -20, 22, 18, 22);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Builder(b).build();
    }

    private static final class Builder {
        private final VillageBuilder b;
        private final Kit.Wood spruce = Kit.spruce();

        Builder(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.clear();
            this.boardwalk();
            this.pier();
            this.sloop();
            this.tavern();
            this.captainHouse();
            this.bunks();
            this.tower();
            this.beach();
            Kit.mob(this.b, ModEntities.PIRATE_CAPTAIN.get(), CAPTAIN.getX(), CAPTAIN.getY(), CAPTAIN.getZ(), Direction.SOUTH);
            for (int[] p : CREW) {
                Kit.mob(this.b, ModEntities.PIRATE.get(), p[0], p[1], p[2], Direction.SOUTH);
            }
        }

        private static BlockState log(Block log, Direction.Axis axis) {
            return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        }

        /** Bäume und Gestrüpp weg; wo Häuser und Bohlenweg stehen, das Gelände bis auf den Fußboden abtragen. */
        private void clear() {
            for (int x = -WALK - 4; x <= WALK + 4; x++) {
                for (int z = -16; z <= PIER + 3; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    boolean built = z >= -4 && z <= -1 && Math.abs(x) <= WALK || inside(TAVERN, x, z, 1) || inside(CAPTAIN_HOUSE, x, z, 1)
                            || inside(BUNKS, x, z, 1) || Math.abs(x - TOWER_X) <= 2 && Math.abs(z - TOWER_Z) <= 2;
                    for (int y = 0; y <= 14; y++) {
                        BlockState old = this.b.get(x, y, z);
                        if (old.isAir()) {
                            continue;
                        }
                        boolean plant = old.is(BlockTags.LOGS) || old.is(BlockTags.LEAVES) || old.canBeReplaced() && old.getFluidState().isEmpty();
                        if (plant || built && old.getFluidState().isEmpty()) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }

        private static boolean inside(int[] house, int x, int z, int margin) {
            return x >= house[0] - margin && x <= house[2] + margin && z >= house[1] - margin && z <= house[3] + margin;
        }

        /** Ein Pfahl aus Fichtenstamm von y = −1 hinab bis zum Grund (unter Wasser wie an Land). */
        private void post(int x, int z) {
            for (int y = -1; y > -14; y--) {
                BlockState old = this.b.get(x, y, z);
                if (y < -1 && VillageBuilder.isSolidGround(old) && !old.is(BlockTags.LOGS)) {
                    break;
                }
                this.b.set(x, y, z, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
            }
        }

        /** Ein Fußboden aus Brettern bei y = 0; darunter, wo Wasser oder Luft ist, nichts (die Pfähle tragen). */
        private void floor(int x0, int z0, int x1, int z1, BlockState planks) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    this.b.set(x, 0, z, planks);
                }
            }
        }

        /** Der Bohlenweg am Ufer: Bretter quer, vorn ein Balken, alle vier Blöcke ein Pfahl; Poller und Fässer an der Kante. */
        private void boardwalk() {
            this.floor(-WALK, -4, WALK, -1, Kit.s(Blocks.SPRUCE_PLANKS));
            for (int x = -WALK; x <= WALK; x++) {
                this.b.set(x, 0, -1, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
            }
            for (int x = -WALK; x <= WALK; x += 4) {
                this.post(x, -1);
                this.post(x, -4);
            }
            for (int x : new int[] {-13, -5, 5, 13}) {
                this.b.set(x, 1, -1, Kit.s(Blocks.SPRUCE_FENCE));
            }
            Kit.barrel(this.b, -4, 1, -2, Direction.SOUTH);
            Kit.barrel(this.b, -4, 1, -3, Direction.UP);
            Kit.barrel(this.b, -4, 2, -3, Direction.UP);
            Kit.barrel(this.b, 4, 1, -3, Direction.EAST);
            // eine Kanone an der Kante, aufs Meer gerichtet
            this.b.set(-8, 1, -1, log(Blocks.POLISHED_BASALT, Direction.Axis.Z));
            this.b.set(-8, 1, -2, log(Blocks.POLISHED_BASALT, Direction.Axis.Z));
            this.b.set(-8, 1, -3, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
            this.b.set(-9, 1, -2, Kit.s(Blocks.COAL_BLOCK));
        }

        /** Der Steg: drei Bretter breit hinaus aufs Wasser, vorn ein breiter Kopf; Pfähle, Poller, Laternen an den Ecken. */
        private void pier() {
            this.floor(-1, 0, 1, PIER, Kit.s(Blocks.SPRUCE_PLANKS));
            this.floor(-6, PIER - 2, 1, PIER, Kit.s(Blocks.SPRUCE_PLANKS));
            for (int z = 0; z <= PIER; z++) {
                this.b.set(-1, 0, z, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
                this.b.set(1, 0, z, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
            }
            for (int z = 2; z <= PIER; z += 4) {
                this.post(-1, z);
                this.post(1, z);
            }
            // der Kopf des Stegs ragt nach Westen (östlich liegt die Schaluppe längsseits), Laternen an seinen Ecken
            for (int x : new int[] {-6, 1}) {
                this.post(x, PIER);
                this.post(x, PIER - 2);
                this.b.set(x, 1, PIER, Kit.s(Blocks.SPRUCE_FENCE));
                this.b.set(x, 2, PIER, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            // Poller, an denen die Schaluppe festgemacht ist, und eine Laterne am Anfang
            for (int z : new int[] {6, 12}) {
                this.b.set(1, 1, z, Kit.s(Blocks.SPRUCE_FENCE));
            }
            this.b.set(-1, 1, 4, Kit.s(Blocks.SPRUCE_FENCE));
            this.b.set(-1, 2, 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }

        /**
         * Die Schaluppe am Steg: ein kleiner Rumpf aus Schwarzeiche, ein Mast mit einem geflickten weißen Gaffelsegel längs des Schiffs,
         * am Heck die Pinne, an Deck Fässer und eine Luke.
         */
        private void sloop() {
            int cx = SLOOP_X;
            int z0 = 3;
            int z1 = 15;
            for (int z = z0; z <= z1; z++) {
                int hw = z == z0 || z >= z1 - 1 ? 1 : 2;
                if (z == z1) {
                    hw = 0;
                }
                for (int dx = -hw; dx <= hw; dx++) {
                    int x = cx + dx;
                    boolean side = Math.abs(dx) == hw || z == z0;
                    int bottom = -3 + Math.abs(dx) + (z >= z1 - 2 ? 1 : 0);
                    for (int y = bottom; y <= 0; y++) {
                        BlockState state = y == 0 ? (side ? Kit.s(Blocks.DARK_OAK_PLANKS) : Kit.s(Blocks.SPRUCE_PLANKS))
                                : y == bottom || side ? (y == -1 ? Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD) : Kit.s(Blocks.DARK_OAK_PLANKS))
                                : Kit.s(Blocks.SPRUCE_PLANKS);
                        this.b.set(x, y, z, state);
                    }
                    if (side) {
                        this.b.set(x, 1, z, Kit.s(Blocks.DARK_OAK_FENCE));
                    }
                }
            }
            // der Bugspriet (eine dünne Stange), der Mast mit Baum und Gaffel, das helle, geflickte Segel längs des Schiffs
            this.b.set(cx, 1, z1 + 1, Kit.s(Blocks.SPRUCE_FENCE));
            this.b.set(cx, 1, z1 + 2, Kit.s(Blocks.SPRUCE_FENCE));
            int mast = 11;
            for (int y = 1; y <= 11; y++) {
                this.b.set(cx, y, mast, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
            }
            this.b.set(cx, 12, mast, Kit.s(Blocks.SPRUCE_FENCE));
            for (int z = z0 + 2; z < mast; z++) {
                this.b.set(cx, 3, z, Kit.s(Blocks.SPRUCE_FENCE));
            }
            for (int z = mast - 3; z < mast; z++) {
                this.b.set(cx, 9, z, Kit.s(Blocks.SPRUCE_FENCE));
            }
            for (int z = z0 + 3; z < mast; z++) {
                int top = z >= mast - 3 ? 8 : 8 - (mast - 3 - z);
                for (int y = 4; y <= top; y++) {
                    boolean patch = this.b.chance(cx * 3 + z, y, z, 0.12f);
                    this.b.set(cx, y, z, Kit.s(Blocks.WOOL.pick(patch ? DyeColor.LIGHT_GRAY : DyeColor.WHITE)));
                }
            }
            // die Pinne am Heck, Fässer und eine Luke an Deck
            this.b.set(cx, 1, z0, Kit.s(Blocks.SPRUCE_FENCE));
            Kit.barrel(this.b, cx - 1, 1, 12, Direction.UP);
            Kit.barrel(this.b, cx + 1, 1, 12, Direction.UP);
            this.b.set(cx, 0, 7, Blocks.SPRUCE_TRAPDOOR.defaultBlockState());
        }

        /**
         * Ein Haus am Bohlenweg: Fußboden bei y = 0 (auf Pfählen), Wände aus Fichtenbrettern mit Eckbalken, Fenster, die Tür vorn in der
         * Mitte (oder bei {@code door}), ein Satteldach aus Schwarzeiche. Gibt die Höhe der Traufe zurück.
         */
        private int house(int[] h, int door, int height) {
            int x0 = h[0];
            int z0 = h[1];
            int x1 = h[2];
            int z1 = h[3];
            BlockState planks = Kit.s(Blocks.SPRUCE_PLANKS);
            this.floor(x0, z0, x1, z1, Kit.s(Blocks.SPRUCE_PLANKS));
            for (int x : new int[] {x0, x1}) {
                for (int z : new int[] {z0, z1}) {
                    this.post(x, z);
                }
            }
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    for (int y = 1; y <= height; y++) {
                        BlockState state = Blocks.AIR.defaultBlockState();
                        if (edgeX && edgeZ) {
                            state = log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y);
                        } else if (edgeX || edgeZ) {
                            state = y == height ? log(Blocks.STRIPPED_DARK_OAK_LOG, edgeZ ? Direction.Axis.X : Direction.Axis.Z) : planks;
                            boolean window = y == 2 && (edgeZ ? (x - x0) % 3 == 1 && x != door : (z - z0) % 3 == 1);
                            if (window) {
                                state = Kit.s(Blocks.GLASS_PANE);
                            }
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            this.b.door(door, 1, z1, Blocks.SPRUCE_DOOR, Direction.SOUTH);
            this.b.gableAlongX(x0, x1, z0, z1, height, Blocks.DARK_OAK_STAIRS, Kit.s(Blocks.DARK_OAK_PLANKS),
                    VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM), planks);
            // neben der Tür zwei Laternen auf Pfosten
            for (int x : new int[] {door - 1, door + 1}) {
                this.b.set(x, 1, z1 + 1, Kit.s(Blocks.SPRUCE_FENCE));
                this.b.set(x, 2, z1 + 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            return height;
        }

        /**
         * Die Schenke: hinten die Theke vor den Rumfässern, an der Wand darüber die Flagge der Mannschaft; vorn Fässer als Tische mit
         * brennenden Kerzen und Stühlen, Laternen von der Decke, die Truhe.
         */
        private void tavern() {
            int[] h = TAVERN;
            int top = this.house(h, -10, 4);
            for (int x = h[0] + 1; x <= h[0] + 5; x++) {
                this.b.set(x, 1, -9, log(Blocks.STRIPPED_SPRUCE_WOOD, Direction.Axis.Y));
                this.b.set(x, 2, -9, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            }
            for (int x = h[0] + 1; x <= h[0] + 4; x++) {
                Kit.barrel(this.b, x, 1, h[1] + 1, Direction.SOUTH);
                if (x % 2 == 0) {
                    Kit.barrel(this.b, x, 2, h[1] + 1, Direction.SOUTH);
                }
            }
            this.jollyRoger(h[0] + 2, 3, h[1] + 1, Blocks.WALL_BANNER.pick(DyeColor.BLACK).defaultBlockState()
                    .setValue(WallBannerBlock.FACING, Direction.SOUTH));
            Kit.chest(this.b, TAVERN_CHEST.getX(), TAVERN_CHEST.getY(), TAVERN_CHEST.getZ(), Direction.SOUTH, ModLootTables.SITE_PIRATE_BAY);
            for (int[] t : new int[][] {{-12, -7}, {-8, -7}}) {
                Kit.barrel(this.b, t[0], 1, t[1], Direction.UP);
                Kit.candles(this.b, t[0], 2, t[1], Blocks.CANDLE, t[0] == -12 ? 3 : 2, true);
                Kit.chair(this.b, t[0] - 1, 1, t[1], this.spruce, Direction.EAST);
                Kit.chair(this.b, t[0] + 1, 1, t[1], this.spruce, Direction.WEST);
            }
            this.b.hangingLantern(-11, top, -8, Blocks.LANTERN);
            this.b.hangingLantern(-8, top, -7, Blocks.LANTERN);
        }

        /** Das Haus des Kapitäns: roter Teppich, Koje, Kartentisch, zwei Regale, die Truhe mit der Beute, eine Laterne. */
        private void captainHouse() {
            int[] h = CAPTAIN_HOUSE;
            int top = this.house(h, 9, 4);
            for (int x = h[0] + 2; x <= h[2] - 2; x++) {
                for (int z = h[1] + 2; z <= h[3] - 2; z++) {
                    this.b.set(x, 1, z, Kit.s(Blocks.CARPET.pick(DyeColor.RED)));
                }
            }
            this.b.bed(h[0] + 1, 1, h[1] + 2, Blocks.BED.pick(DyeColor.RED), Direction.NORTH);
            this.b.set(h[0] + 1, 1, h[3] - 1, Kit.s(Blocks.CARTOGRAPHY_TABLE));
            this.b.set(h[2] - 1, 1, h[1] + 1, Kit.s(Blocks.BOOKSHELF));
            this.b.set(h[2] - 1, 2, h[1] + 1, Kit.s(Blocks.BOOKSHELF));
            Kit.chest(this.b, CAPTAIN_CHEST.getX(), CAPTAIN_CHEST.getY(), CAPTAIN_CHEST.getZ(), Direction.WEST, ModLootTables.SITE_PIRATE_BAY_CAPTAIN);
            Kit.barrel(this.b, h[2] - 1, 1, h[3] - 1, Direction.UP);
            this.b.hangingLantern(10, top, -8, Blocks.LANTERN);
        }

        /** Die Unterkunft der Mannschaft: drei Kojen, Fässer, eine Werkbank. */
        private void bunks() {
            int[] h = BUNKS;
            int top = this.house(h, 0, 3);
            for (int x : new int[] {-2, 0, 2}) {
                this.b.bed(x, 1, h[1] + 2, Blocks.BED.pick(DyeColor.WHITE), Direction.NORTH);
            }
            Kit.barrel(this.b, 2, 1, h[3] - 1, Direction.UP);
            Kit.barrel(this.b, -2, 1, h[3] - 1, Direction.UP);
            this.b.set(1, 1, h[1] + 1, Kit.s(Blocks.CRAFTING_TABLE));
            this.b.hangingLantern(0, top, -8, Blocks.LANTERN);
        }

        /**
         * Der Ausguck am Ende des Bohlenwegs: vier hohe Pfosten, hinten eine Bretterwand mit der Leiter, oben eine Plattform mit Geländer,
         * Glocke, einer Kanone zum Meer und der Piratenflagge an einer Stange.
         */
        private void tower() {
            int cx = TOWER_X;
            int cz = TOWER_Z;
            for (int dx : new int[] {-1, 1}) {
                for (int dz : new int[] {-1, 1}) {
                    this.post(cx + dx, cz + dz);
                    for (int y = 0; y <= TOWER_TOP; y++) {
                        this.b.set(cx + dx, y, cz + dz, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
                    }
                }
            }
            for (int y = 1; y < TOWER_TOP; y++) {
                this.b.set(cx, y, cz - 1, Kit.s(Blocks.SPRUCE_PLANKS));
            }
            this.b.ladder(cx, 1, TOWER_TOP, cz, Direction.SOUTH);
            // Querstreben
            for (int y : new int[] {3, 6}) {
                this.b.set(cx, y, cz + 1, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
            }
            // die Plattform mit Geländer (das Loch für die Leiter bleibt offen, die Pfosten gehen durch)
            for (int x = cx - 2; x <= cx + 2; x++) {
                for (int z = cz - 2; z <= cz + 2; z++) {
                    boolean hole = x == cx && z == cz;
                    boolean post = Math.abs(x - cx) == 1 && Math.abs(z - cz) == 1;
                    if (hole || post) {
                        continue;
                    }
                    this.b.set(x, TOWER_TOP, z, Kit.s(Blocks.SPRUCE_PLANKS));
                    if (Math.abs(x - cx) == 2 || Math.abs(z - cz) == 2) {
                        this.b.set(x, TOWER_TOP + 1, z, Kit.s(Blocks.SPRUCE_FENCE));
                    }
                }
            }
            for (int dx : new int[] {-1, 1}) {
                for (int dz : new int[] {-1, 1}) {
                    this.b.set(cx + dx, TOWER_TOP + 1, cz + dz, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
                }
            }
            // die Kanone schaut aufs Meer; die Glocke hängt unter einem kurzen Arm am hinteren Pfosten; die Flagge an der Stange
            this.b.set(cx, TOWER_TOP + 1, cz + 2, log(Blocks.POLISHED_BASALT, Direction.Axis.Z));
            this.b.set(cx, TOWER_TOP + 1, cz + 1, log(Blocks.POLISHED_BASALT, Direction.Axis.Z));
            this.b.set(cx - 1, TOWER_TOP + 2, cz - 1, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
            this.b.set(cx - 1, TOWER_TOP + 3, cz - 1, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            this.b.set(cx - 2, TOWER_TOP + 3, cz - 1, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            this.b.set(cx - 2, TOWER_TOP + 2, cz - 1, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                    .setValue(BellBlock.FACING, Direction.SOUTH));
            for (int y = TOWER_TOP + 2; y <= TOWER_TOP + 4; y++) {
                this.b.set(cx + 1, y, cz - 1, Kit.s(Blocks.SPRUCE_FENCE));
            }
            this.jollyRoger(cx + 1, TOWER_TOP + 5, cz - 1, Blocks.BANNER.pick(DyeColor.BLACK).defaultBlockState().setValue(BannerBlock.ROTATION, 4));
        }

        /** Die Piratenflagge: ein schwarzes Banner (stehend oder an der Wand) mit weißem Totenkopf. */
        private void jollyRoger(int x, int y, int z, BlockState state) {
            this.b.set(x, y, z, state);
            BlockPos pos = this.b.world(x, y, z);
            if (this.b.inside(pos) && this.b.level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
                var patterns = this.b.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
                ItemStack stack = new ItemStack(Items.BANNER.pick(DyeColor.BLACK));
                stack.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
                        .add(patterns.getOrThrow(BannerPatterns.SKULL), DyeColor.WHITE).build());
                banner.applyComponentsFromItemStack(stack);
                banner.setChanged();
            }
        }

        /** Am Strand: drei Palmen (keine Krone über einem Dach), ein Lagerfeuer mit Sitzen aus Stämmen. */
        private void beach() {
            this.palm(-19, -8, Direction.SOUTH, 7);
            this.palm(19, -9, Direction.WEST, 6);
            this.palm(-4, -14, Direction.NORTH, 6);
            int fx = 4;
            int fz = -13;
            int ground = Kit.groundAt(this.b, fx, fz, 6);
            if (ground != Integer.MIN_VALUE && ground >= 0) {
                Kit.campfire(this.b, fx, ground, fz, Blocks.CAMPFIRE, true);
                this.b.set(fx - 2, ground, fz, log(Blocks.SPRUCE_LOG, Direction.Axis.Z));
                this.b.set(fx + 2, ground, fz, log(Blocks.SPRUCE_LOG, Direction.Axis.Z));
            }
        }

        /** Eine Palme auf dem Gelände bei (cx, cz) – nur auf festem Boden über dem Wasser. */
        private void palm(int cx, int cz, Direction lean, int height) {
            int base = Kit.groundAt(this.b, cx, cz, 8);
            if (base != Integer.MIN_VALUE && base >= 0) {
                Kit.palm(this.b, cx, base, cz, lean, height);
            }
        }
    }
}
