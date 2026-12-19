package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.BasiliskModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.Basilisk;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Der Basilisk (3.4.0): Augen und Kronenspitzen glühen (beim Blick doppelt so hell); hat ihn sein eigener Blick getroffen, ist er aus
 * grauem Stein (eigene Haut, ohne Leuchten) und seine Haltung steht still.
 */
public class BasiliskRenderer extends MobRenderer<Basilisk, CreatureRenderState, BasiliskModel> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/basilisk/basilisk.png");
    private static final Identifier STONE = KingdomsAtWar.id("textures/entity/basilisk/basilisk_stone.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/basilisk/basilisk_glow.png"));

    public BasiliskRenderer(EntityRendererProvider.Context context) {
        super(context, new BasiliskModel(context.bakeLayer(ModModelLayers.BASILISK)), 1.1f);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
                if (state.stone) {
                    return;
                }
                super.submit(poseStack, collector, light, state, yRot, xRot);
                if (state.spread > 0.5f) {
                    super.submit(poseStack, collector, light, state, yRot, xRot);
                }
            }

            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return state.stone ? STONE : TEXTURE;
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new CreatureRenderState();
    }

    @Override
    public void extractRenderState(Basilisk entity, CreatureRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attack.copyFrom(entity.biteAnimation);
        state.spread = entity.spread(partialTicks);
        state.stone = entity.isStone();
        if (state.stone && entity.stoneAge() >= 0) {
            // als Stein steht die Haltung still: die Zeit hält an, er schreitet nicht
            state.ageInTicks = entity.stoneAge();
            state.walkAnimationSpeed = 0.0f;
        }
    }
}
