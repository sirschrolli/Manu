package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Zeichenzustand des Yetis (seit 3.4.3). */
public class YetiRenderState extends LivingEntityRenderState {
    /** Wie weit er einen Eisbrocken über den Kopf stemmt (0..1, weich). */
    public float holding;
    /** Brüllen mit Brustklopfen, der Schlag mit beiden Fäusten, das Bücken nach dem Brocken und der Wurf. */
    public final AnimationState roar = new AnimationState();
    public final AnimationState slam = new AnimationState();
    public final AnimationState grab = new AnimationState();
    public final AnimationState hurl = new AnimationState();
}
