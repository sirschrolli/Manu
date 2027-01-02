package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie Manuels des Dungeon Masters (3.2.8): Mantel, Umhang, Spitzhut, Regelwerk (book) in der linken Hand, schwebender Zwanzigseiter (die); nur im Kampf sichtbar: der Spielleiterschirm (screen mit screen_left und screen_right).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class DungeonMasterGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private DungeonMasterGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(75, 41).addBox(-4F, -3F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.25F, 0F, 0F))
                .texOffs(46, 41).addBox(-4F, -2.125F, -3F, 8F, 2F, 6F, new CubeDeformation(0F, -0.125F, -0.25F))
                .texOffs(71, 51).addBox(-1.5F, -2.65F, -3.3F, 3F, 3F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.2F)),
                PartPose.offset(0F, 9F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(182, 0).addBox(-4.5F, -10F, -3F, 9F, 10F, 6F, new CubeDeformation(-0.25F, 0F, -0.4F))
                .texOffs(15, 41).addBox(-4.5F, -10.6F, -3F, 9F, 2F, 6F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(26, 51).addBox(-1.5F, -11.375F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.25F, -0.375F, -0.25F))
                .texOffs(236, 25).addBox(-4.65F, -12.9F, -1.9F, 1F, 3F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F))
                .texOffs(0, 41).addBox(3.65F, -12.9F, -1.9F, 1F, 3F, 6F, new CubeDeformation(-0.05F, -0.1F, -0.3F)),
                PartPose.offset(0F, -3F, 0F));
        PartDefinition p_collar = p_chest.addOrReplaceChild("collar", CubeListBuilder.create()
                .texOffs(194, 41).addBox(-5F, -5F, -0.1F, 10F, 5F, 1F, new CubeDeformation(-0.25F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -10.2F, 3.6F, -0.2443F, 0F, 0F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(213, 0).addBox(-3.5F, -8F, -3.5F, 7F, 8F, 7F)
                .texOffs(80, 51).addBox(-1F, -4.2F, -4.25F, 2F, 2F, 1F, new CubeDeformation(-0.4F, 0F, -0.15F))
                .texOffs(39, 51).addBox(-1F, -0.8F, -4.1F, 2F, 3F, 2F, new CubeDeformation(0F, -0.2F, -0.4F))
                .texOffs(57, 51).addBox(-3.8F, -5.6F, -2.2F, 1F, 3F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(64, 51).addBox(2.8F, -5.6F, -2.2F, 1F, 3F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.2F)),
                PartPose.offset(0F, -10.75F, 0F));
        PartDefinition p_hat = p_head.addOrReplaceChild("hat", CubeListBuilder.create()
                .texOffs(121, 0).addBox(-7.5F, -0.875F, -7.5F, 15F, 1F, 15F, new CubeDeformation(0F, -0.125F, 0F))
                .texOffs(13, 25).addBox(-4F, -4.5F, -4F, 8F, 4F, 8F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(63, 25).addBox(-4.5F, -2.275F, -4.5F, 9F, 2F, 9F, new CubeDeformation(-0.3F, -0.375F, -0.3F))
                .texOffs(87, 51).addBox(-1F, -2.3F, -4.8F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.25F)),
                PartPose.offsetAndRotation(0F, -7.5F, 0F, -0.0698F, 0F, 0.0873F));
        PartDefinition p_hat_mid = p_hat.addOrReplaceChild("hat_mid", CubeListBuilder.create()
                .texOffs(169, 25).addBox(-3F, -3.75F, -3F, 6F, 4F, 6F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, -4.25F, 0F, -0.2793F, 0F, 0F));
        PartDefinition p_hat_tip = p_hat_mid.addOrReplaceChild("hat_tip", CubeListBuilder.create()
                .texOffs(136, 41).addBox(-2F, -3F, -2F, 4F, 3F, 4F)
                .texOffs(48, 51).addBox(-1F, -5.375F, -1F, 2F, 3F, 2F, new CubeDeformation(0F, -0.375F, 0F))
                .texOffs(94, 51).addBox(-0.5F, -5.9F, -0.5F, 1F, 1F, 1F),
                PartPose.offsetAndRotation(0F, -3.5F, 0.3F, -0.6632F, 0F, 0F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(135, 25).addBox(-2F, -1.75F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.25F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(-5F, -8.75F, 0F, 0F, 0F, 0.0873F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(153, 41).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(194, 25).addBox(-2.5F, 1.9F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(0, 51).addBox(-1.5F, 4.7F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.35F, -0.1F, -0.2F)),
                PartPose.offsetAndRotation(0F, 5F, 0F, -0.2443F, 0F, 0F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(152, 25).addBox(-2F, -1.75F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.25F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(5F, -8.75F, 0F, 0F, 0F, -0.0873F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(170, 41).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(215, 25).addBox(-2.5F, 1.9F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(13, 51).addBox(-1.5F, 4.7F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.35F, -0.1F, -0.2F)),
                PartPose.offsetAndRotation(0F, 5F, 0F, -0.2443F, 0F, 0F));
        PartDefinition p_book = p_left_forearm.addOrReplaceChild("book", CubeListBuilder.create()
                .texOffs(46, 25).addBox(-0.7F, -3.5F, -4.2F, 3F, 7F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(187, 41).addBox(-0.2F, -3F, -4.75F, 2F, 6F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.3F)),
                PartPose.offsetAndRotation(0.4F, 6.6F, -0.6F, 0F, 0.9599F, 0F));
        PartDefinition p_cape = p_chest.addOrReplaceChild("cape", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5F, -0.25F, -0.2F, 10F, 23F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(0F, -9.6F, 2.6F, 0.1047F, 0F, 0F));
        PartDefinition p_robe = p_body.addOrReplaceChild("robe", CubeListBuilder.create()
                .texOffs(23, 0).addBox(-4.5F, -0.5F, -3F, 9F, 13F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(100, 25).addBox(-5F, 11F, -3.5F, 10F, 4F, 7F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(242, 0).addBox(-1.5F, 0F, -1.5F, 3F, 12F, 3F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(217, 41).addBox(-1.5F, 12.5F, -3.9F, 3F, 2F, 4F),
                PartPose.offset(-1.9F, 0.5F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 25).addBox(-1.5F, 0F, -1.5F, 3F, 12F, 3F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(232, 41).addBox(-1.5F, 12.5F, -3.9F, 3F, 2F, 4F),
                PartPose.offset(1.9F, 0.5F, 0F));
        PartDefinition p_die = root.addOrReplaceChild("die", CubeListBuilder.create()
                .texOffs(102, 41).addBox(-2F, -2F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offset(-8.5F, -2.5F, -1F));
        PartDefinition p_die_twist = p_die.addOrReplaceChild("die_twist", CubeListBuilder.create()
                .texOffs(119, 41).addBox(-2F, -2F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.6109F, 0.7854F, 0F));
        PartDefinition p_screen = root.addOrReplaceChild("screen", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-5.5F, -16F, -0.2F, 11F, 16F, 1F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offset(0F, 24F, -10F));
        PartDefinition p_screen_left = p_screen.addOrReplaceChild("screen_left", CubeListBuilder.create()
                .texOffs(79, 0).addBox(0F, -16F, -0.2F, 9F, 16F, 1F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(5.5F, 0F, 0F, 0F, -0.6632F, 0F));
        PartDefinition p_screen_right = p_screen.addOrReplaceChild("screen_right", CubeListBuilder.create()
                .texOffs(100, 0).addBox(-9F, -16F, -0.2F, 9F, 16F, 1F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(-5.5F, 0F, 0F, 0F, 0.6632F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
