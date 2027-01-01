package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity.Fingers;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity.Kind;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.ScreenShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die großen Künste Schrollis (seit 2.0): Hände aus Licht, Weltenwurf, Sturm der Elemente, Zeitumkehr – und seine Tricks: Er ruft alte Bosse, kopiert deine Waffe und
 * verschlingt die Sonne. Die Zeiten sind die seiner Bewegungen (tools/entitygen/rulers/schrolli_moves.py, Abschnitt „neue“); was er formt, sind
 * {@link CreatorWorkEntity Werke aus Licht}.
 */
final class SchrolliWonders {
    // ------------------------------------------------------------------ Hände aus Licht: greifen, klatschen, die Faust
    static final int GRIP_SHOW = 6;
    static final int GRIP_LOCK = 25;
    static final int GRIP = 34;
    static final int GRIP_END = 60;
    static final int CLAP_SHOW = 46;
    static final int CLAP_LOCK = 65;
    static final int CLAP = 74;
    static final int CLAP_END = 84;
    static final int FIST_SHOW = 86;
    static final int FIST_LOCK = 105;
    static final int FIST = 112;
    static final int FIST_2 = 124;
    // ------------------------------------------------------------------ Weltenwurf
    static final int WORLD_BORN = 12;
    static final int WORLD_FULL = 66;
    static final int WORLD_LOCK = 78;
    static final int WORLD_GO = 84;
    static final int WORLD_DOWN = 97;
    // ------------------------------------------------------------------ Sturm der Elemente
    static final int FLOOD = 20;
    static final int BLAZE = 64;
    static final int ICE = 108;
    static final int STORM = 152;
    // ------------------------------------------------------------------ Zeitumkehr
    static final int TURN_BACK = 50;
    static final int TURNED = 62;
    /** So weit (Ticks) reißt er die Zeit zurück. */
    static final int BACK = 100;
    // ------------------------------------------------------------------ Alte Bosse
    static final int CALL = 46;
    // ------------------------------------------------------------------ Deine Waffe
    static final int TAKE = 24;
    static final int[] COPY_HITS = {44, 58, 72, 86};
    static final int COPY_SMASH = 110;
    // ------------------------------------------------------------------ Die Sonne verschlingen
    static final int DARK = SchrolliEntity.SUN_GONE;
    static final int LIGHT_AGAIN = SchrolliEntity.SUN_BACK;
    static final int[] HUNTS = {66, 90, 114, 136};

    private SchrolliWonders() {}

    static int light(SchrolliEntity boss) {
        return boss.isEternal() ? DivineFx.CYAN : boss.isAlmighty() ? DivineFx.EMBER : boss.isTrueForm() ? DivineFx.COSMIC : DivineFx.GOLD;
    }

    private static Vec3 toward(SchrolliEntity boss, Vec3 at) {
        Vec3 to = at.subtract(boss.position()).multiply(1.0, 0.0, 1.0);
        return to.lengthSqr() < 1.0e-4 ? boss.forward() : to.normalize();
    }

    /** Der Boden bebt für alle in der Nähe. */
    static void quake(ServerLevel level, Vec3 at, float strength, int ticks, double range) {
        for (ServerPlayer player : level.players()) {
            double d = player.position().distanceTo(at);
            if (d < range) {
                ModNetwork.send(player, new ScreenShakePayload(strength * (float) (1.0 - d / range), ticks));
            }
        }
    }

