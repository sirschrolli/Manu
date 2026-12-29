package io.github.sirschrolli.kingdomsatwar.client.model;

import io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ReliefState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.SkinRelief;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.Mth;

/**
 * Menschen-Modell der Bürger und Dorfbewohner: wie ein Spieler (mit zweiter Hautschicht), dazu die Kleidung ihres
 * Berufs – Strohhut mit breiter Krempe, Grubenhelm mit Lampe, Kappen und Barett mit Feder, hohe Bäckermütze, Gugel
 * (Kapuzenkragen) auf den Schultern, Schürze, langer Rock bzw. Kutte, Kartenköcher oder Köcher, Geldbeutel und
 * Umhängetasche. Frauen tragen lange Haare und ein Kleid, dessen Vorder- und Rückteil beim Gehen von den Beinen
 * mitgenommen wird.
 *
 * <p>Welche Teile ein Bewohner trägt, steht als Bitmaske im Bildzustand ({@link CitizenRenderState#parts}); die
 * Textur ist 128x64 groß: links das gewohnte Spieler-Schema, rechts die Zusatzteile (siehe
 * {@code tools/generate_citizens.py} und {@code tools/generate_villagers.py}). Hohe Mütze und Gugel teilen sich die
 * Fläche der Krempe – niemand trägt beides zugleich.
 */
public class CitizenModel extends HumanoidModel<CitizenRenderState> {
    /** Breite Krempe (Strohhut, Filzhut). */
    public static final int BRIM = 1;
    /** Hutkopf bzw. Helm. */
    public static final int CROWN = 1 << 1;
    /** Flache Kappe bzw. Barett. */
    public static final int CAP = 1 << 2;
    /** Grubenlampe vorn am Helm. */
    public static final int LAMP = 1 << 3;
    /** Feder am Barett. */
    public static final int FEATHER = 1 << 4;
    /** Geldbeutel an der Hüfte. */
    public static final int POUCH = 1 << 5;
    /** Köcher auf dem Rücken (Karten oder Pfeile). */
    public static final int QUIVER = 1 << 6;
    /** Schürze (nur vorn). */
    public static final int APRON = 1 << 7;
    /** Langer Rock bzw. Kutte (vorn und hinten). */
    public static final int ROBE = 1 << 8;
    /** Gugel: Kapuzenkragen auf den Schultern. */
    public static final int HOOD = 1 << 9;
    /** Umhängetasche (hinten an der Hüfte). */
    public static final int SATCHEL = 1 << 10;
    /** Hohe Mütze (Bäcker). */
    public static final int TALL_HAT = 1 << 11;
    /** Kiepe des fahrenden Händlers: Weidenkorb mit Deckenrolle, Kupferkessel und Laterne. */
    public static final int PACK = 1 << 12;

    private final ModelPart crown;
    private final ModelPart brim;
    private final ModelPart cap;
    private final ModelPart lamp;
    private final ModelPart feather;
    private final ModelPart hair;
    private final ModelPart tallHat;
    private final ModelPart pouch;
    private final ModelPart scroll;
    private final ModelPart flapFront;
    private final ModelPart flapBack;
    private final ModelPart hood;
    private final ModelPart satchel;
    private final ModelPart pack;
    private final ModelPart kettle;
    private final ModelPart lantern;
    private final ModelPart jacket;
    private final ModelPart rightSleeve;
    private final ModelPart leftSleeve;
    private final ModelPart rightPants;
    private final ModelPart leftPants;

