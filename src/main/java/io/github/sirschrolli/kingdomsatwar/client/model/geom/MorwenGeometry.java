package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Herzogin Morwen (2.0): das Gerüst der Herrscher, dazu Mieder, geschlitztes Kleid, Federmantel (mantle, fan…), Umhang aus Schwungfedern, Reif mit Schwingen (crown) und die Rabensense (scythe, raven, blade0…6).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class MorwenGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private MorwenGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(124, 28).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.25F, 0.05F, -0.15F))
                .texOffs(111, 38).addBox(-4F, -1.05F, -3F, 8F, 1F, 6F, new CubeDeformation(-0.05F, -0.05F, -0.4F))
                .texOffs(229, 55).addBox(-2.5F, -2.5F, -3.35F, 5F, 5F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.15F))
                .texOffs(243, 86).addBox(-0.65F, -1.875F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.125F, -0.25F, -0.295F))
                .texOffs(248, 86).addBox(-1.15F, -1.5F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(0, 90).addBox(-0.15F, -1.375F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, 0F, -0.295F))
                .texOffs(5, 90).addBox(-1.65F, -1.5F, -3.775F, 1F, 1F, 1F, new CubeDeformation(-0.125F, -0.375F, -0.275F))
                .texOffs(10, 90).addBox(-0.9F, -1.5F, -3.775F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.275F))
                .texOffs(35, 86).addBox(-0.525F, -1.125F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.295F))
                .texOffs(15, 90).addBox(-1.4F, -1.25F, -3.775F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.275F))
                .texOffs(40, 86).addBox(-0.9F, -1.125F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.295F))
                .texOffs(20, 90).addBox(0.1F, -1F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(25, 90).addBox(0.35F, -0.75F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(30, 90).addBox(-1.15F, -0.5F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(35, 90).addBox(-0.15F, -0.625F, -3.685F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.365F))
                .texOffs(45, 86).addBox(0.6F, -0.625F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.295F))
                .texOffs(40, 90).addBox(0.1F, -0.375F, -3.685F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.365F))
                .texOffs(50, 86).addBox(0.85F, -0.375F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.295F))
                .texOffs(45, 90).addBox(-0.15F, 0.125F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, 0F, -0.295F))
                .texOffs(50, 90).addBox(0.35F, -0.125F, -3.685F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.365F))
                .texOffs(55, 86).addBox(1.1F, -0.25F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F))
                .texOffs(60, 86).addBox(0.1F, 0F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F))
                .texOffs(55, 90).addBox(0.35F, 0.25F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F))
                .texOffs(60, 90).addBox(-0.4F, 0.75F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(65, 90).addBox(-0.65F, 1F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F))
                .texOffs(70, 90).addBox(0.35F, 1F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(209, 0).addBox(-3.5F, -5.2F, -2F, 7F, 6F, 4F, new CubeDeformation(-0.45F, -0.4F, -0.2F))
                .texOffs(146, 62).addBox(-1F, -4.7F, -2.425F, 2F, 5F, 1F, new CubeDeformation(-0.45F, -0.1F, -0.275F))
                .texOffs(0, 55).addBox(-3.5F, -5F, -2.5F, 7F, 1F, 5F, new CubeDeformation(-0.15F, -0.1F, -0.4F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(141, 0).addBox(-4F, -7F, -2F, 8F, 7F, 4F, new CubeDeformation(-0.38F, 0.02F, 0.02F))
                .texOffs(48, 55).addBox(-3.5F, -5.85F, -3.425F, 7F, 4F, 2F, new CubeDeformation(-0.4F, -0.45F, -0.475F))
                .texOffs(55, 81).addBox(-3F, -4.95F, -3.575F, 6F, 2F, 1F, new CubeDeformation(-0.4F, -0.05F, -0.225F))
                .texOffs(0, 69).addBox(-2.5F, -7.95F, -2F, 5F, 1F, 4F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(102, 0).addBox(-4.15F, -6.8F, -2.5F, 2F, 7F, 5F, new CubeDeformation(-0.35F, -0.4F, -0.2F))
                .texOffs(117, 0).addBox(2.15F, -6.8F, -2.5F, 2F, 7F, 5F, new CubeDeformation(-0.35F, -0.4F, -0.2F))
                .texOffs(25, 55).addBox(-3F, -7.45F, -2.55F, 6F, 1F, 5F, new CubeDeformation(0F, -0.05F, -0.05F))
                .texOffs(142, 81).addBox(-1F, -7.1F, -3.15F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.1F, -0.15F))
                .texOffs(75, 90).addBox(-0.5F, -6.6F, -3.6F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.1F, -0.3F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(242, 55).addBox(-1.5F, -1.85F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.25F, -0.15F, -0.25F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(65, 86).addBox(-0.5F, -4.25F, -4.075F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, -0.225F))
                .texOffs(39, 28).addBox(-4.2F, -7.1F, -3.775F, 2F, 7F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.025F))
                .texOffs(42, 0).addBox(-4.1F, -7.6F, -2.6F, 1F, 9F, 6F, new CubeDeformation(0F, -0.4F, -0.4F))
                .texOffs(48, 28).addBox(2.2F, -7.1F, -3.775F, 2F, 7F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.025F))
                .texOffs(57, 0).addBox(3.1F, -7.6F, -2.6F, 1F, 9F, 6F, new CubeDeformation(0F, -0.4F, -0.4F))
                .texOffs(93, 28).addBox(-4F, -7.9F, -3.55F, 8F, 1F, 7F, new CubeDeformation(-0.26F, -0.1F, -0.01F))
                .texOffs(0, 17).addBox(-4F, -7.5F, 2.3F, 8F, 8F, 2F, new CubeDeformation(-0.3F, -0.06F, -0.3F)),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_brow_r = p_head.addOrReplaceChild("brow_r", CubeListBuilder.create()
                .texOffs(204, 86).addBox(-1.5F, -0.5F, -0.51F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.29F)),
                PartPose.offsetAndRotation(-1.8F, -4.75F, -3.42F, 0F, 0F, 0.2269F));
        PartDefinition p_lock_r = p_head.addOrReplaceChild("lock_r", CubeListBuilder.create()
                .texOffs(57, 28).addBox(-1F, -0.4F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.35F, -0.4F, -0.4F))
                .texOffs(247, 75).addBox(-0.5F, 5.6F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(-3.3F, -0.6F, -2.4F, -0.0524F, 0F, 0.0524F));
        PartDefinition p_brow_l = p_head.addOrReplaceChild("brow_l", CubeListBuilder.create()
                .texOffs(213, 86).addBox(-1.5F, -0.5F, -0.51F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.29F)),
                PartPose.offsetAndRotation(1.8F, -4.75F, -3.42F, 0F, 0F, -0.2269F));
        PartDefinition p_lock_l = p_head.addOrReplaceChild("lock_l", CubeListBuilder.create()
                .texOffs(66, 28).addBox(-1F, -0.4F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.35F, -0.4F, -0.4F))
                .texOffs(252, 75).addBox(-0.5F, 5.6F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(3.3F, -0.6F, -2.4F, -0.0524F, 0F, -0.0524F));
        PartDefinition p_hair_tied = p_head.addOrReplaceChild("hair_tied", CubeListBuilder.create()
                .texOffs(189, 28).addBox(-3F, 0F, -0.75F, 6F, 6F, 2F, new CubeDeformation(0F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0.2F, 3.1F, 0.0524F, 0F, 0F));
        PartDefinition p_hair_tied2 = p_hair_tied.addOrReplaceChild("hair_tied2", CubeListBuilder.create()
                .texOffs(195, 38).addBox(-2.5F, 0F, -0.825F, 5F, 5F, 2F, new CubeDeformation(-0.1F, 0F, -0.375F)),
                PartPose.offset(0F, 5.8F, 0.1F));
        PartDefinition p_hair_loose = p_head.addOrReplaceChild("hair_loose", CubeListBuilder.create()
                .texOffs(0, 38).addBox(-3.8F, -0.625F, -0.8F, 2F, 6F, 2F, new CubeDeformation(-0.2F, -0.385F, -0.3F))
                .texOffs(75, 28).addBox(-2.25F, -0.4375F, -0.65F, 2F, 7F, 2F, new CubeDeformation(-0.15F, -0.2375F, -0.3F))
                .texOffs(9, 38).addBox(-0.7F, -0.35F, -0.8F, 2F, 6F, 2F, new CubeDeformation(-0.2F, -0.11F, -0.3F))
                .texOffs(84, 28).addBox(0.8F, -0.3F, -0.65F, 2F, 7F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.3F))
                .texOffs(68, 47).addBox(2.1F, -0.235F, -0.8F, 2F, 5F, 2F, new CubeDeformation(-0.3F, 0.005F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0.2F, 3.1F, 0.0524F, 0F, 0F));
        PartDefinition p_hair_loose2 = p_hair_loose.addOrReplaceChild("hair_loose2", CubeListBuilder.create()
                .texOffs(18, 38).addBox(-3.75F, -1.475F, -0.85F, 2F, 6F, 2F, new CubeDeformation(-0.35F, -0.475F, -0.45F))
                .texOffs(27, 38).addBox(-2.25F, -0.6625F, -0.7F, 2F, 6F, 2F, new CubeDeformation(-0.25F, -0.1625F, -0.45F))
                .texOffs(36, 38).addBox(-0.7F, -1.25F, -0.85F, 2F, 6F, 2F, new CubeDeformation(-0.3F, -0.25F, -0.45F))
                .texOffs(45, 38).addBox(0.8F, -0.55F, -0.7F, 2F, 6F, 2F, new CubeDeformation(-0.3F, -0.05F, -0.45F))
                .texOffs(77, 47).addBox(2.05F, -1.065F, -0.85F, 2F, 5F, 2F, new CubeDeformation(-0.45F, -0.065F, -0.45F)),
                PartPose.offset(0F, 5.6F, 0.1F));
        PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(185, 86).addBox(-4F, -0.7F, -4.025F, 8F, 1F, 1F, new CubeDeformation(-0.4F, 0.04F, -0.175F))
                .texOffs(161, 17).addBox(-3.925F, -0.7F, -3.9F, 1F, 1F, 8F, new CubeDeformation(-0.175F, 0F, -0.2F))
                .texOffs(180, 17).addBox(2.925F, -0.7F, -3.9F, 1F, 1F, 8F, new CubeDeformation(-0.175F, 0F, -0.2F)),
                PartPose.offset(0F, -6F, 0F));
        PartDefinition p_beak_f = p_crown.addOrReplaceChild("beak_f", CubeListBuilder.create()
                .texOffs(149, 81).addBox(-1F, -1.5F, -0.6F, 2F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.1F))
                .texOffs(80, 90).addBox(-0.5F, 0.3F, -0.875F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.1F, -0.125F))
                .texOffs(85, 90).addBox(-0.5F, -1.15F, -1.125F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.05F, -0.275F)),
                PartPose.offsetAndRotation(0F, -0.2F, -3.7F, -0.2094F, 0F, 0F));
        PartDefinition p_point1 = p_crown.addOrReplaceChild("point1", CubeListBuilder.create()
                .texOffs(70, 86).addBox(-0.5F, -1.75F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(-2.9F, -0.5F, -3.5F, -0.1396F, 0F, -0.2531F));
        PartDefinition p_point13 = p_crown.addOrReplaceChild("point13", CubeListBuilder.create()
                .texOffs(0, 81).addBox(-0.5F, -2.65F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.3F)),
                PartPose.offsetAndRotation(-1.7F, -0.5F, -3.5F, -0.1396F, 0F, -0.1484F));
        PartDefinition p_point30 = p_crown.addOrReplaceChild("point30", CubeListBuilder.create()
                .texOffs(28, 75).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.5F, -3.5F, -0.1396F, 0F, 0F));
        PartDefinition p_point47 = p_crown.addOrReplaceChild("point47", CubeListBuilder.create()
                .texOffs(5, 81).addBox(-0.5F, -2.65F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.3F)),
                PartPose.offsetAndRotation(1.7F, -0.5F, -3.5F, -0.1396F, 0F, 0.1484F));
        PartDefinition p_point59 = p_crown.addOrReplaceChild("point59", CubeListBuilder.create()
                .texOffs(75, 86).addBox(-0.5F, -1.75F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(2.9F, -0.5F, -3.5F, -0.1396F, 0F, 0.2531F));
        PartDefinition p_wing_r = p_crown.addOrReplaceChild("wing_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-3.7F, -0.3F, -1.6F, 0F, -0.2094F, 0F));
        PartDefinition p_wing_r0 = p_wing_r.addOrReplaceChild("wing_r0", CubeListBuilder.create()
                .texOffs(33, 75).addBox(-0.5F, -3.9F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.28F, -0.1F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -1.0123F, 0F, 0F));
        PartDefinition p_wing_r1 = p_wing_r.addOrReplaceChild("wing_r1", CubeListBuilder.create()
                .texOffs(38, 75).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.28F, -0.4F, 0F)),
                PartPose.offsetAndRotation(-0.1F, 0.35F, 0.3F, -1.3614F, 0F, 0F));
        PartDefinition p_wing_r2 = p_wing_r.addOrReplaceChild("wing_r2", CubeListBuilder.create()
                .texOffs(10, 81).addBox(-0.5F, -2.75F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.28F, -0.25F, 0F)),
                PartPose.offsetAndRotation(-0.2F, 0.7F, 0.6F, -1.7104F, 0F, 0F));
        PartDefinition p_wing_l = p_crown.addOrReplaceChild("wing_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.7F, -0.3F, -1.6F, 0F, 0.2094F, 0F));
        PartDefinition p_wing_l0 = p_wing_l.addOrReplaceChild("wing_l0", CubeListBuilder.create()
                .texOffs(43, 75).addBox(-0.5F, -3.9F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.28F, -0.1F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -1.0123F, 0F, 0F));
        PartDefinition p_wing_l1 = p_wing_l.addOrReplaceChild("wing_l1", CubeListBuilder.create()
                .texOffs(48, 75).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.28F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0.1F, 0.35F, 0.3F, -1.3614F, 0F, 0F));
        PartDefinition p_wing_l2 = p_wing_l.addOrReplaceChild("wing_l2", CubeListBuilder.create()
                .texOffs(15, 81).addBox(-0.5F, -2.75F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.28F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0.2F, 0.7F, 0.6F, -1.7104F, 0F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(40, 17).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.08F))
                .texOffs(19, 69).addBox(-2F, 3F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(233, 17).addBox(-1.5F, -0.5F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.02F))
                .texOffs(199, 17).addBox(-2F, 0.6F, -2F, 4F, 5F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.25F))
                .texOffs(67, 55).addBox(-2F, -1F, -1.8F, 4F, 2F, 4F, new CubeDeformation(-0.15F, 0F, -0.1F))
                .texOffs(168, 69).addBox(-2.35F, 1F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(177, 69).addBox(-2.35F, 2.2F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.21F, -0.3F, -0.3F))
                .texOffs(86, 75).addBox(-2.35F, 3.4F, -0.8F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.3F, 0F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(0, 62).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.05F))
                .texOffs(84, 55).addBox(-2F, -0.25F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.4F, -0.35F, -0.4F))
                .texOffs(90, 90).addBox(-1.6F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(95, 90).addBox(-0.88F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(100, 90).addBox(-0.16F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(105, 90).addBox(0.56F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_scythe = p_weapon_r.addOrReplaceChild("scythe", CubeListBuilder.create()
                .texOffs(33, 0).addBox(-1F, -9F, -1F, 2F, 14F, 2F, new CubeDeformation(-0.38F, 0F, -0.38F))
                .texOffs(54, 38).addBox(-1F, -3F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(70, 81).addBox(-1F, -3.45F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.05F, -0.15F, -0.05F))
                .texOffs(79, 81).addBox(-1F, 2.45F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.05F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shaft_low = p_scythe.addOrReplaceChild("shaft_low", CubeListBuilder.create()
                .texOffs(132, 0).addBox(-1F, 0F, -1F, 2F, 10F, 2F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(86, 47).addBox(-1F, 1.5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(68, 75).addBox(-1F, 9.3F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(20, 81).addBox(-0.5F, 10.45F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.05F, -0.45F, -0.05F)),
                PartPose.offsetAndRotation(0F, 4.8F, 0F, 0.1222F, 0F, 0F));
        PartDefinition p_shaft_top = p_scythe.addOrReplaceChild("shaft_top", CubeListBuilder.create()
                .texOffs(200, 0).addBox(-1F, -9F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.38F, 0F, -0.38F))
                .texOffs(77, 75).addBox(-1F, -9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(0F, -8.8F, 0F, -0.1047F, 0F, 0F));
        PartDefinition p_raven = p_shaft_top.addOrReplaceChild("raven", CubeListBuilder.create()
                .texOffs(21, 17).addBox(-2F, -3.7F, -2.4F, 4F, 5F, 5F, new CubeDeformation(-0.45F, -0.3F, -0.4F))
                .texOffs(53, 69).addBox(-1.5F, -4.1F, -1.3F, 3F, 1F, 4F, new CubeDeformation(-0.25F, -0.1F, -0.1F))
                .texOffs(13, 47).addBox(-1.5F, -3F, 1.6F, 3F, 5F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.4F))
                .texOffs(93, 75).addBox(-2.1F, -2.95F, -1.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F))
                .texOffs(100, 75).addBox(1.1F, -2.95F, -1.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(0F, -9.4F, 0F, 0.1047F, 0F, 0F));
        PartDefinition p_nape0 = p_raven.addOrReplaceChild("nape0", CubeListBuilder.create()
                .texOffs(153, 62).addBox(-0.5F, -3.61F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.2F, -0.39F, -0.2F))
                .texOffs(80, 86).addBox(-0.5F, -4.795F, -0.85F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.195F, -0.01F)),
                PartPose.offsetAndRotation(0F, -3.4F, 2.4F, -0.9076F, 0F, 0F));
        PartDefinition p_nape1 = p_raven.addOrReplaceChild("nape1", CubeListBuilder.create()
                .texOffs(160, 62).addBox(-0.5F, -3.89F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.2F, -0.11F, -0.2F))
                .texOffs(85, 86).addBox(-0.5F, -5.455F, -0.85F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.055F, -0.01F)),
                PartPose.offsetAndRotation(0F, -2.4F, 2.4F, -1.2915F, 0F, 0F));
        PartDefinition p_nape2 = p_raven.addOrReplaceChild("nape2", CubeListBuilder.create()
                .texOffs(167, 62).addBox(-0.5F, -3.68F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.2F, -0.32F, -0.2F))
                .texOffs(90, 86).addBox(-0.5F, -4.96F, -0.85F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.01F)),
                PartPose.offsetAndRotation(0F, -1F, 2.4F, -1.6755F, 0F, 0F));
        PartDefinition p_nape3 = p_raven.addOrReplaceChild("nape3", CubeListBuilder.create()
                .texOffs(231, 69).addBox(-0.5F, -2.83F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.2F, -0.17F, -0.2F))
                .texOffs(95, 86).addBox(-0.5F, -4.135F, -0.85F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.335F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0.3F, 2.4F, -2.0246F, 0F, 0F));
        PartDefinition p_blade0 = p_raven.addOrReplaceChild("blade0", CubeListBuilder.create()
                .texOffs(223, 28).addBox(-0.5F, -0.9625F, -4.45F, 1F, 3F, 5F, new CubeDeformation(-0.08F, -0.4625F, -0.45F))
                .texOffs(236, 28).addBox(-0.5F, 0.985F, -4.45F, 1F, 3F, 5F, new CubeDeformation(-0.26F, -0.485F, -0.41F))
                .texOffs(24, 47).addBox(-1F, -1.35F, -2.5F, 2F, 4F, 3F, new CubeDeformation(0F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(0F, -1.6F, -1.7F, 0.1745F, 0F, 0F));
        PartDefinition p_blade1 = p_blade0.addOrReplaceChild("blade1", CubeListBuilder.create()
                .texOffs(240, 38).addBox(-0.5F, -0.4825F, -4.45F, 1F, 2F, 5F, new CubeDeformation(-0.08F, -0.0325F, -0.45F))
                .texOffs(0, 47).addBox(-0.5F, 1.343F, -4.45F, 1F, 2F, 5F, new CubeDeformation(-0.26F, -0.043F, -0.45F))
                .texOffs(88, 81).addBox(-1F, -0.85F, -3F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.1F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, -3.88F, 0.1501F, 0F, 0F));
        PartDefinition p_blade2 = p_blade1.addOrReplaceChild("blade2", CubeListBuilder.create()
                .texOffs(26, 62).addBox(-0.5F, -0.525F, -3.9F, 1F, 2F, 4F, new CubeDeformation(-0.08F, -0.125F, 0F))
                .texOffs(37, 62).addBox(-0.5F, 1.13F, -3.9F, 1F, 2F, 4F, new CubeDeformation(-0.26F, -0.13F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, -3.88F, 0.1501F, 0F, 0F));
        PartDefinition p_blade3 = p_blade2.addOrReplaceChild("blade3", CubeListBuilder.create()
                .texOffs(48, 62).addBox(-0.5F, -0.59F, -3.85F, 1F, 2F, 4F, new CubeDeformation(-0.08F, -0.24F, -0.05F))
                .texOffs(59, 62).addBox(-0.5F, 0.846F, -3.85F, 1F, 2F, 4F, new CubeDeformation(-0.26F, -0.246F, -0.05F))
                .texOffs(97, 81).addBox(-1F, -0.85F, -2.9F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(0F, 0F, -3.78F, 0.1501F, 0F, 0F));
        PartDefinition p_blade4 = p_blade3.addOrReplaceChild("blade4", CubeListBuilder.create()
                .texOffs(70, 62).addBox(-0.5F, -0.6775F, -3.75F, 1F, 2F, 4F, new CubeDeformation(-0.08F, -0.3775F, -0.15F))
                .texOffs(81, 62).addBox(-0.5F, 0.491F, -3.75F, 1F, 2F, 4F, new CubeDeformation(-0.26F, -0.391F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0F, -3.68F, 0.1501F, 0F, 0F));
        PartDefinition p_blade5 = p_blade4.addOrReplaceChild("blade5", CubeListBuilder.create()
                .texOffs(124, 69).addBox(-0.5F, -0.2875F, -3.55F, 1F, 1F, 4F, new CubeDeformation(-0.08F, -0.0375F, -0.35F))
                .texOffs(135, 69).addBox(-0.5F, 0.565F, -3.55F, 1F, 1F, 4F, new CubeDeformation(-0.26F, -0.065F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, -3.48F, 0.1501F, 0F, 0F));
        PartDefinition p_blade6 = p_blade5.addOrReplaceChild("blade6", CubeListBuilder.create()
                .texOffs(146, 69).addBox(-0.5F, -0.42F, -3.45F, 1F, 1F, 4F, new CubeDeformation(-0.08F, -0.22F, -0.45F))
                .texOffs(157, 69).addBox(-0.5F, 0.068F, -3.45F, 1F, 1F, 4F, new CubeDeformation(-0.26F, -0.268F, -0.45F)),
                PartPose.offsetAndRotation(0F, 0F, -3.08F, 0.1501F, 0F, 0F));
        PartDefinition p_spur_r = p_forearm_r.addOrReplaceChild("spur_r", CubeListBuilder.create()
                .texOffs(25, 81).addBox(-0.5F, -2.7F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0.2F, 1.9F, -0.6632F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(53, 17).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.08F))
                .texOffs(36, 69).addBox(-2F, 3F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(0, 28).addBox(-1.5F, -0.5F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.02F))
                .texOffs(216, 17).addBox(-2F, 0.6F, -2F, 4F, 5F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.25F))
                .texOffs(101, 55).addBox(-2F, -1F, -1.8F, 4F, 2F, 4F, new CubeDeformation(-0.15F, 0F, -0.1F))
                .texOffs(186, 69).addBox(1.35F, 1F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(195, 69).addBox(1.35F, 2.2F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.21F, -0.3F, -0.3F))
                .texOffs(107, 75).addBox(1.35F, 3.4F, -0.8F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.3F, 0F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(13, 62).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.05F))
                .texOffs(118, 55).addBox(-2F, -0.25F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.4F, -0.35F, -0.4F))
                .texOffs(110, 90).addBox(-1.6F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(115, 90).addBox(-0.88F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(120, 90).addBox(-0.16F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(125, 90).addBox(0.56F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_spur_l = p_forearm_l.addOrReplaceChild("spur_l", CubeListBuilder.create()
                .texOffs(30, 81).addBox(-0.5F, -2.7F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0.2F, 1.9F, -0.6632F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_r = p_shoulder_r.addOrReplaceChild("plate_shoulder_r", CubeListBuilder.create()
                .texOffs(92, 17).addBox(-2.75F, -2.85F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.35F, -0.35F, -0.4F))
                .texOffs(151, 28).addBox(-3.2F, -1.2F, -2.5F, 4F, 3F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(68, 69).addBox(-1.4F, -3.15F, -2F, 3F, 1F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sf_r00 = p_plate_shoulder_r.addOrReplaceChild("sf_r00", CubeListBuilder.create()
                .texOffs(95, 47).addBox(-1F, -4.65F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -1.6F, -1.9F, 0F, -0.2356F, -2.0595F));
        PartDefinition p_sf_r01 = p_plate_shoulder_r.addOrReplaceChild("sf_r01", CubeListBuilder.create()
                .texOffs(104, 47).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, 0F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -1.6F, -0.63F, 0F, -0.0785F, -2.0595F));
        PartDefinition p_sf_r02 = p_plate_shoulder_r.addOrReplaceChild("sf_r02", CubeListBuilder.create()
                .texOffs(113, 47).addBox(-1F, -4.65F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -1.6F, 0.64F, 0F, 0.0785F, -2.0595F));
        PartDefinition p_sf_r03 = p_plate_shoulder_r.addOrReplaceChild("sf_r03", CubeListBuilder.create()
                .texOffs(122, 47).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, 0F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -1.6F, 1.91F, 0F, 0.2356F, -2.0595F));
        PartDefinition p_sf_r10 = p_plate_shoulder_r.addOrReplaceChild("sf_r10", CubeListBuilder.create()
                .texOffs(92, 62).addBox(-1F, -3.892F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.108F, -0.4F)),
                PartPose.offsetAndRotation(-2.1F, 0.2F, -1.9F, 0F, -0.2356F, -2.3387F));
        PartDefinition p_sf_r11 = p_plate_shoulder_r.addOrReplaceChild("sf_r11", CubeListBuilder.create()
                .texOffs(131, 47).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-2.1F, 0.2F, -0.63F, 0F, -0.0785F, -2.3387F));
        PartDefinition p_sf_r12 = p_plate_shoulder_r.addOrReplaceChild("sf_r12", CubeListBuilder.create()
                .texOffs(101, 62).addBox(-1F, -3.892F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.108F, -0.4F)),
                PartPose.offsetAndRotation(-2.1F, 0.2F, 0.64F, 0F, 0.0785F, -2.3387F));
        PartDefinition p_sf_r13 = p_plate_shoulder_r.addOrReplaceChild("sf_r13", CubeListBuilder.create()
                .texOffs(140, 47).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-2.1F, 0.2F, 1.91F, 0F, 0.2356F, -2.3387F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_l = p_shoulder_l.addOrReplaceChild("plate_shoulder_l", CubeListBuilder.create()
                .texOffs(115, 17).addBox(-2.25F, -2.85F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.35F, -0.35F, -0.4F))
                .texOffs(170, 28).addBox(-0.8F, -1.2F, -2.5F, 4F, 3F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(83, 69).addBox(-1.6F, -3.15F, -2F, 3F, 1F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sf_l00 = p_plate_shoulder_l.addOrReplaceChild("sf_l00", CubeListBuilder.create()
                .texOffs(149, 47).addBox(-1F, -4.65F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -1.6F, -1.9F, 0F, 0.2356F, 2.0595F));
        PartDefinition p_sf_l01 = p_plate_shoulder_l.addOrReplaceChild("sf_l01", CubeListBuilder.create()
                .texOffs(158, 47).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, 0F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -1.6F, -0.63F, 0F, 0.0785F, 2.0595F));
        PartDefinition p_sf_l02 = p_plate_shoulder_l.addOrReplaceChild("sf_l02", CubeListBuilder.create()
                .texOffs(167, 47).addBox(-1F, -4.65F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -1.6F, 0.64F, 0F, -0.0785F, 2.0595F));
        PartDefinition p_sf_l03 = p_plate_shoulder_l.addOrReplaceChild("sf_l03", CubeListBuilder.create()
                .texOffs(176, 47).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, 0F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -1.6F, 1.91F, 0F, -0.2356F, 2.0595F));
        PartDefinition p_sf_l10 = p_plate_shoulder_l.addOrReplaceChild("sf_l10", CubeListBuilder.create()
                .texOffs(110, 62).addBox(-1F, -3.892F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.108F, -0.4F)),
                PartPose.offsetAndRotation(2.1F, 0.2F, -1.9F, 0F, 0.2356F, 2.3387F));
        PartDefinition p_sf_l11 = p_plate_shoulder_l.addOrReplaceChild("sf_l11", CubeListBuilder.create()
                .texOffs(185, 47).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(2.1F, 0.2F, -0.63F, 0F, 0.0785F, 2.3387F));
        PartDefinition p_sf_l12 = p_plate_shoulder_l.addOrReplaceChild("sf_l12", CubeListBuilder.create()
                .texOffs(119, 62).addBox(-1F, -3.892F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.108F, -0.4F)),
                PartPose.offsetAndRotation(2.1F, 0.2F, 0.64F, 0F, -0.0785F, 2.3387F));
        PartDefinition p_sf_l13 = p_plate_shoulder_l.addOrReplaceChild("sf_l13", CubeListBuilder.create()
                .texOffs(194, 47).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(2.1F, 0.2F, 1.91F, 0F, -0.2356F, 2.3387F));
        PartDefinition p_mantle = p_chest.addOrReplaceChild("mantle", CubeListBuilder.create()
                .texOffs(219, 62).addBox(-4.5F, -1.15F, 0.2F, 9F, 3F, 2F, new CubeDeformation(-0.1F, -0.25F, 0F))
                .texOffs(210, 38).addBox(-5.5F, -1.2F, -2.95F, 3F, 3F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.05F))
                .texOffs(225, 38).addBox(2.5F, -1.2F, -2.95F, 3F, 3F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.05F)),
                PartPose.offset(0F, -6.6F, 1.2F));
        PartDefinition p_fan0 = p_mantle.addOrReplaceChild("fan0", CubeListBuilder.create()
                .texOffs(128, 62).addBox(-1.5F, -4.53F, -0.5F, 3F, 5F, 1F, new CubeDeformation(-0.45F, -0.47F, -0.33F)),
                PartPose.offsetAndRotation(-4F, -0.2F, 1F, -0.2094F, 0.4189F, -1.0821F));
        PartDefinition p_fan0t = p_fan0.addOrReplaceChild("fan0t", CubeListBuilder.create()
                .texOffs(156, 81).addBox(-1F, -1.9114F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.118F, -0.0886F, -0.33F))
                .texOffs(100, 86).addBox(-0.5F, -3.352F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.412F, -0.29F)),
                PartPose.offsetAndRotation(0F, -3.96F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan1 = p_mantle.addOrReplaceChild("fan1", CubeListBuilder.create()
                .texOffs(203, 47).addBox(-1.5F, -5.5786F, -0.5F, 3F, 6F, 1F, new CubeDeformation(-0.45F, -0.4214F, -0.33F)),
                PartPose.offsetAndRotation(-3F, -0.2F, 1.045F, -0.2313F, 0.3142F, -0.8116F));
        PartDefinition p_fan1t = p_fan1.addOrReplaceChild("fan1t", CubeListBuilder.create()
                .texOffs(114, 75).addBox(-1F, -2.6577F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.3423F, -0.33F))
                .texOffs(105, 86).addBox(-0.5F, -3.9876F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.2531F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.0571F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan2 = p_mantle.addOrReplaceChild("fan2", CubeListBuilder.create()
                .texOffs(212, 47).addBox(-1.5F, -5.6674F, -0.5F, 3F, 6F, 1F, new CubeDeformation(-0.45F, -0.3326F, -0.33F)),
                PartPose.offsetAndRotation(-2F, -0.2F, 1.45F, -0.2531F, 0.2094F, -0.5411F));
        PartDefinition p_fan2t = p_fan2.addOrReplaceChild("fan2t", CubeListBuilder.create()
                .texOffs(121, 75).addBox(-1F, -2.6976F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.3024F, -0.33F))
                .texOffs(110, 86).addBox(-0.5F, -4.0905F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.2274F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.2348F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan3 = p_mantle.addOrReplaceChild("fan3", CubeListBuilder.create()
                .texOffs(63, 38).addBox(-1.5F, -6.5957F, -0.5F, 3F, 7F, 1F, new CubeDeformation(-0.45F, -0.4043F, -0.33F)),
                PartPose.offsetAndRotation(-1F, -0.2F, 1.495F, -0.2749F, 0.1047F, -0.2705F));
        PartDefinition p_fan3t = p_fan3.addOrReplaceChild("fan3t", CubeListBuilder.create()
                .texOffs(128, 75).addBox(-1F, -2.8899F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.1101F, -0.33F))
                .texOffs(115, 86).addBox(-0.5F, -4.5868F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.1033F, -0.29F)),
                PartPose.offsetAndRotation(0F, -6.0915F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan4 = p_mantle.addOrReplaceChild("fan4", CubeListBuilder.create()
                .texOffs(72, 38).addBox(-1.5F, -6.516F, -0.5F, 3F, 7F, 1F, new CubeDeformation(-0.45F, -0.484F, -0.33F)),
                PartPose.offsetAndRotation(0F, -0.2F, 1.9F, -0.2967F, 0F, 0F));
        PartDefinition p_fan4t = p_fan4.addOrReplaceChild("fan4t", CubeListBuilder.create()
                .texOffs(135, 75).addBox(-1F, -2.8541F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.1459F, -0.33F))
                .texOffs(120, 86).addBox(-0.5F, -4.4944F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.1264F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.932F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan5 = p_mantle.addOrReplaceChild("fan5", CubeListBuilder.create()
                .texOffs(81, 38).addBox(-1.5F, -6.5957F, -0.5F, 3F, 7F, 1F, new CubeDeformation(-0.45F, -0.4043F, -0.33F)),
                PartPose.offsetAndRotation(1F, -0.2F, 1.495F, -0.2749F, -0.1047F, 0.2705F));
        PartDefinition p_fan5t = p_fan5.addOrReplaceChild("fan5t", CubeListBuilder.create()
                .texOffs(142, 75).addBox(-1F, -2.8899F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.1101F, -0.33F))
                .texOffs(125, 86).addBox(-0.5F, -4.5868F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.1033F, -0.29F)),
                PartPose.offsetAndRotation(0F, -6.0915F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan6 = p_mantle.addOrReplaceChild("fan6", CubeListBuilder.create()
                .texOffs(221, 47).addBox(-1.5F, -5.6674F, -0.5F, 3F, 6F, 1F, new CubeDeformation(-0.45F, -0.3326F, -0.33F)),
                PartPose.offsetAndRotation(2F, -0.2F, 1.45F, -0.2531F, -0.2094F, 0.5411F));
        PartDefinition p_fan6t = p_fan6.addOrReplaceChild("fan6t", CubeListBuilder.create()
                .texOffs(149, 75).addBox(-1F, -2.6976F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.3024F, -0.33F))
                .texOffs(130, 86).addBox(-0.5F, -4.0905F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.2274F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.2348F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan7 = p_mantle.addOrReplaceChild("fan7", CubeListBuilder.create()
                .texOffs(230, 47).addBox(-1.5F, -5.5786F, -0.5F, 3F, 6F, 1F, new CubeDeformation(-0.45F, -0.4214F, -0.33F)),
                PartPose.offsetAndRotation(3F, -0.2F, 1.045F, -0.2313F, -0.3142F, 0.8116F));
        PartDefinition p_fan7t = p_fan7.addOrReplaceChild("fan7t", CubeListBuilder.create()
                .texOffs(156, 75).addBox(-1F, -2.6577F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.3423F, -0.33F))
                .texOffs(135, 86).addBox(-0.5F, -3.9876F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.2531F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.0571F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan8 = p_mantle.addOrReplaceChild("fan8", CubeListBuilder.create()
                .texOffs(137, 62).addBox(-1.5F, -4.53F, -0.5F, 3F, 5F, 1F, new CubeDeformation(-0.45F, -0.47F, -0.33F)),
                PartPose.offsetAndRotation(4F, -0.2F, 1F, -0.2094F, -0.4189F, 1.0821F));
        PartDefinition p_fan8t = p_fan8.addOrReplaceChild("fan8t", CubeListBuilder.create()
                .texOffs(163, 81).addBox(-1F, -1.9114F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.118F, -0.0886F, -0.33F))
                .texOffs(140, 86).addBox(-0.5F, -3.352F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.412F, -0.29F)),
                PartPose.offsetAndRotation(0F, -3.96F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen0 = p_mantle.addOrReplaceChild("fen0", CubeListBuilder.create()
                .texOffs(163, 75).addBox(-1F, -2.776F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.224F, -0.33F)),
                PartPose.offsetAndRotation(-3.8F, 0F, 0.55F, -0.1222F, 0.4189F, -1.0123F));
        PartDefinition p_fen0t = p_fen0.addOrReplaceChild("fen0t", CubeListBuilder.create()
                .texOffs(170, 81).addBox(-1F, -1.5729F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.4271F, -0.33F))
                .texOffs(130, 90).addBox(-0.5F, -1.9784F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.1304F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.452F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen1 = p_mantle.addOrReplaceChild("fen1", CubeListBuilder.create()
                .texOffs(170, 75).addBox(-1F, -2.9086F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.0914F, -0.33F)),
                PartPose.offsetAndRotation(-2.7143F, 0F, 0.8071F, -0.1471F, 0.2992F, -0.7231F));
        PartDefinition p_fen1t = p_fen1.addOrReplaceChild("fen1t", CubeListBuilder.create()
                .texOffs(177, 81).addBox(-1F, -1.6324F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.3676F, -0.33F))
                .texOffs(135, 90).addBox(-0.5F, -2.132F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.092F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.7171F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen2 = p_mantle.addOrReplaceChild("fen2", CubeListBuilder.create()
                .texOffs(238, 69).addBox(-1F, -3.5411F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.05F, -0.4589F, -0.33F)),
                PartPose.offsetAndRotation(-1.6286F, 0F, 1.0643F, -0.172F, 0.1795F, -0.4338F));
        PartDefinition p_fen2t = p_fen2.addOrReplaceChild("fen2t", CubeListBuilder.create()
                .texOffs(184, 81).addBox(-1F, -1.6919F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.3081F, -0.33F))
                .texOffs(140, 90).addBox(-0.5F, -2.2856F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.0536F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.9823F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen3 = p_mantle.addOrReplaceChild("fen3", CubeListBuilder.create()
                .texOffs(245, 69).addBox(-1F, -3.6737F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.05F, -0.3263F, -0.33F)),
                PartPose.offsetAndRotation(-0.5429F, 0F, 1.3214F, -0.197F, 0.0598F, -0.1446F));
        PartDefinition p_fen3t = p_fen3.addOrReplaceChild("fen3t", CubeListBuilder.create()
                .texOffs(191, 81).addBox(-1F, -1.7514F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.2486F, -0.33F))
                .texOffs(145, 90).addBox(-0.5F, -2.4392F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.0152F, -0.33F)),
                PartPose.offsetAndRotation(0F, -3.2474F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen4 = p_mantle.addOrReplaceChild("fen4", CubeListBuilder.create()
                .texOffs(0, 75).addBox(-1F, -3.6737F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.05F, -0.3263F, -0.33F)),
                PartPose.offsetAndRotation(0.5429F, 0F, 1.3214F, -0.197F, -0.0598F, 0.1446F));
        PartDefinition p_fen4t = p_fen4.addOrReplaceChild("fen4t", CubeListBuilder.create()
                .texOffs(198, 81).addBox(-1F, -1.7514F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.2486F, -0.33F))
                .texOffs(150, 90).addBox(-0.5F, -2.4392F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.0152F, -0.33F)),
                PartPose.offsetAndRotation(0F, -3.2474F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen5 = p_mantle.addOrReplaceChild("fen5", CubeListBuilder.create()
                .texOffs(7, 75).addBox(-1F, -3.5411F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.05F, -0.4589F, -0.33F)),
                PartPose.offsetAndRotation(1.6286F, 0F, 1.0643F, -0.172F, -0.1795F, 0.4338F));
        PartDefinition p_fen5t = p_fen5.addOrReplaceChild("fen5t", CubeListBuilder.create()
                .texOffs(205, 81).addBox(-1F, -1.6919F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.3081F, -0.33F))
                .texOffs(155, 90).addBox(-0.5F, -2.2856F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.0536F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.9823F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen6 = p_mantle.addOrReplaceChild("fen6", CubeListBuilder.create()
                .texOffs(177, 75).addBox(-1F, -2.9086F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.0914F, -0.33F)),
                PartPose.offsetAndRotation(2.7143F, 0F, 0.8071F, -0.1471F, -0.2992F, 0.7231F));
        PartDefinition p_fen6t = p_fen6.addOrReplaceChild("fen6t", CubeListBuilder.create()
                .texOffs(212, 81).addBox(-1F, -1.6324F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.3676F, -0.33F))
                .texOffs(160, 90).addBox(-0.5F, -2.132F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.092F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.7171F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen7 = p_mantle.addOrReplaceChild("fen7", CubeListBuilder.create()
                .texOffs(184, 75).addBox(-1F, -2.776F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.224F, -0.33F)),
                PartPose.offsetAndRotation(3.8F, 0F, 0.55F, -0.1222F, -0.4189F, 1.0123F));
        PartDefinition p_fen7t = p_fen7.addOrReplaceChild("fen7t", CubeListBuilder.create()
                .texOffs(219, 81).addBox(-1F, -1.5729F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.4271F, -0.33F))
                .texOffs(165, 90).addBox(-0.5F, -1.9784F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.1304F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.452F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(232, 0).addBox(-5F, -0.4F, -0.15F, 10F, 9F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(0F, -5.8F, 2.7F, 0.1047F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(138, 17).addBox(-5F, -0.2F, -0.15F, 10F, 8F, 1F, new CubeDeformation(0F, -0.2F, -0.17F))
                .texOffs(226, 81).addBox(-0.24F, -0.88F, 0.255F, 2F, 2F, 1F, new CubeDeformation(-0.16F, -0.44F, -0.395F))
                .texOffs(145, 86).addBox(1.38F, -0.04F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(35, 81).addBox(-0.86F, -0.26F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.38F, -0.395F))
                .texOffs(222, 86).addBox(2F, 0.46F, 0.255F, 2F, 1F, 1F, new CubeDeformation(-0.16F, -0.22F, -0.395F))
                .texOffs(174, 62).addBox(-0.52F, 0.42F, 0.255F, 2F, 5F, 1F, new CubeDeformation(-0.44F, -0.26F, -0.395F))
                .texOffs(170, 90).addBox(1.94F, 1.02F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(53, 75).addBox(0.82F, 0.92F, 0.255F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(150, 86).addBox(-1.42F, 1.08F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(155, 86).addBox(-1.98F, 1.64F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(160, 86).addBox(1.38F, 2.2F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(165, 86).addBox(-0.86F, 1.92F, 0.215F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.435F))
                .texOffs(58, 75).addBox(-2.54F, 2.04F, 0.255F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(170, 86).addBox(-1.42F, 2.48F, 0.215F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.435F))
                .texOffs(63, 75).addBox(-3.1F, 2.6F, 0.255F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(40, 81).addBox(-0.86F, 3.1F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.38F, -0.395F))
                .texOffs(175, 86).addBox(-1.98F, 3.04F, 0.215F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.435F))
                .texOffs(45, 81).addBox(-3.66F, 3.38F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.1F, -0.395F))
                .texOffs(50, 81).addBox(-1.42F, 3.94F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.1F, -0.395F))
                .texOffs(175, 90).addBox(-1.98F, 4.38F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(180, 86).addBox(-0.3F, 5F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(180, 90).addBox(0.26F, 6.06F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(185, 90).addBox(-1.98F, 6.06F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(181, 62).addBox(-5.4571F, -0.2377F, -0.2F, 2F, 5F, 1F, new CubeDeformation(-0.2571F, -0.1377F, -0.18F))
                .texOffs(188, 62).addBox(-3.9714F, -0.113F, -0.08F, 2F, 5F, 1F, new CubeDeformation(-0.2571F, -0.013F, -0.18F))
                .texOffs(90, 38).addBox(-2.4857F, -0.5653F, -0.2F, 2F, 7F, 1F, new CubeDeformation(-0.2571F, -0.4653F, -0.18F))
                .texOffs(97, 38).addBox(-1F, -0.4407F, -0.08F, 2F, 7F, 1F, new CubeDeformation(-0.2571F, -0.3407F, -0.18F))
                .texOffs(104, 38).addBox(0.4857F, -0.5596F, -0.2F, 2F, 7F, 1F, new CubeDeformation(-0.2571F, -0.4596F, -0.18F))
                .texOffs(195, 62).addBox(1.9714F, -0.1016F, -0.08F, 2F, 5F, 1F, new CubeDeformation(-0.2571F, -0.0016F, -0.18F))
                .texOffs(202, 62).addBox(3.4571F, -0.2206F, -0.2F, 2F, 5F, 1F, new CubeDeformation(-0.2571F, -0.1206F, -0.18F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_torn_cape = p_chest.addOrReplaceChild("torn_cape", CubeListBuilder.create()
                .texOffs(206, 28).addBox(-3.5F, 0F, -0.2F, 7F, 7F, 1F, new CubeDeformation(-0.1F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -5.8F, 2.7F, 0.1047F, 0F, 0F));
        PartDefinition p_torn_cape2 = p_torn_cape.addOrReplaceChild("torn_cape2", CubeListBuilder.create()
                .texOffs(35, 47).addBox(-3.5F, -0.4F, -0.225F, 4F, 6F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.225F))
                .texOffs(204, 69).addBox(0.3F, -0.3F, -0.225F, 3F, 4F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.225F)),
                PartPose.offset(0F, 6.8F, 0F));
        PartDefinition p_rib_r = p_belly.addOrReplaceChild("rib_r", CubeListBuilder.create()
                .texOffs(209, 62).addBox(-0.5F, -0.35F, -0.55F, 1F, 5F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.1F)),
                PartPose.offsetAndRotation(-2.9F, -4.2F, -1.7F, 0F, 0F, -0.2443F));
        PartDefinition p_rib_l = p_belly.addOrReplaceChild("rib_l", CubeListBuilder.create()
                .texOffs(214, 62).addBox(-0.5F, -0.35F, -0.55F, 1F, 5F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.1F)),
                PartPose.offsetAndRotation(2.9F, -4.2F, -1.7F, 0F, 0F, 0.2443F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(66, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F))
                .texOffs(135, 55).addBox(-2F, 4.3F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.3F, -0.05F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(13, 28).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.1F))
                .texOffs(169, 55).addBox(-2F, -1.4F, -2.5F, 4F, 3F, 3F, new CubeDeformation(-0.25F, -0.4F, -0.3F))
                .texOffs(213, 69).addBox(-1.5F, 1.2F, -2F, 3F, 4F, 1F, new CubeDeformation(-0.15F, 0F, 0F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(184, 55).addBox(-1.5F, -0.8F, -2.1F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(98, 69).addBox(-1.5F, -0.1F, -4.05F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(106, 81).addBox(-1F, 0.7F, -0.05F, 2F, 1F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.41F))
                .texOffs(115, 81).addBox(-1F, 0.595F, -5.25F, 2F, 1F, 2F, new CubeDeformation(-0.1F, -0.105F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(79, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F))
                .texOffs(152, 55).addBox(-2F, 4.3F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.3F, -0.05F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(26, 28).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.1F))
                .texOffs(199, 55).addBox(-2F, -1.4F, -2.5F, 4F, 3F, 3F, new CubeDeformation(-0.25F, -0.4F, -0.3F))
                .texOffs(222, 69).addBox(-1.5F, 1.2F, -2F, 3F, 4F, 1F, new CubeDeformation(-0.15F, 0F, 0F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(214, 55).addBox(-1.5F, -0.8F, -2.1F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(111, 69).addBox(-1.5F, -0.1F, -4.05F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(124, 81).addBox(-1F, 0.7F, -0.05F, 2F, 1F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.41F))
                .texOffs(133, 81).addBox(-1F, 0.595F, -5.25F, 2F, 1F, 2F, new CubeDeformation(-0.1F, -0.105F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(178, 38).addBox(-3.5F, -0.3F, -0.5F, 7F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.18F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create()
                .texOffs(46, 47).addBox(-4.1F, -0.4F, -0.5F, 4F, 6F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.17F))
                .texOffs(57, 47).addBox(0.1F, -0.4F, -0.5F, 4F, 6F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.17F))
                .texOffs(233, 81).addBox(-4.1667F, 4.9615F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4667F, -0.1885F, -0.22F))
                .texOffs(229, 86).addBox(-3.1F, 4.9844F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4667F, -0.1656F, -0.22F))
                .texOffs(240, 81).addBox(-2.0333F, 4.9745F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4667F, -0.1755F, -0.22F))
                .texOffs(247, 81).addBox(0.0333F, 5.0717F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4667F, -0.0783F, -0.22F))
                .texOffs(236, 86).addBox(1.1F, 5.0946F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4667F, -0.0554F, -0.22F))
                .texOffs(0, 86).addBox(2.1667F, 5.0847F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4667F, -0.0653F, -0.22F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(140, 38).addBox(-4F, -0.3F, -0.5F, 8F, 6F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.18F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create()
                .texOffs(159, 38).addBox(-4F, -0.3F, -0.5F, 8F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.16F))
                .texOffs(7, 86).addBox(-4.3333F, 5.1453F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3333F, -0.2047F, -0.22F))
                .texOffs(191, 75).addBox(-3F, 5.049F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.3333F, -0.301F, -0.22F))
                .texOffs(14, 86).addBox(-1.6667F, 5.1616F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3333F, -0.1884F, -0.22F))
                .texOffs(198, 75).addBox(-0.3333F, 5.0653F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.3333F, -0.2847F, -0.22F))
                .texOffs(21, 86).addBox(1F, 5.1779F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3333F, -0.1721F, -0.22F))
                .texOffs(205, 75).addBox(2.3333F, 5.0816F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.3333F, -0.2684F, -0.22F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(72, 0).addBox(-0.5F, -0.8F, -3F, 1F, 7F, 6F, new CubeDeformation(-0.15F, -0.2F, 0F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_side_r = p_tasset_r.addOrReplaceChild("side_r", CubeListBuilder.create()
                .texOffs(166, 0).addBox(-0.5F, -0.2F, -3.5F, 1F, 4F, 7F, new CubeDeformation(-0.17F, -0.2F, -0.4F))
                .texOffs(14, 75).addBox(-0.5F, 3.0557F, -3.325F, 1F, 3F, 2F, new CubeDeformation(-0.2F, -0.4443F, -0.185F))
                .texOffs(212, 75).addBox(-0.5F, 3.4808F, -1.775F, 1F, 2F, 2F, new CubeDeformation(-0.16F, -0.0192F, -0.225F))
                .texOffs(21, 75).addBox(-0.5F, 3.272F, -0.225F, 1F, 3F, 2F, new CubeDeformation(-0.2F, -0.228F, -0.225F))
                .texOffs(28, 86).addBox(-0.5F, 3.496F, 1.325F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.004F, -0.185F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0F, 0F, -0.0524F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(87, 0).addBox(-0.5F, -0.8F, -3F, 1F, 7F, 6F, new CubeDeformation(-0.15F, -0.2F, 0F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_side_l = p_tasset_l.addOrReplaceChild("side_l", CubeListBuilder.create()
                .texOffs(183, 0).addBox(-0.5F, -0.2F, -3.5F, 1F, 4F, 7F, new CubeDeformation(-0.17F, -0.2F, -0.4F))
                .texOffs(219, 75).addBox(-0.5F, 3.0337F, -3.325F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.4663F, -0.185F))
                .texOffs(226, 75).addBox(-0.5F, 3.1468F, -1.775F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.3532F, -0.225F))
                .texOffs(233, 75).addBox(-0.5F, 3.25F, -0.225F, 1F, 2F, 2F, new CubeDeformation(-0.16F, -0.25F, -0.225F))
                .texOffs(240, 75).addBox(-0.5F, 3.374F, 1.325F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.126F, -0.185F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0F, 0F, 0.0524F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