    /** Ein Ring rollt über den Boden (springen!). */
    static void ring(SchrolliEntity boss, ServerLevel level, Vec3 ground, float speed, int life, float damage) {
        Set<UUID> hit = new HashSet<>();
        DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, ground.add(0.0, 0.1, 0.0), light(boss), life, 1.6f).param(speed)
                .onTick(fx -> SchrolliAttacks.ringHits(boss, level, fx, ground.y, damage, false, hit)).spawn();
    }

    /** Sternförmige Risse um eine Stelle. */
    private static void cracks(SchrolliEntity boss, ServerLevel level, Vec3 m, int count, double length, double turn) {
        for (int k = 0; k < count; k++) {
            DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, m.add(0.0, 0.05, 0.0), light(boss), 46, 1.0f).param(0.0f)
                    .end(m.add(DivineFx.dir(k * 360.0 / count + turn).scale(length * (0.8 + 0.4 * level.getRandom().nextDouble())))).spawn();
        }
    }

    /** Bis zu {@code max} Gegner, das Ziel zuerst. */
    static List<LivingEntity> victims(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int max) {
        List<LivingEntity> out = new ArrayList<>();
        if (target != null) {
            out.add(target);
        }
        for (LivingEntity e : boss.enemies(level)) {
            if (e != target && out.size() < max && (e instanceof ServerPlayer || out.size() < 2)) {
                out.add(e);
            }
        }
        return out;
    }

    // =====================================================================================

    /** So lang ist eine seiner Hände (Blöcke, vom Gelenk bis zu den Fingerspitzen). */
    private static float hand(SchrolliEntity boss) {
        return boss.isAlmighty() ? 13.0f : boss.isTrueForm() ? 11.5f : 10.0f;
    }

    /** Wo eine Hand zupackt, von ihrer Mitte aus: vor der Handfläche, zwischen den Fingern. */
    static Vec3 grasp(float length, float yaw) {
        double unit = length / 40.0;
        return DivineFx.dir(yaw).scale(6.0 * unit).add(0.0, -9.0 * unit, 0.0);
    }

    /**
     * Hände aus Licht: Was seine Hände tun, tun über dem Hof zwei gewaltige. Erst greift eine von oben zu (weglaufen, sobald sie stillsteht!) und hebt ihr Opfer hoch,
     * dann klatschen beide zusammen (nach vorn oder hinten aus der Bahn), zuletzt fährt die Faust herab – in der Wahren Gestalt folgt ihr die zweite.
     */
    static void lightHands(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        float len = hand(boss);
        if (target != null) {
            boss.hover(target, 15.0, 10.0);
            boss.face(target.position(), 8.0f);
        }
        if (t == 1) {
            boss.sayOnce(level, "hands");
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 3.5f, 0.6f);
        }
        gripping(boss, level, target, t, len);
        clapping(boss, level, target, t, len);
        pounding(boss, level, target, t - FIST, true, len);
        if (boss.isTrueForm()) {
            pounding(boss, level, target, t - FIST_2, false, len);
        }
    }

    private static void gripping(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t, float len) {
        if (t == GRIP_SHOW) {
            boolean left = boss.getRandom().nextBoolean();
            for (LivingEntity victim : victims(boss, level, target, boss.isTrueForm() ? 3 : 2)) {
                float yaw = (float) DivineFx.yaw(boss.position(), victim.position()) + (left ? -24.0f : 24.0f);
                Vec3 up = boss.ground(victim.position()).add(0.0, len * 1.5, 0.0).subtract(grasp(len, yaw));
                CreatorWorkEntity hand = CreatorWorkEntity.create(level, boss, left ? Kind.HAND_LEFT : Kind.HAND_RIGHT, up, len, 120);
                hand.angles(0.0f, yaw, 0.0f);
                hand.fingers(Fingers.OPEN);
                hand.follow = victim.getUUID();
                boss.works.add(hand.spawn());
                DivineFx.flash(level, up, DivineFx.WHITE);
                DivineFx.sparks(level, up, 60, 2.5, 0.2);
                left = !left;
            }
            boss.sound(level, ModSounds.SCHROLLI_HANDS.get(), 5.0f, 1.0f);
        }
        if (t <= GRIP_SHOW || t > GRIP_END) {
            return;
        }
        for (CreatorWorkEntity hand : boss.works) {
            if (hand.follow == null && hand.held() == null && hand.aim == null || hand.isGone()) {
                continue;
            }
            float yaw = hand.angles().y();
            Vec3 grasp = grasp(len, yaw);
            if (t < GRIP_LOCK) {
                // sie schwebt über ihm und sinkt langsam tiefer
                if (level.getEntity(hand.follow) instanceof LivingEntity victim) {
                    Vec3 g = boss.ground(victim.position());
                    double k = (t - GRIP_SHOW) / (double) (GRIP_LOCK - GRIP_SHOW);
                    Vec3 want = new Vec3(victim.getX(), g.y, victim.getZ()).add(0.0, len * Mth.lerp(k, 1.5, 0.95), 0.0).subtract(grasp);
                    hand.setPos(hand.position().lerp(want, 0.42));
                }
            } else if (t == GRIP_LOCK) {
                Vec3 m = boss.ground(hand.position().add(grasp));
                hand.aim = m;
                DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, m.add(0.0, 0.06, 0.0), DivineFx.EMBER, GRIP - GRIP_LOCK, len * 0.34f).spawn();
                boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 3.5f, 0.55f);
            } else if (t <= GRIP && hand.aim != null) {
                double k = Mth.square((t - GRIP_LOCK) / (double) (GRIP - GRIP_LOCK));
                Vec3 from = hand.aim.add(0.0, len * 0.95, 0.0).subtract(grasp);
                Vec3 to = hand.aim.add(0.0, 1.0, 0.0).subtract(grasp);
                hand.setPos(from.lerp(to, k));
                if (t == GRIP) {
                    close(boss, level, hand, len);
                }
            } else if (hand.aim != null) {
                lifting(boss, level, hand, t, len, grasp);
            }
        }
    }

    /** Die Finger schließen sich. */
    private static void close(SchrolliEntity boss, ServerLevel level, CreatorWorkEntity hand, float len) {
        Vec3 m = hand.aim;
        hand.fingers(Fingers.GRIP);
        hand.follow = null;
        boss.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 4.0f, 0.8f);
        DivineFx.sparks(level, m.add(0.0, 1.2, 0.0), 50, 1.6, 0.25);
        SchrolliAttacks.dust(boss, level, m, len * 0.3, 18);
        quake(level, m, 0.5f, 8, 26.0);
        LivingEntity caught = null;
        double near = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(m, m).inflate(len * 0.36, 4.0, len * 0.36), boss::canStrike)) {
            double d = DivineFx.flat(e.position(), m);
            if (d > len * 0.34) {
                continue;
            }
            boss.strike(level, e, 12.0f, true);
            if (d < near && e.isAlive() && e.getBbHeight() < 3.2f) {
                caught = e;
                near = d;
            }
        }
        if (caught != null && hand.seize(caught)) {
            if (caught instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.translatable("entity.kingdomsatwar.schrolli.grabs", Component.keybind("key.sneak")).withColor(0xFFB040));
            }
        }
    }

    /** Was sie gepackt hat, hebt sie hoch und drückt zu; danach lässt sie es fallen. */
    private static void lifting(SchrolliEntity boss, ServerLevel level, CreatorWorkEntity hand, int t, float len, Vec3 grasp) {
        LivingEntity held = hand.held();
        double k = Mth.clamp((t - GRIP) / 12.0, 0.0, 1.0);
        k = k * k * (3.0 - 2.0 * k);
        Vec3 base = hand.aim.add(0.0, 1.0, 0.0).subtract(grasp);
        hand.setPos(base.add(0.0, (held != null ? len * 1.1 : len * 0.7) * k, 0.0));
        if (held != null && t > GRIP + 8 && t % 7 == 0) {
            boss.strike(level, held, 4.0f, true);
            DivineFx.sparks(level, held.position().add(0.0, 1.0, 0.0), 12, 0.5, 0.1);
            boss.sound(level, ModSounds.SCHROLLI_HANDS.get(), 2.0f, 1.3f);
        }
        if (t == GRIP_END || held == null && t > GRIP + 10) {
            if (held != null) {
                hand.loose(held);
                hand.fingers(Fingers.OPEN);
                Vec3 f = toward(boss, held.position());
                held.setDeltaMovement(f.x * -0.5, 0.25, f.z * -0.5);
                held.needsSync = true;
            }
            hand.fadeOut();
        }
    }

    private static void clapping(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t, float len) {
        double unit = len / 40.0;
        if (t == CLAP_SHOW) {
            LivingEntity victim = target;
            if (victim == null) {
                return;
            }
            boss.mark = boss.ground(victim.position());
            boss.sweepBase = DivineFx.yaw(boss.position(), victim.position());
            for (int side = -1; side <= 1; side += 2) {
                // (links ist −1: Die Handflächen schauen einander an, die Finger zeigen von ihm weg, die Daumen nach oben)
                Vec3 at = boss.mark.add(DivineFx.dir(boss.sweepBase + side * 90.0).scale(len * 1.25)).add(0.0, 16.0 * unit, 0.0);
                CreatorWorkEntity hand = CreatorWorkEntity.create(level, boss, side < 0 ? Kind.HAND_LEFT : Kind.HAND_RIGHT, at, len, 80);
                hand.angles(0.0f, (float) (boss.sweepBase - side * 90.0), side < 0 ? 90.0f : -90.0f);
                hand.fingers(Fingers.FLAT);
                hand.side = side;
                boss.works.add(hand.spawn());
                DivineFx.flash(level, at, DivineFx.WHITE);
            }
            boss.sound(level, ModSounds.SCHROLLI_HANDS.get(), 5.0f, 0.85f);
        }
        if (t <= CLAP_SHOW || t > CLAP_END) {
            return;
        }
        if (t < CLAP_LOCK && target != null) {
            boss.mark = boss.mark.lerp(boss.ground(target.position()), 0.4);
        }
        if (t == CLAP_LOCK) {
            // die Bahn: ein Balken aus Licht quer durch den Hof
            Vec3 a = boss.mark.add(DivineFx.dir(boss.sweepBase - 90.0).scale(len * 1.2)).add(0.0, 0.2, 0.0);
            Vec3 b = boss.mark.add(DivineFx.dir(boss.sweepBase + 90.0).scale(len * 1.2)).add(0.0, 0.2, 0.0);
            DivineFx.fx(level, SpellFxEntity.Kind.BEAM, a, DivineFx.EMBER, CLAP - CLAP_LOCK, 0.3f).end(b).spawn();
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, boss.mark.add(0.0, 0.06, 0.0), DivineFx.EMBER, CLAP - CLAP_LOCK, len * 0.42f).spawn();
            boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 4.0f, 0.5f);
        }
        double apart;
        if (t < CLAP_LOCK) {
            apart = len * 1.25;
        } else if (t < CLAP - 6) {
            apart = len * Mth.lerp((t - CLAP_LOCK) / (double) (CLAP - 6 - CLAP_LOCK), 1.25, 1.42);         // sie holen aus
        } else if (t <= CLAP) {
            double k = (t - (CLAP - 6)) / 6.0;
            apart = Mth.lerp(k * k, len * 1.42, 3.6 * unit);
        } else {
            apart = Mth.lerp((t - CLAP) / (double) (CLAP_END - CLAP), 3.6 * unit, 9.0 * unit);
        }
        for (CreatorWorkEntity hand : boss.works) {
            if (hand.side != 0 && !hand.isGone()) {
                hand.setPos(boss.mark.add(DivineFx.dir(boss.sweepBase + hand.side * 90.0).scale(apart)).add(0.0, 16.0 * unit, 0.0));
                if (t == CLAP_END) {
                    hand.fadeOut();
                }
            }
        }
        if (t == CLAP) {
            Vec3 heart = boss.mark.add(0.0, 16.0 * unit, 0.0);
            Vec3 along = DivineFx.dir(boss.sweepBase);
            Vec3 across = DivineFx.dir(boss.sweepBase + 90.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(heart, heart).inflate(len, len * 0.8, len), boss::canStrike)) {
                Vec3 rel = e.position().subtract(boss.mark);
                if (Math.abs(rel.dot(along)) < len * 0.46 && Math.abs(rel.dot(across)) < len * 0.75 && rel.y < len * 0.75 && boss.strike(level, e, 24.0f, true)) {
                    e.push(along.x * Math.signum(rel.dot(along)) * 0.9, 0.5, along.z * Math.signum(rel.dot(along)) * 0.9);
                    e.needsSync = true;
                }
            }
            boss.sound(level, ModSounds.SCHROLLI_CLAP.get(), 7.0f, 1.0f);
            DivineFx.sound(level, heart, ModSounds.SCHROLLI_IMPACT.get(), 4.0f, 0.7f);
            for (int k = 0; k < 3; k++) {
                DivineFx.flash(level, heart.add(0.0, (k - 1) * 2.0, 0.0), DivineFx.WHITE);
            }
            DivineFx.sparks(level, heart, 160, 2.2, 0.8);
            level.sendParticles(ParticleTypes.END_ROD, heart.x, heart.y, heart.z, 90, 0.6, 3.0, 0.6, 0.5);
            ring(boss, level, boss.mark, 0.78f, 28, 12.0f);
            SchrolliAttacks.dust(boss, level, boss.mark, len * 0.4, 24);
            quake(level, boss.mark, 1.0f, 14, 44.0);
        }
    }

    /** Die Faust: {@code t} zählt auf ihren Einschlag zu (0). */
    private static void pounding(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t, boolean right, float len) {
        double unit = len / 40.0;
        int show = FIST_SHOW - FIST;
        int lock = FIST_LOCK - FIST;
        String name = right ? "r" : "l";
        if (t == show && target != null) {
            LivingEntity victim = target;
            if (!right) {
                List<LivingEntity> all = victims(boss, level, target, 2);
                victim = all.getLast();
            }
            Vec3 g = boss.ground(victim.position());
            float yaw = (float) DivineFx.yaw(boss.position(), victim.position());
            CreatorWorkEntity fist = CreatorWorkEntity.create(level, boss, right ? Kind.HAND_RIGHT : Kind.HAND_LEFT, g.add(0.0, len * 1.7, 0.0), len * 1.12f, 70);
            fist.angles(0.0f, yaw, 0.0f);
            fist.fingers(Fingers.FIST);
            fist.role = name;
            fist.follow = victim.getUUID();
            boss.works.add(fist.spawn());
            DivineFx.flash(level, fist.position(), DivineFx.WHITE);
            boss.sound(level, ModSounds.SCHROLLI_HANDS.get(), 5.0f, 0.7f);
        }
        if (t <= show || t > 9) {
            return;
        }
        for (CreatorWorkEntity fist : boss.works) {
            if (!name.equals(fist.role) || fist.isGone()) {
                continue;
            }
            double low = 10.5 * unit * 1.12;
            if (t < lock) {
                if (fist.follow != null && level.getEntity(fist.follow) instanceof LivingEntity victim) {
                    Vec3 g = boss.ground(victim.position());
                    fist.setPos(fist.position().lerp(g.add(0.0, len * 1.7, 0.0), 0.4));
                }
            } else if (t == lock) {
                fist.aim = boss.ground(fist.position());
                DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, fist.aim.add(0.0, 0.06, 0.0), DivineFx.EMBER, -lock, len * 0.5f).spawn();
                boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 4.5f, 0.45f);
            } else if (t <= 0 && fist.aim != null) {
                double k = 1.0 - -t / (double) -lock;
                fist.setPos(fist.aim.add(0.0, Mth.lerp(k * k, len * 1.85, low), 0.0));
                if (t == 0) {
                    impact(boss, level, fist.aim, len * 0.5, 28.0f);
                    cracks(boss, level, fist.aim, 7, len * 0.9, boss.tickCount * 7.0);
                    ring(boss, level, fist.aim, 0.85f, 30, 12.0f);
                    quake(level, fist.aim, 1.3f, 18, 52.0);
                }
            } else if (t == 9) {
                fist.fadeOut();
            }
        }
    }

    /** Etwas Gewaltiges schlägt auf: wer darunter steht, wird getroffen, in der Mitte am härtesten. */
    private static void impact(SchrolliEntity boss, ServerLevel level, Vec3 m, double radius, float damage) {
        boss.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 6.0f, 0.65f);
        DivineFx.sound(level, m, ModSounds.SCHROLLI_LAND.get(), 5.0f, 0.75f);
        DivineFx.flash(level, m.add(0.0, 1.5, 0.0), DivineFx.WHITE);
        DivineFx.sparks(level, m.add(0.0, 0.8, 0.0), 110, radius * 0.5, 0.5);
        SchrolliAttacks.dust(boss, level, m, radius * 0.9, 30);
        SchrolliAttacks.dust(boss, level, m, radius * 0.5, 16);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(m, m).inflate(radius + 1.0, 5.0, radius + 1.0), boss::canStrike)) {
            double d = DivineFx.flat(e.position(), m);
            if (d > radius + 0.3) {
                continue;
            }
            if (boss.strike(level, e, damage * (float) (1.0 - 0.35 * d / radius), true)) {
                SchrolliEntity.knock(e, m, 1.1, 0.75);
            }
        }
    }

    // =====================================================================================

    /**
     * Weltenwurf: Die Weltkugel verlässt seine Hand, wächst über ihm zur Größe eines Hauses – dann schleudert er sie. Sie schlägt ein, rollt über den Hof ihrem Opfer nach
     * (sie lenkt nur träge: zur Seite!), prallt dreimal vom Rand ab und zerbirst.
     */
    static void worldThrow(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        float radius = boss.isAlmighty() ? 7.0f : boss.isTrueForm() ? 6.2f : 5.2f;
        if (target != null) {
            boss.hover(target, 17.0, 9.0);
            if (t < WORLD_LOCK || t > WORLD_GO + 8) {
                boss.face(target.position(), 9.0f);
            }
        }
        if (t == 1) {
            boss.sayOnce(level, "world");
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 3.5f, 0.5f);
        }
        if (t == WORLD_BORN) {
            boss.setFlag(SchrolliEntity.FLAG_ORB, true);
            CreatorWorkEntity world = CreatorWorkEntity.create(level, boss, Kind.WORLD, boss.orbHand(), 0.5f, 400);
            boss.works.add(world.spawn());
            boss.sound(level, ModSounds.SCHROLLI_ORB.get(), 4.0f, 0.6f);
        }
        CreatorWorkEntity world = boss.works.isEmpty() ? null : boss.works.getFirst();
        if (world == null || world.isGone() || t <= WORLD_BORN) {
            return;
        }
        double top = boss.getBbHeight() * 0.98;
        if (t < WORLD_GO) {
            double k = Mth.clamp((t - WORLD_BORN) / (double) (WORLD_FULL - WORLD_BORN), 0.0, 1.0);
            k = k * k * (3.0 - 2.0 * k);
            float size = (float) Mth.lerp(k, 0.5, radius);
            world.size(size);
            Vec3 back = boss.forward().scale(t > 70 ? -2.0 * Mth.clamp((t - 70) / 10.0, 0.0, 1.0) : 0.0);
            Vec3 above = boss.position().add(0.0, top + size * 1.02 + 0.6, 0.0).add(back);
            world.setPos(t < WORLD_BORN + 12 ? boss.orbHand().lerp(above, (t - WORLD_BORN) / 12.0) : above);
            if (t % 3 == 0 && t < WORLD_FULL) {
                DivineFx.gather(level, world.position(), size + 5.0, 8);
            }
            if (t % 18 == 0 && t < WORLD_FULL) {
                boss.sound(level, ModSounds.SCHROLLI_ORB.get(), 4.0f, 0.5f + 0.4f * (float) k);
                quake(level, boss.position(), 0.25f + 0.25f * (float) k, 10, 48.0);
            }
            if (t == WORLD_LOCK - 12 && target != null) {
                boss.markFx = DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, boss.ground(target.position()).add(0.0, 0.06, 0.0), DivineFx.EMBER, WORLD_DOWN - WORLD_LOCK + 12,
                        radius + 0.8f).spawn();
            }
            if (t <= WORLD_LOCK && target != null) {
                Vec3 ahead = target.position().add(target.getDeltaMovement().multiply(7.0, 0.0, 7.0));
                boss.mark = SchrolliAttacks.inCourt(boss, boss.ground(ahead));
                if (boss.markFx != null) {
                    boss.markFx.setPos(boss.mark.x, boss.mark.y + 0.06, boss.mark.z);
                }
            }
            return;
        }
        if (t == WORLD_GO) {
            boss.aim = world.position();
            world.size(radius);
            boss.sound(level, ModSounds.SCHROLLI_DASH.get(), 5.0f, 0.55f);
            boss.sound(level, ModSounds.SCHROLLI_WINGS.get(), 4.0f, 0.6f);
            DivineFx.flash(level, boss.position().add(0.0, top, 0.0), DivineFx.WHITE);
        }
        if (t <= WORLD_DOWN) {
            double k = (t - WORLD_GO) / (double) (WORLD_DOWN - WORLD_GO);
            Vec3 down = boss.mark.add(0.0, radius, 0.0);
            Vec3 p = boss.aim.lerp(down, k);
            world.setPos(p.x, Mth.lerp(k * k, boss.aim.y, down.y), p.z);
            level.sendParticles(ParticleTypes.END_ROD, world.getX(), world.getY(), world.getZ(), 12, radius * 0.5, radius * 0.5, radius * 0.5, 0.02);
            if (t == WORLD_DOWN) {
                impact(boss, level, boss.mark, radius + 0.8, 26.0f);
                cracks(boss, level, boss.mark, 8, radius * 1.5, 11.0);
                ring(boss, level, boss.mark, 0.9f, 32, 12.0f);
                quake(level, boss.mark, 1.5f, 20, 60.0);
                // von jetzt an rollt sie allein
                boss.works.remove(world);
                Vec3 way = boss.mark.subtract(boss.position()).multiply(1.0, 0.0, 1.0);
                world.onTick(new Rolling(boss, way.lengthSqr() < 1.0e-4 ? boss.forward() : way.normalize(), radius));
                boss.world = world;
            }
        }
        if (t == WORLD_DOWN + 20) {
            // in seiner Hand entsteht eine neue
            boss.setFlag(SchrolliEntity.FLAG_ORB, false);
            DivineFx.sparks(level, boss.orbHand(), 20, 0.3, 0.05);
        }
    }

    /** Die rollende Welt: träge gelenkt, prallt vom Rand des Hofs ab und zerbirst beim vierten Mal. */
    private static final class Rolling implements java.util.function.Consumer<CreatorWorkEntity> {
        private final SchrolliEntity boss;
        private final float radius;
        private final Map<UUID, Integer> hit = new HashMap<>();
        private Vec3 dir;
        private double speed = 0.25;
        private int bounces;
        private int ticks;

        Rolling(SchrolliEntity boss, Vec3 dir, float radius) {
            this.boss = boss;
            this.dir = dir;
            this.radius = radius;
        }

        private @Nullable LivingEntity prey(ServerLevel level, Vec3 at) {
            LivingEntity best = null;
            double near = Double.MAX_VALUE;
            for (LivingEntity e : this.boss.enemies(level)) {
                double d = DivineFx.flat(e.position(), at) + (e instanceof ServerPlayer ? 0.0 : 20.0);
                if (d < near) {
                    near = d;
                    best = e;
                }
            }
            return best;
        }

        @Override
        public void accept(CreatorWorkEntity world) {
            ServerLevel level = (ServerLevel) world.level();
            this.ticks++;
            this.speed = Math.min(0.72 + this.bounces * 0.07, this.speed + 0.03);
            Vec3 at = world.position();
            LivingEntity prey = this.prey(level, at);
            if (prey != null) {
                Vec3 to = prey.position().subtract(at).multiply(1.0, 0.0, 1.0);
                if (to.lengthSqr() > 1.0) {
                    // höchstens ein Grad und ein halbes je Tick
                    Vec3 want = to.normalize();
                    double side = this.dir.x * want.z - this.dir.z * want.x;
                    double turn = Mth.clamp(Math.atan2(side, this.dir.dot(want)), -0.026, 0.026);
                    this.dir = new Vec3(this.dir.x * Math.cos(turn) - this.dir.z * Math.sin(turn), 0.0, this.dir.x * Math.sin(turn) + this.dir.z * Math.cos(turn));
                }
            }
            Vec3 next = at.add(this.dir.scale(this.speed));
            Vec3 c = this.boss.center();
            double limit = this.boss.court() - this.radius * 0.5;
            Vec3 out = next.subtract(c).multiply(1.0, 0.0, 1.0);
            if (out.length() > limit && out.dot(this.dir) > 0.0) {
                this.bounces++;
                Vec3 rim = this.boss.ground(next);
                if (this.bounces > 3 || this.ticks > 320) {
                    this.burst(world, level, rim);
                    return;
                }
                // vom Rand zurück, halb gespiegelt und halb auf ihr Opfer zu
                Vec3 n = out.normalize();
                Vec3 back = this.dir.subtract(n.scale(2.0 * this.dir.dot(n)));
                if (prey != null) {
                    Vec3 to = prey.position().subtract(at).multiply(1.0, 0.0, 1.0);
                    back = back.scale(0.5).add(to.lengthSqr() < 1.0e-3 ? Vec3.ZERO : to.normalize());
                }
                this.dir = back.lengthSqr() < 1.0e-4 ? n.scale(-1.0) : back.multiply(1.0, 0.0, 1.0).normalize();
                this.hit.clear();
                DivineFx.sound(level, rim, ModSounds.SCHROLLI_IMPACT.get(), 6.0f, 0.6f);
                DivineFx.flash(level, rim.add(n.scale(this.radius)).add(0.0, this.radius, 0.0), DivineFx.CYAN);
                DivineFx.sparks(level, rim.add(0.0, 2.0, 0.0), 70, 2.0, 0.4);
                quake(level, rim, 1.0f, 12, 50.0);
                ring(this.boss, level, rim, 0.8f, 26, 10.0f);
                return;
            }
            Vec3 g = this.boss.ground(next);
            double y = Mth.lerp(0.35, at.y, g.y + this.radius * 0.97);
            world.setPos(next.x, y, next.z);
            if (this.ticks % 2 == 0) {
                SchrolliAttacks.dust(this.boss, level, g, 1.4, 6);
                level.sendParticles(ParticleTypes.END_ROD, next.x, y, next.z, 4, this.radius * 0.5, this.radius * 0.5, this.radius * 0.5, 0.02);
            }
            if (this.ticks % 9 == 1) {
                DivineFx.sound(level, g, ModSounds.SCHROLLI_ROLL.get(), 4.5f, 1.0f);
                quake(level, g, 0.35f, 9, 30.0);
            }
            if (this.ticks % 6 == 0) {
                Vec3 p = g.subtract(this.dir.scale(2.0));
                DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, p.add(0.0, 0.05, 0.0), light(this.boss), 40, 0.8f).param(0.0f).end(p.add(this.dir.scale(5.0))).spawn();
            }
            this.hit.replaceAll((id, left) -> left - 1);
            this.hit.values().removeIf(left -> left <= 0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(next, next).inflate(this.radius + 0.5), this.boss::canStrike)) {
                Vec3 rel = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).subtract(next.x, y, next.z);
                if (rel.length() > this.radius + 0.35 || this.hit.containsKey(e.getUUID())) {
                    continue;
                }
                this.hit.put(e.getUUID(), 24);
                if (this.boss.strike(level, e, 22.0f, true)) {
                    Vec3 across = new Vec3(-this.dir.z, 0.0, this.dir.x);
                    double sign = rel.dot(across) < 0.0 ? -1.0 : 1.0;
                    e.push(across.x * sign * 1.3 + this.dir.x * 0.5, 0.65, across.z * sign * 1.3 + this.dir.z * 0.5);
                    e.needsSync = true;
                }
            }
        }

        /** Sie zerbirst: Licht, und Sicheln nach allen Seiten (springen!). */
        private void burst(CreatorWorkEntity world, ServerLevel level, Vec3 g) {
            Vec3 heart = world.position();
            DivineFx.sound(level, heart, ModSounds.SCHROLLI_SUPERNOVA.get(), 6.0f, 1.2f);
            for (int k = 0; k < 5; k++) {
                DivineFx.flash(level, heart.add((k % 3 - 1) * 2.0, (k - 2) * 1.5, (k % 2) * 2.0), k % 2 == 0 ? DivineFx.CYAN : DivineFx.WHITE);
            }
            DivineFx.sparks(level, heart, 260, this.radius * 0.7, 0.9);
            level.sendParticles(ParticleTypes.EXPLOSION, heart.x, heart.y, heart.z, 6, this.radius * 0.5, this.radius * 0.4, this.radius * 0.5, 0.0);
            impact(this.boss, level, g, this.radius + 2.5, 20.0f);
            double turn = level.getRandom().nextDouble() * 40.0;
            for (int k = 0; k < 9; k++) {
                Set<UUID> once = new HashSet<>();
                DivineFx.fx(level, SpellFxEntity.Kind.CRESCENT, g.add(0.0, 0.1, 0.0), light(this.boss), 44, 5.0f).param(0.8f).facing((float) (turn + k * 40.0))
                        .onTick(fx -> SchrolliAttacks.crescentHits(this.boss, level, fx, once, 10.0f)).spawn();
            }
            quake(level, g, 1.4f, 20, 60.0);
            world.fadeOut();
        }
    }

    // =====================================================================================

    /**
     * Sturm der Elemente: vier Gesten, vier Gewalten. Die Flut (durch die Lücken!), ein Ring aus Feuer, der sich schließt (hinaus, sobald die äußeren Säulen erloschen
     * sind), Eis, das in Strahlen aus dem Boden bricht, und Blitze, die jedem folgen (nicht stehen bleiben).
     */
    static void elements(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        if (target != null) {
            boss.hover(target, 14.0, 9.0);
            boss.face(target.position(), 8.0f);
        }
        if (t == 1) {
            boss.sayOnce(level, "elements");
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 3.5f, 0.7f);
        }
        if (target == null) {
            return;
        }
        if (t == FLOOD || t == FLOOD + 20 || boss.isTrueForm() && t == FLOOD + 40) {
            flood(boss, level, target, (t - FLOOD) / 20);
        }
        if (t == BLAZE) {
            boss.mark = boss.ground(target.position());
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 3.0f, 0.9f);
        }
        if (t >= BLAZE && t <= BLAZE + 28 && (t - BLAZE) % 7 == 0) {
            int k = (t - BLAZE) / 7;
            double radius = new double[] {13.5, 10.0, 6.6, 3.2, 0.0}[k];
            int many = new int[] {14, 11, 8, 4, 1}[k];
            for (int i = 0; i < many; i++) {
                Vec3 at = boss.ground(boss.mark.add(DivineFx.dir(i * 360.0 / many + k * 17.0).scale(radius)));
                burning(boss, level, at, k == 4 ? 3.0f : 1.9f, 18);
            }
        }
        if (t == ICE - 14) {
            boss.sweepBase = DivineFx.yaw(boss.position(), target.position());
            boss.aim = boss.ground(boss.position());
            int rays = boss.isTrueForm() ? 7 : 5;
            for (int i = 0; i < rays; i++) {
                double yaw = boss.sweepBase + (i - (rays - 1) / 2.0) * 19.0;
                DivineFx.fx(level, SpellFxEntity.Kind.BEAM, boss.aim.add(0.0, 0.15, 0.0), DivineFx.FROST, 16, 0.18f).end(boss.ground(boss.aim.add(DivineFx.dir(yaw).scale(34.0))).add(0.0, 0.15, 0.0))
                        .spawn();
            }
            boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 3.0f, 0.8f);
        }
        if (t >= ICE && t < ICE + 22 && (t - ICE) % 2 == 0) {
            freezing(boss, level, (t - ICE) / 2);
        }
        if (t >= STORM - 8 && t <= STORM + 32 && (t - STORM + 8) % 8 == 0) {
            for (LivingEntity e : victims(boss, level, target, 6)) {
                Vec3 at = boss.ground(e.position().add(e.getDeltaMovement().multiply(4.0, 0.0, 4.0)));
                bolt(boss, level, at);
            }
        }
    }

    /** Drei Flutwellen nebeneinander, dazwischen Lücken; jede Reihe ist gegen die vorige versetzt. */
    private static void flood(SchrolliEntity boss, ServerLevel level, LivingEntity target, int row) {
        double yaw = DivineFx.yaw(boss.position(), target.position()) + (row == 1 ? 70.0 : row == 2 ? -70.0 : 0.0);
        Vec3 f = DivineFx.dir(yaw);
        Vec3 side = new Vec3(-f.z, 0.0, f.x);
        float width = 17.0f;
        double step = width + 5.0;
        double shift = (level.getRandom().nextDouble() - 0.5) * step;
        for (int i = -2; i <= 2; i++) {
            Vec3 start = boss.ground(target.position().subtract(f.scale(21.0)).add(side.scale(i * step + shift)));
            Set<UUID> hit = new HashSet<>();
            SpellFxEntity.create(level, SpellFxEntity.Kind.WAVE, start, DragonType.WATER, 0x4FD0F0, 58, width).param(0.72f).facing((float) yaw).onTick(fx -> {
                Vec3 p = fx.position();
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(width * 0.5 + 1.0, 4.0, width * 0.5 + 1.0), boss::canStrike)) {
                    Vec3 rel = e.position().subtract(p);
                    if (Math.abs(rel.dot(side)) < width * 0.5 && Math.abs(rel.dot(f)) < 1.6 && rel.y < 4.6 && rel.y > -1.5) {
                        if (hit.add(e.getUUID())) {
                            boss.strike(level, e, 12.0f, true);
                        }
                        e.setDeltaMovement(f.x * 0.75, 0.32, f.z * 0.75);                   // sie reißt ihn mit
                        e.needsSync = true;
                    }
                }
            }).spawn();
        }
        boss.sound(level, ModSounds.SCHROLLI_FLOOD.get(), 6.0f, 1.0f);
    }

    /** Eine Feuersäule nach einem Warnkreis. */
    private static void burning(SchrolliEntity boss, ServerLevel level, Vec3 at, float radius, int fuse) {
        DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.06, 0.0), DivineFx.EMBER, fuse, radius).onExpire(fx -> {
            SpellFxEntity.create(level, SpellFxEntity.Kind.PILLAR, at, DragonType.FIRE, 0xFF7A20, 20, radius).param(11.0f).spawn();
            level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 1.0, at.z, 22, radius * 0.4, 1.8, radius * 0.4, 0.08);
            if (boss.pillarSoundTick != level.getGameTime()) {
                boss.pillarSoundTick = level.getGameTime();
                DivineFx.sound(level, at, ModSounds.SCHROLLI_PILLAR.get(), 3.0f, 0.75f);
            }
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 0.5, 9.0, radius + 0.5), boss::canStrike)) {
                if (DivineFx.flat(e.position(), at) <= radius + 0.3 && boss.strike(level, e, 13.0f, true)) {
                    e.igniteForSeconds(4.0f);
                    e.push(0.0, 0.5, 0.0);
                    e.needsSync = true;
                }
            }
        }).spawn();
    }

    /** Die nächste Reihe Eisspitzen auf jedem Strahl. */
    private static void freezing(SchrolliEntity boss, ServerLevel level, int k) {
        int rays = boss.isTrueForm() ? 7 : 5;
        double far = 3.0 + k * 3.0;
        for (int i = 0; i < rays; i++) {
            double yaw = boss.sweepBase + (i - (rays - 1) / 2.0) * 19.0;
            Vec3 at = boss.ground(boss.aim.add(DivineFx.dir(yaw).scale(far)));
            SpellFxEntity.create(level, SpellFxEntity.Kind.CRYSTAL, at, DragonType.ICE, 0x9FE8FF, 34, 1.9f + 0.09f * k).spawn();
            level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 1.0, at.z, 12, 0.6, 1.0, 0.6, 0.10);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(1.9, 3.2, 1.9), boss::canStrike)) {
                if (DivineFx.flat(e.position(), at) < 1.9 && !boss.hitCooldown.containsKey(e.getUUID())) {
                    boss.hitCooldown.put(e.getUUID(), 12);
                    if (boss.strike(level, e, 13.0f, true)) {
                        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 2));
                        e.setTicksFrozen(Math.max(e.getTicksFrozen(), 200));
                        e.push(0.0, 0.6, 0.0);
                        e.needsSync = true;
                    }
                }
            }
        }
        if (k % 2 == 0) {
            DivineFx.sound(level, boss.aim.add(DivineFx.dir(boss.sweepBase).scale(far)), ModSounds.SCHROLLI_FROST.get(), 4.0f, 0.9f + k * 0.02f);
        }
    }

    /** Ein Blitz aus heiterem Himmel auf einen Warnkreis. */
    private static void bolt(SchrolliEntity boss, ServerLevel level, Vec3 at) {
        float radius = 2.5f;
        DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.06, 0.0), 0xFFE860, 12, radius).onExpire(fx -> {
            Vec3 sky = at.add((level.getRandom().nextDouble() - 0.5) * 12.0, 34.0, (level.getRandom().nextDouble() - 0.5) * 12.0);
            SpellFxEntity.create(level, SpellFxEntity.Kind.ARC, sky, DragonType.LIGHTNING, 0xFFF0A0, 9, 0.5f).end(at).spawn();
            DivineFx.flash(level, at.add(0.0, 1.0, 0.0), 0xFFF0A0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.6, at.z, 30, 1.0, 0.6, 1.0, 0.6);
            DivineFx.sound(level, at, ModSounds.SCHROLLI_BOLT.get(), 4.0f, 0.9f + level.getRandom().nextFloat() * 0.2f);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 0.5, 6.0, radius + 0.5), boss::canStrike)) {
                if (DivineFx.flat(e.position(), at) <= radius + 0.3) {
                    boss.strike(level, e, 13.0f, true);
                }
            }
        }).spawn();
    }

    // =====================================================================================

    /**
     * Zeitumkehr: Ein Kreis zeigt jedem, wo er vor fünf Sekunden war. Dann reißt Schrolli die Hand zurück – und mit ihr die Zeit: Alle werden ihren eigenen Weg
     * zurückgezogen, und wo sie ankommen, bricht Licht aus dem Boden (sofort weiter!).
     */
    static void rewind(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        if (target != null) {
            boss.hover(target, 13.0, 8.0);
            boss.face(target.position(), 10.0f);
        }
        if (t == 1) {
            boss.sayOnce(level, "rewind");
            boss.sound(level, ModSounds.SCHROLLI_REWIND.get(), 6.0f, 1.0f);
        }
        if (t == 6) {
            for (LivingEntity e : victims(boss, level, target, 8)) {
                SchrolliEntity.Trace trace = boss.traces.get(e.getUUID());
                if (trace == null) {
                    continue;
                }
                UUID id = e.getUUID();
                DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, trace.back(BACK).add(0.0, 0.06, 0.0), DivineFx.CYAN, TURNED - 6, 2.6f).onTick(fx -> {
                    SchrolliEntity.Trace now = boss.traces.get(id);
                    if (now != null && boss.attackTick < TURN_BACK) {
                        Vec3 p = boss.ground(now.back(BACK));
                        fx.setPos(p.x, p.y + 0.06, p.z);
                        if (boss.attackTick % 4 == 0) {
                            level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y + 1.0, p.z, 8, 0.3, 0.6, 0.3, 0.05);
                        }
                    }
                }).spawn();
            }
        }
        if (t >= 10 && t < TURN_BACK && t % 9 == 0) {
            boss.sound(level, ModSounds.SCHROLLI_TICK.get(), 3.5f, 1.3f - t * 0.012f);
        }
        if (t == TURN_BACK) {
            boss.rewound.clear();
            for (LivingEntity e : victims(boss, level, target, 24)) {
                SchrolliEntity.Trace trace = boss.traces.get(e.getUUID());
                if (trace != null && e.getVehicle() == null) {
                    boss.rewound.put(e.getUUID(), trace.path(BACK, TURNED - TURN_BACK));
                    DivineFx.flash(level, e.position().add(0.0, 1.0, 0.0), DivineFx.CYAN);
                }
            }
            boss.sound(level, ModSounds.SCHROLLI_TIMESTOP.get(), 6.0f, 1.25f);
        }
        if (t > TURN_BACK && t <= TURNED) {
            int k = t - TURN_BACK - 1;
            boss.rewound.forEach((id, path) -> {
                if (!(level.getEntity(id) instanceof LivingEntity e) || !e.isAlive() || k >= path.size()) {
                    return;
                }
                Vec3 p = path.get(k);
                e.fallDistance = 0.0;
                if (t == TURNED) {
                    if (e.position().distanceToSqr(p) > 1.0) {
                        e.teleportTo(p.x, p.y, p.z);
                    }
                    e.setDeltaMovement(Vec3.ZERO);
                } else {
                    Vec3 v = p.subtract(e.position());
                    e.setDeltaMovement(v.length() > 4.0 ? v.normalize().scale(4.0) : v);
                }
                e.needsSync = true;
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY(0.5), e.getZ(), 10, 0.3, 0.6, 0.3, 0.1);
            });
        }
        if (t == TURNED) {
            boss.rewound.forEach((id, path) -> {
                if (path.isEmpty()) {
                    return;
                }
                Vec3 g = boss.ground(path.getLast());
                SchrolliAttacks.warnPillar(boss, level, g, 3.0f, 17, 17.0f, DivineFx.CYAN, 13.0f);
                if (boss.isTrueForm()) {
                    for (int i = 0; i < 6; i++) {
                        SchrolliAttacks.warnPillar(boss, level, boss.ground(g.add(DivineFx.dir(i * 60.0 + 12.0).scale(6.4))), 2.0f, 30, 13.0f, DivineFx.COSMIC, 11.0f);
                    }
                }
            });
            boss.rewound.clear();
            boss.sound(level, ModSounds.SCHROLLI_TIME_RESUME.get(), 5.0f, 1.0f);
        }
    }

    // =====================================================================================

    /** Ein Abbild: welches Wesen, und wie es zuschlägt. */
    private record Echo(String id, boolean dragon) {}

    /** Pyrrhon, Glaciara, Voltarion, Verdantis, Nyxar. */
    private static final List<Echo> DRAGONS = List.of(new Echo("kingdomsatwar:fire_dragon_boss", true), new Echo("kingdomsatwar:ice_dragon_boss", true),
            new Echo("kingdomsatwar:lightning_dragon_boss", true), new Echo("kingdomsatwar:nature_dragon_boss", true), new Echo("kingdomsatwar:shadow_dragon_boss", true));

    /**
     * Alte Bosse rufen: Er schreibt mit dem Speer in die Luft, stößt ihn nieder – und aus dem Licht treten, die schon gefallen sind: Der Zyklop hebt die Keule, der
     * Minotaurus stürmt, am Rand des Hofs reißt ein Drache das Maul auf. Jedes Abbild schlägt einmal zu und vergeht.
     */
    static void echoes(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        if (target != null) {
            boss.hover(target, 15.0, 10.0);
            boss.face(target.position(), 9.0f);
        }
        if (t == 1) {
            boss.sayOnce(level, "echoes");
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 3.5f, 0.8f);
        }
        if (t >= 8 && t < 30 && t % 2 == 0) {
            Vec3 tip = boss.scepterTip();
            level.sendParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 6, 0.15, 0.15, 0.15, 0.01);
            DivineFx.sparks(level, tip, 5, 0.2, 0.02);
        }
        if (t != CALL || target == null) {
            return;
        }
        boss.sound(level, ModSounds.SCHROLLI_ECHOES.get(), 6.0f, 1.0f);
        DivineFx.flash(level, boss.position().add(0.0, 2.0, 0.0), DivineFx.WHITE);
        List<LivingEntity> foes = victims(boss, level, target, 4);
        double turn = level.getRandom().nextDouble() * 360.0;
        int dragons = boss.isAlmighty() ? 3 : boss.isTrueForm() ? 2 : 1;
        List<Echo> pool = new ArrayList<>(DRAGONS);
        for (int i = 0; i < dragons; i++) {
            LivingEntity foe = foes.get(i % foes.size());
            dragon(boss, level, foe, pool.remove(level.getRandom().nextInt(pool.size())), turn + i * 360.0 / dragons, 10 + i * 16);
        }
        cyclops(boss, level, foes.getFirst(), turn + 150.0, 2);
        bull(boss, level, foes.getLast(), turn + 265.0, 12);
        if (boss.isTrueForm()) {
            bull(boss, level, foes.getFirst(), turn + 40.0, 34);
        }
    }

    private static CreatorWorkEntity image(SchrolliEntity boss, ServerLevel level, String id, Vec3 at, Vec3 look, int life) {
        CreatorWorkEntity echo = CreatorWorkEntity.create(level, boss, Kind.ECHO, at, 1.0f, life).what(id);
        echo.angles(0.0f, (float) DivineFx.yaw(at, look), 0.0f);
        DivineFx.sparks(level, at.add(0.0, 2.0, 0.0), 50, 1.5, 0.2);
        DivineFx.fx(level, SpellFxEntity.Kind.PILLAR, at, light(boss), 14, 2.2f).param(14.0f).spawn();
        return echo;
    }

    /** Der Zyklop: hebt die Keule und schlägt sie auf den Kreis. */
    private static void cyclops(SchrolliEntity boss, ServerLevel level, LivingEntity foe, double from, int wait) {
        Vec3 spot = SchrolliAttacks.inCourt(boss, boss.ground(foe.position().add(DivineFx.dir(from).scale(6.5))));
        int[] age = {-wait};
        Vec3[] mark = {spot};
        image(boss, level, "kingdomsatwar:cyclops", spot, foe.position(), 90).onTick(echo -> {
            int a = age[0]++;
            if (a == 0) {
                echo.angles(0.0f, (float) DivineFx.yaw(echo.position(), foe.position()), 0.0f);
                mark[0] = boss.ground(echo.position().add(DivineFx.dir(echo.angles().y()).scale(4.2)));
                echo.fingers(Fingers.GRIP);
                DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, mark[0].add(0.0, 0.06, 0.0), DivineFx.EMBER, 22, 4.6f).spawn();
                DivineFx.sound(level, echo.position(), ModSounds.CYCLOPS_ROAR.get(), 3.0f, 0.8f);
            }
            if (a == 18) {
                echo.fingers(Fingers.FIST);
            }
            if (a == 22) {
                impact(boss, level, mark[0], 4.6, 20.0f);
                ring(boss, level, mark[0], 0.7f, 22, 10.0f);
                quake(level, mark[0], 0.8f, 10, 34.0);
            }
            if (a == 40) {
                echo.fadeOut();
            }
        }).spawn();
    }

    /** Der Minotaurus: scharrt, dann stürmt er die Linie entlang. */
    private static void bull(SchrolliEntity boss, ServerLevel level, LivingEntity foe, double from, int wait) {
        Vec3 spot = SchrolliAttacks.inCourt(boss, boss.ground(foe.position().add(DivineFx.dir(from).scale(13.0))));
        int[] age = {-wait};
        Vec3[] way = {Vec3.ZERO};
        Set<UUID> hit = new HashSet<>();
        image(boss, level, "kingdomsatwar:minotaur", spot, foe.position(), 110).onTick(echo -> {
            int a = age[0]++;
            if (a == 0) {
                way[0] = foe.position().subtract(echo.position()).multiply(1.0, 0.0, 1.0);
                way[0] = way[0].lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 1.0) : way[0].normalize();
                echo.angles(0.0f, (float) DivineFx.yaw(echo.position(), echo.position().add(way[0])), 0.0f);
                DivineFx.fx(level, SpellFxEntity.Kind.BEAM, echo.position().add(0.0, 0.15, 0.0), DivineFx.EMBER, 16, 0.25f)
                        .end(boss.ground(echo.position().add(way[0].scale(27.0))).add(0.0, 0.15, 0.0)).spawn();
                DivineFx.sound(level, echo.position(), ModSounds.MINOTAUR_ROAR.get(), 3.0f, 0.85f);
            }
            if (a == 12) {
                echo.fingers(Fingers.FLAT);
            }
            if (a >= 16 && a < 36) {
                Vec3 p = boss.ground(echo.position().add(way[0].scale(1.35)));
                echo.setPos(p.x, p.y, p.z);
                SchrolliAttacks.dust(boss, level, p, 1.0, 5);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(2.2, 3.0, 2.2), boss::canStrike)) {
                    if (DivineFx.flat(e.position(), p) < 2.3 && hit.add(e.getUUID()) && boss.strike(level, e, 16.0f, true)) {
                        SchrolliEntity.knock(e, p.subtract(way[0]), 1.5, 0.6);
                    }
                }
                if (a % 4 == 0) {
                    DivineFx.sound(level, p, ModSounds.MINOTAUR.step().get(), 2.5f, 0.8f);
                }
            }
            if (a == 37) {
                echo.fadeOut();
            }
        }).spawn();
    }

    /** Ein Drache am Rand des Hofs: Er holt Luft, dann fährt sein Odem aus Licht über die Bahn – und schwenkt ein Stück. */
    private static void dragon(SchrolliEntity boss, ServerLevel level, LivingEntity foe, Echo which, double from, int wait) {
        double far = Math.min(30.0, boss.court() * 0.7);
        Vec3 spot = boss.ground(SchrolliAttacks.inCourt(boss, foe.position().add(DivineFx.dir(from).scale(far))));
        int[] age = {-wait};
        double[] yaw = {0.0, level.getRandom().nextBoolean() ? 1.0 : -1.0};
        Map<UUID, Integer> hit = new HashMap<>();
        image(boss, level, which.id(), spot, foe.position(), 190).onTick(echo -> {
            int a = age[0]++;
            if (a < 0) {
                echo.angles(0.0f, (float) DivineFx.yaw(echo.position(), foe.position()), 0.0f);
                return;
            }
            Vec3 mouth = echo.position().add(DivineFx.dir(echo.angles().y()).scale(8.5)).add(0.0, 6.2, 0.0);
            if (a == 0) {
                yaw[0] = DivineFx.yaw(echo.position(), foe.position());
                echo.angles(0.0f, (float) yaw[0], 0.0f);
                echo.fingers(Fingers.FLAT);
                Vec3 g = boss.ground(echo.position());
                DivineFx.fx(level, SpellFxEntity.Kind.BEAM, g.add(DivineFx.dir(yaw[0]).scale(8.0)).add(0.0, 0.2, 0.0), DivineFx.EMBER, 24, 0.32f)
                        .end(boss.ground(g.add(DivineFx.dir(yaw[0]).scale(46.0))).add(0.0, 0.2, 0.0)).spawn();
                DivineFx.sound(level, mouth, ModSounds.SCHROLLI_ECHO_ROAR.get(), 6.0f, 0.9f);
            }
            if (a > 4 && a < 24 && a % 2 == 0) {
                DivineFx.gather(level, mouth, 4.0, 6);
            }
            if (a >= 24 && a < 60) {
                // der Strahl senkt sich auf den Boden, läuft hinaus und schwenkt um zwanzig Grad
                double k = (a - 24) / 36.0;
                double at = yaw[0] + yaw[1] * 22.0 * Math.max(0.0, k - 0.25);
                Vec3 end = boss.ground(echo.position().add(DivineFx.dir(at).scale(Mth.lerp(Math.min(1.0, k * 4.0), 14.0, 46.0)))).add(0.0, 0.6, 0.0);
                if (a == 24) {
                    DivineFx.sound(level, mouth, ModSounds.SCHROLLI_BEAM.get(), 5.0f, 0.8f);
                }
                if ((a - 24) % 3 == 0) {
                    DivineFx.fx(level, SpellFxEntity.Kind.BEAM, mouth, light(boss), 5, 2.0f).end(end).spawn();
                }
                level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 8, 1.2, 0.4, 1.2, 0.12);
                hit.replaceAll((id, left) -> left - 1);
                hit.values().removeIf(left -> left <= 0);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, end).inflate(3.0), boss::canStrike)) {
                    Vec3 body = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                    if (!hit.containsKey(e.getUUID()) && DivineFx.distanceToSegment(body, mouth, end) < 2.1) {
                        hit.put(e.getUUID(), 10);
                        boss.strike(level, e, 9.0f, true);
                        e.push(0.0, 0.15, 0.0);
                        e.needsSync = true;
                    }
                }
            }
            if (a == 64) {
                echo.fadeOut();
            }
        }).spawn();
    }

    // =====================================================================================

    /**
     * Deine Waffe kopieren: Er streckt die Hand aus, und was du hältst, entsteht in seiner noch einmal – riesig und aus Licht. Dann ficht er damit, und zwar so, wie man
     * damit kämpft: Mit dem Bogen schießt er, mit der Axt spaltet er den Boden, mit dem Speer stößt er weiter.
     */
    static void copyWeapon(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        if (t == 1) {
            ItemStack own = target == null ? ItemStack.EMPTY : target.getMainHandItem();
            if (own.isEmpty()) {
                boss.begin(SchrolliEntity.Attack.STRIKE);                         // mit leeren Händen gibt es nichts zu holen
                return;
            }
            boss.copy(own.copyWithCount(1));
            boss.sayOnce(level, "copy");
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 2.5f, 1.2f);
        }
        double reach = 7.4 * boss.getScale();
        if (t > 5 && t < TAKE && target != null) {
            Vec3 from = target.position().add(0.0, 1.1, 0.0).add(target.getLookAngle().scale(0.5));
            Vec3 to = boss.position().add(0.0, 2.8 * boss.getScale(), 0.0).add(boss.forward().scale(1.8 * boss.getScale()));
            Vec3 p = from.lerp(to, (t - 5) / (double) (TAKE - 5));
            DivineFx.sparks(level, p, 8, 0.25, 0.02);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 4, 0.15, 0.15, 0.15, 0.01);
        }
        if (t == TAKE) {
            Vec3 at = boss.position().add(0.0, 2.6 * boss.getScale(), 0.0).add(boss.forward().scale(1.6 * boss.getScale()));
            boss.sound(level, ModSounds.SCHROLLI_BLADE.get(), 4.0f, 0.9f);
            DivineFx.flash(level, at, DivineFx.WHITE);
            DivineFx.sparks(level, at, 70, 0.8, 0.3);
        }
        CopyStyle style = CopyStyle.of(boss.copied());
        boolean shoots = style == CopyStyle.SHOOTS;
        if (t > TAKE && target != null) {
            double d = DivineFx.flat(boss.position(), target.position());
            double want = shoots ? 15.0 : reach * 0.55;
            boolean striking = false;
            for (int h : COPY_HITS) {
                striking |= t > h - 6 && t <= h;
            }
            if (t < COPY_SMASH - 6) {
                boss.walk(toward(boss, target.position()).scale(d > want ? striking ? 0.5 : 0.3 : shoots && d < 9.0 ? -0.25 : 0.0));
                boss.face(target.position(), striking ? 5.0f : 10.0f);
            } else {
                boss.walk(Vec3.ZERO);
            }
        } else {
            boss.walk(Vec3.ZERO);
            if (target != null) {
                boss.face(target.position(), 10.0f);
            }
        }
        float bonus = 11.0f + boss.copiedStrength();
        for (int i = 0; i < COPY_HITS.length; i++) {
            if (t == COPY_HITS[i] - 4) {
                boss.sound(level, ModSounds.SCHROLLI_SWING.get(), 2.6f, 0.95f);
            }
            if (t == COPY_HITS[i]) {
                style.swing(boss, level, target, i, reach, bonus);
            }
        }
        if (t == COPY_SMASH - 18 && target != null) {
            boss.mark = boss.ground(boss.position().add(boss.forward().scale(reach * 0.8)));
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, boss.mark.add(0.0, 0.06, 0.0), DivineFx.EMBER, 18, (float) (reach * 0.75)).spawn();
        }
        if (t == COPY_SMASH) {
            Vec3 m = boss.ground(boss.position().add(boss.forward().scale(reach * 0.8)));
            impact(boss, level, m, reach * 0.75, bonus + 12.0f);
            cracks(boss, level, m, 6, reach, boss.getYRot());
            ring(boss, level, m, 0.8f, 26, 11.0f);
            quake(level, m, 1.0f, 14, 40.0);
        }
        if (t == 132) {
            Vec3 at = boss.position().add(0.0, 2.4 * boss.getScale(), 0.0).add(boss.forward().scale(1.4 * boss.getScale()));
            DivineFx.sparks(level, at, 60, 0.9, 0.2);
            boss.copy(ItemStack.EMPTY);
        }
    }

    // =====================================================================================

    /**
     * Die Sonne verschlingen: Es wird stockfinster, nur seine Augen und was in seinen Händen leuchtet, sieht man noch. Viermal jagt er aus dem Dunkeln heran – erst hört
     * man ihn und sieht seine Augen aufgleißen, dann schießt er vorbei (zur Seite!). Am Ende speit er das Licht wieder aus.
     */
    static void sunEater(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        if (t == 1) {
            boss.sayOnce(level, "sun_eater");
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 4.0f, 0.4f);
        }
        if (t < DARK) {
            if (target != null) {
                boss.hover(target, 13.0, 10.0);
                boss.face(target.position(), 10.0f);
            }
            Vec3 hands = boss.position().add(0.0, boss.getBbHeight() * (t < 20 ? 1.25 : 1.0), 0.0);
            if (t > 10 && t % 2 == 0) {
                DivineFx.gather(level, hands, 9.0 - t * 0.12, 10);
            }
            return;
        }
        if (t == DARK) {
            boss.sound(level, ModSounds.SCHROLLI_DARK.get(), 7.0f, 1.0f);
        }
        if (target == null) {
            boss.setDeltaMovement(boss.getDeltaMovement().scale(0.8));
            return;
        }
        for (int h : HUNTS) {
            if (t == h - 18) {
                // er steht auf einmal woanders, meist in deinem Rücken
                double look = target.getYRot() + 180.0 + (level.getRandom().nextDouble() - 0.5) * 200.0;
                Vec3 spot = SchrolliAttacks.inCourt(boss, boss.ground(target.position().add(DivineFx.dir(look).scale(17.0))));
                boss.setPos(spot.x, spot.y + 1.6, spot.z);
                boss.setDeltaMovement(Vec3.ZERO);
                boss.face(target.position(), 360.0f);
            }
            if (t > h - 18 && t < h) {
                boss.setDeltaMovement(Vec3.ZERO);
                if (t < h - 4) {
                    boss.face(target.position(), 20.0f);
                }
            }
            if (t == h - 12) {
                boss.setFlag(SchrolliEntity.FLAG_GLARE, true);
                DivineFx.sound(level, boss.position().add(0.0, 4.0, 0.0), ModSounds.SCHROLLI_HUNT.get(), 3.5f, 1.0f);
            }
            if (t == h) {
                Vec3 f = toward(boss, target.position());
                boss.aim = boss.position();
                Vec3 end = boss.position().add(f.scale(36.0));
                Vec3 g = SchrolliAttacks.inCourt(boss, boss.ground(end));
                boss.mark = new Vec3(g.x, boss.aim.y, g.z);
                boss.struck.clear();
                boss.turnTo((float) DivineFx.yaw(boss.position(), boss.mark), 360.0f);
                DivineFx.sound(level, boss.position(), ModSounds.SCHROLLI_DASH.get(), 4.0f, 0.7f);
                DivineFx.sound(level, boss.position(), ModSounds.SCHROLLI_WINGS.get(), 3.5f, 0.7f);
            }
            if (t >= h && t < h + 10) {
                Vec3 before = boss.position();
                Vec3 p = boss.aim.lerp(boss.mark, (t - h + 1) / 10.0);
                boss.setPos(p.x, p.y, p.z);
                boss.setDeltaMovement(Vec3.ZERO);
                double width = 2.3 * boss.getScale();
                Vec3 a = before.add(0.0, 1.0, 0.0);
                Vec3 b = p.add(0.0, 1.0, 0.0);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(width + 1.0, 5.0, width + 1.0), boss::canStrike)) {
                    if (!boss.struck.contains(e.getUUID()) && DivineFx.distanceToSegment(e.position().add(0.0, 1.0, 0.0), a, b) < width) {
                        boss.struck.add(e.getUUID());
                        if (boss.strike(level, e, 20.0f, false)) {
                            SchrolliEntity.knock(e, before, 1.0, 0.45);
                        }
                    }
                }
                level.sendParticles(ModParticles.DIVINE_FEATHER.get(), p.x, p.y + 2.5, p.z, 4, 0.8, 0.8, 0.8, 0.05);
            }
            if (t == h + 10) {
                boss.setFlag(SchrolliEntity.FLAG_GLARE, false);
            }
        }
        if (t == LIGHT_AGAIN) {
            Vec3 g = boss.ground(boss.position());
            boss.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 5.0f, 1.3f);
            for (int k = 0; k < 4; k++) {
                DivineFx.flash(level, boss.position().add(0.0, 2.0 + k, 0.0), DivineFx.WHITE);
            }
            DivineFx.sparks(level, boss.position().add(0.0, 3.0, 0.0), 180, 2.5, 0.8);
            ring(boss, level, g, 1.0f, 34, 14.0f);
            quake(level, g, 1.0f, 14, 50.0);
        }
    }
}
