package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Klagegeists (3.2.11): schwebende Frauengestalt mit wehendem Haar (hair, hair_low), Schleier (veil), ausgestreckten Armen und einem Totenhemd, das in Nebel ausläuft (gown, gown_low, gown_tip).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class WailingSpiritGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private WailingSpiritGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(27, 26).addBox(-3F, -2F, -2F, 6F, 3F, 4F),
                PartPose.offset(0F, 9F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -9F, -2.5F, 7F, 9F, 5F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(85, 26).addBox(-1.5F, -10.5F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, -2F, 0F, 0.1396F, 0F, 0F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(25, 0).addBox(-3F, -7F, -3.2F, 6F, 7F, 6F)
                .texOffs(90, 15).addBox(-3.5F, -7.8F, -3.5F, 7F, 2F, 7F, new CubeDeformation(0F, -0.2F, -0.1F))
                .texOffs(50, 0).addBox(-3.6F, -6.9F, -2.6F, 1F, 7F, 6F, new CubeDeformation(0F, -0.3F, 0.04F))
                .texOffs(65, 0).addBox(2.6F, -6.9F, -2.6F, 1F, 7F, 6F, new CubeDeformation(0F, -0.3F, 0.04F)),
                PartPose.offsetAndRotation(0F, -10F, 0F, -0.1047F, 0F, 0F));
        PartDefinition p_hair = p_head.addOrReplaceChild("hair", CubeListBuilder.create()
                .texOffs(107, 0).addBox(-3.5F, 0F, -0.3F, 7F, 9F, 2F, new CubeDeformation(-0.1F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, -6F, 3F, 0.4189F, 0F, 0F));
        PartDefinition p_hair_low = p_hair.addOrReplaceChild("hair_low", CubeListBuilder.create()
                .texOffs(40, 15).addBox(-3F, 0F, -1F, 6F, 8F, 2F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, 8.6F, 0.4F, 0.3142F, 0F, 0F));
        PartDefinition p_veil = p_head.addOrReplaceChild("veil", CubeListBuilder.create()
                .texOffs(57, 15).addBox(-4F, -0.6F, -2.8F, 8F, 1F, 8F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(21, 15).addBox(-4F, 0F, 4.35F, 8F, 9F, 1F, new CubeDeformation(0.04F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, -7.8F, -1F, 0.1745F, 0F, 0F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(119, 15).addBox(-1F, -0.5F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(-4F, -8F, 0F, -1.0472F, 0F, 0.1396F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(9, 26).addBox(-1F, 0F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(63, 26).addBox(-1.5F, 5.4F, -1F, 3F, 4F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6.5F, 0F, -0.2793F, 0F, 0F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 26).addBox(-1F, -0.5F, -1F, 2F, 7F, 2F),
                PartPose.offsetAndRotation(4F, -8F, 0F, -1.0472F, 0F, -0.1396F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(18, 26).addBox(-1F, 0F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(74, 26).addBox(-1.5F, 5.4F, -1F, 3F, 4F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6.5F, 0F, -0.2793F, 0F, 0F));
        PartDefinition p_gown = p_body.addOrReplaceChild("gown", CubeListBuilder.create()
                .texOffs(80, 0).addBox(-4F, 0F, -2.5F, 8F, 7F, 5F, new CubeDeformation(-0.4F, 0F, -0.1F)),
                PartPose.offset(0F, 1F, 0F));
        PartDefinition p_gown_low = p_gown.addOrReplaceChild("gown_low", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-3F, 0F, -2F, 6F, 6F, 4F),
                PartPose.offsetAndRotation(0F, 6.8F, 0F, 0.1047F, 0F, 0F));
        PartDefinition p_gown_tip = p_gown_low.addOrReplaceChild("gown_tip", CubeListBuilder.create()
                .texOffs(48, 26).addBox(-2F, 0F, -1.5F, 4F, 4F, 3F, new CubeDeformation(0F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0.4F, 0.2094F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
