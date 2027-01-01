package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.wallBanner;

import io.github.sirschrolli.kingdomsatwar.block.garden.TallDecorBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Gardens;
import io.github.sirschrolli.kingdomsatwar.registry.Honour;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.honour.GuardianStatueBlock;
import io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * Das Ehrenmal (seit 2.0, Teil 10): ein runder gepflasterter Platz in einem stillen Garten. In der Mitte steht auf einem Sockel mit acht Namenstafeln der Wächter aus Bronze, davor brennt
 * die Feuerschale; vier Säulen mit Laternen und Bannern, zwei Bänke, ringsum Hecke, Formschnitt und Blumen. Wie bei {@link Blueprints}: vorn ist −z, y = 0 liegt über dem Boden.
 */
final class MemorialDesigns {
    private static final int RIM = 7;

    private MemorialDesigns() {}

    /** Hell: Steinziegel und Kalkstein. */
    static void grove(PlanBuilder b) {
        build(b, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, s(Blocks.POLISHED_ANDESITE),
                new Block[] {Blocks.POPPY, Blocks.WHITE_TULIP, Blocks.POPPY, Blocks.LILY_OF_THE_VALLEY, Blocks.CORNFLOWER});
    }

    private static void build(PlanBuilder b, Block brick, Block stairs, BlockState band, Block[] flowers) {
        b.foundation(-RIM, -RIM, RIM, RIM, s(Blocks.DIRT));
        for (int x = -RIM; x <= RIM; x++) {
            for (int z = -RIM; z <= RIM; z++) {
                double r = Math.hypot(x, z);
                int ax = Math.abs(x);
                int az = Math.abs(z);
                boolean path = ax <= 1 && z < 0;
                if (r <= 5.5 || path) {
                    boolean ring = r > 4.5 && r <= 5.5 || r > 2.6 && r <= 3.4;
                    int worn = Math.floorMod(x * 7 + z * 13 + x * z * 3, 11);
                    b.set(x, -1, z, ring ? band : s(worn == 3 ? Blocks.CRACKED_STONE_BRICKS : worn == 7 ? Blocks.MOSSY_STONE_BRICKS : brick));
                    continue;
                }
                b.set(x, -1, z, s(Blocks.GRASS_BLOCK));
                boolean rim = ax == RIM || az == RIM;
                if (rim) {
                    if (ax + az >= 2 * RIM) {
                        continue;                                                            // (an den Ecken steht ein Formschnitt)
                    }
                    b.set(x, 0, z, GardenDesigns.hedge());
                    continue;
                }
                if (ax + az < 11) {
                    b.set(x, 0, z, s(flowers[Math.floorMod(x * 5 + z * 3 + (x ^ z), flowers.length)]));
                }
            }
        }
        for (int x : new int[] {-RIM, RIM}) {
            for (int z : new int[] {-RIM, RIM}) {
                tall(b, x, 0, z, Gardens.TOPIARY_TIERS.get());
            }
        }
        for (int x : new int[] {-5, 5}) {
            tall(b, x, 0, 5, Gardens.TOPIARY_CONE.get());
        }
        // ---------------------------------------------------------------- der Sockel: eine Stufe ringsum, acht Tafeln, darüber läuft er auf die Platte des Wächters zu
        for (int i = -2; i <= 2; i++) {
            b.set(i, 0, -2, corner(stairs, Direction.SOUTH, i));
            b.set(i, 0, 2, corner(stairs, Direction.NORTH, -i));
            if (Math.abs(i) < 2) {
                b.set(-2, 0, i, PlanBuilder.stairs(stairs, Direction.EAST, Half.BOTTOM));
                b.set(2, 0, i, PlanBuilder.stairs(stairs, Direction.WEST, Half.BOTTOM));
            }
        }
        b.fill(-1, 0, -1, 1, 0, 1, s(brick));
        b.set(0, 1, 0, s(brick));
        // (die erste Tafel in der Mitte vorn, dann daneben, hinten und an den Seiten)
        tablet(b, 0, -1, Direction.NORTH, 0);
        tablet(b, -1, -1, Direction.NORTH, 2);
        tablet(b, 1, -1, Direction.NORTH, 1);
        tablet(b, 1, 0, Direction.EAST, 3);
        tablet(b, -1, 0, Direction.WEST, 4);
        tablet(b, 0, 1, Direction.SOUTH, 5);
        tablet(b, 1, 1, Direction.SOUTH, 6);
        tablet(b, -1, 1, Direction.SOUTH, 7);
        for (int i = -1; i <= 1; i++) {
            b.set(i, 2, -1, corner(stairs, Direction.SOUTH, 2 * i));
            b.set(i, 2, 1, corner(stairs, Direction.NORTH, -2 * i));
        }
        b.set(-1, 2, 0, PlanBuilder.stairs(stairs, Direction.EAST, Half.BOTTOM));
        b.set(1, 2, 0, PlanBuilder.stairs(stairs, Direction.WEST, Half.BOTTOM));
        b.set(0, 2, 0, s(Blocks.CHISELED_STONE_BRICKS));
        for (GuardianStatueBlock.Part part : GuardianStatueBlock.Part.values()) {
            b.set(0, 3 + part.ordinal(), 0, facing(Honour.GUARDIAN_STATUE.get(), Direction.NORTH).setValue(GuardianStatueBlock.PART, part));
        }
        // ---------------------------------------------------------------- davor die Feuerschale
        b.set(0, 0, -4, s(Honour.FIRE_BOWL.get()));
        // ---------------------------------------------------------------- vier Säulen, innen ein Banner, obenauf eine Laterne
        for (int x : new int[] {-4, 4}) {
            for (int z : new int[] {-4, 4}) {
                b.set(x, -1, z, s(brick));
                b.set(x, 0, z, s(Blocks.CHISELED_STONE_BRICKS));
                b.fill(x, 1, z, x, 2, z, s(ModBlocks.STONE_PILLAR.get()));
                b.set(x, 3, z, s(Blocks.CHISELED_STONE_BRICKS));
                b.standingLantern(x, 4, z, Blocks.LANTERN);
                b.set(x, 2, z - Integer.signum(z), wallBanner(Blocks.WALL_BANNER.blue(), z < 0 ? Direction.SOUTH : Direction.NORTH));
            }
        }
        // ---------------------------------------------------------------- zwei Bänke, den Blick zum Wächter
        for (int z = -1; z <= 1; z++) {
            b.set(-5, 0, z, seat(ModBlocks.OAK_BENCH.get(), Direction.EAST));
            b.set(5, 0, z, seat(ModBlocks.OAK_BENCH.get(), Direction.WEST));
        }
        // ---------------------------------------------------------------- der Eingang zwischen zwei Pfeilern
        for (int x : new int[] {-2, 2}) {
            b.set(x, -1, -RIM, s(brick));
            b.fill(x, 0, -RIM, x, 1, -RIM, s(brick));
            b.set(x, 2, -RIM, PlanBuilder.slab(Blocks.STONE_BRICK_SLAB, net.minecraft.world.level.block.state.properties.SlabType.BOTTOM));
            b.set(x, 0, -RIM + 1, GardenDesigns.hedge());
        }
        b.entranceAt(0, 0, -RIM - 1);
    }

    /** Eine Stufe einer umlaufenden Treppe; an den Enden ({@code i} = ±2) biegt sie um die Ecke. */
    private static BlockState corner(Block stairs, Direction in, int i) {
        StairsShape shape = i <= -2 ? StairsShape.OUTER_LEFT : i >= 2 ? StairsShape.OUTER_RIGHT : StairsShape.STRAIGHT;
        return PlanBuilder.stairs(stairs, in, Half.BOTTOM, shape);
    }

    private static void tablet(PlanBuilder b, int x, int z, Direction out, int page) {
        b.set(x, 1, z, facing(Honour.MEMORIAL_TABLET.get(), out).setValue(MemorialTabletBlock.PAGE, page));
    }

    private static void tall(PlanBuilder b, int x, int y, int z, Block block) {
        BlockState lower = facing(block, Direction.NORTH).setValue(TallDecorBlock.HALF, DoubleBlockHalf.LOWER);
        b.set(x, y, z, lower);
        b.set(x, y + 1, z, lower.setValue(TallDecorBlock.HALF, DoubleBlockHalf.UPPER));
    }
}
