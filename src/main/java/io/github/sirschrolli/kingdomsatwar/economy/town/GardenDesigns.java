package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.waterCauldron;

import io.github.sirschrolli.kingdomsatwar.block.garden.RoseArchBlock;
import io.github.sirschrolli.kingdomsatwar.block.garden.TallDecorBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Gardens;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Die Gärten der Siedlung (seit 3.2.1): der Kräutergarten hinter einer bemoosten Mauer, der Rosengarten mit dem Löwenbrunnen und
 * der Heckengarten mit einer Statue in der Mitte. Gärten haben keine Betten und keine Arbeitsplätze – sie sind schön, und sie
 * kosten fast nur Stein für Wege, Mauern und Brunnen (Pflanzen, Laub, Erde und Wasser kosten nichts).
 */
final class GardenDesigns {
    private GardenDesigns() {}

    /** Laub, das nicht welkt (es wächst kein Baum daran). */
    static BlockState hedge() {
        return Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Eine zwei Blöcke hohe Pflanze (Rosenstrauch, Pfingstrose, Flieder). */
    private static void tallPlant(PlanBuilder b, int x, int y, int z, Block plant) {
        b.set(x, y, z, plant.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
        b.set(x, y + 1, z, plant.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** Ein hoher Schmuck (Statue, hoher Formschnitt), mit der Vorderseite nach {@code facing}. */
    private static void tallDecor(PlanBuilder b, int x, int y, int z, Block block, Direction facing) {
        BlockState lower = facing(block, facing).setValue(TallDecorBlock.HALF, DoubleBlockHalf.LOWER);
        b.set(x, y, z, lower);
        b.set(x, y + 1, z, lower.setValue(TallDecorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** Ein Rosenbogen über einem Weg, der in z hindurchführt. */
    private static void roseArch(PlanBuilder b, int x, int y, int z) {
        BlockState arch = facing(Gardens.ROSE_ARCH.get(), Direction.NORTH);
        for (RoseArchBlock.Part part : RoseArchBlock.Part.values()) {
            b.set(x, y + part.height(), z, arch.setValue(RoseArchBlock.PART, part));
        }
    }

    // =====================================================================================
    // Kräutergarten
    // =====================================================================================

    /**
     * Der Kräutergarten (13 × 13): eine niedrige bemooste Mauer mit Laternen an den Ecken, Kieswege über Kreuz zu einem Platz mit
     * einem Wasserbecken in der Mitte, vier Beete – Farn und Maiglöckchen, Kamille und Kornblumen, Beerensträucher, Lauch und
     * Porzellansternchen – und hinten eine Bank.
     */
    static void herbGarden(PlanBuilder b) {
        b.foundation(-6, -6, 6, 6, s(Blocks.DIRT));
        BlockState wall = s(Blocks.MOSSY_COBBLESTONE_WALL);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                boolean rim = Math.abs(x) == 6 || Math.abs(z) == 6;
                if (rim) {
                    boolean gap = x == 0 && z == -6;
                    b.set(x, -1, z, s(gap ? Blocks.GRAVEL : Blocks.GRASS_BLOCK));
                    if (!gap) {
                        b.set(x, 0, z, wall);
                    }
                    continue;
                }
                if (Math.abs(x) <= 1 && Math.abs(z) <= 1 || x == 0 || z == 0) {
                    b.set(x, -1, z, s(Blocks.GRAVEL));
                    continue;
                }
                b.set(x, -1, z, s(Blocks.ROOTED_DIRT));
                b.set(x, 0, z, herb(x, z));
            }
        }
        // in der Mitte ein Wasserbecken auf einem kleinen Sockel
        b.set(0, 0, 0, waterCauldron());
        // die Ecken der Mauer: Pfeiler mit Laternen (auf Erde – Gras unter einem Stein würde mit der Zeit doch zu Erde)
        for (int x : new int[] {-6, 6}) {
            for (int z : new int[] {-6, 6}) {
                b.set(x, -1, z, s(Blocks.DIRT));
                b.set(x, 0, z, s(Blocks.MOSSY_STONE_BRICKS));
                b.standingLantern(x, 1, z, Blocks.LANTERN);
            }
        }
        // die Bank am Ende des hinteren Wegs, Blick zum Becken; daneben zwei Töpfe mit Kräutern auf der Mauer
        b.set(0, 0, 5, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(-1, 1, 6, s(Blocks.POTTED_FERN));
        b.set(1, 1, 6, s(Blocks.POTTED_LILY_OF_THE_VALLEY));
        b.entranceAt(0, 0, -7);
    }

    /** Was in welchem Beet wächst (je Beet zwei Kräuter im Wechsel, die Beeren allein). */
    private static BlockState herb(int x, int z) {
        boolean even = (x + z & 1) == 0;
        if (x < 0 && z < 0) {
            return s(even ? Blocks.FERN : Blocks.LILY_OF_THE_VALLEY);
        }
        if (x > 0 && z < 0) {
            return s(even ? Blocks.OXEYE_DAISY : Blocks.CORNFLOWER);
        }
        if (x < 0) {
            return Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, even ? 3 : 2);
        }
        return s(even ? Blocks.ALLIUM : Blocks.AZURE_BLUET);
    }

    // =====================================================================================
    // Rosengarten mit Löwenbrunnen
    // =====================================================================================

    /**
     * Der Rosengarten (13 × 13): eine niedrige Hecke, vorn der Rosenbogen als Eingang; ein gepflasterter Weg um den Löwenbrunnen,
     * ringsum Rosensträucher, Pfingstrosen und Tulpen, zwei Bänke mit Blick auf den Brunnen.
     */
    static void roseGarden(PlanBuilder b) {
        b.foundation(-6, -6, 6, 6, s(Blocks.DIRT));
        BlockState paving = s(Blocks.STONE_BRICKS);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (ring == 6) {
                    boolean gap = x == 0 && z == -6;
                    b.set(x, -1, z, gap ? paving : s(Blocks.GRASS_BLOCK));
                    if (!gap) {
                        b.set(x, 0, z, hedge());
                    }
                } else if (ring == 3 || x == 0 && z < -3 || z == 0 && ring > 3) {
                    b.set(x, -1, z, paving);
                } else if (ring >= 4) {
                    b.set(x, -1, z, s(Blocks.GRASS_BLOCK));
                    rose(b, x, z);
                }
            }
        }
        fountain(b);
        // der Rosenbogen im Eingang; an den Ecken der Hecke Pfeiler mit Laternen (auf Laub hielten sie nicht)
        roseArch(b, 0, 0, -6);
        for (int x : new int[] {-6, 6}) {
            for (int z : new int[] {-6, 6}) {
                b.set(x, -1, z, s(Blocks.DIRT));
                b.set(x, 0, z, s(Blocks.STONE_BRICKS));
                b.standingLantern(x, 1, z, Blocks.LANTERN);
            }
        }
        // zwei Bänke an den Seiten, Blick zum Brunnen
        b.set(-5, 0, 0, seat(ModBlocks.OAK_BENCH.get(), Direction.EAST));
        b.set(5, 0, 0, seat(ModBlocks.OAK_BENCH.get(), Direction.WEST));
        b.entranceAt(0, 0, -7);
    }

    /** Die Beete rings um den Weg: Rosensträucher, an den Ecken Pfingstrosen, dazwischen Tulpen. */
    private static void rose(PlanBuilder b, int x, int z) {
        if (Math.abs(x) == 5 && Math.abs(z) == 5) {
            tallPlant(b, x, 0, z, Blocks.PEONY);
        } else if ((x + z & 1) == 0) {
            tallPlant(b, x, 0, z, Blocks.ROSE_BUSH);
        } else {
            Block[] tulips = {Blocks.RED_TULIP, Blocks.PINK_TULIP, Blocks.WHITE_TULIP};
            b.set(x, 0, z, s(tulips[Math.floorMod(x * 3 + z * 7, tulips.length)]));
        }
    }

    /**
     * Der Löwenbrunnen in der Mitte (5 × 5): ein Becken aus Steinziegeln voll Wasser, in seiner Mitte auf einem Sockel ein Löwe aus
     * Kalzit, der zum Eingang schaut; auf den Ecken des Beckens Töpfe mit roten Tulpen. (Fallendes Wasser wäre in Minecraft ein
     * ganzer blauer Block – der stille Spiegel ist schöner.)
     */
    private static void fountain(PlanBuilder b) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                b.set(x, -1, z, s(Blocks.STONE_BRICKS));
                boolean rim = Math.abs(x) == 2 || Math.abs(z) == 2;
                b.set(x, 0, z, rim ? s(Blocks.STONE_BRICKS) : s(Blocks.WATER));
            }
        }
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 2}) {
                b.set(x, 1, z, s(Blocks.POTTED_RED_TULIP));
            }
        }
        b.set(0, 0, 0, s(Gardens.STATUE_PEDESTAL.get()));
        tallDecor(b, 0, 1, 0, Gardens.LION_STATUE.get(), Direction.NORTH);
    }

    // =====================================================================================
    // Heckengarten
    // =====================================================================================

    /**
     * Der Heckengarten (15 × 15): eine mannshohe Hecke mit einem Durchlass, drinnen breite Kieswege über Kreuz und vier
     * Parterres aus niedrigen Buchshecken mit Blumen, in der Mitte ein Ritter aus Kalzit auf seinem Sockel, an dessen Ecken
     * Formschnittkugeln; Formschnittkegel am Eingang, eine Bank am Ende des Wegs.
     */
    static void hedgeGarden(PlanBuilder b) {
        b.foundation(-7, -7, 7, 7, s(Blocks.DIRT));
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                boolean rim = Math.abs(x) == 7 || Math.abs(z) == 7;
                if (rim) {
                    boolean gap = x == 0 && z == -7;
                    b.set(x, -1, z, s(gap ? Blocks.GRAVEL : Blocks.GRASS_BLOCK));
                    if (!gap) {
                        b.set(x, 0, z, hedge());
                        b.set(x, 1, z, hedge());
                    }
                    continue;
                }
                if (Math.abs(x) <= 1 || Math.abs(z) <= 1) {
                    b.set(x, -1, z, s(Blocks.GRAVEL));
                    continue;
                }
                b.set(x, -1, z, s(Blocks.GRASS_BLOCK));
                parterre(b, x, z);
            }
        }
        // die Statue in der Mitte, Blick zum Eingang; Formschnittkugeln an den Ecken des Platzes
        b.set(0, 0, 0, s(Gardens.STATUE_PEDESTAL.get()));
        tallDecor(b, 0, 1, 0, Gardens.KNIGHT_STATUE.get(), Direction.NORTH);
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                b.set(x, 0, z, s(Gardens.TOPIARY_BALL.get()));
            }
        }
        // der Durchlass zwischen zwei bemoosten Pfeilern mit Laternen, dahinter zwei Formschnittkegel
        for (int x : new int[] {-1, 1}) {
            b.set(x, -1, -7, s(Blocks.DIRT));
            b.fill(x, 0, -7, x, 1, -7, s(Blocks.MOSSY_STONE_BRICKS));
            b.standingLantern(x, 2, -7, Blocks.LANTERN);
            tallDecor(b, x, 0, -6, Gardens.TOPIARY_CONE.get(), Direction.NORTH);
        }
        // hinten eine Bank mit Blick auf die Statue, daneben Etagenformschnitte
        b.set(0, 0, 6, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        for (int x : new int[] {-1, 1}) {
            tallDecor(b, x, 0, 6, Gardens.TOPIARY_TIERS.get(), Direction.NORTH);
        }
        b.entranceAt(0, 0, -8);
    }

    /** Ein Parterre (5 × 5 je Viertel): außen eine niedrige Hecke, innen Blumen, in der Mitte eine andere. */
    private static void parterre(PlanBuilder b, int x, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        if (ax == 2 || ax == 6 || az == 2 || az == 6) {
            b.set(x, 0, z, hedge());
            return;
        }
        boolean middle = ax == 4 && az == 4;
        Block[][] flowers = {
                {Blocks.CORNFLOWER, Blocks.LILY_OF_THE_VALLEY},    // vorn links
                {Blocks.RED_TULIP, Blocks.OXEYE_DAISY},             // vorn rechts
                {Blocks.ALLIUM, Blocks.AZURE_BLUET},                // hinten links
                {Blocks.PINK_TULIP, Blocks.WHITE_TULIP}};           // hinten rechts
        Block[] pair = flowers[(x > 0 ? 1 : 0) + (z > 0 ? 2 : 0)];
        b.set(x, 0, z, s(middle ? pair[0] : pair[1]));
    }
}
