package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerMotion;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieClip;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieMotor;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Bewegt einen Zombie auf dem Bildschirm (seit 2.0): Er steht schwankend da, zieht beim Gehen ein Bein nach (der Schritt ist so lang wie der Weg, kein
 * Fuß rutscht), zuckt immer wieder, holt aus, taumelt, kriecht und fällt. Die Bewegungen stehen in assets/kingdomsatwar/zombie/zombie.moves; hier werden
 * sie gemischt. Was er gerade tut, sagt der Server ({@link ZombieAct}).
 */
final class ZombieAnimator {
    private static final RulerMotion MOTION = RulerMotion.at("zombie/zombie");
    /** Höchstens ein Zucken in so vielen Ticks. */
    private static final int TWITCH_SLOT = 30;

    /** Wo er ist: Dazwischen wird übergeblendet. */
    private enum Ground {
        LAND, CRAWL, WATER, SWIM, RIDE
    }

    private final int seed;
    private final ZombiePose out;
    /** Was zuletzt zu sehen war (ohne Zucken und Blick), die Grundhaltung und Zwischenwerte. */
    private final float[] pose;
    private final float[] base;
    private final float[] scratch;
    private final float[] frozen;
    private final float[] act;
    private float time = Float.NaN;
    private Ground ground = Ground.LAND;
    private float fade;
    private float fadeTicks = 4.0f;
    private float gait;
    private float moving;
    private float running;
    private float aim;
    private float headYaw;
    private float headPitch;
    // die laufende Bewegung: welche, und wann sie nach der eigenen Uhr begann
    private ZombieAct seen = ZombieAct.NONE;
    private @Nullable ZombieClip clip;
    private float began;
    private boolean swung;

    ZombieAnimator(Zombie zombie) {
        this.seed = zombie.getUUID().hashCode();
        int n = MOTION.size();
        this.out = new ZombiePose(n);
        this.pose = new float[n];
        this.base = new float[n];
        this.scratch = new float[n];
        this.frozen = new float[n];
        this.act = new float[n];
        this.gait = (this.seed & 255) / 256.0f;
        for (int i = 0; i < ZombiePose.COUNT; i++) {
            if (!MOTION.bones[i].name().equals(ZombiePose.NAMES[i])) {
                throw new IllegalStateException("Die Knochen der Zombies passen nicht zu ihren Bewegungen: " + MOTION.bones[i].name());
            }
        }
    }

    private static RulerMotion.Clip motion(ZombieClip clip) {
        RulerMotion.Clip found = MOTION.clip(clip.ordinal());
        return found == null ? MOTION.clips[0] : found;
    }

    /** Rechnet die Haltung für diesen Augenblick aus (mehrmals im selben Bild: dieselbe). */
    ZombiePose update(Zombie zombie, LivingEntityRenderState state, float partialTicks) {
        float now = zombie.tickCount + partialTicks;
        float dt = now - this.time;
        boolean fresh = Float.isNaN(this.time) || dt > 8.0f || dt < -1.0f;
        if (!fresh && dt <= 1.0e-4f) {
            return this.out;
        }
        this.time = now;
        if (fresh) {
            dt = 0.0f;
            this.fade = 0.0f;
        }
        ZombieBody body = ZombieMotor.body(zombie);
        this.act(zombie, partialTicks, fresh);
        this.knock(zombie, state, body);
        Ground was = this.ground;
        boolean dead = zombie.deathTime > 0;
        if (!dead || fresh) {
            this.ground = body.lacks(ZombieBody.LEGS) && !zombie.isInWater() ? Ground.CRAWL : zombie.isPassenger() ? Ground.RIDE : zombie.isVisuallySwimming() ? Ground.SWIM
                    : zombie.isInWater() && !zombie.onGround() ? Ground.WATER : Ground.LAND;
        }
        if (was != this.ground && !fresh) {
            this.freeze(5.0f);
        }
        this.locomotion(zombie, state, dt, fresh);
        this.aim(zombie, dt, fresh);
        System.arraycopy(this.base, 0, this.scratch, 0, this.scratch.length);
        float share = 0.88f;
        if (this.clip != null) {
            RulerMotion.Clip shown = motion(this.clip);
            shown.sample(this.time - this.began, this.act);
            MOTION.mix(this.scratch, this.act, 1.0f);
            float legs = this.legs(this.clip);
            if (legs > 0.0f) {
                MOTION.mix(this.scratch, this.base, legs, 0, ZombiePose.UPPER);
            }
            share = dead ? 0.0f : blow(this.clip) ? 0.55f : 0.25f;
        }
        if (this.fade > 0.0f) {
            float k = this.fade * this.fade * (3.0f - 2.0f * this.fade);
            MOTION.mix(this.scratch, this.frozen, k);
            this.fade = Math.max(0.0f, this.fade - dt / this.fadeTicks);
        }
        System.arraycopy(this.scratch, 0, this.pose, 0, this.pose.length);
        if (!dead) {
            this.twitch(now);
            this.flinch(zombie, partialTicks);
        }
        this.out.lost = body.lost();
        this.out.holdsArm = this.clip == ZombieClip.ARMWURF && motion(this.clip).shows("held_arm", this.time - this.began);
        this.forward();
        this.look(state, dt, fresh, share);
        return this.out;
    }

