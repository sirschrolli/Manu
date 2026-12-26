package io.github.sirschrolli.kingdomsatwar.client.smithing;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.ForgeStartPayload;
import io.github.sirschrolli.kingdomsatwar.network.ForgeStrikePayload;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeQuality;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Das Schmieden auf dem eigenen Bildschirm (seit 2.2): das Fenster am Amboss und die Güte im Tooltip. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ForgeClient {
    private ForgeClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(ForgeStartPayload.TYPE, ForgeClient::onStart);
    }

    private static void onStart(ForgeStartPayload payload, IPayloadContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() == null) {
            minecraft.gui.setScreen(new ForgeScreen(payload.session(), payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND,
                    payload.seed()));
        } else {
            ClientPacketDistributor.sendToServer(new ForgeStrikePayload(payload.session(), 0, -1));
        }
    }

    /** Die Güte gleich unter dem Namen: „Meisterhaft geschmiedet ★★★“. */
    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ForgeQuality quality = ForgeQuality.of(event.getItemStack());
        if (quality == ForgeQuality.NONE || event.getToolTip().isEmpty()) {
            return;
        }
        event.getToolTip().add(1, Component.translatable("tooltip.kingdomsatwar.forge_quality",
                Component.translatable("forge_quality.kingdomsatwar." + quality.key()), "★".repeat(quality.stars())).withStyle(quality.color()));
    }
}
