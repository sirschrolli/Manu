package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Was das Bild des Streitwagens braucht (seit 2.0). */
public class WarChariotRenderState extends LivingEntityRenderState {
    public int team;
    /** Farben der Decken, Tafeln und Fahne und ihrer Borten. */
    public int cloth = -1;
    public int trim = -1;
    /** Wie weit die Räder gerollt sind (Blöcke), wie schnell er ist (Blöcke je Tick, weich) und wie eng er gerade dreht (−1 bis 1, weich). */
    public float rolled;
    public float pace;
    public float turn;
    /** Die Rosse steigen (0 bis 1, weich): im Zorn vor dem Anlauf. */
    public float rear;
}
