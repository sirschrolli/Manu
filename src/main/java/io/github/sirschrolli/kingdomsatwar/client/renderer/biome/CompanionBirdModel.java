package io.github.sirschrolli.kingdomsatwar.client.renderer.biome;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * Gemeinsames der kleinen Begleitvögel (2.5.4): Flügel am Boden angelegt (die Handschwingen darunter zusammengeschoben), in der
 * Luft ausgebreitet – schlagend oder gleitend –, die Beine im Flug nach hinten angelegt, der Schwanz gefächert. Den Kopf richtet
 * {@link #aimHead} gegen den gekippten Leib aus: so bleibt der Blick waagrecht, auch wenn die Eule aufrecht sitzt, und der Kopf
 * dreht sich um die Hochachse (nicht um die schräge Achse des Leibs).
 */
public abstract class CompanionBirdModel extends EntityModel<CompanionBirdRenderState> {
    final ModelPart body;
    final ModelPart head;
    final ModelPart wingL;
    final ModelPart wingLTip;
    final ModelPart wingR;
    final ModelPart wingRTip;
    final ModelPart tail;
    final ModelPart legL;
    final ModelPart legR;
    private final Quaternionf look = new Quaternionf();

    protected CompanionBirdModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.wingL = this.body.getChild("wing_l");
        this.wingLTip = this.wingL.getChild("wing_l_tip");
        this.wingR = this.body.getChild("wing_r");
        this.wingRTip = this.wingR.getChild("wing_r_tip");
        this.tail = this.body.getChild("tail");
        this.legL = root.getChild("left_leg");
        this.legR = root.getChild("right_leg");
    }

    /**
     * Flügel: angelegt (am Boden) ↔ ausgebreitet (in der Luft).
     *
     * @param foldYaw   wie weit der Flügel nach hinten geklappt wird (Bogenmaß, für den linken; der rechte gespiegelt)
     * @param foldRoll  wie weit er sich über den Rücken legt
     * @param tipYaw    Handschwingen zusätzlich nach innen
     * @param tipRoll   Handschwingen zusätzlich hinab
     * @param tipShrink um so viel schieben sich die Handschwingen angelegt zusammen (0..1)
     * @param beat      Schlagtempo (Bogenmaß je Takt)
     * @param inner     Schlagweite des Innenflügels
     * @param outer     Schlagweite der Handschwingen (folgt etwas später)
     * @param dihedral  beim Gleiten: Innenflügel so weit hoch
     * @param droop     beim Gleiten: Handschwingen so weit herab
     */
    protected void wings(CompanionBirdRenderState state, float foldYaw, float foldRoll, float tipYaw, float tipRoll, float tipShrink,
            float beat, float inner, float outer, float dihedral, float droop) {
        float fly = state.fly;
        float fold = 1.0f - fly;
        this.wingL.yRot += foldYaw * fold;
        this.wingR.yRot -= foldYaw * fold;
        this.wingL.zRot += foldRoll * fold;
        this.wingR.zRot -= foldRoll * fold;
        this.wingLTip.yRot += tipYaw * fold;
        this.wingRTip.yRot -= tipYaw * fold;
        this.wingLTip.zRot += tipRoll * fold;
        this.wingRTip.zRot -= tipRoll * fold;
        this.wingLTip.xScale = this.wingRTip.xScale = 1.0f - tipShrink * fold;
        if (fly <= 0.0f) {
            return;
        }
        float t = state.ageInTicks * beat;
        float flap = state.flap;
        // Schlag: der Innenflügel führt, die Handschwingen folgen etwas später
        float in = Mth.sin(t) * inner * flap;
        float out = Mth.sin(t - 0.7f) * outer * flap;
        float glide = 1.0f - flap;
        float tremble = Mth.sin(state.ageInTicks * 0.45f) * 0.03f;
        this.wingL.zRot += (in - dihedral * glide + tremble) * fly;
        this.wingR.zRot -= (in - dihedral * glide + tremble) * fly;
        this.wingLTip.zRot += (out + droop * glide) * fly;
        this.wingRTip.zRot -= (out + droop * glide) * fly;
        // beim Abschlag dreht der Flügel leicht nach vorn, beim Aufschlag zurück
        this.wingL.yRot += Mth.cos(t) * 0.12f * flap * fly;
        this.wingR.yRot -= Mth.cos(t) * 0.12f * flap * fly;
        this.body.y += Mth.sin(t + 1.4f) * 0.35f * flap * fly;
    }

    /** Im Flug: Beine nach hinten angelegt, der Schwanz gefächert, der Leib folgt der Flugbahn. */
    protected void flight(CompanionBirdRenderState state, float legTuck, float legLift) {
        float fly = state.fly;
        if (fly <= 0.0f) {
            return;
        }
        this.legL.xRot += legTuck * fly;
        this.legR.xRot += legTuck * fly;
        this.legL.y -= legLift * fly;
        this.legR.y -= legLift * fly;
        this.tail.xRot += -0.08f * fly;
        this.tail.xScale = 1.0f + 0.25f * fly;
        this.body.xRot += state.pitch * fly;
    }

    /**
     * Den Kopf ausrichten: {@code counter} hebt so viel von der Neigung des Leibs wieder auf (meist alles, dann bleibt der Blick
     * waagrecht), danach dreht er sich um die Hochachse ({@code yaw}), nickt ({@code pitch}) und legt sich schief ({@code roll}).
     * Ersetzt die Drehung des Kopfes – darum ganz zum Schluss aufrufen.
     */
    protected void aimHead(float counter, float yaw, float pitch, float roll) {
        this.head.setRotation(-counter, 0.0f, 0.0f);
        this.head.rotateBy(this.look.rotationYXZ(yaw, pitch, roll));
    }
}
