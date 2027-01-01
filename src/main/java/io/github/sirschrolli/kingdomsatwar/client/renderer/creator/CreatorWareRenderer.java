package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.item.creator.LightBladeItem;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Die Beute Schrollis als Gegenstand (seit 2.0): Himmelsspeer, Lichtklinge und Weltkugel, geformt wie er selbst (tools/entitygen/rulers/schoepfer_beute.py). Der
 * Lichtreif am Speer kreist, die Klinge flackert und wächst zur Weltenklinge, an der Kugel ziehen Wolken, Reif und Mond. Ist der Speer geworfen, ist die Hand leer.
 */
public final class CreatorWareRenderer implements SpecialModelRenderer<CreatorWareRenderer.Ware> {
    /** Was man einem Stück ansieht: seit wann es wächst (−1: gar nicht) und bis wann es fort ist (Spielzeit). */
    public record Ware(long since, long away) {}

    private static final int BRIGHT = 0xF000F0;
    /** Wo die Klinge aus dem Griff kommt (Modelleinheiten) und wie lang sie ist. */
    private static final float LIGHT_ROOT = -4.3f;
    private static final float LIGHT_LENGTH = 24.0f;

    /** Die Teile der Rüstung: welche Knochen des gemeinsamen Netzes dazugehören und wie hoch ihre Mitte liegt (Modelleinheiten). */
    private enum Piece {
        HEAD(-9.0f, "kopf"), CHEST(9.0f, "brust", "arm_", "unterarm_"), LEGS(13.5f, "becken"), FEET(20.5f, "schiene_", "fuss_");

        private final float middle;
        private final List<String> roots;

        Piece(float middle, String... roots) {
            this.middle = middle;
            this.roots = List.of(roots);
        }

        private boolean has(String bone) {
            return this.roots.stream().anyMatch(bone::startsWith);
        }
    }

    private final String what;
    private final @Nullable Piece piece;
    private final CreatorShape shape;
    private final CreatorStance body;
    /** Die Klinge aus Licht für sich: Sie wächst mit dem, der sie hebt. */
    private final @Nullable CreatorStance light;
    private final CreatorMesh mesh = new CreatorMesh();
    private final RenderType solid;
    private final RenderType glow;

    /** {@code piece}: welches Teil der Rüstung (head, chest, legs, feet) – leer bei allem anderen. */
    CreatorWareRenderer(String what, String piece) {
        this.what = what;
        this.piece = piece.isEmpty() ? null : Piece.valueOf(piece.toUpperCase(Locale.ROOT));
        this.shape = CreatorShape.of(what);
        this.body = new CreatorStance(this.shape);
        this.light = this.shape.bone("licht") >= 0 ? new CreatorStance(this.shape) : null;
        this.solid = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/creator/" + what + ".png"));
        this.glow = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/creator/" + what + "_glow.png"));
    }

    @Override
    public @Nullable Ware extractArgument(ItemStack stack) {
        Long since = stack.get(ModDataComponents.SWELLS_SINCE.get());
        Long away = stack.get(ModDataComponents.HURLED_UNTIL.get());
        return since == null && away == null ? null : new Ware(since == null ? -1L : since, away == null ? -1L : away);
    }

    /** Wie weit die Klinge gewachsen ist (0 – 1), {@code t} Ticks nach dem Heben. */
    static float grown(float t) {
        if (t <= 0.0f || t >= LightBladeItem.WORLD_ENDS) {
            return 0.0f;
        }
        float up = Mth.clamp(t / (LightBladeItem.WORLD_FALLS - 3.0f), 0.0f, 1.0f);
        float down = Mth.clamp((LightBladeItem.WORLD_ENDS - t) / 5.0f, 0.0f, 1.0f);
        return up * up * (3.0f - 2.0f * up) * down * down * (3.0f - 2.0f * down);
    }

