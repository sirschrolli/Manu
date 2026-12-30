package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModel;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModels;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Kriecher (seit 2.0): elf ganz verschiedene Körper, jeder aus Tausenden kleiner Vierecke geformt ({@link BeastShape}), jeder mit eigenen Bewegungen
 * ({@link BeastAnimator}). Weißes Blinken und die Blitz-Aura kennt man von Minecraft.
 */
public class PlantCreeperRenderer extends MobRenderer<PlantCreeper, PlantCreeperRenderState, BeastModel<PlantCreeperRenderState>> {
    private static final Identifier AURA = Identifier.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final float[] SHADOWS = {0.6f, 0.55f, 0.8f, 0.6f, 0.65f, 0.8f, 0.65f, 0.8f, 0.6f, 0.55f, 0.5f};

    private final BeastModels<PlantCreeperRenderState> models;
    private final Map<PlantCreeper, BeastAnimator> animators = new WeakHashMap<>();
    private final BeastAnimator.Input in = new BeastAnimator.Input();

    public PlantCreeperRenderer(EntityRendererProvider.Context context) {
        this(context, new BeastModels<>(state -> state.pose));
    }

    private PlantCreeperRenderer(EntityRendererProvider.Context context, BeastModels<PlantCreeperRenderState> models) {
        super(context, models.get(new PlantCreeperRenderState().pose, BeastModel.Layer.BODY), 0.6f);
        this.models = models;
        this.addLayer(new Glow());
        this.addLayer(new Aura());
    }

    /** Die Gestalt einer Art. */
    public static BeastShape shape(PlantCreeper.Look look) {
        return BeastShape.of("kriecher_" + look.id());
    }

    @Override
    public PlantCreeperRenderState createRenderState() {
        return new PlantCreeperRenderState();
    }

    @Override
    public void extractRenderState(PlantCreeper mob, PlantCreeperRenderState state, float partialTicks) {
        super.extractRenderState(mob, state, partialTicks);
        PlantCreeper.Look look = mob.getLook();
        CreeperAct act = mob.act();
        state.look = look.ordinal();
        state.swelling = mob.getSwelling(partialTicks);
        state.isPowered = mob.isPowered();
        state.burst = act == CreeperAct.BURST;
        BeastShape shape = shape(look);
        BeastAnimator animator = this.animators.get(mob);
        if (animator == null || animator.shape != shape) {
            animator = new BeastAnimator(shape, mob.getUUID().hashCode());
            this.animators.put(mob, animator);
        }
        BeastAnimator.Input in = this.in;
        BeastView.fill(in, mob, state, partialTicks);
        in.act = act.clip(look.id());
        in.since = mob.actTime(partialTicks);
        in.byWay = act == CreeperAct.RUSH;
        in.swell = state.burst ? 0.0f : state.swelling;
        in.burst = state.burst ? in.since : -1.0f;
        in.stares = act != CreeperAct.NONE || mob.isAggressive();
        in.swims = look == PlantCreeper.Look.KUESTE && mob.isInWater() && !mob.onGround();
        in.runAt = 0.135f;
        state.pose = animator.update(in);
        state.pose.cull = BeastView.culls();
        if (state.burst || mob.deathTime > 9) {
            state.hasRedOverlay = false;                                               // (nur kurz rot, nicht die ganze Zeit)
        }
    }

    @Override
    public void submit(PlantCreeperRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        state.pose.detail(state.distanceToCameraSq, state.scale);
        this.model = this.models.get(state.pose, BeastModel.Layer.BODY);
        super.submit(state, poses, collector, camera);
    }

    @Override
    protected RenderType getRenderType(PlantCreeperRenderState state, boolean visible, boolean seeThrough, boolean outlined) {
        return visible && !seeThrough ? this.models.body(state.pose) : super.getRenderType(state, visible, seeThrough, outlined);
    }

    @Override
    public Identifier getTextureLocation(PlantCreeperRenderState state) {
        return state.pose.shape.texture(state.pose.detail);
    }

    /** Das Blinken kurz vor dem Knall. */
    @Override
    protected float getWhiteOverlayProgress(PlantCreeperRenderState state) {
        float swell = state.burst ? 0.0f : state.swelling;
        return (int) (swell * 10.0f) % 2 == 0 ? 0.0f : Mth.clamp(swell, 0.5f, 1.0f);
    }

    /** Er fällt, wie es seine Bewegung sagt, und kippt nicht zur Seite. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    @Override
    protected float getShadowRadius(PlantCreeperRenderState state) {
        return state.burst ? 0.0f : SHADOWS[Mth.clamp(state.look, 0, SHADOWS.length - 1)] * state.scale;
    }

    /** Hörner, Ranken und fliegende Teile ragen über seinen Kasten hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(PlantCreeper mob, float partialTicks) {
        return super.getBoundingBoxForCulling(mob, partialTicks).inflate(mob.bursting() ? 4.0 : 1.0, mob.bursting() ? 2.5 : 0.7, mob.bursting() ? 4.0 : 1.0);
    }

    /** Was an ihm leuchtet: Augen, Glut, Pilze, Kristalle. */
    private final class Glow extends RenderLayer<PlantCreeperRenderState, BeastModel<PlantCreeperRenderState>> {
        Glow() {
            super(PlantCreeperRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, PlantCreeperRenderState state, float yRot, float xRot) {
            if (!state.isInvisible) {
                PlantCreeperRenderer.this.models.shine(state, poses, collector, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    /** Vom Blitz getroffen: Funken ziehen über den ganzen Körper. */
    private final class Aura extends RenderLayer<PlantCreeperRenderState, BeastModel<PlantCreeperRenderState>> {
        Aura() {
            super(PlantCreeperRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, PlantCreeperRenderState state, float yRot, float xRot) {
            if (state.isPowered && !state.burst) {
                float t = state.ageInTicks * 0.01f;
                collector.order(1).submitModel(PlantCreeperRenderer.this.models.get(state.pose, BeastModel.Layer.AURA), state, poses, RenderTypes.energySwirl(AURA, t % 1.0f, t % 1.0f), light,
                        OverlayTexture.NO_OVERLAY, 0xFF808080, null, state.outlineColor);
            }
        }
    }
}
