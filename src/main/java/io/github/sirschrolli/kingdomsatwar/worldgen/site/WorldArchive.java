package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Weltenarchiv (seit 2.0): ein Tempel aus Astralmarmor, in dem jemand gesammelt hat, was von den zerbrochenen Welten
 * blieb. Ein Säulenkranz trägt das flache Dach mit seinen Giebeln; in der Halle schwebt über einem Sockel eine kleine
 * Weltkugel aus Meer und Land, an den Wänden stehen Vitrinen mit Proben fremder Böden – Gras, Sand, Eis, Netherrack,
 * Endstein, Prismarin, Schattengras – unter gläsernen Stürzen. Hinten Regale und Lesepulte. Ein Splitterwächter hütet die
 * Sammlung, Zerrlinge streifen draußen umher.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); der Eingang liegt im Süden (+z).
 */
final class WorldArchive {
    static final BlockPos CHEST = new BlockPos(0, 0, -5);
    static final double PAD = 15.5;
    /** Die Halle innen (Mauern bei ±HX bzw. ±HZ) und der Säulenkranz außen (bei ±CX bzw. ±CZ). */
    static final int HX = 8;
    static final int HZ = 6;
    static final int CX = 11;
    static final int CZ = 9;

    private WorldArchive() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.WORLD_ARCHIVE, "weltenarchiv", "World Archive", "Weltenarchiv", 3, Wonders.Ground.LAND, true,
                WorldArchive::plan, WorldArchive::build, origin -> piece(origin, Rotation.NONE, 0x6A21L),
                new double[][] {Wonders.view(-17, 10, 22, 0, 4, 0), Wonders.view(0.5, 1.7, 5.3, 0, 3, -2), Wonders.view(-6.5, 1.7, 4.5, -6, 1, -4),
                        Wonders.view(5.5, 1.7, -1, 0, 1.5, -5), Wonders.view(16, 4, -14, 8, 4, -6)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 13, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.WORLD_ARCHIVE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 16, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Archive(b).build();
    }

    private static final class Archive {
        private final VillageBuilder b;

        Archive(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            BlockState ground = Zier.boden(this.b, 32);
            BlockState surface = ground.isAir() ? Kit.s(VoidBlocks.VOID_MOSS.get()) : ground;
            Kit.pad(this.b, PAD, surface, Kit.s(VoidBlocks.VOID_STONE.base().get()), 15);
            this.platform();
            this.colonnade();
            this.hall();
            this.roof();
            this.globe();
            this.cases();
            this.shelves();
            Kit.mob(this.b, ModEntities.SHARD_WARDEN.get(), 0, 0, -3, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.DISTORTLING.get(), -13, 0, 4, Direction.EAST);
            Kit.mob(this.b, ModEntities.DISTORTLING.get(), 12, 0, -11, Direction.WEST);
        }

        private BlockState marble() {
            return Kit.s(VoidBlocks.ASTRAL_MARBLE_BRICKS.base().get());
        }

        private BlockState pillar() {
            return VoidBlocks.ASTRAL_PILLAR.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }

        private BlockState chiseled() {
            return Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get());
        }

