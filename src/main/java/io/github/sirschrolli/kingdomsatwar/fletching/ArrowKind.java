package io.github.sirschrolli.kingdomsatwar.fletching;

import io.github.sirschrolli.kingdomsatwar.registry.Fletching;
import net.minecraft.world.item.Item;

/**
 * Die vier Pfeile des Pfeilmachers (seit 3.7.5). Die Reihenfolge ist die Nummer des Pfeils im Flug und im Spielstand – neue nur hinten
 * anhängen.
 */
public enum ArrowKind {
    /** Stahlspitze: ein schlanker, harter Bolzen – trifft härter (Grundschaden 3 statt 2, wie „Stärke I“). */
    STEEL("steel_arrow", 3.0),
    /** Silberspitze: trifft Untote, Werwesen und Schattenwesen doppelt so hart. */
    SILVER("silver_arrow", 2.0),
    /** Widerhaken: das Ziel blutet ({@link Bleeding}). */
    BARBED("barbed_arrow", 2.0),
    /** Brandsatz: brennt im Flug, setzt das Ziel in Brand, und beim Aufprall fängt rings alles Feuer. */
    FIRE("fire_arrow", 2.0);

    private final String id;
    private final double damage;

    ArrowKind(String id, double damage) {
        this.id = id;
        this.damage = damage;
    }

    /** Der Name des Gegenstands (und seines Bilds). */
    public String id() {
        return this.id;
    }

    /** Der Grundschaden (ein gewöhnlicher Pfeil: 2; der Schaden ist Grundschaden mal Tempo). */
    public double damage() {
        return this.damage;
    }

    /** Der Gegenstand dieses Pfeils. */
    public Item item() {
        return switch (this) {
            case STEEL -> Fletching.STEEL_ARROW.get();
            case SILVER -> Fletching.SILVER_ARROW.get();
            case BARBED -> Fletching.BARBED_ARROW.get();
            case FIRE -> Fletching.FIRE_ARROW.get();
        };
    }

    public static ArrowKind of(int ordinal) {
        ArrowKind[] all = values();
        return all[Math.floorMod(ordinal, all.length)];
    }
}
