package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Wahrsagerin (3.6.1) auf dem Menschen-Skelett: Kopf mit Ohrringen (head), Locken als Überlage (hat), Kopftuch mit Knoten und zwei Enden (scarf, scarf_knot, scarf_tail_<l/r>), Münzband über der Stirn (coins), lange Haare (long_hair), Bluse mit Schärpe und Quaste (body), Fransentuch (shawl), Rock in zwei Lagen (skirt), Arme mit Puffärmeln und Armreifen (<seite>_arm), Beine (<seite>_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class FortuneTellerGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private FortuneTellerGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(37, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F)
                .texOffs(112, 56).addBox(4.2F, -3.8F, -1.2F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.4F, -0.2F))
                .texOffs(117, 56).addBox(-5.2F, -3.8F, -1.2F, 1F, 3F, 1F, new CubeDeformation(-0.25F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hat = p_head.addOrReplaceChild("hat", CubeListBuilder.create()
                .texOffs(70, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_scarf = p_head.addOrReplaceChild("scarf", CubeListBuilder.create()
                .texOffs(34, 17).addBox(-5F, -9.2F, -4.95F, 10F, 4F, 10F, new CubeDeformation(-0.3F, -0.3F, -0.31F))
                .texOffs(34, 34).addBox(-5F, -5.85F, -0.15F, 10F, 5F, 5F, new CubeDeformation(-0.26F, -0.15F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_scarf_knot = p_scarf.addOrReplaceChild("scarf_knot", CubeListBuilder.create()
                .texOffs(94, 56).addBox(-1.5F, -1.5F, -0.55F, 3F, 3F, 2F, new CubeDeformation(0F, -0.3F, -0.15F)),
                PartPose.offset(0F, -2.4F, 4.6F));
        PartDefinition p_scarf_tail_l = p_scarf_knot.addOrReplaceChild("scarf_tail_l", CubeListBuilder.create()
                .texOffs(34, 46).addBox(-1F, -0.25F, -0.5F, 2F, 7F, 1F, new CubeDeformation(-0.1F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(1F, 0.9F, 0.7F, 0.0873F, 0F, 0.1222F));
        PartDefinition p_scarf_tail_r = p_scarf_knot.addOrReplaceChild("scarf_tail_r", CubeListBuilder.create()
                .texOffs(41, 46).addBox(-1F, -0.25F, -0.5F, 2F, 7F, 1F, new CubeDeformation(-0.1F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(-1F, 0.9F, 0.7F, 0.0873F, 0F, -0.1222F));
        PartDefinition p_coins = p_head.addOrReplaceChild("coins", CubeListBuilder.create()
                .texOffs(122, 56).addBox(-3.9F, -0.075F, -0.55F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.075F, -0.35F))
                .texOffs(0, 63).addBox(-2.77F, 0.175F, -0.55F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.075F, -0.35F))
                .texOffs(5, 63).addBox(-1.64F, -0.075F, -0.55F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.075F, -0.35F))
                .texOffs(10, 63).addBox(-0.51F, 0.175F, -0.55F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.075F, -0.35F))
                .texOffs(15, 63).addBox(0.62F, -0.075F, -0.55F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.075F, -0.35F))
                .texOffs(20, 63).addBox(1.75F, 0.175F, -0.55F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.075F, -0.35F))
                .texOffs(25, 63).addBox(2.88F, -0.075F, -0.55F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.075F, -0.35F)),
                PartPose.offset(0F, -5.6F, -4.75F));
        PartDefinition p_long_hair = p_head.addOrReplaceChild("long_hair", CubeListBuilder.create()
                .texOffs(106, 17).addBox(-4.5F, 0F, -0.6F, 9F, 10F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, -1.4F, 4.3F, -0.1396F, 0F, 0F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(103, 0).addBox(-4F, 0F, -2F, 8F, 12F, 4F)
                .texOffs(48, 46).addBox(-4.5F, 8.3F, -2.5F, 9F, 2F, 5F, new CubeDeformation(-0.15F, -0.1F, -0.15F))
                .texOffs(105, 56).addBox(2.3F, 9.4F, -2.95F, 2F, 4F, 1F, new CubeDeformation(-0.26F, -0.2F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shawl = p_body.addOrReplaceChild("shawl", CubeListBuilder.create()
                .texOffs(65, 34).addBox(-4.5F, -0.6F, -3F, 9F, 4F, 6F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(96, 34).addBox(-4.5F, 3.4F, 1.85F, 9F, 8F, 1F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(76, 56).addBox(-4.7F, 3.3F, -3F, 3F, 5F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.25F))
                .texOffs(85, 56).addBox(1.7F, 3.3F, -3F, 3F, 5F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_skirt = p_body.addOrReplaceChild("skirt", CubeListBuilder.create()
                .texOffs(75, 17).addBox(-4.5F, 9.75F, -3F, 9F, 7F, 6F, new CubeDeformation(0F, -0.25F, -0.3F))
                .texOffs(0, 0).addBox(-5.5F, 15.25F, -3.5F, 11F, 9F, 7F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-3F, -2F, -2F, 4F, 7F, 4F, new CubeDeformation(0.35F))
                .texOffs(0, 46).addBox(-3F, 5F, -2F, 4F, 5F, 4F)
                .texOffs(42, 56).addBox(-3F, 10F, -2F, 4F, 2F, 4F)
                .texOffs(77, 46).addBox(-3.5F, 7.5F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(98, 46).addBox(-3.5F, 8.7F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offset(-5F, 2F, 0F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-2F, 0F, -2F, 4F, 12F, 4F),
                PartPose.offset(-1.9F, 12F, 0F));
        PartDefinition p_left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(17, 34).addBox(-1F, -2F, -2F, 4F, 7F, 4F, new CubeDeformation(0.35F))
                .texOffs(17, 46).addBox(-1F, 5F, -2F, 4F, 5F, 4F)
                .texOffs(59, 56).addBox(-1F, 10F, -2F, 4F, 2F, 4F)
                .texOffs(0, 56).addBox(-1.5F, 7.5F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.2F, -0.1F, -0.2F))
                .texOffs(21, 56).addBox(-1.5F, 8.7F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offset(5F, 2F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(17, 17).addBox(-2F, 0F, -2F, 4F, 12F, 4F),
                PartPose.offset(1.9F, 12F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
