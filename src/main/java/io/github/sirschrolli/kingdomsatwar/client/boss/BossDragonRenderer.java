package io.github.sirschrolli.kingdomsatwar.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModel;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModels;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonFooting;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonPoser;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonSkin;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet die Boss-Drachen (seit 2.0 geformt aus demselben Baukasten wie alle Drachen, tools/wesen/drachen_bosse.py). Stehen, Gehen, Fliegen und Launen teilen sie mit
 * ihnen ({@link DragonPoser}); ihre Angriffe, ihr Erwachen und ihr Tod stehen in {@link DragonMotion} und seinen Erben und legen sich darüber ({@link BossLay}).
 * Thalassa schwimmt und hat ihren eigenen Leib ({@link SerpentPoser}).
 */
public class BossDragonRenderer<T extends DragonBossEntity> extends MobRenderer<T, BossRenderState, BeastModel<BossRenderState>> {
    private static final BeastModels<BossRenderState> MODELS = new BeastModels<>(state -> state.beast);
    private static final Map<Identifier, RenderType> SKINS = new HashMap<>();
    /** Seine Launen ({@code BossAnims.MOOD_*}) als Bewegungen (tools/wesen/drache_clips.py). */
    private static final String[] MOODS = {"ruhe", "schnauben", "schuetteln", "schwanzzucken", "strecken", "umsehen", "gaehnen"};
    /** Die Federn kennen fünf Halsglieder und acht Schwanzglieder, wie der Leib der Drachen (die Seeschlange fünf und sechzehn). */
    private static final int NECKS = 5;

    /** Was sich der Zeichner von einem Boss merkt. */
    private static final class Mind {
        @Nullable DragonPoser poser;
        @Nullable SerpentPoser serpent;
        final DragonRig rig;
        float pace;
        float at = Float.NaN;

        Mind(DragonRig rig) {
            this.rig = rig;
        }
    }

    private final Map<T, Mind> minds = new WeakHashMap<>();
    private final DragonPoser.Input in = new DragonPoser.Input();
    private final BossLay lay = new BossLay();
    private final BeastShape shape;
    private final DragonMotion motion;
    private final DragonPose pose;
    private final boolean serpent;
    private final int tails;
    private final float size;

    /**
     * @param name   Name seiner Gestalt ({@code beast/boss_NAME.beast})
     * @param motion seine Bewegungen
     * @param size   so viel größer als ein ausgewachsener Drache ist er
     */
    public BossDragonRenderer(EntityRendererProvider.Context context, String name, Supplier<DragonMotion> motion, float size, float shadow) {
        super(context, MODELS.get(new BeastPose(BeastShape.of("boss_" + name)), BeastModel.Layer.BODY), shadow);
        this.shape = BeastShape.of("boss_" + name);
        this.motion = motion.get();
        this.serpent = this.shape.bone("schwanz16") >= 0;
        this.tails = this.serpent ? 16 : 8;
        this.pose = new DragonPose(this.tails);
        this.size = size;
        this.addLayer(new Wings());
        this.addLayer(new Glow());
    }

    @Override
    public BossRenderState createRenderState() {
        return new BossRenderState();
    }

    /** Noch verborgen (z. B. im Eiskristall): auch keinen Schatten werfen. */
    @Override
    protected float getShadowRadius(BossRenderState state) {
        return state.hidden ? 0.0f : super.getShadowRadius(state);
    }

