package io.github.sirschrolli.kingdomsatwar.client.model;

import io.github.sirschrolli.kingdomsatwar.client.renderer.KingdomHumanoidRenderState;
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
 * Menschen-Modell der Soldaten und Banditen: wie ein Spieler (mit zweiter Hautschicht für Helme, Rüstung
 * und Kleidung), dazu ein wehender Umhang, eine Helmfeder und ein Köcher. Die Textur ist 128x64 groß:
 * links das gewohnte Spieler-Schema, rechts die Zusatzteile.
 *
 * <p>Animationen: Gehen, Zuschlagen, Bogenspannen und Schildheben wie bei Spielern; dazu Salutieren
 * (bei Befehlen) und Jubeln mit erhobener Waffe (nach einem Sieg).
 */
public class SoldierModel extends HumanoidModel<KingdomHumanoidRenderState> {
    /** Wie tief der Körper beim Knien sinkt (Pixel): die Länge des Unterschenkels weniger seiner halben Dicke. */
    private static final float KNEEL_DROP = 4.0f;

    private final ModelPart cape;
    private final ModelPart plume;
    private final ModelPart quiver;
    private final ModelPart rightPants;
    private final ModelPart leftPants;
    private final ModelPart jacket;
    private final ModelPart rightSleeve;
    private final ModelPart leftSleeve;
    private final ModelPart rightThigh;
    private final ModelPart rightShin;
    private final ModelPart leftThigh;
    private final ModelPart leftShin;

    public SoldierModel(ModelPart root) {
        super(root);
        this.cape = this.body.getChild("cape");
        this.plume = this.head.getChild("plume");
        this.quiver = this.body.getChild("quiver");
        this.rightPants = this.rightLeg.getChild("right_pants");
        this.leftPants = this.leftLeg.getChild("left_pants");
        this.jacket = this.body.getChild("jacket");
        this.rightSleeve = this.rightArm.getChild("right_sleeve");
        this.leftSleeve = this.leftArm.getChild("left_sleeve");
        this.rightThigh = this.rightLeg.getChild("right_thigh");
        this.rightShin = this.rightLeg.getChild("right_shin");
        this.leftThigh = this.leftLeg.getChild("left_thigh");
        this.leftShin = this.leftLeg.getChild("left_shin");
    }

    public static LayerDefinition createLayer() {
        return createLayer(CubeDeformation.NONE);
    }

    /**
     * Wie {@link #createLayer()}, nur um {@code deformation} aufgeblasen: so liegt eine zweite Textur (die Rangabzeichen)
     * über Haut und Rüstung und bewegt sich mit allen Gesten mit.
     */
    public static LayerDefinition createLayer(CubeDeformation deformation) {
        return LayerDefinition.create(createMesh(deformation), 128, 64);
    }

