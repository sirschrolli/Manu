package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Grafen Ansgar (2.0): das Gerüst der Herrscher, dazu Halbharnisch mit Schwan, Federkragen (ruff), Schwanenflügel an Reif und Schulter, Umhang aus Gefieder und zwei Silberklingen (sword_r, sword_l).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class AnsgarGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private AnsgarGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(185, 17).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.4F, 0F, -0.3F))
                .texOffs(84, 27).addBox(-4F, -1.3F, -2.5F, 8F, 2F, 5F, new CubeDeformation(-0.15F, -0.4F, 0F))
                .texOffs(32, 58).addBox(-1.5F, -1.8F, -3.2F, 3F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.2F))
                .texOffs(112, 69).addBox(-0.5F, -0.8F, -3.6F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(153, 0).addBox(-3.5F, -5.2F, -2F, 7F, 6F, 4F, new CubeDeformation(-0.3F, -0.4F, -0.1F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(106, 0).addBox(-4F, -7F, -2F, 8F, 7F, 4F, new CubeDeformation(-0.18F, 0.02F, 0.02F))
                .texOffs(76, 51).addBox(-3.5F, -6F, -2.7F, 7F, 4F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.2F))
                .texOffs(57, 51).addBox(-2.5F, -7.95F, -2F, 5F, 1F, 4F, new CubeDeformation(-0.3F, -0.05F, -0.3F))
                .texOffs(117, 69).addBox(-0.5F, -6.4F, -3.075F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(122, 69).addBox(-0.5F, -5F, -3.075F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(127, 69).addBox(-0.5F, -3.6F, -3.075F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(132, 69).addBox(-0.5F, -2.2F, -3.075F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(81, 44).addBox(-1.5F, -1.85F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.2F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(163, 64).addBox(-0.5F, -4.4F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.1F, -0.1F))
                .texOffs(68, 58).addBox(-4.1F, -4.65F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.05F, -0.35F))
                .texOffs(131, 0).addBox(-3.975F, -7.5F, -0.7F, 1F, 7F, 4F, new CubeDeformation(-0.025F, -0.26F, -0.3F))
                .texOffs(34, 27).addBox(-3.7F, -7.3F, -3.95F, 1F, 4F, 4F, new CubeDeformation(0F, -0.1F, -0.35F))
                .texOffs(75, 58).addBox(3.1F, -4.65F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.05F, -0.35F))
                .texOffs(142, 0).addBox(2.975F, -7.5F, -0.7F, 1F, 7F, 4F, new CubeDeformation(-0.025F, -0.26F, -0.3F))
                .texOffs(45, 27).addBox(2.7F, -7.3F, -3.95F, 1F, 4F, 4F, new CubeDeformation(0F, -0.1F, -0.35F))
                .texOffs(154, 17).addBox(-4F, -7.875F, -3.6F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.125F, -0.1F))
                .texOffs(23, 17).addBox(-3.5F, -7.55F, 2.2F, 7F, 7F, 2F, new CubeDeformation(0F, -0.25F, -0.4F)),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_brow_r = p_head.addOrReplaceChild("brow_r", CubeListBuilder.create()
                .texOffs(38, 69).addBox(-1.5F, -0.515F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.265F, -0.275F)),
                PartPose.offsetAndRotation(-1.8F, -4.75F, -3.42F, 0F, 0F, 0.0873F));
        PartDefinition p_lock_r = p_head.addOrReplaceChild("lock_r", CubeListBuilder.create()
                .texOffs(42, 51).addBox(-0.5F, -0.4F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.05F)),
                PartPose.offsetAndRotation(-3.25F, -3.6F, -3F, 0F, 0F, 0.0698F));
        PartDefinition p_brow_l = p_head.addOrReplaceChild("brow_l", CubeListBuilder.create()
                .texOffs(47, 69).addBox(-1.5F, -0.515F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.265F, -0.275F)),
                PartPose.offsetAndRotation(1.8F, -4.75F, -3.42F, 0F, 0F, -0.0873F));
        PartDefinition p_lock_l = p_head.addOrReplaceChild("lock_l", CubeListBuilder.create()
                .texOffs(47, 51).addBox(-0.5F, -0.4F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.05F)),
                PartPose.offsetAndRotation(3.25F, -3.6F, -3F, 0F, 0F, -0.0698F));
        PartDefinition p_ponytail = p_head.addOrReplaceChild("ponytail", CubeListBuilder.create()
                .texOffs(41, 58).addBox(-1F, -0.95F, -0.75F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.35F, -0.15F))
                .texOffs(17, 36).addBox(-1.5F, 0.5F, -0.6F, 3F, 5F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(0F, -2.6F, 3.6F, 0.3142F, 0F, 0F));
        PartDefinition p_ponytail2 = p_ponytail.addOrReplaceChild("ponytail2", CubeListBuilder.create()
                .texOffs(39, 36).addBox(-1F, -0.2F, -0.9F, 2F, 5F, 2F, new CubeDeformation(0F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(0F, 5.2F, 0.3F, -0.1047F, 0F, 0F));
        PartDefinition p_hair_free = p_head.addOrReplaceChild("hair_free", CubeListBuilder.create()
                .texOffs(164, 44).addBox(-3.5F, -0.44F, -0.8F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.04F, -0.3F))
                .texOffs(48, 36).addBox(-1.8F, -0.555F, -0.65F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.115F, -0.3F))
                .texOffs(57, 36).addBox(-0.15F, -0.775F, -0.8F, 2F, 5F, 2F, new CubeDeformation(-0.15F, -0.295F, -0.3F))
                .texOffs(173, 44).addBox(1.5F, -0.55F, -0.65F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.3F)),
                PartPose.offsetAndRotation(0F, -1F, 3.1F, 0.0873F, 0F, 0F));
        PartDefinition p_hair_free2 = p_hair_free.addOrReplaceChild("hair_free2", CubeListBuilder.create()
                .texOffs(182, 44).addBox(-3.45F, -0.6F, -0.85F, 2F, 4F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.45F))
                .texOffs(66, 36).addBox(-1.8F, -0.75F, -0.7F, 2F, 5F, 2F, new CubeDeformation(-0.2F, -0.35F, -0.45F))
                .texOffs(191, 44).addBox(-0.2F, -0.45F, -0.85F, 2F, 4F, 2F, new CubeDeformation(-0.3F, -0.05F, -0.45F))
                .texOffs(200, 44).addBox(1.45F, -0.7F, -0.7F, 2F, 4F, 2F, new CubeDeformation(-0.25F, -0.3F, -0.45F)),
                PartPose.offset(0F, 3.6F, 0.1F));
        PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(0, 69).addBox(-4F, -0.65F, -4.025F, 8F, 1F, 1F, new CubeDeformation(-0.4F, 0.03F, -0.175F))
                .texOffs(42, 17).addBox(-3.925F, -0.65F, -4F, 1F, 1F, 8F, new CubeDeformation(-0.175F, -0.01F, -0.3F))
                .texOffs(61, 17).addBox(2.925F, -0.65F, -4F, 1F, 1F, 8F, new CubeDeformation(-0.175F, -0.01F, -0.3F))
                .texOffs(19, 69).addBox(-4F, -0.65F, 3.025F, 8F, 1F, 1F, new CubeDeformation(-0.4F, -0.05F, -0.075F))
                .texOffs(82, 58).addBox(-1F, -1.95F, -4.325F, 2F, 3F, 1F, new CubeDeformation(-0.3F, -0.45F, -0.175F))
                .texOffs(137, 69).addBox(-0.5F, -1F, -4.725F, 1F, 1F, 1F, new CubeDeformation(-0.1F, 0F, -0.325F)),
                PartPose.offset(0F, -5.9F, 0F));
        PartDefinition p_wing_r = p_crown.addOrReplaceChild("wing_r", CubeListBuilder.create()
                .texOffs(89, 58).addBox(-0.5F, -1F, -0.9F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(-3.9F, -0.2F, -1.4F, 0F, -0.1745F, -0.1571F));
        PartDefinition p_wq_r0 = p_wing_r.addOrReplaceChild("wq_r0", CubeListBuilder.create()
                .texOffs(56, 27).addBox(-0.5F, -5.64F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.33F, -0.36F, -0.325F))
                .texOffs(96, 58).addBox(-0.5F, -6.874F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.274F, -0.46F)),
                PartPose.offsetAndRotation(-0.48F, 0F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_wq_r1 = p_wing_r.addOrReplaceChild("wq_r1", CubeListBuilder.create()
                .texOffs(93, 36).addBox(-0.5F, -4.98F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.33F, -0.02F, -0.325F))
                .texOffs(103, 58).addBox(-0.5F, -6.518F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.318F, -0.46F)),
                PartPose.offsetAndRotation(-0.36F, 0.1F, 0.25F, -0.6981F, 0F, 0F));
        PartDefinition p_wq_r2 = p_wing_r.addOrReplaceChild("wq_r2", CubeListBuilder.create()
                .texOffs(100, 36).addBox(-0.5F, -4.66F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.33F, -0.34F, -0.325F))
                .texOffs(110, 58).addBox(-0.5F, -5.806F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.406F, -0.46F)),
                PartPose.offsetAndRotation(-0.24F, 0.2F, 0.5F, -0.9774F, 0F, 0F));
        PartDefinition p_wq_r3 = p_wing_r.addOrReplaceChild("wq_r3", CubeListBuilder.create()
                .texOffs(209, 44).addBox(-0.5F, -3.76F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.33F, -0.24F, -0.325F))
                .texOffs(107, 64).addBox(-0.5F, -4.416F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3946F, -0.016F, -0.46F)),
                PartPose.offsetAndRotation(-0.12F, 0.3F, 0.75F, -1.2566F, 0F, 0F));
        PartDefinition p_wq_r4 = p_wing_r.addOrReplaceChild("wq_r4", CubeListBuilder.create()
                .texOffs(119, 51).addBox(-0.5F, -2.82F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.33F, -0.18F, -0.325F))
                .texOffs(114, 64).addBox(-0.5F, -3.437F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3946F, -0.137F, -0.46F)),
                PartPose.offsetAndRotation(0F, 0.4F, 1F, -1.5708F, 0F, 0F));
        PartDefinition p_wing_l = p_crown.addOrReplaceChild("wing_l", CubeListBuilder.create()
                .texOffs(117, 58).addBox(-0.5F, -1F, -0.9F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(3.9F, -0.2F, -1.4F, 0F, 0.1745F, 0.1571F));
        PartDefinition p_wq_l0 = p_wing_l.addOrReplaceChild("wq_l0", CubeListBuilder.create()
                .texOffs(63, 27).addBox(-0.5F, -5.64F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.33F, -0.36F, -0.325F))
                .texOffs(124, 58).addBox(-0.5F, -6.874F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.274F, -0.46F)),
                PartPose.offsetAndRotation(0.48F, 0F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_wq_l1 = p_wing_l.addOrReplaceChild("wq_l1", CubeListBuilder.create()
                .texOffs(107, 36).addBox(-0.5F, -4.98F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.33F, -0.02F, -0.325F))
                .texOffs(131, 58).addBox(-0.5F, -6.518F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.318F, -0.46F)),
                PartPose.offsetAndRotation(0.36F, 0.1F, 0.25F, -0.6981F, 0F, 0F));
        PartDefinition p_wq_l2 = p_wing_l.addOrReplaceChild("wq_l2", CubeListBuilder.create()
                .texOffs(114, 36).addBox(-0.5F, -4.66F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.33F, -0.34F, -0.325F))
                .texOffs(138, 58).addBox(-0.5F, -5.806F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.406F, -0.46F)),
                PartPose.offsetAndRotation(0.24F, 0.2F, 0.5F, -0.9774F, 0F, 0F));
        PartDefinition p_wq_l3 = p_wing_l.addOrReplaceChild("wq_l3", CubeListBuilder.create()
                .texOffs(216, 44).addBox(-0.5F, -3.76F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.33F, -0.24F, -0.325F))
                .texOffs(121, 64).addBox(-0.5F, -4.416F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3946F, -0.016F, -0.46F)),
                PartPose.offsetAndRotation(0.12F, 0.3F, 0.75F, -1.2566F, 0F, 0F));
        PartDefinition p_wq_l4 = p_wing_l.addOrReplaceChild("wq_l4", CubeListBuilder.create()
                .texOffs(126, 51).addBox(-0.5F, -2.82F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.33F, -0.18F, -0.325F))
                .texOffs(128, 64).addBox(-0.5F, -3.437F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3946F, -0.137F, -0.46F)),
                PartPose.offsetAndRotation(0F, 0.4F, 1F, -1.5708F, 0F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(199, 0).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(80, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.1F))
                .texOffs(0, 27).addBox(-2F, 0.9F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(174, 36).addBox(-2F, -1.05F, -1.85F, 4F, 2F, 4F, new CubeDeformation(-0.1F, -0.05F, -0.05F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(94, 44).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.02F))
                .texOffs(191, 36).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.25F, -0.3F, -0.25F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_sword_r = p_weapon_r.addOrReplaceChild("sword_r", CubeListBuilder.create()
                .texOffs(75, 36).addBox(-1F, -2.4F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.48F, 0F, -0.42F))
                .texOffs(89, 64).addBox(-1F, 2.4F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.38F, -0.1F, -0.3F))
                .texOffs(10, 58).addBox(-1F, -3.3F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.15F, 0F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sword_r_swan = p_sword_r.addOrReplaceChild("sword_r_swan", CubeListBuilder.create()
                .texOffs(168, 64).addBox(-0.5F, -0.2F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.2F, 0F))
                .texOffs(145, 58).addBox(-0.5F, 0.7F, -1.35F, 1F, 2F, 2F, new CubeDeformation(0F, -0.5F, -0.11F))
                .texOffs(142, 69).addBox(-0.5F, 1.25F, -2.05F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.25F, -0.05F)),
                PartPose.offsetAndRotation(0F, 3.2F, 0F, 0.4189F, 0F, 0F));
        PartDefinition p_sword_r_g0a = p_sword_r.addOrReplaceChild("sword_r_g0a", CubeListBuilder.create()
                .texOffs(189, 51).addBox(-0.5F, -3.76F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.24F, -0.025F))
                .texOffs(147, 69).addBox(-0.5F, -4.416F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.016F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, -0.7F, 0.9076F, 0F, 0F));
        PartDefinition p_sword_r_g0b = p_sword_r.addOrReplaceChild("sword_r_g0b", CubeListBuilder.create()
                .texOffs(194, 51).addBox(-0.5F, -3.76F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.24F, -0.025F))
                .texOffs(152, 69).addBox(-0.5F, -4.416F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.016F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, 0.7F, -0.9076F, 0F, 0F));
        PartDefinition p_sword_r_g1a = p_sword_r.addOrReplaceChild("sword_r_g1a", CubeListBuilder.create()
                .texOffs(199, 51).addBox(-0.5F, -3.52F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.48F, -0.025F))
                .texOffs(157, 69).addBox(-0.5F, -3.882F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.082F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, -0.7F, 1.2566F, 0F, 0F));
        PartDefinition p_sword_r_g1b = p_sword_r.addOrReplaceChild("sword_r_g1b", CubeListBuilder.create()
                .texOffs(204, 51).addBox(-0.5F, -3.52F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.48F, -0.025F))
                .texOffs(162, 69).addBox(-0.5F, -3.882F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.082F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, 0.7F, -1.2566F, 0F, 0F));
        PartDefinition p_sword_r_g2a = p_sword_r.addOrReplaceChild("sword_r_g2a", CubeListBuilder.create()
                .texOffs(14, 64).addBox(-0.5F, -2.7F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.025F))
                .texOffs(167, 69).addBox(-0.5F, -3.17F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.17F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, -0.7F, 1.6406F, 0F, 0F));
        PartDefinition p_sword_r_g2b = p_sword_r.addOrReplaceChild("sword_r_g2b", CubeListBuilder.create()
                .texOffs(19, 64).addBox(-0.5F, -2.7F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.025F))
                .texOffs(172, 69).addBox(-0.5F, -3.17F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.17F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, 0.7F, -1.6406F, 0F, 0F));
        PartDefinition p_sword_r_b0 = p_sword_r.addOrReplaceChild("sword_r_b0", CubeListBuilder.create()
                .texOffs(223, 44).addBox(-0.5F, -3.5833F, -1.095F, 1F, 4F, 2F, new CubeDeformation(-0.23F, -0.4167F, -0.145F))
                .texOffs(209, 51).addBox(-0.5F, -3.5833F, -0.375F, 1F, 4F, 1F, new CubeDeformation(-0.14F, -0.3767F, -0.275F)),
                PartPose.offset(0F, -3.2F, 0F));
        PartDefinition p_sword_r_b1 = p_sword_r_b0.addOrReplaceChild("sword_r_b1", CubeListBuilder.create()
                .texOffs(230, 44).addBox(-0.5F, -3.5833F, -1.088F, 1F, 4F, 2F, new CubeDeformation(-0.23F, -0.4167F, -0.208F))
                .texOffs(214, 51).addBox(-0.5F, -3.5833F, -0.375F, 1F, 4F, 1F, new CubeDeformation(-0.14F, -0.3767F, -0.275F)),
                PartPose.offsetAndRotation(0F, -3.1067F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_r_b2 = p_sword_r_b1.addOrReplaceChild("sword_r_b2", CubeListBuilder.create()
                .texOffs(237, 44).addBox(-0.5F, -3.5833F, -1.081F, 1F, 4F, 2F, new CubeDeformation(-0.23F, -0.4167F, -0.271F))
                .texOffs(219, 51).addBox(-0.5F, -3.5833F, -0.375F, 1F, 4F, 1F, new CubeDeformation(-0.14F, -0.3767F, -0.275F)),
                PartPose.offsetAndRotation(0F, -3.1067F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_r_b3 = p_sword_r_b2.addOrReplaceChild("sword_r_b3", CubeListBuilder.create()
                .texOffs(244, 44).addBox(-0.5F, -3.5833F, -1.074F, 1F, 4F, 2F, new CubeDeformation(-0.23F, -0.4167F, -0.334F))
                .texOffs(224, 51).addBox(-0.5F, -3.5833F, -0.375F, 1F, 4F, 1F, new CubeDeformation(-0.14F, -0.3767F, -0.275F)),
                PartPose.offsetAndRotation(0F, -3.1067F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_r_b4 = p_sword_r_b3.addOrReplaceChild("sword_r_b4", CubeListBuilder.create()
                .texOffs(0, 51).addBox(-0.5F, -3.5833F, -1.067F, 1F, 4F, 2F, new CubeDeformation(-0.23F, -0.4167F, -0.397F))
                .texOffs(229, 51).addBox(-0.5F, -3.5833F, -0.375F, 1F, 4F, 1F, new CubeDeformation(-0.14F, -0.3767F, -0.275F)),
                PartPose.offsetAndRotation(0F, -3.1067F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_r_b5 = p_sword_r_b4.addOrReplaceChild("sword_r_b5", CubeListBuilder.create()
                .texOffs(7, 51).addBox(-0.5F, -3.5833F, -1.06F, 1F, 4F, 2F, new CubeDeformation(-0.23F, -0.4167F, -0.46F))
                .texOffs(234, 51).addBox(-0.5F, -3.5833F, -0.375F, 1F, 4F, 1F, new CubeDeformation(-0.14F, -0.3767F, -0.275F)),
                PartPose.offsetAndRotation(0F, -3.1067F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_r_tip = p_sword_r_b5.addOrReplaceChild("sword_r_tip", CubeListBuilder.create()
                .texOffs(173, 64).addBox(-0.5F, -1.55F, -0.525F, 1F, 2F, 1F, new CubeDeformation(-0.26F, -0.45F, -0.025F))
                .texOffs(177, 69).addBox(-0.5F, -2F, -0.4F, 1F, 1F, 1F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -3.1167F, 0F, -0.0524F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(212, 0).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(93, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.1F))
                .texOffs(17, 27).addBox(-2F, 0.9F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(208, 36).addBox(-2F, -1.05F, -1.85F, 4F, 2F, 4F, new CubeDeformation(-0.1F, -0.05F, -0.05F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(107, 44).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.02F))
                .texOffs(225, 36).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.25F, -0.3F, -0.25F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_sword_l = p_weapon_l.addOrReplaceChild("sword_l", CubeListBuilder.create()
                .texOffs(84, 36).addBox(-1F, -2.4F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.48F, 0F, -0.42F))
                .texOffs(98, 64).addBox(-1F, 2.4F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.38F, -0.1F, -0.3F))
                .texOffs(21, 58).addBox(-1F, -3.3F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.15F, 0F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sword_l_swan = p_sword_l.addOrReplaceChild("sword_l_swan", CubeListBuilder.create()
                .texOffs(178, 64).addBox(-0.5F, -0.2F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.2F, 0F))
                .texOffs(152, 58).addBox(-0.5F, 0.7F, -1.35F, 1F, 2F, 2F, new CubeDeformation(0F, -0.5F, -0.11F))
                .texOffs(182, 69).addBox(-0.5F, 1.25F, -2.05F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.25F, -0.05F)),
                PartPose.offsetAndRotation(0F, 3.2F, 0F, 0.4189F, 0F, 0F));
        PartDefinition p_sword_l_g0a = p_sword_l.addOrReplaceChild("sword_l_g0a", CubeListBuilder.create()
                .texOffs(239, 51).addBox(-0.5F, -3.76F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.24F, -0.025F))
                .texOffs(187, 69).addBox(-0.5F, -4.416F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.016F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, -0.7F, 0.9076F, 0F, 0F));
        PartDefinition p_sword_l_g0b = p_sword_l.addOrReplaceChild("sword_l_g0b", CubeListBuilder.create()
                .texOffs(244, 51).addBox(-0.5F, -3.76F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.24F, -0.025F))
                .texOffs(192, 69).addBox(-0.5F, -4.416F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.016F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, 0.7F, -0.9076F, 0F, 0F));
        PartDefinition p_sword_l_g1a = p_sword_l.addOrReplaceChild("sword_l_g1a", CubeListBuilder.create()
                .texOffs(249, 51).addBox(-0.5F, -3.52F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.48F, -0.025F))
                .texOffs(197, 69).addBox(-0.5F, -3.882F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.082F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, -0.7F, 1.2566F, 0F, 0F));
        PartDefinition p_sword_l_g1b = p_sword_l.addOrReplaceChild("sword_l_g1b", CubeListBuilder.create()
                .texOffs(0, 58).addBox(-0.5F, -3.52F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, -0.48F, -0.025F))
                .texOffs(202, 69).addBox(-0.5F, -3.882F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.082F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, 0.7F, -1.2566F, 0F, 0F));
        PartDefinition p_sword_l_g2a = p_sword_l.addOrReplaceChild("sword_l_g2a", CubeListBuilder.create()
                .texOffs(24, 64).addBox(-0.5F, -2.7F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.025F))
                .texOffs(207, 69).addBox(-0.5F, -3.17F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.17F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, -0.7F, 1.6406F, 0F, 0F));
        PartDefinition p_sword_l_g2b = p_sword_l.addOrReplaceChild("sword_l_g2b", CubeListBuilder.create()
                .texOffs(29, 64).addBox(-0.5F, -2.7F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.025F))
                .texOffs(212, 69).addBox(-0.5F, -3.17F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.345F, -0.17F, -0.12F)),
                PartPose.offsetAndRotation(0F, -2.8F, 0.7F, -1.6406F, 0F, 0F));
        PartDefinition p_sword_l_b0 = p_sword_l.addOrReplaceChild("sword_l_b0", CubeListBuilder.create()
                .texOffs(133, 51).addBox(-0.5F, -2.9167F, -1.095F, 1F, 3F, 2F, new CubeDeformation(-0.23F, -0.0833F, -0.145F))
                .texOffs(34, 64).addBox(-0.5F, -2.9167F, -0.375F, 1F, 3F, 1F, new CubeDeformation(-0.14F, -0.0433F, -0.275F)),
                PartPose.offset(0F, -3.2F, 0F));
        PartDefinition p_sword_l_b1 = p_sword_l_b0.addOrReplaceChild("sword_l_b1", CubeListBuilder.create()
                .texOffs(140, 51).addBox(-0.5F, -2.9167F, -1.088F, 1F, 3F, 2F, new CubeDeformation(-0.23F, -0.0833F, -0.208F))
                .texOffs(39, 64).addBox(-0.5F, -2.9167F, -0.375F, 1F, 3F, 1F, new CubeDeformation(-0.14F, -0.0433F, -0.275F)),
                PartPose.offsetAndRotation(0F, -2.7733F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_l_b2 = p_sword_l_b1.addOrReplaceChild("sword_l_b2", CubeListBuilder.create()
                .texOffs(147, 51).addBox(-0.5F, -2.9167F, -1.081F, 1F, 3F, 2F, new CubeDeformation(-0.23F, -0.0833F, -0.271F))
                .texOffs(44, 64).addBox(-0.5F, -2.9167F, -0.375F, 1F, 3F, 1F, new CubeDeformation(-0.14F, -0.0433F, -0.275F)),
                PartPose.offsetAndRotation(0F, -2.7733F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_l_b3 = p_sword_l_b2.addOrReplaceChild("sword_l_b3", CubeListBuilder.create()
                .texOffs(154, 51).addBox(-0.5F, -2.9167F, -1.074F, 1F, 3F, 2F, new CubeDeformation(-0.23F, -0.0833F, -0.334F))
                .texOffs(49, 64).addBox(-0.5F, -2.9167F, -0.375F, 1F, 3F, 1F, new CubeDeformation(-0.14F, -0.0433F, -0.275F)),
                PartPose.offsetAndRotation(0F, -2.7733F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_l_b4 = p_sword_l_b3.addOrReplaceChild("sword_l_b4", CubeListBuilder.create()
                .texOffs(161, 51).addBox(-0.5F, -2.9167F, -1.067F, 1F, 3F, 2F, new CubeDeformation(-0.23F, -0.0833F, -0.397F))
                .texOffs(54, 64).addBox(-0.5F, -2.9167F, -0.375F, 1F, 3F, 1F, new CubeDeformation(-0.14F, -0.0433F, -0.275F)),
                PartPose.offsetAndRotation(0F, -2.7733F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_l_b5 = p_sword_l_b4.addOrReplaceChild("sword_l_b5", CubeListBuilder.create()
                .texOffs(168, 51).addBox(-0.5F, -2.9167F, -1.06F, 1F, 3F, 2F, new CubeDeformation(-0.23F, -0.0833F, -0.46F))
                .texOffs(59, 64).addBox(-0.5F, -2.9167F, -0.375F, 1F, 3F, 1F, new CubeDeformation(-0.14F, -0.0433F, -0.275F)),
                PartPose.offsetAndRotation(0F, -2.7733F, 0F, -0.0454F, 0F, 0F));
        PartDefinition p_sword_l_tip = p_sword_l_b5.addOrReplaceChild("sword_l_tip", CubeListBuilder.create()
                .texOffs(183, 64).addBox(-0.5F, -1.55F, -0.525F, 1F, 2F, 1F, new CubeDeformation(-0.26F, -0.45F, -0.025F))
                .texOffs(217, 69).addBox(-0.5F, -2F, -0.4F, 1F, 1F, 1F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2.7833F, 0F, -0.0524F, 0F, 0F));
        PartDefinition p_wrap_arm = p_arm_l.addOrReplaceChild("wrap_arm", CubeListBuilder.create()
                .texOffs(182, 27).addBox(-2F, 0.6F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.15F, 0F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_r = p_shoulder_r.addOrReplaceChild("plate_shoulder_r", CubeListBuilder.create()
                .texOffs(212, 17).addBox(-2.8F, -2.75F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.3F, -0.25F, 0F))
                .texOffs(28, 36).addBox(-2.9F, -2.4F, -2F, 1F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sw0 = p_plate_shoulder_r.addOrReplaceChild("sw0", CubeListBuilder.create()
                .texOffs(70, 27).addBox(-0.5F, -5.96F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.29F, -0.04F, -0.15F))
                .texOffs(159, 58).addBox(-0.5F, -7.586F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3698F, -0.186F, -0.32F)),
                PartPose.offsetAndRotation(-2.3F, -1.7F, 1.5F, -1.7453F, 0F, 0.1396F));
        PartDefinition p_sw1 = p_plate_shoulder_r.addOrReplaceChild("sw1", CubeListBuilder.create()
                .texOffs(77, 27).addBox(-0.5F, -5.8F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.29F, -0.2F, -0.15F))
                .texOffs(166, 58).addBox(-0.5F, -7.23F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3698F, -0.23F, -0.32F)),
                PartPose.offsetAndRotation(-2.42F, -1.2F, 0.95F, -2.0246F, 0F, 0.1396F));
        PartDefinition p_sw2 = p_plate_shoulder_r.addOrReplaceChild("sw2", CubeListBuilder.create()
                .texOffs(121, 36).addBox(-0.5F, -4.98F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.29F, -0.02F, -0.15F))
                .texOffs(173, 58).addBox(-0.5F, -6.518F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3698F, -0.318F, -0.32F)),
                PartPose.offsetAndRotation(-2.54F, -0.7F, 0.4F, -2.3038F, 0F, 0.1396F));
        PartDefinition p_sw3 = p_plate_shoulder_r.addOrReplaceChild("sw3", CubeListBuilder.create()
                .texOffs(128, 36).addBox(-0.5F, -4.58F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.29F, -0.42F, -0.15F))
                .texOffs(180, 58).addBox(-0.5F, -5.628F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3698F, -0.428F, -0.32F)),
                PartPose.offsetAndRotation(-2.66F, -0.2F, -0.15F, -2.5831F, 0F, 0.1396F));
        PartDefinition p_sw4 = p_plate_shoulder_r.addOrReplaceChild("sw4", CubeListBuilder.create()
                .texOffs(14, 51).addBox(-0.5F, -3.6F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.29F, -0.4F, -0.15F))
                .texOffs(135, 64).addBox(-0.5F, -4.06F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3698F, -0.06F, -0.32F)),
                PartPose.offsetAndRotation(-2.78F, 0.3F, -0.7F, -2.8623F, 0F, 0.1396F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_plate_shoulder_l = p_shoulder_l.addOrReplaceChild("plate_shoulder_l", CubeListBuilder.create()
                .texOffs(233, 17).addBox(-2.2F, -2.55F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(163, 27).addBox(-1.1F, -0.2F, -2.5F, 4F, 2F, 5F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plate_chest = p_chest.addOrReplaceChild("plate_chest", CubeListBuilder.create()
                .texOffs(77, 0).addBox(-4.5F, -5.7F, -2.5F, 9F, 6F, 5F, new CubeDeformation(-0.34F, -0.04F, -0.04F))
                .texOffs(0, 44).addBox(-3.5F, -5.1F, -3.2F, 7F, 5F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(56, 69).addBox(-2.465F, -5.235F, -3.705F, 2F, 1F, 1F, new CubeDeformation(-0.445F, -0.315F, -0.245F))
                .texOffs(222, 69).addBox(-2.52F, -4.865F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.13F, -0.315F, -0.245F))
                .texOffs(227, 69).addBox(-1.965F, -4.865F, -3.725F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.225F))
                .texOffs(52, 51).addBox(-1.595F, -5.015F, -3.705F, 1F, 5F, 1F, new CubeDeformation(-0.315F, -0.465F, -0.245F))
                .texOffs(188, 64).addBox(-1.225F, -4.625F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.075F, -0.245F))
                .texOffs(232, 69).addBox(-2.89F, -4.495F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.13F, -0.315F, -0.245F))
                .texOffs(237, 69).addBox(-1.965F, -4.495F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.245F))
                .texOffs(242, 69).addBox(-0.855F, -3.94F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.13F, -0.245F))
                .texOffs(64, 64).addBox(1.735F, -3.83F, -3.705F, 1F, 3F, 1F, new CubeDeformation(-0.315F, -0.02F, -0.245F))
                .texOffs(187, 58).addBox(0.495F, -3.83F, -3.705F, 2F, 3F, 1F, new CubeDeformation(-0.445F, -0.39F, -0.245F))
                .texOffs(247, 69).addBox(2.475F, -3.57F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.13F, -0.245F))
                .texOffs(69, 64).addBox(-1.965F, -3.46F, -3.705F, 1F, 3F, 1F, new CubeDeformation(-0.315F, -0.39F, -0.245F))
                .texOffs(193, 64).addBox(0.255F, -3.33F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.26F, -0.245F))
                .texOffs(198, 64).addBox(2.105F, -3.145F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.075F, -0.245F))
                .texOffs(203, 64).addBox(-0.115F, -3.145F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.445F, -0.245F))
                .texOffs(208, 64).addBox(-2.335F, -2.775F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.445F, -0.245F))
                .texOffs(252, 69).addBox(-0.485F, -2.645F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.245F))
                .texOffs(213, 64).addBox(-1.04F, -2.22F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.13F, -0.26F, -0.245F))
                .texOffs(0, 72).addBox(-0.485F, -2.275F, -3.635F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.315F))
                .texOffs(5, 72).addBox(2.475F, -2.275F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.245F))
                .texOffs(218, 64).addBox(-0.485F, -2.035F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.445F, -0.245F))
                .texOffs(10, 72).addBox(0.07F, -1.905F, -3.635F, 1F, 1F, 1F, new CubeDeformation(-0.13F, -0.315F, -0.315F))
                .texOffs(15, 72).addBox(0.07F, -1.35F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.13F, -0.13F, -0.245F))
                .texOffs(63, 69).addBox(0.495F, -1.535F, -3.635F, 2F, 1F, 1F, new CubeDeformation(-0.445F, -0.315F, -0.315F))
                .texOffs(70, 69).addBox(0.495F, -1.165F, -3.705F, 2F, 1F, 1F, new CubeDeformation(-0.445F, -0.315F, -0.245F))
                .texOffs(111, 27).addBox(-4F, -0.25F, -2.5F, 8F, 2F, 5F, new CubeDeformation(-0.35F, -0.25F, -0.2F))
                .texOffs(138, 27).addBox(-3.5F, 1.05F, -2.5F, 7F, 2F, 5F, new CubeDeformation(0F, -0.25F, -0.16F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_ruff = p_chest.addOrReplaceChild("ruff", CubeListBuilder.create()
                .texOffs(147, 36).addBox(-4.5F, -1.05F, -0.8F, 9F, 2F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.2F))
                .texOffs(51, 44).addBox(-4.65F, -0.9F, -3.4F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(66, 44).addBox(1.65F, -0.9F, -3.4F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(142, 64).addBox(-1F, -0.55F, -3.35F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.15F, -0.05F))
                .texOffs(20, 72).addBox(-0.5F, -0.05F, -3.9F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.3F)),
                PartPose.offset(0F, -6.7F, 0F));
        PartDefinition p_rf_r0 = p_ruff.addOrReplaceChild("rf_r0", CubeListBuilder.create()
                .texOffs(194, 58).addBox(-1F, -2.7F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.3F, -0.32F))
                .texOffs(25, 72).addBox(-0.5F, -3.17F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.17F, -0.356F)),
                PartPose.offsetAndRotation(-1.6F, 0.4F, -2.5F, 2.9322F, 0F, -0.2793F));
        PartDefinition p_rf_r1 = p_ruff.addOrReplaceChild("rf_r1", CubeListBuilder.create()
                .texOffs(201, 58).addBox(-1F, -2.78F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.22F, -0.32F))
                .texOffs(30, 72).addBox(-0.5F, -3.348F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.148F, -0.356F)),
                PartPose.offsetAndRotation(-2.6F, 0.4F, -1.6F, 2.8274F, 0F, -0.5061F));
        PartDefinition p_rf_r2 = p_ruff.addOrReplaceChild("rf_r2", CubeListBuilder.create()
                .texOffs(208, 58).addBox(-1F, -2.86F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.14F, -0.32F))
                .texOffs(35, 72).addBox(-0.5F, -3.526F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.126F, -0.356F)),
                PartPose.offsetAndRotation(-3.6F, 0.4F, -0.7F, 2.7227F, 0F, -0.733F));
        PartDefinition p_rf_r3 = p_ruff.addOrReplaceChild("rf_r3", CubeListBuilder.create()
                .texOffs(215, 58).addBox(-1F, -2.94F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.06F, -0.32F))
                .texOffs(40, 72).addBox(-0.5F, -3.704F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.104F, -0.356F)),
                PartPose.offsetAndRotation(-4.6F, 0.4F, 0.2F, 2.618F, 0F, -0.9599F));
        PartDefinition p_rf_l0 = p_ruff.addOrReplaceChild("rf_l0", CubeListBuilder.create()
                .texOffs(222, 58).addBox(-1F, -2.7F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.3F, -0.32F))
                .texOffs(45, 72).addBox(-0.5F, -3.17F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.17F, -0.356F)),
                PartPose.offsetAndRotation(1.6F, 0.4F, -2.5F, 2.9322F, 0F, 0.2793F));
        PartDefinition p_rf_l1 = p_ruff.addOrReplaceChild("rf_l1", CubeListBuilder.create()
                .texOffs(229, 58).addBox(-1F, -2.78F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.22F, -0.32F))
                .texOffs(50, 72).addBox(-0.5F, -3.348F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.148F, -0.356F)),
                PartPose.offsetAndRotation(2.6F, 0.4F, -1.6F, 2.8274F, 0F, 0.5061F));
        PartDefinition p_rf_l2 = p_ruff.addOrReplaceChild("rf_l2", CubeListBuilder.create()
                .texOffs(236, 58).addBox(-1F, -2.86F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.14F, -0.32F))
                .texOffs(55, 72).addBox(-0.5F, -3.526F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.126F, -0.356F)),
                PartPose.offsetAndRotation(3.6F, 0.4F, -0.7F, 2.7227F, 0F, 0.733F));
        PartDefinition p_rf_l3 = p_ruff.addOrReplaceChild("rf_l3", CubeListBuilder.create()
                .texOffs(243, 58).addBox(-1F, -2.94F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.06F, -0.32F))
                .texOffs(60, 72).addBox(-0.5F, -3.704F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.104F, -0.356F)),
                PartPose.offsetAndRotation(4.6F, 0.4F, 0.2F, 2.618F, 0F, 0.9599F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(176, 0).addBox(-5F, -0.4F, -0.15F, 10F, 9F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(0F, -6F, 2.6F, 0.1047F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-5F, -0.3F, -0.15F, 10F, 8F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.17F))
                .texOffs(77, 69).addBox(1.25F, -1.85F, 0.255F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(65, 72).addBox(2.5F, -1.35F, 0.255F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.395F))
                .texOffs(142, 36).addBox(1.25F, -1.35F, 0.255F, 1F, 6F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(74, 64).addBox(0.75F, -1.35F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(70, 72).addBox(3F, -0.85F, 0.255F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.395F))
                .texOffs(75, 72).addBox(1.75F, -0.85F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(80, 72).addBox(0.25F, -0.1F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(5, 58).addBox(-3.25F, -0.1F, 0.255F, 1F, 4F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(250, 58).addBox(-2.75F, 0.4F, 0.255F, 2F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(85, 72).addBox(-4.25F, 0.4F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(79, 64).addBox(1.75F, 0.9F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(223, 64).addBox(-1.25F, 0.9F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(84, 64).addBox(-3.75F, 0.65F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(228, 64).addBox(-0.75F, 1.15F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(233, 64).addBox(2.25F, 1.65F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(90, 72).addBox(-0.25F, 1.65F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(238, 64).addBox(0.5F, 2.4F, 0.255F, 1F, 2F, 1F, new CubeDeformation(0F, 0F, -0.395F))
                .texOffs(95, 72).addBox(-0.25F, 2.15F, 0.215F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.435F))
                .texOffs(100, 72).addBox(-4.25F, 2.15F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(243, 64).addBox(-0.25F, 2.65F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(105, 72).addBox(-1F, 2.65F, 0.215F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.435F))
                .texOffs(110, 72).addBox(-1F, 3.4F, 0.255F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.395F))
                .texOffs(84, 69).addBox(-2.75F, 3.15F, 0.215F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.435F))
                .texOffs(91, 69).addBox(-2.75F, 3.65F, 0.255F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(175, 51).addBox(-5.1667F, -0.333F, -0.2F, 2F, 4F, 1F, new CubeDeformation(-0.1667F, -0.233F, -0.18F))
                .texOffs(21, 51).addBox(-3.5F, -0.4121F, -0.08F, 2F, 5F, 1F, new CubeDeformation(-0.1667F, -0.3121F, -0.18F))
                .texOffs(28, 51).addBox(-1.8333F, -0.1889F, -0.2F, 2F, 5F, 1F, new CubeDeformation(-0.1667F, -0.0889F, -0.18F))
                .texOffs(135, 36).addBox(-0.1667F, -0.588F, -0.08F, 2F, 6F, 1F, new CubeDeformation(-0.1667F, -0.488F, -0.18F))
                .texOffs(35, 51).addBox(1.5F, -0.5049F, -0.2F, 2F, 5F, 1F, new CubeDeformation(-0.1667F, -0.4049F, -0.18F))
                .texOffs(182, 51).addBox(3.1667F, -0.2239F, -0.08F, 2F, 4F, 1F, new CubeDeformation(-0.1667F, -0.1239F, -0.18F)),
                PartPose.offsetAndRotation(0F, 7.2F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(225, 0).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.35F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(106, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.2F))
                .texOffs(17, 44).addBox(-2F, -2.25F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.35F, -0.05F))
                .texOffs(132, 17).addBox(-1.5F, -1.75F, -2.7F, 3F, 7F, 2F, new CubeDeformation(-0.05F, -0.25F, -0.5F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(199, 27).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.45F, -0.4F, -0.3F))
                .texOffs(93, 51).addBox(-1.5F, -0.15F, -4.1F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.31F, -0.4F))
                .texOffs(98, 69).addBox(-1F, 0.54F, -4.5F, 2F, 1F, 1F, new CubeDeformation(0F, -0.06F, 0F))
                .texOffs(149, 64).addBox(-0.5F, -0.7F, 1.25F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.35F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(238, 0).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.35F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(119, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.2F))
                .texOffs(34, 44).addBox(-2F, -2.25F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.05F, -0.35F, -0.05F))
                .texOffs(143, 17).addBox(-1.5F, -1.75F, -2.7F, 3F, 7F, 2F, new CubeDeformation(-0.05F, -0.25F, -0.5F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(216, 27).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.45F, -0.4F, -0.3F))
                .texOffs(106, 51).addBox(-1.5F, -0.15F, -4.1F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.31F, -0.4F))
                .texOffs(105, 69).addBox(-1F, 0.54F, -4.5F, 2F, 1F, 1F, new CubeDeformation(0F, -0.06F, 0F))
                .texOffs(156, 64).addBox(-0.5F, -0.7F, 1.25F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.35F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(233, 27).addBox(-3.5F, -0.3F, -0.5F, 7F, 6F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.18F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create()
                .texOffs(120, 44).addBox(-3.875F, -0.4F, -0.5F, 4F, 5F, 1F, new CubeDeformation(-0.375F, -0.4F, -0.17F))
                .texOffs(131, 44).addBox(-0.125F, -0.4F, -0.5F, 4F, 5F, 1F, new CubeDeformation(-0.375F, -0.4F, -0.17F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(0, 36).addBox(-3.5F, -0.3F, -0.5F, 7F, 6F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.18F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create()
                .texOffs(142, 44).addBox(-3.875F, -0.4F, -0.5F, 4F, 5F, 1F, new CubeDeformation(-0.375F, -0.4F, -0.17F))
                .texOffs(153, 44).addBox(-0.125F, -0.4F, -0.5F, 4F, 5F, 1F, new CubeDeformation(-0.375F, -0.4F, -0.17F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(47, 0).addBox(-0.5F, -0.5F, -3F, 1F, 7F, 6F, new CubeDeformation(-0.18F, -0.1F, -0.4F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(62, 0).addBox(-0.5F, -0.5F, -3F, 1F, 7F, 6F, new CubeDeformation(-0.18F, -0.1F, -0.4F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_sheath_r = p_hips.addOrReplaceChild("sheath_r", CubeListBuilder.create()
                .texOffs(33, 0).addBox(-0.5F, -0.8F, -1F, 1F, 12F, 2F, new CubeDeformation(-0.05F, -0.2F, -0.2F))
                .texOffs(50, 58).addBox(-1F, -1.2F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.05F))
                .texOffs(0, 64).addBox(-0.5F, 10.2F, -1F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(-4.2F, -0.2F, 0.4F, 0.6632F, -0.1047F, 0.0698F));
        PartDefinition p_sheath_l = p_hips.addOrReplaceChild("sheath_l", CubeListBuilder.create()
                .texOffs(40, 0).addBox(-0.5F, -0.8F, -1F, 1F, 12F, 2F, new CubeDeformation(-0.05F, -0.2F, -0.2F))
                .texOffs(59, 58).addBox(-1F, -1.2F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.05F))
                .texOffs(7, 64).addBox(-0.5F, 10.2F, -1F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(4.2F, -0.2F, 0.4F, 0.6632F, 0.1047F, -0.0698F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
