package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Das Seelenglöckchen (Dungeonbeute, seit 3.2.5): eine kleine Handglocke aus dunkler Bronze mit einer Seelenflamme als Klöppel (nicht
 * zu verwechseln mit der großen Seelenglocke des Seelenhirten). Wer es läutet, dem leuchten zehn Sekunden lang alle Monster im Umkreis
 * von sechzehn Blöcken auf (auch durch Wände) – und in einem Dungeon jede Falle ringsum. Danach braucht es eine halbe Minute, bis es
 * wieder klingt.
 */
public class SoulChimeItem extends Item {
    public static final double RADIUS = 16.0;
    public static final int GLOW_TICKS = 200;
    public static final int COOLDOWN = 600;

    public SoulChimeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            ring(server, serverPlayer);
            player.getCooldowns().addCooldown(stack, COOLDOWN);
        }
        player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS;
    }

    /** Die Glocke klingt: Monster leuchten auf, und (im Dungeon) die Fallen. */
    public static int ring(ServerLevel level, ServerPlayer player) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.2f, 0.75f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8f, 0.9f);
        int found = 0;
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RADIUS),
                e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(player) <= RADIUS * RADIUS)) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0, false, false, true));
            found++;
        }
        // ein Ring aus Seelenfunken breitet sich aus
        for (int k = 0; k < 24; k++) {
            double a = k * Math.PI * 2.0 / 24.0;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX() + Math.cos(a) * 1.2, player.getY() + 0.2, player.getZ() + Math.sin(a) * 1.2,
                    0, Math.cos(a), 0.0, Math.sin(a), 0.25);
        }
        SpoilsEvents.reveal(player, GLOW_TICKS, RADIUS);
        return found;
    }
}
