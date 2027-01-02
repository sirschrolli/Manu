package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.renderer.nether.NetherRenderers;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.SeveredLimb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Abgerissene Glieder der Zombies (seit 2.0): Arme, Beine und Köpfe aus ihren eigenen Modellen geschnitten, dazu die Stümpfe. Jedes Glied liegt mit
 * seiner Mitte im Ursprung und steht aufrecht wie am Körper.
 */
public final class LimbParts {
    public static final RenderType STUMPS = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/undead/stumpf.png"));

    private final Map<Shambler.Kind, Map<SeveredLimb.Part, ModelPart>> limbs = new EnumMap<>(Shambler.Kind.class);
    private final Map<SeveredLimb.Part, ModelPart> ends = new EnumMap<>(SeveredLimb.Part.class);

    public LimbParts(EntityRendererProvider.Context context) {
        for (Shambler.Kind kind : Shambler.Kind.values()) {
            ModelPart root = context.bakeLayer(switch (kind) {
                case REVENANT, MUMMY, DROWNED -> MonsterRenderers.UNDEAD;
                case VILLAGER -> ModModelLayers.CITIZEN;
                case BRISTLING -> NetherRenderers.BORSTLING;
            });
            Map<SeveredLimb.Part, ModelPart> parts = new EnumMap<>(SeveredLimb.Part.class);
            parts.put(SeveredLimb.Part.RIGHT_ARM, piece(root.getChild("right_arm"), -4.0f, 12.0f, -1.0f, 4.0f));
            parts.put(SeveredLimb.Part.LEFT_ARM, piece(root.getChild("left_arm"), -4.0f, 12.0f, 1.0f, 4.0f));
            parts.put(SeveredLimb.Part.RIGHT_LEG, piece(root.getChild("right_leg"), 5.0f, 14.0f, 0.0f, 8.5f));
            parts.put(SeveredLimb.Part.LEFT_LEG, piece(root.getChild("left_leg"), 5.0f, 14.0f, 0.0f, 8.5f));
            ModelPart head = root.getChild("head");
            PartPose middle = PartPose.offset(0.0f, 4.0f, 0.0f);
            head.setInitialPose(middle);
            head.loadPose(middle);
            parts.put(SeveredLimb.Part.HEAD, ZombieJoints.part(List.of(), Map.of("head", head), PartPose.ZERO));
            this.limbs.put(kind, parts);
        }
        for (SeveredLimb.Part part : SeveredLimb.Part.values()) {
            this.ends.put(part, switch (part) {
                case RIGHT_ARM, LEFT_ARM -> end(-6.0f, 1.55f, -1.0f);
                case RIGHT_LEG, LEFT_LEG -> end(-3.5f, 1.55f, -1.0f);
                case HEAD -> end(4.0f, 2.4f, 1.0f);
            });
        }
    }

    /** Was von einem Arm oder Bein zwischen diesen Höhen liegt, um seine Mitte herum. */
    private static ModelPart piece(ModelPart limb, float lo, float hi, float x, float y) {
        List<ModelPart.Cube> cubes = new ArrayList<>();
        cut(limb, lo, hi, x, y, cubes);
        ZombieJoints.children(limb).values().forEach(layer -> cut(layer, lo, hi, x, y, cubes));
        return ZombieJoints.part(cubes, Map.of(), PartPose.ZERO);
    }

    private static void cut(ModelPart part, float lo, float hi, float x, float y, List<ModelPart.Cube> out) {
        for (ModelPart.Cube cube : ZombieJoints.cubes(part)) {
            if (cube.maxY > lo && cube.minY < hi) {
                out.add(ZombieJoints.slice(cube, lo, hi, x, y, 0.0f));
            }
        }
    }

    /** Eine Scheibe Fleisch mit dem Knochen darin, der in Richtung {@code way} (−1: nach oben) herausragt. */
    private static ModelPart end(float at, float half, float way) {
        return ZombieJoints.part(List.of(flesh(-half, at + (way < 0.0f ? -0.35f : -0.25f), -half, 2.0f * half, 0.6f, 2.0f * half),
                bone(-0.6f, way < 0.0f ? at - 1.7f : at, -0.6f, 1.2f, 1.7f, 1.2f)), Map.of(), PartPose.ZERO);
    }

    static ModelPart.Cube flesh(float x, float y, float z, float dx, float dy, float dz) {
        return new ModelPart.Cube(0, 0, x, y, z, dx, dy, dz, 0.0f, 0.0f, 0.0f, false, 32.0f, 16.0f, EnumSet.allOf(Direction.class));
    }

    static ModelPart.Cube bone(float x, float y, float z, float dx, float dy, float dz) {
        return new ModelPart.Cube(21, 0, x, y, z, dx, dy, dz, 0.0f, 0.0f, 0.0f, false, 32.0f, 16.0f, EnumSet.allOf(Direction.class));
    }

    public ModelPart limb(Shambler.Kind kind, SeveredLimb.Part part) {
        return this.limbs.get(kind).get(part);
    }

    /** Das Ende, an dem es abgerissen ist. */
    public ModelPart end(SeveredLimb.Part part) {
        return this.ends.get(part);
    }

    private static String pick(String[] names, int look) {
        return names[Mth.clamp(look, 0, names.length - 1)];
    }

    /** Das Bild dessen, von dem das Glied stammt. */
    public static Identifier texture(Shambler.LimbLook look) {
        String path = switch (look.kind()) {
            case REVENANT -> "undead/" + pick(MonsterRenderers.ZOMBIE_NAMES, look.look());
            case MUMMY -> "undead/" + pick(MonsterRenderers.HUSK_NAMES, look.look());
            case DROWNED -> "undead/" + pick(MonsterRenderers.DROWNED_NAMES, look.look());
            case VILLAGER -> {
                VillageProfession[] all = VillageProfession.values();
                VillageProfession profession = all[Mth.clamp(look.look() >> 3, 0, all.length - 1)];
                yield "undead_villager/" + profession.id() + "_" + (Mth.clamp(look.look() & 7, 0, profession.variants() - 1) + 1);
            }
            case BRISTLING -> "piglin/" + (look.look() == 0 ? "moder_karmesin" : "moder_aschen");
        };
        return KingdomsAtWar.id("textures/entity/" + path + ".png");
    }
}
