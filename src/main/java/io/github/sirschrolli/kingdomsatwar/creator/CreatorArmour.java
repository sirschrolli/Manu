package io.github.sirschrolli.kingdomsatwar.creator;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creator.DivineFx;
import io.github.sirschrolli.kingdomsatwar.entity.creator.DivineShotEntity;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Was die Rüstung Schrollis kann (Beute, seit 2.0):
 * <ul>
 *     <li><b>Flügelreif:</b> Er sieht die Zeit – Geschosse, die auf seinen Träger zufliegen, verlieren in {@value #SLOW_RADIUS} Blöcken fast allen Schwung;</li>
 *     <li><b>Muskelpanzer:</b> fällt das Leben unter {@value #LAST_PERCENT} Prozent, bricht Licht aus dem Sonnenstein, wirft alle Feinde zurück und schützt für einige
 *     Sekunden (alle {@value #NOVA_COOLDOWN} Ticks);</li>
 *     <li><b>Kriegsrock:</b> jeder besiegte Gegner macht {@value #RUSH_TICKS} Ticks lang schneller und stärker, bis zu dreifach;</li>
 *     <li><b>Stiefel:</b> ein zweiter Sprung mitten in der Luft, und kein Fallschaden.</li>
 * </ul>
 * Wer alle vier trägt, für den kämpft der Himmel: Jeder {@value #STAR_EVERY}. volle Hieb ruft einen Stern herab, und hinter dem Kopf steht der Strahlenkranz.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class CreatorArmour {
    public static final double SLOW_RADIUS = 5.0;
    /** So viel ihres Schwungs behalten sie. */
    public static final double SLOWED = 0.22;
    private static final String SLOW_TAG = KingdomsAtWar.MODID + ".slowed";
    public static final int LAST_PERCENT = 30;
    public static final int NOVA_COOLDOWN = 1200;
    public static final double NOVA_RADIUS = 6.0;
    public static final float NOVA_DAMAGE = 14.0f;
    public static final int RUSH_TICKS = 160;
    public static final int STAR_EVERY = 6;
    public static final float STAR_DAMAGE = 22.0f;
    private static final String HITS = KingdomsAtWar.MODID + ":creator_star_hits";
    /** So hoch trägt der zweite Sprung, und so weit mit dem Lauf. */
    public static final double LEAP_UP = 0.62;
    public static final double LEAP_ON = 0.22;

    private CreatorArmour() {}

    public static boolean diadem(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(CreatorBlocks.CREATOR_DIADEM.get());
    }

    public static boolean cuirass(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).is(CreatorBlocks.CREATOR_CUIRASS.get());
    }

    public static boolean kilt(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.LEGS).is(CreatorBlocks.CREATOR_KILT.get());
    }

    public static boolean greaves(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.FEET).is(CreatorBlocks.CREATOR_GREAVES.get());
    }

    /** Alle vier Teile. */
    public static boolean whole(LivingEntity entity) {
        return diadem(entity) && cuirass(entity) && kilt(entity) && greaves(entity);
    }

    // ------------------------------------------------------------------ Flügelreif

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() && diadem(player)) {
            slow(player.level(), player);
        }
    }

    /** Bremst jedes feindliche Geschoss, das auf ihn zufliegt, ein einziges Mal. Gibt zurück, wie viele es waren. */
    public static int slow(ServerLevel level, LivingEntity wearer) {
        int slowed = 0;
        Vec3 middle = wearer.position().add(0.0, wearer.getBbHeight() * 0.5, 0.0);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, wearer.getBoundingBox().inflate(SLOW_RADIUS), Entity::isAlive)) {
            Vec3 motion = shot.getDeltaMovement();
            if (shot.getOwner() == wearer || shot.entityTags().contains(SLOW_TAG) || motion.lengthSqr() < 0.09 || motion.dot(middle.subtract(shot.position())) <= 0.0) {
                continue;
            }
            shot.addTag(SLOW_TAG);
            shot.setDeltaMovement(motion.scale(SLOWED));
            shot.needsSync = true;
            Vec3 at = shot.position();
            DivineFx.ring(level, ModParticles.DIVINE_SPARK.get(), at, 0.5, 8);
            level.playSound(null, at.x, at.y, at.z, ModSounds.SCHROLLI_TICK.get(), SoundSource.PLAYERS, 0.5f, 1.2f);
            slowed++;
        }
        return slowed;
    }

    // ------------------------------------------------------------------ Muskelpanzer

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity hurt = event.getEntity();
        if (!(hurt.level() instanceof ServerLevel level)) {
            return;
        }
        if (hurt instanceof Player player && player.isAlive() && cuirass(player) && player.getHealth() <= player.getMaxHealth() * LAST_PERCENT / 100.0f) {
            nova(level, player);
        }
        // alle vier Teile: der Stern
        if (event.getSource().getEntity() instanceof ServerPlayer striker && event.getSource().is(DamageTypes.PLAYER_ATTACK) && striker != hurt && whole(striker)) {
            int hits = striker.getPersistentData().getIntOr(HITS, 0) + 1;
            if (hits >= STAR_EVERY) {
                hits = 0;
                DivineShotEntity.star(level, striker, hurt.position(), 16.0, 1.5, STAR_DAMAGE, 2.6);
            }
            striker.getPersistentData().putInt(HITS, hits);
        }
    }

    /** Licht bricht aus dem Sonnenstein ({@code false}: Er hat sich noch nicht erholt). */
    public static boolean nova(ServerLevel level, Player player) {
        ItemStack plate = player.getItemBySlot(EquipmentSlot.CHEST);
        if (player.getCooldowns().isOnCooldown(plate)) {
            return false;
        }
        player.getCooldowns().addCooldown(plate, NOVA_COOLDOWN);
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 3));
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 1));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2));
        Vec3 at = player.position();
        DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, CreatorArts.floor(level, at).add(0.0, 0.1, 0.0), DivineFx.GOLD, 14, 0.8f).param(0.46f).spawn();
        DivineFx.flash(level, at.add(0.0, 1.2, 0.0), DivineFx.WHITE);
        DivineFx.sparks(level, at.add(0.0, 1.2, 0.0), 50, 0.6, 0.4);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.2, at.z, 30, 0.4, 0.5, 0.4, 0.25);
        level.playSound(null, at.x, at.y, at.z, ModSounds.SCHROLLI_SUPERNOVA.get(), SoundSource.PLAYERS, 0.6f, 1.2f);
        for (LivingEntity e : CreatorArts.foes(level, player, player.getBoundingBox().inflate(NOVA_RADIUS, 3.0, NOVA_RADIUS))) {
            if (DivineFx.flat(e.position(), at) <= NOVA_RADIUS + e.getBbWidth() * 0.5) {
                CreatorArts.hit(level, player, ItemStack.EMPTY, e, NOVA_DAMAGE);
                CreatorArts.push(at, e, 1.3, 0.45);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ Kriegsrock

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && event.getEntity() != player && kilt(player)) {
            rush(player);
        }
    }

    /** Siegesrausch: eine Stufe mehr Kraft und Tempo, höchstens drei. Gibt die Stufe zurück. */
    public static int rush(ServerPlayer player) {
        MobEffectInstance now = player.getEffect(MobEffects.STRENGTH);
        int stage = now != null && now.getDuration() <= RUSH_TICKS ? Math.min(2, now.getAmplifier() + 1) : 0;
        player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, RUSH_TICKS, stage, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, RUSH_TICKS, stage, false, false, true));
        DivineFx.ring(player.level(), ModParticles.DIVINE_SPARK.get(), player.position().add(0.0, 0.9, 0.0), 0.9, 14);
        return stage + 1;
    }

    // ------------------------------------------------------------------ Stiefel

    /** Der Stoß des zweiten Sprungs (auf beiden Seiten derselbe). */
    public static Vec3 leap(Player player) {
        Vec3 motion = player.getDeltaMovement();
        Vec3 on = player.isSprinting() ? Vec3.directionFromRotation(0.0f, player.getYRot()).scale(LEAP_ON) : Vec3.ZERO;
        return new Vec3(motion.x * 1.05 + on.x, LEAP_UP, motion.z * 1.05 + on.z);
    }

    /** Darf er mitten in der Luft noch einmal springen? */
    public static boolean canLeap(Player player) {
        return greaves(player) && !player.onGround() && !player.isInWater() && !player.isInLava() && !player.onClimbable() && !player.isPassenger() && !player.isFallFlying()
                && !player.getAbilities().flying && !player.isSpectator();
    }

    /** Auf dem Server: Klang, Federn und Licht für alle, und der Fall beginnt von vorn. */
    public static boolean leapt(ServerPlayer player) {
        if (!canLeap(player)) {
            return false;
        }
        player.resetFallDistance();
        ServerLevel level = player.level();
        level.playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.SCHROLLI_WINGS.get(), SoundSource.PLAYERS, 0.6f, 1.3f);
        level.sendParticles(ModParticles.DIVINE_FEATHER.get(), player.getX(), player.getY(), player.getZ(), 6, 0.3, 0.1, 0.3, 0.05);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(), player.getZ(), 10, 0.3, 0.05, 0.3, 0.05);
        return true;
    }

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_FALL) && greaves(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** (Nur für Prüfungen: ob ein Gegner getroffen werden dürfte.) */
    public static boolean foe(Player player, LivingEntity entity) {
        return ArmoryCombat.isEnemy(player, entity);
    }
}
