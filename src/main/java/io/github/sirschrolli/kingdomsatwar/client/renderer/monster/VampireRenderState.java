package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;

/** Was das Modell des Vampirs braucht: Biss, Verschwinden und Auftauchen beim Schattenschritt, ob er jagt. */
public class VampireRenderState extends LivingEntityRenderState {
    public final AnimationState bite = new AnimationState();
    public final AnimationState vanish = new AnimationState();
    public final AnimationState appear = new AnimationState();
    /** 0 ruhig, 1 jagend (weich überblendet): die Krallenhände heben sich. */
    public float hunt;
}
