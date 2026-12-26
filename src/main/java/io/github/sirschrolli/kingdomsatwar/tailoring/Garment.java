package io.github.sirschrolli.kingdomsatwar.tailoring;

import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;

/**
 * Die Kleidung aus der Schneiderei (seit 2.2): Kapuze, Wappenrock und Umhang. Jedes Stück hat seine Farbe (gefärbt wie Leder)
 * und – vom {@link TailorTableBlock Schneidertisch} – das Wappen eines Banners; getragen wird es auf seinem Zubehörplatz.
 */
public enum Garment {
    /** Die Kapuze: um den Kopf, hinten ein Zipfel, auf den Schultern ein kurzer Kragen. In der Farbe des Wappens. */
    HOOD("hood", AccessorySlot.HOOD, 0x6E4F33),
    /** Der Wappenrock: vorn und hinten eine Bahn mit dem Wappen, über der Rüstung. */
    TABARD("tabard", AccessorySlot.TABARD, 0xE8E0CC),
    /** Der Umhang: von den Schultern bis zu den Kniekehlen, mit dem Wappen auf dem Rücken; er weht im Lauf. */
    CLOAK("cloak", AccessorySlot.CLOAK, 0x8A2B2B);

    private final String id;
    private final AccessorySlot slot;
    private final int color;

    Garment(String id, AccessorySlot slot, int color) {
        this.id = id;
        this.slot = slot;
        this.color = color;
    }

    public String id() {
        return this.id;
    }

    public AccessorySlot slot() {
        return this.slot;
    }

    /** Die Farbe ungefärbt. */
    public int defaultColor() {
        return this.color;
    }
}
