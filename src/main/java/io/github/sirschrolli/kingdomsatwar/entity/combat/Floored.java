package io.github.sirschrolli.kingdomsatwar.entity.combat;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.group.Downed;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Umgeworfen (seit 2.0): Auf wen sich ein Zombie fallen lässt, der liegt einen Augenblick am Boden – er kommt kaum vom Fleck und kann nicht
 * springen, sich aber wehren. Andere Wesen stolpern nur. (Wer von seinen Freunden aufgehoben werden muss, liegt anders: {@link Downed}.)
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Floored {
    private static final Identifier ID = KingdomsAtWar.id("floored");

    private Floored() {}

    /** Wirft jemanden für so viele Ticks um. */
    public static void knock(LivingEntity victim, int ticks, LivingEntity by) {
        if (victim instanceof ServerPlayer player) {
            if (Downed.is(player) || player.isPassenger() || player.isInWater()) {
                return;
            }
            player.stopUsingItem();
            player.setData(ModAttachments.FLOORED.get(), player.level().getGameTime() + ticks);
            slow(player, Attributes.MOVEMENT_SPEED, -0.9);
            slow(player, Attributes.JUMP_STRENGTH, -1.0);
            lay(player);
        } else {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 5, false, true), by);
        }
    }

    /** Liegt dieser Spieler gerade umgeworfen am Boden? */
    public static boolean is(Player player) {
        return player.hasData(ModAttachments.FLOORED.get()) && player.level().getGameTime() < player.getData(ModAttachments.FLOORED.get());
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(ModAttachments.FLOORED.get()) || player.getData(ModAttachments.FLOORED.get()) == 0L) {
            return;
        }
        if (is(player) && player.isAlive()) {
            lay(player);
            return;
        }
        player.setData(ModAttachments.FLOORED.get(), 0L);
        slow(player, Attributes.MOVEMENT_SPEED, 0.0);
        slow(player, Attributes.JUMP_STRENGTH, 0.0);
        if (!Downed.is(player) && player.getForcedPose() == Pose.SWIMMING) {
            player.setForcedPose(null);
        }
    }

    private static void lay(ServerPlayer player) {
        if (player.getForcedPose() == null) {
            player.setForcedPose(Pose.SWIMMING);
        }
    }

    private static void slow(ServerPlayer player, Holder<Attribute> attribute, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(ID);
            if (amount != 0.0) {
                instance.addTransientModifier(new AttributeModifier(ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }
}
