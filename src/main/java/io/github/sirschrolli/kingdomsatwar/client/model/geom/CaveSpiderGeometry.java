package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Höhlenspinne (seit 1.0 Beta 2: Skelett der Spinne mit sehr langen, dünnen Beinen und hohem, rundem Hinterleib; im Spiel 0,7-fach).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class CaveSpiderGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private CaveSpiderGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(99, 19).addBox(-3.5F, -1.25F, -3F, 7F, 3F, 7F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(68, 45).addBox(-4F, -0.55F, -2F, 8F, 2F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F))
                .texOffs(95, 45).addBox(-2.5F, -2.05F, -2.6F, 5F, 1F, 6F, new CubeDeformation(0F, -0.15F, -0.4F))
                .texOffs(45, 62).addBox(-2.5F, 1.45F, -2.1F, 5F, 1F, 5F, new CubeDeformation(0F, -0.25F, -0.1F))
                .texOffs(73, 70).addBox(-1F, -0.75F, 3.25F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.35F)),
                PartPose.offset(0F, 16.5F, -2.4F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 54).addBox(-2.5F, -1.85F, -2.65F, 5F, 4F, 3F, new CubeDeformation(-0.1F, -0.25F, -0.25F))
                .texOffs(27, 81).addBox(-2F, -2.3F, -2.15F, 4F, 1F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.05F))
                .texOffs(54, 81).addBox(-1.825F, -1.625F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(59, 81).addBox(-0.875F, -1.525F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.125F, -0.125F, -0.325F))
                .texOffs(64, 81).addBox(-0.125F, -1.525F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.125F, -0.125F, -0.325F))
                .texOffs(69, 81).addBox(0.825F, -1.625F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(74, 81).addBox(-1.725F, -2.575F, -1.8F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.325F, -0.2F))
                .texOffs(79, 81).addBox(0.725F, -2.575F, -1.8F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.325F, -0.2F)),
                PartPose.offset(0F, -0.5F, -2.6F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(55, 70).addBox(-1F, -0.33F, -1.045F, 2F, 3F, 2F, new CubeDeformation(-0.28F, -0.33F, -0.28F))
                .texOffs(84, 81).addBox(-0.25F, 2.2F, -0.9F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.225F)),
                PartPose.offsetAndRotation(-0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_right_palp = p_head.addOrReplaceChild("right_palp", CubeListBuilder.create()
                .texOffs(82, 70).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(-1.95F, 1.3F, -1.4F, 0.4887F, 0.3142F, 0F));
        PartDefinition p_right_palp_tip = p_right_palp.addOrReplaceChild("right_palp_tip", CubeListBuilder.create()
                .texOffs(91, 70).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(64, 70).addBox(-1F, -0.33F, -1.045F, 2F, 3F, 2F, new CubeDeformation(-0.28F, -0.33F, -0.28F))
                .texOffs(89, 81).addBox(-0.75F, 2.2F, -0.9F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.225F)),
                PartPose.offsetAndRotation(0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_left_palp = p_head.addOrReplaceChild("left_palp", CubeListBuilder.create()
                .texOffs(100, 70).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(1.95F, 1.3F, -1.4F, 0.4887F, -0.3142F, 0F));
        PartDefinition p_left_palp_tip = p_left_palp.addOrReplaceChild("left_palp_tip", CubeListBuilder.create()
                .texOffs(109, 70).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(68, 19).addBox(-4.5F, -2.9575F, 2.06F, 9F, 5F, 6F, new CubeDeformation(0F, -0.0505F, -0.0192F))
                .texOffs(97, 0).addBox(-3F, -4.9575F, 2.06F, 6F, 9F, 6F, new CubeDeformation(-0.3F, -0.4175F, 0.0208F))
                .texOffs(64, 0).addBox(-3F, -2.9575F, 0.06F, 6F, 5F, 10F, new CubeDeformation(-0.26F, -0.0105F, -0.032F))
                .texOffs(29, 0).addBox(-4F, -3.9575F, 0.56F, 8F, 7F, 9F, new CubeDeformation(-0.22F, -0.0707F, -0.3269F))
                .texOffs(39, 19).addBox(-4.5F, -4.4575F, 2.56F, 9F, 8F, 5F, new CubeDeformation(-0.36F, -0.2441F, -0.4134F))
                .texOffs(0, 19).addBox(-4.5F, -2.4575F, 0.06F, 9F, 4F, 10F, new CubeDeformation(-0.32F, -0.2854F, -0.4294F))
                .texOffs(0, 0).addBox(-2F, -4.4575F, 0.06F, 4F, 8F, 10F, new CubeDeformation(-0.11F, -0.2041F, -0.3894F)),
                PartPose.offset(0F, 0.1F, 4.4F));
        PartDefinition p_spinnerets = p_abdomen.addOrReplaceChild("spinnerets", CubeListBuilder.create()
                .texOffs(40, 81).addBox(-0.95F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F))
                .texOffs(47, 81).addBox(-0.05F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(0F, 1.785F, 10.028F, -0.4363F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(118, 70).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.256F, -0.256F, -0.2F))
                .texOffs(0, 34).addBox(-1F, -1F, -9F, 2F, 2F, 8F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, -1.9F, -0.9774F, 0.5236F, 0F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(0, 76).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(42, 34).addBox(-0.5F, -0.5F, -8.8F, 1F, 1F, 8F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -8.6F, 1.5741F, 0F, 0F));
        PartDefinition p_right_front_foot = p_right_front_shin.addOrReplaceChild("right_front_foot", CubeListBuilder.create()
                .texOffs(0, 45).addBox(-0.5F, -0.5F, -6.7F, 1F, 1F, 7F, new CubeDeformation(-0.1F, -0.1F, -0.3F))
                .texOffs(118, 62).addBox(-0.5F, -0.5F, -10.15F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0F, -8.4F, 0.4854F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(9, 76).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.256F, -0.256F, -0.2F))
                .texOffs(21, 34).addBox(-1F, -1F, -9F, 2F, 2F, 8F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, -1.9F, -0.9774F, -0.5236F, 0F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(18, 76).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(61, 34).addBox(-0.5F, -0.5F, -8.8F, 1F, 1F, 8F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -8.6F, 1.5741F, 0F, 0F));
        PartDefinition p_left_front_foot = p_left_front_shin.addOrReplaceChild("left_front_foot", CubeListBuilder.create()
                .texOffs(17, 45).addBox(-0.5F, -0.5F, -6.7F, 1F, 1F, 7F, new CubeDeformation(-0.1F, -0.1F, -0.3F))
                .texOffs(0, 70).addBox(-0.5F, -0.5F, -10.15F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0F, -8.4F, 0.4854F, 0F, 0F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(27, 76).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.256F, -0.256F, -0.2F))
                .texOffs(80, 34).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0.9F, -0.2F, -0.9774F, 1.1519F, 0F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(36, 76).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(17, 54).addBox(-0.5F, -0.5F, -7.2F, 1F, 1F, 6F),
                PartPose.offsetAndRotation(0F, 0F, -7.6F, 1.7348F, 0F, 0F));
        PartDefinition p_right_mid_front_foot = p_right_mid_front_shin.addOrReplaceChild("right_mid_front_foot", CubeListBuilder.create()
                .texOffs(32, 54).addBox(-0.5F, -0.5F, -5.688F, 1F, 1F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.312F))
                .texOffs(11, 70).addBox(-0.5F, -0.5F, -8.838F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.438F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 0.3945F, 0F, 0F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(45, 76).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.256F, -0.256F, -0.2F))
                .texOffs(99, 34).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0.9F, -0.2F, -0.9774F, -1.1519F, 0F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(54, 76).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(47, 54).addBox(-0.5F, -0.5F, -7.2F, 1F, 1F, 6F),
                PartPose.offsetAndRotation(0F, 0F, -7.6F, 1.7348F, 0F, 0F));
        PartDefinition p_left_mid_front_foot = p_left_mid_front_shin.addOrReplaceChild("left_mid_front_foot", CubeListBuilder.create()
                .texOffs(62, 54).addBox(-0.5F, -0.5F, -5.688F, 1F, 1F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.312F))
                .texOffs(22, 70).addBox(-0.5F, -0.5F, -8.838F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.438F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 0.3945F, 0F, 0F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(63, 76).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(77, 54).addBox(-1F, -1F, -6.2F, 2F, 2F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.2F)),
                PartPose.offsetAndRotation(-3F, 0.9F, 1.5F, -0.9425F, 1.85F, 0F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(72, 76).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(66, 62).addBox(-0.5F, -0.5F, -5.9F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -6F, 2.042F, 0F, 0F));
        PartDefinition p_right_mid_back_foot = p_right_mid_back_shin.addOrReplaceChild("right_mid_back_foot", CubeListBuilder.create()
                .texOffs(79, 62).addBox(-0.5F, -0.5F, -4.612F, 1F, 1F, 5F, new CubeDeformation(-0.125F, -0.125F, -0.388F))
                .texOffs(81, 76).addBox(-0.5F, -0.5F, -6.862F, 1F, 1F, 3F, new CubeDeformation(-0.23F, -0.23F, -0.262F)),
                PartPose.offsetAndRotation(0F, 0F, -5.6F, 0.1222F, 0F, 0F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(90, 76).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.318F, -0.318F, -0.2F))
                .texOffs(92, 54).addBox(-1F, -1F, -6.2F, 2F, 2F, 5F, new CubeDeformation(-0.45F, -0.45F, -0.2F)),
                PartPose.offsetAndRotation(3F, 0.9F, 1.5F, -0.9425F, -1.85F, 0F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(99, 76).addBox(-1F, -1.019F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.43F, -0.43F, -0.25F))
                .texOffs(92, 62).addBox(-0.5F, -0.5F, -5.9F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -6F, 2.042F, 0F, 0F));
        PartDefinition p_left_mid_back_foot = p_left_mid_back_shin.addOrReplaceChild("left_mid_back_foot", CubeListBuilder.create()
                .texOffs(105, 62).addBox(-0.5F, -0.5F, -4.612F, 1F, 1F, 5F, new CubeDeformation(-0.125F, -0.125F, -0.388F))
                .texOffs(108, 76).addBox(-0.5F, -0.5F, -6.862F, 1F, 1F, 3F, new CubeDeformation(-0.23F, -0.23F, -0.262F)),
                PartPose.offsetAndRotation(0F, 0F, -5.6F, 0.1222F, 0F, 0F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(117, 76).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.256F, -0.256F, -0.2F))
                .texOffs(34, 45).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, 3F, -0.9076F, 2.4435F, 0F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(0, 81).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(107, 54).addBox(-0.5F, -0.5F, -7F, 1F, 1F, 6F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 1.6511F, 0F, 0F));
        PartDefinition p_right_back_foot = p_right_back_shin.addOrReplaceChild("right_back_foot", CubeListBuilder.create()
                .texOffs(0, 62).addBox(-0.5F, -0.5F, -5.624F, 1F, 1F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.376F))
                .texOffs(33, 70).addBox(-0.5F, -0.5F, -8.674F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.474F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 0.4084F, 0F, 0F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(9, 81).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.256F, -0.256F, -0.2F))
                .texOffs(51, 45).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, 3F, -0.9076F, -2.4435F, 0F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(18, 81).addBox(-1F, -1.02F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(15, 62).addBox(-0.5F, -0.5F, -7F, 1F, 1F, 6F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 1.6511F, 0F, 0F));
        PartDefinition p_left_back_foot = p_left_back_shin.addOrReplaceChild("left_back_foot", CubeListBuilder.create()
                .texOffs(30, 62).addBox(-0.5F, -0.5F, -5.624F, 1F, 1F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.376F))
                .texOffs(44, 70).addBox(-0.5F, -0.5F, -8.674F, 1F, 1F, 4F, new CubeDeformation(-0.212F, -0.212F, -0.474F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 0.4084F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
