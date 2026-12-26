package io.github.sirschrolli.kingdomsatwar.mixin.client;

import io.github.sirschrolli.kingdomsatwar.client.dungeon.WatchedHands;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zusehen im Dungeon (seit 3.2.13): Nachdem das Spiel den eigenen Zustand für das Bild gesammelt hat (als Zuschauer mit leeren Händen),
 * kommen die Hände dessen hinein, dem man zusieht ({@link WatchedHands}).
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorWatchMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "extractPlayerState", at = @At("TAIL"))
    private void kingdomsatwar$watchedHands(Camera camera, DeltaTracker deltaTracker, float worldPartialTicks, PlayerRenderState state,
            CallbackInfo ci) {
        WatchedHands.extract(this.minecraft, deltaTracker, state);
    }
}
