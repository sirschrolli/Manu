package io.github.sirschrolli.kingdomsatwar.mixin;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.gametest.framework.GameTestInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nur für Spieltests (seit 3.7.1): Ruft ein Schritt, den ein Test mit {@code runAfterDelay} geplant hat, selbst wieder
 * {@code runAfterDelay} auf, wächst in Minecraft die Liste der geplanten Schritte, während sie durchlaufen wird – manchmal muss sie dabei
 * umziehen, und der ganze Testlauf stürzt ab („this.wrapped is null“). Hier warten solche Schritte, bis der Durchlauf vorbei ist, und
 * kommen dann dazu (sie laufen frühestens im nächsten Takt – wie vorher auch).
 */
@Mixin(GameTestInfo.class)
public abstract class GameTestInfoMixin {
    @Shadow
    @Final
    private Object2LongMap<Runnable> runAtTickTimeMap;

    @Unique
    private boolean kingdomsatwar$ticking;
    @Unique
    private final Object2LongMap<Runnable> kingdomsatwar$pending = new Object2LongOpenHashMap<>();

    @Inject(method = "tickInternal", at = @At("HEAD"))
    private void kingdomsatwar$enter(CallbackInfo ci) {
        this.kingdomsatwar$ticking = true;
    }

    @Inject(method = "tickInternal", at = @At("RETURN"))
    private void kingdomsatwar$leave(CallbackInfo ci) {
        this.kingdomsatwar$ticking = false;
        if (!this.kingdomsatwar$pending.isEmpty()) {
            this.runAtTickTimeMap.putAll(this.kingdomsatwar$pending);
            this.kingdomsatwar$pending.clear();
        }
    }

    @Inject(method = "setRunAtTickTime", at = @At("HEAD"), cancellable = true)
    private void kingdomsatwar$defer(long time, Runnable action, CallbackInfo ci) {
        if (this.kingdomsatwar$ticking) {
            this.kingdomsatwar$pending.put(action, time);
            ci.cancel();
        }
    }
}
