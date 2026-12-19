package io.github.sirschrolli.kingdomsatwar.dungeon;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Wie ein Dungeon aufgebaut ist (seit 3.2.6) – jeder hat eine dieser acht Bauformen, der Samen wählt sie. Alle haben dasselbe Gerüst
 * (Felder, Durchgänge, Wächterhallen, Treppen; siehe {@link DungeonPlan}), aber sie fühlen sich ganz verschieden an.
 */
public enum DungeonShape {
    /** Ein Netz aus Räumen, das vom Eingang aus wächst: Zweige, Rundwege, Hallen. */
    NET(12, 20, 3, 7),
    /** Ein Irrgarten aus Gängen: lange Wege, viele Sackgassen, darin wenige Kammern. */
    LABYRINTH(14, 20, 3, 6),
    /** Ein Ring von Räumen um einen großen Innenhof in der Mitte, nach außen verzweigt. */
    RING(13, 19, 3, 6),
    /** Ein Turm in die Tiefe: kleine Ebenen um ein hohes Atrium, aber viele davon. */
    TOWER(7, 9, 5, 7),
    /** Ein Höhlensystem: verwinkelte Höhlen und Tunnel, große Grotten, viele Wege. */
    CAVES(12, 18, 3, 6),
    /** Ein Palast: eine Achse aus Hallen, links und rechts spiegelgleiche Flügel und Höfe. */
    PALACE(13, 19, 3, 6),
    /** Eine Zitadelle: Ringe aus Mauern um einen Bergfried, nur wenige Tore von Ring zu Ring. */
    CITADEL(13, 19, 3, 6),
    /** Inseln im Abgrund: Räume auf Felsen über der Leere, verbunden durch schmale Brücken. */
    ISLANDS(11, 19, 3, 6);

    /** Kleinste und größte Seitenlänge (Felder) und wie viele Ebenen. */
    public final int minGrid;
    public final int maxGrid;
    public final int minFloors;
    public final int maxFloors;

    DungeonShape(int minGrid, int maxGrid, int minFloors, int maxFloors) {
        this.minGrid = minGrid;
        this.maxGrid = maxGrid;
        this.minFloors = minFloors;
        this.maxFloors = maxFloors;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public Component displayName() {
        return Component.translatable("dungeon.kingdomsatwar.shape." + this.id());
    }
}
