package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Zeichenzustand der Riesenschildkröte (seit 3.4.5). */
public class GiantTurtleRenderState extends LivingEntityRenderState {
    public boolean saddled;
    /** Im Panzer (0..1, weich): Kopf, Flossen und Schwanz eingezogen. */
    public float hiding;
    /** Wie sehr sie gerade schwimmt (0 an Land, 1 im Wasser – weich). */
    public float swimming;
    /** Der Flossenschlag (0..1, klingt ab). */
    public float dash;
}
