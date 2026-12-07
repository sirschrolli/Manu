package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Knochenrufers (3.2.11): Gerippe in Kutte mit Kapuze (hood_tip), Ärmelfetzen, Knochenstab (staff) mit Schädel und Seelenfeuer (soul).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class BoneCallerGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private BoneCallerGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(63, 54).addBox(-2.5F, -2F, -1.5F, 5F, 3F, 3F),
                PartPose.offset(0F, 11F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(48, 29).addBox(-1F, -10F, -0.75F, 2F, 10F, 2F, new CubeDeformation(-0.25F, 0.04F, -0.25F))
                .texOffs(57, 29).addBox(-3.5F, -10.25F, -2.25F, 7F, 7F, 4F, new CubeDeformation(0F, -0.25F, -0.25F))
                .texOffs(65, 43).addBox(-4.5F, -11.25F, -3F, 9F, 3F, 6F, new CubeDeformation(0.08F, -0.25F, -0.36F))
                .texOffs(25, 29).addBox(-4.5F, -9.25F, 0.9F, 9F, 10F, 2F, new CubeDeformation(0.04F, -0.25F, -0.3F))
                .texOffs(76, 0).addBox(-4.7F, -9.25F, -2.5F, 2F, 10F, 4F, new CubeDeformation(-0.2F, -0.21F, -0.1F))
                .texOffs(89, 0).addBox(2.7F, -9.25F, -2.5F, 2F, 10F, 4F, new CubeDeformation(-0.2F, -0.21F, -0.1F))
                .texOffs(72, 64).addBox(-3F, -9.6F, -3F, 6F, 1F, 1F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2F, 0F, 0.1047F, 0F, 0F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-3F, -7.25F, -3.4F, 6F, 7F, 6F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(44, 54).addBox(-2.5F, -1F, -3.4F, 5F, 2F, 4F, new CubeDeformation(-0.1F, -0.2F, -0.2F))
                .texOffs(80, 29).addBox(-4F, -8.5F, -3.6F, 8F, 2F, 8F, new CubeDeformation(0.04F, -0.3F, 0.04F))
                .texOffs(38, 0).addBox(-4F, -7F, -3.2F, 1F, 7F, 8F, new CubeDeformation(0F, 0.04F, -0.32F))
                .texOffs(57, 0).addBox(3F, -7F, -3.2F, 1F, 7F, 8F, new CubeDeformation(0F, 0.04F, -0.32F))
                .texOffs(96, 43).addBox(-4F, -7.25F, 3.4F, 8F, 8F, 1F, new CubeDeformation(0.08F, -0.25F, 0F)),
                PartPose.offset(0F, -11F, 0F));
        PartDefinition p_hood_tip = p_head.addOrReplaceChild("hood_tip", CubeListBuilder.create()
                .texOffs(48, 64).addBox(-2F, -0.5F, 0F, 4F, 2F, 3F),
                PartPose.offsetAndRotation(0F, -7.6F, 4F, 0.4189F, 0F, 0F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(115, 43).addBox(-1F, -0.75F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(31, 43).addBox(-2F, -1.5F, -2F, 4F, 6F, 4F),
                PartPose.offsetAndRotation(-5F, -9F, 0F, -0.3142F, 0F, 0.3142F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(26, 54).addBox(-1F, 0F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(110, 54).addBox(-1.5F, 5.2F, -1.7F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6F, 0F, -0.384F, 0F, 0F));
        PartDefinition p_staff = p_right_forearm.addOrReplaceChild("staff", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1F, -20F, -1F, 2F, 26F, 2F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(63, 64).addBox(-1F, -16.4F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(9, 54).addBox(-2F, -24F, -2F, 4F, 4F, 4F),
                PartPose.offsetAndRotation(0F, 6.8F, -0.4F, 0.6981F, 0F, -0.3142F));
        PartDefinition p_soul = p_staff.addOrReplaceChild("soul", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-1.5F, -1.5F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.3F)),
                PartPose.offset(0F, -22F, 0F));
        PartDefinition p_right_rag = p_right_arm.addOrReplaceChild("right_rag", CubeListBuilder.create()
                .texOffs(26, 64).addBox(-2F, 0F, -0.3F, 4F, 5F, 1F, new CubeDeformation(-0.2F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 4.5F, 2F, 0.2094F, 0F, 0F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 54).addBox(-1F, -0.75F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(48, 43).addBox(-2F, -1.5F, -2F, 4F, 6F, 4F),
                PartPose.offsetAndRotation(5F, -9F, 0F, 0F, 0F, -0.1047F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(35, 54).addBox(-1F, 0F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(13, 64).addBox(-1.5F, 5.2F, -1.7F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6F, 0F, -0.2443F, 0F, 0F));
        PartDefinition p_left_rag = p_left_arm.addOrReplaceChild("left_rag", CubeListBuilder.create()
                .texOffs(37, 64).addBox(-2F, 0F, -0.3F, 4F, 5F, 1F, new CubeDeformation(-0.2F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 4.5F, 2F, 0.2094F, 0F, 0F));
        PartDefinition p_robe = p_body.addOrReplaceChild("robe", CubeListBuilder.create()
                .texOffs(9, 0).addBox(-4F, 0F, -3F, 8F, 11F, 6F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(0, 43).addBox(-4.5F, 9.75F, -3F, 9F, 4F, 6F, new CubeDeformation(-0.1F, -0.25F, 0F)),
                PartPose.offset(0F, -0.5F, 0F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(102, 0).addBox(-1F, 0F, -1F, 2F, 12F, 2F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(80, 54).addBox(-1.5F, 11.3F, -2.8F, 3F, 2F, 4F, new CubeDeformation(-0.4F, -0.3F, -0.2F)),
                PartPose.offset(-1.6F, 1F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(111, 0).addBox(-1F, 0F, -1F, 2F, 12F, 2F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(95, 54).addBox(-1.5F, 11.3F, -2.8F, 3F, 2F, 4F, new CubeDeformation(-0.4F, -0.3F, -0.2F)),
                PartPose.offset(1.6F, 1F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
