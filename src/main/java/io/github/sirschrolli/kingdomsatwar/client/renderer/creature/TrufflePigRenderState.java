package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Zeichenzustand des Trüffelschweins (seit 3.4.7). */
public class TrufflePigRenderState extends LivingEntityRenderState {
    public int variant;
    /** Zahm: Geschirr mit Glöckchen. */
    public boolean tame;
    /** Es wühlt (0..1, weich): der Kopf tief am Boden, der Rüssel bohrt. */
    public float dig;
    /** Es sitzt (0..1, weich). */
    public float sit;
    /** Schnüffeln (Rüssel hoch, zuckend) und die Freude über den Fund. */
    public final AnimationState sniff = new AnimationState();
    public final AnimationState found = new AnimationState();
}
