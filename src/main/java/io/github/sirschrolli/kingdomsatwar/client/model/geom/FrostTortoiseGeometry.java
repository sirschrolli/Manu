package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Frostpanzers (3.2.11): Panzer (shell) mit Eisstacheln (spike_0..9), Kopf mit Schnabel, vier stämmige Beine, kurzer Schwanz.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class FrostTortoiseGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private FrostTortoiseGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 44).addBox(-6F, -2F, -7F, 12F, 4F, 14F),
                PartPose.offset(0F, 16F, 0F));
        PartDefinition p_shell = p_body.addOrReplaceChild("shell", CubeListBuilder.create()
                .texOffs(0, 23).addBox(-8F, -1.1F, -9F, 16F, 2F, 18F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(0, 0).addBox(-7.5F, -5.4F, -8.5F, 15F, 5F, 17F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(69, 23).addBox(-6.5F, -8.4F, -7.5F, 13F, 4F, 15F, new CubeDeformation(-0.3F, -0.4F, -0.3F))
                .texOffs(53, 44).addBox(-4.5F, -9.8F, -5F, 9F, 2F, 10F, new CubeDeformation(-0.3F, 0F, 0F)),
                PartPose.offset(0F, -1.5F, 0F));
        PartDefinition p_spike_0 = p_shell.addOrReplaceChild("spike_0", CubeListBuilder.create()
                .texOffs(105, 63).addBox(-1F, -7F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(0F, -9.6F, -1F, -0.1047F, 0F, 0F));
        PartDefinition p_spike_1 = p_shell.addOrReplaceChild("spike_1", CubeListBuilder.create()
                .texOffs(92, 76).addBox(-1F, -5.7F, -1F, 2F, 6F, 2F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offsetAndRotation(-3F, -9F, 2.6F, 0.1745F, 0F, -0.2443F));
        PartDefinition p_spike_2 = p_shell.addOrReplaceChild("spike_2", CubeListBuilder.create()
                .texOffs(101, 76).addBox(-1F, -5.9F, -1F, 2F, 6F, 2F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offsetAndRotation(3.2F, -9F, 2.2F, 0.1396F, 0F, 0.2793F));
        PartDefinition p_spike_3 = p_shell.addOrReplaceChild("spike_3", CubeListBuilder.create()
                .texOffs(110, 76).addBox(-1F, -4.9F, -1F, 2F, 5F, 2F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offsetAndRotation(-2.6F, -8.8F, -4.4F, -0.2793F, 0F, -0.2094F));
        PartDefinition p_spike_4 = p_shell.addOrReplaceChild("spike_4", CubeListBuilder.create()
                .texOffs(119, 76).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offsetAndRotation(2.8F, -8.6F, -4.8F, -0.3142F, 0F, 0.2443F));
        PartDefinition p_spike_5 = p_shell.addOrReplaceChild("spike_5", CubeListBuilder.create()
                .texOffs(0, 85).addBox(-1F, -4.6F, -1F, 2F, 5F, 2F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(-5.8F, -6.2F, -0.6F, 0F, 0F, -0.6981F));
        PartDefinition p_spike_6 = p_shell.addOrReplaceChild("spike_6", CubeListBuilder.create()
                .texOffs(31, 85).addBox(-1F, -4F, -1F, 2F, 4F, 2F),
                PartPose.offsetAndRotation(6F, -6.2F, 0.4F, 0F, 0F, 0.733F));
        PartDefinition p_spike_7 = p_shell.addOrReplaceChild("spike_7", CubeListBuilder.create()
                .texOffs(9, 85).addBox(-1F, -4.8F, -1F, 2F, 5F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(0.4F, -8.4F, 5.6F, 0.4538F, 0F, 0.0698F));
        PartDefinition p_spike_8 = p_shell.addOrReplaceChild("spike_8", CubeListBuilder.create()
                .texOffs(40, 85).addBox(-1F, -3.7F, -1F, 2F, 4F, 2F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offsetAndRotation(-5.2F, -5.4F, 5.4F, 0.5236F, 0F, -0.5585F));
        PartDefinition p_spike_9 = p_shell.addOrReplaceChild("spike_9", CubeListBuilder.create()
                .texOffs(49, 85).addBox(-1F, -3.6F, -1F, 2F, 4F, 2F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(5.4F, -5.6F, -5.6F, -0.5236F, 0F, 0.5934F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(86, 63).addBox(-2F, -2.1F, -4.4F, 4F, 4F, 5F, new CubeDeformation(0F, -0.1F, -0.2F))
                .texOffs(63, 63).addBox(-3F, -3.7F, -8.6F, 6F, 5F, 5F, new CubeDeformation(-0.2F, -0.1F, 0F))
                .texOffs(58, 85).addBox(-2F, -1.7F, -10.2F, 4F, 3F, 2F, new CubeDeformation(-0.4F, -0.06F, -0.2F)),
                PartPose.offset(0F, -0.2F, -7.4F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(92, 44).addBox(-2.5F, -0.2F, -2.5F, 5F, 7F, 5F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(0, 76).addBox(-2.5F, 5.2F, -3.2F, 5F, 2F, 6F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(-5F, 1F, -5F, 0F, 0F, -0.1745F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(0, 63).addBox(-2.5F, -0.2F, -2.5F, 5F, 7F, 5F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(23, 76).addBox(-2.5F, 5.2F, -3.2F, 5F, 2F, 6F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(-5F, 1F, 5.2F, 0F, 0F, -0.1745F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(21, 63).addBox(-2.5F, -0.2F, -2.5F, 5F, 7F, 5F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(46, 76).addBox(-2.5F, 5.2F, -3.2F, 5F, 2F, 6F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(5F, 1F, -5F, 0F, 0F, 0.1745F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(42, 63).addBox(-2.5F, -0.2F, -2.5F, 5F, 7F, 5F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(69, 76).addBox(-2.5F, 5.2F, -3.2F, 5F, 2F, 6F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(5F, 1F, 5.2F, 0F, 0F, 0.1745F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(18, 85).addBox(-1F, -0.9F, -0.25F, 2F, 2F, 4F, new CubeDeformation(0F, -0.1F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0.5F, 7F, 0.5236F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
