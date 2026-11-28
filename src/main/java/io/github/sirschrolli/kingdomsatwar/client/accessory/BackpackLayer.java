package io.github.sirschrolli.kingdomsatwar.client.accessory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.context.ContextKey;

/**
 * Der Rucksack auf dem Rücken (seit 2.0): sein 3D-Modell (dasselbe wie in der Hand, siehe tools/backpack_models.py), mit der
 * Rückwand am Rücken, oben an den Schultern, etwas kleiner als in der Welt – er geht mit, wenn der Spieler sich bückt oder
 * schleicht. Trägt er einen Brustpanzer, sitzt der Rucksack ein Pixel weiter außen. Den Umhang verdeckt der Rucksack
 * (er wird dann nicht gezeichnet, siehe {@link AccessoryClient}).
 */
public class BackpackLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Was auf dem Rücken hängt – beim Erfassen des Spielers gesetzt (null: nichts). */
    public static final ContextKey<Back> BACK = new ContextKey<>(KingdomsAtWar.id("accessory_back"));

    /** Das Modell des Rucksacks und ob es der große ist. */
    public record Back(ItemStackRenderState item, boolean large) {}

    public BackpackLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Back back = state.getRenderData(BACK);
        if (back == null || state.isInvisible || back.item().isEmpty()) {
            return;
        }
        // Maße der Modelle in Pixeln (tools/backpack_models.py): Mitte der Höhe und Rückwand
        float scale = back.large() ? 0.6f : 0.66f;
        float middleY = back.large() ? 9.0f : 7.75f;
        float backZ = back.large() ? 2.0f : 3.0f;
        boolean armored = !state.chestEquipment.isEmpty();
        poseStack.pushPose();
        this.getParentModel().body.translateAndRotate(poseStack);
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
