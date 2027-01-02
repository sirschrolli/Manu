package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Skarabäus (3.3.3): Halsschild und Bauch (body), Kopfschaufel mit Zähnen, Kieferzangen (<seite>_mandible) und Fühlern (<seite>_antenna), Deckflügel (<seite>_elytron) über den Hautflügeln (<seite>_wing), sechs Beine (<seite>_<paar>_leg, <seite>_<paar>_shin).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class ScarabGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 128;

    private ScarabGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(29, 13).addBox(-3.5F, -2.6F, -4.8F, 7F, 4F, 5F, new CubeDeformation(-0.1F, -0.2F, -0.2F))
                .texOffs(19, 44).addBox(-3F, -3.15F, -4.2F, 6F, 1F, 4F, new CubeDeformation(-0.3F, -0.15F, -0.1F))
                .texOffs(0, 13).addBox(-3F, -0.75F, -0.5F, 6F, 2F, 8F, new CubeDeformation(-0.2F, -0.15F, -0.3F)),
                PartPose.offset(0F, 19.6F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 44).addBox(-3F, -1.5F, -2.8F, 6F, 3F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.2F))
                .texOffs(32, 66).addBox(-2.5F, -0.7F, -3.45F, 5F, 1F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(0F, -0.6F, -4.6F, 0.1047F, 0F, 0F));
        PartDefinition p_right_mandible = p_head.addOrReplaceChild("right_mandible", CubeListBuilder.create()
                .texOffs(18, 66).addBox(-0.5F, -0.5F, -1.85F, 1F, 1F, 2F, new CubeDeformation(0F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(-1.1F, 0.9F, -2.4F, 0F, 0.3142F, 0F));
        PartDefinition p_right_antenna = p_head.addOrReplaceChild("right_antenna", CubeListBuilder.create()
                .texOffs(39, 61).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.25F, -0.25F, -0.3F))
                .texOffs(48, 61).addBox(-1F, -1F, -3.95F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.35F)),
                PartPose.offsetAndRotation(-2.2F, -0.4F, -2.2F, -0.5236F, -0.6981F, 0F));
        PartDefinition p_left_mandible = p_head.addOrReplaceChild("left_mandible", CubeListBuilder.create()
                .texOffs(25, 66).addBox(-0.5F, -0.5F, -1.85F, 1F, 1F, 2F, new CubeDeformation(0F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(1.1F, 0.9F, -2.4F, 0F, -0.3142F, 0F));
        PartDefinition p_left_antenna = p_head.addOrReplaceChild("left_antenna", CubeListBuilder.create()
                .texOffs(0, 66).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.25F, -0.25F, -0.3F))
                .texOffs(9, 66).addBox(-1F, -1F, -3.95F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.35F)),
                PartPose.offsetAndRotation(2.2F, -0.4F, -2.2F, -0.5236F, 0.6981F, 0F));
        PartDefinition p_right_wing = p_body.addOrReplaceChild("right_wing", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-3.6F, -0.5F, 0F, 4F, 1F, 8F, new CubeDeformation(-0.4F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(-0.4F, -1.8F, -0.2F, 0.0698F, 0F, 0F));
        PartDefinition p_right_elytron = p_body.addOrReplaceChild("right_elytron", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.85F, -1.4F, -0.1F, 4F, 3F, 9F, new CubeDeformation(-0.15F, -0.3F, -0.1F))
                .texOffs(25, 24).addBox(-3.8F, -1.95F, 0.4F, 4F, 1F, 8F, new CubeDeformation(-0.4F, -0.15F, -0.4F)),
                PartPose.offset(-0.05F, -2F, -0.6F));
        PartDefinition p_left_wing = p_body.addOrReplaceChild("left_wing", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-0.4F, -0.5F, 0F, 4F, 1F, 8F, new CubeDeformation(-0.4F, -0.35F, -0.2F)),
                PartPose.offsetAndRotation(0.4F, -1.8F, -0.2F, 0.0698F, 0F, 0F));
        PartDefinition p_left_elytron = p_body.addOrReplaceChild("left_elytron", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-0.15F, -1.4F, -0.1F, 4F, 3F, 9F, new CubeDeformation(-0.15F, -0.3F, -0.1F))
                .texOffs(25, 34).addBox(-0.2F, -1.95F, 0.4F, 4F, 1F, 8F, new CubeDeformation(-0.4F, -0.15F, -0.4F)),
                PartPose.offset(0.05F, -2F, -0.6F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(15, 56).addBox(-3.8F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0.8F, -3.4F, 0F, -0.5934F, 0.5236F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(40, 44).addBox(-4.8F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(-3.6F, 0F, 0F, 0F, 0F, -1.4661F));
        PartDefinition p_right_mid_leg = p_body.addOrReplaceChild("right_mid_leg", CubeListBuilder.create()
                .texOffs(28, 56).addBox(-3.8F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0.8F, -0.6F, 0F, -0.0349F, 0.5236F));
        PartDefinition p_right_mid_shin = p_right_mid_leg.addOrReplaceChild("right_mid_shin", CubeListBuilder.create()
                .texOffs(0, 51).addBox(-4.8F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(-3.6F, 0F, 0F, 0F, 0F, -1.4661F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(41, 56).addBox(-3.8F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0.8F, 2.2F, 0F, 0.5236F, 0.5236F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(15, 51).addBox(-4.8F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(-3.6F, 0F, 0F, 0F, 0F, -1.4661F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(0, 61).addBox(-0.2F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0.8F, -3.4F, 0F, 0.5934F, -0.5236F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(30, 51).addBox(-0.2F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(3.6F, 0F, 0F, 0F, 0F, 1.4661F));
        PartDefinition p_left_mid_leg = p_body.addOrReplaceChild("left_mid_leg", CubeListBuilder.create()
                .texOffs(13, 61).addBox(-0.2F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0.8F, -0.6F, 0F, 0.0349F, -0.5236F));
        PartDefinition p_left_mid_shin = p_left_mid_leg.addOrReplaceChild("left_mid_shin", CubeListBuilder.create()
                .texOffs(45, 51).addBox(-0.2F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(3.6F, 0F, 0F, 0F, 0F, 1.4661F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(26, 61).addBox(-0.2F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0.8F, 2.2F, 0F, -0.5236F, -0.5236F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(0, 56).addBox(-0.2F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.45F, -0.45F)),
                PartPose.offsetAndRotation(3.6F, 0F, 0F, 0F, 0F, 1.4661F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
