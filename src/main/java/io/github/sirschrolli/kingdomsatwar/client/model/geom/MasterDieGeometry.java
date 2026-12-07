package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie von Manuels Würfel (3.2.8; Knochen "die" mit dem verdrehten "twist").
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class MasterDieGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 32;

    private MasterDieGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_die = root.addOrReplaceChild("die", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -3F, -3F, 6F, 6F, 6F),
                PartPose.offset(0F, 19F, 0F));
        PartDefinition p_twist = p_die.addOrReplaceChild("twist", CubeListBuilder.create()
                .texOffs(25, 0).addBox(-3F, -3F, -3F, 6F, 6F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.6109F, 0.7854F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
