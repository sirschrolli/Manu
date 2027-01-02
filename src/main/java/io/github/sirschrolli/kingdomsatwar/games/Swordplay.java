package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.entity.arena.GladiatorNetEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowKnifeGoal;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.siege.Blasts;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wie die Kämpfer der Arena fechten (seit 2.0): Jeder umkreist seinen Gegner im Abstand seiner Waffe, sucht sich aus seinen Hieben einen aus, wehrt manchmal ab – und dann und wann zeigt er
 * seine eine besondere Kunst ({@link Fighter.Special}). Jede kündigt sich an, und gegen jede hilft etwas: zur Seite gehen, sich ducken, springen, warten.
 */
public final class Swordplay {
    /** So kurz vor dem Hieb (Ticks) muss ein Schild hochkommen, damit er daran abprallt. */
    private static final int PARRY = 10;

    private final GladiatorEntity me;
    private RulerTimes.@Nullable Move move;
    private Fighter.@Nullable Art art;
    /** Führt er gerade seine besondere Kunst vor? */
    private boolean special;
    private int tick;
    private int pause;
    private final long[] ready = new long[8];
    private long nextSpecial;
    /** So viele Sprünge kommen noch (der Löwe springt dreimal). */
    private int again;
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
    private int lastGuard = -1000;
    /** Hat sein letzter Hieb getroffen? */
    private boolean touched;

    Swordplay(GladiatorEntity me) {
        this.me = me;
    }

    void begin() {
        this.end();
        this.pause = 20;
        this.nextSpecial = this.me.level().getGameTime() + 90L + this.random().nextInt(50);
    }

    void end() {
        this.move = null;
        this.art = null;
        this.special = false;
        this.again = 0;
        this.leapTicks = 0;
        this.blows = 0;
        this.me.setNoGravity(false);
        this.me.getNavigation().stop();
    }

    void idle() {
        this.move = null;
        this.art = null;
        this.special = false;
    }

    /** Was er gerade tut (für Prüfungen). */
    public String doing() {
        return this.move == null ? "" : this.move.name();
    }

    void struck() {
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
        this.leap();
        if (this.move != null) {
            this.moves(level, target);
            return;
        }
        this.pause--;
        double far = this.flat(target);
        boolean sees = this.me.getSensing().hasLineOfSight(target);
        Fighter.Special art = this.me.who().special;
        if (sees && this.pause <= 0 && level.getGameTime() >= this.nextSpecial && far >= art.min() && far <= art.max()) {
            this.show(level, target);
            return;
        }
        if (this.blows >= 3 && this.me.tickCount - this.lastHop > 80 && far < 3.2 && this.hop(level, target)) {
            return;
        }
        if (this.pause <= 0 && sees) {
            Fighter.Art next = this.pick(level, far);
            if (next != null) {
                this.start(next);
                return;
            }
        }
        this.prowl(target, far, sees);
    }

    private Fighter.@Nullable Art pick(ServerLevel level, double far) {
        List<Fighter.Art> arts = this.me.who().arts;
        int sum = 0;
        for (int i = 0; i < arts.size(); i++) {
            Fighter.Art a = arts.get(i);
            sum += this.ready[i] <= level.getGameTime() && far >= a.min() && far <= a.max() ? a.weight() : 0;
        }
        if (sum == 0) {
            return null;
        }
        int roll = this.random().nextInt(sum);
        for (int i = 0; i < arts.size(); i++) {
            Fighter.Art a = arts.get(i);
            if (this.ready[i] <= level.getGameTime() && far >= a.min() && far <= a.max() && (roll -= a.weight()) < 0) {
                this.ready[i] = level.getGameTime() + a.rest();
                return a;
            }
        }
        return null;
    }

    private void start(Fighter.Art art) {
        this.art = art;
        this.special = false;
        this.touched = false;
        this.play(art.clip());
        this.me.getNavigation().stop();
        this.me.setDeltaMovement(0.0, this.me.getDeltaMovement().y, 0.0);
    }

    private void play(String clip) {
        this.move = this.me.fencingTimes().get(clip);
        this.tick = 0;
        this.me.act(clip);
    }

