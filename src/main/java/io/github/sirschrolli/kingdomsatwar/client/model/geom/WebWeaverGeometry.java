package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Netzweberin (3.3.4): Vorderleib (body), Kopf mit acht Augen und langen Klauen (head, <seite>_fang), Seidenballen als Hinterleib (abdomen) mit hängendem Faden (thread), acht lange Beine (<seite>_<paar>_leg, <seite>_<paar>_shin).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class WebWeaverGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private WebWeaverGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-3.5F, -2.5F, -3.9F, 7F, 5F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.1F)),
                PartPose.offset(0F, 16.6F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(57, 22).addBox(-2.5F, -2.1F, -3.6F, 5F, 4F, 4F, new CubeDeformation(-0.2F, -0.1F, -0.2F)),
                PartPose.offset(0F, -0.3F, -3.8F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(76, 22).addBox(-1F, -0.2F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(59, 40).addBox(-0.5F, 2.1F, -1.9F, 1F, 1F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(-1F, 1.3F, -3.2F, -0.5236F, 0F, -0.1396F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(85, 22).addBox(-1F, -0.2F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(66, 40).addBox(-0.5F, 2.1F, -1.9F, 1F, 1F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(1F, 1.3F, -3.2F, -0.5236F, 0F, 0.1396F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.5F, -4.8F, 0.1F, 11F, 9F, 12F, new CubeDeformation(-0.1F, -0.2F, -0.3F))
                .texOffs(85, 0).addBox(-4.5F, -6.1F, 1F, 9F, 2F, 10F, new CubeDeformation(-0.1F, -0.3F, -0.4F))
                .texOffs(34, 22).addBox(-4.5F, -3.8F, 11.3F, 9F, 7F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.3F))
                .texOffs(47, 0).addBox(-6.25F, -3.4F, 2F, 1F, 6F, 8F, new CubeDeformation(-0.05F, 0F, 0F))
                .texOffs(66, 0).addBox(5.25F, -3.4F, 2F, 1F, 6F, 8F, new CubeDeformation(-0.05F, 0F, 0F))
                .texOffs(50, 40).addBox(-1.5F, -0.3F, 12.8F, 3F, 2F, 1F, new CubeDeformation(-0.3F, -0.1F, 0F)),
                PartPose.offsetAndRotation(0F, -0.8F, 2.9F, -0.2793F, 0F, 0F));
        PartDefinition p_thread = p_abdomen.addOrReplaceChild("thread", CubeListBuilder.create()
                .texOffs(29, 22).addBox(-0.5F, 0F, -0.5F, 1F, 9F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 1F, 13.4F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(94, 22).addBox(-9.75F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(-2.9F, 0.6F, -2.6F, 0F, -0.7679F, 0.733F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(73, 40).addBox(-12F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(-9.5F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(0, 35).addBox(-9.75F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(-2.9F, 0.6F, -0.9F, 0F, -0.2793F, 0.733F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(100, 40).addBox(-12F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(-9.5F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(25, 35).addBox(-9.75F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(-2.9F, 0.6F, 0.8F, 0F, 0.2443F, 0.733F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(0, 45).addBox(-12F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(-9.5F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(50, 35).addBox(-9.75F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(-2.9F, 0.6F, 2.4F, 0F, 0.733F, 0.733F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(27, 45).addBox(-12F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(-9.5F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(75, 35).addBox(-0.25F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(2.9F, 0.6F, -2.6F, 0F, 0.7679F, -0.733F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(54, 45).addBox(0F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(9.5F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(100, 35).addBox(-0.25F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(2.9F, 0.6F, -0.9F, 0F, 0.2793F, -0.733F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(81, 45).addBox(0F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(9.5F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-0.25F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(2.9F, 0.6F, 0.8F, 0F, -0.2443F, -0.733F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(0, 48).addBox(0F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(9.5F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(25, 40).addBox(-0.25F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(2.9F, 0.6F, 2.4F, 0F, -0.733F, -0.733F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(27, 48).addBox(0F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(9.5F, 0F, 0F, 0F, 0F, 1.9548F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
