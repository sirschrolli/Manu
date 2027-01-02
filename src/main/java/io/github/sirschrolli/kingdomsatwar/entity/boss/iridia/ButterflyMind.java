package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadowPlan;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing;
import io.github.sirschrolli.kingdomsatwar.network.IridiaHexPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was der Falter denkt: Er umkreist seinen Gegner in Reichweite seiner Klinge und greift abwechselnd an.
 *
 * <ul>
 *     <li><b>Augen auf den Flügeln</b>: Die Flügel gehen auf, die vier Augen glühen. Wer hinsieht, den zieht es zu ihr – wegdrehen! Sieht niemand hin, ist sie danach erschöpft.</li>
 *     <li><b>Flügelsturm</b>: Ihre Schläge drängen alles fort, und Wirbel voller Blütenblätter jagen über den Platz. Hinter Helm, Münze, Ring und Eichel ist man sicher, und
 *     dort zerfallen auch die Wirbel.</li>
 *     <li><b>Einspinnen</b>: drei Schüsse Seide; wer festhängt, dem gilt der nächste Sturzflug.</li>
 *     <li><b>Falterschwarm</b>: Hunderte Falter sammeln sich um ihr Opfer, heben es hoch und lassen es fallen – wer rechtzeitig aus dem Kreis läuft, bleibt am Boden.</li>
 *     <li><b>Sturzflug</b>: aus der Höhe, die Sicheln voran; danach stecken sie fest.</li>
 *     <li><b>Sichelhiebe</b>, wenn er ihr zu nahe kommt.</li>
 * </ul>
 */
final class ButterflyMind {
    private static final float HEX_FULL = 1.0f;
    /** Ab hier zieht es ihn zu ihr. */
    private static final float HEX_PULL = 0.45f;
    /** So genau muss man hinsehen (Kosinus des Winkels), um verhext zu werden. */
    private static final double STARE = 0.80;

    private final IridiaEntity iridia;
    private final Map<UUID, Float> hexed = new HashMap<>();
    private IridiaAct last = IridiaAct.NONE;
    private int cooldown = 30;
    private double orbit;
    private int way = 1;
    private Vec3 speed = Vec3.ZERO;
    private Vec3 mark = Vec3.ZERO;
    private Vec3 dive = Vec3.ZERO;
    private boolean caught;
    private boolean early;
    private int swarms = 200;

    ButterflyMind(IridiaEntity iridia) {
        this.iridia = iridia;
    }

    /** Sie ist geschlüpft: zu früh (dann braucht sie eine Weile) oder mit aller Kraft. */
    void hatched(boolean early) {
        this.early = early;
        this.cooldown = early ? 30 : 4;
        this.last = early ? IridiaAct.NONE : IridiaAct.SILK;
        this.iridia.act(IridiaAct.HATCH);
    }

    void tick(ServerLevel level, @Nullable LivingEntity prey) {
        IridiaEntity i = this.iridia;
        IridiaAct act = i.act();
        int t = i.actTicks;
        if (i.tickCount % 2 == 0 && act != IridiaAct.EYES) {
            this.calm(level);
        }
        switch (act) {
            case HATCH -> this.hatch(level, prey, t);
            case NONE -> this.circle(level, prey);
            case EYES -> this.eyes(level, prey, t);
            case STORM -> this.storm(level, prey, t);
            case SILK -> this.silk(level, prey, t);
            case SWARM -> this.swarm(level, prey, t);
            case RISE -> this.rise(level, prey, t);
            case DIVE -> this.dive(level, t);
            case STUCK -> this.speed = Vec3.ZERO;
            case CLAWS -> this.claws(level, prey, t);
            case WEARY -> {
                this.hover(prey, 9.0, 1.0, 0.22);
                if (t % 12 == 0) {
                    Vec3 h = i.head();
                    level.sendParticles(ParticleTypes.WAX_OFF, h.x, h.y + 1.5, h.z, 6, 0.8, 0.3, 0.8, 0.5);
                }
            }
            default -> i.act(IridiaAct.NONE);
        }
        if (i.act() == act && act.ticks > 0 && i.actTicks >= act.ticks) {
            this.finished(level, prey, act);
        }
        if (i.furious() && --this.swarms <= 0 && prey != null) {
            this.swarms = 220;
            ChrysalisMind.flitters(level, i, 4);
        }
    }

