package io.github.sirschrolli.kingdomsatwar.client.renderer.nest;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.SpiderRig;
import io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Die Spinnenkönigin (seit 1.0 Beta 2 auf dem naturgetreuen Skelett, siehe {@link SpiderRig}): schlafend liegt sie flach, die
 * Beine angezogen, nur der Hinterleib hebt und senkt sich. Wach schreitet sie schwer im Wechselschritt der Spinnen, Taster und
 * Klauen tasten. Der Biss: sie bäumt sich auf und schlägt mit den Klauen zu. Ihre Künste: zu den Giftfontänen stemmt sie den
 * Hinterleib hoch und spritzt; zum Netzgefängnis reckt sie die Vorderbeine und spinnt; zur Brut senkt sie den Hinterleib, er
 * bebt; zum Seidensog richtet sie sich auf, die Vorderbeine weit; zur Giftwolke stampft sie und bäumt sich auf.
 */
public class SpiderQueenModel extends EntityModel<TombBossRenderState> {
    private final SpiderRig rig;

    public SpiderQueenModel(ModelPart root) {
        super(root);
        this.rig = new SpiderRig(root);
    }

    @Override
    public void setupAnim(TombBossRenderState state) {
        super.setupAnim(state);
        SpiderRig rig = this.rig;
        float t = state.ageInTicks;
        float speed = Math.min(1.0f, state.walkAnimationSpeed * 1.4f);
        float wake = state.wake;
        float sleep = 1.0f - wake;

        // ------------------------------------------------------------ der schwere Gang
        rig.walk(state.walkAnimationPos, speed, 0.8f, 0.38f, 0.45f);
        if (wake > 0.05f) {
            rig.idle(t, 41, (1.0f - speed) * wake);
        }
        rig.head.yRot += Mth.clamp(state.yRot, -35.0f, 35.0f) * Anim.DEG * 0.7f * wake;
        rig.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.5f * wake;
        rig.lift(Mth.sin(t * 0.045f) * 0.04f);

        // ------------------------------------------------------------ Schlaf: flach, die Beine angezogen
        rig.crouch(sleep);
        rig.head.xRot += 0.25f * sleep;

        // ------------------------------------------------------------ der Biss: aufbäumen, die Klauen schlagen zu
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.7f) {
            float rear = Anim.bump(a, 0.18f, 0.12f, 0.25f);
            float strike = Anim.bump(a - 0.25f, 0.06f, 0.12f, 0.3f);
            rig.body.xRot += -0.35f * rear + 0.25f * strike;
            rig.raise(0, 0.7f * rear);
            rig.raise(4, 0.7f * rear);
            rig.bite(Math.min(1.0f, a / 0.6f));
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Giftfontänen: den Hinterleib hoch, dann ein Stoß
                float raise = Anim.bump(s, 0.4f, 0.4f, 0.6f);
                float spray = Anim.bump(s - 0.8f, 0.05f, 0.15f, 0.4f);
                rig.lift(0.7f * raise - 0.35f * spray);
                rig.body.xRot += 0.12f * raise;
                rig.head.xRot += 0.15f * raise;
            }
            case 2 -> {
                // Netzgefängnis: die Vorderbeine recken sich und spinnen
                float up = Anim.bump(s, 0.3f, 0.7f, 1.0f);
                float spin = Mth.sin(t * 1.1f) * 0.3f * up;
                rig.raise(0, 1.0f * up);
                rig.raise(4, 1.0f * up);
                rig.swing(0, spin);
                rig.swing(4, -spin);
                rig.body.xRot -= 0.2f * up;
            }
            case 3 -> {
                // Brut: der Hinterleib gesenkt, er bebt
                float low = Anim.bump(s, 0.3f, 0.9f, 1.3f);
                rig.lift(-0.3f * low + Mth.sin(t * 1.8f) * 0.08f * low);
                rig.body.y += 0.6f * low;
                rig.head.xRot -= 0.15f * low;
            }
            case 4 -> {
                // Seidensog: aufgerichtet, die Vorderbeine weit
                float rise = Anim.bump(s, 0.35f, 0.8f, 1.2f);
                rig.body.xRot -= 0.45f * rise;
                rig.raise(0, 1.1f * rise);
                rig.raise(4, 1.1f * rise);
                rig.raise(1, 0.6f * rise);
                rig.raise(5, 0.6f * rise);
                rig.swing(0, 0.3f * rise);
                rig.swing(4, 0.3f * rise);
                rig.rightFang.xRot -= 0.4f * rise;
                rig.leftFang.xRot -= 0.4f * rise;
            }
            case 5 -> {
                // Giftwolke: aufbäumen und niederstampfen
                float rear = Anim.bump(s, 0.4f, 0.4f, 0.8f);
                float stomp = Anim.bump(s - 0.8f, 0.05f, 0.15f, 0.4f);
                rig.body.xRot += -0.5f * rear + 0.2f * stomp;
                rig.body.y += 1.0f * stomp;
                rig.raise(0, 0.9f * rear - 0.6f * stomp);
                rig.raise(4, 0.9f * rear - 0.6f * stomp);
            }
            default -> { }
        }
        if (state.deathTime > 0.0f) {
            rig.curl(Math.min(1.0f, state.deathTime / 10.0f));
        }
    }
}