    /** Das Gerüst des Modells (für Modelle, die noch etwas dazusetzen – etwa den Dreispitz der Piraten, seit 3.1.3). */
    public static MeshDefinition createMesh(CubeDeformation deformation) {
        MeshDefinition mesh = PlayerModel.createMesh(deformation, false);
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.getChild("body");
        PartDefinition head = root.getChild("head");
        // Umhang: hängt an den Schultern hinter dem Rücken
        body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(64, 0).addBox(-5.0f, 0.0f, 0.0f, 10.0f, 16.0f, 1.0f),
                PartPose.offset(0.0f, 0.0f, 2.3f));
        // Helmfeder: Halter und schräg nach hinten stehende Feder
        head.addOrReplaceChild("plume", CubeListBuilder.create()
                        .texOffs(64, 20).addBox(-1.0f, -2.0f, -1.0f, 2.0f, 2.0f, 2.0f)
                        .texOffs(72, 20).addBox(-0.5f, -8.0f, -1.5f, 1.0f, 6.0f, 4.0f),
                PartPose.offsetAndRotation(0.0f, -8.4f, 1.5f, -0.35f, 0.0f, 0.0f));
        // Köcher: schräg auf dem Rücken, Öffnung über der rechten Schulter
        body.addOrReplaceChild("quiver", CubeListBuilder.create()
                        .texOffs(64, 32).addBox(-2.0f, -1.0f, 0.0f, 4.0f, 11.0f, 3.0f)
                        .texOffs(64, 48).addBox(-1.5f, -4.0f, 0.5f, 3.0f, 3.0f, 2.0f),
                PartPose.offsetAndRotation(0.5f, 1.0f, 2.3f, 0.0f, 0.0f, -0.5f));
        // Knien (seit 3.0.2): jedes Bein noch einmal als Ober- und Unterschenkel mit Knie, aus denselben Stellen der Textur
        // (die obere und die untere Hälfte des Beins); sonst unsichtbar. Der Unterschenkel reicht zwei Pixel in den Oberschenkel
        // hinein (so klafft am gebeugten Knie keine Lücke) und ist ein Hauch schmaler (so flimmern die Seiten nicht).
        CubeDeformation pants = deformation.extend(0.25f);
        CubeDeformation inner = deformation.extend(-0.02f);
        CubeDeformation innerPants = deformation.extend(0.23f);
        PartDefinition rightLeg = root.getChild("right_leg");
        PartDefinition leftLeg = root.getChild("left_leg");
        rightLeg.addOrReplaceChild("right_thigh", CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 6.0f, 4.0f, deformation)
                        .texOffs(0, 32).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 6.0f, 4.0f, pants),
                PartPose.ZERO);
        rightLeg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-2.0f, -2.0f, -2.0f, 4.0f, 8.0f, 4.0f, inner)
                        .texOffs(0, 36).addBox(-2.0f, -2.0f, -2.0f, 4.0f, 8.0f, 4.0f, innerPants),
                PartPose.offset(0.0f, 6.0f, 0.0f));
        leftLeg.addOrReplaceChild("left_thigh", CubeListBuilder.create()
                        .texOffs(16, 48).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 6.0f, 4.0f, deformation)
                        .texOffs(0, 48).addBox(-2.0f, 0.0f, -2.0f, 4.0f, 6.0f, 4.0f, pants),
                PartPose.ZERO);
        leftLeg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                        .texOffs(16, 52).addBox(-2.0f, -2.0f, -2.0f, 4.0f, 8.0f, 4.0f, inner)
                        .texOffs(0, 52).addBox(-2.0f, -2.0f, -2.0f, 4.0f, 8.0f, 4.0f, innerPants),
                PartPose.offset(0.0f, 6.0f, 0.0f));
        return mesh;
    }

    @Override
    public void setupAnim(KingdomHumanoidRenderState state) {
        super.setupAnim(state);
        if (state.salute > 0.0f) {
            float e = envelope(state.salute);
            // rechte Hand an die Stirn
            this.rightArm.xRot = Mth.lerp(e, this.rightArm.xRot, -2.25f);
            this.rightArm.yRot = Mth.lerp(e, this.rightArm.yRot, -0.55f);
            this.rightArm.zRot = Mth.lerp(e, this.rightArm.zRot, 0.15f);
            this.head.xRot = Mth.lerp(e, this.head.xRot, -0.05f);
        }
        if (state.cheer > 0.0f) {
            float e = envelope(state.cheer);
            float pump = Mth.sin(state.cheer * Mth.PI * 6.0f) * 0.18f;
            // Waffe hoch in die Luft, der andere Arm ballt die Faust
            this.rightArm.xRot = Mth.lerp(e, this.rightArm.xRot, -3.05f + pump);
            this.rightArm.yRot = Mth.lerp(e, this.rightArm.yRot, 0.0f);
            this.rightArm.zRot = Mth.lerp(e, this.rightArm.zRot, -0.28f);
            this.leftArm.xRot = Mth.lerp(e, this.leftArm.xRot, -0.7f - pump * 0.5f);
            this.leftArm.zRot = Mth.lerp(e, this.leftArm.zRot, 0.15f);
            this.head.xRot = Mth.lerp(e, this.head.xRot, -0.35f);
        }
        this.kneel(state.kneel);
        this.hands(state.hands);
        // steht die zweite Schicht als Relief hervor, bleibt die aufgemalte weg
        this.hat.visible = !state.relief;
        this.jacket.visible = !state.relief;
        this.rightSleeve.visible = !state.relief;
        this.leftSleeve.visible = !state.relief;
        if (state.relief && state.kneel <= 0.0f) {
            this.rightPants.visible = false;
            this.leftPants.visible = false;
        }
        this.cape.visible = state.cape;
        this.plume.visible = state.plume;
        this.quiver.visible = state.quiver;
        if (state.cape) {
            this.cape.xRot = (6.0f + state.capeLean + state.capeFlap) * Mth.DEG_TO_RAD;
            if (state.isCrouching) {
                this.cape.xRot += 0.3f;
            }
        }
    }

    /**
     * Auf ein Knie (wer sich ergeben hat): das rechte Knie am Boden, der Unterschenkel flach nach hinten; der linke Fuß steht vorn,
     * der Unterschenkel senkrecht; der Kopf gesenkt, die rechte Hand hängt, die linke ruht auf dem linken Knie.
     * {@code amount} 0 steht, 1 kniet – dazwischen sinkt er nieder.
     */
    private void kneel(float amount) {
        boolean kneeling = amount > 0.0f;
        // beim Knien zeichnen Ober- und Unterschenkel das Bein (stehend liegen sie genau übereinander wie das ganze Bein)
        this.rightLeg.skipDraw = kneeling;
        this.leftLeg.skipDraw = kneeling;
        this.rightPants.visible = !kneeling;
        this.leftPants.visible = !kneeling;
        this.rightThigh.visible = kneeling;
        this.rightShin.visible = kneeling;
        this.leftThigh.visible = kneeling;
        this.leftShin.visible = kneeling;
        if (!kneeling) {
            return;
        }
        float e = amount * amount * (3.0f - 2.0f * amount);
        this.root.y += KNEEL_DROP * e;
        // rechts: Oberschenkel fast senkrecht, Unterschenkel liegt flach hinter dem Knie
        this.rightLeg.xRot = Mth.lerp(e, this.rightLeg.xRot, 0.15f);
        this.rightLeg.yRot = Mth.lerp(e, this.rightLeg.yRot, 0.0f);
        this.rightLeg.zRot = Mth.lerp(e, this.rightLeg.zRot, 0.05f);
        this.rightShin.xRot = e * (Mth.HALF_PI - 0.15f);
        // links: Oberschenkel nach vorn, Unterschenkel senkrecht zum Fuß
        this.leftLeg.xRot = Mth.lerp(e, this.leftLeg.xRot, -1.31f);
        this.leftLeg.yRot = Mth.lerp(e, this.leftLeg.yRot, -0.1f);
        this.leftLeg.zRot = Mth.lerp(e, this.leftLeg.zRot, 0.0f);
        this.leftShin.xRot = e * 1.31f;
        // Kopf gesenkt, die Arme
        this.head.xRot = Mth.lerp(e, this.head.xRot, 0.45f);
        this.head.yRot = Mth.lerp(e, this.head.yRot, 0.0f);
        this.body.xRot = Mth.lerp(e, this.body.xRot, 0.08f);
        this.rightArm.xRot = Mth.lerp(e, this.rightArm.xRot, -0.12f);
        this.rightArm.yRot = Mth.lerp(e, this.rightArm.yRot, 0.0f);
        this.rightArm.zRot = Mth.lerp(e, this.rightArm.zRot, 0.1f);
        this.leftArm.xRot = Mth.lerp(e, this.leftArm.xRot, -0.5f);
        this.leftArm.yRot = Mth.lerp(e, this.leftArm.yRot, 0.15f);
        this.leftArm.zRot = Mth.lerp(e, this.leftArm.zRot, -0.05f);
    }

    /**
     * Seit 3.2.4: die Hände eines Banditen, der sich ergeben hat – beide erhoben, die Handflächen nach vorn –, oder gefesselt auf dem
     * Rücken (die Arme nach hinten, die Hände über dem Gesäß beisammen).
     */
    private void hands(int hands) {
        if (hands == KingdomHumanoidRenderState.HANDS_UP) {
            this.rightArm.xRot = -2.8f;
            this.rightArm.yRot = 0.0f;
            this.rightArm.zRot = -0.3f;
            this.leftArm.xRot = -2.8f;
            this.leftArm.yRot = 0.0f;
            this.leftArm.zRot = 0.3f;
            this.head.xRot = Math.min(this.head.xRot, 0.1f);
        } else if (hands == KingdomHumanoidRenderState.HANDS_BOUND) {
            this.rightArm.xRot = 0.55f;
            this.rightArm.yRot = 0.0f;
            this.rightArm.zRot = -0.32f;
            this.leftArm.xRot = 0.55f;
            this.leftArm.yRot = 0.0f;
            this.leftArm.zRot = 0.32f;
        }
    }

    /** Sanft hinein, halten, sanft heraus. */
    private static float envelope(float t) {
        float in = Mth.clamp(t / 0.2f, 0.0f, 1.0f);
        float out = Mth.clamp((1.0f - t) / 0.25f, 0.0f, 1.0f);
        float e = Math.min(in, out);
        return e * e * (3.0f - 2.0f * e);
    }
}