    private void finished(ServerLevel level, @Nullable LivingEntity prey, IridiaAct act) {
        IridiaEntity i = this.iridia;
        this.cooldown = i.furious() ? 10 + i.getRandom().nextInt(12) : 24 + i.getRandom().nextInt(22);
        switch (act) {
            case HATCH -> i.act(this.early ? IridiaAct.WEARY : IridiaAct.STORM);
            case EYES -> i.act(this.caught ? IridiaAct.NONE : IridiaAct.WEARY);
            // (hängt er in der Seide, kommt sie von oben)
            case SILK -> i.act(prey != null && Webbing.bound(prey) ? IridiaAct.RISE : IridiaAct.NONE);
            case RISE -> this.plunge(prey);
            case DIVE -> i.act(IridiaAct.STUCK);
            case STUCK -> {
                i.act(IridiaAct.NONE);
                this.speed = new Vec3(0.0, 0.35, 0.0);
            }
            default -> i.act(IridiaAct.NONE);
        }
    }

    void hurt(ServerLevel level, float left) {
        IridiaEntity i = this.iridia;
        if (!i.furious() && left < IridiaEntity.FURY) {
            i.fury(true);
            i.voice(Iridia.BUTTERFLY_RAGE.get(), 4.0f, 1.0f);
            i.shake(level, 0.8f, 20, 60.0);
        }
    }

    /** Alles, was von ihr ausging, vergeht mit ihr. */
    void end(ServerLevel level) {
        this.calmAll(level);
        AABB around = this.iridia.getBoundingBox().inflate(100.0);
        level.getEntitiesOfClass(PetalWhirlEntity.class, around).forEach(PetalWhirlEntity::fade);
        level.getEntitiesOfClass(LiftSwarmEntity.class, around).forEach(LiftSwarmEntity::scatter);
    }

    // ------------------------------------------------------------------ Fliegen

    private double ground(double x, double z) {
        IridiaEntity i = this.iridia;
        if (i.lairPos() == null) {
            return i.getTarget() == null ? i.getY() - 2.0 : i.getTarget().getY();
        }
        Vec3 m = i.middle();
        return m.y + GiantMeadow.ground(x - m.x, z - m.z);
    }

    /** Gleitet mit eigener Trägheit auf {@code goal} zu. */
    private void glide(Vec3 goal, double fastest, double eager) {
        IridiaEntity i = this.iridia;
        Vec3 d = goal.subtract(i.position()).scale(eager);
        if (d.length() > fastest) {
            d = d.normalize().scale(fastest);
        }
        this.speed = this.speed.add(d.subtract(this.speed).scale(0.16));
        this.move(this.speed);
    }

    private void move(Vec3 v) {
        IridiaEntity i = this.iridia;
        Vec3 next = i.position().add(v);
        if (i.lairPos() != null) {
            Vec3 m = i.middle();
            double x = next.x - m.x;
            double z = next.z - m.z;
            double r = Math.sqrt(x * x + z * z);
            double most = GiantMeadow.RADIUS - 5.0;
            if (r > most) {
                next = new Vec3(m.x + x / r * most, next.y, m.z + z / r * most);
                this.way = -this.way;
            }
            GiantMeadowPlan.Thing thing = GiantMeadow.hit(next.x - m.x, next.z - m.z, 2.4);
            double low = this.ground(next.x, next.z) + 0.3;
            if (thing != null) {
                low = Math.max(low, m.y + Math.min(thing.height(), 16.0) - 3.0);              // (über Helm und Münze hinweg)
            }
            next = new Vec3(next.x, Mth.clamp(next.y, Math.min(low, i.getY() + 0.5), m.y + 24.0), next.z);
        }
        i.setPos(next.x, next.y, next.z);
    }