    @Override
    public void extractRenderState(T entity, BossRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        DragonBossRenderer.read(entity, state, partialTicks);
        state.living = !this.serpent;
        if (state.bossState == DragonBossEntity.State.AWAKENING || state.bossState == DragonBossEntity.State.DYING) {
            // er steigt aus dem Boden auf (oder versinkt darin): Dort unten ist es finster, hell ist es erst darüber
            net.minecraft.core.BlockPos.MutableBlockPos at = net.minecraft.core.BlockPos.containing(entity.getLightProbePosition(partialTicks)).mutable();
            for (int i = 0; i < 16 && entity.level().getBlockState(at).isSolidRender(); i++) {
                at.move(net.minecraft.core.Direction.UP);
            }
            state.lightCoords = net.minecraft.util.LightCoordsUtil.getLightCoords(entity.level(), at);
        }
        Mind mind = this.minds.computeIfAbsent(entity, e -> new Mind(new DragonRig(NECKS, this.tails)));
        this.motion.pose(state, this.pose);
        // (der Schwanz der Drachen zieht seiner Bahn schon selbst nach, siehe DragonPoser: Die Federn sehen darum keine Drehung)
        mind.rig.update(state, this.pose, state.ageInTicks / 20.0f, this.serpent ? state.bodyRot : 0.0f, entity.hurtTime);
        state.glow = DragonBossRenderer.glowLevel(state);
        state.hasRedOverlay = false;
        if (this.serpent) {
            if (mind.serpent == null) {
                mind.serpent = new SerpentPoser(this.shape, entity.getUUID().hashCode());
            }
            state.beast = mind.serpent.update(state);
            state.skin = null;
        } else {
            if (mind.poser == null) {
                mind.poser = new DragonPoser(this.shape, entity.getUUID().hashCode());
            }
            state.beast = this.move(entity, state, mind, partialTicks);
            state.skin = new DragonSkin(mind.poser);
        }
        state.beast.glow = Mth.clamp(state.glow, 0.0f, 1.0f);
        state.beast.cull = BeastView.culls();
    }

    /** Wo sein Maul in diesem Bild ist (in der Welt); {@code null}, solange er nicht gezeichnet wurde. */
    public @Nullable Vec3 mouth(DragonBossEntity entity) {
        Mind mind = this.minds.get(entity);
        if (mind == null || this.shape.measures.length < 18) {
            return null;
        }
        float down = -this.shape.measures[16];
        float ahead = -this.shape.measures[17];
        Vector3f at = mind.poser != null ? mind.poser.point("kopf", 0.0f, down, ahead, new Vector3f())
                : mind.serpent != null ? mind.serpent.point("kopf", 0.0f, down, ahead, new Vector3f()) : null;
        if (at == null) {
            return null;
        }
        at.mul(this.size * entity.getScale()).rotateY(-entity.yBodyRot * Mth.DEG_TO_RAD);
        return entity.position().add(at.x, at.y, at.z);
    }

    private BeastPose move(T entity, BossRenderState state, Mind mind, float partialTicks) {
        DragonPoser.Input in = this.in;
        in.time = entity.tickCount + partialTicks;
        in.x = Mth.lerp(partialTicks, entity.xo, entity.getX());
        in.y = Mth.lerp(partialTicks, entity.yo, entity.getY());
        in.z = Mth.lerp(partialTicks, entity.zo, entity.getZ());
        in.yaw = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
        in.scale = this.size * entity.getScale();
        in.air = state.airBlend;
        in.flap = state.flapPhase / Mth.TWO_PI;
        double dx = entity.getX() - entity.xo;
        double dz = entity.getZ() - entity.zo;
        in.speed = (float) Math.sqrt(dx * dx + dz * dz);
        in.climb = (float) (entity.getY() - entity.yo);
        in.bank = state.bank;
        in.pitch = state.flightPitch;
        // wie kräftig er schreitet, weich
        float dt = Float.isNaN(mind.at) ? 0.0f : Mth.clamp(in.time - mind.at, 0.0f, 10.0f);
        mind.at = in.time;
        float wanted = state.airBlend > 0.5f ? 0.0f : Mth.clamp(in.speed / (0.26f * in.scale), 0.0f, 1.0f);
        mind.pace += (wanted - mind.pace) * (1.0f - (float) Math.exp(-dt * 0.35f));
        in.pace = mind.pace;
        in.sit = 0.0f;
        in.sleep = 0.0f;
        in.hurt = 0.0f;
        in.death = 0.0f;
        boolean calm = state.bossState == DragonBossEntity.State.FIGHT && state.deathSeconds <= 0.0f;
        in.lookYaw = calm ? state.yRot : 0.0f;
        in.lookPitch = calm ? state.xRot : 0.0f;
        in.aims = false;
        in.act = calm && state.attack == BossAnims.NONE && state.idleEvent > 0 && state.idleEvent < MOODS.length ? MOODS[state.idleEvent] : null;
        in.since = state.idleTime * 20.0f;
        if (in.extra == null) {
            in.extra = new DragonPoser.Extra();
        }
        this.lay.fill(in.extra, state);
        DragonFooting.fill(in.ground, entity, state.airBlend > 0.3f, in.yaw, in.scale);
        return mind.poser.update(in);
    }

