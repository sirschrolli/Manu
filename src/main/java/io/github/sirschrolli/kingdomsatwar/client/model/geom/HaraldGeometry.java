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
                .texOffs(218, 62).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(0.1F))
                .texOffs(189, 41).addBox(-5F, -0.4F, -3.5F, 10F, 2F, 7F, new CubeDeformation(-0.25F, -0.2F, -0.4F))
                .texOffs(0, 52).addBox(-5F, 0.9F, -3.5F, 10F, 2F, 7F, new CubeDeformation(0F, -0.2F, -0.2F))
                .texOffs(35, 52).addBox(-5F, -1.75F, -3.5F, 10F, 2F, 7F, new CubeDeformation(-0.1F, -0.25F, -0.25F))
                .texOffs(121, 111).addBox(-2F, -2.2F, -4F, 4F, 3F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.1F))
                .texOffs(9, 121).addBox(-1F, -1.7F, -4.5F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(218, 0).addBox(-4F, -5.2F, -2.5F, 8F, 6F, 5F, new CubeDeformation(-0.05F, -0.45F, -0.05F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(171, 0).addBox(-4.5F, -7F, -2.5F, 9F, 7F, 5F, new CubeDeformation(0.05F))
                .texOffs(203, 98).addBox(-3F, -8F, -2F, 6F, 1F, 4F),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(0, 98).addBox(-1.5F, -1.8F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(74, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.5F))
                .texOffs(209, 111).addBox(-1F, -4.5F, -4.9F, 2F, 2F, 2F, new CubeDeformation(-0.3F, 0F, -0.5F))
                .texOffs(45, 116).addBox(-4.25F, -4.8F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.15F, 0F, -0.25F))
                .texOffs(228, 81).addBox(-4.25F, -3.7F, -3.6F, 2F, 4F, 3F, new CubeDeformation(-0.45F, -0.1F, -0.3F))
                .texOffs(171, 41).addBox(-4.25F, -6.6F, -1.3F, 1F, 7F, 3F, new CubeDeformation(-0.05F, 0F, -0.3F))
                .texOffs(200, 0).addBox(-4.375F, -7F, 0.6F, 1F, 9F, 3F, new CubeDeformation(-0.025F, -0.36F, -0.4F))
                .texOffs(52, 116).addBox(3.25F, -4.8F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.15F, 0F, -0.25F))
                .texOffs(239, 81).addBox(2.25F, -3.7F, -3.6F, 2F, 4F, 3F, new CubeDeformation(-0.45F, -0.1F, -0.3F))
                .texOffs(180, 41).addBox(3.25F, -6.6F, -1.3F, 1F, 7F, 3F, new CubeDeformation(-0.05F, 0F, -0.3F))
                .texOffs(209, 0).addBox(3.375F, -7F, 0.6F, 1F, 9F, 3F, new CubeDeformation(-0.025F, -0.36F, -0.4F))
                .texOffs(0, 29).addBox(-4F, -7.85F, 0.4F, 8F, 7F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.4F))
                .texOffs(189, 62).addBox(-3.5F, -8F, -3.3F, 7F, 1F, 7F, new CubeDeformation(-0.3F, -0.1F, -0.3F)),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_brow_r = p_head.addOrReplaceChild("brow_r", CubeListBuilder.create()
                .texOffs(77, 125).addBox(-1.5F, -0.575F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.15F, -0.075F, -0.075F)),
                PartPose.offsetAndRotation(-1.9F, -4.75F, -3.6F, 0F, 0F, 0.192F));
        PartDefinition p_moustache_r = p_head.addOrReplaceChild("moustache_r", CubeListBuilder.create()
                .texOffs(132, 111).addBox(-2.7F, -0.975F, -1.1F, 3F, 2F, 2F, new CubeDeformation(0F, -0.475F, -0.4F))
                .texOffs(142, 121).addBox(-3.3F, -0.575F, -0.6F, 1F, 2F, 1F, new CubeDeformation(0F, -0.325F, 0F)),
                PartPose.offsetAndRotation(-0.25F, -2.1F, -3.8F, 0F, 0F, -0.4189F));
        PartDefinition p_lock_r = p_head.addOrReplaceChild("lock_r", CubeListBuilder.create()
                .texOffs(73, 98).addBox(-0.5F, -0.45F, -1F, 1F, 4F, 2F, new CubeDeformation(0F, -0.15F, -0.3F))
                .texOffs(223, 116).addBox(-1F, 1.7F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(-3.7F, 0F, -0.4F, -0.1047F, 0F, 0.0698F));
        PartDefinition p_brow_l = p_head.addOrReplaceChild("brow_l", CubeListBuilder.create()
                .texOffs(86, 125).addBox(-1.5F, -0.575F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.15F, -0.075F, -0.075F)),
                PartPose.offsetAndRotation(1.9F, -4.75F, -3.6F, 0F, 0F, -0.192F));
        PartDefinition p_moustache_l = p_head.addOrReplaceChild("moustache_l", CubeListBuilder.create()
                .texOffs(143, 111).addBox(-0.3F, -0.975F, -1.1F, 3F, 2F, 2F, new CubeDeformation(0F, -0.475F, -0.4F))
                .texOffs(147, 121).addBox(2.3F, -0.575F, -0.6F, 1F, 2F, 1F, new CubeDeformation(0F, -0.325F, 0F)),
                PartPose.offsetAndRotation(0.25F, -2.1F, -3.8F, 0F, 0F, 0.4189F));
        PartDefinition p_lock_l = p_head.addOrReplaceChild("lock_l", CubeListBuilder.create()
                .texOffs(80, 98).addBox(-0.5F, -0.45F, -1F, 1F, 4F, 2F, new CubeDeformation(0F, -0.15F, -0.3F))
                .texOffs(232, 116).addBox(-1F, 1.7F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(3.7F, 0F, -0.4F, -0.1047F, 0F, -0.0698F));
        PartDefinition p_hair1 = p_head.addOrReplaceChild("hair1", CubeListBuilder.create()
                .texOffs(83, 81).addBox(-4F, -0.2F, -0.75F, 8F, 5F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.05F))
                .texOffs(241, 72).addBox(-2.3F, -0.5F, 0F, 5F, 6F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(0F, -1.6F, 3F, 0.0873F, 0F, 0F));
        PartDefinition p_hair2 = p_hair1.addOrReplaceChild("hair2", CubeListBuilder.create()
                .texOffs(56, 105).addBox(-3.85F, -0.2F, -0.9F, 3F, 3F, 2F, new CubeDeformation(-0.45F, -0.16F, -0.3F))
                .texOffs(0, 90).addBox(-1.6F, -0.4F, -0.75F, 3F, 5F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.25F))
                .texOffs(13, 98).addBox(0.65F, -0.4F, -0.95F, 3F, 4F, 2F, new CubeDeformation(-0.35F, -0.36F, -0.35F)),
                PartPose.offsetAndRotation(0F, 4.4F, 0.2F, 0.0349F, 0F, 0F));
        PartDefinition p_beard1 = p_head.addOrReplaceChild("beard1", CubeListBuilder.create()
                .texOffs(224, 98).addBox(-3.5F, -0.55F, -1F, 7F, 3F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(30, 105).addBox(-2.5F, -0.4F, -1.5F, 5F, 4F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.1F))
                .texOffs(218, 111).addBox(-2.6F, 1.8F, -1.15F, 2F, 2F, 2F, new CubeDeformation(0F, -0.1F, -0.15F))
                .texOffs(227, 111).addBox(0.5F, 1.65F, -1.15F, 2F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.15F)),
                PartPose.offsetAndRotation(0F, -1.5F, -3.3F, -0.0873F, 0F, 0F));
        PartDefinition p_beard2 = p_beard1.addOrReplaceChild("beard2", CubeListBuilder.create()
                .texOffs(30, 111).addBox(-2F, -0.05F, -1.125F, 4F, 2F, 2F, new CubeDeformation(-0.3F, -0.05F, -0.175F)),
                PartPose.offsetAndRotation(0F, 3F, -0.3F, 0.0524F, 0F, 0F));
        PartDefinition p_braid = p_beard2.addOrReplaceChild("braid", CubeListBuilder.create()
                .texOffs(241, 116).addBox(-1F, -0.1F, -1.1F, 2F, 1F, 2F, new CubeDeformation(-0.05F, -0.1F, -0.3F))
                .texOffs(236, 111).addBox(-1F, 0.65F, -1.075F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.05F, -0.425F))
                .texOffs(0, 121).addBox(-1F, 2.3F, -1.075F, 2F, 1F, 2F, new CubeDeformation(-0.35F, -0.2F, -0.475F))
                .texOffs(167, 125).addBox(-0.5F, 2.95F, -0.575F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.125F)),
                PartPose.offsetAndRotation(0F, 1.8F, -0.2F, 0.0349F, 0F, 0F));
        PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(152, 116).addBox(-4F, -1.4F, -4.2F, 8F, 2F, 1F, new CubeDeformation(-0.2F, -0.16F, -0.1F))
                .texOffs(171, 116).addBox(-4F, -1.4F, 3.3F, 8F, 2F, 1F, new CubeDeformation(-0.2F, -0.16F, -0.1F))
                .texOffs(65, 41).addBox(-4.25F, -1.4F, -3.95F, 1F, 2F, 8F, new CubeDeformation(-0.1F, -0.2F, -0.05F))
                .texOffs(84, 41).addBox(3.25F, -1.4F, -3.95F, 1F, 2F, 8F, new CubeDeformation(-0.1F, -0.2F, -0.05F))
                .texOffs(16, 121).addBox(-4.35F, -2.75F, -4.2F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(23, 121).addBox(2.35F, -2.75F, -4.2F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(30, 121).addBox(-4.35F, -2.75F, 3.3F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(37, 121).addBox(-2.15F, -2.75F, 3.3F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(44, 121).addBox(0.15F, -2.75F, 3.3F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(51, 121).addBox(2.35F, -2.75F, 3.3F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.15F))
                .texOffs(59, 116).addBox(-4.25F, -2.75F, -2.3F, 1F, 2F, 2F, new CubeDeformation(-0.15F, -0.35F, -0.4F))
                .texOffs(66, 116).addBox(3.25F, -2.75F, -2.3F, 1F, 2F, 2F, new CubeDeformation(-0.15F, -0.35F, -0.4F))
                .texOffs(73, 116).addBox(-4.25F, -2.75F, 0.2F, 1F, 2F, 2F, new CubeDeformation(-0.15F, -0.35F, -0.4F))
                .texOffs(80, 116).addBox(3.25F, -2.75F, 0.2F, 1F, 2F, 2F, new CubeDeformation(-0.15F, -0.35F, -0.4F))
                .texOffs(24, 98).addBox(-1.5F, -3.25F, -4.95F, 3F, 4F, 2F, new CubeDeformation(-0.35F, -0.15F, -0.45F))
                .texOffs(190, 116).addBox(-1.5F, -3.8F, -4.95F, 3F, 1F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.3F))
                .texOffs(58, 121).addBox(-1.6F, -4.55F, -4.95F, 1F, 1F, 2F, new CubeDeformation(-0.18F, -0.05F, -0.35F))
                .texOffs(65, 121).addBox(-0.5F, -4.55F, -4.95F, 1F, 1F, 2F, new CubeDeformation(-0.18F, -0.05F, -0.35F))
                .texOffs(72, 121).addBox(0.6F, -4.55F, -4.95F, 1F, 1F, 2F, new CubeDeformation(-0.18F, -0.05F, -0.35F))
                .texOffs(152, 121).addBox(-0.5F, -2.45F, -5.125F, 1F, 2F, 1F, new CubeDeformation(0F, -0.25F, -0.275F)),
                PartPose.offset(0F, -6.6F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(46, 29).addBox(-2F, -1.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.02F))
                .texOffs(77, 72).addBox(-2.5F, 2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.25F, -0.4F, -0.25F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(103, 41).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.12F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(123, 81).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.2F))
                .texOffs(98, 90).addBox(-2F, -0.05F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.21F, -0.05F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_hammer = p_weapon_r.addOrReplaceChild("hammer", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1F, -16.75F, -1F, 2F, 26F, 2F, new CubeDeformation(-0.3F, -0.25F, -0.3F))
                .texOffs(106, 62).addBox(-1F, -3.5F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(46, 98).addBox(-1F, 4.7F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(43, 111).addBox(-1.5F, -4.5F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.45F, -0.1F, -0.45F))
                .texOffs(56, 111).addBox(-1.5F, 3.3F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.45F, -0.1F, -0.45F))
                .texOffs(69, 111).addBox(-1.5F, 4.1F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.45F, -0.1F, -0.45F))
                .texOffs(43, 105).addBox(-1.5F, 8.4F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(41, 81).addBox(-1F, -15.4F, -1F, 2F, 6F, 2F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(107, 0).addBox(-3F, -21F, -4.6F, 6F, 6F, 9F, new CubeDeformation(-0.3F, 0F, 0F))
                .texOffs(25, 29).addBox(-3.5F, -22F, -7F, 7F, 8F, 3F, new CubeDeformation(-0.1F, -0.2F, -0.2F))
                .texOffs(0, 81).addBox(-3F, -21.5F, -7.6F, 6F, 7F, 1F, new CubeDeformation(-0.1F, -0.3F, 0F))
                .texOffs(0, 62).addBox(-3.5F, -21.5F, 3.1F, 7F, 7F, 2F, new CubeDeformation(-0.4F, 0F, -0.3F))
                .texOffs(157, 81).addBox(-2.5F, -20.5F, 4.65F, 5F, 5F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.05F))
                .texOffs(67, 105).addBox(-1.5F, -19.4F, 6.4F, 3F, 3F, 2F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(245, 111).addBox(-1F, -18.8F, 8.1F, 2F, 2F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(115, 90).addBox(-2F, -22.55F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.1F, -0.25F, -0.1F))
                .texOffs(157, 121).addBox(-1.75F, -23.7F, -1.75F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(162, 121).addBox(-1.75F, -23.7F, 0.75F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(167, 121).addBox(0.75F, -23.7F, -1.75F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(172, 121).addBox(0.75F, -23.7F, 0.75F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(177, 121).addBox(-3.275F, -20.89F, 0.77F, 1F, 2F, 1F, new CubeDeformation(-0.275F, -0.37F, -0.08F))
                .texOffs(111, 105).addBox(-3.275F, -20.97F, -1.2F, 1F, 3F, 2F, new CubeDeformation(-0.275F, -0.45F, -0.37F))
                .texOffs(11, 90).addBox(-3.275F, -21F, -1.96F, 1F, 6F, 1F, new CubeDeformation(-0.275F, -0.48F, -0.29F))
                .texOffs(182, 121).addBox(-3.275F, -20.89F, -2.38F, 1F, 2F, 1F, new CubeDeformation(-0.275F, -0.37F, -0.29F))
                .texOffs(122, 116).addBox(-3.275F, -19.71F, 0.14F, 1F, 3F, 1F, new CubeDeformation(-0.275F, -0.03F, -0.29F))
                .texOffs(127, 116).addBox(-3.275F, -19.71F, -1.54F, 1F, 3F, 1F, new CubeDeformation(-0.275F, -0.03F, -0.29F))
                .texOffs(172, 125).addBox(-3.175F, -19.55F, 0.98F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.29F, -0.29F))
                .texOffs(139, 105).addBox(-3.275F, -19.37F, 0.56F, 1F, 4F, 1F, new CubeDeformation(-0.275F, -0.11F, -0.29F))
                .texOffs(177, 125).addBox(-3.175F, -19.55F, -2.38F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.29F, -0.29F))
                .texOffs(187, 121).addBox(-3.275F, -18.79F, -0.28F, 1F, 2F, 1F, new CubeDeformation(-0.275F, -0.37F, -0.29F))
                .texOffs(182, 125).addBox(-3.175F, -18.5F, -0.7F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.08F, -0.29F))
                .texOffs(192, 121).addBox(-3.275F, -18.79F, -1.12F, 1F, 2F, 1F, new CubeDeformation(-0.275F, -0.37F, -0.29F))
                .texOffs(187, 125).addBox(-3.275F, -17.87F, -0.7F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.29F, -0.29F))
                .texOffs(87, 116).addBox(-3.175F, -17.32F, -1.2F, 1F, 2F, 2F, new CubeDeformation(-0.375F, -0.16F, -0.37F))
                .texOffs(197, 121).addBox(-3.175F, -17.11F, 0.14F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.37F, -0.29F))
                .texOffs(202, 121).addBox(-3.175F, -17.11F, -1.54F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.37F, -0.29F))
                .texOffs(192, 125).addBox(-3.275F, -16.19F, 0.98F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.29F, -0.29F))
                .texOffs(197, 125).addBox(-3.275F, -16.19F, -2.38F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.29F, -0.29F))
                .texOffs(207, 121).addBox(2.275F, -20.89F, -2.17F, 1F, 2F, 1F, new CubeDeformation(-0.275F, -0.37F, -0.08F))
                .texOffs(118, 105).addBox(2.275F, -20.97F, -1.2F, 1F, 3F, 2F, new CubeDeformation(-0.275F, -0.45F, -0.37F))
                .texOffs(16, 90).addBox(2.275F, -21F, 0.56F, 1F, 6F, 1F, new CubeDeformation(-0.275F, -0.48F, -0.29F))
                .texOffs(212, 121).addBox(2.275F, -20.89F, 0.98F, 1F, 2F, 1F, new CubeDeformation(-0.275F, -0.37F, -0.29F))
                .texOffs(132, 116).addBox(2.275F, -19.71F, -1.54F, 1F, 3F, 1F, new CubeDeformation(-0.275F, -0.03F, -0.29F))
                .texOffs(137, 116).addBox(2.275F, -19.71F, 0.14F, 1F, 3F, 1F, new CubeDeformation(-0.275F, -0.03F, -0.29F))
                .texOffs(202, 125).addBox(2.175F, -19.55F, -2.38F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.29F, -0.29F))
                .texOffs(144, 105).addBox(2.275F, -19.37F, -1.96F, 1F, 4F, 1F, new CubeDeformation(-0.275F, -0.11F, -0.29F))
                .texOffs(207, 125).addBox(2.175F, -19.55F, 0.98F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.29F, -0.29F))
                .texOffs(217, 121).addBox(2.275F, -18.79F, -1.12F, 1F, 2F, 1F, new CubeDeformation(-0.275F, -0.37F, -0.29F))
                .texOffs(212, 125).addBox(2.175F, -18.5F, -0.7F, 1F, 1F, 1F, new CubeDeformation(-0.375F, -0.08F, -0.29F))
                .texOffs(222, 121).addBox(2.275F, -18.79F, -0.28F, 1F, 2F, 1F, new CubeDeformation(-0.275F, -0.37F, -0.29F))
                .texOffs(217, 125).addBox(2.275F, -17.87F, -0.7F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.29F, -0.29F))
                .texOffs(94, 116).addBox(2.175F, -17.32F, -1.2F, 1F, 2F, 2F, new CubeDeformation(-0.375F, -0.16F, -0.37F))
                .texOffs(227, 121).addBox(2.175F, -17.11F, -1.54F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.37F, -0.29F))
                .texOffs(232, 121).addBox(2.175F, -17.11F, 0.14F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.37F, -0.29F))
                .texOffs(222, 125).addBox(2.275F, -16.19F, -2.38F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.29F, -0.29F))
                .texOffs(227, 125).addBox(2.275F, -16.19F, 0.98F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.29F, -0.29F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_vambrace_r = p_forearm_r.addOrReplaceChild("vambrace_r", CubeListBuilder.create()
                .texOffs(178, 52).addBox(-2.5F, 0.55F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.3F, -0.35F, -0.3F))
                .texOffs(27, 72).addBox(-3F, 3.35F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.45F, -0.25F, -0.45F))
                .texOffs(98, 72).addBox(-2.5F, -1.55F, -2.3F, 5F, 3F, 5F, new CubeDeformation(-0.1F, -0.35F, -0.06F))
                .texOffs(79, 121).addBox(-1F, -1.05F, 2.45F, 2F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(63, 29).addBox(-2F, -1.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.02F))
                .texOffs(119, 72).addBox(-2.5F, 2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.25F, -0.4F, -0.25F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(120, 41).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.12F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(140, 81).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.2F))
                .texOffs(132, 90).addBox(-2F, -0.05F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.21F, -0.05F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_shield = p_weapon_l.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(62, 125).addBox(-3F, -0.5F, -0.5F, 6F, 1F, 1F, new CubeDeformation(-0.4F, 0F, 0F))
                .texOffs(202, 81).addBox(-3F, -1F, -4.15F, 1F, 2F, 5F, new CubeDeformation(0F, -0.1F, -0.45F))
                .texOffs(215, 81).addBox(2F, -1F, -4.15F, 1F, 2F, 5F, new CubeDeformation(0F, -0.1F, -0.45F))
                .texOffs(9, 0).addBox(-4F, -11F, -5.1F, 8F, 21F, 2F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(179, 105).addBox(-4.5F, -12.2F, -5.15F, 9F, 2F, 2F, new CubeDeformation(-0.16F, -0.2F, -0.05F))
                .texOffs(202, 105).addBox(-4.5F, 9.2F, -5.15F, 9F, 2F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.05F))
                .texOffs(78, 105).addBox(-4.6F, -14.45F, -5.175F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.125F))
                .texOffs(89, 105).addBox(-1.5F, -14.45F, -5.175F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.125F))
                .texOffs(100, 105).addBox(1.6F, -14.45F, -5.175F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.125F))
                .texOffs(86, 121).addBox(-3.31F, -8.37F, -5.325F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.01F, -0.225F))
                .texOffs(125, 105).addBox(-1F, -8.71F, -5.325F, 2F, 4F, 1F, new CubeDeformation(-0.01F, -0.35F, -0.225F))
                .texOffs(115, 62).addBox(1.48F, -8.4F, -5.325F, 1F, 8F, 1F, new CubeDeformation(-0.17F, -0.04F, -0.225F))
                .texOffs(237, 121).addBox(2.14F, -8.37F, -5.325F, 1F, 2F, 1F, new CubeDeformation(-0.17F, -0.01F, -0.225F))
                .texOffs(87, 98).addBox(-1.82F, -7.23F, -5.325F, 1F, 5F, 1F, new CubeDeformation(-0.17F, -0.19F, -0.225F))
                .texOffs(92, 98).addBox(0.82F, -7.23F, -5.325F, 1F, 5F, 1F, new CubeDeformation(-0.17F, -0.19F, -0.225F))
                .texOffs(232, 125).addBox(-3.14F, -6.55F, -5.2F, 1F, 1F, 1F, new CubeDeformation(-0.17F, -0.17F, -0.35F))
                .texOffs(21, 90).addBox(-2.48F, -6.41F, -5.325F, 1F, 6F, 1F, new CubeDeformation(-0.17F, -0.03F, -0.225F))
                .texOffs(237, 125).addBox(2.14F, -6.55F, -5.2F, 1F, 1F, 1F, new CubeDeformation(-0.17F, -0.17F, -0.35F))
                .texOffs(242, 121).addBox(-1.16F, -5.07F, -5.325F, 1F, 2F, 1F, new CubeDeformation(-0.17F, -0.01F, -0.225F))
                .texOffs(247, 121).addBox(-0.5F, -5.4F, -5.2F, 1F, 2F, 1F, new CubeDeformation(-0.17F, -0.34F, -0.35F))
                .texOffs(252, 121).addBox(0.16F, -5.07F, -5.325F, 1F, 2F, 1F, new CubeDeformation(-0.17F, -0.01F, -0.225F))
                .texOffs(242, 125).addBox(-0.5F, -3.91F, -5.325F, 1F, 1F, 1F, new CubeDeformation(-0.17F, -0.17F, -0.225F))
                .texOffs(101, 116).addBox(-1F, -3.26F, -5.2F, 2F, 3F, 1F, new CubeDeformation(-0.01F, -0.18F, -0.35F))
                .texOffs(0, 125).addBox(-1.82F, -2.43F, -5.2F, 1F, 2F, 1F, new CubeDeformation(-0.17F, -0.01F, -0.35F))
                .texOffs(5, 125).addBox(0.82F, -2.43F, -5.2F, 1F, 2F, 1F, new CubeDeformation(-0.17F, -0.01F, -0.35F))
                .texOffs(247, 125).addBox(-3.14F, -1.27F, -5.325F, 1F, 1F, 1F, new CubeDeformation(-0.17F, -0.17F, -0.225F))
                .texOffs(252, 125).addBox(2.14F, -1.27F, -5.325F, 1F, 1F, 1F, new CubeDeformation(-0.17F, -0.17F, -0.225F))
                .texOffs(149, 105).addBox(-3.62F, 2.94F, -5.275F, 1F, 4F, 1F, new CubeDeformation(-0.24F, -0.18F, -0.275F))
                .texOffs(154, 105).addBox(-2.06F, 2.94F, -5.275F, 1F, 4F, 1F, new CubeDeformation(-0.24F, -0.18F, -0.275F))
                .texOffs(159, 105).addBox(-0.5F, 2.94F, -5.275F, 1F, 4F, 1F, new CubeDeformation(-0.24F, -0.18F, -0.275F))
                .texOffs(164, 105).addBox(1.06F, 2.94F, -5.275F, 1F, 4F, 1F, new CubeDeformation(-0.24F, -0.18F, -0.275F))
                .texOffs(169, 105).addBox(2.62F, 2.94F, -5.275F, 1F, 4F, 1F, new CubeDeformation(-0.24F, -0.18F, -0.275F))
                .texOffs(104, 125).addBox(-3.34F, 3.92F, -5.275F, 2F, 1F, 1F, new CubeDeformation(-0.48F, -0.24F, -0.275F))
                .texOffs(111, 125).addBox(-1.78F, 3.92F, -5.275F, 2F, 1F, 1F, new CubeDeformation(-0.48F, -0.24F, -0.275F))
                .texOffs(118, 125).addBox(-0.22F, 3.92F, -5.275F, 2F, 1F, 1F, new CubeDeformation(-0.48F, -0.24F, -0.275F))
                .texOffs(125, 125).addBox(1.34F, 3.92F, -5.275F, 2F, 1F, 1F, new CubeDeformation(-0.48F, -0.24F, -0.275F))
                .texOffs(132, 125).addBox(-3.34F, 5.48F, -5.275F, 2F, 1F, 1F, new CubeDeformation(-0.48F, -0.24F, -0.275F))
                .texOffs(139, 125).addBox(-1.78F, 5.48F, -5.275F, 2F, 1F, 1F, new CubeDeformation(-0.48F, -0.24F, -0.275F))
                .texOffs(146, 125).addBox(-0.22F, 5.48F, -5.275F, 2F, 1F, 1F, new CubeDeformation(-0.48F, -0.24F, -0.275F))
                .texOffs(153, 125).addBox(1.34F, 5.48F, -5.275F, 2F, 1F, 1F, new CubeDeformation(-0.48F, -0.24F, -0.275F))
                .texOffs(0, 129).addBox(-3.62F, 6.52F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.3F))
                .texOffs(5, 129).addBox(-2.06F, 6.52F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.3F))
                .texOffs(10, 129).addBox(-0.5F, 6.52F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.3F))
                .texOffs(15, 129).addBox(1.06F, 6.52F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.3F))
                .texOffs(20, 129).addBox(2.62F, 6.52F, -5.25F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.24F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shield_r = p_shield.addOrReplaceChild("shield_r", CubeListBuilder.create()
                .texOffs(30, 0).addBox(-3.85F, -11F, -0.95F, 4F, 21F, 2F, new CubeDeformation(-0.15F, -0.4F, -0.45F))
                .texOffs(225, 105).addBox(-4.5F, -11.85F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(240, 105).addBox(-4.5F, 8.75F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(56, 0).addBox(-4.75F, -10.6F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.15F))
                .texOffs(154, 111).addBox(-3.85F, -13.45F, -1F, 3F, 2F, 2F, new CubeDeformation(-0.35F, -0.05F, -0.2F)),
                PartPose.offsetAndRotation(-3.9F, 0F, -4.2F, 0F, 0.4189F, 0F));
        PartDefinition p_shield_l = p_shield.addOrReplaceChild("shield_l", CubeListBuilder.create()
                .texOffs(43, 0).addBox(-0.15F, -11F, -0.95F, 4F, 21F, 2F, new CubeDeformation(-0.15F, -0.4F, -0.45F))
                .texOffs(0, 111).addBox(-0.5F, -11.85F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(15, 111).addBox(-0.5F, 8.75F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(65, 0).addBox(2.75F, -10.6F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.15F))
                .texOffs(165, 111).addBox(0.85F, -13.45F, -1F, 3F, 2F, 2F, new CubeDeformation(-0.35F, -0.05F, -0.2F)),
                PartPose.offsetAndRotation(3.9F, 0F, -4.2F, 0F, -0.4189F, 0F));
        PartDefinition p_vambrace_l = p_forearm_l.addOrReplaceChild("vambrace_l", CubeListBuilder.create()
                .texOffs(199, 52).addBox(-2.5F, 0.55F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.3F, -0.35F, -0.3F))
                .texOffs(52, 72).addBox(-3F, 3.35F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.45F, -0.25F, -0.45F))
                .texOffs(140, 72).addBox(-2.5F, -1.55F, -2.3F, 5F, 3F, 5F, new CubeDeformation(-0.1F, -0.35F, -0.06F))
                .texOffs(93, 121).addBox(-1F, -1.05F, 2.45F, 2F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_r = p_shoulder_r.addOrReplaceChild("plate_shoulder_r", CubeListBuilder.create()
                .texOffs(155, 29).addBox(-3.7F, -3.15F, -3.5F, 6F, 3F, 7F, new CubeDeformation(-0.1F, -0.25F, -0.2F))
                .texOffs(105, 52).addBox(-3.95F, -0.8F, -3.5F, 5F, 2F, 7F, new CubeDeformation(-0.05F, 0F, -0.4F))
                .texOffs(161, 72).addBox(-3.7F, 0.85F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.1F, -0.05F, -0.2F))
                .texOffs(91, 62).addBox(1.4F, -5.25F, -3F, 1F, 3F, 6F, new CubeDeformation(0F, -0.25F, -0.3F))
                .texOffs(0, 116).addBox(-4.1F, -4.4F, -2.95F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.35F))
                .texOffs(9, 116).addBox(-4.1F, -4.4F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.35F))
                .texOffs(18, 116).addBox(-4.1F, -4.4F, 0.95F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.35F))
                .texOffs(27, 116).addBox(-2.05F, -4.4F, -3.75F, 2F, 2F, 2F, new CubeDeformation(-0.35F, -0.3F, -0.4F))
                .texOffs(36, 116).addBox(-2.05F, -4.4F, 1.75F, 2F, 2F, 2F, new CubeDeformation(-0.35F, -0.3F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shard_shoulder = p_shoulder_r.addOrReplaceChild("shard_shoulder", CubeListBuilder.create()
                .texOffs(60, 90).addBox(-3.45F, -2.45F, -2.8F, 5F, 2F, 4F, new CubeDeformation(-0.15F, -0.05F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_l = p_shoulder_l.addOrReplaceChild("plate_shoulder_l", CubeListBuilder.create()
                .texOffs(130, 52).addBox(-2.05F, -1.75F, -3F, 6F, 3F, 6F, new CubeDeformation(-0.45F, -0.35F, -0.1F))
                .texOffs(182, 72).addBox(-0.45F, 0.6F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.25F, 0F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plate_chest = p_chest.addOrReplaceChild("plate_chest", CubeListBuilder.create()
                .texOffs(138, 0).addBox(-5F, -7F, -3F, 10F, 7F, 6F, new CubeDeformation(0.12F))
                .texOffs(104, 81).addBox(-4F, -6.4F, -4F, 8F, 6F, 1F)
                .texOffs(217, 90).addBox(-3F, -6.05F, -4.6F, 6F, 5F, 1F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_gorget = p_chest.addOrReplaceChild("gorget", CubeListBuilder.create()
                .texOffs(0, 72).addBox(-3.5F, -8.6F, -3.1F, 7F, 2F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shard_chest = p_chest.addOrReplaceChild("shard_chest", CubeListBuilder.create()
                .texOffs(0, 41).addBox(-5.4F, -7.1F, -3F, 5F, 4F, 6F, new CubeDeformation(-0.3F, 0F, 0.1F))
                .texOffs(155, 52).addBox(0.2F, -2.7F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.12F, -0.22F, 0.08F))
                .texOffs(50, 81).addBox(-5F, -5.7F, -3F, 10F, 1F, 6F, new CubeDeformation(-0.3F, -0.1F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_pelt = p_chest.addOrReplaceChild("pelt", CubeListBuilder.create()
                .texOffs(114, 29).addBox(-6.5F, -2.05F, -2.5F, 13F, 3F, 7F, new CubeDeformation(-0.3F, -0.25F, -0.3F))
                .texOffs(112, 98).addBox(-5.5F, -2.6F, 0.2F, 11F, 1F, 4F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(31, 90).addBox(-5.5F, 0.05F, 1.9F, 11F, 3F, 3F, new CubeDeformation(-0.1F, -0.45F, -0.5F))
                .texOffs(0, 105).addBox(-6.45F, -1.65F, -4F, 5F, 3F, 2F, new CubeDeformation(-0.45F, -0.15F, 0F))
                .texOffs(176, 111).addBox(-5.75F, 0.85F, -4.6F, 3F, 2F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.3F))
                .texOffs(15, 105).addBox(1.45F, -1.65F, -4F, 5F, 3F, 2F, new CubeDeformation(-0.45F, -0.15F, 0F))
                .texOffs(187, 111).addBox(2.75F, 0.85F, -4.6F, 3F, 2F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.3F))
                .texOffs(45, 125).addBox(-3.5F, 2.2F, -5.2F, 7F, 1F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.21F))
                .texOffs(100, 121).addBox(-4.7F, 1.7F, -4.975F, 2F, 2F, 1F, new CubeDeformation(0F, 0F, -0.025F))
                .texOffs(25, 129).addBox(-4.2F, 2.2F, -5.525F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.275F))
                .texOffs(107, 121).addBox(2.7F, 1.7F, -4.975F, 2F, 2F, 1F, new CubeDeformation(0F, 0F, -0.025F))
                .texOffs(30, 129).addBox(3.2F, 2.2F, -5.525F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.275F)),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_wolf = p_pelt.addOrReplaceChild("wolf", CubeListBuilder.create()
                .texOffs(220, 52).addBox(-2.5F, -2.7F, -2.7F, 5F, 4F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.1F))
                .texOffs(79, 90).addBox(-3F, -1.3F, -1.2F, 6F, 3F, 3F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(232, 90).addBox(-1.5F, -1.35F, -6.1F, 3F, 2F, 4F, new CubeDeformation(-0.3F, -0.15F, -0.3F))
                .texOffs(160, 125).addBox(-1F, -1.65F, -6.3F, 2F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.1F))
                .texOffs(82, 111).addBox(-1.5F, 0.15F, -5.7F, 3F, 1F, 3F, new CubeDeformation(-0.45F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(6F, -2F, -0.6F, 0.1396F, -0.2793F, 0.1047F));
        PartDefinition p_wolf_ear_r = p_wolf.addOrReplaceChild("wolf_ear_r", CubeListBuilder.create()
                .texOffs(108, 116).addBox(-1F, -2.35F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.2F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(-1.35F, -2.1F, 0.7F, -0.2443F, 0F, -0.2443F));
        PartDefinition p_wolf_ear_l = p_wolf.addOrReplaceChild("wolf_ear_l", CubeListBuilder.create()
                .texOffs(115, 116).addBox(-1F, -2.35F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.2F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(1.35F, -2.1F, 0.7F, -0.2443F, 0F, 0.2443F));
        PartDefinition p_paw = p_pelt.addOrReplaceChild("paw", CubeListBuilder.create()
                .texOffs(35, 98).addBox(-1.5F, -0.2F, -1.2F, 3F, 4F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(198, 111).addBox(-1.5F, 2.8F, -1.3F, 3F, 2F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(95, 125).addBox(-1.5F, 4.25F, -1.4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.15F, -0.1F)),
                PartPose.offsetAndRotation(4.3F, 3F, -3.7F, -0.0524F, 0F, 0.1047F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(182, 29).addBox(-6F, -0.4F, -0.1F, 12F, 9F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(0F, -5.6F, 3.5F, 0.0873F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(209, 29).addBox(-6F, -0.3F, -0.1F, 12F, 9F, 1F, new CubeDeformation(0F, -0.3F, -0.12F))
                .texOffs(114, 121).addBox(1.17F, -2.39F, 0.335F, 2F, 2F, 1F, new CubeDeformation(-0.38F, -0.07F, -0.395F))
                .texOffs(132, 105).addBox(-1F, -2.77F, 0.335F, 2F, 4F, 1F, new CubeDeformation(-0.07F, -0.45F, -0.395F))
                .texOffs(120, 62).addBox(-2.36F, -2.6F, 0.335F, 1F, 8F, 1F, new CubeDeformation(-0.19F, -0.28F, -0.395F))
                .texOffs(10, 125).addBox(-2.98F, -2.39F, 0.335F, 1F, 2F, 1F, new CubeDeformation(-0.19F, -0.07F, -0.395F))
                .texOffs(97, 98).addBox(0.74F, -1.41F, 0.335F, 1F, 5F, 1F, new CubeDeformation(-0.19F, -0.33F, -0.395F))
                .texOffs(102, 98).addBox(-1.74F, -1.41F, 0.335F, 1F, 5F, 1F, new CubeDeformation(-0.19F, -0.33F, -0.395F))
                .texOffs(26, 90).addBox(1.36F, -0.67F, 0.335F, 1F, 6F, 1F, new CubeDeformation(-0.19F, -0.21F, -0.395F))
                .texOffs(15, 125).addBox(0.12F, 0.71F, 0.335F, 1F, 2F, 1F, new CubeDeformation(-0.19F, -0.07F, -0.395F))
                .texOffs(20, 125).addBox(-1.12F, 0.71F, 0.335F, 1F, 2F, 1F, new CubeDeformation(-0.19F, -0.07F, -0.395F))
                .texOffs(35, 129).addBox(-0.5F, 1.83F, 0.335F, 1F, 1F, 1F, new CubeDeformation(-0.19F, -0.19F, -0.395F))
                .texOffs(40, 129).addBox(1.98F, 4.31F, 0.335F, 1F, 1F, 1F, new CubeDeformation(-0.19F, -0.19F, -0.395F))
                .texOffs(45, 129).addBox(-2.98F, 4.31F, 0.335F, 1F, 1F, 1F, new CubeDeformation(-0.19F, -0.19F, -0.395F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(174, 98).addBox(-6.5F, 0F, -0.1F, 13F, 4F, 1F, new CubeDeformation(-0.2F, 0F, -0.1F))
                .texOffs(143, 98).addBox(-6.5F, 3.25F, -0.6F, 13F, 3F, 2F, new CubeDeformation(0F, -0.45F, -0.35F)),
                PartPose.offsetAndRotation(0F, 8.2F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_plate_belly = p_belly.addOrReplaceChild("plate_belly", CubeListBuilder.create()
                .texOffs(125, 62).addBox(-5F, -4.55F, -3F, 10F, 2F, 6F, new CubeDeformation(-0.3F, -0.15F, -0.15F))
                .texOffs(158, 62).addBox(-4.5F, -3.05F, -3F, 9F, 2F, 6F, new CubeDeformation(0F, -0.15F, -0.03F))
                .texOffs(70, 52).addBox(-5F, -1.55F, -3.5F, 10F, 2F, 7F, new CubeDeformation(-0.4F, -0.15F, -0.41F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(80, 29).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.08F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(137, 41).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.15F))
                .texOffs(23, 41).addBox(-2.5F, 0.75F, -2.575F, 5F, 5F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.375F))
                .texOffs(149, 90).addBox(-2.5F, -1.6F, -2.6F, 5F, 3F, 3F, new CubeDeformation(-0.3F, -0.1F, 0F))
                .texOffs(121, 121).addBox(-1F, -1.1F, -3.275F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.225F))
                .texOffs(55, 98).addBox(-2.775F, -1.7F, -1.75F, 1F, 3F, 3F, new CubeDeformation(-0.225F, -0.3F, -0.05F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(203, 72).addBox(-2F, -1.15F, -2.45F, 4F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, -0.35F))
                .texOffs(95, 111).addBox(-2F, -0.25F, -3.8F, 4F, 2F, 2F, new CubeDeformation(-0.15F, -0.21F, -0.1F))
                .texOffs(201, 116).addBox(-1.5F, 0.515F, -5.05F, 3F, 1F, 2F, new CubeDeformation(-0.05F, -0.035F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_cuisse_r = p_thigh_r.addOrReplaceChild("cuisse_r", CubeListBuilder.create()
                .texOffs(19, 62).addBox(-2.5F, 0.8F, -2.775F, 5F, 5F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.325F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(97, 29).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.08F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(154, 41).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.15F))
                .texOffs(44, 41).addBox(-2.5F, 0.75F, -2.575F, 5F, 5F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.375F))
                .texOffs(166, 90).addBox(-2.5F, -1.6F, -2.6F, 5F, 3F, 3F, new CubeDeformation(-0.3F, -0.1F, 0F))
                .texOffs(128, 121).addBox(-1F, -1.1F, -3.275F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.225F))
                .texOffs(64, 98).addBox(1.775F, -1.7F, -1.75F, 1F, 3F, 3F, new CubeDeformation(-0.225F, -0.3F, -0.05F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(222, 72).addBox(-2F, -1.15F, -2.45F, 4F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, -0.35F))
                .texOffs(108, 111).addBox(-2F, -0.25F, -3.8F, 4F, 2F, 2F, new CubeDeformation(-0.15F, -0.21F, -0.1F))
                .texOffs(212, 116).addBox(-1.5F, 0.515F, -5.05F, 3F, 1F, 2F, new CubeDeformation(-0.05F, -0.035F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_cuisse_l = p_thigh_l.addOrReplaceChild("cuisse_l", CubeListBuilder.create()
                .texOffs(38, 62).addBox(-2.5F, 0.8F, -2.775F, 5F, 5F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.325F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(172, 81).addBox(-3F, -0.3F, -0.5F, 6F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.15F))
                .texOffs(25, 125).addBox(-1.9F, 0.1F, -0.925F, 1F, 2F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.375F))
                .texOffs(135, 121).addBox(-1F, 0.5F, -0.925F, 2F, 2F, 1F, new CubeDeformation(-0.4F, 0F, -0.375F))
                .texOffs(107, 98).addBox(0.7F, 0.4F, -0.925F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.375F))
                .texOffs(30, 125).addBox(1.1F, 0.1F, -0.925F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.375F))
                .texOffs(142, 116).addBox(-1.3F, 1.2F, -0.925F, 1F, 3F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.375F))
                .texOffs(147, 116).addBox(0.3F, 1.2F, -0.925F, 1F, 3F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.375F))
                .texOffs(174, 105).addBox(-1.7F, 1.5F, -0.925F, 1F, 4F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.375F))
                .texOffs(35, 125).addBox(-0.9F, 2.1F, -0.925F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.375F))
                .texOffs(40, 125).addBox(-0.1F, 2.1F, -0.925F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.375F))
                .texOffs(50, 129).addBox(-0.5F, 3F, -0.925F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.375F))
                .texOffs(55, 129).addBox(-2.1F, 4.6F, -0.925F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.375F))
                .texOffs(60, 129).addBox(1.1F, 4.6F, -0.925F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.375F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create()
                .texOffs(183, 90).addBox(-3.5F, 0F, -0.5F, 7F, 5F, 1F, new CubeDeformation(-0.45F, 0F, -0.14F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(187, 81).addBox(-3F, -0.3F, -0.5F, 6F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.15F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create()
                .texOffs(200, 90).addBox(-3.5F, 0F, -0.5F, 7F, 5F, 1F, new CubeDeformation(-0.45F, 0F, -0.14F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(57, 62).addBox(-1F, -0.2F, -3F, 2F, 3F, 6F, new CubeDeformation(-0.45F, -0.2F, -0.2F))
                .texOffs(15, 81).addBox(-0.5F, 1.95F, -2.5F, 1F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(74, 62).addBox(-1F, -0.2F, -3F, 2F, 3F, 6F, new CubeDeformation(-0.45F, -0.2F, -0.2F))
                .texOffs(28, 81).addBox(-0.5F, 1.95F, -2.5F, 1F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
