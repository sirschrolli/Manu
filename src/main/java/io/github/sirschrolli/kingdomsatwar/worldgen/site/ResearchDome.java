package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.crop.SeaGrapeBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Forscherkuppel (seit 2.0): eine Kuppel aus Glas mit Rippen aus grünem Kupfer auf dem Grund des Urmeers, innen
 * trocken. Man betritt sie durch einen kurzen Gang mit einer Eisentür, die das Wasser draußen hält. Drinnen arbeitete eine
 * Meeresforscherin: in der Mitte ein Becken mit einer Leuchtqualle, Bücherregale, ein Arbeitstisch mit Braustand und
 * Seekarten, präparierte Korallen, Probengefäße und ihre Koje. Draußen liegt ihr Versuchsfeld mit Meertrauben, Laternen auf Steinpfosten weisen den Weg.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Wasserblock über dem Grund (Sand y = -1); der Boden der Kuppel liegt auf y = 0.
 */
final class ResearchDome {
    /** Außenradius der Kuppel (Kugel um den Mittelpunkt des Bodens). */
    static final double R = 8.5;
    static final BlockPos CHEST = new BlockPos(5, 1, 2);

    private ResearchDome() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.RESEARCH_DOME, "forscherkuppel", "Research Dome", "Forscherkuppel", 3, Wonders.Ground.SEABED, false,
                ResearchDome::plan, ResearchDome::build, origin -> piece(origin, Rotation.NONE, 0x8A41L),
                new double[][] {Wonders.view(-16, 10, 15, 0, 3, 0), Wonders.view(3.5, 2.6, 5.5, -3, 1.5, -3), Wonders.view(-3, 2.6, -3, 5, 1.5, 1),
                        Wonders.view(3, 3, 17, 0, 2, 10), Wonders.view(9, 16, -11, 0, 4, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.seabed(context, terrain, 12, 3, 14);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.RESEARCH_DOME, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -15, -4, -15, 15, 16, 17));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Dome(b).build();
    }

    private static final class Dome {
        private final VillageBuilder b;

        Dome(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.clearSea(this.b, 15, 0, 16);
            this.floor();
            this.shell();
            this.airlock();
            this.tank();
            this.interior();
            this.outside();
            Kit.mob(this.b, ModEntities.GLOW_JELLYFISH.get(), 0, 2, 0, Direction.NORTH);
            Kit.mob(this.b, ModEntities.TRITON.get(), 3, 0, 14, Direction.NORTH);
            Kit.mob(this.b, ModEntities.MANTA_RAY.get(), 5, 13, -5, Direction.WEST);
        }

        private BlockState bricks(int x, int y, int z) {
            return this.b.chance(x, y + 50, z, 0.18f) ? Kit.s(SeaBlocks.TIDE_STONE.base().get()) : Kit.s(SeaBlocks.TIDE_STONE_BRICKS.base().get());
        }

        /** Der Boden: Gezeitenziegel bis unter den Rand der Kuppel, Seelaternen im Kreis. */
        private void floor() {
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    if (x * x + z * z > (R + 0.5) * (R + 0.5)) {
                        continue;
                    }
                    boolean lamp = Math.abs(x) == 4 && Math.abs(z) == 4;
                    this.b.set(x, 0, z, lamp ? Kit.s(Blocks.SEA_LANTERN) : this.bricks(x, 0, z));
                    this.b.set(x, -1, z, Kit.s(SeaBlocks.TIDE_STONE.base().get()));
                }
            }
        }

        /**
         * Die Kuppel: eine Kugelschale (Dicke 1), unten zwei Lagen Gezeitenziegel, darüber Glas, acht Rippen aus Kupfer. Innen
         * Luft – jede Luftzelle grenzt nur an Luft oder an die Schale (Nachbarn unterscheiden sich um höchstens 1 im Abstand).
         */
        private void shell() {
            int r = (int) Math.ceil(R);
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    for (int y = 1; y <= r; y++) {
                        double d = Math.sqrt(x * x + y * y + z * z);
                        if (d > R) {
                            continue;
                        }
                        BlockState state;
                        if (d <= R - 1.0) {
                            state = Kit.s(Blocks.AIR);
                        } else if (y <= 2) {
                            state = y == 2 && (x == 0 || z == 0) ? Kit.s(SeaBlocks.CHISELED_TIDE_STONE.get()) : this.bricks(x, y, z);
                        } else if (x == 0 || z == 0 || Math.abs(x) == Math.abs(z)) {
                            state = Kit.s(Blocks.CUT_COPPER.waxed().oxidized());
                        } else {
                            state = Kit.s(y >= 7 ? Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE) : Blocks.GLASS);
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            this.b.set(0, (int) Math.floor(R), 0, Kit.s(Blocks.CHISELED_COPPER.waxed().oxidized()));
        }

        /** Der Gang im Süden: kurz, mit Glasdach und einer Eisentür nach draußen (Knöpfe innen und außen). */
        private void airlock() {
            for (int z = 7; z <= 11; z++) {
                for (int x = -2; x <= 2; x++) {
                    this.b.set(x, 0, z, this.bricks(x, 0, z));
                    this.b.set(x, -1, z, Kit.s(SeaBlocks.TIDE_STONE.base().get()));
                    boolean side = Math.abs(x) == 2;
                    for (int y = 1; y <= 3; y++) {
                        this.b.set(x, y, z, side || z == 11 ? this.bricks(x, y, z) : Kit.s(Blocks.AIR));
                    }
                    this.b.set(x, 4, z, side || z == 11 ? Kit.s(Blocks.CUT_COPPER.waxed().oxidized()) : Kit.s(Blocks.GLASS));
                }
            }
            this.b.door(0, 1, 11, Blocks.IRON_DOOR, Direction.NORTH);
            this.b.set(1, 1, 10, Kit.s(Blocks.STONE_BUTTON).setValue(net.minecraft.world.level.block.ButtonBlock.FACE,
                    net.minecraft.world.level.block.state.properties.AttachFace.WALL).setValue(net.minecraft.world.level.block.ButtonBlock.FACING, Direction.NORTH));
            this.b.set(1, 2, 12, Kit.s(Blocks.STONE_BUTTON).setValue(net.minecraft.world.level.block.ButtonBlock.FACE,
                    net.minecraft.world.level.block.state.properties.AttachFace.WALL).setValue(net.minecraft.world.level.block.ButtonBlock.FACING, Direction.SOUTH));
            for (int x : new int[] {-2, 2}) {
                this.b.set(x, 5, 11, Kit.wet(SeaBlocks.DEEP_SEA_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false)));
            }
            Kit.barrel(this.b, -1, 1, 9, Direction.UP);
            this.b.set(-1, 1, 8, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        }

        /** Das Becken in der Mitte: Glaswände, Sand, Seegras, Korallen und Seegurken; oben ein Rand aus Kupfer. */
        private void tank() {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean wall = Math.max(Math.abs(x), Math.abs(z)) == 2;
                    if (wall) {
                        for (int y = 1; y <= 3; y++) {
                            this.b.set(x, y, z, Kit.s(Blocks.GLASS));
                        }
                        this.b.set(x, 4, z, VillageBuilder.slab(Blocks.CUT_COPPER_SLAB.waxed().oxidized(), SlabType.BOTTOM));
                    } else {
                        this.b.set(x, 0, z, Kit.s(Blocks.SAND));
                        for (int y = 1; y <= 3; y++) {
                            this.b.set(x, y, z, Kit.s(Blocks.WATER));
                        }
                    }
                }
            }
            this.b.set(-1, 1, -1, Kit.s(Blocks.TUBE_CORAL));
            this.b.set(1, 1, -1, Kit.s(Blocks.SEAGRASS));
            this.b.set(1, 1, 1, Kit.s(Blocks.FIRE_CORAL_FAN));
            this.b.set(-1, 1, 1, Blocks.SEA_PICKLE.defaultBlockState().setValue(net.minecraft.world.level.block.SeaPickleBlock.PICKLES, 3));
            this.b.set(0, 1, 1, Kit.s(Blocks.SEAGRASS));
        }

        /** Die Einrichtung: Regale, Arbeitstisch, Koje, präparierte Korallen, Probengefäße, Laternen. */
        private void interior() {
            for (int z = -2; z <= 2; z++) {
                for (int y = 1; y <= 3; y++) {
                    this.b.set(-6, y, z, Kit.s(y == 2 && z == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF));
                }
            }
            Kit.facing(this.b, -5, 1, 0, Blocks.LECTERN, Direction.EAST);
            Kit.facing(this.b, 5, 1, -2, Blocks.CARTOGRAPHY_TABLE, Direction.WEST);
            this.b.set(5, 1, -1, Kit.s(Blocks.BREWING_STAND));
            this.b.set(5, 1, 0, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            Kit.facing(this.b, 5, 1, 1, Blocks.CRAFTING_TABLE, Direction.WEST);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.WEST, Kit.loot("research_dome"));
            Kit.lootBarrel(this.b, 6, 1, 0, Kit.loot("research_dome_samples"));
            this.b.bed(-3, 1, 5, Blocks.BED.pick(DyeColor.LIGHT_BLUE), Direction.WEST);
            Kit.facing(this.b, -2, 1, 6, Blocks.BARREL, Direction.UP);
            // präparierte Korallen auf einem Regal im Norden
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, 1, -6, VillageBuilder.slab(SeaBlocks.TIDE_STONE_BRICKS.slab().get(), SlabType.TOP));
            }
            this.b.set(-2, 2, -6, Kit.s(Blocks.DEAD_BRAIN_CORAL_BLOCK));
            this.b.set(-1, 2, -6, Blocks.DEAD_TUBE_CORAL.defaultBlockState().setValue(net.minecraft.world.level.block.BaseCoralPlantTypeBlock.WATERLOGGED, false));
            this.b.set(0, 2, -6, Kit.s(Blocks.DECORATED_POT));
            this.b.set(1, 2, -6, Blocks.DEAD_FIRE_CORAL_FAN.defaultBlockState().setValue(net.minecraft.world.level.block.BaseCoralPlantTypeBlock.WATERLOGGED, false));
            this.b.set(2, 2, -6, Kit.s(Blocks.DEAD_HORN_CORAL_BLOCK));
            this.b.set(-4, 1, -4, Kit.s(Blocks.DECORATED_POT));
            this.b.set(4, 1, 4, Kit.s(Blocks.DECORATED_POT));
            for (int[] p : new int[][] {{3, 3}, {-3, -3}, {3, -3}, {-3, 3}}) {
                this.b.hangingLantern(p[0], 5, p[1], Blocks.LANTERN);
            }
        }

        /** Draußen: Laternen auf Steinpfosten, das Versuchsfeld mit Meertrauben im Osten, Seegras und Korallen ringsum. */
        private void outside() {
            for (int[] p : new int[][] {{7, 7}, {-7, 7}, {7, -7}, {-7, -7}, {3, 13}, {-3, 13}}) {
                int g = this.ground(p[0], p[1]);
                for (int y = g; y <= g + 1; y++) {
                    this.b.set(p[0], y, p[1], Kit.s(SeaBlocks.TIDE_STONE_BRICKS.base().get()));
                }
                this.b.set(p[0], g + 2, p[1], Kit.wet(SeaBlocks.DEEP_SEA_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false)));
            }
            for (int x = 11; x <= 13; x++) {
                for (int z = -4; z <= 4; z++) {
                    int g = this.ground(x, z);
                    this.b.set(x, g - 1, z, Kit.s(Blocks.SAND));
                    if (x == 12 || (z & 1) == 0) {
                        this.b.set(x, g, z, Cuisine.SEA_GRAPE_PLANT.get().defaultBlockState().setValue(SeaGrapeBlock.AGE, 1 + Math.floorMod(x + z, 3)));
                    }
                }
            }
            for (int z = -5; z <= 5; z += 10) {
                for (int x = 10; x <= 14; x++) {
                    int g = this.ground(x, z);
                    this.b.set(x, g, z, Kit.wet(SeaBlocks.TIDE_STONE_BRICKS.slab().get().defaultBlockState()));
                }
            }
            for (int x = -14; x <= 14; x++) {
                for (int z = -14; z <= 16; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < 9.8 || x >= 10 && Math.abs(z) <= 5 || Math.abs(x) <= 3 && z >= 6 && z <= 12 || !this.b.chance(x, 60, z, 0.12f)) {
                        continue;
                    }
                    int g = this.ground(x, z);
                    if (!this.b.get(x, g, z).is(Blocks.WATER)) {
                        continue;
                    }
                    float n = this.b.noise(x, 61, z);
                    this.b.set(x, g, z, n < 0.5f ? Kit.s(Blocks.SEAGRASS) : n < 0.7f ? Kit.s(Blocks.BRAIN_CORAL_FAN) : n < 0.85f
                            ? Kit.s(SeaBlocks.TUBE_WORMS.get()) : Blocks.SEA_PICKLE.defaultBlockState().setValue(net.minecraft.world.level.block.SeaPickleBlock.PICKLES, 2));
                }
            }
        }

        /** Der erste Wasserblock über dem Grund bei (x, z) (zwischen -4 und 4). */
        private int ground(int x, int z) {
            for (int y = 4; y >= -4; y--) {
                if (VillageBuilder.isSolidGround(this.b.get(x, y - 1, z))) {
                    return y;
                }
            }
            return 0;
        }
    }
}
