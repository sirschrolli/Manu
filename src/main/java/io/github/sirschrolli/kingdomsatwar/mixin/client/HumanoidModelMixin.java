package io.github.sirschrolli.kingdomsatwar.mixin.client;

import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonRiders;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import io.github.sirschrolli.kingdomsatwar.client.moves.JointedModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Spieler bewegen sich mit Knien und Ellbogen (seit 2.0, {@link HeroMoves}): Nachdem Minecraft seine Haltung ausgerechnet hat, kommt die eigene darüber. Andere
 * Menschengestalten, die auf einem Drachen reiten, sitzen rittlings auf den breiten Schultern, nicht mit gestreckten Beinen wie im Boot.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin implements JointedModel {
    @Unique
    private @Nullable ZombieJoints kingdomsatwar$joints;

    @Override
    public @Nullable ZombieJoints kingdomsatwar$joints() {
        return this.kingdomsatwar$joints;
    }

    @Override
    public void kingdomsatwar$setJoints(@Nullable ZombieJoints joints) {
        this.kingdomsatwar$joints = joints;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void kingdomsatwar$bend(HumanoidRenderState state, CallbackInfo info) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (!HeroMoves.bend(model, this.kingdomsatwar$joints, state)) {
            DragonRiders.sit(model, state);
        }
    }
}
