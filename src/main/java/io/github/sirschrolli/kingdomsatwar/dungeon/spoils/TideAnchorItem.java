package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Gezeitenanker (Dungeonbeute, seit 3.2.5): ein Anker aus dunklem Erz an einer Kette, schwer und langsam. Auf Rechtsklick fliegt er
 * an der Kette hinaus und reißt den ersten Gegner, den er trifft, zu seinem Träger heran (dazu ein wenig Schaden und kurz langsamer).
 * Im Wasser und im Regen ist er stärker: Er trifft härter, reicht weiter und ist schneller wieder bereit.
 */
public class TideAnchorItem extends Item {
    /** So weit fliegt der Anker (Blöcke), im Wasser und Regen weiter. */
    public static final double RANGE = 12.0;
    public static final double WET_RANGE = 16.0;
    /** Schaden des Wurfs. */
    public static final float PULL_DAMAGE = 4.0f;
    /** So viel härter trifft er im Wasser und im Regen. */
    public static final float WET_BONUS = 3.0f;
    /** Pause nach einem Wurf, der traf (Ticks), im Wasser und Regen kürzer; nach einem Fehlwurf nur kurz. */
    public static final int COOLDOWN = 80;
    public static final int WET_COOLDOWN = 40;
    public static final int MISS_COOLDOWN = 20;

    public TideAnchorItem(Properties properties) {
        super(properties);
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        return source.getEntity() instanceof LivingEntity attacker && attacker.isInWaterOrRain() ? WET_BONUS : 0.0f;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            boolean wet = player.isInWaterOrRain();
            double range = wet ? WET_RANGE : RANGE;
            Vec3 from = player.getEyePosition().add(0.0, -0.35, 0.0);
            LivingEntity target = aim(player, range);
            Vec3 to = target != null ? target.position().add(0.0, target.getBbHeight() * 0.5, 0.0)
                    : reach(player, range);
            chain(server, from, to, wet);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0f, 0.6f);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8f, 0.5f);
            if (target != null) {
                pull(server, player, target, wet);
                stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                player.getCooldowns().addCooldown(stack, wet ? WET_COOLDOWN : COOLDOWN);
            } else {
                player.getCooldowns().addCooldown(stack, MISS_COOLDOWN);
            }
        }
        player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS;
    }

    /** Der erste Gegner in Blickrichtung (bis zur nächsten Wand). */
    static @Nullable LivingEntity aim(Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0f);
        Vec3 end = reach(player, range);
        AABB box = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, box,
                e -> e instanceof LivingEntity living && living.isAlive() && !e.isSpectator() && e != player && !e.isPassengerOfSameVehicle(player)
                        && !(e instanceof io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity image && image.isAllyOf(player)),
                0.3f);
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    /** Wie weit der Blick reicht, bis er eine Wand trifft. */
    private static Vec3 reach(Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0f).scale(range));
        var block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return block.getType() == HitResult.Type.MISS ? end : block.getLocation();
    }

    /** Der Anker trifft: Schaden, kurz langsamer, und die Kette reißt den Getroffenen heran. */
    static void pull(ServerLevel level, Player player, LivingEntity target, boolean wet) {
        target.hurtServer(level, player.damageSources().playerAttack(player), PULL_DAMAGE + (wet ? WET_BONUS : 0.0f));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, true, true));
        Vec3 toward = player.position().subtract(target.position());
        double distance = toward.length();
        if (distance > 1.5) {
            // stark genug, um ihn bis vor die Füße zu holen (schwere Gegner kommen weniger weit)
            double strength = Math.min(1.8, 0.35 + distance * 0.11) * (1.0 - target.getAttributeValue(
                    net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) * 0.7);
            Vec3 pull = toward.normalize().scale(strength).add(0.0, 0.32, 0.0);
            target.setDeltaMovement(pull);
            target.needsSync = true;
            if (target instanceof ServerPlayer other) {
                other.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(other));
            }
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0f, 0.7f);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.6f, 0.8f);
        level.sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY(0.6), target.getZ(), 24, 0.4, 0.5, 0.4, 0.1);
    }

    /** Die Kette im Flug: eine Spur aus Gischt und Bläschen. */
    private static void chain(ServerLevel level, Vec3 from, Vec3 to, boolean wet) {
        Vec3 step = to.subtract(from);
        int n = Math.max(4, (int) (step.length() * 3));
        for (int i = 1; i <= n; i++) {
            Vec3 at = from.add(step.scale(i / (double) n));
            level.sendParticles(i % 3 == 0 ? ParticleTypes.BUBBLE_POP : ParticleTypes.SPLASH, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
            if (wet && i % 4 == 0) {
                level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
        }
    }
}
