package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Grabwächters (3.2.11): Plattenrüstung, Topfhelm mit Reif, Grabstein als Schild (shield) und Streitkolben (mace), Waffenrock (tabard, tabard_back) und Umhang (cape).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class GraveWardenGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private GraveWardenGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(74, 38).addBox(-4.5F, -3.25F, -3F, 9F, 4F, 6F, new CubeDeformation(0F, -0.25F, -0.4F))
                .texOffs(87, 50).addBox(-5F, -3.65F, -3F, 10F, 2F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.15F)),
                PartPose.offset(0F, 11F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(23, 0).addBox(-5F, -11F, -3F, 10F, 11F, 6F)
                .texOffs(52, 69).addBox(-1.5F, -12.375F, -1.5F, 3F, 2F, 3F, new CubeDeformation(0F, -0.375F, 0F)),
                PartPose.offset(0F, -3F, 0F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-4F, -9F, -4F, 8F, 9F, 8F)
                .texOffs(80, 50).addBox(-1F, -9.2F, -4.65F, 2F, 8F, 1F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(56, 22).addBox(-4.5F, -9.9F, -4.5F, 9F, 2F, 9F, new CubeDeformation(-0.2F, -0.3F, -0.2F))
                .texOffs(43, 76).addBox(-3.6F, -11.15F, -4.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.35F, -0.16F))
                .texOffs(48, 76).addBox(-0.5F, -11.15F, -4.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.35F, -0.16F))
                .texOffs(53, 76).addBox(2.6F, -11.15F, -4.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.35F, -0.16F)),
                PartPose.offset(0F, -11.5F, 0F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(25, 38).addBox(-2F, -1.5F, -2F, 4F, 7F, 4F)
                .texOffs(93, 22).addBox(-3F, -3.25F, -3F, 6F, 5F, 6F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(0, 60).addBox(-3F, -4.3F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-6.5F, -9F, 0F, 0F, 0F, 0.0698F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(46, 50).addBox(-2F, 0F, -2F, 4F, 5F, 4F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(67, 60).addBox(-2.5F, 0.4F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(109, 60).addBox(-1.5F, 4.7F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(0F, 5.5F, 0F, -0.2094F, 0F, 0F));
        PartDefinition p_mace = p_right_forearm.addOrReplaceChild("mace", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-1F, -1F, -11F, 2F, 2F, 13F, new CubeDeformation(-0.4F, -0.4F, 0F))
                .texOffs(105, 69).addBox(-1F, -1F, 0.7F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.3F))
                .texOffs(50, 60).addBox(-2F, -2F, -14.6F, 4F, 4F, 4F, new CubeDeformation(-0.1F, -0.1F, -0.2F))
                .texOffs(65, 69).addBox(-0.5F, -3.4F, -14.1F, 1F, 2F, 3F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(74, 69).addBox(-0.5F, 1.4F, -14.1F, 1F, 2F, 3F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(83, 69).addBox(-3.4F, -0.5F, -14.1F, 2F, 1F, 3F, new CubeDeformation(-0.4F, -0.1F, -0.1F))
                .texOffs(94, 69).addBox(1.4F, -0.5F, -14.1F, 2F, 1F, 3F, new CubeDeformation(-0.4F, -0.1F, -0.1F))
                .texOffs(36, 76).addBox(-0.5F, -0.5F, -15.9F, 1F, 1F, 2F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 6.2F, -0.4F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(42, 38).addBox(-2F, -1.5F, -2F, 4F, 7F, 4F)
                .texOffs(0, 38).addBox(-3F, -3.25F, -3F, 6F, 5F, 6F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(25, 60).addBox(-3F, -4.3F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(6.5F, -9F, 0F, 0F, 0F, -0.0698F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(63, 50).addBox(-2F, 0F, -2F, 4F, 5F, 4F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(88, 60).addBox(-2.5F, 0.4F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(0, 69).addBox(-1.5F, 4.7F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(0F, 5.5F, 0F, -0.2094F, 0F, 0F));
        PartDefinition p_shield = p_left_forearm.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(31, 22).addBox(-6F, -7F, -1.8F, 10F, 13F, 2F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(0, 76).addBox(-5F, -8F, -1.8F, 8F, 1F, 2F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(21, 76).addBox(-3.5F, -8.9F, -1.8F, 5F, 1F, 2F, new CubeDeformation(0F, -0.1F, -0.2F))
                .texOffs(13, 69).addBox(-0.5F, -2F, -0.2F, 2F, 4F, 2F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(1.2F, 3.5F, -2.2F, 0F, -0.1396F, 0F));
        PartDefinition p_cape = p_chest.addOrReplaceChild("cape", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5F, 0F, -0.2F, 10F, 20F, 1F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -10.6F, 3.1F, 0.0873F, 0F, 0F));
        PartDefinition p_tabard = p_body.addOrReplaceChild("tabard", CubeListBuilder.create()
                .texOffs(59, 38).addBox(-3F, -0.25F, -0.75F, 6F, 10F, 1F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offset(0F, -0.5F, -2.9F));
        PartDefinition p_tabard_back = p_body.addOrReplaceChild("tabard_back", CubeListBuilder.create()
                .texOffs(105, 38).addBox(-3F, -0.25F, -0.25F, 6F, 9F, 1F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offset(0F, -0.5F, 2.9F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(89, 0).addBox(-2F, -0.25F, -2F, 4F, 13F, 4F, new CubeDeformation(0F, -0.21F, 0F))
                .texOffs(22, 69).addBox(-2.5F, 4.1F, -2.85F, 5F, 3F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F))
                .texOffs(0, 50).addBox(-2.5F, 9.85F, -3.5F, 5F, 3F, 6F, new CubeDeformation(-0.3F, -0.35F, -0.3F)),
                PartPose.offset(-2.3F, 0.5F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(106, 0).addBox(-2F, -0.25F, -2F, 4F, 13F, 4F, new CubeDeformation(0F, -0.21F, 0F))
                .texOffs(37, 69).addBox(-2.5F, 4.1F, -2.85F, 5F, 3F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F))
                .texOffs(23, 50).addBox(-2.5F, 9.85F, -3.5F, 5F, 3F, 6F, new CubeDeformation(-0.3F, -0.35F, -0.3F)),
                PartPose.offset(2.3F, 0.5F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
