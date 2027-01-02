package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Gruftkriechers (3.2.11): Ghul auf allen vieren – Rumpf, Hüfte, Hals und Kopf mit Kiefer (jaw), lange Arme mit Händen, angewinkelte Hinterbeine, Leichentuchfetzen (rag_back).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class CryptCrawlerGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 96;

    private CryptCrawlerGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -3F, -8.25F, 7F, 6F, 10F, new CubeDeformation(0F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, 12F, 1F, -0.2443F, 0F, 0F));
        PartDefinition p_hips = p_body.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(35, 0).addBox(-3F, -2.5F, -0.25F, 6F, 5F, 5F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(9, 28).addBox(-3.5F, 0.5F, -0.85F, 7F, 3F, 6F, new CubeDeformation(-0.1F, 0F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0.5F, 1.5F, 0.3142F, 0F, 0F));
        PartDefinition p_rag_back = p_hips.addOrReplaceChild("rag_back", CubeListBuilder.create()
                .texOffs(0, 48).addBox(-2.5F, 0F, -0.7F, 5F, 5F, 1F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 2.8F, 4.6F, 0.1396F, 0F, 0F));
        PartDefinition p_right_leg = p_hips.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(23, 17).addBox(-1.5F, -0.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offsetAndRotation(-2.6F, 1F, 3F, -0.6109F, 0F, 0F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(54, 28).addBox(-1F, 0F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 6.5F, 0F, 1.2217F, 0F, 0F));
        PartDefinition p_right_foot = p_right_shin.addOrReplaceChild("right_foot", CubeListBuilder.create()
                .texOffs(0, 55).addBox(-1.5F, -0.4F, -3.4F, 3F, 1F, 4F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(27, 61).addBox(-1.2F, -0.4F, -4.8F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(34, 61).addBox(0.1F, -0.4F, -4.8F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0F, 5.6F, 0F, -0.6109F, 0F, 0F));
        PartDefinition p_left_leg = p_hips.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(36, 17).addBox(-1.5F, -0.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offsetAndRotation(2.6F, 1F, 3F, -0.6109F, 0F, 0F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(0, 39).addBox(-1F, 0F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 6.5F, 0F, 1.2217F, 0F, 0F));
        PartDefinition p_left_foot = p_left_shin.addOrReplaceChild("left_foot", CubeListBuilder.create()
                .texOffs(15, 55).addBox(-1.5F, -0.4F, -3.4F, 3F, 1F, 4F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(41, 61).addBox(-1.2F, -0.4F, -4.8F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(48, 61).addBox(0.1F, -0.4F, -4.8F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0F, 5.6F, 0F, -0.6109F, 0F, 0F));
        PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(13, 48).addBox(-1.5F, -1.5F, -2.6F, 3F, 3F, 3F, new CubeDeformation(-0.1F, -0.1F, 0F)),
                PartPose.offsetAndRotation(0F, -0.5F, -8F, 0.5236F, 0F, 0F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-3F, -3.4F, -4.6F, 6F, 5F, 5F, new CubeDeformation(-0.4F, -0.2F, 0F))
                .texOffs(26, 48).addBox(-2F, 1.35F, -4.5F, 4F, 1F, 4F, new CubeDeformation(0F, -0.05F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, -2.6F, -0.384F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(9, 39).addBox(-2.5F, -0.3F, -4.65F, 5F, 2F, 5F, new CubeDeformation(-0.2F, -0.3F, -0.35F))
                .texOffs(43, 48).addBox(-2F, -0.85F, -4.25F, 4F, 1F, 4F, new CubeDeformation(-0.1F, -0.15F, -0.25F)),
                PartPose.offsetAndRotation(0F, 1.2F, -0.6F, 0.384F, 0F, 0F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(49, 17).addBox(-1F, -0.5F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(-3.7F, -1F, -6.2F, -0.3491F, 0F, 0.1396F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(36, 28).addBox(-1F, 0F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 7.5F, 0F, 0.4538F, 0F, 0F));
        PartDefinition p_right_hand = p_right_forearm.addOrReplaceChild("right_hand", CubeListBuilder.create()
                .texOffs(30, 39).addBox(-1.5F, -0.4F, -2.9F, 3F, 2F, 4F, new CubeDeformation(0F, -0.4F, -0.3F))
                .texOffs(30, 55).addBox(-1.5F, 0.15F, -5F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.4F))
                .texOffs(39, 55).addBox(-0.45F, 0.15F, -5F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.4F))
                .texOffs(48, 55).addBox(0.6F, 0.15F, -5F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.4F)),
                PartPose.offsetAndRotation(0F, 6.8F, 0F, -0.1047F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 28).addBox(-1F, -0.5F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(3.7F, -1F, -6.2F, -0.3491F, 0F, -0.1396F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(45, 28).addBox(-1F, 0F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 7.5F, 0F, 0.4538F, 0F, 0F));
        PartDefinition p_left_hand = p_left_forearm.addOrReplaceChild("left_hand", CubeListBuilder.create()
                .texOffs(45, 39).addBox(-1.5F, -0.4F, -2.9F, 3F, 2F, 4F, new CubeDeformation(0F, -0.4F, -0.3F))
                .texOffs(0, 61).addBox(-1.5F, 0.15F, -5F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.4F))
                .texOffs(9, 61).addBox(-0.45F, 0.15F, -5F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.4F))
                .texOffs(18, 61).addBox(0.6F, 0.15F, -5F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.4F)),
                PartPose.offsetAndRotation(0F, 6.8F, 0F, -0.1047F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
