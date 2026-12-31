package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.item.ThrownGear;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * Der Kampfstab (seit 2.0): Jeder volle Schlag fegt durch alle, die vor dir stehen ({@link #SWEEP} des Schadens), und stößt sie zurück. Rechte Taste halten: Der Stab
 * <b>wirbelt</b> – Geschosse von vorn prallen ab, Hiebe von vorn treffen nur halb, wer nahe kommt, bekommt alle {@link #BEAT} Ticks einen Schlag. Nach
 * {@link #LONGEST} Ticks geht der Atem aus.
 */
public class BattleStaffItem extends Item {
    public static final double RADIUS = 3.3;
    public static final float SWEEP = 0.65f;
    private static final double HALF_COS = Math.cos(Math.toRadians(75.0));
    /** So viel kommt von einem Hieb von vorn durch den Wirbel. */
    public static final float GUARD = 0.5f;
    /** So weit reicht das Rad um seine Mitte (Blöcke). */
    public static final double RIM = 1.75;
    public static final int BEAT = 8;
    public static final float BEAT_SHARE = 0.55f;
    public static final int LONGEST = 100;
    public static final int REST = 70;
    private static final int USE_DURATION = 72000;

    public BattleStaffItem(Properties properties) {
        super(properties);
    }

    /** Wirbelt er den Stab gerade? */
    public static boolean whirling(LivingEntity entity) {
        return entity.isUsingItem() && entity.getUseItem().getItem() instanceof BattleStaffItem;
    }

    /** (Ein Kratzer mehr ist keine andere Waffe: Sie sinkt nicht aus der Hand.) */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(this);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getOffhandItem().isEmpty()) {
            return InteractionResult.PASS;                                              // (er braucht beide Hände)
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return USE_DURATION;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        int turned = USE_DURATION - remaining;
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (turned >= LONGEST) {
            entity.stopUsingItem();
            rest(stack, entity, REST);
            return;
        }
        if (turned % 7 == 1 || turned % 7 == 4) {
            // (sieben Ticks je Umdrehung, zwei Enden: Es rauscht zweimal)
            server.playSound(null, entity.getX(), entity.getY(), entity.getZ(), ModSounds.STAFF_WHIRL.get(), SoundSource.PLAYERS, 0.8f, turned % 7 == 1 ? 1.0f : 1.08f);
        }
        deflect(server, entity, stack);
        if (turned % BEAT == BEAT / 2) {
            beat(server, entity);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        // wer lange gewirbelt hat, muss länger verschnaufen
        rest(stack, entity, 8 + (USE_DURATION - remaining) / 3);
        return true;
    }

    private static void rest(ItemStack stack, LivingEntity entity, int ticks) {
        if (entity instanceof Player player) {
            player.getCooldowns().addCooldown(stack, ticks);
        }
    }

    /** Geschosse, die von vorn in den Wirbel fliegen, prallen ab. */
    public static int deflect(ServerLevel level, LivingEntity user, ItemStack stack) {
        Vec3 look = user.getLookAngle();
        // das Rad steht eine Armlänge vor ihm; getroffen wird, was im nächsten Augenblick hindurchflöge
        Vec3 wheel = user.getEyePosition().add(look.scale(0.9)).subtract(0.0, 0.35, 0.0);
        int turned = 0;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new AABB(wheel, wheel).inflate(5.0), Entity::isAlive)) {
            Vec3 motion = shot.getDeltaMovement();
            double closing = -motion.dot(look);
            double ahead = shot.position().subtract(wheel).dot(look);
            if (shot.getOwner() == user || closing < 0.12 || ahead < -0.9 || ahead > closing * 1.15 + 0.2) {
                continue;                                                               // (eigene, liegende und fortfliegende; oder noch zu weit weg)
            }
            Vec3 cross = shot.position().add(motion.scale(Math.clamp(ahead / closing, 0.0, 1.2)));
            if (cross.subtract(wheel).subtract(look.scale(cross.subtract(wheel).dot(look))).length() > RIM) {
                continue;                                                               // daran vorbei
            }
            if (ahead > 0.0) {
                shot.setPos(cross);
            }
            Entity owner = ThrownGear.isWeapon(shot) ? shot.getOwner() : user;
            shot.deflect(ProjectileDeflection.REVERSE, user, EntityReference.of(owner), true, Math.max(0.8, motion.length() * 0.9));
            Vec3 at = shot.position();
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.1, 0.1, 0.1, 0.25);
            level.playSound(null, at.x, at.y, at.z, ModSounds.STAFF_DEFLECT.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            stack.hurtAndBreak(1, user, user.getUsedItemHand());
            if (user instanceof ServerPlayer hero) {
                Achievements.grant(hero, "kingdoms/deflect");
            }
            turned++;
        }
        return turned;
    }

    /** Ein Schlag des Wirbels: Wer dicht davor steht, wird fortgestoßen. */
    private static void beat(ServerLevel level, LivingEntity user) {
        for (LivingEntity other : front(level, user, null, 2.7)) {
            if (other.hurtServer(level, ArmoryCombat.source(level, user), ArmoryCombat.share(user, BEAT_SHARE))) {
                push(user, other, 0.5);
            }
        }
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker.level() instanceof ServerLevel level && ArmoryCombat.fullSwing(attacker)) {
            push(attacker, target, 0.35);
            sweep(level, target, attacker);
        }
    }

    /** Fegt durch alle vor dem Träger (ohne das eigentliche Ziel). Gibt die Getroffenen zurück. */
    public static List<LivingEntity> sweep(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        List<LivingEntity> hit = new ArrayList<>();
        float damage = ArmoryCombat.share(attacker, SWEEP);
        for (LivingEntity other : front(level, attacker, target, RADIUS)) {
            if (other.hurtServer(level, ArmoryCombat.source(level, attacker), damage)) {
                push(attacker, other, 0.55);
                hit.add(other);
            }
        }
        if (!hit.isEmpty()) {
            Vec3 at = attacker.getEyePosition().add(attacker.getLookAngle().scale(1.4)).subtract(0.0, 0.5, 0.0);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9f, 0.9f);
        }
        return hit;
    }

    private static List<LivingEntity> front(ServerLevel level, LivingEntity user, LivingEntity not, double reach) {
        Vec3 from = user.position();
        Vec3 dir = Vec3.directionFromRotation(0.0f, user.getYRot());
        List<LivingEntity> found = new ArrayList<>();
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(reach + 1.0, 1.8, reach + 1.0), e -> e != not && ArmoryCombat.isEnemy(user, e))) {
            Vec3 to = other.position().subtract(from).multiply(1.0, 0.0, 1.0);
            double far = to.length() - other.getBbWidth() / 2.0;
            if (far <= reach && (to.lengthSqr() < 0.09 || to.normalize().dot(dir) >= HALF_COS)) {
                found.add(other);
            }
        }
        return found;
    }

    private static void push(LivingEntity from, LivingEntity who, double strength) {
        Vec3 away = who.position().subtract(from.position()).multiply(1.0, 0.0, 1.0);
        if (away.lengthSqr() > 1.0e-4) {
            Vec3 dir = away.normalize().scale(strength * (1.0 - who.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)));
            who.push(dir.x, 0.10, dir.z);
        }
    }

    @Override
    public boolean canPerformAction(ItemInstance stack, ItemAbility ability) {
        return ability != ItemAbilities.SWORD_SWEEP && super.canPerformAction(stack, ability);
    }
}