        /** Der Unterbau: ein Pflaster aus poliertem Leerenstein mit einem Rand aus Marmor, vorn Stufen. */
        private void platform() {
            for (int x = -CX - 1; x <= CX + 1; x++) {
                for (int z = -CZ - 1; z <= CZ + 1; z++) {
                    boolean rim = Math.abs(x) == CX + 1 || Math.abs(z) == CZ + 1;
                    this.b.set(x, -1, z, rim ? this.marble() : (x + z & 1) == 0 ? Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get())
                            : Kit.s(VoidBlocks.ASTRAL_MARBLE.base().get()));
                }
            }
            for (int x = -4; x <= 4; x++) {
                this.b.set(x, -1, CZ + 2, VillageBuilder.stairs(VoidBlocks.ASTRAL_MARBLE_BRICKS.stairs().get(), Direction.NORTH, Half.BOTTOM));
            }
        }

        /** Der Säulenkranz: Säulen aus Astralmarmor rings um die Halle, darauf das Gebälk. */
        private void colonnade() {
            for (int x = -CX; x <= CX; x++) {
                for (int z = -CZ; z <= CZ; z++) {
                    boolean ring = Math.abs(x) == CX || Math.abs(z) == CZ;
                    if (!ring) {
                        continue;
                    }
                    boolean column = Math.abs(x) == CX ? Math.abs(z) % 3 == 0 : Math.abs(x) % 3 == 2;
                    for (int y = 0; y <= 6; y++) {
                        this.b.set(x, y, z, column ? (y == 0 || y == 6 ? this.chiseled() : this.pillar()) : Kit.s(Blocks.AIR));
                    }
                    this.b.set(x, 7, z, this.marble());
                }
            }
            // das Gebälk über dem Umgang
            for (int x = -CX; x <= CX; x++) {
                for (int z = -CZ; z <= CZ; z++) {
                    if (Math.abs(x) > HX || Math.abs(z) > HZ) {
                        this.b.set(x, 7, z, this.marble());
                    }
                }
            }
        }

        /** Die Halle: Mauern aus Marmorziegeln über einem dunklen Sockel, ein breites Portal, hohe Fenster. */
        private void hall() {
            for (int x = -HX; x <= HX; x++) {
                for (int z = -HZ; z <= HZ; z++) {
                    boolean edge = Math.abs(x) == HX || Math.abs(z) == HZ;
                    for (int y = 0; y <= 7; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edge) {
                            boolean corner = Math.abs(x) == HX && Math.abs(z) == HZ;
                            state = corner ? this.pillar() : y == 0 ? Kit.s(VoidBlocks.VOID_STONE_BRICKS.base().get()) : y == 7 ? this.chiseled() : this.marble();
                        }
                        if (y == 7 && !edge) {
                            state = this.marble();
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // das Portal: drei breit, vier hoch, ein Bogen darüber
            for (int x = -1; x <= 1; x++) {
                for (int y = 0; y <= 3; y++) {
                    this.b.set(x, y, HZ, Kit.s(Blocks.AIR));
                }
            }
            this.b.set(-1, 3, HZ, VillageBuilder.stairs(VoidBlocks.ASTRAL_MARBLE_BRICKS.stairs().get(), Direction.EAST, Half.TOP));
            this.b.set(1, 3, HZ, VillageBuilder.stairs(VoidBlocks.ASTRAL_MARBLE_BRICKS.stairs().get(), Direction.WEST, Half.TOP));
            this.b.set(0, 5, HZ, Kit.s(VoidBlocks.VOID_CRYSTAL.get()));
            // hohe Fenster an den Seiten und hinten
            BlockState glass = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE));
            for (int z = -4; z <= 4; z += 4) {
                Kit.window(this.b, HX, 2, z, 4, glass);
                Kit.window(this.b, -HX, 2, z, 4, glass);
            }
            for (int x = -4; x <= 4; x += 8) {
                Kit.window(this.b, x, 3, -HZ, 3, glass);
            }
            // Laternen unter der Decke
            for (int[] l : new int[][] {{-5, -3}, {5, -3}, {-5, 3}, {5, 3}}) {
                this.b.set(l[0], 6, l[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }

        /** Das flache Dach: ein Giebeldach mit halben Stufen aus Marmor über Halle und Umgang, die Giebel vorn und hinten. */
        private void roof() {
            int rx = CX + 1;
            for (int x = -rx; x <= rx; x++) {
                for (int z = -CZ - 1; z <= CZ + 1; z++) {
                    double h = 8.5 + (rx - Math.abs(x)) * 0.5;
                    int full = (int) Math.floor(h);
                    for (int y = 8; y < full; y++) {
                        this.b.set(x, y, z, this.marble());
                    }
                    if (h - full > 0.25) {
                        this.b.set(x, full, z, VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.BOTTOM));
                    } else if (full > 8) {
                        this.b.set(x, full - 1, z, this.marble());
                    }
                }
            }
            // Zierrat auf den Giebeln: oben ein Kristall, im Giebelfeld ein Juwel aus Leerenkristall
            int top = (int) Math.floor(8.5 + rx * 0.5);
            for (int z : new int[] {-CZ - 1, CZ + 1}) {
                this.b.set(0, top, z, this.chiseled());
                this.b.set(0, top + 1, z, Kit.s(VoidBlocks.VOID_CRYSTAL_CLUSTER.get()));
                this.b.set(0, 10, z, Kit.s(VoidBlocks.VOID_CRYSTAL.get()));
            }
        }

        /** Die Weltkugel: ein kleiner Planet aus Meer und Land über einem Sockel in der Mitte der Halle. */
        private void globe() {
            this.b.set(0, 0, 0, this.chiseled());
            this.b.set(0, 1, 0, this.pillar());
            double cy = 4.0;
            double r = 2.2;
            for (int x = -3; x <= 3; x++) {
                for (int y = 2; y <= 6; y++) {
                    for (int z = -3; z <= 3; z++) {
                        double d = Math.sqrt(x * x + (y - cy) * (y - cy) + z * z);
                        if (d > r + 0.3) {
                            continue;
                        }
                        boolean land = Kit.smooth(this.b, x * 3 + y * 5, z * 3 - y * 2, 3.0, 90) > 0.55;
                        boolean ice = y == 6 || y == 2;
                        this.b.set(x, y, z, ice ? Kit.s(Blocks.SNOW_BLOCK) : land ? Kit.s(Blocks.MOSS_BLOCK) : Kit.s(Blocks.STAINED_GLASS.pick(DyeColor.BLUE)));
                    }
                }
            }
        }

        /** Die Vitrinen: an beiden Seiten je fünf Sockel, darauf eine Probe fremder Böden unter einem gläsernen Sturz. */
        private void cases() {
            Block[] left = {Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.PACKED_ICE, Blocks.NETHERRACK, Blocks.END_STONE};
            Block[] right = {Blocks.PRISMARINE, Blocks.MYCELIUM, Blocks.AMETHYST_BLOCK, Kit.mod("shadow_grass", Blocks.PODZOL),
                    Kit.mod("fae_grass", Blocks.MOSS_BLOCK)};
            for (int i = 0; i < 5; i++) {
                int z = -4 + i * 2;
                this.display(-6, z, left[i]);
                this.display(6, z, right[i]);
            }
        }

        private void display(int x, int z, Block sample) {
            this.b.set(x, 0, z, this.chiseled());
            this.b.set(x, 1, z, sample.defaultBlockState());
            this.b.set(x, 2, z, Kit.s(Blocks.GLASS));
        }

        /** Hinten: Regale, Lesepulte, die Truhe des Archivars und ein Fass mit Proben. */
        private void shelves() {
            for (int x = -7; x <= 7; x++) {
                if (Math.abs(x) <= 1) {
                    continue;
                }
                for (int y = 0; y <= 2; y++) {
                    this.b.set(x, y, -HZ + 1, (x + y & 1) == 0 ? Kit.s(Blocks.BOOKSHELF) : Kit.s(Blocks.CHISELED_BOOKSHELF));
                }
            }
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("world_archive"));
            Kit.lootBarrel(this.b, 1, 0, -5, Kit.loot("world_archive_case"));
            Kit.facing(this.b, -1, 0, -5, Blocks.LECTERN, Direction.SOUTH);
            Kit.facing(this.b, -3, 0, -3, Blocks.LECTERN, Direction.SOUTH);
            Kit.facing(this.b, 3, 0, -3, Blocks.LECTERN, Direction.SOUTH);
            Kit.candles(this.b, 1, 1, -5, Blocks.DYED_CANDLE.pick(DyeColor.LIGHT_BLUE), 3, true);
            for (int z = 3; z <= HZ; z++) {
                this.b.set(0, 0, z, Kit.s(Blocks.CARPET.pick(DyeColor.BLUE)));
            }
        }
    }
}