    /** Was in diesem Bild zu sehen war, bleibt stehen und blendet in das Neue über. */
    private void freeze(float ticks) {
        System.arraycopy(this.pose, 0, this.frozen, 0, this.frozen.length);
        this.fade = 1.0f;
        this.fadeTicks = ticks;
    }

    // =====================================================================================
    // Was er gerade tut
    // =====================================================================================

    private void act(Zombie zombie, float partialTicks, boolean fresh) {
        ZombieAct act = ZombieMotor.act(zombie);
        if (!act.equals(this.seen) || fresh) {
            this.seen = act;
            ZombieClip next = act.clip();
            float since = next == null ? 0.0f : zombie.level().getGameTime() - act.start() + partialTicks;
            if (next != null && (since < next.ticks || next.name().startsWith("TOD"))) {
                if (!fresh) {
                    this.freeze(next.name().startsWith("TAUMELT") || next.name().startsWith("ARM_AB") ? 2.0f : 4.0f);
                }
                this.clip = next;
                this.began = this.time - Mth.clamp(since, 0.0f, next.ticks);
            } else {
                this.end(fresh);
            }
        }
        if (zombie.deathTime > 0) {
            if (this.clip == null || !this.clip.name().startsWith("TOD")) {
                // (der Server hat noch nicht gesagt, wie er fällt)
                if (!fresh) {
                    this.freeze(3.0f);
                }
                this.clip = ZombieMotor.crawls(zombie) ? ZombieClip.TOD_KRIECHT : (this.seed & 1) == 0 ? ZombieClip.TOD_VORN : ZombieClip.TOD_KNIE;
                this.began = this.time - zombie.deathTime - partialTicks;
            }
        } else if (this.clip != null && this.time - this.began >= this.clip.ticks) {
            this.end(fresh);
        }
    }

    /** Minecraft lässt ihn ausholen, ohne dass es jemandem gilt (er schlägt eine Tür ein): derselbe Hieb wie sonst. */
    private void knock(Zombie zombie, LivingEntityRenderState state, ZombieBody body) {
        boolean swings = state instanceof HumanoidRenderState humanoid && humanoid.swingAnimation > 0.0f;
        if (swings && !this.swung && this.clip == null && zombie.deathTime == 0) {
            this.freeze(4.0f);
            boolean right = !body.lacks(ZombieBody.RIGHT_ARM);
            this.clip = body.lacks(ZombieBody.LEGS) ? right ? ZombieClip.KRIECHT_HIEB : ZombieClip.KRIECHT_HIEB_L : right ? ZombieClip.HIEB : ZombieClip.HIEB_L;
            this.began = this.time;
        }
        this.swung = swings;
    }

    private void end(boolean fresh) {
        if (this.clip != null) {
            if (!fresh) {
                this.freeze(4.0f);
            }
            this.clip = null;
        }
    }

    private static boolean blow(ZombieClip clip) {
        return switch (clip) {
            case HIEB, HIEB_L, DOPPELHIEB, BISS, KRIECHT_HIEB, KRIECHT_HIEB_L, DREIZACK_WURF -> true;
            default -> false;
        };
    }

    /** So sehr gehören Hüfte und Beine während dieser Bewegung weiter dem Gang. */
    private float legs(ZombieClip clip) {
        boolean upright = switch (clip) {
            case HIEB, HIEB_L, DOPPELHIEB, BISS, DREIZACK_WURF, TAUMELT_VORN, TAUMELT_HINTEN, TAUMELT_RECHTS, TAUMELT_LINKS, ARM_AB_L, ARM_AB_R -> true;
            default -> false;
        };
        if (!upright) {
            return 0.0f;
        }
        return switch (this.ground) {
            case RIDE, WATER, SWIM, CRAWL -> 1.0f;
            case LAND -> blow(clip) ? Mth.clamp(this.moving * 1.5f, 0.0f, 1.0f) : 0.0f;
        };
    }

    // =====================================================================================
    // Stehen und Gehen
    // =====================================================================================

