package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowKnifeGoal;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wie die Elster kämpft (seit 2.0): Sie umkreist ihren Gegner auf den Fußballen, sucht eine Blöße und ist nach jedem Angriff schon wieder fort. Ihre eine besondere Kunst: Sie zerfällt in einen
 * Schwarm Elstern und steht hinter ihm wieder auf. Wer dem Schwarm nachsieht, weiß, wo.
 */
public final class MagpieDuel {
    /** Ein Angriff: aus welchem Abstand, wie gern, wie lange danach nicht wieder, wie lange sie danach umherschleicht, bis wann sie sich noch mitdreht, was ein Treffer wiegt und wie breit er ist. */
    private record Art(String clip, double min, double max, int weight, int rest, int pause, int track, float turn, float factor, float half) {}

    private static final List<Art> ARTS = List.of(
            new Art("doppelzahn", 0.0, 2.8, 10, 55, 16, 15, 12.0f, 0.42f, 58.0f),
            new Art("wirbelklinge", 0.0, 2.5, 7, 120, 20, 5, 10.0f, 0.44f, 180.0f),
            new Art("genickstich", 0.0, 4.2, 7, 90, 18, 9, 26.0f, 0.80f, 42.0f),
            new Art("sprungschnitt", 3.2, 8.0, 11, 80, 16, 7, 24.0f, 1.30f, 65.0f),
            new Art("messerwurf", 5.0, 18.0, 8, 60, 12, 7, 26.0f, 0.0f, 0.0f));
    /** So weit von ihm kreist sie. */
    private static final double RING = 3.7;
    /** So lange (Ticks) fliegt der Schwarm; zwischen zwei Schwärmen liegt so viel Zeit und noch einmal bis zu so viel. */
    private static final int FLIGHT = 26;
    private static final int SWARMS = 250;
    private static final int SPREAD = 90;
    /** So kurz vor dem Hieb (Ticks) muss ein Schild hochkommen, damit sie daran abprallt. */
    private static final int PARRY = 10;

    private final MagpieEntity me;
    private RulerTimes.@Nullable Move move;
    private @Nullable Art art;
    private int tick;
    private int pause;
    private final long[] ready = new long[ARTS.size()];
    private long swarm;
    /** Noch so lange (Ticks) ist sie ein Schwarm. */
    private int hidden;
    private @Nullable Vec3 rises;
    private int side = 1;
    private int sideTicks;
    private Vec3 leapFrom = Vec3.ZERO;
    private Vec3 leapTo = Vec3.ZERO;
    private double leapHigh;
    private int leapTicks;
    private int leapTick;
    private int blows;
    private int lastBlow = -1000;
    private int lastHop = -1000;

    MagpieDuel(MagpieEntity me) {
        this.me = me;
    }

    void begin() {
        this.end();
        this.pause = 34;
        this.swarm = this.me.level().getGameTime() + 130L;
        this.me.act("vom_thron");
    }

    void end() {
        this.move = null;
        this.art = null;
        this.leapTicks = 0;
        this.hidden = 0;
        this.rises = null;
        this.blows = 0;
        this.me.setNoGravity(false);
        this.me.setInvisible(false);
        this.me.getNavigation().stop();
    }

    void idle() {
        if (this.hidden > 0) {
            this.rise((ServerLevel) this.me.level(), null);
        }
        this.move = null;
    }

    /** Ist sie gerade ein Schwarm? */
    public boolean hidden() {
        return this.hidden > 0;
    }

    /** Was sie gerade tut (für Prüfungen). */
    public String doing() {
        return this.hidden > 0 ? "schwarm" : this.art != null ? this.art.clip : this.move != null ? this.move.name() : "";
    }

    void struck(ServerLevel level) {
        if (this.me.tickCount - this.lastBlow > 45) {
            this.blows = 0;
        }
        this.lastBlow = this.me.tickCount;
        this.blows++;
    }

    // =====================================================================================
    // Jeden Augenblick
    // =====================================================================================

    void tick(ServerLevel level, LivingEntity target) {
        if (this.hidden > 0) {
            this.me.setDeltaMovement(Vec3.ZERO);
            if (--this.hidden == 0) {
                this.rise(level, target);
            }
            return;
        }
        this.leap();
        if (this.move != null) {
            this.moves(level, target);
            return;
        }
        this.pause--;
        double far = this.flat(target);
        boolean sees = this.me.getSensing().hasLineOfSight(target);
        if (sees && far < 15.0 && level.getGameTime() >= this.swarm) {
            this.scatter(level, target);
            return;
        }
        if (this.blows >= 3 && this.me.tickCount - this.lastHop > 70 && far < 3.4 && this.hop(level, target)) {
            return;
        }
        if (this.pause <= 0 && sees) {
            Art next = this.pick(level, far);
            if (next != null) {
                this.start(level, target, next);
                return;
            }
        }
        this.prowl(target, far, sees);
    }

