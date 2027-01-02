package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Trüffelschweins (3.4.7): schlanker Leib mit Widerrist, Kruppe und Borstenkamm (body), Kopf mit Stirnschopf (head), Rüssel mit Scheibe (snout), nach vorn gekippte Ohren (ear_l, ear_r), Ringelschwanz (tail), Geschirr mit Halsband, Glöckchen und Brustgurt (harness, nur zahm), Beine mit Klauen (<seite>_front_leg, <seite>_hind_leg). Drei Gestalten: rotbraun, schwarz, gefleckt.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class TrufflePigGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private TrufflePigGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5F, -4F, -7F, 9F, 8F, 14F, new CubeDeformation(-0.25F, 0F, 0F))
                .texOffs(47, 0).addBox(-3.5F, -4.9F, -6.6F, 7F, 1F, 13F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(0, 23).addBox(-4F, 3.9F, -5.6F, 8F, 1F, 11F, new CubeDeformation(-0.4F, 0F, 0F))
                .texOffs(66, 23).addBox(-4F, -3.5F, -9.4F, 8F, 7F, 3F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(89, 23).addBox(-4F, -4F, 6.6F, 8F, 8F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(99, 36).addBox(-1F, -5.3F, -9.5F, 2F, 1F, 7F, new CubeDeformation(-0.4F, -0.1F, -0.3F)),
                PartPose.offset(0F, 14.5F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(39, 23).addBox(-3.5F, -3.5F, -5.2F, 7F, 6F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(74, 36).addBox(-4F, -0.45F, -4F, 8F, 4F, 4F, new CubeDeformation(-0.4F, -0.45F, 0F))
                .texOffs(99, 47).addBox(-1F, -4.1F, -4.4F, 2F, 1F, 4F, new CubeDeformation(-0.2F, -0.1F, 0F))
                .texOffs(106, 56).addBox(2.6F, -1.6F, -4.3F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, 0F))
                .texOffs(111, 56).addBox(-3.6F, -1.6F, -4.3F, 1F, 1F, 1F, new CubeDeformation(-0.25F, 0F, 0F)),
                PartPose.offsetAndRotation(0F, -1.3F, -8.8F, 0.1745F, 0F, 0F));
        PartDefinition p_snout = p_head.addOrReplaceChild("snout", CubeListBuilder.create()
                .texOffs(21, 36).addBox(-2F, -1.9F, -4.85F, 4F, 4F, 5F, new CubeDeformation(-0.1F, -0.3F, -0.05F))
                .texOffs(82, 47).addBox(-2F, 1.6F, -4.2F, 4F, 1F, 4F, new CubeDeformation(-0.4F, -0.1F, 0F))
                .texOffs(112, 47).addBox(-2.5F, -1.9F, -5.6F, 5F, 4F, 1F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0.6F, -4.8F, 0.1047F, 0F, 0F));
        PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create()
                .texOffs(52, 56).addBox(-2F, -2.9F, -0.5F, 4F, 3F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.2F))
                .texOffs(83, 56).addBox(-1.5F, -4.35F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.4F, -0.45F, -0.2F)),
                PartPose.offsetAndRotation(2.3F, -3F, -2.2F, 0.8727F, 0F, 0.5236F));
        PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create()
                .texOffs(63, 56).addBox(-2F, -2.9F, -0.5F, 4F, 3F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.2F))
                .texOffs(92, 56).addBox(-1.5F, -4.35F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.4F, -0.45F, -0.2F)),
                PartPose.offsetAndRotation(-2.3F, -3F, -2.2F, 0.8727F, 0F, -0.5236F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(101, 56).addBox(-0.5F, -1.8F, 0F, 1F, 2F, 1F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(116, 56).addBox(-0.5F, -2.6F, 0.8F, 1F, 1F, 1F)
                .texOffs(121, 56).addBox(0.3F, -2.2F, 1.6F, 1F, 1F, 1F)
                .texOffs(0, 62).addBox(0.4F, -1.2F, 1.3F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -2.8F, 8.2F, -0.6109F, 0F, 0F));
        PartDefinition p_harness = p_body.addOrReplaceChild("harness", CubeListBuilder.create()
                .texOffs(0, 36).addBox(-4F, -4F, -9F, 8F, 8F, 2F, new CubeDeformation(0F, -0.2F, -0.4F))
                .texOffs(74, 56).addBox(-1F, 3.4F, -9.4F, 2F, 2F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(88, 0).addBox(-5F, -5.5F, -3.8F, 10F, 11F, 2F, new CubeDeformation(-0.45F, -0.4F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_left_front_leg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(52, 47).addBox(-2F, -2.4F, -1.5F, 4F, 4F, 3F, new CubeDeformation(-0.3F, -0.2F, 0F))
                .texOffs(0, 47).addBox(-1.5F, -0.3F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.15F))
                .texOffs(0, 56).addBox(-1.5F, 3.85F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.35F, -0.05F)),
                PartPose.offset(2.45F, 18.5F, -4.6F));
        PartDefinition p_left_hind_leg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(40, 36).addBox(-2F, -3F, -1.9F, 4F, 5F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.2F))
                .texOffs(13, 47).addBox(-1.5F, -0.3F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.15F))
                .texOffs(13, 56).addBox(-1.5F, 3.85F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.35F, -0.05F)),
                PartPose.offset(2.45F, 18.5F, 4.6F));
        PartDefinition p_right_front_leg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(67, 47).addBox(-2F, -2.4F, -1.5F, 4F, 4F, 3F, new CubeDeformation(-0.3F, -0.2F, 0F))
                .texOffs(26, 47).addBox(-1.5F, -0.3F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.15F))
                .texOffs(26, 56).addBox(-1.5F, 3.85F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.35F, -0.05F)),
                PartPose.offset(-2.45F, 18.5F, -4.6F));
        PartDefinition p_right_hind_leg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(57, 36).addBox(-2F, -3F, -1.9F, 4F, 5F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.2F))
                .texOffs(39, 47).addBox(-1.5F, -0.3F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.15F))
                .texOffs(39, 56).addBox(-1.5F, 3.85F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.35F, -0.05F)),
                PartPose.offset(-2.45F, 18.5F, 4.6F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
