package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Myzelmutter (3.3.5): Rock aus Fäden (skirt, skirt_low), gebeugter Leib (body) mit Schleier (veil) und Baumpilzen (bracket_0..2), Haupt in der Kapuze mit der Krone aus Glimmhütchen (head, crown_0..4), lange Arme mit Wurzelfingern (<seite>_arm, <seite>_forearm, <seite>_hand).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class MyceliumMotherGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private MyceliumMotherGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_skirt = root.addOrReplaceChild("skirt", CubeListBuilder.create()
                .texOffs(29, 20).addBox(-5F, 0F, -4.5F, 10F, 5F, 9F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_skirt_mid = p_skirt.addOrReplaceChild("skirt_mid", CubeListBuilder.create()
                .texOffs(61, 0).addBox(-6.5F, -0.2F, -5.5F, 13F, 5F, 11F, new CubeDeformation(-0.1F, -0.2F, -0.1F)),
                PartPose.offset(0F, 5F, 0F));
        PartDefinition p_skirt_low = p_skirt_mid.addOrReplaceChild("skirt_low", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8F, -0.3F, -7F, 16F, 5F, 14F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offset(0F, 4.6F, 0F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(100, 36).addBox(-3.5F, -2F, -2.5F, 7F, 3F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.1F))
                .texOffs(0, 20).addBox(-4F, -10.2F, -3F, 8F, 9F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, 10.5F, 0F, 0.3142F, 0F, 0F));
        PartDefinition p_veil = p_body.addOrReplaceChild("veil", CubeListBuilder.create()
                .texOffs(0, 36).addBox(-5F, -0.4F, -3.5F, 10F, 6F, 7F, new CubeDeformation(-0.2F, 0F, -0.3F)),
                PartPose.offset(0F, -10F, 0F));
        PartDefinition p_shoulder_cap_0 = p_veil.addOrReplaceChild("shoulder_cap_0", CubeListBuilder.create()
                .texOffs(54, 64).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.15F))
                .texOffs(107, 59).addBox(-1F, -2.7F, -1F, 2F, 1F, 2F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offsetAndRotation(3.6F, -0.4F, -0.6F, 0F, 0F, 0.3142F));
        PartDefinition p_shoulder_cap_1 = p_veil.addOrReplaceChild("shoulder_cap_1", CubeListBuilder.create()
                .texOffs(59, 64).addBox(-0.5F, -1.65F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.15F))
                .texOffs(116, 59).addBox(-1F, -2.2F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.25F, -0.1F, -0.25F)),
                PartPose.offsetAndRotation(2.4F, -0.4F, 1.4F, 0.2094F, 0F, 0.1396F));
        PartDefinition p_shoulder_cap_2 = p_veil.addOrReplaceChild("shoulder_cap_2", CubeListBuilder.create()
                .texOffs(64, 64).addBox(-0.5F, -1.75F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.15F))
                .texOffs(0, 64).addBox(-1F, -2.4F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.15F, -0.1F, -0.15F)),
                PartPose.offsetAndRotation(-3.4F, -0.4F, 0.4F, 0.0698F, 0F, -0.2793F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(61, 36).addBox(-2.5F, -5F, -2.7F, 5F, 5F, 5F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(68, 20).addBox(-3.5F, -6.2F, -3.4F, 7F, 7F, 7F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(0, 50).addBox(-3.2F, -6.2F, -3.9F, 1F, 7F, 1F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(5, 50).addBox(2.2F, -6.2F, -3.9F, 1F, 7F, 1F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(69, 64).addBox(-2.5F, -6.2F, -3.9F, 5F, 1F, 1F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(10, 50).addBox(-2F, -7.3F, 1.2F, 4F, 3F, 4F, new CubeDeformation(0F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, -10.2F, -1F, -0.2443F, 0F, 0F));
        PartDefinition p_crown_0 = p_head.addOrReplaceChild("crown_0", CubeListBuilder.create()
                .texOffs(80, 50).addBox(-0.5F, -3.7F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(0, 59).addBox(-1.5F, -4.35F, -1.5F, 3F, 1F, 3F, new CubeDeformation(0F, -0.05F, 0F))
                .texOffs(9, 64).addBox(-1F, -5.05F, -1F, 2F, 1F, 2F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, -6.4F, -1.4F, -0.2443F, 0F, 0F));
        PartDefinition p_crown_1 = p_head.addOrReplaceChild("crown_1", CubeListBuilder.create()
                .texOffs(87, 59).addBox(-0.5F, -2.9F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(13, 59).addBox(-1.5F, -3.75F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.2F, -0.05F, -0.2F))
                .texOffs(18, 64).addBox(-1F, -4.45F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(-2.1F, -6.2F, -0.6F, -0.1047F, 0F, -0.5236F));
        PartDefinition p_crown_2 = p_head.addOrReplaceChild("crown_2", CubeListBuilder.create()
                .texOffs(92, 59).addBox(-0.5F, -2.9F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(26, 59).addBox(-1.5F, -3.75F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.2F, -0.05F, -0.2F))
                .texOffs(27, 64).addBox(-1F, -4.45F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(2.1F, -6.2F, -0.6F, -0.1047F, 0F, 0.5236F));
        PartDefinition p_crown_3 = p_head.addOrReplaceChild("crown_3", CubeListBuilder.create()
                .texOffs(97, 59).addBox(-0.5F, -2.6F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(39, 59).addBox(-1.5F, -3.15F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.4F, -0.05F, -0.4F))
                .texOffs(36, 64).addBox(-1F, -3.85F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -6.4F, 1.6F, 0.384F, 0F, -0.3142F));
        PartDefinition p_crown_4 = p_head.addOrReplaceChild("crown_4", CubeListBuilder.create()
                .texOffs(102, 59).addBox(-0.5F, -2.6F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(52, 59).addBox(-1.5F, -3.15F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.4F, -0.05F, -0.4F))
                .texOffs(45, 64).addBox(-1F, -3.85F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -6.4F, 1.6F, 0.384F, 0F, 0.3142F));
        PartDefinition p_bracket_0 = p_body.addOrReplaceChild("bracket_0", CubeListBuilder.create()
                .texOffs(27, 50).addBox(-3F, -1F, -0.4F, 6F, 2F, 4F, new CubeDeformation(-0.3F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-1.4F, -8F, 2.6F, -0.3142F, 0F, -0.1047F));
        PartDefinition p_bracket_1 = p_body.addOrReplaceChild("bracket_1", CubeListBuilder.create()
                .texOffs(48, 50).addBox(-2.5F, -1F, -0.1F, 5F, 2F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(1.8F, -5.2F, 2.6F, -0.2793F, 0F, 0.1396F));
        PartDefinition p_bracket_2 = p_body.addOrReplaceChild("bracket_2", CubeListBuilder.create()
                .texOffs(65, 50).addBox(-2F, -1F, -0.3F, 4F, 2F, 3F, new CubeDeformation(-0.1F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(-0.8F, -2.6F, 2.6F, -0.2443F, 0F, -0.0698F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(35, 36).addBox(-1.5F, -1.2F, -1.5F, 3F, 10F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(-4.4F, -9F, 0F, -0.1047F, 0F, 0.2094F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(82, 36).addBox(-1F, 0F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(0F, 8.4F, 0F, -0.4538F, 0F, 0F));
        PartDefinition p_right_hand = p_right_forearm.addOrReplaceChild("right_hand", CubeListBuilder.create()
                .texOffs(65, 59).addBox(-1.5F, -0.3F, -1F, 3F, 2F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.1F))
                .texOffs(85, 50).addBox(-1.4F, 0.75F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.25F))
                .texOffs(90, 50).addBox(-0.65F, 1.05F, -0.75F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.15F, -0.25F))
                .texOffs(95, 50).addBox(0.1F, 1.05F, -0.75F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.15F, -0.25F))
                .texOffs(100, 50).addBox(0.85F, 0.75F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offset(0F, 7.8F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(48, 36).addBox(-1.5F, -1.2F, -1.5F, 3F, 10F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(4.4F, -9F, 0F, -0.1047F, 0F, -0.2094F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(91, 36).addBox(-1F, 0F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(0F, 8.4F, 0F, -0.4538F, 0F, 0F));
        PartDefinition p_left_hand = p_left_forearm.addOrReplaceChild("left_hand", CubeListBuilder.create()
                .texOffs(76, 59).addBox(-1.5F, -0.3F, -1F, 3F, 2F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.1F))
                .texOffs(105, 50).addBox(-1.4F, 0.75F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.25F))
                .texOffs(110, 50).addBox(-0.65F, 1.05F, -0.75F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.15F, -0.25F))
                .texOffs(115, 50).addBox(0.1F, 1.05F, -0.75F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.15F, -0.25F))
                .texOffs(120, 50).addBox(0.85F, 0.75F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offset(0F, 7.8F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
