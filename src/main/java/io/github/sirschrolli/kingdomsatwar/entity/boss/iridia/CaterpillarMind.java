package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadowPlan;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebShot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was die Raupe denkt: Sie kriecht auf ihren Gegner zu (um alles Harte herum), schnappt nach ihm, wenn er vor ihr steht, spuckt aus der Ferne Seide, wehrt sich mit ihren Dornen,
 * wenn er ihr in die Seite fällt – und rollt sich zum Rad, wenn ihr der Weg zu weit ist. Rollt sie gegen etwas Hartes, liegt sie eine Weile auf dem Rücken.
 */
final class CaterpillarMind {
    private static final double CRAWL = 0.175;
    private static final double HURRY = 0.34;
    private static final float TURN = 3.2f;
    /** So dick ist sie (Halbmesser), wenn sie an etwas vorbei muss. */
    private static final double THICK = 2.6;
    private static final float[] DETOURS = {0.0f, 28.0f, -28.0f, 56.0f, -56.0f, 88.0f, -88.0f, 125.0f, -125.0f};

    private final IridiaEntity iridia;
    private final Map<UUID, Integer> rolledOver = new HashMap<>();
    private IridiaAct last = IridiaAct.NONE;
    private int cooldown = 30;
    private double rollSpeed;
    private int rollTicks;
    private int bounces;
    private int touch;

    CaterpillarMind(IridiaEntity iridia) {
        this.iridia = iridia;
    }

    void tick(ServerLevel level, @Nullable LivingEntity prey) {
        IridiaEntity i = this.iridia;
        IridiaAct act = i.act();
        int t = i.actTicks;
        switch (act) {
            case ENTER -> this.enter(level, t);
            case THREATEN -> {
                if (t == 2) {
                    i.showBar(true);
                    i.voice(Iridia.HISS.get(), 4.0f, 1.0f);
                }
                if (t == 15) {
                    i.shake(level, 0.5f, 18, 60.0);
                }
                if (prey != null) {
                    this.turn(prey.position(), 2.0f);
                }
                this.settle();
            }
            case NONE -> this.hunt(level, prey);
            case BITE -> this.bite(level, prey, t);
            case SPIT -> this.spit(level, prey, t);
            case BRISTLES -> this.bristles(level, prey, t);
            case CURL -> {
                if (prey != null) {
                    this.turn(prey.position(), 5.0f);
                }
                this.settle();
                if (t >= act.ticks) {
                    this.rollSpeed = 0.25;
                    this.rollTicks = 0;
                    this.bounces = 0;
                    this.rolledOver.clear();
                    i.act(IridiaAct.ROLL);
                    return;
                }
            }
            case ROLL -> this.roll(level, prey);
            case DAZED -> {
                this.settle();
                if (t % 14 == 0) {
                    Vec3 h = i.head();
                    level.sendParticles(ParticleTypes.WAX_OFF, h.x, h.y + 1.4, h.z, 7, 1.0, 0.3, 1.0, 0.6);
                }
                if (t == 4) {
                    i.voice(Iridia.DAZED.get(), 2.6f, 1.0f);
                }
            }
            case UNCURL -> this.settle();
            case LEAVE -> this.toHook(level, t);
            case SPIN -> this.spin(level, t);
            default -> i.act(IridiaAct.NONE);
        }
        if (i.act() == act && act.ticks > 0 && i.actTicks >= act.ticks && act != IridiaAct.SPIN) {
            this.cooldown = act == IridiaAct.DAZED || act == IridiaAct.THREATEN ? 16 : 26 + i.getRandom().nextInt(18);
            i.act(IridiaAct.NONE);
        }
        this.contact(level);
    }

    // ------------------------------------------------------------------ Kriechen

