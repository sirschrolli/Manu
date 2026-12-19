package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Frostgeists (3.2.11): Leib aus Eisschollen mit blauem Herz, Schulterkristalle, Krone aus Eiszapfen, Eiskrallen, Schneetreiben (tail, tail_low, tail_tip) und drei kreisende Splitter (orbit).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class FrostSpiritGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private FrostSpiritGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(13, 15).addBox(-3F, -1.5F, -2F, 6F, 3F, 4F),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -9F, -2.5F, 8F, 9F, 5F)
                .texOffs(0, 24).addBox(-2F, -7.6F, -3.2F, 4F, 4F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, -1.5F, 0F, 0.1047F, 0F, 0F));
        PartDefinition p_right_shoulder = p_chest.addOrReplaceChild("right_shoulder", CubeListBuilder.create()
                .texOffs(110, 0).addBox(-1.5F, -4.75F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(-3.6F, -8.6F, 0F, 0F, 0F, -0.4887F));
        PartDefinition p_right_shoulder_small = p_chest.addOrReplaceChild("right_shoulder_small", CubeListBuilder.create()
                .texOffs(11, 24).addBox(-1F, -3F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offsetAndRotation(-4.2F, -7.6F, 1.4F, -0.3491F, 0F, -0.8378F));
        PartDefinition p_left_shoulder = p_chest.addOrReplaceChild("left_shoulder", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-1.5F, -4.75F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(3.6F, -8.6F, 0F, 0F, 0F, 0.4887F));
        PartDefinition p_left_shoulder_small = p_chest.addOrReplaceChild("left_shoulder_small", CubeListBuilder.create()
                .texOffs(20, 24).addBox(-1F, -3F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offsetAndRotation(4.2F, -7.6F, 1.4F, -0.3491F, 0F, 0.8378F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.5F, -5.7F, -2.6F, 5F, 6F, 5F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offset(0F, -9F, -0.3F));
        PartDefinition p_crown_0 = p_head.addOrReplaceChild("crown_0", CubeListBuilder.create()
                .texOffs(34, 15).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, -5.2F, -0.2F, -0.2094F, 0F, 0F));
        PartDefinition p_crown_1 = p_head.addOrReplaceChild("crown_1", CubeListBuilder.create()
                .texOffs(72, 15).addBox(-1F, -3.8F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(-1.9F, -5.2F, 0.37F, -0.1396F, 0F, -0.2793F));
        PartDefinition p_crown_2 = p_head.addOrReplaceChild("crown_2", CubeListBuilder.create()
                .texOffs(81, 15).addBox(-1F, -3.8F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(1.9F, -5.2F, 0.37F, -0.1396F, 0F, 0.2793F));
        PartDefinition p_crown_3 = p_head.addOrReplaceChild("crown_3", CubeListBuilder.create()
                .texOffs(29, 24).addBox(-1F, -2.7F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-2.4F, -5.2F, 0.52F, 0.1047F, 0F, -0.5934F));
        PartDefinition p_crown_4 = p_head.addOrReplaceChild("crown_4", CubeListBuilder.create()
                .texOffs(38, 24).addBox(-1F, -2.7F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(2.4F, -5.2F, 0.52F, 0.1047F, 0F, 0.5934F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(48, 0).addBox(-1.5F, -1F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.3F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(-4.6F, -7.6F, 0F, -0.4887F, 0F, 0.1745F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(43, 15).addBox(-1F, 0F, -1F, 2F, 5F, 2F)
                .texOffs(47, 24).addBox(-1.2F, 4.5F, -1.1F, 1F, 4F, 1F, new CubeDeformation(-0.16F, -0.3F, -0.2F))
                .texOffs(117, 15).addBox(-0.5F, 4.4F, 0.1F, 1F, 5F, 1F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(52, 24).addBox(0.2F, 4.5F, -1.1F, 1F, 4F, 1F, new CubeDeformation(-0.16F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, 5.6F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(61, 0).addBox(-1.5F, -1F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.3F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(4.6F, -7.6F, 0F, -0.4887F, 0F, -0.1745F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(52, 15).addBox(-1F, 0F, -1F, 2F, 5F, 2F)
                .texOffs(57, 24).addBox(-1.2F, 4.5F, -1.1F, 1F, 4F, 1F, new CubeDeformation(-0.16F, -0.3F, -0.2F))
                .texOffs(122, 15).addBox(-0.5F, 4.4F, 0.1F, 1F, 5F, 1F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(62, 24).addBox(0.2F, 4.5F, -1.1F, 1F, 4F, 1F, new CubeDeformation(-0.16F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, 5.6F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(74, 0).addBox(-3F, 0F, -2F, 6F, 5F, 4F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(0F, 1.2F, 0F));
        PartDefinition p_tail_low = p_tail.addOrReplaceChild("tail_low", CubeListBuilder.create()
                .texOffs(95, 0).addBox(-2F, -0.25F, -1.5F, 4F, 5F, 3F, new CubeDeformation(0F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(0F, 4.8F, 0F, 0.1396F, 0F, 0F));
        PartDefinition p_tail_tip = p_tail_low.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(61, 15).addBox(-1.5F, -0.25F, -1F, 3F, 4F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(0F, 4.3F, 0.2F, 0.2094F, 0F, 0F));
        PartDefinition p_orbit = p_body.addOrReplaceChild("orbit", CubeListBuilder.create()
                .texOffs(90, 15).addBox(6.5F, -3F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(99, 15).addBox(-4.75F, -1F, 5.5F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(108, 15).addBox(-4.75F, -4.5F, -7.5F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offset(0F, -4F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
