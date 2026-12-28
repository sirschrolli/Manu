package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Mimik (3.4.1) – nur was in der Truhe steckt (die Truhe zeichnet MimicRenderer mit dem Modell von Minecraft): Zahnfleisch und untere Zähne (body), Zunge in drei Gliedern (tongue, tongue_mid, tongue_tip), unter dem Deckel Gaumen, obere Zähne und zwei Augen (lid), vier krumme Beine (<seite>_<vorn|hinten>_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class MimicGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private MimicGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7F, 13.3F, -7F, 14F, 1F, 14F, new CubeDeformation(-0.3F, -0.4F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_teeth = p_body.addOrReplaceChild("teeth", CubeListBuilder.create()
                .texOffs(63, 31).addBox(-6.8F, 11.9604F, -6.85F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.0604F, -0.05F))
                .texOffs(70, 31).addBox(-4.9F, 11.9384F, -6.85F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.0384F, -0.05F))
                .texOffs(77, 31).addBox(-3F, 12.0933F, -6.85F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.1933F, -0.05F))
                .texOffs(84, 31).addBox(-1F, 12.0692F, -6.85F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.1692F, -0.05F))
                .texOffs(91, 31).addBox(1F, 12.0126F, -6.85F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.1126F, -0.05F))
                .texOffs(98, 31).addBox(2.9F, 12.0272F, -6.85F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.1272F, -0.05F))
                .texOffs(105, 31).addBox(4.8F, 12.0031F, -6.85F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.1031F, -0.05F))
                .texOffs(77, 25).addBox(-6.8F, 12.1783F, -5.05F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2783F, -0.45F))
                .texOffs(84, 25).addBox(-6.8F, 12.2186F, -2.65F, 1F, 2F, 2F, new CubeDeformation(0F, -0.3186F, -0.45F))
                .texOffs(91, 25).addBox(-6.8F, 12.2285F, -0.25F, 1F, 2F, 2F, new CubeDeformation(0F, -0.3285F, -0.45F))
                .texOffs(98, 25).addBox(-6.8F, 12.2101F, 2.15F, 1F, 2F, 2F, new CubeDeformation(0F, -0.3101F, -0.45F))
                .texOffs(105, 25).addBox(5.8F, 12.2485F, -5.05F, 1F, 2F, 2F, new CubeDeformation(0F, -0.3485F, -0.45F))
                .texOffs(112, 25).addBox(5.8F, 12.0813F, -2.65F, 1F, 2F, 2F, new CubeDeformation(0F, -0.1813F, -0.45F))
                .texOffs(119, 25).addBox(5.8F, 12.1624F, -0.25F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2624F, -0.45F))
                .texOffs(0, 31).addBox(5.8F, 12.144F, 2.15F, 1F, 2F, 2F, new CubeDeformation(0F, -0.244F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_tongue = p_body.addOrReplaceChild("tongue", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-2.5F, -1F, -6F, 5F, 2F, 6F, new CubeDeformation(-0.3F, -0.45F, 0F)),
                PartPose.offset(0F, 13.35F, 4.5F));
        PartDefinition p_tongue_mid = p_tongue.addOrReplaceChild("tongue_mid", CubeListBuilder.create()
                .texOffs(75, 16).addBox(-2F, -0.5F, -5F, 4F, 1F, 5F, new CubeDeformation(-0.05F, 0F, 0F)),
                PartPose.offset(0F, 0F, -6F));
        PartDefinition p_tongue_tip = p_tongue_mid.addOrReplaceChild("tongue_tip", CubeListBuilder.create()
                .texOffs(94, 16).addBox(-2F, -0.5F, -4F, 4F, 1F, 4F, new CubeDeformation(-0.3F, -0.05F, 0F)),
                PartPose.offset(0F, 0F, -5F));
        PartDefinition p_lid = p_body.addOrReplaceChild("lid", CubeListBuilder.create()
                .texOffs(57, 0).addBox(-7F, -0.3F, -14F, 14F, 1F, 14F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(51, 25).addBox(-4.7F, 0.075F, -10.7F, 3F, 1F, 3F, new CubeDeformation(-0.1F, -0.225F, -0.1F))
                .texOffs(64, 25).addBox(1.7F, 0.075F, -10.7F, 3F, 1F, 3F, new CubeDeformation(-0.1F, -0.225F, -0.1F)),
                PartPose.offset(0F, 15F, 7F));
        PartDefinition p_lid_teeth = p_lid.addOrReplaceChild("lid_teeth", CubeListBuilder.create()
                .texOffs(112, 31).addBox(-5.875F, 0.2925F, -13.85F, 2F, 2F, 1F, new CubeDeformation(-0.425F, -0.0075F, -0.05F))
                .texOffs(119, 31).addBox(-3.975F, 0.2779F, -13.85F, 2F, 2F, 1F, new CubeDeformation(-0.425F, -0.0221F, -0.05F))
                .texOffs(0, 36).addBox(-2.025F, 0.1595F, -13.85F, 2F, 2F, 1F, new CubeDeformation(-0.425F, -0.1405F, -0.05F))
                .texOffs(7, 36).addBox(-0.025F, 0.1836F, -13.85F, 2F, 2F, 1F, new CubeDeformation(-0.425F, -0.1164F, -0.05F))
                .texOffs(14, 36).addBox(1.925F, 0.2403F, -13.85F, 2F, 2F, 1F, new CubeDeformation(-0.425F, -0.0597F, -0.05F))
                .texOffs(21, 36).addBox(3.825F, 0.2257F, -13.85F, 2F, 2F, 1F, new CubeDeformation(-0.425F, -0.0743F, -0.05F))
                .texOffs(7, 31).addBox(-6.8F, 0.0389F, -11.75F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2611F, -0.45F))
                .texOffs(14, 31).addBox(-6.8F, 0.0043F, -9.35F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2957F, -0.45F))
                .texOffs(21, 31).addBox(-6.8F, -0.0041F, -6.95F, 1F, 2F, 2F, new CubeDeformation(0F, -0.3041F, -0.45F))
                .texOffs(28, 31).addBox(-6.8F, 0.0116F, -4.55F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2884F, -0.45F))
                .texOffs(35, 31).addBox(5.8F, -0.0213F, -11.75F, 1F, 2F, 2F, new CubeDeformation(0F, -0.3213F, -0.45F))
                .texOffs(42, 31).addBox(5.8F, 0.1221F, -9.35F, 1F, 2F, 2F, new CubeDeformation(0F, -0.1779F, -0.45F))
                .texOffs(49, 31).addBox(5.8F, 0.0526F, -6.95F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2474F, -0.45F))
                .texOffs(56, 31).addBox(5.8F, 0.0683F, -4.55F, 1F, 2F, 2F, new CubeDeformation(0F, -0.2317F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(23, 16).addBox(-1.5F, -0.4F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(111, 16).addBox(-2F, 4F, -2.5F, 4F, 1F, 4F, new CubeDeformation(-0.4F, 0F, -0.16F)),
                PartPose.offsetAndRotation(5F, 24F, -5F, 0F, 0F, -0.2443F));
        PartDefinition p_left_hind_leg = p_body.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(36, 16).addBox(-1.5F, -0.4F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(0, 25).addBox(-2F, 4F, -2.5F, 4F, 1F, 4F, new CubeDeformation(-0.4F, 0F, -0.16F)),
                PartPose.offsetAndRotation(5F, 24F, 5F, 0F, 0F, -0.2443F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(49, 16).addBox(-1.5F, -0.4F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(17, 25).addBox(-2F, 4F, -2.5F, 4F, 1F, 4F, new CubeDeformation(-0.4F, 0F, -0.16F)),
                PartPose.offsetAndRotation(-5F, 24F, -5F, 0F, 0F, 0.2443F));
        PartDefinition p_right_hind_leg = p_body.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(62, 16).addBox(-1.5F, -0.4F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(34, 25).addBox(-2F, 4F, -2.5F, 4F, 1F, 4F, new CubeDeformation(-0.4F, 0F, -0.16F)),
                PartPose.offsetAndRotation(-5F, 24F, 5F, 0F, 0F, 0.2443F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
