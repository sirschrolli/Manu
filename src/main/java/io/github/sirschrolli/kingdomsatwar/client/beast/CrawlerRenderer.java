package io.github.sirschrolli.kingdomsatwar.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Der gemeinsame Zeichner aller Spinnen und Echsen (seit 2.0): Ihre Füße stehen auf wirklichen Plätzen ({@link SpiderGait}), ihr Leib liegt auf Boden, Wand oder
 * Decke ({@link SpiderStance}) und legt sich in die Ebene der Füße, und im Dunkeln werfen ihre Augen das Licht zurück.
 */
public abstract class CrawlerRenderer<T extends Mob, S extends CrawlerState> extends BeastRenderer<T, S> {
    /** Was sich der Zeichner zu jeder Spinne merkt. */
    private static final class Motion {
        final BeastShape shape;
        final SpiderGait gait;
        final SpiderStance stance = new SpiderStance();
        int tick = Integer.MIN_VALUE;
        Vec3 last = Vec3.ZERO;
        float speed;
        float shine;

        Motion(BeastShape shape, int seed) {
            this.shape = shape;
            this.gait = new SpiderGait(shape, seed);
        }
    }

    private final Map<T, Motion> motions = new WeakHashMap<>();

    protected CrawlerRenderer(EntityRendererProvider.Context context, S example, float shadow) {
        super(context, example, shadow);
    }

    /** An welcher Fläche sie sich hält. */
    protected Direction face(T mob) {
        return Direction.DOWN;
    }

    /** Wohin sie an einer Wand oder an der Decke schaut ({@link io.github.sirschrolli.kingdomsatwar.entity.crawl.Surface}). */
    protected float heading(T mob) {
        return mob.getYRot();
    }

    /** So lang ist der Faden, an dem sie hängt (0: keiner). */
    protected float thread(T mob) {
        return 0.0f;
    }

    /** Trägt sie das Wasser? */
    protected boolean floats(T mob) {
        return false;
    }

    /** So groß wird sie gezeichnet (1: wie gebaut). */
    protected float size(T mob) {
        return 1.0f;
    }

    /** Was sie gerade tut. */
    protected abstract void act(T mob, S state, BeastAnimator.Input in, float partialTicks);

    @Override
    protected final void animate(T mob, S state, BeastAnimator.Input in, float partialTicks) {
        state.size = this.size(mob);
        BeastShape shape = this.shape(mob);
        Motion motion = this.motions.get(mob);
        if (motion == null || motion.shape != shape) {
            motion = new Motion(shape, mob.getUUID().hashCode());
            this.motions.put(mob, motion);
        }
        this.follow(mob, motion, state.scale * state.size, state.distanceToCameraSq > 48.0 * 48.0);
        if (this.face(mob) != Direction.DOWN) {
            in.ahead = in.flat = motion.speed;                                           // an der Wand zählt auch der Weg nach oben
        }
        in.pace = motion.gait.pace(partialTicks);
        this.act(mob, state, in, partialTicks);
        Vec3 ground = motion.stance.ground(partialTicks);
        motion.stance.basis(partialTicks, state.basis);
        state.ground = ground;
        state.leans = !motion.stance.plain();
        this.animator(mob).feet = motion.gait.feet(partialTicks, new Vec3(in.x + ground.x, in.y + ground.y, in.z + ground.z), state.basis, state.scale * state.size);
        in.stares = true;
        // die Augen: am hellen Tag schwarz und blank, im Dunkeln schimmern sie
        int light = Math.max(mob.level().getBrightness(LightLayer.BLOCK, mob.blockPosition()), mob.level().getRawBrightness(mob.blockPosition(), mob.level().getSkyDarken()));
        motion.shine += (Mth.clamp((11.0f - light) / 6.0f, 0.12f, 1.0f) - motion.shine) * 0.2f;
        in.shine = motion.shine;
    }

    /** Holt nach, was seit dem letzten Bild geschehen ist. */
    private void follow(T mob, Motion motion, float size, boolean rough) {
        int ticks = mob.tickCount - motion.tick;
        if (ticks == 0) {
            return;
        }
        if (ticks < 0 || ticks > 4) {
            motion.stance.reset();
            motion.gait.reset();
        }
        motion.tick = mob.tickCount;
        Vec3 now = mob.position();
        motion.speed = ticks < 0 || ticks > 4 ? 0.0f : (float) Math.min(1.0, now.distanceTo(motion.last) / ticks);
        motion.last = now;
        Direction face = this.face(mob);
        motion.stance.tick(mob, face, this.heading(mob), this.thread(mob) > 0.0f ? motion.gait.body() * size : -1.0f);
        Vec3 at = mob.position().add(motion.stance.groundNow());
        motion.gait.tick(mob.level(), mob, at, motion.stance.basisNow(), size, face == Direction.DOWN ? this.airborne(mob) : this.thread(mob) > 0.0f, this.floats(mob), rough);
    }

    /** In der Luft? ({@code onGround} kennt der Bildschirm bei fremden Wesen oft nicht – darum ein Blick unter die Füße.) */
    protected boolean airborne(T mob) {
        return !mob.isPassenger() && !mob.isInWater() && mob.level().noCollision(mob, mob.getBoundingBox().move(0.0, -0.35, 0.0));
    }

    @Override
    protected void setupRotations(S state, PoseStack poses, float bodyRot, float scale) {
        if (!state.leans) {
            super.setupRotations(state, poses, bodyRot, scale);
            return;
        }
        poses.translate(state.ground.x / scale, state.ground.y / scale, state.ground.z / scale);
        poses.rotate(state.basis);
        poses.rotate(Axis.YP.rotationDegrees(180.0f));
    }

    /** Die Beine ragen weit über ihren Kasten hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(T mob, float partialTicks) {
        return super.getBoundingBoxForCulling(mob, partialTicks).inflate(1.4 * this.size(mob));
    }
}
