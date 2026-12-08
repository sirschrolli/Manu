package io.github.sirschrolli.kingdomsatwar.temple;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * Die Zeichen der Symbolsteine im Fallentempel (seit 3.3.0): in Gold eingelegt in ein Feld aus Lapis. Ein Symbolstein zeigt eines
 * davon; ein Zug weiter dreht ihn zum nächsten.
 */
public enum Glyph implements StringRepresentable {
    SUN, MOON, STAR, EYE, SERPENT, SCARAB;

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Das nächste Zeichen (nach dem Skarabäus wieder die Sonne). */
    public Glyph next() {
        return values()[(this.ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return this.id();
    }
}
