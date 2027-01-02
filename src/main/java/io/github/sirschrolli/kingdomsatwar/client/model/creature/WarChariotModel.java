package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.WarChariotRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Streitwagen (seit 2.0): Die Räder drehen sich genau so weit, wie er rollt, und mit ihnen die Sensen; der Wagen federt und legt sich in
 * die Kurve, die Fahne weht. Die beiden Rosse gehen, traben und galoppieren versetzt, werfen die Köpfe, steigen vor dem Anlauf. Bricht er,
 * fallen die Räder ab und die Rosse brechen in die Knie.
 */
public class WarChariotModel extends EntityModel<WarChariotRenderState> {
    /** Halbmesser der Räder (Blöcke). */
    private static final float RADIUS = 11.7f / 16.0f;
    /** Wo die Zügel enden: die Fäuste des Lenkers, die Ringe am Rückengurt (vom Leib des Rosses aus); wie in war_chariot.py. */
    private static final float HAND_X = 4.5f;
    private static final float HAND_Y = -9.4f;
    private static final float HAND_Z = 7.0f;
    private static final float HAND_APART = 2.7f;
    private static final float RING_X = 3.5f;
    private static final float RING_Y = -7.0f;
    private static final float RING_Z = -7.6f;

    private final ModelPart car;
    private final ModelPart wheelL;
    private final ModelPart wheelR;
    private final ModelPart pole;
    private final ModelPart yoke;
    private final ModelPart[] flag = new ModelPart[3];
    /** Die Zügel von den Ringen am Rückengurt zu den Fäusten des Lenkers, und wie lang sie im Bild von Haus aus sind. */
    private final ModelPart[] straps = new ModelPart[4];
    private final float[] lengths = new float[4];
    private final Horse[] horses = new Horse[2];

    /** Eines der beiden Rosse. */
    private static final class Horse {
        final ModelPart body;
        final ModelPart neck;
        final ModelPart head;
        final ModelPart jaw;
        final ModelPart tail;
        final ModelPart tail2;
        final ModelPart[][] legs = new ModelPart[4][];

        Horse(ModelPart root, String p) {
            this.body = root.getChild(p + "_body");
            this.neck = this.body.getChild(p + "_neck");
            this.head = this.neck.getChild(p + "_head");
            this.jaw = this.head.getChild(p + "_jaw");
            this.tail = this.body.getChild(p + "_tail");
            this.tail2 = this.tail.getChild(p + "_tail2");
            String[] names = {"fl", "fr", "hl", "hr"};
            for (int i = 0; i < 4; i++) {
                ModelPart leg = root.getChild(p + "_" + names[i]);
                ModelPart shin = leg.getChild(p + "_" + names[i] + "_shin");
                this.legs[i] = new ModelPart[] {leg, shin, shin.getChild(p + "_" + names[i] + "_hoof")};
            }
        }
    }

    public WarChariotModel(ModelPart root) {
        super(root);
        this.car = root.getChild("car");
        this.wheelL = root.getChild("wheel_l");
        this.wheelR = root.getChild("wheel_r");
        this.pole = root.getChild("pole");
        this.yoke = this.pole.getChild("yoke");
        this.flag[0] = this.car.getChild("flag1");
        this.flag[1] = this.flag[0].getChild("flag2");
        this.flag[2] = this.flag[1].getChild("flag3");
        this.horses[0] = new Horse(root, "a");
        this.horses[1] = new Horse(root, "b");
        String[] straps = {"strap_la", "strap_lb", "strap_ra", "strap_rb"};
        for (int i = 0; i < 4; i++) {
            this.straps[i] = root.getChild(straps[i]);
            this.lengths[i] = this.span(i, 0.0f, 0.0f);
        }
    }

    /** Spannt einen Zügel zwischen dem Ring (der mit dem Ross geht) und der Faust des Lenkers; liefert, wie lang er dabei ist. */
    private float span(int i, float bump, float pull) {
        ModelPart strap = this.straps[i];
        ModelPart body = this.horses[i / 2].body;
        float side = i % 2 == 0 ? -1.0f : 1.0f;
        float sin = Mth.sin(body.xRot);
        float cos = Mth.cos(body.xRot);
        strap.x = body.x + RING_X * side;
        strap.y = body.y + RING_Y * cos - RING_Z * sin;
        strap.z = body.z + RING_Y * sin + RING_Z * cos;
        float dx = HAND_X + HAND_APART * side - strap.x;
        float dy = HAND_Y + bump - strap.y;
        float dz = HAND_Z + pull - strap.z;
        float far = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        strap.xRot = (float) -Math.asin(dy / far);
        strap.yRot = (float) Mth.atan2(dx, dz);
        return far;
    }

