package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Was die Modelle der Dungeongegner (3.2.11) brauchen: der gewöhnliche Hieb, bis zu drei Künste und ein paar Zustände. */
public class DungeonMonsterRenderState extends LivingEntityRenderState {
    public final AnimationState attack = new AnimationState();
    public final AnimationState[] skills = {new AnimationState(), new AnimationState(), new AnimationState()};
    /** Wie schnell es sich gerade bewegt (geglättet, 0..1) – für Neigung und nachwehende Teile. */
    public float drift;
    /** Steht es mitten in einer Kunst still? */
    public boolean rooted;
    /** Welche Kunst läuft gerade (-1: keine; nur für Haltungen, die eine Weile dauern). */
    public int activeSkill = -1;
    /** Eigene Zustände der Arten (z. B. eingeigelt, getaucht). */
    public boolean flag;
    /** {@link #flag} geglättet (0..1), für den Übergang in die Haltung und zurück. */
    public float flagBlend;
    /** Klettert es gerade an einer Wand? */
    public boolean climbing;
    /** {@link #climbing} geglättet (0..1), für das Aufrichten an der Wand. */
    public float climb;
}
