package io.github.sirschrolli.kingdomsatwar.client.creator;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.creator.CreatorArmour;
import io.github.sirschrolli.kingdomsatwar.network.CreatorLeapPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Die Stiefel des Schöpfers (seit 2.0): Springen, während man schon in der Luft ist, springt noch einmal – einmal je Sprung, gleich hier und dann dem Server gemeldet. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class CreatorLeapClient {
    private static boolean wasJumping;
    /** Ob er seit dem letzten Aufkommen schon ein zweites Mal gesprungen ist. */
    private static boolean spent;
    private static int airborne;

    private CreatorLeapClient() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) {
            wasJumping = false;
            return;
        }
        boolean jumping = player.input.keyPresses.jump();
        if (player.onGround() || player.isInWater() || player.onClimbable() || player.isPassenger()) {
            spent = false;
            airborne = 0;
        } else {
            airborne++;
        }
        // (wer gleiten kann, will mit dem zweiten Druck gleiten)
        boolean glides = player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER);
        if (jumping && !wasJumping && !spent && airborne > 2 && !glides && CreatorArmour.canLeap(player)) {
            leap(player);
        }
        wasJumping = jumping;
    }

    /** Der zweite Sprung (auch für die Vorführung). */
    public static void leap(LocalPlayer player) {
        spent = true;
        player.setDeltaMovement(CreatorArmour.leap(player));
        player.resetFallDistance();
        player.playSound(ModSounds.SCHROLLI_WINGS.get(), 0.6f, 1.3f);
        RandomSource random = player.getRandom();
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            player.level().addParticle(ParticleTypes.END_ROD, player.getX(), player.getY(), player.getZ(), Math.cos(a) * 0.14, -0.02, Math.sin(a) * 0.14);
        }
        for (int i = 0; i < 6; i++) {
            player.level().addParticle(ModParticles.DIVINE_FEATHER.get(), player.getX() + (random.nextDouble() - 0.5) * 0.6, player.getY() + 0.1,
                    player.getZ() + (random.nextDouble() - 0.5) * 0.6, (random.nextDouble() - 0.5) * 0.1, -0.03, (random.nextDouble() - 0.5) * 0.1);
        }
        ClientPacketDistributor.sendToServer(CreatorLeapPayload.INSTANCE);
    }
}
