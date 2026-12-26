package io.github.sirschrolli.kingdomsatwar.client.renderer.tomb;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Was die Modelle der Herren des Sandgrabs (3.3.3) brauchen: wach oder schlafend, in Rage, der laufende besondere Angriff, der Hieb. */
public class TombBossRenderState extends LivingEntityRenderState {
    public final AnimationState swing = new AnimationState();
    public boolean awake;
    public boolean enraged;
    /** Der laufende besondere Angriff (1, 2, … in der Reihenfolge der Künste; 0: keiner). */
    public int special;
    /** Wie lange er schon läuft (Ticks). */
    public float specialTicks;
    /** Wach (geglättet, 0..1): schlafend steht er reglos, den Kopf gesenkt. */
    public float wake;
}
