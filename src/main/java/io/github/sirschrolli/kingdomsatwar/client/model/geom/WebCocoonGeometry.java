package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Netzgefängnisses (3.3.4): acht Seidenbahnen shard0–shard7 mit Drehpunkt am Fuß auf dem Boden und der Seidenknoten "cap" (wie das Eisgefängnis; durchscheinend).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class WebCocoonGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private WebCocoonGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_shard0 = root.addOrReplaceChild("shard0", CubeListBuilder.create()
                .texOffs(29, 0).addBox(-1.5F, -9F, -0.5F, 3F, 10F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(101, 0).addBox(-1.5F, -17.3F, -1.9F, 3F, 9F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(45, 12).addBox(-1F, -24.3F, -4.1F, 2F, 8F, 1F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(122, 12).addBox(-1F, -29.3F, -6.9F, 2F, 6F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(54, 23).addBox(-0.3645F, -5.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(73, 23).addBox(-0.3645F, -15.5F, -1.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(92, 23).addBox(-0.3645F, -22.5F, -3.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(8.777F, 24F, 3.635F, 0F, 1.1781F, 0F));
        PartDefinition p_shard1 = root.addOrReplaceChild("shard1", CubeListBuilder.create()
                .texOffs(38, 0).addBox(-1.5F, -9F, -0.5F, 3F, 10F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(110, 0).addBox(-1.5F, -17.3F, -1.9F, 3F, 9F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(52, 12).addBox(-1F, -24.3F, -4.1F, 2F, 8F, 1F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(0, 23).addBox(-1F, -29.3F, -6.9F, 2F, 6F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(0, 31).addBox(-0.3645F, -5.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(19, 31).addBox(-0.3645F, -15.5F, -1.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(38, 31).addBox(-0.3645F, -22.5F, -3.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(3.635F, 24F, 8.777F, 0F, 0.3927F, 0F));
        PartDefinition p_shard2 = root.addOrReplaceChild("shard2", CubeListBuilder.create()
                .texOffs(47, 0).addBox(-1.5F, -9F, -0.5F, 3F, 10F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(119, 0).addBox(-1.5F, -17.3F, -1.9F, 3F, 9F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(59, 12).addBox(-1F, -24.3F, -4.1F, 2F, 8F, 1F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(7, 23).addBox(-1F, -29.3F, -6.9F, 2F, 6F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(57, 31).addBox(-0.3645F, -5.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(76, 31).addBox(-0.3645F, -15.5F, -1.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(95, 31).addBox(-0.3645F, -22.5F, -3.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(-3.635F, 24F, 8.777F, 0F, -0.3927F, 0F));
        PartDefinition p_shard3 = root.addOrReplaceChild("shard3", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-1.5F, -9F, -0.5F, 3F, 10F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(0, 12).addBox(-1.5F, -17.3F, -1.9F, 3F, 9F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(66, 12).addBox(-1F, -24.3F, -4.1F, 2F, 8F, 1F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(14, 23).addBox(-1F, -29.3F, -6.9F, 2F, 6F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(0, 34).addBox(-0.3645F, -5.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(19, 34).addBox(-0.3645F, -15.5F, -1.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(38, 34).addBox(-0.3645F, -22.5F, -3.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(-8.777F, 24F, 3.635F, 0F, -1.1781F, 0F));
        PartDefinition p_shard4 = root.addOrReplaceChild("shard4", CubeListBuilder.create()
                .texOffs(65, 0).addBox(-1.5F, -9F, -0.5F, 3F, 10F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(9, 12).addBox(-1.5F, -17.3F, -1.9F, 3F, 9F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(73, 12).addBox(-1F, -24.3F, -4.1F, 2F, 8F, 1F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(21, 23).addBox(-1F, -29.3F, -6.9F, 2F, 6F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(57, 34).addBox(-0.3645F, -5.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(76, 34).addBox(-0.3645F, -15.5F, -1.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(95, 34).addBox(-0.3645F, -22.5F, -3.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(-8.777F, 24F, -3.635F, 0F, -1.9635F, 0F));
        PartDefinition p_shard5 = root.addOrReplaceChild("shard5", CubeListBuilder.create()
                .texOffs(74, 0).addBox(-1.5F, -9F, -0.5F, 3F, 10F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(18, 12).addBox(-1.5F, -17.3F, -1.9F, 3F, 9F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(80, 12).addBox(-1F, -24.3F, -4.1F, 2F, 8F, 1F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(28, 23).addBox(-1F, -29.3F, -6.9F, 2F, 6F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(0, 37).addBox(-0.3645F, -5.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(19, 37).addBox(-0.3645F, -15.5F, -1.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(38, 37).addBox(-0.3645F, -22.5F, -3.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(-3.635F, 24F, -8.777F, 0F, -2.7489F, 0F));
        PartDefinition p_shard6 = root.addOrReplaceChild("shard6", CubeListBuilder.create()
                .texOffs(83, 0).addBox(-1.5F, -9F, -0.5F, 3F, 10F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(27, 12).addBox(-1.5F, -17.3F, -1.9F, 3F, 9F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(87, 12).addBox(-1F, -24.3F, -4.1F, 2F, 8F, 1F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(35, 23).addBox(-1F, -29.3F, -6.9F, 2F, 6F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(57, 37).addBox(-0.3645F, -5.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(76, 37).addBox(-0.3645F, -15.5F, -1.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(95, 37).addBox(-0.3645F, -22.5F, -3.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(3.635F, 24F, -8.777F, 0F, 2.7489F, 0F));
        PartDefinition p_shard7 = root.addOrReplaceChild("shard7", CubeListBuilder.create()
                .texOffs(92, 0).addBox(-1.5F, -9F, -0.5F, 3F, 10F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(36, 12).addBox(-1.5F, -17.3F, -1.9F, 3F, 9F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(94, 12).addBox(-1F, -24.3F, -4.1F, 2F, 8F, 1F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(42, 23).addBox(-1F, -29.3F, -6.9F, 2F, 6F, 1F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(0, 40).addBox(-0.3645F, -5.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(19, 40).addBox(-0.3645F, -15.5F, -1.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F))
                .texOffs(38, 40).addBox(-0.3645F, -22.5F, -3.7F, 8F, 1F, 1F, new CubeDeformation(-0.3645F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(8.777F, 24F, -3.635F, 0F, 1.9635F, 0F));
        PartDefinition p_cap = root.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -2.8F, -3.5F, 7F, 4F, 7F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(101, 12).addBox(-2.5F, -4.3F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(49, 23).addBox(-0.5F, -9F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offset(0F, -14F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
