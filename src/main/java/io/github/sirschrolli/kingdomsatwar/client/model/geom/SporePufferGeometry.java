package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Sporenbovists (3.3.5): praller Ball (body) mit Gesicht, Schlot (vent) und zwei Stummelbeinen (<seite>_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SporePufferGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private SporePufferGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.5F, -11F, -5.5F, 11F, 10F, 11F)
                .texOffs(0, 22).addBox(-6.5F, -9.5F, -4F, 13F, 7F, 8F)
                .texOffs(45, 0).addBox(-4F, -9.5F, -6.5F, 8F, 7F, 13F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(80, 22).addBox(-4F, -12F, -4F, 8F, 1F, 8F)
                .texOffs(43, 22).addBox(-4.5F, -1F, -4.5F, 9F, 1F, 9F),
                PartPose.offset(0F, 21F, 0F));
        PartDefinition p_vent = p_body.addOrReplaceChild("vent", CubeListBuilder.create()
                .texOffs(15, 38).addBox(-2F, -1F, -2F, 4F, 1F, 4F)
                .texOffs(32, 38).addBox(-1.5F, -2F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offset(0F, -12F, 0F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(113, 22).addBox(-1.5F, -0.3F, -2F, 3F, 4F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.4F)),
                PartPose.offset(-2.6F, -0.4F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 38).addBox(-1.5F, -0.3F, -2F, 3F, 4F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.4F)),
                PartPose.offset(2.6F, -0.4F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
