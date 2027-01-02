package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import net.minecraft.util.Mth;

/** Iridias drei Gestalten: Raupe, Puppe, Falter. Jede hat ihren Anteil an der Lebenskraft und ihre eigene Bossleiste. */
public enum IridiaForm {
    /** Die Gefräßige: zwölf Glieder, zwanzig Blöcke lang. */
    CATERPILLAR("raupe", "iridia_raupe", 1.5f, 3.8f, 4.0f, 1.0f, 2.0f / 3.0f),
    /** Kopfüber am Faden unter der Glockenblume. */
    CHRYSALIS("puppe", "iridia_kokon", 2.5f, 6.2f, 17.0f, 2.0f / 3.0f, 0.5f),
    /** Die Schillernde. */
    BUTTERFLY("falter", "iridia", 2.0f, 4.6f, 7.2f, 0.5f, 0.0f);

    private static final IridiaForm[] ALL = values();

    /** Wie sie in den Dateien heißt ({@code beast/iridia_<id>.beast}, {@link IridiaClips}). */
    public final String id;
    /** Der Stil ihrer Bossleiste ({@code boss.kingdomsatwar.<bar>}). */
    public final String bar;
    /** So viel größer als gebaut steht sie im Spiel. */
    public final float size;
    public final float width;
    public final float height;
    /** Von diesem bis zu jenem Anteil ihrer ganzen Lebenskraft kämpft sie in dieser Gestalt. */
    public final float from;
    public final float to;

    IridiaForm(String id, String bar, float size, float width, float height, float from, float to) {
        this.id = id;
        this.bar = bar;
        this.size = size;
        this.width = width;
        this.height = height;
        this.from = from;
        this.to = to;
    }

    public static IridiaForm of(int ordinal) {
        return ALL[Mth.clamp(ordinal, 0, ALL.length - 1)];
    }

    /** Wie voll die Leiste dieser Gestalt ist, wenn insgesamt noch dieser Anteil übrig ist. */
    public float share(float health) {
        return Mth.clamp((health - this.to) / (this.from - this.to), 0.0f, 1.0f);
    }
}