    @Override
    public void submit(BossRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.hidden || state.beast == null) {
            return;
        }
        state.beast.detail(state.distanceToCameraSq, state.scale * this.size * 1.7f);
        this.model = MODELS.get(state.beast, BeastModel.Layer.BODY);
        super.submit(state, poses, collector, camera);
    }

    @Override
    protected RenderType getRenderType(BossRenderState state, boolean visible, boolean seeThrough, boolean outlined) {
        return visible && !seeThrough ? MODELS.body(state.beast) : super.getRenderType(state, visible, seeThrough, outlined);
    }

    @Override
    public Identifier getTextureLocation(BossRenderState state) {
        return state.beast.shape.texture(state.beast.detail);
    }

    @Override
    protected void scale(BossRenderState state, PoseStack poses) {
        poses.scale(this.size, this.size, this.size);
    }

    /** Neigung und Schräglage im Flug macht der Leib selbst; nur die Seeschlange neigt sich im Ganzen. */
    @Override
    protected void setupRotations(BossRenderState state, PoseStack poses, float bodyRot, float entityScale) {
        poses.rotateDegrees(Axis.YP, 180.0f - bodyRot);
        if (this.serpent && (state.flightPitch != 0.0f || state.bank != 0.0f)) {
            poses.translate(0.0f, 1.5f, 0.0f);
            poses.rotateDegrees(Axis.XP, -state.flightPitch);
            poses.rotateDegrees(Axis.ZP, state.bank);
            poses.translate(0.0f, -1.5f, 0.0f);
        }
    }

    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    @Override
    protected AABB getBoundingBoxForCulling(T entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(18.0, 10.0, 18.0);
    }

    private static RenderType skin(BeastShape shape, boolean shine) {
        return SKINS.computeIfAbsent(shape.skinTexture(shine), shine ? RenderTypes::eyes : RenderTypes::entityCutout);
    }

    /** Die Flughaut zwischen den Fingern. */
    private final class Wings extends RenderLayer<BossRenderState, BeastModel<BossRenderState>> {
        Wings() {
            super(BossDragonRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, BossRenderState state, float yRot, float xRot) {
            if (state.isInvisible || state.skin == null) {
                return;
            }
            DragonSkin skin = state.skin;
            BeastShape shape = state.beast.shape;
            int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
            collector.submitCustomGeometry(poses, skin(shape, false), (pose, buffer) -> skin.draw(pose, buffer, light, overlay, -1));
            int alpha = Math.clamp(Math.round(state.beast.glow * 215.0f), 0, 255);
            if (alpha > 3) {
                int color = ARGB.color(alpha, alpha, alpha, alpha);
                collector.order(1).submitCustomGeometry(poses, skin(shape, true), (pose, buffer) -> skin.draw(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, color));
            }
        }
    }

    /** Was an ihm leuchtet: Augen, Rachen, Glut, Funken. */
    private final class Glow extends RenderLayer<BossRenderState, BeastModel<BossRenderState>> {
        Glow() {
            super(BossDragonRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, BossRenderState state, float yRot, float xRot) {
            if (!state.isInvisible) {
                MODELS.shine(state, poses, collector, OverlayTexture.NO_OVERLAY);
            }
        }
    }
}
