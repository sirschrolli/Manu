package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Raben (Ruhehaltung: Flügel ausgebreitet).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class RavenGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 48;

    private RavenGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.5F, -2.5F, -4.1F, 5F, 5F, 8F, new CubeDeformation(-0.3F, -0.4F, -0.1F))
                .texOffs(36, 21).addBox(-2F, -1.7F, -4.9F, 4F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, 0F))
                .texOffs(23, 21).addBox(-2F, -1.8F, 3.5F, 4F, 3F, 2F, new CubeDeformation(-0.3F, -0.1F, -0.2F)),
                PartPose.offset(0F, 18F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2F, -3.8F, -3.3F, 4F, 4F, 4F, new CubeDeformation(-0.45F, -0.4F, -0.3F))
                .texOffs(14, 27).addBox(-1.5F, -0.45F, -2.75F, 3F, 1F, 2F, new CubeDeformation(-0.25F, 0F, -0.05F))
                .texOffs(47, 21).addBox(-1F, -2.875F, -5.75F, 2F, 2F, 3F, new CubeDeformation(-0.45F, -0.475F, -0.05F))
                .texOffs(50, 27).addBox(-0.5F, -1.9F, -6.05F, 1F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.2F))
                .texOffs(43, 27).addBox(-1F, -2.85F, -3.6F, 2F, 1F, 1F, new CubeDeformation(-0.4F, -0.3F, -0.05F))
                .texOffs(55, 27).addBox(1.06F, -2.9F, -2.25F, 1F, 1F, 1F, new CubeDeformation(-0.44F, -0.15F, -0.15F))
                .texOffs(60, 27).addBox(-2.06F, -2.9F, -2.25F, 1F, 1F, 1F, new CubeDeformation(-0.44F, -0.15F, -0.15F)),
                PartPose.offset(0F, -1.4F, -3.7F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(5, 27).addBox(-0.5F, -0.225F, -2.75F, 1F, 1F, 3F, new CubeDeformation(0F, -0.225F, -0.25F)),
                PartPose.offset(0F, -1.35F, -3F));
        PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create()
                .texOffs(44, 0).addBox(0F, -0.5F, -0.8F, 5F, 1F, 5F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offset(2.1F, -1.7F, -2.3F));
        PartDefinition p_wing_l_tip = p_wing_l.addOrReplaceChild("wing_l_tip", CubeListBuilder.create()
                .texOffs(40, 14).addBox(-0.2F, -0.5F, -0.5F, 7F, 1F, 4F, new CubeDeformation(-0.2F, -0.25F, -0.1F)),
                PartPose.offset(5F, 0F, 0F));
        PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create()
                .texOffs(0, 14).addBox(-5F, -0.5F, -0.8F, 5F, 1F, 5F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offset(-2.1F, -1.7F, -2.3F));
        PartDefinition p_wing_r_tip = p_wing_r.addOrReplaceChild("wing_r_tip", CubeListBuilder.create()
                .texOffs(0, 21).addBox(-6.8F, -0.5F, -0.5F, 7F, 1F, 4F, new CubeDeformation(-0.2F, -0.25F, -0.1F)),
                PartPose.offset(-5F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(21, 14).addBox(-2F, -0.5F, -0.7F, 4F, 1F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.3F)),
                PartPose.offset(0F, -1F, 5F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(58, 21).addBox(-0.5F, -0.1F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.15F))
                .texOffs(25, 27).addBox(-1F, 3.375F, -1.9F, 2F, 1F, 2F, new CubeDeformation(-0.15F, -0.375F, -0.2F))
                .texOffs(0, 33).addBox(-0.5F, 3.375F, -0.15F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.375F, -0.05F)),
                PartPose.offset(0.95F, 20F, 0.5F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 27).addBox(-0.5F, -0.1F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.15F))
                .texOffs(34, 27).addBox(-1F, 3.375F, -1.9F, 2F, 1F, 2F, new CubeDeformation(-0.15F, -0.375F, -0.2F))
                .texOffs(5, 33).addBox(-0.5F, 3.375F, -0.15F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.375F, -0.05F)),
                PartPose.offset(-0.95F, 20F, 0.5F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
