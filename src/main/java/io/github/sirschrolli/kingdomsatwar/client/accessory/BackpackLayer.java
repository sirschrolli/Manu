package io.github.sirschrolli.kingdomsatwar.client.accessory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

/**
 * Der Rucksack auf dem Rücken (seit 2.0): sein 3D-Modell (dasselbe wie in der Hand, siehe tools/backpack_models.py), mit der
 * Rückwand am Rücken, oben an den Schultern, etwas kleiner als in der Welt – er geht mit, wenn der Spieler sich bückt oder
 * schleicht. Dazu zwei Schulterriemen, die über die Schultern nach vorn auf die Brust laufen (mit einer kleinen Schnalle), so
 * sieht man auch von vorn, dass er einen Rucksack trägt. Trägt er einen Brustpanzer, sitzt alles ein Pixel weiter außen. Den
 * Umhang verdeckt der Rucksack (er wird dann nicht gezeichnet, siehe {@link AccessoryClient}).
 */
public class BackpackLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Was auf dem Rücken hängt – beim Erfassen des Spielers gesetzt (null: nichts). */
    public static final ContextKey<Back> BACK = new ContextKey<>(KingdomsAtWar.id("accessory_back"));
    public static final ModelLayerLocation STRAPS = new ModelLayerLocation(KingdomsAtWar.id("backpack_straps"), "main");
    private static final Identifier STRAPS_TEXTURE = KingdomsAtWar.id("textures/entity/backpack_straps.png");

    /** Das Modell des Rucksacks und ob es der große ist. */
    public record Back(ItemStackRenderState item, boolean large) {}

    private final ModelPart straps;

    public BackpackLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ModelPart straps) {
        super(parent);
        this.straps = straps;
    }

    /** Die Riemen: je einer vorn über der Brust (2 × 8 × 1) und oben über der Schulter (2 × 1 × 6), Textur 32 × 16. */
    public static LayerDefinition createStraps() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int side = 0; side < 2; side++) {
            float x = side == 0 ? -3.5f : 1.5f;
            root.addOrReplaceChild("front_" + side, CubeListBuilder.create().texOffs(0, 0).addBox(x, 0.0f, -3.0f, 2.0f, 8.0f, 1.0f), PartPose.ZERO);
            root.addOrReplaceChild("top_" + side, CubeListBuilder.create().texOffs(0, 9).addBox(x, -1.0f, -3.0f, 2.0f, 1.0f, 6.0f), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 32, 16);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Back back = state.getRenderData(BACK);
        if (back == null || state.isInvisible || back.item().isEmpty()) {
            return;
        }
        boolean armored = !state.chestEquipment.isEmpty();
        poseStack.pushPose();
        this.getParentModel().body.translateAndRotate(poseStack);
        // die Riemen (über einem Panzer ein Pixel höher und weiter außen)
        poseStack.pushPose();
        if (armored) {
            poseStack.translate(0.0f, -0.0625f, 0.0f);
            // (nicht weiter: Ab 1,34 stehen die Enden der Riemen an Kinn und Nacken aus dem Kopf heraus)
            poseStack.scale(1.0f, 1.0f, 1.31f);
        }
        collector.submitModelPart(this.straps, poseStack, RenderTypes.entityCutout(STRAPS_TEXTURE), light, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
        // Maße der Modelle in Pixeln (tools/backpack_models.py): Mitte der Höhe und Rückwand
        float scale = back.large() ? 0.6f : 0.66f;
        float middleY = back.large() ? 9.0f : 7.75f;
        float backZ = back.large() ? 2.0f : 3.0f;
        // an den Rücken: Mitte etwas über der Körpermitte, Rückwand knapp hinter dem Körper (oder dem Panzer)
        poseStack.translate(0.0f, back.large() ? 0.36f : 0.34f, 0.125f + (armored ? 0.0625f : 0.0f) + 0.01f);
        // das Modell steht im Gegenstandsraum aufrecht: um z drehen (oben bleibt oben, die Vorderseite zeigt nach hinten)
        poseStack.rotateDegrees(Axis.ZP, 180.0f);
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0f, -(middleY - 8.0f) / 16.0f, -(backZ - 8.0f) / 16.0f);
        back.item().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }
}
