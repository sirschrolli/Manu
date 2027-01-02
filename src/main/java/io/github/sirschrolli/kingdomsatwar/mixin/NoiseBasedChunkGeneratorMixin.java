package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft füllt jede Welt unter Höhe −54 mit Lava statt mit ihrer eigenen Flüssigkeit. Das Urmeer reicht seit 2.0 bis −528 hinab und bleibt bis ganz
 * unten Wasser. Erkannt wird es an seinem Gestein; alle anderen Welten bleiben, wie sie sind.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin {
    @Inject(method = "createFluidPicker", at = @At("HEAD"), cancellable = true)
    private static void kingdomsatwar$waterToTheVeryBottom(NoiseGeneratorSettings settings, CallbackInfoReturnable<Aquifer.FluidPicker> cir) {
        if (settings.defaultBlock().is(SeaBlocks.TIDE_STONE.base().get())) {
            Aquifer.FluidStatus sea = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
            cir.setReturnValue((x, y, z) -> sea);
        }
    }
}
