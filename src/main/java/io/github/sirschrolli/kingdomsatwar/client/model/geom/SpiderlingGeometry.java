package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Spinnlings (3.3.4): Vorderleib (body), Kopf mit acht Augen und Klauen (head, <seite>_fang), runder Hinterleib mit Spinnwarzen (abdomen), acht dünne Beine (<seite>_<paar>_leg, <seite>_<paar>_shin).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SpiderlingGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;

    private SpiderlingGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(25, 0).addBox(-2F, -1.5F, -2.6F, 4F, 3F, 5F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 20.4F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 12).addBox(-2F, -1.65F, -2.7F, 4F, 3F, 3F, new CubeDeformation(-0.4F, -0.15F, -0.2F)),
                PartPose.offset(0F, -0.2F, -2.3F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(28, 12).addBox(-0.5F, -0.25F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.1F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(-0.7F, 0.9F, -2.3F, -0.4189F, 0F, -0.1047F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(33, 12).addBox(-0.5F, -0.25F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.1F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(0.7F, 0.9F, -2.3F, -0.4189F, 0F, 0.1047F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -2.7F, 0.2F, 6F, 5F, 6F, new CubeDeformation(-0.1F, -0.1F, 0F))
                .texOffs(44, 0).addBox(-2.5F, -3.4F, 0.7F, 5F, 1F, 5F, new CubeDeformation(-0.3F, -0.1F, -0.2F))
                .texOffs(15, 12).addBox(-2.5F, -2.3F, 6F, 5F, 4F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.1F))
                .texOffs(26, 28).addBox(-1F, -0.2F, 6.65F, 2F, 1F, 1F, new CubeDeformation(-0.4F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, -0.4F, 1.9F, -0.3142F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(45, 22).addBox(-4.65F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-1.8F, 0.4F, -1.5F, 0F, -0.6632F, 0.6981F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(38, 12).addBox(-5.85F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(-4.3F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(0, 25).addBox(-4.65F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-1.8F, 0.4F, -0.5F, 0F, -0.2443F, 0.6981F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(0, 19).addBox(-5.85F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(-4.3F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(13, 25).addBox(-4.65F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-1.8F, 0.4F, 0.5F, 0F, 0.2094F, 0.6981F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(15, 19).addBox(-5.85F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(-4.3F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(26, 25).addBox(-4.65F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-1.8F, 0.4F, 1.4F, 0F, 0.6632F, 0.6981F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(30, 19).addBox(-5.85F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(-4.3F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(39, 25).addBox(-0.35F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(1.8F, 0.4F, -1.5F, 0F, 0.6632F, -0.6981F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(45, 19).addBox(-0.15F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(4.3F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(52, 25).addBox(-0.35F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(1.8F, 0.4F, -0.5F, 0F, 0.2443F, -0.6981F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-0.15F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(4.3F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(0, 28).addBox(-0.35F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(1.8F, 0.4F, 0.5F, 0F, -0.2094F, -0.6981F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(15, 22).addBox(-0.15F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(4.3F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(13, 28).addBox(-0.35F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(1.8F, 0.4F, 1.4F, 0F, -0.6632F, -0.6981F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(30, 22).addBox(-0.15F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(4.3F, 0F, 0F, 0F, 0F, 1.9548F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
