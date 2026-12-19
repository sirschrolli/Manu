package io.github.sirschrolli.kingdomsatwar.glass;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/**
 * Die Muster der Buntglasfenster (seit 3.2.14). Jedes Muster hat ein Grundglas und ein Motiv, beide in den Farben, die der
 * Glasbläser wählt; dazu festes Gold, Klarglas und Blei (gezeichnet von {@code tools/glass_textures.py}). Die beiden Farben hier
 * sind die, in denen das Fenster im Kreativ-Tab liegt und mit denen die Werkbank es zeigt, solange kein Farbstoff bereitliegt.
 */
public enum WindowPattern implements StringRepresentable {
    /** Rosette: ein Rad aus vier Blättern mit weißen Strahlen, goldene Nabe, ringsum der Kreis. */
    ROSE(DyeColor.BLUE, DyeColor.RED),
    /** Lilie: die Wappenlilie mit goldenem Band. */
    LILY(DyeColor.BLUE, DyeColor.YELLOW),
    /** Kreuz: lateinisch, golden in der Vierung. */
    CROSS(DyeColor.RED, DyeColor.WHITE),
    /** Wappen: ein gevierter Schild mit goldenem Kreuz. */
    SHIELD(DyeColor.LIGHT_BLUE, DyeColor.RED),
    /** Stern: acht Strahlen. */
    STAR(DyeColor.PURPLE, DyeColor.YELLOW),
    /** Sonne: goldene Scheibe mit Strahlen. */
    SUN(DyeColor.LIGHT_BLUE, DyeColor.ORANGE),
    /** Mond: eine Sichel mit einem goldenen Stern. */
    MOON(DyeColor.BLUE, DyeColor.WHITE),
    /** Krone: golden, mit Perlen, Edelsteinen und Kissen. */
    CROWN(DyeColor.PURPLE, DyeColor.RED),
    /** Drache: ein Drachenkopf im Profil. */
    DRAGON(DyeColor.GREEN, DyeColor.RED),
    /** Schwert: weiße Klinge, goldenes Gefäß. */
    SWORD(DyeColor.RED, DyeColor.BROWN),
    /** Rauten: ein Rautengitter in beiden Farben. */
    LOZENGE(DyeColor.LIGHT_BLUE, DyeColor.BLUE),
    /** Rahmen: schlichtes Grundglas mit Borte – zum Füllen großer Fenster. */
    FRAME(DyeColor.WHITE, DyeColor.BLUE);

    private final DyeColor ground;
    private final DyeColor figure;

    WindowPattern(DyeColor ground, DyeColor figure) {
        this.ground = ground;
        this.figure = figure;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return this.id();
    }

    public String translationKey() {
        return "window_pattern.kingdomsatwar." + this.id();
    }

    /** Die Grundfarbe, in der das Fenster im Kreativ-Tab liegt. */
    public DyeColor ground() {
        return this.ground;
    }

    /** Die Motivfarbe, in der das Fenster im Kreativ-Tab liegt. */
    public DyeColor figure() {
        return this.figure;
    }

    /** Das Muster mit dieser Nummer (oder {@code null}, wenn es keins gibt). */
    public static @Nullable WindowPattern byIndex(int index) {
        WindowPattern[] all = values();
        return index >= 0 && index < all.length ? all[index] : null;
    }
}
