package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Das Blasrohr (seit 2.0): rechte Taste halten – es geht an den Mund, nach {@link #BREATH} Ticks ist die Brust voll –, loslassen bläst. Es ist fast lautlos: Kein Wesen
 * hört den Schuss. Seine Pfeile richten wenig an, aber sie vergiften ({@link DartItem.Kind#POISON}) oder schläfern ein ({@link DartItem.Kind#SLEEP}).
 */
public class BlowgunItem extends ProjectileWeaponItem {
    /** Weniger Luft holen als das: kein Schuss. */
    public static final int LEAST = 4;
    public static final int BREATH = 13;
    public static final float SPEED = 2.5f;

    public BlowgunItem(Properties properties) {
        super(properties);
    }

    @Override
    public Predicate<ItemStack> getAllSupportedProjectiles() {
        return stack -> stack.getItem() instanceof DartItem;
    }

    @Override
    public int getDefaultProjectileRange() {
        return 14;
    }

    @Override
    public ItemStack getDefaultCreativeAmmo(@Nullable Player player, ItemStack weapon) {
        return new ItemStack(HeroArms.BLOW_DART.get());
    }

    /** (Ein Kratzer mehr ist keine andere Waffe: Sie sinkt nicht aus der Hand.) */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(this);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getProjectile(stack).isEmpty() && !player.hasInfiniteMaterials()) {
            return InteractionResult.FAIL;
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
        return 72000;
    }

    /** Wie voll die Brust nach so vielen Ticks ist (0 bis 1). */
    public static float breath(int ticks) {
        return ticks < LEAST ? 0.0f : Math.min(1.0f, 0.35f + 0.65f * (ticks - LEAST) / (BREATH - LEAST));
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        float breath = breath(this.getUseDuration(stack, entity) - remaining);
        ItemStack dart = player.getProjectile(stack);
        if (breath <= 0.0f || dart.isEmpty()) {
            return false;
        }
        List<ItemStack> shots = draw(stack, dart, player);
        if (level instanceof ServerLevel server && !shots.isEmpty()) {
            this.shoot(server, player, player.getUsedItemHand(), stack, shots, breath * SPEED, 0.5f, false, null);
            // (leise: ein Hauch, den nur Leute in der Nähe hören)
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BLOWGUN_BLOW.get(), SoundSource.PLAYERS, 0.7f, 0.9f + 0.2f * breath);
        }
        Gestures.show(player, Gestures.BLOW);
        player.awardStat(Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(stack, 6);
        return true;
    }

    @Override
    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack projectile, boolean isCrit) {
        DartItem.Kind kind = projectile.getItem() instanceof DartItem dart ? dart.kind() : DartItem.Kind.PLAIN;
        return new DartEntity(level, shooter, projectile.copyWithCount(1), weapon, kind);
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float power, float uncertainty, float angle, @Nullable LivingEntity target) {
        projectile.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + angle, 0.0f, power, uncertainty);
    }
}
