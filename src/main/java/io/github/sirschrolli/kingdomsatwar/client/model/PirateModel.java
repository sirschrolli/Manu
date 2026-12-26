package io.github.sirschrolli.kingdomsatwar.client.model;

import io.github.sirschrolli.kingdomsatwar.client.renderer.KingdomHumanoidRenderState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Das Modell der Piraten (seit 3.1.3): das der Soldaten und Banditen, dazu der <b>Dreispitz</b> des Kapitäns – ein flacher Kopf aus
 * Filz, die Krempe an drei Seiten hochgeschlagen, die Spitze vorn. Die drei Krempenstücke stehen im Dreieck um den Kopf und neigen
 * sich ein wenig nach außen. Textur 128x64 wie bei den Soldaten; der Hut liegt rechts oben (88,0: der Kopf, 88,14: die Krempe).
 */
public class PirateModel extends SoldierModel {
    /** Wie weit sich die Krempenstücke nach außen neigen (Bogenmaß). */
    private static final float TILT = 0.22f;
    /** Die Drehung der beiden vorderen Krempenstücke: von der hinteren Ecke (±7, 5,2) zur Spitze (0, −8). */
    private static final float YAW = (float) Math.atan2(13.2, 7.0);

    private final ModelPart tricorne;

    public PirateModel(ModelPart root) {
        super(root);
        this.tricorne = this.head.getChild("tricorne");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = SoldierModel.createMesh(CubeDeformation.NONE);
        PartDefinition head = mesh.getRoot().getChild("head");
        PartDefinition hat = head.addOrReplaceChild("tricorne", CubeListBuilder.create()
                        .texOffs(88, 0).addBox(-4.5f, -3.0f, -4.5f, 9.0f, 3.0f, 9.0f),
                PartPose.offset(0.0f, -8.3f, 0.0f));
        hat.addOrReplaceChild("brim_back", CubeListBuilder.create().texOffs(88, 14).addBox(-7.5f, -2.6f, -0.5f, 15.0f, 3.0f, 1.0f),
                PartPose.offsetAndRotation(0.0f, 0.4f, 5.2f, -TILT, 0.0f, 0.0f));
        hat.addOrReplaceChild("brim_left", CubeListBuilder.create().texOffs(88, 14).addBox(-7.5f, -2.6f, -0.5f, 15.0f, 3.0f, 1.0f),
                PartPose.offsetAndRotation(-3.5f, 0.4f, -1.4f, TILT, YAW, 0.0f));
        hat.addOrReplaceChild("brim_right", CubeListBuilder.create().texOffs(88, 14).addBox(-7.5f, -2.6f, -0.5f, 15.0f, 3.0f, 1.0f),
                PartPose.offsetAndRotation(3.5f, 0.4f, -1.4f, TILT, -YAW, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(KingdomHumanoidRenderState state) {
        super.setupAnim(state);
        this.tricorne.visible = state instanceof Pirates pirate && pirate.tricorne();
    }

    /** Was das Modell vom Zustand wissen will: ob der Dreispitz zu sehen ist. */
    public interface Pirates {
        boolean tricorne();
    }
}
