package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildDragon;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Senses;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Donnerbüchse (seit 2.0): rechte Taste halten lädt sie – Pulver, Schrot, zwei Stöße mit dem Ladestock ({@link #LOAD} Ticks) –, der nächste Klick schießt.
 * {@link #PELLETS} Schrotkugeln fliegen in einem Kegel: aus der Nähe verheerend, auf Abstand kaum mehr als ein Kratzer. Der Rückstoß wirft einen nach hinten, Rauch
 * steht vor der Mündung, und jeder im Umkreis von {@link #LOUD} Blöcken hört es – auch schlafende Drachen. Unter Wasser zündet das Pulver nicht, im Regen manchmal
 * nicht.
 */
public class BlunderbussItem extends ProjectileWeaponItem {
    public static final int LOAD = 44;
    public static final int PELLETS = 10;
    public static final double SPREAD = 0.075;
    public static final double NEAR = 5.0;
    public static final double RANGE = 20.0;
    /** Schaden einer Kugel bis {@link #NEAR} Blöcke und am Ende der Reichweite. */
    public static final float FULL = 2.6f;
    public static final float LEAST = 0.6f;
    public static final float LOUD = 48.0f;
    public static final float WET = 0.18f;
    private static final int USE_DURATION = 72000;

    public BlunderbussItem(Properties properties) {
        super(properties);
    }

    public static boolean loaded(ItemStack stack) {
        ChargedProjectiles charge = stack.get(DataComponents.CHARGED_PROJECTILES);
        return charge != null && !charge.isEmpty();
    }

    /** So lange dauert das Laden (Ticks); „Schnellladen“ verkürzt es wie bei der Armbrust. */
    public static int loading(ItemStack stack, LivingEntity entity) {
        return Math.max(8, Mth.floor(EnchantmentHelper.modifyCrossbowChargingTime(stack, entity, LOAD / 20.0f) * 20.0f));
    }

    @Override
    public Predicate<ItemStack> getAllSupportedProjectiles() {
        return stack -> stack.is(HeroArms.POWDER_CHARGE.get());
    }

    @Override
    public int getDefaultProjectileRange() {
        return 9;
    }

    @Override
    public ItemStack getDefaultCreativeAmmo(@Nullable Player player, ItemStack weapon) {
        return new ItemStack(HeroArms.POWDER_CHARGE.get());
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float power, float uncertainty, float angle, @Nullable LivingEntity target) {
        // (Schrot ist zu schnell, um es fliegen zu sehen: siehe fire)
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getOffhandItem().isEmpty()) {
            return InteractionResult.PASS;                                              // (sie braucht beide Hände)
        }
        ItemStack stack = player.getItemInHand(hand);
        if (loaded(stack)) {
            boolean rain = level.isRainingAt(player.blockPosition().above());
            if (player.isUnderWater() || rain && level instanceof ServerLevel && level.getRandom().nextFloat() < WET) {
                fizzle(level, player, stack);
            } else if (!rain || level instanceof ServerLevel) {
                // (im Regen weiß der eigene Bildschirm nicht, ob das Pulver zündet: Dann wartet er auf den Server)
                this.fire(level, player, stack, hand, rain);
            }
            return InteractionResult.CONSUME;
        }
        if (player.getProjectile(stack).isEmpty() && !player.hasInfiniteMaterials()) {
            if (level instanceof ServerLevel && player instanceof ServerPlayer hero) {
                hero.sendSystemMessage(Component.translatable("message.kingdomsatwar.blunderbuss_empty"), true);
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    /** (geladen oder leer: Es ist dieselbe Büchse, sie sinkt nicht aus der Hand) */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(this);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return USE_DURATION;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        // die Handgriffe klingen im Takt der Bewegung (buechse_laedt: 25 Teile)
        int all = loading(stack, entity);
        int now = USE_DURATION - remaining;
        step(server, entity, now, Math.round(all * 0.22f), ModSounds.BLUNDERBUSS_POWDER.get(), 0.8f, 1.0f);
        step(server, entity, now, Math.round(all * 0.54f), ModSounds.BLUNDERBUSS_RAM.get(), 0.8f, 1.05f);
        step(server, entity, now, Math.round(all * 0.65f), ModSounds.BLUNDERBUSS_RAM.get(), 0.9f, 0.95f);
        step(server, entity, now, all, ModSounds.BLUNDERBUSS_COCK.get(), 1.0f, 1.0f);
    }

    private static void step(ServerLevel level, LivingEntity who, int now, int when, SoundEvent sound, float volume, float pitch) {
        if (now == when) {
            level.playSound(null, who.getX(), who.getY(), who.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (USE_DURATION - remaining < loading(stack, entity) || !(entity instanceof Player player)) {
            return false;
        }
        ItemStack charge = player.getProjectile(stack);
        List<ItemStack> taken = charge.isEmpty() ? List.of() : draw(stack, charge, player);
        if (taken.isEmpty()) {
            return false;
        }
        stack.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(HeroArms.POWDER_CHARGE.get()))));
        return true;
    }

    /** Es zischt nur: nasses Pulver. Die Ladung bleibt im Lauf. */
    private static void fizzle(Level level, Player player, ItemStack stack) {
        player.getCooldowns().addCooldown(stack, 14);
        if (level instanceof ServerLevel server) {
            Vec3 at = muzzle(player);
            server.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 5, 0.05, 0.05, 0.05, 0.01);
            server.playSound(null, at.x, at.y, at.z, ModSounds.BLUNDERBUSS_WET.get(), SoundSource.PLAYERS, 0.8f, 1.0f);
            if (player instanceof ServerPlayer hero) {
                hero.sendSystemMessage(Component.translatable("message.kingdomsatwar.blunderbuss_wet"), true);
            }
        }
    }

    private static Vec3 muzzle(LivingEntity shooter) {
        Vec3 look = shooter.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0.0f, shooter.getYRot() + 90.0f);
        return shooter.getEyePosition().add(look.scale(1.5)).add(right.scale(0.22)).subtract(0.0, 0.22, 0.0);
    }

    private void fire(Level level, Player player, ItemStack stack, InteractionHand hand, boolean tell) {
        Vec3 look = player.getLookAngle();
        double kick = player.isCrouching() ? 0.22 : 0.55;
        player.push(-look.x * kick, 0.08 - look.y * kick * 0.5, -look.z * kick);
        Gestures.show(player, Gestures.RECOIL);
        if (tell && player instanceof ServerPlayer hero) {
            player.needsSync = true;
            Gestures.tell(hero, Gestures.RECOIL);
        }
        player.getCooldowns().addCooldown(stack, 12);
        if (level instanceof ServerLevel server) {
            shoot(server, player);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
            stack.hurtAndBreak(1, player, hand);
        }
    }

    /** Der Schuss: Schrot in einem Kegel, Feuer und Rauch vor der Mündung, ein Donnern. Gibt zurück, wen wie viele Punkte Schaden trafen. */
    public static Map<LivingEntity, Float> shoot(ServerLevel level, LivingEntity shooter) {
        Vec3 eye = shooter.getEyePosition();
        Vec3 look = shooter.getLookAngle();
        RandomSource random = level.getRandom();
        Map<LivingEntity, Float> hits = new LinkedHashMap<>();
        for (int i = 0; i < PELLETS; i++) {
            double wide = i == 0 ? 0.0 : SPREAD;
            Vec3 dir = look.add(random.nextGaussian() * wide, random.nextGaussian() * wide, random.nextGaussian() * wide).normalize();
            Vec3 end = eye.add(dir.scale(RANGE));
            BlockHitResult wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
            Vec3 stop = wall.getType() == HitResult.Type.MISS ? end : wall.getLocation();
            EntityHitResult hit = ProjectileUtil.getEntityHitResult(shooter, eye, stop, new AABB(eye, stop).inflate(1.0), e -> target(shooter, e), eye.distanceToSqr(stop));
            if (hit != null && hit.getEntity() instanceof LivingEntity victim) {
                double far = hit.getLocation().distanceTo(eye);
                float share = (float) Mth.clamp((far - NEAR) / (RANGE - NEAR), 0.0, 1.0);
                hits.merge(victim, Mth.lerp(share, FULL, LEAST), Float::sum);
            } else if (wall.getType() != HitResult.Type.MISS) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(wall.getBlockPos())), stop.x, stop.y, stop.z, 4, 0.04, 0.04, 0.04, 0.05);
                level.sendParticles(ParticleTypes.SMOKE, stop.x, stop.y, stop.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        DamageSource source = level.damageSources().mobProjectile(shooter, shooter);
        hits.forEach((victim, damage) -> {
            if (victim.hurtServer(level, source, damage)) {
                Vec3 away = victim.position().subtract(shooter.position()).multiply(1.0, 0.0, 1.0).normalize();
                double push = Math.min(1.1, 0.25 + damage * 0.04);
                victim.push(away.x * push, 0.14, away.z * push);
            }
        });
        bang(level, shooter, look);
        if (shooter instanceof ServerPlayer hero) {
            hits.forEach((victim, damage) -> Achievements.grant(hero, "kingdoms/blunderbuss"));
            if (hits.size() >= 3) {
                Achievements.grant(hero, "armoury/triple_shot");
            }
        }
        return hits;
    }

    private static boolean target(LivingEntity shooter, Entity entity) {
        return entity != shooter && !entity.isSpectator() && entity.isPickable() && (!(entity instanceof LivingEntity) || ArmoryCombat.isEnemy(shooter, entity));
    }

    private static void bang(ServerLevel level, LivingEntity shooter, Vec3 look) {
        Vec3 at = muzzle(shooter);
        for (int i = 0; i < 10; i++) {
            // eine Feuerzunge und dahinter der Rauch, der langsam aufsteigt
            Vec3 p = at.add(look.scale(0.12 * i));
            level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 2, 0.05 + 0.02 * i, 0.05 + 0.02 * i, 0.05 + 0.02 * i, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 2, 0.10 + 0.03 * i, 0.10 + 0.03 * i, 0.10 + 0.03 * i, 0.02);
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x + look.x * 0.8, at.y + look.y * 0.8, at.z + look.z * 0.8, 9, 0.35, 0.25, 0.35, 0.012);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.08);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.0);
        level.playSound(null, at.x, at.y, at.z, ModSounds.BLUNDERBUSS_FIRE.get(), SoundSource.PLAYERS, 1.0f, 0.95f + level.getRandom().nextFloat() * 0.1f);
        level.gameEvent(shooter, GameEvent.EXPLODE, at);
        io.github.sirschrolli.kingdomsatwar.war.Courage.shock(level, at, 11.0, 16.0f, shooter);
        if (shooter instanceof ServerPlayer player) {
            Senses.noise(level, player, at, LOUD);
            WildDragon.noise(level, player, at, LOUD);
        }
    }
}
