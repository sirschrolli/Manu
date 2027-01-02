package io.github.sirschrolli.kingdomsatwar.client.brewing;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.brewing.Brew;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKind;
import io.github.sirschrolli.kingdomsatwar.brewing.Drinks;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlockEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Die Brauerei im Spiel (seit 2.2): der Sud färbt den Braukessel, und jede Flasche zeigt ihre Sterne – beim Sud dazu, wozu er
 * im Gärfass gärt und wie weit er ist; bei Wein, Met und Bränden, ob sie im Fass noch reifen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BreweryClient {
    private BreweryClient() {}

    @SubscribeEvent
    static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKEHOUSE_ENTITY.get(), SmokehouseRenderer::new);
    }

    @SubscribeEvent
    static void registerBlockTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return 0xFF000000 | state.getValue(BrewKettleBlock.LIQUID).color;
            }

            @Override
            public Set<Property<?>> relevantProperties() {
                return Set.of(BrewKettleBlock.LIQUID);
            }
        }), Brewery.BREW_KETTLE.get());
    }

    /** Am Braukessel: mit gedrückter Umschalttaste alle Rezepte (Zutaten für drei Flaschen und die Kochzeit). */
    @SubscribeEvent
    static void onKettleTooltip(ItemTooltipEvent event) {
        if (!event.getItemStack().is(Brewery.BREW_KETTLE.get().asItem())) {
            return;
        }
        List<Component> lines = event.getToolTip();
        if (!net.minecraft.client.Minecraft.getInstance().hasShiftDown()) {
            lines.add(Component.translatable("tooltip.kingdomsatwar.brew_kettle.shift").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        lines.add(Component.translatable("tooltip.kingdomsatwar.brew_kettle.recipes").withStyle(ChatFormatting.GOLD));
        for (BrewKind kind : BrewKind.values()) {
            net.minecraft.network.chat.MutableComponent line = Component.translatable("item.kingdomsatwar.brew_must." + kind.getSerializedName())
                    .withStyle(ChatFormatting.YELLOW).append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
            boolean first = true;
            for (var entry : kind.recipe().entrySet()) {
                if (!first) {
                    line.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
                }
                first = false;
                line.append(Component.literal(entry.getValue() + "× ").withStyle(ChatFormatting.WHITE))
                        .append(entry.getKey().getDefaultInstance().getHoverName().copy().withStyle(ChatFormatting.WHITE));
            }
            line.append(Component.translatable("tooltip.kingdomsatwar.brew_kettle.time", kind.cookTicks() / 20).withStyle(ChatFormatting.GRAY));
            lines.add(line);
        }
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Item item = stack.getItem();
        Brew brew = stack.get(ModDataComponents.BREW.get());
        boolean must = stack.is(Brewery.BREW_MUST.get());
        if (brew == null && (must || Drinks.of(item) == null)) {
            return;
        }
        List<Component> lines = event.getToolTip();
        int at = Math.min(1, lines.size());
        if (brew != null && brew.spoiled()) {
            lines.add(at, Component.translatable("tooltip.kingdomsatwar.brew.spoiled").withStyle(ChatFormatting.DARK_GREEN));
            if (brew.age() > 0) {
                lines.add(at + 1, Component.translatable("tooltip.kingdomsatwar.brew.souring", brew.age() * 100 / Brew.FERMENT_TICKS)
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
            return;
        }
        int quality = brew == null ? 3 : brew.quality();
        lines.add(at, Component.literal(Brew.stars(quality)).withStyle(quality >= 5 ? ChatFormatting.GOLD : quality >= 4 ? ChatFormatting.YELLOW
                : ChatFormatting.GRAY));
        if (must && brew != null && brew.kind().isPresent()) {
            BrewKind kind = brew.kind().get();
            lines.add(at + 1, Component.translatable("tooltip.kingdomsatwar.brew.ferments", kind.drink().getDefaultInstance().getHoverName())
                    .withStyle(ChatFormatting.GRAY));
            if (brew.age() > 0) {
                lines.add(at + 2, Component.translatable("tooltip.kingdomsatwar.brew.fermenting", brew.age() * 100 / Brew.FERMENT_TICKS)
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        } else if (FermentingBarrelBlockEntity.ages(item)) {
            int aged = brew == null ? 0 : brew.aged();
            if (aged >= Brew.MAX_AGED || quality >= Brew.MAX_QUALITY) {
                lines.add(at + 1, Component.translatable("tooltip.kingdomsatwar.brew.aged").withStyle(ChatFormatting.DARK_AQUA));
            } else {
                int percent = brew == null ? 0 : brew.age() * 100 / Brew.AGE_TICKS;
                lines.add(at + 1, Component.translatable(percent > 0 ? "tooltip.kingdomsatwar.brew.aging" : "tooltip.kingdomsatwar.brew.can_age", percent)
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }
    }
}
