package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import java.util.Locale;

/**
 * Die Gebäude eines Dorfs mit ihrer Grundfläche (Breite × Tiefe; vorn liegt die Tür zur Straße) und ihrer Bauhöhe über
 * dem Fußboden. {@code outskirts}: gehört an den Dorfrand (Felder, Mühle, Scheune, Schafweide, Fischerhütte).
 */
public enum VillageBuilding {
    HOUSE_SMALL(7, 7, 11, false),
    HOUSE(9, 9, 15, false),
    HOUSE_LARGE(11, 9, 17, false),
    SMITHY(11, 9, 13, false),
    BAKERY(9, 9, 14, false),
    TAVERN(13, 11, 17, false),
    CHAPEL(9, 15, 22, false),
    SCRIPTORIUM(9, 9, 15, false),
    MAP_HOUSE(7, 9, 14, false),
    HERB_HOUSE(9, 9, 13, false),
    BUTCHERY(9, 7, 12, false),
    TANNERY(9, 9, 12, false),
    MASONRY(11, 9, 12, false),
    BOWYER(9, 9, 13, false),
    /** Söldnerhaus: vorn der Übungshof mit der Söldnertafel, hinten Schankraum und Schlafsaal. */
    MERCENARY_HALL(13, 11, 17, false),
    /** Herberge (seit 3.2.6): Schankstube mit dem Gästebuch, oben vier Gästezimmer, daneben der Stall ({@link VillageInn}). */
    INN(17, 11, 19, false),
    SHEEPFOLD(13, 11, 11, true),
    FIELD(11, 13, 5, true),
    BARN(11, 9, 14, true),
    WINDMILL(9, 9, 26, true),
    WATCHTOWER(5, 5, 17, true),
    /** Fischerhütte am Ufer: vorn die Hütte, hinten ein Steg ins Wasser. */
    FISHING_HUT(7, 10, 10, true),
    MARKET_STALL(5, 4, 6, false),
    /** Friedhof eines Vampirdorfs (seit 2.1): Grabsteine, eine kleine Gruft, ein toter Baum, Seelenlaternen. */
    GRAVEYARD(11, 13, 9, true),
    // seit 1.0 Beta 17 – es gibt sie nur als gezeichnete Entwürfe und nicht in jeder Bauweise (siehe VillagePlans); die Maße sind ungefähre
    /** Bauernhof: Wohnhaus, Stall und Hof hinter einem Tor. */
    FARMSTEAD(17, 14, 15, true),
    /** Obstwiese: Bäume in Reihen, Leitern, Körbe, Bienenstöcke. */
    ORCHARD(13, 13, 8, true),
    /** Weinberg: Reben an Spalieren, ein Fass, eine Kiepe. */
    VINEYARD(13, 17, 7, true),
    /** Gemähte Wiese mit Heuhaufen, manchmal mit Pferden. */
    HAYFIELD(13, 11, 7, true),
    /** Markthalle: offene Bögen, darunter die Stände der Händler. */
    MARKET_HALL(15, 9, 20, false),
    /** Speicher mit Ladekran. */
    STOREHOUSE(11, 13, 16, false),
    /** Stollen der Bergleute im Fels. */
    MINE(15, 17, 14, true),
    /** Sägewerk der Holzfäller. */
    SAWMILL(13, 13, 12, true),
    /** Winzerhaus mit Kelter und Keller. */
    WINERY(15, 14, 15, false),
    /** Räucherhaus der Fischer: Netze, Fässer, Fische im Rauch. */
    SMOKEHOUSE(9, 9, 12, false),
    /** Kloster: vier Flügel um einen Kreuzgang, darin ein Kräutergarten. */
    CLOISTER(27, 25, 24, false),
    /** Kleiner Garten für alle: Beete, Hecken, Bänke. */
    GARDEN(13, 13, 5, false);

    public final int width;
    public final int depth;
    public final int height;
    public final boolean outskirts;

    VillageBuilding(int width, int depth, int height, boolean outskirts) {
        this.width = width;
        this.depth = depth;
        this.height = height;
        this.outskirts = outskirts;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Gibt es dieses Gebäude nur als gezeichneten Entwurf (seit 1.0 Beta 17), also nicht in jeder Bauweise? */
    public boolean drawn() {
        return this.ordinal() > GRAVEYARD.ordinal();
    }

    /** Arbeiten hier Leute, die anderswo wohnen (Markthalle, Speicher, Stollen)? */
    public boolean market() {
        return this == MARKET_HALL || this == STOREHOUSE || this == MINE;
    }

    /** Flächen ohne Haus: Felder, Wiesen, Gärten – sie brauchen keinen Weg vor dem Tor. */
    public boolean land() {
        return this == FIELD || this == GRAVEYARD || this == ORCHARD || this == VINEYARD || this == HAYFIELD || this == GARDEN;
    }
}
