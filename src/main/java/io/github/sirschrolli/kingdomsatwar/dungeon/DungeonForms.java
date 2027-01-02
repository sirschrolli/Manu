package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import java.util.List;
import java.util.Locale;

/**
 * Die Raumformen der Dungeons (seit 3.2.6): wie ein Raum gebaut ist – Höhe, Decke, Säulen, Galerien, Zwischengeschosse, Senken und
 * Podeste, Höhlen und Brücken. Die Form legt der Grundriss fest ({@link DungeonPlan}), gebaut wird sie von {@link DungeonBuilder}, die
 * Einrichtung ({@link DungeonFurnisher}) richtet sich nach ihr.
 *
 * <p>Jede Form hält sich an dieselbe Abmachung: Das Kreuz durch die Mitte eines Felds (drei breit, auf die Durchgänge zu) bleibt bis
 * vier Blöcke hoch frei, ebenso die vier Ecken (je drei mal drei, zwei Schritte von der Mauer) – dort steht die Einrichtung. Was die
 * Form baut, liegt an den Mauern, unter der Decke oder ab vier Blöcken über dem Boden (Galerien, Zwischengeschosse); nur wer die Mitte
 * für sich nimmt ({@link Form#center}), baut dort.
 */
public final class DungeonForms {
    private DungeonForms() {}

    /** Eine Raumform. */
    public enum Form {
        // ---- Kammern (ein Feld): alle halten die Ecken und das Kreuz frei
        /** Der gewohnte Kasten: Gesims, Wandpfeiler, Rippen unter der Decke. */
        BOX(7, false, false),
        /** Eine niedrige Kammer unter schweren Balken. */
        LOW(5, false, false),
        /** Eine hohe Kammer: doppeltes Gesims, hohe Wandpfeiler. */
        TALL(11, false, false),
        /** Ein Kreuzgewölbe: Bögen aus den Ecken zur Mitte, dort ein Schlussstein mit Kronleuchter. */
        CROSS_VAULT(9, false, false),
        /** Ein Tonnengewölbe: die Decke wölbt sich von zwei Seiten zur Mitte. */
        BARREL_VAULT(9, false, false),
        /** Eine Balkendecke aus dunklem Holz, an Ketten hängen Laternen. */
        BEAMS(7, false, false),
        /** Vier Säulen um die Mitte. */
        COLUMNS(8, false, false),
        /** Blendbögen an den Wänden (Arkaden). */
        ARCADE(9, false, false),
        /** Eine umlaufende Galerie auf halber Höhe, hinauf über eine Leiter. */
        GALLERY(13, false, true),
        /** Ein Zwischengeschoss über einer Seite, auf Balken, hinauf über eine Leiter. */
        MEZZANINE(11, false, true),
        /** Die Turmkammer: eine Wendeltreppe in der Mitte hinauf zu einer Plattform unter der hohen Decke. */
        TOWER(16, true, true),
        /** Eine Senke in der Mitte (eine Stufe tiefer). */
        SUNKEN(7, true, false),
        /** Ein Podest in der Mitte (eine Stufe höher). */
        DAIS(8, true, false),
        /** Eingestürzt: ein Loch in der Decke, darunter Schutt. */
        COLLAPSED(7, false, false),

        // ---- Hallen (mehrere Felder)
        /** Die Säulenhalle: zwei Reihen Säulen der Länge nach. */
        HALL_PILLARS(9, false, false),
        /** Die Halle mit Galerien an den langen Seiten (zwei Stockwerke). */
        HALL_GALLERIES(14, false, true),
        /** Das Kirchenschiff: hoch, mit Seitenschiffen hinter Bögen. */
        HALL_NAVE(15, false, false),
        /** Die Gruft unter niedrigen Gewölben, viele kurze Pfeiler. */
        HALL_CRYPT(6, false, false),
        /** Der Innenhof: in der Mitte ein Garten oder ein Brunnen unter hoher Decke, ringsum ein Kreuzgang. */
        COURT(14, true, false),
        /** Das Atrium des Turms: ein hoher Saal mit zwei umlaufenden Galerien übereinander. */
        ATRIUM(17, true, true),
        /** Der Bergfried der Zitadelle: hoch, die Treppe an den Wänden hinauf zu einer Galerie. */
        KEEP(16, true, true),

