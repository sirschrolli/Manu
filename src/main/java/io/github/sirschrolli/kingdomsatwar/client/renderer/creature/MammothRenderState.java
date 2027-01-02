package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Zeichenzustand des Mammuts (seit 3.4.4). */
public class MammothRenderState extends LivingEntityRenderState {
    public boolean saddled;
    public boolean chested;
    /** Grasen (0..1, aus dem Pferdeverhalten): der Kopf geht nieder, der Rüssel greift ins Heu. */
    public float eat;
    /** Ansturm mit gesenkten Stoßzähnen (0..1, weich). */
    public float charge;
    /** Trompeten und das Aufbäumen mit dem Stampfen. */
    public final AnimationState trumpet = new AnimationState();
    public final AnimationState stomp = new AnimationState();
}
