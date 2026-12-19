package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Mooslinge (Arachnophobie-Modus: Spinnenknochen ohne Beine; seit 1.0 Beta 2 mit Krone, Strickmütze, Kristallen und kleinem Ritter für die besonderen Spinnen).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class MooslingGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private MooslingGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7F, -6F, -7F, 14F, 12F, 14F)
                .texOffs(53, 48).addBox(-6F, -7F, -6F, 12F, 1F, 12F)
                .texOffs(0, 64).addBox(-6F, 6F, -6F, 12F, 1F, 12F)
                .texOffs(57, 0).addBox(-8F, -5F, -6F, 1F, 10F, 12F)
                .texOffs(84, 0).addBox(7F, -5F, -6F, 1F, 10F, 12F)
                .texOffs(0, 78).addBox(-6F, -5F, 7F, 12F, 10F, 1F)
                .texOffs(27, 78).addBox(-6F, -5F, -8F, 12F, 10F, 1F),
                PartPose.offset(0F, 16F, 0F));
        PartDefinition p_sprout = p_head.addOrReplaceChild("sprout", CubeListBuilder.create()
                .texOffs(80, 113).addBox(-0.5F, -3F, -0.5F, 1F, 3F, 1F),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_leaf_left = p_sprout.addOrReplaceChild("leaf_left", CubeListBuilder.create()
                .texOffs(23, 113).addBox(0F, -1F, -1.5F, 5F, 1F, 3F),
                PartPose.offsetAndRotation(0F, -3F, 0F, 0F, 0F, 0.5585F));
        PartDefinition p_leaf_right = p_sprout.addOrReplaceChild("leaf_right", CubeListBuilder.create()
                .texOffs(40, 113).addBox(-5F, -1F, -1.5F, 5F, 1F, 3F),
                PartPose.offsetAndRotation(0F, -3F, 0F, 0F, 0F, -0.5585F));
        PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(98, 107).addBox(-5F, -3F, -5F, 10F, 3F, 1F)
                .texOffs(0, 113).addBox(-5F, -3F, 4F, 10F, 3F, 1F)
                .texOffs(54, 78).addBox(-5F, -3F, -4F, 1F, 3F, 8F)
                .texOffs(73, 78).addBox(4F, -3F, -4F, 1F, 3F, 8F)
                .texOffs(92, 113).addBox(-5F, -5F, -5F, 1F, 2F, 1F)
                .texOffs(97, 113).addBox(4F, -5F, -5F, 1F, 2F, 1F)
                .texOffs(102, 113).addBox(-5F, -5F, 4F, 1F, 2F, 1F)
                .texOffs(107, 113).addBox(4F, -5F, 4F, 1F, 2F, 1F)
                .texOffs(66, 113).addBox(-1F, -6F, -5F, 2F, 3F, 1F)
                .texOffs(73, 113).addBox(-1F, -6F, 4F, 2F, 3F, 1F)
                .texOffs(84, 107).addBox(-5F, -6F, -1F, 1F, 3F, 2F)
                .texOffs(91, 107).addBox(4F, -6F, -1F, 1F, 3F, 2F)
                .texOffs(85, 113).addBox(-1F, -3F, -6F, 2F, 2F, 1F),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_knit_cap = p_head.addOrReplaceChild("knit_cap", CubeListBuilder.create()
                .texOffs(41, 27).addBox(-7.5F, -1F, -7.5F, 15F, 3F, 15F)
                .texOffs(0, 48).addBox(-6.5F, -3F, -6.5F, 13F, 2F, 13F)
                .texOffs(64, 64).addBox(-5F, -4F, -5F, 10F, 1F, 10F)
                .texOffs(63, 90).addBox(-3F, -5F, -3F, 6F, 1F, 6F)
                .texOffs(88, 90).addBox(-2F, -8F, -2F, 4F, 3F, 4F),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_crystals = p_head.addOrReplaceChild("crystals", CubeListBuilder.create(),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_crystal_mid = p_crystals.addOrReplaceChild("crystal_mid", CubeListBuilder.create()
                .texOffs(113, 78).addBox(-1.5F, -6F, -1.5F, 3F, 6F, 3F)
                .texOffs(57, 113).addBox(-1F, -8F, -1F, 2F, 2F, 2F)
                .texOffs(112, 113).addBox(-0.5F, -9F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(0F, 0F, 0.5F, -0.1047F, 0.7854F, 0F));
        PartDefinition p_crystal_left = p_crystals.addOrReplaceChild("crystal_left", CubeListBuilder.create()
                .texOffs(55, 99).addBox(-1F, -4F, -1F, 2F, 4F, 2F)
                .texOffs(117, 113).addBox(-0.5F, -5F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(3F, 0F, 1.5F, 0.1396F, -0.3491F, 0.4189F));
        PartDefinition p_crystal_right = p_crystals.addOrReplaceChild("crystal_right", CubeListBuilder.create()
                .texOffs(75, 107).addBox(-1F, -3F, -1F, 2F, 3F, 2F)
                .texOffs(122, 113).addBox(-0.5F, -4F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(-3F, 0F, -0.5F, -0.1745F, 0.2618F, -0.4538F));
        PartDefinition p_rider = p_head.addOrReplaceChild("rider", CubeListBuilder.create()
                .texOffs(0, 90).addBox(-4F, -1F, -3.5F, 8F, 1F, 7F)
                .texOffs(64, 99).addBox(-2.5F, -3F, -1.5F, 5F, 2F, 3F)
                .texOffs(31, 90).addBox(-3F, -8F, -1.5F, 6F, 5F, 3F)
                .texOffs(29, 99).addBox(-4.5F, -8.5F, -2F, 2F, 2F, 4F)
                .texOffs(42, 99).addBox(2.5F, -8.5F, -2F, 2F, 2F, 4F)
                .texOffs(34, 107).addBox(-6.25F, -3F, -1.5F, 4F, 2F, 3F, new CubeDeformation(-0.25F, 0F, 0.04F))
                .texOffs(49, 107).addBox(2.25F, -3F, -1.5F, 4F, 2F, 3F, new CubeDeformation(-0.25F, 0F, 0.04F))
                .texOffs(105, 90).addBox(-7.5F, -2F, -1.5F, 2F, 4F, 3F)
                .texOffs(116, 90).addBox(5.5F, -2F, -1.5F, 2F, 4F, 3F),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_rider_head = p_rider.addOrReplaceChild("rider_head", CubeListBuilder.create()
                .texOffs(92, 78).addBox(-2.5F, -5F, -2.5F, 5F, 5F, 5F)
                .texOffs(50, 90).addBox(-0.5F, -8F, -1F, 1F, 3F, 5F),
                PartPose.offset(0F, -8F, 0F));
        PartDefinition p_rider_arm_right = p_rider.addOrReplaceChild("rider_arm_right", CubeListBuilder.create()
                .texOffs(11, 99).addBox(-1F, 0F, -1F, 2F, 5F, 2F),
                PartPose.offsetAndRotation(-4F, -7F, 0F, -0.8727F, 0F, 0F));
        PartDefinition p_lance = p_rider_arm_right.addOrReplaceChild("lance", CubeListBuilder.create()
                .texOffs(0, 27).addBox(-0.5F, -0.5F, -14F, 1F, 1F, 19F)
                .texOffs(64, 107).addBox(-1F, -1F, -17F, 2F, 2F, 3F)
                .texOffs(0, 99).addBox(-0.5F, -4F, -14F, 1F, 3F, 4F),
                PartPose.offsetAndRotation(0F, 4.5F, 0F, 0.6981F, 0F, 0F));
        PartDefinition p_rider_arm_left = p_rider.addOrReplaceChild("rider_arm_left", CubeListBuilder.create()
                .texOffs(20, 99).addBox(-1F, 0F, -1F, 2F, 5F, 2F)
                .texOffs(49, 64).addBox(1F, -1F, -3F, 1F, 7F, 6F),
                PartPose.offsetAndRotation(4F, -7F, 0F, -0.3491F, 0F, 0F));
        PartDefinition p_body0 = root.addOrReplaceChild("body0", CubeListBuilder.create()
                .texOffs(81, 99).addBox(-5.5F, 8F, -5F, 4F, 1F, 4F)
                .texOffs(98, 99).addBox(1.5F, 8F, -5F, 4F, 1F, 4F),
                PartPose.offset(0F, 15F, 0F));
        PartDefinition p_body1 = root.addOrReplaceChild("body1", CubeListBuilder.create()
                .texOffs(0, 107).addBox(-5.5F, 8F, 1F, 4F, 1F, 4F)
                .texOffs(17, 107).addBox(1.5F, 8F, 1F, 4F, 1F, 4F),
                PartPose.offset(0F, 15F, 0F));
        PartDefinition p_right_hind_leg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4F, 15F, 2F, 0F, 0.7854F, -0.7854F));
        PartDefinition p_left_hind_leg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(4F, 15F, 2F, 0F, -0.7854F, 0.7854F));
        PartDefinition p_right_middle_hind_leg = root.addOrReplaceChild("right_middle_hind_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4F, 15F, 1F, 0F, 0.3927F, -0.5812F));
        PartDefinition p_left_middle_hind_leg = root.addOrReplaceChild("left_middle_hind_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(4F, 15F, 1F, 0F, -0.3927F, 0.5812F));
        PartDefinition p_right_middle_front_leg = root.addOrReplaceChild("right_middle_front_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4F, 15F, 0F, 0F, -0.3927F, -0.5812F));
        PartDefinition p_left_middle_front_leg = root.addOrReplaceChild("left_middle_front_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(4F, 15F, 0F, 0F, 0.3927F, 0.5812F));
        PartDefinition p_right_front_leg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4F, 15F, -1F, 0F, -0.7854F, -0.7854F));
        PartDefinition p_left_front_leg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(4F, 15F, -1F, 0F, 0.7854F, 0.7854F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
