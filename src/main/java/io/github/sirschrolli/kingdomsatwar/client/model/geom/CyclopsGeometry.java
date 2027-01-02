package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Zyklopen Polyphem (3.5.1): Becken mit Schaffellschurz und Ledergurt (hips), vorgebeugter Rumpf mit Brust, Bauch und Riemen (body), Kopf mit dem einen Auge, Brauenwulst, Nase, Ohren, Mähne und Backenbart (head), das Lid (eyelid; nur sichtbar, wenn das Auge zu ist), Unterkiefer mit Hauern und Bart (jaw), Arme (<seite>_arm, <seite>_forearm; links das Schulterfell, rechts ein Bronzering), die Keule (club), Beine (<seite>_leg, <seite>_shin) mit nackten Füßen.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class CyclopsGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private CyclopsGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(0, 55).addBox(-8F, -5.25F, -5F, 16F, 8F, 10F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(118, 0).addBox(-9F, -2.8F, -6F, 18F, 10F, 12F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(77, 74).addBox(-8.5F, -5.6F, -5.5F, 17F, 3F, 11F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(0, 116).addBox(-2F, -6.2F, -6.1F, 4F, 4F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offset(0F, 2F, 1F));
        PartDefinition p_body = p_hips.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-10F, -20.25F, -6F, 20F, 21F, 12F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(0, 104).addBox(-9F, -19.5F, -7.4F, 18F, 9F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.4F))
                .texOffs(219, 74).addBox(-7.5F, -10.5F, -8.5F, 15F, 10F, 3F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(172, 74).addBox(-7F, -23.25F, -4F, 14F, 4F, 9F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, -4F, 0F, 0.2094F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(65, 0).addBox(-7F, -13.5F, -6F, 14F, 14F, 12F)
                .texOffs(196, 104).addBox(-4F, -11F, -6.7F, 8F, 5F, 1F, new CubeDeformation(-0.25F, 0F, -0.2F))
                .texOffs(226, 104).addBox(-6F, -13.25F, -7.75F, 12F, 3F, 2F, new CubeDeformation(-0.2F, -0.35F, -0.05F))
                .texOffs(159, 104).addBox(-2F, -5.9F, -8.55F, 4F, 4F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.25F))
                .texOffs(174, 104).addBox(-8.5F, -8.8F, -1.7F, 2F, 4F, 3F, new CubeDeformation(-0.4F, 0F, -0.1F))
                .texOffs(185, 104).addBox(6.5F, -8.8F, -1.7F, 2F, 4F, 3F, new CubeDeformation(-0.4F, 0F, -0.1F))
                .texOffs(66, 34).addBox(-7.5F, -12.6F, 0F, 15F, 12F, 7F, new CubeDeformation(-0.1F, -0.4F, -0.4F))
                .texOffs(74, 104).addBox(-6.5F, -15F, -0.1F, 13F, 2F, 7F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(39, 74).addBox(-7.7F, -7.4F, -6F, 2F, 8F, 7F, new CubeDeformation(-0.2F, -0.4F, -0.4F))
                .texOffs(58, 74).addBox(5.7F, -7.4F, -6F, 2F, 8F, 7F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, -21F, -3.5F, -0.2443F, 0F, 0F));
        PartDefinition p_eyelid = p_head.addOrReplaceChild("eyelid", CubeListBuilder.create()
                .texOffs(140, 104).addBox(-4F, -0.4F, -0.55F, 8F, 6F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.2F)),
                PartPose.offset(0F, -11.1F, -6.55F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(140, 90).addBox(-5.5F, 0F, -4.6F, 11F, 3F, 9F, new CubeDeformation(-0.1F, 0F, -0.2F))
                .texOffs(112, 116).addBox(-4.5F, -1.8F, -4.7F, 2F, 2F, 1F, new CubeDeformation(-0.3F, 0F, 0F))
                .texOffs(119, 116).addBox(2.5F, -1.8F, -4.7F, 2F, 2F, 1F, new CubeDeformation(-0.3F, 0F, 0F))
                .texOffs(0, 74).addBox(-6F, 1.25F, -5.2F, 12F, 8F, 7F, new CubeDeformation(0F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(0F, -1F, -1.5F, 0.0524F, 0F, 0F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(179, 0).addBox(-4F, -2.5F, -4F, 8F, 13F, 8F)
                .texOffs(181, 90).addBox(-4.5F, 3.2F, -4.5F, 9F, 3F, 9F, new CubeDeformation(-0.2F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(-11.5F, -17.5F, -0.5F, -0.1745F, 0F, 0.1396F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(111, 34).addBox(-4F, -0.75F, -4F, 8F, 11F, 8F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(74, 90).addBox(-4F, 2.6F, -4F, 8F, 5F, 8F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(94, 55).addBox(-4F, 9.25F, -4.6F, 8F, 7F, 9F, new CubeDeformation(0F, -0.25F, -0.4F)),
                PartPose.offsetAndRotation(0F, 10F, 0F, -0.5236F, 0F, 0F));
        PartDefinition p_club = p_right_forearm.addOrReplaceChild("club", CubeListBuilder.create()
                .texOffs(155, 74).addBox(-2F, -3F, -2F, 4F, 10F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(134, 74).addBox(-2.5F, 7F, -2.5F, 5F, 9F, 5F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(177, 34).addBox(-3.5F, 16F, -3.5F, 7F, 12F, 7F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(41, 104).addBox(-4F, 17.5F, -4F, 8F, 2F, 8F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(215, 104).addBox(2.6F, 20.2F, -1.6F, 2F, 3F, 3F, new CubeDeformation(0F, -0.3F, -0.4F))
                .texOffs(11, 116).addBox(-4.7F, 22.6F, 0.2F, 2F, 3F, 2F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(20, 116).addBox(-1.2F, 25F, 2.6F, 3F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.1F))
                .texOffs(31, 116).addBox(0.5F, 10.9F, -3.8F, 2F, 2F, 2F, new CubeDeformation(-0.06F, -0.1F, -0.2F))
                .texOffs(115, 104).addBox(-3F, 27.8F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, 12.6F, -0.3F, -0.4363F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(212, 0).addBox(-4F, -2.5F, -4F, 8F, 13F, 8F)
                .texOffs(53, 55).addBox(-5F, -4.7F, -5F, 10F, 8F, 10F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(11.5F, -17.5F, -0.5F, -0.1396F, 0F, -0.1396F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(144, 34).addBox(-4F, -0.75F, -4F, 8F, 11F, 8F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(107, 90).addBox(-4F, 2.6F, -4F, 8F, 5F, 8F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(129, 55).addBox(-4F, 9.25F, -4.6F, 8F, 7F, 9F, new CubeDeformation(0F, -0.25F, -0.4F)),
                PartPose.offsetAndRotation(0F, 10F, 0F, -0.3142F, 0F, 0F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-4F, -1.5F, -4F, 8F, 12F, 8F),
                PartPose.offset(-5F, 3F, 1F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(164, 55).addBox(-3.5F, -0.25F, -3.5F, 7F, 9F, 7F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(0, 90).addBox(-4F, 7.75F, -6.75F, 8F, 3F, 10F, new CubeDeformation(0F, -0.25F, -0.25F))
                .texOffs(40, 116).addBox(-3.65F, 8.7F, -8.3F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.16F, -0.1F))
                .texOffs(49, 116).addBox(-1.85F, 8.7F, -8.3F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.16F, -0.1F))
                .texOffs(58, 116).addBox(0.05F, 8.7F, -8.3F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.16F, -0.1F))
                .texOffs(67, 116).addBox(1.85F, 8.7F, -8.3F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.16F, -0.1F)),
                PartPose.offset(0F, 10.5F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(33, 34).addBox(-4F, -1.5F, -4F, 8F, 12F, 8F),
                PartPose.offset(5F, 3F, 1F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(193, 55).addBox(-3.5F, -0.25F, -3.5F, 7F, 9F, 7F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(37, 90).addBox(-4F, 7.75F, -6.75F, 8F, 3F, 10F, new CubeDeformation(0F, -0.25F, -0.25F))
                .texOffs(76, 116).addBox(-3.65F, 8.7F, -8.3F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.16F, -0.1F))
                .texOffs(85, 116).addBox(-1.85F, 8.7F, -8.3F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.16F, -0.1F))
                .texOffs(94, 116).addBox(0.05F, 8.7F, -8.3F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.16F, -0.1F))
                .texOffs(103, 116).addBox(1.85F, 8.7F, -8.3F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.16F, -0.1F)),
                PartPose.offset(0F, 10.5F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
