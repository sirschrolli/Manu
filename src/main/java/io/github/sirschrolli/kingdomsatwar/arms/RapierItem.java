package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * Das Stahlrapier (seit 2.0): eine schmale, lange Klinge – schnell, aber mit wenig Wucht. Seine Stärke ist die <b>Parade</b>: Wer im richtigen Augenblick die rechte
 * Taste drückt ({@link #PARRY} Ticks lang), fängt einen Hieb von vorn ab, und sein nächster Stich trifft doppelt ({@link Riposte}). Wer zu früh oder zu spät ist,
 * muss {@link #REST} Ticks warten.
 */
public class RapierItem extends Item {
    public static final AttackRange RANGE = new AttackRange(0.0f, 3.5f, 0.0f, 5.5f, 0.1f, 1.0f);
    /** So lange (Ticks) fängt die Parade einen Hieb ab. */
    public static final int PARRY = 9;
    /** Danach ruht sie so lange … */
    public static final int REST = 30;
    /** … nach einer gelungenen Parade nur so lange. */
    public static final int QUICK = 7;

    public RapierItem(Properties properties) {
        super(properties);
    }

    /** (Ein Kratzer mehr ist keine andere Waffe: Sie sinkt nicht aus der Hand.) */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(this);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack left = player.getOffhandItem();
        if (hand != InteractionHand.MAIN_HAND || left.getItem() instanceof BlockItem || left.has(DataComponents.CONSUMABLE)) {
            return InteractionResult.PASS;                                              // (Fackel setzen und essen geht vor)
        }
        ItemStack stack = player.getItemInHand(hand);
        player.getCooldowns().addCooldown(stack, REST);
        Gestures.show(player, Gestures.PARRY);
        if (player instanceof ServerPlayer hero) {
            Riposte.raise(hero);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.RAPIER_RAISE.get(), SoundSource.PLAYERS, 0.7f, 0.95f + level.getRandom().nextFloat() * 0.1f);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
        return super.getAttackDamageBonus(victim, damage, source) + (source.getEntity() instanceof Player player && Riposte.ready(player) ? damage : 0.0f);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof Player player && attacker.level() instanceof ServerLevel level && Riposte.take(player)) {
            Vec3 c = target.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, 18, 0.25, 0.35, 0.25, 0.3);
            level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.2, 0.3, 0.2, 0.4);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.RAPIER_RIPOSTE.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

    @Override
    public boolean canPerformAction(ItemInstance stack, ItemAbility ability) {
        return ability != ItemAbilities.SWORD_SWEEP && super.canPerformAction(stack, ability);
    }
}
