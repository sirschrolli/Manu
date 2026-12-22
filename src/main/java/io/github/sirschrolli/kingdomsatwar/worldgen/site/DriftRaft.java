package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.SeaWoods;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Treibgutfloß (seit 2.0): ein Floß aus zusammengebundenen Stämmen, das auf dem offenen Urmeer treibt – das Lager eines
 * Schiffbrüchigen. Seit 1.0 Beta 18 sieht man ihm an, woraus es gebaut ist: Ein geblähtes, gestreiftes Schiffssegel voller Flicken hängt an
 * zwei Rahen (das Wahrzeichen, weithin zu sehen), der halbe Rumpf eines Beiboots liegt kieloben als Dach über dem Schlafplatz, Stämme
 * und Planken sind mit Tauen auf Fässer gebunden. Vorn brennt ein Feuer auf Steinen neben dem Gestell mit trocknendem Fisch. Rundherum
 * schwimmt Treibgut: Stämme, Planken, ein abgebrochener Mast, Fässer, eine Kiste. Haie kreisen.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Block über dem Wasser (der Wasserspiegel liegt auf y = -1); der Bug zeigt nach vorn (+z).
 */
final class DriftRaft {
    static final BlockPos CHEST = new BlockPos(1, 0, -5);

    private DriftRaft() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.DRIFT_RAFT, "treibgutfloss", "Drift Raft", "Treibgutfloß", 3, Wonders.Ground.WATER, false,
                DriftRaft::plan, DriftRaft::build, origin -> piece(origin, Rotation.NONE, 0x8A61L),
                new double[][] {Wonders.view(-12, 7, 13, 0, 2, 0), Wonders.view(9, 4, -12, 0, 2, 0), Wonders.view(3.5, 1.8, 3.5, -0.5, 0.8, -4),
                        Wonders.view(5, -6, 8, 0, -1, 0), Wonders.view(0.5, 8, -15, 0, 2, 1)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos water = Kit.openWater(context, terrain, 12, 8);
        return water == null ? Optional.empty() : Kit.stub(piece(water, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.DRIFT_RAFT, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -14, -12, -14, 14, 16, 14));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Raft(b).build();
    }

    private static final class Raft {
        /** Wo der Mast steht. */
        private static final int MAST_Z = 1;
        private static final int RAH = 10;
        private static final int BAUM = 3;

        private final VillageBuilder b;
        private final Kit.Wood drift = Kit.Wood.sea(SeaWoods.KELP, Kit.spruce());
        private final Kit.Wood rumpf = Kit.darkOak();

        Raft(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.deck();
            this.mast();
            this.hull();
            this.camp();
            this.flotsam();
            Kit.mob(this.b, ModEntities.SHARK.get(), 9, -4, -4, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.SHARK.get(), -9, -5, 6, Direction.NORTH);
        }

        private BlockState log(Direction.Axis axis, int x, int z) {
            BlockState state = this.b.chance(x, 3, z, 0.3f) ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState() : Blocks.SPRUCE_LOG.defaultBlockState();
            return state.setValue(RotatedPillarBlock.AXIS, axis);
        }

        /** Das Floß: Stämme längs, verschieden lang, darunter Fässer; drei Querbalken stehen über, darauf liegen die Taue. */
        private void deck() {
            for (int x = -4; x <= 4; x++) {
                int vorn = 7 - (int) (this.b.noise(x, 301, 0) * 2.6f) - (Math.abs(x) == 4 ? 1 : 0);
                int hinten = -7 + (int) (this.b.noise(x, 302, 0) * 1.8f);
                for (int z = hinten; z <= vorn; z++) {
                    // in der Mitte ein Flicken aus den Decksplanken des Schiffs
                    boolean planken = x >= -2 && x <= 1 && z >= 2 && z <= 5 && this.b.noise(x, 303, z / 2) < 0.75f;
                    this.b.set(x, -1, z, planken ? Kit.s((x & 1) == 0 ? this.rumpf.planks() : Blocks.SPRUCE_PLANKS) : this.log(Direction.Axis.Z, x, 0));
                }
            }
            for (int z : new int[] {-6, 0, 6}) {
                for (int x = -5; x <= 5; x++) {
                    this.b.set(x, -1, z, this.log(Direction.Axis.X, 0, z));
                }
                // Taue um die Enden der Querbalken
                for (int s = -1; s <= 1; s += 2) {
                    if (z != 0) {
                        this.b.set(s * 4, 0, z, this.drift.fence().defaultBlockState());
                    }
                    Kit.barrel(this.b, s * 3, -2, z == 0 ? 2 : z, Direction.UP);
                    Kit.barrel(this.b, s * 2, -2, z == 0 ? 2 : z, Direction.UP);
                }
            }
        }

