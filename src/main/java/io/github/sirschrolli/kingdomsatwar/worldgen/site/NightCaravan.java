package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Nachtkarawane (seit 2.0): ein Lager reisender Händler der Umbrer – vier Planwagen mit Hauben in Violett, Blau,
 * Schwarz und Weiß stehen im Viereck um ein Seelenfeuer, an dem ein Kessel dampft; dazwischen Zelte, Ballen und Fässer,
 * Laternen auf Stangen, und in einem Pferch die Mondhirsche, die die Wagen ziehen. Händler sitzen am Feuer, Wachen gehen um.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); das Feuer brennt bei (0, 0, 0).
 */
final class NightCaravan {
    static final BlockPos CHEST = new BlockPos(1, 2, -9);
    static final double PAD = 16.5;

    private NightCaravan() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.NIGHT_CARAVAN, "nachtkarawane", "Night Caravan", "Nachtkarawane", 3, Wonders.Ground.LAND, false,
                NightCaravan::plan, NightCaravan::build, origin -> piece(origin, Rotation.NONE, 0x5A31L),
                new double[][] {Wonders.view(-14, 9, 15, 0, 0, 0), Wonders.view(13, 6, -14, 0, 1, 0), Wonders.view(-2.5, 1.6, 3.5, 1, 0.5, -2),
                        Wonders.view(5, 2.6, -6, 2, 1.5, -9), Wonders.view(14, 2, 11, 9, 1, 8)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 11, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.NIGHT_CARAVAN, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 10, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Camp(b).build();
    }

    private static final class Camp {
        private final VillageBuilder b;
        private final Kit.Wood shadow = Kit.Wood.mod("shadow", Kit.darkOak());

        Camp(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            // der Boden des Lagers: wie die Gegend (fahler Sand in der Öde, sonst Schattengras)
            BlockState ground = this.b.get(0, -1, 0);
            BlockState surface = ground.is(ShadowBlocks.SHADOW_SAND.get()) ? ground : Kit.s(ShadowBlocks.SHADOW_GRASS.get());
            BlockState fill = ground.is(ShadowBlocks.SHADOW_SAND.get()) ? ground : Kit.s(ShadowBlocks.SHADOW_SOIL.get());
            Kit.pad(this.b, PAD, surface, fill, 8);
            this.fire();
            // vier Wagen im Viereck, jeder längs einer Seite, die Deichsel im Uhrzeigersinn
            this.wagon(0, -8, Direction.EAST, DyeColor.PURPLE, 0);
            this.wagon(8, 0, Direction.SOUTH, DyeColor.BLUE, 1);
            this.wagon(0, 8, Direction.WEST, DyeColor.BLACK, 2);
            this.wagon(-8, 0, Direction.NORTH, DyeColor.WHITE, 3);
            this.tent(-7, -7, DyeColor.PURPLE);
            this.tent(7, 7, DyeColor.GRAY);
            this.pen();
            this.goods();
            for (int[] p : new int[][] {{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) {
                this.pole(p[0], p[1]);
            }
            Kit.mob(this.b, ModEntities.UMBRER.get(), -2, 0, -1, Direction.EAST);
            Kit.mob(this.b, ModEntities.UMBRER.get(), 2, 0, 1, Direction.WEST);
            Kit.mob(this.b, ModEntities.UMBRER_GUARD.get(), -11, 0, 3, Direction.WEST);
            Kit.mob(this.b, ModEntities.UMBRER_GUARD.get(), 3, 0, 11, Direction.SOUTH);
        }

        /** Das Feuer in der Mitte: ein Seelenfeuer im Steinkreis, ein Kessel daneben, Baumstämme als Bänke. */
        private void fire() {
            Kit.campfire(this.b, 0, 0, 0, Blocks.SOUL_CAMPFIRE, true);
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
                this.b.set(d[0], -1, d[1], Kit.s(ShadowBlocks.COBBLED_SHADOW_STONE.base().get()));
            }
            this.b.set(1, 0, 1, Kit.s(Blocks.CAULDRON));
            for (int z = -1; z <= 1; z++) {
                this.b.set(-3, 0, z, this.shadow.log(Direction.Axis.Z));
                this.b.set(3, 0, z, this.shadow.log(Direction.Axis.Z));
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 0, -3, this.shadow.log(Direction.Axis.X));
            }
        }

