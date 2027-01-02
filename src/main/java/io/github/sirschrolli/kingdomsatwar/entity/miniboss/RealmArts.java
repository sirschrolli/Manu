package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bausteine für die Künste der Mini-Bosse der Dimensionen (seit 2.0). Jede kündigt sich an, ehe sie trifft:
 * <ul>
 *     <li>{@link Nova} – ein Warnkreis um ihn füllt sich, dann bricht es los;</li>
 *     <li>{@link Rift} – ein Riss läuft auf das Ziel zu, dann bricht Stück für Stück etwas aus ihm hervor;</li>
 *     <li>{@link Barrage} – Warnkreise rings um das Ziel, dann schlagen sie nacheinander ein;</li>
 *     <li>{@link Vortex} – ein Sog zieht alle ringsum zu ihm hin, dann ein Stoß;</li>
 *     <li>{@link Blink} – er vergeht und steht im Rücken des Ziels, dann ein Hieb;</li>
 *     <li>{@link Bind} – ein Kreis unter dem Ziel: wer nicht hinaustritt, wird festgehalten;</li>
 *     <li>{@link Summon} – Male am Boden, dann erheben sich dort seine Diener.</li>
 * </ul>
 * Farbe, Teilchen und Klänge gibt das Aussehen ({@link Look}) vor, was ein Treffer zusätzlich bewirkt, {@link OnHit}.
 */
public final class RealmArts {
    private RealmArts() {}

    /** Wie eine Kunst aussieht und klingt: Leitfarbe (Warnkreise, Risse), Teilchen, Klang beim Ausholen und beim Treffen. */
    public record Look(int color, ParticleOptions particle, SoundEvent charge, SoundEvent strike, float pitch) {}

    /** Was ein Treffer zusätzlich bewirkt (Gift, Feuer, Langsamkeit …). */
    @FunctionalInterface
    public interface OnHit {
        OnHit NONE = (level, boss, victim) -> {};

        void hit(ServerLevel level, Mob boss, LivingEntity victim);

        static OnHit effect(Holder<MobEffect> effect, int ticks, int amplifier) {
            return (level, boss, victim) -> victim.addEffect(new MobEffectInstance(effect, ticks, amplifier), boss);
        }

        static OnHit fire(int seconds) {
            return (level, boss, victim) -> victim.igniteForSeconds(seconds);
        }

        default OnHit and(OnHit other) {
            return (level, boss, victim) -> {
                this.hit(level, boss, victim);
                other.hit(level, boss, victim);
            };
        }
    }

    static MiniBossCore core(Mob boss) {
        return ((MiniBoss) boss).miniBoss();
    }

    static boolean enraged(Mob boss) {
        return ((MiniBoss) boss).isEnraged();
    }

