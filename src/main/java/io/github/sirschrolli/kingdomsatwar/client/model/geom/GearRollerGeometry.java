package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Zahnradrollers (3.3.6): eiserner Kessel mit Auge, Federhaus und Schlot (body, core), zwei Zahnräder als Räder mit Kranz (wheel_r, wheel_l mit wheel_<s>_rim0..7), obenauf ein kleines Zahnrad (top_gear).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class GearRollerGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private GearRollerGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create(),
                PartPose.offset(0F, 16.5F, 0F));
        PartDefinition p_core = p_body.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-4.5F, -4F, -5F, 9F, 8F, 10F, new CubeDeformation(-0.3F, 0F, -0.4F))
                .texOffs(0, 31).addBox(-4F, -5F, -4F, 8F, 10F, 8F, new CubeDeformation(-0.4F, -0.2F, -0.2F))
                .texOffs(24, 68).addBox(-2F, -2F, -5.5F, 4F, 4F, 1F)
                .texOffs(102, 59).addBox(-3F, -3F, -5.3F, 6F, 6F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.2F))
                .texOffs(0, 68).addBox(-2.5F, -2.5F, 4.1F, 5F, 5F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(15, 68).addBox(-1F, -8F, 2F, 2F, 4F, 2F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(35, 68).addBox(-1.5F, -8.3F, 1.5F, 3F, 1F, 3F, new CubeDeformation(-0.2F, -0.1F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_r = p_body.addOrReplaceChild("wheel_r", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -7.5F, -7.5F, 1F, 15F, 15F),
                PartPose.offset(-4.7F, 0F, 0F));
        PartDefinition p_wheel_r_rim0 = p_wheel_r.addOrReplaceChild("wheel_r_rim0", CubeListBuilder.create()
                .texOffs(62, 31).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_r_rim1 = p_wheel_r.addOrReplaceChild("wheel_r_rim1", CubeListBuilder.create()
                .texOffs(79, 31).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.7854F, 0F, 0F));
        PartDefinition p_wheel_r_rim2 = p_wheel_r.addOrReplaceChild("wheel_r_rim2", CubeListBuilder.create()
                .texOffs(96, 31).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_wheel_r_rim3 = p_wheel_r.addOrReplaceChild("wheel_r_rim3", CubeListBuilder.create()
                .texOffs(0, 50).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.3562F, 0F, 0F));
        PartDefinition p_wheel_r_rim4 = p_wheel_r.addOrReplaceChild("wheel_r_rim4", CubeListBuilder.create()
                .texOffs(17, 50).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.1416F, 0F, 0F));
        PartDefinition p_wheel_r_rim5 = p_wheel_r.addOrReplaceChild("wheel_r_rim5", CubeListBuilder.create()
                .texOffs(34, 50).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.927F, 0F, 0F));
        PartDefinition p_wheel_r_rim6 = p_wheel_r.addOrReplaceChild("wheel_r_rim6", CubeListBuilder.create()
                .texOffs(51, 50).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_wheel_r_rim7 = p_wheel_r.addOrReplaceChild("wheel_r_rim7", CubeListBuilder.create()
                .texOffs(68, 50).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 5.4978F, 0F, 0F));
        PartDefinition p_wheel_l = p_body.addOrReplaceChild("wheel_l", CubeListBuilder.create()
                .texOffs(33, 0).addBox(-0.5F, -7.5F, -7.5F, 1F, 15F, 15F),
                PartPose.offset(4.7F, 0F, 0F));
        PartDefinition p_wheel_l_rim0 = p_wheel_l.addOrReplaceChild("wheel_l_rim0", CubeListBuilder.create()
                .texOffs(85, 50).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wheel_l_rim1 = p_wheel_l.addOrReplaceChild("wheel_l_rim1", CubeListBuilder.create()
                .texOffs(102, 50).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.7854F, 0F, 0F));
        PartDefinition p_wheel_l_rim2 = p_wheel_l.addOrReplaceChild("wheel_l_rim2", CubeListBuilder.create()
                .texOffs(0, 59).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_wheel_l_rim3 = p_wheel_l.addOrReplaceChild("wheel_l_rim3", CubeListBuilder.create()
                .texOffs(17, 59).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 2.3562F, 0F, 0F));
        PartDefinition p_wheel_l_rim4 = p_wheel_l.addOrReplaceChild("wheel_l_rim4", CubeListBuilder.create()
                .texOffs(34, 59).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.1416F, 0F, 0F));
        PartDefinition p_wheel_l_rim5 = p_wheel_l.addOrReplaceChild("wheel_l_rim5", CubeListBuilder.create()
                .texOffs(51, 59).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 3.927F, 0F, 0F));
        PartDefinition p_wheel_l_rim6 = p_wheel_l.addOrReplaceChild("wheel_l_rim6", CubeListBuilder.create()
                .texOffs(68, 59).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 4.7124F, 0F, 0F));
        PartDefinition p_wheel_l_rim7 = p_wheel_l.addOrReplaceChild("wheel_l_rim7", CubeListBuilder.create()
                .texOffs(85, 59).addBox(-1F, -6.95F, -3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.45F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 5.4978F, 0F, 0F));
        PartDefinition p_top_gear = p_body.addOrReplaceChild("top_gear", CubeListBuilder.create()
                .texOffs(48, 68).addBox(-1F, -1.8F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(33, 31).addBox(-3.5F, -1.6F, -3.5F, 7F, 1F, 7F, new CubeDeformation(-0.1F, -0.2F, -0.1F)),
                PartPose.offset(0F, -4.8F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
