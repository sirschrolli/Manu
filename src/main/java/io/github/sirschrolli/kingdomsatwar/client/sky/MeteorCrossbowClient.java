package io.github.sirschrolli.kingdomsatwar.client.sky;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Meteorarmbrust in fremder Hand (seit 1.0 Beta 11): Minecraft hält nur die eigene Armbrust gespannt im Anschlag – diese hier
 * ebenso, mit beiden Armen erhoben, sobald ein Bolzen eingelegt ist. Spannen, eigene Sicht und Bild im Inventar laufen wie bei jeder
 * Armbrust.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class MeteorCrossbowClient {
    private MeteorCrossbowClient() {}

    @SubscribeEvent
    static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.@Nullable ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                if (!entity.isSwinging() && CrossbowItem.isCharged(stack)) {
                    return HumanoidModel.ArmPose.CROSSBOW_HOLD;
                }
                return null;
            }
        }, Sky.METEOR_CROSSBOW.get());
    }
}
