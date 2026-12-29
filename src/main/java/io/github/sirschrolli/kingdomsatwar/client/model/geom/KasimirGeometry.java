package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Fürsten Kasimir (2.0): das Gerüst der Herrscher, dazu vergoldeter Harnisch mit Sonnengesicht, Puffärmel, halber Umhang, Strahlenkrone (crown, halo) und die Doppelklinge (blade_a, blade_b; in der zweiten Phase blade_c links).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class KasimirGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private KasimirGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(29, 39).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.2F, 0F, -0.15F))
                .texOffs(223, 17).addBox(-4.5F, -2.15F, -3F, 9F, 3F, 6F, new CubeDeformation(-0.35F, -0.45F, -0.2F))
                .texOffs(209, 29).addBox(-4F, -0.6F, -3F, 8F, 2F, 6F, new CubeDeformation(0F, -0.4F, -0.05F))
                .texOffs(145, 77).addBox(-1.5F, -1.4F, -3.65F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.15F))
                .texOffs(207, 83).addBox(-1F, -0.9F, -4.1F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(119, 0).addBox(-3.5F, -5.2F, -2.5F, 7F, 6F, 5F, new CubeDeformation(0F, -0.4F, -0.45F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-4.5F, -7F, -2.5F, 9F, 7F, 5F, new CubeDeformation(-0.38F, 0.02F, -0.28F))
                .texOffs(38, 65).addBox(-3.5F, -6.25F, -2.9F, 7F, 4F, 1F, new CubeDeformation(-0.1F, -0.35F, -0.2F))
                .texOffs(238, 57).addBox(-2.5F, -7.9F, -2F, 5F, 1F, 4F, new CubeDeformation(0F, -0.1F, -0.2F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(89, 57).addBox(-1.5F, -1.8F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.1F, -0.2F, -0.1F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.55F))
                .texOffs(214, 83).addBox(-1F, -4.45F, -4.325F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.05F, -0.075F))
                .texOffs(217, 77).addBox(-4.175F, -4.65F, -1.2F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.05F, -0.3F))
                .texOffs(93, 0).addBox(-4.075F, -7.45F, -2F, 1F, 7F, 5F, new CubeDeformation(-0.025F, -0.15F, 0F))
                .texOffs(187, 65).addBox(-4.15F, -7.5F, -3.8F, 2F, 3F, 2F, new CubeDeformation(-0.45F, -0.1F, 0F))
                .texOffs(224, 77).addBox(3.175F, -4.65F, -1.2F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.05F, -0.3F))
                .texOffs(106, 0).addBox(3.075F, -7.45F, -2F, 1F, 7F, 5F, new CubeDeformation(-0.025F, -0.15F, 0F))
                .texOffs(196, 65).addBox(2.15F, -7.5F, -3.8F, 2F, 3F, 2F, new CubeDeformation(-0.45F, -0.1F, 0F))
                .texOffs(98, 88).addBox(3.35F, -3F, -0.65F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.4F, -0.25F))
                .texOffs(190, 17).addBox(-4F, -8.05F, -4.15F, 8F, 1F, 8F, new CubeDeformation(-0.36F, -0.05F, -0.45F))
                .texOffs(63, 17).addBox(-4F, -8F, 2.35F, 8F, 8F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F)),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_brow_r = p_head.addOrReplaceChild("brow_r", CubeListBuilder.create()
                .texOffs(70, 92).addBox(-1.5F, -0.55F, -0.575F, 3F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.225F)),
                PartPose.offsetAndRotation(-1.9F, -4.8F, -3.5F, 0F, 0F, 0.1222F));
        PartDefinition p_moustache_r = p_head.addOrReplaceChild("moustache_r", CubeListBuilder.create()
                .texOffs(79, 92).addBox(-2.35F, -0.5F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.45F, -0.15F, -0.1F))
                .texOffs(152, 92).addBox(-2.55F, -1.025F, -0.625F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.075F, -0.175F)),
                PartPose.offsetAndRotation(-0.2F, -1.95F, -3.7F, 0F, 0F, -0.1396F));
        PartDefinition p_curl_r = p_head.addOrReplaceChild("curl_r", CubeListBuilder.create()
                .texOffs(244, 48).addBox(-1F, -0.6F, -2F, 2F, 3F, 4F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(-3.7F, -0.8F, 0.6F, 0.0698F, 0F, 0.0873F));
        PartDefinition p_brow_l = p_head.addOrReplaceChild("brow_l", CubeListBuilder.create()
                .texOffs(88, 92).addBox(-1.5F, -0.55F, -0.575F, 3F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.225F)),
                PartPose.offsetAndRotation(1.9F, -4.8F, -3.5F, 0F, 0F, -0.1222F));
        PartDefinition p_moustache_l = p_head.addOrReplaceChild("moustache_l", CubeListBuilder.create()
                .texOffs(97, 92).addBox(-0.65F, -0.5F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.45F, -0.15F, -0.1F))
                .texOffs(157, 92).addBox(1.55F, -1.025F, -0.625F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.075F, -0.175F)),
                PartPose.offsetAndRotation(0.2F, -1.95F, -3.7F, 0F, 0F, 0.1396F));
        PartDefinition p_curl_l = p_head.addOrReplaceChild("curl_l", CubeListBuilder.create()
                .texOffs(0, 57).addBox(-1F, -0.6F, -2F, 2F, 3F, 4F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(3.7F, -0.8F, 0.6F, 0.0698F, 0F, -0.0873F));
        PartDefinition p_quiff = p_head.addOrReplaceChild("quiff", CubeListBuilder.create()
                .texOffs(0, 65).addBox(-3.1F, -1.2F, -1.15F, 6F, 2F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(0F, -7.4F, -3.2F, 0.2443F, 0F, 0F));
        PartDefinition p_hair1 = p_head.addOrReplaceChild("hair1", CubeListBuilder.create()
                .texOffs(19, 65).addBox(-3.5F, -0.2F, -0.95F, 7F, 3F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.15F)),
                PartPose.offsetAndRotation(0F, -0.6F, 3.2F, 0.1047F, 0F, 0F));
        PartDefinition p_beard1 = p_head.addOrReplaceChild("beard1", CubeListBuilder.create()
                .texOffs(132, 77).addBox(-2F, -0.65F, -0.85F, 4F, 2F, 2F, new CubeDeformation(0F, -0.45F, -0.35F))
                .texOffs(154, 77).addBox(-1F, 0.25F, -0.975F, 2F, 2F, 2F, new CubeDeformation(0F, -0.35F, -0.425F)),
                PartPose.offsetAndRotation(0F, -0.9F, -3.3F, -0.0698F, 0F, 0F));
        PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(169, 83).addBox(-4F, -1.175F, -4.15F, 8F, 2F, 1F, new CubeDeformation(-0.25F, -0.335F, -0.15F))
                .texOffs(188, 83).addBox(-4F, -1.175F, 3.275F, 8F, 2F, 1F, new CubeDeformation(-0.25F, -0.335F, -0.025F))
                .texOffs(84, 17).addBox(-4.225F, -1.175F, -3.9F, 1F, 2F, 8F, new CubeDeformation(-0.025F, -0.375F, -0.1F))
                .texOffs(103, 17).addBox(3.225F, -1.175F, -3.9F, 1F, 2F, 8F, new CubeDeformation(-0.025F, -0.375F, -0.1F))
                .texOffs(231, 77).addBox(-1F, -1.85F, -4.425F, 2F, 3F, 1F, new CubeDeformation(0F, -0.35F, -0.075F))
                .texOffs(221, 83).addBox(-1F, -1.35F, -4.925F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.4F, -0.275F)),
                PartPose.offset(0F, -6.3F, 0F));
        PartDefinition p_halo = p_crown.addOrReplaceChild("halo", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 0.6F, -0.1222F, 0F, 0F));
        PartDefinition p_ray0 = p_halo.addOrReplaceChild("ray0", CubeListBuilder.create()
                .texOffs(171, 71).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(103, 88).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -1.4661F));
        PartDefinition p_ray1 = p_halo.addOrReplaceChild("ray1", CubeListBuilder.create()
                .texOffs(161, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(49, 83).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -1.1729F));
        PartDefinition p_ray2 = p_halo.addOrReplaceChild("ray2", CubeListBuilder.create()
                .texOffs(178, 71).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(108, 88).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.8796F));
        PartDefinition p_ray3 = p_halo.addOrReplaceChild("ray3", CubeListBuilder.create()
                .texOffs(168, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(54, 83).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.5864F));
        PartDefinition p_ray4 = p_halo.addOrReplaceChild("ray4", CubeListBuilder.create()
                .texOffs(185, 71).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(113, 88).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.2932F));
        PartDefinition p_ray5 = p_halo.addOrReplaceChild("ray5", CubeListBuilder.create()
                .texOffs(175, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(59, 83).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_ray6 = p_halo.addOrReplaceChild("ray6", CubeListBuilder.create()
                .texOffs(192, 71).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(118, 88).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.2932F));
        PartDefinition p_ray7 = p_halo.addOrReplaceChild("ray7", CubeListBuilder.create()
                .texOffs(182, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(64, 83).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.5864F));
        PartDefinition p_ray8 = p_halo.addOrReplaceChild("ray8", CubeListBuilder.create()
                .texOffs(199, 71).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(123, 88).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.8796F));
        PartDefinition p_ray9 = p_halo.addOrReplaceChild("ray9", CubeListBuilder.create()
                .texOffs(189, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(69, 83).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 1.1729F));
        PartDefinition p_ray10 = p_halo.addOrReplaceChild("ray10", CubeListBuilder.create()
                .texOffs(206, 71).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(128, 88).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 1.4661F));
        PartDefinition p_arc0 = p_halo.addOrReplaceChild("arc0", CubeListBuilder.create()
                .texOffs(228, 83).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -1.3032F));
        PartDefinition p_arc1 = p_halo.addOrReplaceChild("arc1", CubeListBuilder.create()
                .texOffs(235, 83).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.9774F));
        PartDefinition p_arc2 = p_halo.addOrReplaceChild("arc2", CubeListBuilder.create()
                .texOffs(242, 83).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.6516F));
        PartDefinition p_arc3 = p_halo.addOrReplaceChild("arc3", CubeListBuilder.create()
                .texOffs(249, 83).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.3258F));
        PartDefinition p_arc4 = p_halo.addOrReplaceChild("arc4", CubeListBuilder.create()
                .texOffs(0, 88).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arc5 = p_halo.addOrReplaceChild("arc5", CubeListBuilder.create()
                .texOffs(7, 88).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.3258F));
        PartDefinition p_arc6 = p_halo.addOrReplaceChild("arc6", CubeListBuilder.create()
                .texOffs(14, 88).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.6516F));
        PartDefinition p_arc7 = p_halo.addOrReplaceChild("arc7", CubeListBuilder.create()
                .texOffs(21, 88).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.9774F));
        PartDefinition p_arc8 = p_halo.addOrReplaceChild("arc8", CubeListBuilder.create()
                .texOffs(28, 88).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 1.3032F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(169, 0).addBox(-2F, -1.4F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.35F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(122, 17).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.4F))
                .texOffs(84, 48).addBox(-2F, 1F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.1F, 0.04F, -0.1F))
                .texOffs(204, 39).addBox(-2.5F, -1.55F, -2.3F, 5F, 3F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.36F))
                .texOffs(35, 88).addBox(-1F, -1.05F, 2.05F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.25F, -0.15F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(102, 57).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.1F))
                .texOffs(55, 57).addBox(-2F, -0.7F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.15F, -0.4F, -0.15F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_a = p_weapon_r.addOrReplaceChild("blade_a", CubeListBuilder.create()
                .texOffs(157, 48).addBox(-1F, -5.7F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.38F))
                .texOffs(163, 77).addBox(-1F, -6.8F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(118, 48).addBox(-1F, -9.8F, -2F, 2F, 4F, 4F, new CubeDeformation(-0.38F, -0.4F, -0.4F))
                .texOffs(238, 77).addBox(-1.225F, -8.8F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.275F, -0.4F, -0.4F))
                .texOffs(245, 77).addBox(0.225F, -8.8F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.275F, -0.4F, -0.4F))
                .texOffs(128, 57).addBox(-0.5F, -11.175F, -2F, 1F, 2F, 4F, new CubeDeformation(-0.2F, -0.025F, -0.45F))
                .texOffs(133, 88).addBox(-0.5F, -11.175F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(205, 65).addBox(-0.5F, -13.075F, -1.1693F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.005F))
                .texOffs(138, 88).addBox(-0.5F, -13.075F, -0.3016F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(214, 65).addBox(-0.5F, -14.975F, -1.7976F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.06F))
                .texOffs(143, 88).addBox(-0.5F, -14.975F, -0.6786F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(223, 65).addBox(-0.5F, -16.875F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.115F))
                .texOffs(148, 88).addBox(-0.5F, -16.875F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(232, 65).addBox(-0.5F, -18.775F, -1.2685F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.17F))
                .texOffs(153, 88).addBox(-0.5F, -18.775F, -0.3611F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(241, 65).addBox(-0.5F, -20.675F, -1.6984F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.225F))
                .texOffs(158, 88).addBox(-0.5F, -20.675F, -0.619F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(0, 71).addBox(-0.5F, -22.575F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.28F))
                .texOffs(163, 88).addBox(-0.5F, -22.575F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(9, 71).addBox(-0.5F, -24.475F, -1.3677F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.335F))
                .texOffs(168, 88).addBox(-0.5F, -24.475F, -0.4206F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(18, 71).addBox(-0.5F, -26.375F, -1.5992F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.39F))
                .texOffs(173, 88).addBox(-0.5F, -26.375F, -0.5595F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(0, 83).addBox(-0.5F, -28.05F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.24F, -0.25F, -0.3F))
                .texOffs(178, 88).addBox(-0.5F, -29.3F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.28F, -0.4F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_a_ray0a = p_blade_a.addOrReplaceChild("blade_a_ray0a", CubeListBuilder.create()
                .texOffs(74, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, -1.0123F, 0F, 0F));
        PartDefinition p_blade_a_ray0b = p_blade_a.addOrReplaceChild("blade_a_ray0b", CubeListBuilder.create()
                .texOffs(79, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, 1.0123F, 0F, 0F));
        PartDefinition p_blade_a_ray1a = p_blade_a.addOrReplaceChild("blade_a_ray1a", CubeListBuilder.create()
                .texOffs(14, 77).addBox(-0.5F, -5F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, -1.5708F, 0F, 0F));
        PartDefinition p_blade_a_ray1b = p_blade_a.addOrReplaceChild("blade_a_ray1b", CubeListBuilder.create()
                .texOffs(19, 77).addBox(-0.5F, -5F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_a_ray2a = p_blade_a.addOrReplaceChild("blade_a_ray2a", CubeListBuilder.create()
                .texOffs(84, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, -2.1293F, 0F, 0F));
        PartDefinition p_blade_a_ray2b = p_blade_a.addOrReplaceChild("blade_a_ray2b", CubeListBuilder.create()
                .texOffs(89, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, 2.1293F, 0F, 0F));
        PartDefinition p_blade_b = p_weapon_r.addOrReplaceChild("blade_b", CubeListBuilder.create()
                .texOffs(166, 48).addBox(-1F, -0.3F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.38F))
                .texOffs(172, 77).addBox(-1F, 4.8F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(131, 48).addBox(-1F, 5.8F, -2F, 2F, 4F, 4F, new CubeDeformation(-0.38F, -0.4F, -0.4F))
                .texOffs(7, 83).addBox(-1.225F, 6.8F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.275F, -0.4F, -0.4F))
                .texOffs(14, 83).addBox(0.225F, 6.8F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.275F, -0.4F, -0.4F))
                .texOffs(139, 57).addBox(-0.5F, 9.175F, -2F, 1F, 2F, 4F, new CubeDeformation(-0.2F, -0.025F, -0.45F))
                .texOffs(183, 88).addBox(-0.5F, 9.175F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(27, 71).addBox(-0.5F, 11.075F, -1.1693F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.005F))
                .texOffs(188, 88).addBox(-0.5F, 11.075F, -0.3016F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(36, 71).addBox(-0.5F, 12.975F, -1.7976F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.06F))
                .texOffs(193, 88).addBox(-0.5F, 12.975F, -0.6786F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(45, 71).addBox(-0.5F, 14.875F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.115F))
                .texOffs(198, 88).addBox(-0.5F, 14.875F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(54, 71).addBox(-0.5F, 16.775F, -1.2685F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.17F))
                .texOffs(203, 88).addBox(-0.5F, 16.775F, -0.3611F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(63, 71).addBox(-0.5F, 18.675F, -1.6984F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.225F))
                .texOffs(208, 88).addBox(-0.5F, 18.675F, -0.619F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(72, 71).addBox(-0.5F, 20.575F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.28F))
                .texOffs(213, 88).addBox(-0.5F, 20.575F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(81, 71).addBox(-0.5F, 22.475F, -1.3677F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.335F))
                .texOffs(218, 88).addBox(-0.5F, 22.475F, -0.4206F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(90, 71).addBox(-0.5F, 24.375F, -1.5992F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.39F))
                .texOffs(223, 88).addBox(-0.5F, 24.375F, -0.5595F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(21, 83).addBox(-0.5F, 26.05F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.24F, -0.25F, -0.3F))
                .texOffs(228, 88).addBox(-0.5F, 27.3F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.28F, -0.4F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_b_ray0a = p_blade_b.addOrReplaceChild("blade_b_ray0a", CubeListBuilder.create()
                .texOffs(94, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, 7.8F, 0F, 4.1539F, 0F, 0F));
        PartDefinition p_blade_b_ray0b = p_blade_b.addOrReplaceChild("blade_b_ray0b", CubeListBuilder.create()
                .texOffs(99, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, 7.8F, 0F, 2.1293F, 0F, 0F));
        PartDefinition p_blade_b_ray1a = p_blade_b.addOrReplaceChild("blade_b_ray1a", CubeListBuilder.create()
                .texOffs(24, 77).addBox(-0.5F, -5F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(0F, 7.8F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_blade_b_ray1b = p_blade_b.addOrReplaceChild("blade_b_ray1b", CubeListBuilder.create()
                .texOffs(29, 77).addBox(-0.5F, -5F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(0F, 7.8F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_b_ray2a = p_blade_b.addOrReplaceChild("blade_b_ray2a", CubeListBuilder.create()
                .texOffs(104, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, 7.8F, 0F, 5.2709F, 0F, 0F));
        PartDefinition p_blade_b_ray2b = p_blade_b.addOrReplaceChild("blade_b_ray2b", CubeListBuilder.create()
                .texOffs(109, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, 7.8F, 0F, 1.0123F, 0F, 0F));
        PartDefinition p_center = p_weapon_r.addOrReplaceChild("center", CubeListBuilder.create()
                .texOffs(181, 77).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.3F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_puff_r = p_arm_r.addOrReplaceChild("puff_r", CubeListBuilder.create()
                .texOffs(23, 29).addBox(-2.5F, -2.45F, -2.5F, 5F, 4F, 5F, new CubeDeformation(0F, -0.45F, 0F))
                .texOffs(83, 39).addBox(-3F, -1.4F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(55, 65).addBox(-2F, 0.9F, -2F, 4F, 1F, 4F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(225, 39).addBox(-2.5F, 1.35F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, -0.35F, -0.2F))
                .texOffs(72, 65).addBox(-2F, 3.75F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(186, 0).addBox(-2F, -1.4F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.35F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(139, 17).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.4F))
                .texOffs(101, 48).addBox(-2F, 1F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.1F, 0.04F, -0.1F))
                .texOffs(0, 48).addBox(-2.5F, -1.55F, -2.3F, 5F, 3F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.36F))
                .texOffs(42, 88).addBox(-1F, -1.05F, 2.05F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.25F, -0.15F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(115, 57).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.1F))
                .texOffs(72, 57).addBox(-2F, -0.7F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.15F, -0.4F, -0.15F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_c = p_weapon_l.addOrReplaceChild("blade_c", CubeListBuilder.create()
                .texOffs(175, 48).addBox(-1F, -5.7F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.38F))
                .texOffs(190, 77).addBox(-1F, -6.8F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(144, 48).addBox(-1F, -9.8F, -2F, 2F, 4F, 4F, new CubeDeformation(-0.38F, -0.4F, -0.4F))
                .texOffs(28, 83).addBox(-1.225F, -8.8F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.275F, -0.4F, -0.4F))
                .texOffs(35, 83).addBox(0.225F, -8.8F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.275F, -0.4F, -0.4F))
                .texOffs(150, 57).addBox(-0.5F, -11.175F, -2F, 1F, 2F, 4F, new CubeDeformation(-0.2F, -0.025F, -0.45F))
                .texOffs(233, 88).addBox(-0.5F, -11.175F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(99, 71).addBox(-0.5F, -13.075F, -1.1693F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.005F))
                .texOffs(238, 88).addBox(-0.5F, -13.075F, -0.3016F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(108, 71).addBox(-0.5F, -14.975F, -1.7976F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.06F))
                .texOffs(243, 88).addBox(-0.5F, -14.975F, -0.6786F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(117, 71).addBox(-0.5F, -16.875F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.115F))
                .texOffs(248, 88).addBox(-0.5F, -16.875F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(126, 71).addBox(-0.5F, -18.775F, -1.2685F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.17F))
                .texOffs(0, 92).addBox(-0.5F, -18.775F, -0.3611F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(135, 71).addBox(-0.5F, -20.675F, -1.6984F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.225F))
                .texOffs(5, 92).addBox(-0.5F, -20.675F, -0.619F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(144, 71).addBox(-0.5F, -22.575F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.28F))
                .texOffs(10, 92).addBox(-0.5F, -22.575F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(153, 71).addBox(-0.5F, -24.475F, -1.3677F, 1F, 2F, 3F, new CubeDeformation(-0.16F, -0.025F, -0.335F))
                .texOffs(15, 92).addBox(-0.5F, -24.475F, -0.4206F, 1F, 2F, 1F, new CubeDeformation(-0.04F, 0.015F, -0.1F))
                .texOffs(162, 71).addBox(-0.5F, -26.375F, -1.5992F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.025F, -0.39F))
                .texOffs(20, 92).addBox(-0.5F, -26.375F, -0.5595F, 1F, 2F, 1F, new CubeDeformation(-0.08F, 0.015F, -0.1F))
                .texOffs(42, 83).addBox(-0.5F, -28.05F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.24F, -0.25F, -0.3F))
                .texOffs(25, 92).addBox(-0.5F, -29.3F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.28F, -0.4F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_c_ray0a = p_blade_c.addOrReplaceChild("blade_c_ray0a", CubeListBuilder.create()
                .texOffs(114, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, -1.0123F, 0F, 0F));
        PartDefinition p_blade_c_ray0b = p_blade_c.addOrReplaceChild("blade_c_ray0b", CubeListBuilder.create()
                .texOffs(119, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, 1.0123F, 0F, 0F));
        PartDefinition p_blade_c_ray1a = p_blade_c.addOrReplaceChild("blade_c_ray1a", CubeListBuilder.create()
                .texOffs(34, 77).addBox(-0.5F, -5F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, -1.5708F, 0F, 0F));
        PartDefinition p_blade_c_ray1b = p_blade_c.addOrReplaceChild("blade_c_ray1b", CubeListBuilder.create()
                .texOffs(39, 77).addBox(-0.5F, -5F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_c_ray2a = p_blade_c.addOrReplaceChild("blade_c_ray2a", CubeListBuilder.create()
                .texOffs(124, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, -2.1293F, 0F, 0F));
        PartDefinition p_blade_c_ray2b = p_blade_c.addOrReplaceChild("blade_c_ray2b", CubeListBuilder.create()
                .texOffs(129, 83).addBox(-0.5F, -4.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.05F)),
                PartPose.offsetAndRotation(0F, -7.8F, 0F, 2.1293F, 0F, 0F));
        PartDefinition p_puff_l = p_arm_l.addOrReplaceChild("puff_l", CubeListBuilder.create()
                .texOffs(44, 29).addBox(-2.5F, -2.45F, -2.5F, 5F, 4F, 5F, new CubeDeformation(0F, -0.45F, 0F))
                .texOffs(108, 39).addBox(-3F, -1.4F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(89, 65).addBox(-2F, 0.9F, -2F, 4F, 1F, 4F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(21, 48).addBox(-2.5F, 1.35F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, -0.35F, -0.2F))
                .texOffs(106, 65).addBox(-2F, 3.75F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_r = p_shoulder_r.addOrReplaceChild("plate_shoulder_r", CubeListBuilder.create()
                .texOffs(158, 39).addBox(-3.1F, -2.85F, -3F, 5F, 2F, 6F, new CubeDeformation(-0.1F, -0.05F, 0F))
                .texOffs(181, 39).addBox(-3.75F, -1.4F, -3F, 5F, 2F, 6F, new CubeDeformation(-0.45F, -0.2F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sray0 = p_plate_shoulder_r.addOrReplaceChild("sray0", CubeListBuilder.create()
                .texOffs(134, 83).addBox(-0.5F, -3.5F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, -1.117F, 0F, -1.0123F));
        PartDefinition p_sray1 = p_plate_shoulder_r.addOrReplaceChild("sray1", CubeListBuilder.create()
                .texOffs(44, 77).addBox(-0.5F, -4.3F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, -0.5585F, 0F, -1.0123F));
        PartDefinition p_sray2 = p_plate_shoulder_r.addOrReplaceChild("sray2", CubeListBuilder.create()
                .texOffs(49, 77).addBox(-0.5F, -4.5F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, 0F, 0F, -1.0123F));
        PartDefinition p_sray3 = p_plate_shoulder_r.addOrReplaceChild("sray3", CubeListBuilder.create()
                .texOffs(54, 77).addBox(-0.5F, -4.3F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, 0.5585F, 0F, -1.0123F));
        PartDefinition p_sray4 = p_plate_shoulder_r.addOrReplaceChild("sray4", CubeListBuilder.create()
                .texOffs(139, 83).addBox(-0.5F, -3.5F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, 1.117F, 0F, -1.0123F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_l = p_shoulder_l.addOrReplaceChild("plate_shoulder_l", CubeListBuilder.create()
                .texOffs(144, 0).addBox(-2F, -3.25F, -3.25F, 5F, 4F, 7F, new CubeDeformation(0F, -0.35F, -0.35F))
                .texOffs(65, 29).addBox(-0.25F, -0.1F, -2.75F, 4F, 3F, 6F, new CubeDeformation(-0.45F, -0.3F, -0.05F))
                .texOffs(128, 29).addBox(0.7F, 1.9F, -2.65F, 3F, 3F, 6F, new CubeDeformation(-0.2F, -0.5F, -0.35F))
                .texOffs(0, 29).addBox(-2.6F, -3.6F, -3.35F, 4F, 2F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.21F))
                .texOffs(49, 88).addBox(-2.2F, -2.3F, -3.75F, 2F, 2F, 1F, new CubeDeformation(0F, 0F, -0.05F))
                .texOffs(162, 92).addBox(-1.7F, -1.8F, -4.3F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plate_chest = p_chest.addOrReplaceChild("plate_chest", CubeListBuilder.create()
                .texOffs(33, 0).addBox(-4.5F, -6.9F, -3F, 9F, 7F, 6F, new CubeDeformation(0.06F, 0.06F, -0.24F))
                .texOffs(191, 48).addBox(-4F, -6.4F, -3.6F, 8F, 6F, 1F, new CubeDeformation(-0.3F, -0.2F, 0F))
                .texOffs(144, 83).addBox(-0.5F, -6.65F, -4.235F, 1F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(167, 92).addBox(-3F, -6.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(172, 92).addBox(2F, -6.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(177, 92).addBox(-2.5F, -5.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(149, 83).addBox(-1F, -5.65F, -4.235F, 1F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(154, 83).addBox(0F, -5.65F, -4.235F, 1F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(182, 92).addBox(1.5F, -5.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(59, 77).addBox(-2F, -5.4F, -4.235F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(187, 92).addBox(-1.5F, -5.15F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(192, 92).addBox(0.75F, -5.15F, -4.235F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.215F))
                .texOffs(30, 92).addBox(-2.5F, -4.4F, -4.235F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(197, 92).addBox(-1.5F, -4.4F, -4.085F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.365F))
                .texOffs(202, 92).addBox(0.5F, -4.4F, -4.085F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.365F))
                .texOffs(35, 92).addBox(1.25F, -4.4F, -4.235F, 1F, 2F, 1F, new CubeDeformation(0F, -0.25F, -0.215F))
                .texOffs(207, 92).addBox(-3.25F, -3.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.215F))
                .texOffs(40, 92).addBox(-1.5F, -3.65F, -4.235F, 1F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(212, 92).addBox(-0.5F, -3.9F, -4.085F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.365F))
                .texOffs(45, 92).addBox(0.5F, -3.65F, -4.235F, 1F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(217, 92).addBox(2.25F, -3.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.215F))
                .texOffs(222, 92).addBox(-0.5F, -3.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(124, 92).addBox(-1F, -2.9F, -4.085F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.365F))
                .texOffs(227, 92).addBox(1F, -2.65F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(131, 92).addBox(-1F, -2.15F, -4.235F, 2F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(232, 92).addBox(-2.5F, -1.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(237, 92).addBox(1.5F, -1.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(242, 92).addBox(-3F, -1.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(247, 92).addBox(-0.5F, -1.15F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(252, 92).addBox(2F, -1.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(203, 0).addBox(-5.25F, -6.7F, -3F, 2F, 5F, 6F, new CubeDeformation(-0.45F, -0.1F, 0F))
                .texOffs(220, 0).addBox(3.25F, -6.7F, -3F, 2F, 5F, 6F, new CubeDeformation(-0.45F, -0.1F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_gorget = p_chest.addOrReplaceChild("gorget", CubeListBuilder.create()
                .texOffs(133, 39).addBox(-3F, -8.45F, -3.1F, 6F, 2F, 6F, new CubeDeformation(0F, -0.15F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(86, 29).addBox(-4F, 0F, -0.125F, 9F, 8F, 1F, new CubeDeformation(-0.4F, 0F, -0.125F)),
                PartPose.offsetAndRotation(1.6F, -6.2F, 2.9F, 0.1047F, 0.1396F, -0.0524F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(107, 29).addBox(-4.2F, -0.3F, -0.125F, 9F, 8F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.145F))
                .texOffs(64, 77).addBox(-0.2F, -2.76F, 0.295F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(0, 96).addBox(2.6F, -2.1F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(5, 96).addBox(-3F, -2.1F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(10, 96).addBox(2.04F, -1.54F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(69, 77).addBox(0.36F, -1.64F, 0.295F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(74, 77).addBox(-0.76F, -1.64F, 0.295F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(15, 96).addBox(-2.44F, -1.54F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(79, 77).addBox(1.48F, -0.8F, 0.295F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.04F, -0.395F))
                .texOffs(50, 92).addBox(0.92F, -1.2F, 0.295F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.395F))
                .texOffs(56, 88).addBox(-2.1F, -1.2F, 0.295F, 2F, 2F, 1F, new CubeDeformation(-0.44F, -0.44F, -0.395F))
                .texOffs(55, 92).addBox(2.04F, 0.2F, 0.295F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(63, 88).addBox(-2.66F, 0.2F, 0.295F, 2F, 2F, 1F, new CubeDeformation(-0.44F, -0.16F, -0.395F))
                .texOffs(138, 92).addBox(2.38F, 0.7F, 0.295F, 2F, 1F, 1F, new CubeDeformation(-0.44F, -0.22F, -0.395F))
                .texOffs(159, 83).addBox(0.92F, 0.54F, 0.295F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.38F, -0.395F))
                .texOffs(164, 83).addBox(-1.32F, 0.54F, 0.295F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.38F, -0.395F))
                .texOffs(145, 92).addBox(-3.78F, 0.7F, 0.295F, 2F, 1F, 1F, new CubeDeformation(-0.44F, -0.22F, -0.395F))
                .texOffs(20, 96).addBox(-0.2F, 1.26F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(60, 92).addBox(-1.88F, 1.6F, 0.295F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.395F))
                .texOffs(70, 88).addBox(-0.7F, 2.16F, 0.295F, 2F, 2F, 1F, new CubeDeformation(-0.16F, -0.44F, -0.395F))
                .texOffs(25, 96).addBox(2.04F, 2.94F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(30, 96).addBox(-2.44F, 2.94F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(35, 96).addBox(2.6F, 3.5F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(65, 92).addBox(-0.2F, 3.28F, 0.295F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.395F))
                .texOffs(40, 96).addBox(-3F, 3.5F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F)),
                PartPose.offset(0.4F, 7.8F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(109, 77).addBox(-4.75F, 0F, -0.125F, 10F, 3F, 1F, new CubeDeformation(-0.45F, 0F, -0.125F))
                .texOffs(84, 77).addBox(-4.75F, 2.45F, -0.625F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.425F)),
                PartPose.offset(0F, 7.2F, 0F));
        PartDefinition p_bandage = p_belly.addOrReplaceChild("bandage", CubeListBuilder.create()
                .texOffs(56, 39).addBox(-4F, -3.9F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.35F, -0.3F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plate_belly = p_belly.addOrReplaceChild("plate_belly", CubeListBuilder.create()
                .texOffs(147, 29).addBox(-4.5F, -4.7F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.45F))
                .texOffs(0, 39).addBox(-4F, -3.3F, -3F, 8F, 2F, 6F, new CubeDeformation(-0.05F, -0.2F, -0.37F))
                .texOffs(178, 29).addBox(-4.5F, -1.9F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.45F, -0.2F, -0.29F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(237, 0).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.1F))
                .texOffs(17, 17).addBox(-2.5F, -0.4F, -3F, 5F, 4F, 6F, new CubeDeformation(0F, 0F, -0.45F))
                .texOffs(13, 57).addBox(-2.5F, 3.35F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.15F, -0.4F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(156, 17).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.2F))
                .texOffs(42, 48).addBox(-2.5F, -2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(199, 77).addBox(-1.5F, -1.85F, -3.075F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.21F, -0.125F))
                .texOffs(45, 96).addBox(-0.5F, -0.8F, -3.55F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(210, 48).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.1F))
                .texOffs(157, 65).addBox(-2F, -0.15F, -4.3F, 4F, 2F, 3F, new CubeDeformation(-0.35F, -0.31F, -0.4F))
                .texOffs(106, 92).addBox(-1.5F, 0.54F, -4.7F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.06F, 0F))
                .texOffs(123, 65).addBox(-2F, -1F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.15F, -0.1F, 0F))
                .texOffs(77, 88).addBox(-0.5F, -0.9F, 1.5F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.16F, -0.4F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.1F))
                .texOffs(40, 17).addBox(-2.5F, -0.4F, -3F, 5F, 4F, 6F, new CubeDeformation(0F, 0F, -0.45F))
                .texOffs(34, 57).addBox(-2.5F, 3.35F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.15F, -0.4F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(173, 17).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.2F))
                .texOffs(63, 48).addBox(-2.5F, -2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(208, 77).addBox(-1.5F, -1.85F, -3.075F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.21F, -0.125F))
                .texOffs(50, 96).addBox(-0.5F, -0.8F, -3.55F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(227, 48).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.1F))
                .texOffs(172, 65).addBox(-2F, -0.15F, -4.3F, 4F, 2F, 3F, new CubeDeformation(-0.35F, -0.31F, -0.4F))
                .texOffs(115, 92).addBox(-1.5F, 0.54F, -4.7F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.06F, 0F))
                .texOffs(140, 65).addBox(-2F, -1F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.15F, -0.1F, 0F))
                .texOffs(84, 88).addBox(-0.5F, -0.9F, 1.5F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.16F, -0.4F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(213, 71).addBox(-3.7F, -0.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.18F))
                .texOffs(220, 71).addBox(-1.9F, -0.15F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.18F))
                .texOffs(227, 71).addBox(-0.1F, -0.15F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.18F))
                .texOffs(234, 71).addBox(1.7F, -0.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.18F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create(),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(241, 71).addBox(-3.7F, -0.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.18F))
                .texOffs(248, 71).addBox(-1.9F, -0.15F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.18F))
                .texOffs(0, 77).addBox(-0.1F, -0.15F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.18F))
                .texOffs(7, 77).addBox(1.7F, -0.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.18F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create(),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(196, 57).addBox(-0.5F, -0.4F, -2.85F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(203, 57).addBox(-0.5F, -0.4F, -1.05F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(210, 57).addBox(-0.5F, -0.4F, 0.75F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(217, 57).addBox(-0.5F, -0.4F, -2.85F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(224, 57).addBox(-0.5F, -0.4F, -1.05F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(231, 57).addBox(-0.5F, -0.4F, 0.75F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_sash_end = p_hips.addOrReplaceChild("sash_end", CubeListBuilder.create()
                .texOffs(184, 48).addBox(-1F, -0.4F, -0.5F, 2F, 7F, 1F, new CubeDeformation(0F, -0.4F, -0.15F))
                .texOffs(91, 88).addBox(-1F, 5.7F, -0.5F, 2F, 2F, 1F, new CubeDeformation(0.04F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(-3.6F, 0.2F, -2.4F, -0.0698F, 0F, 0.1396F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
