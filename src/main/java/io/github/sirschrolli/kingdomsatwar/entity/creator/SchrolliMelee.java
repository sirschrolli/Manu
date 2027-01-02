package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity.Attack;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der neue Nahkampf Schrollis (seit 2.0): Speerwirbel mit Ansturm, Flügelklingen, Trugbilder, Griff und Sturz. Die Zeiten sind die seiner Bewegungen
 * (tools/entitygen/rulers/schrolli_moves.py) – wer trifft, trifft in dem Augenblick, in dem man es sieht.
 */
final class SchrolliMelee {
    // ------------------------------------------------------------------ Speerwirbel mit Ansturm
    /** Erst kreist der Speer vor ihm (und wirft Geschosse zurück), dann dreht er sich zweimal mit ihm um sich. */
    static final int FAN = 9;
    static final int ROUND = 25;
    static final int ROUND_END = 41;
    /** Die Linie zeigt den Weg, er stürmt los, der letzte Stoß. */
    static final int CHARGE_WARN = 42;
    static final int CHARGE_GO = 58;
    static final int CHARGE_END = 77;
    static final int THRUST = 78;
    // ------------------------------------------------------------------ Flügelklingen: jede Schwinge einzeln, zuletzt alle zugleich
    static final int[] BLADES = {18, 26, 34, 42, 50, 58};
    static final int BLADES_ALL = 76;
    // ------------------------------------------------------------------ Trugbilder
    static final int MIRROR = 24;
    static final double MIRROR_RING = 12.0;
    // ------------------------------------------------------------------ Griff und Sturz
    static final int SNATCH = 21;
    static final int SOAR_END = 42;
    static final int HURL = 72;
    static final int HURL_END = 86;

    private SchrolliMelee() {}

    private static Vec3 toward(SchrolliEntity boss, Vec3 at) {
        Vec3 to = at.subtract(boss.position()).multiply(1.0, 0.0, 1.0);
        return to.lengthSqr() < 1.0e-4 ? boss.forward() : to.normalize();
    }

    private static int light(SchrolliEntity boss) {
        return boss.isAlmighty() ? DivineFx.EMBER : boss.isTrueForm() ? DivineFx.COSMIC : DivineFx.GOLD;
    }

    // =====================================================================================

