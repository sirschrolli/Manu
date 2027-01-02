package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Zeichenzustand des Bluthunds (seit 3.4.8). */
public class BloodhoundRenderState extends LivingEntityRenderState {
    public int variant;
    /** Zahm: Halsband mit Ring und Marke. */
    public boolean tame;
    /** Auf der Fährte (0..1, weich): die Nase am Boden, die Rute hoch. */
    public float trail;
    /** Er sitzt (0..1, weich). */
    public float sit;
    /** Er greift an (0..1, weich): der Kopf vorgereckt, die Ohren fliegen. */
    public float angry;
    /** Schnüffeln (am Steckbrief oder am Boden) und das Geläut. */
    public final AnimationState sniff = new AnimationState();
    public final AnimationState bay = new AnimationState();
}