    private void look(Vec3 at, float most) {
        IridiaEntity i = this.iridia;
        float off = Mth.wrapDegrees(IridiaEntity.yawTo(i.position(), at) - i.getYRot());
        i.face(i.getYRot() + Mth.clamp(off * 0.35f, -most, most));
    }

    /** Hält sich in diesem Abstand von ihm und so hoch über dem Boden. */
    private void hover(@Nullable LivingEntity prey, double far, double high, double fastest) {
        IridiaEntity i = this.iridia;
        if (prey == null) {
            this.glide(new Vec3(i.getX(), this.ground(i.getX(), i.getZ()) + high, i.getZ()), fastest, 0.1);
            return;
        }
        Vec3 from = i.position().subtract(prey.position()).multiply(1.0, 0.0, 1.0);
        from = from.lengthSqr() < 0.01 ? i.ahead().scale(-1.0) : from.normalize();
        Vec3 goal = prey.position().add(from.scale(far));
        this.glide(new Vec3(goal.x, this.ground(goal.x, goal.z) + high, goal.z), fastest, 0.12);
        this.look(prey.position(), 7.0f);
    }

    private void circle(ServerLevel level, @Nullable LivingEntity prey) {
        IridiaEntity i = this.iridia;
        if (i.tickCount % 22 == 0) {
            i.voice(Iridia.FLAP.get(), 1.6f, 0.9f + i.getRandom().nextFloat() * 0.15f);
        }
        if (prey == null) {
            this.hover(null, 0.0, 4.0, 0.2);
            return;
        }
        if (i.getRandom().nextInt(140) == 0) {
            this.way = -this.way;
        }
        Vec3 from = i.position().subtract(prey.position());
        this.orbit = Mth.atan2(from.z, from.x) + this.way * 0.34;
        double far = 9.5 + 2.5 * Mth.sin(i.tickCount * 0.021f);
        double high = 2.6 + 1.1 * Mth.sin(i.tickCount * 0.047f);
        Vec3 goal = prey.position().add(Math.cos(this.orbit) * far, 0.0, Math.sin(this.orbit) * far);
        this.glide(new Vec3(goal.x, this.ground(goal.x, goal.z) + high, goal.z), i.furious() ? 0.50 : 0.40, 0.10);
        this.look(prey.position(), 8.0f);
        double near = from.horizontalDistance();
        if (near < 5.4 && this.last != IridiaAct.CLAWS && this.cooldown < 24) {
            this.start(IridiaAct.CLAWS);
            return;
        }
        if (--this.cooldown > 0) {
            return;
        }
        boolean held = Webbing.bound(prey);
        float[] weight = {held ? 0.0f : 3.0f, 3.0f, held ? 0.0f : 2.6f, held ? 1.0f : 2.8f, held ? 9.0f : 2.4f, near < 7.5 ? 4.0f : 0.0f};
        IridiaAct[] acts = {IridiaAct.EYES, IridiaAct.STORM, IridiaAct.SILK, IridiaAct.SWARM, IridiaAct.RISE, IridiaAct.CLAWS};
        float sum = 0.0f;
        for (int k = 0; k < acts.length; k++) {
            weight[k] *= acts[k] == this.last ? 0.0f : 1.0f;
            sum += weight[k];
        }
        float r = i.getRandom().nextFloat() * sum;
        for (int k = 0; k < acts.length; k++) {
            r -= weight[k];
            if (weight[k] > 0.0f && r <= 0.0f) {
                this.start(acts[k]);
                return;
            }
        }
    }

    private void start(IridiaAct act) {
        this.last = act;
        this.caught = false;
        this.iridia.act(act);
    }

