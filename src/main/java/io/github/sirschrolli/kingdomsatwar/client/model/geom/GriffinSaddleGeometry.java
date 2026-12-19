package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/**
 * Der Sattel des Greifen (2.5.3): dieselben Knochen wie der Greif (so bewegt er sich mit jeder Haltung mit – beim Sitzen, Gehen und
 * Fliegen), aber nur am Leib etwas: eine blaue Satteldecke mit Goldborte hinter den Schultern, darauf der Ledersitz mit Vorder- und
 * Hinterzwiesel, der Bauchgurt mit Messingschnalle und zwei Satteltaschen hinter den Schwingen (dort stören sie sie nicht).
 */
public final class GriffinSaddleGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 32;

    private GriffinSaddleGeometry() {}

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = GriffinGeometry.createMesh();
        mesh.getRoot().clearRecursively();
        mesh.getRoot().getChild("body").addOrReplaceChild("saddle", CubeListBuilder.create()
                // die Satteldecke: über den Rücken und die Flanken hinab
                .texOffs(0, 0).addBox(-4.5F, -4.5F, 0F, 9F, 5F, 7F, new CubeDeformation(0.3F))
                // der Sitz, vorn der Vorderzwiesel, hinten der höhere Hinterzwiesel
                .texOffs(0, 12).addBox(-3.5F, -6.25F, 0.5F, 7F, 2F, 6F)
                .texOffs(26, 12).addBox(-1.5F, -7.5F, -0.25F, 3F, 2F, 2F)
                .texOffs(36, 12).addBox(-3F, -7.75F, 5F, 6F, 2F, 2F)
                // der Bauchgurt rundum
                .texOffs(0, 20).addBox(-4.5F, -4.5F, 3.5F, 9F, 9F, 1F, new CubeDeformation(0.45F))
                // zwei Satteltaschen hinter den Schwingen
                .texOffs(44, 0).addBox(4.4F, -3.5F, 5F, 2F, 3F, 3F)
                .texOffs(44, 0).mirror().addBox(-6.4F, -3.5F, 5F, 2F, 3F, 3F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
