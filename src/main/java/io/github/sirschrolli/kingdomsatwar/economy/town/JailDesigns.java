package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.barrel;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.beam;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bracketLantern;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.stone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.wallBanner;

import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.RoofShape;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Der Kerker der Siedlung (seit 3.2.4): ein gedrungenes Haus aus dunklem Stein unter einem Schieferdach, vorn die Wachstube mit dem
 * Pult des Kerkermeisters, hinten drei Zellen hinter Eisengittern – jede mit einer eisernen Tür, einer Pritsche, einem Eimer und
 * einer Kette an der Decke, oben ein vergittertes Fensterchen. Wie bei {@link Blueprints}: vorn ist −z, y = 0 ist der Fußboden.
 */
final class JailDesigns {
    private JailDesigns() {}

    /** Wo die Zellen liegen: ihre Mitten in x (die Tür im Gitter, die Pritsche hinten links). */
    static final int[] CELLS = {-4, 0, 4};

    static void jail(PlanBuilder b) {
        BlockState wall = s(ModBlocks.DARK_STONE_BRICKS.base().get());
        BlockState trim = stone();
        BlockState bars = s(Blocks.IRON_BARS);
        b.foundation(-6, -4, 6, 4, trim);
        b.fill(-6, 0, -4, 6, 0, 4, trim);
        // die Wachstube auf Brettern, die Zellen und der Gang auf Feldstein und Moos
        b.fill(-5, 0, -3, 5, 0, -1, s(Blocks.SPRUCE_PLANKS));
        for (int x = -5; x <= 5; x++) {
            b.set(x, 0, 0, s(Blocks.COBBLESTONE));
            for (int z = 2; z <= 3; z++) {
                b.set(x, 0, z, s(Math.floorMod(x * 7 + z * 3, 4) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE));
            }
        }
        b.ring(-6, -4, 6, 4, 1, 4, wall);
        b.air(-5, 1, -3, 5, 4, 3);
        for (int x : new int[] {-6, 6}) {
            for (int z : new int[] {-4, 4}) {
                b.fill(x, 1, z, x, 4, z, trim);
            }
        }
        // über Wachstube und Gang offen bis unter den First (ein Zugbalken trägt die Laternen), über den Zellen eine niedrige
        // Bretterdecke auf einem Balken
        b.fill(-5, 5, -2, 5, 5, -2, beam(Direction.Axis.X));
        b.fill(-5, 5, 1, 5, 5, 1, beam(Direction.Axis.X));
        b.fill(-5, 5, 2, 5, 5, 3, s(Blocks.SPRUCE_PLANKS));
        b.roof(RoofShape.GABLE_X, -6, -4, 6, 4, 5, ModBlocks.DARK_SLATE_SHINGLES, wall);
        b.roofs();
        // die Laterne über dem Gang hängt an einer langen Kette vom First
        for (int y = 5; y < b.roofTop(0, 0); y++) {
            b.set(0, y, 0, Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
        }
        // ein Kamin aus hellem Stein hinten auf dem Dach, höher als der First
        for (int y = 6; y <= 12; y++) {
            b.set(-4, y, 3, trim);
        }
        b.set(-4, 13, 3, PlanBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));

        // die Zellen: Trennwände, vorn ein Gitter mit einer eisernen Tür, die Pritsche an der Rückwand, Eimer, Kette, Fensterchen
        for (int x : new int[] {-2, 2}) {
            b.fill(x, 1, 1, x, 4, 3, wall);
        }
        for (int x = -5; x <= 5; x++) {
            if (x == -2 || x == 2) {
                continue;
            }
            b.fill(x, 1, 1, x, 3, 1, bars);
            b.set(x, 4, 1, trim);
        }
        for (int cx : CELLS) {
            // die Pritsche hinten links (vom Gang aus durchs Gitter zu sehen, nicht hinter der Tür), rechts der Eimer unter der Kette
            b.door(cx, 1, 1, Blocks.IRON_DOOR, Direction.SOUTH);
            b.set(cx - 1, 1, 3, seat(Jails.PRISON_BUNK.get(), Direction.NORTH));
            b.set(cx + 1, 1, 3, s(Blocks.CAULDRON));
            b.set(cx + 1, 4, 2, Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
            b.set(cx + 1, 3, 2, Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
            b.set(cx, 3, 4, bars);
        }

        // die Wachstube: das Pult des Kerkermeisters (er sitzt dahinter, das Buch zur Tür gewandt), gegenüber Tisch, Fässer und Waffen
        b.set(-4, 1, -2, facing(Jails.JAIL_LEDGER.get(), Direction.EAST));
        b.set(-5, 1, -2, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(-5, 1, -3, barrel(Direction.UP));
        b.set(-5, 2, -3, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 2));
        b.set(5, 1, -2, ModBlocks.OAK_TABLE.get());
        b.set(4, 1, -2, seat(ModBlocks.OAK_BENCH.get(), Direction.EAST));
        b.set(5, 2, -2, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
        b.set(5, 1, -3, barrel(Direction.UP));
        b.set(5, 1, -1, barrel(Direction.UP));
        b.set(5, 2, -1, s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
        b.set(5, 3, -3, wallBanner(Blocks.WALL_BANNER.black(), Direction.WEST));
        b.hangingLantern(-3, 4, -2, ModBlocks.STEEL_LANTERN.get());
        b.hangingLantern(3, 4, -2, ModBlocks.STEEL_LANTERN.get());
        b.hangingLantern(0, 4, 0, ModBlocks.STEEL_LANTERN.get());

        // vorn: die Tür mit zwei Laternen, vergitterte Fenster; seitlich und hinten schmale Fenster
        b.door(0, 1, -4, ModBlocks.CASTLE_DOOR.get(), Direction.SOUTH);
        bracketLantern(b, -2, 2, -4, Direction.NORTH, ModBlocks.STEEL_LANTERN.get());
        bracketLantern(b, 2, 2, -4, Direction.NORTH, ModBlocks.STEEL_LANTERN.get());
        for (int x : new int[] {-4, 4}) {
            b.set(x, 2, -4, bars);
            b.set(x, 3, -4, bars);
        }
        for (int x : new int[] {-6, 6}) {
            b.set(x, 2, -2, bars);
            b.set(x, 3, -2, bars);
        }
        // eine breite Steinstufe vor der Tür
        for (int x = -1; x <= 1; x++) {
            Blueprints.step(b, x, -5, Direction.SOUTH, ModBlocks.DARK_STONE_BRICKS.stairs().get());
        }
        b.entranceAt(0, 0, -6);
    }
}
