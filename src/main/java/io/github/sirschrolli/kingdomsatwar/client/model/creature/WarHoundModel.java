package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.WarHoundRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Kriegshund (seit 2.0): im Schritt und Trab setzt er die Beine über Kreuz, schnell galoppiert er – die Lende beugt und streckt sich,
 * die Vorderläufe greifen aus. Er duckt sich zum Sprung, fliegt gestreckt mit offenem Fang, zerrt mit dem ganzen Leib, wenn er sich
 * verbissen hat, schüttelt benommen den Kopf, bellt ruckartig und liegt als Wachhund mit wachem Kopf auf seinem Posten.
 */
public class WarHoundModel extends EntityModel<WarHoundRenderState> {
    private final ModelPart body;
    private final ModelPart loin;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart earL;
    private final ModelPart earR;
    private final ModelPart tail;
    private final ModelPart tailTip;
    /** Je Bein: oben, unten, Fuß (vorn links, vorn rechts, hinten links, hinten rechts). */
    private final ModelPart[][] legs = new ModelPart[4][];

    public WarHoundModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.loin = this.body.getChild("loin");
        this.neck = this.body.getChild("neck");
        this.head = this.neck.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.earL = this.head.getChild("ear_l");
        this.earR = this.head.getChild("ear_r");
        this.tail = this.loin.getChild("tail");
        this.tailTip = this.tail.getChild("tail_tip");
        for (int i = 0; i < 4; i++) {
            String side = i % 2 == 0 ? "left" : "right";
            String pair = i < 2 ? "front" : "hind";
            ModelPart leg = root.getChild(side + "_" + pair + "_leg");
            ModelPart shin = leg.getChild(side + "_" + pair + "_shin");
            this.legs[i] = new ModelPart[] {leg, shin, shin.getChild(side + "_" + pair + (i < 2 ? "_paw" : "_foot"))};
        }
    }

    @Override
    public void setupAnim(WarHoundRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float phase = state.walkAnimationPos * 0.6662f;
        float still = 1.0f - Math.min(1.0f, speed * 2.5f);
        float gallop = Mth.clamp((speed - 0.55f) / 0.3f, 0.0f, 1.0f) * (1.0f - state.crouch);
        float trot = 1.0f - gallop;

        // laufen: Trab über Kreuz, Galopp in zwei Sprüngen (hinten, vorn)
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2;
            float diagonal = i == 0 || i == 3 ? 0.0f : Mth.PI;
            float bound = (front ? 0.0f : 2.5f) + (i % 2 == 0 ? 0.0f : 0.55f);
            float a = phase + diagonal;
            float b = phase * 0.92f + bound;
            float swing = Mth.cos(a) * 0.85f * trot * speed + (Mth.cos(b) * 1.15f + (front ? -0.15f : 0.2f)) * gallop * speed;
            // vorschwingend wird das Bein gebeugt, am Boden gestreckt
            float lift = Math.max(0.0f, Mth.sin(a)) * 0.95f * trot * speed + Math.max(0.0f, Mth.sin(b)) * 1.35f * gallop * speed;
            this.legs[i][0].xRot += swing - (front ? 0.0f : lift * 0.25f);
            if (front) {
                this.legs[i][1].xRot += lift;
                this.legs[i][2].xRot += lift * 0.5f;
            } else {
                this.legs[i][1].xRot += lift * 0.9f;
                this.legs[i][2].xRot -= lift * 0.8f;
            }
        }
        float bounce = Math.abs(Mth.sin(phase)) * 0.55f * trot * speed + (0.5f + 0.5f * Mth.sin(phase * 0.92f + 0.8f)) * 1.7f * gallop * speed;
        this.body.y -= bounce;
        for (ModelPart[] leg : this.legs) {
            leg[0].y -= bounce * 0.6f;
        }
        this.body.xRot += Mth.sin(phase * 0.92f + 2.2f) * 0.11f * gallop * speed;
        this.loin.xRot += Mth.sin(phase * 0.92f + 0.4f) * 0.24f * gallop * speed;
        this.body.zRot += Mth.sin(phase) * 0.035f * trot * speed;
        this.neck.xRot += (Mth.sin(phase * 0.92f + 3.4f) * 0.12f + 0.24f) * gallop * speed;
        this.head.xRot -= 0.16f * gallop * speed;
        this.earL.xRot -= 0.75f * gallop;
        this.earR.xRot -= 0.75f * gallop;
        this.tail.xRot += 0.5f * gallop + Mth.sin(phase) * 0.12f * speed;

        // stehen: Er atmet, hechelt, spitzt die Ohren und schaut sich um
        float breath = Mth.sin(t * 0.16f);
        this.body.y += breath * 0.12f * still;
        this.neck.xRot += breath * 0.02f * still;
        float pant = Math.max(0.0f, Mth.sin(t * 0.05f)) * still;
        this.jaw.xRot += (0.16f + Mth.sin(t * 0.9f) * 0.08f) * pant;
        float twitch = Math.max(0.0f, Mth.sin(t * 0.071f + 1.0f) - 0.93f) * 9.0f;
        this.earL.zRot += twitch * 0.5f;
        this.earR.zRot -= Math.max(0.0f, Mth.sin(t * 0.063f) - 0.93f) * 4.5f;
        this.tail.yRot += Mth.sin(t * 0.13f) * 0.2f * (1.0f - state.angry);
        this.tailTip.yRot += Mth.sin(t * 0.13f - 0.8f) * 0.2f * (1.0f - state.angry);

        // der Blick
        float yaw = Mth.clamp(state.yRot, -55.0f, 55.0f) * Anim.DEG;
        float pitch = Mth.clamp(state.xRot, -30.0f, 35.0f) * Anim.DEG;
        this.neck.yRot += yaw * 0.45f;
        this.head.yRot += yaw * 0.55f;
        this.head.xRot += pitch;

        // wütend: Kopf tief, Ohren an, die Rute steif, der Fang ein wenig offen
        float angry = state.angry * (1.0f - gallop * 0.6f);
        this.neck.xRot += 0.34f * angry;
        this.head.xRot -= 0.26f * angry;
        this.jaw.xRot += (0.16f + Mth.sin(t * 0.7f) * 0.05f) * angry;
        this.earL.xRot -= 0.6f * angry;
        this.earR.xRot -= 0.6f * angry;
        this.tail.xRot += 0.35f * angry;

        this.crouch(state.crouch, t);
        this.leap(state.leap);
        this.hold(state.hold, state.actTime);
        this.dazed(state.dazed, t);
        if (state.act == io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity.BARK) {
            this.bark(state.actTime);
        }
        this.lie(state.lie, t);
    }

    /** Geduckt vor dem Sprung: die Schultern tief, die Hinterhand gespannt, der Blick auf den Gegner. */
    private void crouch(float k, float t) {
        if (k <= 0.0f) {
            return;
        }
        this.body.y += 2.6f * k;
        this.body.xRot += 0.14f * k;
        this.loin.xRot -= 0.12f * k;
        this.neck.xRot += 0.28f * k;
        this.head.xRot -= 0.34f * k;
        this.jaw.xRot += 0.22f * k;
        this.earL.xRot -= 0.5f * k;
        this.earR.xRot -= 0.5f * k;
        this.tail.xRot += 0.2f * k;
        this.tail.yRot += Mth.sin(t * 1.3f) * 0.12f * k;
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2;
            this.legs[i][0].y += 2.4f * k;
            this.legs[i][0].xRot += (front ? -0.75f : 0.5f) * k;
            this.legs[i][1].xRot += (front ? 1.05f : 0.55f) * k;
            this.legs[i][2].xRot += (front ? -0.3f : -1.05f) * k;
            this.legs[i][0].z += (front ? 0.2f : -1.0f) * k;
        }
    }

    /** Im Sprung: lang gestreckt, die Vorderläufe voraus, der Fang weit offen. */
    private void leap(float k) {
        if (k <= 0.0f) {
            return;
        }
        this.body.xRot = Mth.lerp(k, this.body.xRot, -0.2f);
        this.loin.xRot = Mth.lerp(k, this.loin.xRot, -0.12f);
        this.neck.xRot -= 0.05f * k;
        this.head.xRot -= 0.3f * k;
        this.jaw.xRot += 0.72f * k;
        this.earL.xRot -= 0.4f * k;
        this.earR.xRot -= 0.4f * k;
        this.tail.xRot += 0.6f * k;
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2;
            float off = i % 2 == 0 ? 0.0f : 0.16f;
            this.legs[i][0].xRot = Mth.lerp(k, this.legs[i][0].xRot, front ? -1.25f + off : 0.95f - off);
            this.legs[i][1].xRot = Mth.lerp(k, this.legs[i][1].xRot, front ? 0.3f : 0.35f);
            this.legs[i][2].xRot = Mth.lerp(k, this.legs[i][2].xRot, front ? 0.35f : -0.1f);
            this.legs[i][0].y -= (front ? 1.6f : -0.4f) * k;
        }
    }

    /** Verbissen: Er stemmt sich mit allen vieren dagegen und reißt den Kopf hin und her. */
    private void hold(float k, float time) {
        if (k <= 0.0f) {
            return;
        }
        float tear = Mth.sin(time * 1.25f) * (0.6f + 0.4f * Mth.sin(time * 0.31f));
        this.body.xRot += 0.2f * k;
        this.body.y += 1.2f * k;
        this.body.z += 1.4f * k;
        this.body.zRot += tear * 0.09f * k;
        this.loin.yRot += -tear * 0.2f * k;
        this.neck.xRot -= 0.18f * k;
        this.neck.yRot += tear * 0.38f * k;
        this.head.yRot += tear * 0.42f * k;
        this.head.zRot += tear * 0.35f * k;
        this.jaw.xRot += 0.3f * k;
        this.tail.xRot += 0.3f * k;
        this.tail.yRot -= tear * 0.5f * k;
        for (int i = 0; i < 4; i++) {
            this.legs[i][0].xRot += (i < 2 ? -0.42f : -0.28f) * k;
            this.legs[i][1].xRot += (i < 2 ? 0.12f : 0.3f) * k;
            this.legs[i][2].xRot += (i < 2 ? 0.1f : -0.2f) * k;
        }
    }

    /** Benommen: Er steht breitbeinig und schüttelt den Kopf. */
    private void dazed(float k, float t) {
        if (k <= 0.0f) {
            return;
        }
        float shake = Mth.sin(t * 0.9f);
        this.neck.xRot += 0.5f * k;
        this.head.zRot += shake * 0.4f * k;
        this.head.yRot += Mth.sin(t * 0.9f + 1.2f) * 0.25f * k;
        this.earL.zRot += (0.5f + shake * 0.4f) * k;
        this.earR.zRot -= (0.5f - shake * 0.4f) * k;
        this.body.zRot += Mth.sin(t * 0.35f) * 0.07f * k;
        this.tail.xRot -= 0.5f * k;
        for (int i = 0; i < 4; i++) {
            this.legs[i][0].zRot += (i % 2 == 0 ? -0.2f : 0.2f) * k;
        }
    }

    /** Bellen: drei kurze Stöße, bei jedem ruckt der Leib. */
    private void bark(float time) {
        float s = time / 7.0f;
        if (s < 0.0f || s >= 3.0f) {
            return;
        }
        float u = s - (int) s;
        float k = u < 0.25f ? u / 0.25f : Math.max(0.0f, 1.0f - (u - 0.25f) / 0.6f);
        this.neck.xRot -= 0.32f * k;
        this.head.xRot -= 0.22f * k;
        this.jaw.xRot += 0.72f * k;
        this.body.xRot -= 0.05f * k;
        this.body.y -= 0.5f * k;
        this.earL.xRot += 0.3f * k;
        this.earR.xRot += 0.3f * k;
    }

    /** Auf dem Posten: Er liegt, die Vorderläufe ausgestreckt, der Kopf wach (oder auf den Pfoten). */
    private void lie(float k, float t) {
        if (k <= 0.0f) {
            return;
        }
        float doze = Mth.clamp(Mth.sin(t * 0.011f) * 3.0f, 0.0f, 1.0f) * k;
        this.body.y += 6.6f * k;
        this.neck.xRot += 0.1f * k + 0.75f * doze;
        this.head.xRot += 0.05f * k - 0.55f * doze;
        this.tail.xRot -= 0.35f * k;
        this.tail.yRot += 0.6f * k;
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2;
            this.legs[i][0].y += (front ? 7.4f : 6.8f) * k;
            this.legs[i][0].xRot = Mth.lerp(k, this.legs[i][0].xRot, front ? -1.42f : -0.95f);
            this.legs[i][1].xRot = Mth.lerp(k, this.legs[i][1].xRot, front ? -0.1f : 1.75f);
            this.legs[i][2].xRot = Mth.lerp(k, this.legs[i][2].xRot, front ? 0.35f : -2.3f);
            this.legs[i][0].zRot += (front ? 0.0f : i % 2 == 0 ? -0.28f : 0.28f) * k;
        }
    }
}
