package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Vampirs (2.0).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class VampireGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private VampireGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(58, 0).addBox(-2F, 0F, -2F, 4F, 12F, 4F, new CubeDeformation(-0.1F, 0.04F, -0.1F))
                .texOffs(80, 17).addBox(-2.5F, 6.3F, -2.5F, 5F, 6F, 5F, new CubeDeformation(-0.45F, -0.3F, -0.45F))
                .texOffs(0, 42).addBox(-2.5F, 5.7F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.2F, -0.3F, -0.2F))
                .texOffs(0, 50).addBox(-2F, 10.3F, -3.5F, 4F, 2F, 2F, new CubeDeformation(-0.15F, -0.26F, -0.4F)),
                PartPose.offset(1.95F, 12F, 0F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(75, 0).addBox(-2F, 0F, -2F, 4F, 12F, 4F, new CubeDeformation(-0.1F, 0.04F, -0.1F))
                .texOffs(101, 17).addBox(-2.5F, 6.3F, -2.5F, 5F, 6F, 5F, new CubeDeformation(-0.45F, -0.3F, -0.45F))
                .texOffs(21, 42).addBox(-2.5F, 5.7F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.2F, -0.3F, -0.2F))
                .texOffs(13, 50).addBox(-2F, 10.3F, -3.5F, 4F, 2F, 2F, new CubeDeformation(-0.15F, -0.26F, -0.4F)),
                PartPose.offset(-1.95F, 12F, 0F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(33, 0).addBox(-4F, -12F, -2F, 8F, 12F, 4F)
                .texOffs(80, 31).addBox(-4.5F, -1.75F, -2.5F, 9F, 2F, 5F, new CubeDeformation(-0.25F, -0.15F, -0.25F))
                .texOffs(47, 31).addBox(-5.5F, -12.8F, -2.5F, 11F, 3F, 5F, new CubeDeformation(-0.2F, -0.3F, 0F))
                .texOffs(102, 42).addBox(-2F, -11.9F, -2.825F, 4F, 5F, 1F, new CubeDeformation(-0.4F, -0.3F, -0.175F))
                .texOffs(44, 50).addBox(-1F, -11.55F, -3.275F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.325F)),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition p_collar = p_body.addOrReplaceChild("collar", CubeListBuilder.create()
                .texOffs(22, 31).addBox(-5.5F, -7.6F, -0.5F, 11F, 8F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(0F, -12.2F, 2.1F, -0.2793F, 0F, 0F));
        PartDefinition p_collar_l = p_body.addOrReplaceChild("collar_l", CubeListBuilder.create()
                .texOffs(0, 31).addBox(-0.5F, -5.9F, -3.7F, 1F, 6F, 4F, new CubeDeformation(-0.1F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(4.9F, -12.2F, 1.6F, -0.1745F, -0.5934F, -0.1396F));
        PartDefinition p_collar_r = p_body.addOrReplaceChild("collar_r", CubeListBuilder.create()
                .texOffs(11, 31).addBox(-0.5F, -5.9F, -3.7F, 1F, 6F, 4F, new CubeDeformation(-0.1F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(-4.9F, -12.2F, 1.6F, -0.1745F, 0.5934F, 0.1396F));
        PartDefinition p_cape = p_body.addOrReplaceChild("cape", CubeListBuilder.create()
                .texOffs(92, 0).addBox(-6F, 0F, -0.1F, 12F, 12F, 1F, new CubeDeformation(-0.3F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -11.9F, 2.6F, 0.0873F, 0F, 0F));
        PartDefinition p_cape_lower = p_cape.addOrReplaceChild("cape_lower", CubeListBuilder.create()
                .texOffs(26, 17).addBox(-6F, -0.3F, -0.15F, 12F, 11F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(0F, 12F, 0.05F, 0.0698F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-1.5F, -2.4F, -1.5F, 3F, 10F, 3F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(42, 42).addBox(-2F, 6.35F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(76, 42).addBox(-1.5F, 7.95F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.15F, -0.15F, -0.15F))
                .texOffs(26, 50).addBox(-1.5F, 10.45F, -1.425F, 3F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.225F)),
                PartPose.offset(5.5F, -10F, 0F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(13, 17).addBox(-1.5F, -2.4F, -1.5F, 3F, 10F, 3F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(59, 42).addBox(-2F, 6.35F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(89, 42).addBox(-1.5F, 7.95F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.15F, -0.15F, -0.15F))
                .texOffs(35, 50).addBox(-1.5F, 10.45F, -1.425F, 3F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.225F)),
                PartPose.offset(-5.5F, -10F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F)
                .texOffs(53, 17).addBox(-4.5F, -8.6F, 0.725F, 9F, 7F, 4F, new CubeDeformation(-0.35F, -0.4F, -0.475F))
                .texOffs(51, 50).addBox(-1.475F, -1.9F, -4.625F, 1F, 1F, 1F, new CubeDeformation(-0.225F, 0F, -0.325F))
                .texOffs(56, 50).addBox(0.475F, -1.9F, -4.625F, 1F, 1F, 1F, new CubeDeformation(-0.225F, 0F, -0.325F)),
                PartPose.offset(0F, -12F, 0F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(113, 42).addBox(-0.5F, -3.5F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(4F, -4.4F, 0.4F, -0.2443F, 0F, -0.3491F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(120, 42).addBox(-0.5F, -3.5F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(-4F, -4.4F, 0.4F, -0.2443F, 0F, 0.3491F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
