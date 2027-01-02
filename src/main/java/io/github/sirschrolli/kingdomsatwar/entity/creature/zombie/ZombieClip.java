package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

import java.util.Map;

/**
 * Die Bewegungen der Zombies (seit 2.0), für den Server: wie lange jede dauert, wann darin etwas geschieht und wie weit sie ihn vorwärts trägt. Die
 * Bewegungen selbst (für das Bild) stehen in derselben Reihenfolge in assets/kingdomsatwar/zombie/zombie.moves; die Nummer geht übers Netz.
 *
 * <p>ERZEUGT von tools/generate_entities.py (tools/entitygen/zombies/export.py) – nicht von Hand ändern.
 */
public enum ZombieClip {
    STEHT(96F, true, 0F, Map.of(), new float[] {}),
    STEHT2(110F, true, 0F, Map.of(), new float[] {}),
    GEHT(18F, true, 1.375F, Map.of(), new float[] {}),
    GEHT_L(18F, true, 1.375F, Map.of(), new float[] {}),
    RENNT(11F, true, 2.5F, Map.of(), new float[] {}),
    WASSER(44F, true, 1.5F, Map.of(), new float[] {}),
    SCHWIMMT(30F, true, 1.5F, Map.of(), new float[] {}),
    KRIECHT(26F, true, 1.188F, Map.of(), new float[] {}),
    KRIECHT_WARTET(70F, true, 0F, Map.of(), new float[] {}),
    REITET(60F, true, 0F, Map.of(), new float[] {}),
    DREIZACK(50F, true, 0F, Map.of(), new float[] {}),
    HIEB(18F, false, 0F, Map.of("hit", new float[] {8F}), new float[] {}),
    DOPPELHIEB(26F, false, 0F, Map.of("hit", new float[] {12F}), new float[] {}),
    BISS(21F, false, 0F, Map.of("hit", new float[] {8F}), new float[] {}),
    KRIECHT_HIEB(16F, false, 0F, Map.of("hit", new float[] {7F}), new float[] {}),
    TAUMELT_VORN(17F, false, 0F, Map.of(), new float[] {}),
    TAUMELT_HINTEN(17F, false, 0F, Map.of(), new float[] {}),
    TAUMELT_RECHTS(17F, false, 0F, Map.of(), new float[] {}),
    ARM_AB_L(16F, false, 0F, Map.of(), new float[] {}),
    BEINE_AB(24F, false, 0F, Map.of("fall", new float[] {7F, 15F}), new float[] {}),
    UMWERFEN(59F, false, 0F, Map.of("hit", new float[] {19F}), new float[] {0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0F, 0.045F, 0.205F, 0.5F, 0.547F, 0.718F, 1.031F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F, 1.5F}),
    GALLE(44F, false, 0F, Map.of("spit", new float[] {20F}, "stop", new float[] {32F}), new float[] {}),
    ARMWURF(45F, false, 0F, Map.of("rip", new float[] {15F}, "throw", new float[] {30F}), new float[] {}),
    ERDHAENDE(59F, false, 0F, Map.of("done", new float[] {43F}, "ram", new float[] {14F}), new float[] {}),
    HORDE(51F, false, 0F, Map.of("call", new float[] {13F}), new float[] {}),
    TOD_VORN(28F, false, 0F, Map.of("fall", new float[] {12F}), new float[] {}),
    TOD_HINTEN(28F, false, 0F, Map.of("fall", new float[] {12F}), new float[] {}),
    TOD_KNIE(34F, false, 0F, Map.of("fall", new float[] {6F, 21F}), new float[] {}),
    TOD_DREH(32F, false, 0F, Map.of("fall", new float[] {16F}), new float[] {}),
    TOD_KOPF(40F, false, 0F, Map.of("fall", new float[] {18F, 27F}, "head", new float[] {2F}), new float[] {}),
    TOD_KRIECHT(28F, false, 0F, Map.of("fall", new float[] {13F}), new float[] {}),
    DREIZACK_WURF(14F, false, 0F, Map.of("throw", new float[] {2F}), new float[] {}),
    HIEB_L(18F, false, 0F, Map.of("hit", new float[] {8F}), new float[] {}),
    KRIECHT_HIEB_L(16F, false, 0F, Map.of("hit", new float[] {7F}), new float[] {}),
    TAUMELT_LINKS(17F, false, 0F, Map.of(), new float[] {}),
    ARM_AB_R(16F, false, 0F, Map.of(), new float[] {});

    private static final float[] NONE = {};
    private static final ZombieClip[] ALL = values();

    /** Dauer in Ticks. */
    public final float ticks;
    /** Beginnt sie immer wieder von vorn? */
    public final boolean loop;
    /** Blöcke je Doppelschritt (Gangarten). */
    public final float stride;
    private final Map<String, float[]> marks;
    /** Weg nach vorn in Blöcken am Anfang jedes Ticks (leer: bleibt stehen). */
    private final float[] advance;

    ZombieClip(float ticks, boolean loop, float stride, Map<String, float[]> marks, float[] advance) {
        this.ticks = ticks;
        this.loop = loop;
        this.stride = stride;
        this.marks = marks;
        this.advance = advance;
    }

    public static ZombieClip byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : null;
    }

    public int length() {
        return (int) Math.ceil(this.ticks);
    }

    /** Die Augenblicke (Ticks), die in der Bewegung so heißen: „hit“ Treffer, „fall“ Aufschlag, „spit“, „rip“, „throw“, „ram“, „call“ … */
    public float[] at(String mark) {
        return this.marks.getOrDefault(mark, NONE);
    }

    /** Der erste davon, als ganzer Tick (gibt es keinen: das Ende). */
    public int first(String mark) {
        float[] at = this.at(mark);
        return at.length == 0 ? this.length() : Math.round(at[0]);
    }

    /** Weg nach vorn (Blöcke) in diesem Tick (0 = erster). */
    public float step(int tick) {
        return tick >= 0 && tick + 1 < this.advance.length ? this.advance[tick + 1] - this.advance[tick] : 0.0F;
    }

    /** Der Name in der Datei der Bewegungen. */
    public String id() {
        return this.name().toLowerCase(java.util.Locale.ROOT);
    }
}
