package io.github.sirschrolli.kingdomsatwar.client.renderer.tomb;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.GlowLayer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.MooslingRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.TombBossEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Renderer der Herren des Sandgrabs (3.3.3): Textur und Leucht-Textur unter {@code textures/entity/<name>/}; die Augen (und beim
 * Pharao die Kobra) bleiben auch im Finstern hell.
 */
public class TombBossRenderer<T extends TombBossEntity> extends MobRenderer<T, TombBossRenderState, EntityModel<TombBossRenderState>> {
    private final Identifier texture;
    /** Nur bei den Spinnen des Nests (Ritter, Königin): der Moosling im Arachnophobie-Modus (seit 1.0 Beta 2). */
    private final @Nullable MooslingRenderer<T> moosling;

    public TombBossRenderer(EntityRendererProvider.Context context, EntityModel<TombBossRenderState> model, float shadow, String name) {
        this(context, model, shadow, name, null);
    }

    public TombBossRenderer(EntityRendererProvider.Context context, EntityModel<TombBossRenderState> model, float shadow, String name,
            MooslingRenderer.@Nullable Kind moosling) {
        super(context, model, shadow);
        this.texture = KingdomsAtWar.id("textures/entity/" + name + "/" + name + ".png");
        RenderType glow = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/" + name + "/" + name + "_glow.png"));
        this.addLayer(new GlowLayer<>(this, state -> glow));
        this.moosling = moosling == null ? null : new MooslingRenderer<>(context, moosling);
    }

    @Override
    public void submit(TombBossRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (this.moosling != null && MooslingRenderer.active()) {
            this.moosling.submit(state, poseStack, collector, camera);
            return;
        }
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(TombBossRenderState state) {
        return this.texture;
    }

    @Override
    public TombBossRenderState createRenderState() {
        return new TombBossRenderState();
    }

    @Override
    public void extractRenderState(T entity, TombBossRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.swing.copyFrom(entity.swingAnimation);
        state.awake = entity.isAwake();
        state.enraged = entity.isEnraged();
        state.special = entity.special();
        state.specialTicks = entity.specialTicks(partialTicks);
        state.wake = Anim.follow(entity, 0, state.awake ? 1.0f : 0.0f, state.ageInTicks, 8.0f);
    }
}