    private @Nullable Art pick(ServerLevel level, double far) {
        int sum = 0;
        for (int i = 0; i < ARTS.size(); i++) {
            Art a = ARTS.get(i);
            sum += this.ready[i] <= level.getGameTime() && far >= a.min && far <= a.max ? a.weight : 0;
        }
        if (sum == 0) {
            return null;
        }
        int roll = this.random().nextInt(sum);
        for (int i = 0; i < ARTS.size(); i++) {
            Art a = ARTS.get(i);
            if (this.ready[i] <= level.getGameTime() && far >= a.min && far <= a.max && (roll -= a.weight) < 0) {
                this.ready[i] = level.getGameTime() + a.rest;
                return a;
            }
        }
        return null;
    }

    private void start(ServerLevel level, LivingEntity target, Art art) {
        this.art = art;
        this.play(art.clip);
        this.me.getNavigation().stop();
        this.me.setDeltaMovement(0.0, this.me.getDeltaMovement().y, 0.0);
    }

    private void play(String clip) {
        this.move = this.me.fencingTimes().get(clip);
        this.tick = 0;
        this.me.act(clip);
    }

    /** Für Vorführungen und Prüfungen: genau das hier, jetzt. */
    public void start(ServerLevel level, LivingEntity target, String clip) {
        if (clip.equals("schwarm")) {
            this.scatter(level, target);
            return;
        }
        ARTS.stream().filter(a -> a.clip.equals(clip)).findFirst().ifPresent(a -> this.start(level, target, a));
    }

