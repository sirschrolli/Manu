package io.github.sirschrolli.kingdomsatwar.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;

/**
 * Der gemeinsame Zeichner aller geformten Wesen (seit 2.0): Er merkt sich für jedes seinen {@link BeastAnimator} (Schritte, Federn, Blicke), wählt die Feinheit
 * nach der Entfernung und zeichnet darüber, was von selbst leuchtet. Wer umfällt, tut es so, wie es seine Bewegung sagt.
 */
public abstract class BeastRenderer<T extends Mob, S extends BeastState> extends MobRenderer<T, S, BeastModel<S>> {
    protected final BeastModels<S> models;
    private final Map<T, BeastAnimator> animators = new WeakHashMap<>();
    private final BeastAnimator.Input in = new BeastAnimator.Input();

    protected BeastRenderer(EntityRendererProvider.Context context, S example, float shadow) {
        this(context, example, new BeastModels<>(state -> state.pose), shadow);
    }

    private BeastRenderer(EntityRendererProvider.Context context, S example, BeastModels<S> models, float shadow) {
        super(context, models.get(example.pose, BeastModel.Layer.BODY), shadow);
        this.models = models;
        this.addLayer(new Glow());
    }

    /** Welche Gestalt es hat. */
    protected abstract BeastShape shape(T mob);

    /** Was es gerade tut (alles, was für jedes Lebewesen gleich ist, steht schon darin). */
    protected abstract void animate(T mob, S state, BeastAnimator.Input in, float partialTicks);

    /** Sein Gedächtnis für Bewegungen (auch für Zusätze, die wissen müssen, wo eine Hand oder das Maul gerade ist). */
    protected BeastAnimator animator(T mob) {
        BeastShape shape = this.shape(mob);
        BeastAnimator animator = this.animators.get(mob);
        if (animator == null || animator.shape != shape) {
            animator = new BeastAnimator(shape, mob.getUUID().hashCode());
            this.animators.put(mob, animator);
        }
        return animator;
    }

    @Override
    public void extractRenderState(T mob, S state, float partialTicks) {
        super.extractRenderState(mob, state, partialTicks);
        BeastView.fill(this.in, mob, state, partialTicks);
        state.burst = false;
        this.animate(mob, state, this.in, partialTicks);
        this.in.scale *= state.size;
        state.pose = this.animator(mob).update(this.in);
        state.pose.cull = BeastView.culls();
        if (state.burst || mob.deathTime > 9) {
            state.hasRedOverlay = false;                                               // (nur kurz rot, nicht die ganze Zeit)
        }
    }

    @Override
    public void submit(S state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        state.pose.detail(state.distanceToCameraSq, state.scale * state.size);
        this.model = this.models.get(state.pose, BeastModel.Layer.BODY);
        super.submit(state, poses, collector, camera);
    }

    @Override
    protected RenderType getRenderType(S state, boolean visible, boolean seeThrough, boolean outlined) {
        return visible && !seeThrough ? this.models.body(state.pose) : super.getRenderType(state, visible, seeThrough, outlined);
    }

    @Override
    public Identifier getTextureLocation(S state) {
        return state.pose.shape.texture(state.pose.detail);
    }

    @Override
    protected void scale(S state, PoseStack poses) {
        poses.scale(state.size, state.size, state.size);
    }

    /** Es fällt, wie es seine Bewegung sagt, und kippt nicht zur Seite. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    /** Was an ihm leuchtet: Augen, Glut, Pilze, Kristalle. */
    private final class Glow extends RenderLayer<S, BeastModel<S>> {
        Glow() {
            super(BeastRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (!state.isInvisible) {
                BeastRenderer.this.models.shine(state, poses, collector, OverlayTexture.NO_OVERLAY);
            }
        }
    }
}