    @Override
    public void setupAnim(WarChariotRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float fall = Mth.clamp(state.deathTime / 16.0f, 0.0f, 1.0f);
        fall = fall * fall * (3.0f - 2.0f * fall);
        float speed = Mth.clamp(Math.abs(state.pace) / 0.34f, 0.0f, 1.0f) * (1.0f - fall);

        // die Räder rollen, der Wagen federt und legt sich in die Kurve
        float roll = state.rolled / RADIUS;
        this.wheelL.xRot += roll;
        this.wheelR.xRot += roll * 1.0f + 0.4f;
        float bump = (Mth.sin(roll * 2.0f) * 0.35f + Mth.sin(roll * 3.7f + 1.0f) * 0.25f) * speed;
        this.car.y += bump;
        this.car.xRot += Mth.sin(roll * 1.3f) * 0.014f * speed;
        this.car.zRot += state.turn * 0.05f * speed + Mth.sin(roll * 1.7f + 0.6f) * 0.010f * speed;
        this.pole.yRot += state.turn * -0.05f;
        this.yoke.zRot += Mth.sin(state.walkAnimationPos * 0.62f) * 0.03f * speed;

        // die Fahne: im Stand hängt sie müde, in Fahrt steht sie im Wind
        float wind = 0.25f + speed * 0.75f;
        for (int i = 0; i < 3; i++) {
            this.flag[i].yRot += Mth.sin(t * (0.16f + speed * 0.5f) - i * 1.1f) * (0.16f + 0.10f * i) * wind;
            this.flag[i].zRot += Mth.sin(t * 0.11f - i * 0.8f) * 0.05f;
            this.flag[i].xRot += (1.0f - wind) * (i == 0 ? -0.55f : -0.30f);
        }

        float walk = state.walkAnimationPos * 0.6662f;
        for (int h = 0; h < 2; h++) {
            this.horse(this.horses[h], state, t + h * 37.0f, walk + h * 0.9f, speed, h == 0 ? 1.0f : -1.0f, fall);
        }
        for (int i = 0; i < 4; i++) {
            this.straps[i].zScale = this.span(i, bump, state.rear * 2.4f) / this.lengths[i];
            this.straps[i].xRot += Mth.sin(t * 0.7f + i * 1.7f) * 0.010f * (0.3f + speed);
        }

        // zerbrochen: Die Räder fallen nach außen, der Wagen schlägt auf und kippt nach hinten
        if (fall > 0.0f) {
            this.wheelL.zRot -= 1.25f * fall;
            this.wheelR.zRot += 1.25f * fall;
            this.wheelL.x += 6.0f * fall;
            this.wheelR.x -= 6.0f * fall;
            this.wheelL.y += 9.0f * fall;
            this.wheelR.y += 9.0f * fall;
            this.car.y += 8.4f * fall;
            this.car.xRot -= 0.16f * fall;
            this.car.zRot += 0.13f * fall;
            this.pole.xRot += 0.16f * fall;
            this.pole.y += 7.0f * fall;
            for (ModelPart strap : this.straps) {
                strap.visible = fall < 0.15f;
            }
        }
    }