    /**
     * Speerwirbel mit Ansturm: Der Speer kreist vor ihm wie ein Rad – was angeflogen kommt, prallt ab –, dann zweimal um ihn herum (Abstand halten!). Eine goldene Linie
     * zeigt, wohin er stürmt: mit gesenktem Speer quer über den Hof, hinter ihm bricht Licht aus dem Boden, und am Ende steht ein Stoß.
     */
    static void spearWhirl(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        double reach = 7.2 * boss.getScale();
        if (t == 1) {
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 2.5f, 1.1f);
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, boss.ground(boss.position()).add(0.0, 0.06, 0.0), DivineFx.AMBER, ROUND - 2, (float) reach).anchor(boss).spawn();
        }
        if (t < CHARGE_WARN) {
            double d = target == null ? 0.0 : DivineFx.flat(boss.position(), target.position());
            boss.walk(target == null || t < FAN ? Vec3.ZERO : toward(boss, target.position()).scale(d > 3.5 ? 0.24 : 0.0));
            if (target != null) {
                boss.face(target.position(), 8.0f);
            }
        }
        if (t >= FAN && t < ROUND_END && (t - FAN) % 8 == 2) {
            boss.sound(level, ModSounds.SCHROLLI_WHIRL.get(), 2.6f, t < ROUND ? 1.15f : 0.9f);
        }
        if (t >= FAN && t < ROUND) {
            // das Rad vor ihm: trifft, wer hineinläuft, und wirft Geschosse zurück
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, boss.getBoundingBox().inflate(4.0), p -> p.getOwner() != boss && !p.onGround())) {
                if (boss.inFront(shot.position(), 80.0) && shot.getDeltaMovement().dot(boss.forward()) < 0.0) {
                    boss.deflect(level, shot);
                }
            }
            if ((t - FAN) % 8 == 4) {
                SchrolliAttacks.cut(boss, level, boss.getYRot(), reach * 0.8, 50.0, 9.0f, false, 0.8, 0.3);
            }
        }
        if (t >= ROUND && t < ROUND_END && (t - ROUND) % 8 == 4) {
            SchrolliAttacks.cut(boss, level, boss.getYRot(), reach, 180.0, 12.0f, false, 1.1, 0.4);
            DivineFx.ring(level, boss.isTrueForm() ? DivineFx.VIOLET_DUST : DivineFx.GOLD_DUST, boss.position().add(0.0, 2.3 * boss.getScale(), 0.0), reach * 0.9, 30);
        }
        if (t == CHARGE_WARN) {
            Vec3 start = boss.position();
            Vec3 dir = target == null ? boss.forward() : toward(boss, boss.ground(target.position().add(target.getDeltaMovement().multiply(5.0, 0.0, 5.0))));
            double length = target == null ? 18.0 : Mth.clamp(DivineFx.flat(start, target.position()) + 14.0, 20.0, 38.0);
            boss.turnTo((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90.0f, 360.0f);
            boss.aim = start;
            boss.mark = SchrolliAttacks.inCourt(boss, boss.ground(start.add(dir.scale(length))));
            boss.struck.clear();
            Vec3 a = boss.ground(start).add(0.0, 0.15, 0.0);
            DivineFx.fx(level, SpellFxEntity.Kind.BEAM, a, DivineFx.GOLD, CHARGE_END - CHARGE_WARN, 0.24f).end(boss.mark.add(0.0, 0.15, 0.0)).spawn();
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, boss.mark.add(0.0, 0.06, 0.0), DivineFx.AMBER, THRUST - CHARGE_WARN, 4.0f).spawn();
            boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 3.0f, 0.7f);
        }
        if (t > CHARGE_WARN && t < CHARGE_GO) {
            boss.walk(Vec3.ZERO);
            if (t % 3 == 0) {
                DivineFx.gather(level, boss.scepterTip(), 3.0, 4);
            }
        }
        if (t == CHARGE_GO) {
            boss.sound(level, ModSounds.SCHROLLI_DASH.get(), 4.5f, 0.85f);
            boss.sound(level, ModSounds.SCHROLLI_WINGS.get(), 3.0f, 0.8f);
            DivineFx.flash(level, boss.position().add(0.0, 2.0, 0.0), DivineFx.WHITE);
            SchrolliAttacks.dust(boss, level, boss.position(), 2.5, 14);
        }
        if (t >= CHARGE_GO && t <= CHARGE_END) {
            float k = (t - CHARGE_GO) / (float) (CHARGE_END - CHARGE_GO);
            Vec3 before = boss.position();
            Vec3 p = boss.aim.lerp(boss.mark, k);
            p = new Vec3(p.x, boss.ground(p).y, p.z);
            boss.setPos(p.x, p.y, p.z);
            boss.setDeltaMovement(Vec3.ZERO);
            runOver(boss, level, before, p.add(boss.forward().scale(3.0 * boss.getScale())));
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 2.0, p.z, 5, 0.6, 1.4, 0.6, 0.03);
            SchrolliAttacks.dust(boss, level, p, 1.2, 4);
            if (t % 2 == 0 && t > CHARGE_GO + 2) {
                // hinter ihm bricht das Licht aus seiner Spur
                SchrolliAttacks.warnPillar(boss, level, boss.ground(before.subtract(boss.forward().scale(2.0))), 1.7f, 16, 11.0f, light(boss), 13.0f);
            }
        }
        if (t == THRUST) {
            boss.walk(Vec3.ZERO);
            double yaw = boss.getYRot();
            SchrolliAttacks.cut(boss, level, yaw, reach + 1.0, 34.0, 20.0f, true, 1.6, 0.6);
            Vec3 tip = boss.ground(boss.position().add(boss.forward().scale(reach)));
            boss.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 4.0f, 0.9f);
            DivineFx.flash(level, tip.add(0.0, 2.4, 0.0), DivineFx.WHITE);
            DivineFx.sparks(level, tip.add(0.0, 2.0, 0.0), 50, 1.4, 0.3);
            for (int side = -1; side <= 1; side++) {
                Set<UUID> hit = new HashSet<>();
                DivineFx.fx(level, SpellFxEntity.Kind.CRESCENT, tip.add(0.0, 0.1, 0.0), light(boss), 22, 6.0f).param(0.95f).facing((float) yaw + side * 24.0f)
                        .onTick(fx -> SchrolliAttacks.crescentHits(boss, level, fx, hit, 10.0f)).spawn();
            }
        }
        if (t > THRUST) {
            boss.walk(Vec3.ZERO);
        }
    }

    /** Wen er im Lauf überrennt: jeden einmal, und er fliegt zur Seite. */
    private static void runOver(SchrolliEntity boss, ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 a = from.add(0.0, 1.0, 0.0);
        Vec3 b = to.add(0.0, 1.0, 0.0);
        double width = 2.4 * boss.getScale();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(width + 1.0, 5.0, width + 1.0), boss::canStrike)) {
            if (boss.struck.contains(e.getUUID()) || DivineFx.distanceToSegment(e.position().add(0.0, 0.5, 0.0), a, b) > width) {
                continue;
            }
            boss.struck.add(e.getUUID());
            if (boss.strike(level, e, 20.0f, false)) {
                Vec3 along = b.subtract(a).multiply(1.0, 0.0, 1.0);
                Vec3 side = new Vec3(-along.z, 0.0, along.x);
                double sign = Math.signum(e.position().subtract(a).dot(side));
                Vec3 push = side.lengthSqr() < 1.0e-6 ? Vec3.ZERO : side.normalize().scale(sign == 0.0 ? 1.0 : sign);
                e.push(push.x * 1.4, 0.7, push.z * 1.4);
                e.needsSync = true;
            }
        }
    }

    // =====================================================================================

    /**
     * Flügelklingen: Seine sechs Schwingen schlagen einzeln zu wie Messer, abwechselnd links und rechts (jede trifft nur ihre Seite: auf die andere ausweichen!) –
     * zuletzt klappen alle zugleich nach vorn. In der Wahren Gestalt fliegt von jedem Schlag eine Sichel aus Licht weiter.
     */
    static void wingBlades(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        double reach = 6.6 * boss.getScale();
        if (t == 1) {
            boss.sound(level, ModSounds.SCHROLLI_WINGS.get(), 3.0f, 1.2f);
        }
        boolean striking = false;
        for (int i = 0; i < BLADES.length; i++) {
            int h = BLADES[i];
            striking |= t > h - 4 && t <= h;
            if (t == h - 3) {
                boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 2.2f, 1.25f - i * 0.04f);
            }
            if (t != h) {
                continue;
            }
            boolean left = i % 2 == 0;
            double yaw = boss.getYRot() + (left ? -38.0 : 38.0);                    // (MC-Richtungen laufen nach rechts herum: links ist weniger)
            int hits = SchrolliAttacks.cut(boss, level, yaw, reach, 52.0, 10.0f, false, 0.7, 0.25);
            SchrolliAttacks.slashArc(boss, level, boss.getYRot(), left ? -95.0 : 95.0, left ? 20.0 : -20.0, reach * 0.9, 4.4 - (i / 2) * 1.3, 2.6 - (i / 2) * 0.8);
            boss.sound(level, ModSounds.SCHROLLI_SLASH.get(), 2.2f, 1.25f);
            Vec3 f = boss.position().add(DivineFx.dir(yaw).scale(reach * 0.6)).add(0.0, 2.0, 0.0);
            level.sendParticles(ModParticles.DIVINE_FEATHER.get(), f.x, f.y, f.z, hits > 0 ? 14 : 7, 1.2, 0.8, 1.2, 0.2);
            if (boss.isTrueForm()) {
                Set<UUID> hit = new HashSet<>();
                DivineFx.fx(level, SpellFxEntity.Kind.CRESCENT, boss.ground(boss.position().add(DivineFx.dir(yaw).scale(reach * 0.7))).add(0.0, 0.1, 0.0), light(boss), 24, 5.0f)
                        .param(0.85f).facing((float) (boss.getYRot() + (left ? -12.0 : 12.0))).onTick(fx -> SchrolliAttacks.crescentHits(boss, level, fx, hit, 9.0f)).spawn();
            }
        }
        if (t == BLADES_ALL - 14) {
            // sichtbar holt er mit allen sechsen aus
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 2.5f, 1.3f);
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, boss.ground(boss.position().add(boss.forward().scale(reach * 0.55))).add(0.0, 0.06, 0.0), DivineFx.AMBER, 14,
                    (float) (reach * 0.8)).spawn();
        }
        if (t == BLADES_ALL) {
            SchrolliAttacks.cut(boss, level, boss.getYRot(), reach * 1.25, 85.0, 22.0f, true, 1.7, 0.7);
            Vec3 g = boss.ground(boss.position().add(boss.forward().scale(reach * 0.5)));
            Set<UUID> hit = new HashSet<>();
            DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, g.add(0.0, 0.1, 0.0), light(boss), 30, 2.0f).param(0.62f)
                    .onTick(fx -> SchrolliAttacks.ringHits(boss, level, fx, g.y, 10.0f, false, hit)).spawn();
            boss.sound(level, ModSounds.SCHROLLI_WINGS.get(), 4.5f, 0.7f);
            boss.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 3.5f, 1.0f);
            DivineFx.flash(level, g.add(0.0, 1.5, 0.0), DivineFx.WHITE);
            SchrolliAttacks.dust(boss, level, g, 3.0, 16);
            level.sendParticles(ModParticles.DIVINE_FEATHER.get(), g.x, g.y + 2.0, g.z, 50, 3.0, 1.6, 3.0, 0.35);
        }
        if (target != null && t < BLADES_ALL - 6) {
            double d = DivineFx.flat(boss.position(), target.position());
            boss.walk(toward(boss, target.position()).scale(d > reach * 0.55 ? (striking ? 0.34 : 0.2) : 0.0));
            boss.face(target.position(), striking ? 4.0f : 9.0f);
        } else {
            boss.walk(Vec3.ZERO);
        }
    }

    // =====================================================================================

    /**
     * Trugbilder: Er reißt sich in drei auseinander. Sie stehen im Kreis um ihr Opfer und greifen zugleich an – nur einer ist echt: der mit der Weltkugel. Wer ein
     * Trugbild trifft, lässt es zerspringen (und bekommt dessen Licht ab); wer den echten trifft, löscht beide aus.
     */
    static void mirages(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        if (t == 1) {
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 3.0f, 1.4f);
            boss.sayOnce(level, "mirage");
        }
        if (t < MIRROR) {
            if (target != null) {
                boss.hover(target, 11.0, 5.0);
                boss.face(target.position(), 12.0f);
            }
            if (t > 8 && t % 2 == 0) {
                DivineFx.gather(level, boss.position().add(0.0, 2.6 * boss.getScale(), 0.0), 7.0, 8);
            }
            return;
        }
        if (t == MIRROR) {
            Vec3 heart = boss.position().add(0.0, 2.6 * boss.getScale(), 0.0);
            DivineFx.flash(level, heart, DivineFx.WHITE);
            DivineFx.sparks(level, heart, 120, 1.5, 0.5);
            boss.sound(level, ModSounds.SCHROLLI_BLINK.get(), 4.0f, 0.8f);
            Vec3 middle = target != null ? target.position() : boss.center();
            double turn = level.getRandom().nextDouble() * 360.0;
            int real = level.getRandom().nextInt(3);
            for (int i = 0; i < 3; i++) {
                Vec3 spot = SchrolliAttacks.inCourt(boss, boss.ground(middle.add(DivineFx.dir(turn + i * 120.0).scale(MIRROR_RING))));
                if (i == real) {
                    boss.setPos(spot.x, spot.y, spot.z);
                    boss.setGrounded(true);
                    boss.face(middle, 360.0f);
                } else {
                    SchrolliMirage mirage = ModEntities.SCHROLLI_MIRAGE.get().create(level, EntitySpawnReason.MOB_SUMMONED);
                    if (mirage != null) {
                        mirage.setPos(spot.x, spot.y, spot.z);
                        mirage.mirror(boss);
                        mirage.face(middle, 360.0f);
                        level.addFreshEntity(mirage);
                        boss.mirages.add(mirage.getUUID());
                    }
                }
                DivineFx.flash(level, spot.add(0.0, 2.6 * boss.getScale(), 0.0), i == real ? DivineFx.WHITE : DivineFx.HOLY);
                DivineFx.sparks(level, spot.add(0.0, 2.0, 0.0), 40, 1.0, 0.2);
                DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, spot.add(0.0, 0.1, 0.0), DivineFx.HOLY, 14, 1.0f).param(0.5f).spawn();
            }
            return;
        }
        boss.walk(Vec3.ZERO);
        if (target != null) {
            boss.face(target.position(), 10.0f);
        }
    }

    // =====================================================================================

    /**
     * Griff und Sturz: Seine Linke schnellt vor und packt zu (zurückweichen!). Wen er erwischt, den reißt er hoch in die Luft und schmettert ihn auf den Boden – außer das
     * Opfer schlägt sich frei, hält die Schleichtaste, oder die anderen treffen ihn hart genug. Greift er ins Leere, steht er einen Augenblick offen da.
     */
    static void grab(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        double reach = 5.6 * boss.getScale();
        if (t == 1) {
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 2.5f, 0.65f);
            boss.marked = null;
            boss.gripForce = 0.0f;
        }
        if (t == 8) {
            boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 3.0f, 0.75f);
            Vec3 spot = boss.ground(boss.position().add(boss.forward().scale(reach * 0.8)));
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, spot.add(0.0, 0.06, 0.0), DivineFx.EMBER, SNATCH - 8, 3.2f).spawn();
        }
        if (t <= SNATCH) {
            if (target != null) {
                double d = DivineFx.flat(boss.position(), target.position());
                boss.walk(toward(boss, target.position()).scale(d > reach * 0.6 ? (t > 14 ? 0.62 : 0.3) : 0.0));
                boss.face(target.position(), t > 14 ? 5.0f : 12.0f);
            } else {
                boss.walk(Vec3.ZERO);
            }
        }
        if (t == SNATCH) {
            LivingEntity victim = null;
            double near = Double.MAX_VALUE;
            Vec3 c = boss.position();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(reach + 1.0, 6.0, reach + 1.0), boss::canStrike)) {
                double d = DivineFx.flat(e.position(), c);
                if (d < reach && d < near && boss.inFront(e.position(), 42.0) && e.getBbHeight() < 3.0f && e.getBbWidth() < 1.6f && Math.abs(e.getY() - c.y) < 5.0) {
                    victim = e;
                    near = d;
                }
            }
            if (victim == null || !boss.seize(level, victim)) {
                // ins Leere gegriffen: Jetzt steht er offen da
                boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 2.0f, 0.5f);
                boss.endArt();
                boss.cooldown = 26;
                return;
            }
            boss.marked = victim.getUUID();
            boss.sound(level, ModSounds.SCHROLLI_LAND.get(), 3.0f, 1.3f);
            DivineFx.flash(level, victim.position().add(0.0, 1.0, 0.0), DivineFx.EMBER);
            boss.strike(level, victim, 6.0f, true);
            return;
        }
        if (t < SNATCH) {
            return;
        }
        LivingEntity held = boss.held();
        if (t < HURL && held == null) {
            // er hat sich befreit (oder ist gefallen)
            if (boss.marked != null && level.getEntity(boss.marked) instanceof LivingEntity free && free.isAlive()) {
                freed(boss, level, free);
            }
            boss.endArt();
            boss.cooldown = 24;
            return;
        }
        if (t == SNATCH + 4) {
            boss.setGrounded(false);
            boss.sound(level, ModSounds.SCHROLLI_WINGS.get(), 4.5f, 0.7f);
            Vec3 g = boss.ground(boss.position());
            DivineFx.ring(level, ParticleTypes.CLOUD, g.add(0.0, 0.3, 0.0), 4.0, 24);
            SchrolliAttacks.dust(boss, level, g, 2.5, 14);
        }
        if (t > SNATCH + 4 && t < SOAR_END) {
            boss.setDeltaMovement(boss.getDeltaMovement().multiply(0.8, 0.0, 0.8).add(0.0, 1.0, 0.0));
        } else if (t >= SOAR_END && t < HURL) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.7));
            if (t % 3 == 0 && held != null) {
                DivineFx.gather(level, held.position().add(0.0, 1.0, 0.0), 3.0, 4);
            }
            if (t == HURL - 16) {
                boss.mark = SchrolliAttacks.inCourt(boss, boss.ground(boss.position().add(boss.forward().scale(7.0))));
                DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, boss.mark.add(0.0, 0.06, 0.0), DivineFx.EMBER, 24, 6.0f).spawn();
                boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 3.0f, 0.6f);
            }
        }
        if (t == HURL && held != null) {
            boss.marked = held.getUUID();
            boss.loose(held);
            Vec3 way = boss.mark.subtract(held.position());
            held.setDeltaMovement(way.scale(1.0 / 7.0));
            held.needsSync = true;
            held.fallDistance = 0.0;
            boss.sound(level, ModSounds.SCHROLLI_DASH.get(), 4.0f, 0.7f);
            return;
        }
        if (t > HURL && t <= HURL_END && boss.marked != null) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.8));
            LivingEntity thrown = level.getEntity(boss.marked) instanceof LivingEntity e && e.isAlive() ? e : null;
            if (thrown != null) {
                thrown.fallDistance = 0.0;
                level.sendParticles(ParticleTypes.END_ROD, thrown.getX(), thrown.getY(0.5), thrown.getZ(), 5, 0.3, 0.5, 0.3, 0.05);
            }
            if (thrown == null || thrown.onGround() || thrown.isInWater() || t == HURL_END || t > HURL + 5 && thrown.getDeltaMovement().y > -0.4) {
                smash(boss, level, thrown);
                boss.marked = null;
            }
            return;
        }
        if (t > HURL_END && target != null) {
            boss.hover(target, 11.0, 8.0);
            boss.face(target.position(), 8.0f);
        }
    }

    /** Das Opfer schlägt auf: Risse, Staub, ein Ring rollt (springen!). */
    private static void smash(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity thrown) {
        Vec3 m = boss.ground(thrown != null ? thrown.position() : boss.mark);
        boss.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 5.0f, 0.75f);
        DivineFx.sound(level, m, ModSounds.SCHROLLI_LAND.get(), 4.0f, 0.9f);
        DivineFx.flash(level, m.add(0.0, 1.0, 0.0), DivineFx.WHITE);
        DivineFx.sparks(level, m.add(0.0, 0.5, 0.0), 60, 2.0, 0.3);
        SchrolliAttacks.dust(boss, level, m, 3.2, 20);
        for (int k = 0; k < 6; k++) {
            DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, m.add(0.0, 0.05, 0.0), light(boss), 44, 0.9f).param(0.0f).end(m.add(DivineFx.dir(k * 60.0 + 20.0).scale(6.5))).spawn();
        }
        if (thrown != null) {
            thrown.fallDistance = 0.0;
            boss.strike(level, thrown, 20.0f, true);
        }
        Set<UUID> hit = new HashSet<>();
        if (thrown != null) {
            hit.add(thrown.getUUID());
        }
        DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, m.add(0.0, 0.1, 0.0), light(boss), 30, 1.5f).param(0.6f)
                .onTick(fx -> SchrolliAttacks.ringHits(boss, level, fx, m.y, 9.0f, false, hit)).spawn();
    }

    /** Freigekommen: Man sinkt sanft zu Boden. */
    static void freed(SchrolliEntity boss, ServerLevel level, LivingEntity victim) {
        victim.fallDistance = 0.0;
        victim.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false, true));
        DivineFx.sparks(level, victim.position().add(0.0, 1.0, 0.0), 30, 0.6, 0.2);
        boss.sound(level, ModSounds.SCHROLLI_PARRY.get(), 3.0f, 0.8f);
        if (victim instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("entity.kingdomsatwar.schrolli.freed").withColor(0xFFE89A));
        }
    }

    /** Welche Künste seine Trugbilder mitmachen. */
    static boolean mirrored(Attack attack) {
        return attack == Attack.DASH || attack == Attack.STRIKE || attack == Attack.SLASHES || attack == Attack.WHIRL;
    }
}
