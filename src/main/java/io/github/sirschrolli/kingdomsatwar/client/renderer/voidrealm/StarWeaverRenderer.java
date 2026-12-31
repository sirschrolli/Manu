package io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.CrawlerState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.spider.BeastSpiderRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarWeaverEntity;
import java.util.Locale;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Zeichnet die Sternenweberin (seit 2.0 neu gebaut, tools/wesen/spinne_nest.py): der Nachthimmel als Spinne, mit einer Galaxie auf dem Hinterleib und Beinen wie Sternbilder.
 * In Andacht und beim Abseilen hängt sie kopfüber an einem Faden aus Sternenlicht, der hoch hinaufführt. Jeder Angriff hat seine eigene Bewegung, die so heißt wie er.
 */
public class StarWeaverRenderer extends BeastSpiderRenderer<StarWeaverEntity> {
    public static final float SCALE = 2.0f;
    private static final Identifier BEAM = KingdomsAtWar.id("textures/entity/spell/beam.png");
    /** So lang ist der Faden über ihr. */
    private static final float THREAD = 15.0f;

    public StarWeaverRenderer(EntityRendererProvider.Context context) {
        super(context, "sternweberin", 0.9f, SCALE, weaver -> "sternweberin", null);
    }

    /** Sie ist die Einzige ihrer Art und immer gleich groß. */
    @Override
    protected float size(StarWeaverEntity weaver) {
        return SCALE;
    }

    @Override
    protected float heading(StarWeaverEntity weaver) {
        return weaver.yBodyRot;
    }

    @Override
    protected float thread(StarWeaverEntity weaver) {
        return weaver.isHanging() && weaver.deathTime <= 0 ? THREAD : 0.0f;
    }

    @Override
    protected void act(StarWeaverEntity weaver, CrawlerState state, BeastAnimator.Input in, float partialTicks) {
        super.act(weaver, state, in, partialTicks);
        state.thread = this.thread(weaver);
        StarWeaverEntity.Attack attack = weaver.currentAttack();
        if (attack == StarWeaverEntity.Attack.DORMANT) {
            in.act = "faden";
            in.since = in.time;
            in.lookYaw = 0.0f;
            in.lookPitch = 0.0f;
        } else if (attack != StarWeaverEntity.Attack.NONE) {
            in.act = attack.name().toLowerCase(Locale.ROOT);
            in.since = weaver.attackTime(partialTicks);
        }
        in.shine = 1.0f;
        if (weaver.deathTime > 0) {
            state.hasRedOverlay = false;
        }
    }

    @Override
    protected void scale(CrawlerState state, PoseStack poses) {
        super.scale(state, poses);
        if (state.deathTime > StarWeaverEntity.DEATH_TICKS - 20) {
            // zuletzt zerfällt sie zu Sternenstaub: sie wird flach und schwindet
            float k = Mth.clamp((state.deathTime - (StarWeaverEntity.DEATH_TICKS - 20)) / 18.0f, 0.0f, 1.0f);
            poses.scale(1.0f - k * 0.5f, 1.0f - k * 0.9f, 1.0f - k * 0.5f);
        }
    }

    /** Ihr Faden ist aus Sternenlicht: Es strömt an ihm hinab. */
    @Override
    protected void strand(CrawlerState state, PoseStack poses, SubmitNodeCollector collector, Vec3 from, Vec3 to) {
        float t = state.ageInTicks;
        RenderType swirl = RenderTypes.energySwirl(BEAM, 0.0f, -t * 0.03f);
        int color = ARGB.color(255, 200, 222, 255);
        float length = (float) (to.y - from.y);
        poses.pushPose();
        poses.translate(from.x, from.y, from.z);
        poses.rotate(Axis.YP.rotationDegrees(t * 2.0f));
        collector.submitCustomGeometry(poses, swirl, (p, buffer) -> cross(p, buffer, length, 0.12f, length / 2.0f, color));
        poses.popPose();
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
    }

    private static void cross(PoseStack.Pose pose, VertexConsumer buffer, float length, float width, float repeat, int color) {
        float w = width * 0.5f;
        vertex(buffer, pose, -w, 0.0f, 0.0f, 0.0f, repeat, color);
        vertex(buffer, pose, w, 0.0f, 0.0f, 1.0f, repeat, color);
        vertex(buffer, pose, w, length, 0.0f, 1.0f, 0.0f, color);
        vertex(buffer, pose, -w, length, 0.0f, 0.0f, 0.0f, color);
        vertex(buffer, pose, 0.0f, 0.0f, -w, 0.0f, repeat, color);
        vertex(buffer, pose, 0.0f, 0.0f, w, 1.0f, repeat, color);
        vertex(buffer, pose, 0.0f, length, w, 1.0f, 0.0f, color);
        vertex(buffer, pose, 0.0f, length, -w, 0.0f, 0.0f, color);
    }

    @Override
    protected float getShadowRadius(CrawlerState state) {
        float base = super.getShadowRadius(state) * (state.thread > 0.0f ? 0.4f : 1.0f);
        return base * (state.deathTime > 0.0f ? 1.0f - Mth.clamp(state.deathTime / StarWeaverEntity.DEATH_TICKS, 0.0f, 1.0f) : 1.0f);
    }
}
