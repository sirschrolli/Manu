package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Streitwagens (2.0): Wagen (car) mit Brustwehr, Köcher, Wurfspießen und Fahne (flag1 → flag3), Räder mit Sensen (wheel_l, wheel_r), Deichsel (pole) mit Joch, Zügel (rein_…) und zwei Rosse (a links, b rechts): <p>_body → _neck → _head → _jaw, _tail → _tail2, Beine <p>_fl/_fr/_hl/_hr → _shin → _hoof.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class WarChariotGeometry {
    public static final int TEXTURE_WIDTH = 512;
    public static final int TEXTURE_HEIGHT = 256;

    private WarChariotGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_car = root.addOrReplaceChild("car", CubeListBuilder.create()
                .texOffs(46, 153).addBox(-15F, -1F, -1F, 30F, 2F, 2F, new CubeDeformation(-0.4F, 0F, 0F))
                .texOffs(302, 0).addBox(-11.5F, -3.8F, -9.5F, 23F, 2F, 21F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(162, 35).addBox(-12.2F, -2.5F, -8.5F, 3F, 2F, 19F, new CubeDeformation(-0.4F, -0.1F, 0F))
                .texOffs(207, 35).addBox(9.2F, -2.5F, -8.5F, 3F, 2F, 19F, new CubeDeformation(-0.4F, -0.1F, 0F))
                .texOffs(0, 159).addBox(-12F, -3.8F, 10.8F, 24F, 2F, 1F, new CubeDeformation(-0.3F, 0F, 0F))
                .texOffs(238, 59).addBox(-7F, -19.4F, -11.65F, 14F, 16F, 2F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(214, 146).addBox(-7.5F, -20.8F, -12.15F, 15F, 2F, 3F, new CubeDeformation(-0.1F, -0.2F, -0.25F))
                .texOffs(251, 146).addBox(-7.5F, -9.35F, -12.3F, 15F, 2F, 3F, new CubeDeformation(-0.2F, -0.35F, -0.4F))
                .texOffs(288, 146).addBox(-7.5F, -5.25F, -12.3F, 15F, 2F, 3F, new CubeDeformation(-0.2F, -0.35F, -0.4F))
                .texOffs(242, 97).addBox(-5F, -18.4F, -12.25F, 10F, 9F, 1F, new CubeDeformation(-0.4F, 0F, -0.05F))
                .texOffs(221, 159).addBox(-5F, -18.95F, -12.05F, 10F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F))
                .texOffs(244, 159).addBox(-5F, -9.85F, -12.05F, 10F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F))
                .texOffs(451, 146).addBox(-2F, -15.9F, -13F, 4F, 4F, 1F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(252, 35).addBox(11.1F, -17.2F, -6.5F, 2F, 14F, 7F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(0, 110).addBox(10.6F, -18.35F, -6.5F, 3F, 2F, 7F, new CubeDeformation(-0.4F, -0.25F, -0.2F))
                .texOffs(457, 59).addBox(11.1F, -14F, -0.2F, 2F, 11F, 6F, new CubeDeformation(-0.26F, -0.36F, -0.2F))
                .texOffs(210, 120).addBox(10.6F, -14.95F, -0.2F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(251, 80).addBox(11.1F, -10.2F, 5.1F, 2F, 7F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(229, 120).addBox(10.6F, -11.35F, 5.1F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.2F))
                .texOffs(376, 35).addBox(11.1F, -8.75F, -6.7F, 2F, 2F, 18F, new CubeDeformation(0F, -0.35F, -0.3F))
                .texOffs(102, 97).addBox(12.55F, -15.7F, -5.5F, 1F, 7F, 5F, new CubeDeformation(-0.15F, -0.3F, -0.3F))
                .texOffs(347, 153).addBox(12.65F, -13.2F, -4F, 1F, 2F, 2F, new CubeDeformation(-0.01F, -0.2F, -0.2F))
                .texOffs(271, 35).addBox(-13.1F, -17.2F, -6.5F, 2F, 14F, 7F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(21, 110).addBox(-13.6F, -18.35F, -6.5F, 3F, 2F, 7F, new CubeDeformation(-0.4F, -0.25F, -0.2F))
                .texOffs(474, 59).addBox(-13.1F, -14F, -0.2F, 2F, 11F, 6F, new CubeDeformation(-0.26F, -0.36F, -0.2F))
                .texOffs(248, 120).addBox(-13.6F, -14.95F, -0.2F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(268, 80).addBox(-13.1F, -10.2F, 5.1F, 2F, 7F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(267, 120).addBox(-13.6F, -11.35F, 5.1F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.2F))
                .texOffs(417, 35).addBox(-13.1F, -8.75F, -6.7F, 2F, 2F, 18F, new CubeDeformation(0F, -0.35F, -0.3F))
                .texOffs(115, 97).addBox(-13.55F, -15.7F, -5.5F, 1F, 7F, 5F, new CubeDeformation(-0.15F, -0.3F, -0.3F))
                .texOffs(354, 153).addBox(-13.65F, -13.2F, -4F, 1F, 2F, 2F, new CubeDeformation(-0.01F, -0.2F, -0.2F))
                .texOffs(0, 0).addBox(-12.3F, -36F, 9F, 1F, 33F, 1F)
                .texOffs(462, 146).addBox(-12.8F, -38.6F, 8.5F, 2F, 3F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offset(0F, 12.2F, 17F));
        PartDefinition p_wing_l = p_car.addOrReplaceChild("wing_l", CubeListBuilder.create()
                .texOffs(325, 59).addBox(-0.2F, -19F, -0.7F, 7F, 16F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.3F))
                .texOffs(325, 146).addBox(-0.2F, -20F, -1.2F, 7F, 2F, 3F, new CubeDeformation(0F, -0.2F, -0.3F))
                .texOffs(346, 146).addBox(-0.2F, -9.35F, -1.25F, 7F, 2F, 3F, new CubeDeformation(-0.1F, -0.35F, -0.45F))
                .texOffs(84, 110).addBox(0.8F, -17.9F, -1.1F, 5F, 8F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(7F, 0F, -11F, 0F, -0.8378F, 0F));
        PartDefinition p_wing_r = p_car.addOrReplaceChild("wing_r", CubeListBuilder.create()
                .texOffs(344, 59).addBox(-6.8F, -19F, -0.7F, 7F, 16F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.3F))
                .texOffs(367, 146).addBox(-6.8F, -20F, -1.2F, 7F, 2F, 3F, new CubeDeformation(0F, -0.2F, -0.3F))
                .texOffs(388, 146).addBox(-6.8F, -9.35F, -1.25F, 7F, 2F, 3F, new CubeDeformation(-0.1F, -0.35F, -0.45F))
                .texOffs(97, 110).addBox(-5.8F, -17.9F, -1.1F, 5F, 8F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(-7F, 0F, -11F, 0F, 0.8378F, 0F));
        PartDefinition p_quiver = p_car.addOrReplaceChild("quiver", CubeListBuilder.create()
                .texOffs(132, 80).addBox(-2F, -10.75F, -2F, 4F, 11F, 4F, new CubeDeformation(-0.3F, -0.25F, -0.3F))
                .texOffs(218, 138).addBox(-2F, -11.3F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(189, 146).addBox(-1.4F, -14.8F, -1.3F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(361, 153).addBox(-1.9F, -15.9F, -1.3F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F))
                .texOffs(194, 146).addBox(0F, -15.5F, -1.4F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(368, 153).addBox(-0.5F, -16.6F, -1.4F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F))
                .texOffs(199, 146).addBox(-0.7F, -16.2F, -0.2F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(375, 153).addBox(-1.2F, -17.3F, -0.2F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F))
                .texOffs(204, 146).addBox(0.4F, -14.8F, 0.2F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(382, 153).addBox(-0.1F, -15.9F, 0.2F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F))
                .texOffs(209, 146).addBox(-1.5F, -15.5F, 0.4F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(389, 153).addBox(-2F, -16.6F, 0.4F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-9.6F, -4F, -6F, -0.1571F, 0F, 0.0873F));
        PartDefinition p_javelins = p_car.addOrReplaceChild("javelins", CubeListBuilder.create()
                .texOffs(227, 97).addBox(-1.5F, -7F, -2F, 3F, 7F, 4F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(39, 59).addBox(-1.2F, -24F, -1.4F, 1F, 19F, 1F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(480, 153).addBox(-1.2F, -26.7F, -1.4F, 1F, 3F, 1F, new CubeDeformation(0F, -0.1F, -0.25F))
                .texOffs(44, 59).addBox(0.1F, -24.9F, -0.7F, 1F, 19F, 1F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(485, 153).addBox(0.1F, -27.6F, -0.7F, 1F, 3F, 1F, new CubeDeformation(0F, -0.1F, -0.25F))
                .texOffs(49, 59).addBox(-0.9F, -25.8F, 0.4F, 1F, 19F, 1F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(490, 153).addBox(-0.9F, -28.5F, 0.4F, 1F, 3F, 1F, new CubeDeformation(0F, -0.1F, -0.25F)),
                PartPose.offsetAndRotation(9.6F, -4F, -5F, -0.2094F, 0F, -0.0698F));
        PartDefinition p_flag1 = p_car.addOrReplaceChild("flag1", CubeListBuilder.create()
                .texOffs(149, 80).addBox(-0.5F, 0F, -0.3F, 1F, 9F, 5F, new CubeDeformation(-0.25F, 0F, -0.3F)),
                PartPose.offset(-11.8F, -35.4F, 10.2F));
        PartDefinition p_flag2 = p_flag1.addOrReplaceChild("flag2", CubeListBuilder.create()
                .texOffs(162, 80).addBox(-0.5F, -0.4F, -0.3F, 1F, 9F, 5F, new CubeDeformation(-0.26F, -0.4F, -0.3F)),
                PartPose.offset(0F, 0.3F, 4.3F));
        PartDefinition p_flag3 = p_flag2.addOrReplaceChild("flag3", CubeListBuilder.create()
                .texOffs(128, 97).addBox(-0.5F, -0.1F, -0.4F, 1F, 7F, 5F, new CubeDeformation(-0.27F, -0.1F, -0.4F)),
                PartPose.offset(0F, 0.4F, 4.3F));
        PartDefinition p_pole = root.addOrReplaceChild("pole", CubeListBuilder.create()
                .texOffs(5, 0).addBox(-1F, -1F, -27F, 2F, 2F, 28F)
                .texOffs(0, 146).addBox(-1.5F, -1.5F, -27F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.2F, -0.4F))
                .texOffs(160, 153).addBox(-9F, -1F, -2.8F, 18F, 2F, 2F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0F, 9.4F, 8F, 0.1222F, 0F, 0F));
        PartDefinition p_yoke = p_pole.addOrReplaceChild("yoke", CubeListBuilder.create()
                .texOffs(111, 153).addBox(-11F, -1F, -1F, 22F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.1F))
                .texOffs(13, 146).addBox(10F, -1.5F, -1.5F, 2F, 3F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.3F))
                .texOffs(24, 146).addBox(-12F, -1.5F, -1.5F, 2F, 3F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, -1.2F, -25.4F, -0.1222F, 0F, 0F));
        PartDefinition p_strap_la = root.addOrReplaceChild("strap_la", CubeListBuilder.create()
                .texOffs(188, 0).addBox(-0.5F, -0.5F, -0.4985F, 1F, 1F, 27F, new CubeDeformation(-0.3F, -0.25F, -0.4985F)),
                PartPose.offsetAndRotation(3.4F, 1.4F, -16.6F, 0.4283F, -0.0677F, 0F));
        PartDefinition p_strap_lb = root.addOrReplaceChild("strap_lb", CubeListBuilder.create()
                .texOffs(245, 0).addBox(-0.5F, -0.5F, -0.4248F, 1F, 1F, 27F, new CubeDeformation(-0.3F, -0.25F, -0.4248F)),
                PartPose.offsetAndRotation(10.4F, 1.4F, -16.6F, 0.4257F, -0.1348F, 0F));
        PartDefinition p_strap_ra = root.addOrReplaceChild("strap_ra", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-0.5F, -0.5F, -0.1609F, 1F, 1F, 29F, new CubeDeformation(-0.3F, -0.25F, -0.1609F)),
                PartPose.offsetAndRotation(-10.4F, 1.4F, -16.6F, 0.3861F, 0.4771F, 0F));
        PartDefinition p_strap_rb = root.addOrReplaceChild("strap_rb", CubeListBuilder.create()
                .texOffs(127, 0).addBox(-0.5F, -0.5F, -0.4825F, 1F, 1F, 29F, new CubeDeformation(-0.3F, -0.25F, -0.4825F)),
                PartPose.offsetAndRotation(-3.4F, 1.4F, -16.6F, 0.3955F, 0.4221F, 0F));
        PartDefinition p_wheel_l = root.addOrReplaceChild("wheel_l", CubeListBuilder.create()
                .texOffs(307, 97).addBox(-2F, -2.5F, -2.5F, 4F, 5F, 5F, new CubeDeformation(0F, -0.3F, -0.3F))
                .texOffs(35, 146).addBox(1.7F, -1.5F, -1.5F, 2F, 3F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.2F)),
                PartPose.offset(15F, 12.2F, 17F));
        PartDefinition p_wheel_l_r0 = p_wheel_l.addOrReplaceChild("wheel_l_r0", CubeListBuilder.create()
                .texOffs(286, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(214, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_l_r1 = p_wheel_l.addOrReplaceChild("wheel_l_r1", CubeListBuilder.create()
                .texOffs(305, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(235, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.5236F, 0F, 0F));
        PartDefinition p_wheel_l_r2 = p_wheel_l.addOrReplaceChild("wheel_l_r2", CubeListBuilder.create()
                .texOffs(324, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(256, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.0472F, 0F, 0F));
        PartDefinition p_wheel_l_r3 = p_wheel_l.addOrReplaceChild("wheel_l_r3", CubeListBuilder.create()
                .texOffs(343, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(277, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_wheel_l_r4 = p_wheel_l.addOrReplaceChild("wheel_l_r4", CubeListBuilder.create()
                .texOffs(362, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(298, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.0944F, 0F, 0F));
        PartDefinition p_wheel_l_r5 = p_wheel_l.addOrReplaceChild("wheel_l_r5", CubeListBuilder.create()
                .texOffs(381, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(319, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.618F, 0F, 0F));
        PartDefinition p_wheel_l_r6 = p_wheel_l.addOrReplaceChild("wheel_l_r6", CubeListBuilder.create()
                .texOffs(400, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(340, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.1416F, 0F, 0F));
        PartDefinition p_wheel_l_r7 = p_wheel_l.addOrReplaceChild("wheel_l_r7", CubeListBuilder.create()
                .texOffs(419, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(361, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.6652F, 0F, 0F));
        PartDefinition p_wheel_l_r8 = p_wheel_l.addOrReplaceChild("wheel_l_r8", CubeListBuilder.create()
                .texOffs(438, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(382, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.1888F, 0F, 0F));
        PartDefinition p_wheel_l_r9 = p_wheel_l.addOrReplaceChild("wheel_l_r9", CubeListBuilder.create()
                .texOffs(457, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(403, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_wheel_l_r10 = p_wheel_l.addOrReplaceChild("wheel_l_r10", CubeListBuilder.create()
                .texOffs(476, 120).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(424, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 5.236F, 0F, 0F));
        PartDefinition p_wheel_l_r11 = p_wheel_l.addOrReplaceChild("wheel_l_r11", CubeListBuilder.create()
                .texOffs(0, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(445, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 5.7596F, 0F, 0F));
        PartDefinition p_wheel_l_s0 = p_wheel_l.addOrReplaceChild("wheel_l_s0", CubeListBuilder.create()
                .texOffs(90, 35).addBox(-1F, -10F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_l_s1 = p_wheel_l.addOrReplaceChild("wheel_l_s1", CubeListBuilder.create()
                .texOffs(99, 35).addBox(-1F, -10F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.7854F, 0F, 0F));
        PartDefinition p_wheel_l_s2 = p_wheel_l.addOrReplaceChild("wheel_l_s2", CubeListBuilder.create()
                .texOffs(108, 35).addBox(-1F, -10F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_wheel_l_s3 = p_wheel_l.addOrReplaceChild("wheel_l_s3", CubeListBuilder.create()
                .texOffs(117, 35).addBox(-1F, -10F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.3562F, 0F, 0F));
        PartDefinition p_wheel_l_h = p_wheel_l.addOrReplaceChild("wheel_l_h", CubeListBuilder.create()
                .texOffs(326, 97).addBox(-2F, -2.5F, -2.5F, 4F, 5F, 5F, new CubeDeformation(-0.1F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.7854F, 0F, 0F));
        PartDefinition p_wheel_l_k0 = p_wheel_l.addOrReplaceChild("wheel_l_k0", CubeListBuilder.create()
                .texOffs(251, 153).addBox(-0.2F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0F, 0F, 0.3491F, 0F, 0F));
        PartDefinition p_wheel_l_k0_0 = p_wheel_l_k0.addOrReplaceChild("wheel_l_k0_0", CubeListBuilder.create()
                .texOffs(97, 159).addBox(-0.3F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.28F)),
                PartPose.offsetAndRotation(4.4F, 0F, 0F, 0F, 0F, -0.1396F));
        PartDefinition p_wheel_l_k0_1 = p_wheel_l_k0_0.addOrReplaceChild("wheel_l_k0_1", CubeListBuilder.create()
                .texOffs(108, 159).addBox(-0.4F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(3.3F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k0_2 = p_wheel_l_k0_1.addOrReplaceChild("wheel_l_k0_2", CubeListBuilder.create()
                .texOffs(185, 159).addBox(-0.05F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.28F)),
                PartPose.offsetAndRotation(3.1F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k0_3 = p_wheel_l_k0_2.addOrReplaceChild("wheel_l_k0_3", CubeListBuilder.create()
                .texOffs(267, 159).addBox(-0.3F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.28F)),
                PartPose.offsetAndRotation(2.8F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k1 = p_wheel_l.addOrReplaceChild("wheel_l_k1", CubeListBuilder.create()
                .texOffs(266, 153).addBox(-0.2F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0F, 0F, 3.4907F, 0F, 0F));
        PartDefinition p_wheel_l_k1_0 = p_wheel_l_k1.addOrReplaceChild("wheel_l_k1_0", CubeListBuilder.create()
                .texOffs(119, 159).addBox(-0.3F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.28F)),
                PartPose.offsetAndRotation(4.4F, 0F, 0F, 0F, 0F, -0.1396F));
        PartDefinition p_wheel_l_k1_1 = p_wheel_l_k1_0.addOrReplaceChild("wheel_l_k1_1", CubeListBuilder.create()
                .texOffs(130, 159).addBox(-0.4F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(3.3F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k1_2 = p_wheel_l_k1_1.addOrReplaceChild("wheel_l_k1_2", CubeListBuilder.create()
                .texOffs(194, 159).addBox(-0.05F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.28F)),
                PartPose.offsetAndRotation(3.1F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k1_3 = p_wheel_l_k1_2.addOrReplaceChild("wheel_l_k1_3", CubeListBuilder.create()
                .texOffs(276, 159).addBox(-0.3F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.28F)),
                PartPose.offsetAndRotation(2.8F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_r = root.addOrReplaceChild("wheel_r", CubeListBuilder.create()
                .texOffs(345, 97).addBox(-2F, -2.5F, -2.5F, 4F, 5F, 5F, new CubeDeformation(0F, -0.3F, -0.3F))
                .texOffs(46, 146).addBox(-3.7F, -1.5F, -1.5F, 2F, 3F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.2F)),
                PartPose.offset(-15F, 12.2F, 17F));
        PartDefinition p_wheel_r_r0 = p_wheel_r.addOrReplaceChild("wheel_r_r0", CubeListBuilder.create()
                .texOffs(19, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(466, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_r_r1 = p_wheel_r.addOrReplaceChild("wheel_r_r1", CubeListBuilder.create()
                .texOffs(38, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(487, 110).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.5236F, 0F, 0F));
        PartDefinition p_wheel_r_r2 = p_wheel_r.addOrReplaceChild("wheel_r_r2", CubeListBuilder.create()
                .texOffs(57, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(0, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.0472F, 0F, 0F));
        PartDefinition p_wheel_r_r3 = p_wheel_r.addOrReplaceChild("wheel_r_r3", CubeListBuilder.create()
                .texOffs(76, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(21, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_wheel_r_r4 = p_wheel_r.addOrReplaceChild("wheel_r_r4", CubeListBuilder.create()
                .texOffs(95, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(42, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.0944F, 0F, 0F));
        PartDefinition p_wheel_r_r5 = p_wheel_r.addOrReplaceChild("wheel_r_r5", CubeListBuilder.create()
                .texOffs(114, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(63, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.618F, 0F, 0F));
        PartDefinition p_wheel_r_r6 = p_wheel_r.addOrReplaceChild("wheel_r_r6", CubeListBuilder.create()
                .texOffs(133, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(84, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.1416F, 0F, 0F));
        PartDefinition p_wheel_r_r7 = p_wheel_r.addOrReplaceChild("wheel_r_r7", CubeListBuilder.create()
                .texOffs(152, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(105, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.6652F, 0F, 0F));
        PartDefinition p_wheel_r_r8 = p_wheel_r.addOrReplaceChild("wheel_r_r8", CubeListBuilder.create()
                .texOffs(171, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(126, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.1888F, 0F, 0F));
        PartDefinition p_wheel_r_r9 = p_wheel_r.addOrReplaceChild("wheel_r_r9", CubeListBuilder.create()
                .texOffs(190, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(147, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_wheel_r_r10 = p_wheel_r.addOrReplaceChild("wheel_r_r10", CubeListBuilder.create()
                .texOffs(209, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(168, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 5.236F, 0F, 0F));
        PartDefinition p_wheel_r_r11 = p_wheel_r.addOrReplaceChild("wheel_r_r11", CubeListBuilder.create()
                .texOffs(228, 129).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(189, 120).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 5.7596F, 0F, 0F));
        PartDefinition p_wheel_r_s0 = p_wheel_r.addOrReplaceChild("wheel_r_s0", CubeListBuilder.create()
                .texOffs(126, 35).addBox(-1F, -10F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_r_s1 = p_wheel_r.addOrReplaceChild("wheel_r_s1", CubeListBuilder.create()
                .texOffs(135, 35).addBox(-1F, -10F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.7854F, 0F, 0F));
        PartDefinition p_wheel_r_s2 = p_wheel_r.addOrReplaceChild("wheel_r_s2", CubeListBuilder.create()
                .texOffs(144, 35).addBox(-1F, -10F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_wheel_r_s3 = p_wheel_r.addOrReplaceChild("wheel_r_s3", CubeListBuilder.create()
                .texOffs(153, 35).addBox(-1F, -10F, -1F, 2F, 20F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.3562F, 0F, 0F));
        PartDefinition p_wheel_r_h = p_wheel_r.addOrReplaceChild("wheel_r_h", CubeListBuilder.create()
                .texOffs(364, 97).addBox(-2F, -2.5F, -2.5F, 4F, 5F, 5F, new CubeDeformation(-0.1F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.7854F, 0F, 0F));
        PartDefinition p_wheel_r_k0 = p_wheel_r.addOrReplaceChild("wheel_r_k0", CubeListBuilder.create()
                .texOffs(281, 153).addBox(-4.8F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0F, 0F, 0.3491F, 0F, 0F));
        PartDefinition p_wheel_r_k0_0 = p_wheel_r_k0.addOrReplaceChild("wheel_r_k0_0", CubeListBuilder.create()
                .texOffs(141, 159).addBox(-3.7F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.28F)),
                PartPose.offsetAndRotation(-4.4F, 0F, 0F, 0F, 0F, 0.1396F));
        PartDefinition p_wheel_r_k0_1 = p_wheel_r_k0_0.addOrReplaceChild("wheel_r_k0_1", CubeListBuilder.create()
                .texOffs(152, 159).addBox(-3.6F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(-3.3F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k0_2 = p_wheel_r_k0_1.addOrReplaceChild("wheel_r_k0_2", CubeListBuilder.create()
                .texOffs(203, 159).addBox(-2.95F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.28F)),
                PartPose.offsetAndRotation(-3.1F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k0_3 = p_wheel_r_k0_2.addOrReplaceChild("wheel_r_k0_3", CubeListBuilder.create()
                .texOffs(285, 159).addBox(-2.7F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.28F)),
                PartPose.offsetAndRotation(-2.8F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k1 = p_wheel_r.addOrReplaceChild("wheel_r_k1", CubeListBuilder.create()
                .texOffs(296, 153).addBox(-4.8F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0F, 0F, 3.4907F, 0F, 0F));
        PartDefinition p_wheel_r_k1_0 = p_wheel_r_k1.addOrReplaceChild("wheel_r_k1_0", CubeListBuilder.create()
                .texOffs(163, 159).addBox(-3.7F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.28F)),
                PartPose.offsetAndRotation(-4.4F, 0F, 0F, 0F, 0F, 0.1396F));
        PartDefinition p_wheel_r_k1_1 = p_wheel_r_k1_0.addOrReplaceChild("wheel_r_k1_1", CubeListBuilder.create()
                .texOffs(174, 159).addBox(-3.6F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(-3.3F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k1_2 = p_wheel_r_k1_1.addOrReplaceChild("wheel_r_k1_2", CubeListBuilder.create()
                .texOffs(212, 159).addBox(-2.95F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.28F)),
                PartPose.offsetAndRotation(-3.1F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k1_3 = p_wheel_r_k1_2.addOrReplaceChild("wheel_r_k1_3", CubeListBuilder.create()
                .texOffs(294, 159).addBox(-2.7F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.28F)),
                PartPose.offsetAndRotation(-2.8F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_a_body = root.addOrReplaceChild("a_body", CubeListBuilder.create()
                .texOffs(458, 35).addBox(-4.5F, -5.1F, -10.7F, 9F, 10F, 10F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(290, 35).addBox(-5F, -5F, -1.6F, 10F, 9F, 11F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(363, 59).addBox(-4F, 3.8F, -9.8F, 8F, 2F, 15F, new CubeDeformation(-0.3F, -0.4F, 0F))
                .texOffs(54, 59).addBox(-3.5F, -5.6F, -10F, 7F, 1F, 18F)
                .texOffs(265, 97).addBox(-4F, -3.6F, -12.1F, 8F, 8F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.1F))
                .texOffs(156, 59).addBox(-5F, -5.9F, -1F, 10F, 9F, 10F, new CubeDeformation(0F, -0.4F, -0.2F))
                .texOffs(141, 97).addBox(-5.5F, 2.4F, -1F, 11F, 1F, 10F, new CubeDeformation(-0.35F, 0F, -0.05F))
                .texOffs(409, 146).addBox(-4.5F, -2.8F, -12.8F, 9F, 4F, 1F, new CubeDeformation(-0.1F, -0.2F, 0F))
                .texOffs(311, 153).addBox(-1.5F, -2.3F, -13.45F, 3F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F))
                .texOffs(51, 159).addBox(-5F, 0.8F, -12.7F, 10F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.1F))
                .texOffs(201, 153).addBox(-5F, -6.6F, -8.7F, 10F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.1F))
                .texOffs(285, 80).addBox(4.3F, -5.9F, -8.7F, 1F, 11F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(391, 0).addBox(4.55F, -1.25F, -11.8F, 1F, 2F, 21F, new CubeDeformation(-0.15F, -0.45F, -0.2F))
                .texOffs(396, 153).addBox(4.8F, -1.25F, -8.75F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.15F))
                .texOffs(292, 80).addBox(-5.3F, -5.9F, -8.7F, 1F, 11F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(436, 0).addBox(-5.55F, -1.25F, -11.8F, 1F, 2F, 21F, new CubeDeformation(-0.15F, -0.45F, -0.2F))
                .texOffs(403, 153).addBox(-5.8F, -1.25F, -8.75F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.15F))
                .texOffs(320, 153).addBox(-1F, -7.6F, -8.7F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.3F))
                .texOffs(303, 159).addBox(-4F, -7.5F, -8.1F, 1F, 1F, 1F)
                .texOffs(308, 159).addBox(3F, -7.5F, -8.1F, 1F, 1F, 1F),
                PartPose.offset(6.9F, 8.4F, -9F));
        PartDefinition p_a_neck = p_a_body.addOrReplaceChild("a_neck", CubeListBuilder.create()
                .texOffs(271, 59).addBox(-3F, -8.2F, -2.8F, 6F, 11F, 7F, new CubeDeformation(-0.4F, -0.2F, -0.2F))
                .texOffs(467, 80).addBox(-2.5F, -13.4F, -2.3F, 5F, 6F, 6F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(471, 146).addBox(-1F, -14.85F, 3.1F, 2F, 3F, 2F, new CubeDeformation(-0.15F, -0.15F, 0F))
                .texOffs(57, 146).addBox(-1F, -12.55F, 2.83F, 2F, 3F, 3F, new CubeDeformation(-0.25F, -0.15F, -0.15F))
                .texOffs(68, 146).addBox(-1F, -10.25F, 2.75F, 2F, 3F, 3F, new CubeDeformation(-0.1F, -0.11F, -0.35F))
                .texOffs(79, 146).addBox(-1F, -7.95F, 2.93F, 2F, 3F, 3F, new CubeDeformation(-0.3F, -0.15F, -0.05F))
                .texOffs(90, 146).addBox(-1F, -5.65F, 2.8F, 2F, 3F, 3F, new CubeDeformation(-0.15F, -0.15F, -0.3F))
                .texOffs(101, 146).addBox(-1F, -3.35F, 2.78F, 2F, 3F, 3F, new CubeDeformation(-0.25F, -0.11F, -0.2F))
                .texOffs(480, 146).addBox(-1F, -1.05F, 3F, 2F, 3F, 2F, new CubeDeformation(-0.35F, -0.15F, -0.1F))
                .texOffs(66, 138).addBox(-3F, -3.25F, 1.8F, 6F, 3F, 3F, new CubeDeformation(-0.1F, -0.05F, -0.2F))
                .texOffs(85, 138).addBox(-3F, -6.15F, 1.7F, 6F, 3F, 3F, new CubeDeformation(-0.22F, -0.05F, -0.2F))
                .texOffs(104, 138).addBox(-3F, -9.05F, 1.6F, 6F, 3F, 3F, new CubeDeformation(-0.34F, -0.05F, -0.2F))
                .texOffs(123, 138).addBox(-3F, -11.95F, 1.5F, 6F, 3F, 3F, new CubeDeformation(-0.46F, -0.05F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2F, -9.6F, 0.4712F, 0F, 0F));
        PartDefinition p_a_lock0 = p_a_neck.addOrReplaceChild("a_lock0", CubeListBuilder.create()
                .texOffs(487, 129).addBox(1.45F, -0.65F, -3.7F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(0.6F, -12.6F, 4.4F, 0F, 0.1047F, -0.1571F));
        PartDefinition p_a_lock1 = p_a_neck.addOrReplaceChild("a_lock1", CubeListBuilder.create()
                .texOffs(315, 129).addBox(1.45F, -0.5F, -4.6F, 1F, 3F, 5F, new CubeDeformation(-0.05F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(0.6F, -10.25F, 4.4F, 0F, 0.0349F, -0.0873F));
        PartDefinition p_a_lock2 = p_a_neck.addOrReplaceChild("a_lock2", CubeListBuilder.create()
                .texOffs(498, 129).addBox(1.45F, -0.7F, -3.85F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(0.6F, -7.9F, 4.4F, 0F, 0.1396F, -0.2094F));
        PartDefinition p_a_lock3 = p_a_neck.addOrReplaceChild("a_lock3", CubeListBuilder.create()
                .texOffs(328, 129).addBox(1.45F, -0.45F, -4.75F, 1F, 3F, 5F, new CubeDeformation(-0.05F, -0.05F, -0.25F)),
                PartPose.offsetAndRotation(0.6F, -5.55F, 4.4F, 0F, 0.0524F, -0.1047F));
        PartDefinition p_a_lock4 = p_a_neck.addOrReplaceChild("a_lock4", CubeListBuilder.create()
                .texOffs(0, 138).addBox(1.45F, -0.6F, -3.95F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.2F, -0.05F)),
                PartPose.offsetAndRotation(0.6F, -3.2F, 4.4F, 0F, 0.1222F, -0.1745F));
        PartDefinition p_a_lock5 = p_a_neck.addOrReplaceChild("a_lock5", CubeListBuilder.create()
                .texOffs(11, 138).addBox(1.45F, -0.75F, -3.6F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(0.6F, -0.85F, 4.4F, 0F, 0.0698F, -0.1222F));
        PartDefinition p_a_head = p_a_neck.addOrReplaceChild("a_head", CubeListBuilder.create()
                .texOffs(313, 80).addBox(-3F, -2.6F, -4.6F, 6F, 5F, 7F, new CubeDeformation(-0.3F, 0F, -0.4F))
                .texOffs(42, 110).addBox(-2.5F, -2.2F, -8.6F, 5F, 4F, 5F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(247, 129).addBox(-2F, -2.15F, -11.6F, 4F, 4F, 4F, new CubeDeformation(-0.1F, -0.25F, -0.4F))
                .texOffs(367, 129).addBox(-1.5F, -3.9F, -3.2F, 3F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.2F))
                .texOffs(410, 153).addBox(2.175F, -1.85F, -3.95F, 1F, 2F, 2F, new CubeDeformation(-0.225F, -0.35F, -0.25F))
                .texOffs(417, 153).addBox(-3.175F, -1.85F, -3.95F, 1F, 2F, 2F, new CubeDeformation(-0.225F, -0.35F, -0.25F))
                .texOffs(409, 97).addBox(-2F, -3.25F, -8F, 4F, 1F, 8F, new CubeDeformation(-0.1F, -0.15F, 0F))
                .texOffs(264, 129).addBox(-0.5F, -3.8F, -7.6F, 1F, 1F, 7F, new CubeDeformation(-0.05F, -0.2F, 0F))
                .texOffs(495, 153).addBox(-0.5F, -5.8F, -1.8F, 1F, 3F, 1F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(367, 80).addBox(1.95F, -1.45F, -9.8F, 1F, 1F, 11F, new CubeDeformation(-0.35F, -0.05F, -0.36F))
                .texOffs(424, 153).addBox(2F, -1.25F, -9.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.35F))
                .texOffs(392, 80).addBox(-2.95F, -1.45F, -9.8F, 1F, 1F, 11F, new CubeDeformation(-0.35F, -0.05F, -0.36F))
                .texOffs(431, 153).addBox(-3F, -1.25F, -9.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.35F))
                .texOffs(489, 146).addBox(-1F, -8.2F, -2.2F, 2F, 3F, 2F, new CubeDeformation(-0.2F, 0.04F, -0.2F))
                .texOffs(112, 146).addBox(-1F, -8F, -1F, 2F, 3F, 3F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, -12.4F, 0.8F, 0.0698F, 0F, 0F));
        PartDefinition p_a_ear_l = p_a_head.addOrReplaceChild("a_ear_l", CubeListBuilder.create()
                .texOffs(18, 153).addBox(-1F, -3.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(313, 159).addBox(-0.5F, -3.9F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(1.6F, -2.4F, 1F, -0.1396F, 0F, 0.2094F));
        PartDefinition p_a_ear_r = p_a_head.addOrReplaceChild("a_ear_r", CubeListBuilder.create()
                .texOffs(25, 153).addBox(-1F, -3.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(318, 159).addBox(-0.5F, -3.9F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(-1.6F, -2.4F, 1F, -0.1396F, 0F, -0.2094F));
        PartDefinition p_a_jaw = p_a_head.addOrReplaceChild("a_jaw", CubeListBuilder.create()
                .texOffs(459, 97).addBox(-2F, -0.5F, -7.1F, 4F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.1F)),
                PartPose.offset(0F, 1.8F, -3.6F));
        PartDefinition p_a_rein_a = p_a_neck.addOrReplaceChild("a_rein_a", CubeListBuilder.create()
                .texOffs(0, 80).addBox(-0.5F, -0.5F, -0.1618F, 1F, 1F, 15F, new CubeDeformation(-0.3F, -0.25F, -0.1618F)),
                PartPose.offsetAndRotation(-3F, -12.05F, -7.9F, -0.6179F, -0.0418F, 0F));
        PartDefinition p_a_rein_b = p_a_neck.addOrReplaceChild("a_rein_b", CubeListBuilder.create()
                .texOffs(33, 80).addBox(-0.5F, -0.5F, -0.1618F, 1F, 1F, 15F, new CubeDeformation(-0.3F, -0.25F, -0.1618F)),
                PartPose.offsetAndRotation(3F, -12.05F, -7.9F, -0.6179F, 0.0418F, 0F));
        PartDefinition p_a_tail = p_a_body.addOrReplaceChild("a_tail", CubeListBuilder.create()
                .texOffs(383, 97).addBox(-1.5F, -0.6F, -0.4F, 3F, 7F, 3F),
                PartPose.offsetAndRotation(0F, -4F, 9F, 0.4189F, 0F, 0F));
        PartDefinition p_a_tail2 = p_a_tail.addOrReplaceChild("a_tail2", CubeListBuilder.create()
                .texOffs(0, 97).addBox(-2F, -0.4F, -1.2F, 4F, 8F, 4F, new CubeDeformation(-0.1F, -0.2F, -0.3F))
                .texOffs(461, 129).addBox(-1.5F, 6.5F, -0.8F, 3F, 4F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6F, 0.6F, -0.1745F, 0F, 0F));
        PartDefinition p_a_fl = root.addOrReplaceChild("a_fl", CubeListBuilder.create()
                .texOffs(17, 97).addBox(-2F, -2.4F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offset(9.8F, 11F, -17.4F));
        PartDefinition p_a_fl_shin = p_a_fl.addOrReplaceChild("a_fl_shin", CubeListBuilder.create()
                .texOffs(110, 110).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.2F));
        PartDefinition p_a_fl_hoof = p_a_fl_shin.addOrReplaceChild("a_fl_hoof", CubeListBuilder.create()
                .texOffs(235, 138).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(252, 138).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_a_fr = root.addOrReplaceChild("a_fr", CubeListBuilder.create()
                .texOffs(34, 97).addBox(-2F, -2.4F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offset(4F, 11F, -17.4F));
        PartDefinition p_a_fr_shin = p_a_fr.addOrReplaceChild("a_fr_shin", CubeListBuilder.create()
                .texOffs(123, 110).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.2F));
        PartDefinition p_a_fr_hoof = p_a_fr_shin.addOrReplaceChild("a_fr_hoof", CubeListBuilder.create()
                .texOffs(269, 138).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(286, 138).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_a_hl = root.addOrReplaceChild("a_hl", CubeListBuilder.create()
                .texOffs(175, 80).addBox(-2F, -3.8F, -2.5F, 4F, 8F, 5F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(401, 129).addBox(-1.5F, 3F, -1.6F, 3F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(9.8F, 11F, -2.6F));
        PartDefinition p_a_hl_shin = p_a_hl.addOrReplaceChild("a_hl_shin", CubeListBuilder.create()
                .texOffs(136, 110).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.6F));
        PartDefinition p_a_hl_hoof = p_a_hl_shin.addOrReplaceChild("a_hl_hoof", CubeListBuilder.create()
                .texOffs(303, 138).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(320, 138).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_a_hr = root.addOrReplaceChild("a_hr", CubeListBuilder.create()
                .texOffs(194, 80).addBox(-2F, -3.8F, -2.5F, 4F, 8F, 5F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(416, 129).addBox(-1.5F, 3F, -1.6F, 3F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(4F, 11F, -2.6F));
        PartDefinition p_a_hr_shin = p_a_hr.addOrReplaceChild("a_hr_shin", CubeListBuilder.create()
                .texOffs(149, 110).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.6F));
        PartDefinition p_a_hr_hoof = p_a_hr_shin.addOrReplaceChild("a_hr_hoof", CubeListBuilder.create()
                .texOffs(337, 138).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(354, 138).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_b_body = root.addOrReplaceChild("b_body", CubeListBuilder.create()
                .texOffs(0, 59).addBox(-4.5F, -5.1F, -10.7F, 9F, 10F, 10F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(333, 35).addBox(-5F, -5F, -1.6F, 10F, 9F, 11F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(410, 59).addBox(-4F, 3.8F, -9.8F, 8F, 2F, 15F, new CubeDeformation(-0.3F, -0.4F, 0F))
                .texOffs(105, 59).addBox(-3.5F, -5.6F, -10F, 7F, 1F, 18F)
                .texOffs(286, 97).addBox(-4F, -3.6F, -12.1F, 8F, 8F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.1F))
                .texOffs(197, 59).addBox(-5F, -5.9F, -1F, 10F, 9F, 10F, new CubeDeformation(0F, -0.4F, -0.2F))
                .texOffs(184, 97).addBox(-5.5F, 2.4F, -1F, 11F, 1F, 10F, new CubeDeformation(-0.35F, 0F, -0.05F))
                .texOffs(430, 146).addBox(-4.5F, -2.8F, -12.8F, 9F, 4F, 1F, new CubeDeformation(-0.1F, -0.2F, 0F))
                .texOffs(329, 153).addBox(-1.5F, -2.3F, -13.45F, 3F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F))
                .texOffs(74, 159).addBox(-5F, 0.8F, -12.7F, 10F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.1F))
                .texOffs(226, 153).addBox(-5F, -6.6F, -8.7F, 10F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.1F))
                .texOffs(299, 80).addBox(4.3F, -5.9F, -8.7F, 1F, 11F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(0, 35).addBox(4.55F, -1.25F, -11.8F, 1F, 2F, 21F, new CubeDeformation(-0.15F, -0.45F, -0.2F))
                .texOffs(438, 153).addBox(4.8F, -1.25F, -8.75F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.15F))
                .texOffs(306, 80).addBox(-5.3F, -5.9F, -8.7F, 1F, 11F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(45, 35).addBox(-5.55F, -1.25F, -11.8F, 1F, 2F, 21F, new CubeDeformation(-0.15F, -0.45F, -0.2F))
                .texOffs(445, 153).addBox(-5.8F, -1.25F, -8.75F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.15F))
                .texOffs(338, 153).addBox(-1F, -7.6F, -8.7F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.3F))
                .texOffs(323, 159).addBox(-4F, -7.5F, -8.1F, 1F, 1F, 1F)
                .texOffs(328, 159).addBox(3F, -7.5F, -8.1F, 1F, 1F, 1F),
                PartPose.offset(-6.9F, 8.4F, -9F));
        PartDefinition p_b_neck = p_b_body.addOrReplaceChild("b_neck", CubeListBuilder.create()
                .texOffs(298, 59).addBox(-3F, -8.2F, -2.8F, 6F, 11F, 7F, new CubeDeformation(-0.4F, -0.2F, -0.2F))
                .texOffs(490, 80).addBox(-2.5F, -13.4F, -2.3F, 5F, 6F, 6F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(498, 146).addBox(-1F, -14.85F, 3.1F, 2F, 3F, 2F, new CubeDeformation(-0.15F, -0.15F, 0F))
                .texOffs(123, 146).addBox(-1F, -12.55F, 2.83F, 2F, 3F, 3F, new CubeDeformation(-0.25F, -0.15F, -0.15F))
                .texOffs(134, 146).addBox(-1F, -10.25F, 2.75F, 2F, 3F, 3F, new CubeDeformation(-0.1F, -0.11F, -0.35F))
                .texOffs(145, 146).addBox(-1F, -7.95F, 2.93F, 2F, 3F, 3F, new CubeDeformation(-0.3F, -0.15F, -0.05F))
                .texOffs(156, 146).addBox(-1F, -5.65F, 2.8F, 2F, 3F, 3F, new CubeDeformation(-0.15F, -0.15F, -0.3F))
                .texOffs(167, 146).addBox(-1F, -3.35F, 2.78F, 2F, 3F, 3F, new CubeDeformation(-0.25F, -0.11F, -0.2F))
                .texOffs(0, 153).addBox(-1F, -1.05F, 3F, 2F, 3F, 2F, new CubeDeformation(-0.35F, -0.15F, -0.1F))
                .texOffs(142, 138).addBox(-3F, -3.25F, 1.8F, 6F, 3F, 3F, new CubeDeformation(-0.1F, -0.05F, -0.2F))
                .texOffs(161, 138).addBox(-3F, -6.15F, 1.7F, 6F, 3F, 3F, new CubeDeformation(-0.22F, -0.05F, -0.2F))
                .texOffs(180, 138).addBox(-3F, -9.05F, 1.6F, 6F, 3F, 3F, new CubeDeformation(-0.34F, -0.05F, -0.2F))
                .texOffs(199, 138).addBox(-3F, -11.95F, 1.5F, 6F, 3F, 3F, new CubeDeformation(-0.46F, -0.05F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2F, -9.6F, 0.4712F, 0F, 0F));
        PartDefinition p_b_lock0 = p_b_neck.addOrReplaceChild("b_lock0", CubeListBuilder.create()
                .texOffs(22, 138).addBox(1.45F, -0.65F, -3.7F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(0.6F, -12.6F, 4.4F, 0F, 0.1047F, -0.1571F));
        PartDefinition p_b_lock1 = p_b_neck.addOrReplaceChild("b_lock1", CubeListBuilder.create()
                .texOffs(341, 129).addBox(1.45F, -0.5F, -4.6F, 1F, 3F, 5F, new CubeDeformation(-0.05F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(0.6F, -10.25F, 4.4F, 0F, 0.0349F, -0.0873F));
        PartDefinition p_b_lock2 = p_b_neck.addOrReplaceChild("b_lock2", CubeListBuilder.create()
                .texOffs(33, 138).addBox(1.45F, -0.7F, -3.85F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(0.6F, -7.9F, 4.4F, 0F, 0.1396F, -0.2094F));
        PartDefinition p_b_lock3 = p_b_neck.addOrReplaceChild("b_lock3", CubeListBuilder.create()
                .texOffs(354, 129).addBox(1.45F, -0.45F, -4.75F, 1F, 3F, 5F, new CubeDeformation(-0.05F, -0.05F, -0.25F)),
                PartPose.offsetAndRotation(0.6F, -5.55F, 4.4F, 0F, 0.0524F, -0.1047F));
        PartDefinition p_b_lock4 = p_b_neck.addOrReplaceChild("b_lock4", CubeListBuilder.create()
                .texOffs(44, 138).addBox(1.45F, -0.6F, -3.95F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.2F, -0.05F)),
                PartPose.offsetAndRotation(0.6F, -3.2F, 4.4F, 0F, 0.1222F, -0.1745F));
        PartDefinition p_b_lock5 = p_b_neck.addOrReplaceChild("b_lock5", CubeListBuilder.create()
                .texOffs(55, 138).addBox(1.45F, -0.75F, -3.6F, 1F, 3F, 4F, new CubeDeformation(-0.05F, -0.35F, -0.4F)),
                PartPose.offsetAndRotation(0.6F, -0.85F, 4.4F, 0F, 0.0698F, -0.1222F));
        PartDefinition p_b_head = p_b_neck.addOrReplaceChild("b_head", CubeListBuilder.create()
                .texOffs(340, 80).addBox(-3F, -2.6F, -4.6F, 6F, 5F, 7F, new CubeDeformation(-0.3F, 0F, -0.4F))
                .texOffs(63, 110).addBox(-2.5F, -2.2F, -8.6F, 5F, 4F, 5F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(281, 129).addBox(-2F, -2.15F, -11.6F, 4F, 4F, 4F, new CubeDeformation(-0.1F, -0.25F, -0.4F))
                .texOffs(384, 129).addBox(-1.5F, -3.9F, -3.2F, 3F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.2F))
                .texOffs(452, 153).addBox(2.175F, -1.85F, -3.95F, 1F, 2F, 2F, new CubeDeformation(-0.225F, -0.35F, -0.25F))
                .texOffs(459, 153).addBox(-3.175F, -1.85F, -3.95F, 1F, 2F, 2F, new CubeDeformation(-0.225F, -0.35F, -0.25F))
                .texOffs(434, 97).addBox(-2F, -3.25F, -8F, 4F, 1F, 8F, new CubeDeformation(-0.1F, -0.15F, 0F))
                .texOffs(298, 129).addBox(-0.5F, -3.8F, -7.6F, 1F, 1F, 7F, new CubeDeformation(-0.05F, -0.2F, 0F))
                .texOffs(500, 153).addBox(-0.5F, -5.8F, -1.8F, 1F, 3F, 1F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(417, 80).addBox(1.95F, -1.45F, -9.8F, 1F, 1F, 11F, new CubeDeformation(-0.35F, -0.05F, -0.36F))
                .texOffs(466, 153).addBox(2F, -1.25F, -9.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.35F))
                .texOffs(442, 80).addBox(-2.95F, -1.45F, -9.8F, 1F, 1F, 11F, new CubeDeformation(-0.35F, -0.05F, -0.36F))
                .texOffs(473, 153).addBox(-3F, -1.25F, -9.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.35F))
                .texOffs(9, 153).addBox(-1F, -8.2F, -2.2F, 2F, 3F, 2F, new CubeDeformation(-0.2F, 0.04F, -0.2F))
                .texOffs(178, 146).addBox(-1F, -8F, -1F, 2F, 3F, 3F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, -12.4F, 0.8F, 0.0698F, 0F, 0F));
        PartDefinition p_b_ear_l = p_b_head.addOrReplaceChild("b_ear_l", CubeListBuilder.create()
                .texOffs(32, 153).addBox(-1F, -3.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(333, 159).addBox(-0.5F, -3.9F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(1.6F, -2.4F, 1F, -0.1396F, 0F, 0.2094F));
        PartDefinition p_b_ear_r = p_b_head.addOrReplaceChild("b_ear_r", CubeListBuilder.create()
                .texOffs(39, 153).addBox(-1F, -3.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(338, 159).addBox(-0.5F, -3.9F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(-1.6F, -2.4F, 1F, -0.1396F, 0F, -0.2094F));
        PartDefinition p_b_jaw = p_b_head.addOrReplaceChild("b_jaw", CubeListBuilder.create()
                .texOffs(482, 97).addBox(-2F, -0.5F, -7.1F, 4F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.1F)),
                PartPose.offset(0F, 1.8F, -3.6F));
        PartDefinition p_b_rein_a = p_b_neck.addOrReplaceChild("b_rein_a", CubeListBuilder.create()
                .texOffs(66, 80).addBox(-0.5F, -0.5F, -0.1618F, 1F, 1F, 15F, new CubeDeformation(-0.3F, -0.25F, -0.1618F)),
                PartPose.offsetAndRotation(-3F, -12.05F, -7.9F, -0.6179F, -0.0418F, 0F));
        PartDefinition p_b_rein_b = p_b_neck.addOrReplaceChild("b_rein_b", CubeListBuilder.create()
                .texOffs(99, 80).addBox(-0.5F, -0.5F, -0.1618F, 1F, 1F, 15F, new CubeDeformation(-0.3F, -0.25F, -0.1618F)),
                PartPose.offsetAndRotation(3F, -12.05F, -7.9F, -0.6179F, 0.0418F, 0F));
        PartDefinition p_b_tail = p_b_body.addOrReplaceChild("b_tail", CubeListBuilder.create()
                .texOffs(396, 97).addBox(-1.5F, -0.6F, -0.4F, 3F, 7F, 3F),
                PartPose.offsetAndRotation(0F, -4F, 9F, 0.4189F, 0F, 0F));
        PartDefinition p_b_tail2 = p_b_tail.addOrReplaceChild("b_tail2", CubeListBuilder.create()
                .texOffs(51, 97).addBox(-2F, -0.4F, -1.2F, 4F, 8F, 4F, new CubeDeformation(-0.1F, -0.2F, -0.3F))
                .texOffs(474, 129).addBox(-1.5F, 6.5F, -0.8F, 3F, 4F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6F, 0.6F, -0.1745F, 0F, 0F));
        PartDefinition p_b_fl = root.addOrReplaceChild("b_fl", CubeListBuilder.create()
                .texOffs(68, 97).addBox(-2F, -2.4F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offset(-4F, 11F, -17.4F));
        PartDefinition p_b_fl_shin = p_b_fl.addOrReplaceChild("b_fl_shin", CubeListBuilder.create()
                .texOffs(162, 110).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.2F));
        PartDefinition p_b_fl_hoof = p_b_fl_shin.addOrReplaceChild("b_fl_hoof", CubeListBuilder.create()
                .texOffs(371, 138).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(388, 138).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_b_fr = root.addOrReplaceChild("b_fr", CubeListBuilder.create()
                .texOffs(85, 97).addBox(-2F, -2.4F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offset(-9.8F, 11F, -17.4F));
        PartDefinition p_b_fr_shin = p_b_fr.addOrReplaceChild("b_fr_shin", CubeListBuilder.create()
                .texOffs(175, 110).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.2F));
        PartDefinition p_b_fr_hoof = p_b_fr_shin.addOrReplaceChild("b_fr_hoof", CubeListBuilder.create()
                .texOffs(405, 138).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(422, 138).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_b_hl = root.addOrReplaceChild("b_hl", CubeListBuilder.create()
                .texOffs(213, 80).addBox(-2F, -3.8F, -2.5F, 4F, 8F, 5F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(431, 129).addBox(-1.5F, 3F, -1.6F, 3F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(-4F, 11F, -2.6F));
        PartDefinition p_b_hl_shin = p_b_hl.addOrReplaceChild("b_hl_shin", CubeListBuilder.create()
                .texOffs(188, 110).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.6F));
        PartDefinition p_b_hl_hoof = p_b_hl_shin.addOrReplaceChild("b_hl_hoof", CubeListBuilder.create()
                .texOffs(439, 138).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(456, 138).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_b_hr = root.addOrReplaceChild("b_hr", CubeListBuilder.create()
                .texOffs(232, 80).addBox(-2F, -3.8F, -2.5F, 4F, 8F, 5F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(446, 129).addBox(-1.5F, 3F, -1.6F, 3F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(-9.8F, 11F, -2.6F));
        PartDefinition p_b_hr_shin = p_b_hr.addOrReplaceChild("b_hr_shin", CubeListBuilder.create()
                .texOffs(201, 110).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.6F));
        PartDefinition p_b_hr_hoof = p_b_hr_shin.addOrReplaceChild("b_hr_hoof", CubeListBuilder.create()
                .texOffs(473, 138).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(490, 138).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
