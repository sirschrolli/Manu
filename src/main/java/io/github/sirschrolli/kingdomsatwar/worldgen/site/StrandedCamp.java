package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Gestrandete Lager (seit 2.0): auf einem Rest einer fremden Welt, der durch die Leere treibt, haben Abenteurer aus der
 * Oberwelt ihr Lager aufgeschlagen, nachdem ihr Portal zerbrach. Zwei Zelte, ein Unterstand mit Bett, ein Lagerfeuer mit
 * Baumstämmen, ein kleines Feld, das sie zu bestellen versuchten, ein Signalmast – und auf dem Boden, in weißer Wolle, ein
 * großes SOS. Daneben die Trümmer des Portals und zwei Gräber. Wer die Truhen findet, findet auch Feuerzeug und Obsidian.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); das Lagerfeuer brennt bei (0, 0, 0).
 */
final class StrandedCamp {
    static final BlockPos CHEST = new BlockPos(-6, 0, -3);
    static final double PAD = 12.5;

    private StrandedCamp() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.STRANDED_CAMP, "gestrandetes_lager", "Stranded Camp", "Gestrandetes Lager", 3, Wonders.Ground.LAND, false,
                StrandedCamp::plan, StrandedCamp::build, origin -> piece(origin, Rotation.NONE, 0x6A61L),
                new double[][] {Wonders.view(-4, 22, 12, 0, 0, -3), Wonders.view(12, 5, 12, 2, 1, 2), Wonders.view(-2.5, 1.6, 2.5, 1, 0.5, -1),
                        Wonders.view(4, 2.5, 1, 8, 2, 6), Wonders.view(-11, 3, 8, -6, 1, 4)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 10, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.STRANDED_CAMP, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 12, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Camp(b).build();
    }

    private static final class Camp {
        private final VillageBuilder b;
        private final Kit.Wood oak = Kit.oak();

        Camp(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            BlockState ground = this.b.get(0, -1, 0);
            BlockState surface = ground.isAir() || !VillageBuilder.isSolidGround(ground) ? Kit.s(Blocks.GRASS_BLOCK) : ground;
            Kit.pad(this.b, PAD, surface, Kit.s(Blocks.DIRT), 8);
            this.fire();
            this.tent(-6, -4, DyeColor.WHITE, true);
            this.tent(6, -5, DyeColor.BROWN, false);
            this.shelter();
            this.field();
            this.portal();
            this.graves();
            this.sos();
            this.mast();
            Kit.mob(this.b, ModEntities.DISTORTLING.get(), 9, 0, -9, Direction.WEST);
            Kit.mob(this.b, ModEntities.SKELETON.get(), 3, 0, 6, Direction.NORTH);
        }

