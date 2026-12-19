package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Sandgeists (3.3.3): Leib in Binden (body), Kopf mit Totenmaske und Kopftuch (head, <seite>_lappet), lange Arme mit Krallen (<seite>_arm, <seite>_forearm, <seite>_strip), Binde am Rücken (wrap), Sandwirbel statt der Beine (vortex, vortex_mid, vortex_tip).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SandWraithGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private SandWraithGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -9F, -2.5F, 8F, 9F, 5F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offset(0F, 8F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-3F, -6.8F, -3.2F, 6F, 7F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(51, 15).addBox(-3.5F, -7.6F, -3.4F, 7F, 2F, 7F, new CubeDeformation(0F, -0.2F, -0.1F))
                .texOffs(13, 15).addBox(-3.5F, -6.6F, 2F, 7F, 8F, 2F, new CubeDeformation(0.04F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, -9F, 0F, -0.0698F, 0F, 0F));
        PartDefinition p_right_lappet = p_head.addOrReplaceChild("right_lappet", CubeListBuilder.create()
                .texOffs(79, 0).addBox(-1F, 0F, -2F, 2F, 8F, 4F, new CubeDeformation(-0.3F, 0F, -0.4F)),
                PartPose.offsetAndRotation(-3.1F, -5.8F, -1.2F, 0F, 0F, -0.0698F));
        PartDefinition p_left_lappet = p_head.addOrReplaceChild("left_lappet", CubeListBuilder.create()
                .texOffs(92, 0).addBox(-1F, 0F, -2F, 2F, 8F, 4F, new CubeDeformation(-0.3F, 0F, -0.4F)),
                PartPose.offsetAndRotation(3.1F, -5.8F, -1.2F, 0F, 0F, 0.0698F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(105, 0).addBox(-1.5F, -0.9F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-4.4F, -8.2F, 0F, -0.5236F, 0F, 0.1745F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(93, 15).addBox(-1F, -0.3F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(14, 27).addBox(-1.5F, 5.8F, -1F, 3F, 4F, 2F, new CubeDeformation(-0.3F, -0.2F, 0F)),
                PartPose.offsetAndRotation(0F, 6.8F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_right_strip = p_right_arm.addOrReplaceChild("right_strip", CubeListBuilder.create()
                .texOffs(0, 27).addBox(-1F, 0F, -0.3F, 2F, 6F, 1F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(-0.9F, 2F, 1.1F, 0.5236F, 0F, -0.1396F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-1.5F, -0.9F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(4.4F, -8.2F, 0F, -0.5236F, 0F, -0.1745F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(102, 15).addBox(-1F, -0.3F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(25, 27).addBox(-1.5F, 5.8F, -1F, 3F, 4F, 2F, new CubeDeformation(-0.3F, -0.2F, 0F)),
                PartPose.offsetAndRotation(0F, 6.8F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_left_strip = p_left_arm.addOrReplaceChild("left_strip", CubeListBuilder.create()
                .texOffs(7, 27).addBox(-1F, 0F, -0.3F, 2F, 6F, 1F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0.9F, 2F, 1.1F, 0.5236F, 0F, 0.1396F));
        PartDefinition p_wrap = p_body.addOrReplaceChild("wrap", CubeListBuilder.create()
                .texOffs(80, 15).addBox(-2.5F, 0F, -0.3F, 5F, 8F, 1F, new CubeDeformation(-0.1F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, -2F, 2.1F, 0.3142F, 0F, 0F));
        PartDefinition p_vortex = p_body.addOrReplaceChild("vortex", CubeListBuilder.create()
                .texOffs(52, 0).addBox(-3.5F, 0F, -3F, 7F, 6F, 6F, new CubeDeformation(-0.1F, 0F, -0.4F)),
                PartPose.offset(0F, 0.6F, 0F));
        PartDefinition p_vortex_mid = p_vortex.addOrReplaceChild("vortex_mid", CubeListBuilder.create()
                .texOffs(32, 15).addBox(-2.5F, -0.4F, -2F, 5F, 6F, 4F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offset(0F, 5.6F, 0F));
        PartDefinition p_vortex_tip = p_vortex_mid.addOrReplaceChild("vortex_tip", CubeListBuilder.create()
                .texOffs(111, 15).addBox(-1.5F, -0.2F, -1.5F, 3F, 5F, 3F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
