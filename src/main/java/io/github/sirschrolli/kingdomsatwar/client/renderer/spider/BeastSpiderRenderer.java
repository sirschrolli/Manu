package io.github.sirschrolli.kingdomsatwar.client.renderer.spider;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.CrawlerRenderer;
import io.github.sirschrolli.kingdomsatwar.client.beast.CrawlerState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.MooslingRenderer;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Cling;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.phys.Vec3;

/**
 * Die Spinnen der Wildnis (seit 2.0): elf Arten, jede mit eigenem Körper (tools/wesen/spinne.py), feinem Haar, blanken Augen und acht Beinen, die wirklich auf
 * den Blöcken stehen. In den Einstellungen lässt sich stattdessen Minecrafts schlichte Spinne wählen – oder der Arachnophobie-Modus.
 */
public class BeastSpiderRenderer<T extends Spider> extends CrawlerRenderer<T, CrawlerState> {
    private final EntityRenderer<?, LivingEntityRenderState> classic;
    private final EntityRenderer<?, LivingEntityRenderState> phobia;
    private final Function<T, String> kind;
    private final float size;

    public BeastSpiderRenderer(EntityRendererProvider.Context context, String example, float shadow, float size, Function<T, String> kind,
            EntityRenderer<?, LivingEntityRenderState> classic, MooslingRenderer.Kind phobia) {
        super(context, state(example), shadow);
        this.kind = kind;
        this.size = size;
        this.classic = classic;
        this.phobia = new MooslingRenderer<T>(context, phobia);
    }

    private static CrawlerState state(String example) {
        CrawlerState state = new CrawlerState();
        state.pose = new io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose(BeastShape.of("spinne_" + example));
        return state;
    }

    @Override
    public CrawlerState createRenderState() {
        return new CrawlerState();
    }

    @Override
    protected BeastShape shape(T mob) {
        return BeastShape.of("spinne_" + this.kind.apply(mob));
    }

    /** Keine ist genau so groß wie die andere. */
    @Override
    protected float size(T mob) {
        int h = mob.getUUID().hashCode();
        return this.size * (0.92f + 0.20f * ((h >>> 3 & 255) / 255.0f));
    }

    private static Cling cling(Mob mob) {
        Cling cling = mob.getExistingDataOrNull(ModAttachments.CLING.get());
        return cling == null ? Cling.NONE : cling;
    }

    @Override
    protected Direction face(T mob) {
        return cling(mob).face();
    }

    @Override
    protected float heading(T mob) {
        return cling(mob).yaw();
    }

    @Override
    protected float thread(T mob) {
        return cling(mob).thread();
    }

    @Override
    protected void act(T mob, CrawlerState state, BeastAnimator.Input in, float partialTicks) {
        Cling cling = cling(mob);
        state.thread = cling.thread();
        float bite = mob.getSwingAnimation(partialTicks);
        if (cling.act().clip() != null) {
            in.act = cling.act().clip();
            in.since = Math.max(0.0f, mob.level().getGameTime() - cling.since() + partialTicks);
        } else if (bite > 0.0f) {
            in.act = "biss";
            in.since = bite * 13.0f;
        } else if (this.airborne(mob)) {
            in.act = "sprung";
            in.since = in.time;
        } else if (mob.isAggressive() && in.flat < 0.02f) {
            in.act = "drohen";
            in.since = in.time;
        }
    }

    @Override
    public void submit(CrawlerState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        switch (ModClientConfig.SPIDER_LOOK.get()) {
            case CLASSIC -> this.classic.submit(state, poses, collector, camera);
            case MOOSLING -> this.phobia.submit(state, poses, collector, camera);
            default -> {
                super.submit(state, poses, collector, camera);
                if (state.thread > 0.0f && !state.isInvisible) {
                    // vom Leib bis zur Decke (sein unteres Ende verschwindet im Hinterleib)
                    float high = state.boundingBoxHeight;
                    Silk.thread(poses, collector, new Vec3(0.0, high * 0.5, 0.0), new Vec3(0.0, high + state.thread, 0.0), 0.032f, 0.0f, state.lightCoords);
                }
            }
        }
    }

    @Override
    protected float getShadowRadius(CrawlerState state) {
        return super.getShadowRadius(state) * Mth.clamp(state.size, 0.4f, 1.3f);
    }
}
