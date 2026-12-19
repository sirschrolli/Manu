package io.github.sirschrolli.kingdomsatwar.client.renderer.biome;

import static io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim.DEG;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Rabe (2.5.4): am Boden leicht aufgerichtet, die Flügel angelegt (die Spitzen über dem Schwanz); er geht schreitend und hüpft,
 * wenn er es eilig hat, legt neugierig den Kopf schief und sieht sich ruckartig um. Beim Krächzen verbeugt er sich, stößt den Kopf
 * vor, reißt den Schnabel auf und wippt mit dem Schwanz. In der Luft lange, ruhige Schläge oder Gleiten mit gespreizten
 * Handschwingen. Auf Befehl hockt er sich hin (die Beine im Gefieder).
 */
public class RavenModel extends CompanionBirdModel {
    private final ModelPart jaw;

    public RavenModel(ModelPart root) {
        super(root);
        this.jaw = this.head.getChild("jaw");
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

        // angelegt hängen die Flügel an den Flanken (nicht wie bei der Möwe obenauf), die Handschwingen über dem Schwanz
        this.wings(state, -1.43f, -1.05f, -0.105f, 0.0f, 0.15f, 0.9f, 0.95f, 0.55f, 0.14f, 0.2f);
        this.flight(state, 1.35f, 1.2f);

        // ------------------------------------------------------------ Haltung: leicht aufgerichtet, kräftige, eher kurze Läufe
        float stance = -0.42f * ground;
        this.body.xRot += stance;
        float stand = ground * (1.0f - sit);
        this.body.y += 0.8f * stand;
        this.legL.y += 0.8f * stand;
        this.legR.y += 0.8f * stand;
        this.legL.yScale = this.legR.yScale = 1.0f - 0.2f * stand;
        float counter = stance + state.pitch * fly * 0.6f;

        // ------------------------------------------------------------ Gehen: schreiten, eilig hüpfen (beide Beine zugleich)
        float hop = Mth.clamp((speed - 0.45f) * 4.0f, 0.0f, 1.0f);
        float walk = speed * (1.0f - hop);
        float phase = pos * 1.2f;
        this.legL.xRot += Mth.cos(phase) * 0.8f * walk;
        this.legR.xRot += Mth.cos(phase + Mth.PI) * 0.8f * walk;
        this.body.zRot += Mth.sin(phase) * 0.07f * walk;
        float lift = Math.abs(Mth.sin(pos * 0.7f)) * 1.6f * hop;
        this.body.y -= lift;
        this.legL.y -= lift;
        this.legR.y -= lift;
        this.legL.xRot += lift * 0.3f;
        this.legR.xRot += lift * 0.3f;

        // ------------------------------------------------------------ Hocken (auf Befehl): die Beine im Gefieder
        if (sit > 0.0f) {
            this.body.y += 2.6f * sit;
            this.body.xRot += 0.2f * sit;
            counter += 0.2f * sit;
            this.legL.xRot += -1.4f * sit;
            this.legR.xRot += -1.4f * sit;
            this.legL.y += 0.6f * sit;
            this.legR.y += 0.6f * sit;
            this.legL.z -= 0.4f * sit;
            this.legR.z -= 0.4f * sit;
        }

        // ------------------------------------------------------------ Kopf: schaut, sieht sich ruckartig um, legt ihn schief
        float yaw = Mth.clamp(state.yRot, -80.0f, 80.0f) * DEG;
        float pitch = Mth.clamp(state.xRot, -40.0f, 40.0f) * DEG * 0.6f;
        int glance = Mth.floor(t / 19.0f) % 4;
        yaw += (glance == 1 ? 0.35f : glance == 3 ? -0.3f : 0.0f) * ground;
        float roll = (glance == 2 ? 0.3f : 0.0f) * ground;

        // ------------------------------------------------------------ Krächzen: vorgebeugt, Kopf vor und hoch, Schnabel weit auf,
        // Schwanz und Flügel wippen bei jedem „krok“
        float c = Anim.seconds(state.call, t);
        if (c >= 0.0f && c < 1.6f) {
            float call = Anim.bump(c, 0.12f, 1.0f, 1.5f);
            float pulse = Mth.sin(c * 22.0f);
            this.body.xRot += 0.12f * call * ground;
            pitch += -0.2f * call;
            this.head.z -= 0.6f * call;
            this.jaw.xRot += (0.5f + pulse * 0.2f) * call;
            this.tail.xRot += (-0.25f - pulse * 0.08f) * call;
            this.wingL.zRot += (0.22f + pulse * 0.08f) * call * ground;
            this.wingR.zRot -= (0.22f + pulse * 0.08f) * call * ground;
        }

        // ------------------------------------------------------------ Picken
        float p = Anim.seconds(state.peck, t);
        if (p >= 0.0f && p < 0.4f) {
            float peck = Anim.bump(p, 0.08f, 0.12f, 0.3f);
            pitch += 1.1f * peck;
            this.body.xRot += 0.35f * peck;
            this.jaw.xRot += 0.2f * peck;
        }

        this.aimHead(counter, yaw, pitch, roll);
    }
}
