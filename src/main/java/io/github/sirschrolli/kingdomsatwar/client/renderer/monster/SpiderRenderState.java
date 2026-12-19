package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

/** Zeichenzustand der naturgetreuen Spinnen (seit 1.0 Beta 2): Art und die weichen Übergänge ihrer Haltungen. */
public class SpiderRenderState extends LookRenderState {
    /** An der Wand (0..1, weich ein- und ausgeblendet). */
    public float climb;
    /** Drohgebärde (0..1): angriffslustig und dabei fast still. */
    public float threat;
    /** Der Biss (0..1 über die Dauer des Hiebs). */
    public float bite;
    /** Im Sprung (0..1). */
    public float airborne;
    /** Fester Zufall je Spinne (Taster, zuckende Beine). */
    public int seed;
}
