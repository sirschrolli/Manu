package io.github.sirschrolli.kingdomsatwar.client.combat;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.item.HeldLikeSpear;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wurfspeer und Frostspeer in fremder Hand (seit 1.0 Beta 12): Ihr Modell liegt wie das der Speere von Minecraft in der Hand – also
 * hebt die Figur auch den Arm wie bei einem Speer, schräg nach vorn. Sonst hinge der Arm herab und der lange Speer stäke hinten im
 * Boden (gut zu sehen mit F5). Beim Ausholen zum Wurf gilt wieder die Haltung von Minecraft (wie beim Dreizack).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class SpearHoldClient {
    private SpearHoldClient() {}

    @SubscribeEvent
    static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.@Nullable ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return heldLikeSpear(entity, hand) ? HumanoidModel.ArmPose.SPEAR : null;
            }
        }, HeldLikeSpear.items().toArray(new net.minecraft.world.item.Item[0]));
    }

    /** Wie ein Speer gehalten: solange die Figur diesen Speer nicht gerade benutzt (ausholt). */
    static boolean heldLikeSpear(LivingEntity entity, InteractionHand hand) {
        return !(entity.isUsingItem() && entity.getUsedItemHand() == hand);
    }
}
