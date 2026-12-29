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
                .texOffs(125, 51).addBox(-1.5F, -1.8F, -3.2F, 3F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.2F))
                .texOffs(84, 75).addBox(-0.5F, -0.8F, -3.6F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(153, 0).addBox(-3.5F, -5.2F, -2F, 7F, 6F, 4F, new CubeDeformation(-0.3F, -0.4F, -0.1F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(106, 0).addBox(-4F, -7F, -2F, 8F, 7F, 4F, new CubeDeformation(-0.18F, 0.02F, 0.02F))
                .texOffs(49, 51).addBox(-3.5F, -6F, -2.7F, 7F, 4F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.2F))
                .texOffs(30, 51).addBox(-2.5F, -7.95F, -2F, 5F, 1F, 4F, new CubeDeformation(-0.3F, -0.05F, -0.3F))
                .texOffs(89, 75).addBox(-0.5F, -6.4F, -3.075F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(94, 75).addBox(-0.5F, -5F, -3.075F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(99, 75).addBox(-0.5F, -3.6F, -3.075F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(104, 75).addBox(-0.5F, -2.2F, -3.075F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(81, 44).addBox(-1.5F, -1.85F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.2F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(144, 63).addBox(-0.5F, -4.4F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.1F, -0.1F))
                .texOffs(161, 51).addBox(-4.1F, -4.65F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.05F, -0.35F))
                .texOffs(131, 0).addBox(-3.975F, -7.5F, -0.7F, 1F, 7F, 4F, new CubeDeformation(-0.025F, -0.26F, -0.3F))
                .texOffs(34, 27).addBox(-3.7F, -7.3F, -3.95F, 1F, 4F, 4F, new CubeDeformation(0F, -0.1F, -0.35F))
                .texOffs(168, 51).addBox(3.1F, -4.65F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.05F, -0.35F))
                .texOffs(142, 0).addBox(2.975F, -7.5F, -0.7F, 1F, 7F, 4F, new CubeDeformation(-0.025F, -0.26F, -0.3F))
                .texOffs(45, 27).addBox(2.7F, -7.3F, -3.95F, 1F, 4F, 4F, new CubeDeformation(0F, -0.1F, -0.35F))
                .texOffs(154, 17).addBox(-4F, -7.875F, -3.6F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.125F, -0.1F))
                .texOffs(23, 17).addBox(-3.5F, -7.55F, 2.2F, 7F, 7F, 2F, new CubeDeformation(0F, -0.25F, -0.4F)),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_brow_r = p_head.addOrReplaceChild("brow_r", CubeListBuilder.create()
                .texOffs(208, 71).addBox(-1.5F, -0.515F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.265F, -0.275F)),
                PartPose.offsetAndRotation(-1.8F, -4.75F, -3.42F, 0F, 0F, 0.0873F));
        PartDefinition p_lock_r = p_head.addOrReplaceChild("lock_r", CubeListBuilder.create()
                .texOffs(251, 44).addBox(-0.5F, -0.4F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.05F)),
                PartPose.offsetAndRotation(-3.25F, -3.6F, -3F, 0F, 0F, 0.0698F));
        PartDefinition p_brow_l = p_head.addOrReplaceChild("brow_l", CubeListBuilder.create()
                .texOffs(217, 71).addBox(-1.5F, -0.515F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.265F, -0.275F)),
                PartPose.offsetAndRotation(1.8F, -4.75F, -3.42F, 0F, 0F, -0.0873F));
        PartDefinition p_lock_l = p_head.addOrReplaceChild("lock_l", CubeListBuilder.create()
                .texOffs(0, 51).addBox(-0.5F, -0.4F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.05F)),
                PartPose.offsetAndRotation(3.25F, -3.6F, -3F, 0F, 0F, -0.0698F));
        PartDefinition p_ponytail = p_head.addOrReplaceChild("ponytail", CubeListBuilder.create()
                .texOffs(134, 51).addBox(-1F, -0.95F, -0.75F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.35F, -0.15F))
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
                .texOffs(170, 71).addBox(-4F, -0.65F, -4.025F, 8F, 1F, 1F, new CubeDeformation(-0.4F, 0.03F, -0.175F))
                .texOffs(42, 17).addBox(-3.925F, -0.65F, -4F, 1F, 1F, 8F, new CubeDeformation(-0.175F, -0.01F, -0.3F))
                .texOffs(61, 17).addBox(2.925F, -0.65F, -4F, 1F, 1F, 8F, new CubeDeformation(-0.175F, -0.01F, -0.3F))
                .texOffs(189, 71).addBox(-4F, -0.65F, 3.025F, 8F, 1F, 1F, new CubeDeformation(-0.4F, -0.05F, -0.075F))
                .texOffs(175, 51).addBox(-1F, -1.95F, -4.325F, 2F, 3F, 1F, new CubeDeformation(-0.3F, -0.45F, -0.175F))
                .texOffs(109, 75).addBox(-0.5F, -1F, -4.725F, 1F, 1F, 1F, new CubeDeformation(-0.1F, 0F, -0.325F)),
                PartPose.offset(0F, -5.9F, 0F));
        PartDefinition p_wing_r = p_crown.addOrReplaceChild("wing_r", CubeListBuilder.create()
                .texOffs(182, 51).addBox(-0.5F, -1F, -0.9F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(-3.9F, -0.2F, -1.4F, 0F, -0.1745F, -0.1571F));
        PartDefinition p_wq_r0 = p_wing_r.addOrReplaceChild("wq_r0", CubeListBuilder.create()
                .texOffs(56, 27).addBox(-0.5F, -5.64F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.33F, -0.36F, -0.325F))
                .texOffs(189, 51).addBox(-0.5F, -6.874F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.274F, -0.46F)),
                PartPose.offsetAndRotation(-0.48F, 0F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_wq_r1 = p_wing_r.addOrReplaceChild("wq_r1", CubeListBuilder.create()
                .texOffs(75, 36).addBox(-0.5F, -4.98F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.33F, -0.02F, -0.325F))
                .texOffs(196, 51).addBox(-0.5F, -6.518F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.318F, -0.46F)),
                PartPose.offsetAndRotation(-0.36F, 0.1F, 0.25F, -0.6981F, 0F, 0F));
        PartDefinition p_wq_r2 = p_wing_r.addOrReplaceChild("wq_r2", CubeListBuilder.create()
                .texOffs(82, 36).addBox(-0.5F, -4.66F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.33F, -0.34F, -0.325F))
                .texOffs(203, 51).addBox(-0.5F, -5.806F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.406F, -0.46F)),
                PartPose.offsetAndRotation(-0.24F, 0.2F, 0.5F, -0.9774F, 0F, 0F));
        PartDefinition p_wq_r3 = p_wing_r.addOrReplaceChild("wq_r3", CubeListBuilder.create()
                .texOffs(209, 44).addBox(-0.5F, -3.76F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.33F, -0.24F, -0.325F))
                .texOffs(18, 63).addBox(-0.5F, -4.416F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3946F, -0.016F, -0.46F)),
                PartPose.offsetAndRotation(-0.12F, 0.3F, 0.75F, -1.2566F, 0F, 0F));
        PartDefinition p_wq_r4 = p_wing_r.addOrReplaceChild("wq_r4", CubeListBuilder.create()
                .texOffs(92, 51).addBox(-0.5F, -2.82F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.33F, -0.18F, -0.325F))
                .texOffs(25, 63).addBox(-0.5F, -3.437F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3946F, -0.137F, -0.46F)),
                PartPose.offsetAndRotation(0F, 0.4F, 1F, -1.5708F, 0F, 0F));
        PartDefinition p_wing_l = p_crown.addOrReplaceChild("wing_l", CubeListBuilder.create()
                .texOffs(210, 51).addBox(-0.5F, -1F, -0.9F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(3.9F, -0.2F, -1.4F, 0F, 0.1745F, 0.1571F));
        PartDefinition p_wq_l0 = p_wing_l.addOrReplaceChild("wq_l0", CubeListBuilder.create()
                .texOffs(63, 27).addBox(-0.5F, -5.64F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.33F, -0.36F, -0.325F))
                .texOffs(217, 51).addBox(-0.5F, -6.874F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.274F, -0.46F)),
                PartPose.offsetAndRotation(0.48F, 0F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_wq_l1 = p_wing_l.addOrReplaceChild("wq_l1", CubeListBuilder.create()
                .texOffs(89, 36).addBox(-0.5F, -4.98F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.33F, -0.02F, -0.325F))
                .texOffs(224, 51).addBox(-0.5F, -6.518F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.318F, -0.46F)),
                PartPose.offsetAndRotation(0.36F, 0.1F, 0.25F, -0.6981F, 0F, 0F));
        PartDefinition p_wq_l2 = p_wing_l.addOrReplaceChild("wq_l2", CubeListBuilder.create()
                .texOffs(96, 36).addBox(-0.5F, -4.66F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.33F, -0.34F, -0.325F))
                .texOffs(231, 51).addBox(-0.5F, -5.806F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3946F, -0.406F, -0.46F)),
                PartPose.offsetAndRotation(0.24F, 0.2F, 0.5F, -0.9774F, 0F, 0F));
        PartDefinition p_wq_l3 = p_wing_l.addOrReplaceChild("wq_l3", CubeListBuilder.create()
                .texOffs(216, 44).addBox(-0.5F, -3.76F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.33F, -0.24F, -0.325F))
                .texOffs(32, 63).addBox(-0.5F, -4.416F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3946F, -0.016F, -0.46F)),
                PartPose.offsetAndRotation(0.12F, 0.3F, 0.75F, -1.2566F, 0F, 0F));
        PartDefinition p_wq_l4 = p_wing_l.addOrReplaceChild("wq_l4", CubeListBuilder.create()
                .texOffs(99, 51).addBox(-0.5F, -2.82F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.33F, -0.18F, -0.325F))
                .texOffs(39, 63).addBox(-0.5F, -3.437F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3946F, -0.137F, -0.46F)),
                PartPose.offsetAndRotation(0F, 0.4F, 1F, -1.5708F, 0F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(199, 0).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(80, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.1F))
                .texOffs(0, 27).addBox(-2F, 0.9F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(176, 36).addBox(-2F, -1.05F, -1.85F, 4F, 2F, 4F, new CubeDeformation(-0.1F, -0.05F, -0.05F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(94, 44).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.02F))
                .texOffs(193, 36).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.25F, -0.3F, -0.25F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_sword_r = p_weapon_r.addOrReplaceChild("sword_r", CubeListBuilder.create()
                .texOffs(124, 36).addBox(-0.5F, -2.95F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.148F, -0.45F, -0.148F))
                .texOffs(5, 51).addBox(-0.5F, -2.5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.101F, -0.2F, -0.101F))
                .texOffs(46, 63).addBox(-0.5F, 2.075F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2168F, -0.325F, -0.3163F))
                .texOffs(226, 71).addBox(-1F, 2.075F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3163F, -0.337F, -0.2168F))
                .texOffs(53, 63).addBox(-0.5F, -3.225F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2015F, -0.275F, -0.2794F))
                .texOffs(233, 71).addBox(-1F, -3.225F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2794F, -0.287F, -0.2015F))
                .texOffs(60, 63).addBox(-0.5F, -3.65F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.08F, -0.05F, -0.05F))
                .texOffs(114, 75).addBox(-0.5F, -3.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(0F, -0.3F, -0.16F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sword_r_o = p_sword_r.addOrReplaceChild("sword_r_o", CubeListBuilder.create()
                .texOffs(129, 36).addBox(-0.5F, -2.95F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.148F, -0.462F, -0.148F))
                .texOffs(10, 51).addBox(-0.5F, -2.5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.101F, -0.212F, -0.101F))
                .texOffs(67, 63).addBox(-0.5F, 2.075F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2168F, -0.349F, -0.3163F))
                .texOffs(240, 71).addBox(-1F, 2.075F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3163F, -0.361F, -0.2168F))
                .texOffs(74, 63).addBox(-0.5F, -3.225F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2015F, -0.299F, -0.2794F))
                .texOffs(247, 71).addBox(-1F, -3.225F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2794F, -0.311F, -0.2015F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_sword_r_w74 = p_sword_r.addOrReplaceChild("sword_r_w74", CubeListBuilder.create()
                .texOffs(123, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, -2.0125F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_r_w75 = p_sword_r.addOrReplaceChild("sword_r_w75", CubeListBuilder.create()
                .texOffs(132, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, -1.4375F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_r_w76 = p_sword_r.addOrReplaceChild("sword_r_w76", CubeListBuilder.create()
                .texOffs(141, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, -0.8625F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_r_w77 = p_sword_r.addOrReplaceChild("sword_r_w77", CubeListBuilder.create()
                .texOffs(150, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, -0.2875F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_r_w78 = p_sword_r.addOrReplaceChild("sword_r_w78", CubeListBuilder.create()
                .texOffs(159, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, 0.2875F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_r_w79 = p_sword_r.addOrReplaceChild("sword_r_w79", CubeListBuilder.create()
                .texOffs(168, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, 0.8625F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_r_w80 = p_sword_r.addOrReplaceChild("sword_r_w80", CubeListBuilder.create()
                .texOffs(177, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, 1.4375F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_r_w81 = p_sword_r.addOrReplaceChild("sword_r_w81", CubeListBuilder.create()
                .texOffs(186, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, 2.0125F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_r_neck0 = p_sword_r.addOrReplaceChild("sword_r_neck0", CubeListBuilder.create()
                .texOffs(119, 75).addBox(-0.5F, -0.05F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, 0F, -0.14F)),
                PartPose.offsetAndRotation(0F, 2.75F, 0F, 0.384F, 0F, 0F));
        PartDefinition p_sword_r_neck1 = p_sword_r_neck0.addOrReplaceChild("sword_r_neck1", CubeListBuilder.create()
                .texOffs(124, 75).addBox(-0.5F, -0.075F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.025F, -0.18F)),
                PartPose.offsetAndRotation(0F, 0.82F, 0F, 0.6981F, 0F, 0F));
        PartDefinition p_sword_r_neck2 = p_sword_r_neck1.addOrReplaceChild("sword_r_neck2", CubeListBuilder.create()
                .texOffs(129, 75).addBox(-0.5F, -0.125F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.075F, -0.2F))
                .texOffs(134, 75).addBox(-0.5F, 0.325F, -0.63F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.175F, -0.01F))
                .texOffs(139, 75).addBox(-0.5F, 0.285F, -1.45F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.335F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0.82F, 0F, 0.6981F, 0F, 0F));
        PartDefinition p_sword_r_g0a = p_sword_r.addOrReplaceChild("sword_r_g0a", CubeListBuilder.create()
                .texOffs(144, 75).addBox(-0.5F, -0.762F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.138F, -0.365F))
                .texOffs(149, 63).addBox(-0.5F, -2.404F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.22F, -0.2F))
                .texOffs(149, 75).addBox(-0.5F, -3.074F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.11F, -0.2645F))
                .texOffs(154, 75).addBox(-0.5F, -3.737F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.227F, -0.353F))
                .texOffs(159, 75).addBox(-0.5F, -4.205F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.305F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -3.25F, -0.7F, 0.9774F, 0F, 0F));
        PartDefinition p_sword_r_g1a = p_sword_r.addOrReplaceChild("sword_r_g1a", CubeListBuilder.create()
                .texOffs(164, 75).addBox(-0.5F, -0.754F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.146F, -0.365F))
                .texOffs(154, 63).addBox(-0.5F, -2.368F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.24F, -0.2F))
                .texOffs(169, 75).addBox(-0.5F, -3.008F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.12F, -0.2645F))
                .texOffs(174, 75).addBox(-0.5F, -3.654F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.234F, -0.353F))
                .texOffs(179, 75).addBox(-0.5F, -4.11F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.31F, -0.437F)),
                PartPose.offsetAndRotation(0.07F, -3.13F, -0.7F, 1.1694F, 0F, 0F));
        PartDefinition p_sword_r_g2a = p_sword_r.addOrReplaceChild("sword_r_g2a", CubeListBuilder.create()
                .texOffs(184, 75).addBox(-0.5F, -0.722F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.178F, -0.365F))
                .texOffs(159, 63).addBox(-0.5F, -2.224F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.32F, -0.2F))
                .texOffs(189, 75).addBox(-0.5F, -2.744F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.16F, -0.2645F))
                .texOffs(194, 75).addBox(-0.5F, -3.322F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.262F, -0.353F))
                .texOffs(199, 75).addBox(-0.5F, -3.73F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.33F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -3.01F, -0.7F, 1.3614F, 0F, 0F));
        PartDefinition p_sword_r_g3a = p_sword_r.addOrReplaceChild("sword_r_g3a", CubeListBuilder.create()
                .texOffs(204, 75).addBox(-0.5F, -0.682F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.218F, -0.365F))
                .texOffs(164, 63).addBox(-0.5F, -2.044F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.42F, -0.2F))
                .texOffs(209, 75).addBox(-0.5F, -2.414F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.21F, -0.2645F))
                .texOffs(214, 75).addBox(-0.5F, -2.907F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.297F, -0.353F))
                .texOffs(219, 75).addBox(-0.5F, -3.255F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.355F, -0.437F)),
                PartPose.offsetAndRotation(0.07F, -2.89F, -0.7F, 1.5533F, 0F, 0F));
        PartDefinition p_sword_r_g4a = p_sword_r.addOrReplaceChild("sword_r_g4a", CubeListBuilder.create()
                .texOffs(224, 75).addBox(-0.5F, -0.626F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.274F, -0.365F))
                .texOffs(229, 75).addBox(-0.5F, -1.292F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.06F, -0.2F))
                .texOffs(234, 75).addBox(-0.5F, -1.952F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.28F, -0.2645F))
                .texOffs(239, 75).addBox(-0.5F, -2.326F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.346F, -0.353F))
                .texOffs(244, 75).addBox(-0.5F, -2.59F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.39F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -2.77F, -0.7F, 1.7453F, 0F, 0F));
        PartDefinition p_sword_r_g0b = p_sword_r.addOrReplaceChild("sword_r_g0b", CubeListBuilder.create()
                .texOffs(249, 75).addBox(-0.5F, -0.762F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.138F, -0.365F))
                .texOffs(169, 63).addBox(-0.5F, -2.404F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.22F, -0.2F))
                .texOffs(0, 78).addBox(-0.5F, -3.074F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.11F, -0.2645F))
                .texOffs(5, 78).addBox(-0.5F, -3.737F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.227F, -0.353F))
                .texOffs(10, 78).addBox(-0.5F, -4.205F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.305F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -3.25F, 0.7F, -0.9774F, 0F, 0F));
        PartDefinition p_sword_r_g1b = p_sword_r.addOrReplaceChild("sword_r_g1b", CubeListBuilder.create()
                .texOffs(15, 78).addBox(-0.5F, -0.754F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.146F, -0.365F))
                .texOffs(174, 63).addBox(-0.5F, -2.368F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.24F, -0.2F))
                .texOffs(20, 78).addBox(-0.5F, -3.008F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.12F, -0.2645F))
                .texOffs(25, 78).addBox(-0.5F, -3.654F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.234F, -0.353F))
                .texOffs(30, 78).addBox(-0.5F, -4.11F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.31F, -0.437F)),
                PartPose.offsetAndRotation(0.07F, -3.13F, 0.7F, -1.1694F, 0F, 0F));
        PartDefinition p_sword_r_g2b = p_sword_r.addOrReplaceChild("sword_r_g2b", CubeListBuilder.create()
                .texOffs(35, 78).addBox(-0.5F, -0.722F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.178F, -0.365F))
                .texOffs(179, 63).addBox(-0.5F, -2.224F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.32F, -0.2F))
                .texOffs(40, 78).addBox(-0.5F, -2.744F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.16F, -0.2645F))
                .texOffs(45, 78).addBox(-0.5F, -3.322F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.262F, -0.353F))
                .texOffs(50, 78).addBox(-0.5F, -3.73F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.33F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -3.01F, 0.7F, -1.3614F, 0F, 0F));
        PartDefinition p_sword_r_g3b = p_sword_r.addOrReplaceChild("sword_r_g3b", CubeListBuilder.create()
                .texOffs(55, 78).addBox(-0.5F, -0.682F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.218F, -0.365F))
                .texOffs(184, 63).addBox(-0.5F, -2.044F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.42F, -0.2F))
                .texOffs(60, 78).addBox(-0.5F, -2.414F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.21F, -0.2645F))
                .texOffs(65, 78).addBox(-0.5F, -2.907F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.297F, -0.353F))
                .texOffs(70, 78).addBox(-0.5F, -3.255F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.355F, -0.437F)),
                PartPose.offsetAndRotation(0.07F, -2.89F, 0.7F, -1.5533F, 0F, 0F));
        PartDefinition p_sword_r_g4b = p_sword_r.addOrReplaceChild("sword_r_g4b", CubeListBuilder.create()
                .texOffs(75, 78).addBox(-0.5F, -0.626F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.274F, -0.365F))
                .texOffs(80, 78).addBox(-0.5F, -1.292F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.06F, -0.2F))
                .texOffs(85, 78).addBox(-0.5F, -1.952F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.28F, -0.2645F))
                .texOffs(90, 78).addBox(-0.5F, -2.326F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.346F, -0.353F))
                .texOffs(95, 78).addBox(-0.5F, -2.59F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.39F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -2.77F, 0.7F, -1.7453F, 0F, 0F));
        PartDefinition p_sword_r_b0 = p_sword_r.addOrReplaceChild("sword_r_b0", CubeListBuilder.create()
                .texOffs(189, 63).addBox(-0.5F, -1.8309F, -0.15F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(194, 63).addBox(-0.5F, -1.8309F, -0.628F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.132F))
                .texOffs(199, 63).addBox(-0.5F, -1.8309F, -1.132F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.332F)),
                PartPose.offsetAndRotation(0F, -3.5F, 0F, 0.0262F, 0F, 0F));
        PartDefinition p_sword_r_b1 = p_sword_r_b0.addOrReplaceChild("sword_r_b1", CubeListBuilder.create()
                .texOffs(204, 63).addBox(-0.5F, -1.8309F, -0.1625F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(209, 63).addBox(-0.5F, -1.8309F, -0.6248F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.1477F))
                .texOffs(214, 63).addBox(-0.5F, -1.8309F, -1.108F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.3384F))
                .texOffs(219, 63).addBox(-0.5F, -1.8309F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.1491F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b2 = p_sword_r_b1.addOrReplaceChild("sword_r_b2", CubeListBuilder.create()
                .texOffs(224, 63).addBox(-0.5F, -1.8309F, -0.175F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(229, 63).addBox(-0.5F, -1.8309F, -0.6217F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.1633F))
                .texOffs(234, 63).addBox(-0.5F, -1.8309F, -1.084F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.3448F))
                .texOffs(239, 63).addBox(-0.5F, -1.8309F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.1491F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b3 = p_sword_r_b2.addOrReplaceChild("sword_r_b3", CubeListBuilder.create()
                .texOffs(244, 63).addBox(-0.5F, -1.8309F, -0.1875F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(249, 63).addBox(-0.5F, -1.8309F, -0.6185F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.179F))
                .texOffs(0, 67).addBox(-0.5F, -1.8309F, -1.06F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.3512F))
                .texOffs(5, 67).addBox(-0.5F, -1.8309F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.1491F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b4 = p_sword_r_b3.addOrReplaceChild("sword_r_b4", CubeListBuilder.create()
                .texOffs(10, 67).addBox(-0.5F, -1.8309F, -0.2F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(15, 67).addBox(-0.5F, -1.8309F, -0.6153F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.1947F))
                .texOffs(20, 67).addBox(-0.5F, -1.8309F, -1.0359F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.3575F))
                .texOffs(25, 67).addBox(-0.5F, -1.8309F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.1491F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b5 = p_sword_r_b4.addOrReplaceChild("sword_r_b5", CubeListBuilder.create()
                .texOffs(30, 67).addBox(-0.5F, -1.8309F, -0.2125F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(35, 67).addBox(-0.5F, -1.8309F, -0.6121F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.2104F))
                .texOffs(40, 67).addBox(-0.5F, -1.8309F, -1.0119F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.3639F))
                .texOffs(45, 67).addBox(-0.5F, -1.8309F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.1491F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b6 = p_sword_r_b5.addOrReplaceChild("sword_r_b6", CubeListBuilder.create()
                .texOffs(50, 67).addBox(-0.5F, -1.8309F, -0.225F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(55, 67).addBox(-0.5F, -1.8309F, -0.609F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.226F))
                .texOffs(60, 67).addBox(-0.5F, -1.8309F, -0.9879F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.3703F))
                .texOffs(65, 67).addBox(-0.5F, -1.8309F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.1491F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b7 = p_sword_r_b6.addOrReplaceChild("sword_r_b7", CubeListBuilder.create()
                .texOffs(70, 67).addBox(-0.5F, -1.8309F, -0.2375F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(75, 67).addBox(-0.5F, -1.8309F, -0.6058F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.2417F))
                .texOffs(80, 67).addBox(-0.5F, -1.8309F, -0.9639F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.3767F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b8 = p_sword_r_b7.addOrReplaceChild("sword_r_b8", CubeListBuilder.create()
                .texOffs(85, 67).addBox(-0.5F, -1.8309F, -0.25F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(90, 67).addBox(-0.5F, -1.8309F, -0.6026F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.2574F))
                .texOffs(95, 67).addBox(-0.5F, -1.8309F, -0.9399F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.3831F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b9 = p_sword_r_b8.addOrReplaceChild("sword_r_b9", CubeListBuilder.create()
                .texOffs(100, 67).addBox(-0.5F, -1.8309F, -0.21F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(105, 67).addBox(-0.5F, -1.8309F, -0.5216F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.2984F))
                .texOffs(110, 67).addBox(-0.5F, -1.8309F, -0.7844F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.4244F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_r_b10 = p_sword_r_b9.addOrReplaceChild("sword_r_b10", CubeListBuilder.create()
                .texOffs(115, 67).addBox(-0.5F, -1.8309F, -0.29F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1491F, -0.35F))
                .texOffs(120, 67).addBox(-0.5F, -1.8309F, -0.5027F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.1491F, -0.3973F))
                .texOffs(125, 67).addBox(-0.5F, -1.8309F, -0.6343F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.1491F, -0.4643F)),
                PartPose.offsetAndRotation(0F, -1.6418F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(212, 0).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(93, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.1F))
                .texOffs(17, 27).addBox(-2F, 0.9F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(210, 36).addBox(-2F, -1.05F, -1.85F, 4F, 2F, 4F, new CubeDeformation(-0.1F, -0.05F, -0.05F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(107, 44).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.02F))
                .texOffs(227, 36).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.25F, -0.3F, -0.25F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_sword_l = p_weapon_l.addOrReplaceChild("sword_l", CubeListBuilder.create()
                .texOffs(134, 36).addBox(-0.5F, -2.95F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.148F, -0.45F, -0.148F))
                .texOffs(15, 51).addBox(-0.5F, -2.5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.101F, -0.2F, -0.101F))
                .texOffs(81, 63).addBox(-0.5F, 2.075F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2168F, -0.325F, -0.3163F))
                .texOffs(0, 75).addBox(-1F, 2.075F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3163F, -0.337F, -0.2168F))
                .texOffs(88, 63).addBox(-0.5F, -3.225F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2015F, -0.275F, -0.2794F))
                .texOffs(7, 75).addBox(-1F, -3.225F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2794F, -0.287F, -0.2015F))
                .texOffs(95, 63).addBox(-0.5F, -3.65F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.08F, -0.05F, -0.05F))
                .texOffs(100, 78).addBox(-0.5F, -3.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(0F, -0.3F, -0.16F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sword_l_o = p_sword_l.addOrReplaceChild("sword_l_o", CubeListBuilder.create()
                .texOffs(139, 36).addBox(-0.5F, -2.95F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.148F, -0.462F, -0.148F))
                .texOffs(20, 51).addBox(-0.5F, -2.5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.101F, -0.212F, -0.101F))
                .texOffs(102, 63).addBox(-0.5F, 2.075F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2168F, -0.349F, -0.3163F))
                .texOffs(14, 75).addBox(-1F, 2.075F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3163F, -0.361F, -0.2168F))
                .texOffs(109, 63).addBox(-0.5F, -3.225F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2015F, -0.299F, -0.2794F))
                .texOffs(21, 75).addBox(-1F, -3.225F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2794F, -0.311F, -0.2015F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_sword_l_w108 = p_sword_l.addOrReplaceChild("sword_l_w108", CubeListBuilder.create()
                .texOffs(195, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, -2.0125F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_l_w109 = p_sword_l.addOrReplaceChild("sword_l_w109", CubeListBuilder.create()
                .texOffs(204, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, -1.4375F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_l_w110 = p_sword_l.addOrReplaceChild("sword_l_w110", CubeListBuilder.create()
                .texOffs(213, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, -0.8625F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_l_w111 = p_sword_l.addOrReplaceChild("sword_l_w111", CubeListBuilder.create()
                .texOffs(222, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, -0.2875F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_l_w112 = p_sword_l.addOrReplaceChild("sword_l_w112", CubeListBuilder.create()
                .texOffs(231, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, 0.2875F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_l_w113 = p_sword_l.addOrReplaceChild("sword_l_w113", CubeListBuilder.create()
                .texOffs(240, 58).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, 0.8625F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_l_w114 = p_sword_l.addOrReplaceChild("sword_l_w114", CubeListBuilder.create()
                .texOffs(0, 63).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, 1.4375F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_l_w115 = p_sword_l.addOrReplaceChild("sword_l_w115", CubeListBuilder.create()
                .texOffs(9, 63).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4896F, -0.284F, -0.4896F)),
                PartPose.offsetAndRotation(0F, 2.0125F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_l_neck0 = p_sword_l.addOrReplaceChild("sword_l_neck0", CubeListBuilder.create()
                .texOffs(105, 78).addBox(-0.5F, -0.05F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, 0F, -0.14F)),
                PartPose.offsetAndRotation(0F, 2.75F, 0F, 0.384F, 0F, 0F));
        PartDefinition p_sword_l_neck1 = p_sword_l_neck0.addOrReplaceChild("sword_l_neck1", CubeListBuilder.create()
                .texOffs(110, 78).addBox(-0.5F, -0.075F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.025F, -0.18F)),
                PartPose.offsetAndRotation(0F, 0.82F, 0F, 0.6981F, 0F, 0F));
        PartDefinition p_sword_l_neck2 = p_sword_l_neck1.addOrReplaceChild("sword_l_neck2", CubeListBuilder.create()
                .texOffs(115, 78).addBox(-0.5F, -0.125F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.075F, -0.2F))
                .texOffs(120, 78).addBox(-0.5F, 0.325F, -0.63F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.175F, -0.01F))
                .texOffs(125, 78).addBox(-0.5F, 0.285F, -1.45F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.335F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0.82F, 0F, 0.6981F, 0F, 0F));
        PartDefinition p_sword_l_g0a = p_sword_l.addOrReplaceChild("sword_l_g0a", CubeListBuilder.create()
                .texOffs(130, 78).addBox(-0.5F, -0.762F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.138F, -0.365F))
                .texOffs(130, 67).addBox(-0.5F, -2.404F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.22F, -0.2F))
                .texOffs(135, 78).addBox(-0.5F, -3.074F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.11F, -0.2645F))
                .texOffs(140, 78).addBox(-0.5F, -3.737F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.227F, -0.353F))
                .texOffs(145, 78).addBox(-0.5F, -4.205F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.305F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -3.25F, -0.7F, 0.9774F, 0F, 0F));
        PartDefinition p_sword_l_g1a = p_sword_l.addOrReplaceChild("sword_l_g1a", CubeListBuilder.create()
                .texOffs(150, 78).addBox(-0.5F, -0.754F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.146F, -0.365F))
                .texOffs(135, 67).addBox(-0.5F, -2.368F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.24F, -0.2F))
                .texOffs(155, 78).addBox(-0.5F, -3.008F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.12F, -0.2645F))
                .texOffs(160, 78).addBox(-0.5F, -3.654F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.234F, -0.353F))
                .texOffs(165, 78).addBox(-0.5F, -4.11F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.31F, -0.437F)),
                PartPose.offsetAndRotation(0.07F, -3.13F, -0.7F, 1.1694F, 0F, 0F));
        PartDefinition p_sword_l_g2a = p_sword_l.addOrReplaceChild("sword_l_g2a", CubeListBuilder.create()
                .texOffs(170, 78).addBox(-0.5F, -0.722F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.178F, -0.365F))
                .texOffs(140, 67).addBox(-0.5F, -2.224F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.32F, -0.2F))
                .texOffs(175, 78).addBox(-0.5F, -2.744F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.16F, -0.2645F))
                .texOffs(180, 78).addBox(-0.5F, -3.322F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.262F, -0.353F))
                .texOffs(185, 78).addBox(-0.5F, -3.73F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.33F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -3.01F, -0.7F, 1.3614F, 0F, 0F));
        PartDefinition p_sword_l_g3a = p_sword_l.addOrReplaceChild("sword_l_g3a", CubeListBuilder.create()
                .texOffs(190, 78).addBox(-0.5F, -0.682F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.218F, -0.365F))
                .texOffs(145, 67).addBox(-0.5F, -2.044F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.42F, -0.2F))
                .texOffs(195, 78).addBox(-0.5F, -2.414F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.21F, -0.2645F))
                .texOffs(200, 78).addBox(-0.5F, -2.907F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.297F, -0.353F))
                .texOffs(205, 78).addBox(-0.5F, -3.255F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.355F, -0.437F)),
                PartPose.offsetAndRotation(0.07F, -2.89F, -0.7F, 1.5533F, 0F, 0F));
        PartDefinition p_sword_l_g4a = p_sword_l.addOrReplaceChild("sword_l_g4a", CubeListBuilder.create()
                .texOffs(210, 78).addBox(-0.5F, -0.626F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.274F, -0.365F))
                .texOffs(215, 78).addBox(-0.5F, -1.292F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.06F, -0.2F))
                .texOffs(220, 78).addBox(-0.5F, -1.952F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.28F, -0.2645F))
                .texOffs(225, 78).addBox(-0.5F, -2.326F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.346F, -0.353F))
                .texOffs(230, 78).addBox(-0.5F, -2.59F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.39F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -2.77F, -0.7F, 1.7453F, 0F, 0F));
        PartDefinition p_sword_l_g0b = p_sword_l.addOrReplaceChild("sword_l_g0b", CubeListBuilder.create()
                .texOffs(235, 78).addBox(-0.5F, -0.762F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.138F, -0.365F))
                .texOffs(150, 67).addBox(-0.5F, -2.404F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.22F, -0.2F))
                .texOffs(240, 78).addBox(-0.5F, -3.074F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.11F, -0.2645F))
                .texOffs(245, 78).addBox(-0.5F, -3.737F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.227F, -0.353F))
                .texOffs(250, 78).addBox(-0.5F, -4.205F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.305F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -3.25F, 0.7F, -0.9774F, 0F, 0F));
        PartDefinition p_sword_l_g1b = p_sword_l.addOrReplaceChild("sword_l_g1b", CubeListBuilder.create()
                .texOffs(0, 81).addBox(-0.5F, -0.754F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.146F, -0.365F))
                .texOffs(155, 67).addBox(-0.5F, -2.368F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.24F, -0.2F))
                .texOffs(5, 81).addBox(-0.5F, -3.008F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.12F, -0.2645F))
                .texOffs(10, 81).addBox(-0.5F, -3.654F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.234F, -0.353F))
                .texOffs(15, 81).addBox(-0.5F, -4.11F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.31F, -0.437F)),
                PartPose.offsetAndRotation(0.07F, -3.13F, 0.7F, -1.1694F, 0F, 0F));
        PartDefinition p_sword_l_g2b = p_sword_l.addOrReplaceChild("sword_l_g2b", CubeListBuilder.create()
                .texOffs(20, 81).addBox(-0.5F, -0.722F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.178F, -0.365F))
                .texOffs(160, 67).addBox(-0.5F, -2.224F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.32F, -0.2F))
                .texOffs(25, 81).addBox(-0.5F, -2.744F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.16F, -0.2645F))
                .texOffs(30, 81).addBox(-0.5F, -3.322F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.262F, -0.353F))
                .texOffs(35, 81).addBox(-0.5F, -3.73F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.33F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -3.01F, 0.7F, -1.3614F, 0F, 0F));
        PartDefinition p_sword_l_g3b = p_sword_l.addOrReplaceChild("sword_l_g3b", CubeListBuilder.create()
                .texOffs(40, 81).addBox(-0.5F, -0.682F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.218F, -0.365F))
                .texOffs(165, 67).addBox(-0.5F, -2.044F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.42F, -0.2F))
                .texOffs(45, 81).addBox(-0.5F, -2.414F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.21F, -0.2645F))
                .texOffs(50, 81).addBox(-0.5F, -2.907F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.297F, -0.353F))
                .texOffs(55, 81).addBox(-0.5F, -3.255F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.355F, -0.437F)),
                PartPose.offsetAndRotation(0.07F, -2.89F, 0.7F, -1.5533F, 0F, 0F));
        PartDefinition p_sword_l_g4b = p_sword_l.addOrReplaceChild("sword_l_g4b", CubeListBuilder.create()
                .texOffs(60, 81).addBox(-0.5F, -0.626F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.274F, -0.365F))
                .texOffs(65, 81).addBox(-0.5F, -1.292F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.06F, -0.2F))
                .texOffs(70, 81).addBox(-0.5F, -1.952F, -0.4505F, 1F, 1F, 1F, new CubeDeformation(-0.406F, -0.28F, -0.2645F))
                .texOffs(75, 81).addBox(-0.5F, -2.326F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.412F, -0.346F, -0.353F))
                .texOffs(80, 81).addBox(-0.5F, -2.59F, -0.413F, 1F, 1F, 1F, new CubeDeformation(-0.418F, -0.39F, -0.437F)),
                PartPose.offsetAndRotation(-0.07F, -2.77F, 0.7F, -1.7453F, 0F, 0F));
        PartDefinition p_sword_l_b0 = p_sword_l.addOrReplaceChild("sword_l_b0", CubeListBuilder.create()
                .texOffs(170, 67).addBox(-0.5F, -1.74F, -0.15F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(175, 67).addBox(-0.5F, -1.74F, -0.628F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.132F))
                .texOffs(180, 67).addBox(-0.5F, -1.74F, -1.132F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.332F)),
                PartPose.offsetAndRotation(0F, -3.5F, 0F, 0.0262F, 0F, 0F));
        PartDefinition p_sword_l_b1 = p_sword_l_b0.addOrReplaceChild("sword_l_b1", CubeListBuilder.create()
                .texOffs(185, 67).addBox(-0.5F, -1.74F, -0.1625F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(190, 67).addBox(-0.5F, -1.74F, -0.6248F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.1477F))
                .texOffs(195, 67).addBox(-0.5F, -1.74F, -1.108F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.3384F))
                .texOffs(200, 67).addBox(-0.5F, -1.74F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.24F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b2 = p_sword_l_b1.addOrReplaceChild("sword_l_b2", CubeListBuilder.create()
                .texOffs(205, 67).addBox(-0.5F, -1.74F, -0.175F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(210, 67).addBox(-0.5F, -1.74F, -0.6217F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.1633F))
                .texOffs(215, 67).addBox(-0.5F, -1.74F, -1.084F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.3448F))
                .texOffs(220, 67).addBox(-0.5F, -1.74F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.24F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b3 = p_sword_l_b2.addOrReplaceChild("sword_l_b3", CubeListBuilder.create()
                .texOffs(225, 67).addBox(-0.5F, -1.74F, -0.1875F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(230, 67).addBox(-0.5F, -1.74F, -0.6185F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.179F))
                .texOffs(235, 67).addBox(-0.5F, -1.74F, -1.06F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.3512F))
                .texOffs(240, 67).addBox(-0.5F, -1.74F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.24F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b4 = p_sword_l_b3.addOrReplaceChild("sword_l_b4", CubeListBuilder.create()
                .texOffs(245, 67).addBox(-0.5F, -1.74F, -0.2F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(250, 67).addBox(-0.5F, -1.74F, -0.6153F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.1947F))
                .texOffs(0, 71).addBox(-0.5F, -1.74F, -1.0359F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.3575F))
                .texOffs(5, 71).addBox(-0.5F, -1.74F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.24F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b5 = p_sword_l_b4.addOrReplaceChild("sword_l_b5", CubeListBuilder.create()
                .texOffs(10, 71).addBox(-0.5F, -1.74F, -0.2125F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(15, 71).addBox(-0.5F, -1.74F, -0.6121F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.2104F))
                .texOffs(20, 71).addBox(-0.5F, -1.74F, -1.0119F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.3639F))
                .texOffs(25, 71).addBox(-0.5F, -1.74F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.24F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b6 = p_sword_l_b5.addOrReplaceChild("sword_l_b6", CubeListBuilder.create()
                .texOffs(30, 71).addBox(-0.5F, -1.74F, -0.225F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(35, 71).addBox(-0.5F, -1.74F, -0.609F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.226F))
                .texOffs(40, 71).addBox(-0.5F, -1.74F, -0.9879F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.3703F))
                .texOffs(45, 71).addBox(-0.5F, -1.74F, -0.49F, 1F, 2F, 1F, new CubeDeformation(-0.375F, -0.24F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b7 = p_sword_l_b6.addOrReplaceChild("sword_l_b7", CubeListBuilder.create()
                .texOffs(50, 71).addBox(-0.5F, -1.74F, -0.2375F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(55, 71).addBox(-0.5F, -1.74F, -0.6058F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.2417F))
                .texOffs(60, 71).addBox(-0.5F, -1.74F, -0.9639F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.3767F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b8 = p_sword_l_b7.addOrReplaceChild("sword_l_b8", CubeListBuilder.create()
                .texOffs(65, 71).addBox(-0.5F, -1.74F, -0.25F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(70, 71).addBox(-0.5F, -1.74F, -0.6026F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.2574F))
                .texOffs(75, 71).addBox(-0.5F, -1.74F, -0.9399F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.3831F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b9 = p_sword_l_b8.addOrReplaceChild("sword_l_b9", CubeListBuilder.create()
                .texOffs(80, 71).addBox(-0.5F, -1.74F, -0.21F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(85, 71).addBox(-0.5F, -1.74F, -0.5216F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.2984F))
                .texOffs(90, 71).addBox(-0.5F, -1.74F, -0.7844F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.4244F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
        PartDefinition p_sword_l_b10 = p_sword_l_b9.addOrReplaceChild("sword_l_b10", CubeListBuilder.create()
                .texOffs(95, 71).addBox(-0.5F, -1.74F, -0.29F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.24F, -0.35F))
                .texOffs(100, 71).addBox(-0.5F, -1.74F, -0.5027F, 1F, 2F, 1F, new CubeDeformation(-0.395F, -0.24F, -0.3973F))
                .texOffs(105, 71).addBox(-0.5F, -1.74F, -0.6343F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.24F, -0.4643F)),
                PartPose.offsetAndRotation(0F, -1.46F, 0F, -0.0332F, 0F, 0F));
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
                .texOffs(238, 51).addBox(-0.5F, -7.586F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3698F, -0.186F, -0.32F)),
                PartPose.offsetAndRotation(-2.3F, -1.7F, 1.5F, -1.7453F, 0F, 0.1396F));
        PartDefinition p_sw1 = p_plate_shoulder_r.addOrReplaceChild("sw1", CubeListBuilder.create()
                .texOffs(77, 27).addBox(-0.5F, -5.8F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.29F, -0.2F, -0.15F))
                .texOffs(245, 51).addBox(-0.5F, -7.23F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3698F, -0.23F, -0.32F)),
                PartPose.offsetAndRotation(-2.42F, -1.2F, 0.95F, -2.0246F, 0F, 0.1396F));
        PartDefinition p_sw2 = p_plate_shoulder_r.addOrReplaceChild("sw2", CubeListBuilder.create()
                .texOffs(103, 36).addBox(-0.5F, -4.98F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.29F, -0.02F, -0.15F))
                .texOffs(0, 58).addBox(-0.5F, -6.518F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3698F, -0.318F, -0.32F)),
                PartPose.offsetAndRotation(-2.54F, -0.7F, 0.4F, -2.3038F, 0F, 0.1396F));
        PartDefinition p_sw3 = p_plate_shoulder_r.addOrReplaceChild("sw3", CubeListBuilder.create()
                .texOffs(110, 36).addBox(-0.5F, -4.58F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.29F, -0.42F, -0.15F))
                .texOffs(7, 58).addBox(-0.5F, -5.628F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3698F, -0.428F, -0.32F)),
                PartPose.offsetAndRotation(-2.66F, -0.2F, -0.15F, -2.5831F, 0F, 0.1396F));
        PartDefinition p_sw4 = p_plate_shoulder_r.addOrReplaceChild("sw4", CubeListBuilder.create()
                .texOffs(223, 44).addBox(-0.5F, -3.6F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.29F, -0.4F, -0.15F))
                .texOffs(116, 63).addBox(-0.5F, -4.06F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.3698F, -0.06F, -0.32F)),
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
                .texOffs(28, 75).addBox(-2.465F, -5.235F, -3.705F, 2F, 1F, 1F, new CubeDeformation(-0.445F, -0.315F, -0.245F))
                .texOffs(85, 81).addBox(-2.52F, -4.865F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.13F, -0.315F, -0.245F))
                .texOffs(90, 81).addBox(-1.965F, -4.865F, -3.725F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.225F))
                .texOffs(25, 51).addBox(-1.595F, -5.015F, -3.705F, 1F, 5F, 1F, new CubeDeformation(-0.315F, -0.465F, -0.245F))
                .texOffs(110, 71).addBox(-1.225F, -4.625F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.075F, -0.245F))
                .texOffs(95, 81).addBox(-2.89F, -4.495F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.13F, -0.315F, -0.245F))
                .texOffs(100, 81).addBox(-1.965F, -4.495F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.245F))
                .texOffs(105, 81).addBox(-0.855F, -3.94F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.13F, -0.245F))
                .texOffs(98, 58).addBox(1.735F, -3.83F, -3.705F, 1F, 3F, 1F, new CubeDeformation(-0.315F, -0.02F, -0.245F))
                .texOffs(14, 58).addBox(0.495F, -3.83F, -3.705F, 2F, 3F, 1F, new CubeDeformation(-0.445F, -0.39F, -0.245F))
                .texOffs(110, 81).addBox(2.475F, -3.57F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.13F, -0.245F))
                .texOffs(103, 58).addBox(-1.965F, -3.46F, -3.705F, 1F, 3F, 1F, new CubeDeformation(-0.315F, -0.39F, -0.245F))
                .texOffs(115, 71).addBox(0.255F, -3.33F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.26F, -0.245F))
                .texOffs(120, 71).addBox(2.105F, -3.145F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.075F, -0.245F))
                .texOffs(125, 71).addBox(-0.115F, -3.145F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.445F, -0.245F))
                .texOffs(130, 71).addBox(-2.335F, -2.775F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.445F, -0.245F))
                .texOffs(115, 81).addBox(-0.485F, -2.645F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.245F))
                .texOffs(135, 71).addBox(-1.04F, -2.22F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.13F, -0.26F, -0.245F))
                .texOffs(120, 81).addBox(-0.485F, -2.275F, -3.635F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.315F))
                .texOffs(125, 81).addBox(2.475F, -2.275F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.315F, -0.315F, -0.245F))
                .texOffs(140, 71).addBox(-0.485F, -2.035F, -3.705F, 1F, 2F, 1F, new CubeDeformation(-0.315F, -0.445F, -0.245F))
                .texOffs(130, 81).addBox(0.07F, -1.905F, -3.635F, 1F, 1F, 1F, new CubeDeformation(-0.13F, -0.315F, -0.315F))
                .texOffs(135, 81).addBox(0.07F, -1.35F, -3.705F, 1F, 1F, 1F, new CubeDeformation(-0.13F, -0.13F, -0.245F))
                .texOffs(35, 75).addBox(0.495F, -1.535F, -3.635F, 2F, 1F, 1F, new CubeDeformation(-0.445F, -0.315F, -0.315F))
                .texOffs(42, 75).addBox(0.495F, -1.165F, -3.705F, 2F, 1F, 1F, new CubeDeformation(-0.445F, -0.315F, -0.245F))
                .texOffs(111, 27).addBox(-4F, -0.25F, -2.5F, 8F, 2F, 5F, new CubeDeformation(-0.35F, -0.25F, -0.2F))
                .texOffs(138, 27).addBox(-3.5F, 1.05F, -2.5F, 7F, 2F, 5F, new CubeDeformation(0F, -0.25F, -0.16F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_ruff = p_chest.addOrReplaceChild("ruff", CubeListBuilder.create()
                .texOffs(149, 36).addBox(-4.5F, -1.05F, -0.8F, 9F, 2F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.2F))
                .texOffs(51, 44).addBox(-4.65F, -0.9F, -3.4F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(66, 44).addBox(1.65F, -0.9F, -3.4F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(123, 63).addBox(-1F, -0.55F, -3.35F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.15F, -0.05F))
                .texOffs(140, 81).addBox(-0.5F, -0.05F, -3.9F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.3F)),
                PartPose.offset(0F, -6.7F, 0F));
        PartDefinition p_rf_r0 = p_ruff.addOrReplaceChild("rf_r0", CubeListBuilder.create()
                .texOffs(21, 58).addBox(-1F, -2.7F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.3F, -0.32F))
                .texOffs(145, 81).addBox(-0.5F, -3.17F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.17F, -0.356F)),
                PartPose.offsetAndRotation(-1.6F, 0.4F, -2.5F, 2.9322F, 0F, -0.2793F));
        PartDefinition p_rf_r1 = p_ruff.addOrReplaceChild("rf_r1", CubeListBuilder.create()
                .texOffs(28, 58).addBox(-1F, -2.78F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.22F, -0.32F))
                .texOffs(150, 81).addBox(-0.5F, -3.348F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.148F, -0.356F)),
                PartPose.offsetAndRotation(-2.6F, 0.4F, -1.6F, 2.8274F, 0F, -0.5061F));
        PartDefinition p_rf_r2 = p_ruff.addOrReplaceChild("rf_r2", CubeListBuilder.create()
                .texOffs(35, 58).addBox(-1F, -2.86F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.14F, -0.32F))
                .texOffs(155, 81).addBox(-0.5F, -3.526F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.126F, -0.356F)),
                PartPose.offsetAndRotation(-3.6F, 0.4F, -0.7F, 2.7227F, 0F, -0.733F));
        PartDefinition p_rf_r3 = p_ruff.addOrReplaceChild("rf_r3", CubeListBuilder.create()
                .texOffs(42, 58).addBox(-1F, -2.94F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.06F, -0.32F))
                .texOffs(160, 81).addBox(-0.5F, -3.704F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.104F, -0.356F)),
                PartPose.offsetAndRotation(-4.6F, 0.4F, 0.2F, 2.618F, 0F, -0.9599F));
        PartDefinition p_rf_l0 = p_ruff.addOrReplaceChild("rf_l0", CubeListBuilder.create()
                .texOffs(49, 58).addBox(-1F, -2.7F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.3F, -0.32F))
                .texOffs(165, 81).addBox(-0.5F, -3.17F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.17F, -0.356F)),
                PartPose.offsetAndRotation(1.6F, 0.4F, -2.5F, 2.9322F, 0F, 0.2793F));
        PartDefinition p_rf_l1 = p_ruff.addOrReplaceChild("rf_l1", CubeListBuilder.create()
                .texOffs(56, 58).addBox(-1F, -2.78F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.22F, -0.32F))
                .texOffs(170, 81).addBox(-0.5F, -3.348F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.148F, -0.356F)),
                PartPose.offsetAndRotation(2.6F, 0.4F, -1.6F, 2.8274F, 0F, 0.5061F));
        PartDefinition p_rf_l2 = p_ruff.addOrReplaceChild("rf_l2", CubeListBuilder.create()
                .texOffs(63, 58).addBox(-1F, -2.86F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.14F, -0.32F))
                .texOffs(175, 81).addBox(-0.5F, -3.526F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.126F, -0.356F)),
                PartPose.offsetAndRotation(3.6F, 0.4F, -0.7F, 2.7227F, 0F, 0.733F));
        PartDefinition p_rf_l3 = p_ruff.addOrReplaceChild("rf_l3", CubeListBuilder.create()
                .texOffs(70, 58).addBox(-1F, -2.94F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.35F, -0.06F, -0.32F))
                .texOffs(180, 81).addBox(-0.5F, -3.704F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.097F, -0.104F, -0.356F)),
                PartPose.offsetAndRotation(4.6F, 0.4F, 0.2F, 2.618F, 0F, 0.9599F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(176, 0).addBox(-5F, -0.4F, -0.15F, 10F, 9F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(0F, -6F, 2.6F, 0.1047F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-5F, -0.3F, -0.15F, 10F, 8F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.17F))
                .texOffs(49, 75).addBox(1.25F, -1.85F, 0.255F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(185, 81).addBox(2.5F, -1.35F, 0.255F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.395F))
                .texOffs(144, 36).addBox(1.25F, -1.35F, 0.255F, 1F, 6F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(108, 58).addBox(0.75F, -1.35F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(190, 81).addBox(3F, -0.85F, 0.255F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.395F))
                .texOffs(195, 81).addBox(1.75F, -0.85F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(200, 81).addBox(0.25F, -0.1F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(120, 51).addBox(-3.25F, -0.1F, 0.255F, 1F, 4F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(77, 58).addBox(-2.75F, 0.4F, 0.255F, 2F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(205, 81).addBox(-4.25F, 0.4F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(113, 58).addBox(1.75F, 0.9F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(145, 71).addBox(-1.25F, 0.9F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.395F))
                .texOffs(118, 58).addBox(-3.75F, 0.65F, 0.255F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(150, 71).addBox(-0.75F, 1.15F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(155, 71).addBox(2.25F, 1.65F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(210, 81).addBox(-0.25F, 1.65F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(160, 71).addBox(0.5F, 2.4F, 0.255F, 1F, 2F, 1F, new CubeDeformation(0F, 0F, -0.395F))
                .texOffs(215, 81).addBox(-0.25F, 2.15F, 0.215F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.435F))
                .texOffs(220, 81).addBox(-4.25F, 2.15F, 0.255F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(165, 71).addBox(-0.25F, 2.65F, 0.255F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F))
                .texOffs(225, 81).addBox(-1F, 2.65F, 0.215F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.435F))
                .texOffs(230, 81).addBox(-1F, 3.4F, 0.255F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.395F))
                .texOffs(56, 75).addBox(-2.75F, 3.15F, 0.215F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.435F))
                .texOffs(63, 75).addBox(-2.75F, 3.65F, 0.255F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.395F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(106, 51).addBox(-5.1667F, -0.333F, -0.2F, 2F, 4F, 1F, new CubeDeformation(-0.1667F, -0.233F, -0.18F))
                .texOffs(230, 44).addBox(-3.5F, -0.4121F, -0.08F, 2F, 5F, 1F, new CubeDeformation(-0.1667F, -0.3121F, -0.18F))
                .texOffs(237, 44).addBox(-1.8333F, -0.1889F, -0.2F, 2F, 5F, 1F, new CubeDeformation(-0.1667F, -0.0889F, -0.18F))
                .texOffs(117, 36).addBox(-0.1667F, -0.588F, -0.08F, 2F, 6F, 1F, new CubeDeformation(-0.1667F, -0.488F, -0.18F))
                .texOffs(244, 44).addBox(1.5F, -0.5049F, -0.2F, 2F, 5F, 1F, new CubeDeformation(-0.1667F, -0.4049F, -0.18F))
                .texOffs(113, 51).addBox(3.1667F, -0.2239F, -0.08F, 2F, 4F, 1F, new CubeDeformation(-0.1667F, -0.1239F, -0.18F)),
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
                .texOffs(66, 51).addBox(-1.5F, -0.15F, -4.1F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.31F, -0.4F))
                .texOffs(70, 75).addBox(-1F, 0.54F, -4.5F, 2F, 1F, 1F, new CubeDeformation(0F, -0.06F, 0F))
                .texOffs(130, 63).addBox(-0.5F, -0.7F, 1.25F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.35F)),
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
                .texOffs(79, 51).addBox(-1.5F, -0.15F, -4.1F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.31F, -0.4F))
                .texOffs(77, 75).addBox(-1F, 0.54F, -4.5F, 2F, 1F, 1F, new CubeDeformation(0F, -0.06F, 0F))
                .texOffs(137, 63).addBox(-0.5F, -0.7F, 1.25F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.35F)),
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
                .texOffs(143, 51).addBox(-1F, -1.2F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.05F))
                .texOffs(84, 58).addBox(-0.5F, 10.2F, -1F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(-4.2F, -0.2F, 0.4F, 0.6632F, -0.1047F, 0.0698F));
        PartDefinition p_sheath_l = p_hips.addOrReplaceChild("sheath_l", CubeListBuilder.create()
                .texOffs(40, 0).addBox(-0.5F, -0.8F, -1F, 1F, 12F, 2F, new CubeDeformation(-0.05F, -0.2F, -0.2F))
                .texOffs(152, 51).addBox(-1F, -1.2F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.05F))
                .texOffs(91, 58).addBox(-0.5F, 10.2F, -1F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(4.2F, -0.2F, 0.4F, 0.6632F, 0.1047F, -0.0698F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
