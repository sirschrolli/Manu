package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Hammerknechts (3.2.11): gebeugter Schmiedeknecht mit Schürze, Eisenschellen und Ketten, in der Rechten der Schmiedehammer (hammer).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class HammerThrallGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private HammerThrallGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(46, 35).addBox(-5F, -3F, -3F, 10F, 4F, 6F)
                .texOffs(27, 48).addBox(-5.5F, -3.4F, -3.5F, 11F, 2F, 7F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7F, -11F, -4F, 14F, 11F, 8F)
                .texOffs(84, 20).addBox(-5.5F, -10.25F, -4.7F, 11F, 11F, 1F, new CubeDeformation(0F, -0.25F, -0.1F))
                .texOffs(0, 59).addBox(-3F, -13F, -3F, 6F, 3F, 5F),
                PartPose.offsetAndRotation(0F, -3F, 0.5F, 0.384F, 0F, 0F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 35).addBox(-3F, -5.5F, -5F, 6F, 6F, 6F)
                .texOffs(61, 59).addBox(-3.5F, -1.4F, -5.4F, 7F, 3F, 4F, new CubeDeformation(-0.3F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, -11F, -3.5F, -0.3142F, 0F, 0F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-2.5F, -2F, -2.5F, 5F, 9F, 5F),
                PartPose.offsetAndRotation(-8.5F, -9F, 0F, -0.733F, 0F, 0.1396F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(42, 20).addBox(-2.5F, 0F, -2.5F, 5F, 8F, 5F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(64, 48).addBox(-3F, 4.5F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(23, 59).addBox(-2F, 8F, -2.5F, 4F, 3F, 5F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, -2.4435F, 0F, 0F));
        PartDefinition p_right_chain = p_right_forearm.addOrReplaceChild("right_chain", CubeListBuilder.create()
                .texOffs(84, 59).addBox(-0.5F, 0F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(-1.8F, 6F, 0F, 2.7925F, 0F, -0.1745F));
        PartDefinition p_hammer = p_right_forearm.addOrReplaceChild("hammer", CubeListBuilder.create()
                .texOffs(87, 0).addBox(-1F, -4F, -1F, 2F, 17F, 2F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(96, 0).addBox(-3F, 11.5F, -4.5F, 6F, 6F, 9F),
                PartPose.offsetAndRotation(0F, 9.5F, 0F, -1.0472F, 0F, 0F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(21, 20).addBox(-2.5F, -2F, -2.5F, 5F, 9F, 5F),
                PartPose.offsetAndRotation(8.5F, -9F, 0F, -0.5934F, 0F, -0.1047F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(63, 20).addBox(-2.5F, 0F, -2.5F, 5F, 8F, 5F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(89, 48).addBox(-3F, 4.5F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(42, 59).addBox(-2F, 8F, -2.5F, 4F, 3F, 5F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, -0.6283F, 0F, 0F));
        PartDefinition p_left_chain = p_left_forearm.addOrReplaceChild("left_chain", CubeListBuilder.create()
                .texOffs(89, 59).addBox(-0.5F, 0F, -0.5F, 1F, 5F, 1F),
                PartPose.offsetAndRotation(1.8F, 6F, 0F, 0F, 0F, 0.1745F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(45, 0).addBox(-2.5F, -0.25F, -2.5F, 5F, 14F, 5F, new CubeDeformation(0F, -0.21F, 0F))
                .texOffs(79, 35).addBox(-3F, 10.75F, -3.9F, 6F, 3F, 7F, new CubeDeformation(-0.2F, -0.25F, -0.3F)),
                PartPose.offset(-3F, 0.5F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-2.5F, -0.25F, -2.5F, 5F, 14F, 5F, new CubeDeformation(0F, -0.21F, 0F))
                .texOffs(0, 48).addBox(-3F, 10.75F, -3.9F, 6F, 3F, 7F, new CubeDeformation(-0.2F, -0.25F, -0.3F)),
                PartPose.offset(3F, 0.5F, 0F));
        PartDefinition p_apron = p_body.addOrReplaceChild("apron", CubeListBuilder.create()
                .texOffs(25, 35).addBox(-4.5F, 0F, -0.8F, 9F, 10F, 1F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offset(0F, -1F, -3.2F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
