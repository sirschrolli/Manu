package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Zeichenzustand der wilden Kreaturen (nicht jede Kreatur nutzt jedes Feld). */
public class CreatureRenderState extends LivingEntityRenderState {
    /** Aussehen (z. B. Graugans/Hausgans). */
    public int variant;
    /** Wildschwein: stürmt los · Hirsch: männlich · Gans/Troll: wütend. */
    public boolean charging;
    public boolean stag;
    public boolean angry;
    /** Wie sehr die Kreatur gerade stürmt bzw. droht (0..1, weich – die Haltung springt nicht um). */
    public float rage;
    /** Troll im Sonnenlicht. */
    public boolean petrifying;
    /** Basilisk: wie weit er sich zum Blick aufgerichtet und die Kragen gespreizt hat (0..1), und ob er zu Stein ist. */
    public float spread;
    public boolean stone;
    /** Mimik: wie weit der Deckel offen ist (0..1,15), wie weit die Beine heraus sind (0..1) und ob sie als Truhe dasteht. */
    public float lid;
    public float legs;
    public boolean disguised;
    /** Gans: Flügelschlag. */
    public float flap;
    public float flapSpeed;
    /** Angriff (Biss, Keulenhieb, Hauerstoß, Schnattern). */
    public final AnimationState attack = new AnimationState();
    /** Besondere Bewegung (Grasen, Schwanzhieb). */
    public final AnimationState special = new AnimationState();
}
