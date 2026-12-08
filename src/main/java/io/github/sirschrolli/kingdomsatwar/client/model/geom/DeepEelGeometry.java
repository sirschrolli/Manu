package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Tiefenaals (3.2.11): Kopf mit Kiefer (jaw), Leib als Kette von Gliedern (body, seg1, seg2, seg3, tail) mit Flossensaum und Schwanzflosse.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class DeepEelGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 96;

    private DeepEelGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(42, 0).addBox(-3F, -3F, 0F, 6F, 6F, 6F, new CubeDeformation(-0.3F, -0.2F, 0F))
                .texOffs(106, 14).addBox(-0.5F, -4.4F, 0.6F, 1F, 2F, 5F, new CubeDeformation(-0.2F, -0.4F, 0F)),
                PartPose.offset(0F, 21.2F, -14F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(15, 0).addBox(-3F, -3.2F, -6.5F, 6F, 5F, 7F, new CubeDeformation(-0.1F, -0.4F, -0.3F)),
                PartPose.offset(0F, -0.2F, 0.2F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(21, 14).addBox(-2.5F, -0.3F, -5.7F, 5F, 2F, 6F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offset(0F, 1.4F, -0.6F));
        PartDefinition p_seg1 = p_body.addOrReplaceChild("seg1", CubeListBuilder.create()
                .texOffs(67, 0).addBox(-2.5F, -3F, 0F, 5F, 6F, 6F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(61, 14).addBox(-0.5F, -4.2F, 0F, 1F, 2F, 6F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offset(0F, 0F, 6F));
        PartDefinition p_seg2 = p_seg1.addOrReplaceChild("seg2", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-2.5F, -2.5F, 0F, 5F, 5F, 6F, new CubeDeformation(-0.3F, -0.2F, 0F))
                .texOffs(76, 14).addBox(-0.5F, -3.9F, 0F, 1F, 2F, 6F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offset(0F, 0F, 6F));
        PartDefinition p_seg3 = p_seg2.addOrReplaceChild("seg3", CubeListBuilder.create()
                .texOffs(0, 14).addBox(-2F, -2F, 0F, 4F, 4F, 6F, new CubeDeformation(-0.2F, -0.1F, 0F))
                .texOffs(91, 14).addBox(-0.5F, -3.5F, 0F, 1F, 2F, 6F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offset(0F, 0F, 6F));
        PartDefinition p_tail = p_seg3.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(44, 14).addBox(-1.5F, -1.6F, 0F, 3F, 3F, 5F, new CubeDeformation(-0.1F, 0F, 0F))
                .texOffs(0, 0).addBox(-0.5F, -4.2F, 1F, 1F, 7F, 6F, new CubeDeformation(-0.2F, 0F, 0F)),
                PartPose.offset(0F, 0F, 6F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
