package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.barrel;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bush;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.litCampfire;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.openTrapdoor;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;

import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Zierrat für die schöneren Entwürfe (seit 1.0 Beta 17): gemischtes Mauerwerk, rauchende Schornsteine, Kamine an der Außenwand, Vordächer,
 * Gärten, Wege, Holzstöße und Einrichtung. Wie bei {@link Blueprints}: vorn ist −z, y = 0 ist die Lage über dem Gelände.
 */
final class Ornaments {
    private Ornaments() {}

    /** Ein Gemisch von Steinen: Welcher an einer Stelle liegt, hängt nur von der Stelle ab (so gleicht jeder Bau dem Plan). */
    record Mix(BlockState... states) {
        BlockState at(int x, int y, int z) {
            int h = x * 73428767 ^ y * 912931 ^ z * 42317861;
            h ^= h >>> 13;
            h *= 0x5bd1e995;
            h ^= h >>> 15;
            return this.states[Math.floorMod(h, this.states.length)];
        }
    }

    private static BlockState of(BuildingSet set) {
        return s(set.base().get());
    }

    /** Feldstein mit Bruchstein, ein paar Quadern und etwas Moos. */
    static final Mix FIELD = new Mix(of(ModBlocks.ROUGH_FIELDSTONE), of(ModBlocks.ROUGH_FIELDSTONE), of(ModBlocks.ROUGH_FIELDSTONE),
            of(ModBlocks.ROUGH_FIELDSTONE), s(Blocks.COBBLESTONE), s(Blocks.COBBLESTONE), of(ModBlocks.MEDIEVAL_STONE), s(Blocks.STONE),
            of(ModBlocks.MOSSY_WALL_STONES));
    /** Verwittertes Mauerwerk mit Rissen und einzelnen helleren Steinen. */
    static final Mix WEATHERED = new Mix(of(ModBlocks.WEATHERED_STONE_BRICKS), of(ModBlocks.WEATHERED_STONE_BRICKS), of(ModBlocks.WEATHERED_STONE_BRICKS),
            of(ModBlocks.WEATHERED_STONE_BRICKS), s(Blocks.STONE_BRICKS), s(Blocks.STONE_BRICKS), of(ModBlocks.MEDIEVAL_STONE),
            s(Blocks.CRACKED_STONE_BRICKS), s(Blocks.ANDESITE));
    /** Heller Kalkstein, hier und da ein grauer Stein. */
    static final Mix LIME = new Mix(of(ModBlocks.LIMESTONE_BRICKS), of(ModBlocks.LIMESTONE_BRICKS), of(ModBlocks.LIMESTONE_BRICKS),
            of(ModBlocks.LIMESTONE_BRICKS), of(ModBlocks.LIMESTONE_BRICKS), of(ModBlocks.LIMESTONE_BRICKS), s(Blocks.CALCITE),
            of(ModBlocks.HEWN_SANDSTONE));
    /** Dunkler Stein für Wehrbauten. */
    static final Mix DARK = new Mix(of(ModBlocks.DARK_STONE_BRICKS), of(ModBlocks.DARK_STONE_BRICKS), of(ModBlocks.DARK_STONE_BRICKS),
            of(ModBlocks.DARK_STONE_BRICKS), s(Blocks.DEEPSLATE_BRICKS), s(Blocks.CRACKED_DEEPSLATE_BRICKS), s(Blocks.STONE_BRICKS));
    /** Ziegel, dazwischen gebrannter Ton. */
    static final Mix BRICK = new Mix(s(Blocks.BRICKS), s(Blocks.BRICKS), s(Blocks.BRICKS), s(Blocks.BRICKS), s(Blocks.BRICKS), s(Blocks.GRANITE));
    /** Ein Weg: festgetretene Erde, Kies und grobe Erde. */
    static final Mix PATH = new Mix(s(Blocks.DIRT_PATH), s(Blocks.DIRT_PATH), s(Blocks.DIRT_PATH), s(Blocks.GRAVEL), s(Blocks.COARSE_DIRT));
    /** Ein gepflasterter Hof. */
    static final Mix PAVING = new Mix(s(Blocks.COBBLESTONE), s(Blocks.COBBLESTONE), s(Blocks.STONE_BRICKS), s(Blocks.ANDESITE),
            of(ModBlocks.ROUGH_FIELDSTONE), s(Blocks.GRAVEL));

    /**
     * Was wie ein Haufen Kohle und wie rohes Eisen aussieht. Echte Kohle- und Eisenblöcke kosteten die Siedlung je einen Stein – wer das Haus
     * abrisse, hätte neun Klumpen je Block gewonnen.
     */
    static final Block COAL = Blocks.CONCRETE_POWDER.black();
    static final Block IRON_LUMPS = Blocks.DRIPSTONE_BLOCK;

