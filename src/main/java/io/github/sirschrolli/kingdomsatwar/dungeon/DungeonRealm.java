package io.github.sirschrolli.kingdomsatwar.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Wo in den Welten der Dungeons alles liegt (seit 3.2.5; seit 3.2.6 für gigantische Dungeons: bis zu 20 × 20 Felder und sieben
 * Ebenen, Räume bis siebzehn Blöcke hoch). Jeder Dungeon hat eine Nummer; in der Welt seiner Art liegt sein Raster um die Mitte
 * (Nummer × {@link #SPACING}, 0). Die Felder sind {@link #CELL} Blöcke weit (die Mauern dazwischen gehören beiden Nachbarn), die Ebenen
 * {@link #FLOOR_PITCH} Blöcke übereinander – die oberste mit dem ersten freien Block bei {@link #TOP_Y}, jede weitere tiefer. Platz ist
 * für das größte Raster ({@link DungeonPlan#MAX_GRID}); kleinere füllen ihn von der Nordwestecke aus.
 */
public final class DungeonRealm {
    public static final int SPACING = 1024;
    public static final int CELL = 14;
    public static final int FLOOR_PITCH = 24;
    public static final int TOP_Y = 224;
    /** Halbe Breite des größten Rasters (von der Mitte bis zur Außenmauer). */
    public static final int HALF = DungeonPlan.MAX_GRID * CELL / 2;
    /** Wer tiefer fällt (unter die unterste mögliche Ebene), wird aufgefangen. */
    public static final int VOID_Y = TOP_Y - DungeonPlan.MAX_FLOORS * FLOOR_PITCH - 20;

    private DungeonRealm() {}

    /** Ist das die Welt einer Dungeonart? */
    public static boolean is(Level level) {
        return DungeonTheme.of(level.dimension()) != null;
    }

    /** Die Nummer des Dungeons, in dessen Bereich dieser Punkt liegt. */
    public static int index(double x) {
        return Math.floorDiv((int) Math.floor(x) + SPACING / 2, SPACING);
    }

    /** Die nordwestliche Ecke des Rasters (Außenmauer, Höhe 0) des Dungeons mit dieser Nummer. */
    public static BlockPos corner(int index) {
        return new BlockPos(index * SPACING - HALF, 0, -HALF);
    }

    /** Der erste freie Block über dem Boden der Ebene {@code floor}. */
    public static int floorY(int floor) {
        return TOP_Y - floor * FLOOR_PITCH;
    }

    /** Die Mitte des Felds (i, j) der Ebene {@code floor} – auf Höhe des Bodens (erster freier Block). */
    public static BlockPos cellCenter(int index, int floor, int i, int j) {
        BlockPos corner = corner(index);
        return new BlockPos(corner.getX() + i * CELL + CELL / 2, floorY(floor), corner.getZ() + j * CELL + CELL / 2);
    }

    /** Auf welcher Ebene liegt diese Höhe (−1: auf keiner)? */
    public static int floorOf(double y) {
        for (int f = 0; f < DungeonPlan.MAX_FLOORS; f++) {
            int base = floorY(f);
            if (y >= base - 2 && y < base + FLOOR_PITCH - 2) {
                return f;
            }
        }
        return -1;
    }

    /** Das Feld (i, j), in dem dieser Punkt liegt – oder {@code null} außerhalb des Rasters. */
    public static int @Nullable [] cell(int index, double x, double z) {
        BlockPos corner = corner(index);
        int i = Math.floorDiv((int) Math.floor(x) - corner.getX(), CELL);
        int j = Math.floorDiv((int) Math.floor(z) - corner.getZ(), CELL);
        if (i < 0 || j < 0 || i >= DungeonPlan.MAX_GRID || j >= DungeonPlan.MAX_GRID) {
            return null;
        }
        return new int[] {i, j};
    }

    /** Der Raum, in dem dieser Punkt liegt – oder {@code null}. */
    public static DungeonPlan.@Nullable Room room(DungeonPlan plan, int index, double x, double y, double z) {
        int floor = floorOf(y);
        int[] cell = cell(index, x, z);
        return floor < 0 || cell == null ? null : plan.roomAt(floor, cell[0], cell[1]);
    }
}
