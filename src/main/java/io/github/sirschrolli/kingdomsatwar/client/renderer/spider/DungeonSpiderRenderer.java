package io.github.sirschrolli.kingdomsatwar.client.renderer.spider;

import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.CrawlerState;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DungeonMonster;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.AnimationState;

/** Die Spinnen der Dungeons (seit 2.0): Was sie an Wänden und Decken tun, wie bei den wilden; dazu ihre Künste („kunst1“, „kunst2“) und der Hieb. */
public class DungeonSpiderRenderer<T extends DungeonMonster> extends BeastSpiderRenderer<T> {
    public DungeonSpiderRenderer(EntityRendererProvider.Context context, String kind, float shadow, float size) {
        super(context, kind, shadow, size, mob -> kind, null);
    }

    @Override
    protected void act(T mob, CrawlerState state, BeastAnimator.Input in, float partialTicks) {
        super.act(mob, state, in, partialTicks);
        if (cling(mob).act().clip() != null) {
            return;
        }
        BeastShape shape = this.shape(mob);
        float now = mob.tickCount + partialTicks;
        float best = Float.MAX_VALUE;
        for (int i = 0; i < mob.skillAnimations.length; i++) {
            best = offer(shape, in, "kunst" + (i + 1), mob.skillAnimations[i], now, best);
        }
        offer(shape, in, "hieb", mob.attackAnimation, now, best);
    }

    /** Die jüngste Bewegung, die noch läuft, gewinnt. */
    private static float offer(BeastShape shape, BeastAnimator.Input in, String clip, AnimationState since, float now, float best) {
        BeastShape.Clip c = since.isStarted() ? shape.clip(clip) : null;
        if (c == null) {
            return best;
        }
        float ticks = since.getTimeInMillis(now) / 50.0f;
        if (ticks >= 0.0f && ticks <= c.ticks && ticks < best) {
            in.act = clip;
            in.since = ticks;
            return ticks;
        }
        return best;
    }
}
