package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneStatue;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Die Steinbilder in der Zisterne des Basilisken (seit 3.4.0) – mit dem Menschen-Modell der Bürger, in Stein (Texturen aus
 * tools/statue_textures.py), jedes in der Haltung, in der es der Blick traf. Nichts an ihnen regt sich.
 */
public class StatueRenderer extends HumanoidMobRenderer<StoneStatue, CitizenRenderState, StatueRenderer.StatueModel> {
    /** Was jeder trug (in der Reihe von {@link StoneStatue#LOOKS}). */
    private static final int[] PARTS = {
            CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.ROBE | CitizenModel.POUCH | CitizenModel.PACK,   // der Wanderer mit Kiepe
            CitizenModel.CAP | CitizenModel.FEATHER | CitizenModel.QUIVER,                                       // der Jäger
            CitizenModel.ROBE | CitizenModel.SATCHEL,                                                            // der Gelehrte
            CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.SATCHEL | CitizenModel.POUCH,                  // die Archäologin
            CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.SATCHEL,                                       // die Schäferin
    };

    public StatueRenderer(EntityRendererProvider.Context context) {
        super(context, new StatueModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.45f);
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(StoneStatue statue, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(statue, state, partialTicks);
        int look = Mth.clamp(statue.look(), 0, PARTS.length - 1);
        int pose = statue.statuePose();
        state.texture = StoneStatue.texture(look);
        state.parts = PARTS[look];
        state.feminine = look >= 3;
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        state.statuePose = pose;
        // still wie Stein: keine Zeit, kein Atmen, kein Umsehen
        state.ageInTicks = 0.0f;
        state.yRot = 0.0f;
        state.xRot = 0.0f;
        state.walkAnimationPos = 0.0f;
        state.walkAnimationSpeed = pose == StoneStatue.FLEEING ? 0.45f : 0.0f;
        state.rebel = pose == StoneStatue.FENDING ? 1.0f : 0.0f;
        state.yielded = pose == StoneStatue.FALLEN ? 1.0f : 0.0f;
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : StoneStatue.texture(0);
    }

    /** Das Bürgermodell mit den Haltungen der Steinbilder. */
    public static final class StatueModel extends CitizenModel {
        public StatueModel(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(CitizenRenderState state) {
            super.setupAnim(state);
            switch (state.statuePose) {
                case StoneStatue.FENDING -> {
                    // die eine Hand hoch, die andere Faust vor – den Kopf zur Seite gedreht
                    this.head.yRot = -0.45f;
                    this.head.xRot = -0.1f;
                }
                case StoneStatue.FLEEING -> {
                    // im Lauf erstarrt, der Blick zurück über die Schulter
                    this.head.yRot = 1.05f;
                    this.head.xRot = -0.15f;
                    this.rightArm.xRot = -1.25f;
                    this.leftArm.xRot = 1.1f;
                    this.rightArm.zRot = 0.15f;
                    this.leftArm.zRot = -0.25f;
                }
                case StoneStatue.HIDING -> {
                    // beide Arme vor dem Gesicht, den Kopf gesenkt
                    this.head.xRot = 0.4f;
                    this.rightArm.xRot = -1.9f;
                    this.rightArm.yRot = -0.55f;
                    this.rightArm.zRot = 0.2f;
                    this.leftArm.xRot = -1.9f;
                    this.leftArm.yRot = 0.55f;
                    this.leftArm.zRot = -0.2f;
                    this.rightLeg.xRot = 0.2f;
                    this.leftLeg.xRot = -0.15f;
                }
                case StoneStatue.AGHAST -> {
                    // erstarrt vor Schreck: die Arme halb erhoben, die Hände offen, den Kopf zurückgeworfen, ein Schritt zurück
                    this.head.xRot = -0.3f;
                    this.rightArm.xRot = -0.85f;
                    this.rightArm.zRot = 0.45f;
                    this.leftArm.xRot = -0.85f;
                    this.leftArm.zRot = -0.45f;
                    this.rightLeg.xRot = 0.4f;
                    this.leftLeg.xRot = -0.1f;
                }
                default -> {
                }
            }
        }
    }
}