    private void moves(ServerLevel level, LivingEntity target) {
        RulerTimes.Move now = this.move;
        Art art = this.art;
        int t = this.tick++;
        if (art != null) {
            if (t < art.track) {
                this.turn(target.position(), art.turn);
            }
            float[] hits = now.at("hit");
            for (int i = 0; i < hits.length; i++) {
                if (Math.round(hits[i]) - 3 == t) {
                    this.sound(ModSounds.TROOP_SWING.get(), 0.9f, 1.12f + this.random().nextFloat() * 0.16f);
                }
                if (Math.round(hits[i]) == t) {
                    this.sweep(level, target, art, i, now);
                    if (this.move != now) {
                        return;
                    }
                }
            }
            for (float at : now.at("jump")) {
                if (Math.round(at) == t) {
                    Vec3 to = target.position().subtract(this.toward(target.position()).scale(1.15 + target.getBbWidth() * 0.5));
                    this.leap(this.grounded(level, to), 12, 1.15);
                }
            }
            for (float at : now.at("dash")) {
                if (Math.round(at) == t) {
                    // ein Satz an ihm vorbei, in seine Flanke
                    Vec3 dir = this.toward(target.position());
                    Vec3 aside = new Vec3(-dir.z, 0.0, dir.x).scale(this.side);
                    Vec3 to = target.position().add(dir.scale(0.5)).add(aside.scale(1.35));
                    this.leap(this.grounded(level, to), 6, 0.12);
                    this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.5f);
                }
            }
            for (float at : now.at("throw")) {
                if (Math.round(at) == t) {
                    ThrowKnifeGoal.throwAt(level, this.me, target);
                }
            }
        }
        if (now.name().equals("schwarm") && t == Math.round(now.at("swarm")[0])) {
            this.vanish(level, target);
            return;
        }
        if (this.leapTicks == 0) {
            float step = now.step(t);
            Vec3 f = this.forward();
            Vec3 v = this.me.getDeltaMovement();
            this.me.setDeltaMovement(Math.abs(step) > 1.0e-4f ? f.x * step : v.x * 0.55, v.y, Math.abs(step) > 1.0e-4f ? f.z * step : v.z * 0.55);
        }
        if (t + 1 >= now.length()) {
            boolean rose = now.name().equals("erscheint");
            this.pause = art == null ? 2 : (this.wounded() ? art.pause * 2 / 3 : art.pause) + this.random().nextInt(10);
            this.move = null;
            this.art = null;
            if (rose) {
                this.start(level, target, ARTS.get(this.flat(target) < 3.0 ? 2 : 3));          // aus dem Schwarm gleich in den Stich
            }
        }
    }

    // =====================================================================================
    // Der Schwarm
    // =====================================================================================

    private void scatter(ServerLevel level, LivingEntity target) {
        // (ist die Hälfte ihrer Kraft dahin, kommt der Schwarm öfter)
        this.swarm = level.getGameTime() + (this.wounded() ? SWARMS * 2 / 3 : SWARMS) + this.random().nextInt(SPREAD);
        this.art = null;
        this.me.getNavigation().stop();
        this.play("schwarm");
        this.sound(MagpieGuild.SWARM.get(), 1.4f, 1.0f);
    }

    /** Nichts als Federn: Sie fliegt dorthin, wo er nicht hinsieht. */
    private void vanish(ServerLevel level, LivingEntity target) {
        Vec3 look = target.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        look = look.lengthSqr() < 1.0e-3 ? this.toward(target.position()) : look.normalize();
        Vec3 to = null;
        for (double turn : new double[] {0.0, 0.5, -0.5, 1.0, -1.0, 1.6, -1.6}) {
            Vec3 back = look.scale(-2.3).yRot((float) turn);
            Vec3 at = Court.ground(level, target.position().add(back), 3);
            if (at != null && Math.abs(at.y - target.getY()) < 2.5 && this.fits(level, at)) {
                to = at;
                break;
            }
        }
        this.rises = to == null ? this.me.position() : to;
        this.hidden = FLIGHT;
        this.move = null;
        this.art = null;
        this.leapTicks = 0;
        this.me.setNoGravity(false);
        this.me.setInvisible(true);
        level.sendParticles(ParticleTypes.SMOKE, this.me.getX(), this.me.getY() + 1.0, this.me.getZ(), 14, 0.25, 0.5, 0.25, 0.01);
        FlockEntity.swarm(level, this.me.position(), this.rises, FLIGHT);
    }

    private void rise(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 at = this.rises == null ? this.me.position() : this.rises;
        this.hidden = 0;
        this.rises = null;
        this.me.snapTo(at.x, at.y, at.z, this.me.getYRot(), 0.0f);
        this.me.needsSync = true;
        this.me.setInvisible(false);
        if (target != null) {
            this.turn(target.position(), 360.0f);
            this.play("erscheint");
        }
    }

    // =====================================================================================
    // Schritte
    // =====================================================================================

    /** Auf den Fußballen um ihn herum; ist er weit weg, ihm nach. */
    private void prowl(LivingEntity target, double far, boolean sees) {
        if (!sees || far > 8.0) {
            if (this.me.tickCount % 8 == 0 || this.me.getNavigation().isDone()) {
                this.me.getNavigation().moveTo(target, 1.15);
            }
            return;
        }
        this.me.getNavigation().stop();
        this.turn(target.position(), 24.0f);
        if (--this.sideTicks <= 0 || this.me.horizontalCollision && this.sideTicks < 40) {
            this.sideTicks = 26 + this.random().nextInt(50);
            this.side = this.me.horizontalCollision ? -this.side : this.random().nextBoolean() ? 1 : -1;
        }
        Vec3 dir = this.toward(target.position());
        Vec3 aside = new Vec3(-dir.z, 0.0, dir.x).scale(this.side * 0.135);
        double radial = Mth.clamp((far - RING) * 0.13, -0.13, 0.20);
        this.me.setDeltaMovement(aside.x + dir.x * radial, this.me.getDeltaMovement().y, aside.z + dir.z * radial);
    }

    /** Wird es ihr zu eng, springt sie zurück. */
    private boolean hop(ServerLevel level, LivingEntity target) {
        Vec3 dir = this.toward(target.position());
        for (double turn : new double[] {0.0, 0.7, -0.7}) {
            Vec3 to = Court.ground(level, this.me.position().subtract(dir.yRot((float) turn).scale(3.6)), 2);
            if (to != null && Math.abs(to.y - this.me.getY()) < 1.6 && this.fits(level, to)) {
                this.leap(to, 9, 0.75);
                this.blows = 0;
                this.lastHop = this.me.tickCount;
                this.pause = Math.max(this.pause, 9);
                return true;
            }
        }
        return false;
    }

    private void leap(Vec3 to, int ticks, double high) {
        this.leapFrom = this.me.position();
        this.leapTo = to;
        this.leapTicks = ticks;
        this.leapTick = 0;
        this.leapHigh = high;
        this.me.setNoGravity(true);
    }

    private void leap() {
        if (this.leapTicks <= 0) {
            return;
        }
        this.leapTick++;
        double u = this.leapTick / (double) this.leapTicks;
        Vec3 p = this.leapFrom.lerp(this.leapTo, u).add(0.0, 4.0 * this.leapHigh * u * (1.0 - u), 0.0);
        this.me.setDeltaMovement(p.subtract(this.me.position()));
        if (this.leapTick >= this.leapTicks) {
            this.leapTicks = 0;
            this.me.setNoGravity(false);
        }
    }

    /** Ist dort Platz für sie? */
    private boolean fits(ServerLevel level, Vec3 at) {
        return level.noCollision(this.me, this.me.getBoundingBox().move(at.add(0.0, 0.05, 0.0).subtract(this.me.position())));
    }

    private Vec3 grounded(ServerLevel level, Vec3 to) {
        Vec3 at = Court.ground(level, to, 3);
        return at == null ? this.me.position() : at;
    }

    private boolean wounded() {
        return this.me.getHealth() < this.me.getMaxHealth() * 0.5f;
    }

    private RandomSource random() {
        return this.me.getRandom();
    }

    private void sound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        this.me.level().playSound(null, this.me.getX(), this.me.getY() + 1.0, this.me.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    private void turn(Vec3 to, float max) {
        double dx = to.x - this.me.getX();
        double dz = to.z - this.me.getZ();
        if (dx * dx + dz * dz < 1.0e-4) {
            return;
        }
        float yaw = Mth.approachDegrees(this.me.getYRot(), (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f, max);
        this.me.setYRot(yaw);
        this.me.setYBodyRot(yaw);
        this.me.setYHeadRot(yaw);
    }

    private Vec3 forward() {
        float yaw = this.me.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
    }

    private Vec3 toward(Vec3 to) {
        Vec3 dir = to.subtract(this.me.position()).multiply(1.0, 0.0, 1.0);
        return dir.lengthSqr() < 1.0e-4 ? this.forward() : dir.normalize();
    }

    private double flat(LivingEntity other) {
        return Math.hypot(other.getX() - this.me.getX(), other.getZ() - this.me.getZ());
    }

    // =====================================================================================
    // Treffen
    // =====================================================================================

    private boolean foe(LivingEntity who, LivingEntity target) {
        if (who == this.me || !who.isAlive() || who instanceof ThiefEntity) {
            return false;
        }
        if (this.me.opponent() != null) {
            return who.getUUID().equals(this.me.opponent());
        }
        return who == target || who instanceof Player player && !player.isCreative() && !player.isSpectator() || who instanceof Mob mob && mob.getTarget() == this.me;
    }

    private void sweep(ServerLevel level, LivingEntity target, Art art, int index, RulerTimes.Move now) {
        float[] reaches = now.at("reach");
        double reach = (reaches.length == 0 ? 1.6 : reaches[Math.min(index, reaches.length - 1)]) + 0.5;
        Vec3 f = this.forward();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.me.getBoundingBox().inflate(reach + 0.6, 1.2, reach + 0.6), who -> this.foe(who, target))) {
            double near = this.flat(victim) - victim.getBbWidth() * 0.5;
            Vec3 d = this.toward(victim.position());
            double angle = Math.toDegrees(Math.acos(Mth.clamp(f.x * d.x + f.z * d.z, -1.0, 1.0)));
            if (near > reach || near > 0.7 && angle > art.half || !this.me.hasLineOfSight(victim)) {
                continue;
            }
            this.strike(level, victim, art.factor, d);
            if (this.move != now) {
                return;
            }
        }
    }

    private void strike(ServerLevel level, LivingEntity victim, float factor, Vec3 away) {
        float amount = (float) this.me.getAttributeValue(Attributes.ATTACK_DAMAGE) * factor;
        boolean duel = this.me.opponent() != null;
        if (victim instanceof Player player && player.isBlocking() && player.getTicksUsingItem() <= PARRY && player.getViewVector(1.0f).multiply(1.0, 0.0, 1.0).dot(away) < -0.3) {
            // im letzten Augenblick den Schild gehoben: Ihre Klingen prallen ab, und sie taumelt
            level.playSound(null, this.me.getX(), this.me.getY() + 1.0, this.me.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0f, 1.3f);
            level.sendParticles(ParticleTypes.CRIT, this.me.getX() - away.x * -0.6, this.me.getY() + 1.3, this.me.getZ() - away.z * -0.6, 8, 0.15, 0.15, 0.15, 0.2);
            this.art = null;
            this.leapTicks = 0;
            this.me.setNoGravity(false);
            this.play("taumelt");
            return;
        }
        if (duel) {
            amount = Math.min(amount, Math.max(0.5f, victim.getHealth() + victim.getAbsorptionAmount() - 2.0f));       // sie will gewinnen, nicht töten
        }
        victim.damageCooldownTime = 0;
        DamageSource source = this.me.damageSources().mobAttack(this.me);
        if (victim.hurtServer(level, source, amount)) {
            this.me.setLastHurtMob(victim);
            victim.knockback(0.14, -away.x, -away.z, source, amount);
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 4, 0.2, 0.3, 0.2, 0.2);
        }
        if (duel && victim.getHealth() <= 5.0f && victim instanceof net.minecraft.server.level.ServerPlayer player) {
            Nest.lost(level, this.me, player);
        }
    }
}
