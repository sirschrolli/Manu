package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * Frostgeist (durchscheinend): schwebt auf und ab, das Schneetreiben unter ihm weht nach, die drei Eissplitter kreisen. Für die
 * Eissplitter reißt er beide Arme hoch und stößt sie nach vorn (die Splitter kreisen dabei schneller); für den Frostatem breitet er die
 * Arme aus, lehnt sich zurück und neigt sich dann weit nach vorn.
 */
public class FrostSpiritModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart tail;
    private final ModelPart tailLow;
    private final ModelPart tailTip;
    private final ModelPart orbit;

    public FrostSpiritModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        this.rightArm = this.chest.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.chest.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.tail = this.body.getChild("tail");
        this.tailLow = this.tail.getChild("tail_low");
        this.tailTip = this.tailLow.getChild("tail_tip");
        this.orbit = this.body.getChild("orbit");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float drift = state.drift;

        this.body.y += Mth.sin(t * 0.08f) * 1.0f;
        this.body.xRot += 0.18f * drift;
        this.tail.xRot += Mth.sin(t * 0.1f) * 0.08f + drift * 0.3f;
        this.tailLow.xRot += Mth.sin(t * 0.1f - 0.7f) * 0.12f + drift * 0.25f;
        this.tailTip.xRot += Mth.sin(t * 0.1f - 1.4f) * 0.16f + drift * 0.2f;
        this.tail.zRot += Mth.sin(t * 0.06f) * 0.06f;
        this.tailLow.zRot += Mth.sin(t * 0.06f - 0.8f) * 0.08f;
        this.rightArm.zRot += Mth.sin(t * 0.07f) * 0.06f;
        this.leftArm.zRot -= Mth.sin(t * 0.07f + 0.5f) * 0.06f;
        this.rightArm.xRot += Mth.sin(t * 0.05f) * 0.05f + drift * 0.3f;
        this.leftArm.xRot += Mth.sin(t * 0.05f + 1.0f) * 0.05f + drift * 0.3f;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG;
        this.head.xRot += Mth.clamp(state.xRot, -35.0f, 35.0f) * Anim.DEG * 0.8f;
        float spin = t * 0.06f;

        // ------------------------------------------------------------ Eissplitter: Arme hoch, dann nach vorn gestoßen
        float a = Anim.seconds(state.skills[0], t);
        if (a >= 0.0f && a < 1.0f) {
            float lift = Anim.bump(a, 0.3f, 0.38f, 0.46f);
            float push = Anim.bump(a - 0.4f, 0.06f, 0.2f, 0.5f);
            this.rightArm.xRot += -2.2f * lift - 1.3f * push;
            this.leftArm.xRot += -2.2f * lift - 1.3f * push;
            this.rightArm.zRot += 0.3f * lift;
            this.leftArm.zRot += -0.3f * lift;
            this.rightForearm.xRot += -0.4f * lift + 0.3f * push;
            this.leftForearm.xRot += -0.4f * lift + 0.3f * push;
            this.chest.xRot += -0.2f * lift + 0.25f * push;
            spin += 4.0f * Anim.bump(a, 0.4f, 0.5f, 1.0f);
        }

        // ------------------------------------------------------------ Frostatem: Arme aus, zurücklehnen, dann weit nach vorn
        float b = Anim.seconds(state.skills[1], t);
        if (b >= 0.0f && b < 2.6f) {
            float draw = Anim.bump(b, 0.75f, 0.9f, 1.05f);
            float breathe = Anim.bump(b - 0.95f, 0.15f, 1.3f, 1.6f);
            this.rightArm.zRot += 0.9f * draw + 0.5f * breathe;
            this.leftArm.zRot += -0.9f * draw - 0.5f * breathe;
            this.rightArm.xRot += -0.5f * draw + 0.2f * breathe;
            this.leftArm.xRot += -0.5f * draw + 0.2f * breathe;
            this.chest.xRot += -0.35f * draw + 0.4f * breathe;
            this.head.xRot += -0.5f * draw + 0.3f * breathe;
        }
        this.orbit.yRot += spin;
    }
}
