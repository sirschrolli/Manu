package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Geisterhunds (3.5.2): Leib mit tiefer Brust und Nebelkamm (body), Hals (neck), Kopf mit langer Schnauze, Unterkiefer und roten Ohren (head, jaw, ear_<l/r>), Rute mit Nebelspitze (tail, tail_tip), lange Läufe (<seite>_front_leg, <seite>_hind_leg, <seite>_hind_shin).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class GhostHoundGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private GhostHoundGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -3.6F, -7.4F, 6F, 7F, 7F, new CubeDeformation(-0.3F, -0.4F, -0.4F))
                .texOffs(72, 0).addBox(-2.5F, -3.1F, -1.6F, 5F, 4F, 6F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(95, 0).addBox(-2.5F, -3.6F, 3.3F, 5F, 5F, 5F, new CubeDeformation(0F, -0.2F, -0.3F))
                .texOffs(27, 0).addBox(-1F, -4.05F, -6.6F, 2F, 1F, 11F, new CubeDeformation(-0.3F, -0.05F, 0F)),
                PartPose.offset(0F, 12.5F, 0F));
        PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-2F, -5.4F, -2.2F, 4F, 6F, 4F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(98, 15).addBox(-1F, -6F, 1F, 2F, 6F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, -1.6F, -6.2F, 0.733F, 0F, 0F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(17, 15).addBox(-2F, -2.6F, -3.1F, 4F, 4F, 5F, new CubeDeformation(0F, -0.2F, -0.3F))
                .texOffs(36, 15).addBox(-1.5F, -2F, -8.5F, 3F, 3F, 6F, new CubeDeformation(-0.3F, -0.3F, -0.1F))
                .texOffs(7, 34).addBox(-1F, -1.95F, -8.9F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.2F)),
                PartPose.offsetAndRotation(0F, -5F, -0.4F, -0.733F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(0, 26).addBox(-1F, -0.1F, -5.9F, 2F, 1F, 6F, new CubeDeformation(0F, -0.1F, -0.3F)),
                PartPose.offset(0F, 0.7F, -2.6F));
        PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create()
                .texOffs(120, 26).addBox(-0.5F, -2F, -0.65F, 1F, 2F, 2F, new CubeDeformation(-0.1F, 0F, -0.25F)),
                PartPose.offsetAndRotation(1.3F, -2.2F, 0.9F, -1.0821F, 0F, 0.4538F));
        PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-0.5F, -2F, -0.65F, 1F, 2F, 2F, new CubeDeformation(-0.1F, 0F, -0.25F)),
                PartPose.offsetAndRotation(-1.3F, -2.2F, 0.9F, -1.0821F, 0F, -0.4538F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(81, 15).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 7F, new CubeDeformation(0F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, -2.2F, 7.8F, 0.4887F, 0F, 0F));
        PartDefinition p_tail_tip = p_tail.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(17, 26).addBox(-1F, -1F, -0.2F, 2F, 2F, 5F, new CubeDeformation(-0.1F, -0.1F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 6F, -0.2094F, 0F, 0F));
        PartDefinition p_left_front_leg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-1F, -0.8F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.1F, -0.16F, -0.1F))
                .texOffs(32, 26).addBox(-1.5F, 5.3F, -0.6F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(76, 26).addBox(-1F, 8F, -1.85F, 2F, 1F, 3F, new CubeDeformation(0F, 0F, -0.35F)),
                PartPose.offset(1.6F, 15F, -5F));
        PartDefinition p_left_hind_leg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(55, 15).addBox(-1.5F, -1.4F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.3F, -0.4F, 0F)),
                PartPose.offset(1.6F, 13.4F, 5.4F));
        PartDefinition p_left_hind_shin = p_left_hind_leg.addOrReplaceChild("left_hind_shin", CubeListBuilder.create()
                .texOffs(107, 15).addBox(-1F, -0.1F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(43, 26).addBox(-1.5F, 2.7F, -0.45F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.3F, -0.05F))
                .texOffs(87, 26).addBox(-1F, 5.4F, -1.95F, 2F, 1F, 3F, new CubeDeformation(0F, 0F, -0.35F)),
                PartPose.offset(0F, 3.8F, 0.9F));
        PartDefinition p_right_front_leg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(63, 0).addBox(-1F, -0.8F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.1F, -0.16F, -0.1F))
                .texOffs(54, 26).addBox(-1.5F, 5.3F, -0.6F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(98, 26).addBox(-1F, 8F, -1.85F, 2F, 1F, 3F, new CubeDeformation(0F, 0F, -0.35F)),
                PartPose.offset(-1.6F, 15F, -5F));
        PartDefinition p_right_hind_leg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(68, 15).addBox(-1.5F, -1.4F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.3F, -0.4F, 0F)),
                PartPose.offset(-1.6F, 13.4F, 5.4F));
        PartDefinition p_right_hind_shin = p_right_hind_leg.addOrReplaceChild("right_hind_shin", CubeListBuilder.create()
                .texOffs(116, 15).addBox(-1F, -0.1F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(65, 26).addBox(-1.5F, 2.7F, -0.45F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.3F, -0.05F))
                .texOffs(109, 26).addBox(-1F, 5.4F, -1.95F, 2F, 1F, 3F, new CubeDeformation(0F, 0F, -0.35F)),
                PartPose.offset(0F, 3.8F, 0.9F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
