package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Nekromanten Malachor (3.5.0): Robe mit Rippenpanzer, Gürtel, Seelengefäß und hohem Kragen (body), Umhang (cape), Kopf mit Kapuze, Kapuzenzipfel und Bart (head, hood_tip, hood_tip2), Knochenkrone (crown_0..crown_4), Arme mit Schulterschädeln und weiten Ärmeln (<seite>_arm, <seite>_forearm; links die Knochenhand), der Totenstab mit gehörntem Schädel und grünem Feuer (staff, horn_<l/r>, horn_<l/r>_tip, flame), Beine (<seite>_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class NecromancerGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private NecromancerGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(19, 35).addBox(-1.5F, -0.2F, -1.5F, 3F, 11F, 3F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(108, 52).addBox(-1.5F, 10.2F, -3.5F, 3F, 2F, 5F, new CubeDeformation(0F, -0.2F, -0.3F)),
                PartPose.offset(-1.9F, 12F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(32, 35).addBox(-1.5F, -0.2F, -1.5F, 3F, 11F, 3F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(0, 62).addBox(-1.5F, 10.2F, -3.5F, 3F, 2F, 5F, new CubeDeformation(0F, -0.2F, -0.3F)),
                PartPose.offset(1.9F, 12F, 0F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(65, 0).addBox(-4F, -12F, -2.5F, 8F, 12F, 5F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(32, 0).addBox(-5F, -0.7F, -3F, 10F, 12F, 6F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(34, 52).addBox(-4.5F, -1.65F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.1F, -0.25F, -0.4F))
                .texOffs(98, 70).addBox(-1.5F, -2.2F, -3.3F, 3F, 3F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.25F))
                .texOffs(65, 52).addBox(-3.5F, -11.1F, -2.925F, 7F, 7F, 1F, new CubeDeformation(-0.2F, -0.1F, -0.225F))
                .texOffs(85, 62).addBox(-5F, -14.8F, 1.6F, 10F, 5F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.1F))
                .texOffs(46, 70).addBox(2.7F, -0.5F, -3.6F, 2F, 3F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition p_cape = p_body.addOrReplaceChild("cape", CubeListBuilder.create()
                .texOffs(9, 0).addBox(-5F, -0.1F, -0.2F, 10F, 23F, 1F, new CubeDeformation(-0.2F, -0.1F, -0.2F)),
                PartPose.offsetAndRotation(0F, -11.6F, 2.5F, 0.0873F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(45, 35).addBox(-3F, -7F, -3F, 6F, 7F, 6F)
                .texOffs(73, 70).addBox(-1F, -0.9F, -3.35F, 2F, 4F, 1F, new CubeDeformation(0F, -0.1F, -0.05F))
                .texOffs(96, 35).addBox(-4F, -8.6F, -3.8F, 8F, 2F, 8F, new CubeDeformation(0.04F, -0.2F, 0F))
                .texOffs(92, 0).addBox(-4F, -7.2F, -3.8F, 1F, 8F, 8F, new CubeDeformation(0F, -0.2F, -0.2F))
                .texOffs(0, 35).addBox(3F, -7.2F, -3.8F, 1F, 8F, 8F, new CubeDeformation(0F, -0.2F, -0.2F))
                .texOffs(19, 52).addBox(-3F, -7.1F, 3F, 6F, 8F, 1F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offset(0F, -12F, 0F));
        PartDefinition p_hood_tip = p_head.addOrReplaceChild("hood_tip", CubeListBuilder.create()
                .texOffs(108, 62).addBox(-2F, -0.4F, -0.6F, 4F, 2F, 4F, new CubeDeformation(-0.2F, 0F, 0F)),
                PartPose.offsetAndRotation(0F, -7.6F, 3.8F, -0.733F, 0F, 0F));
        PartDefinition p_hood_tip2 = p_hood_tip.addOrReplaceChild("hood_tip2", CubeListBuilder.create()
                .texOffs(0, 70).addBox(-1.5F, -0.5F, -0.3F, 3F, 2F, 4F, new CubeDeformation(-0.4F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0.6F, 3.2F, -0.4538F, 0F, 0F));
        PartDefinition p_crown_0 = p_head.addOrReplaceChild("crown_0", CubeListBuilder.create()
                .texOffs(29, 77).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(-2.9F, -8.2F, -3F, -0.2094F, 0F, -0.4189F));
        PartDefinition p_crown_1 = p_head.addOrReplaceChild("crown_1", CubeListBuilder.create()
                .texOffs(0, 77).addBox(-0.5F, -2.9F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(-1.5F, -8.2F, -3F, -0.2094F, 0F, -0.192F));
        PartDefinition p_crown_2 = p_head.addOrReplaceChild("crown_2", CubeListBuilder.create()
                .texOffs(80, 70).addBox(-0.5F, -3.85F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.15F, -0.1F)),
                PartPose.offsetAndRotation(0F, -8.2F, -3F, -0.2094F, 0F, 0F));
        PartDefinition p_crown_3 = p_head.addOrReplaceChild("crown_3", CubeListBuilder.create()
                .texOffs(5, 77).addBox(-0.5F, -2.9F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(1.5F, -8.2F, -3F, -0.2094F, 0F, 0.192F));
        PartDefinition p_crown_4 = p_head.addOrReplaceChild("crown_4", CubeListBuilder.create()
                .texOffs(34, 77).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(2.9F, -8.2F, -3F, -0.2094F, 0F, 0.4189F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(70, 35).addBox(-1.5F, -2.2F, -1.5F, 3F, 8F, 3F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(17, 62).addBox(-2F, -4.2F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(-5F, -10F, 0F, -0.2443F, 0F, 0.1047F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(82, 52).addBox(-1.5F, -0.3F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.15F))
                .texOffs(34, 62).addBox(-2F, 2.5F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.05F))
                .texOffs(55, 70).addBox(-1F, 5F, -1F, 2F, 3F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(0F, 5.2F, 0F, -0.4538F, 0F, 0F));
        PartDefinition p_staff = p_right_forearm.addOrReplaceChild("staff", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1F, -21.25F, -1F, 2F, 32F, 2F, new CubeDeformation(-0.45F, -0.25F, -0.45F))
                .texOffs(107, 70).addBox(-1F, -15.95F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.45F, -0.15F))
                .texOffs(20, 77).addBox(-1F, -19.6F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.15F, 0F, -0.15F))
                .texOffs(0, 52).addBox(-2F, -24.9F, -2.7F, 4F, 4F, 5F, new CubeDeformation(-0.1F, -0.1F, -0.4F))
                .texOffs(85, 70).addBox(-1.5F, -21.4F, -2.7F, 3F, 1F, 3F, new CubeDeformation(-0.1F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 6.4F, 0F, 0.6981F, 0F, -0.1047F));
        PartDefinition p_horn_r = p_staff.addOrReplaceChild("horn_r", CubeListBuilder.create()
                .texOffs(28, 70).addBox(-1F, -3.5F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.35F, -0.3F, -0.35F)),
                PartPose.offsetAndRotation(-1.9F, -23.6F, 0.2F, 0.3142F, 0F, -0.8378F));
        PartDefinition p_horn_r_tip = p_horn_r.addOrReplaceChild("horn_r_tip", CubeListBuilder.create()
                .texOffs(10, 77).addBox(-0.5F, -2.65F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.05F, -0.25F, -0.05F)),
                PartPose.offsetAndRotation(0F, -3.1F, 0F, 0.5236F, 0F, 0.5934F));
        PartDefinition p_horn_l = p_staff.addOrReplaceChild("horn_l", CubeListBuilder.create()
                .texOffs(37, 70).addBox(-1F, -3.5F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.35F, -0.3F, -0.35F)),
                PartPose.offsetAndRotation(1.9F, -23.6F, 0.2F, 0.3142F, 0F, 0.8378F));
        PartDefinition p_horn_l_tip = p_horn_l.addOrReplaceChild("horn_l_tip", CubeListBuilder.create()
                .texOffs(15, 77).addBox(-0.5F, -2.65F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.05F, -0.25F, -0.05F)),
                PartPose.offsetAndRotation(0F, -3.1F, 0F, 0.5236F, 0F, -0.5934F));
        PartDefinition p_flame = p_staff.addOrReplaceChild("flame", CubeListBuilder.create()
                .texOffs(15, 70).addBox(-1.5F, -3F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.35F, 0F, -0.35F))
                .texOffs(116, 70).addBox(-1F, -4.85F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.35F, -0.05F, -0.35F)),
                PartPose.offset(0F, -25F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(83, 35).addBox(-1.5F, -2.2F, -1.5F, 3F, 8F, 3F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(51, 62).addBox(-2F, -4.2F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(5F, -10F, 0F, -0.1047F, 0F, -0.0873F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(95, 52).addBox(-1.5F, -0.3F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.15F))
                .texOffs(68, 62).addBox(-2F, 2.5F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.05F))
                .texOffs(64, 70).addBox(-1F, 5.2F, -1F, 2F, 3F, 2F),
                PartPose.offsetAndRotation(0F, 5.2F, 0F, -0.2094F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
