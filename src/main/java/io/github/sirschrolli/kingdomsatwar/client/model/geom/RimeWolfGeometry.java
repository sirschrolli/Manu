package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Raureifwolfs (3.2.11): Rumpf mit Halskrause, Kamm aus Eiszapfen (spike_0..5), Kopf mit Kiefer (jaw) und Ohren, vier Beine, Schwanz mit gefrorener Spitze (tail, tail_tip).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class RimeWolfGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 96;

    private RimeWolfGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -3.7F, -5F, 7F, 7F, 12F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(39, 0).addBox(-4.5F, -4.7F, -6.6F, 9F, 9F, 6F, new CubeDeformation(-0.2F, -0.1F, 0F)),
                PartPose.offset(0F, 11.5F, 0F));
        PartDefinition p_spike_0 = p_body.addOrReplaceChild("spike_0", CubeListBuilder.create()
                .texOffs(112, 20).addBox(-1F, -4.8F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.4F, -5.6F, -0.5585F, 0F, 0F));
        PartDefinition p_spike_1 = p_body.addOrReplaceChild("spike_1", CubeListBuilder.create()
                .texOffs(71, 20).addBox(-1F, -5.6F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, -3.6F, -3.4F, -0.5585F, 0F, 0F));
        PartDefinition p_spike_2 = p_body.addOrReplaceChild("spike_2", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-1F, -4.6F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, -3.6F, -1F, -0.5585F, 0F, 0F));
        PartDefinition p_spike_3 = p_body.addOrReplaceChild("spike_3", CubeListBuilder.create()
                .texOffs(9, 32).addBox(-1F, -3.7F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(0F, -3.6F, 1.4F, -0.5585F, 0F, 0F));
        PartDefinition p_spike_4 = p_body.addOrReplaceChild("spike_4", CubeListBuilder.create()
                .texOffs(92, 32).addBox(-1F, -2.8F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, -3.6F, 3.6F, -0.5585F, 0F, 0F));
        PartDefinition p_spike_5 = p_body.addOrReplaceChild("spike_5", CubeListBuilder.create()
                .texOffs(101, 32).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(0F, -3.6F, 5.6F, -0.5585F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(70, 0).addBox(-3.5F, -3.4F, -5.3F, 7F, 6F, 6F, new CubeDeformation(-0.2F, 0F, -0.3F))
                .texOffs(52, 20).addBox(-2F, -0.7F, -9.6F, 4F, 3F, 5F, new CubeDeformation(-0.1F, -0.1F, -0.2F))
                .texOffs(124, 32).addBox(-1.7F, 0.9F, -9.3F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(0, 40).addBox(0.7F, 0.9F, -9.3F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.4F, -0.2F)),
                PartPose.offset(0F, -1.6F, -6.4F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(70, 32).addBox(-1.5F, -2.6F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.4F, -0.4F))
                .texOffs(110, 32).addBox(-1F, -3.9F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(-2F, -3.2F, -1.8F, -0.1745F, 0F, -0.2094F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(81, 32).addBox(-1.5F, -2.6F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.4F, -0.4F))
                .texOffs(117, 32).addBox(-1F, -3.9F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(2F, -3.2F, -1.8F, -0.1745F, 0F, 0.2094F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(80, 20).addBox(-2F, -0.4F, -4.8F, 4F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.2F)),
                PartPose.offset(0F, 2F, -4.6F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-1F, 0F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(18, 32).addBox(-1.5F, 8.3F, -1.9F, 3F, 2F, 3F, new CubeDeformation(-0.3F, -0.3F, 0F)),
                PartPose.offset(-2.2F, 2.5F, -3.6F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(9, 20).addBox(-1.5F, -1.25F, -2F, 3F, 5F, 4F, new CubeDeformation(0F, -0.25F, -0.2F))
                .texOffs(106, 0).addBox(-1F, 0F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(31, 32).addBox(-1.5F, 8.3F, -1.9F, 3F, 2F, 3F, new CubeDeformation(-0.3F, -0.3F, 0F)),
                PartPose.offset(-2.2F, 2.5F, 5F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(115, 0).addBox(-1F, 0F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(44, 32).addBox(-1.5F, 8.3F, -1.9F, 3F, 2F, 3F, new CubeDeformation(-0.3F, -0.3F, 0F)),
                PartPose.offset(2.2F, 2.5F, -3.6F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(24, 20).addBox(-1.5F, -1.25F, -2F, 3F, 5F, 4F, new CubeDeformation(0F, -0.25F, -0.2F))
                .texOffs(0, 20).addBox(-1F, 0F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(57, 32).addBox(-1.5F, 8.3F, -1.9F, 3F, 2F, 3F, new CubeDeformation(-0.3F, -0.3F, 0F)),
                PartPose.offset(2.2F, 2.5F, 5F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(39, 20).addBox(-1.5F, 0F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -2F, 6.8F, 0.8378F, 0F, 0F));
        PartDefinition p_tail_tip = p_tail.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(99, 20).addBox(-1.5F, -0.2F, -1.5F, 3F, 4F, 3F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0.2443F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
