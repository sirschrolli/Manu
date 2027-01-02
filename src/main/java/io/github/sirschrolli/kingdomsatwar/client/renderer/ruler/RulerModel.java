package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Das Modell eines Herrschers (seit 2.0): Es rechnet nichts selbst, sondern legt die Haltung aus dem {@link RulerAnimator} auf seine
 * Knochen – Leib und Waffen, Umhang und Haar – und zeigt je nach Phase den heilen Harnisch oder seine Reste. Bei den kleineren Herrschern
 * stecken in einem Modell viele Gesichter, Frisuren, Kronen und Rüstungen; zu sehen ist, was zu diesem einen gehört ({@link LordTraits}).
 */
public class RulerModel extends EntityModel<RulerRenderState> {
    private final RulerMotion motion;
    private final @Nullable ModelPart[] parts;
    private final @Nullable ModelPart[][] links;
    /** Ein Knochen, der nicht immer zu sehen ist: nur in einer der Phasen, nur bei manchen Herrschern, nicht in jeder Bewegung. */
    private record Toggle(String bone, ModelPart part, boolean whole, boolean broken, boolean option, boolean moves) {}

    private final List<Toggle> toggles = new ArrayList<>();
    private final Quaternionf turn = new Quaternionf();
    private final Vector3f angles = new Vector3f();

    /** {@code options}: Knochen, die es nur bei manchen Herrschern dieser Gestalt gibt. */
    public RulerModel(ModelPart root, RulerMotion motion, Set<String> options) {
        super(root, RenderTypes::entityCutout);
        this.motion = motion;
        Function<String, @Nullable ModelPart> find = root.createPartLookup();
        this.parts = new ModelPart[motion.bones.length];
        for (int i = 0; i < this.parts.length; i++) {
            this.parts[i] = find.apply(motion.bones[i].name());
        }
        this.links = new ModelPart[motion.chains.length][];
        for (int c = 0; c < this.links.length; c++) {
            RulerMotion.Link[] chain = motion.chains[c].links();
            this.links[c] = new ModelPart[chain.length];
            for (int k = 0; k < chain.length; k++) {
                this.links[c][k] = find.apply(chain[k].bone());
            }
        }
        Set<String> whole = Set.copyOf(List.of(motion.whole));
        Set<String> broken = Set.copyOf(List.of(motion.broken));
        Set<String> moves = new HashSet<>();
        for (RulerMotion.Clip clip : motion.clips) {
            for (RulerMotion.Hide hide : clip.hides) {
                moves.add(hide.bone());
            }
        }
        Set<String> all = new HashSet<>(options);
        all.addAll(whole);
        all.addAll(broken);
        all.addAll(moves);
        for (String bone : all) {
            ModelPart part = find.apply(bone);
            if (part != null) {
                this.toggles.add(new Toggle(bone, part, whole.contains(bone), broken.contains(bone), options.contains(bone), moves.contains(bone)));
            }
        }
    }

    @Override
    public void setupAnim(RulerRenderState state) {
        super.setupAnim(state);
        RulerMotion.Clip clip = this.motion.clip(state.move);
        for (Toggle t : this.toggles) {
            t.part.visible = !(state.broken ? t.whole : t.broken) && !(t.option && state.hidden.contains(t.bone))
                    && !(t.moves && clip != null && clip.hides(t.bone, state.moveTime));
        }
        float[] pose = state.pose;
        if (pose == null || pose.length != this.motion.size()) {
            return;
        }
        int moves = this.motion.bones.length * 4;
        for (int i = 0; i < this.parts.length; i++) {
            ModelPart part = this.parts[i];
            if (part == null) {
                continue;
            }
            this.set(part, this.turn.set(pose[i * 4], pose[i * 4 + 1], pose[i * 4 + 2], pose[i * 4 + 3]));
            int m = this.motion.bones[i].moved();
            if (m >= 0) {
                int o = moves + m * 3;
                RulerMotion.Bone bone = this.motion.bones[i];
                part.x = bone.x() + pose[o];
                part.y = bone.y() + pose[o + 1];
                part.z = bone.z() + pose[o + 2];
            }
        }
        RulerAnimator animator = state.animator;
        if (animator != null) {
            for (int c = 0; c < this.links.length; c++) {
                for (int k = 0; k < this.links[c].length; k++) {
                    ModelPart part = this.links[c][k];
                    Quaternionf local = animator.link(c, k);
                    if (part != null && local != null) {
                        this.set(part, this.turn.set(local));
                    }
                }
            }
        }
    }

    /** Eine Drehung auf einen Knochen legen (Minecraft dreht erst um x, dann y, dann z). */
    private void set(ModelPart part, Quaternionf turn) {
        turn.getEulerAnglesZYX(this.angles);
        part.xRot = this.angles.x;
        part.yRot = this.angles.y;
        part.zRot = this.angles.z;
    }
}