        // ---- Höhlen, Gänge, Brücken
        /** Eine Höhle: unregelmäßige Wände und Decke, Tropfsteine. */
        CAVE(8, false, false),
        /** Eine große Höhle (mehrere Felder). */
        CAVERN(12, false, false),
        /** Der gewohnte Gang (drei breit, vier hoch, zur Mitte und zu jedem Durchgang). */
        CORRIDOR(4, false, false),
        /** Ein breiter Gang mit Säulen (fünf breit, fünf hoch). */
        CORRIDOR_WIDE(5, false, false),
        /** Ein Gang, der in der Mitte eine Stufe hinab und wieder hinauf führt (eine kleine Krypta). */
        CORRIDOR_STEPS(5, false, false),
        /** Ein Gang mit eingestürzter Decke und Schutt. */
        CORRIDOR_RUBBLE(4, false, false),
        /** Ein Gang, in dem eine Brücke über eine Spalte führt. */
        CORRIDOR_CHASM(6, false, false),
        /** Ein Höhlengang. */
        TUNNEL(5, false, false),
        /** Eine Brücke über den Abgrund (zwischen den Inseln). */
        BRIDGE(4, false, false);

        public final int height;
        /** Nimmt die Form die Mitte des Felds (drei mal drei) für sich? */
        public final boolean center;
        /** Hat der Raum ein oberes Stockwerk (Galerie, Zwischengeschoss, Plattform)? */
        public final boolean upper;

        Form(int height, boolean center, boolean upper) {
            this.height = height;
            this.center = center;
            this.upper = upper;
        }

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static Form byId(int ordinal) {
            Form[] all = values();
            return all[Math.floorMod(ordinal, all.length)];
        }
    }

    /** Die Formen der Kammern (und der Wachräume, Schreine, Schatzkammern). */
    public static final List<Form> CHAMBERS = List.of(Form.BOX, Form.LOW, Form.TALL, Form.CROSS_VAULT, Form.BARREL_VAULT, Form.BEAMS, Form.COLUMNS,
            Form.ARCADE, Form.GALLERY, Form.MEZZANINE, Form.TOWER, Form.SUNKEN, Form.DAIS, Form.COLLAPSED);
    /** Die Formen der Hallen (zwei und mehr Felder). */
    public static final List<Form> HALLS = List.of(Form.HALL_PILLARS, Form.HALL_GALLERIES, Form.HALL_NAVE, Form.HALL_CRYPT);
    /** Die Formen der Gänge. */
    public static final List<Form> CORRIDORS = List.of(Form.CORRIDOR, Form.CORRIDOR_WIDE, Form.CORRIDOR_STEPS, Form.CORRIDOR_RUBBLE,
            Form.CORRIDOR_CHASM);
    /** Die Formen der Schatzkammern und Schreine (kleine Räume mit etwas in der Mitte: ohne Turm und Galerie). */
    public static final List<Form> SMALL = List.of(Form.BOX, Form.LOW, Form.CROSS_VAULT, Form.BARREL_VAULT, Form.BEAMS, Form.ARCADE, Form.DAIS);

    /** Wie viele Einrichtungen es je Raumart gibt (bei den Kammern je Dungeonart). */
    public static int furnishings(Kind kind) {
        return switch (kind) {
            case CHAMBER -> 8;
            case GUARD -> 4;
            case HALL -> 6;
            case TREASURE -> 3;
            case SHRINE -> 4;
            case SECRET -> 2;
            default -> 1;
        };
    }

