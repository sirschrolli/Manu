package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Brieftaube (3.4.9): rundlicher Leib mit Rücken, Bauch, Brust und Bürzel (body), kleiner Kopf mit Schnabel, Wachshaut und Augen (head) auf dem Kropf (crop), lange spitze Flügel (wing_l → wing_l_tip, wing_r → wing_r_tip), gerader Schwanz (tail), Beine (left_leg, right_leg) mit Fußring (ring, nur zahm), Briefröhrchen (capsule) und Beutelchen (pouch). Drei Gestalten: blaugrau, weiss, braun.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class CarrierPigeonGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 48;

    private CarrierPigeonGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2F, -2F, -2.9F, 4F, 4F, 6F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(21, 0).addBox(-2F, -2.7F, -2.3F, 4F, 1F, 5F, new CubeDeformation(-0.3F, -0.25F, -0.1F))
                .texOffs(40, 0).addBox(-2F, 1.7F, -2.6F, 4F, 1F, 5F, new CubeDeformation(-0.3F, -0.25F, -0.4F))
                .texOffs(15, 24).addBox(-2F, -1.8F, -3.75F, 4F, 4F, 1F, new CubeDeformation(-0.15F, -0.3F, 0F))
                .texOffs(26, 24).addBox(-1.5F, -1.9F, 2.55F, 3F, 3F, 2F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(0F, 18.95F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 11).addBox(-1.5F, -3.775F, -2.8F, 3F, 3F, 3F, new CubeDeformation(-0.4F, -0.425F, -0.35F))
                .texOffs(27, 30).addBox(-0.5F, -2.56F, -3.85F, 1F, 1F, 2F, new CubeDeformation(-0.23F, -0.26F, -0.4F))
                .texOffs(34, 30).addBox(-0.5F, -2.97F, -3F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.29F, -0.25F))
                .texOffs(39, 30).addBox(0.6F, -3.125F, -1.925F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.175F, -0.175F))
                .texOffs(44, 30).addBox(-1.6F, -3.125F, -1.925F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.175F, -0.175F)),
                PartPose.offset(0F, -1.7F, -2.9F));
        PartDefinition p_crop = p_head.addOrReplaceChild("crop", CubeListBuilder.create()
                .texOffs(13, 11).addBox(-1.5F, -1.55F, -1.45F, 3F, 3F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.45F)),
                PartPose.offset(0F, -0.3F, -0.6F));
        PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create()
                .texOffs(21, 18).addBox(-0.4F, -0.5F, -0.6F, 5F, 1F, 4F, new CubeDeformation(-0.4F, -0.2F, -0.2F)),
                PartPose.offset(2F, -1.8F, -1.9F));
        PartDefinition p_wing_l_tip = p_wing_l.addOrReplaceChild("wing_l_tip", CubeListBuilder.create()
                .texOffs(26, 11).addBox(-0.3F, -0.5F, -0.7F, 6F, 1F, 4F, new CubeDeformation(-0.3F, -0.25F, -0.4F)),
                PartPose.offset(4.2F, 0F, 0F));
        PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create()
                .texOffs(40, 18).addBox(-4.6F, -0.5F, -0.6F, 5F, 1F, 4F, new CubeDeformation(-0.4F, -0.2F, -0.2F)),
                PartPose.offset(-2F, -1.8F, -1.9F));
        PartDefinition p_wing_r_tip = p_wing_r.addOrReplaceChild("wing_r_tip", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-5.7F, -0.5F, -0.7F, 6F, 1F, 4F, new CubeDeformation(-0.3F, -0.25F, -0.4F)),
                PartPose.offset(-4.2F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-1.5F, -0.5F, -0.6F, 3F, 1F, 4F, new CubeDeformation(-0.1F, -0.2F, -0.1F)),
                PartPose.offset(0F, -1F, 3.9F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(55, 24).addBox(-0.5F, -0.2F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(0, 30).addBox(-1F, 2.225F, -1.8F, 2F, 1F, 2F, new CubeDeformation(-0.25F, -0.375F, -0.25F))
                .texOffs(49, 30).addBox(-0.5F, 2.225F, -0.175F, 1F, 1F, 1F, new CubeDeformation(-0.35F, -0.375F, -0.125F)),
                PartPose.offset(0.85F, 21.15F, 0.3F));
        PartDefinition p_ring = p_left_leg.addOrReplaceChild("ring", CubeListBuilder.create()
                .texOffs(54, 30).addBox(-0.5F, -0.275F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.275F, -0.05F)),
                PartPose.offset(0F, 1.75F, 0F));
        PartDefinition p_capsule = p_left_leg.addOrReplaceChild("capsule", CubeListBuilder.create()
                .texOffs(37, 24).addBox(-0.45F, -0.6F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.1F, -0.45F)),
                PartPose.offset(0.3F, 0.85F, 0F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(60, 24).addBox(-0.5F, -0.2F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(9, 30).addBox(-1F, 2.225F, -1.8F, 2F, 1F, 2F, new CubeDeformation(-0.25F, -0.375F, -0.25F))
                .texOffs(59, 30).addBox(-0.5F, 2.225F, -0.175F, 1F, 1F, 1F, new CubeDeformation(-0.35F, -0.375F, -0.125F)),
                PartPose.offset(-0.85F, 21.15F, 0.3F));
        PartDefinition p_pouch = p_right_leg.addOrReplaceChild("pouch", CubeListBuilder.create()
                .texOffs(46, 24).addBox(-1.85F, -0.45F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.1F, -0.15F))
                .texOffs(18, 30).addBox(-1.85F, -1.05F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.4F)),
                PartPose.offset(-0.3F, 0.8F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
