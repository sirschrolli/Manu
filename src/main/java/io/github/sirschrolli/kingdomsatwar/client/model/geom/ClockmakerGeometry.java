package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Uhrmachers (3.3.6): Gehrock mit Schürze (body) und Taschenuhr (watch mit watch_hand), Kopf mit Zylinder und Lupe (head, loupe), Arme (<seite>_arm, <seite>_forearm), zwei Messingarme aus dem Rücken (mech_<seite>, mech_<seite>_fore, pincer_<seite>), Beine (<seite>_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class ClockmakerGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private ClockmakerGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(73, 0).addBox(-1.5F, -0.25F, -1.5F, 3F, 11F, 3F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(112, 18).addBox(-1.5F, 10F, -2.5F, 3F, 2F, 4F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(0, 29).addBox(-1F, 10.4F, -3.9F, 2F, 2F, 2F, new CubeDeformation(0F, -0.36F, -0.3F)),
                PartPose.offset(-1.8F, 12F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(86, 0).addBox(-1.5F, -0.25F, -1.5F, 3F, 11F, 3F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(127, 18).addBox(-1.5F, 10F, -2.5F, 3F, 2F, 4F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(9, 29).addBox(-1F, 10.4F, -3.9F, 2F, 2F, 2F, new CubeDeformation(0F, -0.36F, -0.3F)),
                PartPose.offset(1.8F, 12F, 0F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -12F, -2.5F, 8F, 12F, 5F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(44, 0).addBox(-4.5F, -1.25F, -2.5F, 9F, 9F, 5F, new CubeDeformation(-0.2F, -0.25F, -0.1F))
                .texOffs(37, 18).addBox(-3.5F, -13.2F, -3F, 7F, 3F, 6F, new CubeDeformation(0F, -0.4F, -0.4F))
                .texOffs(27, 0).addBox(-3.5F, -7.5F, -2.95F, 7F, 14F, 1F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition p_watch = p_body.addOrReplaceChild("watch", CubeListBuilder.create()
                .texOffs(142, 18).addBox(-2.5F, -2.5F, -0.5F, 5F, 5F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.2F))
                .texOffs(91, 29).addBox(-0.5F, -3.55F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.45F, -0.25F)),
                PartPose.offset(1.7F, -5.8F, -3.2F));
        PartDefinition p_watch_hand = p_watch.addOrReplaceChild("watch_hand", CubeListBuilder.create()
                .texOffs(96, 29).addBox(-0.5F, -1.75F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.4F)),
                PartPose.offset(0F, 0F, -0.45F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(99, 0).addBox(-3F, -6.8F, -3F, 6F, 7F, 6F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(63, 29).addBox(-1F, -4.3F, -3.95F, 2F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.05F))
                .texOffs(75, 29).addBox(-1.5F, -1.15F, -3.5F, 3F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.15F))
                .texOffs(124, 0).addBox(-3F, -12.2F, -3F, 6F, 6F, 6F, new CubeDeformation(0.04F, -0.2F, 0.04F))
                .texOffs(0, 18).addBox(-4.5F, -7.05F, -4.5F, 9F, 1F, 9F, new CubeDeformation(-0.1F, -0.15F, -0.1F)),
                PartPose.offset(0F, -12.6F, 0F));
        PartDefinition p_loupe = p_head.addOrReplaceChild("loupe", CubeListBuilder.create()
                .texOffs(18, 29).addBox(-1F, -1F, -1.85F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.15F))
                .texOffs(84, 29).addBox(-1F, -1F, -2.2F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.4F)),
                PartPose.offset(-1.4F, -4.4F, -3F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(213, 0).addBox(-1.5F, -1.3F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offset(-5.2F, -10.6F, 0F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(64, 18).addBox(-1.5F, -0.3F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(203, 18).addBox(-1.5F, 3.55F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.15F, -0.05F, -0.15F))
                .texOffs(155, 18).addBox(-1F, 4.2F, -1.5F, 2F, 3F, 3F, new CubeDeformation(0F, -0.2F, -0.4F))
                .texOffs(70, 29).addBox(-0.5F, 6F, -1.9F, 1F, 3F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offset(0F, 6.2F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(226, 0).addBox(-1.5F, -1.3F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offset(5.2F, -10.6F, 0F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(77, 18).addBox(-1.5F, -0.3F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(216, 18).addBox(-1.5F, 3.55F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.15F, -0.05F, -0.15F))
                .texOffs(166, 18).addBox(-1F, 4.2F, -1.5F, 2F, 3F, 3F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(0F, 6.2F, 0F));
        PartDefinition p_mech_right = p_body.addOrReplaceChild("mech_right", CubeListBuilder.create()
                .texOffs(149, 0).addBox(-1F, -9.8F, -1F, 2F, 10F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(177, 18).addBox(-1.5F, -1F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(90, 18).addBox(-0.5F, -11.6F, -2F, 1F, 4F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-2.6F, -9F, 2.4F, -0.2094F, 0F, -0.2793F));
        PartDefinition p_mech_right_fore = p_mech_right.addOrReplaceChild("mech_right_fore", CubeListBuilder.create()
                .texOffs(167, 0).addBox(-1F, -1F, -8.8F, 2F, 2F, 9F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, -9.6F, 0F, 0.2793F, 0F, 0.2793F));
        PartDefinition p_pincer_right = p_mech_right_fore.addOrReplaceChild("pincer_right", CubeListBuilder.create()
                .texOffs(229, 18).addBox(-1.5F, -1F, -1.65F, 3F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.35F))
                .texOffs(27, 29).addBox(-1.2F, -0.5F, -4F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.2F))
                .texOffs(36, 29).addBox(0.2F, -0.5F, -4F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.2F)),
                PartPose.offset(0F, 0F, -8.6F));
        PartDefinition p_mech_left = p_body.addOrReplaceChild("mech_left", CubeListBuilder.create()
                .texOffs(158, 0).addBox(-1F, -9.8F, -1F, 2F, 10F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(190, 18).addBox(-1.5F, -1F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(101, 18).addBox(-0.5F, -11.6F, -2F, 1F, 4F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(2.6F, -9F, 2.4F, -0.2094F, 0F, 0.2793F));
        PartDefinition p_mech_left_fore = p_mech_left.addOrReplaceChild("mech_left_fore", CubeListBuilder.create()
                .texOffs(190, 0).addBox(-1F, -1F, -8.8F, 2F, 2F, 9F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, -9.6F, 0F, 0.2793F, 0F, -0.2793F));
        PartDefinition p_pincer_left = p_mech_left_fore.addOrReplaceChild("pincer_left", CubeListBuilder.create()
                .texOffs(240, 18).addBox(-1.5F, -1F, -1.65F, 3F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.35F))
                .texOffs(45, 29).addBox(-1.2F, -0.5F, -4F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.2F))
                .texOffs(54, 29).addBox(0.2F, -0.5F, -4F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.2F)),
                PartPose.offset(0F, 0F, -8.6F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
