package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Eines der beiden Modelle der Truppen (seit 2.0): der Kleiderschrank oder die Leute. Alle Krieger teilen es sich; vor dem Zeichnen legt es die
 * Haltung aus dem {@link RulerAnimator} auf seine Knochen und zeigt nur, was dieser eine trägt ({@link TroopLook}). In der Ferne bleiben
 * Schnallen, Nieten und Pfeile im Köcher weg.
 */
public class TroopModel extends EntityModel<TroopRenderState> {
    private final boolean gear;
    private final Function<String, @Nullable ModelPart> find;
    private final ModelPart[] options;
    private final ModelPart[] fine;
    private final String[] shownNames;
    private final ModelPart[] shown;
    /** Zu welchem Teil ein solcher Knochen gehört (alle Spannungen eines Bogens): der Name ohne die Stufe, und welche Stufe. */
    private final String[] shownGroup;
    private final int[] shownStage;
    private final int pavise;
    private @Nullable ModelPart[] parts = new ModelPart[0];
    private final Map<RulerMotion, @Nullable ModelPart[][]> links = new HashMap<>();
    private final Quaternionf turn = new Quaternionf();
    private final Vector3f angles = new Vector3f();

    public TroopModel(ModelPart root, boolean gear) {
        super(root, RenderTypes::entityCutout);
        this.gear = gear;
        this.find = root.createPartLookup();
        List<String> bones = gear ? TroopData.GEAR_BONES : TroopData.FOLK_BONES;
        this.options = this.parts(bones);
        this.fine = gear ? this.parts(TroopData.FINE) : new ModelPart[0];
        List<String> stages = gear ? TroopData.SHOWN : List.of();
        this.shown = this.parts(stages);
        this.shownNames = stages.toArray(String[]::new);
        this.shownGroup = new String[this.shown.length];
        this.shownStage = new int[this.shown.length];
        for (int i = 0; i < this.shown.length; i++) {
            String name = this.shownNames[i];
            boolean staged = name.length() > 3 && name.charAt(name.length() - 3) == '_' && name.charAt(name.length() - 2) == 'd';
            this.shownGroup[i] = staged ? name.substring(0, name.length() - 1) : name;
            this.shownStage[i] = staged ? name.charAt(name.length() - 1) - '0' : -1;
        }
        this.pavise = gear ? bones.indexOf("k_pavise_chest") : -1;
    }

    private ModelPart[] parts(List<String> bones) {
        ModelPart[] out = new ModelPart[bones.size()];
        for (int i = 0; i < out.length; i++) {
            ModelPart part = this.find.apply(bones.get(i));
            if (part == null) {
                // lieber ein Stück zu wenig als gar kein Bild
                KingdomsAtWar.LOGGER.error("Knochen fehlt im Modell der Truppen: {}", bones.get(i));
                part = new ModelPart(List.of(), Map.of());
            }
            out[i] = part;
        }
        return out;
    }

    /** Was dieses Modell davon zeigt (die weiße Fahne eines Herolds zeichnet sich für sich). */
    protected @Nullable TroopLook look(TroopRenderState state) {
        return state.look;
    }

    @Override
    public void setupAnim(TroopRenderState state) {
        super.setupAnim(state);
        TroopLook look = this.look(state);
        RulerMotion motion = state.motion;
        if (look == null || motion == null) {
            return;
        }
        boolean[] wear = this.gear ? look.gear() : look.folk();
        for (int i = 0; i < this.options.length; i++) {
            this.options[i].visible = wear[i];
        }
        if (this.pavise >= 0) {
            this.options[this.pavise].visible = state.pavise;
        }
        for (ModelPart part : this.fine) {
            part.visible = state.near;
        }
        RulerMotion.Clip clip = motion.clip(state.move);
        this.stages(state, clip);
        if (clip != null) {
            for (RulerMotion.Hide hide : clip.hides) {
                if (hide.bone().charAt(0) != '+' && state.moveTime >= hide.from() && state.moveTime < hide.to()) {
                    ModelPart part = this.find.apply(hide.bone());
                    if (part != null) {
                        part.visible = false;
                    }
                }
            }
        }
        float[] pose = state.pose;
        if (pose != null && pose.length == motion.size()) {
            this.pose(motion, pose, state.animator);
        }
    }

    /** Welche Spannung des Bogens oder der Armbrust zu sehen ist, und das Horn an den Lippen. */
    private void stages(TroopRenderState state, RulerMotion.@Nullable Clip clip) {
        for (int i = 0; i < this.shown.length; i++) {
            int stage = this.shownStage[i];
            boolean crossbow = this.shownGroup[i].startsWith("wp_cross") || this.shownGroup[i].startsWith("wp_arba");
            boolean visible = stage == (crossbow && state.loaded ? 2 : 0);
            if (clip != null && clip.tells(this.shownGroup[i])) {
                visible = clip.shows(this.shownNames[i], state.moveTime) || visible && !crossbow;
            }
            this.shown[i].visible = visible;
        }
    }

    private void pose(RulerMotion motion, float[] pose, @Nullable RulerAnimator animator) {
        if (this.parts.length != motion.bones.length) {
            this.parts = new ModelPart[motion.bones.length];
            for (int i = 0; i < this.parts.length; i++) {
                this.parts[i] = this.find.apply(motion.bones[i].name());
            }
        }
        int moves = motion.bones.length * 4;
        for (int i = 0; i < this.parts.length; i++) {
            ModelPart part = this.parts[i];
            if (part == null) {
                continue;
            }
            this.set(part, this.turn.set(pose[i * 4], pose[i * 4 + 1], pose[i * 4 + 2], pose[i * 4 + 3]));
            int m = motion.bones[i].moved();
            if (m >= 0) {
                int o = moves + m * 3;
                RulerMotion.Bone bone = motion.bones[i];
                part.x = bone.x() + pose[o];
                part.y = bone.y() + pose[o + 1];
                part.z = bone.z() + pose[o + 2];
            }
        }
        if (animator == null) {
            return;
        }
        @Nullable ModelPart[][] chains = this.links.computeIfAbsent(motion, m -> {
            ModelPart[][] out = new ModelPart[m.chains.length][];
            for (int c = 0; c < out.length; c++) {
                RulerMotion.Link[] chain = m.chains[c].links();
                out[c] = new ModelPart[chain.length];
                for (int k = 0; k < chain.length; k++) {
                    out[c][k] = this.find.apply(chain[k].bone());
                }
            }
            return out;
        });
        for (int c = 0; c < chains.length; c++) {
            for (int k = 0; k < chains[c].length; k++) {
                ModelPart part = chains[c][k];
                Quaternionf local = part == null ? null : animator.link(c, k);
                if (local != null) {
                    this.set(part, this.turn.set(local));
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
