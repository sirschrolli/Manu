package io.github.sirschrolli.kingdomsatwar.client.renderer.spider;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.CrawlerRenderer;
import io.github.sirschrolli.kingdomsatwar.client.beast.CrawlerState;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Cling;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderKind;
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
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Spinnen der Wildnis (seit 2.0): elf Arten, jede mit eigenem Körper (tools/wesen/spinne.py), feinem Haar, blanken Augen und acht Beinen, die wirklich auf
 * den Blöcken stehen. In den Einstellungen lässt sich stattdessen Minecrafts schlichte Spinne wählen – oder der Arachnophobie-Modus: Dann ist jede Art ein
 * Gecko oder eine Echse (tools/wesen/echse.py), mit denselben Bewegungen zur selben Zeit.
 */
public class BeastSpiderRenderer<T extends Mob> extends CrawlerRenderer<T, CrawlerState> {
    /** Minecrafts schlichte Spinne ({@code null}: Die besonderen Spinnen behalten ihr Aussehen). */
    private final @Nullable EntityRenderer<?, LivingEntityRenderState> classic;
    private final Function<T, String> kind;
    private final float size;
    /** So groß wird Minecrafts Spinne an ihrer Stelle gezeichnet. */
    private final float plain;

    public BeastSpiderRenderer(EntityRendererProvider.Context context, String example, float shadow, float size, Function<T, String> kind,
            @Nullable EntityRenderer<?, LivingEntityRenderState> classic) {
        this(context, example, shadow, size, kind, classic, 1.0f);
    }

    public BeastSpiderRenderer(EntityRendererProvider.Context context, String example, float shadow, float size, Function<T, String> kind,
            @Nullable EntityRenderer<?, LivingEntityRenderState> classic, float plain) {
        super(context, state(example), shadow);
        this.kind = kind;
        this.size = size;
        this.plain = plain;
        this.classic = classic;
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
        return BeastShape.of((ModClientConfig.lizards() ? "echse_" : "spinne_") + this.kind.apply(mob));
    }

    /** Keine ist genau so groß wie die andere. */
    @Override
    protected float size(T mob) {
        int h = mob.getUUID().hashCode();
        // die Vogelspinne ist so groß wie ein Pferd, die Geißelspinne kaum kleiner
        SpiderKind kind = mob instanceof CrawlingSpider spider ? spider.kind() : null;
        float big = kind == SpiderKind.WUESTE ? 1.28f : kind == SpiderKind.TIEFE ? 1.12f : 1.0f;
        return this.size * big * (0.92f + 0.20f * ((h >>> 3 & 255) / 255.0f));
    }

    /** Was ihr fehlt: die Brut, der Deckel, der hier nicht passt, verlorene Beine. */
    private static long gone(CrawlingSpider spider, BeastShape shape) {
        long gone = bit(shape.bone(spider.mossy() ? "tarnung" : "moosdeckel"));
        if (spider.bare()) {
            gone |= bit(shape.bone("brut"));
        }
        int lost = spider.lostLegs();
        if (lost != 0 && shape.legs.length < 8) {
            return gone | bit(shape.bone("schwanz2"));                                  // Echsen werfen kein Bein ab, sondern den Schwanz
        }
        for (int k = 0; lost != 0 && k < shape.legs.length; k++) {
            if ((lost >> k & 1) != 0) {
                gone |= bit(shape.legs[k].upper());
            }
        }
        return gone;
    }

    private static long bit(int bone) {
        return bone < 0 ? 0L : 1L << bone;
    }

    protected static Cling cling(Mob mob) {
        Cling cling = mob.getExistingDataOrNull(ModAttachments.CLING.get());
        return cling == null ? Cling.NONE : cling;
    }

    @Override
    protected Direction face(T mob) {
        return cling(mob).face();
    }

    /** Auf dem Wasser stehen ihre Füße auf dem Wasserspiegel. */
    @Override
    protected boolean floats(T mob) {
        return mob instanceof CrawlingSpider spider && spider.floats();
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
        state.buried = false;
        if (mob instanceof CrawlingSpider spider) {
            in.gone = gone(spider, this.shape(mob));
            state.buried = cling.act() == SpiderAct.UNDER || cling.act() == SpiderAct.HIDDEN && spider.kind() == SpiderKind.WUESTE;
        }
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
        if (this.classic != null && ModClientConfig.SPIDER_LOOK.get() == ModClientConfig.SpiderLook.CLASSIC) {
            this.simple(this.classic, state, poses, collector, camera);
            return;
        }
        super.submit(state, poses, collector, camera);
        if (state.thread > 0.0f && !state.isInvisible) {
            // vom Leib bis zur Decke (sein unteres Ende verschwindet im Hinterleib)
            float high = state.boundingBoxHeight;
            this.strand(state, poses, collector, new Vec3(0.0, high * 0.5, 0.0), new Vec3(0.0, high + state.thread, 0.0));
        }
    }

    /** Woran sie hängt: ein Faden oder (Geckos) eine Ranke. */
    protected void strand(CrawlerState state, PoseStack poses, SubmitNodeCollector collector, Vec3 from, Vec3 to) {
        float big = Math.max(1.0f, state.scale * state.size);
        if (ModClientConfig.lizards()) {
            Silk.vine(poses, collector, from, to, 0.14f * big, 0.0f, state.lightCoords);
        } else {
            Silk.thread(poses, collector, from, to, 0.032f * big, 0.0f, state.lightCoords);
        }
    }

    private void simple(EntityRenderer<?, LivingEntityRenderState> other, CrawlerState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.buried) {
            return;                                                                    // (unter der Erde sieht man auch sie nicht)
        }
        poses.pushPose();
        float body = state.bodyRot;
        if (state.leans) {
            // auch Minecrafts Spinne hängt an der Wand oder kopfüber an der Decke
            poses.translate(state.ground.x, state.ground.y, state.ground.z);
            poses.rotate(state.basis);
            state.bodyRot = 0.0f;
        }
        poses.scale(this.plain, this.plain, this.plain);
        other.submit(state, poses, collector, camera);
        state.bodyRot = body;
        poses.popPose();
    }

    @Override
    protected float getShadowRadius(CrawlerState state) {
        return state.buried ? 0.0f : super.getShadowRadius(state) * Mth.clamp(state.size, 0.1f, 1.3f);
    }
}