    private void enter(ServerLevel level, int t) {
        IridiaEntity i = this.iridia;
        if (t == 1) {
            i.showBar(false);
        }
        if (t % 5 == 0 && t < 70) {                                                      // das Gras teilt sich
            Vec3 h = i.head();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()), h.x, h.y, h.z, 26, 2.2, 1.6, 2.2, 0.15);
            i.soundAt(level, h, Iridia.CRAWL.get(), 2.6f, 0.8f + i.getRandom().nextFloat() * 0.2f);
        }
        Vec3 goal = i.middle().add(0.0, 0.0, -8.0);
        this.crawl(goal, HURRY);
        if (i.position().subtract(goal).horizontalDistance() < 4.0 || t > 240) {
            i.act(IridiaAct.THREATEN);
        }
    }

    private void hunt(ServerLevel level, @Nullable LivingEntity prey) {
        IridiaEntity i = this.iridia;
        if (prey == null) {
            this.settle();
            return;
        }
        Vec3 to = prey.position();
        Vec3 head = i.head();
        double near = head.subtract(to).horizontalDistance();
        // (steht er ihr in der Seite, kriecht sie weiter, damit sie sich herumdrehen kann)
        float off = Math.abs(Mth.wrapDegrees(IridiaEntity.yawTo(i.position(), to) - i.getYRot()));
        this.crawl(to, near < 3.0 && off < 30.0f ? 0.03 : CRAWL);
        if (i.tickCount % 13 == 0) {
            i.soundAt(level, i.position(), Iridia.CRAWL.get(), 1.3f, 0.85f + i.getRandom().nextFloat() * 0.3f);
        }
        if (--this.cooldown > 0) {
            return;
        }
        double side = 99.0;
        for (int k = 2; k < CaterpillarBody.SEGMENTS; k++) {
            side = Math.min(side, i.body.foot(k).subtract(to).horizontalDistance());
        }
        boolean held = Webbing.bound(prey);
        float bite = near < 7.5 && off < 42.0f ? held ? 9.0f : 5.0f : 0.0f;
        float spit = near > 6.0 && off < 50.0f && !held ? 3.0f : 0.0f;
        float bristles = side < 7.0 ? 4.0f : side < 15.0 ? 1.6f : 0.0f;
        float roll = near > 9.0 && !held ? near > 18.0 ? 5.0f : 2.6f : 0.0f;
        IridiaAct next = this.pick(new IridiaAct[] {IridiaAct.BITE, IridiaAct.SPIT, IridiaAct.BRISTLES, IridiaAct.CURL}, bite, spit, bristles, roll);
        if (next != IridiaAct.NONE) {
            this.last = next;
            i.act(next);
        }
    }

    /** Wählt nach Gewicht; was sie eben erst tat, nur selten noch einmal. */
    private IridiaAct pick(IridiaAct[] acts, float... weights) {
        float sum = 0.0f;
        for (int k = 0; k < acts.length; k++) {
            if (acts[k] == this.last) {
                weights[k] *= 0.3f;
            }
            sum += weights[k];
        }
        float r = this.iridia.getRandom().nextFloat() * sum;
        for (int k = 0; k < acts.length; k++) {
            r -= weights[k];
            if (weights[k] > 0.0f && r <= 0.0f) {
                return acts[k];
            }
        }
        return IridiaAct.NONE;
    }

    /** Dreht sich höchstens so weit; gibt zurück, wie weit sie noch vorbeischaut. */
    private float turn(Vec3 to, float most) {
        IridiaEntity i = this.iridia;
        float off = Mth.wrapDegrees(IridiaEntity.yawTo(i.position(), to) - i.getYRot());
        i.face(i.getYRot() + Mth.clamp(off, -most, most));
        return off;
    }

    /** Kriecht auf {@code goal} zu, um alles Harte herum. */
    private void crawl(Vec3 goal, double speed) {
        IridiaEntity i = this.iridia;
        Vec3 at = i.position();
        Vec3 middle = i.middle();
        float want = IridiaEntity.yawTo(at, goal);
        for (float detour : DETOURS) {
            if (this.free(at, want + detour, middle)) {
                want += detour;
                break;
            }
        }
        float off = Mth.wrapDegrees(want - i.getYRot());
        i.face(i.getYRot() + Mth.clamp(off, -TURN, TURN));
        double v = speed * Math.max(0.35, 1.0 - Math.abs(off) / 110.0);
        this.step(i.ahead().scale(v));
    }

    private boolean free(Vec3 at, float yaw, Vec3 middle) {
        Vec3 d = Vec3.directionFromRotation(0.0f, yaw);
        for (double far = 3.0; far <= 10.0; far += 3.5) {
            double x = at.x + d.x * far - middle.x;
            double z = at.z + d.z * far - middle.z;
            if (x * x + z * z > Mth.square(GiantMeadow.RADIUS + 1.0) || GiantMeadow.hit(x, z, THICK) != null) {
                return false;
            }
        }
        return true;
    }

    private void step(Vec3 way) {
        IridiaEntity i = this.iridia;
        i.setPos(i.getX() + way.x, this.floor(), i.getZ() + way.z);
    }

    /** Sie bleibt, wo sie ist (und auf dem Boden). */
    private void settle() {
        this.iridia.setPos(this.iridia.getX(), this.floor(), this.iridia.getZ());
    }

    private double floor() {
        return this.iridia.lairPos() == null ? this.iridia.getY() : this.iridia.middle().y + this.iridia.body.lift(CaterpillarBody.ROOT, 1.0f);
    }

    /** Wer sie berührt, den stößt sie fort. */
    private void contact(ServerLevel level) {
        IridiaEntity i = this.iridia;
        IridiaAct act = i.act();
        if (--this.touch > 0 || act == IridiaAct.ROLL || act == IridiaAct.DAZED || act == IridiaAct.SPIN || i.tickCount % 3 != 0) {
            return;
        }
        for (var part : i.getParts()) {
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, part.getBoundingBox().inflate(-0.35), e -> e != i && !(e instanceof GlassFlitterEntity))) {
                if (i.strike(level, victim, 4.0f, part.position(), 0.55, 0.25)) {
                    this.touch = 18;
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ Biss

    private void bite(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        int snap = IridiaAct.BITE.at("treffer");
        if (prey != null && t < snap - 5) {
            this.turn(prey.position(), 3.4f);
        }
        this.settle();
        if (t == 3) {
            i.voice(Iridia.BITE_WARN.get(), 2.6f, 1.0f);
        }
        if (t == snap - 2) {
            i.voice(Iridia.BITE.get(), 3.0f, 0.95f + i.getRandom().nextFloat() * 0.1f);
        }
        if (t == snap) {
            Vec3 mouth = i.head().add(i.ahead().scale(2.6)).add(0.0, -0.8, 0.0);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(3.4, 2.8, 3.4), IridiaEntity::fair)) {
                i.strike(level, victim, 17.0f, i.position(), 1.15, 0.38);
            }
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), mouth.x, i.getY() + 0.3, mouth.z, 50, 1.6, 0.3, 1.6, 0.2);
            i.shake(level, 0.45f, 9, 24.0);
        }
    }

    // ------------------------------------------------------------------ Seide

    private void spit(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        if (prey != null) {
            this.turn(prey.position(), 3.0f);
        }
        this.settle();
        if (t == 2) {
            i.voice(Iridia.SPIT_WARN.get(), 2.4f, 1.0f);
        }
        if (prey == null || t != IridiaAct.SPIT.at("eins") && t != IridiaAct.SPIT.at("zwei") && t != IridiaAct.SPIT.at("drei")) {
            return;
        }
        Vec3 from = i.head().add(i.ahead().scale(2.2)).add(0.0, -0.4, 0.0);
        silk(level, i, prey, from, 1.25);
    }

    /** Ein Schuss Seide auf ihn (dorthin, wo er gleich sein wird). */
    static void silk(ServerLevel level, IridiaEntity by, LivingEntity prey, Vec3 from, double speed) {
        Vec3 aim = prey.position().add(0.0, prey.getBbHeight() * 0.5, 0.0);
        double flight = aim.distanceTo(from) / speed;
        Vec3 run = prey instanceof net.minecraft.server.level.ServerPlayer player ? player.getKnownMovement() : prey.getDeltaMovement();
        aim = aim.add(run.multiply(1.0, 0.0, 1.0).scale(Math.min(flight, 14.0) * 0.8));
        WebShot.lob(level, by, WebShot.Kind.COCOON, from, aim, speed, 3.0f, 90);
        by.soundAt(level, from, Iridia.SPIT.get(), 2.2f, 0.9f + by.getRandom().nextFloat() * 0.2f);
    }

    // ------------------------------------------------------------------ Dornen

    private void bristles(ServerLevel level, @Nullable LivingEntity prey, int t) {
        IridiaEntity i = this.iridia;
        this.settle();
        int go = IridiaAct.BRISTLES.at("los");
        if (t == 2) {
            i.voice(Iridia.BRISTLES_WARN.get(), 2.6f, 1.0f);
        }
        if (t != go && t != go + 4) {
            return;
        }
        i.voice(Iridia.BRISTLES.get(), 2.8f, t == go ? 1.0f : 1.12f);
        boolean first = t == go;
        for (int k = 1; k < CaterpillarBody.SEGMENTS; k++) {
            Vec3 foot = i.body.foot(k);
            float yaw = i.body.yaw(k, 1.0f);
            for (int s = -1; s <= 1; s += 2) {
                float a = yaw + 90.0f * s + (first ? -14.0f : 14.0f) + (i.getRandom().nextFloat() - 0.5f) * 16.0f;
                Vec3 from = new Vec3(foot.x, i.getY() - i.body.lift(CaterpillarBody.ROOT, 1.0f) + foot.y + 2.4, foot.z).add(Vec3.directionFromRotation(0.0f, a).scale(1.5));
                GlassBristleEntity.shoot(level, i, from, Vec3.directionFromRotation(-4.0f - i.getRandom().nextFloat() * 7.0f, a).scale(0.82));
            }
        }
        // … und ein paar geradewegs auf ihn
        if (prey != null) {
            Vec3 from = i.position().add(0.0, 3.6, 0.0);
            for (int k = -1; k <= 1; k++) {
                float a = IridiaEntity.yawTo(from, prey.position()) + k * 7.0f + (first ? 0.0f : 3.5f);
                double d = prey.position().subtract(from).horizontalDistance();
                float pitch = (float) (Mth.atan2(from.y - prey.getEyeY() + 0.5 - d * d * 0.004, d) * Mth.RAD_TO_DEG);
                GlassBristleEntity.shoot(level, i, from.add(Vec3.directionFromRotation(0.0f, a).scale(2.0)), Vec3.directionFromRotation(pitch, a).scale(0.95));
            }
        }
    }

    // ------------------------------------------------------------------ Das Rad

    private void roll(ServerLevel level, @Nullable LivingEntity prey) {
        IridiaEntity i = this.iridia;
        this.rollTicks++;
        this.rollSpeed = Math.min(1.0, this.rollSpeed + 0.045);
        if (prey != null && this.rollTicks < 46) {
            this.turn(prey.position(), this.rollTicks < 10 ? 2.4f : 1.0f);
        }
        if (this.rollTicks % 7 == 1) {
            i.soundAt(level, i.position(), Iridia.ROLL.get(), 2.8f, 0.85f + (float) this.rollSpeed * 0.3f);
        }
        Vec3 d = i.ahead();
        Vec3 next = i.position().add(d.scale(this.rollSpeed));
        Vec3 middle = i.middle();
        boolean home = i.lairPos() != null;
        double x = next.x - middle.x;
        double z = next.z - middle.z;
        GiantMeadowPlan.Thing thing = home ? GiantMeadow.hit(x + d.x * 2.2, z + d.z * 2.2, 1.0) : null;
        if (thing != null && this.rollTicks > 5 && thing.height() > 2.0) {
            this.crash(level, thing, middle);
            return;
        }
        if (home && x * x + z * z > Mth.square(GiantMeadow.RADIUS - 3.0) && x * d.x + z * d.z > 0.0) {
            // am Rand federt das Gras sie zurück
            if (++this.bounces > 2 || prey == null) {
                i.act(IridiaAct.UNCURL);
                return;
            }
            i.face(IridiaEntity.yawTo(i.position(), prey.position()));
            this.rollSpeed *= 0.7;
            this.rollTicks = 6;
            this.rolledOver.clear();
            i.soundAt(level, i.position(), Iridia.CRAWL.get(), 3.0f, 0.6f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()), i.getX(), i.getY() + 3.0, i.getZ(), 70, 2.5, 2.5, 2.5, 0.2);
            return;
        }
        this.step(d.scale(this.rollSpeed));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), i.getX(), i.getY() + 0.2, i.getZ(), 9, 1.2, 0.1, 1.2, 0.15);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(i.position(), i.position()).inflate(3.6, 0.0, 3.6).expandTowards(0.0, 8.5, 0.0), IridiaEntity::fair)) {
            if (i.tickCount - this.rolledOver.getOrDefault(victim.getUUID(), -100) > 24 && victim.position().subtract(i.position()).horizontalDistance() < 3.3) {
                this.rolledOver.put(victim.getUUID(), i.tickCount);
                i.strike(level, victim, 20.0f, i.position().subtract(d.scale(2.0)), 1.2, 0.6);
                i.shake(level, 0.6f, 10, 20.0);
            }
        }
        if (this.rollTicks > 96) {
            i.act(IridiaAct.UNCURL);
        }
    }

    /** Gegen etwas Hartes: Sie kippt auf den Rücken, Blütenblätter regnen herab. */
    private void crash(ServerLevel level, GiantMeadowPlan.Thing thing, Vec3 middle) {
        IridiaEntity i = this.iridia;
        i.act(IridiaAct.DAZED);
        i.voice(Iridia.CRASH.get(), 4.0f, 1.0f);
        i.shake(level, 1.3f, 20, 48.0);
        Vec3 at = middle.add(thing.x(), Math.min(6.0, thing.height()), thing.z());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), at.x, at.y, at.z, 80, 2.0, 2.0, 2.0, 0.25);
        for (int k = 0; k < 6; k++) {
            level.sendParticles(i.petal(), i.getX(), i.getY() + 12.0, i.getZ(), 16, 7.0, 2.0, 7.0, 0.05);
        }
    }

    // ------------------------------------------------------------------ Zur Puppe

    /** Ihre Kraft als Raupe ist verbraucht: Sie lässt alles stehen und kriecht zum Haken. */
    void leave(ServerLevel level) {
        IridiaEntity i = this.iridia;
        IridiaAct act = i.act();
        if (act == IridiaAct.LEAVE || act == IridiaAct.SPIN) {
            return;
        }
        i.voice(Iridia.HISS.get(), 3.6f, 1.25f);
        i.act(i.lairPos() == null ? IridiaAct.SPIN : IridiaAct.LEAVE);
    }

    private void toHook(ServerLevel level, int t) {
        IridiaEntity i = this.iridia;
        Vec3 hook = GiantMeadow.hook(i.center());
        Vec3 goal = new Vec3(hook.x, i.getY(), hook.z);
        double d = i.position().subtract(goal).horizontalDistance();
        if (d > 1.6 && t < 150) {
            this.crawl(goal, Math.min(0.42, 0.1 + d * 0.1));
            if (t % 9 == 0) {
                i.soundAt(level, i.position(), Iridia.CRAWL.get(), 1.8f, 1.0f);
            }
            return;
        }
        i.act(IridiaAct.SPIN);
    }

    private void spin(ServerLevel level, int t) {
        IridiaEntity i = this.iridia;
        if (t == 2) {
            i.voice(Iridia.SPIN.get(), 3.6f, 1.0f);
        }
        if (i.lairPos() != null) {
            Vec3 hook = GiantMeadow.hook(i.center());
            double k = Mth.clamp((t - 34) / 60.0, 0.0, 1.0);
            i.setPos(Mth.lerp(0.12, i.getX(), hook.x), i.middle().y + k * k * (3.0 - 2.0 * k) * 4.5, Mth.lerp(0.12, i.getZ(), hook.z));
        }
        i.face(i.getYRot() + Math.max(0, t - 30) * 0.22f);
        if (t > 20 && t % 3 == 0) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState()), i.getX(), i.getY() + 5.0, i.getZ(), 10, 2.0, 3.5, 2.0, 0.1);
        }
        if (t >= IridiaAct.SPIN.ticks) {
            i.become(IridiaForm.CHRYSALIS);
            i.act(IridiaAct.HANG);
        }
    }
}
