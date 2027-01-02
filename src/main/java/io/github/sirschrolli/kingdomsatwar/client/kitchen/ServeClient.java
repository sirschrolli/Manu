package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jspecify.annotations.Nullable;

/** Speisen auf dem eigenen Bildschirm (2.0): der gedeckte Tisch, die angeschnittenen Platten und wie die Figur alles trägt ({@link ServePose}). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ServeClient {
    private ServeClient() {}

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Kitchen.SERVED_DISH_ENTITY.get(), ServingRenderer::new);
        event.registerBlockEntityRenderer(Kitchen.STATION_ENTITY.get(), StationRenderer::new);
        event.registerBlockEntityRenderer(Kitchen.SHELF_ENTITY.get(), ShelfRenderer::new);
    }

    @SubscribeEvent
    static void registerEaten(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(EatenShare.ID, EatenShare.MAP_CODEC);
    }

    /** Das Gericht, das sich im Kochbuch dreht. */
    @SubscribeEvent
    static void registerView(RegisterPictureInPictureRenderersEvent event) {
        event.register(DishView.class, DishViewRenderer::new);
    }

    /** Für alle Speisen der Tabelle, auch die von Minecraft (hat eine andere Mod dort schon etwas eingetragen, bleibt es dabei). */
    @SubscribeEvent
    static void registerExtensions(RegisterClientExtensionsEvent event) {
        for (Served served : Served.all()) {
            Item item = BuiltInRegistries.ITEM.getValue(served.id());
            if (item == Items.AIR || event.isItemRegistered(item)) {
                continue;
            }
            Served.Hold hold = served.hold();
            event.registerItem(new IClientItemExtensions() {
                @Override
                public HumanoidModel.@Nullable ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                    if (hold.carried()) {
                        return ServePose.SERVE.getValue();
                    }
                    if (hold.cup()) {
                        return ServePose.CUP.getValue();
                    }
                    return entity.isUsingItem() && entity.getUsedItemHand() == hand ? ServePose.EAT.getValue() : null;
                }
            }, item);
        }
    }
}
