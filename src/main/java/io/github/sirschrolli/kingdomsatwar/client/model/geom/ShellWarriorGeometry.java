package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Muschelkriegers (3.2.11): Fischmensch mit Muschelpanzer und Schulterstücken, Fischkopf mit Kamm (crest) und Kiemenflossen, Korallendreizack (trident) rechts, Muschelschild (shield) links.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class ShellWarriorGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private ShellWarriorGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(71, 39).addBox(-3.5F, -2F, -2F, 7F, 3F, 4F)
                .texOffs(44, 39).addBox(-4F, -0.6F, -2.5F, 8F, 2F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(77, 49).addBox(-3.5F, 1F, -2.8F, 7F, 4F, 1F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(28, 0).addBox(-4F, -10F, -2.5F, 8F, 10F, 5F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(17, 27).addBox(-4.5F, -9.9F, -3.6F, 9F, 8F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(0F, -2F, 0F, 0.1047F, 0F, 0F));
        PartDefinition p_right_pauldron = p_chest.addOrReplaceChild("right_pauldron", CubeListBuilder.create()
                .texOffs(66, 27).addBox(-2.5F, -1.5F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.3F, -0.3F, 0F)),
                PartPose.offsetAndRotation(-4.8F, -10.2F, 0F, 0F, 0F, -0.3142F));
        PartDefinition p_left_pauldron = p_chest.addOrReplaceChild("left_pauldron", CubeListBuilder.create()
                .texOffs(89, 27).addBox(-2.5F, -1.5F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.3F, -0.3F, 0F)),
                PartPose.offsetAndRotation(4.8F, -10.2F, 0F, 0F, 0F, 0.3142F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(89, 0).addBox(-3F, -6F, -4F, 6F, 6F, 7F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(94, 49).addBox(-3F, -1.6F, -4.8F, 6F, 2F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.4F)),
                PartPose.offset(0F, -10F, -0.4F));
        PartDefinition p_crest = p_head.addOrReplaceChild("crest", CubeListBuilder.create()
                .texOffs(0, 27).addBox(-0.5F, -3.8F, -0.1F, 1F, 4F, 7F, new CubeDeformation(-0.1F, -0.2F, -0.1F)),
                PartPose.offsetAndRotation(0F, -6F, -2F, -0.1396F, 0F, 0F));
        PartDefinition p_right_gill = p_head.addOrReplaceChild("right_gill", CubeListBuilder.create()
                .texOffs(13, 39).addBox(-0.5F, -2.5F, -0.2F, 1F, 5F, 4F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-3F, -3F, 0.6F, 0F, 0.4887F, 0F));
        PartDefinition p_left_gill = p_head.addOrReplaceChild("left_gill", CubeListBuilder.create()
                .texOffs(24, 39).addBox(-0.5F, -2.5F, -0.2F, 1F, 5F, 4F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(3F, -3F, 0.6F, 0F, -0.4887F, 0F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(40, 27).addBox(-1.5F, -1F, -1.5F, 3F, 7F, 3F),
                PartPose.offsetAndRotation(-5.4F, -8.6F, 0F, -0.3491F, 0F, 0.1047F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(112, 27).addBox(-1.5F, -0.2F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(33, 49).addBox(-1.5F, 5F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.1F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, -0.5236F, 0F, 0F));
        PartDefinition p_trident = p_right_forearm.addOrReplaceChild("trident", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -17F, -0.5F, 1F, 25F, 1F)
                .texOffs(111, 49).addBox(-2.5F, -18.2F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.06F, -0.4F, -0.3F))
                .texOffs(35, 39).addBox(-1F, -23.3F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.4F))
                .texOffs(59, 49).addBox(-2.85F, -21.5F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.45F, -0.1F, -0.45F))
                .texOffs(68, 49).addBox(0.85F, -21.5F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.45F, -0.1F, -0.45F)),
                PartPose.offsetAndRotation(0F, 6.4F, -0.2F, 0.7679F, 0F, -0.1047F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(53, 27).addBox(-1.5F, -1F, -1.5F, 3F, 7F, 3F),
                PartPose.offsetAndRotation(5.4F, -8.6F, 0F, -0.5934F, 0F, -0.1396F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(0, 39).addBox(-1.5F, -0.2F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(46, 49).addBox(-1.5F, 5F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.1F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, -0.8727F, 0F, 0F));
        PartDefinition p_shield = p_left_forearm.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(5, 0).addBox(-0.6F, -5.5F, -5F, 1F, 11F, 10F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offsetAndRotation(1.6F, 3.4F, -0.6F, 1.4661F, 0F, 0F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(55, 0).addBox(-2F, 0F, -2F, 4F, 10F, 4F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(19, 49).addBox(-0.5F, 2F, 1.4F, 1F, 5F, 2F, new CubeDeformation(-0.2F, 0F, 0F))
                .texOffs(94, 39).addBox(-2F, 9.4F, -3.5F, 4F, 2F, 5F, new CubeDeformation(0F, -0.4F, -0.1F)),
                PartPose.offset(-2F, 1F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(72, 0).addBox(-2F, 0F, -2F, 4F, 10F, 4F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(26, 49).addBox(-0.5F, 2F, 1.4F, 1F, 5F, 2F, new CubeDeformation(-0.2F, 0F, 0F))
                .texOffs(0, 49).addBox(-2F, 9.4F, -3.5F, 4F, 2F, 5F, new CubeDeformation(0F, -0.4F, -0.1F)),
                PartPose.offset(2F, 1F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
