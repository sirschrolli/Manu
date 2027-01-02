package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.entity.arena.GladiatorNetEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellProjectile;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was die Krieger tun, die nicht Mann gegen Mann in der Reihe stehen (seit 2.0): Schützen suchen eine freie Schussbahn, halten vor und
 * schießen im hohen Bogen über die eigenen Leute; Werfer und Kampfmagier halten Abstand; Heiler laufen zu Verwundeten, Trommler und
 * Bannerträger bleiben hinter der Linie; Meuchler kommen von hinten; Reiter reiten an, stoßen zu, reiten vorbei und wenden.
 */
public final class TroopWays {
    /** Pfeile verlieren je Tick so viel Fahrt und fallen so schnell. */
    private static final double DRAG = 0.99;
    private static final double FALL = 0.05;

    private final TroopFighter f;
    private final RealmWarriorEntity me;
    private int repath;
    /** Seit so vielen Ticks steht jemand von den eigenen Leuten in der Schussbahn. */
    private int covered;
    /** Er ist entdeckt (Meuchler): bis dahin kämpft er offen. */
    private int open;
    private int drift = 1;
    private @Nullable RealmWarriorEntity patient;
    private long orderAt;
    // Reiter
    private Stage stage = Stage.GATHER;
    private int stageTicks;
    private Vec3 lane = Vec3.ZERO;
    private int afoot;

    private enum Stage {
        /** Er sucht Platz für einen Anlauf. */
        GATHER,
        /** Er reitet an. */
        CHARGE,
        /** Er ist vorbei und reitet aus. */
        PASS
    }

    TroopWays(TroopFighter fighter) {
        this.f = fighter;
        this.me = fighter.me;
    }

    /** In jedem Tick, auch ohne Gegner. */
    void tick(ServerLevel level, @Nullable LivingEntity target) {
        if (this.me.role().mounted() || this.me.role().flies()) {
            this.afoot = this.me.isPassenger() ? 0 : this.afoot + (this.me.role().flies() && !this.me.onGround() ? 0 : 1);
            if (this.afoot > 4 && this.me.tickCount > 10) {
                this.me.dismounted(level);
                return;
            }
        }
        if (target == null && !this.f.acting() && this.me.tickCount % 20 == 11) {
            if (this.f.style.kind().equals("xbow") && !this.me.isLoaded()) {
                this.f.start(level, "laedt");
            } else if (this.me.role() == WarriorRole.HEALER) {
                this.tend(level, null);
            } else if (this.me.role() == WarriorRole.SCOUT && this.me.getNavigation().isDone() && this.f.random().nextInt(5) == 0) {
                this.f.gesture("spaeht");                                                   // die Hand über den Augen
            }
        }
        if (target == null && this.me.hasPlanted() && this.me.tickCount % 20 == 3) {
            this.pickUp(level);
        }
    }

    // =====================================================================================
    // Schützen
    // =====================================================================================

    /** Kann er sofort eine Salve schießen? */
    boolean readyToVolley(ServerLevel level) {
        return !this.f.busy() && this.f.pause <= 12 && level.canSeeSky(this.me.blockPosition().above(2));
    }

    void shoot(ServerLevel level, LivingEntity target) {
        double distance = this.f.flat(target);
        boolean holds = this.me.holdsGround();
        TroopOrder order = this.f.order();
        if (order != null && order.kind() == TroopOrder.Kind.VOLLEY && !this.f.acting() && this.f.knows("spannt_hoch")) {
            this.f.turnTo(target.position(), 90.0f);
            this.f.start(level, "spannt_hoch");
            return;
        }
        if (this.f.pause <= 0 && distance < 2.4 && this.f.thinks()) {
            TroopAct blow = this.f.choose(level, this.f.judge(level, target, distance));
            if (blow != null && this.f.start(level, blow)) {
                return;
            }
        }
        this.me.getLookControl().setLookAt(target, 30.0f, 30.0f);
        if (this.f.acting()) {
            if (!this.f.rooted() && !holds) {
                this.backOff(target, distance);
            }
            return;
        }
        boolean crossbow = this.me.role().crossbow();
        if (crossbow && this.me.role() == WarriorRole.PAVISIER && !this.me.hasPlanted() && !holds && distance > 7.0 && distance < 26.0 && this.f.seen > 6
                && this.f.isReady(level, "stellt")) {
            this.f.turnTo(target.position(), 90.0f);
            this.f.start(level, "stellt");
            return;
        }
        if (this.f.pause <= 0) {
            if (crossbow && !this.me.isLoaded()) {
                this.f.start(level, "laedt");
                return;
            }
            boolean far = distance > (this.me.role() == WarriorRole.LONGBOWMAN ? 44.0 : 34.0);
            if (this.f.seen > 5 && !far) {
                boolean clear = this.clear(level, target);
                this.covered = clear ? 0 : this.covered + 1;
                if (crossbow) {
                    if (clear) {
                        this.f.turnTo(target.position(), 60.0f);
                        this.f.start(level, "schiesst");
                        return;
                    }
                } else {
                    boolean high = !(target instanceof DragonEntity) && this.f.knows("spannt_hoch") && distance > 9.0 && (!clear || distance > 24.0) && level.canSeeSky(this.me.blockPosition().above(2))
                            && level.canSeeSky(target.blockPosition().above(2));
                    if (clear || high) {
                        this.f.turnTo(target.position(), 60.0f);
                        this.f.start(level, high ? "spannt_hoch" : distance < 9.0 && this.f.isReady(level, "spannt_schnell") ? "spannt_schnell" : "spannt");
                        return;
                    }
                }
            } else {
                this.covered = 0;
            }
        }
        if (holds) {
            this.me.getNavigation().stop();
            this.f.turnTo(target.position(), 18.0f);
            return;
        }
        this.stand(level, target, distance);
    }

