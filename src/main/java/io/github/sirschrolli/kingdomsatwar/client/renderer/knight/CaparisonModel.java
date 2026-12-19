package io.github.sirschrolli.kingdomsatwar.client.renderer.knight;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.model.animal.equine.AbstractEquineModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.MeshTransformer;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.util.Mth;

/**
 * Die Schabracke (seit 2.5.1): vier Tuchbahnen am Rumpf des Pferdes – links und rechts vom Rücken bis über die Knie, vorn vor der
 * Brust, hinten über der Kruppe (der Schweif kommt durch den Schlitz). Das Skelett ist das des Pferdes von Minecraft, also gehen sie
 * mit, auch wenn das Pferd steigt. Die Seitenbahnen hängen zwischen Rossharnisch und Sattel (der Sattel liegt darauf); vorn und
 * hinten schwingen die Bahnen mit den Beinen (sonst stießen die Knie hindurch), im Galopp weht die hintere nach hinten.
 */
public class CaparisonModel extends AbstractEquineModel<EquineRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(KingdomsAtWar.id("horse"), "caparison");

    private final ModelPart left;
    private final ModelPart right;
    private final ModelPart front;
    private final ModelPart back;

    public CaparisonModel(ModelPart root) {
        super(root);
        this.left = this.body.getChild("caparison_left");
        this.right = this.body.getChild("caparison_right");
        this.front = this.body.getChild("caparison_front");
        this.back = this.body.getChild("caparison_back");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0f, 11.0f, 5.0f));
        body.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, -5.0f, 2.0f, 0.5236f, 0.0f, 0.0f));
        // die Seitenbahnen: außen am Harnisch (5,05), innen am Sattel (5,5) – also dazwischen, ganz dünn
        CubeDeformation thin = new CubeDeformation(-0.4f, 0.0f, 0.0f);
        body.addOrReplaceChild("caparison_left", CubeListBuilder.create().texOffs(0, 0)
                .addBox(0.0f, 0.0f, -17.5f, 1.0f, 16.0f, 23.0f, thin), PartPose.offset(4.85f, -8.2f, 0.0f));
        body.addOrReplaceChild("caparison_right", CubeListBuilder.create().texOffs(0, 0).mirror()
                .addBox(-1.0f, 0.0f, -17.5f, 1.0f, 16.0f, 23.0f, thin), PartPose.offset(-4.85f, -8.2f, 0.0f));
        // vorn und hinten: etwas breiter als der Rumpf, damit sie die Seitenbahnen überdecken
        CubeDeformation flat = new CubeDeformation(0.0f, 0.0f, -0.35f);
        body.addOrReplaceChild("caparison_front", CubeListBuilder.create().texOffs(0, 40)
                .addBox(-5.5f, 0.0f, -1.0f, 11.0f, 13.0f, 1.0f, flat), PartPose.offset(0.0f, -5.0f, -17.2f));
        body.addOrReplaceChild("caparison_back", CubeListBuilder.create().texOffs(48, 0)
                .addBox(-5.5f, 0.0f, 0.0f, 11.0f, 15.0f, 1.0f, flat), PartPose.offset(0.0f, -7.5f, 5.2f));
        // das übrige Skelett (leer): nur damit Kopf, Beine und Schweif wie beim Pferd mitgehen
        root.addOrReplaceChild("head_parts", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 4.0f, -12.0f, 0.5236f, 0.0f, 0.0f));
        root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create(), PartPose.offset(4.0f, 14.0f, 7.0f));
        root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create(), PartPose.offset(-4.0f, 14.0f, 7.0f));
        root.addOrReplaceChild("left_front_leg", CubeListBuilder.create(), PartPose.offset(4.0f, 14.0f, -10.0f));
        root.addOrReplaceChild("right_front_leg", CubeListBuilder.create(), PartPose.offset(-4.0f, 14.0f, -10.0f));
        // so groß wie das Pferd und sein Harnisch (beide wie bei Minecraft um ein Zehntel vergrößert)
        return LayerDefinition.create(mesh, 128, 64).apply(MeshTransformer.scaling(1.1f));
    }

    @Override
    public void setupAnim(EquineRenderState state) {
        super.setupAnim(state);
        float speed = state.walkAnimationSpeed;
        float swing = Mth.cos(state.walkAnimationPos * 0.6662f);
        float breeze = Mth.sin(state.ageInTicks * 0.08f) * 0.02f;
        // vorn schwingt die Bahn mit dem Bein, das gerade vorgreift; hinten mit dem, das ausschreitet (und im Galopp weht sie).
        // Steigt das Pferd, hängen beide Bahnen nach unten (der Rumpf kippt um 45°, das Tuch nicht)
        float standing = state.standAnimation;
        float frontFollow = Math.min(0.0f, Math.min(this.leftFrontLeg.xRot, this.rightFrontLeg.xRot)) * 0.85f;
        float backFollow = Math.max(0.0f, Math.max(this.leftHindLeg.xRot, this.rightHindLeg.xRot)) * 0.85f + speed * 0.25f;
        this.front.xRot = (1.0f - standing) * frontFollow + standing * 0.75f + breeze;
        this.back.xRot = (1.0f - standing) * backFollow + standing * 0.75f - breeze;
        // die Seiten schwingen im Takt leicht nach außen
        float side = 0.03f + speed * (0.06f + 0.05f * Math.abs(swing));
        this.left.zRot = -side - breeze;
        this.right.zRot = side + breeze;
    }
}