    public CitizenModel(ModelPart root) {
        super(root);
        this.jacket = this.body.getChild("jacket");
        this.rightSleeve = this.rightArm.getChild("right_sleeve");
        this.leftSleeve = this.leftArm.getChild("left_sleeve");
        this.rightPants = this.rightLeg.getChild("right_pants");
        this.leftPants = this.leftLeg.getChild("left_pants");
        this.crown = this.head.getChild("crown");
        this.brim = this.head.getChild("brim");
        this.cap = this.head.getChild("cap");
        this.lamp = this.head.getChild("lamp");
        this.feather = this.head.getChild("feather");
        this.hair = this.head.getChild("long_hair");
        this.tallHat = this.head.getChild("tall_hat");
        this.pouch = this.body.getChild("pouch");
        this.scroll = this.body.getChild("scroll");
        this.flapFront = this.body.getChild("flap_front");
        this.flapBack = this.body.getChild("flap_back");
        this.hood = this.body.getChild("hood");
        this.satchel = this.body.getChild("satchel");
        this.pack = this.body.getChild("pack");
        this.kettle = this.pack.getChild("kettle");
        this.lantern = this.pack.getChild("lantern");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head");
        PartDefinition body = root.getChild("body");
        // breite Krempe (Strohhut) auf Stirnhöhe
        head.addOrReplaceChild("brim", CubeListBuilder.create().texOffs(64, 0).addBox(-7.0f, -7.6f, -7.0f, 14.0f, 1.0f, 14.0f),
                PartPose.ZERO);
        // hoher Hut bzw. Helm
        head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(64, 16)
                .addBox(-4.0f, -12.0f, -4.0f, 8.0f, 4.0f, 8.0f, new CubeDeformation(0.6f)), PartPose.ZERO);
        // flache Kappe bzw. Barett
        head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(96, 16)
                .addBox(-4.0f, -10.0f, -4.0f, 8.0f, 2.0f, 8.0f, new CubeDeformation(0.6f)), PartPose.ZERO);
        // Grubenlampe vorn am Helm
        head.addOrReplaceChild("lamp", CubeListBuilder.create().texOffs(92, 28).addBox(-1.0f, -11.0f, -5.5f, 2.0f, 2.0f, 1.0f),
                PartPose.ZERO);
        // Feder am Barett (schräg nach hinten)
        head.addOrReplaceChild("feather", CubeListBuilder.create().texOffs(84, 28).addBox(-0.5f, -5.0f, -1.5f, 1.0f, 5.0f, 3.0f),
                PartPose.offsetAndRotation(3.6f, -9.8f, 1.5f, -0.55f, 0.0f, 0.3f));
        // lange Haare über den Rücken
        head.addOrReplaceChild("long_hair", CubeListBuilder.create().texOffs(64, 28)
                        .addBox(-4.5f, 0.0f, 0.0f, 9.0f, 7.0f, 1.0f, new CubeDeformation(0.0f, 0.0f, 0.1f)),
                PartPose.offsetAndRotation(0.0f, -4.2f, 4.2f, -0.24f, 0.0f, 0.0f));
        // hohe Mütze (Bäcker): sitzt auf dem Kopf und bauscht sich oben ein wenig
        head.addOrReplaceChild("tall_hat", CubeListBuilder.create().texOffs(64, 0)
                .addBox(-3.5f, -14.0f, -3.5f, 7.0f, 6.0f, 7.0f, new CubeDeformation(0.45f)), PartPose.ZERO);
        // Geldbeutel an der Hüfte
        body.addOrReplaceChild("pouch", CubeListBuilder.create().texOffs(98, 28).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 3.0f, 2.0f),
                PartPose.offsetAndRotation(4.2f, 10.0f, -0.8f, 0.0f, 0.0f, -0.08f));
        // Köcher schräg auf dem Rücken
        body.addOrReplaceChild("scroll", CubeListBuilder.create().texOffs(106, 28).addBox(-1.5f, -1.0f, 0.0f, 3.0f, 10.0f, 3.0f),
                PartPose.offsetAndRotation(0.5f, 1.5f, 2.3f, 0.0f, 0.0f, 0.55f));
        // Schürze bzw. Rock: Vorder- und Rückteil hängen an der Hüfte
        body.addOrReplaceChild("flap_front", CubeListBuilder.create().texOffs(64, 42).addBox(-4.5f, 0.0f, -1.0f, 9.0f, 7.0f, 1.0f),
                PartPose.offset(0.0f, 11.0f, -2.3f));
        body.addOrReplaceChild("flap_back", CubeListBuilder.create().texOffs(64, 52).addBox(-4.5f, 0.0f, 0.0f, 9.0f, 7.0f, 1.0f),
                PartPose.offset(0.0f, 11.0f, 2.3f));
        // Gugel: Kragen und zurückgeschlagene Kapuze auf Schultern und Rücken
        body.addOrReplaceChild("hood", CubeListBuilder.create().texOffs(92, 0)
                .addBox(-4.5f, -0.6f, -2.6f, 9.0f, 3.0f, 5.0f, new CubeDeformation(0.15f)), PartPose.ZERO);
        // Umhängetasche hinten an der Hüfte (der Riemen läuft quer über die Brust)
        body.addOrReplaceChild("satchel", CubeListBuilder.create().texOffs(106, 41).addBox(-2.0f, 0.0f, 0.0f, 4.0f, 4.0f, 2.0f),
                PartPose.offsetAndRotation(-1.6f, 7.4f, 2.05f, 0.08f, 0.0f, 0.0f));
        // Kiepe auf dem Rücken: ein hoher Weidenkorb, der unten an der Hüfte aufliegt und nach hinten geneigt über die
        // Schultern ragt (so bleibt er frei vom Kopf); obenauf die Deckenrolle, hinten hängen Kupferkessel und Laterne
        PartDefinition pack = body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(84, 36).addBox(-3.5f, -12.0f, 0.0f, 7.0f, 12.0f, 4.0f),
                PartPose.offsetAndRotation(0.0f, 9.0f, 2.2f, -0.25f, 0.0f, 0.0f));
        pack.addOrReplaceChild("bedroll", CubeListBuilder.create().texOffs(84, 52).addBox(-4.0f, -2.0f, -1.0f, 8.0f, 2.0f, 2.0f),
                PartPose.offset(0.0f, -12.0f, 2.0f));
        pack.addOrReplaceChild("kettle", CubeListBuilder.create().texOffs(106, 48).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 2.0f, 2.0f),
                PartPose.offset(1.8f, -4.0f, 5.0f));
        pack.addOrReplaceChild("lantern", CubeListBuilder.create().texOffs(114, 48).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 3.0f, 2.0f),
                PartPose.offset(-1.8f, -7.5f, 5.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(CitizenRenderState state) {
        super.setupAnim(state);
        // seit 2.0: Was gerade als Relief hervorsteht, zeichnet SkinReliefLayer – die flache Schicht bleibt dort weg
        int raised = state.relief;
        this.hat.visible = !ReliefState.raised(raised, SkinRelief.Limb.HEAD);
        this.jacket.visible = !ReliefState.raised(raised, SkinRelief.Limb.BODY);
        this.rightSleeve.visible = !ReliefState.raised(raised, SkinRelief.Limb.RIGHT_ARM);
        this.leftSleeve.visible = !ReliefState.raised(raised, SkinRelief.Limb.LEFT_ARM);
        this.rightPants.visible = !ReliefState.raised(raised, SkinRelief.Limb.RIGHT_LEG);
        this.leftPants.visible = !ReliefState.raised(raised, SkinRelief.Limb.LEFT_LEG);
        int p = state.parts;
        this.brim.visible = (p & BRIM) != 0;
        this.crown.visible = (p & CROWN) != 0;
        this.cap.visible = (p & CAP) != 0;
        this.lamp.visible = (p & LAMP) != 0;
        this.feather.visible = (p & FEATHER) != 0;
        this.tallHat.visible = (p & TALL_HAT) != 0;
        this.pouch.visible = (p & POUCH) != 0;
        this.scroll.visible = (p & QUIVER) != 0;
        this.hood.visible = (p & HOOD) != 0;
        this.satchel.visible = (p & SATCHEL) != 0;
        this.pack.visible = (p & PACK) != 0;
        this.hair.visible = state.feminine && (p & PACK) == 0;          // unter der Kiepe trägt sie das Haar hochgesteckt
        this.flapFront.visible = (p & (APRON | ROBE)) != 0 || state.feminine;
        this.flapBack.visible = (p & ROBE) != 0 || state.feminine;

        // Vorder- und Rückteil werden von den Beinen mitgenommen (vorn das vordere Bein, hinten das hintere)
        float forward = Math.min(0.0f, Math.min(this.rightLeg.xRot, this.leftLeg.xRot));
        float backward = Math.max(0.0f, Math.max(this.rightLeg.xRot, this.leftLeg.xRot));
        this.flapFront.xRot = forward * 0.95f;
        this.flapBack.xRot = backward * 0.95f;
        // die Tasche schwingt beim Gehen ein wenig
        this.satchel.xRot = 0.08f + Math.abs(Mth.sin(state.walkAnimationPos * 0.6662f)) * state.walkAnimationSpeed * 0.3f;
        // Kessel und Laterne an der Kiepe schaukeln beim Gehen
        float sway = Mth.sin(state.walkAnimationPos * 0.6662f) * state.walkAnimationSpeed;
        this.kettle.zRot = sway * 0.3f;
        this.lantern.zRot = -sway * 0.3f;
        this.kettle.xRot = this.lantern.xRot = -Math.abs(sway) * 0.25f;
        // die Feder wippt beim Gehen leicht nach
        this.feather.xRot = -0.55f + Mth.sin(state.walkAnimationPos * 0.6662f * 2.0f) * state.walkAnimationSpeed * 0.12f;
        // die Haare schwingen mit dem Kopf nach (bleiben hinten am Rücken, wenn der Kopf nach unten schaut)
        this.hair.xRot = -0.24f - Math.max(0.0f, this.head.xRot) * 0.9f;
        if (state.folded > 0.001f) {
            // seit 3.6.3, der Priester im Stehen: die Hände vor dem Leib gefaltet
            float f = state.folded;
            this.rightArm.xRot = Mth.lerp(f, this.rightArm.xRot, -0.62f);
            this.rightArm.yRot = Mth.lerp(f, this.rightArm.yRot, -0.42f);
            this.rightArm.zRot = Mth.lerp(f, this.rightArm.zRot, 0.0f);
            this.leftArm.xRot = Mth.lerp(f, this.leftArm.xRot, -0.62f);
            this.leftArm.yRot = Mth.lerp(f, this.leftArm.yRot, 0.42f);
            this.leftArm.zRot = Mth.lerp(f, this.leftArm.zRot, 0.0f);
        }
        if (state.blessing > 0.001f) {
            // seit 3.6.3, der Priester löst einen Fluch: beide Hände erhoben und weit auseinander (ein V über den Schultern, so bleibt
            // das Gesicht frei), der Blick ein wenig nach oben
            float b = state.blessing;
            float lift = Mth.sin(state.ageInTicks * 0.12f) * 0.05f;
            this.rightArm.xRot = Mth.lerp(b, this.rightArm.xRot, -2.55f + lift);
            this.rightArm.yRot = Mth.lerp(b, this.rightArm.yRot, 0.0f);
            this.rightArm.zRot = Mth.lerp(b, this.rightArm.zRot, -0.55f);
            this.leftArm.xRot = Mth.lerp(b, this.leftArm.xRot, -2.55f - lift);
            this.leftArm.yRot = Mth.lerp(b, this.leftArm.yRot, 0.0f);
            this.leftArm.zRot = Mth.lerp(b, this.leftArm.zRot, 0.55f);
            this.head.xRot = Mth.lerp(b, this.head.xRot, Math.min(this.head.xRot, -0.18f));
        }
        if (state.ready > 0.001f) {
            // Schmied und Steinmetz halten den Hammer bereit (weich hinein und heraus)
            this.rightArm.xRot = Mth.lerp(state.ready, this.rightArm.xRot, Math.min(this.rightArm.xRot, -0.45f));
        }
        if (state.rebel > 0.001f && state.swingAnimation <= 0.0f) {
            // seit 3.0.4, im Aufstand: das Werkzeug hoch über dem Kopf geschüttelt, die andere Faust geballt nach vorn
            float r = state.rebel;
            float shake = Mth.sin(state.ageInTicks * 0.42f) * 0.22f;
            this.rightArm.xRot = Mth.lerp(r, this.rightArm.xRot, -2.75f + shake);
            this.rightArm.zRot = Mth.lerp(r, this.rightArm.zRot, -0.12f);
            this.leftArm.xRot = Mth.lerp(r, this.leftArm.xRot, -1.15f - shake * 0.6f);
            this.leftArm.zRot = Mth.lerp(r, this.leftArm.zRot, 0.1f);
            this.head.xRot = Mth.lerp(r, this.head.xRot, Math.min(this.head.xRot, -0.12f));
        }
        if (state.yielded > 0.001f) {
            // seit 3.0.4, besiegt: am Boden sitzen, die Beine vor sich, beide Hände erhoben, den Kopf gesenkt
            float s = state.yielded;
            float drop = 10.0f * s;
            this.head.y += drop;
            this.body.y += drop;
            this.rightArm.y += drop;
            this.leftArm.y += drop;
            this.rightLeg.y += drop;
            this.leftLeg.y += drop;
            this.rightLeg.xRot = Mth.lerp(s, this.rightLeg.xRot, -1.45f);
            this.rightLeg.yRot = Mth.lerp(s, this.rightLeg.yRot, 0.28f);
            this.leftLeg.xRot = Mth.lerp(s, this.leftLeg.xRot, -1.45f);
            this.leftLeg.yRot = Mth.lerp(s, this.leftLeg.yRot, -0.28f);
            // die Hände hoch und weit auseinander (ein V über den Schultern – sonst verschwinden sie neben dem Kopf)
            float tremble = Mth.sin(state.ageInTicks * 0.9f) * 0.03f;
            this.rightArm.xRot = Mth.lerp(s, this.rightArm.xRot, -2.7f + tremble);
            this.rightArm.zRot = Mth.lerp(s, this.rightArm.zRot, -0.62f);
            this.leftArm.xRot = Mth.lerp(s, this.leftArm.xRot, -2.7f - tremble);
            this.leftArm.zRot = Mth.lerp(s, this.leftArm.zRot, 0.62f);
            this.head.xRot = Mth.lerp(s, this.head.xRot, 0.38f);
            // was an den Beinen hängt (Schurz, Rock), folgt ihnen nach vorn
            this.flapFront.xRot = Mth.lerp(s, this.flapFront.xRot, -1.3f);
            this.flapBack.xRot = Mth.lerp(s, this.flapBack.xRot, 0.0f);
        }
    }
}
