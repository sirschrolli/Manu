package io.github.sirschrolli.kingdomsatwar.economy.citizen;

import java.util.Locale;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Warum ein Bürger gerade nicht arbeitet (seit 1.0 Beta 17). Das Stadtfenster (Reiter „Bewohner“) und ein Rechtsklick auf den Bürger
 * sagen es – und was hilft (Texte {@code citizen.kingdomsatwar.idle.<id>}). Was ihm wirklich fehlt, schwebt auch als Bild über seinem Kopf
 * ({@link #icon}).
 */
public enum Idle {
    /** Er arbeitet (oder es gibt keinen besonderen Grund). */
    NONE,
    /** Feierabend. */
    OFF,
    /** Es ist Gefahr: Er bringt sich in Sicherheit. */
    ALARM,
    /** Er hat heute nichts zu essen bekommen. */
    HUNGRY,
    /** Er hat keine Werkstatt. */
    NO_WORKPLACE,
    /** Der Baumeister hat keine Baustelle. */
    NO_PROJECT,
    /** Der Baumeister wartet auf Baustoffe. */
    MATERIAL,
    /** Der Holzfäller findet keinen Baum. */
    NO_TREE,
    /** Truhe und Lager sind voll. */
    FULL,
    /** Es ist Nacht, und er hat kein Bett. */
    NO_BED,
    /** Schwer verletzt: Er erholt sich ein paar Minuten (siehe {@link CitizenEntity#restTicks}). */
    WOUNDED;

    /** Steht er deshalb wartend herum (statt frei zu haben oder sich zu verstecken)? */
    public boolean waits() {
        return this == NO_WORKPLACE || this == NO_PROJECT || this == MATERIAL || this == NO_TREE || this == FULL;
    }

    public String key() {
        return "citizen.kingdomsatwar.idle." + this.name().toLowerCase(Locale.ROOT);
    }

    /** Das Bild über seinem Kopf (leer: keins – der Baumeister zeigt ohnehin den Baustoff, auf den er wartet). */
    public ItemStack icon() {
        return switch (this) {
            case HUNGRY -> new ItemStack(Items.BREAD);
            case NO_WORKPLACE -> new ItemStack(Items.CRAFTING_TABLE);
            case NO_TREE -> new ItemStack(Items.OAK_SAPLING);
            case FULL -> new ItemStack(Items.CHEST);
            case NO_BED -> new ItemStack(Items.BED.red());
            default -> ItemStack.EMPTY;
        };
    }
}