    private void hatch(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        if (prey != null) {
            this.look(prey.position(), 3.0f);
        }
        this.speed = Vec3.ZERO;
        if (t == IridiaAct.HATCH.at("auf") - 2) {
            i.voice(Iridia.UNFOLD.get(), 4.0f, 1.0f);
            i.shake(level, 0.6f, 16, 60.0);
        }
        if (t > IridiaAct.HATCH.at("auf") && t % 2 == 0) {
            level.sendParticles(i.petal(), i.getX(), i.getY() + 4.0, i.getZ(), 8, 5.0, 3.0, 5.0, 0.1);
        }
    }

    // ------------------------------------------------------------------ Augen auf den Flügeln

    private void eyes(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        int open = IridiaAct.EYES.at("offen");
        int shut = IridiaAct.EYES.at("zu");
        this.hover(prey, 11.0, 2.2, 0.25);
        if (t == 3) {
            i.voice(Iridia.EYES_WARN.get(), 3.0f, 1.0f);
        }
        if (t == open - 2) {
            i.voice(Iridia.EYES.get(), 3.6f, 1.0f);
        }
        if (t < open || t >= shut) {
            this.calm(level);
            return;
        }
        Vec3 eye = i.position().add(0.0, IridiaEntity.FLOATS + 1.0, 0.0);
        for (ServerPlayer player : level.players()) {
            if (!IridiaEntity.fair(player) || player.distanceToSqr(i) > 46.0 * 46.0) {
                continue;
            }
            Vec3 to = eye.subtract(player.getEyePosition());
            double away = to.length();
            boolean stares = player.getViewVector(1.0f).dot(to.scale(1.0 / Math.max(0.1, away))) > STARE && !i.covered(player, eye);
            float hex = Mth.clamp(this.hexed.getOrDefault(player.getUUID(), 0.0f) + (stares ? 0.085f : -0.15f), 0.0f, HEX_FULL);
            this.hex(player, hex);
            if (hex < HEX_PULL) {
                continue;
            }
            this.caught = true;
            Vec3 pull = to.multiply(1.0, 0.0, 1.0);
            double far = pull.length();
            if (far > 3.4) {
                pull = pull.normalize().scale(0.16 + 0.16 * hex);
                player.setDeltaMovement(pull.x, player.getDeltaMovement().y, pull.z);
                player.needsSync = true;
            }
            if (far < 4.6) {                                                                    // die Umarmung
                this.hex(player, 0.0f);
                this.last = IridiaAct.CLAWS;
                i.act(IridiaAct.CLAWS);
                i.strike(level, player, 15.0f, i.position(), 0.2, 0.1);
                return;
            }
        }
    }

    private void hex(ServerPlayer player, float hex) {
        float was = this.hexed.getOrDefault(player.getUUID(), 0.0f);
        if (hex <= 0.0f) {
            this.hexed.remove(player.getUUID());
        } else {
            this.hexed.put(player.getUUID(), hex);
        }
        if (was != hex) {
            ModNetwork.send(player, new IridiaHexPayload(this.iridia.getId(), hex));
        }
    }

    /** Der Bann lässt nach. */
    private void calm(ServerLevel level) {
        for (UUID id : this.hexed.keySet().toArray(UUID[]::new)) {
            if (level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer player) {
                this.hex(player, this.hexed.get(id) - 0.14f);
            } else {
                this.hexed.remove(id);
            }
        }
    }

    private void calmAll(ServerLevel level) {
        for (UUID id : this.hexed.keySet().toArray(UUID[]::new)) {
            if (level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer player) {
                this.hex(player, 0.0f);
            }
        }
        this.hexed.clear();
    }

    // ------------------------------------------------------------------ Flügelsturm

