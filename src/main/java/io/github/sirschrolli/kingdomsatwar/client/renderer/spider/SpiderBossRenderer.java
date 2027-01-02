package io.github.sirschrolli.kingdomsatwar.client.renderer.spider;

import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.CrawlerState;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.SpiderBoss;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Die großen Spinnen (seit 2.0): Brutmutter, Spinnenritter, Spinnenkönigin. Schlafend liegen sie flach, geweckt stemmen sie sich hoch und drohen; jede Kunst hat ihre
 * eigene Bewegung („kunst1“ … in der Reihenfolge ihrer Künste).
 */
public class SpiderBossRenderer<T extends Mob & SpiderBoss> extends BeastSpiderRenderer<T> {
    /** So lange dauert das Erwachen. */
    private static final int WAKING = 46;
    /** Höher hängt kein Faden. */
    private static final double HIGHEST = 20.0;

    /** Je Wesen: war es wach, und seit wann. */
    private final Map<T, int[]> woke = new WeakHashMap<>();
    /** In dieser Kunst hängt sie kopfüber am Faden (0: in keiner), von diesem Tick bis zu jenem. */
    private final int hangs;
    private final int from;
    private final int to;

    public SpiderBossRenderer(EntityRendererProvider.Context context, String kind, float shadow, float size) {
        this(context, kind, shadow, size, 0, 0, 0);
    }

    public SpiderBossRenderer(EntityRendererProvider.Context context, String kind, float shadow, float size, int hangs, int from, int to) {
        super(context, kind, shadow, size, mob -> kind, null);
        this.hangs = hangs;
        this.from = from;
        this.to = to;
    }

    @Override
    protected float heading(T mob) {
        return mob.yBodyRot;
    }

    @Override
    protected float thread(T mob) {
        if (this.hangs == 0 || mob.special() != this.hangs) {
            return 0.0f;
        }
        float t = mob.specialTicks(0.0f);
        if (t < this.from || t >= this.to) {
            return 0.0f;
        }
        Vec3 top = mob.position().add(0.0, mob.getBbHeight() * 0.9, 0.0);
        HitResult hit = mob.level().clip(new ClipContext(top, top.add(0.0, HIGHEST, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        return (float) Math.max(0.3, hit.getType() == HitResult.Type.MISS ? HIGHEST : hit.getLocation().y - top.y);
    }

    @Override
    protected void act(T mob, CrawlerState state, BeastAnimator.Input in, float partialTicks) {
        super.act(mob, state, in, partialTicks);
        state.thread = this.thread(mob);
        boolean awake = mob.isAwake();
        int[] was = this.woke.computeIfAbsent(mob, m -> new int[] {awake ? 1 : 0, -1000});
        if (awake != (was[0] == 1)) {
            was[0] = awake ? 1 : 0;
            was[1] = awake ? mob.tickCount : -1000;
        }
        float up = mob.tickCount - was[1] + partialTicks;
        float swing = mob.swingTicks(partialTicks);
        if (!awake) {
            in.act = "schlaf";
            in.since = in.time;
            in.lookYaw = 0.0f;
            in.lookPitch = 0.0f;
            in.shine = 0.0f;
        } else if (mob.special() > 0) {
            in.act = "kunst" + mob.special();
            in.since = mob.specialTicks(partialTicks);
        } else if (up >= 0.0f && up < WAKING) {
            in.act = "erwachen";
            in.since = up;
        } else if (swing >= 0.0f && swing < 14.0f) {
            in.act = "hieb";
            in.since = swing;
        }
    }
}