    /** Wo ein Schütze steht: weit genug weg, mit Sicht, und nicht hinter dem Rücken der eigenen Leute. */
    private void stand(ServerLevel level, LivingEntity target, double distance) {
        double want = this.f.style.distance();
        if (distance > want + 5.0 || this.f.seen == 0 && distance > 5.0) {
            if (--this.repath <= 0 || this.me.getNavigation().isDone()) {
                this.repath = 10;
                this.me.getNavigation().moveTo(target, this.f.style.run());
            }
            return;
        }
        if (distance < 6.5 && this.retreat(target)) {
            return;
        }
        this.me.getNavigation().stop();
        this.f.turnTo(target.position(), 24.0f);
        if (this.covered > 8) {
            // jemand steht im Weg: ein paar Schritte zur Seite
            if (this.covered % 40 == 9) {
                this.drift = this.f.random().nextBoolean() ? 1 : -1;
            }
            this.me.getMoveControl().strafe(0.0f, this.drift * 0.6f);
        }
    }

    /** Im Anschlag geht er langsam rückwärts, wenn man ihm zu nahe kommt. */
    private void backOff(LivingEntity target, double distance) {
        this.me.getNavigation().stop();
        if (distance < 6.0) {
            this.me.getMoveControl().strafe(-0.6f, 0.0f);
        }
    }

    /** Er läuft ein Stück von seinem Gegner weg. */
    private boolean retreat(LivingEntity target) {
        if (!this.me.getNavigation().isDone()) {
            return true;
        }
        if (--this.repath > 0) {
            return false;
        }
        this.repath = 14;
        Vec3 away = DefaultRandomPos.getPosAway(this.me, 12, 5, target.position());
        return away != null && target.distanceToSqr(away) > this.me.distanceToSqr(target) + 6.0 && this.me.getNavigation().moveTo(away.x, away.y, away.z, this.f.style.run() * 1.1);
    }

    /** Steht keiner der eigenen Leute in der Schussbahn? */
    boolean clear(ServerLevel level, LivingEntity target) {
        Vec3 from = this.me.getEyePosition();
        Vec3 to = target.getBoundingBox().getCenter();
        for (RealmWarriorEntity man : level.getEntitiesOfClass(RealmWarriorEntity.class, new AABB(from, to).inflate(0.8), w -> w != this.me && w.isAlive() && w.sidesWith(this.me))) {
            if (man.getBoundingBox().inflate(0.22).clip(from, to).isPresent()) {
                return false;
            }
        }
        return true;
    }

    /** Im Anschlag: Sobald die Sehne ganz gespannt und die Bahn frei ist, lässt er los. */
    void aim(ServerLevel level, int t, boolean high) {
        LivingEntity target = this.f.target();
        int full = high || this.f.plays("spannt") ? 21 : 14;
        if (t < full) {
            return;
        }
        TroopOrder order = this.f.order();
        if (order != null && order.kind() == TroopOrder.Kind.VOLLEY && level.getGameTime() < order.until()) {
            return;                                                                         // alle warten auf das Zeichen
        }
        if (target == null || t > full + 44) {
            this.f.pause = 10;
            this.f.rest();
        } else if (high || this.f.seen > 2 && this.clear(level, target)) {
            this.f.start(level, high ? "schiesst_hoch" : "schiesst");
        }
    }

    /** Wo der Gegner sein wird, wenn das Geschoss nach {@code ticks} Ticks ankommt (gute Schützen halten besser vor). */
    private Vec3 lead(LivingEntity target, double ticks) {
        float aim = this.me.realm().aimFactor();
        double share = Mth.clamp(1.25 - aim * 0.5, 0.25, 0.95);
        Vec3 speed = Engagement.of(target).speed(target);
        return target.getBoundingBox().getCenter().add(speed.x * ticks * share, 0.0, speed.z * ticks * share);
    }

    /** Die Anfangsgeschwindigkeit, mit der ein Pfeil nach {@code ticks} Ticks bei {@code to} ankommt. */
    static Vec3 arc(Vec3 from, Vec3 to, double ticks) {
        Vec3 d = to.subtract(from);
        double sum = (1.0 - Math.pow(DRAG, ticks)) / (1.0 - DRAG);
        double fall = FALL / (1.0 - DRAG) * (ticks - sum);
        return new Vec3(d.x / sum, (d.y + fall) / sum, d.z / sum);
    }

