package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Basilisken (3.4.0): flacher Leib mit Steinplatten (body), Hals (neck) mit den Hautkragen (<seite>_frill), Kopf mit Unterkiefer und der Krone aus fünf Zacken (head, jaw, crown_mid, crown_<seite>, crown_<seite>2), gespreizte Beine (<seite>_<paar>_leg, <seite>_<paar>_shin), Schwanz in fünf Gliedern (tail1..tail5).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class BasiliskGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private BasiliskGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.5F, -4.5F, -7.75F, 11F, 8F, 15F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(63, 70).addBox(-1.5F, -6.5F, -6.6F, 3F, 2F, 3F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(19, 70).addBox(-1.5F, -7.15F, -3.2F, 3F, 3F, 3F, new CubeDeformation(-0.3F, -0.35F, -0.2F))
                .texOffs(32, 70).addBox(-1.5F, -7.05F, 0.2F, 3F, 3F, 3F, new CubeDeformation(-0.3F, -0.45F, -0.2F))
                .texOffs(76, 70).addBox(-1.5F, -6.35F, 3.6F, 3F, 2F, 3F, new CubeDeformation(-0.3F, -0.15F, -0.2F)),
                PartPose.offset(0F, 15F, 0F));
        PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-4F, -4F, -7F, 8F, 8F, 8F, new CubeDeformation(-0.4F, -0.4F, -0.4F))
                .texOffs(89, 70).addBox(-1F, -5.35F, -4.9F, 2F, 2F, 3F, new CubeDeformation(0F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(0F, -1F, -7.2F, -0.3142F, 0F, 0F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(33, 24).addBox(-4.5F, -3.8F, -7.4F, 9F, 7F, 8F, new CubeDeformation(-0.3F, -0.2F, -0.4F))
                .texOffs(25, 41).addBox(-3F, -2F, -12.5F, 6F, 4F, 6F, new CubeDeformation(-0.2F, 0F, -0.3F))
                .texOffs(0, 63).addBox(-5F, -4.8F, -7.8F, 10F, 2F, 4F, new CubeDeformation(-0.4F, -0.4F, -0.3F))
                .texOffs(0, 77).addBox(1.95F, -3.25F, -7.8F, 3F, 2F, 2F, new CubeDeformation(-0.31F, 0F, -0.2F))
                .texOffs(11, 77).addBox(-4.95F, -3.25F, -7.8F, 3F, 2F, 2F, new CubeDeformation(-0.31F, 0F, -0.2F))
                .texOffs(29, 63).addBox(-2.5F, 1.85F, -12.1F, 5F, 1F, 5F, new CubeDeformation(-0.1F, -0.15F, -0.1F)),
                PartPose.offsetAndRotation(0F, -0.6F, -6F, 0.3142F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(0, 54).addBox(-3F, -0.2F, -5.65F, 6F, 2F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.05F))
                .texOffs(50, 63).addBox(-2.5F, -0.8F, -5.8F, 5F, 1F, 5F, new CubeDeformation(-0.3F, -0.2F, -0.4F)),
                PartPose.offset(0F, 2.4F, -6.6F));
        PartDefinition p_crown_mid = p_head.addOrReplaceChild("crown_mid", CubeListBuilder.create()
                .texOffs(101, 54).addBox(-1F, -5.8F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F)),
                PartPose.offsetAndRotation(0F, -3.6F, -3.3F, -0.4189F, 0F, 0F));
        PartDefinition p_crown_left = p_head.addOrReplaceChild("crown_left", CubeListBuilder.create()
                .texOffs(110, 54).addBox(-1F, -4.8F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(2.3F, -3.4F, -2.8F, -0.3142F, 0F, 0.4189F));
        PartDefinition p_crown_left2 = p_head.addOrReplaceChild("crown_left2", CubeListBuilder.create()
                .texOffs(45, 70).addBox(-1F, -3.75F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.4F)),
                PartPose.offsetAndRotation(3.5F, -2.9F, -1.4F, -0.2094F, 0F, 0.8029F));
        PartDefinition p_crown_right = p_head.addOrReplaceChild("crown_right", CubeListBuilder.create()
                .texOffs(119, 54).addBox(-1F, -4.8F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(-2.3F, -3.4F, -2.8F, -0.3142F, 0F, -0.4189F));
        PartDefinition p_crown_right2 = p_head.addOrReplaceChild("crown_right2", CubeListBuilder.create()
                .texOffs(54, 70).addBox(-1F, -3.75F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.4F)),
                PartPose.offsetAndRotation(-3.5F, -2.9F, -1.4F, -0.2094F, 0F, -0.8029F));
        PartDefinition p_left_frill = p_neck.addOrReplaceChild("left_frill", CubeListBuilder.create()
                .texOffs(53, 0).addBox(-0.5F, -6.5F, -0.2F, 1F, 13F, 8F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(3.3F, -1.2F, -5.2F, 0F, 0.2443F, 0F));
        PartDefinition p_right_frill = p_neck.addOrReplaceChild("right_frill", CubeListBuilder.create()
                .texOffs(72, 0).addBox(-0.5F, -6.5F, -0.2F, 1F, 13F, 8F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-3.3F, -1.2F, -5.2F, 0F, -0.2443F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(25, 54).addBox(-0.5F, -2F, -2F, 5F, 4F, 4F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(5F, 0.6F, -4.2F, 0F, 0F, 0.384F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(71, 41).addBox(-1.5F, -0.9883F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.05F, -0.3883F, -0.05F))
                .texOffs(71, 63).addBox(-2F, 5.6234F, -3.4F, 4F, 1F, 5F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(44, 77).addBox(-2F, 5.5734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F))
                .texOffs(51, 77).addBox(-0.5F, 5.5734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F))
                .texOffs(58, 77).addBox(1F, 5.5734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F)),
                PartPose.offsetAndRotation(4F, 0.3F, 0F, 0F, 0F, -0.384F));
        PartDefinition p_left_hind_leg = p_body.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(44, 54).addBox(-0.5F, -2F, -2F, 5F, 4F, 4F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(5F, 1F, 4.4F, 0F, 0F, 0.384F));
        PartDefinition p_left_hind_shin = p_left_hind_leg.addOrReplaceChild("left_hind_shin", CubeListBuilder.create()
                .texOffs(97, 41).addBox(-1.5F, -0.6883F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.05F, -0.0883F, -0.05F))
                .texOffs(90, 63).addBox(-2F, 5.2234F, -3.4F, 4F, 1F, 5F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(65, 77).addBox(-2F, 5.1734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F))
                .texOffs(72, 77).addBox(-0.5F, 5.1734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F))
                .texOffs(79, 77).addBox(1F, 5.1734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F)),
                PartPose.offsetAndRotation(4F, 0.3F, 0F, 0F, 0F, -0.384F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(63, 54).addBox(-4.5F, -2F, -2F, 5F, 4F, 4F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-5F, 0.6F, -4.2F, 0F, 0F, -0.384F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(84, 41).addBox(-1.5F, -0.9883F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.05F, -0.3883F, -0.05F))
                .texOffs(109, 63).addBox(-2F, 5.6234F, -3.4F, 4F, 1F, 5F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(86, 77).addBox(-2F, 5.5734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F))
                .texOffs(93, 77).addBox(-0.5F, 5.5734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F))
                .texOffs(100, 77).addBox(1F, 5.5734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F)),
                PartPose.offsetAndRotation(-4F, 0.3F, 0F, 0F, 0F, 0.384F));
        PartDefinition p_right_hind_leg = p_body.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(82, 54).addBox(-4.5F, -2F, -2F, 5F, 4F, 4F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-5F, 1F, 4.4F, 0F, 0F, -0.384F));
        PartDefinition p_right_hind_shin = p_right_hind_leg.addOrReplaceChild("right_hind_shin", CubeListBuilder.create()
                .texOffs(110, 41).addBox(-1.5F, -0.6883F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.05F, -0.0883F, -0.05F))
                .texOffs(0, 70).addBox(-2F, 5.2234F, -3.4F, 4F, 1F, 5F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(107, 77).addBox(-2F, 5.1734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F))
                .texOffs(114, 77).addBox(-0.5F, 5.1734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F))
                .texOffs(121, 77).addBox(1F, 5.1734F, -4.75F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.45F)),
                PartPose.offsetAndRotation(-4F, 0.3F, 0F, 0F, 0F, 0.384F));
        PartDefinition p_tail1 = p_body.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(91, 0).addBox(-4.5F, -3.5F, -0.25F, 9F, 7F, 9F, new CubeDeformation(-0.3F, 0F, -0.25F))
                .texOffs(100, 70).addBox(-1F, -5.15F, 2.575F, 2F, 2F, 3F, new CubeDeformation(-0.1F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(0F, -0.4F, 6.6F, 0.1047F, 0F, 0F));
        PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(68, 24).addBox(-3.5F, -3F, 0F, 7F, 6F, 8F, new CubeDeformation(-0.2F, -0.2F, 0F))
                .texOffs(22, 77).addBox(-1F, -3.8F, 2.4F, 2F, 1F, 3F, new CubeDeformation(-0.1F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0.1F, 7.9F, 0.0873F, 0F, 0F));
        PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
                .texOffs(99, 24).addBox(-2.5F, -2.5F, 0F, 5F, 5F, 8F, new CubeDeformation(0F, -0.3F, 0F))
                .texOffs(33, 77).addBox(-1F, -3.05F, 2.4F, 2F, 1F, 3F, new CubeDeformation(-0.1F, -0.15F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0.1F, 7.4F, 0.0698F, 0F, 0F));
        PartDefinition p_tail4 = p_tail3.addOrReplaceChild("tail4", CubeListBuilder.create()
                .texOffs(0, 41).addBox(-2F, -2F, -0.25F, 4F, 4F, 8F, new CubeDeformation(-0.3F, -0.4F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0.1F, 7.4F, 0.0524F, 0F, 0F));
        PartDefinition p_tail5 = p_tail4.addOrReplaceChild("tail5", CubeListBuilder.create()
                .texOffs(50, 41).addBox(-1.5F, -1.5F, 0F, 3F, 3F, 7F, new CubeDeformation(-0.4F, -0.4F, 0F))
                .texOffs(111, 70).addBox(-1F, -1F, 6.3F, 2F, 2F, 3F, new CubeDeformation(-0.4F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0.1F, 6.9F, 0.0349F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
