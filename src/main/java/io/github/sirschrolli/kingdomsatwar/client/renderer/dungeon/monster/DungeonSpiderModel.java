package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.SpiderRig;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Die Spinnen der Dungeons (seit 1.0 Beta 2 auf dem naturgetreuen Skelett, siehe {@link SpiderRig}): Eisspinne, Spinnling und
 * Netzweberin laufen im echten Wechselschritt der Spinnen, tasten mit den Tastern, atmen und beißen mit den Kieferklauen. An
 * der Wand richten sie sich auf, im Tod krümmen sich die Beine ein. Ihre Künste:
 * <ul>
 *     <li>Eisspinne – zum Frostnetz reckt sie den Hinterleib hoch und stößt ihn nach vorn;</li>
 *     <li>Spinnling – zum Sprung duckt er sich tief und schnellt mit gespreizten Beinen los; beim Brutruf zittert er, die
 *     Vorderbeine drohend erhoben;</li>
 *     <li>Netzweberin – für den Netzball reckt sie den Seidenballen hoch und stößt ihn nach vorn; für die Netzfalle hebt sie die
 *     Vorderbeine und webt in der Luft. Ihr Faden pendelt.</li>
 * </ul>
 */
public class DungeonSpiderModel extends EntityModel<DungeonMonsterRenderState> {
    /** Welche Spinne: wie schnell sie trippelt (Schritte je Laufweg). */
    public enum Kind {
        ICE(1.1f),
        SPIDERLING(1.7f),
        WEAVER(0.95f);

        final float cadence;

        Kind(float cadence) {
            this.cadence = cadence;
        }
    }

    private final Kind kind;
    private final SpiderRig rig;
    private final @Nullable ModelPart thread;

    public DungeonSpiderModel(ModelPart root, Kind kind) {
        super(root);
        this.kind = kind;
        this.rig = new SpiderRig(root);
        this.thread = this.rig.spinnerets != null && this.rig.spinnerets.hasChild("thread") ? this.rig.spinnerets.getChild("thread") : null;
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        SpiderRig rig = this.rig;
        float t = state.ageInTicks;
        float speed = Math.min(1.0f, state.walkAnimationSpeed * 1.5f);
        rig.walk(state.walkAnimationPos, speed, this.kind.cadence, 0.42f, 0.5f);
        rig.idle(t, this.kind.ordinal() * 13 + 5, 1.0f - speed);
        rig.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * 0.6f;
        rig.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.5f;
        if (this.thread != null) {
            // der Faden pendelt sacht und schwingt beim Laufen nach
            this.thread.xRot += Mth.sin(t * 0.07f) * 0.12f + speed * 0.5f;
            this.thread.zRot += Mth.sin(t * 0.05f + 1.3f) * 0.1f;
        }

        // ------------------------------------------------------------ Biss: die Klauen auf, dann zustoßen
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.5f) {
            rig.bite(a / 0.5f);
        }

        float b = Anim.seconds(state.skills[0], t);
        float c = Anim.seconds(state.skills[1], t);
        if (this.kind == Kind.SPIDERLING) {
            // ------------------------------------------------------------ Sprung: tief geduckt, dann mit gespreizten Beinen los
            if (b >= 0.0f && b < 0.9f) {
                float crouch = Anim.bump(b, 0.25f, 0.15f, 0.42f);
                float leap = Anim.bump(b - 0.4f, 0.05f, 0.25f, 0.45f);
                rig.crouch(crouch);
                rig.body.xRot += 0.2f * crouch - 0.3f * leap;
                rig.leap(leap);
            }
            // ------------------------------------------------------------ Brutruf: er zittert, die Vorderbeine erhoben
            if (c >= 0.0f && c < 0.6f) {
                float k = Anim.bump(c, 0.05f, 0.4f, 0.55f);
                rig.body.zRot += Mth.sin(t * 2.8f) * 0.08f * k;
                rig.threat(k);
            }
        } else {
            // ------------------------------------------------------------ Frostnetz / Netzball: der Hinterleib hoch, dann ein Stoß
            if (b >= 0.0f && b < 1.0f) {
                float raise = Anim.bump(b, 0.45f, 0.55f, 0.65f);
                float shoot = Anim.bump(b - 0.58f, 0.05f, 0.15f, 0.4f);
                rig.lift(0.8f * raise - 0.45f * shoot);
                rig.body.xRot += 0.15f * raise - 0.1f * shoot;
                rig.body.y -= 0.8f * raise;
            }
            // ------------------------------------------------------------ Netzfalle: die Vorderbeine hoch, sie webt in der Luft
            if (this.kind == Kind.WEAVER && c >= 0.0f && c < 1.4f) {
                float up = Anim.bump(c, 0.3f, 0.9f, 1.3f);
                float weave = Mth.sin(t * 0.9f) * 0.35f * up;
                rig.raise(0, 0.9f * up);
                rig.raise(4, 0.9f * up);
                rig.swing(0, weave);
                rig.swing(4, -weave);
                rig.raise(1, 0.4f * up);
                rig.raise(5, 0.4f * up);
                rig.body.xRot -= 0.25f * up;
            }
        }

        // ------------------------------------------------------------ an der Wand aufgerichtet, im Tod eingekrümmt
        rig.wall(state.climb);
        if (state.deathTime > 0.0f) {
            rig.curl(Math.min(1.0f, state.deathTime / 10.0f));
        }
    }
}