    void arrow(ServerLevel level, boolean high) {
        LivingEntity target = this.f.target();
        Vec3 from = this.me.getEyePosition().add(this.f.forward().scale(0.5)).add(0.0, -0.15, 0.0);
        boolean longbow = this.me.role() == WarriorRole.LONGBOWMAN;
        Vec3 to = target == null ? from.add(this.f.forward().scale(16.0)) : target.getBoundingBox().getCenter();
        double distance = Math.max(1.0, from.distanceTo(to));
        double speed = longbow ? 2.5 : 2.0;
        double ticks = high ? 30.0 + distance * 0.55 : distance / speed;
        Vec3 aim = target == null ? to : this.lead(target, ticks);
        Vec3 straight = arc(from, aim, Math.max(1.0, ticks));
        // über ein Schlachtfeld hagelt es: Für jeden, den man sieht, schießen zwei, die man nicht sieht
        int shots = high && io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.isCamp(this.me.raid()) ? 3 : 1;
        for (int i = 0; i < shots; i++) {
            double spread = (high ? shots > 1 ? 0.075 : 0.018 : 0.014) * this.me.realm().aimFactor();
            Vec3 v = straight.add(this.f.random().nextGaussian() * spread * straight.length(), this.f.random().nextGaussian() * spread * straight.length(),
                    this.f.random().nextGaussian() * spread * straight.length());
            Arrow arrow = new Arrow(level, from.x, from.y + i * 0.12, from.z, new ItemStack(Items.ARROW), null);
            this.let(level, arrow, v, this.f.might(level) * (high ? 1.15f : 1.0f) * (shots > 1 ? 0.6f : 1.0f));
            if (this.me.shootsFire()) {
                arrow.igniteForSeconds(100.0f);
            }
        }
        this.f.sound(SoundEvents.ARROW_SHOOT, 1.0f, 1.0f / (this.f.random().nextFloat() * 0.4f + (longbow ? 1.0f : 0.8f)));
    }

    /** Ein Pfeil fliegt los; er richtet genau {@code damage} an, gleich wie schnell er ist. */
    private void let(ServerLevel level, AbstractArrow arrow, Vec3 velocity, float damage) {
        arrow.setOwner(this.me);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setDeltaMovement(velocity);
        arrow.setYRot((float) (Mth.atan2(velocity.x, velocity.z) * Mth.RAD_TO_DEG));
        arrow.setXRot((float) (Mth.atan2(velocity.y, velocity.horizontalDistance()) * Mth.RAD_TO_DEG));
        arrow.yRotO = arrow.getYRot();
        arrow.xRotO = arrow.getXRot();
        arrow.setBaseDamage(damage / Math.max(0.6, velocity.length()));
        level.addFreshEntity(arrow);
    }

    void bolt(ServerLevel level) {
        LivingEntity target = this.f.target();
        this.me.setLoaded(false);
        Vec3 from = this.me.getEyePosition().add(this.f.forward().scale(0.6)).add(0.0, -0.2, 0.0);
        Vec3 to = target == null ? from.add(this.f.forward().scale(16.0)) : target.getBoundingBox().getCenter();
        boolean hunter = this.me.role() == WarriorRole.DRAGONHUNTER;
        if (hunter && target != null && this.f.random().nextInt(3) == 0 && !(target instanceof DragonEntity dragon && !dragon.isFlying())) {
            // statt des Bolzens ein Netz: Es bremst, wen es fängt, und holt Drachen vom Himmel
            GladiatorNetEntity net = new GladiatorNetEntity(level, this.me).loose();
            net.launch(from, this.lead(target, from.distanceTo(to) / GladiatorNetEntity.SPEED));
            level.addFreshEntity(net);
            this.f.sound(SoundEvents.CROSSBOW_SHOOT, 1.0f, 0.7f);
            return;
        }
        double distance = Math.max(1.0, from.distanceTo(to));
        double speed = hunter ? 3.0 : 2.7;
        Vec3 aim = target == null ? to : this.lead(target, distance / speed);
        Vec3 v = arc(from, aim, Math.max(1.0, distance / speed));
        double spread = 0.012 * this.me.realm().aimFactor();
        v = v.add(this.f.random().nextGaussian() * spread * v.length(), this.f.random().nextGaussian() * spread * v.length(), this.f.random().nextGaussian() * spread * v.length());
        Arrow arrow = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        float damage = this.f.might(level) * (hunter && target instanceof DragonEntity ? 2.5f : 1.0f);
        this.let(level, arrow, v, damage);
        this.f.sound(SoundEvents.CROSSBOW_SHOOT, 1.0f, hunter ? 0.75f : 1.0f);
    }

    /** Die Sehne liegt in der Nuss. */
    void cocked(ServerLevel level) {
        this.me.setLoaded(true);
        this.f.sound(SoundEvents.CROSSBOW_LOADING_END.value(), 0.8f, 1.0f);
    }

