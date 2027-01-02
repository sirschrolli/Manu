package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was nur Schrolli der Ewige kann (seine vierte Gestalt, das Sternenwesen, seit 2.0): Er ruft die Weltenschlange quer über den Hof, lässt die Augen am Himmel herabstarren,
 * nimmt allem die Schwere und lässt Welten um sich kreisen.
 */
final class SchrolliStars {
    private static final Identifier WEIGHTLESS = KingdomsAtWar.id("schrolli_weightless");

    private SchrolliStars() {}

    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0.0, v.z);
    }

    /** Ein paar Lichtspeere aus seinen Schwingen auf jeden, den er sieht (höchstens drei). */
    private static void volley(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int count, float damage) {
        for (LivingEntity e : SchrolliWonders.victims(boss, level, target, 3)) {
            for (int i = 0; i < count; i++) {
                double a = Math.toRadians(-84.0 + 168.0 * (i + 0.5) / count);
                DivineShotEntity.spear(level, boss, boss.local(Math.sin(a) * 6.2, 5.6 + Math.cos(a) * 2.6, 1.2), e, 16 + i * 3, damage * boss.power(), 2.2);
            }
        }
        boss.sound(level, ModSounds.SCHROLLI_SPEAR.get(), 2.6f, 0.9f);
    }

    // ------------------------------------------------------------------ Die Schlange stößt zu

    /** Erst ruft er sie, dann taucht sie ab. */
    static final int CALL = 16;
    static final int SERPENT = CALL + CreatorVistaEntity.DIVE + 4;
    /** So dick (halb) ist ihr Leib, und so weit vor und hinter der Stelle, auf die sie zielt, streift er den Boden. */
    static final double WIDE = 6.4;
    static final double LOW = 33.0;

    /**
     * Die Schlange stößt zu: Auf seinen Ruf verschwindet die Weltenschlange unter dem Hof. Am Boden leuchtet die Bahn auf, Kreis um Kreis füllt sich – dann bricht sie über
     * den Rand, das Maul weit offen, streift den Boden und jagt auf der anderen Seite wieder hinaus. Wer in der Bahn steht, wird getroffen und davongeschleudert; solange ihr
     * Leib hindurchzieht, teilt er den Hof.
     */
    static void serpent(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        CreatorVistaEntity vista = boss.vista(level);
        Vec3 c = boss.center();
        if (target != null) {
            boss.hover(target, 18.0, 6.0);
            boss.face(target.position(), 8.0f);
        }
        if (t == 1) {
            boss.sayOnce(level, "serpent");
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 4.0f, 0.6f);
            DivineFx.sound(level, c.add(0.0, 30.0, 0.0), ModSounds.SCHROLLI_SERPENT.get(), 9.0f, 1.0f);
        }
        if (t == CALL) {
            Vec3 off = flat((target != null ? target.position() : c).subtract(c));
            if (off.length() > 44.0) {
                off = off.normalize().scale(44.0);
            }
            boss.mark = boss.ground(c.add(off));
            // quer zu dem Weg, den das Ziel gerade nimmt
            Vec3 run = target == null ? Vec3.ZERO : flat(target.getDeltaMovement());
            boss.sweep = run.lengthSqr() > 0.004 ? DivineFx.yaw(Vec3.ZERO, run) + 90.0 + (level.getRandom().nextDouble() - 0.5) * 50.0 : level.getRandom().nextDouble() * 360.0;
            vista.dive(boss.mark.subtract(vista.position()), (float) boss.sweep);
            lane(boss, level);
        }
        int since = t - CALL;
        if (since <= 0) {
            return;
        }
        double head = CreatorVistaEntity.diveHead(since);
        double before = CreatorVistaEntity.diveHead(since - 1);
        Vec3 d = DivineFx.dir(boss.sweep);
        if (before < -96.0 && head >= -96.0) {
            // sie bricht über den Rand
            Vec3 at = boss.mark.add(d.scale(-60.0)).add(0.0, 20.0, 0.0);
            DivineFx.sound(level, at, ModSounds.SCHROLLI_SERPENT.get(), 10.0f, 1.25f);
            SchrolliWonders.quake(level, boss.mark, 1.0f, 30, 90.0);
        }
        if (before < -LOW && head >= -LOW) {
            DivineFx.sound(level, boss.mark, ModSounds.SCHROLLI_COLLAPSE.get(), 9.0f, 0.8f);
            DivineFx.sound(level, boss.mark, ModSounds.SCHROLLI_IMPACT.get(), 7.0f, 0.5f);
        }
        double tail = head - CreatorVistaEntity.LINK * (CreatorVistaEntity.LINKS + 1);
        if (head > -LOW && tail < LOW) {
            touch(boss, level, vista, d, head, tail, t);
        }
        if (since == 84 || since == 108 || since == 132) {
            volley(boss, level, target, 5, 10.0f);
        }
    }

    /** Die Bahn: ein Kreis nach dem anderen füllt sich, bis das Maul da ist; dazu zwei Risse an den Rändern. */
    private static void lane(SchrolliEntity boss, ServerLevel level) {
        Vec3 d = DivineFx.dir(boss.sweep);
        Vec3 side = DivineFx.dir(boss.sweep + 90.0);
        for (double s = -LOW; s <= LOW + 0.1; s += LOW / 3.0) {
            Vec3 p = boss.mark.add(d.scale(s));
            if (DivineFx.flat(p, boss.center()) < boss.court()) {
                int life = (int) (CreatorVistaEntity.SINK + (s - CreatorVistaEntity.diveHead(CreatorVistaEntity.SINK)) / CreatorVistaEntity.DIVE_SPEED);
                DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, boss.ground(p).add(0.0, 0.07, 0.0), DivineFx.CYAN, life, (float) WIDE).spawn();
            }
        }
        for (int k = -1; k <= 1; k += 2) {
            Vec3 a = SchrolliAttacks.inCourt(boss, boss.mark.add(d.scale(-LOW - 8.0)).add(side.scale(WIDE * k)));
            Vec3 b = SchrolliAttacks.inCourt(boss, boss.mark.add(d.scale(LOW + 8.0)).add(side.scale(WIDE * k)));
            DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, boss.ground(a).add(0.0, 0.06, 0.0), DivineFx.COSMIC, 96, 1.2f).param(6.0f).end(boss.ground(b).add(0.0, 0.06, 0.0)).spawn();
        }
        boss.sound(level, ModSounds.SCHROLLI_GAZE.get(), 5.0f, 0.8f);
    }

    /** Solange sie den Boden streift: Wen ihr Maul erwischt, den schleudert es davon; wer an ihren Leib gerät, wird zur Seite gestoßen. */
    private static void touch(SchrolliEntity boss, ServerLevel level, CreatorVistaEntity vista, Vec3 d, double head, double tail, int t) {
        Vec3 o = vista.position();
        for (LivingEntity e : boss.enemies(level)) {
            Vec3 q = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
            double s = (q.x - boss.mark.x) * d.x + (q.z - boss.mark.z) * d.z;
            if (s > head + 5.0 || s < tail) {
                continue;
            }
            Vec3 body = o.add(vista.dive(s));
            if (q.distanceTo(body) > WIDE + 0.6) {
                continue;
            }
            Vec3 away = new Vec3(body.x, e.getY(), body.z);
            if (head - s < 18.0) {
                if (boss.struck.add(e.getUUID()) && boss.strike(level, e, 24.0f, true)) {
                    SchrolliEntity.knock(e, away, 1.9, 0.9);
                }
                boss.hitCooldown.put(e.getUUID(), 16);
            } else if (!boss.hitCooldown.containsKey(e.getUUID())) {
                boss.hitCooldown.put(e.getUUID(), 12);
                if (boss.strike(level, e, 9.0f, true)) {
                    SchrolliEntity.knock(e, away, 1.0, 0.35);
                }
            }
        }
        // wo sie aufliegt, stäubt es und bebt
        double low = Math.max(-LOW * 0.7, tail);
        double high = Math.min(LOW * 0.7, head);
        if (high > low && t % 2 == 0) {
            for (int k = 0; k < 4; k++) {
                Vec3 p = boss.mark.add(d.scale(Mth.lerp(level.getRandom().nextDouble(), low, high))).add(DivineFx.dir(boss.sweep + 90.0).scale((level.getRandom().nextBoolean() ? 1 : -1) * WIDE * 0.9));
                level.sendParticles(ParticleTypes.CLOUD, p.x, p.y + 0.4, p.z, 3, 0.8, 0.4, 0.8, 0.12);
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 0.6, p.z, 3, 0.8, 0.8, 0.8, 0.10);
            }
        }
        if (Math.abs(head) < LOW) {
            Vec3 p = boss.mark.add(d.scale(head));
            SchrolliWonders.quake(level, p, 1.5f, 8, 70.0);
            SchrolliAttacks.dust(boss, level, boss.ground(p), 5.0, 14);
            DivineFx.sparks(level, p.add(0.0, 1.5, 0.0), 40, 3.0, 0.5);
        } else if (t % 8 == 0) {
            SchrolliWonders.quake(level, boss.mark, 0.35f, 10, 60.0);
        }
    }

    // ------------------------------------------------------------------ Der Blick der Augen

    static final int STARE = 152;
    private static final int OPENS = 34;
    private static final int SHUTS = 138;
    private static final int[] RAYS = {DivineFx.CYAN, DivineFx.COSMIC, DivineFx.ROSE};

    /** Der Blick: Alle Augen am Himmel reißen auf; aus fünfen von ihnen fällt ein Strahl und jagt einem der Gegner nach – langsamer als ein Läufer, also in Bewegung bleiben. */
    static void stare(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        CreatorVistaEntity vista = boss.vista(level);
        Vec3 c = boss.center();
        if (target != null) {
            boss.hover(target, 20.0, 9.0);
            boss.face(target.position(), 6.0f);
        }
        if (t == 1) {
            boss.sayOnce(level, "stare");
            vista.stare(true);
            boss.setFlag(SchrolliEntity.FLAG_GLARE, true);
            DivineFx.sound(level, c.add(0.0, 40.0, 0.0), ModSounds.SCHROLLI_GAZE.get(), 9.0f, 0.9f);
        }
        List<LivingEntity> prey = SchrolliWonders.victims(boss, level, target, 5);
        CreatorVistaEntity.Eye[] eyes = CreatorVistaEntity.eyes(vista.form());
        if (t == OPENS) {
            boss.sound(level, ModSounds.SCHROLLI_BEAM.get(), 6.0f, 0.7f);
            for (int i = 0; i < 5; i++) {
                // jeder Strahl beginnt auf der Seite, auf der sein Auge steht
                Vec3 from = flat(eyes[i % eyes.length].direction()).normalize().scale(boss.court() * 0.62 - 9.0 * (i / eyes.length));
                Vec3 foot = boss.ground(c.add(from));
                boss.points.add(foot);
                boss.beams.add(DivineFx.fx(level, SpellFxEntity.Kind.BEAM, skyward(c, eyes[i % eyes.length], foot), RAYS[i % RAYS.length], SHUTS - OPENS + 4, 2.4f).end(foot).spawn());
            }
        }
        if (t > OPENS && t < SHUTS && boss.points.size() >= 5 && boss.beams.size() >= 5) {
            double speed = Math.min(0.25, 0.14 + (t - OPENS) * 0.005);
            for (int i = 0; i < 5; i++) {
                Vec3 foot = boss.points.get(i);
                if (!prey.isEmpty()) {
                    // erst kreisen sie ihn ein, dann zieht sich der Kreis zu
                    LivingEntity e = prey.get(i % prey.size());
                    double wide = 6.0 * Mth.clamp(1.0 - (t - OPENS) / 50.0, 0.0, 1.0);
                    Vec3 want = e.position().add(DivineFx.dir(i * 72.0 + t * 1.4).scale(wide));
                    Vec3 way = flat(want.subtract(foot));
                    double far = way.length();
                    if (far > 1.0e-3) {
                        foot = boss.ground(foot.add(way.scale(Math.min(1.0, speed * (far > 11.0 ? 2.8 : 1.0) / far))));
                    }
                }
                boss.points.set(i, foot);
                SpellFxEntity ray = boss.beams.get(i);
                Vec3 high = skyward(c, eyes[i % eyes.length], foot);
                ray.setPos(high.x, high.y, high.z);
                ray.moveEnd(foot.add(0.0, 0.1, 0.0));
                level.sendParticles(ParticleTypes.END_ROD, foot.x, foot.y + 0.3, foot.z, 3, 0.9, 0.2, 0.9, 0.06);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, foot.x, foot.y + 0.2, foot.z, 2, 0.8, 0.1, 0.8, 0.02);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(foot, foot).inflate(2.4, 3.0, 2.4), boss::canStrike)) {
                    if (DivineFx.flat(e.position(), foot) < 2.0 && !boss.hitCooldown.containsKey(e.getUUID())) {
                        boss.hitCooldown.put(e.getUUID(), 7);
                        boss.strike(level, e, 8.0f, true);
                    }
                }
            }
            if (t % 24 == 0) {
                boss.sound(level, ModSounds.SCHROLLI_BEAM.get(), 3.0f, 0.8f);
            }
        }
        if (t == SHUTS) {
            boss.setFlag(SchrolliEntity.FLAG_GLARE, false);
            vista.stare(false);
            boss.clearArtState();
        }
    }

    /** Woher ein Strahl kommt: vom Boden aus auf sein Auge zu, hoch über dem Hof. */
    private static Vec3 skyward(Vec3 c, CreatorVistaEntity.Eye eye, Vec3 foot) {
        Vec3 to = c.add(eye.direction().scale(CreatorVistaEntity.EYES_FAR)).subtract(foot);
        return foot.add(to.normalize().scale(104.0));
    }

    // ------------------------------------------------------------------ Schwerelos

    static final int DRIFT = 196;
    private static final int LIFTS = 22;
    /** Wann der Boden in Flammen steht, und wie lange vorher er aufleuchtet. */
    static final int[] BURNS = {66, 108, 150};
    private static final int BURN_WARN = 36;
    private static final int FALLS = 168;

    /**
     * Schwerelos: Er hebt die Arme, und nichts wiegt mehr etwas – ein Sprung trägt zehn Blöcke hoch. Dreimal leuchtet der ganze Boden auf und steht in Flammen: Wer dann schwebt,
     * bleibt heil. Zuletzt kehrt die Schwere zurück, schwerer als zuvor, und ein Ring rollt über den Hof.
     */
    static void weightless(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        Vec3 c = boss.ground(boss.center());
        boss.steer(boss.center().add(0.0, 9.0, 0.0), 0.05, 0.5);
        if (target != null) {
            boss.face(target.position(), 8.0f);
        }
        if (t == 1) {
            boss.sayOnce(level, "weightless");
            boss.sound(level, ModSounds.SCHROLLI_REWIND.get(), 6.0f, 0.6f);
        }
        if (t == LIFTS) {
            boss.sound(level, ModSounds.SCHROLLI_DARK.get(), 6.0f, 1.3f);
            DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.3, 0.0), DivineFx.CYAN, 40, 2.0f).param(1.6f).spawn();
        }
        if (t >= LIFTS && t < FALLS && t % 10 == LIFTS % 10) {
            for (LivingEntity e : boss.enemies(level)) {
                if (boss.floating.add(e.getUUID())) {
                    weigh(e, -0.91);
                    e.push(0.0, 0.42, 0.0);
                    e.needsSync = true;
                    if (e instanceof ServerPlayer player) {
                        player.sendOverlayMessage(Component.translatable("entity.kingdomsatwar.schrolli.weightless").withColor(0x9CE4FF));
                    }
                }
            }
        }
        if (t >= LIFTS && t < FALLS && t % 3 == 0) {
            // Staub und Sterne steigen vom Boden auf
            RandomSource r = level.getRandom();
            for (int k = 0; k < 6; k++) {
                double a = r.nextDouble() * Math.PI * 2.0;
                double far = Math.sqrt(r.nextDouble()) * 50.0;
                level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * far, c.y + 0.3, c.z + Math.sin(a) * far, 0, 0.0, 0.12 + r.nextDouble() * 0.1, 0.0, 1.0);
            }
        }
        for (int burn : BURNS) {
            if (t == burn - BURN_WARN) {
                for (int k = 1; k <= 3; k++) {
                    DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, c.add(0.0, 0.05 + 0.02 * k, 0.0), k == 2 ? DivineFx.ROSE : DivineFx.EMBER, BURN_WARN, (float) boss.court() * k / 3.0f).spawn();
                }
                boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 5.0f, 0.8f);
            }
            if (t == burn) {
                burn(boss, level, c);
            }
            if (t == burn - 16) {
                volley(boss, level, target, 4, 9.0f);
            }
        }
        if (t == FALLS) {
            boss.sound(level, ModSounds.SCHROLLI_COLLAPSE.get(), 7.0f, 0.6f);
            settle(boss, level, true);
        }
        if (t == FALLS + 10) {
            boss.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 7.0f, 0.55f);
            SchrolliWonders.quake(level, c, 1.2f, 16, 80.0);
            SchrolliWonders.ring(boss, level, c, 1.0f, 44, 12.0f);
        }
    }

    /** Der ganze Boden steht für einen Augenblick in Flammen. */
    private static void burn(SchrolliEntity boss, ServerLevel level, Vec3 c) {
        boss.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 6.0f, 1.2f);
        SchrolliWonders.quake(level, c, 0.9f, 12, 90.0);
        RandomSource r = level.getRandom();
        for (int k = 0; k < 26; k++) {
            double a = k * 2.399963;
            double far = Math.sqrt((k + 0.5) / 26.0) * (boss.court() - 4.0);
            Vec3 p = boss.ground(c.add(Math.cos(a) * far, 0.0, Math.sin(a) * far));
            DivineFx.fx(level, SpellFxEntity.Kind.PILLAR, p, k % 3 == 0 ? DivineFx.ROSE : DivineFx.EMBER, 18 + r.nextInt(8), 1.5f).param(4.0f + 3.0f * r.nextFloat()).spawn();
            level.sendParticles(ParticleTypes.FLAME, p.x, p.y + 0.3, p.z, 14, 3.4, 0.2, 3.4, 0.10);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.3, p.z, 8, 3.4, 0.2, 3.4, 0.08);
        }
        for (LivingEntity e : boss.enemies(level)) {
            if (e.getY() - boss.ground(e.position()).y < 1.3 && boss.strike(level, e, 16.0f, true)) {
                e.push(0.0, 0.5, 0.0);
                e.needsSync = true;
            }
        }
    }

    private static void weigh(LivingEntity e, double change) {
        AttributeInstance gravity = e.getAttribute(Attributes.GRAVITY);
        if (gravity != null) {
            gravity.removeModifier(WEIGHTLESS);
            if (change != 0.0) {
                gravity.addTransientModifier(new AttributeModifier(WEIGHTLESS, change, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** Alles wiegt wieder, was es wog; {@code hard}: Die Schwere reißt alle herab. Ohne Fallschaden. */
    static void settle(SchrolliEntity boss, ServerLevel level, boolean hard) {
        if (boss.floating.isEmpty()) {
            return;
        }
        for (UUID id : boss.floating) {
            LivingEntity e = level.getEntity(id) instanceof LivingEntity near ? near : level.getServer().getPlayerList().getPlayer(id);
            if (e == null) {
                continue;
            }
            weigh(e, 0.0);
            e.resetFallDistance();
            if (hard && !e.onGround()) {
                e.setDeltaMovement(e.getDeltaMovement().x * 0.4, -1.5, e.getDeltaMovement().z * 0.4);
                e.needsSync = true;
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 2, 0, false, false));
            }
        }
        boss.floating.clear();
    }

    // ------------------------------------------------------------------ Umlaufbahn

    static final int ORBIT = 206;
    private static final int BORN = 26;
    private static final int COLLAPSE = 172;
    private static final int BURST = 188;
    /** Die drei Bahnen: Abstand von der Mitte, wie viele Welten, wie groß, in welche Richtung. Dazwischen ist man sicher. */
    private static final double[][] RINGS = {{15.0, 2, 3.4, 1}, {31.0, 3, 4.4, -1}, {48.0, 4, 5.2, 1}};

    /**
     * Umlaufbahn: Auf drei Bahnen rollen Welten um die Mitte, erst langsam, dann immer schneller. Zwischen den Bahnen ist Platz – doch alle paar Augenblicke zieht er alle nach
     * innen, über die Bahnen hinweg. Zuletzt stürzen die Welten in der Mitte zusammen: nach außen!
     */
    static void orbit(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int t) {
        Vec3 c = boss.ground(boss.center());
        boss.steer(boss.center().add(0.0, t > COLLAPSE - 20 ? 22.0 : 11.0, 0.0), 0.06, 0.7);
        if (target != null) {
            boss.face(target.position(), 8.0f);
        }
        if (t == 1) {
            boss.sayOnce(level, "orbit");
            boss.sound(level, ModSounds.SCHROLLI_ROLL.get(), 6.0f, 0.7f);
            for (double[] ring : RINGS) {
                DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.1, 0.0), DivineFx.CYAN, BORN + 22, (float) ring[0]).param(0.0f).spawn();
            }
        }
        if (t == BORN) {
            int look = level.getRandom().nextInt(4);
            for (double[] ring : RINGS) {
                double start = level.getRandom().nextDouble() * Math.PI * 2.0;
                for (int k = 0; k < ring[1]; k++) {
                    planet(boss, level, c, ring, start + k * Math.PI * 2.0 / ring[1], 1 + look++ % 4);
                }
            }
            boss.sound(level, ModSounds.SCHROLLI_ECHOES.get(), 5.0f, 0.8f);
        }
        if (t > BORN + 20 && t < COLLAPSE - 20 && t % 38 == 0) {
            // ein Ruck nach innen
            boss.sound(level, ModSounds.SCHROLLI_REWIND.get(), 4.0f, 0.8f);
            DivineFx.fx(level, SpellFxEntity.Kind.VORTEX, c.add(0.0, 3.0, 0.0), DivineFx.COSMIC, 20, 4.0f).spawn();
            for (LivingEntity e : boss.enemies(level)) {
                Vec3 in = flat(c.subtract(e.position()));
                if (in.length() > 7.0) {
                    Vec3 pull = in.normalize().scale(0.95);
                    e.push(pull.x, 0.24, pull.z);
                    e.needsSync = true;
                }
            }
        }
        if (t == COLLAPSE - 26) {
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, c.add(0.0, 0.08, 0.0), DivineFx.EMBER, BURST - COLLAPSE + 26, 21.0f).spawn();
            boss.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 6.0f, 0.6f);
        }
        if (t == BURST) {
            boss.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 8.0f, 0.8f);
            Vec3 heart = c.add(0.0, 4.0, 0.0);
            DivineFx.flash(level, heart, DivineFx.WHITE);
            DivineFx.flash(level, heart.add(0.0, 3.0, 0.0), DivineFx.ROSE);
            DivineFx.sparks(level, heart, 320, 7.0, 0.9);
            SchrolliAttacks.dust(boss, level, c, 18.0, 46);
            SchrolliWonders.quake(level, c, 1.6f, 20, 90.0);
            for (LivingEntity e : boss.enemies(level)) {
                double d = DivineFx.flat(e.position(), c);
                if (d < 21.3 && Math.abs(e.getY() - c.y) < 12.0 && boss.strike(level, e, 28.0f * (float) (1.0 - 0.4 * d / 21.0), true)) {
                    SchrolliEntity.knock(e, c, 1.6, 0.8);
                }
            }
        }
    }

    /** Eine Welt auf ihrer Bahn. */
    private static void planet(SchrolliEntity boss, ServerLevel level, Vec3 c, double[] ring, double start, int look) {
        double[] angle = {start};
        int[] age = {0};
        float size = (float) ring[2];
        Set<UUID> hit = new HashSet<>();
        CreatorWorkEntity world = CreatorWorkEntity.create(level, boss, CreatorWorkEntity.Kind.PLANET, c.add(Math.cos(start) * ring[0], size, Math.sin(start) * ring[0]), 0.4f, BURST - BORN + 2);
        world.what(Integer.toString(look));
        world.onTick(w -> {
            int a = ++age[0];
            w.size(size * Mth.clamp(a / 18.0f, 0.05f, 1.0f));
            double speed = (0.34 + 0.56 * Mth.clamp((a - 16) / 110.0, 0.0, 1.0)) * ring[3] * Mth.clamp((a - 12) / 16.0, 0.0, 1.0);
            angle[0] += speed / ring[0];
            double k = Mth.clamp((a - (COLLAPSE - BORN)) / (double) (BURST - COLLAPSE), 0.0, 1.0);
            double far = ring[0] * (1.0 - k * k);
            w.setPos(c.x + Math.cos(angle[0]) * far, c.y + size + 5.0 * k, c.z + Math.sin(angle[0]) * far);
            if (a % 20 == 0) {
                hit.clear();
            }
            if (a % 3 == 0) {
                level.sendParticles(ParticleTypes.CLOUD, w.getX(), c.y + 0.3, w.getZ(), 2, size * 0.3, 0.1, size * 0.3, 0.04);
            }
            if (a < 18) {
                return;
            }
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(w.position(), w.position()).inflate(size + 1.5), boss::canStrike)) {
                if (e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).distanceTo(w.position()) < size + 0.7 && hit.add(e.getUUID()) && boss.strike(level, e, 15.0f, true)) {
                    SchrolliEntity.knock(e, w.position(), 1.25, 0.5);
                    DivineFx.sound(level, w.position(), ModSounds.SCHROLLI_LAND.get(), 3.0f, 1.0f);
                }
            }
        }).spawn();
        boss.works.add(world);
    }
}
