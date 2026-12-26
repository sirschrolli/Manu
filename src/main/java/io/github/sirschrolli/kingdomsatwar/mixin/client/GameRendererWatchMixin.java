package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.sirschrolli.kingdomsatwar.client.dungeon.WatchedHands;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Zusehen im Dungeon (seit 3.2.13): Minecraft zeichnet Zuschauern keine Hände. Wer einem Gefährten durch dessen Augen zusieht, sieht
 * dessen Hände ({@link WatchedHands}) – nur dann gilt er beim Zeichnen der Hände nicht als Zuschauer.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererWatchMixin {
    @ModifyExpressionValue(method = "renderItemInHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;getPlayerMode()Lnet/minecraft/world/level/GameType;"))
    private GameType kingdomsatwar$watchedHands(GameType mode) {
        return mode == GameType.SPECTATOR && WatchedHands.showing() ? GameType.ADVENTURE : mode;
    }
}
