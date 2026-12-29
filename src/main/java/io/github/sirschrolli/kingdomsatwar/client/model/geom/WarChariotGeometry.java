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
                .texOffs(303, 146).addBox(-15F, -1F, -1F, 30F, 2F, 2F, new CubeDeformation(-0.4F, 0F, 0F))
                .texOffs(302, 0).addBox(-11.5F, -3.8F, -9.5F, 23F, 2F, 21F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(162, 35).addBox(-12.2F, -2.5F, -8.5F, 3F, 2F, 19F, new CubeDeformation(-0.4F, -0.1F, 0F))
                .texOffs(207, 35).addBox(9.2F, -2.5F, -8.5F, 3F, 2F, 19F, new CubeDeformation(-0.4F, -0.1F, 0F))
                .texOffs(254, 152).addBox(-12F, -3.8F, 10.8F, 24F, 2F, 1F, new CubeDeformation(-0.3F, 0F, 0F))
                .texOffs(260, 59).addBox(-7F, -19.4F, -11.65F, 14F, 16F, 2F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(0, 146).addBox(-7.5F, -20.8F, -12.15F, 15F, 2F, 3F, new CubeDeformation(-0.1F, -0.2F, -0.25F))
                .texOffs(37, 146).addBox(-7.5F, -9.35F, -12.3F, 15F, 2F, 3F, new CubeDeformation(-0.2F, -0.35F, -0.4F))
                .texOffs(74, 146).addBox(-7.5F, -5.25F, -12.3F, 15F, 2F, 3F, new CubeDeformation(-0.2F, -0.35F, -0.4F))
                .texOffs(288, 98).addBox(-5F, -18.4F, -12.25F, 10F, 9F, 1F, new CubeDeformation(-0.4F, 0F, -0.05F))
                .texOffs(475, 152).addBox(-5F, -18.95F, -12.05F, 10F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F))
                .texOffs(0, 157).addBox(-5F, -9.85F, -12.05F, 10F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.05F))
                .texOffs(237, 146).addBox(-2F, -15.9F, -13F, 4F, 4F, 1F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(252, 35).addBox(11.1F, -17.2F, -6.5F, 2F, 14F, 7F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(46, 111).addBox(10.6F, -18.35F, -6.5F, 3F, 2F, 7F, new CubeDeformation(-0.4F, -0.25F, -0.2F))
                .texOffs(0, 80).addBox(11.1F, -14F, -0.2F, 2F, 11F, 6F, new CubeDeformation(-0.26F, -0.36F, -0.2F))
                .texOffs(252, 121).addBox(10.6F, -14.95F, -0.2F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(285, 80).addBox(11.1F, -10.2F, 5.1F, 2F, 7F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(271, 121).addBox(10.6F, -11.35F, 5.1F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.2F))
                .texOffs(376, 35).addBox(11.1F, -8.75F, -6.7F, 2F, 2F, 18F, new CubeDeformation(0F, -0.35F, -0.3F))
                .texOffs(148, 98).addBox(12.55F, -15.7F, -5.5F, 1F, 7F, 5F, new CubeDeformation(-0.15F, -0.3F, -0.3F))
                .texOffs(96, 152).addBox(12.65F, -13.2F, -4F, 1F, 2F, 2F, new CubeDeformation(-0.01F, -0.2F, -0.2F))
                .texOffs(271, 35).addBox(-13.1F, -17.2F, -6.5F, 2F, 14F, 7F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(67, 111).addBox(-13.6F, -18.35F, -6.5F, 3F, 2F, 7F, new CubeDeformation(-0.4F, -0.25F, -0.2F))
                .texOffs(17, 80).addBox(-13.1F, -14F, -0.2F, 2F, 11F, 6F, new CubeDeformation(-0.26F, -0.36F, -0.2F))
                .texOffs(290, 121).addBox(-13.6F, -14.95F, -0.2F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.1F))
                .texOffs(302, 80).addBox(-13.1F, -10.2F, 5.1F, 2F, 7F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(309, 121).addBox(-13.6F, -11.35F, 5.1F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.2F))
                .texOffs(417, 35).addBox(-13.1F, -8.75F, -6.7F, 2F, 2F, 18F, new CubeDeformation(0F, -0.35F, -0.3F))
                .texOffs(161, 98).addBox(-13.55F, -15.7F, -5.5F, 1F, 7F, 5F, new CubeDeformation(-0.15F, -0.3F, -0.3F))
                .texOffs(103, 152).addBox(-13.65F, -13.2F, -4F, 1F, 2F, 2F, new CubeDeformation(-0.01F, -0.2F, -0.2F))
                .texOffs(0, 0).addBox(-12.3F, -36F, 9F, 1F, 33F, 1F)
                .texOffs(248, 146).addBox(-12.8F, -38.6F, 8.5F, 2F, 3F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offset(0F, 12.2F, 17F));
        PartDefinition p_wing_l = p_car.addOrReplaceChild("wing_l", CubeListBuilder.create()
                .texOffs(347, 59).addBox(-0.2F, -19F, -0.7F, 7F, 16F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.3F))
                .texOffs(111, 146).addBox(-0.2F, -20F, -1.2F, 7F, 2F, 3F, new CubeDeformation(0F, -0.2F, -0.3F))
                .texOffs(132, 146).addBox(-0.2F, -9.35F, -1.25F, 7F, 2F, 3F, new CubeDeformation(-0.1F, -0.35F, -0.45F))
                .texOffs(130, 111).addBox(0.8F, -17.9F, -1.1F, 5F, 8F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(7F, 0F, -11F, 0F, -0.8378F, 0F));
        PartDefinition p_wing_r = p_car.addOrReplaceChild("wing_r", CubeListBuilder.create()
                .texOffs(366, 59).addBox(-6.8F, -19F, -0.7F, 7F, 16F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.3F))
                .texOffs(153, 146).addBox(-6.8F, -20F, -1.2F, 7F, 2F, 3F, new CubeDeformation(0F, -0.2F, -0.3F))
                .texOffs(174, 146).addBox(-6.8F, -9.35F, -1.25F, 7F, 2F, 3F, new CubeDeformation(-0.1F, -0.35F, -0.45F))
                .texOffs(143, 111).addBox(-5.8F, -17.9F, -1.1F, 5F, 8F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(-7F, 0F, -11F, 0F, 0.8378F, 0F));
        PartDefinition p_quiver = p_car.addOrReplaceChild("quiver", CubeListBuilder.create()
                .texOffs(166, 80).addBox(-2F, -10.75F, -2F, 4F, 11F, 4F, new CubeDeformation(-0.3F, -0.25F, -0.3F))
                .texOffs(114, 139).addBox(-2F, -11.3F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(482, 139).addBox(-1.4F, -14.8F, -1.3F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(110, 152).addBox(-1.9F, -15.9F, -1.3F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F))
                .texOffs(487, 139).addBox(0F, -15.5F, -1.4F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(117, 152).addBox(-0.5F, -16.6F, -1.4F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F))
                .texOffs(492, 139).addBox(-0.7F, -16.2F, -0.2F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(124, 152).addBox(-1.2F, -17.3F, -0.2F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F))
                .texOffs(497, 139).addBox(0.4F, -14.8F, 0.2F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(131, 152).addBox(-0.1F, -15.9F, 0.2F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F))
                .texOffs(502, 139).addBox(-1.5F, -15.5F, 0.4F, 1F, 5F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.26F))
                .texOffs(138, 152).addBox(-2F, -16.6F, 0.4F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-9.6F, -4F, -6F, -0.1571F, 0F, 0.0873F));
        PartDefinition p_javelins = p_car.addOrReplaceChild("javelins", CubeListBuilder.create()
                .texOffs(273, 98).addBox(-1.5F, -7F, -2F, 3F, 7F, 4F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(61, 59).addBox(-1.2F, -24F, -1.4F, 1F, 19F, 1F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(229, 152).addBox(-1.2F, -26.7F, -1.4F, 1F, 3F, 1F, new CubeDeformation(0F, -0.1F, -0.25F))
                .texOffs(66, 59).addBox(0.1F, -24.9F, -0.7F, 1F, 19F, 1F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(234, 152).addBox(0.1F, -27.6F, -0.7F, 1F, 3F, 1F, new CubeDeformation(0F, -0.1F, -0.25F))
                .texOffs(71, 59).addBox(-0.9F, -25.8F, 0.4F, 1F, 19F, 1F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(239, 152).addBox(-0.9F, -28.5F, 0.4F, 1F, 3F, 1F, new CubeDeformation(0F, -0.1F, -0.25F)),
                PartPose.offsetAndRotation(9.6F, -4F, -5F, -0.2094F, 0F, -0.0698F));
        PartDefinition p_flag1 = p_car.addOrReplaceChild("flag1", CubeListBuilder.create()
                .texOffs(183, 80).addBox(-0.5F, 0F, -0.3F, 1F, 9F, 5F, new CubeDeformation(-0.25F, 0F, -0.3F)),
                PartPose.offset(-11.8F, -35.4F, 10.2F));
        PartDefinition p_flag2 = p_flag1.addOrReplaceChild("flag2", CubeListBuilder.create()
                .texOffs(196, 80).addBox(-0.5F, -0.4F, -0.3F, 1F, 9F, 5F, new CubeDeformation(-0.26F, -0.4F, -0.3F)),
                PartPose.offset(0F, 0.3F, 4.3F));
        PartDefinition p_flag3 = p_flag2.addOrReplaceChild("flag3", CubeListBuilder.create()
                .texOffs(174, 98).addBox(-0.5F, -0.1F, -0.4F, 1F, 7F, 5F, new CubeDeformation(-0.27F, -0.1F, -0.4F)),
                PartPose.offset(0F, 0.4F, 4.3F));
        PartDefinition p_pole = root.addOrReplaceChild("pole", CubeListBuilder.create()
                .texOffs(5, 0).addBox(-1F, -1F, -27F, 2F, 2F, 28F)
                .texOffs(403, 139).addBox(-1.5F, -1.5F, -27F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.2F, -0.4F))
                .texOffs(417, 146).addBox(-9F, -1F, -2.8F, 18F, 2F, 2F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0F, 9.4F, 8F, 0.1222F, 0F, 0F));
        PartDefinition p_yoke = p_pole.addOrReplaceChild("yoke", CubeListBuilder.create()
                .texOffs(368, 146).addBox(-11F, -1F, -1F, 22F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.1F))
                .texOffs(416, 139).addBox(10F, -1.5F, -1.5F, 2F, 3F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.3F))
                .texOffs(427, 139).addBox(-12F, -1.5F, -1.5F, 2F, 3F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.3F)),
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
                .texOffs(353, 98).addBox(-2F, -2.5F, -2.5F, 4F, 5F, 5F, new CubeDeformation(0F, -0.3F, -0.3F))
                .texOffs(438, 139).addBox(1.7F, -1.5F, -1.5F, 2F, 3F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.2F)),
                PartPose.offset(15F, 12.2F, 17F));
        PartDefinition p_wheel_l_r0 = p_wheel_l.addOrReplaceChild("wheel_l_r0", CubeListBuilder.create()
                .texOffs(328, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(260, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_l_r1 = p_wheel_l.addOrReplaceChild("wheel_l_r1", CubeListBuilder.create()
                .texOffs(347, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(281, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.5236F, 0F, 0F));
        PartDefinition p_wheel_l_r2 = p_wheel_l.addOrReplaceChild("wheel_l_r2", CubeListBuilder.create()
                .texOffs(366, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(302, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.0472F, 0F, 0F));
        PartDefinition p_wheel_l_r3 = p_wheel_l.addOrReplaceChild("wheel_l_r3", CubeListBuilder.create()
                .texOffs(385, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(323, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_wheel_l_r4 = p_wheel_l.addOrReplaceChild("wheel_l_r4", CubeListBuilder.create()
                .texOffs(404, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(344, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.0944F, 0F, 0F));
        PartDefinition p_wheel_l_r5 = p_wheel_l.addOrReplaceChild("wheel_l_r5", CubeListBuilder.create()
                .texOffs(423, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(365, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.618F, 0F, 0F));
        PartDefinition p_wheel_l_r6 = p_wheel_l.addOrReplaceChild("wheel_l_r6", CubeListBuilder.create()
                .texOffs(442, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(386, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.1416F, 0F, 0F));
        PartDefinition p_wheel_l_r7 = p_wheel_l.addOrReplaceChild("wheel_l_r7", CubeListBuilder.create()
                .texOffs(461, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(407, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.6652F, 0F, 0F));
        PartDefinition p_wheel_l_r8 = p_wheel_l.addOrReplaceChild("wheel_l_r8", CubeListBuilder.create()
                .texOffs(480, 121).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(428, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.1888F, 0F, 0F));
        PartDefinition p_wheel_l_r9 = p_wheel_l.addOrReplaceChild("wheel_l_r9", CubeListBuilder.create()
                .texOffs(0, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(449, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_wheel_l_r10 = p_wheel_l.addOrReplaceChild("wheel_l_r10", CubeListBuilder.create()
                .texOffs(19, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(470, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 5.236F, 0F, 0F));
        PartDefinition p_wheel_l_r11 = p_wheel_l.addOrReplaceChild("wheel_l_r11", CubeListBuilder.create()
                .texOffs(38, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(491, 111).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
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
                .texOffs(372, 98).addBox(-2F, -2.5F, -2.5F, 4F, 5F, 5F, new CubeDeformation(-0.1F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.7854F, 0F, 0F));
        PartDefinition p_wheel_l_k0 = p_wheel_l.addOrReplaceChild("wheel_l_k0", CubeListBuilder.create()
                .texOffs(0, 152).addBox(-0.2F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0F, 0F, 0.3491F, 0F, 0F));
        PartDefinition p_wheel_l_k0_0 = p_wheel_l_k0.addOrReplaceChild("wheel_l_k0_0", CubeListBuilder.create()
                .texOffs(351, 152).addBox(-0.3F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.28F)),
                PartPose.offsetAndRotation(4.4F, 0F, 0F, 0F, 0F, -0.1396F));
        PartDefinition p_wheel_l_k0_1 = p_wheel_l_k0_0.addOrReplaceChild("wheel_l_k0_1", CubeListBuilder.create()
                .texOffs(362, 152).addBox(-0.4F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(3.3F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k0_2 = p_wheel_l_k0_1.addOrReplaceChild("wheel_l_k0_2", CubeListBuilder.create()
                .texOffs(439, 152).addBox(-0.05F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.28F)),
                PartPose.offsetAndRotation(3.1F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k0_3 = p_wheel_l_k0_2.addOrReplaceChild("wheel_l_k0_3", CubeListBuilder.create()
                .texOffs(23, 157).addBox(-0.3F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.28F)),
                PartPose.offsetAndRotation(2.8F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k1 = p_wheel_l.addOrReplaceChild("wheel_l_k1", CubeListBuilder.create()
                .texOffs(15, 152).addBox(-0.2F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0F, 0F, 3.4907F, 0F, 0F));
        PartDefinition p_wheel_l_k1_0 = p_wheel_l_k1.addOrReplaceChild("wheel_l_k1_0", CubeListBuilder.create()
                .texOffs(373, 152).addBox(-0.3F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.28F)),
                PartPose.offsetAndRotation(4.4F, 0F, 0F, 0F, 0F, -0.1396F));
        PartDefinition p_wheel_l_k1_1 = p_wheel_l_k1_0.addOrReplaceChild("wheel_l_k1_1", CubeListBuilder.create()
                .texOffs(384, 152).addBox(-0.4F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(3.3F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k1_2 = p_wheel_l_k1_1.addOrReplaceChild("wheel_l_k1_2", CubeListBuilder.create()
                .texOffs(448, 152).addBox(-0.05F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.28F)),
                PartPose.offsetAndRotation(3.1F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_l_k1_3 = p_wheel_l_k1_2.addOrReplaceChild("wheel_l_k1_3", CubeListBuilder.create()
                .texOffs(32, 157).addBox(-0.3F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.28F)),
                PartPose.offsetAndRotation(2.8F, 0F, 0F, 0F, 0F, -0.2618F));
        PartDefinition p_wheel_r = root.addOrReplaceChild("wheel_r", CubeListBuilder.create()
                .texOffs(391, 98).addBox(-2F, -2.5F, -2.5F, 4F, 5F, 5F, new CubeDeformation(0F, -0.3F, -0.3F))
                .texOffs(449, 139).addBox(-3.7F, -1.5F, -1.5F, 2F, 3F, 3F, new CubeDeformation(-0.3F, -0.2F, -0.2F)),
                PartPose.offset(-15F, 12.2F, 17F));
        PartDefinition p_wheel_r_r0 = p_wheel_r.addOrReplaceChild("wheel_r_r0", CubeListBuilder.create()
                .texOffs(57, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(0, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_r_r1 = p_wheel_r.addOrReplaceChild("wheel_r_r1", CubeListBuilder.create()
                .texOffs(76, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(21, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.5236F, 0F, 0F));
        PartDefinition p_wheel_r_r2 = p_wheel_r.addOrReplaceChild("wheel_r_r2", CubeListBuilder.create()
                .texOffs(95, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(42, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.0472F, 0F, 0F));
        PartDefinition p_wheel_r_r3 = p_wheel_r.addOrReplaceChild("wheel_r_r3", CubeListBuilder.create()
                .texOffs(114, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(63, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_wheel_r_r4 = p_wheel_r.addOrReplaceChild("wheel_r_r4", CubeListBuilder.create()
                .texOffs(133, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(84, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.0944F, 0F, 0F));
        PartDefinition p_wheel_r_r5 = p_wheel_r.addOrReplaceChild("wheel_r_r5", CubeListBuilder.create()
                .texOffs(152, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(105, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.618F, 0F, 0F));
        PartDefinition p_wheel_r_r6 = p_wheel_r.addOrReplaceChild("wheel_r_r6", CubeListBuilder.create()
                .texOffs(171, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(126, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.1416F, 0F, 0F));
        PartDefinition p_wheel_r_r7 = p_wheel_r.addOrReplaceChild("wheel_r_r7", CubeListBuilder.create()
                .texOffs(190, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(147, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.6652F, 0F, 0F));
        PartDefinition p_wheel_r_r8 = p_wheel_r.addOrReplaceChild("wheel_r_r8", CubeListBuilder.create()
                .texOffs(209, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(168, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.1888F, 0F, 0F));
        PartDefinition p_wheel_r_r9 = p_wheel_r.addOrReplaceChild("wheel_r_r9", CubeListBuilder.create()
                .texOffs(228, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(189, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_wheel_r_r10 = p_wheel_r.addOrReplaceChild("wheel_r_r10", CubeListBuilder.create()
                .texOffs(247, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(210, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 5.236F, 0F, 0F));
        PartDefinition p_wheel_r_r11 = p_wheel_r.addOrReplaceChild("wheel_r_r11", CubeListBuilder.create()
                .texOffs(266, 130).addBox(-1.5F, -11.05F, -3F, 3F, 2F, 6F, new CubeDeformation(-0.4F, -0.15F, -0.1F))
                .texOffs(231, 121).addBox(-1.5F, -11.75F, -3.5F, 3F, 1F, 7F, new CubeDeformation(-0.2F, -0.05F, -0.35F)),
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
                .texOffs(410, 98).addBox(-2F, -2.5F, -2.5F, 4F, 5F, 5F, new CubeDeformation(-0.1F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.7854F, 0F, 0F));
        PartDefinition p_wheel_r_k0 = p_wheel_r.addOrReplaceChild("wheel_r_k0", CubeListBuilder.create()
                .texOffs(30, 152).addBox(-4.8F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0F, 0F, 0.3491F, 0F, 0F));
        PartDefinition p_wheel_r_k0_0 = p_wheel_r_k0.addOrReplaceChild("wheel_r_k0_0", CubeListBuilder.create()
                .texOffs(395, 152).addBox(-3.7F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.28F)),
                PartPose.offsetAndRotation(-4.4F, 0F, 0F, 0F, 0F, 0.1396F));
        PartDefinition p_wheel_r_k0_1 = p_wheel_r_k0_0.addOrReplaceChild("wheel_r_k0_1", CubeListBuilder.create()
                .texOffs(406, 152).addBox(-3.6F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(-3.3F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k0_2 = p_wheel_r_k0_1.addOrReplaceChild("wheel_r_k0_2", CubeListBuilder.create()
                .texOffs(457, 152).addBox(-2.95F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.28F)),
                PartPose.offsetAndRotation(-3.1F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k0_3 = p_wheel_r_k0_2.addOrReplaceChild("wheel_r_k0_3", CubeListBuilder.create()
                .texOffs(41, 157).addBox(-2.7F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.28F)),
                PartPose.offsetAndRotation(-2.8F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k1 = p_wheel_r.addOrReplaceChild("wheel_r_k1", CubeListBuilder.create()
                .texOffs(45, 152).addBox(-4.8F, -1F, -1F, 5F, 2F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0F, 0F, 3.4907F, 0F, 0F));
        PartDefinition p_wheel_r_k1_0 = p_wheel_r_k1.addOrReplaceChild("wheel_r_k1_0", CubeListBuilder.create()
                .texOffs(417, 152).addBox(-3.7F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.3F, -0.05F, -0.28F)),
                PartPose.offsetAndRotation(-4.4F, 0F, 0F, 0F, 0F, 0.1396F));
        PartDefinition p_wheel_r_k1_1 = p_wheel_r_k1_0.addOrReplaceChild("wheel_r_k1_1", CubeListBuilder.create()
                .texOffs(428, 152).addBox(-3.6F, -1F, -0.5F, 4F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(-3.3F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k1_2 = p_wheel_r_k1_1.addOrReplaceChild("wheel_r_k1_2", CubeListBuilder.create()
                .texOffs(466, 152).addBox(-2.95F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.28F)),
                PartPose.offsetAndRotation(-3.1F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_wheel_r_k1_3 = p_wheel_r_k1_2.addOrReplaceChild("wheel_r_k1_3", CubeListBuilder.create()
                .texOffs(50, 157).addBox(-2.7F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.28F)),
                PartPose.offsetAndRotation(-2.8F, 0F, 0F, 0F, 0F, 0.2618F));
        PartDefinition p_a_body = root.addOrReplaceChild("a_body", CubeListBuilder.create()
                .texOffs(458, 35).addBox(-4.5F, -5.1F, -10.7F, 9F, 10F, 10F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(290, 35).addBox(-5F, -5F, -1.6F, 10F, 9F, 11F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(415, 59).addBox(-4F, 3.8F, -9.8F, 8F, 2F, 15F, new CubeDeformation(-0.3F, -0.4F, 0F))
                .texOffs(76, 59).addBox(-3.5F, -5.6F, -10F, 7F, 1F, 18F)
                .texOffs(311, 98).addBox(-4F, -3.6F, -12.1F, 8F, 8F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.1F))
                .texOffs(178, 59).addBox(-5F, -5.9F, -1F, 10F, 9F, 10F, new CubeDeformation(0F, -0.4F, -0.2F))
                .texOffs(187, 98).addBox(-5.5F, 2.4F, -1F, 11F, 1F, 10F, new CubeDeformation(-0.35F, 0F, -0.05F))
                .texOffs(195, 146).addBox(-4.5F, -2.8F, -12.8F, 9F, 4F, 1F, new CubeDeformation(-0.1F, -0.2F, 0F))
                .texOffs(60, 152).addBox(-1.5F, -2.3F, -13.45F, 3F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F))
                .texOffs(305, 152).addBox(-5F, 0.8F, -12.7F, 10F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.1F))
                .texOffs(458, 146).addBox(-5F, -6.6F, -8.7F, 10F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.1F))
                .texOffs(319, 80).addBox(4.3F, -5.9F, -8.7F, 1F, 11F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(391, 0).addBox(4.55F, -1.25F, -11.8F, 1F, 2F, 21F, new CubeDeformation(-0.15F, -0.45F, -0.2F))
                .texOffs(145, 152).addBox(4.8F, -1.25F, -8.75F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.15F))
                .texOffs(326, 80).addBox(-5.3F, -5.9F, -8.7F, 1F, 11F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(436, 0).addBox(-5.55F, -1.25F, -11.8F, 1F, 2F, 21F, new CubeDeformation(-0.15F, -0.45F, -0.2F))
                .texOffs(152, 152).addBox(-5.8F, -1.25F, -8.75F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.15F))
                .texOffs(69, 152).addBox(-1F, -7.6F, -8.7F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.3F))
                .texOffs(59, 157).addBox(-4F, -7.5F, -8.1F, 1F, 1F, 1F)
                .texOffs(64, 157).addBox(3F, -7.5F, -8.1F, 1F, 1F, 1F),
                PartPose.offset(6.9F, 8.4F, -9F));
        PartDefinition p_a_neck = p_a_body.addOrReplaceChild("a_neck", CubeListBuilder.create()
                .texOffs(293, 59).addBox(-3F, -8.2F, -2.8F, 6F, 11F, 7F, new CubeDeformation(-0.4F, -0.2F, -0.2F))
                .texOffs(0, 98).addBox(-2.5F, -13.4F, -2.3F, 5F, 6F, 6F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(39, 59).addBox(-1F, -14.9F, 2.8F, 2F, 17F, 3F, new CubeDeformation(-0.1F, -0.3F, -0.2F))
                .texOffs(385, 59).addBox(1.3F, -13.6F, 0.4F, 2F, 13F, 5F, new CubeDeformation(-0.4F, -0.16F, -0.4F))
                .texOffs(473, 130).addBox(-3F, -3.25F, 1.8F, 6F, 3F, 3F, new CubeDeformation(-0.06F, -0.05F, -0.2F))
                .texOffs(492, 130).addBox(-3F, -6.15F, 1.7F, 6F, 3F, 3F, new CubeDeformation(-0.22F, -0.05F, -0.2F))
                .texOffs(0, 139).addBox(-3F, -9.05F, 1.6F, 6F, 3F, 3F, new CubeDeformation(-0.34F, -0.05F, -0.2F))
                .texOffs(19, 139).addBox(-3F, -11.95F, 1.5F, 6F, 3F, 3F, new CubeDeformation(-0.46F, -0.05F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2F, -9.6F, 0.4712F, 0F, 0F));
        PartDefinition p_a_head = p_a_neck.addOrReplaceChild("a_head", CubeListBuilder.create()
                .texOffs(347, 80).addBox(-3F, -2.6F, -4.6F, 6F, 5F, 7F, new CubeDeformation(-0.3F, 0F, -0.4F))
                .texOffs(88, 111).addBox(-2.5F, -2.2F, -8.6F, 5F, 4F, 5F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(285, 130).addBox(-2F, -2.15F, -11.6F, 4F, 4F, 4F, new CubeDeformation(-0.1F, -0.25F, -0.4F))
                .texOffs(353, 130).addBox(-1.5F, -3.9F, -3.2F, 3F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.2F))
                .texOffs(159, 152).addBox(2.175F, -1.85F, -3.95F, 1F, 2F, 2F, new CubeDeformation(-0.225F, -0.35F, -0.25F))
                .texOffs(166, 152).addBox(-3.175F, -1.85F, -3.95F, 1F, 2F, 2F, new CubeDeformation(-0.225F, -0.35F, -0.25F))
                .texOffs(455, 98).addBox(-2F, -3.25F, -8F, 4F, 1F, 8F, new CubeDeformation(-0.1F, -0.15F, 0F))
                .texOffs(302, 130).addBox(-0.5F, -3.8F, -7.6F, 1F, 1F, 7F, new CubeDeformation(-0.05F, -0.2F, 0F))
                .texOffs(244, 152).addBox(-0.5F, -5.8F, -1.8F, 1F, 3F, 1F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(401, 80).addBox(1.95F, -1.45F, -9.8F, 1F, 1F, 11F, new CubeDeformation(-0.35F, -0.05F, -0.36F))
                .texOffs(173, 152).addBox(2F, -1.25F, -9.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.35F))
                .texOffs(426, 80).addBox(-2.95F, -1.45F, -9.8F, 1F, 1F, 11F, new CubeDeformation(-0.35F, -0.05F, -0.36F))
                .texOffs(180, 152).addBox(-3F, -1.25F, -9.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.35F))
                .texOffs(257, 146).addBox(-1F, -8.2F, -2.2F, 2F, 3F, 2F, new CubeDeformation(-0.2F, 0.04F, -0.2F))
                .texOffs(460, 139).addBox(-1F, -8F, -1F, 2F, 3F, 3F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, -12.4F, 0.8F, 0.0698F, 0F, 0F));
        PartDefinition p_a_ear_l = p_a_head.addOrReplaceChild("a_ear_l", CubeListBuilder.create()
                .texOffs(275, 146).addBox(-1F, -3.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(69, 157).addBox(-0.5F, -3.9F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(1.6F, -2.4F, 1F, -0.1396F, 0F, 0.2094F));
        PartDefinition p_a_ear_r = p_a_head.addOrReplaceChild("a_ear_r", CubeListBuilder.create()
                .texOffs(282, 146).addBox(-1F, -3.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(74, 157).addBox(-0.5F, -3.9F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(-1.6F, -2.4F, 1F, -0.1396F, 0F, -0.2094F));
        PartDefinition p_a_jaw = p_a_head.addOrReplaceChild("a_jaw", CubeListBuilder.create()
                .texOffs(0, 111).addBox(-2F, -0.5F, -7.1F, 4F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.1F)),
                PartPose.offset(0F, 1.8F, -3.6F));
        PartDefinition p_a_rein_a = p_a_neck.addOrReplaceChild("a_rein_a", CubeListBuilder.create()
                .texOffs(34, 80).addBox(-0.5F, -0.5F, -0.1618F, 1F, 1F, 15F, new CubeDeformation(-0.3F, -0.25F, -0.1618F)),
                PartPose.offsetAndRotation(-3F, -12.05F, -7.9F, -0.6179F, -0.0418F, 0F));
        PartDefinition p_a_rein_b = p_a_neck.addOrReplaceChild("a_rein_b", CubeListBuilder.create()
                .texOffs(67, 80).addBox(-0.5F, -0.5F, -0.1618F, 1F, 1F, 15F, new CubeDeformation(-0.3F, -0.25F, -0.1618F)),
                PartPose.offsetAndRotation(3F, -12.05F, -7.9F, -0.6179F, 0.0418F, 0F));
        PartDefinition p_a_tail = p_a_body.addOrReplaceChild("a_tail", CubeListBuilder.create()
                .texOffs(429, 98).addBox(-1.5F, -0.6F, -0.4F, 3F, 7F, 3F),
                PartPose.offsetAndRotation(0F, -4F, 9F, 0.4189F, 0F, 0F));
        PartDefinition p_a_tail2 = p_a_tail.addOrReplaceChild("a_tail2", CubeListBuilder.create()
                .texOffs(46, 98).addBox(-2F, -0.4F, -1.2F, 4F, 8F, 4F, new CubeDeformation(-0.1F, -0.2F, -0.3F))
                .texOffs(447, 130).addBox(-1.5F, 6.5F, -0.8F, 3F, 4F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6F, 0.6F, -0.1745F, 0F, 0F));
        PartDefinition p_a_fl = root.addOrReplaceChild("a_fl", CubeListBuilder.create()
                .texOffs(63, 98).addBox(-2F, -2.4F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offset(9.8F, 11F, -17.4F));
        PartDefinition p_a_fl_shin = p_a_fl.addOrReplaceChild("a_fl_shin", CubeListBuilder.create()
                .texOffs(156, 111).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.2F));
        PartDefinition p_a_fl_hoof = p_a_fl_shin.addOrReplaceChild("a_fl_hoof", CubeListBuilder.create()
                .texOffs(131, 139).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(148, 139).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_a_fr = root.addOrReplaceChild("a_fr", CubeListBuilder.create()
                .texOffs(80, 98).addBox(-2F, -2.4F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offset(4F, 11F, -17.4F));
        PartDefinition p_a_fr_shin = p_a_fr.addOrReplaceChild("a_fr_shin", CubeListBuilder.create()
                .texOffs(169, 111).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.2F));
        PartDefinition p_a_fr_hoof = p_a_fr_shin.addOrReplaceChild("a_fr_hoof", CubeListBuilder.create()
                .texOffs(165, 139).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(182, 139).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_a_hl = root.addOrReplaceChild("a_hl", CubeListBuilder.create()
                .texOffs(209, 80).addBox(-2F, -3.8F, -2.5F, 4F, 8F, 5F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(387, 130).addBox(-1.5F, 3F, -1.6F, 3F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(9.8F, 11F, -2.6F));
        PartDefinition p_a_hl_shin = p_a_hl.addOrReplaceChild("a_hl_shin", CubeListBuilder.create()
                .texOffs(182, 111).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.6F));
        PartDefinition p_a_hl_hoof = p_a_hl_shin.addOrReplaceChild("a_hl_hoof", CubeListBuilder.create()
                .texOffs(199, 139).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(216, 139).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_a_hr = root.addOrReplaceChild("a_hr", CubeListBuilder.create()
                .texOffs(228, 80).addBox(-2F, -3.8F, -2.5F, 4F, 8F, 5F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(402, 130).addBox(-1.5F, 3F, -1.6F, 3F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(4F, 11F, -2.6F));
        PartDefinition p_a_hr_shin = p_a_hr.addOrReplaceChild("a_hr_shin", CubeListBuilder.create()
                .texOffs(195, 111).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.6F));
        PartDefinition p_a_hr_hoof = p_a_hr_shin.addOrReplaceChild("a_hr_hoof", CubeListBuilder.create()
                .texOffs(233, 139).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(250, 139).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_b_body = root.addOrReplaceChild("b_body", CubeListBuilder.create()
                .texOffs(0, 59).addBox(-4.5F, -5.1F, -10.7F, 9F, 10F, 10F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(333, 35).addBox(-5F, -5F, -1.6F, 10F, 9F, 11F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(462, 59).addBox(-4F, 3.8F, -9.8F, 8F, 2F, 15F, new CubeDeformation(-0.3F, -0.4F, 0F))
                .texOffs(127, 59).addBox(-3.5F, -5.6F, -10F, 7F, 1F, 18F)
                .texOffs(332, 98).addBox(-4F, -3.6F, -12.1F, 8F, 8F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.1F))
                .texOffs(219, 59).addBox(-5F, -5.9F, -1F, 10F, 9F, 10F, new CubeDeformation(0F, -0.4F, -0.2F))
                .texOffs(230, 98).addBox(-5.5F, 2.4F, -1F, 11F, 1F, 10F, new CubeDeformation(-0.35F, 0F, -0.05F))
                .texOffs(216, 146).addBox(-4.5F, -2.8F, -12.8F, 9F, 4F, 1F, new CubeDeformation(-0.1F, -0.2F, 0F))
                .texOffs(78, 152).addBox(-1.5F, -2.3F, -13.45F, 3F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F))
                .texOffs(328, 152).addBox(-5F, 0.8F, -12.7F, 10F, 2F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.1F))
                .texOffs(483, 146).addBox(-5F, -6.6F, -8.7F, 10F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.1F))
                .texOffs(333, 80).addBox(4.3F, -5.9F, -8.7F, 1F, 11F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(0, 35).addBox(4.55F, -1.25F, -11.8F, 1F, 2F, 21F, new CubeDeformation(-0.15F, -0.45F, -0.2F))
                .texOffs(187, 152).addBox(4.8F, -1.25F, -8.75F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.15F))
                .texOffs(340, 80).addBox(-5.3F, -5.9F, -8.7F, 1F, 11F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(45, 35).addBox(-5.55F, -1.25F, -11.8F, 1F, 2F, 21F, new CubeDeformation(-0.15F, -0.45F, -0.2F))
                .texOffs(194, 152).addBox(-5.8F, -1.25F, -8.75F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.15F, -0.15F))
                .texOffs(87, 152).addBox(-1F, -7.6F, -8.7F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.4F, -0.3F))
                .texOffs(79, 157).addBox(-4F, -7.5F, -8.1F, 1F, 1F, 1F)
                .texOffs(84, 157).addBox(3F, -7.5F, -8.1F, 1F, 1F, 1F),
                PartPose.offset(-6.9F, 8.4F, -9F));
        PartDefinition p_b_neck = p_b_body.addOrReplaceChild("b_neck", CubeListBuilder.create()
                .texOffs(320, 59).addBox(-3F, -8.2F, -2.8F, 6F, 11F, 7F, new CubeDeformation(-0.4F, -0.2F, -0.2F))
                .texOffs(23, 98).addBox(-2.5F, -13.4F, -2.3F, 5F, 6F, 6F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(50, 59).addBox(-1F, -14.9F, 2.8F, 2F, 17F, 3F, new CubeDeformation(-0.1F, -0.3F, -0.2F))
                .texOffs(400, 59).addBox(1.3F, -13.6F, 0.4F, 2F, 13F, 5F, new CubeDeformation(-0.4F, -0.16F, -0.4F))
                .texOffs(38, 139).addBox(-3F, -3.25F, 1.8F, 6F, 3F, 3F, new CubeDeformation(-0.06F, -0.05F, -0.2F))
                .texOffs(57, 139).addBox(-3F, -6.15F, 1.7F, 6F, 3F, 3F, new CubeDeformation(-0.22F, -0.05F, -0.2F))
                .texOffs(76, 139).addBox(-3F, -9.05F, 1.6F, 6F, 3F, 3F, new CubeDeformation(-0.34F, -0.05F, -0.2F))
                .texOffs(95, 139).addBox(-3F, -11.95F, 1.5F, 6F, 3F, 3F, new CubeDeformation(-0.46F, -0.05F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2F, -9.6F, 0.4712F, 0F, 0F));
        PartDefinition p_b_head = p_b_neck.addOrReplaceChild("b_head", CubeListBuilder.create()
                .texOffs(374, 80).addBox(-3F, -2.6F, -4.6F, 6F, 5F, 7F, new CubeDeformation(-0.3F, 0F, -0.4F))
                .texOffs(109, 111).addBox(-2.5F, -2.2F, -8.6F, 5F, 4F, 5F, new CubeDeformation(-0.3F, 0F, -0.2F))
                .texOffs(319, 130).addBox(-2F, -2.15F, -11.6F, 4F, 4F, 4F, new CubeDeformation(-0.1F, -0.25F, -0.4F))
                .texOffs(370, 130).addBox(-1.5F, -3.9F, -3.2F, 3F, 2F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.2F))
                .texOffs(201, 152).addBox(2.175F, -1.85F, -3.95F, 1F, 2F, 2F, new CubeDeformation(-0.225F, -0.35F, -0.25F))
                .texOffs(208, 152).addBox(-3.175F, -1.85F, -3.95F, 1F, 2F, 2F, new CubeDeformation(-0.225F, -0.35F, -0.25F))
                .texOffs(480, 98).addBox(-2F, -3.25F, -8F, 4F, 1F, 8F, new CubeDeformation(-0.1F, -0.15F, 0F))
                .texOffs(336, 130).addBox(-0.5F, -3.8F, -7.6F, 1F, 1F, 7F, new CubeDeformation(-0.05F, -0.2F, 0F))
                .texOffs(249, 152).addBox(-0.5F, -5.8F, -1.8F, 1F, 3F, 1F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(451, 80).addBox(1.95F, -1.45F, -9.8F, 1F, 1F, 11F, new CubeDeformation(-0.35F, -0.05F, -0.36F))
                .texOffs(215, 152).addBox(2F, -1.25F, -9.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.35F))
                .texOffs(476, 80).addBox(-2.95F, -1.45F, -9.8F, 1F, 1F, 11F, new CubeDeformation(-0.35F, -0.05F, -0.36F))
                .texOffs(222, 152).addBox(-3F, -1.25F, -9.75F, 1F, 2F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.35F))
                .texOffs(266, 146).addBox(-1F, -8.2F, -2.2F, 2F, 3F, 2F, new CubeDeformation(-0.2F, 0.04F, -0.2F))
                .texOffs(471, 139).addBox(-1F, -8F, -1F, 2F, 3F, 3F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, -12.4F, 0.8F, 0.0698F, 0F, 0F));
        PartDefinition p_b_ear_l = p_b_head.addOrReplaceChild("b_ear_l", CubeListBuilder.create()
                .texOffs(289, 146).addBox(-1F, -3.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(89, 157).addBox(-0.5F, -3.9F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(1.6F, -2.4F, 1F, -0.1396F, 0F, 0.2094F));
        PartDefinition p_b_ear_r = p_b_head.addOrReplaceChild("b_ear_r", CubeListBuilder.create()
                .texOffs(296, 146).addBox(-1F, -3.4F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(94, 157).addBox(-0.5F, -3.9F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(-1.6F, -2.4F, 1F, -0.1396F, 0F, -0.2094F));
        PartDefinition p_b_jaw = p_b_head.addOrReplaceChild("b_jaw", CubeListBuilder.create()
                .texOffs(23, 111).addBox(-2F, -0.5F, -7.1F, 4F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.1F)),
                PartPose.offset(0F, 1.8F, -3.6F));
        PartDefinition p_b_rein_a = p_b_neck.addOrReplaceChild("b_rein_a", CubeListBuilder.create()
                .texOffs(100, 80).addBox(-0.5F, -0.5F, -0.1618F, 1F, 1F, 15F, new CubeDeformation(-0.3F, -0.25F, -0.1618F)),
                PartPose.offsetAndRotation(-3F, -12.05F, -7.9F, -0.6179F, -0.0418F, 0F));
        PartDefinition p_b_rein_b = p_b_neck.addOrReplaceChild("b_rein_b", CubeListBuilder.create()
                .texOffs(133, 80).addBox(-0.5F, -0.5F, -0.1618F, 1F, 1F, 15F, new CubeDeformation(-0.3F, -0.25F, -0.1618F)),
                PartPose.offsetAndRotation(3F, -12.05F, -7.9F, -0.6179F, 0.0418F, 0F));
        PartDefinition p_b_tail = p_b_body.addOrReplaceChild("b_tail", CubeListBuilder.create()
                .texOffs(442, 98).addBox(-1.5F, -0.6F, -0.4F, 3F, 7F, 3F),
                PartPose.offsetAndRotation(0F, -4F, 9F, 0.4189F, 0F, 0F));
        PartDefinition p_b_tail2 = p_b_tail.addOrReplaceChild("b_tail2", CubeListBuilder.create()
                .texOffs(97, 98).addBox(-2F, -0.4F, -1.2F, 4F, 8F, 4F, new CubeDeformation(-0.1F, -0.2F, -0.3F))
                .texOffs(460, 130).addBox(-1.5F, 6.5F, -0.8F, 3F, 4F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6F, 0.6F, -0.1745F, 0F, 0F));
        PartDefinition p_b_fl = root.addOrReplaceChild("b_fl", CubeListBuilder.create()
                .texOffs(114, 98).addBox(-2F, -2.4F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offset(-4F, 11F, -17.4F));
        PartDefinition p_b_fl_shin = p_b_fl.addOrReplaceChild("b_fl_shin", CubeListBuilder.create()
                .texOffs(208, 111).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.2F));
        PartDefinition p_b_fl_hoof = p_b_fl_shin.addOrReplaceChild("b_fl_hoof", CubeListBuilder.create()
                .texOffs(267, 139).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(284, 139).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_b_fr = root.addOrReplaceChild("b_fr", CubeListBuilder.create()
                .texOffs(131, 98).addBox(-2F, -2.4F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offset(-9.8F, 11F, -17.4F));
        PartDefinition p_b_fr_shin = p_b_fr.addOrReplaceChild("b_fr_shin", CubeListBuilder.create()
                .texOffs(221, 111).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.2F));
        PartDefinition p_b_fr_hoof = p_b_fr_shin.addOrReplaceChild("b_fr_hoof", CubeListBuilder.create()
                .texOffs(301, 139).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(318, 139).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_b_hl = root.addOrReplaceChild("b_hl", CubeListBuilder.create()
                .texOffs(247, 80).addBox(-2F, -3.8F, -2.5F, 4F, 8F, 5F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(417, 130).addBox(-1.5F, 3F, -1.6F, 3F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(-4F, 11F, -2.6F));
        PartDefinition p_b_hl_shin = p_b_hl.addOrReplaceChild("b_hl_shin", CubeListBuilder.create()
                .texOffs(234, 111).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.6F));
        PartDefinition p_b_hl_hoof = p_b_hl_shin.addOrReplaceChild("b_hl_hoof", CubeListBuilder.create()
                .texOffs(335, 139).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(352, 139).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        PartDefinition p_b_hr = root.addOrReplaceChild("b_hr", CubeListBuilder.create()
                .texOffs(266, 80).addBox(-2F, -3.8F, -2.5F, 4F, 8F, 5F, new CubeDeformation(-0.1F, -0.4F, 0F))
                .texOffs(432, 130).addBox(-1.5F, 3F, -1.6F, 3F, 3F, 4F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(-9.8F, 11F, -2.6F));
        PartDefinition p_b_hr_shin = p_b_hr.addOrReplaceChild("b_hr_shin", CubeListBuilder.create()
                .texOffs(247, 111).addBox(-1.5F, -0.7F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.25F, -0.2F, -0.2F)),
                PartPose.offset(0F, 5.2F, 0.6F));
        PartDefinition p_b_hr_hoof = p_b_hr_shin.addOrReplaceChild("b_hr_hoof", CubeListBuilder.create()
                .texOffs(369, 139).addBox(-2F, -0.9F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(386, 139).addBox(-2F, 1F, -2.15F, 4F, 2F, 4F, new CubeDeformation(-0.45F, 0F, -0.25F)),
                PartPose.offset(0F, 4.8F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