    /** Der Setzschild steht: Dahinter lädt es sich ruhiger. */
    void plant(ServerLevel level) {
        this.f.sound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 0.6f);
        this.me.plantPavise(level, this.f.ground(this.me.position().add(this.f.forward().scale(0.95))));
    }

    private void pickUp(ServerLevel level) {
        this.me.takePavise(level);
    }

    // =====================================================================================
    // Werfer und Kampfmagier
    // =====================================================================================

    void lob(ServerLevel level, LivingEntity target) {
        double distance = this.f.flat(target);
        this.me.getLookControl().setLookAt(target, 30.0f, 30.0f);
        if (this.f.acting()) {
            return;
        }
        if (this.f.pause <= 0 && this.f.thinks()) {
            if (this.me.role() == WarriorRole.BATTLEMAGE && this.f.isReady(level, "schutz") && this.threatened(level) >= 2) {
                this.f.start(level, "schutz");
                return;
            }
            TroopAct next = this.f.choose(level, this.f.judge(level, target, distance));
            if (next != null) {
                this.f.turnTo(target.position(), 60.0f);
                if (this.f.start(level, next)) {
                    return;
                }
            }
        }
        if (this.me.holdsGround()) {
            this.me.getNavigation().stop();
            this.f.turnTo(target.position(), 18.0f);
        } else {
            this.stand(level, target, distance);
        }
    }

    /** Wie viele der eigenen Leute in der Nähe gerade verwundet sind und kämpfen. */
    private int threatened(ServerLevel level) {
        int count = 0;
        for (RealmWarriorEntity man : this.f.comrades(level, 9.0)) {
            if (man.getTarget() != null && man.getHealth() < man.getMaxHealth() * 0.8f) {
                count++;
            }
        }
        return count;
    }

    private Vec3 staffTip() {
        return this.me.position().add(this.f.forward().scale(0.7)).add(0.0, 2.0, 0.0);
    }

    void glow(ServerLevel level) {
        Vec3 at = this.staffTip();
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 10, 0.12, 0.12, 0.12, 0.02);
        this.f.sound(SoundEvents.BLAZE_AMBIENT, 0.6f, 1.5f);
    }

    void fireball(ServerLevel level) {
        LivingEntity target = this.f.target();
        Vec3 from = this.staffTip();
        Vec3 to = target == null ? from.add(this.f.forward().scale(10.0)) : this.lead(target, from.distanceTo(target.position()) / 0.95);
        SpellProjectile.shoot(level, this.me, SpellProjectile.Kind.FIREBOLT, from, to.subtract(from), 0.95, this.f.might(level), null, 2);
        this.f.sound(SoundEvents.BLAZE_SHOOT, 0.9f, 0.9f);
    }

    /** Eine Reihe Flammen, die vor ihm aus dem Boden schlagen und auf den Gegner zulaufen. */
    void flames(ServerLevel level) {
        Vec3 way = this.f.target() == null ? this.f.forward() : this.f.toward(this.f.target().position());
        Vec3 from = this.me.position();
        float damage = this.f.might(level) * 0.8f;
        this.f.sound(SoundEvents.FIRECHARGE_USE, 1.0f, 0.7f);
        for (int i = 0; i < 7; i++) {
            Vec3 at = this.f.ground(from.add(way.scale(2.0 + i * 1.5)));
            if (Math.abs(at.y - from.y) > 3.0) {
                break;
            }
            int wait = 8 + i * 3;
            SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.05, 0.0), null, 0xE0661E, wait, 1.0f).onExpire(fx -> {
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.6, at.z, 26, 0.35, 0.7, 0.35, 0.05);
                level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 4, 0.3, 0.1, 0.3, 0.0);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_AMBIENT, this.me.getSoundSource(), 1.0f, 0.8f);
                this.burn(level, at, 1.1, damage, 60);
            }).spawn();
        }
    }

    /** Alle Feinde an dieser Stelle: Schaden und Feuer. */
    private void burn(ServerLevel level, Vec3 at, double radius, float damage, int ticks) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 0.6, 2.0, radius + 0.6), this.f::canStrike)) {
            double dx = victim.getX() - at.x;
            double dz = victim.getZ() - at.z;
            if (Math.sqrt(dx * dx + dz * dz) - victim.getBbWidth() * 0.5 <= radius && victim.hurtServer(level, this.me.damageSources().mobAttack(this.me), damage)) {
                victim.igniteForTicks(ticks);
            }
        }
    }

    /** Ein Blitz aus heiterem Himmel: Ein Kreis zeigt, wo er einschlägt. */
    void lightning(ServerLevel level) {
        LivingEntity target = this.f.target();
        if (target == null) {
            return;
        }
        Vec3 at = this.f.ground(target.position().add(Engagement.of(target).speed(target).multiply(8.0, 0.0, 8.0)));
        float damage = this.f.might(level) * 1.3f;
        this.f.sound(SoundEvents.TRIDENT_THUNDER.value(), 0.4f, 1.6f);
        SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.05, 0.0), null, 0x7FB8FF, 22, 1.7f).onExpire(fx -> {
            SpellFxEntity.create(level, SpellFxEntity.Kind.ARC, at.add(0.0, 13.0, 0.0), null, 0xBFE0FF, 8, 0.34f).end(at).spawn();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 40, 0.8, 0.5, 0.8, 0.25);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, this.me.getSoundSource(), 1.2f, 1.2f);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.4, 2.5, 2.4), this.f::canStrike)) {
                if (victim.position().subtract(at).horizontalDistance() - victim.getBbWidth() * 0.5 <= 1.7) {
                    victim.hurtServer(level, this.me.damageSources().mobAttack(this.me), damage);
                }
            }
        }).spawn();
    }

    /** Ein Schutzkreis: Wer von den eigenen Leuten darin steht, steckt eine Weile mehr ein. */
    void ward(ServerLevel level) {
        SpellFxEntity.create(level, SpellFxEntity.Kind.ECHO, this.me.position().add(0.0, 0.06, 0.0), null, 0x9FD0FF, 24, 0.6f).param(0.35f).spawn();
        this.f.sound(SoundEvents.BEACON_ACTIVATE, 0.9f, 1.5f);
        for (RealmWarriorEntity man : this.f.comrades(level, 9.0)) {
            man.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1, false, false));
            level.sendParticles(ParticleTypes.ENCHANT, man.getX(), man.getY(0.7), man.getZ(), 12, 0.3, 0.5, 0.3, 0.2);
        }
    }

    /** Der brennende Topf fliegt im Bogen und zerspringt in einer Lache aus Feuer. */
    void pot(ServerLevel level) {
        LivingEntity target = this.f.target();
        Vec3 from = this.me.getEyePosition().add(this.f.forward().scale(0.4)).add(0.0, 0.25, 0.0);
        Vec3 to = target == null ? from.add(this.f.forward().scale(9.0)) : target.position();
        double distance = Math.max(2.0, from.distanceTo(to));
        double ticks = 13.0 + distance * 0.9;
        FirePotEntity.toss(level, this.me, from, arc(from, target == null ? to : to.add(Engagement.of(target).speed(target).multiply(ticks * 0.5, 0.0, ticks * 0.5)), ticks), this.f.might(level));
        this.f.sound(SoundEvents.SNOWBALL_THROW, 0.9f, 0.6f);
    }

    void knife(ServerLevel level) {
        LivingEntity target = this.f.target();
        Vec3 from = this.me.getEyePosition().add(this.f.forward().scale(0.4)).add(0.0, -0.1, 0.0);
        Vec3 to = target == null ? from.add(this.f.forward().scale(9.0)) : this.lead(target, from.distanceTo(target.position()) / 1.7);
        ThrownWeaponEntity knife = new ThrownWeaponEntity(level, this.me, new ItemStack(Knights.THROWING_KNIFE.get()), ThrowingWeaponItem.Kind.KNIFE, 0.8f);
        knife.setPos(from.x, from.y, from.z);
        Vec3 v = arc(from, to, Math.max(1.0, from.distanceTo(to) / 1.7));
        knife.pickup = AbstractArrow.Pickup.DISALLOWED;
        knife.shoot(v.x, v.y, v.z, (float) v.length(), 1.2f);
        level.addFreshEntity(knife);
        this.f.sound(SoundEvents.TRIDENT_THROW.value(), 0.6f, 1.6f);
    }

    // =====================================================================================
    // Heiler, Trommler, Bannerträger
    // =====================================================================================

    void help(ServerLevel level, LivingEntity target) {
        double distance = this.f.flat(target);
        if (this.f.busy()) {
            return;
        }
        if (this.f.pause <= 0 && distance < this.f.style.distance() + 1.0 && distance < 4.0 && this.f.thinks()) {
            TroopAct blow = this.f.choose(level, this.f.judge(level, target, distance));
            if (blow != null && this.f.start(level, blow)) {
                return;
            }
        }
        switch (this.me.role()) {
            case HEALER -> {
                if (!this.tend(level, target)) {
                    this.behind(level, target, distance, 7.0);
                }
            }
            case DRUMMER -> {
                if (this.f.pause <= 0 && level.getGameTime() >= this.orderAt && distance > 4.0) {
                    this.orderAt = level.getGameTime() + 300 + this.f.random().nextInt(120);
                    this.f.start(level, "wirbelt");
                    return;
                }
                if (!this.f.acting() && distance > 4.0) {
                    this.f.start(level, this.f.comrades(level, 10.0).stream().anyMatch(m -> m.getTarget() != null && m.distanceToSqr(m.getTarget()) < 25.0) ? "trommelt_schnell" : "trommelt");
                }
                this.behind(level, target, distance, 6.0);
            }
            default -> {
                if (this.f.pause <= 0 && level.getGameTime() >= this.orderAt && distance > 3.0 && this.f.comrades(level, 14.0).size() > 1) {
                    this.orderAt = level.getGameTime() + 280 + this.f.random().nextInt(80);
                    this.f.start(level, "schwenkt");
                    return;
                }
                this.behind(level, target, distance, 3.5);
            }
        }
    }

    /** Hinter den eigenen Leuten: auf der dem Gegner abgewandten Seite der Kämpfenden. */
    private void behind(ServerLevel level, LivingEntity target, double distance, double back) {
        if (this.me.holdsGround()) {
            this.me.getNavigation().stop();
            this.f.turnTo(target.position(), 18.0f);
            return;
        }
        if (--this.repath > 0) {
            if (this.me.getNavigation().isDone()) {
                this.f.turnTo(target.position(), 20.0f);
            }
            return;
        }
        this.repath = 14;
        List<RealmWarriorEntity> men = this.f.comrades(level, 18.0);
        Vec3 middle = Vec3.ZERO;
        int count = 0;
        for (RealmWarriorEntity man : men) {
            if (man != this.me && TroopStyle.of(man.role()).way() == TroopStyle.Way.LINE) {
                middle = middle.add(man.position());
                count++;
            }
        }
        if (count == 0) {
            if (distance < 7.0) {
                Vec3 away = DefaultRandomPos.getPosAway(this.me, 12, 5, target.position());
                if (away != null) {
                    this.me.getNavigation().moveTo(away.x, away.y, away.z, this.f.style.run());
                }
            }
            return;
        }
        middle = middle.scale(1.0 / count);
        Vec3 from = middle.subtract(target.position()).multiply(1.0, 0.0, 1.0);
        Vec3 way = from.lengthSqr() < 1.0 ? this.me.position().subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize() : from.normalize();
        Vec3 spot = middle.add(way.scale(back)).add(way.z * this.drift * 1.5, 0.0, -way.x * this.drift * 1.5);
        if (this.me.position().distanceToSqr(spot) > 6.0) {
            this.me.getNavigation().moveTo(spot.x, spot.y, spot.z, this.f.style.run());
        }
    }

    /** In der Aufstellung: Der Trommler schlägt den Takt, der Bannerträger lässt das Banner wehen. */
    void play(ServerLevel level) {
        if (this.f.acting() || this.f.pause > 0) {
            return;
        }
        if (this.me.role() == WarriorRole.DRUMMER) {
            this.f.start(level, "trommelt");
        } else if (level.getGameTime() >= this.orderAt) {
            this.orderAt = level.getGameTime() + 280 + this.f.random().nextInt(80);
            this.f.start(level, "schwenkt");
        }
    }

    /** Sucht einen Verwundeten und versorgt ihn. {@code false}: niemand braucht ihn. */
    boolean tend(ServerLevel level, @Nullable LivingEntity target) {
        if (this.patient == null || !this.patient.isAlive() || this.patient.hasYielded() || this.patient.getHealth() > this.patient.getMaxHealth() * 0.92f || this.me.tickCount % 40 == 0) {
            this.patient = null;
            float worst = 0.78f;
            for (RealmWarriorEntity man : this.f.comrades(level, 20.0)) {
                float share = man.getHealth() / man.getMaxHealth();
                if (man != this.me && share < worst) {
                    worst = share;
                    this.patient = man;
                }
            }
        }
        RealmWarriorEntity man = this.patient;
        if (man == null) {
            return false;
        }
        double distance = this.f.flat(man);
        if (distance < 1.9 && this.f.pause <= 0 && this.f.isReady(level, "verbindet")) {
            this.f.turnTo(man.position(), 180.0f);
            this.f.start(level, "verbindet");
        } else if (distance > 2.6 && distance < 9.0 && this.f.pause <= 0 && this.f.isReady(level, "reicht") && this.me.hasLineOfSight(man)) {
            this.f.turnTo(man.position(), 180.0f);
            this.f.start(level, "reicht");
        } else if (distance > 1.6 && --this.repath <= 0) {
            this.repath = 8;
            this.me.getNavigation().moveTo(man, this.f.style.run() * 1.1);
        }
        return true;
    }

    /** Ein Verband: ein gutes Stück der Lebenskraft. */
    void bandage(ServerLevel level) {
        RealmWarriorEntity man = this.patient;
        if (man == null || !man.isAlive() || this.f.flat(man) > 3.2) {
            this.f.rest();
            return;
        }
        man.heal(Math.max(5.0f, man.getMaxHealth() * 0.16f));
        this.f.sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.9f, 1.2f);
        level.sendParticles(ParticleTypes.HEART, man.getX(), man.getY(0.9), man.getZ(), 3, 0.25, 0.2, 0.25, 0.0);
    }

    /** Eine Arznei, im Bogen zugeworfen: Sie wirkt nach und nach. */
    void remedy(ServerLevel level) {
        RealmWarriorEntity man = this.patient;
        if (man == null || !man.isAlive()) {
            return;
        }
        man.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1, false, true));
        Vec3 from = this.me.getEyePosition();
        Vec3 way = man.getEyePosition().subtract(from);
        for (int i = 0; i <= 10; i++) {
            double u = i / 10.0;
            Vec3 at = from.add(way.scale(u)).add(0.0, 1.2 * 4.0 * u * (1.0 - u) * 0.5, 0.0);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
        this.f.sound(SoundEvents.SPLASH_POTION_THROW, 0.7f, 1.2f);
    }

    void beat(ServerLevel level, float volume) {
        this.f.sound(ModSounds.TROOP_DRUM.get(), volume * 1.9f, 0.97f + this.f.random().nextFloat() * 0.06f);
        if (this.f.moveTick() % 20 < 5) {
            long until = level.getGameTime() + 50;
            for (RealmWarriorEntity man : this.f.comrades(level, 18.0)) {
                if (man.fighter() != null) {
                    man.fighter().drummed(until);
                }
            }
        }
    }

    /** Ein Wirbel: Alle stürmen los. */
    void roll(ServerLevel level) {
        this.f.sound(ModSounds.TROOP_DRUM_ROLL.get(), 2.0f, 1.0f);
        long until = level.getGameTime() + 160;
        for (RealmWarriorEntity man : this.f.comrades(level, 20.0)) {
            if (man.fighter() != null) {
                man.fighter().drummed(until);
                man.fighter().rouse(until);
            }
        }
    }

    /** Das Banner weht hoch über ihnen: Mut, Standfestigkeit und ein wenig neue Kraft. */
    void wave(ServerLevel level) {
        this.f.sound(SoundEvents.ENDER_DRAGON_FLAP, 0.7f, 1.5f);
        this.f.sound(ModSounds.SOLDIER_WARCRY.get(), 1.4f, 1.0f);
        long until = level.getGameTime() + 260;
        for (RealmWarriorEntity man : this.f.comrades(level, 16.0)) {
            if (man.fighter() != null) {
                man.fighter().inspire(until);
            }
            if (man.getHealth() < man.getMaxHealth()) {
                man.heal(3.0f);
            }
        }
    }

    // =====================================================================================
    // Meuchler
    // =====================================================================================

    /** Von hinten heran, zustechen, wieder verschwinden. Wer ihn ansieht, hat ihn entdeckt. */
    void sneak(ServerLevel level, LivingEntity target) {
        double distance = this.f.flat(target);
        Vec3 look = target.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        Vec3 to = this.me.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
        boolean watched = look.lengthSqr() > 1.0e-4 && to.lengthSqr() > 1.0e-4 && look.normalize().dot(to.normalize()) > 0.35;
        if (this.open > 0) {
            this.open--;
        }
        if (distance < 5.0 && watched || this.me.hurtTime > 0) {
            this.open = 90;
        }
        this.me.setSneaking(this.open <= 0);
        if (this.open > 0 || distance < 2.6) {
            this.f.line(level, target);
            return;
        }
        if (this.f.acting()) {
            return;
        }
        if (watched && distance > 5.0 && distance < 13.0 && this.f.pause <= 0 && this.f.isReady(level, "messerwurf") && this.f.seen > 10) {
            this.f.turnTo(target.position(), 90.0f);
            this.f.start(level, "messerwurf");
            return;
        }
        if (--this.repath > 0 && !this.me.getNavigation().isDone()) {
            return;
        }
        this.repath = 8;
        Vec3 back = look.lengthSqr() < 1.0e-4 ? this.f.forward().scale(-1.0) : look.normalize().scale(-1.0);
        double have = Math.atan2(to.z, to.x);
        double want = Math.atan2(back.z, back.x);
        double off = Mth.wrapDegrees((want - have) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        if (Math.abs(off) < 0.7) {
            this.me.getNavigation().moveTo(target, this.f.style.run() * (distance > 7.0 ? 1.0 : 0.72));
            return;
        }
        // außer Reichweite um ihn herum, bis er ihm den Rücken zudreht
        double a = have + Mth.clamp(off, -0.8, 0.8);
        double r = Mth.clamp(distance, 6.5, 9.0);
        this.me.getNavigation().moveTo(target.getX() + Math.cos(a) * r, target.getY(), target.getZ() + Math.sin(a) * r, this.f.style.run());
    }

    // =====================================================================================
    // Reiter
    // =====================================================================================

    /** Anlauf nehmen, mit eingelegter Lanze durch den Gegner hindurch, ausreiten, wenden. */
    void ride(ServerLevel level, LivingEntity target) {
        double distance = this.f.flat(target);
        this.stageTicks++;
        switch (this.stage) {
            case GATHER -> {
                if (distance > 9.0 && this.f.seen > 4 && this.stageTicks > 8) {
                    this.stage(Stage.CHARGE);
                    this.lane = this.f.toward(target.position());
                    if (this.f.random().nextInt(3) == 0) {
                        this.f.sound(ModSounds.SOLDIER_WARCRY.get(), 1.0f, 1.0f);
                    }
                    return;
                }
                if (--this.repath <= 0 || this.me.getNavigation().isDone()) {
                    this.repath = 12;
                    Vec3 away = this.me.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
                    away = away.lengthSqr() < 0.1 ? this.f.forward() : away.normalize();
                    double side = (this.f.random().nextDouble() - 0.5) * 1.4;
                    Vec3 dir = away.yRot((float) side);
                    double far = distance > 26.0 ? 14.0 : 15.0;
                    Vec3 spot = this.f.ground(target.position().add(dir.scale(far)));
                    if (!this.me.getNavigation().moveTo(spot.x, spot.y, spot.z, this.f.style.run()) && distance < 9.0) {
                        // kein Platz: Er stößt aus dem Stand zu
                        this.jab(level, target, distance);
                    }
                }
                if (distance < 4.0) {
                    this.jab(level, target, distance);
                }
            }
            case CHARGE -> {
                this.me.setCharging(true);
                Vec3 goal = target.position().add(this.lane.scale(5.0));
                if (distance > 5.0) {
                    this.lane = this.f.toward(target.position());
                }
                if (--this.repath <= 0) {
                    this.repath = 4;
                    this.me.getNavigation().moveTo(goal.x, goal.y, goal.z, this.f.style.run() * 1.5);
                }
                if (distance < 5.6 && this.f.angleTo(target) < 50.0f && !this.f.acting()) {
                    this.f.start(level, target.getY() - this.me.getY() > 1.0 ? "hochstoss" : "lanzenstoss");
                }
                Vec3 past = this.me.position().subtract(target.position());
                if (this.stageTicks > 8 && past.x * this.lane.x + past.z * this.lane.z > 1.0 || this.stageTicks > 90) {
                    this.stage(Stage.PASS);
                }
            }
            case PASS -> {
                this.me.setCharging(false);
                if (this.stageTicks == 1 || this.stageTicks % 12 == 0) {
                    Vec3 spot = this.f.ground(this.me.position().add(this.lane.scale(9.0)));
                    this.me.getNavigation().moveTo(spot.x, spot.y, spot.z, this.f.style.run() * 1.3);
                }
                if (this.stageTicks > 26 || distance > 13.0) {
                    this.stage(Stage.GATHER);
                }
            }
        }
    }

    private void stage(Stage stage) {
        this.stage = stage;
        this.stageTicks = 0;
        this.repath = 0;
        if (stage != Stage.CHARGE) {
            this.me.setCharging(false);
        }
    }

    private void jab(ServerLevel level, LivingEntity target, double distance) {
        if (!this.f.acting() && this.f.pause <= 0 && distance < 4.4 && this.f.seen > 0) {
            this.f.turnTo(target.position(), 90.0f);
            this.f.start(level, "lanzenstoss");
            this.f.pause = 26;
        }
    }

    /** Die Lanze trifft: Je schneller das Ross, desto härter. */
    void couch(ServerLevel level, int index) {
        Entity mount = this.me.getVehicle();
        double speed = mount == null ? 0.0 : new Vec3(mount.getX() - mount.xo, 0.0, mount.getZ() - mount.zo).length();
        float factor = 0.75f + (float) Math.min(1.5, speed * 3.2);
        for (LivingEntity victim : this.f.thrust(level, index, 0.7, factor, 0.4 + speed * 1.6, 2)) {
            if (speed > 0.25 && victim.isPassenger() && !(victim.getVehicle() instanceof DragonEntity)) {
                victim.stopRiding();
            }
            this.f.sound(SoundEvents.TRIDENT_HIT, 1.1f, 0.8f);
        }
    }

    /** Der berittene Schütze umkreist seinen Gegner und schießt aus dem Sattel. */
    void skirmish(ServerLevel level, LivingEntity target) {
        double distance = this.f.flat(target);
        this.me.getLookControl().setLookAt(target, 60.0f, 30.0f);
        if (!this.f.acting() && this.f.pause <= 0 && this.f.seen > 4 && distance < 32.0 && this.clear(level, target)) {
            this.f.start(level, "spannt");
        }
        if (this.f.acting()) {
            this.f.turnTo(target.position(), 40.0f);
        }
        if (--this.repath <= 0 || this.me.getNavigation().isDone()) {
            this.repath = 14;
            Vec3 to = this.me.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
            double have = Math.atan2(to.z, to.x);
            if (this.f.random().nextInt(12) == 0) {
                this.drift = -this.drift;
            }
            double a = have + this.drift * 0.7;
            double r = this.f.style.distance() + 1.5;
            if (!this.me.getNavigation().moveTo(target.getX() + Math.cos(a) * r, target.getY(), target.getZ() + Math.sin(a) * r, this.f.style.run() * 1.15)) {
                this.drift = -this.drift;
            }
        }
    }

    /** Vom Rücken seines Drachen: Er schießt, sobald die Bahn frei ist. */
    void soar(ServerLevel level, LivingEntity target) {
        this.me.getLookControl().setLookAt(target, 60.0f, 60.0f);
        if (!this.f.acting() && this.f.pause <= 0 && this.f.seen > 2 && this.me.distanceToSqr(target) < 40.0 * 40.0 && this.clear(level, target)) {
            this.f.start(level, "spannt");
        }
        if (this.f.acting()) {
            this.f.turnTo(target.position(), 40.0f);
        }
    }

    /** Wie schnell er im Augenblick zu Fuß ist (für Tests). */
    double pace() {
        return this.me.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    static BlockPos at(Vec3 pos) {
        return BlockPos.containing(pos);
    }
}
