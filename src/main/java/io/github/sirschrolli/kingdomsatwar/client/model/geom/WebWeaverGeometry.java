package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Netzweberin (3.3.4, seit 1.0 Beta 2 auf dem naturgetreuen Spinnen-Skelett, Knochen siehe SpiderRig) mit sehr langen Beinen, Seidenballen als Hinterleib und hängendem Faden (thread) an den Spinnwarzen.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class WebWeaverGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private WebWeaverGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(41, 22).addBox(-3.5F, -1.25F, -3F, 7F, 3F, 7F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(155, 37).addBox(-4F, -0.55F, -2F, 8F, 2F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F))
                .texOffs(182, 37).addBox(-2.5F, -2.05F, -2.6F, 5F, 1F, 6F, new CubeDeformation(0F, -0.15F, -0.4F))
                .texOffs(60, 47).addBox(-2.5F, 1.45F, -2.1F, 5F, 1F, 5F, new CubeDeformation(0F, -0.25F, -0.1F))
                .texOffs(187, 47).addBox(-1F, -0.75F, 3.25F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.35F)),
                PartPose.offset(0F, 16.5F, -2.4F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(205, 37).addBox(-2.5F, -1.85F, -2.65F, 5F, 4F, 3F, new CubeDeformation(-0.1F, -0.25F, -0.25F))
                .texOffs(126, 55).addBox(-2F, -2.3F, -2.15F, 4F, 1F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.05F))
                .texOffs(163, 55).addBox(-1.825F, -1.625F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(168, 55).addBox(-0.875F, -1.525F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.125F, -0.125F, -0.325F))
                .texOffs(173, 55).addBox(-0.125F, -1.525F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.125F, -0.125F, -0.325F))
                .texOffs(178, 55).addBox(0.825F, -1.625F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(183, 55).addBox(-1.725F, -2.575F, -1.8F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.325F, -0.2F))
                .texOffs(188, 55).addBox(0.725F, -2.575F, -1.8F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.325F, -0.2F)),
                PartPose.offset(0F, -0.5F, -2.6F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(169, 47).addBox(-1F, -0.135F, -1.0525F, 2F, 3F, 2F, new CubeDeformation(-0.16F, -0.135F, -0.16F))
                .texOffs(153, 55).addBox(-0.25F, 2.15F, -1.0125F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.475F, -0.225F)),
                PartPose.offsetAndRotation(-0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_right_palp = p_head.addOrReplaceChild("right_palp", CubeListBuilder.create()
                .texOffs(196, 47).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(-1.95F, 1.3F, -1.4F, 0.4887F, 0.3142F, 0F));
        PartDefinition p_right_palp_tip = p_right_palp.addOrReplaceChild("right_palp_tip", CubeListBuilder.create()
                .texOffs(205, 47).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(178, 47).addBox(-1F, -0.135F, -1.0525F, 2F, 3F, 2F, new CubeDeformation(-0.16F, -0.135F, -0.16F))
                .texOffs(158, 55).addBox(-0.75F, 2.15F, -1.0125F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.475F, -0.225F)),
                PartPose.offsetAndRotation(0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_left_palp = p_head.addOrReplaceChild("left_palp", CubeListBuilder.create()
                .texOffs(214, 47).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(1.95F, 1.3F, -1.4F, 0.4887F, -0.3142F, 0F));
        PartDefinition p_left_palp_tip = p_left_palp.addOrReplaceChild("left_palp_tip", CubeListBuilder.create()
                .texOffs(223, 47).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-6F, -3.465F, 2.6F, 12F, 6F, 8F, new CubeDeformation(-0.375F, -0.231F, -0.072F))
                .texOffs(119, 0).addBox(-3.5F, -5.465F, 2.6F, 7F, 10F, 8F, new CubeDeformation(-0.125F, -0.385F, -0.112F))
                .texOffs(78, 0).addBox(-3.5F, -3.465F, 0.1F, 7F, 6F, 13F, new CubeDeformation(-0.085F, -0.191F, -0.02F))
                .texOffs(35, 0).addBox(-5F, -4.465F, 1.1F, 10F, 8F, 11F, new CubeDeformation(-0.275F, -0.1234F, -0.0568F))
                .texOffs(197, 0).addBox(-5.5F, -4.965F, 3.6F, 11F, 9F, 6F, new CubeDeformation(-0.325F, -0.2542F, -0.2784F))
                .texOffs(150, 0).addBox(-5.5F, -2.465F, 0.6F, 11F, 4F, 12F, new CubeDeformation(-0.285F, -0.0617F, -0.0384F))
                .texOffs(0, 0).addBox(-2.5F, -4.965F, 0.6F, 5F, 9F, 12F, new CubeDeformation(-0.1375F, -0.2142F, 0.0016F)),
                PartPose.offset(0F, 0.1F, 4.4F));
        PartDefinition p_spinnerets = p_abdomen.addOrReplaceChild("spinnerets", CubeListBuilder.create()
                .texOffs(139, 55).addBox(-0.95F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F))
                .texOffs(146, 55).addBox(-0.05F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(0F, 2.07F, 13.08F, -0.4363F, 0F, 0F));
        PartDefinition p_thread = p_spinnerets.addOrReplaceChild("thread", CubeListBuilder.create()
                .texOffs(154, 22).addBox(-0.5F, 0F, -0.5F, 1F, 9F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 1F, 0.4363F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(232, 47).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.287F, -0.287F, -0.2F))
                .texOffs(70, 22).addBox(-1F, -1F, -9.1F, 2F, 2F, 8F, new CubeDeformation(-0.425F, -0.425F, -0.3F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, -1.9F, -0.9774F, 0.5236F, 0F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(241, 47).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(159, 22).addBox(-0.5F, -0.5F, -8.9F, 1F, 1F, 8F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -8.8F, 1.4954F, 0F, 0F));
        PartDefinition p_right_front_foot = p_right_front_shin.addOrReplaceChild("right_front_foot", CubeListBuilder.create()
                .texOffs(19, 37).addBox(-0.5F, -0.5F, -6.764F, 1F, 1F, 7F, new CubeDeformation(-0.1F, -0.1F, -0.236F))
                .texOffs(81, 47).addBox(-0.5F, -0.5F, -10.314F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.114F)),
                PartPose.offsetAndRotation(0F, 0F, -8.6F, 0.6688F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(0, 55).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.287F, -0.287F, -0.2F))
                .texOffs(91, 22).addBox(-1F, -1F, -9.1F, 2F, 2F, 8F, new CubeDeformation(-0.425F, -0.425F, -0.3F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, -1.9F, -0.9774F, -0.5236F, 0F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(9, 55).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(178, 22).addBox(-0.5F, -0.5F, -8.9F, 1F, 1F, 8F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -8.8F, 1.4954F, 0F, 0F));
        PartDefinition p_left_front_foot = p_left_front_shin.addOrReplaceChild("left_front_foot", CubeListBuilder.create()
                .texOffs(36, 37).addBox(-0.5F, -0.5F, -6.764F, 1F, 1F, 7F, new CubeDeformation(-0.1F, -0.1F, -0.236F))
                .texOffs(92, 47).addBox(-0.5F, -0.5F, -10.314F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.114F)),
                PartPose.offsetAndRotation(0F, 0F, -8.6F, 0.6688F, 0F, 0F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(18, 55).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.287F, -0.287F, -0.2F))
                .texOffs(197, 22).addBox(-1F, -1F, -8.1F, 2F, 2F, 7F, new CubeDeformation(-0.425F, -0.425F, -0.3F)),
                PartPose.offsetAndRotation(-3F, 0.9F, -0.2F, -0.9774F, 1.1519F, 0F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(27, 55).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(53, 37).addBox(-0.5F, -0.5F, -7.9F, 1F, 1F, 7F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -7.8F, 1.6139F, 0F, 0F));
        PartDefinition p_right_mid_front_foot = p_right_mid_front_shin.addOrReplaceChild("right_mid_front_foot", CubeListBuilder.create()
                .texOffs(222, 37).addBox(-0.5F, -0.5F, -5.816F, 1F, 1F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.184F))
                .texOffs(103, 47).addBox(-0.5F, -0.5F, -9.166F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.366F)),
                PartPose.offsetAndRotation(0F, 0F, -7.6F, 0.5853F, 0F, 0F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(36, 55).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.287F, -0.287F, -0.2F))
                .texOffs(216, 22).addBox(-1F, -1F, -8.1F, 2F, 2F, 7F, new CubeDeformation(-0.425F, -0.425F, -0.3F)),
                PartPose.offsetAndRotation(3F, 0.9F, -0.2F, -0.9774F, -1.1519F, 0F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(45, 55).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(70, 37).addBox(-0.5F, -0.5F, -7.9F, 1F, 1F, 7F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -7.8F, 1.6139F, 0F, 0F));
        PartDefinition p_left_mid_front_foot = p_left_mid_front_shin.addOrReplaceChild("left_mid_front_foot", CubeListBuilder.create()
                .texOffs(237, 37).addBox(-0.5F, -0.5F, -5.816F, 1F, 1F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.184F))
                .texOffs(114, 47).addBox(-0.5F, -0.5F, -9.166F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.366F)),
                PartPose.offsetAndRotation(0F, 0F, -7.6F, 0.5853F, 0F, 0F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(54, 55).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.287F, -0.287F, -0.2F))
                .texOffs(87, 37).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(-0.425F, -0.425F, -0.1F)),
                PartPose.offsetAndRotation(-3F, 0.9F, 1.5F, -1.0123F, 1.885F, 0F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(63, 55).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(0, 47).addBox(-0.5F, -0.5F, -7.1F, 1F, 1F, 6F, new CubeDeformation(0F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 1.7345F, 0F, 0F));
        PartDefinition p_right_mid_back_foot = p_right_mid_back_shin.addOrReplaceChild("right_mid_back_foot", CubeListBuilder.create()
                .texOffs(15, 47).addBox(-0.5F, -0.5F, -5.624F, 1F, 1F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.376F))
                .texOffs(125, 47).addBox(-0.5F, -0.5F, -8.674F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.474F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 0.5344F, 0F, 0F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(72, 55).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.287F, -0.287F, -0.2F))
                .texOffs(104, 37).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(-0.425F, -0.425F, -0.1F)),
                PartPose.offsetAndRotation(3F, 0.9F, 1.5F, -1.0123F, -1.885F, 0F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(81, 55).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(30, 47).addBox(-0.5F, -0.5F, -7.1F, 1F, 1F, 6F, new CubeDeformation(0F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 1.7345F, 0F, 0F));
        PartDefinition p_left_mid_back_foot = p_left_mid_back_shin.addOrReplaceChild("left_mid_back_foot", CubeListBuilder.create()
                .texOffs(45, 47).addBox(-0.5F, -0.5F, -5.624F, 1F, 1F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.376F))
                .texOffs(136, 47).addBox(-0.5F, -0.5F, -8.674F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.474F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 0.5344F, 0F, 0F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(90, 55).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.287F, -0.287F, -0.2F))
                .texOffs(112, 22).addBox(-1F, -1F, -9.3F, 2F, 2F, 8F, new CubeDeformation(-0.425F, -0.425F, -0.1F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, 3F, -0.9425F, 2.5133F, 0F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(99, 55).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(235, 22).addBox(-0.5F, -0.5F, -9.1F, 1F, 1F, 8F, new CubeDeformation(0F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -9.2F, 1.4026F, 0F, 0F));
        PartDefinition p_right_back_foot = p_right_back_shin.addOrReplaceChild("right_back_foot", CubeListBuilder.create()
                .texOffs(121, 37).addBox(-0.5F, -0.5F, -6.956F, 1F, 1F, 7F, new CubeDeformation(-0.1F, -0.1F, -0.044F))
                .texOffs(147, 47).addBox(-0.5F, -0.5F, -10.806F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.006F)),
                PartPose.offsetAndRotation(0F, 0F, -9F, 0.6918F, 0F, 0F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(108, 55).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.287F, -0.287F, -0.2F))
                .texOffs(133, 22).addBox(-1F, -1F, -9.3F, 2F, 2F, 8F, new CubeDeformation(-0.425F, -0.425F, -0.1F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, 3F, -0.9425F, -2.5133F, 0F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(117, 55).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(0, 37).addBox(-0.5F, -0.5F, -9.1F, 1F, 1F, 8F, new CubeDeformation(0F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -9.2F, 1.4026F, 0F, 0F));
        PartDefinition p_left_back_foot = p_left_back_shin.addOrReplaceChild("left_back_foot", CubeListBuilder.create()
                .texOffs(138, 37).addBox(-0.5F, -0.5F, -6.956F, 1F, 1F, 7F, new CubeDeformation(-0.1F, -0.1F, -0.044F))
                .texOffs(158, 47).addBox(-0.5F, -0.5F, -10.806F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.006F)),
                PartPose.offsetAndRotation(0F, 0F, -9F, 0.6918F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
