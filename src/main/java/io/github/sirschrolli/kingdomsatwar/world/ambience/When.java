package io.github.sirschrolli.kingdomsatwar.world.ambience;

import net.minecraft.util.Mth;

/**
 * Wann eine Stimme zu hören ist (seit 2.0): ein Faktor je Tageszeit, je Jahreszeit, bei Regen und kurz davor.
 *
 * @param night  nachts
 * @param dawn   in der Morgendämmerung
 * @param day    am Tag
 * @param dusk   in der Abenddämmerung
 * @param spring im Frühling
 * @param summer im Sommer
 * @param autumn im Herbst
 * @param winter im Winter
 * @param rain   bei vollem Regen
 * @param hush   kurz bevor es regnet (Vögel verstummen, Frösche legen los)
 */
public record When(float night, float dawn, float day, float dusk, float spring, float summer, float autumn, float winter, float rain, float hush) {
    /** Immer gleich. */
    public static final When ALWAYS = new When(1, 1, 1, 1, 1, 1, 1, 1, 1, 1);
    /** Singvögel: das große Konzert am Morgen, ein kleines am Abend; im Herbst fast, im Winter ganz still. */
    public static final When SONG = new When(0.0f, 2.6f, 0.75f, 1.4f, 1.5f, 1.0f, 0.15f, 0.0f, 0.04f, 0.05f);
    /** Vögel, die im Winter bleiben (Meise, Zaunkönig, Rotkehlchen, Specht). */
    public static final When RESIDENT = new When(0.0f, 1.8f, 0.85f, 0.9f, 1.3f, 1.0f, 0.75f, 0.5f, 0.12f, 0.08f);
    /** Wer noch singt, wenn es dunkel wird, und als Erster wieder anfängt. */
    public static final When LATE_SONG = new When(0.35f, 2.2f, 0.4f, 2.0f, 1.6f, 1.0f, 0.3f, 0.05f, 0.05f, 0.05f);
    /** Krähen, Raben, Elstern: bei jedem Wetter, im Herbst und Winter erst recht. */
    public static final When CROWS = new When(0.02f, 1.0f, 1.0f, 1.4f, 0.7f, 0.6f, 1.4f, 1.7f, 0.5f, 0.9f);
    /** Eulen. */
    public static final When OWLS = new When(1.0f, 0.4f, 0.0f, 0.8f, 1.0f, 0.8f, 1.4f, 1.2f, 0.15f, 0.4f);
    /** Möwen, Enten, Robben: am Tag, das ganze Jahr. */
    public static final When SHORE = new When(0.06f, 1.1f, 1.0f, 0.9f, 1.0f, 1.0f, 0.9f, 0.7f, 0.45f, 1.1f);
    /** Zugvögel: nur im Frühling und im Herbst. */
    public static final When PASSAGE = new When(0.35f, 1.2f, 1.0f, 1.2f, 1.0f, 0.0f, 1.8f, 0.0f, 0.3f, 0.8f);
    /** Heuschrecken, Bienen, Fliegen: Sonne, Sommer, trocken. */
    public static final When SUNNY = new When(0.0f, 0.15f, 1.2f, 0.45f, 0.6f, 1.5f, 0.35f, 0.0f, 0.0f, 0.1f);
    /** Grillen: warme Abende und Nächte. */
    public static final When CRICKETS = new When(1.0f, 0.25f, 0.05f, 1.2f, 0.4f, 1.4f, 0.55f, 0.0f, 0.08f, 0.15f);
    /** Zikaden: die Hitze des Tages. */
    public static final When CICADAS = new When(0.1f, 0.3f, 1.2f, 1.0f, 0.1f, 1.5f, 0.2f, 0.0f, 0.05f, 0.4f);
    /** Frösche: feuchte Nächte, am meisten im Frühling – und Regen macht sie munter. */
    public static final When FROGS = new When(1.1f, 0.6f, 0.12f, 1.3f, 1.7f, 1.0f, 0.12f, 0.0f, 1.6f, 1.8f);
    /** Wölfe, Kojoten: nachts, im Winter am meisten. */
    public static final When HOWLS = new When(1.0f, 0.3f, 0.0f, 0.5f, 0.7f, 0.6f, 1.2f, 1.9f, 0.4f, 0.8f);
    /** Eichhörnchen und andere Kletterer: am Tag, im Herbst (Vorräte!) am meisten. */
    public static final When DAYTIME = new When(0.0f, 1.0f, 1.0f, 0.6f, 1.0f, 1.0f, 1.5f, 0.35f, 0.15f, 0.4f);
    /** Fledermäuse. */
    public static final When BATS = new When(0.9f, 0.5f, 0.0f, 1.4f, 0.8f, 1.3f, 0.9f, 0.0f, 0.1f, 0.6f);
    /** Trockenes Laub: im Herbst überall, sonst kaum. */
    public static final When DRY_LEAVES = new When(1, 1, 1, 1, 0.12f, 0.05f, 2.2f, 0.5f, 0.1f, 1.3f);
    /** Schnee, der von den Zweigen rutscht: im Winter – in Landschaften, die immer verschneit sind, das ganze Jahr. */
    public static final When SNOWY = new When(0.8f, 1.1f, 1.2f, 0.9f, 0.0f, 0.0f, 0.0f, 1.0f, 1.3f, 1.0f);
    /** Nur am Tag (Greifvögel, Affen, Papageien). */
    public static final When BY_DAY = new When(0.0f, 1.3f, 1.0f, 1.1f, 1, 1, 1, 1, 0.12f, 0.5f);
    /** Nur nachts (große Katzen, Hyänen). */
    public static final When BY_NIGHT = new When(1.0f, 0.4f, 0.0f, 0.7f, 1, 1, 1, 1, 0.3f, 0.7f);

    /** Der Faktor jetzt (0: gar nicht). */
    public float weight(Moment m) {
        float time = this.night * m.night() + this.dawn * m.dawn() + this.day * m.day() + this.dusk * m.dusk();
        float year = !m.seasonal() ? 1.0f : switch (m.season()) {
            case SPRING -> this.spring;
            case SUMMER -> this.summer;
            case AUTUMN -> this.autumn;
            case WINTER -> this.winter;
        };
        return time * year * Mth.lerp(m.rain(), 1.0f, this.rain) * Mth.lerp(m.hush(), 1.0f, this.hush);
    }
}