    /** Seine besondere Kunst, jetzt. */
    public void show(ServerLevel level, LivingEntity target) {
        Fighter who = this.me.who();
        this.nextSpecial = level.getGameTime() + (this.wounded() ? who.special.rest() * 2L / 3L : who.special.rest()) + this.random().nextInt(70);
        this.again = who == Fighter.LION ? 2 : 0;
        this.spring(who);
        Arenas.shows(level, this.me);
    }

    private void spring(Fighter who) {
        // (der Löwe springt mit dem Scheitelhau; alle anderen haben dafür ihre eigene Bewegung)
        String clip = who == Fighter.LION ? "scheitelhau" : who.special.clip();
        this.start(new Fighter.Art(clip, 0.0, 99.0, 0, 0, who == Fighter.FENCER ? 4 : 18, who == Fighter.BOAR ? 12 : 9, 24.0f, who == Fighter.LION ? 1.1f : 1.3f, who == Fighter.FOX ? 45.0f : 70.0f));
        this.special = true;
    }

    private void moves(ServerLevel level, LivingEntity target) {
        RulerTimes.Move now = this.move;
        Fighter.Art art = this.art;
        int t = this.tick++;
        if (art != null) {
            if (t < art.track()) {
                this.turn(target.position(), art.turn());
            }
            float[] hits = now.at("hit");
            for (int i = 0; i < hits.length; i++) {
                if (Math.round(hits[i]) - 3 == t) {
                    this.sound(ModSounds.TROOP_SWING.get(), 0.9f, (this.me.who().damage > 12.0f ? 0.84f : 1.06f) + this.random().nextFloat() * 0.14f);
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
                    this.turn(target.position(), 360.0f);
                    Vec3 to = target.position().subtract(this.toward(target.position()).scale(1.3 + target.getBbWidth() * 0.5));
                    int land = hits.length > 0 ? Math.max(6, Math.round(hits[0]) - t - 1) : 12;
                    this.leap(this.grounded(level, to), land, this.special && this.me.who() == Fighter.PLUME ? 3.4 : this.special ? 2.2 : 1.3);
                }
            }
            for (float at : now.at("dash")) {
                if (Math.round(at) == t) {
                    Vec3 dir = this.toward(target.position());
                    Vec3 aside = new Vec3(-dir.z, 0.0, dir.x).scale(this.side);
                    this.leap(this.grounded(level, target.position().add(dir.scale(0.5)).add(aside.scale(1.35))), 6, 0.12);
                    this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.5f);
                }
            }
            if (this.special) {
                this.works(level, target, now, t);
                if (this.move != now) {
                    return;
                }
            } else {
                for (float at : now.at("throw")) {
                    if (Math.round(at) == t) {
                        ThrowKnifeGoal.throwAt(level, this.me, target);
                    }
                }
            }
        }
        if (this.leapTicks == 0) {
            float step = now.step(t);
            Vec3 f = this.forward();
            Vec3 v = this.me.getDeltaMovement();
            this.me.setDeltaMovement(Math.abs(step) > 1.0e-4f ? f.x * step : v.x * 0.55, v.y, Math.abs(step) > 1.0e-4f ? f.z * step : v.z * 0.55);
        }
        if (t + 1 >= now.length()) {
            if (art != null && !this.touched && now.at("hit").length > 0 && this.flat(target) < 5.0) {
                Arenas.evaded(level, this.me, target);
            }
            if (this.again > 0) {
                this.again--;
                this.spring(this.me.who());
                return;
            }
            // (die Anfänger lassen sich mehr Zeit, und wer verwundet ist, wird schneller)
            float calm = 1.5f - 0.07f * this.me.who().rung();
            this.pause = art == null ? 3 : Math.round((this.wounded() ? art.pause() * 0.7f : art.pause()) * calm) + this.random().nextInt(10);
            this.move = null;
            this.art = null;
            this.special = false;
        }
    }

    // =====================================================================================
    // Die neun Künste
    // =====================================================================================

    private void works(ServerLevel level, LivingEntity target, RulerTimes.Move now, int t) {
        switch (this.me.who()) {
            case BAKER -> {
                if (marks(now, "cast", t)) {
                    this.flour(level);
                }
            }
            case KETTLE -> {
                if (marks(now, "tap", t)) {
                    this.sound(SoundEvents.COPPER_BULB_HIT, 1.0f, 0.8f);
                }
                if (marks(now, "gong", t)) {
                    this.clang(level);
                }
            }
            case NET -> {
                if (marks(now, "throw", t)) {
                    Vec3 from = this.me.position().add(this.forward().scale(0.8)).add(0.0, 1.5, 0.0);
                    GladiatorNetEntity net = new GladiatorNetEntity(level, this.me).loose();
                    net.launch(from, target.position().add(0.0, target.getBbHeight() * 0.35, 0.0).add(target.getDeltaMovement().multiply(4.0, 0.0, 4.0)));
                    level.addFreshEntity(net);
                    this.sound(ModSounds.TROOP_SWING.get(), 1.0f, 0.7f);
                }
            }
            case FOX -> {
                float[] hops = now.at("hop");
                for (int i = 0; i < hops.length; i++) {
                    if (Math.round(hops[i]) == t) {
                        Vec3 dir = this.toward(target.position());
                        Vec3 aside = new Vec3(-dir.z, 0.0, dir.x).scale((i % 2 == 0 ? 2.1 : -2.1) * this.side);
                        double ahead = Mth.clamp((this.flat(target) - 2.6) / (hops.length - i), 0.0, 3.2);
                        this.leap(this.grounded(level, this.me.position().add(dir.scale(ahead)).add(aside)), 5, 0.5);
                        this.sound(SoundEvents.FOX_AGGRO, 0.6f, 1.3f);
                    }
                }
                if (now.at("hit").length > 0 && t == Math.round(now.at("hit")[0]) - 4) {
                    this.turn(target.position(), 360.0f);
                }
            }
            case BOAR -> {
                if (marks(now, "quake", t)) {
                    Vec3 at = this.me.position().add(this.forward().scale(2.3));
                    Blasts.strike(level, at.add(0.0, 0.15, 0.0), new Vec3(0.0, -1.0, 0.0), 0.75f, level.getBlockState(BlockPos.containing(at).below()));
                    this.sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.7f);
                    this.quake(level, at, 0.75f, 17, 0.50f);
                }
            }
            case NORTH -> {
                float[] off = now.at("throw");
                float[] back = now.at("catch");
                for (int i = 0; i < off.length && i < back.length; i++) {
                    if (Math.round(off[i]) == t) {
                        ThrownAxeEntity.hurl(level, this.me, target, i == 0, Math.round(back[i]) - t);
                        this.sound(ModSounds.TROOP_SWING.get(), 1.2f, 0.75f);
                    }
                    if (Math.round(back[i]) == t) {
                        this.sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0f, 1.2f);
                    }
                }
            }
            case PLUME -> {
                if (now.at("hit").length > 0 && t == Math.round(now.at("hit")[0])) {
                    Vec3 at = this.me.position().add(this.forward().scale(1.6));
                    this.sound(SoundEvents.MACE_SMASH_GROUND, 1.1f, 0.9f);
                    SpellFxEntity.create(level, SpellFxEntity.Kind.QUAKE, at.add(0.0, 0.05, 0.0), null, 0xE0C890, 6, 0.4f).param(0.4f).spawn();
                }
            }
            case LION -> {
                if (now.at("hit").length > 0 && t == Math.round(now.at("hit")[0])) {
                    this.sound(SoundEvents.MACE_SMASH_GROUND, 1.3f, 0.8f);
                    this.quake(level, this.me.position().add(this.forward().scale(1.6)), 0.5f, 11, 0.45f);
                }
                if (t == 0 && this.again == 2) {
                    this.sound(SoundEvents.RAVAGER_ROAR, 1.2f, 1.25f);
                }
            }
            default -> {}
        }
    }

    private static boolean marks(RulerTimes.Move now, String kind, int t) {
        for (float at : now.at(kind)) {
            if (Math.round(at) == t) {
                return true;
            }
        }
        return false;
    }

    /** Die Mehlwolke: Wer vor ihm steht, sieht einen Augenblick lang nichts mehr. Wer den Schild hebt oder zur Seite geht, bekommt nichts davon ab. */
    private void flour(ServerLevel level) {
        Vec3 f = this.forward();
        Vec3 from = this.me.position().add(f.scale(0.9)).add(0.0, 1.3, 0.0);
        DustParticleOptions white = new DustParticleOptions(0xF6F0E2, 3.2f);
        for (int i = 0; i < 70; i++) {
            double a = (this.random().nextDouble() - 0.5) * 1.5;
            double d = 0.6 + this.random().nextDouble() * 4.4;
            Vec3 dir = f.yRot((float) a);
            level.sendParticles(white, from.x + dir.x * d, from.y + (this.random().nextDouble() - 0.55) * (0.6 + d * 0.28), from.z + dir.z * d, 1, 0.15, 0.15, 0.15, 0.0);
            if (i % 2 == 0) {
                level.sendParticles(ParticleTypes.CLOUD, from.x + dir.x * d * 0.6, from.y - 0.1, from.z + dir.z * d * 0.6, 0, dir.x, 0.05, dir.z, 0.16);
            }
        }
        this.sound(SoundEvents.SNOW_BREAK, 1.6f, 0.6f);
        this.sound(SoundEvents.FIRE_EXTINGUISH, 0.35f, 0.6f);
        for (LivingEntity victim : this.near(level, 5.4, 1.6)) {
            Vec3 d = this.toward(victim.position());
            if (f.dot(d) < 0.64 || this.shielded(victim, d)) {
                continue;
            }
            this.touched = true;
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 55, 0, false, false), this.me);
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 45, 1, false, false), this.me);
            this.strike(level, victim, 0.25f, d, 0.1);
            if (victim instanceof GladiatorEntity other) {
                other.swordplay().stagger();
            }
        }
    }

    /** Der Topfschlag: Wer in der Nähe aufrecht steht, den wirft es zurück, und ihm dreht sich alles. Wer sich duckt, hält sich die Ohren zu. */
    private void clang(ServerLevel level) {
        Vec3 at = this.me.position().add(0.0, 0.1, 0.0);
        SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, at, null, 0xE89A58, 12, 0.6f).param(0.52f).spawn();
        SpellFxEntity.create(level, SpellFxEntity.Kind.ECHO, at, null, 0xFFD0A0, 14, 0.5f).param(0.46f).spawn();
        this.sound(SoundEvents.BELL_BLOCK, 2.0f, 0.6f);
        this.sound(SoundEvents.ANVIL_LAND, 1.0f, 0.55f);
        for (LivingEntity victim : this.near(level, 6.4, 2.0)) {
            Vec3 d = this.toward(victim.position());
            if (victim.isCrouching()) {
                Arenas.evaded(level, this.me, victim);
                this.touched = true;
                continue;
            }
            this.touched = true;
            this.strike(level, victim, 0.55f, d, 1.0);
            victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 90, 0, false, false), this.me);
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, false), this.me);
            if (victim instanceof GladiatorEntity other) {
                other.swordplay().stagger();
            }
        }
    }

    /** Die Erde bebt: eine Welle aus Sand, die nach außen läuft. Wer springt, über den geht sie hinweg. */
    private void quake(ServerLevel level, Vec3 at, float factor, int life, float grow) {
        Set<UUID> met = new HashSet<>();
        double y = this.grounded(level, at).y;
        Vec3 middle = new Vec3(at.x, y, at.z);
        SpellFxEntity.create(level, SpellFxEntity.Kind.QUAKE, middle.add(0.0, 0.05, 0.0), null, 0xE0C890, life, 0.6f).param(grow).onTick(fx -> {
            double r = 0.6 + grow * fx.tickCount;
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(middle, r * 2.0 + 3.0, 4.0, r * 2.0 + 3.0), who -> who.isAlive() && Arenas.opposes(this.me, who))) {
                double d = Math.hypot(victim.getX() - middle.x, victim.getZ() - middle.z);
                if (Math.abs(d - r) > 0.75 || met.contains(victim.getUUID())) {
                    continue;
                }
                met.add(victim.getUUID());
                if (victim.getY() - y > 0.3) {
                    Arenas.evaded(level, this.me, victim);                                     // (gesprungen)
                    continue;
                }
                Vec3 away = victim.position().subtract(middle).multiply(1.0, 0.0, 1.0);
                this.strike(level, victim, factor, away.lengthSqr() < 1.0e-3 ? this.forward() : away.normalize(), 0.35);
                victim.push(0.0, 0.42, 0.0);
                victim.needsSync = true;
            }
        }).spawn();
    }

    /** Er taumelt (geblendet, betäubt, abgewehrt). */
    void stagger() {
        this.art = null;
        this.special = false;
        this.again = 0;
        this.leapTicks = 0;
        this.me.setNoGravity(false);
        this.play("taumelt");
    }

    // =====================================================================================
    // Abwehren
    // =====================================================================================

    /**
     * Ein Hieb trifft ihn: Wie viel kommt an? Steht der Fechtmeister in der Hut, kommt nichts an, und er schlägt zurück. Sonst hebt er manchmal Schild oder Waffe, wenn er den Hieb kommen sieht.
     */
    float meets(ServerLevel level, LivingEntity by, float damage) {
        Vec3 d = this.toward(by.position());
        boolean front = this.forward().dot(d) > 0.2;
        if (this.special && this.move != null && this.me.who() == Fighter.FENCER && front) {
            float[] from = this.move.at("auf");
            float[] to = this.move.at("zu");
            if (from.length > 0 && to.length > 0 && this.tick >= from[0] && this.tick <= to[0]) {
                this.sound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 1.5f);
                this.sparks(level, by);
                this.turn(by.position(), 360.0f);
                this.start(new Fighter.Art("windmuehle", 0.0, 9.0, 0, 0, 16, 9, 30.0f, 1.0f, 80.0f));
                this.special = false;
                Arenas.parried(level, this.me, by);
                return 0.0f;
            }
        }
        if (this.move == null && front && this.me.tickCount - this.lastGuard > 32 && this.random().nextFloat() < this.me.who().guard) {
            this.lastGuard = this.me.tickCount;
            String clip = this.me.fencingTimes().has("blockt") ? "blockt" : "wall";
            this.turn(by.position(), 360.0f);
            this.play(clip);
            this.sound(SoundEvents.SHIELD_BLOCK.value(), 0.9f, this.me.who() == Fighter.KETTLE ? 0.7f : 1.25f);
            this.sparks(level, by);
            this.pause = 4;
            Arenas.parried(level, this.me, by);
            return damage * 0.12f;
        }
        return damage;
    }

    private void sparks(ServerLevel level, LivingEntity by) {
        Vec3 d = this.toward(by.position());
        level.sendParticles(ParticleTypes.CRIT, this.me.getX() + d.x * 0.7, this.me.getY() + 1.3, this.me.getZ() + d.z * 0.7, 9, 0.15, 0.2, 0.15, 0.25);
    }

    // =====================================================================================
    // Schritte
    // =====================================================================================

    private void prowl(LivingEntity target, double far, boolean sees) {
        double ring = this.me.who().ring;
        if (!sees || far > ring + 4.5) {
            if (this.me.tickCount % 8 == 0 || this.me.getNavigation().isDone()) {
                this.me.getNavigation().moveTo(target, 1.12);
            }
            return;
        }
        this.me.getNavigation().stop();
        this.turn(target.position(), 22.0f);
        if (--this.sideTicks <= 0 || this.me.horizontalCollision && this.sideTicks < 40) {
            this.sideTicks = 26 + this.random().nextInt(50);
            this.side = this.me.horizontalCollision ? -this.side : this.random().nextBoolean() ? 1 : -1;
        }
        Vec3 dir = this.toward(target.position());
        double quick = this.me.who().speed / 0.34;
        Vec3 aside = new Vec3(-dir.z, 0.0, dir.x).scale(this.side * 0.105 * quick);
        double radial = Mth.clamp((far - ring) * 0.13, -0.11, 0.20) * quick;
        this.me.setDeltaMovement(aside.x + dir.x * radial, this.me.getDeltaMovement().y, aside.z + dir.z * radial);
    }

    /** Wird es ihm zu eng, springt er zurück. */
    private boolean hop(ServerLevel level, LivingEntity target) {
        Vec3 dir = this.toward(target.position());
        for (double turn : new double[] {0.0, 0.7, -0.7}) {
            Vec3 to = Court.ground(level, this.me.position().subtract(dir.yRot((float) turn).scale(3.2)), 2);
            if (to != null && Math.abs(to.y - this.me.getY()) < 0.6 && this.fits(level, to)) {
                this.leap(to, 9, 0.6);
                this.blows = 0;
                this.lastHop = this.me.tickCount;
                this.pause = Math.max(this.pause, 8);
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

    private boolean fits(ServerLevel level, Vec3 at) {
        return level.noCollision(this.me, this.me.getBoundingBox().move(at.add(0.0, 0.05, 0.0).subtract(this.me.position())));
    }

    /** Dorthin – aber nicht in die Mauer: Notfalls bleibt er, wo er ist. */
    private Vec3 grounded(ServerLevel level, Vec3 to) {
        for (double share : new double[] {1.0, 0.7, 0.4}) {
            Vec3 at = Court.ground(level, this.me.position().lerp(to, share), 3);
            if (at != null && Math.abs(at.y - this.me.getY()) < 1.3 && this.fits(level, at)) {
                return at;
            }
        }
        return this.me.position();
    }

    private boolean wounded() {
        return this.me.getHealth() < this.me.getMaxHealth() * 0.45f;
    }

    private RandomSource random() {
        return this.me.getRandom();
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.me.level().playSound(null, this.me.getX(), this.me.getY() + 1.0, this.me.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    void turn(Vec3 to, float max) {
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

    private List<LivingEntity> near(ServerLevel level, double reach, double high) {
        return level.getEntitiesOfClass(LivingEntity.class, this.me.getBoundingBox().inflate(reach + 0.6, high, reach + 0.6),
                who -> who.isAlive() && Arenas.opposes(this.me, who) && this.flat(who) - who.getBbWidth() * 0.5 <= reach);
    }

    private void sweep(ServerLevel level, LivingEntity target, Fighter.Art art, int index, RulerTimes.Move now) {
        float[] reaches = now.at("reach");
        double reach = (reaches.length == 0 ? 2.0 : reaches[Math.min(index, reaches.length - 1)]) + 0.5;
        Vec3 f = this.forward();
        for (LivingEntity victim : this.near(level, reach, 1.2)) {
            Vec3 d = this.toward(victim.position());
            double angle = Math.toDegrees(Math.acos(Mth.clamp(f.x * d.x + f.z * d.z, -1.0, 1.0)));
            if (this.flat(victim) - victim.getBbWidth() * 0.5 > 0.7 && angle > art.half() || !this.me.hasLineOfSight(victim)) {
                continue;
            }
            this.touched = true;
            if (victim instanceof Player player && player.isBlocking() && player.getTicksUsingItem() <= PARRY && this.faces(player, d)) {
                // im letzten Augenblick den Schild gehoben: Der Hieb prallt ab, und er taumelt
                this.sound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 1.3f);
                this.sparks(level, player);
                this.stagger();
                Arenas.parried(level, player, this.me);
                return;
            }
            this.strike(level, victim, art.factor(), d, 0.2);
            if (this.move != now) {
                return;
            }
        }
    }

    /** Sieht er ihn an? */
    private boolean faces(LivingEntity victim, Vec3 away) {
        return victim.getViewVector(1.0f).multiply(1.0, 0.0, 1.0).dot(away) < -0.3;
    }

    private boolean shielded(LivingEntity victim, Vec3 away) {
        return victim.isBlocking() && this.faces(victim, away);
    }

    void strike(ServerLevel level, LivingEntity victim, float factor, Vec3 away, double push) {
        float amount = (float) this.me.getAttributeValue(Attributes.ATTACK_DAMAGE) * factor;
        victim.damageCooldownTime = 0;
        DamageSource source = this.me.damageSources().mobAttack(this.me);
        if (victim.hurtServer(level, source, amount)) {
            this.me.setLastHurtMob(victim);
            victim.knockback(push, -away.x, -away.z, source, amount);
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 4, 0.2, 0.3, 0.2, 0.2);
            if (victim instanceof Player) {
                Arenas.landed(level, this.me, victim, amount);
            }
        }
    }
}
