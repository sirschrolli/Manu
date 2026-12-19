package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Sandpharaos (3.3.3): Mumie in Binden mit Totenmaske, Kopftuch (<seite>_lappet), Bart (beard), Schurz (kilt), losen Binden (strip, <seite>_strip), Krummstab (crook) rechts und Wedel (flail mit flail_beads) links.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SandPharaohGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private SandPharaohGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(5, 0).addBox(-4.5F, 0F, -2.5F, 9F, 12F, 5F)
                .texOffs(56, 35).addBox(-5.5F, -0.7F, -3F, 11F, 4F, 6F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(30, 57).addBox(-2.5F, 3.4F, -3.45F, 5F, 3F, 1F, new CubeDeformation(-0.3F, 0F, -0.25F))
                .texOffs(32, 47).addBox(-5F, 10.3F, -3F, 10F, 2F, 6F, new CubeDeformation(-0.2F, -0.1F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_kilt = p_body.addOrReplaceChild("kilt", CubeListBuilder.create()
                .texOffs(51, 19).addBox(-5F, 0F, -3F, 10F, 6F, 6F, new CubeDeformation(-0.2F, 0F, -0.15F))
                .texOffs(21, 47).addBox(-2F, -0.3F, -3.5F, 4F, 8F, 1F, new CubeDeformation(-0.1F, -0.26F, -0.3F)),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition p_strip = p_body.addOrReplaceChild("strip", CubeListBuilder.create()
                .texOffs(84, 19).addBox(-3F, 0F, -0.3F, 6F, 11F, 1F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 2F, 2.5F, 0.1745F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 19).addBox(-3.5F, -7.8F, -3.5F, 7F, 8F, 7F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(0, 35).addBox(-4.5F, -9F, -4F, 9F, 3F, 8F, new CubeDeformation(-0.3F, -0.4F, -0.1F))
                .texOffs(35, 35).addBox(-4F, -6.6F, 2.6F, 8F, 9F, 2F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(43, 57).addBox(-1F, -10.4F, -4.4F, 2F, 3F, 1F, new CubeDeformation(-0.4F, -0.2F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard = p_head.addOrReplaceChild("beard", CubeListBuilder.create()
                .texOffs(21, 57).addBox(-1F, -0.3F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -2.6F, 0.1745F, 0F, 0F));
        PartDefinition p_right_lappet = p_head.addOrReplaceChild("right_lappet", CubeListBuilder.create()
                .texOffs(29, 19).addBox(-1F, -0.3F, -1.55F, 2F, 10F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(-3.9F, -5.6F, -1F, -0.1047F, 0F, -0.0698F));
        PartDefinition p_left_lappet = p_head.addOrReplaceChild("left_lappet", CubeListBuilder.create()
                .texOffs(40, 19).addBox(-1F, -0.3F, -1.55F, 2F, 10F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(3.9F, -5.6F, -1F, -0.1047F, 0F, 0.0698F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(34, 0).addBox(-3F, -2F, -2F, 4F, 12F, 4F)
                .texOffs(96, 35).addBox(-3.5F, 6.4F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offset(-5.7F, 2F, 0F));
        PartDefinition p_right_strip = p_right_arm.addOrReplaceChild("right_strip", CubeListBuilder.create()
                .texOffs(65, 47).addBox(-1F, 0F, -0.3F, 2F, 7F, 1F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(-0.9F, 1F, 2F, 0.3491F, 0F, -0.1047F));
        PartDefinition p_crook = p_right_arm.addOrReplaceChild("crook", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -14F, -0.5F, 1F, 17F, 1F)
                .texOffs(55, 57).addBox(-0.5F, -16F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0.04F, 0F, 0F))
                .texOffs(10, 57).addBox(-0.5F, -17.4F, -3.45F, 1F, 2F, 4F, new CubeDeformation(0F, -0.4F, -0.01F))
                .texOffs(50, 57).addBox(-0.5F, -16.6F, -3.6F, 1F, 3F, 1F, new CubeDeformation(0.04F, -0.4F, 0F)),
                PartPose.offsetAndRotation(-1F, 10F, 0F, -0.3491F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(51, 0).addBox(-1F, -2F, -2F, 4F, 12F, 4F)
                .texOffs(0, 47).addBox(-1.5F, 6.4F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offset(5.7F, 2F, 0F));
        PartDefinition p_left_strip = p_left_arm.addOrReplaceChild("left_strip", CubeListBuilder.create()
                .texOffs(72, 47).addBox(-1F, 0F, -0.3F, 2F, 7F, 1F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0.9F, 1F, 2F, 0.3491F, 0F, 0.1047F));
        PartDefinition p_flail = p_left_arm.addOrReplaceChild("flail", CubeListBuilder.create()
                .texOffs(91, 35).addBox(-0.5F, -7F, -0.5F, 1F, 9F, 1F),
                PartPose.offsetAndRotation(1F, 10F, 0F, -0.5236F, 0F, 0F));
        PartDefinition p_flail_beads = p_flail.addOrReplaceChild("flail_beads", CubeListBuilder.create()
                .texOffs(121, 47).addBox(-1.6F, -0.2F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(0, 57).addBox(-0.5F, -0.2F, -0.3F, 1F, 6F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(5, 57).addBox(0.6F, -0.2F, -0.1F, 1F, 6F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0F, -7F, 0F, 2.618F, 0F, 0F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(68, 0).addBox(-2F, 0F, -2F, 4F, 12F, 4F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(79, 47).addBox(-2.5F, 10.4F, -2.55F, 5F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.05F)),
                PartPose.offset(-2.2F, 12F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(85, 0).addBox(-2F, 0F, -2F, 4F, 12F, 4F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(100, 47).addBox(-2.5F, 10.4F, -2.55F, 5F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.05F)),
                PartPose.offset(2.2F, 12F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