    private void storm(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        int go = IridiaAct.STORM.at("los");
        int stop = IridiaAct.STORM.at("ende");
        this.hover(prey, 12.5, 2.6, 0.2);
        if (t == 3) {
            i.voice(Iridia.STORM_WARN.get(), 3.0f, 1.0f);
        }
        if (t == go) {
            i.voice(Iridia.STORM.get(), 4.0f, 1.0f);
            int count = i.furious() ? 3 : 2;
            for (int k = 0; k < count; k++) {
                float a = i.getYRot() + (k - (count - 1) * 0.5f) * 64.0f;
                Vec3 at = i.position().add(Vec3.directionFromRotation(0.0f, a).scale(5.0));
                PetalWhirlEntity.release(level, i, new Vec3(at.x, this.ground(at.x, at.z), at.z), prey);
            }
        }
        if (t < go || t >= stop) {
            return;
        }
        Vec3 f = i.ahead();
        Vec3 from = i.position().add(0.0, IridiaEntity.FLOATS, 0.0);
        if (t % 2 == 0) {
            for (int k = 0; k < 3; k++) {
                Vec3 p = from.add(f.scale(2.0)).add((i.getRandom().nextDouble() - 0.5) * 9.0, (i.getRandom().nextDouble() - 0.5) * 5.0, (i.getRandom().nextDouble() - 0.5) * 9.0);
                level.sendParticles(i.petal(), p.x, p.y, p.z, 0, f.x, 0.06, f.z, 1.3);
            }
        }
        if ((t - go) % 9 != 0) {
            return;
        }
        i.voice(Iridia.GUST.get(), 2.6f, 0.9f + i.getRandom().nextFloat() * 0.2f);
        for (ServerPlayer player : level.players()) {
            Vec3 d = player.position().subtract(i.position());
            double away = d.horizontalDistance();
            if (!IridiaEntity.fair(player) || away > 34.0 || away < 0.5) {
                continue;
            }
            Vec3 to = d.multiply(1.0, 0.0, 1.0).normalize();
            if (to.dot(f) < 0.35 || i.covered(player, from)) {
                continue;
            }
            double push = 0.62 * (1.0 - away / 52.0);
            player.setDeltaMovement(player.getDeltaMovement().multiply(0.5, 1.0, 0.5).add(to.x * push, 0.10, to.z * push));
            player.needsSync = true;
            if ((t - go) % 18 == 0) {
                player.hurtServer(level, i.damageSources().mobAttack(i), 2.5f);
            }
        }
    }

    // ------------------------------------------------------------------ Seide, Schwarm

    private void silk(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        this.hover(prey, 11.0, 2.6, 0.25);
        if (t == 2) {
            i.voice(Iridia.SPIT_WARN.get(), 2.6f, 1.2f);
        }
        if (prey != null && (t == IridiaAct.SILK.at("eins") || t == IridiaAct.SILK.at("zwei") || t == IridiaAct.SILK.at("drei"))) {
            CaterpillarMind.silk(level, i, prey, i.position().add(0.0, IridiaEntity.FLOATS - 2.1, 0.0).add(i.ahead().scale(2.4)), 1.35);
        }
    }

    private void swarm(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        this.hover(prey, 12.0, 3.6, 0.25);
        if (t == 3) {
            i.voice(Iridia.SWARM_CALL.get(), 3.4f, 1.0f);
        }
        if (t == IridiaAct.SWARM.at("los") && prey != null) {
            LiftSwarmEntity.gather(level, i, prey);
        }
    }

    // ------------------------------------------------------------------ Sturzflug

    private void rise(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        if (t == 2) {
            i.voice(Iridia.DIVE_WARN.get(), 3.6f, 1.0f);
        }
        if (prey == null) {
            this.hover(null, 0.0, 10.0, 0.5);
            return;
        }
        Vec3 from = i.position().subtract(prey.position()).multiply(1.0, 0.0, 1.0);
        from = from.lengthSqr() < 0.01 ? i.ahead().scale(-1.0) : from.normalize();
        Vec3 goal = prey.position().add(from.scale(9.0));
        this.glide(new Vec3(goal.x, this.ground(goal.x, goal.z) + 17.0, goal.z), 0.95, 0.2);
        this.look(prey.position(), 12.0f);
        this.mark = prey.position();
        if (t > 8 && t % 3 == 0) {                                                             // ihr Schatten zieht sich zusammen
            double r = 4.8 - 2.6 * t / IridiaAct.RISE.ticks;
            for (int k = 0; k < 14; k++) {
                double a = Math.PI * 2.0 * k / 14;
                double x = this.mark.x + Math.cos(a) * r;
                double z = this.mark.z + Math.sin(a) * r;
                level.sendParticles(ParticleTypes.WITCH, x, this.ground(x, z) + 0.15, z, 1, 0.05, 0.02, 0.05, 0.0);
            }
        }
    }

