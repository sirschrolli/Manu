package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie von König Harald dem Grauen (2.0): das Gerüst der Herrscher (siehe tools/entitygen/rulers), dazu Harnisch, Wolfspelz mit Kopf (pelt, wolf, paw), Zinnenkrone (crown), Bart und Haar, Umhang, Kriegshammer (hammer) und Turmschild (shield).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class HaraldGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private HaraldGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(151, 53).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(0.1F))
                .texOffs(124, 32).addBox(-5F, -0.4F, -3.5F, 10F, 2F, 7F, new CubeDeformation(-0.25F, -0.2F, -0.4F))
                .texOffs(159, 32).addBox(-5F, 0.9F, -3.5F, 10F, 2F, 7F, new CubeDeformation(0F, -0.2F, -0.2F))
                .texOffs(194, 32).addBox(-5F, -1.75F, -3.5F, 10F, 2F, 7F, new CubeDeformation(-0.1F, -0.25F, -0.25F))
                .texOffs(168, 101).addBox(-2F, -2.2F, -4F, 4F, 3F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.1F))
                .texOffs(220, 116).addBox(-1F, -1.7F, -4.5F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(204, 0).addBox(-4F, -5.2F, -2.5F, 8F, 6F, 5F, new CubeDeformation(-0.05F, -0.45F, -0.05F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(157, 0).addBox(-4.5F, -7F, -2.5F, 9F, 7F, 5F, new CubeDeformation(0.05F))
                .texOffs(60, 95).addBox(-3F, -8F, -2F, 6F, 1F, 4F),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(15, 88).addBox(-1.5F, -1.8F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(81, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.5F))
                .texOffs(11, 107).addBox(-1F, -4.5F, -4.9F, 2F, 2F, 2F, new CubeDeformation(-0.3F, 0F, -0.5F))
                .texOffs(146, 107).addBox(-4.25F, -4.8F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.15F, 0F, -0.25F))
                .texOffs(150, 72).addBox(-4.25F, -3.7F, -3.6F, 2F, 4F, 3F, new CubeDeformation(-0.45F, -0.1F, -0.3F))
                .texOffs(106, 32).addBox(-4.25F, -6.6F, -1.3F, 1F, 7F, 3F, new CubeDeformation(-0.05F, 0F, -0.3F))
                .texOffs(186, 0).addBox(-4.375F, -7F, 0.6F, 1F, 9F, 3F, new CubeDeformation(-0.025F, -0.36F, -0.4F))
                .texOffs(153, 107).addBox(3.25F, -4.8F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.15F, 0F, -0.25F))
                .texOffs(161, 72).addBox(2.25F, -3.7F, -3.6F, 2F, 4F, 3F, new CubeDeformation(-0.45F, -0.1F, -0.3F))
                .texOffs(115, 32).addBox(3.25F, -6.6F, -1.3F, 1F, 7F, 3F, new CubeDeformation(-0.05F, 0F, -0.3F))
                .texOffs(195, 0).addBox(3.375F, -7F, 0.6F, 1F, 9F, 3F, new CubeDeformation(-0.025F, -0.36F, -0.4F))
                .texOffs(231, 0).addBox(-4F, -7.85F, 0.4F, 8F, 7F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.4F))
                .texOffs(122, 53).addBox(-3.5F, -8F, -3.3F, 7F, 1F, 7F, new CubeDeformation(-0.3F, -0.1F, -0.3F)),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_brow_r = p_head.addOrReplaceChild("brow_r", CubeListBuilder.create()
                .texOffs(100, 124).addBox(-1.5F, -0.575F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.15F, -0.075F, -0.075F)),
                PartPose.offsetAndRotation(-1.9F, -4.75F, -3.6F, 0F, 0F, 0.192F));
        PartDefinition p_moustache_r = p_head.addOrReplaceChild("moustache_r", CubeListBuilder.create()
                .texOffs(179, 101).addBox(-2.7F, -0.975F, -1.1F, 3F, 2F, 2F, new CubeDeformation(0F, -0.475F, -0.4F))
                .texOffs(161, 120).addBox(-3.3F, -0.575F, -0.6F, 1F, 2F, 1F, new CubeDeformation(0F, -0.325F, 0F)),
                PartPose.offsetAndRotation(-0.25F, -2.1F, -3.8F, 0F, 0F, -0.4189F));
        PartDefinition p_lock_r = p_head.addOrReplaceChild("lock_r", CubeListBuilder.create()
                .texOffs(153, 88).addBox(-0.5F, -0.45F, -1F, 1F, 4F, 2F, new CubeDeformation(0F, -0.15F, -0.3F))
                .texOffs(22, 116).addBox(-1F, 1.7F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(-3.7F, 0F, -0.4F, -0.1047F, 0F, 0.0698F));
        PartDefinition p_brow_l = p_head.addOrReplaceChild("brow_l", CubeListBuilder.create()
                .texOffs(109, 124).addBox(-1.5F, -0.575F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.15F, -0.075F, -0.075F)),
                PartPose.offsetAndRotation(1.9F, -4.75F, -3.6F, 0F, 0F, -0.192F));
        PartDefinition p_moustache_l = p_head.addOrReplaceChild("moustache_l", CubeListBuilder.create()
                .texOffs(190, 101).addBox(-0.3F, -0.975F, -1.1F, 3F, 2F, 2F, new CubeDeformation(0F, -0.475F, -0.4F))
                .texOffs(166, 120).addBox(2.3F, -0.575F, -0.6F, 1F, 2F, 1F, new CubeDeformation(0F, -0.325F, 0F)),
                PartPose.offsetAndRotation(0.25F, -2.1F, -3.8F, 0F, 0F, 0.4189F));
        PartDefinition p_lock_l = p_head.addOrReplaceChild("lock_l", CubeListBuilder.create()
                .texOffs(160, 88).addBox(-0.5F, -0.45F, -1F, 1F, 4F, 2F, new CubeDeformation(0F, -0.15F, -0.3F))
                .texOffs(31, 116).addBox(-1F, 1.7F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(3.7F, 0F, -0.4F, -0.1047F, 0F, -0.0698F));
        PartDefinition p_hair1 = p_head.addOrReplaceChild("hair1", CubeListBuilder.create()
                .texOffs(46, 72).addBox(-4F, -0.2F, -0.75F, 8F, 5F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.05F))
                .texOffs(202, 63).addBox(-2.3F, -0.5F, 0F, 5F, 6F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(0F, -1.6F, 3F, 0.0873F, 0F, 0F));
        PartDefinition p_hair2 = p_hair1.addOrReplaceChild("hair2", CubeListBuilder.create()
                .texOffs(233, 95).addBox(-3.85F, -0.2F, -0.9F, 3F, 3F, 2F, new CubeDeformation(-0.45F, -0.16F, -0.3F))
                .texOffs(172, 72).addBox(-1.6F, -0.4F, -0.75F, 3F, 5F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.25F))
                .texOffs(80, 88).addBox(0.65F, -0.4F, -0.95F, 3F, 4F, 2F, new CubeDeformation(-0.35F, -0.36F, -0.35F)),
                PartPose.offsetAndRotation(0F, 4.4F, 0.2F, 0.0349F, 0F, 0F));
        PartDefinition p_beard1 = p_head.addOrReplaceChild("beard1", CubeListBuilder.create()
                .texOffs(81, 95).addBox(-3.5F, -0.55F, -1F, 7F, 3F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(168, 95).addBox(-2.5F, -0.4F, -1.5F, 5F, 4F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.1F))
                .texOffs(20, 107).addBox(-2.6F, 1.8F, -1.15F, 2F, 2F, 2F, new CubeDeformation(0F, -0.1F, -0.15F))
                .texOffs(29, 107).addBox(0.5F, 1.65F, -1.15F, 2F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.15F)),
                PartPose.offsetAndRotation(0F, -1.5F, -3.3F, -0.0873F, 0F, 0F));
        PartDefinition p_beard2 = p_beard1.addOrReplaceChild("beard2", CubeListBuilder.create()
                .texOffs(90, 101).addBox(-2F, -0.05F, -1.125F, 4F, 2F, 2F, new CubeDeformation(-0.3F, -0.05F, -0.175F)),
                PartPose.offsetAndRotation(0F, 3F, -0.3F, 0.0524F, 0F, 0F));
        PartDefinition p_braid = p_beard2.addOrReplaceChild("braid", CubeListBuilder.create()
                .texOffs(40, 116).addBox(-1F, -0.1F, -1.1F, 2F, 1F, 2F, new CubeDeformation(-0.05F, -0.1F, -0.3F))
                .texOffs(38, 107).addBox(-1F, 0.65F, -1.075F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.425F))
                .texOffs(49, 116).addBox(-1F, 2.3F, -1.075F, 2F, 1F, 2F, new CubeDeformation(-0.35F, -0.2F, -0.475F))
                .texOffs(42, 127).addBox(-0.5F, 2.95F, -0.575F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.125F)),
                PartPose.offsetAndRotation(0F, 1.8F, -0.2F, 0.0349F, 0F, 0F));
        PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(0, 112).addBox(-4F, -1.4F, -4.2F, 8F, 2F, 1F, new CubeDeformation(-0.2F, -0.16F, -0.1F))
                .texOffs(19, 112).addBox(-4F, -1.4F, 3.3F, 8F, 2F, 1F, new CubeDeformation(-0.2F, -0.16F, -0.1F))
                .texOffs(0, 32).addBox(-4.25F, -1.4F, -3.95F, 1F, 2F, 8F, new CubeDeformation(-0.1F, -0.2F, -0.05F))
                .texOffs(19, 32).addBox(3.25F, -1.4F, -3.95F, 1F, 2F, 8F, new CubeDeformation(-0.1F, -0.2F, -0.05F))
                .texOffs(227, 116).addBox(-4.35F, -2.75F, -4.2F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(234, 116).addBox(2.35F, -2.75F, -4.2F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(241, 116).addBox(-4.35F, -2.75F, 3.3F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(248, 116).addBox(-2.15F, -2.75F, 3.3F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(0, 120).addBox(0.15F, -2.75F, 3.3F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(7, 120).addBox(2.35F, -2.75F, 3.3F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(160, 107).addBox(-4.25F, -2.75F, -2.3F, 1F, 2F, 2F, new CubeDeformation(-0.15F, -0.35F, -0.4F))
                .texOffs(167, 107).addBox(3.25F, -2.75F, -2.3F, 1F, 2F, 2F, new CubeDeformation(-0.15F, -0.35F, -0.4F))
                .texOffs(174, 107).addBox(-4.25F, -2.75F, 0.2F, 1F, 2F, 2F, new CubeDeformation(-0.15F, -0.35F, -0.4F))
                .texOffs(181, 107).addBox(3.25F, -2.75F, 0.2F, 1F, 2F, 2F, new CubeDeformation(-0.15F, -0.35F, -0.4F))
                .texOffs(91, 88).addBox(-1.5F, -3.25F, -4.95F, 3F, 4F, 2F, new CubeDeformation(-0.35F, -0.15F, -0.45F))
                .texOffs(210, 112).addBox(-1.5F, -3.8F, -4.95F, 3F, 1F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.3F))
                .texOffs(14, 120).addBox(-1.6F, -4.55F, -4.95F, 1F, 1F, 2F, new CubeDeformation(-0.18F, -0.05F, -0.35F))
                .texOffs(21, 120).addBox(-0.5F, -4.55F, -4.95F, 1F, 1F, 2F, new CubeDeformation(-0.18F, -0.05F, -0.35F))
                .texOffs(28, 120).addBox(0.6F, -4.55F, -4.95F, 1F, 1F, 2F, new CubeDeformation(-0.18F, -0.05F, -0.35F))
                .texOffs(171, 120).addBox(-0.5F, -2.45F, -5.125F, 1F, 2F, 1F, new CubeDeformation(0F, -0.25F, -0.275F)),
                PartPose.offset(0F, -6.6F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-2F, -1.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.02F))
                .texOffs(0, 63).addBox(-2.5F, 2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.25F, -0.4F, -0.25F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(38, 32).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.12F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(86, 72).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.2F))
                .texOffs(19, 81).addBox(-2F, -0.05F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.21F, -0.05F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_hammer = p_weapon_r.addOrReplaceChild("hammer", CubeListBuilder.create()
                .texOffs(147, 0).addBox(-0.5F, -4.2F, -0.5F, 1F, 12F, 1F, new CubeDeformation(-0.052F, -0.2F, -0.052F))
                .texOffs(15, 53).addBox(-1F, -3.55F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.4496F, -0.05F, -0.4496F))
                .texOffs(33, 101).addBox(-1F, 4.35F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4771F, -0.15F, -0.4771F))
                .texOffs(35, 120).addBox(-0.5F, -4.59F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1097F, -0.29F, -0.0576F))
                .texOffs(163, 124).addBox(-1F, -4.59F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0576F, -0.302F, -0.1097F))
                .texOffs(42, 120).addBox(-0.5F, 3.31F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1097F, -0.29F, -0.0576F))
                .texOffs(170, 124).addBox(-1F, 3.31F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0576F, -0.302F, -0.1097F))
                .texOffs(49, 120).addBox(-0.5F, 3.81F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1556F, -0.29F, -0.1685F))
                .texOffs(177, 124).addBox(-1F, 3.81F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.1685F, -0.302F, -0.1556F))
                .texOffs(58, 116).addBox(-1F, -5.05F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.344F, -0.3F, -0.344F))
                .texOffs(56, 120).addBox(-0.5F, 7.1F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1365F, -0.3F, -0.1223F))
                .texOffs(184, 124).addBox(-1F, 7.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.1223F, -0.312F, -0.1365F))
                .texOffs(47, 107).addBox(-0.5F, 7.7F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0331F, -0.1F, -0.3729F))
                .texOffs(118, 124).addBox(-1.5F, 7.7F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3729F, -0.112F, -0.0331F))
                .texOffs(63, 120).addBox(-0.5F, 8.3F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1479F, -0.3F, -0.15F))
                .texOffs(191, 124).addBox(-1F, 8.3F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.312F, -0.1479F))
                .texOffs(47, 127).addBox(-0.5F, 8.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.25F, -0.16F))
                .texOffs(52, 127).addBox(-0.5F, 9.25F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.25F, -0.33F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hammer_up = p_hammer.addOrReplaceChild("hammer_up", CubeListBuilder.create()
                .texOffs(41, 0).addBox(-0.5F, -17.5F, -0.5F, 1F, 17F, 1F, new CubeDeformation(-0.052F, -0.1F, -0.052F))
                .texOffs(33, 53).addBox(-0.5F, -16.2F, -1.21F, 1F, 8F, 1F, new CubeDeformation(-0.2F, -0.4F, -0.29F))
                .texOffs(57, 127).addBox(-0.5F, -8.65F, -1.21F, 1F, 1F, 1F, new CubeDeformation(-0.35F, -0.05F, -0.29F))
                .texOffs(38, 53).addBox(-0.5F, -16.2F, 0.21F, 1F, 8F, 1F, new CubeDeformation(-0.2F, -0.4F, -0.29F))
                .texOffs(62, 127).addBox(-0.5F, -8.65F, 0.21F, 1F, 1F, 1F, new CubeDeformation(-0.35F, -0.05F, -0.29F))
                .texOffs(43, 53).addBox(-1.21F, -16.2F, -0.5F, 1F, 8F, 1F, new CubeDeformation(-0.29F, -0.4F, -0.2F))
                .texOffs(67, 127).addBox(-1.21F, -8.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.05F, -0.35F))
                .texOffs(48, 53).addBox(0.21F, -16.2F, -0.5F, 1F, 8F, 1F, new CubeDeformation(-0.29F, -0.4F, -0.2F))
                .texOffs(72, 127).addBox(0.21F, -8.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.05F, -0.35F))
                .texOffs(67, 116).addBox(-1F, -9.2F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.16F, -0.3F, -0.16F))
                .texOffs(183, 72).addBox(-2.26F, -20.2F, -1.5F, 1F, 4F, 3F, new CubeDeformation(-0.24F, -0.45F, -0.05F))
                .texOffs(77, 127).addBox(-2.575F, -19.645F, 0.34F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(223, 107).addBox(-2.575F, -19.7F, -0.185F, 1F, 3F, 1F, new CubeDeformation(-0.395F, -0.345F, -0.29F))
                .texOffs(228, 107).addBox(-2.575F, -19.7F, -0.815F, 1F, 3F, 1F, new CubeDeformation(-0.395F, -0.345F, -0.29F))
                .texOffs(82, 127).addBox(-2.575F, -19.645F, -1.34F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(87, 127).addBox(-2.575F, -19.435F, 0.13F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(92, 127).addBox(-2.575F, -19.225F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.08F, -0.395F))
                .texOffs(97, 127).addBox(-2.575F, -19.435F, -1.13F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(102, 127).addBox(-2.575F, -17.965F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.08F, -0.395F))
                .texOffs(107, 127).addBox(-2.575F, -17.755F, 0.13F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(112, 127).addBox(-2.575F, -17.755F, -1.13F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(117, 127).addBox(-2.575F, -17.65F, 0.34F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.395F, -0.395F))
                .texOffs(122, 127).addBox(-2.575F, -17.65F, -1.34F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.395F, -0.395F))
                .texOffs(192, 72).addBox(1.26F, -20.2F, -1.5F, 1F, 4F, 3F, new CubeDeformation(-0.24F, -0.45F, -0.05F))
                .texOffs(127, 127).addBox(1.575F, -19.645F, -1.34F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(233, 107).addBox(1.575F, -19.7F, -0.815F, 1F, 3F, 1F, new CubeDeformation(-0.395F, -0.345F, -0.29F))
                .texOffs(238, 107).addBox(1.575F, -19.7F, -0.185F, 1F, 3F, 1F, new CubeDeformation(-0.395F, -0.345F, -0.29F))
                .texOffs(132, 127).addBox(1.575F, -19.645F, 0.34F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(137, 127).addBox(1.575F, -19.435F, -1.13F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(142, 127).addBox(1.575F, -19.225F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.08F, -0.395F))
                .texOffs(147, 127).addBox(1.575F, -19.435F, 0.13F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(152, 127).addBox(1.575F, -17.965F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.08F, -0.395F))
                .texOffs(157, 127).addBox(1.575F, -17.755F, -1.13F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(162, 127).addBox(1.575F, -17.755F, 0.13F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.29F, -0.395F))
                .texOffs(167, 127).addBox(1.575F, -17.65F, -1.34F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.395F, -0.395F))
                .texOffs(172, 127).addBox(1.575F, -17.65F, 0.34F, 1F, 1F, 1F, new CubeDeformation(-0.395F, -0.395F, -0.395F))
                .texOffs(56, 107).addBox(-0.5F, -20.65F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0599F, -0.05F, -0.4375F))
                .texOffs(127, 124).addBox(-1.5F, -20.65F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4375F, -0.062F, -0.0599F))
                .texOffs(201, 101).addBox(-1F, -21.3F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4642F, -0.3F, -0.2066F))
                .texOffs(221, 112).addBox(-1.5F, -21.3F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2066F, -0.312F, -0.4642F))
                .texOffs(177, 127).addBox(0.5F, -21.875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.23F, -0.125F, -0.23F))
                .texOffs(182, 127).addBox(-0.5F, -21.875F, 0.5F, 1F, 1F, 1F, new CubeDeformation(-0.23F, -0.125F, -0.23F))
                .texOffs(187, 127).addBox(-1.5F, -21.875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.23F, -0.125F, -0.23F))
                .texOffs(192, 127).addBox(-0.5F, -21.875F, -1.5F, 1F, 1F, 1F, new CubeDeformation(-0.23F, -0.125F, -0.23F))
                .texOffs(176, 120).addBox(-0.5F, -22.7F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.3F, -0.12F))
                .texOffs(181, 120).addBox(-0.5F, -24F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.26F, -0.4F, -0.26F))
                .texOffs(186, 120).addBox(-0.5F, -25.15F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.39F, -0.45F, -0.39F)),
                PartPose.offset(0F, -3.2F, 0F));
        PartDefinition p_hammer_up_o = p_hammer_up.addOrReplaceChild("hammer_up_o", CubeListBuilder.create()
                .texOffs(46, 0).addBox(-0.5F, -17.5F, -0.5F, 1F, 17F, 1F, new CubeDeformation(-0.052F, -0.112F, -0.052F))
                .texOffs(76, 116).addBox(-1F, -9.2F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.16F, -0.312F, -0.16F))
                .texOffs(65, 107).addBox(-0.5F, -20.65F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0599F, -0.074F, -0.4375F))
                .texOffs(136, 124).addBox(-1.5F, -20.65F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4375F, -0.086F, -0.0599F))
                .texOffs(212, 101).addBox(-1F, -21.3F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4642F, -0.324F, -0.2066F))
                .texOffs(232, 112).addBox(-1.5F, -21.3F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2066F, -0.336F, -0.4642F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_hammer_head = p_hammer_up.addOrReplaceChild("hammer_head", CubeListBuilder.create()
                .texOffs(217, 63).addBox(-1F, -2F, -2F, 2F, 4F, 4F, new CubeDeformation(-0.2423F, 0F, -0.1707F))
                .texOffs(28, 88).addBox(-2F, -2F, -1F, 4F, 4F, 2F, new CubeDeformation(-0.1707F, -0.012F, -0.2423F))
                .texOffs(121, 81).addBox(-1F, -2.725F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.1428F, -0.275F, -0.4305F))
                .texOffs(38, 112).addBox(-2.5F, -2.725F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.4305F, -0.287F, -0.1428F))
                .texOffs(136, 81).addBox(-1F, 1.725F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.1428F, -0.275F, -0.4305F))
                .texOffs(53, 112).addBox(-2.5F, 1.725F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.4305F, -0.287F, -0.1428F))
                .texOffs(41, 88).addBox(-1F, -4.175F, -2F, 2F, 2F, 4F, new CubeDeformation(-0.3647F, -0.275F, -0.4664F))
                .texOffs(103, 101).addBox(-2F, -4.175F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.4664F, -0.287F, -0.3647F))
                .texOffs(181, 95).addBox(-1F, -4.625F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.2155F, -0.275F, -0.106F))
                .texOffs(158, 112).addBox(-2F, -4.625F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.106F, -0.287F, -0.2155F))
                .texOffs(151, 81).addBox(-1F, -5.125F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.1007F, -0.225F, -0.3289F))
                .texOffs(68, 112).addBox(-2.5F, -5.125F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.3289F, -0.237F, -0.1007F))
                .texOffs(126, 63).addBox(-1.5F, -6.7F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4591F, -0.2F, -0.487F))
                .texOffs(100, 95).addBox(-3F, -6.7F, -1.5F, 6F, 2F, 3F, new CubeDeformation(-0.487F, -0.212F, -0.4591F))
                .texOffs(166, 81).addBox(-1F, -7.225F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.0892F, -0.275F, -0.3012F))
                .texOffs(83, 112).addBox(-2.5F, -7.225F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.3012F, -0.287F, -0.0892F))
                .texOffs(197, 127).addBox(-0.5F, -7.625F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.275F, -0.16F))
                .texOffs(202, 127).addBox(-0.5F, -8F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.3F, -0.33F))
                .texOffs(207, 127).addBox(0.55F, -7.625F, 0.55F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.275F, -0.16F))
                .texOffs(212, 127).addBox(0.55F, -8F, 0.55F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.3F, -0.33F))
                .texOffs(217, 127).addBox(-1.55F, -7.625F, 0.55F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.275F, -0.16F))
                .texOffs(222, 127).addBox(-1.55F, -8F, 0.55F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.3F, -0.33F))
                .texOffs(227, 127).addBox(0.55F, -7.625F, -1.55F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.275F, -0.16F))
                .texOffs(232, 127).addBox(0.55F, -8F, -1.55F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.3F, -0.33F))
                .texOffs(237, 127).addBox(-1.55F, -7.625F, -1.55F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.275F, -0.16F))
                .texOffs(242, 127).addBox(-1.55F, -8F, -1.55F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.3F, -0.33F))
                .texOffs(244, 95).addBox(-1F, 1.975F, -1.5F, 2F, 2F, 3F, new CubeDeformation(-0.3801F, -0.475F, -0.0033F))
                .texOffs(223, 101).addBox(-1.5F, 1.975F, -1F, 3F, 2F, 2F, new CubeDeformation(-0.0033F, -0.487F, -0.3801F))
                .texOffs(194, 95).addBox(-1F, 3.2F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.2652F, -0.3F, -0.2262F))
                .texOffs(171, 112).addBox(-2F, 3.2F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.2262F, -0.312F, -0.2652F)),
                PartPose.offsetAndRotation(0F, -18.2F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_hammer_head_o = p_hammer_head.addOrReplaceChild("hammer_head_o", CubeListBuilder.create()
                .texOffs(230, 63).addBox(-1F, -2F, -2F, 2F, 4F, 4F, new CubeDeformation(-0.2423F, -0.024F, -0.1707F))
                .texOffs(54, 88).addBox(-2F, -2F, -1F, 4F, 4F, 2F, new CubeDeformation(-0.1707F, -0.036F, -0.2423F))
                .texOffs(181, 81).addBox(-1F, -2.725F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.1428F, -0.299F, -0.4305F))
                .texOffs(98, 112).addBox(-2.5F, -2.725F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.4305F, -0.311F, -0.1428F))
                .texOffs(196, 81).addBox(-1F, 1.725F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.1428F, -0.299F, -0.4305F))
                .texOffs(113, 112).addBox(-2.5F, 1.725F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.4305F, -0.311F, -0.1428F))
                .texOffs(67, 88).addBox(-1F, -4.175F, -2F, 2F, 2F, 4F, new CubeDeformation(-0.3647F, -0.299F, -0.4664F))
                .texOffs(116, 101).addBox(-2F, -4.175F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.4664F, -0.311F, -0.3647F))
                .texOffs(207, 95).addBox(-1F, -4.625F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.2155F, -0.299F, -0.106F))
                .texOffs(184, 112).addBox(-2F, -4.625F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.106F, -0.311F, -0.2155F))
                .texOffs(211, 81).addBox(-1F, -5.125F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.1007F, -0.249F, -0.3289F))
                .texOffs(128, 112).addBox(-2.5F, -5.125F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.3289F, -0.261F, -0.1007F))
                .texOffs(145, 63).addBox(-1.5F, -6.7F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4591F, -0.224F, -0.487F))
                .texOffs(119, 95).addBox(-3F, -6.7F, -1.5F, 6F, 2F, 3F, new CubeDeformation(-0.487F, -0.236F, -0.4591F))
                .texOffs(226, 81).addBox(-1F, -7.225F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.0892F, -0.299F, -0.3012F))
                .texOffs(143, 112).addBox(-2.5F, -7.225F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.3012F, -0.311F, -0.0892F))
                .texOffs(0, 101).addBox(-1F, 1.975F, -1.5F, 2F, 2F, 3F, new CubeDeformation(-0.3801F, -0.499F, -0.0033F))
                .texOffs(243, 112).addBox(-1.5F, 2.475F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.0033F, -0.011F, -0.3801F))
                .texOffs(220, 95).addBox(-1F, 3.2F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.2652F, -0.324F, -0.2262F))
                .texOffs(197, 112).addBox(-2F, 3.2F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.2262F, -0.336F, -0.2652F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_hammer_beak0 = p_hammer_head.addOrReplaceChild("hammer_beak0", CubeListBuilder.create()
                .texOffs(11, 101).addBox(-1F, -0.275F, -1.5F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.275F, -0.25F))
                .texOffs(42, 101).addBox(-0.5F, -0.275F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.101F, -0.235F, -0.09F)),
                PartPose.offsetAndRotation(0F, 3.85F, 0F, -0.0524F, 0F, 0F));
        PartDefinition p_hammer_beak1 = p_hammer_beak0.addOrReplaceChild("hammer_beak1", CubeListBuilder.create()
                .texOffs(22, 101).addBox(-1F, -0.275F, -1.5F, 2F, 2F, 3F, new CubeDeformation(-0.1667F, -0.275F, -0.4151F))
                .texOffs(51, 101).addBox(-0.5F, -0.275F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.15F, -0.235F, -0.2818F)),
                PartPose.offsetAndRotation(0F, 1.37F, 0F, -0.0855F, 0F, 0F));
        PartDefinition p_hammer_beak2 = p_hammer_beak1.addOrReplaceChild("hammer_beak2", CubeListBuilder.create()
                .texOffs(74, 107).addBox(-1F, -0.275F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.2882F, -0.275F, -0.0853F))
                .texOffs(60, 101).addBox(-0.5F, -0.275F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.2011F, -0.235F, -0.4786F)),
                PartPose.offsetAndRotation(0F, 1.37F, 0F, -0.1187F, 0F, 0F));
        PartDefinition p_hammer_beak3 = p_hammer_beak2.addOrReplaceChild("hammer_beak3", CubeListBuilder.create()
                .texOffs(83, 107).addBox(-1F, -0.275F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4161F, -0.275F, -0.262F))
                .texOffs(188, 107).addBox(-0.5F, -0.275F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.2547F, -0.235F, -0.182F)),
                PartPose.offsetAndRotation(0F, 1.37F, 0F, -0.1518F, 0F, 0F));
        PartDefinition p_hammer_beak4 = p_hammer_beak3.addOrReplaceChild("hammer_beak4", CubeListBuilder.create()
                .texOffs(195, 107).addBox(-0.5F, -0.275F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.0529F, -0.275F, -0.448F))
                .texOffs(202, 107).addBox(-0.5F, -0.275F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3122F, -0.235F, -0.3947F)),
                PartPose.offsetAndRotation(0F, 1.37F, 0F, -0.185F, 0F, 0F));
        PartDefinition p_hammer_beak5 = p_hammer_beak4.addOrReplaceChild("hammer_beak5", CubeListBuilder.create()
                .texOffs(191, 120).addBox(-0.5F, -0.275F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.2049F, -0.275F, -0.1492F))
                .texOffs(196, 120).addBox(-0.5F, -0.275F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.3761F, -0.235F, -0.1226F)),
                PartPose.offsetAndRotation(0F, 1.37F, 0F, -0.2182F, 0F, 0F));
        PartDefinition p_hammer_beak6 = p_hammer_beak5.addOrReplaceChild("hammer_beak6", CubeListBuilder.create()
                .texOffs(201, 120).addBox(-0.5F, -0.275F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.41F, -0.275F, -0.4F))
                .texOffs(206, 120).addBox(-0.5F, -0.275F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4622F, -0.275F, -0.36F)),
                PartPose.offsetAndRotation(0F, 1.37F, 0F, -0.2513F, 0F, 0F));
        PartDefinition p_hammer_o = p_hammer.addOrReplaceChild("hammer_o", CubeListBuilder.create()
                .texOffs(152, 0).addBox(-0.5F, -4.2F, -0.5F, 1F, 12F, 1F, new CubeDeformation(-0.052F, -0.212F, -0.052F))
                .texOffs(24, 53).addBox(-1F, -3.55F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.4496F, -0.062F, -0.4496F))
                .texOffs(69, 101).addBox(-1F, 4.35F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4771F, -0.162F, -0.4771F))
                .texOffs(70, 120).addBox(-0.5F, -4.59F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1097F, -0.314F, -0.0576F))
                .texOffs(198, 124).addBox(-1F, -4.59F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0576F, -0.326F, -0.1097F))
                .texOffs(77, 120).addBox(-0.5F, 3.31F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1097F, -0.314F, -0.0576F))
                .texOffs(205, 124).addBox(-1F, 3.31F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0576F, -0.326F, -0.1097F))
                .texOffs(84, 120).addBox(-0.5F, 3.81F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1556F, -0.314F, -0.1685F))
                .texOffs(212, 124).addBox(-1F, 3.81F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.1685F, -0.326F, -0.1556F))
                .texOffs(85, 116).addBox(-1F, -5.05F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.344F, -0.312F, -0.344F))
                .texOffs(91, 120).addBox(-0.5F, 7.1F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1365F, -0.324F, -0.1223F))
                .texOffs(219, 124).addBox(-1F, 7.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.1223F, -0.336F, -0.1365F))
                .texOffs(92, 107).addBox(-0.5F, 7.7F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0331F, -0.124F, -0.3729F))
                .texOffs(145, 124).addBox(-1.5F, 7.7F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3729F, -0.136F, -0.0331F))
                .texOffs(98, 120).addBox(-0.5F, 8.3F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1479F, -0.324F, -0.15F))
                .texOffs(226, 124).addBox(-1F, 8.3F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.336F, -0.1479F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_hammer_w63 = p_hammer.addOrReplaceChild("hammer_w63", CubeListBuilder.create()
                .texOffs(94, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -3.155F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_hammer_w64 = p_hammer.addOrReplaceChild("hammer_w64", CubeListBuilder.create()
                .texOffs(103, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -2.465F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_hammer_w65 = p_hammer.addOrReplaceChild("hammer_w65", CubeListBuilder.create()
                .texOffs(112, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -1.775F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_hammer_w66 = p_hammer.addOrReplaceChild("hammer_w66", CubeListBuilder.create()
                .texOffs(121, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -1.085F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_hammer_w67 = p_hammer.addOrReplaceChild("hammer_w67", CubeListBuilder.create()
                .texOffs(130, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -0.395F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_hammer_w68 = p_hammer.addOrReplaceChild("hammer_w68", CubeListBuilder.create()
                .texOffs(139, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 0.295F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_hammer_w69 = p_hammer.addOrReplaceChild("hammer_w69", CubeListBuilder.create()
                .texOffs(148, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 0.985F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_hammer_w70 = p_hammer.addOrReplaceChild("hammer_w70", CubeListBuilder.create()
                .texOffs(157, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 1.675F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_hammer_w71 = p_hammer.addOrReplaceChild("hammer_w71", CubeListBuilder.create()
                .texOffs(166, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 2.365F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_hammer_w72 = p_hammer.addOrReplaceChild("hammer_w72", CubeListBuilder.create()
                .texOffs(175, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 3.055F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_hammer_w73 = p_hammer.addOrReplaceChild("hammer_w73", CubeListBuilder.create()
                .texOffs(184, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3312F, -0.2408F, -0.3312F)),
                PartPose.offsetAndRotation(0F, 4.8375F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_hammer_w74 = p_hammer.addOrReplaceChild("hammer_w74", CubeListBuilder.create()
                .texOffs(193, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3312F, -0.2408F, -0.3312F)),
                PartPose.offsetAndRotation(0F, 5.5125F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_hammer_w75 = p_hammer.addOrReplaceChild("hammer_w75", CubeListBuilder.create()
                .texOffs(202, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3312F, -0.2408F, -0.3312F)),
                PartPose.offsetAndRotation(0F, 6.1875F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_hammer_w76 = p_hammer.addOrReplaceChild("hammer_w76", CubeListBuilder.create()
                .texOffs(211, 116).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3312F, -0.2408F, -0.3312F)),
                PartPose.offsetAndRotation(0F, 6.8625F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_vambrace_r = p_forearm_r.addOrReplaceChild("vambrace_r", CubeListBuilder.create()
                .texOffs(108, 43).addBox(-2.5F, 0.55F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.3F, -0.35F, -0.3F))
                .texOffs(205, 53).addBox(-3F, 3.35F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.45F, -0.25F, -0.45F))
                .texOffs(21, 63).addBox(-2.5F, -1.55F, -2.3F, 5F, 3F, 5F, new CubeDeformation(-0.1F, -0.35F, -0.06F))
                .texOffs(105, 120).addBox(-1F, -1.05F, 2.45F, 2F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(17, 20).addBox(-2F, -1.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.02F))
                .texOffs(42, 63).addBox(-2.5F, 2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.25F, -0.4F, -0.25F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(55, 32).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.12F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(103, 72).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.2F))
                .texOffs(36, 81).addBox(-2F, -0.05F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.21F, -0.05F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_shield = p_weapon_l.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(17, 124).addBox(-2.5F, -0.5F, -0.5F, 5F, 1F, 1F, new CubeDeformation(-0.2F, -0.16F, -0.16F))
                .texOffs(102, 88).addBox(-2.7F, -1F, -3.45F, 1F, 2F, 4F, new CubeDeformation(-0.2F, -0.3F, -0.25F))
                .texOffs(113, 88).addBox(1.7F, -1F, -3.45F, 1F, 2F, 4F, new CubeDeformation(-0.2F, -0.3F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shield_c = p_shield.addOrReplaceChild("shield_c", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.5F, -9.8F, -0.7F, 5F, 18F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.28F))
                .texOffs(30, 124).addBox(-2.5F, -10.25F, -0.72F, 5F, 1F, 1F, new CubeDeformation(-0.26F, -0.23F, -0.16F))
                .texOffs(43, 124).addBox(-2.5F, 7.65F, -0.72F, 5F, 1F, 1F, new CubeDeformation(-0.26F, -0.23F, -0.16F))
                .texOffs(247, 127).addBox(-1.9F, -10.9F, -0.72F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.22F))
                .texOffs(252, 127).addBox(-0.5F, -10.9F, -0.72F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.22F))
                .texOffs(0, 130).addBox(0.9F, -10.9F, -0.72F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.22F))
                .texOffs(5, 130).addBox(-2.18F, -5.99F, -1.01F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.08F, -0.33F))
                .texOffs(167, 88).addBox(-1.13F, -6.1F, -1.01F, 1F, 5F, 1F, new CubeDeformation(-0.08F, -0.19F, -0.33F))
                .texOffs(172, 88).addBox(0.13F, -6.1F, -1.01F, 1F, 5F, 1F, new CubeDeformation(-0.08F, -0.19F, -0.33F))
                .texOffs(10, 130).addBox(1.18F, -5.99F, -1.01F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.08F, -0.33F))
                .texOffs(15, 130).addBox(-1.76F, -5.57F, -1.01F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.08F, -0.33F))
                .texOffs(211, 120).addBox(-0.5F, -5.65F, -1.01F, 1F, 2F, 1F, new CubeDeformation(-0.29F, -0.16F, -0.33F))
                .texOffs(20, 130).addBox(0.76F, -5.57F, -1.01F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.08F, -0.33F))
                .texOffs(25, 130).addBox(-0.5F, -3.89F, -0.91F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.08F, -0.43F))
                .texOffs(216, 120).addBox(-0.5F, -3.13F, -1.01F, 1F, 2F, 1F, new CubeDeformation(-0.29F, -0.16F, -0.33F))
                .texOffs(30, 130).addBox(-1.76F, -2.21F, -1.01F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.08F, -0.33F))
                .texOffs(35, 130).addBox(0.76F, -2.21F, -1.01F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.08F, -0.33F))
                .texOffs(40, 130).addBox(-2.18F, -2F, -1.01F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.29F, -0.33F))
                .texOffs(45, 130).addBox(1.18F, -2F, -1.01F, 1F, 1F, 1F, new CubeDeformation(-0.29F, -0.29F, -0.33F))
                .texOffs(56, 124).addBox(-2F, 1F, -0.91F, 4F, 1F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.39F))
                .texOffs(67, 124).addBox(-2F, 5.8F, -0.91F, 4F, 1F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.39F))
                .texOffs(177, 88).addBox(-2F, 1.4F, -0.945F, 1F, 5F, 1F, new CubeDeformation(-0.37F, -0.2F, -0.395F))
                .texOffs(182, 88).addBox(-1F, 1.4F, -0.945F, 1F, 5F, 1F, new CubeDeformation(-0.37F, -0.2F, -0.395F))
                .texOffs(187, 88).addBox(0F, 1.4F, -0.945F, 1F, 5F, 1F, new CubeDeformation(-0.37F, -0.2F, -0.395F))
                .texOffs(192, 88).addBox(1F, 1.4F, -0.945F, 1F, 5F, 1F, new CubeDeformation(-0.37F, -0.2F, -0.395F))
                .texOffs(78, 124).addBox(-2F, 2.4F, -0.93F, 4F, 1F, 1F, new CubeDeformation(-0.2F, -0.39F, -0.37F))
                .texOffs(89, 124).addBox(-2F, 4F, -0.93F, 4F, 1F, 1F, new CubeDeformation(-0.2F, -0.39F, -0.37F)),
                PartPose.offset(0F, 0F, -3.2F));
        PartDefinition p_shield_r = p_shield_c.addOrReplaceChild("shield_r", CubeListBuilder.create()
                .texOffs(13, 0).addBox(-1.875F, -9.775F, -0.7F, 2F, 18F, 1F, new CubeDeformation(-0.125F, -0.425F, -0.28F))
                .texOffs(233, 124).addBox(-1.875F, -10F, -0.72F, 2F, 1F, 1F, new CubeDeformation(-0.085F, -0.23F, -0.16F))
                .texOffs(240, 124).addBox(-1.875F, 7.45F, -0.72F, 2F, 1F, 1F, new CubeDeformation(-0.085F, -0.23F, -0.16F))
                .texOffs(50, 130).addBox(-1.4F, -10.65F, -0.72F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.22F))
                .texOffs(51, 0).addBox(-0.5F, -9.25F, -0.94F, 1F, 17F, 1F, new CubeDeformation(-0.33F, -0.35F, -0.36F))
                .texOffs(55, 130).addBox(-0.5F, -8.1F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(60, 130).addBox(-0.5F, -4.5F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(65, 130).addBox(-0.5F, -0.9F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(70, 130).addBox(-0.5F, 2.7F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(75, 130).addBox(-0.5F, 5.9F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F)),
                PartPose.offsetAndRotation(-2.16F, 0F, 0F, 0F, 0.2618F, 0F));
        PartDefinition p_shield2_r = p_shield_r.addOrReplaceChild("shield2_r", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-1.75F, -9.225F, -0.7F, 2F, 17F, 1F, new CubeDeformation(-0.25F, -0.425F, -0.28F))
                .texOffs(247, 124).addBox(-1.75F, -9.45F, -0.72F, 2F, 1F, 1F, new CubeDeformation(-0.21F, -0.23F, -0.12F))
                .texOffs(0, 127).addBox(-1.75F, 7F, -0.72F, 2F, 1F, 1F, new CubeDeformation(-0.21F, -0.23F, -0.12F))
                .texOffs(56, 0).addBox(-2.09F, -9.225F, -0.72F, 1F, 17F, 1F, new CubeDeformation(-0.29F, 0.035F, -0.16F))
                .texOffs(61, 0).addBox(-0.5F, -9.25F, -0.94F, 1F, 17F, 1F, new CubeDeformation(-0.33F, -0.35F, -0.36F))
                .texOffs(80, 130).addBox(-0.5F, -8.1F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(85, 130).addBox(-0.5F, -4.5F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(90, 130).addBox(-0.5F, -0.9F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(95, 130).addBox(-0.5F, 2.7F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(100, 130).addBox(-0.5F, 5.9F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F)),
                PartPose.offsetAndRotation(-1.72F, 0F, 0F, 0F, 0.2967F, 0F));
        PartDefinition p_shield_l = p_shield_c.addOrReplaceChild("shield_l", CubeListBuilder.create()
                .texOffs(20, 0).addBox(-0.125F, -9.775F, -0.7F, 2F, 18F, 1F, new CubeDeformation(-0.125F, -0.425F, -0.28F))
                .texOffs(7, 127).addBox(-0.125F, -10F, -0.72F, 2F, 1F, 1F, new CubeDeformation(-0.085F, -0.23F, -0.16F))
                .texOffs(14, 127).addBox(-0.125F, 7.45F, -0.72F, 2F, 1F, 1F, new CubeDeformation(-0.085F, -0.23F, -0.16F))
                .texOffs(105, 130).addBox(0.4F, -10.65F, -0.72F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.22F))
                .texOffs(66, 0).addBox(-0.5F, -9.25F, -0.94F, 1F, 17F, 1F, new CubeDeformation(-0.33F, -0.35F, -0.36F))
                .texOffs(110, 130).addBox(-0.5F, -8.1F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(115, 130).addBox(-0.5F, -4.5F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(120, 130).addBox(-0.5F, -0.9F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(125, 130).addBox(-0.5F, 2.7F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(130, 130).addBox(-0.5F, 5.9F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F)),
                PartPose.offsetAndRotation(2.16F, 0F, 0F, 0F, -0.2618F, 0F));
        PartDefinition p_shield2_l = p_shield_l.addOrReplaceChild("shield2_l", CubeListBuilder.create()
                .texOffs(34, 0).addBox(-0.25F, -9.225F, -0.7F, 2F, 17F, 1F, new CubeDeformation(-0.25F, -0.425F, -0.28F))
                .texOffs(21, 127).addBox(-0.25F, -9.45F, -0.72F, 2F, 1F, 1F, new CubeDeformation(-0.21F, -0.23F, -0.12F))
                .texOffs(28, 127).addBox(-0.25F, 7F, -0.72F, 2F, 1F, 1F, new CubeDeformation(-0.21F, -0.23F, -0.12F))
                .texOffs(71, 0).addBox(1.09F, -9.225F, -0.72F, 1F, 17F, 1F, new CubeDeformation(-0.29F, 0.035F, -0.16F))
                .texOffs(76, 0).addBox(-0.5F, -9.25F, -0.94F, 1F, 17F, 1F, new CubeDeformation(-0.33F, -0.35F, -0.36F))
                .texOffs(135, 130).addBox(-0.5F, -8.1F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(140, 130).addBox(-0.5F, -4.5F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(145, 130).addBox(-0.5F, -0.9F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(150, 130).addBox(-0.5F, 2.7F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F))
                .texOffs(155, 130).addBox(-0.5F, 5.9F, -1.04F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.36F)),
                PartPose.offsetAndRotation(1.72F, 0F, 0F, 0F, -0.2967F, 0F));
        PartDefinition p_vambrace_l = p_forearm_l.addOrReplaceChild("vambrace_l", CubeListBuilder.create()
                .texOffs(129, 43).addBox(-2.5F, 0.55F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.3F, -0.35F, -0.3F))
                .texOffs(230, 53).addBox(-3F, 3.35F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.45F, -0.25F, -0.45F))
                .texOffs(63, 63).addBox(-2.5F, -1.55F, -2.3F, 5F, 3F, 5F, new CubeDeformation(-0.1F, -0.35F, -0.06F))
                .texOffs(112, 120).addBox(-1F, -1.05F, 2.45F, 2F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_r = p_shoulder_r.addOrReplaceChild("plate_shoulder_r", CubeListBuilder.create()
                .texOffs(109, 20).addBox(-3.7F, -3.15F, -3.5F, 6F, 3F, 7F, new CubeDeformation(-0.1F, -0.25F, -0.2F))
                .texOffs(35, 43).addBox(-3.95F, -0.8F, -3.5F, 5F, 2F, 7F, new CubeDeformation(-0.05F, 0F, -0.4F))
                .texOffs(84, 63).addBox(-3.7F, 0.85F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.1F, -0.05F, -0.2F))
                .texOffs(0, 53).addBox(1.4F, -5.25F, -3F, 1F, 3F, 6F, new CubeDeformation(0F, -0.25F, -0.3F))
                .texOffs(101, 107).addBox(-4.1F, -4.4F, -2.95F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.35F))
                .texOffs(110, 107).addBox(-4.1F, -4.4F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.35F))
                .texOffs(119, 107).addBox(-4.1F, -4.4F, 0.95F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.35F))
                .texOffs(128, 107).addBox(-2.05F, -4.4F, -3.75F, 2F, 2F, 2F, new CubeDeformation(-0.35F, -0.3F, -0.4F))
                .texOffs(137, 107).addBox(-2.05F, -4.4F, 1.75F, 2F, 2F, 2F, new CubeDeformation(-0.35F, -0.3F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shard_shoulder = p_shoulder_r.addOrReplaceChild("shard_shoulder", CubeListBuilder.create()
                .texOffs(235, 72).addBox(-3.45F, -2.45F, -2.8F, 5F, 2F, 4F, new CubeDeformation(-0.15F, -0.05F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_l = p_shoulder_l.addOrReplaceChild("plate_shoulder_l", CubeListBuilder.create()
                .texOffs(60, 43).addBox(-2.05F, -1.75F, -3F, 6F, 3F, 6F, new CubeDeformation(-0.45F, -0.35F, -0.1F))
                .texOffs(105, 63).addBox(-0.45F, 0.6F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.25F, 0F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plate_chest = p_chest.addOrReplaceChild("plate_chest", CubeListBuilder.create()
                .texOffs(114, 0).addBox(-5F, -7F, -3F, 10F, 7F, 6F, new CubeDeformation(0.12F))
                .texOffs(67, 72).addBox(-4F, -6.4F, -4F, 8F, 6F, 1F)
                .texOffs(241, 81).addBox(-3F, -6.05F, -4.6F, 6F, 5F, 1F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_gorget = p_chest.addOrReplaceChild("gorget", CubeListBuilder.create()
                .texOffs(178, 53).addBox(-3.5F, -8.6F, -3.1F, 7F, 2F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shard_chest = p_chest.addOrReplaceChild("shard_chest", CubeListBuilder.create()
                .texOffs(190, 20).addBox(-5.4F, -7.1F, -3F, 5F, 4F, 6F, new CubeDeformation(-0.3F, 0F, 0.1F))
                .texOffs(85, 43).addBox(0.2F, -2.7F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.12F, -0.22F, 0.08F))
                .texOffs(13, 72).addBox(-5F, -5.7F, -3F, 10F, 1F, 6F, new CubeDeformation(-0.3F, -0.1F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_pelt = p_chest.addOrReplaceChild("pelt", CubeListBuilder.create()
                .texOffs(68, 20).addBox(-6.5F, -2.05F, -2.5F, 13F, 3F, 7F, new CubeDeformation(-0.3F, -0.25F, -0.3F))
                .texOffs(212, 88).addBox(-5.5F, -2.6F, 0.2F, 11F, 1F, 4F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(206, 72).addBox(-5.5F, 0.05F, 1.9F, 11F, 3F, 3F, new CubeDeformation(-0.1F, -0.45F, -0.5F))
                .texOffs(138, 95).addBox(-6.45F, -1.65F, -4F, 5F, 3F, 2F, new CubeDeformation(-0.45F, -0.15F, 0F))
                .texOffs(234, 101).addBox(-5.75F, 0.85F, -4.6F, 3F, 2F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.3F))
                .texOffs(153, 95).addBox(1.45F, -1.65F, -4F, 5F, 3F, 2F, new CubeDeformation(-0.45F, -0.15F, 0F))
                .texOffs(245, 101).addBox(2.75F, 0.85F, -4.6F, 3F, 2F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.3F))
                .texOffs(0, 124).addBox(-3.5F, 2.2F, -5.2F, 7F, 1F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.21F))
                .texOffs(119, 120).addBox(-4.7F, 1.7F, -4.975F, 2F, 2F, 1F, new CubeDeformation(0F, 0F, -0.025F))
                .texOffs(160, 130).addBox(-4.2F, 2.2F, -5.525F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.275F))
                .texOffs(126, 120).addBox(2.7F, 1.7F, -4.975F, 2F, 2F, 1F, new CubeDeformation(0F, 0F, -0.025F))
                .texOffs(165, 130).addBox(3.2F, 2.2F, -5.525F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.275F)),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_wolf = p_pelt.addOrReplaceChild("wolf", CubeListBuilder.create()
                .texOffs(150, 43).addBox(-2.5F, -2.7F, -2.7F, 5F, 4F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.1F))
                .texOffs(0, 81).addBox(-3F, -1.3F, -1.2F, 6F, 3F, 3F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(0, 88).addBox(-1.5F, -1.35F, -6.1F, 3F, 2F, 4F, new CubeDeformation(-0.3F, -0.15F, -0.3F))
                .texOffs(35, 127).addBox(-1F, -1.65F, -6.3F, 2F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.1F))
                .texOffs(129, 101).addBox(-1.5F, 0.15F, -5.7F, 3F, 1F, 3F, new CubeDeformation(-0.45F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(6F, -2F, -0.6F, 0.1396F, -0.2793F, 0.1047F));
        PartDefinition p_wolf_ear_r = p_wolf.addOrReplaceChild("wolf_ear_r", CubeListBuilder.create()
                .texOffs(209, 107).addBox(-1F, -2.35F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.2F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(-1.35F, -2.1F, 0.7F, -0.2443F, 0F, -0.2443F));
        PartDefinition p_wolf_ear_l = p_wolf.addOrReplaceChild("wolf_ear_l", CubeListBuilder.create()
                .texOffs(216, 107).addBox(-1F, -2.35F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.2F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(1.35F, -2.1F, 0.7F, -0.2443F, 0F, 0.2443F));
        PartDefinition p_paw = p_pelt.addOrReplaceChild("paw", CubeListBuilder.create()
                .texOffs(124, 88).addBox(-1.5F, -0.2F, -1.2F, 3F, 4F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(0, 107).addBox(-1.5F, 2.8F, -1.3F, 3F, 2F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(154, 124).addBox(-1.5F, 4.25F, -1.4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.15F, -0.1F)),
                PartPose.offsetAndRotation(4.3F, 3F, -3.7F, -0.0524F, 0F, 0.1047F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(136, 20).addBox(-6F, -0.4F, -0.1F, 12F, 9F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(0F, -5.6F, 3.5F, 0.0873F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(163, 20).addBox(-6F, -0.3F, -0.1F, 12F, 9F, 1F, new CubeDeformation(0F, -0.3F, -0.12F))
                .texOffs(133, 120).addBox(1.17F, -2.39F, 0.335F, 2F, 2F, 1F, new CubeDeformation(-0.38F, -0.07F, -0.395F))
                .texOffs(78, 101).addBox(-1F, -2.77F, 0.335F, 2F, 4F, 1F, new CubeDeformation(-0.07F, -0.45F, -0.395F))
                .texOffs(53, 53).addBox(-2.36F, -2.6F, 0.335F, 1F, 8F, 1F, new CubeDeformation(-0.19F, -0.28F, -0.395F))
                .texOffs(221, 120).addBox(-2.98F, -2.39F, 0.335F, 1F, 2F, 1F, new CubeDeformation(-0.19F, -0.07F, -0.395F))
                .texOffs(197, 88).addBox(0.74F, -1.41F, 0.335F, 1F, 5F, 1F, new CubeDeformation(-0.19F, -0.33F, -0.395F))
                .texOffs(202, 88).addBox(-1.74F, -1.41F, 0.335F, 1F, 5F, 1F, new CubeDeformation(-0.19F, -0.33F, -0.395F))
                .texOffs(201, 72).addBox(1.36F, -0.67F, 0.335F, 1F, 6F, 1F, new CubeDeformation(-0.19F, -0.21F, -0.395F))
                .texOffs(226, 120).addBox(0.12F, 0.71F, 0.335F, 1F, 2F, 1F, new CubeDeformation(-0.19F, -0.07F, -0.395F))
                .texOffs(231, 120).addBox(-1.12F, 0.71F, 0.335F, 1F, 2F, 1F, new CubeDeformation(-0.19F, -0.07F, -0.395F))
                .texOffs(170, 130).addBox(-0.5F, 1.83F, 0.335F, 1F, 1F, 1F, new CubeDeformation(-0.19F, -0.19F, -0.395F))
                .texOffs(175, 130).addBox(1.98F, 4.31F, 0.335F, 1F, 1F, 1F, new CubeDeformation(-0.19F, -0.19F, -0.395F))
                .texOffs(180, 130).addBox(-2.98F, 4.31F, 0.335F, 1F, 1F, 1F, new CubeDeformation(-0.19F, -0.19F, -0.395F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(31, 95).addBox(-6.5F, 0F, -0.1F, 13F, 4F, 1F, new CubeDeformation(-0.2F, 0F, -0.1F))
                .texOffs(0, 95).addBox(-6.5F, 3.25F, -0.6F, 13F, 3F, 2F, new CubeDeformation(0F, -0.45F, -0.35F)),
                PartPose.offsetAndRotation(0F, 8.2F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_plate_belly = p_belly.addOrReplaceChild("plate_belly", CubeListBuilder.create()
                .texOffs(58, 53).addBox(-5F, -4.55F, -3F, 10F, 2F, 6F, new CubeDeformation(-0.3F, -0.15F, -0.15F))
                .texOffs(91, 53).addBox(-4.5F, -3.05F, -3F, 9F, 2F, 6F, new CubeDeformation(0F, -0.15F, -0.03F))
                .texOffs(0, 43).addBox(-5F, -1.55F, -3.5F, 10F, 2F, 7F, new CubeDeformation(-0.4F, -0.15F, -0.41F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(34, 20).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.08F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(72, 32).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.15F))
                .texOffs(213, 20).addBox(-2.5F, 0.75F, -2.575F, 5F, 5F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.375F))
                .texOffs(53, 81).addBox(-2.5F, -1.6F, -2.6F, 5F, 3F, 3F, new CubeDeformation(-0.3F, -0.1F, 0F))
                .texOffs(140, 120).addBox(-1F, -1.1F, -3.275F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.225F))
                .texOffs(135, 88).addBox(-2.775F, -1.7F, -1.75F, 1F, 3F, 3F, new CubeDeformation(-0.225F, -0.3F, -0.05F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(164, 63).addBox(-2F, -1.15F, -2.45F, 4F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, -0.35F))
                .texOffs(142, 101).addBox(-2F, -0.25F, -3.8F, 4F, 2F, 2F, new CubeDeformation(-0.15F, -0.21F, -0.1F))
                .texOffs(0, 116).addBox(-1.5F, 0.515F, -5.05F, 3F, 1F, 2F, new CubeDeformation(-0.05F, -0.035F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_cuisse_r = p_thigh_r.addOrReplaceChild("cuisse_r", CubeListBuilder.create()
                .texOffs(171, 43).addBox(-2.5F, 0.8F, -2.775F, 5F, 5F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.325F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(51, 20).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.08F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(89, 32).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.15F))
                .texOffs(234, 20).addBox(-2.5F, 0.75F, -2.575F, 5F, 5F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.375F))
                .texOffs(70, 81).addBox(-2.5F, -1.6F, -2.6F, 5F, 3F, 3F, new CubeDeformation(-0.3F, -0.1F, 0F))
                .texOffs(147, 120).addBox(-1F, -1.1F, -3.275F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.225F))
                .texOffs(144, 88).addBox(1.775F, -1.7F, -1.75F, 1F, 3F, 3F, new CubeDeformation(-0.225F, -0.3F, -0.05F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(183, 63).addBox(-2F, -1.15F, -2.45F, 4F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, -0.35F))
                .texOffs(155, 101).addBox(-2F, -0.25F, -3.8F, 4F, 2F, 2F, new CubeDeformation(-0.15F, -0.21F, -0.1F))
                .texOffs(11, 116).addBox(-1.5F, 0.515F, -5.05F, 3F, 1F, 2F, new CubeDeformation(-0.05F, -0.035F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_cuisse_l = p_thigh_l.addOrReplaceChild("cuisse_l", CubeListBuilder.create()
                .texOffs(190, 43).addBox(-2.5F, 0.8F, -2.775F, 5F, 5F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.325F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(120, 72).addBox(-3F, -0.3F, -0.5F, 6F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.15F))
                .texOffs(236, 120).addBox(-1.9F, 0.1F, -0.925F, 1F, 2F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.375F))
                .texOffs(154, 120).addBox(-1F, 0.5F, -0.925F, 2F, 2F, 1F, new CubeDeformation(-0.4F, 0F, -0.375F))
                .texOffs(207, 88).addBox(0.7F, 0.4F, -0.925F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.375F))
                .texOffs(241, 120).addBox(1.1F, 0.1F, -0.925F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.375F))
                .texOffs(243, 107).addBox(-1.3F, 1.2F, -0.925F, 1F, 3F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.375F))
                .texOffs(248, 107).addBox(0.3F, 1.2F, -0.925F, 1F, 3F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.375F))
                .texOffs(85, 101).addBox(-1.7F, 1.5F, -0.925F, 1F, 4F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.375F))
                .texOffs(246, 120).addBox(-0.9F, 2.1F, -0.925F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.375F))
                .texOffs(251, 120).addBox(-0.1F, 2.1F, -0.925F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.375F))
                .texOffs(185, 130).addBox(-0.5F, 3F, -0.925F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.375F))
                .texOffs(190, 130).addBox(-2.1F, 4.6F, -0.925F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.375F))
                .texOffs(195, 130).addBox(1.1F, 4.6F, -0.925F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.375F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create()
                .texOffs(87, 81).addBox(-3.5F, 0F, -0.5F, 7F, 5F, 1F, new CubeDeformation(-0.45F, 0F, -0.14F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(135, 72).addBox(-3F, -0.3F, -0.5F, 6F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.15F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create()
                .texOffs(104, 81).addBox(-3.5F, 0F, -0.5F, 7F, 5F, 1F, new CubeDeformation(-0.45F, 0F, -0.14F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(209, 43).addBox(-1F, -0.2F, -3F, 2F, 3F, 6F, new CubeDeformation(-0.45F, -0.2F, -0.2F))
                .texOffs(243, 63).addBox(-0.5F, 1.95F, -2.5F, 1F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(226, 43).addBox(-1F, -0.2F, -3F, 2F, 3F, 6F, new CubeDeformation(-0.45F, -0.2F, -0.2F))
                .texOffs(0, 72).addBox(-0.5F, 1.95F, -2.5F, 1F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