    /** Der Boden unter einem Punkt (höchstens fünf Blöcke tiefer), oder null. */
    public static @Nullable Vec3 floor(ServerLevel level, Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        for (int i = 0; i < 7; i++) {
            BlockPos below = p.below();
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && !level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return new Vec3(at.x, p.getY(), at.z);
            }
            p = below;
        }
        return null;
    }

    /** Ein Punkt im Wasser oder in der Luft zählt auch (für Kämpfe unter Wasser): dann eben die Stelle selbst. */
    static Vec3 ground(ServerLevel level, Vec3 at) {
        Vec3 g = floor(level, at.add(0.0, 2.0, 0.0));
        return g != null ? g : at;
    }

    /** Ein Ring aus Teilchen am Boden (zeigt, wie weit etwas reicht). */
    static void ring(ServerLevel level, ParticleOptions particle, Vec3 c, double r, int n) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2.0 / n;
            level.sendParticles(particle, c.x + Math.cos(a) * r, c.y + 0.1, c.z + Math.sin(a) * r, 1, 0.0, 0.02, 0.0, 0.0);
        }
    }

    // =====================================================================================
    // Nova: ein Warnkreis um ihn, dann bricht es los
    // =====================================================================================

    public static final class Nova extends MiniSpecial {
        private final Mob boss;
        private final Look look;
        private final double radius;
        private final int windup;
        private final float damage;
        private final double knock;
        private final int rechargeMin;
        private final int rechargeVar;
        private final boolean rage;
        private final OnHit onHit;

        public Nova(String id, Mob boss, Look look, double radius, int windup, float damage, double knock, int weight, int rechargeMin,
                int rechargeVar, boolean rage, OnHit onHit) {
            super(id, windup + 10, weight);
            this.boss = boss;
            this.look = look;
            this.radius = radius;
            this.windup = windup;
            this.damage = damage;
            this.knock = knock;
            this.rechargeMin = rechargeMin;
            this.rechargeVar = rechargeVar;
            this.rage = rage;
            this.onHit = onHit;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < this.radius + 0.5;
        }

        @Override
        public boolean enragedOnly() {
            return this.rage;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, this.boss.position().add(0.0, 0.03, 0.0), null, this.look.color(), this.windup,
                    (float) this.radius).spawn();
            core(this.boss).sound(this.look.charge(), 2.2f, this.look.pitch());
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            Vec3 c = this.boss.position();
            if (t < this.windup) {
                if (t % 2 == 0) {
                    RandomSource random = this.boss.getRandom();
                    for (int i = 0; i < 4; i++) {
                        double a = random.nextDouble() * Math.PI * 2.0;
                        double r = Math.sqrt(random.nextDouble()) * this.radius;
                        level.sendParticles(this.look.particle(), c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0.0, 0.04, 0.0, 0.01);
                    }
                }
                return;
            }
            if (t == this.windup) {
                this.boss.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.05, 0.0), null, this.look.color(), 12, 0.8f)
                        .param((float) (this.radius / 12.0)).spawn();
                level.sendParticles(this.look.particle(), c.x, c.y + 0.4, c.z, 70, this.radius * 0.45, 0.35, this.radius * 0.45, 0.05);
                ring(level, this.look.particle(), c, this.radius, 28);
                MiniBossCore core = core(this.boss);
                core.sound(this.look.strike(), 2.4f, this.look.pitch());
                for (LivingEntity victim : core.foesAround(c, this.radius, 1.5, 3.0)) {
                    if (core.hurt(level, victim, this.damage)) {
                        if (this.knock > 0.0) {
                            MiniBossCore.knock(victim, c, this.knock, 0.35);
                        }
                        this.onHit.hit(level, this.boss, victim);
                    }
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return this.rechargeMin + random.nextInt(Math.max(1, this.rechargeVar));
        }
    }

    // =====================================================================================
    // Riss: läuft auf das Ziel zu, dann bricht es Stück für Stück hervor
    // =====================================================================================

    public static final class Rift extends MiniSpecial {
        private static final int OPEN = 14;
        private final Mob boss;
        private final Look look;
        private final SpellFxEntity.Kind eruption;
        private final int eruptionColor;
        private final float eruptionSize;
        private final int segments;
        private final float damage;
        private final int rechargeMin;
        private final int rechargeVar;
        private final boolean rage;
        private final OnHit onHit;
        private final IntSet struck = new IntOpenHashSet();
        private Vec3 dir = Vec3.ZERO;
        private Vec3 from = Vec3.ZERO;

        /** @param eruption was hervorbricht (Felsspitze, Ranke, Säule, Kristall …); {@code segments} Stücke im Abstand von zwei Blöcken. */
        public Rift(String id, Mob boss, Look look, SpellFxEntity.Kind eruption, int eruptionColor, float eruptionSize, int segments, float damage,
                int weight, int rechargeMin, int rechargeVar, boolean rage, OnHit onHit) {
            super(id, OPEN + segments * 2 + 6, weight);
            this.boss = boss;
            this.look = look;
            this.eruption = eruption;
            this.eruptionColor = eruptionColor;
            this.eruptionSize = eruptionSize;
            this.segments = segments;
            this.damage = damage;
            this.rechargeMin = rechargeMin;
            this.rechargeVar = rechargeVar;
            this.rage = rage;
            this.onHit = onHit;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 3.0 && distance < this.segments * 2.0 + 2.0;
        }

        @Override
        public boolean enragedOnly() {
            return this.rage;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            Vec3 to = target.position().subtract(this.boss.position()).multiply(1.0, 0.0, 1.0);
            this.dir = to.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, this.boss.yBodyRot) : to.normalize();
            this.from = this.boss.position();
            this.struck.clear();
            this.boss.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            double length = this.segments * 2.0 + 1.0;
            SpellFxEntity.create(level, SpellFxEntity.Kind.FISSURE, this.from.add(this.dir.scale(1.2)).add(0.0, 0.03, 0.0), null, this.look.color(),
                    OPEN + this.segments * 2 + 8, 0.7f).param(3.0f).end(this.from.add(this.dir.scale(length))).spawn();
            core(this.boss).sound(this.look.charge(), 2.0f, this.look.pitch());
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            int k = (t - OPEN) / 2;
            if (t < OPEN) {
                this.boss.getLookControl().setLookAt(this.from.add(this.dir.scale(6.0)).add(0.0, 1.5, 0.0));
                return;
            }
            if ((t - OPEN) % 2 != 0 || k >= this.segments) {
                return;
            }
            Vec3 g = ground(level, this.from.add(this.dir.scale(2.0 + 2.0 * k)));
            SpellFxEntity eruption = SpellFxEntity.create(level, this.eruption, g, null, this.eruptionColor, 20, this.eruptionSize).param(0.35f);
            if (this.eruption == SpellFxEntity.Kind.COG) {
                // (die Sägeblätter stehen längs der Spur)
                eruption.setYRot((float) Math.toDegrees(Math.atan2(-this.dir.x, this.dir.z)));
            }
            eruption.spawn();
            level.sendParticles(this.look.particle(), g.x, g.y + 0.4, g.z, 10, 0.4, 0.3, 0.4, 0.06);
            MiniBossCore core = core(this.boss);
            if (k % 2 == 0) {
                core.sound(this.look.strike(), 1.6f, this.look.pitch() + k * 0.03f);
            }
            for (LivingEntity victim : core.foesAround(g, 1.5, 1.5, 3.0)) {
                if (this.struck.add(victim.getId()) && core.hurt(level, victim, this.damage)) {
                    victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.55, 0.0));
                    victim.needsSync = true;
                    this.onHit.hit(level, this.boss, victim);
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return this.rechargeMin + random.nextInt(Math.max(1, this.rechargeVar));
        }
    }

    // =====================================================================================
    // Hagel: Warnkreise rings um das Ziel, dann schlagen sie nacheinander ein
    // =====================================================================================

    public static final class Barrage extends MiniSpecial {
        private final Mob boss;
        private final Look look;
        private final SpellFxEntity.Kind impact;
        private final int count;
        private final double spread;
        private final double radius;
        private final int windup;
        private final float damage;
        private final int rechargeMin;
        private final int rechargeVar;
        private final boolean rage;
        private final OnHit onHit;
        private final List<Vec3> spots = new ArrayList<>();

        /** @param impact was einschlägt (Säule, Druckwelle …); {@code count} Einschläge bis {@code spread} Blöcke um das Ziel. */
        public Barrage(String id, Mob boss, Look look, SpellFxEntity.Kind impact, int count, double spread, double radius, int windup, float damage,
                int weight, int rechargeMin, int rechargeVar, boolean rage, OnHit onHit) {
            super(id, windup + count * 4 + 8, weight);
            this.boss = boss;
            this.look = look;
            this.impact = impact;
            this.count = count;
            this.spread = spread;
            this.radius = radius;
            this.windup = windup;
            this.damage = damage;
            this.rechargeMin = rechargeMin;
            this.rechargeVar = rechargeVar;
            this.rage = rage;
            this.onHit = onHit;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 3.5 && distance < 22.0;
        }

        @Override
        public boolean enragedOnly() {
            return this.rage;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            this.spots.clear();
            RandomSource random = this.boss.getRandom();
            // der erste genau unter dem Ziel, die übrigen ringsum
            this.spots.add(ground(level, target.position()));
            for (int i = 1; i < this.count; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = this.spread * (0.45 + random.nextDouble() * 0.55);
                this.spots.add(ground(level, target.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r)));
            }
            for (int i = 0; i < this.spots.size(); i++) {
                SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, this.spots.get(i).add(0.0, 0.03, 0.0), null, this.look.color(), this.windup + i * 4,
                        (float) this.radius).spawn();
            }
            this.boss.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            core(this.boss).sound(this.look.charge(), 2.2f, this.look.pitch());
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            // seit 3.3.6: ein Zahnrad stürzt herab – es erscheint so viele Ticks vor dem Einschlag, wie es fällt
            int lead = this.impact == SpellFxEntity.Kind.COG ? SpellFxEntity.COG_FALL : 0;
            if (lead > 0 && t >= this.windup - lead && (t - this.windup + lead) % 4 == 0) {
                int j = (t - this.windup + lead) / 4;
                if (j < this.spots.size()) {
                    SpellFxEntity.create(level, SpellFxEntity.Kind.COG, this.spots.get(j), null, this.look.color(), 34, (float) this.radius * 0.75f)
                            .param(4.5f).spawn();
                }
            }
            if (t < this.windup) {
                this.boss.getLookControl().setLookAt(target, 30.0f, 30.0f);
                return;
            }
            if ((t - this.windup) % 4 != 0) {
                return;
            }
            int i = (t - this.windup) / 4;
            if (i >= this.spots.size()) {
                return;
            }
            Vec3 s = this.spots.get(i);
            if (lead == 0) {
                SpellFxEntity fx = SpellFxEntity.create(level, this.impact, s.add(0.0, 0.05, 0.0), null, this.look.color(), 16,
                        (float) this.radius * 0.6f);
                if (this.impact == SpellFxEntity.Kind.PILLAR) {
                    fx.param(4.0f);
                } else if (this.impact == SpellFxEntity.Kind.SHOCKWAVE) {
                    fx.param(0.12f);
                }
                fx.spawn();
            }
            level.sendParticles(this.look.particle(), s.x, s.y + 0.5, s.z, 24, this.radius * 0.35, 0.4, this.radius * 0.35, 0.06);
            MiniBossCore core = core(this.boss);
            core.sound(this.look.strike(), 1.8f, this.look.pitch() + i * 0.04f);
            for (LivingEntity victim : core.foesAround(s, this.radius, 1.5, 3.0)) {
                if (core.hurt(level, victim, this.damage)) {
                    this.onHit.hit(level, this.boss, victim);
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return this.rechargeMin + random.nextInt(Math.max(1, this.rechargeVar));
        }
    }

    // =====================================================================================
    // Sog: zieht alle ringsum zu ihm hin, dann ein Stoß
    // =====================================================================================

    public static final class Vortex extends MiniSpecial {
        private final Mob boss;
        private final Look look;
        private final double radius;
        private final int pull;
        private final double strength;
        private final float damage;
        private final int rechargeMin;
        private final int rechargeVar;
        private final boolean rage;
        private final OnHit onHit;

        public Vortex(String id, Mob boss, Look look, double radius, int pull, double strength, float damage, int weight, int rechargeMin, int rechargeVar,
                boolean rage, OnHit onHit) {
            super(id, pull + 12, weight);
            this.boss = boss;
            this.look = look;
            this.radius = radius;
            this.pull = pull;
            this.strength = strength;
            this.damage = damage;
            this.rechargeMin = rechargeMin;
            this.rechargeVar = rechargeVar;
            this.rage = rage;
            this.onHit = onHit;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 2.5 && distance < this.radius;
        }

        @Override
        public boolean enragedOnly() {
            return this.rage;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            SpellFxEntity.create(level, SpellFxEntity.Kind.VORTEX, this.boss.position().add(0.0, this.boss.getBbHeight() * 0.5, 0.0), null, this.look.color(),
                    this.pull + 8, (float) Math.min(3.5, this.radius * 0.35)).spawn();
            core(this.boss).sound(this.look.charge(), 2.4f, this.look.pitch());
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            Vec3 c = this.boss.position();
            MiniBossCore core = core(this.boss);
            if (t < this.pull) {
                // spiralig nach innen
                for (int i = 0; i < 3; i++) {
                    double a = (t * 0.45 + i * 2.1);
                    double r = this.radius * (1.0 - (t % 10) / 10.0);
                    level.sendParticles(this.look.particle(), c.x + Math.cos(a) * r, c.y + 0.6, c.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
                }
                for (LivingEntity victim : core.foesAround(c, this.radius, 2.0, 4.0)) {
                    Vec3 to = c.subtract(victim.position()).multiply(1.0, 0.0, 1.0);
                    double d = to.length();
                    if (d < 1.6) {
                        continue;
                    }
                    double resist = Math.max(0.0, 1.0 - victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) * 0.6);
                    Vec3 v = to.scale(this.strength * resist / d);
                    victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.8, 1.0, 0.8).add(v.x, 0.0, v.z));
                    victim.needsSync = true;
                }
                return;
            }
            if (t == this.pull) {
                this.boss.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.05, 0.0), null, this.look.color(), 10, 0.8f).param(0.3f).spawn();
                level.sendParticles(this.look.particle(), c.x, c.y + 0.8, c.z, 60, 1.4, 0.6, 1.4, 0.12);
                core.sound(this.look.strike(), 2.4f, this.look.pitch());
                for (LivingEntity victim : core.foesAround(c, 3.2, 1.5, 3.0)) {
                    if (core.hurt(level, victim, this.damage)) {
                        MiniBossCore.knock(victim, c, 1.1, 0.4);
                        this.onHit.hit(level, this.boss, victim);
                    }
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return this.rechargeMin + random.nextInt(Math.max(1, this.rechargeVar));
        }
    }

    // =====================================================================================
    // Phasensprung: er vergeht und steht im Rücken des Ziels, dann ein Hieb
    // =====================================================================================

    public static final class Blink extends MiniSpecial {
        private static final int VANISH = 10;
        private static final int STRIKE = 7;
        private final Mob boss;
        private final Look look;
        private final float damage;
        private final int rechargeMin;
        private final int rechargeVar;
        private final boolean rage;
        private final OnHit onHit;
        private boolean landed;

        public Blink(String id, Mob boss, Look look, float damage, int weight, int rechargeMin, int rechargeVar, boolean rage, OnHit onHit) {
            super(id, VANISH + STRIKE + 6, weight);
            this.boss = boss;
            this.look = look;
            this.damage = damage;
            this.rechargeMin = rechargeMin;
            this.rechargeVar = rechargeVar;
            this.rage = rage;
            this.onHit = onHit;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 4.0 && distance < 20.0;
        }

        @Override
        public boolean enragedOnly() {
            return this.rage;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            this.landed = false;
            core(this.boss).sound(this.look.charge(), 2.0f, this.look.pitch());
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            Vec3 p = this.boss.position();
            if (t < VANISH) {
                level.sendParticles(this.look.particle(), p.x, p.y + this.boss.getBbHeight() * 0.5, p.z, 6, this.boss.getBbWidth() * 0.5,
                        this.boss.getBbHeight() * 0.4, this.boss.getBbWidth() * 0.5, 0.02);
                return;
            }
            if (t == VANISH) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y + 1.0, p.z, 30, 0.4, 0.8, 0.4, 0.1);
                Vec3 back = target.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
                back = back.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 1.0) : back.normalize();
                for (Vec3 at : new Vec3[] {target.position().subtract(back.scale(2.2)), target.position().add(back.yRot(1.57f).scale(2.2)),
                        target.position().add(back.yRot(-1.57f).scale(2.2)), target.position().add(back.scale(2.2))}) {
                    Vec3 g = floor(level, at.add(0.0, 1.5, 0.0));
                    if (g != null && level.noCollision(this.boss, this.boss.getBoundingBox().move(g.subtract(this.boss.position())))) {
                        this.boss.teleportTo(g.x, g.y, g.z);
                        this.landed = true;
                        break;
                    }
                }
                Vec3 q = this.boss.position();
                level.sendParticles(this.look.particle(), q.x, q.y + 1.0, q.z, 30, 0.4, 0.8, 0.4, 0.08);
                core(this.boss).sound(this.look.strike(), 1.6f, this.look.pitch() + 0.3f);
                this.boss.getLookControl().setLookAt(target, 90.0f, 90.0f);
                return;
            }
            this.boss.getLookControl().setLookAt(target, 60.0f, 60.0f);
            if (t == VANISH + STRIKE && this.landed && this.boss.distanceTo(target) < 3.6) {
                this.boss.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                MiniBossCore core = core(this.boss);
                core.sound(net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG, 1.6f, 0.7f);
                if (core.foe(target) && core.hurt(level, target, this.damage)) {
                    MiniBossCore.knock(target, this.boss.position(), 0.7, 0.3);
                    this.onHit.hit(level, this.boss, target);
                }
            }
        }

        @Override
        public boolean roots() {
            return true;
        }

        @Override
        public int recharge(RandomSource random) {
            return this.rechargeMin + random.nextInt(Math.max(1, this.rechargeVar));
        }
    }

    // =====================================================================================
    // Bann: ein Kreis unter dem Ziel – wer nicht hinaustritt, wird festgehalten
    // =====================================================================================

    public static final class Bind extends MiniSpecial {
        private final Mob boss;
        private final Look look;
        private final SpellFxEntity.Kind cage;
        private final int windup;
        private final int hold;
        private final float damage;
        private final int rechargeMin;
        private final int rechargeVar;
        private final boolean rage;
        private final OnHit onHit;
        private Vec3 at = Vec3.ZERO;

        /** @param cage was ihn festhält (Kerker, Ranke …); {@code hold} Ticks lang. */
        public Bind(String id, Mob boss, Look look, SpellFxEntity.Kind cage, int windup, int hold, float damage, int weight, int rechargeMin,
                int rechargeVar, boolean rage, OnHit onHit) {
            super(id, windup + 8, weight);
            this.boss = boss;
            this.look = look;
            this.cage = cage;
            this.windup = windup;
            this.hold = hold;
            this.damage = damage;
            this.rechargeMin = rechargeMin;
            this.rechargeVar = rechargeVar;
            this.rage = rage;
            this.onHit = onHit;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 18.0;
        }

        @Override
        public boolean enragedOnly() {
            return this.rage;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            this.at = ground(level, target.position());
            SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, this.at.add(0.0, 0.03, 0.0), null, this.look.color(), this.windup, 1.6f).spawn();
            this.boss.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            core(this.boss).sound(this.look.charge(), 2.0f, this.look.pitch());
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            if (t < this.windup) {
                this.boss.getLookControl().setLookAt(target, 30.0f, 30.0f);
                if (t % 3 == 0) {
                    ring(level, this.look.particle(), this.at, 1.6, 10);
                }
                return;
            }
            if (t != this.windup) {
                return;
            }
            MiniBossCore core = core(this.boss);
            core.sound(this.look.strike(), 2.0f, this.look.pitch());
            for (LivingEntity victim : core.foesAround(this.at, 1.7, 1.5, 3.0)) {
                // (eine Blase ist so groß wie ihr Durchmesser – sie umschließt ihn ganz)
                float size = this.cage == SpellFxEntity.Kind.BUBBLE ? victim.getBbHeight() * 1.3f : 1.0f;
                SpellFxEntity.create(level, this.cage, victim.position(), null, this.look.color(), this.hold, size).param(0.25f).anchor(victim).spawn();
                victim.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, this.hold, 6), this.boss);
                victim.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.JUMP_BOOST, this.hold, 128), this.boss);
                victim.setDeltaMovement(Vec3.ZERO);
                victim.needsSync = true;
                if (this.damage > 0.0f) {
                    core.hurt(level, victim, this.damage);
                }
                this.onHit.hit(level, this.boss, victim);
                level.sendParticles(this.look.particle(), victim.getX(), victim.getY(0.5), victim.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return this.rechargeMin + random.nextInt(Math.max(1, this.rechargeVar));
        }
    }

    // =====================================================================================
    // Ruf: Male am Boden, dann erheben sich dort seine Diener
    // =====================================================================================

    public static final class Summon extends MiniSpecial {
        private final Mob boss;
        private final Look look;
        private final Supplier<? extends EntityType<? extends Mob>> type;
        private final int count;
        private final int max;
        private final int windup;
        private final Consumer<Mob> setup;
        private final int rechargeMin;
        private final int rechargeVar;
        private final boolean rage;
        private final List<Vec3> spots = new ArrayList<>();

        public Summon(String id, Mob boss, Look look, Supplier<? extends EntityType<? extends Mob>> type, int count, int max, int windup, int weight,
                int rechargeMin, int rechargeVar, boolean rage, Consumer<Mob> setup) {
            super(id, windup + 6, weight);
            this.boss = boss;
            this.look = look;
            this.type = type;
            this.count = count;
            this.max = max;
            this.windup = windup;
            this.setup = setup;
            this.rechargeMin = rechargeMin;
            this.rechargeVar = rechargeVar;
            this.rage = rage;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return this.boss.level() instanceof ServerLevel level && core(this.boss).minionCount(level) <= this.max - this.count;
        }

        @Override
        public boolean enragedOnly() {
            return this.rage;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            this.spots.clear();
            RandomSource random = this.boss.getRandom();
            int n = Math.min(this.count + (enraged(this.boss) ? 1 : 0), this.max - core(this.boss).minionCount(level));
            for (int i = 0; i < n * 6 && this.spots.size() < n; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = 2.5 + random.nextDouble() * 2.5;
                Vec3 at = floor(level, new Vec3(this.boss.getX() + Math.cos(a) * r, this.boss.getY() + 1.5, this.boss.getZ() + Math.sin(a) * r));
                if (at == null && this.boss.isInWater()) {
                    at = new Vec3(this.boss.getX() + Math.cos(a) * r, this.boss.getY() + 0.5, this.boss.getZ() + Math.sin(a) * r);
                }
                if (at != null) {
                    this.spots.add(at);
                    SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.03, 0.0), null, this.look.color(), this.windup, 0.9f).spawn();
                }
            }
            this.boss.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            core(this.boss).sound(this.look.charge(), 2.0f, this.look.pitch());
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            if (t < this.windup) {
                if (t % 2 == 0) {
                    for (Vec3 s : this.spots) {
                        level.sendParticles(this.look.particle(), s.x, s.y + 0.15, s.z, 2, 0.25, 0.05, 0.25, 0.03);
                    }
                }
                return;
            }
            if (t != this.windup) {
                return;
            }
            MiniBossCore core = core(this.boss);
            for (Vec3 s : this.spots) {
                Mob minion = this.type.get().create(level, EntitySpawnReason.MOB_SUMMONED);
                if (minion == null) {
                    continue;
                }
                minion.snapTo(s.x, s.y, s.z, this.boss.getRandom().nextFloat() * 360.0f, 0.0f);
                minion.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(s)), EntitySpawnReason.MOB_SUMMONED, null);
                minion.setCanPickUpLoot(false);
                for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                    minion.setDropChance(slot, 0.0f);
                }
                this.setup.accept(minion);
                minion.setTarget(target);
                level.addFreshEntity(minion);
                core.addMinion(minion);
                level.sendParticles(this.look.particle(), s.x, s.y + 0.8, s.z, 16, 0.3, 0.6, 0.3, 0.05);
            }
            core.sound(this.look.strike(), 2.0f, this.look.pitch());
        }

        @Override
        public int recharge(RandomSource random) {
            return this.rechargeMin + random.nextInt(Math.max(1, this.rechargeVar));
        }
    }

    /** Ein Abstand in Blöcken zwischen zwei Punkten (waagerecht). */
    static double flat(Vec3 a, Vec3 b) {
        return Mth.length(a.x - b.x, a.z - b.z);
    }
}
