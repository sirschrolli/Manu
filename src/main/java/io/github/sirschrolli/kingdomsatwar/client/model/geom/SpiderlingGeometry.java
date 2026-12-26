package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Spinnlings (3.3.4, seit 1.0 Beta 2 auf dem naturgetreuen Spinnen-Skelett, Knochen siehe SpiderRig; im Spiel 0,42-fach) mit dünnen Beinen und rundem Hinterleib.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SpiderlingGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private SpiderlingGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-3.5F, -1.25F, -3F, 7F, 3F, 7F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(97, 34).addBox(-4F, -0.55F, -2F, 8F, 2F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F))
                .texOffs(0, 45).addBox(-2.5F, -2.05F, -2.6F, 5F, 1F, 6F, new CubeDeformation(0F, -0.15F, -0.4F))
                .texOffs(75, 53).addBox(-2.5F, 1.45F, -2.1F, 5F, 1F, 5F, new CubeDeformation(0F, -0.25F, -0.1F))
                .texOffs(18, 68).addBox(-1F, -0.75F, 3.25F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.35F)),
                PartPose.offset(0F, 16.5F, -2.4F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(23, 45).addBox(-2.5F, -1.85F, -2.65F, 5F, 4F, 3F, new CubeDeformation(-0.1F, -0.25F, -0.25F))
                .texOffs(9, 79).addBox(-2F, -2.3F, -2.15F, 4F, 1F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.05F))
                .texOffs(50, 79).addBox(-1.825F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(55, 79).addBox(-0.925F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(60, 79).addBox(-0.075F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(65, 79).addBox(0.825F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(22, 79).addBox(-2F, -1.9F, -2.975F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.225F))
                .texOffs(29, 79).addBox(0F, -1.9F, -2.975F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.225F))
                .texOffs(70, 79).addBox(-2.05F, -2.65F, -1.6F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(75, 79).addBox(1.05F, -2.65F, -1.6F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offset(0F, -0.5F, -2.6F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(0, 68).addBox(-1F, -0.46F, -1.04F, 2F, 3F, 2F, new CubeDeformation(-0.36F, -0.46F, -0.36F))
                .texOffs(80, 79).addBox(-0.25F, 1.9F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.225F)),
                PartPose.offsetAndRotation(-0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_right_palp = p_head.addOrReplaceChild("right_palp", CubeListBuilder.create()
                .texOffs(27, 68).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(-1.95F, 1.3F, -1.4F, 0.4887F, 0.3142F, 0F));
        PartDefinition p_right_palp_tip = p_right_palp.addOrReplaceChild("right_palp_tip", CubeListBuilder.create()
                .texOffs(36, 68).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(9, 68).addBox(-1F, -0.46F, -1.04F, 2F, 3F, 2F, new CubeDeformation(-0.36F, -0.46F, -0.36F))
                .texOffs(85, 79).addBox(-0.75F, 1.9F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.225F)),
                PartPose.offsetAndRotation(0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_left_palp = p_head.addOrReplaceChild("left_palp", CubeListBuilder.create()
                .texOffs(45, 68).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(1.95F, 1.3F, -1.4F, 0.4887F, -0.3142F, 0F));
        PartDefinition p_left_palp_tip = p_left_palp.addOrReplaceChild("left_palp_tip", CubeListBuilder.create()
                .texOffs(54, 68).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(68, 19).addBox(-5F, -2.955F, 1.725F, 10F, 5F, 7F, new CubeDeformation(-0.275F, -0.117F, -0.382F))
                .texOffs(99, 0).addBox(-3F, -4.455F, 1.725F, 6F, 8F, 7F, new CubeDeformation(-0.165F, -0.095F, -0.422F))
                .texOffs(29, 0).addBox(-3F, -2.955F, -0.275F, 6F, 5F, 11F, new CubeDeformation(-0.125F, -0.157F, -0.37F))
                .texOffs(64, 0).addBox(-4F, -3.955F, 0.725F, 8F, 7F, 9F, new CubeDeformation(-0.031F, -0.2198F, -0.1908F))
                .texOffs(39, 19).addBox(-4.5F, -4.455F, 2.725F, 9F, 8F, 5F, new CubeDeformation(-0.113F, -0.4074F, -0.3454F))
                .texOffs(0, 19).addBox(-4.5F, -2.455F, 0.225F, 9F, 4F, 10F, new CubeDeformation(-0.153F, -0.3599F, -0.2804F))
                .texOffs(0, 0).addBox(-2F, -4.455F, 0.225F, 4F, 8F, 10F, new CubeDeformation(-0.0155F, -0.3674F, -0.2404F)),
                PartPose.offset(0F, 0.1F, 4.4F));
        PartDefinition p_spinnerets = p_abdomen.addOrReplaceChild("spinnerets", CubeListBuilder.create()
                .texOffs(36, 79).addBox(-0.95F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F))
                .texOffs(43, 79).addBox(-0.05F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(0F, 1.69F, 10.355F, -0.4363F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(63, 68).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(29, 34).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(-0.45F, -0.45F, -0.3F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, -1.9F, -0.8378F, 0.5585F, 0F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(72, 68).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(40, 45).addBox(-0.5F, -0.5F, -6.9F, 1F, 1F, 6F, new CubeDeformation(-0.025F, -0.025F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 1.598F, 0F, 0F));
        PartDefinition p_right_front_foot = p_right_front_shin.addOrReplaceChild("right_front_foot", CubeListBuilder.create()
                .texOffs(96, 53).addBox(-0.5F, -0.5F, -4.932F, 1F, 1F, 5F, new CubeDeformation(-0.125F, -0.125F, -0.068F))
                .texOffs(81, 68).addBox(-0.5F, -0.5F, -7.682F, 1F, 1F, 3F, new CubeDeformation(-0.23F, -0.23F, -0.082F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 0.3917F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(90, 68).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(46, 34).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(-0.45F, -0.45F, -0.3F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, -1.9F, -0.8378F, -0.5585F, 0F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(99, 68).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(55, 45).addBox(-0.5F, -0.5F, -6.9F, 1F, 1F, 6F, new CubeDeformation(-0.025F, -0.025F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 1.598F, 0F, 0F));
        PartDefinition p_left_front_foot = p_left_front_shin.addOrReplaceChild("left_front_foot", CubeListBuilder.create()
                .texOffs(109, 53).addBox(-0.5F, -0.5F, -4.932F, 1F, 1F, 5F, new CubeDeformation(-0.125F, -0.125F, -0.068F))
                .texOffs(108, 68).addBox(-0.5F, -0.5F, -7.682F, 1F, 1F, 3F, new CubeDeformation(-0.23F, -0.23F, -0.082F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 0.3917F, 0F, 0F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(117, 68).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(70, 45).addBox(-1F, -1F, -6.3F, 2F, 2F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(-3F, 0.9F, -0.2F, -0.8727F, 1.1868F, 0F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(0, 74).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(0, 61).addBox(-0.5F, -0.5F, -6.1F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -6.2F, 1.8481F, 0F, 0F));
        PartDefinition p_right_mid_front_foot = p_right_mid_front_shin.addOrReplaceChild("right_mid_front_foot", CubeListBuilder.create()
                .texOffs(13, 61).addBox(-0.5F, -0.5F, -4.612F, 1F, 1F, 5F, new CubeDeformation(-0.125F, -0.125F, -0.388F))
                .texOffs(9, 74).addBox(-0.5F, -0.5F, -6.862F, 1F, 1F, 3F, new CubeDeformation(-0.23F, -0.23F, -0.262F)),
                PartPose.offsetAndRotation(0F, 0F, -6F, 0.2114F, 0F, 0F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(18, 74).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(85, 45).addBox(-1F, -1F, -6.3F, 2F, 2F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(3F, 0.9F, -0.2F, -0.8727F, -1.1868F, 0F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(27, 74).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(26, 61).addBox(-0.5F, -0.5F, -6.1F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -6.2F, 1.8481F, 0F, 0F));
        PartDefinition p_left_mid_front_foot = p_left_mid_front_shin.addOrReplaceChild("left_mid_front_foot", CubeListBuilder.create()
                .texOffs(39, 61).addBox(-0.5F, -0.5F, -4.612F, 1F, 1F, 5F, new CubeDeformation(-0.125F, -0.125F, -0.388F))
                .texOffs(36, 74).addBox(-0.5F, -0.5F, -6.862F, 1F, 1F, 3F, new CubeDeformation(-0.23F, -0.23F, -0.262F)),
                PartPose.offsetAndRotation(0F, 0F, -6F, 0.2114F, 0F, 0F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(45, 74).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(100, 45).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.3F)),
                PartPose.offsetAndRotation(-3F, 0.9F, 1.5F, -0.9076F, 1.85F, 0F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(54, 74).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(52, 61).addBox(-0.5F, -0.5F, -5.9F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -5.8F, 2.0448F, 0F, 0F));
        PartDefinition p_right_mid_back_foot = p_right_mid_back_shin.addOrReplaceChild("right_mid_back_foot", CubeListBuilder.create()
                .texOffs(78, 61).addBox(-0.5F, -0.5F, -3.984F, 1F, 1F, 4F, new CubeDeformation(-0.125F, -0.125F, -0.016F))
                .texOffs(63, 74).addBox(-0.5F, -0.5F, -6.534F, 1F, 1F, 3F, new CubeDeformation(-0.23F, -0.23F, -0.334F)),
                PartPose.offsetAndRotation(0F, 0F, -5.6F, 0.0845F, 0F, 0F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(72, 74).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(0, 53).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.3F)),
                PartPose.offsetAndRotation(3F, 0.9F, 1.5F, -0.9076F, -1.85F, 0F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(81, 74).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(65, 61).addBox(-0.5F, -0.5F, -5.9F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -5.8F, 2.0448F, 0F, 0F));
        PartDefinition p_left_mid_back_foot = p_left_mid_back_shin.addOrReplaceChild("left_mid_back_foot", CubeListBuilder.create()
                .texOffs(89, 61).addBox(-0.5F, -0.5F, -3.984F, 1F, 1F, 4F, new CubeDeformation(-0.125F, -0.125F, -0.016F))
                .texOffs(90, 74).addBox(-0.5F, -0.5F, -6.534F, 1F, 1F, 3F, new CubeDeformation(-0.23F, -0.23F, -0.334F)),
                PartPose.offsetAndRotation(0F, 0F, -5.6F, 0.0845F, 0F, 0F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(99, 74).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(63, 34).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(-0.45F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, 3F, -0.8029F, 2.4784F, 0F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(108, 74).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(15, 53).addBox(-0.5F, -0.5F, -7.1F, 1F, 1F, 6F, new CubeDeformation(-0.025F, -0.025F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 1.4228F, 0F, 0F));
        PartDefinition p_right_back_foot = p_right_back_shin.addOrReplaceChild("right_back_foot", CubeListBuilder.create()
                .texOffs(30, 53).addBox(-0.5F, -0.5F, -5.688F, 1F, 1F, 6F, new CubeDeformation(-0.125F, -0.125F, -0.312F))
                .texOffs(100, 61).addBox(-0.5F, -0.5F, -8.838F, 1F, 1F, 4F, new CubeDeformation(-0.23F, -0.23F, -0.438F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 0.4971F, 0F, 0F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(117, 74).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(80, 34).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(-0.45F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, 3F, -0.8029F, -2.4784F, 0F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(0, 79).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(45, 53).addBox(-0.5F, -0.5F, -7.1F, 1F, 1F, 6F, new CubeDeformation(-0.025F, -0.025F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 1.4228F, 0F, 0F));
        PartDefinition p_left_back_foot = p_left_back_shin.addOrReplaceChild("left_back_foot", CubeListBuilder.create()
                .texOffs(60, 53).addBox(-0.5F, -0.5F, -5.688F, 1F, 1F, 6F, new CubeDeformation(-0.125F, -0.125F, -0.312F))
                .texOffs(111, 61).addBox(-0.5F, -0.5F, -8.838F, 1F, 1F, 4F, new CubeDeformation(-0.23F, -0.23F, -0.438F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 0.4971F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
