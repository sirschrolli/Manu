package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Schlackengolems (3.2.11): Schlackenkoloss mit Glutkern, Basaltplatten, langen Armen mit Hammerfäusten (right_fist, left_fist) und kurzen Beinen.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SlagGolemGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private SlagGolemGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(42, 45).addBox(-6F, -3F, -4F, 12F, 5F, 8F),
                PartPose.offset(0F, 9F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-9F, -14F, -6F, 18F, 14F, 12F)
                .texOffs(0, 85).addBox(-3.5F, -11.25F, -6.7F, 7F, 7F, 1F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(38, 73).addBox(-8F, -15.5F, -4F, 7F, 2F, 8F)
                .texOffs(69, 73).addBox(1F, -15.25F, -4.5F, 7F, 2F, 8F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(95, 60).addBox(-5F, -12F, 5.25F, 10F, 9F, 2F, new CubeDeformation(0F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, -3F, 0F, 0.2094F, 0F, 0F));
        PartDefinition p_shard_right = p_chest.addOrReplaceChild("shard_right", CubeListBuilder.create()
                .texOffs(100, 73).addBox(-1.5F, -7F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offsetAndRotation(-5.5F, -15F, 1.5F, -0.3142F, 0F, -0.384F));
        PartDefinition p_shard_right_small = p_chest.addOrReplaceChild("shard_right_small", CubeListBuilder.create()
                .texOffs(17, 85).addBox(-1F, -4.75F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(-7.8F, -14.5F, -1F, -0.1396F, 0F, -0.6632F));
        PartDefinition p_shard_left = p_chest.addOrReplaceChild("shard_left", CubeListBuilder.create()
                .texOffs(113, 73).addBox(-1.5F, -6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offsetAndRotation(5F, -14.5F, 2F, -0.4189F, 0F, 0.3142F));
        PartDefinition p_shard_back = p_chest.addOrReplaceChild("shard_back", CubeListBuilder.create()
                .texOffs(25, 73).addBox(-1.5F, -7.75F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(0.5F, -12.5F, 5.5F, -0.8378F, 0F, 0.1047F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 73).addBox(-3F, -4F, -4.75F, 6F, 5F, 6F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(26, 85).addBox(-4F, -4.9F, -5.5F, 8F, 2F, 4F, new CubeDeformation(-0.4F, -0.1F, -0.4F)),
                PartPose.offset(0F, -13F, -4F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(61, 0).addBox(-3F, -2.5F, -3F, 6F, 11F, 6F)
                .texOffs(83, 45).addBox(-4F, -3.4F, -4F, 8F, 4F, 8F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offsetAndRotation(-10.5F, -11F, 0F, -0.1047F, 0F, 0.1047F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(0, 45).addBox(-2.5F, 0F, -2.5F, 5F, 9F, 5F),
                PartPose.offsetAndRotation(0F, 8.5F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_right_fist = p_right_forearm.addOrReplaceChild("right_fist", CubeListBuilder.create()
                .texOffs(50, 27).addBox(-4F, -0.5F, -4F, 8F, 7F, 8F),
                PartPose.offset(0F, 9F, 0F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(86, 0).addBox(-3F, -2.5F, -3F, 6F, 11F, 6F)
                .texOffs(0, 60).addBox(-4F, -3.4F, -4F, 8F, 4F, 8F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offsetAndRotation(10.5F, -11F, 0F, -0.1047F, 0F, -0.1047F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(21, 45).addBox(-2.5F, 0F, -2.5F, 5F, 9F, 5F),
                PartPose.offsetAndRotation(0F, 8.5F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_left_fist = p_left_forearm.addOrReplaceChild("left_fist", CubeListBuilder.create()
                .texOffs(83, 27).addBox(-4F, -0.5F, -4F, 8F, 7F, 8F),
                PartPose.offset(0F, 9F, 0F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 27).addBox(-3F, 0F, -3F, 6F, 11F, 6F)
                .texOffs(33, 60).addBox(-3.5F, 9.25F, -4.45F, 7F, 4F, 8F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offset(-3.6F, 1.5F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(25, 27).addBox(-3F, 0F, -3F, 6F, 11F, 6F)
                .texOffs(64, 60).addBox(-3.5F, 9.25F, -4.45F, 7F, 4F, 8F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offset(3.6F, 1.5F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
