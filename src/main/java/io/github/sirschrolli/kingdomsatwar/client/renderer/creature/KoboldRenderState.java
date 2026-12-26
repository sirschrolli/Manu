package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Zeichenzustand des Kobolds (seit 3.4.2). */
public class KoboldRenderState extends LivingEntityRenderState {
    /** Wie voll sein Sack ist (0..1, weich – der Sack wächst mit der Beute). */
    public float sack;
    /** Welche Fackel er trägt ({@code Kobold.TORCH_…}). */
    public int torch;
    /** Wie weit er geduckt schleicht, mit der Hacke gräbt und die Fackel hält (je 0..1, weich). */
    public float prowl;
    public float dig;
    public float carry;
    /** Das Zugreifen und die Schläge der Hacke. */
    public final AnimationState snatch = new AnimationState();
    public final AnimationState hit = new AnimationState();
    /** Wie tief er im Boden steckt (0 ganz heraus … 1 ganz darin) – beim Auftauchen und Eingraben (seit 1.0 Beta 9). */
    public float sink;
    /** Er gräbt (die Arme schaufeln) – beim Auftauchen und Eingraben. */
    public boolean burrowing;
}
