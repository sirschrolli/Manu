package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.fishing.FishItem;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishItem;
import io.github.sirschrolli.kingdomsatwar.kitchen.FishGroup;
import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.network.CookDonePayload;
import io.github.sirschrolli.kingdomsatwar.network.CookResultPayload;
import io.github.sirschrolli.kingdomsatwar.network.CookStartPayload;
import io.github.sirschrolli.kingdomsatwar.network.KitchenOpenPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Die große Küche auf dem eigenen Bildschirm (1.0 Beta 9): das Fenster der Kochstellen und die Küchengruppe am Fisch. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class KitchenClient {
    private KitchenClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(KitchenOpenPayload.TYPE, KitchenClient::onOpen);
        event.register(CookStartPayload.TYPE, KitchenClient::onStart);
        event.register(CookDonePayload.TYPE, KitchenClient::onDone);
        event.register(io.github.sirschrolli.kingdomsatwar.network.CookHelpPayload.TYPE, KitchenClient::onHelp);
    }

    private static void onOpen(KitchenOpenPayload payload, IPayloadContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() == null) {
            minecraft.gui.setScreen(new KitchenScreen(payload.pos(), Station.byIndex(payload.station()), payload.home())
                    .cupboards(payload.cupboards()).knowing(payload.all() ? null : java.util.Set.copyOf(payload.known())));
        }
    }

    /** Am großen Kessel rührt ein Freund mit (2.0). */
    private static void onHelp(io.github.sirschrolli.kingdomsatwar.network.CookHelpPayload payload, IPayloadContext context) {
        if (Minecraft.getInstance().gui.screen() instanceof KitchenScreen screen) {
            screen.help(payload.session(), payload.name());
        }
    }

    private static void onStart(CookStartPayload payload, IPayloadContext context) {
        if (Minecraft.getInstance().gui.screen() instanceof KitchenScreen screen) {
            screen.start(payload.session(), payload.seed());
        } else {
            ClientPacketDistributor.sendToServer(new CookResultPayload(payload.session(), List.of()));
        }
    }

    private static void onDone(CookDonePayload payload, IPayloadContext context) {
        if (Minecraft.getInstance().gui.screen() instanceof KitchenScreen screen) {
            if (payload.quality() >= 0) {
                screen.cupboards(payload.cupboards());
            }
            screen.done(payload.session(), payload.quality(), payload.count(), payload.score());
        }
    }

    /** An Gerichten und großen Platten (2.0): dass man sie hinstellen kann – und wie viele Stücke die Platte hat. */
    @SubscribeEvent
    static void onServedTooltip(ItemTooltipEvent event) {
        Served served = Served.of(event.getItemStack());
        if (served == null || !served.shared() && !(event.getItemStack().getItem() instanceof DishItem)) {
            return;
        }
        if (served.shared()) {
            event.getToolTip().add(Component.translatable("kitchen.kingdomsatwar.tooltip.shared", served.pieces()).withStyle(ChatFormatting.GOLD));
        }
        event.getToolTip().add(Component.translatable("kitchen.kingdomsatwar.tooltip.serve").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Am rohen Fisch: in welche Gruppen der Küche er gehört („Küche: Süßwasserfisch · Meeresfrüchte“). */
    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof FishItem) && !stack.is(net.minecraft.world.item.Items.COD) && !stack.is(net.minecraft.world.item.Items.SALMON)
                && !stack.is(net.minecraft.world.item.Items.TROPICAL_FISH)) {
            return;
        }
        if (stack.getItem() instanceof FishItem && FishItem.isDisplay(stack)) {
            return;
        }
        FishSpecies species = FishGroup.species(stack);
        if (species == null) {
            return;
        }
        List<FishGroup> groups = FishGroup.of(species);
        if (groups.isEmpty()) {
            return;
        }
        MutableComponent names = Component.empty();
        for (int i = 0; i < groups.size(); i++) {
            if (i > 0) {
                names.append(" · ");
            }
            names.append(Component.translatable(groups.get(i).translationKey()));
        }
        event.getToolTip().add(Math.min(event.getToolTip().size(), 2), Component.translatable("kitchen.kingdomsatwar.fish_tooltip", names)
                .withStyle(ChatFormatting.GOLD));
    }
}