        /** Das Lagerfeuer im Steinkreis, Baumstämme als Bänke, ein Spieß darüber. */
        private void fire() {
            Kit.campfire(this.b, 0, 0, 0, Blocks.CAMPFIRE, true);
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                this.b.set(d[0], -1, d[1], Kit.s(Blocks.COBBLESTONE));
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 0, 3, this.oak.log(Direction.Axis.X));
                this.b.set(x, 0, -3, this.oak.log(Direction.Axis.X));
            }
            this.b.set(3, 0, 0, this.oak.log(Direction.Axis.Z));
            this.b.set(3, 0, 1, this.oak.log(Direction.Axis.Z));
            this.b.set(-1, 1, 0, this.oak.fence().defaultBlockState());
            this.b.set(1, 1, 0, this.oak.fence().defaultBlockState());
            this.b.set(-1, 0, 0, Kit.s(Blocks.AIR));
        }

        /** Ein Zelt: ein Giebel aus Wolle, fünf breit, vorn (+z) offen; im weißen die Truhe. */
        private void tent(int cx, int cz, DyeColor color, boolean chest) {
            BlockState wool = Kit.s(Blocks.WOOL.pick(color));
            for (int z = cz - 2; z <= cz + 1; z++) {
                this.b.set(cx - 2, 0, z, wool);
                this.b.set(cx + 2, 0, z, wool);
                this.b.set(cx - 1, 1, z, wool);
                this.b.set(cx + 1, 1, z, wool);
                this.b.set(cx, 2, z, wool);
                boolean back = z == cz - 2;
                for (int x = cx - 1; x <= cx + 1; x++) {
                    this.b.set(x, 0, z, back ? wool : Kit.s(Blocks.AIR));
                }
                this.b.set(cx, 1, z, back ? wool : Kit.s(Blocks.AIR));
            }
            this.b.set(cx, 3, cz + 1, this.oak.fence().defaultBlockState());
            this.b.set(cx, 3, cz - 2, this.oak.fence().defaultBlockState());
            if (chest) {
                Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("stranded_camp"));
                this.b.set(cx + 1, 0, cz - 1, Kit.s(Blocks.CARPET.pick(DyeColor.LIGHT_GRAY)));
            } else {
                this.b.bed(cx, 0, cz, Blocks.BED.pick(DyeColor.BROWN), Direction.NORTH);
            }
        }

        /** Der Unterstand: ein Pultdach aus Stufen auf Pfosten, darunter Fässer, eine Werkbank und das Lesepult mit dem Tagebuch. */
        private void shelter() {
            int x0 = -9, x1 = -5, z0 = 3, z1 = 6;
            for (int[] p : new int[][] {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
                int h = p[1] == z0 ? 3 : 2;
                for (int y = 0; y < h; y++) {
                    this.b.set(p[0], y, p[1], this.oak.fence().defaultBlockState());
                }
            }
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    int y = z <= z0 + 1 ? 3 : 2;
                    this.b.set(x, y, z, z == z0 + 2 ? VillageBuilder.stairs(this.oak.stairs(), Direction.NORTH, Half.BOTTOM)
                            : VillageBuilder.slab(Blocks.OAK_SLAB, SlabType.BOTTOM));
                }
            }
            Kit.lootBarrel(this.b, -8, 0, 4, Kit.loot("stranded_camp_crate"));
            Kit.barrel(this.b, -8, 1, 4, Direction.UP);
            Kit.barrel(this.b, -7, 0, 4, Direction.UP);
            this.b.set(-6, 0, 4, Kit.s(Blocks.CRAFTING_TABLE));
            Kit.facing(this.b, -7, 0, 6, Blocks.LECTERN, Direction.NORTH);
            this.b.set(-6, 0, 6, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.b.set(-9, 0, 8, Kit.s(Blocks.HAY_BLOCK));
        }

        /** Das kleine Feld: Weizen und Kartoffeln auf Ackerland um ein Wasserloch, teils verdorrt. */
        private void field() {
            for (int x = 2; x <= 6; x++) {
                for (int z = 2; z <= 4; z++) {
                    if (x == 4 && z == 3) {
                        this.b.set(x, -1, z, Kit.s(Blocks.WATER));
                        continue;
                    }
                    this.b.set(x, -1, z, Kit.s(Blocks.FARMLAND));
                    CropBlock crop = (CropBlock) (x < 4 ? Blocks.WHEAT : Blocks.POTATOES);
                    int age = (int) (this.b.noise(x, 8, z) * 8);
                    this.b.set(x, 0, z, this.b.chance(x, 9, z, 0.2f) ? Kit.s(Blocks.DEAD_BUSH) : crop.getStateForAge(Math.min(7, age)));
                }
            }
        }

        /** Die Trümmer des Portals: ein Rahmen aus Obsidian, halb eingestürzt, Bruchstücke im Gras. */
        private void portal() {
            int x0 = 6;
            int z = 7;
            for (int x = x0; x <= x0 + 3; x++) {
                this.b.set(x, -1, z, Kit.s(Blocks.OBSIDIAN));
            }
            for (int y = 0; y <= 3; y++) {
                this.b.set(x0, y, z, Kit.s(Blocks.OBSIDIAN));
            }
            this.b.set(x0 + 3, 0, z, Kit.s(Blocks.OBSIDIAN));
            this.b.set(x0 + 3, 1, z, Kit.s(Blocks.CRYING_OBSIDIAN));
            this.b.set(x0 + 1, 4, z, Kit.s(Blocks.OBSIDIAN));
            this.b.set(x0, 4, z, Kit.s(Blocks.OBSIDIAN));
            for (int[] p : new int[][] {{x0 + 4, 8}, {x0 + 2, 9}, {x0 + 5, 6}}) {
                this.b.set(p[0], 0, p[1], Kit.s(Blocks.OBSIDIAN));
            }
            this.b.set(x0 + 3, 0, 9, Kit.s(Blocks.CRYING_OBSIDIAN));
        }

        /** Zwei Gräber: Erdhügel, am Kopfende ein Pfosten mit Kerze bzw. Schädel. */
        private void graves() {
            for (int i = 0; i < 2; i++) {
                int x = 9 + i * 2;
                for (int z = -1; z <= 0; z++) {
                    this.b.set(x, -1, z, Kit.s(Blocks.COARSE_DIRT));
                    this.b.set(x, 0, z, VillageBuilder.slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM));
                }
                this.b.set(x, 0, -2, Kit.s(Blocks.MOSSY_COBBLESTONE_WALL));
                if (i == 0) {
                    Kit.candles(this.b, x, 1, -2, Blocks.CANDLE, 1, false);
                } else {
                    this.b.set(x, 1, -2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 8));
                }
            }
        }

        /** SOS in weißer Wolle auf dem Boden – von oben gut zu lesen. */
        private void sos() {
            String[] s = {"###", "#..", "###", "..#", "###"};
            String[] o = {"###", "#.#", "#.#", "#.#", "###"};
            String[][] letters = {s, o, s};
            for (int l = 0; l < 3; l++) {
                for (int row = 0; row < 5; row++) {
                    for (int col = 0; col < 3; col++) {
                        if (letters[l][row].charAt(col) == '#') {
                            int x = -5 + l * 4 + col;
                            int z = -11 + row;
                            this.b.set(x, -1, z, Kit.s(Blocks.WOOL.pick(DyeColor.WHITE)));
                            this.b.set(x, 0, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
        }

        /** Der Signalmast: eine hohe Stange mit einer weißen Fahne und einer Laterne. */
        private void mast() {
            int x = 2;
            int z = -6;
            for (int y = 0; y <= 8; y++) {
                this.b.set(x, y, z, this.oak.fence().defaultBlockState());
            }
            this.b.set(x, 9, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            for (int y = 6; y <= 7; y++) {
                for (int dx = 1; dx <= 2; dx++) {
                    this.b.set(x + dx, y, z, Kit.s(Blocks.WOOL.pick(dx == 2 && y == 6 ? DyeColor.RED : DyeColor.WHITE)));
                }
            }
        }
    }
}