        /**
         * Ein Planwagen bei (cx, cz), längs {@code along} (dorthin zeigt die Deichsel): Räder, ein Boden aus Brettern, Bordwände,
         * eine gewölbte Plane in der Farbe {@code color}; drinnen Fässer und Ballen, im ersten Wagen die Truhe.
         */
        private void wagon(int cx, int cz, Direction along, DyeColor color, int index) {
            Direction side = along.getClockWise();
            int ax = along.getStepX();
            int az = along.getStepZ();
            int sx = side.getStepX();
            int sz = side.getStepZ();
            for (int u = -2; u <= 2; u++) {
                for (int v = -1; v <= 1; v++) {
                    int x = cx + ax * u + sx * v;
                    int z = cz + az * u + sz * v;
                    // der Boden auf Höhe 1, darunter Achsen
                    this.b.set(x, 1, z, Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
                    this.b.set(x, 0, z, Math.abs(u) == 2 && v == 0 ? this.shadow.fence().defaultBlockState() : Kit.s(Blocks.AIR));
                    // Bordwände
                    if (Math.abs(v) == 1) {
                        this.b.set(x, 2, z, Math.abs(u) == 2 ? this.shadow.logY() : Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
                    } else if (u == -2) {
                        this.b.set(x, 2, z, Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
                    }
                    // die Plane: ein hoher Bogen über der Ladefläche (vorn offen)
                    if (u >= -1) {
                        for (int y = 3; y <= 4; y++) {
                            this.b.set(x, y, z, Math.abs(v) == 1 ? Kit.s(Blocks.WOOL.pick(color)) : Kit.s(Blocks.AIR));
                        }
                        if (v == 0) {
                            this.b.set(x, 5, z, Kit.s(Blocks.WOOL.pick(color)));
                        }
                    }
                }
                // die Räder: Falltüren, nach außen geklappt
                if (Math.abs(u) == 2) {
                    for (int v = -2; v <= 2; v += 4) {
                        int x = cx + ax * u + sx * v;
                        int z = cz + az * u + sz * v;
                        Direction out = v > 0 ? side : side.getOpposite();
                        this.b.set(x, 0, z, this.shadow.trapdoor().defaultBlockState().setValue(TrapDoorBlock.FACING, out)
                                .setValue(TrapDoorBlock.OPEN, true));
                    }
                }
            }
            // der Kutschbock vorn und die Deichsel
            int fx = cx + ax * 3;
            int fz = cz + az * 3;
            this.b.set(fx, 1, fz, VillageBuilder.stairs(this.shadow.stairs(), along.getOpposite(), Half.BOTTOM));
            this.b.set(fx + sx, 1, fz + sz, VillageBuilder.slab(ShadowBlocks.SHADOW_PLANKS.slab().get(), SlabType.BOTTOM));
            this.b.set(fx - sx, 1, fz - sz, VillageBuilder.slab(ShadowBlocks.SHADOW_PLANKS.slab().get(), SlabType.BOTTOM));
            this.b.set(fx + ax, 0, fz + az, this.shadow.fence().defaultBlockState());
            this.b.set(fx + ax * 2, 0, fz + az * 2, this.shadow.fence().defaultBlockState());
            // eine Laterne vorn unter der Plane
            this.b.set(cx + ax * 2, 4, cz + az * 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            // Ladung: Fässer und Ballen, im ersten Wagen die Truhe des Händlers
            int lx = cx - ax;
            int lz = cz - az;
            if (index == 0) {
                // ein Fass statt einer Truhe: unter der Plane ginge ein Truhendeckel nicht auf
                Kit.lootBarrel(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Kit.loot("night_caravan"));
            } else {
                Kit.barrel(this.b, lx, 2, lz, Direction.UP);
            }
            this.b.set(cx + ax, 2, cz + az, index % 2 == 0 ? Kit.s(Blocks.WOOL.pick(DyeColor.LIGHT_GRAY)) : Kit.s(Blocks.HAY_BLOCK));
            if (index == 2) {
                // in der Bordwand zum Lager hin (mitten auf der Ladefläche käme man vom Boden aus nicht heran)
                Kit.lootBarrel(this.b, cx + sx, 2, cz + sz, Kit.loot("night_caravan_goods"));
            }
        }

        /** Ein Zelt: ein Giebel aus Wolle, fünf breit, vorn (+z) offen, hinten geschlossen; drinnen ein Lager aus Teppichen. */
        private void tent(int cx, int cz, DyeColor color) {
            BlockState wool = Kit.s(Blocks.WOOL.pick(color));
            for (int z = cz - 1; z <= cz + 1; z++) {
                this.b.set(cx - 2, 0, z, wool);
                this.b.set(cx + 2, 0, z, wool);
                this.b.set(cx - 1, 1, z, wool);
                this.b.set(cx + 1, 1, z, wool);
                this.b.set(cx, 2, z, wool);
                boolean back = z == cz - 1;
                this.b.set(cx - 1, 0, z, back ? wool : Kit.s(Blocks.CARPET.pick(DyeColor.BROWN)));
                this.b.set(cx + 1, 0, z, back ? wool : Kit.s(Blocks.CARPET.pick(DyeColor.BROWN)));
                this.b.set(cx, 0, z, back ? wool : Kit.s(Blocks.AIR));
                this.b.set(cx, 1, z, back ? wool : Kit.s(Blocks.AIR));
            }
            // die Zeltstange vorn
            this.b.set(cx, 3, cz + 1, this.shadow.fence().defaultBlockState());
        }

        /** Der Pferch der Mondhirsche: ein Zaun aus Schattenholz mit Tor, Heu und Wasser. */
        private void pen() {
            int x0 = 7, x1 = 11, z0 = -12, z1 = -9;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    if (edge) {
                        this.b.set(x, 0, z, this.shadow.fence().defaultBlockState());
                    }
                }
            }
            this.b.set(x0 + 2, 0, z1, this.shadow.gate().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, Direction.SOUTH));
            this.b.set(x1 - 1, 0, z0 + 1, Kit.s(Blocks.HAY_BLOCK));
            this.b.set(x0 + 1, 0, z0 + 1, Kit.s(Blocks.WATER_CAULDRON));
            Kit.mob(this.b, ModEntities.MOON_STAG.get(), x0 + 2, 0, z0 + 2, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.MOON_STAG.get(), x0 + 3, 0, z0 + 2, Direction.WEST);     // (z0 + 3 wäre schon der Zaun)
        }

        /** Waren am Lager: Ballen, Fässer, Teppiche zum Ausbreiten. */
        private void goods() {
            for (int[] c : new int[][] {{-11, -3}, {-11, -4}, {-10, -4}, {11, 4}, {4, 11}, {-4, -11}}) {
                Kit.barrel(this.b, c[0], 0, c[1], Direction.UP);
            }
            for (int[] w : new int[][] {{-10, -3, 0}, {10, 4, 1}, {5, 11, 2}}) {
                DyeColor color = new DyeColor[] {DyeColor.PURPLE, DyeColor.CYAN, DyeColor.MAGENTA}[w[2]];
                this.b.set(w[0], 0, w[1], Kit.s(Blocks.WOOL.pick(color)));
            }
            // ein ausgebreiteter Teppich am Feuer mit Kissen
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, 0, 2, Kit.s(Blocks.CARPET.pick((x & 1) == 0 ? DyeColor.PURPLE : DyeColor.MAGENTA)));
            }
            this.b.set(-2, 0, 3, Kit.s(Blocks.CARPET.pick(DyeColor.BLUE)));
        }

        /** Eine Stange mit Mondlaterne. */
        private void pole(int x, int z) {
            this.b.set(x, 0, z, this.shadow.fence().defaultBlockState());
            this.b.set(x, 1, z, this.shadow.fence().defaultBlockState());
            this.b.set(x, 2, z, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
    }
}
