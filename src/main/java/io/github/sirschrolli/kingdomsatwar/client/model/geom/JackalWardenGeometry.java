package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Schakalwächters (3.3.3): Menschengestalt mit Schakalkopf (head mit jaw, <seite>_ear, <seite>_lappet), Schurz (kilt), Sichelschwert (khopesh) rechts, Stab (staff) links.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class JackalWardenGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private JackalWardenGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(5, 0).addBox(-4.5F, 0F, -2.5F, 9F, 12F, 5F)
                .texOffs(0, 44).addBox(-5.5F, -0.8F, -3F, 11F, 4F, 6F, new CubeDeformation(-0.3F, -0.4F, -0.1F))
                .texOffs(57, 44).addBox(-5F, 10.3F, -3F, 10F, 2F, 6F, new CubeDeformation(-0.2F, -0.1F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_kilt = p_body.addOrReplaceChild("kilt", CubeListBuilder.create()
                .texOffs(29, 29).addBox(-5F, -0.2F, -3F, 10F, 6F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.25F))
                .texOffs(53, 55).addBox(-2F, -0.2F, -3.35F, 4F, 7F, 1F, new CubeDeformation(-0.4F, -0.16F, -0.3F)),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-3.5F, -7F, -3.5F, 7F, 7F, 7F)
                .texOffs(21, 55).addBox(-2F, -4F, -8.4F, 4F, 3F, 5F, new CubeDeformation(-0.2F, -0.1F, 0F))
                .texOffs(84, 29).addBox(-4F, -6.6F, 2.45F, 8F, 9F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(84, 64).addBox(-1.5F, -0.45F, -4.8F, 3F, 2F, 5F, new CubeDeformation(0F, -0.45F, -0.2F)),
                PartPose.offset(0F, -1.1F, -3.4F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(35, 44).addBox(-1.5F, -6.8F, -1F, 3F, 7F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(-2.3F, -6.8F, -0.4F, -0.0698F, 0F, -0.1396F));
        PartDefinition p_right_lappet = p_head.addOrReplaceChild("right_lappet", CubeListBuilder.create()
                .texOffs(62, 29).addBox(-1F, -0.3F, -1.5F, 2F, 9F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-3.6F, -4.6F, -1F, 0F, 0F, -0.1047F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(46, 44).addBox(-1.5F, -6.8F, -1F, 3F, 7F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(2.3F, -6.8F, -0.4F, -0.0698F, 0F, 0.1396F));
        PartDefinition p_left_lappet = p_head.addOrReplaceChild("left_lappet", CubeListBuilder.create()
                .texOffs(73, 29).addBox(-1F, -0.3F, -1.5F, 2F, 9F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(3.6F, -4.6F, -1F, 0F, 0F, 0.1047F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(34, 0).addBox(-3F, -2F, -2F, 4F, 12F, 4F)
                .texOffs(71, 55).addBox(-3.5F, 1.15F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(90, 44).addBox(-3.5F, 7.2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(-5.6F, 2F, 0F));
        PartDefinition p_khopesh = p_right_arm.addOrReplaceChild("khopesh", CubeListBuilder.create()
                .texOffs(114, 64).addBox(-0.5F, -3F, -0.5F, 1F, 4F, 1F)
                .texOffs(0, 72).addBox(-1F, -3.7F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.3F, -0.1F, -0.3F))
                .texOffs(64, 55).addBox(-0.5F, -9.5F, -1.1F, 1F, 6F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(40, 55).addBox(-0.5F, -12.1F, -3.85F, 1F, 3F, 5F, new CubeDeformation(-0.2F, -0.3F, -0.45F))
                .texOffs(11, 72).addBox(-0.5F, -10.3F, -4F, 1F, 2F, 2F, new CubeDeformation(-0.16F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(-1F, 10F, 0F, -1.4312F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(51, 0).addBox(-1F, -2F, -2F, 4F, 12F, 4F)
                .texOffs(92, 55).addBox(-1.5F, 1.15F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(0, 55).addBox(-1.5F, 7.2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(5.6F, 2F, 0F));
        PartDefinition p_staff = p_left_arm.addOrReplaceChild("staff", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -15F, -0.5F, 1F, 27F, 1F)
                .texOffs(101, 64).addBox(-1F, -17.4F, -2.7F, 2F, 3F, 4F, new CubeDeformation(-0.35F, -0.4F, -0.3F))
                .texOffs(18, 72).addBox(-0.5F, 12F, -1.15F, 1F, 2F, 1F, new CubeDeformation(0F, 0F, -0.15F))
                .texOffs(23, 72).addBox(-0.5F, 12F, 0.15F, 1F, 2F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(1F, 10F, 0F, -0.2094F, 0F, 0F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(68, 0).addBox(-2F, 0F, -2F, 4F, 12F, 4F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(0, 64).addBox(-2.5F, 5.45F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.25F, -0.35F, -0.25F))
                .texOffs(21, 64).addBox(-2.5F, 10.4F, -2.55F, 5F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.05F)),
                PartPose.offset(-2.2F, 12F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(85, 0).addBox(-2F, 0F, -2F, 4F, 12F, 4F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(42, 64).addBox(-2.5F, 5.45F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.25F, -0.35F, -0.25F))
                .texOffs(63, 64).addBox(-2.5F, 10.4F, -2.55F, 5F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.05F)),
                PartPose.offset(2.2F, 12F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
