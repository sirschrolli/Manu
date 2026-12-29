package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Was das Bild des Kriegshunds braucht (seit 2.0). */
public class WarHoundRenderState extends LivingEntityRenderState {
    public int variant;
    /** Farben der Decke und ihrer Borte. */
    public int cloth = -1;
    public int trim = -1;
    /** Was er gerade tut (siehe {@code WarHoundEntity}; −1: nichts Besonderes) und seit wie vielen Ticks. */
    public int act = -1;
    public float actTime;
    /** Wie weit er liegt, wütend ist, benommen ist und sich verbissen hat (0 bis 1, weich). */
    public float lie;
    public float angry;
    public float dazed;
    public float hold;
    public float crouch;
    public float leap;
}
