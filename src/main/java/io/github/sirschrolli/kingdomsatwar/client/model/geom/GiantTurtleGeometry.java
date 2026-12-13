package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Riesenschildkröte (3.4.5): Panzer als gestufte Kuppel mit Rand und Bauchpanzer (body), Kopf mit Hornschnabel (head, jaw), Vorderflossen in zwei Gliedern (<seite>_flipper, <seite>_flipper_tip), Hinterflossen (<seite>_rear_flipper), Schwanz (tail), Sattel mit Decke und zwei Sitzen (saddle).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class GiantTurtleGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private GiantTurtleGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-15F, -6F, -17F, 30F, 6F, 34F)
                .texOffs(0, 80).addBox(-11.5F, -9F, -13.5F, 23F, 3F, 27F)
                .texOffs(179, 80).addBox(-7F, -10.8F, -9.5F, 14F, 2F, 19F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(0, 41).addBox(-16F, -1.6F, -18F, 32F, 2F, 36F)
                .texOffs(137, 41).addBox(-12.5F, 0.1F, -14.5F, 25F, 4F, 29F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offset(0F, 14F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(70, 144).addBox(-2F, -1.5F, -1F, 4F, 3F, 6F)
                .texOffs(74, 154).addBox(-1.5F, -0.9F, 4.6F, 3F, 2F, 3F, new CubeDeformation(-0.3F, 0F, 0F)),
                PartPose.offsetAndRotation(0F, 1F, 17F, -0.2094F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(196, 111).addBox(-4.5F, -3.5F, -6F, 9F, 7F, 7F)
                .texOffs(161, 111).addBox(-4.5F, -6.75F, -12.75F, 9F, 7F, 8F, new CubeDeformation(0.04F, -0.25F, -0.25F))
                .texOffs(200, 144).addBox(-3.5F, -7.35F, -11.8F, 7F, 1F, 6F, new CubeDeformation(0F, -0.15F, 0F))
                .texOffs(119, 144).addBox(-5F, -3F, -12F, 10F, 3F, 5F, new CubeDeformation(-0.2F, 0.04F, 0F))
                .texOffs(179, 144).addBox(-3.5F, -5F, -15.3F, 7F, 5F, 3F, new CubeDeformation(0F, -0.2F, -0.1F))
                .texOffs(59, 154).addBox(-2.5F, -3.1F, -16.85F, 5F, 3F, 2F, new CubeDeformation(0F, -0.06F, -0.25F))
                .texOffs(159, 154).addBox(-1F, -1F, -17.25F, 2F, 2F, 1F, new CubeDeformation(0F, -0.4F, -0.25F))
                .texOffs(87, 154).addBox(3.1F, -5.4F, -13F, 2F, 2F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(98, 154).addBox(-5.1F, -5.4F, -13F, 2F, 2F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, -1F, -16F, 0.0873F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(150, 144).addBox(-4F, -0.4F, -6F, 8F, 2F, 6F, new CubeDeformation(-0.4F, 0F, 0F))
                .texOffs(146, 154).addBox(-2.5F, -0.6F, -6.6F, 5F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, 0F)),
                PartPose.offset(0F, 1F, -9F));
        PartDefinition p_left_flipper = p_body.addOrReplaceChild("left_flipper", CubeListBuilder.create()
                .texOffs(0, 131).addBox(0F, -1.5F, -4.5F, 11F, 3F, 9F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(13F, -1F, -10F, 0F, -0.4189F, 0.1047F));
        PartDefinition p_left_flipper_tip = p_left_flipper.addOrReplaceChild("left_flipper_tip", CubeListBuilder.create()
                .texOffs(193, 131).addBox(0F, -1F, -3.6F, 10F, 2F, 7F)
                .texOffs(227, 144).addBox(9.5F, -1F, -2.8F, 4F, 2F, 5F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(10.5F, 0F, 0F, 0F, -0.2443F, 0F));
        PartDefinition p_left_rear_flipper = p_body.addOrReplaceChild("left_rear_flipper", CubeListBuilder.create()
                .texOffs(82, 131).addBox(0F, -1F, -4F, 10F, 2F, 8F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(11F, -0.5F, 13F, 0F, 0.5585F, 0.1047F));
        PartDefinition p_right_flipper = p_body.addOrReplaceChild("right_flipper", CubeListBuilder.create()
                .texOffs(41, 131).addBox(-11F, -1.5F, -4.5F, 11F, 3F, 9F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(-13F, -1F, -10F, 0F, 0.4189F, -0.1047F));
        PartDefinition p_right_flipper_tip = p_right_flipper.addOrReplaceChild("right_flipper_tip", CubeListBuilder.create()
                .texOffs(0, 144).addBox(-10F, -1F, -3.6F, 10F, 2F, 7F)
                .texOffs(0, 154).addBox(-13.5F, -1F, -2.8F, 4F, 2F, 5F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(-10.5F, 0F, 0F, 0F, 0.2443F, 0F));
        PartDefinition p_right_rear_flipper = p_body.addOrReplaceChild("right_rear_flipper", CubeListBuilder.create()
                .texOffs(119, 131).addBox(-10F, -1F, -4F, 10F, 2F, 8F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(-11F, -0.5F, 13F, 0F, -0.5585F, -0.1047F));
        PartDefinition p_saddle = p_body.addOrReplaceChild("saddle", CubeListBuilder.create()
                .texOffs(0, 111).addBox(-9.5F, -11.5F, -8F, 19F, 1F, 18F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(75, 111).addBox(9.15F, -10.3F, -8F, 3F, 1F, 18F, new CubeDeformation(-0.35F, -0.1F, 0F))
                .texOffs(101, 80).addBox(11.35F, -9.8F, -8F, 1F, 4F, 18F, new CubeDeformation(-0.25F, -0.2F, 0F))
                .texOffs(118, 111).addBox(-12.15F, -10.3F, -8F, 3F, 1F, 18F, new CubeDeformation(-0.35F, -0.1F, 0F))
                .texOffs(140, 80).addBox(-12.35F, -9.8F, -8F, 1F, 4F, 18F, new CubeDeformation(-0.25F, -0.2F, 0F))
                .texOffs(156, 131).addBox(-5F, -13F, -6.25F, 10F, 2F, 8F, new CubeDeformation(0F, -0.2F, -0.25F))
                .texOffs(42, 154).addBox(-3F, -15.3F, -6.9F, 6F, 3F, 2F, new CubeDeformation(0F, -0.3F, -0.3F))
                .texOffs(35, 144).addBox(-5F, -13F, 2.5F, 10F, 2F, 7F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(109, 154).addBox(-4.5F, -14.8F, 1.2F, 9F, 2F, 2F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(19, 154).addBox(-4.5F, -15.4F, 8.7F, 9F, 3F, 2F, new CubeDeformation(0F, -0.2F, -0.3F))
                .texOffs(91, 144).addBox(14.8F, -6.5F, -3.4F, 1F, 7F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F))
                .texOffs(98, 144).addBox(14.8F, -6.5F, 5.6F, 1F, 7F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F))
                .texOffs(132, 154).addBox(15F, -7F, -3.4F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.2F))
                .texOffs(105, 144).addBox(-15.8F, -6.5F, -3.4F, 1F, 7F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F))
                .texOffs(112, 144).addBox(-15.8F, -6.5F, 5.6F, 1F, 7F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F))
                .texOffs(139, 154).addBox(-16F, -7F, -3.4F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
