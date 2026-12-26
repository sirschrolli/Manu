package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.MimicModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.ChestType;

/**
 * Die Mimik (3.4.1): Die Truhe ist die Truhe von Minecraft – ihr Modell mit ihrer Textur (auch der weihnachtlichen, wenn die Truhen
 * sie tragen, und der eines Texturenpakets), genau so gedreht und mit demselben Deckel – darum gleicht die schlafende Mimik jeder
 * anderen Truhe aufs Haar, ohne Schatten. Erwacht sitzt sie auf ihren Beinen; im offenen Maul glühen zwei gelbe Augen.
 */
public class MimicRenderer extends MobRenderer<Mimic, CreatureRenderState, MimicModel> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/mimic/mimic.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/mimic/mimic_glow.png"));

    public MimicRenderer(EntityRendererProvider.Context context) {
        super(context, new MimicModel(context.bakeLayer(ModModelLayers.MIMIC)), 0.45f);
        this.addLayer(new ChestShell(this, new ChestModel(context.bakeLayer(ModelLayers.CHEST)), context.getSprites()));
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
                if (state.lid > 0.2f) {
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
        return TEXTURE;
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new CreatureRenderState();
    }

    @Override
    public void extractRenderState(Mimic entity, CreatureRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.lid = entity.lid(partialTicks);
        state.legs = entity.legs(partialTicks);
        state.disguised = entity.isDisguised();
    }

    /** Eine Truhe wirft keinen Schatten. */
    @Override
    protected float getShadowRadius(CreatureRenderState state) {
        return super.getShadowRadius(state) * state.legs;
    }

    /** Die Truhe von Minecraft, in der Lage des Leibs (Modellraum: y nach unten, vorn -z, Boden bei 24 Pixeln). */
    private static final class ChestShell extends RenderLayer<CreatureRenderState, MimicModel> {
        private final ChestModel chest;
        private final SpriteGetter sprites;

        ChestShell(RenderLayerParent<CreatureRenderState, MimicModel> parent, ChestModel chest, SpriteGetter sprites) {
            super(parent);
            this.chest = chest;
            this.sprites = sprites;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            poseStack.pushPose();
            this.getParentModel().root().translateAndRotate(poseStack);
            this.getParentModel().body().translateAndRotate(poseStack);
            // Truhe (Block: y nach oben, vorn +z, Ecke bei 0) → Modell: x - 8, 24 - y, 8 - z
            poseStack.translate(-0.5f, 1.5f, 0.5f);
            poseStack.rotate(Axis.XP.rotationDegrees(180.0f));
            SpriteId sprite = (ChestRenderer.xmasTextures() ? Sheets.CHEST_CHRISTMAS : Sheets.CHEST_REGULAR).select(ChestType.SINGLE);
            collector.submitModel(this.chest, state.lid, poseStack, light, LivingEntityRenderer.getOverlayCoords(state, 0.0f), -1, sprite,
                    this.sprites, state.outlineColor);
            poseStack.popPose();
        }
    }
}
