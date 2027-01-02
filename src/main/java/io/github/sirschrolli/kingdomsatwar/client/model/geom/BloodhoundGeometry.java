package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Bluthunds (3.4.8): Leib mit tiefer Brust, Vorbrust, Widerrist und Kruppe (body), Hals mit Wamme (neck), Halsband mit Ring und Marke (collar, nur zahm), Kopf mit gewölbtem Schädel, Stirnfalten, langer Schnauze, Nase und hängenden Lefzen (head), Unterkiefer (jaw), lange Hängeohren (ear_l, ear_r), Säbelrute (tail, tail_tip), Beine mit Pfoten (<seite>_front_leg, <seite>_hind_leg). Drei Gestalten: schwarzloh, leberloh, rot.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class BloodhoundGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private BloodhoundGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -3.1F, -7F, 7F, 6F, 14F, new CubeDeformation(-0.25F, -0.1F, 0F))
                .texOffs(69, 0).addBox(-3F, 2.35F, -7F, 6F, 2F, 8F, new CubeDeformation(0F, -0.25F, 0.04F))
                .texOffs(39, 32).addBox(-3F, 2.55F, -7.4F, 6F, 3F, 4F, new CubeDeformation(-0.4F, -0.25F, 0F))
                .texOffs(73, 32).addBox(-3F, -3.6F, -7F, 6F, 1F, 5F, new CubeDeformation(-0.1F, 0F, 0.04F))
                .texOffs(65, 41).addBox(-3F, -3.5F, 3F, 6F, 1F, 4F, new CubeDeformation(0F, -0.1F, 0.04F)),
                PartPose.offset(0F, 14F, 0F));
        PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(98, 0).addBox(-2.5F, -2.5F, -4.5F, 5F, 5F, 5F, new CubeDeformation(-0.3F, 0F, 0F))
                .texOffs(0, 41).addBox(-2F, 1.8F, -4.4F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -1.5F, -6.5F, -0.4363F, 0F, 0F));
        PartDefinition p_collar = p_neck.addOrReplaceChild("collar", CubeListBuilder.create()
                .texOffs(60, 32).addBox(-2.5F, -3F, -2.6F, 5F, 6F, 1F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(61, 48).addBox(-0.5F, 2.7F, -3.2F, 1F, 1F, 1F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(31, 48).addBox(-1F, 3.05F, -3.45F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 21).addBox(-2.5F, -3.4F, -4.4F, 5F, 5F, 5F, new CubeDeformation(0F, -0.2F, -0.2F))
                .texOffs(13, 48).addBox(-1F, -3.95F, -1.4F, 2F, 1F, 2F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(48, 48).addBox(-2.5F, -2.5F, -4.85F, 5F, 1F, 1F, new CubeDeformation(-0.1F, -0.2F, -0.25F))
                .texOffs(96, 32).addBox(-3F, 0.1F, -4.2F, 6F, 2F, 4F, new CubeDeformation(-0.3F, -0.1F, -0.2F))
                .texOffs(38, 48).addBox(1.55F, -2F, -4.85F, 1F, 2F, 1F, new CubeDeformation(0F, -0.25F, -0.4F))
                .texOffs(43, 48).addBox(-2.55F, -2F, -4.85F, 1F, 2F, 1F, new CubeDeformation(0F, -0.25F, -0.4F))
                .texOffs(21, 21).addBox(-2F, -1.2F, -9.9F, 4F, 4F, 6F, new CubeDeformation(-0.25F, -0.3F, -0.3F))
                .texOffs(22, 48).addBox(-1.5F, -1.5F, -10.1F, 3F, 2F, 1F, new CubeDeformation(-0.2F, -0.35F, -0.2F))
                .texOffs(111, 21).addBox(1.15F, 0.95F, -9.6F, 1F, 3F, 5F, new CubeDeformation(-0.1F, -0.35F, -0.3F))
                .texOffs(0, 32).addBox(-2.15F, 0.95F, -9.6F, 1F, 3F, 5F, new CubeDeformation(-0.1F, -0.35F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.6F, -4F, 0.5236F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(17, 41).addBox(-1.5F, -0.1F, -5F, 3F, 1F, 5F, new CubeDeformation(-0.1F, -0.1F, 0F)),
                PartPose.offset(0F, 2.5F, -4.2F));
        PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create()
                .texOffs(76, 21).addBox(-0.5F, -0.4F, -1.5F, 1F, 6F, 3F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(47, 41).addBox(-0.7F, 4.6F, -1.5F, 1F, 3F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(2.6F, -1.4F, -1.4F, 0.0524F, 0F, -0.0698F));
        PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create()
                .texOffs(85, 21).addBox(-0.5F, -0.4F, -1.5F, 1F, 6F, 3F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(56, 41).addBox(-0.3F, 4.6F, -1.5F, 1F, 3F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(-2.6F, -1.4F, -1.4F, 0.0524F, 0F, 0.0698F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(94, 21).addBox(-1F, -1F, -0.25F, 2F, 2F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(0F, -2.6F, 6.8F, 0.8727F, 0F, 0F));
        PartDefinition p_tail_tip = p_tail.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(34, 41).addBox(-1F, -1F, -0.2F, 2F, 2F, 4F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 5.3F, -0.3491F, 0F, 0F));
        PartDefinition p_left_front_leg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(43, 0).addBox(-1.5F, -1.45F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.3F, -0.45F, -0.3F))
                .texOffs(86, 41).addBox(-1.5F, 6F, -1.9F, 3F, 1F, 3F, new CubeDeformation(-0.1F, 0F, 0F)),
                PartPose.offset(2F, 17F, -5F));
        PartDefinition p_left_hind_leg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(42, 21).addBox(-2F, -1.8F, -1.9F, 4F, 5F, 4F, new CubeDeformation(-0.4F, -0.3F, -0.3F))
                .texOffs(13, 32).addBox(-1.5F, 2.3F, -0.8F, 3F, 5F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.36F))
                .texOffs(99, 41).addBox(-1.5F, 7F, -1.4F, 3F, 1F, 3F, new CubeDeformation(-0.1F, 0F, 0F)),
                PartPose.offset(2F, 16F, 5F));
        PartDefinition p_right_front_leg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-1.5F, -1.45F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.3F, -0.45F, -0.3F))
                .texOffs(112, 41).addBox(-1.5F, 6F, -1.9F, 3F, 1F, 3F, new CubeDeformation(-0.1F, 0F, 0F)),
                PartPose.offset(-2F, 17F, -5F));
        PartDefinition p_right_hind_leg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(59, 21).addBox(-2F, -1.8F, -1.9F, 4F, 5F, 4F, new CubeDeformation(-0.4F, -0.3F, -0.3F))
                .texOffs(26, 32).addBox(-1.5F, 2.3F, -0.8F, 3F, 5F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.36F))
                .texOffs(0, 48).addBox(-1.5F, 7F, -1.4F, 3F, 1F, 3F, new CubeDeformation(-0.1F, 0F, 0F)),
                PartPose.offset(-2F, 16F, 5F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
