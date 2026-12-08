package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Der Ring der Weberin (seit 3.3.4): Wer ihn trägt, den halten Spinnennetze nicht auf – auf beiden Seiten geprüft, denn den Spieler
 * bewegt sein eigener Rechner.
 */
@Mixin(WebBlock.class)
public abstract class WebBlockMixin {
    @Inject(method = "entityInside(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/InsideBlockEffectApplier;Z)V", at = @At("HEAD"), cancellable = true)
    private void kingdomsatwar$weaverRing(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier,
            boolean precise, CallbackInfo ci) {
        if (entity instanceof Player player && WornAccessories.wears(player, Accessory.WEAVER_RING)) {
            ci.cancel();
        }
    }
}