    /** Die Formen, die eine Raumart (in dieser Bauform des Dungeons, mit so vielen Feldern) haben kann. */
    public static List<Form> forms(Kind kind, DungeonShape shape, int cells) {
        boolean caves = shape == DungeonShape.CAVES;
        return switch (kind) {
            case CHAMBER, GUARD -> caves ? List.of(Form.CAVE, Form.CAVE, Form.CAVE, Form.COLUMNS, Form.LOW, Form.COLLAPSED) : CHAMBERS;
            case HALL -> caves ? List.of(Form.CAVERN) : HALLS;
            case TREASURE, SHRINE, SECRET -> caves ? List.of(Form.CAVE, Form.LOW) : SMALL;
            case PASSAGE -> shape == DungeonShape.ISLANDS ? List.of(Form.BRIDGE) : caves ? List.of(Form.TUNNEL) : CORRIDORS;
            case TRAP -> caves ? List.of(Form.CAVE) : cells > 1 ? List.of(Form.BOX, Form.TALL) : List.of(Form.BOX, Form.LOW, Form.TALL);
            case LAIR -> caves ? List.of(Form.CAVERN) : List.of(Form.HALL_PILLARS, Form.HALL_NAVE);
            // seit 3.3.1: die besonderen Räume – aus schlichten Kammern einer kleinen Form ohne etwas in der Mitte (in Höhlen: niedrig)
            case DARK, LIBRARY, ALTAR, WELL -> caves ? List.of(Form.LOW) : SMALL.stream().filter(f -> !f.center).toList();
            default -> List.of(Form.BOX);
        };
    }

    /** Hat jede Dungeonart (Gruft, Schmiede, Eis, Versunkenes) für diese Raumart ihre eigenen Einrichtungen? */
    public static boolean themed(Kind kind) {
        return kind == Kind.CHAMBER;
    }

    /** Die Hallen, die eine Bauform vorgibt (Innenhof, Atrium, Bergfried) und die Grotten: Sie haben ihre eigene, feste Einrichtung. */
    public static boolean fixedHall(Form form) {
        return form == Form.COURT || form == Form.ATRIUM || form == Form.KEEP || form == Form.CAVERN;
    }

    /** Wie viele Einrichtungen ein Raum dieser Art in dieser Form haben kann (die Fallenräume: ihre vier Fallen). */
    public static int furnishings(Kind kind, Form form) {
        if (kind == Kind.TRAP) {
            return 4;
        }
        return kind == Kind.HALL && fixedHall(form) ? 1 : furnishings(kind);
    }

    /** Woran man eine Raumvariante erkennt: Art, Form, Einrichtung (bei Fallenräumen die Falle) und bei Kammern die Dungeonart. */
    public static String variant(Kind kind, Form form, int furnish, DungeonTheme theme) {
        return kind + "/" + form + "/" + Math.floorMod(furnish, furnishings(kind, form)) + "/" + (themed(kind) ? theme.id() : "-");
    }

    /** Die Variante dieses Raums in einem Dungeon dieser Art. */
    public static String variant(DungeonPlan.Room room, DungeonTheme theme) {
        return variant(room.kind, room.form, room.kind == Kind.TRAP ? room.variant : room.furnish, theme);
    }

    /**
     * Alle Räume, die die Dungeons bauen können (ohne die zwölf Bauweisen mitzuzählen): je Raumart jede Form, die sie in irgendeiner
     * Bauform haben kann, mit jeder ihrer Einrichtungen – bei den Kammern mit denen jeder der vier Dungeonarten; die Fallenräume mit
     * jeder ihrer vier Fallen; dazu die Hallen, die eine Bauform vorgibt.
     */
    public static java.util.Set<String> variants() {
        java.util.Set<String> all = new java.util.HashSet<>();
        for (DungeonShape shape : DungeonShape.values()) {
            for (Kind kind : Kind.values()) {
                for (int cells : new int[] {1, 2, 4}) {
                    for (Form form : forms(kind, shape, cells)) {
                        for (int furnish = 0; furnish < furnishings(kind, form); furnish++) {
                            for (DungeonTheme theme : DungeonTheme.values()) {
                                all.add(variant(kind, form, furnish, theme));
                            }
                        }
                    }
                }
            }
        }
        for (Form form : List.of(Form.COURT, Form.ATRIUM, Form.KEEP)) {
            all.add(variant(Kind.HALL, form, 0, DungeonTheme.CRYPT));
        }
        return all;
    }

    /** Wie viele verschiedene Räume die Dungeons bauen können ({@link #variants()}). */
    public static int variantCount() {
        return variants().size();
    }
}
