package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Zeichenzustand des Zentauren (seit 3.4.6): mit dem Bogen in der Hand. */
public class CentaurRenderState extends ArmedEntityRenderState {
    public int variant;
    /** Den Bogen im Anschlag (0..1, weich): beide Arme nach vorn, der Mensch dreht sich nach dem Ziel. */
    public float aim;
    /** Wie weit die Sehne gespannt ist (0..1). */
    public float draw;
    /** Galopp statt Schritt (0..1, weich, aus dem Tempo). */
    public float gallop;
    /** Aufbäumen und mit den Vorderhufen treten. */
    public final AnimationState kick = new AnimationState();
}
