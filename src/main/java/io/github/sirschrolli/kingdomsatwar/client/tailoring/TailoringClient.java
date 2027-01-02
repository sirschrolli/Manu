package io.github.sirschrolli.kingdomsatwar.client.tailoring;

import com.google.common.reflect.TypeToken;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackItem;
import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

/** Die Schneiderei auf dem eigenen Bildschirm (seit 2.2): die Kleidung am Spieler und das Fenster des Schneidertischs. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class TailoringClient {
    private TailoringClient() {}

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(Tailoring.TAILOR_TABLE_MENU.get(), TailorTableScreen::new);
    }

    @SubscribeEvent
    static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GarmentLayer.FLAG, GarmentLayer::createFlag);
        event.registerLayerDefinition(GarmentLayer.HOOD, GarmentLayer::createHood);
        event.registerLayerDefinition(GarmentLayer.COLLAR, GarmentLayer::createCollar);
    }

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        var flag = event.getEntityModels().bakeLayer(GarmentLayer.FLAG);
        var hood = event.getEntityModels().bakeLayer(GarmentLayer.HOOD);
        var collar = event.getEntityModels().bakeLayer(GarmentLayer.COLLAR);
        var sprites = event.getContext().getSprites();
        for (var skin : event.getSkins()) {
            var player = event.getPlayerRenderer(skin);
            if (player != null) {
                player.addLayer(new GarmentLayer(player, flag, hood, collar, sprites));
            }
        }
    }

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {},
                TailoringClient::markClothes);
    }

    private static GarmentLayer.@Nullable Cloth cloth(ItemStack stack) {
        return stack.getItem() instanceof GarmentItem ? new GarmentLayer.Cloth(GarmentItem.color(stack), GarmentItem.patterns(stack)) : null;
    }

    /** Was er trägt, kommt in den Zustand des Spielers (für {@link GarmentLayer}); ein Umhang ersetzt den von Minecraft. */
    private static void markClothes(LivingEntity entity, LivingEntityRenderState state) {
        if (!(entity instanceof Player player) || !(state instanceof AvatarRenderState avatar)) {
            return;
        }
        Worn worn = WornAccessories.of(player);
        GarmentLayer.Clothes clothes = new GarmentLayer.Clothes(cloth(worn.get(AccessorySlot.HOOD.first())), cloth(worn.get(AccessorySlot.TABARD.first())),
                cloth(worn.get(AccessorySlot.CLOAK.first())), worn.get(AccessorySlot.BACK.first()).getItem() instanceof BackpackItem);
        state.setRenderData(GarmentLayer.CLOTHES, clothes.isEmpty() ? null : clothes);
        if (clothes.cloak() != null) {
            avatar.showCape = false;
        }
    }
}
