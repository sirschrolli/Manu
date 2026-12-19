package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Eule (Ruhehaltung: Flügel ausgebreitet, Leib waagrecht).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class OwlGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 48;

    private OwlGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -2.5F, -3.6F, 6F, 5F, 7F, new CubeDeformation(-0.4F, -0.1F, 0F))
                .texOffs(18, 28).addBox(-2.5F, -1.9F, -4.45F, 5F, 4F, 1F, new CubeDeformation(-0.3F, 0F, -0.05F)),
                PartPose.offset(0F, 18F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-2.5F, -4.6F, -3.45F, 5F, 5F, 4F, new CubeDeformation(-0.1F, -0.2F, -0.15F))
                .texOffs(46, 21).addBox(-2.5F, -4.6F, -3.9F, 5F, 5F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.35F))
                .texOffs(28, 35).addBox(-0.5F, -2.725F, -4.1F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.475F, -0.11F)),
                PartPose.offset(0F, -1.2F, -3.5F));
        PartDefinition p_eyes = p_head.addOrReplaceChild("eyes", CubeListBuilder.create()
                .texOffs(0, 35).addBox(-2.15F, -3.65F, -4.12F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.4F))
                .texOffs(7, 35).addBox(0.15F, -3.65F, -4.12F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_lids = p_head.addOrReplaceChild("lids", CubeListBuilder.create()
                .texOffs(14, 35).addBox(-2.15F, -3.65F, -4.14F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.4F))
                .texOffs(21, 35).addBox(0.15F, -3.65F, -4.14F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_tufts = p_head.addOrReplaceChild("tufts", CubeListBuilder.create()
                .texOffs(33, 35).addBox(0.95F, -1.9F, -0.7F, 1F, 2F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F))
                .texOffs(38, 35).addBox(-1.95F, -1.9F, -0.7F, 1F, 2F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offset(0F, -4.4F, -1.6F));
        PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create()
                .texOffs(0, 13).addBox(-0.3F, -0.5F, -1F, 6F, 1F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.4F)),
                PartPose.offset(2.5F, -1.9F, -2.2F));
        PartDefinition p_wing_l_tip = p_wing_l.addOrReplaceChild("wing_l_tip", CubeListBuilder.create()
                .texOffs(0, 21).addBox(-0.2F, -0.5F, -0.6F, 6F, 1F, 5F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offset(5.4F, 0F, 0F));
        PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create()
                .texOffs(25, 13).addBox(-5.7F, -0.5F, -1F, 6F, 1F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.4F)),
                PartPose.offset(-2.5F, -1.9F, -2.2F));
        PartDefinition p_wing_r_tip = p_wing_r.addOrReplaceChild("wing_r_tip", CubeListBuilder.create()
                .texOffs(23, 21).addBox(-5.8F, -0.5F, -0.6F, 6F, 1F, 5F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offset(-5.4F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(31, 28).addBox(-2F, -0.5F, -0.4F, 4F, 1F, 3F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offset(0F, -1.3F, 3.2F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 28).addBox(-1F, -0.4F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.35F, -0.4F, -0.35F))
                .texOffs(46, 28).addBox(-1F, 3.1F, -1.55F, 2F, 1F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.15F)),
                PartPose.offset(1.15F, 20.2F, -0.6F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(9, 28).addBox(-1F, -0.4F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.35F, -0.4F, -0.35F))
                .texOffs(55, 28).addBox(-1F, 3.1F, -1.55F, 2F, 1F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.15F)),
                PartPose.offset(-1.15F, 20.2F, -0.6F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