    private void plunge(@Nullable LivingEntity prey) {
        IridiaEntity i = this.iridia;
        if (prey == null) {
            i.act(IridiaAct.NONE);
            return;
        }
        Vec3 run = prey instanceof ServerPlayer player ? player.getKnownMovement() : prey.getDeltaMovement();
        Vec3 at = prey.position().add(run.multiply(1.0, 0.0, 1.0).scale(5.0));
        this.mark = new Vec3(at.x, this.ground(at.x, at.z), at.z);
        this.dive = this.mark.add(0.0, -1.1, 0.0).subtract(i.position()).normalize();
        i.face(IridiaEntity.yawTo(i.position(), this.mark));
        i.act(IridiaAct.DIVE);
        i.voice(Iridia.DIVE.get(), 4.0f, 1.0f);
    }

    private void dive(ServerLevel level, int t) {
        IridiaEntity i = this.iridia;
        double v = Math.min(1.7, 0.5 + t * 0.14);
        Vec3 next = i.position().add(this.dive.scale(v));
        double low = this.ground(next.x, next.z) - 1.1;                                          // (die Sicheln bohren sich in den Boden)
        if (next.y > low && t < IridiaAct.DIVE.ticks - 1) {
            i.setPos(next.x, next.y, next.z);
            return;
        }
        i.setPos(next.x, low, next.z);
        this.speed = Vec3.ZERO;
        i.voice(Iridia.IMPACT.get(), 3.6f, 1.0f);
        i.shake(level, 1.0f, 14, 40.0);
        Vec3 at = new Vec3(next.x, low, next.z).add(i.ahead().scale(1.6));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), at.x, at.y + 0.3, at.z, 110, 2.4, 0.4, 2.4, 0.3);
        level.sendParticles(i.petal(), at.x, at.y + 1.0, at.z, 30, 3.0, 0.6, 3.0, 0.2);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(4.8, 3.0, 4.8), IridiaEntity::fair)) {
            double d = victim.position().subtract(at).horizontalDistance();
            if (d < 4.8 && !(victim instanceof GlassFlitterEntity)) {
                Webbing.free(victim);
                i.strike(level, victim, d < 2.6 ? 21.0f : 12.0f, at, 1.1, 0.5);
            }
        }
        i.act(IridiaAct.STUCK);
    }

    // ------------------------------------------------------------------ Sichelhiebe

    private void claws(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        this.hover(prey, 3.6, 0.0, 0.42);
        if (t == 2) {
            i.voice(Iridia.CLAW_WARN.get(), 2.2f, 1.0f);
        }
        if (t != IridiaAct.CLAWS.at("links") && t != IridiaAct.CLAWS.at("rechts")) {
            return;
        }
        i.voice(Iridia.CLAW.get(), 2.6f, t == IridiaAct.CLAWS.at("links") ? 0.95f : 1.05f);
        Vec3 f = i.ahead();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, i.getBoundingBox().inflate(4.0, 1.5, 4.0), IridiaEntity::fair)) {
            Vec3 d = victim.position().subtract(i.position()).multiply(1.0, 0.0, 1.0);
            if (!(victim instanceof GlassFlitterEntity) && d.length() < 6.2 && (d.lengthSqr() < 1.0 || d.normalize().dot(f) > 0.25)) {
                i.strike(level, victim, 12.0f, i.position(), 0.45, 0.22);
            }
        }
    }
}
