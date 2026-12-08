package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Kobolds (3.4.2): gebeugter Leib mit Kittel, Kragen und Arschleder (body), Strick (strap), Kopf mit Fledermausohren (head, <seite>_ear) und Zipfelmütze mit Glöckchen (cap, cap_tip, cap_mid, cap_end), Arme (<seite>_arm, <seite>_forearm) mit Spitzhacke rechts (pick) und Fackel links (torch mit torch_fire, torch_soul, torch_copper), Beine (<seite>_leg, <seite>_shin), Diebessack (sack), Schwanz (tail, tail_end).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class KoboldGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private KoboldGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(58, 0).addBox(-2.5F, -5F, -2F, 5F, 5F, 4F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(49, 12).addBox(-3F, -0.75F, -2F, 6F, 2F, 4F, new CubeDeformation(-0.25F, -0.25F, 0F))
                .texOffs(13, 21).addBox(-3F, -1.75F, -2F, 6F, 1F, 4F, new CubeDeformation(-0.25F, -0.25F, 0F))
                .texOffs(26, 12).addBox(-3F, -5.75F, -2.5F, 6F, 2F, 5F, new CubeDeformation(0F, -0.25F, -0.25F))
                .texOffs(86, 28).addBox(0.5F, -1.5F, -2.75F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(95, 21).addBox(-2.5F, 0F, 1.5F, 5F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, 18.75F, 0.3F, 0.2094F, 0F, 0F));
        PartDefinition p_strap = p_body.addOrReplaceChild("strap", CubeListBuilder.create()
                .texOffs(21, 12).addBox(-0.5F, -3.5F, -0.75F, 1F, 7F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, -2.5F, -1.75F, 0F, 0F, -0.6981F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -5F, -3.25F, 7F, 5F, 6F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(121, 28).addBox(-0.5F, -3.125F, -3.875F, 1F, 2F, 1F, new CubeDeformation(0F, -0.375F, -0.125F)),
                PartPose.offsetAndRotation(0F, -5.25F, -0.25F, -0.2094F, 0F, 0F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(102, 12).addBox(-4.75F, -3.5F, -0.5F, 5F, 5F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(-3.25F, -2.75F, -0.5F, 0F, 0.3491F, 0.4189F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(115, 12).addBox(-0.25F, -3.5F, -0.5F, 5F, 5F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(3.25F, -2.75F, -0.5F, 0F, -0.3491F, -0.4189F));
        PartDefinition p_cap = p_head.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-4F, -1.125F, -3.5F, 8F, 2F, 7F, new CubeDeformation(-0.25F, -0.375F, 0F))
                .texOffs(94, 0).addBox(-3.5F, -2.25F, -3F, 7F, 2F, 6F, new CubeDeformation(-0.25F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, -5F, 0.25F, -0.0698F, 0F, 0F));
        PartDefinition p_cap_tip = p_cap.addOrReplaceChild("cap_tip", CubeListBuilder.create()
                .texOffs(0, 12).addBox(-2.5F, -2.625F, -2.5F, 5F, 3F, 5F, new CubeDeformation(0F, -0.125F, -0.25F)),
                PartPose.offsetAndRotation(0F, -1.75F, 1.25F, -0.8727F, 0F, 0.1396F));
        PartDefinition p_cap_mid = p_cap_tip.addOrReplaceChild("cap_mid", CubeListBuilder.create()
                .texOffs(87, 12).addBox(-2F, -2.625F, -1.5F, 4F, 3F, 3F, new CubeDeformation(-0.25F, -0.125F, 0F)),
                PartPose.offsetAndRotation(0F, -2.25F, 0F, -0.5236F, 0F, 0.2443F));
        PartDefinition p_cap_end = p_cap_mid.addOrReplaceChild("cap_end", CubeListBuilder.create()
                .texOffs(45, 21).addBox(-1F, -2.625F, -1F, 2F, 3F, 2F, new CubeDeformation(0F, -0.125F, -0.25F))
                .texOffs(22, 28).addBox(-1F, -4F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.21F)),
                PartPose.offsetAndRotation(0F, -2.25F, 0F, -0.5236F, 0F, 0.2793F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(54, 21).addBox(-1F, -0.75F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-2.75F, -4.5F, -0.25F, -0.1745F, 0F, 0.1396F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(67, 28).addBox(-0.5F, -0.25F, -0.5F, 1F, 3F, 1F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(31, 28).addBox(-1F, 1.75F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(0F, 2F, 0F, -0.3491F, 0F, 0F));
        PartDefinition p_pick = p_right_forearm.addOrReplaceChild("pick", CubeListBuilder.create()
                .texOffs(0, 21).addBox(-0.5F, -0.5F, -3.75F, 1F, 1F, 5F, new CubeDeformation(-0.25F, -0.25F, 0F))
                .texOffs(90, 21).addBox(-0.5F, -2F, -4.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 2.75F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(63, 21).addBox(-1F, -0.75F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(2.75F, -4.5F, -0.25F, -0.1745F, 0F, -0.1396F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(72, 28).addBox(-0.5F, -0.25F, -0.5F, 1F, 3F, 1F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(40, 28).addBox(-1F, 1.75F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(0F, 2F, 0F, -0.3491F, 0F, 0F));
        PartDefinition p_torch = p_left_forearm.addOrReplaceChild("torch", CubeListBuilder.create()
                .texOffs(34, 21).addBox(-0.5F, -0.5F, -3.25F, 1F, 1F, 4F, new CubeDeformation(-0.25F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, 2.75F, 0F, 0F, -0.4363F, 0F));
        PartDefinition p_torch_fire = p_torch.addOrReplaceChild("torch_fire", CubeListBuilder.create()
                .texOffs(93, 28).addBox(-0.5F, -0.5F, -1.625F, 1F, 1F, 2F, new CubeDeformation(0F, 0F, -0.375F)),
                PartPose.offset(0F, 0F, -3.25F));
        PartDefinition p_torch_soul = p_torch.addOrReplaceChild("torch_soul", CubeListBuilder.create()
                .texOffs(100, 28).addBox(-0.5F, -0.5F, -1.625F, 1F, 1F, 2F, new CubeDeformation(0F, 0F, -0.375F)),
                PartPose.offset(0F, 0F, -3.25F));
        PartDefinition p_torch_copper = p_torch.addOrReplaceChild("torch_copper", CubeListBuilder.create()
                .texOffs(107, 28).addBox(-0.5F, -0.5F, -1.625F, 1F, 1F, 2F, new CubeDeformation(0F, 0F, -0.375F)),
                PartPose.offset(0F, 0F, -3.25F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(72, 21).addBox(-1F, -0.25F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-1.25F, 0.5F, 0F, -0.2094F, 0F, 0F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(0, 33).addBox(-0.5F, -0.125F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.125F, 0F))
                .texOffs(0, 28).addBox(-1F, 1.5F, -2.25F, 2F, 1F, 3F),
                PartPose.offset(0F, 2.25F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(81, 21).addBox(-1F, -0.25F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(1.25F, 0.5F, 0F, -0.2094F, 0F, 0F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(5, 33).addBox(-0.5F, -0.125F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.125F, 0F))
                .texOffs(11, 28).addBox(-1F, 1.5F, -2.25F, 2F, 1F, 3F),
                PartPose.offset(0F, 2.25F, 0F));
        PartDefinition p_sack = p_body.addOrReplaceChild("sack", CubeListBuilder.create()
                .texOffs(77, 0).addBox(-2F, -0.5F, -0.125F, 4F, 5F, 4F, new CubeDeformation(0F, -0.25F, -0.125F))
                .texOffs(70, 12).addBox(-2.5F, 0.75F, 0.375F, 5F, 3F, 3F, new CubeDeformation(0F, 0F, -0.125F))
                .texOffs(77, 28).addBox(-1F, -1.25F, 1F, 2F, 1F, 2F)
                .texOffs(108, 21).addBox(-1.5F, -2.125F, 0.5F, 3F, 1F, 3F, new CubeDeformation(0F, -0.125F, -0.25F)),
                PartPose.offsetAndRotation(0F, -4.75F, 1.75F, 0.2443F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(49, 28).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 3F, new CubeDeformation(-0.25F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, 0.25F, 2.25F, -0.3491F, 0F, 0F));
        PartDefinition p_tail_end = p_tail.addOrReplaceChild("tail_end", CubeListBuilder.create()
                .texOffs(58, 28).addBox(-0.5F, -0.5F, -0.25F, 1F, 1F, 3F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(114, 28).addBox(-0.5F, -0.5F, 1.875F, 1F, 1F, 2F, new CubeDeformation(0F, 0F, -0.375F)),
                PartPose.offsetAndRotation(0F, 0F, 3F, 0.9599F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