    /** Dachschmuck in Fichte (für rote und braune Ziegel, Schiefer) oder dunkler Eiche: Ortgang, sanfte Traufe, ein Block Überstand. */
    static PlanBuilder.Trim spruceTrim() {
        return new PlanBuilder.Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), Blocks.SPRUCE_SLAB, 1);
    }

    static PlanBuilder.Trim darkTrim() {
        return new PlanBuilder.Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), Blocks.DARK_OAK_SLAB, 1);
    }

    /** Dachschmuck aus dem Stoff des Dachs selbst, mit auslaufender Traufe. */
    static PlanBuilder.Trim plain(BuildingSet roof) {
        return new PlanBuilder.Trim(roof.stairs().get(), of(roof), roof.slab().get(), 1);
    }

    /** Eine Gaube braucht keine auslaufende Traufe. */
    static PlanBuilder.Trim small(PlanBuilder.Trim trim) {
        return new PlanBuilder.Trim(trim.stairs(), trim.ridge(), null, 1);
    }

    // =====================================================================================
    // Schornsteine
    // =====================================================================================

    /**
     * Schornstein von y0 bis y1; obendrauf ein Tontopf aus vier Brettern, in dem es glimmt: Der Rauch steigt sichtbar aus dem Haus.
     */
    static void chimney(PlanBuilder b, int x, int z, int y0, int y1, Mix mix) {
        for (int y = y0; y <= y1; y++) {
            b.set(x, y, z, mix.at(x, y, z));
        }
        smoke(b, x, y1 + 1, z);
    }

    /** Die Öffnung des Schornsteins: ein glimmendes Feuer hinter vier Klappen. */
    static void smoke(PlanBuilder b, int x, int y, int z) {
        b.set(x, y, z, litCampfire());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            b.set(x + side.getStepX(), y, z + side.getStepZ(), openTrapdoor(Blocks.DARK_OAK_TRAPDOOR, side));
        }
    }

    /**
     * Kamin an der Außenwand: vor der Wand bei {@code plane} (Richtung {@code out}) drei Blöcke breit um {@code center} von y0 bis
     * {@code shoulder}, dann mit zwei Schrägen schmaler und als Schornstein weiter bis {@code top}.
     */
    static void breast(PlanBuilder b, Direction out, int center, int plane, int y0, int shoulder, int top, Mix mix, Block stairs) {
        boolean alongX = out.getAxis() == Direction.Axis.Z;
        int p = plane + (alongX ? out.getStepZ() : out.getStepX());
        for (int i = -1; i <= 1; i++) {
            int x = alongX ? center + i : p;
            int z = alongX ? p : center + i;
            for (int y = y0; y <= shoulder; y++) {
                b.set(x, y, z, mix.at(x, y, z));
            }
            if (i != 0) {
                Direction up = alongX ? i < 0 ? Direction.EAST : Direction.WEST : i < 0 ? Direction.SOUTH : Direction.NORTH;
                b.set(x, shoulder + 1, z, PlanBuilder.stairs(stairs, up, Half.BOTTOM));
            }
        }
        chimney(b, alongX ? center : p, alongX ? p : center, shoulder + 1, top, mix);
    }

    // =====================================================================================
    // Vor dem Haus
    // =====================================================================================

    /** Vordach über der Tür: zwei Pfosten bei (x0, z) und (x1, z), darüber ein kleiner Giebel, der bis zur Wand bei {@code wall} reicht. */
    static void porch(PlanBuilder b, int x0, int x1, int z, int wall, int y, BlockState post, BuildingSet roof, BlockState gable, PlanBuilder.Trim trim) {
        for (int x : new int[] {x0, x1}) {
            b.fill(x, 0, z, x, y - 1, z, post);
        }
        b.roof(PlanBuilder.RoofShape.GABLE_Z, x0, z, x1, wall, y, roof, gable, small(trim));
    }

    /** Ein Weg vom Haus zum Rand des Plans: ersetzt die Erde unter der Lage 0. */
    static void path(PlanBuilder b, int x0, int z0, int x1, int z1, Mix mix) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                b.set(x, -1, z, mix.at(x, -1, z));
            }
        }
    }

    /** Rasen (für Gärten; darunter füllt das Fundament auf). */
    static void lawn(PlanBuilder b, int x0, int z0, int x1, int z1) {
        b.fill(x0, -1, z0, x1, -1, z1, s(Blocks.GRASS_BLOCK));
    }

    /** Ein Zaun rings um das Rechteck, mit einem Tor bei (gateX, gateZ), das nach {@code out} aufgeht. */
    static void fence(PlanBuilder b, int x0, int z0, int x1, int z1, Block fence, Block gate, int gateX, int gateZ, Direction out) {
        b.ring(x0, z0, x1, z1, 0, 0, s(fence));
        b.set(gateX, 0, gateZ, gate.defaultBlockState().setValue(FenceGateBlock.FACING, out));
    }

    /** Ein Beet: Blumen (oder Kräuter) reihum auf Erde. */
    static void bed(PlanBuilder b, int x0, int z0, int x1, int z1, Block... flowers) {
        int i = 0;
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                b.set(x, -1, z, s(Blocks.GRASS_BLOCK));
                b.set(x, 0, z, s(flowers[Math.floorMod(x * 3 + z * 5 + i, flowers.length)]));
            }
        }
    }

    /** Büsche am Fuß der Mauer. */
    static void shrubs(PlanBuilder b, Block leaves, int... xz) {
        for (int i = 0; i + 1 < xz.length; i += 2) {
            b.set(xz[i], 0, xz[i + 1], bush(leaves));
        }
    }

    /** Ein Stoß Brennholz entlang z bei x, {@code height} Lagen hoch, die Stirnseiten nach außen. */
    static void woodpileZ(PlanBuilder b, int x, int z0, int z1, int y, int height) {
        for (int h = 0; h < height; h++) {
            for (int z = z0 + (h > 1 ? 1 : 0); z <= z1; z++) {
                Block log = Math.floorMod(z * 5 + h * 3, 4) == 0 ? Blocks.BIRCH_LOG : Math.floorMod(z + h, 3) == 0 ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG;
                b.set(x, y + h, z, PlanBuilder.log(log, Direction.Axis.X));
            }
        }
    }

    static void woodpileX(PlanBuilder b, int z, int x0, int x1, int y, int height) {
        for (int h = 0; h < height; h++) {
            for (int x = x0 + (h > 1 ? 1 : 0); x <= x1; x++) {
                Block log = Math.floorMod(x * 5 + h * 3, 4) == 0 ? Blocks.BIRCH_LOG : Math.floorMod(x + h, 3) == 0 ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG;
                b.set(x, y + h, z, PlanBuilder.log(log, Direction.Axis.Z));
            }
        }
    }

    /** Eine Laterne, die an einer Kette unter (x, y, z) hängt. */
    static void chainLantern(PlanBuilder b, int x, int y, int z, int chain, Block lantern) {
        for (int i = 1; i <= chain; i++) {
            b.set(x, y - i, z, s(Blocks.IRON_CHAIN));
        }
        b.hangingLantern(x, y - chain - 1, z, lantern);
    }

    /** Strohpuppe zum Üben: Pfosten, Heuballen, Arme und ein Kürbiskopf, der nach {@code facing} schaut. */
    static void dummy(PlanBuilder b, int x, int y, int z, Direction facing) {
        b.set(x, y, z, s(Blocks.SPRUCE_FENCE));
        b.set(x, y + 1, z, s(Blocks.HAY_BLOCK));
        Direction side = facing.getClockWise();
        b.set(x + side.getStepX(), y + 1, z + side.getStepZ(), s(Blocks.SPRUCE_FENCE));
        b.set(x - side.getStepX(), y + 1, z - side.getStepZ(), s(Blocks.SPRUCE_FENCE));
        b.set(x, y + 2, z, facing(Blocks.CARVED_PUMPKIN, facing));
    }

    /** Zielscheibe auf einem Bock. */
    static void target(PlanBuilder b, int x, int y, int z) {
        b.set(x, y, z, s(Blocks.SPRUCE_FENCE));
        b.set(x, y + 1, z, s(Blocks.TARGET));
        b.set(x - 1, y, z, s(Blocks.HAY_BLOCK));
    }

    /** Ein Speerständer: eine flache Stufe, darauf ein aufgestellter Speer. */
    static void spear(PlanBuilder b, int x, int y, int z) {
        b.set(x, y, z, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
        b.set(x, y + 1, z, s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
    }

    /**
     * Eine Kuppel mit Halbmesser {@code r} um (cx, cz), deren unterste Lage bei y liegt: innen hohl, außen mit Treppen geglättet. Gibt die
     * Höhe der obersten Lage zurück.
     */
    static int dome(PlanBuilder b, int cx, int cz, int y, int r, BuildingSet set) {
        double outer = (r + 0.5) * (r + 0.5);
        double hollow = (r - 0.5) * (r - 0.5);
        for (int dy = 0; dy <= r; dy++) {
            double here = outer - dy * dy;
            double above = dy == r ? -1 : outer - (dy + 1) * (dy + 1);
            double inside = hollow - dy * dy;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int d = dx * dx + dz * dz;
                    if (d > here || d <= inside) {
                        continue;
                    }
                    if (d > above && dy < r) {
                        Direction up = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Direction.WEST : Direction.EAST
                                : dz > 0 ? Direction.NORTH : Direction.SOUTH;
                        b.set(cx + dx, y + dy, cz + dz, PlanBuilder.stairs(set.stairs().get(), up, Half.BOTTOM));
                    } else {
                        b.set(cx + dx, y + dy, cz + dz, of(set));
                    }
                }
            }
        }
        return y + r;
    }

    /** Spitze eines Turms: ein Knauf aus Zaun mit einer Wetterfahne. */
    static void finial(PlanBuilder b, int x, int y, int z) {
        b.set(x, y, z, s(Blocks.DARK_OAK_FENCE));
        b.set(x, y + 1, z, s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
    }

    /** Zinnenkranz ringsum auf Höhe y (die Zinnen schauen nach außen; Ecken aus {@code corner}). */
    static void battlements(PlanBuilder b, int x0, int z0, int x1, int z1, int y, Block battlement, BlockState corner) {
        for (int x = x0 + 1; x < x1; x++) {
            b.set(x, y, z0, facing(battlement, Direction.NORTH));
            b.set(x, y, z1, facing(battlement, Direction.SOUTH));
        }
        for (int z = z0 + 1; z < z1; z++) {
            b.set(x0, y, z, facing(battlement, Direction.WEST));
            b.set(x1, y, z, facing(battlement, Direction.EAST));
        }
        for (int x : new int[] {x0, x1}) {
            for (int z : new int[] {z0, z1}) {
                b.set(x, y, z, corner);
            }
        }
    }

    // =====================================================================================
    // Einrichtung
    // =====================================================================================

    static BlockState candles(int count) {
        return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, count);
    }

    /** Ein Tisch aus {@code length} Blöcken entlang x mit Bänken davor und dahinter, darauf {@code decor}. */
    static void tableX(PlanBuilder b, int x, int y, int z, int length, Block seat, BlockState... decor) {
        for (int i = 0; i < length; i++) {
            b.set(x + i, y, z, ModBlocks.OAK_TABLE.get());
            b.set(x + i, y, z - 1, seat(seat, Direction.SOUTH));
            b.set(x + i, y, z + 1, seat(seat, Direction.NORTH));
            if (i < decor.length && decor[i] != null) {
                b.set(x + i, y + 1, z, decor[i]);
            }
        }
    }

    /** Offener Kamin in einer Wandnische: links und rechts Mauer, darin das Feuer, darüber ein Sturz; {@code front} schaut in den Raum. */
    static void hearth(PlanBuilder b, int x, int y, int z, Direction front, Mix mix) {
        Direction side = front.getClockWise();
        for (int i = -1; i <= 1; i++) {
            int px = x + side.getStepX() * i;
            int pz = z + side.getStepZ() * i;
            for (int h = 0; h <= 2; h++) {
                if (i != 0 || h == 2) {
                    b.set(px, y + h, pz, mix.at(px, y + h, pz));
                }
            }
        }
        b.set(x, y, z, litCampfire().setValue(CampfireBlock.FACING, front));
        b.set(x, y + 1, z, s(Blocks.AIR));
    }

    /** Ein Wandbrett mit Dingen darauf: eine geschlossene Klappe, darüber {@code decor}. */
    static void shelf(PlanBuilder b, int x, int y, int z, BlockState decor) {
        b.set(x, y, z, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        b.set(x, y + 1, z, decor);
    }

    /** Ein Teppich. */
    static void rug(PlanBuilder b, int x0, int y, int z0, int x1, int z1, Block carpet) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                if (b.get(x, y, z) == null || b.get(x, y, z).isAir()) {
                    b.set(x, y, z, carpet);
                }
            }
        }
    }

    /** Küche in einer Reihe entlang x: Herd, Räucherofen, Fass, Kessel – so viele, wie {@code length} erlaubt. */
    static void kitchenX(PlanBuilder b, int x, int y, int z, int length, Direction front) {
        BlockState[] row = {facing(Blocks.FURNACE, front), facing(Blocks.SMOKER, front), barrel(Direction.UP), Blueprints.waterCauldron(),
                s(Blocks.CRAFTING_TABLE)};
        for (int i = 0; i < length; i++) {
            b.set(x + i, y, z, row[i % row.length]);
        }
    }
}
