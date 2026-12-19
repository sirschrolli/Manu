package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Schlickkraken (3.2.11): Kopf mit Augen, geneigter Mantel (mantle), acht Arme (tentacle_0..7 mit tentacle_<k>_tip).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SiltKrakenGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 96;

    private SiltKrakenGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(31, 0).addBox(-3.5F, -3.4F, -3.6F, 7F, 5F, 7F, new CubeDeformation(-0.3F, -0.4F, -0.2F)),
                PartPose.offset(0F, 19F, 0F));
        PartDefinition p_mantle = p_body.addOrReplaceChild("mantle", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -7.8F, -3.2F, 8F, 8F, 7F, new CubeDeformation(-0.4F, -0.2F, 0F))
                .texOffs(60, 0).addBox(-3F, -10F, -2.2F, 6F, 3F, 5F, new CubeDeformation(-0.4F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, -2.6F, 0.6F, -0.4189F, 0F, 0F));
        PartDefinition p_tentacle_0 = p_body.addOrReplaceChild("tentacle_0", CubeListBuilder.create()
                .texOffs(83, 0).addBox(-1F, -1F, -0.3F, 2F, 2F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(0.9184F, 0.9F, 2.2173F, -0.5236F, 0.3927F, 0F));
        PartDefinition p_tentacle_0_tip = p_tentacle_0.addOrReplaceChild("tentacle_0_tip", CubeListBuilder.create()
                .texOffs(102, 16).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.2F, 0.4538F, 0F, 0F));
        PartDefinition p_tentacle_1 = p_body.addOrReplaceChild("tentacle_1", CubeListBuilder.create()
                .texOffs(100, 0).addBox(-1F, -1F, -0.3F, 2F, 2F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(2.2173F, 0.9F, 0.9184F, -0.5236F, 1.1781F, 0F));
        PartDefinition p_tentacle_1_tip = p_tentacle_1.addOrReplaceChild("tentacle_1_tip", CubeListBuilder.create()
                .texOffs(0, 25).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.2F, 0.4538F, 0F, 0F));
        PartDefinition p_tentacle_2 = p_body.addOrReplaceChild("tentacle_2", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(2.2173F, 0.9F, -0.9184F, -0.5236F, 1.9635F, 0F));
        PartDefinition p_tentacle_2_tip = p_tentacle_2.addOrReplaceChild("tentacle_2_tip", CubeListBuilder.create()
                .texOffs(15, 25).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.2F, 0.4538F, 0F, 0F));
        PartDefinition p_tentacle_3 = p_body.addOrReplaceChild("tentacle_3", CubeListBuilder.create()
                .texOffs(17, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(0.9184F, 0.9F, -2.2173F, -0.5236F, 2.7489F, 0F));
        PartDefinition p_tentacle_3_tip = p_tentacle_3.addOrReplaceChild("tentacle_3_tip", CubeListBuilder.create()
                .texOffs(30, 25).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.2F, 0.4538F, 0F, 0F));
        PartDefinition p_tentacle_4 = p_body.addOrReplaceChild("tentacle_4", CubeListBuilder.create()
                .texOffs(34, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(-0.9184F, 0.9F, -2.2173F, -0.5236F, 3.5343F, 0F));
        PartDefinition p_tentacle_4_tip = p_tentacle_4.addOrReplaceChild("tentacle_4_tip", CubeListBuilder.create()
                .texOffs(45, 25).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.2F, 0.4538F, 0F, 0F));
        PartDefinition p_tentacle_5 = p_body.addOrReplaceChild("tentacle_5", CubeListBuilder.create()
                .texOffs(51, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(-2.2173F, 0.9F, -0.9184F, -0.5236F, 4.3197F, 0F));
        PartDefinition p_tentacle_5_tip = p_tentacle_5.addOrReplaceChild("tentacle_5_tip", CubeListBuilder.create()
                .texOffs(60, 25).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.2F, 0.4538F, 0F, 0F));
        PartDefinition p_tentacle_6 = p_body.addOrReplaceChild("tentacle_6", CubeListBuilder.create()
                .texOffs(68, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(-2.2173F, 0.9F, 0.9184F, -0.5236F, 5.1051F, 0F));
        PartDefinition p_tentacle_6_tip = p_tentacle_6.addOrReplaceChild("tentacle_6_tip", CubeListBuilder.create()
                .texOffs(75, 25).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.2F, 0.4538F, 0F, 0F));
        PartDefinition p_tentacle_7 = p_body.addOrReplaceChild("tentacle_7", CubeListBuilder.create()
                .texOffs(85, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(-0.9184F, 0.9F, 2.2173F, -0.5236F, 5.8905F, 0F));
        PartDefinition p_tentacle_7_tip = p_tentacle_7.addOrReplaceChild("tentacle_7_tip", CubeListBuilder.create()
                .texOffs(90, 25).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.2F, 0.4538F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
