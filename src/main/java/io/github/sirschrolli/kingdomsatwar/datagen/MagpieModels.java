package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.magpie.MagpieNestBlock;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Die Blöcke der Diebesgilde (seit 2.0): Was an Schnüren hängt, zeichnet {@code TrinketRenderer}; das Nest baut tools/kueche/diebe.py. */
final class MagpieModels {
    private MagpieModels() {}

    static void register(BlockModelGenerators blocks) {
        blocks.createParticleOnlyBlock(MagpieGuild.TRINKET.get(), Blocks.GOLD_BLOCK);
        blocks.createParticleOnlyBlock(MagpieGuild.BELL_STRING.get(), Blocks.GOLD_BLOCK);
        Block nest = MagpieGuild.NEST.get();
        var full = KingdomsAtWar.id("block/nest/magpie_nest");
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(nest).with(PropertyDispatch.initial(MagpieNestBlock.FULL)
                .select(true, BlockModelGenerators.plainVariant(full))
                .select(false, BlockModelGenerators.plainVariant(KingdomsAtWar.id("block/nest/magpie_nest_leer")))));
        blocks.itemModelOutput.accept(nest.asItem(), ItemModelUtils.plainModel(full));
    }
}
