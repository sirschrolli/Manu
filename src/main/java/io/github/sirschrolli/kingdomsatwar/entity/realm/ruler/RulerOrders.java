package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.registry.RulerEntities;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Befehle der Herrscher an ihre Leute (seit 2.0): Pfeilregen (unter freiem Himmel; Kreise am Boden zeigen, wo er niedergeht), die Wache
 * (Männer eilen herbei), und Morwen ruft ihre Raben. Er weist mit der Waffe auf den Gegner – in diesem Augenblick geschieht es.
 */
public final class RulerOrders {
    private static final int GUARDS = 3;
    private static final int GUARD_CALLS = 2;
    /** Radius eines Pfeilfelds. */
    private static final float FIELD = 2.7f;
    private static final int FALL = 34;

    private RulerOrders() {}

    /** Gibt der Herrscher jetzt einen Befehl? (Dann beginnt er ihn.) */
    static boolean give(RealmLordEntity lord, ServerLevel level, LivingEntity target, RulerAttack.Situation now) {
        if (now.distance() < 3.4 && now.foes() > 0 && lord.getRandom().nextInt(4) != 0) {
            return false;                                                         // mitten im Handgemenge hebt er keine Hand
        }
        List<RulerAttack> choices = new ArrayList<>();
        if (lord.look() == RulerLook.MORWEN) {
            choices.add(RAVENS);
        }
        if (level.canSeeSky(target.blockPosition().above())) {
            choices.add(volley(lord));
        }
        if (lord.guardsCalled() < GUARD_CALLS && lord.raid() == null && men(lord, level).size() < 4) {
            choices.add(guard(lord));
        }
        if (choices.isEmpty()) {
            return false;
        }
        lord.start(level, choices.get(lord.getRandom().nextInt(choices.size())));
        return true;
    }

    private static final RulerAttack RAVENS = RulerAttack.of("rabenruf").rest(0, 10).track(12, 16.0f)
            .begin((lord, level, i) -> lord.sound(ModSounds.RAVEN_CAW.get(), 3.0f, 0.6f))
            .on("order", (lord, level, i) -> ravens(lord, level, lord.isBroken() ? 7 : 5));
    private static final RulerAttack VOLLEY = order("befehl", RulerOrders::arrows);
    private static final RulerAttack VOLLEY_2 = order("befehl2", RulerOrders::arrows);
    private static final RulerAttack GUARD = order("befehl", RulerOrders::guards);
    private static final RulerAttack GUARD_2 = order("befehl2", RulerOrders::guards);

    private static RulerAttack volley(RealmLordEntity lord) {
        return lord.isBroken() ? VOLLEY_2 : VOLLEY;
    }

    private static RulerAttack guard(RealmLordEntity lord) {
        return lord.isBroken() ? GUARD_2 : GUARD;
    }

    private static RulerAttack order(String clip, RulerAttack.Effect effect) {
        return RulerAttack.of(clip).rest(0, 8).track(16, 16.0f)
                .begin((lord, level, i) -> lord.sound(ModSounds.SOLDIER_WARCRY.get(), 2.2f, 0.82f * lord.look().pitch()))
                .on("order", effect);
    }

    /** Für Tests und Vorführungen: der Befehl {@code name} (arrows, guards, ravens) sofort. */
    public static void force(RealmLordEntity lord, ServerLevel level, String name) {
        switch (name) {
            case "arrows" -> lord.start(level, volley(lord));
            case "guards" -> lord.start(level, guard(lord));
            default -> lord.start(level, RAVENS);
        }
    }

    // =====================================================================================
    // Pfeilregen
    // =====================================================================================

    /** Drei Felder um den Gegner: eins, wo er steht, die anderen, wohin er laufen könnte. */
    private static void arrows(RealmLordEntity lord, ServerLevel level, int index) {
        LivingEntity target = lord.getTarget();
        Vec3 c = target == null ? lord.position().add(lord.forward().scale(7.0)) : target.position();
        Vec3 run = target == null ? Vec3.ZERO : target.getDeltaMovement().multiply(1.0, 0.0, 1.0);
        RandomSource random = lord.getRandom();
        double a = run.lengthSqr() > 0.002 ? Math.atan2(run.z, run.x) : random.nextDouble() * Mth.TWO_PI;
        level.playSound(null, c.x, c.y + 10.0, c.z, SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.HOSTILE, 3.0f, 0.7f);
        field(lord, level, c, 0);
        field(lord, level, c.add(Math.cos(a) * 4.4, 0.0, Math.sin(a) * 4.4), 7);
        double b = a + (random.nextBoolean() ? 1.0 : -1.0) * (1.6 + random.nextDouble() * 0.8);
        field(lord, level, c.add(Math.cos(b) * 4.8, 0.0, Math.sin(b) * 4.8), 14);
    }

