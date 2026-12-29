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
                .texOffs(98, 32).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.25F, 0.05F, -0.15F))
                .texOffs(48, 42).addBox(-4F, -1.05F, -3F, 8F, 1F, 6F, new CubeDeformation(-0.05F, -0.05F, -0.4F))
                .texOffs(111, 59).addBox(-2.5F, -2.5F, -3.35F, 5F, 5F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.15F))
                .texOffs(128, 96).addBox(-0.65F, -1.875F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.125F, -0.25F, -0.295F))
                .texOffs(133, 96).addBox(-1.15F, -1.5F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(138, 96).addBox(-0.15F, -1.375F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, 0F, -0.295F))
                .texOffs(143, 96).addBox(-1.65F, -1.5F, -3.775F, 1F, 1F, 1F, new CubeDeformation(-0.125F, -0.375F, -0.275F))
                .texOffs(148, 96).addBox(-0.9F, -1.5F, -3.775F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.275F))
                .texOffs(49, 92).addBox(-0.525F, -1.125F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.295F))
                .texOffs(153, 96).addBox(-1.4F, -1.25F, -3.775F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.275F))
                .texOffs(54, 92).addBox(-0.9F, -1.125F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.295F))
                .texOffs(158, 96).addBox(0.1F, -1F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(163, 96).addBox(0.35F, -0.75F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(168, 96).addBox(-1.15F, -0.5F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(173, 96).addBox(-0.15F, -0.625F, -3.685F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.365F))
                .texOffs(59, 92).addBox(0.6F, -0.625F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.295F))
                .texOffs(178, 96).addBox(0.1F, -0.375F, -3.685F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.365F))
                .texOffs(64, 92).addBox(0.85F, -0.375F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.295F))
                .texOffs(183, 96).addBox(-0.15F, 0.125F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, 0F, -0.295F))
                .texOffs(188, 96).addBox(0.35F, -0.125F, -3.685F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.25F, -0.365F))
                .texOffs(69, 92).addBox(1.1F, -0.25F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F))
                .texOffs(74, 92).addBox(0.1F, 0F, -3.755F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F))
                .texOffs(193, 96).addBox(0.35F, 0.25F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F))
                .texOffs(198, 96).addBox(-0.4F, 0.75F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.125F, -0.295F))
                .texOffs(203, 96).addBox(-0.65F, 1F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F))
                .texOffs(208, 96).addBox(0.35F, 1F, -3.755F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.375F, -0.295F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(192, 0).addBox(-3.5F, -5.2F, -2F, 7F, 6F, 4F, new CubeDeformation(-0.45F, -0.4F, -0.2F))
                .texOffs(217, 59).addBox(-1F, -4.7F, -2.425F, 2F, 5F, 1F, new CubeDeformation(-0.45F, -0.1F, -0.275F))
                .texOffs(127, 51).addBox(-3.5F, -5F, -2.5F, 7F, 1F, 5F, new CubeDeformation(-0.15F, -0.1F, -0.4F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(133, 0).addBox(-4F, -7F, -2F, 8F, 7F, 4F, new CubeDeformation(-0.38F, 0.02F, 0.02F))
                .texOffs(175, 51).addBox(-3.5F, -5.85F, -3.425F, 7F, 4F, 2F, new CubeDeformation(-0.4F, -0.45F, -0.475F))
                .texOffs(137, 79).addBox(-3F, -4.95F, -3.575F, 6F, 2F, 1F, new CubeDeformation(-0.4F, -0.05F, -0.225F))
                .texOffs(70, 66).addBox(-2.5F, -7.95F, -2F, 5F, 1F, 4F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(103, 0).addBox(-4.15F, -6.8F, -2.5F, 2F, 7F, 5F, new CubeDeformation(-0.35F, -0.4F, -0.2F))
                .texOffs(118, 0).addBox(2.15F, -6.8F, -2.5F, 2F, 7F, 5F, new CubeDeformation(-0.35F, -0.4F, -0.2F))
                .texOffs(152, 51).addBox(-3F, -7.45F, -2.55F, 6F, 1F, 5F, new CubeDeformation(0F, -0.05F, -0.05F))
                .texOffs(81, 84).addBox(-1F, -7.1F, -3.15F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.1F, -0.15F))
                .texOffs(213, 96).addBox(-0.5F, -6.6F, -3.6F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.1F, -0.3F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(124, 59).addBox(-1.5F, -1.85F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.25F, -0.15F, -0.25F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(10, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(79, 92).addBox(-0.5F, -4.25F, -4.075F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, -0.225F))
                .texOffs(13, 32).addBox(-4.2F, -7.1F, -3.775F, 2F, 7F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.025F))
                .texOffs(43, 0).addBox(-4.1F, -7.6F, -2.6F, 1F, 9F, 6F, new CubeDeformation(0F, -0.4F, -0.4F))
                .texOffs(22, 32).addBox(2.2F, -7.1F, -3.775F, 2F, 7F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.025F))
                .texOffs(58, 0).addBox(3.1F, -7.6F, -2.6F, 1F, 9F, 6F, new CubeDeformation(0F, -0.4F, -0.4F))
                .texOffs(67, 32).addBox(-4F, -7.9F, -3.55F, 8F, 1F, 7F, new CubeDeformation(-0.26F, -0.1F, -0.01F))
                .texOffs(0, 21).addBox(-4F, -7.5F, 2.3F, 8F, 8F, 2F, new CubeDeformation(-0.3F, -0.06F, -0.3F)),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_brow_r = p_head.addOrReplaceChild("brow_r", CubeListBuilder.create()
                .texOffs(248, 92).addBox(-1.5F, -0.5F, -0.51F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.29F)),
                PartPose.offsetAndRotation(-1.8F, -4.75F, -3.42F, 0F, 0F, 0.2269F));
        PartDefinition p_lock_r = p_head.addOrReplaceChild("lock_r", CubeListBuilder.create()
                .texOffs(31, 32).addBox(-1F, -0.4F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.35F, -0.4F, -0.4F))
                .texOffs(77, 79).addBox(-0.5F, 5.6F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(-3.3F, -0.6F, -2.4F, -0.0524F, 0F, 0.0524F));
        PartDefinition p_brow_l = p_head.addOrReplaceChild("brow_l", CubeListBuilder.create()
                .texOffs(0, 96).addBox(-1.5F, -0.5F, -0.51F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.29F)),
                PartPose.offsetAndRotation(1.8F, -4.75F, -3.42F, 0F, 0F, -0.2269F));
        PartDefinition p_lock_l = p_head.addOrReplaceChild("lock_l", CubeListBuilder.create()
                .texOffs(40, 32).addBox(-1F, -0.4F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.35F, -0.4F, -0.4F))
                .texOffs(82, 79).addBox(-0.5F, 5.6F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(3.3F, -0.6F, -2.4F, -0.0524F, 0F, -0.0524F));
        PartDefinition p_hair_tied = p_head.addOrReplaceChild("hair_tied", CubeListBuilder.create()
                .texOffs(163, 32).addBox(-3F, 0F, -0.75F, 6F, 6F, 2F, new CubeDeformation(0F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0.2F, 3.1F, 0.0524F, 0F, 0F));
        PartDefinition p_hair_tied2 = p_hair_tied.addOrReplaceChild("hair_tied2", CubeListBuilder.create()
                .texOffs(132, 42).addBox(-2.5F, 0F, -0.825F, 5F, 5F, 2F, new CubeDeformation(-0.1F, 0F, -0.375F)),
                PartPose.offset(0F, 5.8F, 0.1F));
        PartDefinition p_hair_loose = p_head.addOrReplaceChild("hair_loose", CubeListBuilder.create()
                .texOffs(197, 32).addBox(-3.8F, -0.625F, -0.8F, 2F, 6F, 2F, new CubeDeformation(-0.2F, -0.385F, -0.3F))
                .texOffs(49, 32).addBox(-2.25F, -0.4375F, -0.65F, 2F, 7F, 2F, new CubeDeformation(-0.15F, -0.2375F, -0.3F))
                .texOffs(206, 32).addBox(-0.7F, -0.35F, -0.8F, 2F, 6F, 2F, new CubeDeformation(-0.2F, -0.11F, -0.3F))
                .texOffs(58, 32).addBox(0.8F, -0.3F, -0.65F, 2F, 7F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.3F))
                .texOffs(210, 42).addBox(2.1F, -0.235F, -0.8F, 2F, 5F, 2F, new CubeDeformation(-0.3F, 0.005F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0.2F, 3.1F, 0.0524F, 0F, 0F));
        PartDefinition p_hair_loose2 = p_hair_loose.addOrReplaceChild("hair_loose2", CubeListBuilder.create()
                .texOffs(215, 32).addBox(-3.75F, -1.475F, -0.85F, 2F, 6F, 2F, new CubeDeformation(-0.35F, -0.475F, -0.45F))
                .texOffs(224, 32).addBox(-2.25F, -0.6625F, -0.7F, 2F, 6F, 2F, new CubeDeformation(-0.25F, -0.1625F, -0.45F))
                .texOffs(233, 32).addBox(-0.7F, -1.25F, -0.85F, 2F, 6F, 2F, new CubeDeformation(-0.3F, -0.25F, -0.45F))
                .texOffs(242, 32).addBox(0.8F, -0.55F, -0.7F, 2F, 6F, 2F, new CubeDeformation(-0.3F, -0.05F, -0.45F))
                .texOffs(219, 42).addBox(2.05F, -1.065F, -0.85F, 2F, 5F, 2F, new CubeDeformation(-0.45F, -0.065F, -0.45F)),
                PartPose.offset(0F, 5.6F, 0.1F));
        PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(229, 92).addBox(-4F, -0.7F, -4.025F, 8F, 1F, 1F, new CubeDeformation(-0.4F, 0.04F, -0.175F))
                .texOffs(142, 21).addBox(-3.925F, -0.7F, -3.9F, 1F, 1F, 8F, new CubeDeformation(-0.175F, 0F, -0.2F))
                .texOffs(161, 21).addBox(2.925F, -0.7F, -3.9F, 1F, 1F, 8F, new CubeDeformation(-0.175F, 0F, -0.2F)),
                PartPose.offset(0F, -6F, 0F));
        PartDefinition p_beak_f = p_crown.addOrReplaceChild("beak_f", CubeListBuilder.create()
                .texOffs(88, 84).addBox(-1F, -1.5F, -0.6F, 2F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.1F))
                .texOffs(218, 96).addBox(-0.5F, 0.3F, -0.875F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.1F, -0.125F))
                .texOffs(223, 96).addBox(-0.5F, -1.15F, -1.125F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.05F, -0.275F)),
                PartPose.offsetAndRotation(0F, -0.2F, -3.7F, -0.2094F, 0F, 0F));
        PartDefinition p_point1 = p_crown.addOrReplaceChild("point1", CubeListBuilder.create()
                .texOffs(84, 92).addBox(-0.5F, -1.75F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(-2.9F, -0.5F, -3.5F, -0.1396F, 0F, -0.2531F));
        PartDefinition p_point13 = p_crown.addOrReplaceChild("point13", CubeListBuilder.create()
                .texOffs(87, 79).addBox(-0.5F, -2.65F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.3F)),
                PartPose.offsetAndRotation(-1.7F, -0.5F, -3.5F, -0.1396F, 0F, -0.1484F));
        PartDefinition p_point30 = p_crown.addOrReplaceChild("point30", CubeListBuilder.create()
                .texOffs(78, 73).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.5F, -3.5F, -0.1396F, 0F, 0F));
        PartDefinition p_point47 = p_crown.addOrReplaceChild("point47", CubeListBuilder.create()
                .texOffs(92, 79).addBox(-0.5F, -2.65F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.3F)),
                PartPose.offsetAndRotation(1.7F, -0.5F, -3.5F, -0.1396F, 0F, 0.1484F));
        PartDefinition p_point59 = p_crown.addOrReplaceChild("point59", CubeListBuilder.create()
                .texOffs(89, 92).addBox(-0.5F, -1.75F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(2.9F, -0.5F, -3.5F, -0.1396F, 0F, 0.2531F));
        PartDefinition p_wing_r = p_crown.addOrReplaceChild("wing_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-3.7F, -0.3F, -1.6F, 0F, -0.2094F, 0F));
        PartDefinition p_wing_r0 = p_wing_r.addOrReplaceChild("wing_r0", CubeListBuilder.create()
                .texOffs(83, 73).addBox(-0.5F, -3.9F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.28F, -0.1F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -1.0123F, 0F, 0F));
        PartDefinition p_wing_r1 = p_wing_r.addOrReplaceChild("wing_r1", CubeListBuilder.create()
                .texOffs(88, 73).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.28F, -0.4F, 0F)),
                PartPose.offsetAndRotation(-0.1F, 0.35F, 0.3F, -1.3614F, 0F, 0F));
        PartDefinition p_wing_r2 = p_wing_r.addOrReplaceChild("wing_r2", CubeListBuilder.create()
                .texOffs(97, 79).addBox(-0.5F, -2.75F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.28F, -0.25F, 0F)),
                PartPose.offsetAndRotation(-0.2F, 0.7F, 0.6F, -1.7104F, 0F, 0F));
        PartDefinition p_wing_l = p_crown.addOrReplaceChild("wing_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.7F, -0.3F, -1.6F, 0F, 0.2094F, 0F));
        PartDefinition p_wing_l0 = p_wing_l.addOrReplaceChild("wing_l0", CubeListBuilder.create()
                .texOffs(93, 73).addBox(-0.5F, -3.9F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.28F, -0.1F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -1.0123F, 0F, 0F));
        PartDefinition p_wing_l1 = p_wing_l.addOrReplaceChild("wing_l1", CubeListBuilder.create()
                .texOffs(98, 73).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.28F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0.1F, 0.35F, 0.3F, -1.3614F, 0F, 0F));
        PartDefinition p_wing_l2 = p_wing_l.addOrReplaceChild("wing_l2", CubeListBuilder.create()
                .texOffs(102, 79).addBox(-0.5F, -2.75F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.28F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0.2F, 0.7F, 0.6F, -1.7104F, 0F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(21, 21).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.08F))
                .texOffs(89, 66).addBox(-2F, 3F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(214, 21).addBox(-1.5F, -0.5F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.02F))
                .texOffs(180, 21).addBox(-2F, 0.6F, -2F, 4F, 5F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.25F))
                .texOffs(194, 51).addBox(-2F, -1F, -1.8F, 4F, 2F, 4F, new CubeDeformation(-0.15F, 0F, -0.1F))
                .texOffs(190, 66).addBox(-2.35F, 1F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(199, 66).addBox(-2.35F, 2.2F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.21F, -0.3F, -0.3F))
                .texOffs(146, 73).addBox(-2.35F, 3.4F, -0.8F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.3F, 0F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(137, 59).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.05F))
                .texOffs(211, 51).addBox(-2F, -0.25F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.4F, -0.35F, -0.4F))
                .texOffs(228, 96).addBox(-1.6F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(233, 96).addBox(-0.88F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(238, 96).addBox(-0.16F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(243, 96).addBox(0.56F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_scythe = p_weapon_r.addOrReplaceChild("scythe", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -13.8F, -0.5F, 1F, 19F, 1F, new CubeDeformation(-0.124F, 0F, -0.124F))
                .texOffs(117, 51).addBox(-0.5F, -3F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.0459F, -0.2F, -0.0459F))
                .texOffs(95, 84).addBox(-0.5F, -3.63F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1785F, -0.33F, -0.2239F))
                .texOffs(9, 96).addBox(-1F, -3.63F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2239F, -0.342F, -0.1785F))
                .texOffs(102, 84).addBox(-0.5F, 2.62F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1785F, -0.33F, -0.2239F))
                .texOffs(16, 96).addBox(-1F, 2.62F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2239F, -0.342F, -0.1785F))
                .texOffs(109, 84).addBox(-0.5F, -8.73F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2245F, -0.33F, -0.3348F))
                .texOffs(23, 96).addBox(-1F, -8.73F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3348F, -0.342F, -0.2245F))
                .texOffs(116, 84).addBox(-0.5F, -9.63F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2245F, -0.33F, -0.3348F))
                .texOffs(30, 96).addBox(-1F, -9.63F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3348F, -0.342F, -0.2245F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_scythe_o = p_scythe.addOrReplaceChild("scythe_o", CubeListBuilder.create()
                .texOffs(5, 0).addBox(-0.5F, -13.8F, -0.5F, 1F, 19F, 1F, new CubeDeformation(-0.124F, -0.012F, -0.124F))
                .texOffs(122, 51).addBox(-0.5F, -3F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.0459F, -0.212F, -0.0459F))
                .texOffs(123, 84).addBox(-0.5F, -3.63F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1785F, -0.354F, -0.2239F))
                .texOffs(37, 96).addBox(-1F, -3.63F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2239F, -0.366F, -0.1785F))
                .texOffs(130, 84).addBox(-0.5F, 2.62F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1785F, -0.354F, -0.2239F))
                .texOffs(44, 96).addBox(-1F, 2.62F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2239F, -0.366F, -0.1785F))
                .texOffs(137, 84).addBox(-0.5F, -8.73F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2245F, -0.354F, -0.3348F))
                .texOffs(51, 96).addBox(-1F, -8.73F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3348F, -0.366F, -0.2245F))
                .texOffs(144, 84).addBox(-0.5F, -9.63F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2245F, -0.354F, -0.3348F))
                .texOffs(58, 96).addBox(-1F, -9.63F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3348F, -0.366F, -0.2245F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_scythe_w117 = p_scythe.addOrReplaceChild("scythe_w117", CubeListBuilder.create()
                .texOffs(152, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4192F, -0.2408F, -0.4192F)),
                PartPose.offsetAndRotation(0F, -2.45F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_scythe_w118 = p_scythe.addOrReplaceChild("scythe_w118", CubeListBuilder.create()
                .texOffs(161, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4192F, -0.2408F, -0.4192F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_scythe_w119 = p_scythe.addOrReplaceChild("scythe_w119", CubeListBuilder.create()
                .texOffs(170, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4192F, -0.2408F, -0.4192F)),
                PartPose.offsetAndRotation(0F, -1.05F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_scythe_w120 = p_scythe.addOrReplaceChild("scythe_w120", CubeListBuilder.create()
                .texOffs(179, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4192F, -0.2408F, -0.4192F)),
                PartPose.offsetAndRotation(0F, -0.35F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_scythe_w121 = p_scythe.addOrReplaceChild("scythe_w121", CubeListBuilder.create()
                .texOffs(188, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4192F, -0.2408F, -0.4192F)),
                PartPose.offsetAndRotation(0F, 0.35F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_scythe_w122 = p_scythe.addOrReplaceChild("scythe_w122", CubeListBuilder.create()
                .texOffs(197, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4192F, -0.2408F, -0.4192F)),
                PartPose.offsetAndRotation(0F, 1.05F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_scythe_w123 = p_scythe.addOrReplaceChild("scythe_w123", CubeListBuilder.create()
                .texOffs(206, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4192F, -0.2408F, -0.4192F)),
                PartPose.offsetAndRotation(0F, 1.75F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_scythe_w124 = p_scythe.addOrReplaceChild("scythe_w124", CubeListBuilder.create()
                .texOffs(215, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4192F, -0.2408F, -0.4192F)),
                PartPose.offsetAndRotation(0F, 2.45F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_shaft_low = p_scythe.addOrReplaceChild("shaft_low", CubeListBuilder.create()
                .texOffs(7, 66).addBox(-0.5F, 0F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.14F, 0F, -0.14F))
                .texOffs(103, 73).addBox(-0.5F, 1F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.0734F, -0.4F, -0.0734F)),
                PartPose.offsetAndRotation(0F, 5F, 0F, 0.1047F, 0F, 0F));
        PartDefinition p_shaft_low_o = p_shaft_low.addOrReplaceChild("shaft_low_o", CubeListBuilder.create()
                .texOffs(12, 66).addBox(-0.5F, 0F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.14F, -0.012F, -0.14F))
                .texOffs(108, 73).addBox(-0.5F, 1F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.0734F, -0.412F, -0.0734F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_shaft_low_w127 = p_shaft_low.addOrReplaceChild("shaft_low_w127", CubeListBuilder.create()
                .texOffs(224, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4544F, -0.2408F, -0.4544F)),
                PartPose.offsetAndRotation(0F, 1.8F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_shaft_low_w128 = p_shaft_low.addOrReplaceChild("shaft_low_w128", CubeListBuilder.create()
                .texOffs(233, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4544F, -0.2408F, -0.4544F)),
                PartPose.offsetAndRotation(0F, 2.6F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_shaft_low_w129 = p_shaft_low.addOrReplaceChild("shaft_low_w129", CubeListBuilder.create()
                .texOffs(242, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4544F, -0.2408F, -0.4544F)),
                PartPose.offsetAndRotation(0F, 3.4F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_shaft_low_w130 = p_shaft_low.addOrReplaceChild("shaft_low_w130", CubeListBuilder.create()
                .texOffs(0, 84).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4544F, -0.2408F, -0.4544F)),
                PartPose.offsetAndRotation(0F, 4.2F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_shaft_low2 = p_shaft_low.addOrReplaceChild("shaft_low2", CubeListBuilder.create()
                .texOffs(248, 96).addBox(-0.5F, -0.1F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.164F, -0.06F, -0.164F))
                .texOffs(151, 84).addBox(-0.5F, 0.1F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2245F, -0.3F, -0.3348F))
                .texOffs(65, 96).addBox(-1F, 0.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3348F, -0.312F, -0.2245F))
                .texOffs(0, 99).addBox(-0.5F, 0.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.084F, -0.15F, -0.084F))
                .texOffs(5, 99).addBox(-0.5F, 1.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.26F))
                .texOffs(10, 99).addBox(-0.5F, 2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.2F, -0.38F)),
                PartPose.offsetAndRotation(0F, 4.8F, 0F, 0.1047F, 0F, 0F));
        PartDefinition p_shaft_low2_o = p_shaft_low2.addOrReplaceChild("shaft_low2_o", CubeListBuilder.create()
                .texOffs(15, 99).addBox(-0.5F, -0.1F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.164F, -0.112F, -0.164F))
                .texOffs(158, 84).addBox(-0.5F, 0.1F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2245F, -0.324F, -0.3348F))
                .texOffs(72, 96).addBox(-1F, 0.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3348F, -0.336F, -0.2245F))
                .texOffs(20, 99).addBox(-0.5F, 0.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.084F, -0.162F, -0.084F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_shaft_top = p_scythe.addOrReplaceChild("shaft_top", CubeListBuilder.create()
                .texOffs(17, 66).addBox(-0.5F, -5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.124F, 0F, -0.124F))
                .texOffs(165, 84).addBox(-0.5F, -1.525F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1939F, -0.325F, -0.2609F))
                .texOffs(79, 96).addBox(-1F, -1.525F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2609F, -0.337F, -0.1939F)),
                PartPose.offsetAndRotation(0F, -13.6F, 0F, -0.0873F, 0F, 0F));
        PartDefinition p_shaft_top_o = p_shaft_top.addOrReplaceChild("shaft_top_o", CubeListBuilder.create()
                .texOffs(22, 66).addBox(-0.5F, -5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.124F, -0.012F, -0.124F))
                .texOffs(172, 84).addBox(-0.5F, -1.525F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1939F, -0.349F, -0.2609F))
                .texOffs(86, 96).addBox(-1F, -1.525F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2609F, -0.361F, -0.1939F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_shaft_top2 = p_shaft_top.addOrReplaceChild("shaft_top2", CubeListBuilder.create()
                .texOffs(27, 66).addBox(-0.5F, -4.8F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.124F, -0.2F, -0.124F))
                .texOffs(179, 84).addBox(-0.5F, -4.65F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1479F, -0.25F, -0.15F))
                .texOffs(93, 96).addBox(-1F, -4.65F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.262F, -0.1479F))
                .texOffs(9, 84).addBox(-1F, -4.2F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.408F, -0.3F, -0.408F)),
                PartPose.offsetAndRotation(0F, -4.8F, 0F, -0.0698F, 0F, 0F));
        PartDefinition p_shaft_top2_o = p_shaft_top2.addOrReplaceChild("shaft_top2_o", CubeListBuilder.create()
                .texOffs(32, 66).addBox(-0.5F, -4.8F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.124F, -0.212F, -0.124F))
                .texOffs(186, 84).addBox(-0.5F, -4.65F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1479F, -0.274F, -0.15F))
                .texOffs(100, 96).addBox(-1F, -4.65F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.286F, -0.1479F))
                .texOffs(18, 84).addBox(-1F, -4.2F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.408F, -0.312F, -0.408F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_raven = p_shaft_top2.addOrReplaceChild("raven", CubeListBuilder.create()
                .texOffs(179, 66).addBox(-1F, -1.5F, -1.3F, 2F, 2F, 3F, new CubeDeformation(-0.18F, 0F, -0.4F))
                .texOffs(27, 84).addBox(-1F, -2.2F, -0.5F, 2F, 1F, 2F, new CubeDeformation(-0.34F, -0.2F, 0F))
                .texOffs(193, 84).addBox(-1F, -0.9F, 1F, 2F, 2F, 1F, new CubeDeformation(-0.3F, 0F, -0.1F))
                .texOffs(36, 84).addBox(-1F, 0.35F, -0.6F, 2F, 1F, 2F, new CubeDeformation(-0.44F, -0.05F, -0.2F))
                .texOffs(25, 99).addBox(-1.34F, -1.35F, -0.75F, 1F, 1F, 1F, new CubeDeformation(-0.36F, -0.2F, -0.2F))
                .texOffs(200, 84).addBox(-1.335F, -1.785F, -1.275F, 1F, 1F, 2F, new CubeDeformation(-0.385F, -0.365F, -0.425F))
                .texOffs(30, 99).addBox(0.34F, -1.35F, -0.75F, 1F, 1F, 1F, new CubeDeformation(-0.36F, -0.2F, -0.2F))
                .texOffs(207, 84).addBox(0.335F, -1.785F, -1.275F, 1F, 1F, 2F, new CubeDeformation(-0.385F, -0.365F, -0.425F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0.1396F, 0F, 0F));
        PartDefinition p_raven_bill = p_raven.addOrReplaceChild("raven_bill", CubeListBuilder.create()
                .texOffs(214, 84).addBox(-0.5F, -0.48F, -1.45F, 1F, 1F, 2F, new CubeDeformation(-0.04F, -0.18F, -0.25F))
                .texOffs(35, 99).addBox(-0.5F, -0.52F, -2.05F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.28F, -0.05F))
                .texOffs(40, 99).addBox(-0.5F, -0.58F, -2.75F, 1F, 1F, 1F, new CubeDeformation(-0.36F, -0.38F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0.35F, -0.7F, 0.4189F, 0F, 0F));
        PartDefinition p_nape0 = p_raven.addOrReplaceChild("nape0", CubeListBuilder.create()
                .texOffs(45, 99).addBox(-0.5F, -0.698F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.202F, -0.32F))
                .texOffs(94, 92).addBox(-0.5F, -2.116F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.38F, -0.1F))
                .texOffs(50, 99).addBox(-0.5F, -2.546F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.19F, -0.186F))
                .texOffs(55, 99).addBox(-0.5F, -3.073F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.283F, -0.304F))
                .texOffs(60, 99).addBox(-0.5F, -3.445F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.345F, -0.416F)),
                PartPose.offsetAndRotation(-0.09F, -1.8F, 0.9F, -1.3963F, 0F, 0F));
        PartDefinition p_nape1 = p_raven.addOrReplaceChild("nape1", CubeListBuilder.create()
                .texOffs(65, 99).addBox(-0.5F, -0.7384F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.1616F, -0.32F))
                .texOffs(99, 92).addBox(-0.5F, -2.2977F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.279F, -0.1F))
                .texOffs(70, 99).addBox(-0.5F, -2.8792F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.1395F, -0.186F))
                .texOffs(75, 99).addBox(-0.5F, -3.492F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.2477F, -0.304F))
                .texOffs(80, 99).addBox(-0.5F, -3.9246F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.3198F, -0.416F)),
                PartPose.offsetAndRotation(0.09F, -1.4375F, 1.2827F, -1.5315F, 0F, 0F));
        PartDefinition p_nape2 = p_raven.addOrReplaceChild("nape2", CubeListBuilder.create()
                .texOffs(85, 99).addBox(-0.5F, -0.7697F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.1303F, -0.32F))
                .texOffs(104, 92).addBox(-0.5F, -2.4385F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.2008F, -0.1F))
                .texOffs(90, 99).addBox(-0.5F, -3.1373F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.1004F, -0.186F))
                .texOffs(95, 99).addBox(-0.5F, -3.8166F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.2203F, -0.304F))
                .texOffs(100, 99).addBox(-0.5F, -4.2961F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.3002F, -0.416F)),
                PartPose.offsetAndRotation(-0.09F, -1.075F, 1.6071F, -1.6668F, 0F, 0F));
        PartDefinition p_nape3 = p_raven.addOrReplaceChild("nape3", CubeListBuilder.create()
                .texOffs(105, 99).addBox(-0.5F, -0.7846F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.1154F, -0.32F))
                .texOffs(109, 92).addBox(-0.5F, -2.5056F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.1635F, -0.1F))
                .texOffs(110, 99).addBox(-0.5F, -3.2603F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.0818F, -0.186F))
                .texOffs(115, 99).addBox(-0.5F, -3.9713F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.2072F, -0.304F))
                .texOffs(120, 99).addBox(-0.5F, -4.4732F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.2909F, -0.416F)),
                PartPose.offsetAndRotation(0.09F, -0.7125F, 1.8239F, -1.8021F, 0F, 0F));
        PartDefinition p_nape4 = p_raven.addOrReplaceChild("nape4", CubeListBuilder.create()
                .texOffs(125, 99).addBox(-0.5F, -0.7791F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.1209F, -0.32F))
                .texOffs(114, 92).addBox(-0.5F, -2.4811F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.1772F, -0.1F))
                .texOffs(130, 99).addBox(-0.5F, -3.2153F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.0886F, -0.186F))
                .texOffs(135, 99).addBox(-0.5F, -3.9147F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.212F, -0.304F))
                .texOffs(140, 99).addBox(-0.5F, -4.4084F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.2943F, -0.416F)),
                PartPose.offsetAndRotation(-0.09F, -0.35F, 1.9F, -1.9373F, 0F, 0F));
        PartDefinition p_nape5 = p_raven.addOrReplaceChild("nape5", CubeListBuilder.create()
                .texOffs(145, 99).addBox(-0.5F, -0.7534F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.1466F, -0.32F))
                .texOffs(119, 92).addBox(-0.5F, -2.3653F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.2415F, -0.1F))
                .texOffs(150, 99).addBox(-0.5F, -3.003F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.1208F, -0.186F))
                .texOffs(155, 99).addBox(-0.5F, -3.6477F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.2345F, -0.304F))
                .texOffs(160, 99).addBox(-0.5F, -4.1028F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.3104F, -0.416F)),
                PartPose.offsetAndRotation(0.09F, 0.0125F, 1.8239F, -2.0726F, 0F, 0F));
        PartDefinition p_nape6 = p_raven.addOrReplaceChild("nape6", CubeListBuilder.create()
                .texOffs(165, 99).addBox(-0.5F, -0.7115F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.1885F, -0.32F))
                .texOffs(124, 92).addBox(-0.5F, -2.1769F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.3461F, -0.1F))
                .texOffs(170, 99).addBox(-0.5F, -2.6577F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.1731F, -0.186F))
                .texOffs(175, 99).addBox(-0.5F, -3.2135F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.2712F, -0.304F))
                .texOffs(180, 99).addBox(-0.5F, -3.6058F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.3365F, -0.416F)),
                PartPose.offsetAndRotation(-0.09F, 0.375F, 1.6071F, -2.2078F, 0F, 0F));
        PartDefinition p_nape7 = p_raven.addOrReplaceChild("nape7", CubeListBuilder.create()
                .texOffs(185, 99).addBox(-0.5F, -0.663F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.237F, -0.32F))
                .texOffs(129, 92).addBox(-0.5F, -1.9585F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.4675F, -0.1F))
                .texOffs(190, 99).addBox(-0.5F, -2.2572F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.2337F, -0.186F))
                .texOffs(195, 99).addBox(-0.5F, -2.7099F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.3136F, -0.304F))
                .texOffs(200, 99).addBox(-0.5F, -3.0294F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.3669F, -0.416F)),
                PartPose.offsetAndRotation(0.09F, 0.7375F, 1.2827F, -2.3431F, 0F, 0F));
        PartDefinition p_nape8 = p_raven.addOrReplaceChild("nape8", CubeListBuilder.create()
                .texOffs(205, 99).addBox(-0.5F, -0.658F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.415F, -0.242F, -0.32F))
                .texOffs(134, 92).addBox(-0.5F, -1.936F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.415F, -0.48F, -0.1F))
                .texOffs(210, 99).addBox(-0.5F, -2.216F, -0.434F, 1F, 1F, 1F, new CubeDeformation(-0.4201F, -0.24F, -0.186F))
                .texOffs(215, 99).addBox(-0.5F, -2.658F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4252F, -0.318F, -0.304F))
                .texOffs(220, 99).addBox(-0.5F, -2.97F, -0.384F, 1F, 1F, 1F, new CubeDeformation(-0.4303F, -0.37F, -0.416F)),
                PartPose.offsetAndRotation(-0.09F, 1.1F, 0.9F, -2.4784F, 0F, 0F));
        PartDefinition p_blade0 = p_raven.addOrReplaceChild("blade0", CubeListBuilder.create()
                .texOffs(208, 66).addBox(-0.5F, -0.8677F, -2.435F, 1F, 2F, 3F, new CubeDeformation(-0.26F, -0.4277F, -0.485F))
                .texOffs(217, 66).addBox(-0.5F, 0.3279F, -2.435F, 1F, 2F, 3F, new CubeDeformation(-0.355F, -0.3225F, -0.485F))
                .texOffs(128, 73).addBox(-0.5F, 1.8306F, -2.435F, 1F, 1F, 3F, new CubeDeformation(-0.435F, -0.1206F, -0.485F))
                .texOffs(153, 73).addBox(-0.5F, -0.85F, -1.3F, 1F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.2F))
                .texOffs(139, 92).addBox(-0.5F, -0.575F, -1.95F, 1F, 2F, 1F, new CubeDeformation(-0.14F, -0.125F, -0.05F)),
                PartPose.offsetAndRotation(0F, -1.15F, -0.85F, 0.0524F, 0F, 0F));
        PartDefinition p_blade1 = p_blade0.addOrReplaceChild("blade1", CubeListBuilder.create()
                .texOffs(226, 66).addBox(-0.5F, -0.8737F, -2.4204F, 1F, 2F, 3F, new CubeDeformation(-0.2683F, -0.462F, -0.4996F))
                .texOffs(235, 66).addBox(-0.5F, 0.252F, -2.4204F, 1F, 2F, 3F, new CubeDeformation(-0.3592F, -0.3612F, -0.4996F))
                .texOffs(137, 73).addBox(-0.5F, 1.6974F, -2.4204F, 1F, 1F, 3F, new CubeDeformation(-0.435F, -0.1423F, -0.4996F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.9F, 0.082F, 0F, 0F));
        PartDefinition p_barb1 = p_blade1.addOrReplaceChild("barb1", CubeListBuilder.create()
                .texOffs(225, 99).addBox(-0.5F, -0.6012F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.2988F, -0.392F))
                .texOffs(230, 99).addBox(-0.5F, -1.1804F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.122F, -0.26F))
                .texOffs(235, 99).addBox(-0.5F, -1.7474F, -0.4604F, 1F, 1F, 1F, new CubeDeformation(-0.4295F, -0.311F, -0.3116F))
                .texOffs(240, 99).addBox(-0.5F, -2.0687F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.434F, -0.3677F, -0.3824F))
                .texOffs(245, 99).addBox(-0.5F, -2.2955F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.4385F, -0.4055F, -0.4496F)),
                PartPose.offsetAndRotation(0F, -0.2517F, -1.0565F, -1.3265F, 0F, 0F));
        PartDefinition p_blade2 = p_blade1.addOrReplaceChild("blade2", CubeListBuilder.create()
                .texOffs(160, 73).addBox(-0.5F, -0.8801F, -1.9058F, 1F, 2F, 2F, new CubeDeformation(-0.2767F, -0.4968F, -0.0142F))
                .texOffs(167, 73).addBox(-0.5F, 0.1742F, -1.9058F, 1F, 2F, 2F, new CubeDeformation(-0.3633F, -0.4009F, -0.0142F))
                .texOffs(221, 84).addBox(-0.5F, 1.5608F, -1.9058F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.1645F, -0.0142F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.8708F, 0.082F, 0F, 0F));
        PartDefinition p_barb2 = p_blade2.addOrReplaceChild("barb2", CubeListBuilder.create()
                .texOffs(250, 99).addBox(-0.5F, -0.5924F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.3076F, -0.392F))
                .texOffs(0, 102).addBox(-0.5F, -1.1408F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.144F, -0.26F))
                .texOffs(5, 102).addBox(-0.5F, -1.6748F, -0.4604F, 1F, 1F, 1F, new CubeDeformation(-0.4295F, -0.322F, -0.3116F))
                .texOffs(10, 102).addBox(-0.5F, -1.9774F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.434F, -0.3754F, -0.3824F))
                .texOffs(15, 102).addBox(-0.5F, -2.191F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.4385F, -0.411F, -0.4496F)),
                PartPose.offsetAndRotation(0F, -0.2233F, -1.0404F, -1.3265F, 0F, 0F));
        PartDefinition p_blade3 = p_blade2.addOrReplaceChild("blade3", CubeListBuilder.create()
                .texOffs(228, 84).addBox(-0.5F, -0.3872F, -1.8912F, 1F, 1F, 2F, new CubeDeformation(-0.285F, -0.0322F, -0.0287F))
                .texOffs(174, 73).addBox(-0.5F, 0.0941F, -1.8912F, 1F, 2F, 2F, new CubeDeformation(-0.3675F, -0.4418F, -0.0287F))
                .texOffs(235, 84).addBox(-0.5F, 1.4203F, -1.8912F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.1874F, -0.0287F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.8417F, 0.082F, 0F, 0F));
        PartDefinition p_barb3 = p_blade3.addOrReplaceChild("barb3", CubeListBuilder.create()
                .texOffs(20, 102).addBox(-0.5F, -0.5836F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.3164F, -0.392F))
                .texOffs(25, 102).addBox(-0.5F, -1.1012F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.166F, -0.26F))
                .texOffs(30, 102).addBox(-0.5F, -1.6022F, -0.4604F, 1F, 1F, 1F, new CubeDeformation(-0.4295F, -0.333F, -0.3116F))
                .texOffs(35, 102).addBox(-0.5F, -1.8861F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.434F, -0.3831F, -0.3824F))
                .texOffs(40, 102).addBox(-0.5F, -2.0865F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.4385F, -0.4165F, -0.4496F)),
                PartPose.offsetAndRotation(0F, -0.195F, -1.0244F, -1.3265F, 0F, 0F));
        PartDefinition p_blade4 = p_blade3.addOrReplaceChild("blade4", CubeListBuilder.create()
                .texOffs(242, 84).addBox(-0.5F, -0.395F, -1.8767F, 1F, 1F, 2F, new CubeDeformation(-0.2933F, -0.0683F, -0.0433F))
                .texOffs(181, 73).addBox(-0.5F, 0.0115F, -1.8767F, 1F, 2F, 2F, new CubeDeformation(-0.3717F, -0.4839F, -0.0433F))
                .texOffs(249, 84).addBox(-0.5F, 1.2754F, -1.8767F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.211F, -0.0433F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.8125F, 0.082F, 0F, 0F));
        PartDefinition p_barb4 = p_blade4.addOrReplaceChild("barb4", CubeListBuilder.create()
                .texOffs(45, 102).addBox(-0.5F, -0.5748F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.3252F, -0.392F))
                .texOffs(50, 102).addBox(-0.5F, -1.0616F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.188F, -0.26F))
                .texOffs(55, 102).addBox(-0.5F, -1.5296F, -0.4604F, 1F, 1F, 1F, new CubeDeformation(-0.4295F, -0.344F, -0.3116F))
                .texOffs(60, 102).addBox(-0.5F, -1.7948F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.434F, -0.3908F, -0.3824F))
                .texOffs(65, 102).addBox(-0.5F, -1.982F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.4385F, -0.422F, -0.4496F)),
                PartPose.offsetAndRotation(0F, -0.1667F, -1.0083F, -1.3265F, 0F, 0F));
        PartDefinition p_blade5 = p_blade4.addOrReplaceChild("blade5", CubeListBuilder.create()
                .texOffs(0, 88).addBox(-0.5F, -0.4035F, -1.8621F, 1F, 1F, 2F, new CubeDeformation(-0.3017F, -0.1052F, -0.0579F))
                .texOffs(7, 88).addBox(-0.5F, 0.426F, -1.8621F, 1F, 1F, 2F, new CubeDeformation(-0.3758F, -0.0275F, -0.0579F))
                .texOffs(14, 88).addBox(-0.5F, 1.1252F, -1.8621F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.2354F, -0.0579F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.7833F, 0.082F, 0F, 0F));
        PartDefinition p_barb5 = p_blade5.addOrReplaceChild("barb5", CubeListBuilder.create()
                .texOffs(70, 102).addBox(-0.5F, -0.566F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.334F, -0.392F))
                .texOffs(75, 102).addBox(-0.5F, -1.022F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.21F, -0.26F))
                .texOffs(80, 102).addBox(-0.5F, -1.457F, -0.4604F, 1F, 1F, 1F, new CubeDeformation(-0.4295F, -0.355F, -0.3116F))
                .texOffs(85, 102).addBox(-0.5F, -1.7035F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.434F, -0.3985F, -0.3824F))
                .texOffs(90, 102).addBox(-0.5F, -1.8775F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.4385F, -0.4275F, -0.4496F)),
                PartPose.offsetAndRotation(0F, -0.1383F, -0.9923F, -1.3265F, 0F, 0F));
        PartDefinition p_blade6 = p_blade5.addOrReplaceChild("blade6", CubeListBuilder.create()
                .texOffs(21, 88).addBox(-0.5F, -0.4129F, -1.8475F, 1F, 1F, 2F, new CubeDeformation(-0.31F, -0.1429F, -0.0725F))
                .texOffs(28, 88).addBox(-0.5F, 0.337F, -1.8475F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.073F, -0.0725F))
                .texOffs(35, 88).addBox(-0.5F, 0.969F, -1.8475F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.2609F, -0.0725F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.7542F, 0.082F, 0F, 0F));
        PartDefinition p_barb6 = p_blade6.addOrReplaceChild("barb6", CubeListBuilder.create()
                .texOffs(95, 102).addBox(-0.5F, -0.5572F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.3428F, -0.392F))
                .texOffs(100, 102).addBox(-0.5F, -0.9824F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.232F, -0.26F))
                .texOffs(105, 102).addBox(-0.5F, -1.3844F, -0.4604F, 1F, 1F, 1F, new CubeDeformation(-0.4295F, -0.366F, -0.3116F))
                .texOffs(110, 102).addBox(-0.5F, -1.6122F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.434F, -0.4062F, -0.3824F))
                .texOffs(115, 102).addBox(-0.5F, -1.773F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.4385F, -0.433F, -0.4496F)),
                PartPose.offsetAndRotation(0F, -0.11F, -0.9763F, -1.3265F, 0F, 0F));
        PartDefinition p_blade7 = p_blade6.addOrReplaceChild("blade7", CubeListBuilder.create()
                .texOffs(42, 88).addBox(-0.5F, -0.4235F, -1.8329F, 1F, 1F, 2F, new CubeDeformation(-0.3183F, -0.1819F, -0.0871F))
                .texOffs(49, 88).addBox(-0.5F, 0.2436F, -1.8329F, 1F, 1F, 2F, new CubeDeformation(-0.3842F, -0.1206F, -0.0871F))
                .texOffs(56, 88).addBox(-0.5F, 0.8052F, -1.8329F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.2875F, -0.0871F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.725F, 0.082F, 0F, 0F));
        PartDefinition p_barb7 = p_blade7.addOrReplaceChild("barb7", CubeListBuilder.create()
                .texOffs(120, 102).addBox(-0.5F, -0.5484F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.3516F, -0.392F))
                .texOffs(125, 102).addBox(-0.5F, -0.9428F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.254F, -0.26F))
                .texOffs(130, 102).addBox(-0.5F, -1.3118F, -0.4604F, 1F, 1F, 1F, new CubeDeformation(-0.4295F, -0.377F, -0.3116F))
                .texOffs(135, 102).addBox(-0.5F, -1.5209F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.434F, -0.4139F, -0.3824F))
                .texOffs(140, 102).addBox(-0.5F, -1.6685F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.4385F, -0.4385F, -0.4496F)),
                PartPose.offsetAndRotation(0F, -0.0817F, -0.9602F, -1.3265F, 0F, 0F));
        PartDefinition p_blade8 = p_blade7.addOrReplaceChild("blade8", CubeListBuilder.create()
                .texOffs(63, 88).addBox(-0.5F, -0.4356F, -1.8183F, 1F, 1F, 2F, new CubeDeformation(-0.3267F, -0.2222F, -0.1017F))
                .texOffs(70, 88).addBox(-0.5F, 0.1449F, -1.8183F, 1F, 1F, 2F, new CubeDeformation(-0.3883F, -0.171F, -0.1017F))
                .texOffs(77, 88).addBox(-0.5F, 0.6319F, -1.8183F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.3157F, -0.1017F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.6958F, 0.082F, 0F, 0F));
        PartDefinition p_barb8 = p_blade8.addOrReplaceChild("barb8", CubeListBuilder.create()
                .texOffs(145, 102).addBox(-0.5F, -0.5396F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.3604F, -0.392F))
                .texOffs(150, 102).addBox(-0.5F, -0.9032F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.425F, -0.276F, -0.26F))
                .texOffs(155, 102).addBox(-0.5F, -1.2392F, -0.4604F, 1F, 1F, 1F, new CubeDeformation(-0.4295F, -0.388F, -0.3116F))
                .texOffs(160, 102).addBox(-0.5F, -1.4296F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.434F, -0.4216F, -0.3824F))
                .texOffs(165, 102).addBox(-0.5F, -1.564F, -0.4304F, 1F, 1F, 1F, new CubeDeformation(-0.4385F, -0.444F, -0.4496F)),
                PartPose.offsetAndRotation(0F, -0.0533F, -0.9442F, -1.3265F, 0F, 0F));
        PartDefinition p_blade9 = p_blade8.addOrReplaceChild("blade9", CubeListBuilder.create()
                .texOffs(84, 88).addBox(-0.5F, -0.4495F, -1.8037F, 1F, 1F, 2F, new CubeDeformation(-0.335F, -0.2645F, -0.1162F))
                .texOffs(91, 88).addBox(-0.5F, 0.0389F, -1.8037F, 1F, 1F, 2F, new CubeDeformation(-0.3925F, -0.225F, -0.1162F))
                .texOffs(98, 88).addBox(-0.5F, 0.4459F, -1.8037F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.346F, -0.1162F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.6667F, 0.082F, 0F, 0F));
        PartDefinition p_blade10 = p_blade9.addOrReplaceChild("blade10", CubeListBuilder.create()
                .texOffs(105, 88).addBox(-0.5F, -0.4663F, -1.7892F, 1F, 1F, 2F, new CubeDeformation(-0.3433F, -0.3096F, -0.1308F))
                .texOffs(112, 88).addBox(-0.5F, -0.0777F, -1.7892F, 1F, 1F, 2F, new CubeDeformation(-0.3967F, -0.2845F, -0.1308F))
                .texOffs(119, 88).addBox(-0.5F, 0.2412F, -1.7892F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.3793F, -0.1308F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.6375F, 0.082F, 0F, 0F));
        PartDefinition p_blade11 = p_blade10.addOrReplaceChild("blade11", CubeListBuilder.create()
                .texOffs(126, 88).addBox(-0.5F, -0.488F, -1.7746F, 1F, 1F, 2F, new CubeDeformation(-0.3517F, -0.3596F, -0.1454F))
                .texOffs(133, 88).addBox(-0.5F, -0.2128F, -1.7746F, 1F, 1F, 2F, new CubeDeformation(-0.4008F, -0.3535F, -0.1454F))
                .texOffs(140, 88).addBox(-0.5F, 0.0041F, -1.7746F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.4179F, -0.1454F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.6083F, 0.082F, 0F, 0F));
        PartDefinition p_blade12 = p_blade11.addOrReplaceChild("blade12", CubeListBuilder.create()
                .texOffs(147, 88).addBox(-0.5F, -0.5292F, -1.76F, 1F, 1F, 2F, new CubeDeformation(-0.36F, -0.4292F, -0.16F))
                .texOffs(154, 88).addBox(-0.5F, -0.4216F, -1.76F, 1F, 1F, 2F, new CubeDeformation(-0.405F, -0.46F, -0.16F))
                .texOffs(161, 88).addBox(-0.5F, -0.3624F, -1.76F, 1F, 1F, 2F, new CubeDeformation(-0.435F, -0.4776F, -0.16F)),
                PartPose.offsetAndRotation(0F, 0.02F, -1.5792F, 0.082F, 0F, 0F));
        PartDefinition p_spur_r = p_forearm_r.addOrReplaceChild("spur_r", CubeListBuilder.create()
                .texOffs(107, 79).addBox(-0.5F, -2.7F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0.2F, 1.9F, -0.6632F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(34, 21).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.08F))
                .texOffs(106, 66).addBox(-2F, 3F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(227, 21).addBox(-1.5F, -0.5F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.02F))
                .texOffs(197, 21).addBox(-2F, 0.6F, -2F, 4F, 5F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.25F))
                .texOffs(228, 51).addBox(-2F, -1F, -1.8F, 4F, 2F, 4F, new CubeDeformation(-0.15F, 0F, -0.1F))
                .texOffs(244, 66).addBox(1.35F, 1F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(0, 73).addBox(1.35F, 2.2F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.21F, -0.3F, -0.3F))
                .texOffs(188, 73).addBox(1.35F, 3.4F, -0.8F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.3F, 0F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(150, 59).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.05F))
                .texOffs(0, 59).addBox(-2F, -0.25F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.4F, -0.35F, -0.4F))
                .texOffs(170, 102).addBox(-1.6F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(175, 102).addBox(-0.88F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(180, 102).addBox(-0.16F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(185, 102).addBox(0.56F, 2.3F, -2.1F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_spur_l = p_forearm_l.addOrReplaceChild("spur_l", CubeListBuilder.create()
                .texOffs(112, 79).addBox(-0.5F, -2.7F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0.2F, 1.9F, -0.6632F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_r = p_shoulder_r.addOrReplaceChild("plate_shoulder_r", CubeListBuilder.create()
                .texOffs(73, 21).addBox(-2.75F, -2.85F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.35F, -0.35F, -0.4F))
                .texOffs(125, 32).addBox(-3.2F, -1.2F, -2.5F, 4F, 3F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(123, 66).addBox(-1.4F, -3.15F, -2F, 3F, 1F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sf_r00 = p_plate_shoulder_r.addOrReplaceChild("sf_r00", CubeListBuilder.create()
                .texOffs(228, 42).addBox(-1F, -4.65F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -1.6F, -1.9F, 0F, -0.2356F, -2.0595F));
        PartDefinition p_sf_r01 = p_plate_shoulder_r.addOrReplaceChild("sf_r01", CubeListBuilder.create()
                .texOffs(237, 42).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, 0F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -1.6F, -0.63F, 0F, -0.0785F, -2.0595F));
        PartDefinition p_sf_r02 = p_plate_shoulder_r.addOrReplaceChild("sf_r02", CubeListBuilder.create()
                .texOffs(246, 42).addBox(-1F, -4.65F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -1.6F, 0.64F, 0F, 0.0785F, -2.0595F));
        PartDefinition p_sf_r03 = p_plate_shoulder_r.addOrReplaceChild("sf_r03", CubeListBuilder.create()
                .texOffs(0, 51).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, 0F, -0.4F)),
                PartPose.offsetAndRotation(-1.6F, -1.6F, 1.91F, 0F, 0.2356F, -2.0595F));
        PartDefinition p_sf_r10 = p_plate_shoulder_r.addOrReplaceChild("sf_r10", CubeListBuilder.create()
                .texOffs(163, 59).addBox(-1F, -3.892F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.108F, -0.4F)),
                PartPose.offsetAndRotation(-2.1F, 0.2F, -1.9F, 0F, -0.2356F, -2.3387F));
        PartDefinition p_sf_r11 = p_plate_shoulder_r.addOrReplaceChild("sf_r11", CubeListBuilder.create()
                .texOffs(9, 51).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-2.1F, 0.2F, -0.63F, 0F, -0.0785F, -2.3387F));
        PartDefinition p_sf_r12 = p_plate_shoulder_r.addOrReplaceChild("sf_r12", CubeListBuilder.create()
                .texOffs(172, 59).addBox(-1F, -3.892F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.108F, -0.4F)),
                PartPose.offsetAndRotation(-2.1F, 0.2F, 0.64F, 0F, 0.0785F, -2.3387F));
        PartDefinition p_sf_r13 = p_plate_shoulder_r.addOrReplaceChild("sf_r13", CubeListBuilder.create()
                .texOffs(18, 51).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-2.1F, 0.2F, 1.91F, 0F, 0.2356F, -2.3387F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_l = p_shoulder_l.addOrReplaceChild("plate_shoulder_l", CubeListBuilder.create()
                .texOffs(96, 21).addBox(-2.25F, -2.85F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.35F, -0.35F, -0.4F))
                .texOffs(144, 32).addBox(-0.8F, -1.2F, -2.5F, 4F, 3F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(138, 66).addBox(-1.6F, -3.15F, -2F, 3F, 1F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sf_l00 = p_plate_shoulder_l.addOrReplaceChild("sf_l00", CubeListBuilder.create()
                .texOffs(27, 51).addBox(-1F, -4.65F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -1.6F, -1.9F, 0F, 0.2356F, 2.0595F));
        PartDefinition p_sf_l01 = p_plate_shoulder_l.addOrReplaceChild("sf_l01", CubeListBuilder.create()
                .texOffs(36, 51).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, 0F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -1.6F, -0.63F, 0F, 0.0785F, 2.0595F));
        PartDefinition p_sf_l02 = p_plate_shoulder_l.addOrReplaceChild("sf_l02", CubeListBuilder.create()
                .texOffs(45, 51).addBox(-1F, -4.65F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -1.6F, 0.64F, 0F, -0.0785F, 2.0595F));
        PartDefinition p_sf_l03 = p_plate_shoulder_l.addOrReplaceChild("sf_l03", CubeListBuilder.create()
                .texOffs(54, 51).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, 0F, -0.4F)),
                PartPose.offsetAndRotation(1.6F, -1.6F, 1.91F, 0F, -0.2356F, 2.0595F));
        PartDefinition p_sf_l10 = p_plate_shoulder_l.addOrReplaceChild("sf_l10", CubeListBuilder.create()
                .texOffs(181, 59).addBox(-1F, -3.892F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.108F, -0.4F)),
                PartPose.offsetAndRotation(2.1F, 0.2F, -1.9F, 0F, 0.2356F, 2.3387F));
        PartDefinition p_sf_l11 = p_plate_shoulder_l.addOrReplaceChild("sf_l11", CubeListBuilder.create()
                .texOffs(63, 51).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(2.1F, 0.2F, -0.63F, 0F, 0.0785F, 2.3387F));
        PartDefinition p_sf_l12 = p_plate_shoulder_l.addOrReplaceChild("sf_l12", CubeListBuilder.create()
                .texOffs(190, 59).addBox(-1F, -3.892F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.108F, -0.4F)),
                PartPose.offsetAndRotation(2.1F, 0.2F, 0.64F, 0F, -0.0785F, 2.3387F));
        PartDefinition p_sf_l13 = p_plate_shoulder_l.addOrReplaceChild("sf_l13", CubeListBuilder.create()
                .texOffs(72, 51).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(2.1F, 0.2F, 1.91F, 0F, -0.2356F, 2.3387F));
        PartDefinition p_mantle = p_chest.addOrReplaceChild("mantle", CubeListBuilder.create()
                .texOffs(47, 66).addBox(-4.5F, -1.15F, 0.2F, 9F, 3F, 2F, new CubeDeformation(-0.1F, -0.25F, 0F))
                .texOffs(147, 42).addBox(-5.5F, -1.2F, -2.95F, 3F, 3F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.05F))
                .texOffs(162, 42).addBox(2.5F, -1.2F, -2.95F, 3F, 3F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.05F)),
                PartPose.offset(0F, -6.6F, 1.2F));
        PartDefinition p_fan0 = p_mantle.addOrReplaceChild("fan0", CubeListBuilder.create()
                .texOffs(199, 59).addBox(-1.5F, -4.53F, -0.5F, 3F, 5F, 1F, new CubeDeformation(-0.45F, -0.47F, -0.33F)),
                PartPose.offsetAndRotation(-4F, -0.2F, 1F, -0.2094F, 0.4189F, -1.0821F));
        PartDefinition p_fan0t = p_fan0.addOrReplaceChild("fan0t", CubeListBuilder.create()
                .texOffs(168, 88).addBox(-1F, -1.9114F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.118F, -0.0886F, -0.33F))
                .texOffs(144, 92).addBox(-0.5F, -3.352F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.412F, -0.29F)),
                PartPose.offsetAndRotation(0F, -3.96F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan1 = p_mantle.addOrReplaceChild("fan1", CubeListBuilder.create()
                .texOffs(81, 51).addBox(-1.5F, -5.5786F, -0.5F, 3F, 6F, 1F, new CubeDeformation(-0.45F, -0.4214F, -0.33F)),
                PartPose.offsetAndRotation(-3F, -0.2F, 1.045F, -0.2313F, 0.3142F, -0.8116F));
        PartDefinition p_fan1t = p_fan1.addOrReplaceChild("fan1t", CubeListBuilder.create()
                .texOffs(195, 73).addBox(-1F, -2.6577F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.3423F, -0.33F))
                .texOffs(149, 92).addBox(-0.5F, -3.9876F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.2531F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.0571F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan2 = p_mantle.addOrReplaceChild("fan2", CubeListBuilder.create()
                .texOffs(90, 51).addBox(-1.5F, -5.6674F, -0.5F, 3F, 6F, 1F, new CubeDeformation(-0.45F, -0.3326F, -0.33F)),
                PartPose.offsetAndRotation(-2F, -0.2F, 1.45F, -0.2531F, 0.2094F, -0.5411F));
        PartDefinition p_fan2t = p_fan2.addOrReplaceChild("fan2t", CubeListBuilder.create()
                .texOffs(202, 73).addBox(-1F, -2.6976F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.3024F, -0.33F))
                .texOffs(154, 92).addBox(-0.5F, -4.0905F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.2274F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.2348F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan3 = p_mantle.addOrReplaceChild("fan3", CubeListBuilder.create()
                .texOffs(0, 42).addBox(-1.5F, -6.5957F, -0.5F, 3F, 7F, 1F, new CubeDeformation(-0.45F, -0.4043F, -0.33F)),
                PartPose.offsetAndRotation(-1F, -0.2F, 1.495F, -0.2749F, 0.1047F, -0.2705F));
        PartDefinition p_fan3t = p_fan3.addOrReplaceChild("fan3t", CubeListBuilder.create()
                .texOffs(209, 73).addBox(-1F, -2.8899F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.1101F, -0.33F))
                .texOffs(159, 92).addBox(-0.5F, -4.5868F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.1033F, -0.29F)),
                PartPose.offsetAndRotation(0F, -6.0915F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan4 = p_mantle.addOrReplaceChild("fan4", CubeListBuilder.create()
                .texOffs(9, 42).addBox(-1.5F, -6.516F, -0.5F, 3F, 7F, 1F, new CubeDeformation(-0.45F, -0.484F, -0.33F)),
                PartPose.offsetAndRotation(0F, -0.2F, 1.9F, -0.2967F, 0F, 0F));
        PartDefinition p_fan4t = p_fan4.addOrReplaceChild("fan4t", CubeListBuilder.create()
                .texOffs(216, 73).addBox(-1F, -2.8541F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.1459F, -0.33F))
                .texOffs(164, 92).addBox(-0.5F, -4.4944F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.1264F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.932F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan5 = p_mantle.addOrReplaceChild("fan5", CubeListBuilder.create()
                .texOffs(18, 42).addBox(-1.5F, -6.5957F, -0.5F, 3F, 7F, 1F, new CubeDeformation(-0.45F, -0.4043F, -0.33F)),
                PartPose.offsetAndRotation(1F, -0.2F, 1.495F, -0.2749F, -0.1047F, 0.2705F));
        PartDefinition p_fan5t = p_fan5.addOrReplaceChild("fan5t", CubeListBuilder.create()
                .texOffs(223, 73).addBox(-1F, -2.8899F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.1101F, -0.33F))
                .texOffs(169, 92).addBox(-0.5F, -4.5868F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.1033F, -0.29F)),
                PartPose.offsetAndRotation(0F, -6.0915F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan6 = p_mantle.addOrReplaceChild("fan6", CubeListBuilder.create()
                .texOffs(99, 51).addBox(-1.5F, -5.6674F, -0.5F, 3F, 6F, 1F, new CubeDeformation(-0.45F, -0.3326F, -0.33F)),
                PartPose.offsetAndRotation(2F, -0.2F, 1.45F, -0.2531F, -0.2094F, 0.5411F));
        PartDefinition p_fan6t = p_fan6.addOrReplaceChild("fan6t", CubeListBuilder.create()
                .texOffs(230, 73).addBox(-1F, -2.6976F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.3024F, -0.33F))
                .texOffs(174, 92).addBox(-0.5F, -4.0905F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.2274F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.2348F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan7 = p_mantle.addOrReplaceChild("fan7", CubeListBuilder.create()
                .texOffs(108, 51).addBox(-1.5F, -5.5786F, -0.5F, 3F, 6F, 1F, new CubeDeformation(-0.45F, -0.4214F, -0.33F)),
                PartPose.offsetAndRotation(3F, -0.2F, 1.045F, -0.2313F, -0.3142F, 0.8116F));
        PartDefinition p_fan7t = p_fan7.addOrReplaceChild("fan7t", CubeListBuilder.create()
                .texOffs(237, 73).addBox(-1F, -2.6577F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.118F, -0.3423F, -0.33F))
                .texOffs(179, 92).addBox(-0.5F, -3.9876F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.2531F, -0.29F)),
                PartPose.offsetAndRotation(0F, -5.0571F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fan8 = p_mantle.addOrReplaceChild("fan8", CubeListBuilder.create()
                .texOffs(208, 59).addBox(-1.5F, -4.53F, -0.5F, 3F, 5F, 1F, new CubeDeformation(-0.45F, -0.47F, -0.33F)),
                PartPose.offsetAndRotation(4F, -0.2F, 1F, -0.2094F, -0.4189F, 1.0821F));
        PartDefinition p_fan8t = p_fan8.addOrReplaceChild("fan8t", CubeListBuilder.create()
                .texOffs(175, 88).addBox(-1F, -1.9114F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.118F, -0.0886F, -0.33F))
                .texOffs(184, 92).addBox(-0.5F, -3.352F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0149F, -0.412F, -0.29F)),
                PartPose.offsetAndRotation(0F, -3.96F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen0 = p_mantle.addOrReplaceChild("fen0", CubeListBuilder.create()
                .texOffs(244, 73).addBox(-1F, -2.776F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.224F, -0.33F)),
                PartPose.offsetAndRotation(-3.8F, 0F, 0.55F, -0.1222F, 0.4189F, -1.0123F));
        PartDefinition p_fen0t = p_fen0.addOrReplaceChild("fen0t", CubeListBuilder.create()
                .texOffs(182, 88).addBox(-1F, -1.5729F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.4271F, -0.33F))
                .texOffs(190, 102).addBox(-0.5F, -1.9784F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.1304F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.452F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen1 = p_mantle.addOrReplaceChild("fen1", CubeListBuilder.create()
                .texOffs(0, 79).addBox(-1F, -2.9086F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.0914F, -0.33F)),
                PartPose.offsetAndRotation(-2.7143F, 0F, 0.8071F, -0.1471F, 0.2992F, -0.7231F));
        PartDefinition p_fen1t = p_fen1.addOrReplaceChild("fen1t", CubeListBuilder.create()
                .texOffs(189, 88).addBox(-1F, -1.6324F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.3676F, -0.33F))
                .texOffs(195, 102).addBox(-0.5F, -2.132F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.092F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.7171F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen2 = p_mantle.addOrReplaceChild("fen2", CubeListBuilder.create()
                .texOffs(36, 73).addBox(-1F, -3.5411F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.05F, -0.4589F, -0.33F)),
                PartPose.offsetAndRotation(-1.6286F, 0F, 1.0643F, -0.172F, 0.1795F, -0.4338F));
        PartDefinition p_fen2t = p_fen2.addOrReplaceChild("fen2t", CubeListBuilder.create()
                .texOffs(196, 88).addBox(-1F, -1.6919F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.3081F, -0.33F))
                .texOffs(200, 102).addBox(-0.5F, -2.2856F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.0536F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.9823F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen3 = p_mantle.addOrReplaceChild("fen3", CubeListBuilder.create()
                .texOffs(43, 73).addBox(-1F, -3.6737F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.05F, -0.3263F, -0.33F)),
                PartPose.offsetAndRotation(-0.5429F, 0F, 1.3214F, -0.197F, 0.0598F, -0.1446F));
        PartDefinition p_fen3t = p_fen3.addOrReplaceChild("fen3t", CubeListBuilder.create()
                .texOffs(203, 88).addBox(-1F, -1.7514F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.2486F, -0.33F))
                .texOffs(205, 102).addBox(-0.5F, -2.4392F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.0152F, -0.33F)),
                PartPose.offsetAndRotation(0F, -3.2474F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen4 = p_mantle.addOrReplaceChild("fen4", CubeListBuilder.create()
                .texOffs(50, 73).addBox(-1F, -3.6737F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.05F, -0.3263F, -0.33F)),
                PartPose.offsetAndRotation(0.5429F, 0F, 1.3214F, -0.197F, -0.0598F, 0.1446F));
        PartDefinition p_fen4t = p_fen4.addOrReplaceChild("fen4t", CubeListBuilder.create()
                .texOffs(210, 88).addBox(-1F, -1.7514F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.2486F, -0.33F))
                .texOffs(210, 102).addBox(-0.5F, -2.4392F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.0152F, -0.33F)),
                PartPose.offsetAndRotation(0F, -3.2474F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen5 = p_mantle.addOrReplaceChild("fen5", CubeListBuilder.create()
                .texOffs(57, 73).addBox(-1F, -3.5411F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.05F, -0.4589F, -0.33F)),
                PartPose.offsetAndRotation(1.6286F, 0F, 1.0643F, -0.172F, -0.1795F, 0.4338F));
        PartDefinition p_fen5t = p_fen5.addOrReplaceChild("fen5t", CubeListBuilder.create()
                .texOffs(217, 88).addBox(-1F, -1.6919F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.3081F, -0.33F))
                .texOffs(215, 102).addBox(-0.5F, -2.2856F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.0536F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.9823F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen6 = p_mantle.addOrReplaceChild("fen6", CubeListBuilder.create()
                .texOffs(7, 79).addBox(-1F, -2.9086F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.0914F, -0.33F)),
                PartPose.offsetAndRotation(2.7143F, 0F, 0.8071F, -0.1471F, -0.2992F, 0.7231F));
        PartDefinition p_fen6t = p_fen6.addOrReplaceChild("fen6t", CubeListBuilder.create()
                .texOffs(224, 88).addBox(-1F, -1.6324F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.3676F, -0.33F))
                .texOffs(220, 102).addBox(-0.5F, -2.132F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.092F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.7171F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_fen7 = p_mantle.addOrReplaceChild("fen7", CubeListBuilder.create()
                .texOffs(14, 79).addBox(-1F, -2.776F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.224F, -0.33F)),
                PartPose.offsetAndRotation(3.8F, 0F, 0.55F, -0.1222F, -0.4189F, 1.0123F));
        PartDefinition p_fen7t = p_fen7.addOrReplaceChild("fen7t", CubeListBuilder.create()
                .texOffs(231, 88).addBox(-1F, -1.5729F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.202F, -0.4271F, -0.33F))
                .texOffs(225, 102).addBox(-0.5F, -1.9784F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0611F, -0.1304F, -0.33F)),
                PartPose.offsetAndRotation(0F, -2.452F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(215, 0).addBox(-5F, -0.4F, -0.15F, 10F, 9F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(0F, -5.8F, 2.7F, 0.1047F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(119, 21).addBox(-5F, -0.2F, -0.15F, 10F, 8F, 1F, new CubeDeformation(0F, -0.2F, -0.17F))
                .texOffs(238, 88).addBox(-0.24F, -0.88F, 0.255F, 2F, 2F, 1F, new CubeDeformation(-0.16F, -0.44F, -0.395F))
                .texOffs(189, 92).addBox(1.38F, -0.04F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(117, 79).addBox(-0.86F, -0.26F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.38F, -0.395F))
                .texOffs(107, 96).addBox(2F, 0.46F, 0.255F, 2F, 1F, 1F, new CubeDeformation(-0.16F, -0.22F, -0.395F))
                .texOffs(224, 59).addBox(-0.52F, 0.42F, 0.255F, 2F, 5F, 1F, new CubeDeformation(-0.44F, -0.26F, -0.395F))
                .texOffs(230, 102).addBox(1.94F, 1.02F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(113, 73).addBox(0.82F, 0.92F, 0.255F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(194, 92).addBox(-1.42F, 1.08F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(199, 92).addBox(-1.98F, 1.64F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(204, 92).addBox(1.38F, 2.2F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(209, 92).addBox(-0.86F, 1.92F, 0.215F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.435F))
                .texOffs(118, 73).addBox(-2.54F, 2.04F, 0.255F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(214, 92).addBox(-1.42F, 2.48F, 0.215F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.435F))
                .texOffs(123, 73).addBox(-3.1F, 2.6F, 0.255F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(122, 79).addBox(-0.86F, 3.1F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.38F, -0.395F))
                .texOffs(219, 92).addBox(-1.98F, 3.04F, 0.215F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.435F))
                .texOffs(127, 79).addBox(-3.66F, 3.38F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.1F, -0.395F))
                .texOffs(132, 79).addBox(-1.42F, 3.94F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.1F, -0.395F))
                .texOffs(235, 102).addBox(-1.98F, 4.38F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(224, 92).addBox(-0.3F, 5F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(240, 102).addBox(0.26F, 6.06F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(245, 102).addBox(-1.98F, 6.06F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(231, 59).addBox(-5.4571F, -0.2377F, -0.2F, 2F, 5F, 1F, new CubeDeformation(-0.2571F, -0.1377F, -0.18F))
                .texOffs(238, 59).addBox(-3.9714F, -0.113F, -0.08F, 2F, 5F, 1F, new CubeDeformation(-0.2571F, -0.013F, -0.18F))
                .texOffs(27, 42).addBox(-2.4857F, -0.5653F, -0.2F, 2F, 7F, 1F, new CubeDeformation(-0.2571F, -0.4653F, -0.18F))
                .texOffs(34, 42).addBox(-1F, -0.4407F, -0.08F, 2F, 7F, 1F, new CubeDeformation(-0.2571F, -0.3407F, -0.18F))
                .texOffs(41, 42).addBox(0.4857F, -0.5596F, -0.2F, 2F, 7F, 1F, new CubeDeformation(-0.2571F, -0.4596F, -0.18F))
                .texOffs(245, 59).addBox(1.9714F, -0.1016F, -0.08F, 2F, 5F, 1F, new CubeDeformation(-0.2571F, -0.0016F, -0.18F))
                .texOffs(0, 66).addBox(3.4571F, -0.2206F, -0.2F, 2F, 5F, 1F, new CubeDeformation(-0.2571F, -0.1206F, -0.18F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_torn_cape = p_chest.addOrReplaceChild("torn_cape", CubeListBuilder.create()
                .texOffs(180, 32).addBox(-3.5F, 0F, -0.2F, 7F, 7F, 1F, new CubeDeformation(-0.1F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -5.8F, 2.7F, 0.1047F, 0F, 0F));
        PartDefinition p_torn_cape2 = p_torn_cape.addOrReplaceChild("torn_cape2", CubeListBuilder.create()
                .texOffs(177, 42).addBox(-3.5F, -0.4F, -0.225F, 4F, 6F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.225F))
                .texOffs(9, 73).addBox(0.3F, -0.3F, -0.225F, 3F, 4F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.225F)),
                PartPose.offset(0F, 6.8F, 0F));
        PartDefinition p_rib_r = p_belly.addOrReplaceChild("rib_r", CubeListBuilder.create()
                .texOffs(37, 66).addBox(-0.5F, -0.35F, -0.55F, 1F, 5F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.1F)),
                PartPose.offsetAndRotation(-2.9F, -4.2F, -1.7F, 0F, 0F, -0.2443F));
        PartDefinition p_rib_l = p_belly.addOrReplaceChild("rib_l", CubeListBuilder.create()
                .texOffs(42, 66).addBox(-0.5F, -0.35F, -0.55F, 1F, 5F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.1F)),
                PartPose.offsetAndRotation(2.9F, -4.2F, -1.7F, 0F, 0F, 0.2443F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(47, 21).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F))
                .texOffs(17, 59).addBox(-2F, 4.3F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.3F, -0.05F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(240, 21).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.1F))
                .texOffs(51, 59).addBox(-2F, -1.4F, -2.5F, 4F, 3F, 3F, new CubeDeformation(-0.25F, -0.4F, -0.3F))
                .texOffs(18, 73).addBox(-1.5F, 1.2F, -2F, 3F, 4F, 1F, new CubeDeformation(-0.15F, 0F, 0F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(66, 59).addBox(-1.5F, -0.8F, -2.1F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(153, 66).addBox(-1.5F, -0.1F, -4.05F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(45, 84).addBox(-1F, 0.7F, -0.05F, 2F, 1F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.41F))
                .texOffs(54, 84).addBox(-1F, 0.595F, -5.25F, 2F, 1F, 2F, new CubeDeformation(-0.1F, -0.105F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(60, 21).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F))
                .texOffs(34, 59).addBox(-2F, 4.3F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.3F, -0.05F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.1F))
                .texOffs(81, 59).addBox(-2F, -1.4F, -2.5F, 4F, 3F, 3F, new CubeDeformation(-0.25F, -0.4F, -0.3F))
                .texOffs(27, 73).addBox(-1.5F, 1.2F, -2F, 3F, 4F, 1F, new CubeDeformation(-0.15F, 0F, 0F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(96, 59).addBox(-1.5F, -0.8F, -2.1F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(166, 66).addBox(-1.5F, -0.1F, -4.05F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(63, 84).addBox(-1F, 0.7F, -0.05F, 2F, 1F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.41F))
                .texOffs(72, 84).addBox(-1F, 0.595F, -5.25F, 2F, 1F, 2F, new CubeDeformation(-0.1F, -0.105F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(115, 42).addBox(-3.5F, -0.3F, -0.5F, 7F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.18F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create()
                .texOffs(188, 42).addBox(-4.1F, -0.4F, -0.5F, 4F, 6F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.17F))
                .texOffs(199, 42).addBox(0.1F, -0.4F, -0.5F, 4F, 6F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.17F))
                .texOffs(245, 88).addBox(-4.1667F, 4.9615F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4667F, -0.1885F, -0.22F))
                .texOffs(114, 96).addBox(-3.1F, 4.9844F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4667F, -0.1656F, -0.22F))
                .texOffs(0, 92).addBox(-2.0333F, 4.9745F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4667F, -0.1755F, -0.22F))
                .texOffs(7, 92).addBox(0.0333F, 5.0717F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4667F, -0.0783F, -0.22F))
                .texOffs(121, 96).addBox(1.1F, 5.0946F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4667F, -0.0554F, -0.22F))
                .texOffs(14, 92).addBox(2.1667F, 5.0847F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4667F, -0.0653F, -0.22F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(77, 42).addBox(-4F, -0.3F, -0.5F, 8F, 6F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.18F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create()
                .texOffs(96, 42).addBox(-4F, -0.3F, -0.5F, 8F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.16F))
                .texOffs(21, 92).addBox(-4.3333F, 5.1453F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3333F, -0.2047F, -0.22F))
                .texOffs(21, 79).addBox(-3F, 5.049F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.3333F, -0.301F, -0.22F))
                .texOffs(28, 92).addBox(-1.6667F, 5.1616F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3333F, -0.1884F, -0.22F))
                .texOffs(28, 79).addBox(-0.3333F, 5.0653F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.3333F, -0.2847F, -0.22F))
                .texOffs(35, 92).addBox(1F, 5.1779F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3333F, -0.1721F, -0.22F))
                .texOffs(35, 79).addBox(2.3333F, 5.0816F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.3333F, -0.2684F, -0.22F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(73, 0).addBox(-0.5F, -0.8F, -3F, 1F, 7F, 6F, new CubeDeformation(-0.15F, -0.2F, 0F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_side_r = p_tasset_r.addOrReplaceChild("side_r", CubeListBuilder.create()
                .texOffs(158, 0).addBox(-0.5F, -0.2F, -3.5F, 1F, 4F, 7F, new CubeDeformation(-0.17F, -0.2F, -0.4F))
                .texOffs(64, 73).addBox(-0.5F, 3.0557F, -3.325F, 1F, 3F, 2F, new CubeDeformation(-0.2F, -0.4443F, -0.185F))
                .texOffs(42, 79).addBox(-0.5F, 3.4808F, -1.775F, 1F, 2F, 2F, new CubeDeformation(-0.16F, -0.0192F, -0.225F))
                .texOffs(71, 73).addBox(-0.5F, 3.272F, -0.225F, 1F, 3F, 2F, new CubeDeformation(-0.2F, -0.228F, -0.225F))
                .texOffs(42, 92).addBox(-0.5F, 3.496F, 1.325F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.004F, -0.185F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0F, 0F, -0.0524F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-0.5F, -0.8F, -3F, 1F, 7F, 6F, new CubeDeformation(-0.15F, -0.2F, 0F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_side_l = p_tasset_l.addOrReplaceChild("side_l", CubeListBuilder.create()
                .texOffs(175, 0).addBox(-0.5F, -0.2F, -3.5F, 1F, 4F, 7F, new CubeDeformation(-0.17F, -0.2F, -0.4F))
                .texOffs(49, 79).addBox(-0.5F, 3.0337F, -3.325F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.4663F, -0.185F))
                .texOffs(56, 79).addBox(-0.5F, 3.1468F, -1.775F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.3532F, -0.225F))
                .texOffs(63, 79).addBox(-0.5F, 3.25F, -0.225F, 1F, 2F, 2F, new CubeDeformation(-0.16F, -0.25F, -0.225F))
                .texOffs(70, 79).addBox(-0.5F, 3.374F, 1.325F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.126F, -0.185F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0F, 0F, 0.0524F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
