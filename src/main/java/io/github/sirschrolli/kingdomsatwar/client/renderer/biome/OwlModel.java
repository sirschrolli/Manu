package io.github.sirschrolli.kingdomsatwar.client.renderer.biome;

import static io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim.DEG;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.OwlEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Eule (2.5.4): sitzt aufrecht, die breiten Flügel um den Leib gelegt, der Schwanz hängt herab; den großen Kopf dreht sie weit
 * herum (bis 135° zu jeder Seite). Bei Tag döst sie mit geschlossenen Lidern, den Kopf gesenkt. Beim „Uhu“ senkt sie den Kopf in
 * kurzen Stößen und hebt den Schwanz. In der Luft langsame, tiefe Schläge oder lautloses Gleiten, die Fänge angelegt. Die
 * Schneeeule hat keine Federohren.
 */
public class OwlModel extends CompanionBirdModel {
    private final ModelPart eyes;
    private final ModelPart lids;
    private final ModelPart tufts;

    public OwlModel(ModelPart root) {
        super(root);
        this.eyes = this.head.getChild("eyes");
        this.lids = this.head.getChild("lids");
        this.tufts = this.head.getChild("tufts");
    }

    @Override
    public void setupAnim(CompanionBirdRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float fly = state.fly;
        float ground = 1.0f - fly;
        float sit = state.sit;
        float speed = Math.min(1.0f, state.walkAnimationSpeed) * ground * (1.0f - sit);
        float pos = state.walkAnimationPos;

        this.tufts.visible = state.variant != OwlEntity.SNOWY;
        this.eyes.visible = !state.dozing;
        this.lids.visible = state.dozing;

        this.wings(state, -1.50f, 0.06f, -0.1f, 0.02f, 0.3f, 0.6f, 1.0f, 0.5f, 0.08f, 0.12f);
        this.flight(state, 1.22f, 1.0f);

        // ------------------------------------------------------------ Haltung: aufrecht (beim Gehen etwas vorgebeugt)
        float stance = -1.08f * ground * (1.0f - 0.45f * speed);
        this.body.xRot += stance;
        // tief ins Gefieder gesunken: von den befiederten Läufen sieht man kaum mehr als die Fänge
        this.body.y += 1.0f * ground;
        this.tail.xRot += 0.52f * ground;
        float counter = stance + state.pitch * fly * 0.6f;

        // ------------------------------------------------------------ Gehen: watscheln
        float phase = pos * 1.0f;
        this.legL.xRot += Mth.cos(phase) * 0.6f * speed;
        this.legR.xRot += Mth.cos(phase + Mth.PI) * 0.6f * speed;
        this.body.zRot += Mth.sin(phase) * 0.14f * speed;

        // ------------------------------------------------------------ Hocken (auf Befehl): tief ins Gefieder gesunken
        if (sit > 0.0f) {
            this.body.y += 0.8f * sit;
        }

        // ------------------------------------------------------------ Kopf: weit herum; dösend gesenkt
        float yaw = Mth.clamp(state.yRot, -135.0f, 135.0f) * DEG;
        float pitch = Mth.clamp(state.xRot, -40.0f, 40.0f) * DEG * 0.8f;
        float roll = 0.0f;
        if (state.dozing) {
            pitch += 0.25f;
            this.head.y += 0.4f;
        } else {
            // neugierig schief gelegt, ab und zu
            roll = (Mth.floor(t / 31.0f) % 5 == 2 ? 0.32f : 0.0f) * ground;
        }

        // ------------------------------------------------------------ Rufen („Uhu“): Kopf in Stößen gesenkt, Schwanz gehoben
        float c = Anim.seconds(state.call, t);
        if (c >= 0.0f && c < 1.8f) {
            float call = Anim.bump(c, 0.15f, 1.2f, 1.7f);
            float pulse = Math.max(0.0f, Mth.sin(c * 9.0f));
            pitch += (0.18f + pulse * 0.16f) * call;
            this.body.xRot += 0.15f * call * ground;
            this.tail.xRot += -0.35f * call * ground;
        }

        // ------------------------------------------------------------ Picken (die Beute zerreißen)
        float p = Anim.seconds(state.peck, t);
        if (p >= 0.0f && p < 0.4f) {
            float peck = Anim.bump(p, 0.08f, 0.12f, 0.3f);
            pitch += 0.9f * peck;
            this.body.xRot += 0.3f * peck;
        }

        this.aimHead(counter, yaw, pitch, roll);
    }
}
