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
                .texOffs(58, 39).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.2F, 0F, -0.15F))
                .texOffs(0, 29).addBox(-4.5F, -2.15F, -3F, 9F, 3F, 6F, new CubeDeformation(-0.35F, -0.45F, -0.2F))
                .texOffs(0, 39).addBox(-4F, -0.6F, -3F, 8F, 2F, 6F, new CubeDeformation(0F, -0.4F, -0.05F))
                .texOffs(205, 71).addBox(-1.5F, -1.4F, -3.65F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.15F))
                .texOffs(144, 92).addBox(-1F, -0.9F, -4.1F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(119, 0).addBox(-3.5F, -5.2F, -2.5F, 7F, 6F, 5F, new CubeDeformation(0F, -0.4F, -0.45F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-4.5F, -7F, -2.5F, 9F, 7F, 5F, new CubeDeformation(-0.38F, 0.02F, -0.28F))
                .texOffs(19, 65).addBox(-3.5F, -6.25F, -2.9F, 7F, 4F, 1F, new CubeDeformation(-0.1F, -0.35F, -0.2F))
                .texOffs(212, 57).addBox(-2.5F, -7.9F, -2F, 5F, 1F, 4F, new CubeDeformation(0F, -0.1F, -0.2F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(86, 57).addBox(-1.5F, -1.8F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.1F, -0.2F, -0.1F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.55F))
                .texOffs(151, 92).addBox(-1F, -4.45F, -4.325F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.05F, -0.075F))
                .texOffs(225, 82).addBox(-4.175F, -4.65F, -1.2F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.05F, -0.3F))
                .texOffs(93, 0).addBox(-4.075F, -7.45F, -2F, 1F, 7F, 5F, new CubeDeformation(-0.025F, -0.15F, 0F))
                .texOffs(168, 65).addBox(-4.15F, -7.5F, -3.8F, 2F, 3F, 2F, new CubeDeformation(-0.45F, -0.1F, 0F))
                .texOffs(232, 82).addBox(3.175F, -4.65F, -1.2F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.05F, -0.3F))
                .texOffs(106, 0).addBox(3.075F, -7.45F, -2F, 1F, 7F, 5F, new CubeDeformation(-0.025F, -0.15F, 0F))
                .texOffs(177, 65).addBox(2.15F, -7.5F, -3.8F, 2F, 3F, 2F, new CubeDeformation(-0.45F, -0.1F, 0F))
                .texOffs(182, 104).addBox(3.35F, -3F, -0.65F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.4F, -0.25F))
                .texOffs(200, 17).addBox(-4F, -8.05F, -4.15F, 8F, 1F, 8F, new CubeDeformation(-0.36F, -0.05F, -0.45F))
                .texOffs(73, 17).addBox(-4F, -8F, 2.35F, 8F, 8F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F)),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_brow_r = p_head.addOrReplaceChild("brow_r", CubeListBuilder.create()
                .texOffs(60, 108).addBox(-1.5F, -0.55F, -0.575F, 3F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.225F)),
                PartPose.offsetAndRotation(-1.9F, -4.8F, -3.5F, 0F, 0F, 0.1222F));
        PartDefinition p_moustache_r = p_head.addOrReplaceChild("moustache_r", CubeListBuilder.create()
                .texOffs(69, 108).addBox(-2.35F, -0.5F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.45F, -0.15F, -0.1F))
                .texOffs(56, 112).addBox(-2.55F, -1.025F, -0.625F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.075F, -0.175F)),
                PartPose.offsetAndRotation(-0.2F, -1.95F, -3.7F, 0F, 0F, -0.1396F));
        PartDefinition p_curl_r = p_head.addOrReplaceChild("curl_r", CubeListBuilder.create()
                .texOffs(219, 48).addBox(-1F, -0.6F, -2F, 2F, 3F, 4F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(-3.7F, -0.8F, 0.6F, 0.0698F, 0F, 0.0873F));
        PartDefinition p_brow_l = p_head.addOrReplaceChild("brow_l", CubeListBuilder.create()
                .texOffs(78, 108).addBox(-1.5F, -0.55F, -0.575F, 3F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.225F)),
                PartPose.offsetAndRotation(1.9F, -4.8F, -3.5F, 0F, 0F, -0.1222F));
        PartDefinition p_moustache_l = p_head.addOrReplaceChild("moustache_l", CubeListBuilder.create()
                .texOffs(87, 108).addBox(-0.65F, -0.5F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.45F, -0.15F, -0.1F))
                .texOffs(61, 112).addBox(1.55F, -1.025F, -0.625F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.075F, -0.175F)),
                PartPose.offsetAndRotation(0.2F, -1.95F, -3.7F, 0F, 0F, 0.1396F));
        PartDefinition p_curl_l = p_head.addOrReplaceChild("curl_l", CubeListBuilder.create()
                .texOffs(232, 48).addBox(-1F, -0.6F, -2F, 2F, 3F, 4F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(3.7F, -0.8F, 0.6F, 0.0698F, 0F, -0.0873F));
        PartDefinition p_quiff = p_head.addOrReplaceChild("quiff", CubeListBuilder.create()
                .texOffs(231, 57).addBox(-3.1F, -1.2F, -1.15F, 6F, 2F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(0F, -7.4F, -3.2F, 0.2443F, 0F, 0F));
        PartDefinition p_hair1 = p_head.addOrReplaceChild("hair1", CubeListBuilder.create()
                .texOffs(0, 65).addBox(-3.5F, -0.2F, -0.95F, 7F, 3F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.15F)),
                PartPose.offsetAndRotation(0F, -0.6F, 3.2F, 0.1047F, 0F, 0F));
        PartDefinition p_beard1 = p_head.addOrReplaceChild("beard1", CubeListBuilder.create()
                .texOffs(126, 71).addBox(-2F, -0.65F, -0.85F, 4F, 2F, 2F, new CubeDeformation(0F, -0.45F, -0.35F))
                .texOffs(214, 71).addBox(-1F, 0.25F, -0.975F, 2F, 2F, 2F, new CubeDeformation(0F, -0.35F, -0.425F)),
                PartPose.offsetAndRotation(0F, -0.9F, -3.3F, -0.0698F, 0F, 0F));
        PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(50, 87).addBox(-4F, -1.175F, -4.15F, 8F, 2F, 1F, new CubeDeformation(-0.25F, -0.335F, -0.15F))
                .texOffs(69, 87).addBox(-4F, -1.175F, 3.275F, 8F, 2F, 1F, new CubeDeformation(-0.25F, -0.335F, -0.025F))
                .texOffs(94, 17).addBox(-4.225F, -1.175F, -3.9F, 1F, 2F, 8F, new CubeDeformation(-0.025F, -0.375F, -0.1F))
                .texOffs(113, 17).addBox(3.225F, -1.175F, -3.9F, 1F, 2F, 8F, new CubeDeformation(-0.025F, -0.375F, -0.1F))
                .texOffs(239, 82).addBox(-1F, -1.85F, -4.425F, 2F, 3F, 1F, new CubeDeformation(0F, -0.35F, -0.075F))
                .texOffs(158, 92).addBox(-1F, -1.35F, -4.925F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.4F, -0.275F)),
                PartPose.offset(0F, -6.3F, 0F));
        PartDefinition p_halo = p_crown.addOrReplaceChild("halo", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 0.6F, -0.1222F, 0F, 0F));
        PartDefinition p_ray0 = p_halo.addOrReplaceChild("ray0", CubeListBuilder.create()
                .texOffs(186, 65).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(187, 104).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -1.4661F));
        PartDefinition p_ray1 = p_halo.addOrReplaceChild("ray1", CubeListBuilder.create()
                .texOffs(125, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(246, 82).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -1.1729F));
        PartDefinition p_ray2 = p_halo.addOrReplaceChild("ray2", CubeListBuilder.create()
                .texOffs(193, 65).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(192, 104).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.8796F));
        PartDefinition p_ray3 = p_halo.addOrReplaceChild("ray3", CubeListBuilder.create()
                .texOffs(132, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(251, 82).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.5864F));
        PartDefinition p_ray4 = p_halo.addOrReplaceChild("ray4", CubeListBuilder.create()
                .texOffs(200, 65).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(197, 104).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.2932F));
        PartDefinition p_ray5 = p_halo.addOrReplaceChild("ray5", CubeListBuilder.create()
                .texOffs(139, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(0, 87).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_ray6 = p_halo.addOrReplaceChild("ray6", CubeListBuilder.create()
                .texOffs(207, 65).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(202, 104).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.2932F));
        PartDefinition p_ray7 = p_halo.addOrReplaceChild("ray7", CubeListBuilder.create()
                .texOffs(146, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(5, 87).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.5864F));
        PartDefinition p_ray8 = p_halo.addOrReplaceChild("ray8", CubeListBuilder.create()
                .texOffs(214, 65).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(207, 104).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.8796F));
        PartDefinition p_ray9 = p_halo.addOrReplaceChild("ray9", CubeListBuilder.create()
                .texOffs(153, 57).addBox(-1F, -6.585F, -0.5F, 2F, 5F, 1F, new CubeDeformation(-0.32F, -0.015F, -0.15F))
                .texOffs(10, 87).addBox(-0.5F, -9.1F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 1.1729F));
        PartDefinition p_ray10 = p_halo.addOrReplaceChild("ray10", CubeListBuilder.create()
                .texOffs(221, 65).addBox(-1F, -5.535F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.32F, -0.065F, -0.15F))
                .texOffs(212, 104).addBox(-0.5F, -7.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.1F, -0.22F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 1.4661F));
        PartDefinition p_arc0 = p_halo.addOrReplaceChild("arc0", CubeListBuilder.create()
                .texOffs(165, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -1.3032F));
        PartDefinition p_arc1 = p_halo.addOrReplaceChild("arc1", CubeListBuilder.create()
                .texOffs(172, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.9774F));
        PartDefinition p_arc2 = p_halo.addOrReplaceChild("arc2", CubeListBuilder.create()
                .texOffs(179, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.6516F));
        PartDefinition p_arc3 = p_halo.addOrReplaceChild("arc3", CubeListBuilder.create()
                .texOffs(186, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.3258F));
        PartDefinition p_arc4 = p_halo.addOrReplaceChild("arc4", CubeListBuilder.create()
                .texOffs(193, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arc5 = p_halo.addOrReplaceChild("arc5", CubeListBuilder.create()
                .texOffs(200, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.3258F));
        PartDefinition p_arc6 = p_halo.addOrReplaceChild("arc6", CubeListBuilder.create()
                .texOffs(207, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.6516F));
        PartDefinition p_arc7 = p_halo.addOrReplaceChild("arc7", CubeListBuilder.create()
                .texOffs(214, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.9774F));
        PartDefinition p_arc8 = p_halo.addOrReplaceChild("arc8", CubeListBuilder.create()
                .texOffs(221, 92).addBox(-1F, -4.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.35F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 1.3032F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(169, 0).addBox(-2F, -1.4F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.35F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(132, 17).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.4F))
                .texOffs(105, 48).addBox(-2F, 1F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.1F, 0.04F, -0.1F))
                .texOffs(233, 39).addBox(-2.5F, -1.55F, -2.3F, 5F, 3F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.36F))
                .texOffs(228, 92).addBox(-1F, -1.05F, 2.05F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.25F, -0.15F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(99, 57).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.1F))
                .texOffs(52, 57).addBox(-2F, -0.7F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.15F, -0.4F, -0.15F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_a = p_weapon_r.addOrReplaceChild("blade_a", CubeListBuilder.create()
                .texOffs(235, 92).addBox(-0.5F, -3.325F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.325F, -0.2055F))
                .texOffs(114, 108).addBox(-1F, -3.325F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.337F, -0.1709F))
                .texOffs(66, 112).addBox(-0.5F, -3.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.225F, -0.004F))
                .texOffs(242, 92).addBox(-0.5F, -6.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.18F, 0F, -0.18F))
                .texOffs(71, 112).addBox(-0.5F, -7.3F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.23F, -0.1F, -0.04F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_grip_a = p_blade_a.addOrReplaceChild("grip_a", CubeListBuilder.create()
                .texOffs(146, 48).addBox(-0.5F, -3.6F, -0.5F, 1F, 7F, 1F, new CubeDeformation(-0.1F, -0.16F, -0.1F))
                .texOffs(245, 48).addBox(-0.5F, -3.1F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.0322F, -0.2F, -0.0322F))
                .texOffs(249, 92).addBox(-0.5F, 2.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.3F, -0.2055F))
                .texOffs(121, 108).addBox(-1F, 2.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.312F, -0.1709F))
                .texOffs(0, 96).addBox(-0.5F, 3.1F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.1F, -0.0946F))
                .texOffs(128, 108).addBox(-1F, 3.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.112F, -0.125F))
                .texOffs(76, 112).addBox(-0.5F, 3.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.02F, -0.35F, -0.02F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_grip_a_o = p_grip_a.addOrReplaceChild("grip_a_o", CubeListBuilder.create()
                .texOffs(151, 48).addBox(-0.5F, -3.6F, -0.5F, 1F, 7F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.1F))
                .texOffs(250, 48).addBox(-0.5F, -3.1F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.0322F, -0.212F, -0.0322F))
                .texOffs(7, 96).addBox(-0.5F, 2.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.324F, -0.2055F))
                .texOffs(135, 108).addBox(-1F, 2.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.336F, -0.1709F))
                .texOffs(14, 96).addBox(-0.5F, 3.1F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.124F, -0.0946F))
                .texOffs(142, 108).addBox(-1F, 3.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.136F, -0.125F))
                .texOffs(81, 112).addBox(-0.5F, 3.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.02F, -0.362F, -0.02F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_grip_a_w79 = p_grip_a.addOrReplaceChild("grip_a_w79", CubeListBuilder.create()
                .texOffs(154, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -2.55F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_grip_a_w80 = p_grip_a.addOrReplaceChild("grip_a_w80", CubeListBuilder.create()
                .texOffs(163, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -1.85F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_grip_a_w81 = p_grip_a.addOrReplaceChild("grip_a_w81", CubeListBuilder.create()
                .texOffs(172, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -1.15F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_grip_a_w82 = p_grip_a.addOrReplaceChild("grip_a_w82", CubeListBuilder.create()
                .texOffs(181, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -0.45F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_grip_a_w83 = p_grip_a.addOrReplaceChild("grip_a_w83", CubeListBuilder.create()
                .texOffs(190, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 0.25F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_grip_a_w84 = p_grip_a.addOrReplaceChild("grip_a_w84", CubeListBuilder.create()
                .texOffs(199, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 0.95F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_grip_a_w85 = p_grip_a.addOrReplaceChild("grip_a_w85", CubeListBuilder.create()
                .texOffs(208, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 1.65F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_grip_a_w86 = p_grip_a.addOrReplaceChild("grip_a_w86", CubeListBuilder.create()
                .texOffs(217, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 2.35F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_blade_a_sun = p_blade_a.addOrReplaceChild("blade_a_sun", CubeListBuilder.create()
                .texOffs(139, 71).addBox(-1F, -0.5F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4796F, -0.22F, -0.2435F))
                .texOffs(88, 87).addBox(-1.5F, -0.5F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2435F, -0.232F, -0.4796F))
                .texOffs(21, 96).addBox(-0.5F, -0.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1173F, -0.12F, -0.0761F))
                .texOffs(149, 108).addBox(-1F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0761F, -0.132F, -0.1173F))
                .texOffs(86, 112).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.132F, -0.02F, -0.132F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 0F, 0F, 1.5708F));
        PartDefinition p_blade_a_sun_o = p_blade_a_sun.addOrReplaceChild("blade_a_sun_o", CubeListBuilder.create()
                .texOffs(150, 71).addBox(-1F, -0.5F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4796F, -0.244F, -0.2435F))
                .texOffs(99, 87).addBox(-1.5F, -0.5F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2435F, -0.256F, -0.4796F))
                .texOffs(28, 96).addBox(-0.5F, -0.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1173F, -0.144F, -0.0761F))
                .texOffs(156, 108).addBox(-1F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0761F, -0.156F, -0.1173F))
                .texOffs(91, 112).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.132F, -0.032F, -0.132F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_blade_a_o = p_blade_a.addOrReplaceChild("blade_a_o", CubeListBuilder.create()
                .texOffs(35, 96).addBox(-0.5F, -3.325F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.349F, -0.2055F))
                .texOffs(163, 108).addBox(-1F, -3.325F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.361F, -0.1709F))
                .texOffs(96, 112).addBox(-0.5F, -3.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.237F, -0.004F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_blade_a_sun1 = p_blade_a.addOrReplaceChild("blade_a_sun1", CubeListBuilder.create()
                .texOffs(101, 112).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(106, 112).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 0.5236F, 0F, 0F));
        PartDefinition p_blade_a_sun2 = p_blade_a.addOrReplaceChild("blade_a_sun2", CubeListBuilder.create()
                .texOffs(217, 104).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(111, 112).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 1.0472F, 0F, 0F));
        PartDefinition p_blade_a_sun3 = p_blade_a.addOrReplaceChild("blade_a_sun3", CubeListBuilder.create()
                .texOffs(116, 112).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(121, 112).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_a_sun4 = p_blade_a.addOrReplaceChild("blade_a_sun4", CubeListBuilder.create()
                .texOffs(222, 104).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(126, 112).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 2.0944F, 0F, 0F));
        PartDefinition p_blade_a_sun5 = p_blade_a.addOrReplaceChild("blade_a_sun5", CubeListBuilder.create()
                .texOffs(131, 112).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(136, 112).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 2.618F, 0F, 0F));
        PartDefinition p_blade_a_sun7 = p_blade_a.addOrReplaceChild("blade_a_sun7", CubeListBuilder.create()
                .texOffs(141, 112).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(146, 112).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 3.6652F, 0F, 0F));
        PartDefinition p_blade_a_sun8 = p_blade_a.addOrReplaceChild("blade_a_sun8", CubeListBuilder.create()
                .texOffs(227, 104).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(151, 112).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 4.1888F, 0F, 0F));
        PartDefinition p_blade_a_sun9 = p_blade_a.addOrReplaceChild("blade_a_sun9", CubeListBuilder.create()
                .texOffs(156, 112).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(161, 112).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_blade_a_sun10 = p_blade_a.addOrReplaceChild("blade_a_sun10", CubeListBuilder.create()
                .texOffs(232, 104).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(166, 112).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 5.236F, 0F, 0F));
        PartDefinition p_blade_a_sun11 = p_blade_a.addOrReplaceChild("blade_a_sun11", CubeListBuilder.create()
                .texOffs(171, 112).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(176, 112).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 5.7596F, 0F, 0F));
        PartDefinition p_blade_a_f = p_blade_a.addOrReplaceChild("blade_a_f", CubeListBuilder.create()
                .texOffs(223, 71).addBox(-0.5F, -6.4696F, -1.3412F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.3605F))
                .texOffs(232, 71).addBox(-0.5F, -7.2087F, -1.162F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.3219F))
                .texOffs(241, 71).addBox(-0.5F, -7.9478F, -1.2573F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2846F))
                .texOffs(0, 77).addBox(-0.5F, -8.687F, -1.535F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2495F))
                .texOffs(9, 77).addBox(-0.5F, -9.4261F, -1.7663F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2173F))
                .texOffs(18, 77).addBox(-0.5F, -10.1652F, -1.7743F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1888F))
                .texOffs(27, 77).addBox(-0.5F, -10.9043F, -1.5694F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1646F))
                .texOffs(36, 77).addBox(-0.5F, -11.6435F, -1.3276F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1452F))
                .texOffs(45, 77).addBox(-0.5F, -12.3826F, -1.2396F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1311F))
                .texOffs(54, 77).addBox(-0.5F, -13.1217F, -1.3598F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1227F))
                .texOffs(63, 77).addBox(-0.5F, -13.8609F, -1.5756F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.12F))
                .texOffs(72, 77).addBox(-0.5F, -14.6F, -1.7108F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.07F))
                .texOffs(81, 77).addBox(-0.5F, -15.3391F, -1.6699F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.0917F))
                .texOffs(90, 77).addBox(-0.5F, -16.0783F, -1.5053F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1405F))
                .texOffs(99, 77).addBox(-0.5F, -16.8174F, -1.3593F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2105F))
                .texOffs(108, 77).addBox(-0.5F, -17.5565F, -1.3412F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2992F))
                .texOffs(117, 77).addBox(-0.5F, -18.2957F, -1.4445F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.4049F))
                .texOffs(42, 96).addBox(-0.5F, -19.0348F, -1.0687F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.0266F))
                .texOffs(49, 96).addBox(-0.5F, -19.7739F, -1.1144F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.1634F))
                .texOffs(56, 96).addBox(-0.5F, -20.513F, -1.0648F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.3146F))
                .texOffs(63, 96).addBox(-0.5F, -21.2522F, -0.9855F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.4797F))
                .texOffs(181, 112).addBox(-0.5F, -21.9913F, -0.4521F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.1304F, -0.1582F))
                .texOffs(186, 112).addBox(-0.5F, -22.7304F, -0.4781F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.1304F, -0.3496F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_a_f1 = p_blade_a_f.addOrReplaceChild("blade_a_f1", CubeListBuilder.create()
                .texOffs(70, 96).addBox(-0.5F, -6.4696F, -0.8412F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.2023F))
                .texOffs(77, 96).addBox(-0.5F, -7.2087F, -0.662F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1753F))
                .texOffs(84, 96).addBox(-0.5F, -7.9478F, -0.7573F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1492F))
                .texOffs(91, 96).addBox(-0.5F, -8.687F, -1.035F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1246F))
                .texOffs(98, 96).addBox(-0.5F, -9.4261F, -1.2663F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1021F))
                .texOffs(105, 96).addBox(-0.5F, -10.1652F, -1.2743F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0821F))
                .texOffs(112, 96).addBox(-0.5F, -10.9043F, -1.0694F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0652F))
                .texOffs(119, 96).addBox(-0.5F, -11.6435F, -0.8276F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0516F))
                .texOffs(126, 96).addBox(-0.5F, -12.3826F, -0.7396F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0418F))
                .texOffs(133, 96).addBox(-0.5F, -13.1217F, -0.8598F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0359F))
                .texOffs(140, 96).addBox(-0.5F, -13.8609F, -1.0756F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.034F))
                .texOffs(126, 77).addBox(-0.5F, -14.6F, -1.7108F, 1F, 1F, 3F, new CubeDeformation(-0.38F, -0.1304F, -0.499F))
                .texOffs(147, 96).addBox(-0.5F, -15.3391F, -1.1699F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0142F))
                .texOffs(154, 96).addBox(-0.5F, -16.0783F, -1.0053F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0484F))
                .texOffs(161, 96).addBox(-0.5F, -16.8174F, -0.8593F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0974F))
                .texOffs(168, 96).addBox(-0.5F, -17.5565F, -0.8412F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1594F))
                .texOffs(175, 96).addBox(-0.5F, -18.2957F, -0.9445F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.2334F))
                .texOffs(182, 96).addBox(-0.5F, -19.0348F, -1.0687F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.3186F))
                .texOffs(189, 96).addBox(-0.5F, -19.7739F, -1.1144F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.4144F))
                .texOffs(191, 112).addBox(-0.5F, -20.513F, -0.5648F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.0202F))
                .texOffs(196, 112).addBox(-0.5F, -21.2522F, -0.4855F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.1358F))
                .texOffs(201, 112).addBox(-0.5F, -21.9913F, -0.4521F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.2607F))
                .texOffs(206, 112).addBox(-0.5F, -22.7304F, -0.4781F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.3947F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_a_f2 = p_blade_a_f.addOrReplaceChild("blade_a_f2", CubeListBuilder.create()
                .texOffs(211, 112).addBox(-0.5F, -6.4696F, -0.373F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2036F))
                .texOffs(216, 112).addBox(-0.5F, -7.2087F, -0.2296F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2108F))
                .texOffs(221, 112).addBox(-0.5F, -7.9478F, -0.3058F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2179F))
                .texOffs(226, 112).addBox(-0.5F, -8.687F, -0.528F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2251F))
                .texOffs(231, 112).addBox(-0.5F, -9.4261F, -0.713F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2323F))
                .texOffs(236, 112).addBox(-0.5F, -10.1652F, -0.7194F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2395F))
                .texOffs(241, 112).addBox(-0.5F, -10.9043F, -0.5556F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2466F))
                .texOffs(246, 112).addBox(-0.5F, -11.6435F, -0.3621F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2538F))
                .texOffs(251, 112).addBox(-0.5F, -12.3826F, -0.2917F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.261F))
                .texOffs(0, 115).addBox(-0.5F, -13.1217F, -0.3878F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2682F))
                .texOffs(5, 115).addBox(-0.5F, -13.8609F, -0.5605F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2753F))
                .texOffs(10, 115).addBox(-0.5F, -14.6F, -0.6686F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2825F))
                .texOffs(15, 115).addBox(-0.5F, -15.3391F, -0.6359F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2897F))
                .texOffs(20, 115).addBox(-0.5F, -16.0783F, -0.5042F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2968F))
                .texOffs(25, 115).addBox(-0.5F, -16.8174F, -0.3875F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.304F))
                .texOffs(30, 115).addBox(-0.5F, -17.5565F, -0.373F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.3112F))
                .texOffs(35, 115).addBox(-0.5F, -18.2957F, -0.4556F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.3184F))
                .texOffs(40, 115).addBox(-0.5F, -19.0348F, -0.555F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.3953F))
                .texOffs(45, 115).addBox(-0.5F, -19.7739F, -0.5915F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.3996F))
                .texOffs(50, 115).addBox(-0.5F, -20.513F, -0.5518F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4039F))
                .texOffs(55, 115).addBox(-0.5F, -21.2522F, -0.4884F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4082F))
                .texOffs(60, 115).addBox(-0.5F, -21.9913F, -0.4617F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4125F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_b = p_weapon_r.addOrReplaceChild("blade_b", CubeListBuilder.create()
                .texOffs(196, 96).addBox(-0.5F, 5.325F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.325F, -0.2055F))
                .texOffs(170, 108).addBox(-1F, 5.325F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.337F, -0.1709F))
                .texOffs(65, 115).addBox(-0.5F, 5.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.225F, -0.004F))
                .texOffs(203, 96).addBox(-0.5F, 8.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.18F, 0F, -0.18F))
                .texOffs(70, 115).addBox(-0.5F, 9.3F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.23F, -0.1F, -0.04F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_b_sun = p_blade_b.addOrReplaceChild("blade_b_sun", CubeListBuilder.create()
                .texOffs(161, 71).addBox(-1F, -0.5F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4796F, -0.22F, -0.2435F))
                .texOffs(110, 87).addBox(-1.5F, -0.5F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2435F, -0.232F, -0.4796F))
                .texOffs(210, 96).addBox(-0.5F, -0.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1173F, -0.12F, -0.0761F))
                .texOffs(177, 108).addBox(-1F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0761F, -0.132F, -0.1173F))
                .texOffs(75, 115).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.132F, -0.02F, -0.132F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 0F, 0F, 1.5708F));
        PartDefinition p_blade_b_sun_o = p_blade_b_sun.addOrReplaceChild("blade_b_sun_o", CubeListBuilder.create()
                .texOffs(172, 71).addBox(-1F, -0.5F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4796F, -0.244F, -0.2435F))
                .texOffs(121, 87).addBox(-1.5F, -0.5F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2435F, -0.256F, -0.4796F))
                .texOffs(217, 96).addBox(-0.5F, -0.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1173F, -0.144F, -0.0761F))
                .texOffs(184, 108).addBox(-1F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0761F, -0.156F, -0.1173F))
                .texOffs(80, 115).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.132F, -0.032F, -0.132F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_blade_b_o = p_blade_b.addOrReplaceChild("blade_b_o", CubeListBuilder.create()
                .texOffs(224, 96).addBox(-0.5F, 5.325F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.349F, -0.2055F))
                .texOffs(191, 108).addBox(-1F, 5.325F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.361F, -0.1709F))
                .texOffs(85, 115).addBox(-0.5F, 5.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.237F, -0.004F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_blade_b_sun1 = p_blade_b.addOrReplaceChild("blade_b_sun1", CubeListBuilder.create()
                .texOffs(90, 115).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(95, 115).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 0.5236F, 0F, 0F));
        PartDefinition p_blade_b_sun2 = p_blade_b.addOrReplaceChild("blade_b_sun2", CubeListBuilder.create()
                .texOffs(237, 104).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(100, 115).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 1.0472F, 0F, 0F));
        PartDefinition p_blade_b_sun3 = p_blade_b.addOrReplaceChild("blade_b_sun3", CubeListBuilder.create()
                .texOffs(105, 115).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(110, 115).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_b_sun4 = p_blade_b.addOrReplaceChild("blade_b_sun4", CubeListBuilder.create()
                .texOffs(242, 104).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(115, 115).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 2.0944F, 0F, 0F));
        PartDefinition p_blade_b_sun5 = p_blade_b.addOrReplaceChild("blade_b_sun5", CubeListBuilder.create()
                .texOffs(120, 115).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(125, 115).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 2.618F, 0F, 0F));
        PartDefinition p_blade_b_sun7 = p_blade_b.addOrReplaceChild("blade_b_sun7", CubeListBuilder.create()
                .texOffs(130, 115).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(135, 115).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 3.6652F, 0F, 0F));
        PartDefinition p_blade_b_sun8 = p_blade_b.addOrReplaceChild("blade_b_sun8", CubeListBuilder.create()
                .texOffs(247, 104).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(140, 115).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 4.1888F, 0F, 0F));
        PartDefinition p_blade_b_sun9 = p_blade_b.addOrReplaceChild("blade_b_sun9", CubeListBuilder.create()
                .texOffs(145, 115).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(150, 115).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_blade_b_sun10 = p_blade_b.addOrReplaceChild("blade_b_sun10", CubeListBuilder.create()
                .texOffs(252, 104).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(155, 115).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 5.236F, 0F, 0F));
        PartDefinition p_blade_b_sun11 = p_blade_b.addOrReplaceChild("blade_b_sun11", CubeListBuilder.create()
                .texOffs(160, 115).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(165, 115).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, 5.7596F, 0F, 0F));
        PartDefinition p_blade_b_f = p_blade_b.addOrReplaceChild("blade_b_f", CubeListBuilder.create()
                .texOffs(135, 77).addBox(-0.5F, 8.4696F, -1.3412F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.3605F))
                .texOffs(144, 77).addBox(-0.5F, 9.2087F, -1.162F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.3219F))
                .texOffs(153, 77).addBox(-0.5F, 9.9478F, -1.2573F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2846F))
                .texOffs(162, 77).addBox(-0.5F, 10.687F, -1.535F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2495F))
                .texOffs(171, 77).addBox(-0.5F, 11.4261F, -1.7663F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2173F))
                .texOffs(180, 77).addBox(-0.5F, 12.1652F, -1.7743F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1888F))
                .texOffs(189, 77).addBox(-0.5F, 12.9043F, -1.5694F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1646F))
                .texOffs(198, 77).addBox(-0.5F, 13.6435F, -1.3276F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1452F))
                .texOffs(207, 77).addBox(-0.5F, 14.3826F, -1.2396F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1311F))
                .texOffs(216, 77).addBox(-0.5F, 15.1217F, -1.3598F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1227F))
                .texOffs(225, 77).addBox(-0.5F, 15.8609F, -1.5756F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.12F))
                .texOffs(234, 77).addBox(-0.5F, 16.6F, -1.7108F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.07F))
                .texOffs(243, 77).addBox(-0.5F, 17.3391F, -1.6699F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.0917F))
                .texOffs(0, 82).addBox(-0.5F, 18.0783F, -1.5053F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1405F))
                .texOffs(9, 82).addBox(-0.5F, 18.8174F, -1.3593F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2105F))
                .texOffs(18, 82).addBox(-0.5F, 19.5565F, -1.3412F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2992F))
                .texOffs(27, 82).addBox(-0.5F, 20.2957F, -1.4445F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.4049F))
                .texOffs(231, 96).addBox(-0.5F, 21.0348F, -1.0687F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.0266F))
                .texOffs(238, 96).addBox(-0.5F, 21.7739F, -1.1144F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.1634F))
                .texOffs(245, 96).addBox(-0.5F, 22.513F, -1.0648F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.3146F))
                .texOffs(0, 100).addBox(-0.5F, 23.2522F, -0.9855F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.4797F))
                .texOffs(170, 115).addBox(-0.5F, 23.9913F, -0.4521F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.1304F, -0.1582F))
                .texOffs(175, 115).addBox(-0.5F, 24.7304F, -0.4781F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.1304F, -0.3496F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_b_f1 = p_blade_b_f.addOrReplaceChild("blade_b_f1", CubeListBuilder.create()
                .texOffs(7, 100).addBox(-0.5F, 8.4696F, -0.8412F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.2023F))
                .texOffs(14, 100).addBox(-0.5F, 9.2087F, -0.662F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1753F))
                .texOffs(21, 100).addBox(-0.5F, 9.9478F, -0.7573F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1492F))
                .texOffs(28, 100).addBox(-0.5F, 10.687F, -1.035F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1246F))
                .texOffs(35, 100).addBox(-0.5F, 11.4261F, -1.2663F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1021F))
                .texOffs(42, 100).addBox(-0.5F, 12.1652F, -1.2743F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0821F))
                .texOffs(49, 100).addBox(-0.5F, 12.9043F, -1.0694F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0652F))
                .texOffs(56, 100).addBox(-0.5F, 13.6435F, -0.8276F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0516F))
                .texOffs(63, 100).addBox(-0.5F, 14.3826F, -0.7396F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0418F))
                .texOffs(70, 100).addBox(-0.5F, 15.1217F, -0.8598F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0359F))
                .texOffs(77, 100).addBox(-0.5F, 15.8609F, -1.0756F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.034F))
                .texOffs(36, 82).addBox(-0.5F, 16.6F, -1.7108F, 1F, 1F, 3F, new CubeDeformation(-0.38F, -0.1304F, -0.499F))
                .texOffs(84, 100).addBox(-0.5F, 17.3391F, -1.1699F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0142F))
                .texOffs(91, 100).addBox(-0.5F, 18.0783F, -1.0053F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0484F))
                .texOffs(98, 100).addBox(-0.5F, 18.8174F, -0.8593F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0974F))
                .texOffs(105, 100).addBox(-0.5F, 19.5565F, -0.8412F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1594F))
                .texOffs(112, 100).addBox(-0.5F, 20.2957F, -0.9445F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.2334F))
                .texOffs(119, 100).addBox(-0.5F, 21.0348F, -1.0687F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.3186F))
                .texOffs(126, 100).addBox(-0.5F, 21.7739F, -1.1144F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.4144F))
                .texOffs(180, 115).addBox(-0.5F, 22.513F, -0.5648F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.0202F))
                .texOffs(185, 115).addBox(-0.5F, 23.2522F, -0.4855F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.1358F))
                .texOffs(190, 115).addBox(-0.5F, 23.9913F, -0.4521F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.2607F))
                .texOffs(195, 115).addBox(-0.5F, 24.7304F, -0.4781F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.3947F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_b_f2 = p_blade_b_f.addOrReplaceChild("blade_b_f2", CubeListBuilder.create()
                .texOffs(200, 115).addBox(-0.5F, 8.4696F, -0.373F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2036F))
                .texOffs(205, 115).addBox(-0.5F, 9.2087F, -0.2296F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2108F))
                .texOffs(210, 115).addBox(-0.5F, 9.9478F, -0.3058F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2179F))
                .texOffs(215, 115).addBox(-0.5F, 10.687F, -0.528F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2251F))
                .texOffs(220, 115).addBox(-0.5F, 11.4261F, -0.713F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2323F))
                .texOffs(225, 115).addBox(-0.5F, 12.1652F, -0.7194F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2395F))
                .texOffs(230, 115).addBox(-0.5F, 12.9043F, -0.5556F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2466F))
                .texOffs(235, 115).addBox(-0.5F, 13.6435F, -0.3621F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2538F))
                .texOffs(240, 115).addBox(-0.5F, 14.3826F, -0.2917F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.261F))
                .texOffs(245, 115).addBox(-0.5F, 15.1217F, -0.3878F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2682F))
                .texOffs(250, 115).addBox(-0.5F, 15.8609F, -0.5605F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2753F))
                .texOffs(0, 118).addBox(-0.5F, 16.6F, -0.6686F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2825F))
                .texOffs(5, 118).addBox(-0.5F, 17.3391F, -0.6359F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2897F))
                .texOffs(10, 118).addBox(-0.5F, 18.0783F, -0.5042F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2968F))
                .texOffs(15, 118).addBox(-0.5F, 18.8174F, -0.3875F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.304F))
                .texOffs(20, 118).addBox(-0.5F, 19.5565F, -0.373F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.3112F))
                .texOffs(25, 118).addBox(-0.5F, 20.2957F, -0.4556F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.3184F))
                .texOffs(30, 118).addBox(-0.5F, 21.0348F, -0.555F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.3953F))
                .texOffs(35, 118).addBox(-0.5F, 21.7739F, -0.5915F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.3996F))
                .texOffs(40, 118).addBox(-0.5F, 22.513F, -0.5518F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4039F))
                .texOffs(45, 118).addBox(-0.5F, 23.2522F, -0.4884F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4082F))
                .texOffs(50, 118).addBox(-0.5F, 23.9913F, -0.4617F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4125F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_center = p_weapon_r.addOrReplaceChild("center", CubeListBuilder.create()
                .texOffs(17, 17).addBox(-0.5F, -3.6F, -0.5F, 1F, 10F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(202, 57).addBox(-0.5F, -3.075F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.0322F, -0.375F, -0.0322F))
                .texOffs(28, 71).addBox(-0.5F, 2.025F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.0322F, -0.325F, -0.0322F))
                .texOffs(133, 100).addBox(-0.5F, 1.45F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.05F, -0.2055F))
                .texOffs(198, 108).addBox(-1F, 1.45F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.062F, -0.1709F))
                .texOffs(140, 100).addBox(-0.5F, 1.45F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1173F, -0.3F, -0.0761F))
                .texOffs(205, 108).addBox(-1F, 1.45F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0761F, -0.312F, -0.1173F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_center_o = p_center.addOrReplaceChild("center_o", CubeListBuilder.create()
                .texOffs(22, 17).addBox(-0.5F, -3.6F, -0.5F, 1F, 10F, 1F, new CubeDeformation(-0.1F, -0.412F, -0.1F))
                .texOffs(207, 57).addBox(-0.5F, -3.075F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.0322F, -0.387F, -0.0322F))
                .texOffs(33, 71).addBox(-0.5F, 2.025F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.0322F, -0.337F, -0.0322F))
                .texOffs(147, 100).addBox(-0.5F, 1.45F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.074F, -0.2055F))
                .texOffs(212, 108).addBox(-1F, 1.45F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.086F, -0.1709F))
                .texOffs(154, 100).addBox(-0.5F, 1.45F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1173F, -0.324F, -0.0761F))
                .texOffs(219, 108).addBox(-1F, 1.45F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0761F, -0.336F, -0.1173F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_center_w122 = p_center.addOrReplaceChild("center_w122", CubeListBuilder.create()
                .texOffs(226, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -2.3458F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_center_w123 = p_center.addOrReplaceChild("center_w123", CubeListBuilder.create()
                .texOffs(235, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -1.6375F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_center_w124 = p_center.addOrReplaceChild("center_w124", CubeListBuilder.create()
                .texOffs(244, 87).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -0.9292F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_center_w125 = p_center.addOrReplaceChild("center_w125", CubeListBuilder.create()
                .texOffs(0, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -0.2208F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_center_w126 = p_center.addOrReplaceChild("center_w126", CubeListBuilder.create()
                .texOffs(9, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 0.4875F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_center_w127 = p_center.addOrReplaceChild("center_w127", CubeListBuilder.create()
                .texOffs(18, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 1.1958F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_center_w128 = p_center.addOrReplaceChild("center_w128", CubeListBuilder.create()
                .texOffs(27, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 2.685F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_center_w129 = p_center.addOrReplaceChild("center_w129", CubeListBuilder.create()
                .texOffs(36, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 3.355F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_center_w130 = p_center.addOrReplaceChild("center_w130", CubeListBuilder.create()
                .texOffs(45, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 4.025F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_center_w131 = p_center.addOrReplaceChild("center_w131", CubeListBuilder.create()
                .texOffs(54, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 4.695F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_center_w132 = p_center.addOrReplaceChild("center_w132", CubeListBuilder.create()
                .texOffs(63, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 5.365F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_puff_r = p_arm_r.addOrReplaceChild("puff_r", CubeListBuilder.create()
                .texOffs(54, 29).addBox(-2.5F, -2.45F, -2.5F, 5F, 4F, 5F, new CubeDeformation(0F, -0.45F, 0F))
                .texOffs(112, 39).addBox(-3F, -1.4F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(36, 65).addBox(-2F, 0.9F, -2F, 4F, 1F, 4F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(0, 48).addBox(-2.5F, 1.35F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, -0.35F, -0.2F))
                .texOffs(53, 65).addBox(-2F, 3.75F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(186, 0).addBox(-2F, -1.4F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.35F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(149, 17).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.4F))
                .texOffs(122, 48).addBox(-2F, 1F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.1F, 0.04F, -0.1F))
                .texOffs(21, 48).addBox(-2.5F, -1.55F, -2.3F, 5F, 3F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.36F))
                .texOffs(161, 100).addBox(-1F, -1.05F, 2.05F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.25F, -0.15F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(112, 57).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.1F))
                .texOffs(69, 57).addBox(-2F, -0.7F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.15F, -0.4F, -0.15F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_c = p_weapon_l.addOrReplaceChild("blade_c", CubeListBuilder.create()
                .texOffs(168, 100).addBox(-0.5F, -3.325F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.325F, -0.2055F))
                .texOffs(226, 108).addBox(-1F, -3.325F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.337F, -0.1709F))
                .texOffs(55, 118).addBox(-0.5F, -3.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.225F, -0.004F))
                .texOffs(175, 100).addBox(-0.5F, -6.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.18F, 0F, -0.18F))
                .texOffs(60, 118).addBox(-0.5F, -7.3F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.23F, -0.1F, -0.04F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_grip_c = p_blade_c.addOrReplaceChild("grip_c", CubeListBuilder.create()
                .texOffs(156, 48).addBox(-0.5F, -3.6F, -0.5F, 1F, 7F, 1F, new CubeDeformation(-0.1F, -0.16F, -0.1F))
                .texOffs(0, 57).addBox(-0.5F, -3.1F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.0322F, -0.2F, -0.0322F))
                .texOffs(182, 100).addBox(-0.5F, 2.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.3F, -0.2055F))
                .texOffs(233, 108).addBox(-1F, 2.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.312F, -0.1709F))
                .texOffs(189, 100).addBox(-0.5F, 3.1F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.1F, -0.0946F))
                .texOffs(240, 108).addBox(-1F, 3.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.112F, -0.125F))
                .texOffs(65, 118).addBox(-0.5F, 3.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.02F, -0.35F, -0.02F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_grip_c_o = p_grip_c.addOrReplaceChild("grip_c_o", CubeListBuilder.create()
                .texOffs(161, 48).addBox(-0.5F, -3.6F, -0.5F, 1F, 7F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.1F))
                .texOffs(5, 57).addBox(-0.5F, -3.1F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.0322F, -0.212F, -0.0322F))
                .texOffs(196, 100).addBox(-0.5F, 2.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.324F, -0.2055F))
                .texOffs(247, 108).addBox(-1F, 2.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.336F, -0.1709F))
                .texOffs(203, 100).addBox(-0.5F, 3.1F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.124F, -0.0946F))
                .texOffs(0, 112).addBox(-1F, 3.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.136F, -0.125F))
                .texOffs(70, 118).addBox(-0.5F, 3.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.02F, -0.362F, -0.02F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_grip_c_w136 = p_grip_c.addOrReplaceChild("grip_c_w136", CubeListBuilder.create()
                .texOffs(72, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -2.55F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_grip_c_w137 = p_grip_c.addOrReplaceChild("grip_c_w137", CubeListBuilder.create()
                .texOffs(81, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -1.85F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_grip_c_w138 = p_grip_c.addOrReplaceChild("grip_c_w138", CubeListBuilder.create()
                .texOffs(90, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -1.15F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_grip_c_w139 = p_grip_c.addOrReplaceChild("grip_c_w139", CubeListBuilder.create()
                .texOffs(99, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, -0.45F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_grip_c_w140 = p_grip_c.addOrReplaceChild("grip_c_w140", CubeListBuilder.create()
                .texOffs(108, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 0.25F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_grip_c_w141 = p_grip_c.addOrReplaceChild("grip_c_w141", CubeListBuilder.create()
                .texOffs(117, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 0.95F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_grip_c_w142 = p_grip_c.addOrReplaceChild("grip_c_w142", CubeListBuilder.create()
                .texOffs(126, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 1.65F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_grip_c_w143 = p_grip_c.addOrReplaceChild("grip_c_w143", CubeListBuilder.create()
                .texOffs(135, 92).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4016F, -0.2408F, -0.4016F)),
                PartPose.offsetAndRotation(0F, 2.35F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_blade_c_sun = p_blade_c.addOrReplaceChild("blade_c_sun", CubeListBuilder.create()
                .texOffs(183, 71).addBox(-1F, -0.5F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4796F, -0.22F, -0.2435F))
                .texOffs(132, 87).addBox(-1.5F, -0.5F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2435F, -0.232F, -0.4796F))
                .texOffs(210, 100).addBox(-0.5F, -0.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1173F, -0.12F, -0.0761F))
                .texOffs(7, 112).addBox(-1F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0761F, -0.132F, -0.1173F))
                .texOffs(75, 118).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.132F, -0.02F, -0.132F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 0F, 0F, 1.5708F));
        PartDefinition p_blade_c_sun_o = p_blade_c_sun.addOrReplaceChild("blade_c_sun_o", CubeListBuilder.create()
                .texOffs(194, 71).addBox(-1F, -0.5F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4796F, -0.244F, -0.2435F))
                .texOffs(143, 87).addBox(-1.5F, -0.5F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2435F, -0.256F, -0.4796F))
                .texOffs(217, 100).addBox(-0.5F, -0.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1173F, -0.144F, -0.0761F))
                .texOffs(14, 112).addBox(-1F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0761F, -0.156F, -0.1173F))
                .texOffs(80, 118).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.132F, -0.032F, -0.132F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_blade_c_o = p_blade_c.addOrReplaceChild("blade_c_o", CubeListBuilder.create()
                .texOffs(224, 100).addBox(-0.5F, -3.325F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1709F, -0.349F, -0.2055F))
                .texOffs(21, 112).addBox(-1F, -3.325F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2055F, -0.361F, -0.1709F))
                .texOffs(85, 118).addBox(-0.5F, -3.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.237F, -0.004F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_blade_c_sun1 = p_blade_c.addOrReplaceChild("blade_c_sun1", CubeListBuilder.create()
                .texOffs(90, 118).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(95, 118).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 0.5236F, 0F, 0F));
        PartDefinition p_blade_c_sun2 = p_blade_c.addOrReplaceChild("blade_c_sun2", CubeListBuilder.create()
                .texOffs(0, 108).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(100, 118).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 1.0472F, 0F, 0F));
        PartDefinition p_blade_c_sun3 = p_blade_c.addOrReplaceChild("blade_c_sun3", CubeListBuilder.create()
                .texOffs(105, 118).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(110, 118).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_blade_c_sun4 = p_blade_c.addOrReplaceChild("blade_c_sun4", CubeListBuilder.create()
                .texOffs(5, 108).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(115, 118).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 2.0944F, 0F, 0F));
        PartDefinition p_blade_c_sun5 = p_blade_c.addOrReplaceChild("blade_c_sun5", CubeListBuilder.create()
                .texOffs(120, 118).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(125, 118).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 2.618F, 0F, 0F));
        PartDefinition p_blade_c_sun7 = p_blade_c.addOrReplaceChild("blade_c_sun7", CubeListBuilder.create()
                .texOffs(130, 118).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(135, 118).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 3.6652F, 0F, 0F));
        PartDefinition p_blade_c_sun8 = p_blade_c.addOrReplaceChild("blade_c_sun8", CubeListBuilder.create()
                .texOffs(10, 108).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(140, 118).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 4.1888F, 0F, 0F));
        PartDefinition p_blade_c_sun9 = p_blade_c.addOrReplaceChild("blade_c_sun9", CubeListBuilder.create()
                .texOffs(145, 118).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(150, 118).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_blade_c_sun10 = p_blade_c.addOrReplaceChild("blade_c_sun10", CubeListBuilder.create()
                .texOffs(15, 108).addBox(-0.5F, -2.7563F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.4937F, -0.26F))
                .texOffs(155, 118).addBox(-0.5F, -3.0875F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.0375F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 5.236F, 0F, 0F));
        PartDefinition p_blade_c_sun11 = p_blade_c.addOrReplaceChild("blade_c_sun11", CubeListBuilder.create()
                .texOffs(160, 118).addBox(-0.5F, -2.0913F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.33F, -0.1587F, -0.26F))
                .texOffs(165, 118).addBox(-0.5F, -2.6375F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.39F, -0.1875F, -0.37F)),
                PartPose.offsetAndRotation(0F, -4.4F, 0F, 5.7596F, 0F, 0F));
        PartDefinition p_blade_c_f = p_blade_c.addOrReplaceChild("blade_c_f", CubeListBuilder.create()
                .texOffs(45, 82).addBox(-0.5F, -6.4696F, -1.3412F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.3605F))
                .texOffs(54, 82).addBox(-0.5F, -7.2087F, -1.162F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.3219F))
                .texOffs(63, 82).addBox(-0.5F, -7.9478F, -1.2573F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2846F))
                .texOffs(72, 82).addBox(-0.5F, -8.687F, -1.535F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2495F))
                .texOffs(81, 82).addBox(-0.5F, -9.4261F, -1.7663F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2173F))
                .texOffs(90, 82).addBox(-0.5F, -10.1652F, -1.7743F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1888F))
                .texOffs(99, 82).addBox(-0.5F, -10.9043F, -1.5694F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1646F))
                .texOffs(108, 82).addBox(-0.5F, -11.6435F, -1.3276F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1452F))
                .texOffs(117, 82).addBox(-0.5F, -12.3826F, -1.2396F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1311F))
                .texOffs(126, 82).addBox(-0.5F, -13.1217F, -1.3598F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1227F))
                .texOffs(135, 82).addBox(-0.5F, -13.8609F, -1.5756F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.12F))
                .texOffs(144, 82).addBox(-0.5F, -14.6F, -1.7108F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.07F))
                .texOffs(153, 82).addBox(-0.5F, -15.3391F, -1.6699F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.0917F))
                .texOffs(162, 82).addBox(-0.5F, -16.0783F, -1.5053F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.1405F))
                .texOffs(171, 82).addBox(-0.5F, -16.8174F, -1.3593F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2105F))
                .texOffs(180, 82).addBox(-0.5F, -17.5565F, -1.3412F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.2992F))
                .texOffs(189, 82).addBox(-0.5F, -18.2957F, -1.4445F, 1F, 1F, 3F, new CubeDeformation(-0.45F, -0.1304F, -0.4049F))
                .texOffs(231, 100).addBox(-0.5F, -19.0348F, -1.0687F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.0266F))
                .texOffs(238, 100).addBox(-0.5F, -19.7739F, -1.1144F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.1634F))
                .texOffs(245, 100).addBox(-0.5F, -20.513F, -1.0648F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.3146F))
                .texOffs(0, 104).addBox(-0.5F, -21.2522F, -0.9855F, 1F, 1F, 2F, new CubeDeformation(-0.45F, -0.1304F, -0.4797F))
                .texOffs(170, 118).addBox(-0.5F, -21.9913F, -0.4521F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.1304F, -0.1582F))
                .texOffs(175, 118).addBox(-0.5F, -22.7304F, -0.4781F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.1304F, -0.3496F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_c_f1 = p_blade_c_f.addOrReplaceChild("blade_c_f1", CubeListBuilder.create()
                .texOffs(7, 104).addBox(-0.5F, -6.4696F, -0.8412F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.2023F))
                .texOffs(14, 104).addBox(-0.5F, -7.2087F, -0.662F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1753F))
                .texOffs(21, 104).addBox(-0.5F, -7.9478F, -0.7573F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1492F))
                .texOffs(28, 104).addBox(-0.5F, -8.687F, -1.035F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1246F))
                .texOffs(35, 104).addBox(-0.5F, -9.4261F, -1.2663F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1021F))
                .texOffs(42, 104).addBox(-0.5F, -10.1652F, -1.2743F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0821F))
                .texOffs(49, 104).addBox(-0.5F, -10.9043F, -1.0694F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0652F))
                .texOffs(56, 104).addBox(-0.5F, -11.6435F, -0.8276F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0516F))
                .texOffs(63, 104).addBox(-0.5F, -12.3826F, -0.7396F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0418F))
                .texOffs(70, 104).addBox(-0.5F, -13.1217F, -0.8598F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0359F))
                .texOffs(77, 104).addBox(-0.5F, -13.8609F, -1.0756F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.034F))
                .texOffs(198, 82).addBox(-0.5F, -14.6F, -1.7108F, 1F, 1F, 3F, new CubeDeformation(-0.38F, -0.1304F, -0.499F))
                .texOffs(84, 104).addBox(-0.5F, -15.3391F, -1.1699F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0142F))
                .texOffs(91, 104).addBox(-0.5F, -16.0783F, -1.0053F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0484F))
                .texOffs(98, 104).addBox(-0.5F, -16.8174F, -0.8593F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.0974F))
                .texOffs(105, 104).addBox(-0.5F, -17.5565F, -0.8412F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.1594F))
                .texOffs(112, 104).addBox(-0.5F, -18.2957F, -0.9445F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.2334F))
                .texOffs(119, 104).addBox(-0.5F, -19.0348F, -1.0687F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.3186F))
                .texOffs(126, 104).addBox(-0.5F, -19.7739F, -1.1144F, 1F, 1F, 2F, new CubeDeformation(-0.38F, -0.1304F, -0.4144F))
                .texOffs(180, 118).addBox(-0.5F, -20.513F, -0.5648F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.0202F))
                .texOffs(185, 118).addBox(-0.5F, -21.2522F, -0.4855F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.1358F))
                .texOffs(190, 118).addBox(-0.5F, -21.9913F, -0.4521F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.2607F))
                .texOffs(195, 118).addBox(-0.5F, -22.7304F, -0.4781F, 1F, 1F, 1F, new CubeDeformation(-0.38F, -0.1304F, -0.3947F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_c_f2 = p_blade_c_f.addOrReplaceChild("blade_c_f2", CubeListBuilder.create()
                .texOffs(200, 118).addBox(-0.5F, -6.4696F, -0.373F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2036F))
                .texOffs(205, 118).addBox(-0.5F, -7.2087F, -0.2296F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2108F))
                .texOffs(210, 118).addBox(-0.5F, -7.9478F, -0.3058F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2179F))
                .texOffs(215, 118).addBox(-0.5F, -8.687F, -0.528F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2251F))
                .texOffs(220, 118).addBox(-0.5F, -9.4261F, -0.713F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2323F))
                .texOffs(225, 118).addBox(-0.5F, -10.1652F, -0.7194F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2395F))
                .texOffs(230, 118).addBox(-0.5F, -10.9043F, -0.5556F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2466F))
                .texOffs(235, 118).addBox(-0.5F, -11.6435F, -0.3621F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2538F))
                .texOffs(240, 118).addBox(-0.5F, -12.3826F, -0.2917F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.261F))
                .texOffs(245, 118).addBox(-0.5F, -13.1217F, -0.3878F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2682F))
                .texOffs(250, 118).addBox(-0.5F, -13.8609F, -0.5605F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2753F))
                .texOffs(0, 121).addBox(-0.5F, -14.6F, -0.6686F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2825F))
                .texOffs(5, 121).addBox(-0.5F, -15.3391F, -0.6359F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2897F))
                .texOffs(10, 121).addBox(-0.5F, -16.0783F, -0.5042F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.2968F))
                .texOffs(15, 121).addBox(-0.5F, -16.8174F, -0.3875F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.304F))
                .texOffs(20, 121).addBox(-0.5F, -17.5565F, -0.373F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.3112F))
                .texOffs(25, 121).addBox(-0.5F, -18.2957F, -0.4556F, 1F, 1F, 1F, new CubeDeformation(-0.31F, -0.1304F, -0.3184F))
                .texOffs(30, 121).addBox(-0.5F, -19.0348F, -0.555F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.3953F))
                .texOffs(35, 121).addBox(-0.5F, -19.7739F, -0.5915F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.3996F))
                .texOffs(40, 121).addBox(-0.5F, -20.513F, -0.5518F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4039F))
                .texOffs(45, 121).addBox(-0.5F, -21.2522F, -0.4884F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4082F))
                .texOffs(50, 121).addBox(-0.5F, -21.9913F, -0.4617F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.1304F, -0.4125F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_puff_l = p_arm_l.addOrReplaceChild("puff_l", CubeListBuilder.create()
                .texOffs(75, 29).addBox(-2.5F, -2.45F, -2.5F, 5F, 4F, 5F, new CubeDeformation(0F, -0.45F, 0F))
                .texOffs(137, 39).addBox(-3F, -1.4F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(70, 65).addBox(-2F, 0.9F, -2F, 4F, 1F, 4F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(42, 48).addBox(-2.5F, 1.35F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, -0.35F, -0.2F))
                .texOffs(87, 65).addBox(-2F, 3.75F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_r = p_shoulder_r.addOrReplaceChild("plate_shoulder_r", CubeListBuilder.create()
                .texOffs(187, 39).addBox(-3.1F, -2.85F, -3F, 5F, 2F, 6F, new CubeDeformation(-0.1F, -0.05F, 0F))
                .texOffs(210, 39).addBox(-3.75F, -1.4F, -3F, 5F, 2F, 6F, new CubeDeformation(-0.45F, -0.2F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sray0 = p_plate_shoulder_r.addOrReplaceChild("sray0", CubeListBuilder.create()
                .texOffs(15, 87).addBox(-0.5F, -3.5F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, -1.117F, 0F, -1.0123F));
        PartDefinition p_sray1 = p_plate_shoulder_r.addOrReplaceChild("sray1", CubeListBuilder.create()
                .texOffs(38, 71).addBox(-0.5F, -4.3F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, -0.5585F, 0F, -1.0123F));
        PartDefinition p_sray2 = p_plate_shoulder_r.addOrReplaceChild("sray2", CubeListBuilder.create()
                .texOffs(43, 71).addBox(-0.5F, -4.5F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, 0F, 0F, -1.0123F));
        PartDefinition p_sray3 = p_plate_shoulder_r.addOrReplaceChild("sray3", CubeListBuilder.create()
                .texOffs(48, 71).addBox(-0.5F, -4.3F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, 0.5585F, 0F, -1.0123F));
        PartDefinition p_sray4 = p_plate_shoulder_r.addOrReplaceChild("sray4", CubeListBuilder.create()
                .texOffs(20, 87).addBox(-0.5F, -3.5F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(-2.4F, -1.8F, 0F, 1.117F, 0F, -1.0123F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_l = p_shoulder_l.addOrReplaceChild("plate_shoulder_l", CubeListBuilder.create()
                .texOffs(144, 0).addBox(-2F, -3.25F, -3.25F, 5F, 4F, 7F, new CubeDeformation(0F, -0.35F, -0.35F))
                .texOffs(96, 29).addBox(-0.25F, -0.1F, -2.75F, 4F, 3F, 6F, new CubeDeformation(-0.45F, -0.3F, -0.05F))
                .texOffs(159, 29).addBox(0.7F, 1.9F, -2.65F, 3F, 3F, 6F, new CubeDeformation(-0.2F, -0.5F, -0.35F))
                .texOffs(31, 29).addBox(-2.6F, -3.6F, -3.35F, 4F, 2F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.21F))
                .texOffs(133, 104).addBox(-2.2F, -2.3F, -3.75F, 2F, 2F, 1F, new CubeDeformation(0F, 0F, -0.05F))
                .texOffs(55, 121).addBox(-1.7F, -1.8F, -4.3F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plate_chest = p_chest.addOrReplaceChild("plate_chest", CubeListBuilder.create()
                .texOffs(33, 0).addBox(-4.5F, -6.9F, -3F, 9F, 7F, 6F, new CubeDeformation(0.06F, 0.06F, -0.24F))
                .texOffs(166, 48).addBox(-4F, -6.4F, -3.6F, 8F, 6F, 1F, new CubeDeformation(-0.3F, -0.2F, 0F))
                .texOffs(25, 87).addBox(-0.5F, -6.65F, -4.235F, 1F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(60, 121).addBox(-3F, -6.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(65, 121).addBox(2F, -6.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(70, 121).addBox(-2.5F, -5.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(30, 87).addBox(-1F, -5.65F, -4.235F, 1F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(35, 87).addBox(0F, -5.65F, -4.235F, 1F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(75, 121).addBox(1.5F, -5.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(53, 71).addBox(-2F, -5.4F, -4.235F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(80, 121).addBox(-1.5F, -5.15F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(85, 121).addBox(0.75F, -5.15F, -4.235F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.215F))
                .texOffs(20, 108).addBox(-2.5F, -4.4F, -4.235F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(90, 121).addBox(-1.5F, -4.4F, -4.085F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.365F))
                .texOffs(95, 121).addBox(0.5F, -4.4F, -4.085F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.365F))
                .texOffs(25, 108).addBox(1.25F, -4.4F, -4.235F, 1F, 2F, 1F, new CubeDeformation(0F, -0.25F, -0.215F))
                .texOffs(100, 121).addBox(-3.25F, -3.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.215F))
                .texOffs(30, 108).addBox(-1.5F, -3.65F, -4.235F, 1F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(105, 121).addBox(-0.5F, -3.9F, -4.085F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.365F))
                .texOffs(35, 108).addBox(0.5F, -3.65F, -4.235F, 1F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(110, 121).addBox(2.25F, -3.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.215F))
                .texOffs(115, 121).addBox(-0.5F, -3.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(28, 112).addBox(-1F, -2.9F, -4.085F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.365F))
                .texOffs(120, 121).addBox(1F, -2.65F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(35, 112).addBox(-1F, -2.15F, -4.235F, 2F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(125, 121).addBox(-2.5F, -1.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(130, 121).addBox(1.5F, -1.9F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(135, 121).addBox(-3F, -1.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(140, 121).addBox(-0.5F, -1.15F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.215F))
                .texOffs(145, 121).addBox(2F, -1.4F, -4.235F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.215F))
                .texOffs(203, 0).addBox(-5.25F, -6.7F, -3F, 2F, 5F, 6F, new CubeDeformation(-0.45F, -0.1F, 0F))
                .texOffs(220, 0).addBox(3.25F, -6.7F, -3F, 2F, 5F, 6F, new CubeDeformation(-0.45F, -0.1F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_gorget = p_chest.addOrReplaceChild("gorget", CubeListBuilder.create()
                .texOffs(162, 39).addBox(-3F, -8.45F, -3.1F, 6F, 2F, 6F, new CubeDeformation(0F, -0.15F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(117, 29).addBox(-4F, 0F, -0.125F, 9F, 8F, 1F, new CubeDeformation(-0.4F, 0F, -0.125F)),
                PartPose.offsetAndRotation(1.6F, -6.2F, 2.9F, 0.1047F, 0.1396F, -0.0524F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(138, 29).addBox(-4.2F, -0.3F, -0.125F, 9F, 8F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.145F))
                .texOffs(58, 71).addBox(-0.2F, -2.76F, 0.295F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(150, 121).addBox(2.6F, -2.1F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(155, 121).addBox(-3F, -2.1F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(160, 121).addBox(2.04F, -1.54F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(63, 71).addBox(0.36F, -1.64F, 0.295F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(68, 71).addBox(-0.76F, -1.64F, 0.295F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.32F, -0.395F))
                .texOffs(165, 121).addBox(-2.44F, -1.54F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(73, 71).addBox(1.48F, -0.8F, 0.295F, 1F, 4F, 1F, new CubeDeformation(-0.22F, -0.04F, -0.395F))
                .texOffs(40, 108).addBox(0.92F, -1.2F, 0.295F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.395F))
                .texOffs(140, 104).addBox(-2.1F, -1.2F, 0.295F, 2F, 2F, 1F, new CubeDeformation(-0.44F, -0.44F, -0.395F))
                .texOffs(45, 108).addBox(2.04F, 0.2F, 0.295F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.16F, -0.395F))
                .texOffs(147, 104).addBox(-2.66F, 0.2F, 0.295F, 2F, 2F, 1F, new CubeDeformation(-0.44F, -0.16F, -0.395F))
                .texOffs(42, 112).addBox(2.38F, 0.7F, 0.295F, 2F, 1F, 1F, new CubeDeformation(-0.44F, -0.22F, -0.395F))
                .texOffs(40, 87).addBox(0.92F, 0.54F, 0.295F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.38F, -0.395F))
                .texOffs(45, 87).addBox(-1.32F, 0.54F, 0.295F, 1F, 3F, 1F, new CubeDeformation(-0.22F, -0.38F, -0.395F))
                .texOffs(49, 112).addBox(-3.78F, 0.7F, 0.295F, 2F, 1F, 1F, new CubeDeformation(-0.44F, -0.22F, -0.395F))
                .texOffs(170, 121).addBox(-0.2F, 1.26F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(50, 108).addBox(-1.88F, 1.6F, 0.295F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.395F))
                .texOffs(154, 104).addBox(-0.7F, 2.16F, 0.295F, 2F, 2F, 1F, new CubeDeformation(-0.16F, -0.44F, -0.395F))
                .texOffs(175, 121).addBox(2.04F, 2.94F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(180, 121).addBox(-2.44F, 2.94F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(185, 121).addBox(2.6F, 3.5F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F))
                .texOffs(55, 108).addBox(-0.2F, 3.28F, 0.295F, 1F, 2F, 1F, new CubeDeformation(-0.22F, -0.44F, -0.395F))
                .texOffs(190, 121).addBox(-3F, 3.5F, 0.295F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.22F, -0.395F)),
                PartPose.offset(0.4F, 7.8F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(103, 71).addBox(-4.75F, 0F, -0.125F, 10F, 3F, 1F, new CubeDeformation(-0.45F, 0F, -0.125F))
                .texOffs(78, 71).addBox(-4.75F, 2.45F, -0.625F, 10F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.425F)),
                PartPose.offset(0F, 7.2F, 0F));
        PartDefinition p_bandage = p_belly.addOrReplaceChild("bandage", CubeListBuilder.create()
                .texOffs(85, 39).addBox(-4F, -3.9F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.35F, -0.3F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plate_belly = p_belly.addOrReplaceChild("plate_belly", CubeListBuilder.create()
                .texOffs(178, 29).addBox(-4.5F, -4.7F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.45F))
                .texOffs(29, 39).addBox(-4F, -3.3F, -3F, 8F, 2F, 6F, new CubeDeformation(-0.05F, -0.2F, -0.37F))
                .texOffs(209, 29).addBox(-4.5F, -1.9F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.45F, -0.2F, -0.29F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(237, 0).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.1F))
                .texOffs(27, 17).addBox(-2.5F, -0.4F, -3F, 5F, 4F, 6F, new CubeDeformation(0F, 0F, -0.45F))
                .texOffs(10, 57).addBox(-2.5F, 3.35F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.15F, -0.4F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(166, 17).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.2F))
                .texOffs(63, 48).addBox(-2.5F, -2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(207, 82).addBox(-1.5F, -1.85F, -3.075F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.21F, -0.125F))
                .texOffs(195, 121).addBox(-0.5F, -0.8F, -3.55F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(185, 48).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.1F))
                .texOffs(138, 65).addBox(-2F, -0.15F, -4.3F, 4F, 2F, 3F, new CubeDeformation(-0.35F, -0.31F, -0.4F))
                .texOffs(96, 108).addBox(-1.5F, 0.54F, -4.7F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.06F, 0F))
                .texOffs(104, 65).addBox(-2F, -1F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.15F, -0.1F, 0F))
                .texOffs(161, 104).addBox(-0.5F, -0.9F, 1.5F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.16F, -0.4F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.1F))
                .texOffs(50, 17).addBox(-2.5F, -0.4F, -3F, 5F, 4F, 6F, new CubeDeformation(0F, 0F, -0.45F))
                .texOffs(31, 57).addBox(-2.5F, 3.35F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.15F, -0.4F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(183, 17).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.2F))
                .texOffs(84, 48).addBox(-2.5F, -2F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(216, 82).addBox(-1.5F, -1.85F, -3.075F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.21F, -0.125F))
                .texOffs(200, 121).addBox(-0.5F, -0.8F, -3.55F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(202, 48).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.25F, -0.4F, -0.1F))
                .texOffs(153, 65).addBox(-2F, -0.15F, -4.3F, 4F, 2F, 3F, new CubeDeformation(-0.35F, -0.31F, -0.4F))
                .texOffs(105, 108).addBox(-1.5F, 0.54F, -4.7F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.06F, 0F))
                .texOffs(121, 65).addBox(-2F, -1F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.15F, -0.1F, 0F))
                .texOffs(168, 104).addBox(-0.5F, -0.9F, 1.5F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.16F, -0.4F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(228, 65).addBox(-3.7F, -0.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.18F))
                .texOffs(235, 65).addBox(-1.9F, -0.15F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.18F))
                .texOffs(242, 65).addBox(-0.1F, -0.15F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.18F))
                .texOffs(249, 65).addBox(1.7F, -0.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.18F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create(),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(0, 71).addBox(-3.7F, -0.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.18F))
                .texOffs(7, 71).addBox(-1.9F, -0.15F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.18F))
                .texOffs(14, 71).addBox(-0.1F, -0.15F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.18F))
                .texOffs(21, 71).addBox(1.7F, -0.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.18F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create(),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(160, 57).addBox(-0.5F, -0.4F, -2.85F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(167, 57).addBox(-0.5F, -0.4F, -1.05F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(174, 57).addBox(-0.5F, -0.4F, 0.75F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(181, 57).addBox(-0.5F, -0.4F, -2.85F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(188, 57).addBox(-0.5F, -0.4F, -1.05F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(195, 57).addBox(-0.5F, -0.4F, 0.75F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.15F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_sash_end = p_hips.addOrReplaceChild("sash_end", CubeListBuilder.create()
                .texOffs(139, 48).addBox(-1F, -0.4F, -0.5F, 2F, 7F, 1F, new CubeDeformation(0F, -0.4F, -0.15F))
                .texOffs(175, 104).addBox(-1F, 5.7F, -0.5F, 2F, 2F, 1F, new CubeDeformation(0.04F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(-3.6F, 0.2F, -2.4F, -0.0698F, 0F, 0.1396F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