    @Override
    public void submit(@Nullable Ware ware, PoseStack poses, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = minecraft.level == null ? 0L : minecraft.level.getGameTime();
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (ware != null && ware.away > now) {
            return;
        }
        float t = now % 24000L + partial;
        if (this.piece == null) {
            pose(this.what, this.body, t, this.light == null);
        } else {
            still(this.body, this.piece);
        }
        poses.pushPose();
        poses.translate(0.5f, 0.5f, 0.5f);
        poses.rotate(new Quaternionf().rotationX(Mth.PI));                                // (im Netz zeigt y nach unten)
        if (this.piece != null) {
            poses.translate(0.0f, -this.piece.middle / 16.0f, 0.0f);
        }
        this.draw(this.body, poses, collector, light, overlay, 1.0f);
        if (this.light != null) {
            float k = ware != null && ware.since >= 0L ? grown(now - ware.since + partial) : 0.0f;
            this.light.pose(null);
            for (int b = 0; b < this.shape.bones.length; b++) {
                this.light.shown[b] = this.shape.bones[b].name().equals("licht");
            }
            float wide = (1.0f + 0.05f * Mth.sin(t * 1.9f)) * (1.0f + 2.2f * k);
            float tall = 1.0f + k * (float) (LightBladeItem.WORLD_LENGTH * 16.0 / LIGHT_LENGTH - 1.0);
            poses.translate(0.0f, LIGHT_ROOT / 16.0f, 0.0f);
            poses.scale(wide, tall, wide);
            poses.translate(0.0f, -LIGHT_ROOT / 16.0f, 0.0f);
            this.draw(this.light, poses, collector, BRIGHT, overlay, 0.94f + 0.06f * Mth.sin(t * 2.7f));
        }
        poses.popPose();
    }

    private void draw(CreatorStance stance, PoseStack poses, SubmitNodeCollector collector, int light, int overlay, float shine) {
        collector.submitCustomGeometry(poses, this.solid, (pose, buffer) -> this.mesh.draw(stance, false, pose, buffer, light, overlay, -1));
        collector.order(1).submitCustomGeometry(poses, this.glow, (pose, buffer) -> this.mesh.draw(stance, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY,
                ARGB.color(Math.round(255.0f * shine), 0xFFFFFF)));
    }

    /** Nur dieses Teil der Rüstung, in Ruhe. */
    private static void still(CreatorStance stance, Piece piece) {
        stance.pose((bone, name, turn, place) -> stance.shape.bones[bone].parent() >= 0 || piece.has(name) ? 1.0f : 0.0f);
    }

    /** Was sich an einem Stück von selbst bewegt. */
    static void pose(String what, CreatorStance stance, float t, boolean all) {
        stance.pose((bone, name, turn, place) -> {
            switch (name) {
                case "lichtreif" -> {
                    turn.rotateY(t * 0.13f);
                    place.y += Mth.sin(t * 0.11f) * 0.35f;
                }
                case "wolken" -> turn.rotateY(t * 0.016f);
                case "ring" -> turn.rotateXYZ(0.34f + Mth.sin(t * 0.05f) * 0.08f, t * 0.05f, 0.22f);
                case "mond" -> turn.rotateXYZ(-0.22f, t * 0.06f, 0.0f);
                case "kugel" -> turn.rotateY(t * 0.03f);
                case "licht" -> {
                    return all ? 1.0f : 0.0f;
                }
                default -> { }
            }
            return 1.0f;
        });
    }

    /** Die Ecken in Ruhe: Daran misst man, wo Schaft, Spitze und Schneide liegen (siehe HeldGrip). */
    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        CreatorStance still = new CreatorStance(this.shape);
        if (this.piece == null) {
            still.pose(null);
        } else {
            still(still, this.piece);
        }
        float middle = this.piece == null ? 0.0f : this.piece.middle;
        float[] q = this.shape.quads;
        for (int b = 0; b < this.shape.bones.length; b++) {
            CreatorShape.Bone bone = this.shape.bones[b];
            if (bone.name().equals("lichtreif")) {
                continue;
            }
            for (int i = bone.first(); i < bone.first() + bone.count(); i++) {
                int o = i * CreatorShape.STEP;
                for (int corner = 0; corner < 2; corner++) {
                    float x = q[o] + (corner == 0 ? 0.0f : q[o + 3] + q[o + 6]);
                    float y = q[o + 1] + (corner == 0 ? 0.0f : q[o + 4] + q[o + 7]);
                    float z = q[o + 2] + (corner == 0 ? 0.0f : q[o + 5] + q[o + 8]);
                    Vector3f p = still.where(b, x, y, z);
                    if (p != null) {
                        output.accept(new Vector3f(0.5f + p.x / 16.0f, 0.5f - (p.y - middle) / 16.0f, 0.5f - p.z / 16.0f));
                    }
                }
            }
        }
    }

    /** {@code what}: der Name des Netzes (himmelsspeer, lichtklinge, weltkugel, ruestung); {@code piece}: welches Teil der Rüstung (head, chest, legs, feet), sonst leer. */
    public record Unbaked(String what, String piece) implements SpecialModelRenderer.Unbaked<Ware> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.fieldOf("what").forGetter(Unbaked::what),
                Codec.STRING.optionalFieldOf("piece", "").forGetter(Unbaked::piece)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public CreatorWareRenderer bake(SpecialModelRenderer.BakingContext context) {
            return new CreatorWareRenderer(this.what, this.piece);
        }
    }
}
