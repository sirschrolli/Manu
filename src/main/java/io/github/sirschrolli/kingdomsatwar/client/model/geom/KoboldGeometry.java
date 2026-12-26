package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Kobolds (3.4.2): gebeugter Leib mit Kittel, Kragen und Arschleder (body), Strick (strap), Kopf mit Fledermausohren (head, <seite>_ear) und Zipfelmütze mit Glöckchen (cap, cap_tip, cap_mid, cap_end), Arme (<seite>_arm, <seite>_forearm) mit Spitzhacke rechts (pick; sonst im Gürtel: pick_belt) und Fackel links (torch mit torch_fire, torch_soul, torch_copper), Beine (<seite>_leg, <seite>_shin), Diebessack (sack), Schwanz (tail, tail_end).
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
                .texOffs(0, 21).addBox(-3F, -1.75F, -2F, 6F, 1F, 4F, new CubeDeformation(-0.25F, -0.25F, 0F))
                .texOffs(26, 12).addBox(-3F, -5.75F, -2.5F, 6F, 2F, 5F, new CubeDeformation(0F, -0.25F, -0.25F))
                .texOffs(116, 27).addBox(0.5F, -1.5F, -2.75F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(89, 21).addBox(-2.5F, 0F, 1.5F, 5F, 3F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, 18.75F, 0.3F, 0.2094F, 0F, 0F));
        PartDefinition p_strap = p_body.addOrReplaceChild("strap", CubeListBuilder.create()
                .texOffs(21, 12).addBox(-0.5F, -3.5F, -0.75F, 1F, 7F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, -2.5F, -1.75F, 0F, 0F, -0.6981F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -5F, -3.25F, 7F, 5F, 6F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(21, 32).addBox(-0.5F, -3.125F, -3.875F, 1F, 2F, 1F, new CubeDeformation(0F, -0.375F, -0.125F)),
                PartPose.offsetAndRotation(0F, -5.25F, -0.25F, -0.2094F, 0F, 0F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(21, 21).addBox(-3F, -2.25F, -0.5F, 3F, 4F, 1F, new CubeDeformation(0F, -0.25F, -0.25F))
                .texOffs(83, 27).addBox(-4.5F, -2.75F, -0.5F, 2F, 3F, 1F, new CubeDeformation(0F, 0F, -0.21F))
                .texOffs(0, 32).addBox(-5.75F, -3.5F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(-3.25F, -2.5F, -0.5F, 0F, 0.3491F, 0.4189F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(30, 21).addBox(0F, -2.25F, -0.5F, 3F, 4F, 1F, new CubeDeformation(0F, -0.25F, -0.25F))
                .texOffs(90, 27).addBox(2.5F, -2.75F, -0.5F, 2F, 3F, 1F, new CubeDeformation(0F, 0F, -0.21F))
                .texOffs(7, 32).addBox(3.75F, -3.5F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(3.25F, -2.5F, -0.5F, 0F, -0.3491F, -0.4189F));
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
                .texOffs(39, 21).addBox(-1F, -2.625F, -1F, 2F, 3F, 2F, new CubeDeformation(0F, -0.125F, -0.25F))
                .texOffs(11, 27).addBox(-1F, -4F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.21F)),
                PartPose.offsetAndRotation(0F, -2.25F, 0F, -0.5236F, 0F, 0.2793F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(48, 21).addBox(-1F, -0.75F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-2.75F, -4.5F, -0.25F, -0.1745F, 0F, 0.1396F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(97, 27).addBox(-0.5F, -0.25F, -0.5F, 1F, 3F, 1F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(20, 27).addBox(-1F, 1.75F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(0F, 2F, 0F, -0.3491F, 0F, 0F));
        PartDefinition p_pick = p_right_forearm.addOrReplaceChild("pick", CubeListBuilder.create()
                .texOffs(102, 12).addBox(-0.5F, -0.5F, -3.75F, 1F, 1F, 5F, new CubeDeformation(-0.25F, -0.25F, 0F))
                .texOffs(84, 21).addBox(-0.5F, -2F, -4.5F, 1F, 4F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 2.75F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(57, 21).addBox(-1F, -0.75F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(2.75F, -4.5F, -0.25F, -0.1745F, 0F, -0.1396F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(102, 27).addBox(-0.5F, -0.25F, -0.5F, 1F, 3F, 1F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(29, 27).addBox(-1F, 1.75F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(0F, 2F, 0F, -0.3491F, 0F, 0F));
        PartDefinition p_torch = p_left_forearm.addOrReplaceChild("torch", CubeListBuilder.create()
                .texOffs(115, 12).addBox(-0.5F, -3.75F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offset(0F, 2.75F, 0F));
        PartDefinition p_torch_fire = p_torch.addOrReplaceChild("torch_fire", CubeListBuilder.create()
                .texOffs(38, 27).addBox(-1F, -1.75F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offset(0F, -3.5F, 0F));
        PartDefinition p_torch_soul = p_torch.addOrReplaceChild("torch_soul", CubeListBuilder.create()
                .texOffs(47, 27).addBox(-1F, -1.75F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offset(0F, -3.5F, 0F));
        PartDefinition p_torch_copper = p_torch.addOrReplaceChild("torch_copper", CubeListBuilder.create()
                .texOffs(56, 27).addBox(-1F, -1.75F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offset(0F, -3.5F, 0F));
        PartDefinition p_pick_belt = p_body.addOrReplaceChild("pick_belt", CubeListBuilder.create()
                .texOffs(120, 12).addBox(-0.5F, -3.75F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(36, 32).addBox(-2F, -4.5F, -0.5F, 4F, 1F, 1F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-2.95F, -1F, 0.6F, -0.2094F, 0F, 0.2793F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(66, 21).addBox(-1F, -0.25F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-1.25F, 0.5F, 0F, -0.2094F, 0F, 0F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(26, 32).addBox(-0.5F, -0.125F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.125F, 0F))
                .texOffs(115, 21).addBox(-1F, 1.5F, -2.25F, 2F, 1F, 3F),
                PartPose.offset(0F, 2.25F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(75, 21).addBox(-1F, -0.25F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(1.25F, 0.5F, 0F, -0.2094F, 0F, 0F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(31, 32).addBox(-0.5F, -0.125F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.125F, 0F))
                .texOffs(0, 27).addBox(-1F, 1.5F, -2.25F, 2F, 1F, 3F),
                PartPose.offset(0F, 2.25F, 0F));
        PartDefinition p_sack = p_body.addOrReplaceChild("sack", CubeListBuilder.create()
                .texOffs(77, 0).addBox(-2F, -0.5F, -0.125F, 4F, 5F, 4F, new CubeDeformation(0F, -0.25F, -0.125F))
                .texOffs(70, 12).addBox(-2.5F, 0.75F, 0.375F, 5F, 3F, 3F, new CubeDeformation(0F, 0F, -0.125F))
                .texOffs(107, 27).addBox(-1F, -1.25F, 1F, 2F, 1F, 2F)
                .texOffs(102, 21).addBox(-1.5F, -2.125F, 0.5F, 3F, 1F, 3F, new CubeDeformation(0F, -0.125F, -0.25F)),
                PartPose.offsetAndRotation(0F, -4.75F, 1.75F, 0.2443F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(65, 27).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 3F, new CubeDeformation(-0.25F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, 0.25F, 2.25F, -0.3491F, 0F, 0F));
        PartDefinition p_tail_end = p_tail.addOrReplaceChild("tail_end", CubeListBuilder.create()
                .texOffs(74, 27).addBox(-0.5F, -0.5F, -0.25F, 1F, 1F, 3F, new CubeDeformation(-0.25F, -0.25F, -0.25F))
                .texOffs(14, 32).addBox(-0.5F, -0.5F, 1.875F, 1F, 1F, 2F, new CubeDeformation(0F, 0F, -0.375F)),
                PartPose.offsetAndRotation(0F, 0F, 3F, 0.9599F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
