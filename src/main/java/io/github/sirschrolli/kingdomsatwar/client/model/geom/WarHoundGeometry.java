package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Kriegshunds (2.0): Leib mit Decke, Rückenschienen, Schulterstücken und Brustblech (body), Lende (loin) mit Rute (tail, tail_tip), Nacken (neck) mit Stachelhalsband (collar), Kopf (head) mit Fang (jaw), gestutzten Ohren (ear_l, ear_r) und Hirnhaube (helm), Beine in drei Gliedern (<seite>_front_leg → _shin → _paw, <seite>_hind_leg → _shin → _foot).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class WarHoundGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private WarHoundGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -3.9F, -8.3F, 8F, 8F, 9F, new CubeDeformation(-0.1F, -0.2F, -0.3F))
                .texOffs(159, 18).addBox(-3.5F, -4.45F, -7.7F, 7F, 1F, 8F, new CubeDeformation(-0.4F, -0.05F, -0.1F))
                .texOffs(37, 18).addBox(-3.5F, 3.3F, -8F, 7F, 2F, 8F, new CubeDeformation(-0.4F, -0.4F, -0.4F))
                .texOffs(112, 29).addBox(-3F, -2.4F, -8.75F, 6F, 6F, 1F, new CubeDeformation(0F, 0F, -0.05F))
                .texOffs(35, 0).addBox(-4.5F, -4.45F, -7.35F, 9F, 7F, 8F, new CubeDeformation(-0.2F, -0.35F, -0.35F))
                .texOffs(124, 18).addBox(-4.5F, 1.6F, -7.4F, 9F, 1F, 8F, new CubeDeformation(-0.05F, -0.1F, -0.3F))
                .texOffs(128, 38).addBox(-3F, -5.45F, -6.7F, 6F, 2F, 3F, new CubeDeformation(-0.3F, -0.45F, -0.1F))
                .texOffs(120, 45).addBox(-0.5F, -5.6F, -6.75F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.25F, -0.45F))
                .texOffs(147, 38).addBox(-3F, -5.33F, -4.3F, 6F, 2F, 3F, new CubeDeformation(-0.4F, -0.45F, -0.1F))
                .texOffs(129, 45).addBox(-0.5F, -5.48F, -4.35F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.25F, -0.45F))
                .texOffs(204, 38).addBox(-2.5F, -5.21F, -1.9F, 5F, 2F, 3F, new CubeDeformation(0F, -0.45F, -0.1F))
                .texOffs(138, 45).addBox(-0.5F, -5.36F, -1.95F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.25F, -0.45F))
                .texOffs(219, 18).addBox(4F, -3.85F, -6.9F, 1F, 3F, 5F, new CubeDeformation(-0.15F, -0.15F, 0F))
                .texOffs(142, 29).addBox(4.12F, -1.45F, -7F, 1F, 2F, 5F, new CubeDeformation(-0.15F, -0.05F, -0.3F))
                .texOffs(92, 38).addBox(4F, -0.25F, -6.6F, 1F, 2F, 4F, new CubeDeformation(-0.15F, -0.35F, -0.2F))
                .texOffs(110, 18).addBox(3.9F, -4.2F, -2.1F, 1F, 8F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.4F))
                .texOffs(147, 45).addBox(4.15F, 0.25F, -2.1F, 1F, 2F, 2F, new CubeDeformation(-0.3F, -0.25F, -0.15F))
                .texOffs(232, 18).addBox(-5F, -3.85F, -6.9F, 1F, 3F, 5F, new CubeDeformation(-0.15F, -0.15F, 0F))
                .texOffs(155, 29).addBox(-5.12F, -1.45F, -7F, 1F, 2F, 5F, new CubeDeformation(-0.15F, -0.05F, -0.3F))
                .texOffs(103, 38).addBox(-5F, -0.25F, -6.6F, 1F, 2F, 4F, new CubeDeformation(-0.15F, -0.35F, -0.2F))
                .texOffs(117, 18).addBox(-4.9F, -4.2F, -2.1F, 1F, 8F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.4F))
                .texOffs(154, 45).addBox(-5.15F, 0.25F, -2.1F, 1F, 2F, 2F, new CubeDeformation(-0.3F, -0.25F, -0.15F))
                .texOffs(22, 45).addBox(-4.5F, 3.55F, -2.1F, 9F, 2F, 2F, new CubeDeformation(-0.3F, -0.35F, -0.4F))
                .texOffs(51, 38).addBox(-3F, -1.85F, -9.55F, 6F, 5F, 1F, new CubeDeformation(-0.2F, -0.15F, -0.05F))
                .texOffs(175, 45).addBox(-2F, 2.25F, -9.4F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.1F))
                .texOffs(9, 51).addBox(-1F, -0.5F, -10.1F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.25F)),
                PartPose.offset(0F, 12.4F, 0F));
        PartDefinition p_loin = p_body.addOrReplaceChild("loin", CubeListBuilder.create()
                .texOffs(103, 0).addBox(-3.5F, -3.1F, -0.7F, 7F, 6F, 6F, new CubeDeformation(-0.2F, 0F, -0.3F))
                .texOffs(193, 0).addBox(-4F, -3.45F, 3.8F, 8F, 6F, 5F, new CubeDeformation(-0.4F, -0.05F, -0.2F))
                .texOffs(190, 18).addBox(-3F, -4F, 0.3F, 6F, 1F, 8F, new CubeDeformation(-0.2F, -0.1F, -0.1F))
                .texOffs(70, 0).addBox(-4F, -4.05F, -0.3F, 8F, 6F, 8F, new CubeDeformation(-0.05F, -0.3F, 0F))
                .texOffs(0, 18).addBox(-4.5F, 1.1F, -0.775F, 9F, 1F, 9F, new CubeDeformation(-0.4F, -0.1F, -0.425F))
                .texOffs(45, 45).addBox(-2.5F, -4.4F, 0.55F, 5F, 1F, 3F, new CubeDeformation(-0.1F, 0F, -0.15F))
                .texOffs(16, 51).addBox(-0.5F, -5F, 1F, 1F, 1F, 2F, new CubeDeformation(-0.1F, -0.25F, 0F))
                .texOffs(62, 45).addBox(-2.5F, -4.3F, 2.95F, 5F, 1F, 3F, new CubeDeformation(-0.2F, 0F, -0.15F))
                .texOffs(23, 51).addBox(-0.5F, -4.9F, 3.4F, 1F, 1F, 2F, new CubeDeformation(-0.1F, -0.25F, 0F))
                .texOffs(79, 45).addBox(-2.5F, -4.2F, 5.35F, 5F, 1F, 3F, new CubeDeformation(-0.3F, 0F, -0.11F))
                .texOffs(30, 51).addBox(-0.5F, -4.8F, 5.8F, 1F, 1F, 2F, new CubeDeformation(-0.1F, -0.25F, 0F)),
                PartPose.offset(0F, -0.5F, 0F));
        PartDefinition p_tail = p_loin.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(127, 29).addBox(-1F, -1F, -0.6F, 2F, 2F, 5F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2.6F, 8.2F, -0.6632F, 0F, 0F));
        PartDefinition p_tail_tip = p_tail.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(66, 38).addBox(-1F, -1F, -0.4F, 2F, 2F, 4F, new CubeDeformation(-0.3F, -0.3F, -0.2F))
                .texOffs(37, 51).addBox(-0.5F, -0.5F, 3.1F, 1F, 1F, 2F, new CubeDeformation(-0.08F, -0.08F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, 4F, 0.3142F, 0F, 0F));
        PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(130, 0).addBox(-3F, -2.9F, -4.9F, 6F, 6F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(51, 29).addBox(-2.5F, -3.5F, -4.8F, 5F, 1F, 6F, new CubeDeformation(-0.2F, -0.1F, -0.4F))
                .texOffs(74, 29).addBox(-2.5F, 2.35F, -4.4F, 5F, 2F, 5F, new CubeDeformation(-0.4F, -0.45F, -0.2F)),
                PartPose.offsetAndRotation(0F, -1.9F, -7F, -0.5236F, 0F, 0F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(68, 18).addBox(-3F, -3.2F, -4.1F, 6F, 5F, 5F, new CubeDeformation(-0.1F, -0.2F, -0.3F))
                .texOffs(166, 38).addBox(-2.5F, -3.65F, -3.5F, 5F, 1F, 4F, new CubeDeformation(-0.2F, -0.15F, -0.3F))
                .texOffs(216, 29).addBox(-3.5F, -0.65F, -3.4F, 7F, 3F, 3F, new CubeDeformation(-0.2F, -0.15F, 0F))
                .texOffs(120, 51).addBox(-3F, -2.05F, -4.4F, 6F, 1F, 1F, new CubeDeformation(-0.36F, -0.15F, -0.2F))
                .texOffs(44, 51).addBox(0.95F, -1.775F, -4.45F, 2F, 2F, 1F, new CubeDeformation(-0.35F, -0.425F, -0.11F))
                .texOffs(51, 51).addBox(-2.95F, -1.775F, -4.45F, 2F, 2F, 1F, new CubeDeformation(-0.35F, -0.425F, -0.11F))
                .texOffs(95, 29).addBox(-2F, -0.85F, -7.4F, 4F, 3F, 4F, new CubeDeformation(-0.05F, -0.15F, -0.1F))
                .texOffs(238, 38).addBox(-1.5F, -1.35F, -7.4F, 3F, 1F, 4F, new CubeDeformation(-0.05F, -0.2F, -0.4F))
                .texOffs(186, 45).addBox(-1.5F, -1.65F, -7.85F, 3F, 2F, 1F, new CubeDeformation(-0.35F, -0.35F, -0.1F))
                .texOffs(194, 29).addBox(1.45F, 0.1F, -7.3F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.4F, -0.16F))
                .texOffs(93, 51).addBox(0.75F, 1.45F, -7.25F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.25F))
                .texOffs(205, 29).addBox(-2.45F, 0.1F, -7.3F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.4F, -0.16F))
                .texOffs(98, 51).addBox(-1.75F, 1.45F, -7.25F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, -0.5F, -4.4F, 0.576F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(221, 38).addBox(-2F, 0F, -3.5F, 4F, 1F, 4F, new CubeDeformation(-0.4F, 0F, -0.1F))
                .texOffs(96, 45).addBox(-1.5F, 0.65F, -3.1F, 3F, 1F, 3F, new CubeDeformation(-0.3F, -0.25F, -0.2F))
                .texOffs(135, 51).addBox(0.475F, -0.85F, -3.575F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.05F, -0.275F))
                .texOffs(140, 51).addBox(-1.475F, -0.85F, -3.575F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.05F, -0.275F)),
                PartPose.offset(0F, 2F, -3.6F));
        PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create()
                .texOffs(58, 51).addBox(-1F, -1.5F, -0.5F, 2F, 2F, 1F, new CubeDeformation(0F, -0.2F, -0.05F))
                .texOffs(65, 51).addBox(-1F, -2.85F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.35F, -0.1F))
                .texOffs(145, 51).addBox(-0.5F, -3.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.15F, 0F, -0.2F)),
                PartPose.offsetAndRotation(2.1F, -2.9F, -0.9F, -0.2094F, 0F, 0.2793F));
        PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create()
                .texOffs(72, 51).addBox(-1F, -1.5F, -0.5F, 2F, 2F, 1F, new CubeDeformation(0F, -0.2F, -0.05F))
                .texOffs(79, 51).addBox(-1F, -2.85F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.35F, -0.1F))
                .texOffs(150, 51).addBox(-0.5F, -3.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.15F, 0F, -0.2F)),
                PartPose.offsetAndRotation(-2.1F, -2.9F, -0.9F, -0.2094F, 0F, -0.2793F));
        PartDefinition p_helm = p_head.addOrReplaceChild("helm", CubeListBuilder.create()
                .texOffs(26, 29).addBox(-3.5F, -3.8F, -4.4F, 7F, 2F, 5F, new CubeDeformation(-0.35F, -0.05F, -0.4F))
                .texOffs(185, 38).addBox(-2.5F, -4.4F, -3.9F, 5F, 1F, 4F, new CubeDeformation(0F, -0.15F, -0.3F))
                .texOffs(103, 51).addBox(-3.5F, -2.525F, -4.35F, 7F, 1F, 1F, new CubeDeformation(-0.25F, -0.175F, 0F))
                .texOffs(79, 38).addBox(-0.5F, -4.85F, -4.5F, 1F, 1F, 5F, new CubeDeformation(-0.05F, -0.1F, -0.4F))
                .texOffs(109, 45).addBox(-1F, -1.95F, -6.8F, 2F, 1F, 3F, new CubeDeformation(-0.05F, -0.2F, -0.2F))
                .texOffs(114, 38).addBox(2.75F, -2F, -2.75F, 1F, 4F, 2F, new CubeDeformation(-0.3F, 0F, -0.45F))
                .texOffs(161, 45).addBox(2.9F, -2.9F, -2.75F, 1F, 2F, 2F, new CubeDeformation(-0.3F, -0.4F, -0.3F))
                .texOffs(121, 38).addBox(-3.75F, -2F, -2.75F, 1F, 4F, 2F, new CubeDeformation(-0.3F, 0F, -0.45F))
                .texOffs(168, 45).addBox(-3.9F, -2.9F, -2.75F, 1F, 2F, 2F, new CubeDeformation(-0.3F, -0.4F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_collar = p_neck.addOrReplaceChild("collar", CubeListBuilder.create()
                .texOffs(91, 18).addBox(-3.5F, -3.95F, -1F, 7F, 8F, 2F, new CubeDeformation(-0.15F, -0.4F, 0F))
                .texOffs(86, 51).addBox(-1F, 3.05F, -1.55F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.25F)),
                PartPose.offset(0F, 0.1F, -2F));
        PartDefinition p_spike_a_l = p_collar.addOrReplaceChild("spike_a_l", CubeListBuilder.create()
                .texOffs(195, 45).addBox(-1F, -0.815F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4225F, -0.08F, -0.4225F))
                .texOffs(155, 51).addBox(-0.5F, -1.55F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.122F, -0.08F, -0.122F))
                .texOffs(160, 51).addBox(-0.5F, -2.2325F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.311F, -0.1325F, -0.311F)),
                PartPose.offsetAndRotation(3.3F, -1.6F, 0F, 0F, 0F, 1.3614F));
        PartDefinition p_spike_b_l = p_collar.addOrReplaceChild("spike_b_l", CubeListBuilder.create()
                .texOffs(204, 45).addBox(-1F, -0.815F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4225F, -0.08F, -0.4225F))
                .texOffs(165, 51).addBox(-0.5F, -1.55F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.122F, -0.08F, -0.122F))
                .texOffs(170, 51).addBox(-0.5F, -2.2325F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.311F, -0.1325F, -0.311F)),
                PartPose.offsetAndRotation(3.3F, 1.5F, 0F, 0F, 0F, 1.8151F));
        PartDefinition p_spike_c_l = p_collar.addOrReplaceChild("spike_c_l", CubeListBuilder.create()
                .texOffs(213, 45).addBox(-1F, -0.815F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4225F, -0.08F, -0.4225F))
                .texOffs(175, 51).addBox(-0.5F, -1.55F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.122F, -0.08F, -0.122F))
                .texOffs(180, 51).addBox(-0.5F, -2.2325F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.311F, -0.1325F, -0.311F)),
                PartPose.offsetAndRotation(1.9F, -3.5F, 0F, 0F, 0F, 0.4189F));
        PartDefinition p_spike_a_r = p_collar.addOrReplaceChild("spike_a_r", CubeListBuilder.create()
                .texOffs(222, 45).addBox(-1F, -0.815F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4225F, -0.08F, -0.4225F))
                .texOffs(185, 51).addBox(-0.5F, -1.55F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.122F, -0.08F, -0.122F))
                .texOffs(190, 51).addBox(-0.5F, -2.2325F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.311F, -0.1325F, -0.311F)),
                PartPose.offsetAndRotation(-3.3F, -1.6F, 0F, 0F, 0F, -1.3614F));
        PartDefinition p_spike_b_r = p_collar.addOrReplaceChild("spike_b_r", CubeListBuilder.create()
                .texOffs(231, 45).addBox(-1F, -0.815F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4225F, -0.08F, -0.4225F))
                .texOffs(195, 51).addBox(-0.5F, -1.55F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.122F, -0.08F, -0.122F))
                .texOffs(200, 51).addBox(-0.5F, -2.2325F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.311F, -0.1325F, -0.311F)),
                PartPose.offsetAndRotation(-3.3F, 1.5F, 0F, 0F, 0F, -1.8151F));
        PartDefinition p_spike_c_r = p_collar.addOrReplaceChild("spike_c_r", CubeListBuilder.create()
                .texOffs(240, 45).addBox(-1F, -0.815F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4225F, -0.08F, -0.4225F))
                .texOffs(205, 51).addBox(-0.5F, -1.55F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.122F, -0.08F, -0.122F))
                .texOffs(210, 51).addBox(-0.5F, -2.2325F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.311F, -0.1325F, -0.311F)),
                PartPose.offsetAndRotation(-1.9F, -3.5F, 0F, 0F, 0F, -0.4189F));
        PartDefinition p_spike_d = p_collar.addOrReplaceChild("spike_d", CubeListBuilder.create()
                .texOffs(0, 51).addBox(-1F, -0.845F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3675F, -0.04F, -0.3675F))
                .texOffs(215, 51).addBox(-0.5F, -1.65F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.086F, -0.04F, -0.086F))
                .texOffs(220, 51).addBox(-0.5F, -2.3975F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.293F, -0.0975F, -0.293F)),
                PartPose.offset(0F, -3.5F, 0F));
        PartDefinition p_left_front_leg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(220, 0).addBox(-2F, -2.1F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.45F, -0.2F, -0.2F)),
                PartPose.offset(2.7F, 13.6F, -5.4F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-1.5F, -0.6F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.25F)),
                PartPose.offset(0F, 4.3F, 0.2F));
        PartDefinition p_left_front_paw = p_left_front_shin.addOrReplaceChild("left_front_paw", CubeListBuilder.create()
                .texOffs(237, 29).addBox(-2F, -0.05F, -2.35F, 4F, 2F, 4F, new CubeDeformation(-0.45F, -0.05F, -0.25F))
                .texOffs(225, 51).addBox(-1.5F, 0.95F, -2.85F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F))
                .texOffs(230, 51).addBox(-0.5F, 0.95F, -2.85F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F))
                .texOffs(235, 51).addBox(0.5F, 0.95F, -2.85F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F)),
                PartPose.offset(0F, 4.2F, 0F));
        PartDefinition p_left_hind_leg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(155, 0).addBox(-2F, -2.4F, -2.45F, 4F, 7F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.15F)),
                PartPose.offset(2.5F, 13.2F, 5.8F));
        PartDefinition p_left_hind_shin = p_left_hind_leg.addOrReplaceChild("left_hind_shin", CubeListBuilder.create()
                .texOffs(168, 29).addBox(-1.5F, -1F, -1.35F, 3F, 4F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.15F)),
                PartPose.offset(0F, 4F, 1F));
        PartDefinition p_left_hind_foot = p_left_hind_shin.addOrReplaceChild("left_hind_foot", CubeListBuilder.create()
                .texOffs(0, 45).addBox(-1.5F, -0.3F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.45F, 0F, 0F))
                .texOffs(0, 38).addBox(-2F, 2.3F, -2.65F, 4F, 2F, 4F, new CubeDeformation(-0.45F, -0.1F, -0.25F))
                .texOffs(240, 51).addBox(-1.5F, 3.25F, -3.15F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F))
                .texOffs(245, 51).addBox(-0.5F, 3.25F, -3.15F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F))
                .texOffs(250, 51).addBox(0.5F, 3.25F, -3.15F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F)),
                PartPose.offset(0F, 2.6F, 0.5F));
        PartDefinition p_right_front_leg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(237, 0).addBox(-2F, -2.1F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.45F, -0.2F, -0.2F)),
                PartPose.offset(-2.7F, 13.6F, -5.4F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(13, 29).addBox(-1.5F, -0.6F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.25F)),
                PartPose.offset(0F, 4.3F, 0.2F));
        PartDefinition p_right_front_paw = p_right_front_shin.addOrReplaceChild("right_front_paw", CubeListBuilder.create()
                .texOffs(17, 38).addBox(-2F, -0.05F, -2.35F, 4F, 2F, 4F, new CubeDeformation(-0.45F, -0.05F, -0.25F))
                .texOffs(0, 55).addBox(-1.5F, 0.95F, -2.85F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F))
                .texOffs(5, 55).addBox(-0.5F, 0.95F, -2.85F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F))
                .texOffs(10, 55).addBox(0.5F, 0.95F, -2.85F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F)),
                PartPose.offset(0F, 4.2F, 0F));
        PartDefinition p_right_hind_leg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(174, 0).addBox(-2F, -2.4F, -2.45F, 4F, 7F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.15F)),
                PartPose.offset(-2.5F, 13.2F, 5.8F));
        PartDefinition p_right_hind_shin = p_right_hind_leg.addOrReplaceChild("right_hind_shin", CubeListBuilder.create()
                .texOffs(181, 29).addBox(-1.5F, -1F, -1.35F, 3F, 4F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.15F)),
                PartPose.offset(0F, 4F, 1F));
        PartDefinition p_right_hind_foot = p_right_hind_shin.addOrReplaceChild("right_hind_foot", CubeListBuilder.create()
                .texOffs(11, 45).addBox(-1.5F, -0.3F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.45F, 0F, 0F))
                .texOffs(34, 38).addBox(-2F, 2.3F, -2.65F, 4F, 2F, 4F, new CubeDeformation(-0.45F, -0.1F, -0.25F))
                .texOffs(15, 55).addBox(-1.5F, 3.25F, -3.15F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F))
                .texOffs(20, 55).addBox(-0.5F, 3.25F, -3.15F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F))
                .texOffs(25, 55).addBox(0.5F, 3.25F, -3.15F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.01F, -0.1F)),
                PartPose.offset(0F, 2.6F, 0.5F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
