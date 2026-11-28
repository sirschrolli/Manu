package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.end.EndRealms;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Die End-Biome von 2.0 (siehe {@link EndRealms}): Die Biomquelle des Endes von Minecraft gibt in manchen Gebieten der äußeren
 * Inseln statt Hochland und Mittellandschaft den Enderwald, den Perlenhain oder das Chorusdickicht zurück – in neuen wie in
 * bestehenden Welten (dort in Chunks, die noch nicht erzeugt sind). Die gespeicherten Welteinstellungen bleiben die von
 * Minecraft.
 */
@Mixin(TheEndBiomeSource.class)
public abstract class TheEndBiomeSourceMixin {
    @Inject(method = "getNoiseBiome", at = @At("RETURN"), cancellable = true)
    private void kingdomsatwar$endRealms(int quartX, int quartY, int quartZ, Climate.Sampler sampler, CallbackInfoReturnable<Holder<Biome>> cir) {
        Holder<Biome> own = EndRealms.replace(cir.getReturnValue(), quartX, quartZ, sampler);
        if (own != null) {
            cir.setReturnValue(own);
        }
    }

    @Inject(method = "collectPossibleBiomes", at = @At("RETURN"), cancellable = true)
    private void kingdomsatwar$possibleBiomes(CallbackInfoReturnable<Stream<Holder<Biome>>> cir) {
        java.util.List<Holder<Biome>> vanilla = cir.getReturnValue().toList();
        cir.setReturnValue(Stream.concat(vanilla.stream(), EndRealms.possible(vanilla.isEmpty() ? null : vanilla.getFirst())));
    }
}
