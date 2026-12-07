package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * Klagegeist: schwebt auf und ab, Haar und Schleier wehen in Wellen, das Totenhemd läuft in Fetzen aus; die Arme tasten nach vorn.
 * Beim Klageschrei wirft sie den Kopf zurück und reißt die Arme auseinander; beim Lebensentzug greift sie mit beiden Händen zu.
 * (Durchscheinend gezeichnet.)
 */
public class WailingSpiritModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart hair;
    private final ModelPart hairLow;
    private final ModelPart veil;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart gown;
    private final ModelPart gownLow;
    private final ModelPart gownTip;

    public WailingSpiritModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        this.hair = this.head.getChild("hair");
        this.hairLow = this.hair.getChild("hair_low");
        this.veil = this.head.getChild("veil");
        this.rightArm = this.chest.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.chest.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.gown = this.body.getChild("gown");
        this.gownLow = this.gown.getChild("gown_low");
        this.gownTip = this.gownLow.getChild("gown_tip");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float drift = state.drift;

        float bob = Mth.sin(t * 0.07f);
        this.body.y += bob * 1.0f - 1.5f;
        this.body.xRot += 0.2f * drift + Mth.sin(t * 0.05f) * 0.03f;
        this.chest.zRot += Mth.sin(t * 0.04f) * 0.05f;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * 0.9f + Mth.sin(t * 0.03f) * 0.06f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.7f;
        this.hair.xRot += Mth.sin(t * 0.09f) * 0.1f + 0.25f * drift;
        this.hairLow.xRot += Mth.sin(t * 0.09f - 1.0f) * 0.16f + 0.25f * drift;
        this.hair.zRot += Mth.sin(t * 0.06f) * 0.06f;
        this.veil.xRot += Mth.sin(t * 0.08f + 0.5f) * 0.06f + 0.15f * drift;
        this.gown.xRot += Mth.sin(t * 0.1f) * 0.05f + 0.15f * drift;
        this.gownLow.xRot += Mth.sin(t * 0.1f - 0.8f) * 0.1f + 0.25f * drift;
        this.gownTip.xRot += Mth.sin(t * 0.1f - 1.6f) * 0.16f + 0.35f * drift;
        this.gownTip.zRot += Mth.sin(t * 0.07f - 1.0f) * 0.1f;
        // die Arme tasten nach den Lebenden
        this.rightArm.xRot += Mth.sin(t * 0.06f) * 0.08f;
        this.leftArm.xRot += Mth.sin(t * 0.06f + 1.7f) * 0.08f;
        this.rightForearm.xRot += Mth.sin(t * 0.09f) * 0.1f;
        this.leftForearm.xRot += Mth.sin(t * 0.09f + 2.2f) * 0.1f;

        // ------------------------------------------------------------ Klageschrei: der Kopf zurück, die Arme auseinander
        float w = Anim.seconds(state.skills[0], t);
        if (w >= 0.0f && w < 1.6f) {
            float rise = Anim.bump(w, 0.8f, 1.0f, 1.05f);
            float scream = Anim.bump(w - 0.95f, 0.08f, 0.45f, 0.6f);
            this.head.xRot += -0.25f * rise - 0.55f * scream;
            this.chest.xRot += -0.2f * rise - 0.25f * scream;
            this.rightArm.xRot += 0.6f * rise + 0.9f * scream;
            this.leftArm.xRot += 0.6f * rise + 0.9f * scream;
            this.rightArm.zRot += 0.6f * scream;
            this.leftArm.zRot += -0.6f * scream;
            this.hair.xRot += 0.5f * scream;
            this.body.y += -1.5f * scream;
        }

        // ------------------------------------------------------------ Lebensentzug: beide Hände greifen zu
        float d = Anim.seconds(state.skills[1], t);
        if (d >= 0.0f && d < 0.9f) {
            float reach = Anim.bump(d, 0.3f, 0.5f, 0.8f);
            this.rightArm.xRot += -0.5f * reach;
            this.leftArm.xRot += -0.5f * reach;
            this.rightArm.yRot += 0.25f * reach;
            this.leftArm.yRot += -0.25f * reach;
            this.chest.xRot += 0.2f * reach;
            this.body.z += -1.2f * reach;
        }
    }
}