    private static void field(RealmLordEntity lord, ServerLevel level, Vec3 at, int later) {
        Vec3 ground = lord.ground(at);
        SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, ground.add(0.0, 0.05, 0.0), null, 0xC8281E, FALL + later, FIELD)
                .onTick(fx -> {
                    int left = FALL + later - fx.tickCount;
                    if (left == 9) {
                        rain(lord, level, ground);
                    }
                }).onExpire(fx -> {
                    lord.fresh();
                    level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.ARROW_HIT, SoundSource.HOSTILE, 2.0f, 0.8f);
                    for (LivingEntity victim : lord.near(level, ground, FIELD, 2.4)) {
                        victim.damageCooldownTime = 0;
                        victim.hurtServer(level, lord.damageSources().mobAttack(lord), 9.0f * RulerLook.might(lord.realm().kind()));
                    }
                }).spawn();
    }

    /** Die Pfeile selbst: für das Auge (der Treffer zählt, wenn der Kreis voll ist). */
    private static void rain(RealmLordEntity lord, ServerLevel level, Vec3 ground) {
        RandomSource random = lord.getRandom();
        for (int i = 0; i < 13; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = Math.sqrt(random.nextDouble()) * (FIELD - 0.2);
            Arrow arrow = new Arrow(level, ground.x + Math.cos(a) * r, ground.y + 15.0 + random.nextDouble() * 4.0, ground.z + Math.sin(a) * r,
                    new ItemStack(Items.ARROW), null);
            arrow.setOwner(lord);
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            arrow.setBaseDamage(0.0);
            arrow.setDeltaMovement((random.nextDouble() - 0.5) * 0.08, -1.9, (random.nextDouble() - 0.5) * 0.08);
            level.addFreshEntity(arrow);
        }
        level.playSound(null, ground.x, ground.y + 6.0, ground.z, SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 3.0f, 0.6f);
    }

    // =====================================================================================
    // Die Wache
    // =====================================================================================

    static List<RealmWarriorEntity> men(RealmLordEntity lord, ServerLevel level) {
        return level.getEntitiesOfClass(RealmWarriorEntity.class, lord.getBoundingBox().inflate(16.0, 6.0, 16.0),
                w -> w != lord && w.isAlive() && w.realm() == lord.realm());
    }

    /** Männer der Wache eilen in den Saal; die, die schon da sind, fassen neuen Mut. */
    private static void guards(RealmLordEntity lord, ServerLevel level, int index) {
        LivingEntity target = lord.getTarget();
        lord.guardsCalled(lord.guardsCalled() + 1);
        lord.sound(SoundEvents.BELL_BLOCK, 2.4f, 0.8f);
        for (RealmWarriorEntity man : men(lord, level)) {
            man.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0, false, false));
            man.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 0, false, false));
            if (target != null) {
                man.setTarget(target);
            }
        }
        RandomSource random = lord.getRandom();
        int called = 0;
        for (int tries = 0; tries < 60 && called < GUARDS; tries++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = 5.0 + random.nextDouble() * 6.0;
            Vec3 at = lord.ground(lord.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r));
            BlockPos pos = BlockPos.containing(at);
            if (Math.abs(at.y - lord.getY()) > 2.5 || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() || level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                    || target != null && target.position().distanceToSqr(at) < 9.0) {
                continue;
            }
            WarriorRole role = called == 0 ? WarriorRole.KNIGHT : WarriorRole.FOOTMAN;
            RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (man == null) {
                continue;
            }
            man.setRealm(lord.realm());
            man.snapTo(at.x, at.y, at.z, random.nextFloat() * 360.0f, 0.0f);
            BlockPos post = lord.post();
            if (post != null) {
                man.setPost(post, lord.castle());
            }
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
            man.setPersistenceRequired();
            level.addFreshEntityWithPassengers(man);
            level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.8, at.z, 10, 0.3, 0.6, 0.3, 0.02);
            if (target != null) {
                man.setTarget(target);
            }
            called++;
        }
    }

    // =====================================================================================
    // Morwens Raben
    // =====================================================================================

    /** Raben fliegen auf und stürzen nacheinander auf den Gegner. */
    static void ravens(RealmLordEntity lord, ServerLevel level, int count) {
        int there = level.getEntitiesOfClass(WarRavenEntity.class, lord.getBoundingBox().inflate(24.0)).size();
        @Nullable LivingEntity prey = lord.getTarget();
        RandomSource random = lord.getRandom();
        for (int i = 0; i < Math.min(count, 10 - there); i++) {
            WarRavenEntity raven = RulerEntities.WAR_RAVEN.get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (raven == null) {
                continue;
            }
            double a = i * Mth.TWO_PI / count;
            raven.snapTo(lord.getX() + Math.cos(a) * 0.9, lord.getY() + 1.9 + random.nextDouble() * 0.5, lord.getZ() + Math.sin(a) * 0.9, random.nextFloat() * 360.0f, 0.0f);
            raven.send(lord, prey, 2, 26 + i * 9);
            raven.setDeltaMovement(Math.cos(a) * 0.35, 0.42, Math.sin(a) * 0.35);
            level.addFreshEntity(raven);
        }
        lord.sound(ModSounds.RAVEN_FLAP.get(), 2.4f, 0.8f);
    }
}
