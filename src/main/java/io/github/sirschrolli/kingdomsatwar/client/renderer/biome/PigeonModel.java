package io.github.sirschrolli.kingdomsatwar.client.renderer.biome;

import static io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim.DEG;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.CarrierPigeon;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Brieftaube (3.4.9): am Boden waagrecht mit voller Brust, die Flügel hängen angelegt an den Flanken (die Handschwingen über dem
 * Schwanz). Beim Gehen nickt sie mit dem Kopf – er stößt mit jedem Schritt vor und bleibt stehen, während der Leib nachkommt. Beim
 * Gurren bläht sie den Kropf, verbeugt sich zweimal und schleift den gefächerten Schwanz. In der Luft schnelle, kräftige Schläge.
 * Gezähmt trägt sie den Fußring; was sie bringt, sitzt am Bein: das Briefröhrchen links, das Beutelchen rechts.
 */
public class PigeonModel extends CompanionBirdModel {
    private final ModelPart crop;
    private final ModelPart ring;
    private final ModelPart capsule;
    private final ModelPart pouch;

    public PigeonModel(ModelPart root) {
        super(root);
        this.crop = this.head.getChild("crop");
        this.ring = this.legL.getChild("ring");
        this.capsule = this.legL.getChild("capsule");
        this.pouch = this.legR.getChild("pouch");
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

        this.ring.visible = state.tame;
        this.capsule.visible = state.cargo == CarrierPigeon.CARGO_LETTER;
        this.pouch.visible = state.cargo == CarrierPigeon.CARGO_PACKAGE;

        // angelegt hängen die Flügel senkrecht an den Flanken (ihre Unterseite außen, mit den Binden), schnelle Schläge in der Luft
        this.wings(state, -1.43f, -1.6f, -0.1f, 0.0f, 0.15f, 1.5f, 1.05f, 0.6f, 0.12f, 0.15f);
        // die Beine nur halb angelegt: so bleibt im Flug zu sehen, was sie am Bein trägt
        this.flight(state, 0.9f, 0.8f);

        // ------------------------------------------------------------ Haltung: fast waagrecht, die Brust voran
        float stance = -0.2f * ground;
        this.body.xRot += stance;
        float counter = stance + state.pitch * fly * 0.6f;

        // ------------------------------------------------------------ Gehen: trippelnd, der Leib wiegt sich leicht
        float phase = pos * 1.4f;
        this.legL.xRot += Mth.cos(phase) * 0.75f * speed;
        this.legR.xRot += Mth.cos(phase + Mth.PI) * 0.75f * speed;
        this.body.zRot += Mth.sin(phase) * 0.05f * speed;
        // das Nicken: je Schritt ein Stoß nach vorn, dann hält der Kopf still, während der Leib nachkommt
        float step = Mth.sin(phase * 2.0f);
        float thrust = Math.signum(step) * (float) Math.sqrt(Math.abs(step));
        this.head.z -= 0.75f * thrust * Math.min(1.0f, speed * 2.0f);

        // ------------------------------------------------------------ Hocken (auf Befehl): die Beine im Gefieder
        if (sit > 0.0f) {
            this.body.y += 2.35f * sit;
            this.body.xRot += 0.12f * sit;
            counter += 0.12f * sit;
            this.legL.xRot += -1.4f * sit;
            this.legR.xRot += -1.4f * sit;
            this.legL.y += 0.6f * sit;
            this.legR.y += 0.6f * sit;
            this.legL.z -= 0.4f * sit;
            this.legR.z -= 0.4f * sit;
        }

        // ------------------------------------------------------------ Kopf: schaut, legt ihn manchmal schief
        float yaw = Mth.clamp(state.yRot, -75.0f, 75.0f) * DEG;
        float pitch = Mth.clamp(state.xRot, -40.0f, 40.0f) * DEG * 0.6f;
        int glance = Mth.floor(t / 23.0f) % 5;
        yaw += (glance == 1 ? 0.4f : glance == 3 ? -0.35f : 0.0f) * ground * (1.0f - speed);
        float roll = (glance == 4 ? 0.28f : 0.0f) * ground;

        // ------------------------------------------------------------ Gurren: Kropf blähen, zweimal verbeugen, Schwanz fächern
        float c = Anim.seconds(state.call, t);
        if (c >= 0.0f && c < 1.8f) {
            float coo = Anim.bump(c, 0.2f, 1.25f, 1.75f);
            float pulse = Mth.sin(c * 16.0f) * 0.5f + 0.5f;
            this.crop.xScale = this.crop.zScale = 1.0f + (0.28f + 0.07f * pulse) * coo;
            this.crop.yScale = 1.0f + 0.12f * coo;
            float bow = Math.max(0.0f, Mth.sin(c * 5.2f));
            this.body.xRot += 0.28f * bow * coo * ground;
            pitch += 0.35f * bow * coo;
            this.head.z -= 0.3f * bow * coo;
            this.tail.xRot += 0.3f * coo * ground;
            this.tail.xScale = this.tail.xScale * (1.0f + 0.3f * coo);
        }

        // ------------------------------------------------------------ Picken
        float p = Anim.seconds(state.peck, t);
        if (p >= 0.0f && p < 0.4f) {
            float peck = Anim.bump(p, 0.07f, 0.12f, 0.3f);
            pitch += 1.15f * peck;
            this.body.xRot += 0.32f * peck;
        }

        this.aimHead(counter, yaw, pitch, roll);
    }
}
