package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Goblin-Händlers (3.3.2): kleiner Goblin mit Zipfelmütze (hood, hood_tip), langen Ohren, Hakennase, Wams und Gurt, einer Kiepe voller Waren (pack) und einer Laterne an der Hüfte (lantern).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class GoblinTraderGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private GoblinTraderGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-3F, -6.5F, -2.5F, 6F, 7F, 5F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(0, 14).addBox(-3.5F, -2.6F, -3F, 7F, 2F, 6F, new CubeDeformation(-0.2F, -0.4F, -0.4F))
                .texOffs(44, 30).addBox(1.2F, -3F, -3.3F, 2F, 3F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, 14F, 0F, 0.1396F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-3.5F, -6F, -3.5F, 7F, 6F, 6F)
                .texOffs(120, 23).addBox(-1F, -3.6F, -5.3F, 2F, 3F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(89, 30).addBox(-1F, -1.5F, -5.4F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(0F, -6.5F, -0.4F, -0.1396F, 0F, 0F));
        PartDefinition p_hood = p_head.addOrReplaceChild("hood", CubeListBuilder.create()
                .texOffs(77, 0).addBox(-4F, -2F, -3.9F, 8F, 3F, 7F, new CubeDeformation(-0.2F, -0.4F, -0.1F))
                .texOffs(27, 14).addBox(-3F, -3.4F, -2.3F, 6F, 2F, 5F, new CubeDeformation(-0.4F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -6F, 0F, -0.3142F, 0F, 0F));
        PartDefinition p_hood_tip = p_hood.addOrReplaceChild("hood_tip", CubeListBuilder.create()
                .texOffs(50, 14).addBox(-1.5F, -3.6F, -1.4F, 3F, 4F, 3F, new CubeDeformation(-0.1F, -0.2F, -0.2F))
                .texOffs(0, 30).addBox(-1F, -5.8F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, -3.2F, 1.6F, -0.8378F, 0F, 0F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(18, 30).addBox(-5F, -1.5F, -0.5F, 5F, 3F, 1F, new CubeDeformation(0F, -0.1F, -0.25F))
                .texOffs(51, 30).addBox(-7.75F, -1F, -0.5F, 8F, 2F, 1F, new CubeDeformation(-0.21F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-3.5F, -3.2F, -0.5F, 0F, -0.2443F, 0.1396F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(31, 30).addBox(0F, -1.5F, -0.5F, 5F, 3F, 1F, new CubeDeformation(0F, -0.1F, -0.25F))
                .texOffs(70, 30).addBox(-0.25F, -1F, -0.5F, 8F, 2F, 1F, new CubeDeformation(-0.21F, -0.3F, -0.3F))
                .texOffs(98, 30).addBox(1.9F, 1.1F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(3.5F, -3.2F, -0.5F, 0F, 0.2443F, -0.1396F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(63, 14).addBox(-1F, -0.8F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.1F)),
                PartPose.offsetAndRotation(-3.6F, -5.6F, 0F, -0.2094F, 0F, 0.1745F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(55, 23).addBox(-1F, -0.1F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.25F, -0.1F, -0.25F))
                .texOffs(94, 23).addBox(-1.5F, 3.6F, -1.6F, 3F, 2F, 3F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 4.2F, 0F, -0.4538F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(72, 14).addBox(-1F, -0.8F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.1F)),
                PartPose.offsetAndRotation(3.6F, -5.6F, 0F, -0.2094F, 0F, -0.1745F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(64, 23).addBox(-1F, -0.1F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.25F, -0.1F, -0.25F))
                .texOffs(107, 23).addBox(-1.5F, 3.6F, -1.6F, 3F, 2F, 3F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 4.2F, 0F, -0.4538F, 0F, 0F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(81, 14).addBox(-1F, -0.2F, -1F, 2F, 5F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(-1.5F, 0.4F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(90, 14).addBox(-1F, -0.3F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.15F, -0.3F, -0.15F))
                .texOffs(25, 23).addBox(-1.5F, 3.45F, -3.1F, 3F, 2F, 4F, new CubeDeformation(-0.3F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(0F, 4.4F, 0F, 0.3142F, 0F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(99, 14).addBox(-1F, -0.2F, -1F, 2F, 5F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(1.5F, 0.4F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(108, 14).addBox(-1F, -0.3F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.15F, -0.3F, -0.15F))
                .texOffs(40, 23).addBox(-1.5F, 3.45F, -3.1F, 3F, 2F, 4F, new CubeDeformation(-0.3F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(0F, 4.4F, 0F, 0.3142F, 0F, 0F));
        PartDefinition p_pack = p_body.addOrReplaceChild("pack", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -1.5F, -0.3F, 8F, 8F, 5F, new CubeDeformation(-0.4F, 0F, -0.3F))
                .texOffs(0, 23).addBox(-4F, -3F, 0.2F, 8F, 2F, 4F, new CubeDeformation(-0.1F, -0.2F, -0.2F))
                .texOffs(117, 14).addBox(3.4F, 1.3F, 1F, 1F, 4F, 3F, new CubeDeformation(-0.2F, -0.2F, 0F))
                .texOffs(73, 23).addBox(-3F, 6.8F, 0.2F, 6F, 1F, 4F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0F, -6F, 2.2F, -0.1047F, 0F, 0F));
        PartDefinition p_lantern = p_body.addOrReplaceChild("lantern", CubeListBuilder.create()
                .texOffs(103, 30).addBox(-0.5F, 0F, -1.2F, 1F, 1F, 1F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(9, 30).addBox(-1F, 0.7F, -1.7F, 2F, 3F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(3.4F, -1.8F, -0.6F, 0F, 0F, 0.1047F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