    private void locomotion(Zombie zombie, LivingEntityRenderState state, float dt, boolean fresh) {
        float yaw = state.bodyRot * Mth.DEG_TO_RAD;
        double dx = zombie.isPassenger() ? 0.0 : zombie.getX() - zombie.xo;
        double dz = zombie.isPassenger() ? 0.0 : zombie.getZ() - zombie.zo;
        float ahead = (float) (-dx * Mth.sin(yaw) + dz * Mth.cos(yaw));
        float flat = (float) Math.sqrt(dx * dx + dz * dz);
        // Kinder haben kurze Beine
        float size = Math.max(0.05f, state.scale * (state.isBaby ? 0.5f : 1.0f));
        float speed = Math.max(Math.abs(ahead), flat * 0.7f) / size;
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.32f);
        this.moving += (Mth.clamp(speed / 0.03f, 0.0f, 1.0f) - this.moving) * follow;
        this.running += (Mth.clamp((speed - 0.15f) / 0.09f, 0.0f, 1.0f) - this.running) * follow;
        boolean lame = (this.seed & 512) != 0;
        float shift = this.seed >>> 10 & 127;
        switch (this.ground) {
            case LAND -> {
                RulerMotion.Clip idle = motion((this.seed & 256) == 0 ? ZombieClip.STEHT : ZombieClip.STEHT2);
                RulerMotion.Clip walk = motion(lame ? ZombieClip.GEHT : ZombieClip.GEHT_L);
                RulerMotion.Clip run = motion(ZombieClip.RENNT);
                float stride = Mth.lerp(this.running, walk.stride, run.stride);
                this.gait = Mth.positiveModulo(this.gait + dt * Math.signum(ahead == 0.0f ? 1.0f : ahead) * speed / stride, 1.0f);
                idle.sample(this.time + shift, this.base);
                float done = this.blend(walk, this.gait * walk.ticks, this.moving * (1.0f - this.running), 1.0f - this.moving);
                this.blend(run, this.gait * run.ticks, this.moving * this.running, done);
            }
            case CRAWL -> {
                RulerMotion.Clip crawl = motion(ZombieClip.KRIECHT);
                this.gait = Mth.positiveModulo(this.gait + dt * speed / crawl.stride, 1.0f);
                motion(ZombieClip.KRIECHT_WARTET).sample(this.time + shift, this.base);
                this.blend(crawl, this.gait * crawl.ticks, this.moving, 1.0f - this.moving);
            }
            case WATER -> motion(ZombieClip.WASSER).sample(this.time + shift, this.base);
            case SWIM -> motion(ZombieClip.SCHWIMMT).sample(this.time + shift, this.base);
            case RIDE -> motion(ZombieClip.REITET).sample(this.time + shift, this.base);
        }
    }

    /** Mischt eine Gangart mit ihrem Anteil in die Grundhaltung, in der schon {@code done} vom Ganzen steckt; gibt zurück, wie viel es danach ist. */
    private float blend(RulerMotion.Clip clip, float at, float weight, float done) {
        if (weight <= 0.002f) {
            return done;
        }
        clip.sample(at, this.act);
        MOTION.mix(this.base, this.act, weight / (done + weight));
        return done + weight;
    }

    /** Wer einen Dreizack wirft, hebt ihn vorher über die Schulter. */
    private void aim(Zombie zombie, float dt, boolean fresh) {
        boolean aims = zombie instanceof Drowned && zombie.isAggressive() && zombie.getMainHandItem().is(Items.TRIDENT) && zombie.deathTime == 0;
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.3f);
        this.aim += ((aims ? 1.0f : 0.0f) - this.aim) * follow;
        if (this.aim > 0.01f && this.ground != Ground.CRAWL) {
            motion(ZombieClip.DREIZACK).sample(this.time, this.act);
            MOTION.mix(this.base, this.act, this.aim, ZombiePose.UPPER, ZombiePose.COUNT);
        }
    }

    // =====================================================================================
    // Zucken, Treffer, Blick
    // =====================================================================================

    /** Dieselbe Rechnung wie in tools/entitygen/zombies/twitch.py: Alle paar Sekunden ruckt etwas – der Kopf, ein Arm, der ganze Rumpf. */
    private void twitch(float t) {
        int slot = Mth.floor(t / TWITCH_SLOT);
        int h = this.seed * 0x9E3779B1 + slot * 0x85EBCA77 + 0x5F356495;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        if (Integer.remainderUnsigned(h, 7) == 0) {
            return;
        }
        float d = t - slot * TWITCH_SLOT - Integer.remainderUnsigned(h >>> 3, TWITCH_SLOT - 12);
        if (d <= 0.0f || d > 11.0f) {
            return;
        }
        float e = (float) Math.exp(-d / 1.9f) * Mth.sin(d * 1.9f) * 1.5f * (0.7f + (h >>> 9 & 63) / 128.0f);
        float side = (h >>> 16 & 1) != 0 ? 1.0f : -1.0f;
        switch (Integer.remainderUnsigned(h >>> 18, 5)) {
            case 0, 1 -> {
                this.add(ZombiePose.HEAD, 7.0f * e, 26.0f * e * side, -17.0f * e * side);
                this.add(ZombiePose.JAW, 20.0f * Math.abs(e), 0.0f, 0.0f);
                this.add(ZombiePose.CHEST, 0.0f, 3.0f * e * side, 0.0f);
            }
            case 2 -> this.jerk(ZombiePose.ARM_R, -1.0f, e);
            case 3 -> this.jerk(ZombiePose.ARM_L, 1.0f, e);
            default -> {
                this.add(ZombiePose.CHEST, 9.0f * e, 10.0f * e * side, 6.0f * e);
                this.add(ZombiePose.HEAD, -10.0f * e, -6.0f * e * side, 8.0f * e * side);
                this.add(ZombiePose.ARM_R, -10.0f * e, 0.0f, 6.0f * e);
                this.add(ZombiePose.ARM_L, -7.0f * e, 0.0f, -6.0f * e);
            }
        }
    }

    private void jerk(int arm, float side, float e) {
        this.add(arm, -26.0f * e, 0.0f, -12.0f * e * side);
        this.add(arm + 1, -20.0f * e, 0.0f, 0.0f);
        this.add(ZombiePose.CHEST, 2.0f * e, 5.0f * e * side, 0.0f);
        this.add(ZombiePose.HEAD, 0.0f, -5.0f * e * side, 6.0f * e);
    }

    /** Jeder Treffer geht durch den Oberkörper, auch wenn er nicht taumelt. */
    private void flinch(Zombie zombie, float partialTicks) {
        if (zombie.hurtTime <= 0 || zombie.hurtDuration <= 0 || this.clip != null && !blow(this.clip)) {
            return;
        }
        float a = Mth.clamp((zombie.hurtTime - partialTicks) / zombie.hurtDuration, 0.0f, 1.0f);
        a *= a;
        this.add(ZombiePose.CHEST, -11.0f * a, 7.0f * a * ((this.seed & 4) == 0 ? 1.0f : -1.0f), 0.0f);
        this.add(ZombiePose.HEAD, -9.0f * a, 0.0f, 6.0f * a);
    }

    private final Quaternionf turn = new Quaternionf();
    private final Quaternionf extra = new Quaternionf();

    private void add(int bone, float x, float y, float z) {
        int o = bone * 4;
        this.turn.set(this.scratch[o], this.scratch[o + 1], this.scratch[o + 2], this.scratch[o + 3])
                .mul(this.extra.rotationZYX(z * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, x * Mth.DEG_TO_RAD));
        this.scratch[o] = this.turn.x;
        this.scratch[o + 1] = this.turn.y;
        this.scratch[o + 2] = this.turn.z;
        this.scratch[o + 3] = this.turn.w;
    }

    /** Rechnet aus, wo jeder Knochen im Modell liegt. */
    private void forward() {
        System.arraycopy(this.scratch, 0, this.out.local, 0, this.scratch.length);
        int moves = ZombiePose.COUNT * 4;
        for (int i = 0; i < ZombiePose.COUNT; i++) {
            RulerMotion.Bone b = MOTION.bones[i];
            Quaternionf q = this.out.local(i, this.out.turn[i]);
            Vector3f v = this.out.place[i].set(b.x(), b.y(), b.z());
            if (b.moved() >= 0) {
                int o = moves + b.moved() * 3;
                v.add(this.scratch[o], this.scratch[o + 1], this.scratch[o + 2]);
            }
            if (b.parent() >= 0) {
                q.premul(this.out.turn[b.parent()]);
                this.out.turn[b.parent()].transform(v).add(this.out.place[b.parent()]);
            }
        }
    }

    /** Der Kopf folgt seinem Ziel, während einer Bewegung nur wenig. */
    private void look(LivingEntityRenderState state, float dt, boolean fresh, float share) {
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.35f);
        this.headYaw += (Mth.clamp(state.yRot, -65.0f, 65.0f) * share - this.headYaw) * follow;
        this.headPitch += (Mth.clamp(state.xRot, -40.0f, 40.0f) * share - this.headPitch) * follow;
        if (Math.abs(this.headYaw) + Math.abs(this.headPitch) > 0.05f) {
            this.out.turn[ZombiePose.HEAD].premul(this.extra.rotationYXZ(this.headYaw * Mth.DEG_TO_RAD, this.headPitch * Mth.DEG_TO_RAD, 0.0f));
        }
    }
}
