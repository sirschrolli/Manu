package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.sky.Eclipse;
import io.github.sirschrolli.kingdomsatwar.sky.StageSky;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Die Sonnenfinsternis (seit 3.7.0, siehe {@link Eclipse#addLayers}): Nach den Schichten von Tageslauf und Wetter bekommt die Umgebung der
 * Oberwelt – auf dem Server wie im Spiel – eine eigene Schicht, die mit der Finsternis Himmel, Licht und Sterne zur Nacht rückt. Darüber
 * liegt (seit 1.0 Beta 17, nur im Spiel) der Himmel einer Bilderfolge, solange das Intro läuft ({@link StageSky}).
 */
@Mixin(EnvironmentAttributeSystem.class)
public abstract class EnvironmentAttributeSystemMixin {
    @Inject(method = "addDynamicLayers", at = @At("TAIL"))
    private static void kingdomsatwar$eclipse(EnvironmentAttributeSystem.Builder builder, Level level, CallbackInfo ci) {
        Eclipse.addLayers(builder, level);
        StageSky.addLayers(builder, level);
        io.github.sirschrolli.kingdomsatwar.sky.DeepLight.addLayers(builder, level);
    }
}
