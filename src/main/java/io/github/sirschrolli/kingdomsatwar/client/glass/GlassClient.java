package io.github.sirschrolli.kingdomsatwar.client.glass;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Glassworks;
import java.util.List;
import java.util.Set;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * Die Glasbläserei auf dem eigenen Bildschirm (seit 3.2.14): das Fenster des Glasbläsertischs und die Farben der Buntglasfenster –
 * Schicht 0 ist das Grundglas, Schicht 1 das Motiv, beide im Block aus dem Blockzustand, im Gegenstand aus dem {@code block_state}.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class GlassClient {
    private GlassClient() {}

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(Glassworks.GLASS_BENCH_MENU.get(), GlassBenchScreen::new);
    }

    @SubscribeEvent
    static void registerBlockTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(tint(StainedWindowBlock.GROUND), tint(StainedWindowBlock.FIGURE)), Glassworks.STAINED_WINDOW.get());
    }

    private static BlockTintSource tint(Property<net.minecraft.world.item.DyeColor> property) {
        return new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return 0xFF000000 | state.getValue(property).getTextureDiffuseColor();
            }

            @Override
            public Set<Property<?>> relevantProperties() {
                return Set.of(property);
            }
        };
    }

    @SubscribeEvent
    static void registerItemTints(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(KingdomsAtWar.id("window_dye"), WindowDyeTint.MAP_CODEC);
    }
}
