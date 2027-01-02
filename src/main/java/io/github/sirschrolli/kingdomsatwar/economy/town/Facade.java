package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.beam;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.cross;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.diagonal;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.frame;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.openTrapdoor;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.pane;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.plaster;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.stone;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet Wände aus Textzeilen (seit 1.0 Beta 17): Jede Zeile ist eine Lage, die oberste zuerst, jedes Zeichen ein Block. So sieht man im
 * Quelltext, wie die Wand aussieht – samt Balken, Fenstern und Gesimsen –, und eine zweite Schicht davor (Pfosten, Läden, Knaggen) gibt ihr
 * Tiefe. Die Zeichen stehen immer in Richtung wachsender Koordinaten (vorn und hinten x, an den Seiten z).
 *
 * <pre>
 * # Feldstein (gemischt)   W verwittertes Mauerwerk   S Quader        L Kalkstein     D dunkler Stein    B Ziegel
 * f x / Fachwerk           F X \ dunkles Fachwerk     p Kalkputz      c Lehmputz      q Q Bretter
 * | Pfosten                = Balken entlang           i t dunkler Pfosten und Balken  o Bleiglas         _ Luft
 * ^ Knagge aus Holz        v Steinkonsole             " Laden         h Zaun          ~ Busch            (Leerzeichen: nichts)
 * </pre>
 */
final class Facade {
    /** Was ein Zeichen an seiner Stelle bedeutet ({@code out} zeigt aus der Wand hinaus). */
    @FunctionalInterface
    interface Key {
        @Nullable BlockState at(int x, int y, int z, Direction out);
    }

    private final PlanBuilder b;
    private final Map<Character, Key> keys = new HashMap<>();

    Facade(PlanBuilder b) {
        this.b = b;
        this.key('#', Ornaments.FIELD).key('W', Ornaments.WEATHERED).key('S', stone()).key('L', Ornaments.LIME).key('D', Ornaments.DARK)
                .key('B', Ornaments.BRICK);
        this.key('f', frame()).key('x', cross()).key('/', diagonal());
        this.key('F', s(ModBlocks.DARK_TIMBER_FRAME.get())).key('X', s(ModBlocks.DARK_TIMBER_FRAME_CROSS.get()))
                .key('\\', s(ModBlocks.DARK_TIMBER_FRAME_DIAGONAL.get()));
        this.key('p', plaster()).key('c', s(ModBlocks.CLAY_PLASTER.base().get()));
        this.key('q', s(Blocks.SPRUCE_PLANKS)).key('Q', s(Blocks.DARK_OAK_PLANKS));
        this.key('|', beam(Direction.Axis.Y)).key('=', (x, y, z, out) -> beam(along(out)));
        this.key('i', PlanBuilder.log(Blocks.DARK_OAK_LOG, Direction.Axis.Y))
                .key('t', (x, y, z, out) -> PlanBuilder.log(Blocks.DARK_OAK_LOG, along(out)));
        this.key('o', pane()).key('_', s(Blocks.AIR));
        this.key('^', bracket(Blocks.SPRUCE_STAIRS)).key('v', bracket(ModBlocks.MEDIEVAL_STONE.stairs().get()));
        this.shutters(ModBlocks.GREEN_SHUTTERS.get());
        this.key('h', s(Blocks.SPRUCE_FENCE)).key('~', Blueprints.bush(Blocks.OAK_LEAVES));
    }

    /** Eine umgedrehte Treppe, die sich an die Wand lehnt: Knagge, Konsole oder Fensterbank. */
    static Key bracket(Block stairs) {
        return (x, y, z, out) -> PlanBuilder.stairs(stairs, out.getOpposite(), Half.TOP);
    }

    private static Direction.Axis along(Direction out) {
        return out.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
    }

    Facade key(char c, Key key) {
        this.keys.put(c, key);
        return this;
    }

    Facade key(char c, BlockState state) {
        return this.key(c, (x, y, z, out) -> state);
    }

    Facade key(char c, Ornaments.Mix mix) {
        return this.key(c, (x, y, z, out) -> mix.at(x, y, z));
    }

    /** Welche Läden {@code "} meint: Sie liegen aufgeklappt an der Wand dahinter. */
    Facade shutters(Block shutter) {
        return this.key('"', (x, y, z, out) -> openTrapdoor(shutter, out).setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF,
                (y & 1) == 0 ? Half.BOTTOM : Half.TOP));
    }

    /** Eine Säule desselben Zeichens bei (x, z) von y0 bis y1. */
    Facade set(int x, int y0, int z, int y1, char c) {
        for (int y = y0; y <= y1; y++) {
            this.b.set(x, y, z, this.keys.get(c).at(x, y, z, Direction.NORTH));
        }
        return this;
    }

    /** Wand vorn bei z, von x0 nach rechts; die oberste Zeile liegt auf Höhe {@code top}. */
    Facade front(int z, int x0, int top, String... rows) {
        return this.wall(Direction.NORTH, z, x0, top, rows);
    }

    Facade back(int z, int x0, int top, String... rows) {
        return this.wall(Direction.SOUTH, z, x0, top, rows);
    }

    /** Wand links bei x, von z0 nach hinten. */
    Facade left(int x, int z0, int top, String... rows) {
        return this.wall(Direction.WEST, x, z0, top, rows);
    }

    Facade right(int x, int z0, int top, String... rows) {
        return this.wall(Direction.EAST, x, z0, top, rows);
    }

    Facade wall(Direction out, int plane, int from, int top, String... rows) {
        boolean alongX = out.getAxis() == Direction.Axis.Z;
        for (int r = 0; r < rows.length; r++) {
            if (rows[r].length() != rows[0].length()) {
                throw new IllegalStateException("Ungleich lange Zeilen in einer Wand: \"" + rows[0] + "\" und \"" + rows[r] + "\"");
            }
            for (int i = 0; i < rows[r].length(); i++) {
                char c = rows[r].charAt(i);
                if (c == ' ') {
                    continue;
                }
                Key key = this.keys.get(c);
                if (key == null) {
                    throw new IllegalStateException("Unbekanntes Zeichen in einer Wand: " + c);
                }
                int x = alongX ? from + i : plane;
                int z = alongX ? plane : from + i;
                BlockState state = key.at(x, top - r, z, out);
                if (state != null) {
                    this.b.set(x, top - r, z, state);
                }
            }
        }
        return this;
    }
}