        /**
         * Der Mast mit zwei Rahen, dazwischen das geblähte Segel: breite Streifen in Weiß und verblichenem Rot, Flicken in fremden Farben, unten
         * ein Riss. Obenauf der Ausguck – ein halbes Fass – und ein Wimpel.
         */
        private void mast() {
            for (int y = 0; y <= RAH + 1; y++) {
                this.b.set(0, y, MAST_Z, Kit.s(Blocks.STRIPPED_SPRUCE_LOG));
            }
            // Keile am Fuß halten ihn
            this.b.set(-1, 0, MAST_Z, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.EAST, Half.BOTTOM));
            this.b.set(1, 0, MAST_Z, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.BOTTOM));
            this.b.set(0, 0, MAST_Z - 1, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.BOTTOM));
            for (int x = -5; x <= 5; x++) {
                if (x != 0) {
                    this.b.set(x, RAH, MAST_Z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                }
                if (Math.abs(x) <= 4) {
                    this.b.set(x, BAUM, MAST_Z + 1, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                }
            }
            this.b.set(0, BAUM, MAST_Z, Kit.s(Blocks.SPRUCE_LOG));
            this.b.set(0, RAH, MAST_Z, Kit.s(Blocks.SPRUCE_LOG));
            for (int y = BAUM + 1; y < RAH; y++) {
                for (int x = -4; x <= 4; x++) {
                    // zur Seite hin und oben und unten liegt es an, in der Mitte bläht der Wind es nach vorn
                    double hoch = Math.sin(Math.PI * (y - BAUM) / (RAH - BAUM));
                    double quer = Math.cos(Math.PI * x / 10.5);
                    int z = MAST_Z + 1 + (int) Math.round(2.3 * hoch * quer);
                    boolean riss = x == 4 && y <= BAUM + 2 || x == 3 && y == BAUM + 1 || x == -4 && y == BAUM + 1;
                    if (riss) {
                        continue;
                    }
                    this.b.set(x, y, z, this.tuch(x, y));
                    // wo die nächste Lage zurückspringt, schließt ein zweiter Block die Stufe
                    double unter = Math.sin(Math.PI * (y - 1 - BAUM) / (RAH - BAUM));
                    int zu = y - 1 == BAUM ? MAST_Z + 1 : MAST_Z + 1 + (int) Math.round(2.3 * unter * quer);
                    for (int k = Math.min(z, zu) + 1; k < Math.max(z, zu); k++) {
                        this.b.set(x, zu < z ? y : y - 1, k, this.tuch(x, y));
                    }
                }
            }
            // der Ausguck und der Wimpel
            for (Direction d : Direction.Plane.HORIZONTAL) {
                this.b.set(d.getStepX(), RAH + 2, MAST_Z + d.getStepZ(), Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, d).setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true));
            }
            this.b.set(0, RAH + 2, MAST_Z, Kit.s(Blocks.SPRUCE_FENCE));
            this.b.set(0, RAH + 3, MAST_Z, Kit.s(Blocks.SPRUCE_FENCE));
            this.b.set(0, RAH + 4, MAST_Z, Blocks.BANNER.pick(DyeColor.RED).defaultBlockState().setValue(BannerBlock.ROTATION, 2));
        }

        private BlockState tuch(int x, int y) {
            if (x >= 1 && x <= 2 && y >= 6 && y <= 7) {
                return Kit.s(Blocks.WOOL.pick(DyeColor.LIGHT_BLUE));
            }
            if (x >= -4 && x <= -3 && y == 5 || x == -2 && y == 8) {
                return Kit.s(Blocks.WOOL.pick(DyeColor.BROWN));
            }
            boolean rot = Math.floorMod(x + 1, 4) < 2;
            float n = Zier.fleck(this.b, x, y, 0, 2.2, 91);
            return Kit.s(rot ? n < 0.3f ? Blocks.WOOL.pick(DyeColor.PINK) : Blocks.WOOL.pick(DyeColor.RED) : n < 0.25f ? Blocks.WOOL.pick(DyeColor.LIGHT_GRAY)
                    : Blocks.WOOL.pick(DyeColor.WHITE));
        }

        /** Wie breit der umgedrehte Rumpf an dieser Stelle ist (halbe Breite; -1: kein Rumpf). */
        private static int halb(int z) {
            return z > -2 || z < -8 ? -1 : z >= -5 ? 3 : z == -6 ? 2 : z == -7 ? 1 : 0;
        }

        /**
         * Der halbe Rumpf des Beiboots, kieloben als Dach: vorn offen, nach hinten läuft er zum Bug zusammen; der Kiel steht oben über. Zwischen
         * den Planken klaffen Lücken, eine ist mit Segeltuch geflickt. Drinnen Bett, Truhe, Laterne.
         */
        private void hull() {
            for (int z = -8; z <= -2; z++) {
                int w = halb(z);
                for (int x = -w; x <= w; x++) {
                    int ax = Math.abs(x);
                    Direction innen = x < 0 ? Direction.EAST : Direction.WEST;
                    boolean streif = z != -2 && z != -5;
                    BlockState planke = Kit.s(streif ? this.rumpf.planks() : Blocks.SPRUCE_PLANKS);
                    if (w == 0) {
                        // der Bug: ein geschwungener Steven
                        this.b.set(0, -1, z, this.rumpf.log(Direction.Axis.Z));
                        for (int y = 0; y <= 3; y++) {
                            this.b.set(0, y, z, this.rumpf.logY());
                        }
                        this.b.set(0, 4, z, VillageBuilder.stairs(this.rumpf.stairs(), Direction.SOUTH, Half.BOTTOM));
                        continue;
                    }
                    if (ax == w) {
                        this.b.set(x, 0, z, planke);
                        boolean luecke = z == -4 && x > 0;
                        this.b.set(x, 1, z, luecke ? Kit.s(Blocks.WOOL.pick(DyeColor.WHITE)) : Kit.s(w == 3 ? Blocks.STRIPPED_SPRUCE_WOOD : this.rumpf.planks()));
                        this.b.set(x, 2, z, VillageBuilder.stairs(this.rumpf.stairs(), innen, Half.BOTTOM));
                    } else if (ax == w - 1) {
                        if (z == -7) {
                            this.b.set(x, 2, z, planke);
                        }
                        this.b.set(x, 3, z, w == 1 ? this.rumpf.log(Direction.Axis.Z) : VillageBuilder.stairs(this.rumpf.stairs(), innen, Half.BOTTOM));
                    } else {
                        this.b.set(x, 3, z, ax == 0 ? this.rumpf.log(Direction.Axis.Z) : planke);
                    }
                }
                if (z >= -7) {
                    this.b.set(0, 4, z, this.rumpf.log(Direction.Axis.Z));
                }
            }
            // die hintere Hälfte schließt das Dach über dem schmaler werdenden Bug
            for (int x = -1; x <= 1; x++) {
                for (int y = 0; y <= 2; y++) {
                    if (this.b.get(x, y, -7).isAir()) {
                        this.b.set(x, y, -7, Kit.s(this.rumpf.planks()));
                    }
                }
            }
            this.b.set(0, 4, -1, VillageBuilder.stairs(this.rumpf.stairs(), Direction.NORTH, Half.TOP));
            this.b.bed(-1, 0, -4, Blocks.BED.pick(DyeColor.BROWN), Direction.NORTH);
            this.b.set(-1, 0, -3, Kit.s(Blocks.CARPET.pick(DyeColor.LIGHT_BLUE)));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("drift_raft"));
            this.b.set(2, 0, -4, this.drift.slab(SlabType.TOP));
            Kit.candles(this.b, 2, 1, -4, Blocks.CANDLE, 2, true);
            this.b.set(0, 2, -3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        /** Das Feuer auf Steinen am Bug, das Gestell mit trocknendem Fisch, Fässer und ein Beet in der Kiste, Laternen an beiden Enden. */
        private void camp() {
            for (int x = 1; x <= 3; x++) {
                for (int z = 4; z <= 6; z++) {
                    this.b.set(x, -1, z, Kit.s(this.b.chance(x, 311, z, 0.4f) ? Blocks.ANDESITE : Blocks.COBBLESTONE));
                }
            }
            Kit.campfire(this.b, 2, 0, 5, Blocks.CAMPFIRE, true);
            this.b.set(2, 0, 7, this.drift.stair(Direction.SOUTH, Half.BOTTOM));
            // das Gestell: zwei Pfosten, eine Stange, daran Klappen als Fische
            for (int z : new int[] {3, 6}) {
                for (int y = 0; y <= 1; y++) {
                    this.b.set(-3, y, z, Kit.s(Blocks.SPRUCE_FENCE));
                }
                this.b.set(-3, 2, z, Kit.s(Blocks.SPRUCE_LOG));
            }
            for (int z = 4; z <= 5; z++) {
                this.b.set(-3, 2, z, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                this.b.set(-3, 1, z, z == 4 ? Kit.s(Blocks.DRIED_KELP_BLOCK) : Blocks.BIRCH_TRAPDOOR.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.WEST).setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true));
            }
            Kit.barrel(this.b, 4, 0, -2, Direction.UP);
            Kit.barrel(this.b, 4, 0, -1, Direction.UP);
            Kit.barrel(this.b, 4, 1, -1, Direction.WEST);
            Kit.barrel(this.b, -4, 0, -1, Direction.EAST);
            this.b.set(-4, 0, 1, Kit.s(Blocks.COMPOSTER));
            this.b.set(4, 0, 2, Kit.s(Blocks.MOSS_BLOCK));
            this.b.set(4, 1, 2, Kit.s(Blocks.FERN));
            this.b.set(4, 0, 3, Kit.s(Blocks.CRAFTING_TABLE));
            for (int s = -1; s <= 1; s += 2) {
                this.b.set(s * 4, 1, 6 * s, this.drift.fence().defaultBlockState());
                this.b.set(s * 4, 2, 6 * s, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            // das Steuerruder: ein langer Riemen am Heck
            this.b.set(4, 0, -5, Kit.s(Blocks.SPRUCE_FENCE));
            this.b.set(4, 1, -7, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            this.b.set(4, 1, -6, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            this.b.set(4, 0, -8, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            this.b.set(4, 0, -7, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            this.b.set(4, -1, -9, Kit.s(Blocks.SPRUCE_PLANKS));
            this.b.set(4, -1, -8, Kit.s(Blocks.SPRUCE_PLANKS));
            this.b.set(4, -2, -9, Kit.s(Blocks.SPRUCE_PLANKS));
        }

        /** Treibgut ringsum: Stämme, Planken vom Schiff, ein abgebrochener Mast mit einem Fetzen Segel, Fässer, eine Kiste mit Beute. */
        private void flotsam() {
            int[][] logs = {{-9, 1, 1}, {-9, 2, 1}, {-9, 3, 1}, {8, 8, 0}, {9, 8, 0}, {6, -10, 1}};
            for (int[] l : logs) {
                this.b.set(l[0], -1, l[1], this.log(l[2] == 1 ? Direction.Axis.Z : Direction.Axis.X, l[0], l[1]));
            }
            // der Mast liegt schräg im Wasser, das Tuch treibt daneben
            Zier.ast(this.b, 8, -1, -6, 12, 1, -1, 0.5, 0.5, Zier.rein(Blocks.STRIPPED_DARK_OAK_WOOD));
            for (int[] t : new int[][] {{9, -7}, {10, -7}, {10, -6}, {11, -6}, {11, -5}, {12, -4}, {12, -5}, {10, -8}}) {
                this.b.set(t[0], -1, t[1], Kit.s(Blocks.WOOL.pick((t[0] & 1) == 0 ? DyeColor.RED : DyeColor.WHITE)));
            }
            // Planken und eine Luke
            for (int[] p : new int[][] {{-7, -8}, {-6, -8}, {-8, -7}, {-7, -7}, {7, 11}, {8, 11}, {-10, 9}, {-11, 9}, {-11, 10}}) {
                this.b.set(p[0], -1, p[1], VillageBuilder.slab((p[0] + p[1] & 1) == 0 ? Blocks.DARK_OAK_SLAB : Blocks.SPRUCE_SLAB, SlabType.TOP)
                        .setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true));
            }
            this.b.set(-6, -1, -11, Kit.s(Blocks.BARREL));
            this.b.set(10, -1, 3, Kit.s(Blocks.BARREL));
            this.b.set(-3, -1, 11, Kit.s(Blocks.BARREL));
            Kit.lootBarrel(this.b, -10, -1, -3, Kit.loot("drift_raft_crate"));
        }
    }
}