    /** Gehen, traben, galoppieren, stehen, steigen, fallen. */
    private void horse(Horse horse, WarChariotRenderState state, float t, float phase, float speed, float side, float fall) {
        float gallop = Mth.clamp((speed - 0.55f) / 0.35f, 0.0f, 1.0f);
        float trot = 1.0f - gallop;
        float still = 1.0f - Math.min(1.0f, speed * 3.0f);
        float bound = phase * 0.95f;
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2;
            float a = phase + (i == 0 || i == 3 ? 0.0f : Mth.PI);
            float b = bound + (front ? 0.0f : 2.4f) + (i % 2 == 0 ? 0.0f : 0.6f);
            float swing = Mth.cos(a) * 0.72f * trot * speed + (Mth.cos(b) * 0.98f + (front ? -0.18f : 0.16f)) * gallop;
            float lift = Math.max(0.0f, Mth.sin(a)) * 0.95f * trot * speed + Math.max(0.0f, Mth.sin(b)) * 1.45f * gallop;
            horse.legs[i][0].xRot += swing - (front ? lift * 0.18f : -lift * 0.10f);
            horse.legs[i][1].xRot += front ? lift : lift * 0.85f;
            horse.legs[i][2].xRot += lift * 0.45f;
        }
        float rise = Math.abs(Mth.sin(phase)) * 0.6f * trot * speed + (0.5f + 0.5f * Mth.sin(bound + 0.8f)) * 2.0f * gallop;
        float pitch = Mth.sin(bound + 2.3f) * 0.07f * gallop;
        horse.body.y -= rise;
        horse.body.xRot += pitch;
        for (int i = 0; i < 4; i++) {
            horse.legs[i][0].y -= rise * 0.75f + (i < 2 ? -1.0f : 1.0f) * pitch * -7.0f;
        }
        horse.neck.xRot += (0.16f + Mth.sin(bound + 3.3f) * 0.12f) * gallop + Mth.sin(phase * 2.0f) * 0.04f * trot * speed;
        horse.head.xRot -= (0.06f + Mth.sin(bound + 3.0f) * 0.08f) * gallop;
        horse.neck.yRot += state.turn * 0.16f;
        horse.head.yRot += state.turn * 0.12f;
        horse.tail.xRot += 0.75f * gallop + 0.18f * trot * speed + Mth.sin(phase) * 0.06f * speed;
        horse.tail2.xRot += 0.18f * gallop + Mth.sin(bound - 0.8f) * 0.14f * gallop;
        horse.jaw.xRot += (0.10f + Mth.sin(t * 0.5f) * 0.05f) * gallop;

        // stehen: atmen, den Kopf werfen, mit einem Huf scharren, mit dem Schweif schlagen
        float breath = Mth.sin(t * 0.11f);
        horse.body.y += breath * 0.10f * still;
        horse.neck.xRot += breath * 0.02f * still;
        float toss = Math.max(0.0f, Mth.sin(t * 0.043f + side) - 0.86f) * 7.0f * still;
        horse.neck.xRot -= toss * 0.16f * Mth.sin(t * 0.55f);
        horse.head.xRot += toss * 0.22f * Mth.sin(t * 0.55f - 0.6f);
        float paw = Math.max(0.0f, Mth.sin(t * 0.031f + side * 2.0f) - 0.82f) * 5.5f * still;
        int hoof = side > 0 ? 0 : 1;
        horse.legs[hoof][0].xRot -= paw * (0.45f + 0.25f * Mth.sin(t * 0.5f));
        horse.legs[hoof][1].xRot += paw * 0.75f;
        horse.tail.zRot += Mth.sin(t * 0.09f + side) * 0.16f * still;
        horse.tail2.zRot += Mth.sin(t * 0.09f + side - 0.9f) * 0.18f * still;

        // steigen: Die Vorhand kommt hoch, die Läufe schlagen in die Luft
        float up = state.rear * (1.0f - fall);
        if (up > 0.001f) {
            horse.body.xRot -= 0.52f * up;
            horse.body.y -= 3.4f * up;
            horse.body.z += 1.6f * up;
            horse.neck.xRot += 0.22f * up;
            horse.head.xRot += (0.22f + Mth.sin(t * 0.6f) * 0.10f) * up;
            horse.jaw.xRot += 0.34f * up;
            for (int i = 0; i < 2; i++) {
                float strike = Mth.sin(t * 0.55f + i * 2.2f + side);
                horse.legs[i][0].y -= 8.6f * up;
                horse.legs[i][0].z += 1.4f * up;
                horse.legs[i][0].xRot -= (0.85f + strike * 0.4f) * up;
                horse.legs[i][1].xRot += (1.15f - strike * 0.45f) * up;
            }
            for (int i = 2; i < 4; i++) {
                horse.legs[i][0].xRot += 0.10f * up;
            }
        }

        // die Rosse brechen in die Knie und sinken zur Seite
        if (fall > 0.0f) {
            horse.body.y += 7.6f * fall;
            horse.body.zRot += side * 0.42f * fall;
            horse.neck.xRot += 0.75f * fall;
            horse.head.xRot -= 0.20f * fall;
            for (int i = 0; i < 4; i++) {
                boolean front = i < 2;
                horse.legs[i][0].y += 7.4f * fall;
                horse.legs[i][0].xRot += (front ? -1.15f : -0.95f) * fall;
                horse.legs[i][1].xRot += (front ? 2.1f : 1.7f) * fall;
                horse.legs[i][0].zRot += side * 0.35f * fall;
            }
        }
    }
}
