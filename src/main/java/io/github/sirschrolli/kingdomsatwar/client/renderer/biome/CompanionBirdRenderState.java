package io.github.sirschrolli.kingdomsatwar.client.renderer.biome;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Zeichenzustand der kleinen Begleitvögel (2.5.4: Rabe und Eule). */
public class CompanionBirdRenderState extends LivingEntityRenderState {
    public int variant;
    /** In der Luft (0..1, weich): Flügel ausgebreitet, Beine angelegt. */
    public float fly;
    /** Wie kräftig er gerade schlägt (0 = gleiten, 1 = schlagen; weich). */
    public float flap;
    /** Schräglage in der Kurve (Bogenmaß, weich). */
    public float bank;
    /** Neigung nach oben/unten (Bogenmaß). */
    public float pitch;
    /** Hockt auf Befehl (0..1, weich). */
    public float sit;
    /** Döst mit geschlossenen Augen (die Eule bei Tag). */
    public boolean dozing;
    /** Gezähmt (die Brieftaube trägt dann ihren Fußring). */
    public boolean tame;
    /** Was die Brieftaube am Bein trägt (0 nichts, 1 Brief, 2 Bündel; seit 3.4.9). */
    public int cargo;
    public final AnimationState call = new AnimationState();
    public final AnimationState peck = new AnimationState();
}
