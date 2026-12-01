package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Die Jahreszeiten in den Landschaften (seit 2.4.1, siehe {@link Seasons}): Die Temperatur an einer Stelle – nach der sich Regen
 * oder Schnee, Eis auf dem Wasser und Schnee am Boden richten – ändert sich mit der Jahreszeit (erst nach dem Zwischenspeicher
 * der Landschaft, damit kein alter Wert bleibt), und Gras und Laub färben sich mit.
 */
@Mixin(Biome.class)
public abstract class BiomeMixin {
    @Inject(method = "getTemperature(Lnet/minecraft/core/BlockPos;I)F", at = @At("RETURN"), cancellable = true)
    private void kingdomsatwar$seasonTemperature(BlockPos pos, int seaLevel, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Seasons.temperature((Biome) (Object) this, cir.getReturnValueF()));
    }

    @Inject(method = "getGrassColor(DD)I", at = @At("RETURN"), cancellable = true)
    private void kingdomsatwar$seasonGrass(double x, double z, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Seasons.grass((Biome) (Object) this, cir.getReturnValueI()));
    }

    @Inject(method = "getFoliageColor()I", at = @At("RETURN"), cancellable = true)
    private void kingdomsatwar$seasonFoliage(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Seasons.foliage((Biome) (Object) this, cir.getReturnValueI()));
    }

    @Inject(method = "getDryFoliageColor()I", at = @At("RETURN"), cancellable = true)
    private void kingdomsatwar$seasonDryFoliage(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Seasons.dryFoliage((Biome) (Object) this, cir.getReturnValueI()));
    }
}
