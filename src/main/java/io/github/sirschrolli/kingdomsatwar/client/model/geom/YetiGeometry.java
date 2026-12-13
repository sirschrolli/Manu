package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Yetis (3.4.3): Becken mit Zottelrock (hips), gebeugter Rumpf mit Mähne, Bauch- und Rückenzotteln und Raureif (body), Kopf mit Stirnwulst, Schnauze und Backenbart (head), Unterkiefer mit Hauern (jaw), lange Arme (<seite>_arm, <seite>_forearm) mit gewaltigen Händen und Eiszapfen, Beine (<seite>_leg, <seite>_shin) mit breiten Füßen.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class YetiGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private YetiGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(163, 30).addBox(-7F, -2F, -5F, 14F, 7F, 10F)
                .texOffs(106, 30).addBox(-8F, 1.5F, -6F, 16F, 5F, 12F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offset(0F, 5F, 1F));
        PartDefinition p_body = p_hips.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-9F, -17F, -6F, 18F, 17F, 12F)
                .texOffs(174, 68).addBox(-6.5F, -15.75F, -6.8F, 13F, 11F, 1F, new CubeDeformation(0F, -0.25F, -0.2F))
                .texOffs(185, 0).addBox(-10.5F, -19.75F, -5.5F, 21F, 7F, 12F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(39, 30).addBox(-9.5F, -3.25F, -7F, 19F, 4F, 14F, new CubeDeformation(0F, -0.25F, -0.4F))
                .texOffs(0, 68).addBox(-8F, -18F, 5.8F, 16F, 11F, 2F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(244, 82).addBox(-6.9F, -21.5F, -1.9F, 2F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(210, 82).addBox(-2.4F, -22.25F, 0.1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(0, 94).addBox(2.6F, -21.5F, -0.9F, 2F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(9, 94).addBox(6.6F, -21.25F, 1.1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.4F)),
                PartPose.offsetAndRotation(0F, -1F, 0F, 0.5585F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 30).addBox(-5F, -9.25F, -6.5F, 10F, 10F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(71, 68).addBox(-5.5F, -10.8F, -5.6F, 11F, 3F, 9F)
                .texOffs(191, 82).addBox(-4F, -5.6F, -7.2F, 8F, 5F, 1F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(219, 82).addBox(-5F, -7.2F, -7.9F, 10F, 2F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.3F))
                .texOffs(88, 94).addBox(-3.4F, -5F, -7.45F, 2F, 1F, 1F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(95, 94).addBox(1.4F, -5F, -7.45F, 2F, 1F, 1F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(170, 82).addBox(-3.5F, -3.2F, -9.2F, 7F, 3F, 3F, new CubeDeformation(-0.1F, 0F, -0.2F))
                .texOffs(37, 68).addBox(4.4F, -6.2F, -6F, 2F, 7F, 6F)
                .texOffs(54, 68).addBox(-6.4F, -6.2F, -6F, 2F, 7F, 6F),
                PartPose.offsetAndRotation(0F, -16F, -5F, -0.6981F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(66, 82).addBox(-3.5F, -0.3F, -3.7F, 7F, 3F, 5F, new CubeDeformation(0F, -0.3F, -0.3F))
                .texOffs(91, 82).addBox(-3.5F, 1.6F, -3.4F, 7F, 3F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.4F))
                .texOffs(38, 94).addBox(-3.2F, -1.9F, -3.8F, 1F, 2F, 1F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(43, 94).addBox(2.2F, -1.9F, -3.8F, 1F, 2F, 1F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -0.2F, -5.6F, 0.0698F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(61, 0).addBox(-3.5F, -2.5F, -3.5F, 7F, 14F, 7F)
                .texOffs(41, 50).addBox(-4.5F, -3.85F, -4.5F, 9F, 7F, 9F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(9.5F, -14F, -1F, -0.8203F, 0F, -0.1047F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(119, 0).addBox(-4F, -0.75F, -4F, 8F, 12F, 8F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(212, 30).addBox(-5F, 3.5F, -5F, 10F, 7F, 10F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(112, 68).addBox(-4F, 10.25F, -4.2F, 8F, 5F, 7F, new CubeDeformation(-0.4F, -0.25F, 0F))
                .texOffs(116, 82).addBox(-4F, 14.4F, -4.8F, 8F, 2F, 5F, new CubeDeformation(-0.36F, -0.1F, -0.2F))
                .texOffs(102, 94).addBox(-2.95F, 15.4F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(107, 94).addBox(-1.25F, 15.4F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(112, 94).addBox(0.45F, 15.4F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(117, 94).addBox(2.15F, 15.4F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(48, 94).addBox(2.9F, 12.3F, -4.65F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.2F, -0.05F))
                .texOffs(18, 94).addBox(0.7F, 10.5F, 3.6F, 1F, 3F, 1F)
                .texOffs(23, 94).addBox(-2.7F, 10.1F, 2.7F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(0F, 11F, 0F, -0.2443F, 0F, 0F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-3.5F, -2.5F, -3.5F, 7F, 14F, 7F)
                .texOffs(78, 50).addBox(-4.5F, -3.85F, -4.5F, 9F, 7F, 9F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(-9.5F, -14F, -1F, -0.8203F, 0F, 0.1047F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(152, 0).addBox(-4F, -0.75F, -4F, 8F, 12F, 8F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(0, 50).addBox(-5F, 3.5F, -5F, 10F, 7F, 10F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(143, 68).addBox(-4F, 10.25F, -4.2F, 8F, 5F, 7F, new CubeDeformation(-0.4F, -0.25F, 0F))
                .texOffs(143, 82).addBox(-4F, 14.4F, -4.8F, 8F, 2F, 5F, new CubeDeformation(-0.36F, -0.1F, -0.2F))
                .texOffs(122, 94).addBox(-2.95F, 15.4F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(127, 94).addBox(-1.25F, 15.4F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(132, 94).addBox(0.45F, 15.4F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(137, 94).addBox(2.15F, 15.4F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(53, 94).addBox(-3.9F, 12.3F, -4.65F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.2F, -0.05F))
                .texOffs(28, 94).addBox(-1.7F, 10.5F, 3.6F, 1F, 3F, 1F)
                .texOffs(33, 94).addBox(1.7F, 10.1F, 2.7F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(0F, 11F, 0F, -0.2443F, 0F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(115, 50).addBox(-3.5F, -1F, -3.5F, 7F, 9F, 7F),
                PartPose.offset(4.5F, 8F, 1F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(203, 68).addBox(-3F, 0F, -3F, 6F, 6F, 6F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(173, 50).addBox(-4F, 0.25F, -4F, 8F, 6F, 8F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(0, 82).addBox(-3.5F, 6F, -6.5F, 7F, 2F, 9F)
                .texOffs(58, 94).addBox(-2.6F, 6.4F, -7.3F, 1F, 2F, 1F, new CubeDeformation(0F, -0.36F, 0F))
                .texOffs(63, 94).addBox(-0.5F, 6.4F, -7.3F, 1F, 2F, 1F, new CubeDeformation(0F, -0.36F, 0F))
                .texOffs(68, 94).addBox(1.6F, 6.4F, -7.3F, 1F, 2F, 1F, new CubeDeformation(0F, -0.36F, 0F)),
                PartPose.offset(0F, 8F, 0.5F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(144, 50).addBox(-3.5F, -1F, -3.5F, 7F, 9F, 7F),
                PartPose.offset(-4.5F, 8F, 1F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(228, 68).addBox(-3F, 0F, -3F, 6F, 6F, 6F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(206, 50).addBox(-4F, 0.25F, -4F, 8F, 6F, 8F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(33, 82).addBox(-3.5F, 6F, -6.5F, 7F, 2F, 9F)
                .texOffs(73, 94).addBox(-2.6F, 6.4F, -7.3F, 1F, 2F, 1F, new CubeDeformation(0F, -0.36F, 0F))
                .texOffs(78, 94).addBox(-0.5F, 6.4F, -7.3F, 1F, 2F, 1F, new CubeDeformation(0F, -0.36F, 0F))
                .texOffs(83, 94).addBox(1.6F, 6.4F, -7.3F, 1F, 2F, 1F, new CubeDeformation(0F, -0.36F, 0F)),
                PartPose.offset(0F, 8F, 0.5F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
