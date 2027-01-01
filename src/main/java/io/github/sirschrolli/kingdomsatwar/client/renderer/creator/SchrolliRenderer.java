package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerAnimator;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerMotion;
import io.github.sirschrolli.kingdomsatwar.client.renderer.sky.GlowRenderTypes;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorBody;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity.Attack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Schrolli der Schöpfer (neu seit 2.0): ein mächtiger Engel mit Muskelpanzer, Kriegsrock und Umhang, geflügeltem Reif und sechs Schwingen aus einzelnen Federn.
 * Jede seiner Künste hat eine eigene Bewegung ({@link CreatorBody#clip}), in der Luft führt er den Speer, am Boden die Klinge aus Licht; beide ziehen eine Spur aus
 * Licht hinter sich her. In der Wahren Gestalt kreisen zwei Räder voller Augen um ihn, beim Allmächtigen drei, und über dem Reif brennt eine Krone aus Flammen.
 * Fliegt er, legt er sich in seine Bahn.
 *
 * <p>Beim Erscheinen, beim Wechsel der Gestalt, im Lichtsprung und im Vergehen leuchtet sein ganzer Leib auf.
 */
public class SchrolliRenderer extends MobRenderer<SchrolliEntity, SchrolliRenderState, CreatorModel> {
    public static final float SCALE = 2.0f;
    /** Nur für die Vorführung: eine Kunst und ihr Augenblick, die alle Schöpfer zeigen (-1: aus). */
    public static volatile int debugAttack = -1;
    public static volatile float debugTime;
    public static volatile float debugGround = 1.0f;
    public static volatile float debugWalk;
    private static final Identifier[] BODY = {tex("schrolli_1"), tex("schrolli_2"), tex("schrolli_3"), tex("stern")};
    private static final RenderType[] GLOW = {RenderTypes.eyes(tex("schrolli_1_glow")), RenderTypes.eyes(tex("schrolli_2_glow")), RenderTypes.eyes(tex("schrolli_3_glow")),
            GlowRenderTypes.glow(tex("stern_glow"))};
    private static final RenderType WHITE = RenderTypes.eyes(tex("white"));
    private static final RenderType RIM = GlowRenderTypes.glow(tex("white"));
    /** Farben je Gestalt: der Schein um ihn, die weiche Spur seiner Waffen, ihre gleißende Schneide. */
    private static final int[] SHINE = {0xFFD890, 0xA890FF, 0xFFA040, 0x80D8FF};
    private static final int[] SOFT = {0xFFB030, 0xA050FF, 0xFF6A10, 0x4090FF};
    private static final int[] CORE = {0xFFF4D0, 0xD8F8FF, 0xFFF0B0, 0xF0FFFF};
    private static final int BRIGHT = 0xF000F0;

    /** Was sich jeder Schöpfer, den man sieht, von Bild zu Bild merkt. */
    private static final class Figure {
        final RulerAnimator animator = new RulerAnimator(CreatorBody.motion());
        private @Nullable Leib leib;
        float time = Float.NaN;
        float ahead;
        float aside;

        /** Sein Leib: der aus Fleisch und Gold, als Sternenwesen der aus Licht. */
        Leib leib(boolean star) {
            if (this.leib == null || this.leib.star != star) {
                this.leib = new Leib(star);
            }
            return this.leib;
        }
    }

    private static final class Leib {
        final boolean star;
        final CreatorPose pose;
        final Ribbon[] wings = new Ribbon[6];

        Leib(boolean star) {
            this.star = star;
            this.pose = new CreatorPose(CreatorBody.motion(), star ? "stern" : "schrolli");
            for (int i = 0; i < 6; i++) {
                this.wings[i] = new Ribbon(this.pose.shape.bone("w" + (i / 2 + 1) + "_" + ((i & 1) == 0 ? "r" : "l") + "_p0"), this.pose.shape);
            }
        }
    }

    /** Das Band, das eine Schwinge in die Luft zieht, wenn sie schlägt: die Wege von Mitte und Spitze ihrer äußersten Feder, fest im Raum. */
    private static final class Ribbon {
        private static final int MANY = 24;
        private static final float STAYS = 4.0f;
        private final int bone;
        private final float length;
        private final double[] ring = new double[MANY * 6];
        private final float[] times = new float[MANY];
        private int head;
        private int count;

        Ribbon(int bone, CreatorShape shape) {
            this.bone = bone;
            this.length = shape.reach(bone);
        }

        void add(float time, Vec3 at, @Nullable Vector3f inner, @Nullable Vector3f outer) {
            if (inner == null || outer == null || this.count > 0 && Math.abs(time - this.times[this.head]) > 8.0f) {
                this.count = 0;
            }
            if (inner == null || outer == null) {
                return;
            }
            if (this.count < 2 || time - this.times[Math.floorMod(this.head - 1, MANY)] >= 0.25f) {
                this.head = (this.head + 1) % MANY;
                this.count = Math.min(MANY, this.count + 1);
            }
            int o = this.head * 6;
            this.ring[o] = at.x + inner.x;
            this.ring[o + 1] = at.y + inner.y;
            this.ring[o + 2] = at.z + inner.z;
            this.ring[o + 3] = at.x + outer.x;
            this.ring[o + 4] = at.y + outer.y;
            this.ring[o + 5] = at.z + outer.z;
            this.times[this.head] = time;
        }

        /** Wie {@link RulerAnimator#trail}: je Stelle Mitte, Spitze und wie hell – nur was schnell ist, leuchtet. */
        void draw(float time, Vec3 at, List<float[]> out) {
            double px = 0.0;
            double py = 0.0;
            double pz = 0.0;
            float before = 0.0f;
            for (int k = 0; k < this.count; k++) {
                int i = Math.floorMod(this.head - k, MANY);
                float age = time - this.times[i];
                if (age > STAYS || age < 0.0f) {
                    break;
                }
                int o = i * 6;
                double x = this.ring[o + 3];
                double y = this.ring[o + 4];
                double z = this.ring[o + 5];
                float fast = 0.0f;
                if (k > 0) {
                    double way = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz)) / Math.max(0.02f, age - before);
                    fast = Mth.clamp(((float) way - 0.7f) / 1.1f, 0.0f, 1.0f);
                }
                px = x;
                py = y;
                pz = z;
                before = age;
                out.add(new float[] {(float) (this.ring[o] - at.x), (float) (this.ring[o + 1] - at.y), (float) (this.ring[o + 2] - at.z), (float) (x - at.x), (float) (y - at.y),
                        (float) (z - at.z), 0.75f * fast * (1.0f - age / STAYS)});
            }
            if (out.size() > 1) {
                out.getFirst()[6] = out.get(1)[6];
            }
        }
    }

    private final Map<SchrolliEntity, Figure> figures = new WeakHashMap<>();
    private final CreatorModel shining = CreatorModel.create(true);
    private final CreatorMesh mesh = new CreatorMesh();
    private final ItemModelResolver items;

    public SchrolliRenderer(EntityRendererProvider.Context context) {
        super(context, CreatorModel.create(false), 2.6f);
        this.items = context.getItemModelResolver();
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poses, SubmitNodeCollector collector, int light, SchrolliRenderState state, float yRot, float xRot) {
                if (!state.isInvisible && state.figure != null) {
                    SchrolliRenderer.this.shine(poses, collector, state);
                    if (state.copying > 0.01f) {
                        copied(poses, collector, state);
                    }
                }
            }
        });
    }

    private static Identifier tex(String name) {
        return KingdomsAtWar.id("textures/entity/creator/" + name + ".png");
    }

    /** Was an ihm leuchtet – und wenn er aufblitzt, der ganze Leib. */
    private void shine(PoseStack poses, SubmitNodeCollector collector, SchrolliRenderState state) {
        float t = state.ageInTicks;
        float glow = 0.90f + Mth.sin(t * 0.09f) * 0.06f + Mth.sin(t * 0.41f) * 0.04f;
        if ((state.flags & SchrolliEntity.FLAG_GLARE) != 0) {
            glow = 1.0f;
        }
        RenderType type = GLOW[state.form - 1];
        if (state.form == 4) {
            this.stars(poses, collector, state, type, glow);
            return;
        }
        if (state.dark > 0.02f) {
            poses.pushPose();
            poses.last().pose().scaleLocal(0.04f);
            collector.order(1).submitModel(this.shining, state, poses, type, BRIGHT, OverlayTexture.NO_OVERLAY, white(glow * state.fade), null, state.outlineColor);
            poses.popPose();
            return;
        }
        collector.order(1).submitModel(this.shining, state, poses, type, BRIGHT, OverlayTexture.NO_OVERLAY, white(glow * state.fade), null, state.outlineColor);
        if (state.form > 1 && state.fade > 0.99f && state.deathTime <= 0.0f) {
            // das Weltall (die Glut) in Gewand und Schwingen schimmert ein zweites Mal, langsam pulsierend
            float pulse = state.form == 2 ? 0.22f + Mth.sin(t * 0.07f) * 0.12f : 0.24f + Mth.sin(t * 0.13f) * 0.09f + Mth.sin(t * 0.47f) * 0.05f;
            collector.order(2).submitModel(this.shining, state, poses, type, BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(Math.round(pulse * 255.0f),
                    state.form == 2 ? 0xD8B0FF : 0xFFB060), null, state.outlineColor);
        }
        if (state.flash > 0.01f) {
            int tint = state.form == 2 ? 0xE8D8FF : 0xFFF6E0;
            collector.order(3).submitModel(this.getParentModel(), state, poses, WHITE, BRIGHT, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.round(Mth.clamp(state.flash * state.fade, 0.0f, 1.0f) * 255.0f), tint), null, state.outlineColor);
        }
    }

    /**
     * Das Sternenwesen: Sein Leib ist ein Loch in der Welt, hinter dem in der Tiefe Sterne ziehen; darüber Nebel, das Sternbild und seine Schwingen aus Licht, und wo man ihn
     * nur noch streift, ein heller Rand.
     */
    private void stars(PoseStack poses, SubmitNodeCollector collector, SchrolliRenderState state, RenderType type, float glow) {
        CreatorPose body = state.figure;
        float t = state.ageInTicks;
        if (state.fade > 0.5f) {
            collector.submitCustomGeometry(poses, RenderTypes.endGateway(), (pose, buffer) -> this.mesh.draw(body, CreatorMesh.Part.NIGHT, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY, -1));
        }
        int shine = ARGB.color(Math.round(255.0f * Mth.clamp(glow * 0.92f * state.fade, 0.0f, 1.0f)), 0xFFFFFF);
        collector.order(1).submitCustomGeometry(poses, type, (pose, buffer) -> this.mesh.draw(body, CreatorMesh.Part.SHINING, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY, shine));
        int rim = ARGB.color(Math.round((215.0f + 30.0f * Mth.sin(t * 0.08f)) * state.fade), 0xA8E4FF);
        collector.order(2).submitCustomGeometry(poses, RIM, (pose, buffer) -> this.mesh.draw(body, CreatorMesh.Part.RIM, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY, rim));
        if (state.flash > 0.01f) {
            collector.order(3).submitModel(this.shining, state, poses, WHITE, BRIGHT, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.round(Mth.clamp(state.flash * state.fade, 0.0f, 1.0f) * 255.0f), 0xE0F8FF), null, state.outlineColor);
        }
    }

    /** Die Waffe, die er dir nachgebildet hat: riesig und aus Licht, in seiner rechten Faust. */
    private static void copied(PoseStack poses, SubmitNodeCollector collector, SchrolliRenderState state) {
        CreatorPose body = state.figure;
        int hand = body.shape.bone("weapon_r");
        Vector3f at = body.where(hand, 0.0f, 0.0f, 0.0f);
        if (at == null) {
            return;
        }
        poses.pushPose();
        poses.translate(at.x / 16.0f, at.y / 16.0f, at.z / 16.0f);
        poses.rotate(new Quaternionf().setFromNormalized(body.turn(hand)));
        poses.rotate(Axis.XP.rotationDegrees(180.0f));                        // (an seiner Faust zeigt die Klinge nach −y, bei einem Gegenstand nach +y)
        float size = 2.35f * state.copying * (1.0f + 0.02f * Mth.sin(state.ageInTicks * 0.4f));
        poses.scale(size, size, size);
        state.copied.submit(poses, collector, BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poses.popPose();
    }

    private CreatorModel getParentModel() {
        return this.model;
    }

    private static int white(float alpha) {
        return ARGB.color(Math.round(Mth.clamp(alpha, 0.0f, 1.0f) * 255.0f), 0xFFFFFF);
    }

    /** Im Vergehen wird er durchsichtig (das letzte Fünftel). */
    private static float fade(float death) {
        if (death <= 0.0f) {
            return 1.0f;
        }
        float d = Mth.clamp(death / SchrolliEntity.DEATH_TICKS, 0.0f, 1.0f);
        return d < 0.82f ? 1.0f : Math.max(0.0f, 1.0f - (d - 0.82f) / 0.12f);
    }

    /** Wie hell seine ganze Gestalt gerade aufleuchtet. */
    private static float flash(SchrolliEntity entity, Attack attack, float a, float age) {
        if (entity.deathTime > 0) {
            float d = entity.deathTime / (float) SchrolliEntity.DEATH_TICKS;
            return Mth.clamp((d - 0.55f) * 2.2f, 0.0f, 1.0f) + Mth.sin(age * 0.8f) * 0.06f * d;
        }
        return switch (attack) {
            case AWAKEN -> Math.max(Mth.clamp(1.0f - a / 40.0f, 0.0f, 1.0f), 0.8f * Mth.clamp(1.0f - Math.abs(a - SchrolliEntity.AWAKEN_LAND) / 10.0f, 0.0f, 1.0f));
            case ASCEND -> a < SchrolliEntity.ASCEND_SHATTER ? Mth.square(Mth.clamp(a / SchrolliEntity.ASCEND_SHATTER, 0.0f, 1.0f))
                    : Mth.clamp(1.0f - (a - SchrolliEntity.ASCEND_REVEAL) / 40.0f, 0.0f, 1.0f);
            case TRANSCEND -> a < SchrolliEntity.TRANSCEND_COLLAPSE ? 0.8f * Mth.square(Mth.clamp(a / SchrolliEntity.TRANSCEND_COLLAPSE, 0.0f, 1.0f))
                    : Mth.clamp(1.0f - (a - SchrolliEntity.TRANSCEND_REVEAL) / 50.0f, 0.0f, 1.0f);
            case UNBIND -> a < SchrolliEntity.UNBIND_BURST ? Mth.square(Mth.clamp(a / SchrolliEntity.UNBIND_BURST, 0.0f, 1.0f)) : Mth.clamp(1.0f - (a - SchrolliEntity.UNBIND_REVEAL) / 44.0f, 0.0f, 1.0f);
            case SOLAR_JUDGMENT -> Mth.clamp(1.0f - Math.abs(a - SchrolliEntity.SOLAR_FINAL) / 12.0f, 0.0f, 0.8f);
            case BLINK -> Math.max(Mth.clamp(1.0f - Math.abs(a - 4.0f) / 4.0f, 0.0f, 1.0f), Mth.clamp(1.0f - Math.abs(a - 16.0f) / 5.0f, 0.0f, 1.0f));
            case RECREATION -> 0.22f + Mth.sin(age * 0.25f) * 0.14f;
            case WORD -> Mth.clamp((a - 20.0f) / 36.0f, 0.0f, 1.0f) * (a < 58.0f ? 0.7f : 0.0f);
            case SUPERNOVA -> a > 120.0f && a < 145.0f ? Mth.clamp((a - 120.0f) / 20.0f, 0.0f, 0.7f) : 0.0f;
            // die Landung: Die Klinge formt sich in einem Aufleuchten
            case DESCEND -> Mth.clamp(1.0f - Math.abs(a - SchrolliEntity.DESCEND_LAND - 2.0f) / 9.0f, 0.0f, 0.55f);
            case RISE -> Mth.clamp(1.0f - Math.abs(a - SchrolliEntity.RISE_LIFT) / 8.0f, 0.0f, 0.4f);
            default -> 0.0f;
        };
    }

    @Override
    public Identifier getTextureLocation(SchrolliRenderState state) {
        return BODY[state.form - 1];
    }

    @Override
    protected @Nullable RenderType getRenderType(SchrolliRenderState state, boolean visible, boolean seeThrough, boolean outlined) {
        if (!visible && !seeThrough && !outlined) {
            return null;
        }
        Identifier texture = this.getTextureLocation(state);
        if (outlined && !visible) {
            return RenderTypes.outline(texture);
        }
        return seeThrough || state.fade < 0.99f ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutoutCull(texture);
    }

    @Override
    protected int getModelTint(SchrolliRenderState state) {
        // hat er die Sonne verschlungen, ist er nur noch ein schwarzer Umriss, in dem leuchtet, was leuchtet
        int c = Math.round(255.0f * (1.0f - 0.96f * state.dark));
        return ARGB.color(Math.round(Mth.clamp(state.fade, 0.0f, 1.0f) * 255.0f), c, c, c);
    }

    /** Wie finster es durch „Die Sonne verschlingen“ gerade ist (0 – 1). */
    public static float dark(Attack attack, float time) {
        return attack != Attack.SUN_EATER ? 0.0f : Mth.clamp((time - SchrolliEntity.SUN_GONE + 6.0f) / 6.0f, 0.0f, 1.0f) * Mth.clamp((SchrolliEntity.SUN_BACK + 5.0f - time) / 5.0f, 0.0f, 1.0f);
    }

    @Override
    public SchrolliRenderState createRenderState() {
        return new SchrolliRenderState();
    }

    @Override
    public void extractRenderState(SchrolliEntity entity, SchrolliRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        Attack attack = entity.currentAttack();
        float time = entity.attackTime(partialTicks);
        float ground = Mth.lerp(partialTicks, entity.groundO, entity.ground);
        boolean grounded = entity.hasFlag(SchrolliEntity.FLAG_GROUND);
        boolean shown = debugAttack >= 0;
        if (shown) {
            // Vorführung: eine Haltung festhalten
            attack = Attack.values()[debugAttack];
            time = debugTime;
            ground = debugGround;
            grounded = ground > 0.5f;
        }
        state.attack = attack.ordinal();
        state.attackTime = time;
        state.form = entity.phase();
        state.flags = entity.flags();
        state.fade = fade(entity.deathTime > 0 ? entity.deathTime + partialTicks : 0.0f);
        state.flash = flash(entity, attack, time, state.ageInTicks);
        if ((state.flags & SchrolliEntity.FLAG_HIDDEN) != 0) {
            state.isInvisible = true;
        }
        // (ein Treffer blitzt nur kurz rot auf: Sonst stünde er im Kampf dauernd in Rot; und im Vergehen nicht, er vergeht in Licht)
        state.hasRedOverlay = entity.hurtTime > 6 && entity.deathTime == 0;
        state.dark = dark(attack, time);
        ItemStack copy = entity.copied();
        state.copying = attack != Attack.COPY_WEAPON || copy.isEmpty() ? 0.0f
                : Mth.clamp((time - SchrolliEntity.COPY_FROM) / 5.0f, 0.0f, 1.0f) * Mth.clamp((SchrolliEntity.COPY_TO + 4.0f - time) / 4.0f, 0.0f, 1.0f);
        if (state.copying > 0.0f) {
            this.items.updateForLiving(state.copied, copy, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
        } else {
            state.copied.clear();
        }
        this.move(entity, state, attack, time, ground, grounded, partialTicks, shown);
    }

    /** Rechnet seine Haltung aus. */
    private void move(SchrolliEntity entity, SchrolliRenderState state, Attack attack, float time, float ground, boolean grounded, float partialTicks, boolean shown) {
        Figure figure = this.figures.computeIfAbsent(entity, e -> new Figure());
        Leib leib = figure.leib(state.form == 4);
        RulerMotion motion = figure.animator.motion();
        String name = entity.deathTime > 0 ? "faellt" : CreatorBody.clip(attack, state.form > 1);
        RulerMotion.Clip clip = name == null ? null : motion.clip(name);
        if (entity.deathTime > 0) {
            time = entity.deathTime + partialTicks;
        }
        RulerAnimator.Input in = state.input;
        Vec3 at = entity.getPosition(partialTicks);
        in.time = entity.tickCount + partialTicks;
        in.x = at.x;
        in.y = at.y;
        in.z = at.z;
        in.dx = entity.getX() - entity.xo;
        in.dz = entity.getZ() - entity.zo;
        in.bodyYaw = state.bodyRot;
        in.headYaw = state.yRot;
        in.headPitch = state.xRot;
        in.scale = SCALE * state.scale;
        in.broken = grounded;
        in.eases = true;
        in.fade = 5.0f;
        in.runAt = 0.40f;
        in.still = !grounded;
        in.move = clip == null ? -1 : motion.number(name);
        in.moveStart = entity.deathTime > 0 ? -1 : entity.attackStart();
        in.moveTime = time;
        in.hurt = entity.hurtDuration <= 0 ? 0.0f : Mth.clamp((entity.hurtTime - partialTicks) / entity.hurtDuration, 0.0f, 1.0f);
        in.looks = entity.deathTime == 0 && attack != Attack.STUNNED;
        if (shown) {
            in.dx = -Mth.sin(state.bodyRot * Mth.DEG_TO_RAD) * debugWalk * 0.2;
            in.dz = Mth.cos(state.bodyRot * Mth.DEG_TO_RAD) * debugWalk * 0.2;
        }
        // wer fliegt, legt sich in seine Bahn: nach vorn, wenn er vorwärts jagt, zur Seite in der Kurve
        float yaw = state.bodyRot * Mth.DEG_TO_RAD;
        float ahead = (float) (-in.dx * Mth.sin(yaw) + in.dz * Mth.cos(yaw));
        float aside = (float) (in.dx * Mth.cos(yaw) + in.dz * Mth.sin(yaw));
        float dt = Float.isNaN(figure.time) ? 20.0f : Mth.clamp(in.time - figure.time, 0.0f, 20.0f);
        float follow = 1.0f - (float) Math.exp(-dt * 0.22f);
        float air = grounded || entity.deathTime > 0 ? 0.0f : 1.0f;
        figure.time = in.time;
        figure.ahead += (Mth.clamp(ahead * 0.55f, -0.35f, 0.62f) * air - figure.ahead) * follow;
        figure.aside += (Mth.clamp(aside * 0.50f, -0.42f, 0.42f) * air - figure.aside) * follow;
        in.leanAhead = figure.ahead;
        in.leanAside = figure.aside;
        float[] pose = figure.animator.update(in);

        CreatorPose.Look look = state.look;
        look.form = state.form;
        look.seconds = state.ageInTicks / 20.0f;
        look.beat = Mth.lerp(partialTicks, entity.wingO, entity.wing);
        look.halo = (state.flags & SchrolliEntity.FLAG_HALO) == 0;
        look.orb = (state.flags & SchrolliEntity.FLAG_ORB) == 0;
        look.sword = Mth.clamp(ground, 0.0f, 1.0f);
        look.spear = 1.0f - look.sword;
        look.open = !grounded;
        if (clip != null) {
            if (clip.shows("spear", time)) {
                look.spear = 1.0f;
            }
            if (clip.hides("sword", time)) {
                look.sword = 0.0f;
            }
            if (clip.shows("open_l", time)) {
                look.open = true;
            } else if (clip.shows("fist_l", time)) {
                look.open = false;
            }
        }
        if (state.copying > 0.0f) {
            look.sword *= 1.0f - state.copying;
        }
        look.wheels = state.form < 2 ? 0.0f : attack == Attack.ASCEND ? grown(time - SchrolliEntity.ASCEND_REVEAL) : attack == Attack.UNBIND && state.form == 4
                ? grown(time - SchrolliEntity.UNBIND_REVEAL - 30.0f) : 1.0f;
        look.unfolded = attack == Attack.UNBIND ? Mth.clamp((time - SchrolliEntity.UNBIND_REVEAL - 4.0f) / 62.0f, 0.0f, 1.0f) : 1.0f;
        look.watcher.set(model(in, Minecraft.getInstance().gameRenderer.mainCamera().position().subtract(at)));
        look.crown = state.form < 3 ? 0.0f : attack == Attack.TRANSCEND ? grown(time - SchrolliEntity.TRANSCEND_REVEAL) : 1.0f;
        if (entity.deathTime > 0) {
            // im Vergehen sinken die Räder in sich zusammen, die Flammen erlöschen
            float left = Mth.clamp(1.0f - (entity.deathTime + partialTicks - 100.0f) / 90.0f, 0.0f, 1.0f);
            look.wheels *= left;
            look.crown *= left;
        }
        float grow = attack == Attack.WORLD_BLADE ? swell(time, 6.0f, 32.0f, 100.0f, 128.0f) : attack == Attack.SUN_CLEAVE ? 0.4f * swell(time, 4.0f, 26.0f, 56.0f, 76.0f) : 0.0f;
        look.longer = 1.0f + grow * ((float) SchrolliEntity.WORLD_BLADE_REACH * CreatorBody.UNITS / Math.max(0.5f, state.scale) - 21.0f - 36.0f) / 36.0f;
        look.wider = 1.0f + 0.9f * grow;
        CreatorPose body = leib.pose;
        body.cull = BeastView.culls();
        body.smallest = (float) Math.sqrt(state.distanceToCameraSq) / 120.0f / Math.max(0.5f, state.scale);
        body.set(figure.animator, pose, look);
        state.figure = body;

        int trails = figure.animator.trailCount();
        while (state.trails.size() < trails + leib.wings.length) {
            state.trails.add(new ArrayList<>());
        }
        boolean there = entity.deathTime == 0 && !state.isInvisible;
        for (int i = 0; i < state.trails.size(); i++) {
            state.trails.get(i).clear();
            if (there && i < trails) {
                figure.animator.trail(i, in, state.trails.get(i));
            } else if (i >= trails && i - trails < leib.wings.length) {
                Ribbon wing = leib.wings[i - trails];
                wing.add(in.time, at, there ? feet(in, body.where(wing.bone, 0.0f, wing.length * 0.45f, 0.0f)) : null,
                        there ? feet(in, body.where(wing.bone, 0.0f, wing.length, 0.0f)) : null);
                wing.draw(in.time, at, state.trails.get(i));
            }
        }
        state.haloAt = feet(in, body.where(body.shape.bone("halo"), 0.0f, 0.0f, 0.0f));
        state.orbAt = feet(in, body.where(body.shape.bone("orb"), 0.0f, 0.0f, 0.0f));
        int head = body.shape.bone("head");
        state.leftEye = feet(in, body.where(head, 1.35f, -3.9f, -4.1f));
        state.rightEye = feet(in, body.where(head, -1.35f, -3.9f, -4.1f));
        state.heartAt = feet(in, body.where(body.shape.bone("herz"), 0.0f, 0.0f, 0.0f));
        int light = body.shape.bone("light");
        state.bladeFrom = look.sword > 0.05f ? feet(in, body.where(light, 0.0f, 0.0f, 0.0f)) : null;
        state.bladeTo = look.sword > 0.05f ? feet(in, body.where(light, 0.0f, -37.0f, 0.0f)) : null;
    }

    /** Umgekehrt: aus dem Raum (Blöcke, von seinen Füßen aus) ins Modell. */
    private static Vector3f model(RulerAnimator.Input in, Vec3 at) {
        Vector3f v = new Vector3f((float) -at.x, (float) -at.y, (float) at.z);
        new Quaternionf().rotationY(-(in.bodyYaw - 180.0f) * Mth.DEG_TO_RAD).transform(v);
        return v.mul(16.0f / in.scale).add(0.0f, 24.016f, 0.0f);
    }

    private static float grown(float ticks) {
        float u = Mth.clamp(ticks / 40.0f, 0.0f, 1.0f);
        return u * u * (3.0f - 2.0f * u);
    }

    /** 0 bis {@code a}, 1 von {@code b} bis {@code c}, 0 ab {@code d}. */
    private static float swell(float t, float a, float b, float c, float d) {
        float u = Mth.clamp((t - a) / (b - a), 0.0f, 1.0f) * (1.0f - Mth.clamp((t - c) / (d - c), 0.0f, 1.0f));
        return u * u * (3.0f - 2.0f * u);
    }

    /** Aus dem Modell (Einheiten) in den Raum: Blöcke, von seinen Füßen aus. */
    private static @Nullable Vector3f feet(RulerAnimator.Input in, @Nullable Vector3f p) {
        if (p == null) {
            return null;
        }
        Vector3f v = new Quaternionf().rotationY((in.bodyYaw - 180.0f) * Mth.DEG_TO_RAD).transform(p.sub(0.0f, 24.016f, 0.0f).mul(in.scale / 16.0f));
        return v.set(-v.x, -v.y, v.z);
    }

    // ------------------------------------------------------------------ Licht um ihn

    @Override
    public void submit(SchrolliRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poses, collector, camera);
        if (state.isInvisible || state.figure == null) {
            return;
        }
        if (state.dark > 0.02f) {
            // in der Finsternis bleibt nur, was an ihm leuchtet: so dicht vors Auge geholt, dass kein Dunst dazwischen liegt (das Bild bleibt dasselbe)
            poses.pushPose();
            poses.last().pose().scaleLocal(0.04f);
            this.lights(state, poses, collector, camera);
            poses.popPose();
        } else {
            this.lights(state, poses, collector, camera);
        }
    }

    private void lights(SchrolliRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        float fade = state.fade * (state.deathTime > 0.0f ? Math.max(0.0f, 1.0f - state.deathTime / SchrolliEntity.DEATH_TICKS) : 1.0f);
        float t = state.ageInTicks;
        int form = state.form - 1;
        float s = state.scale;
        // hinter dem Strahlenkranz ein Lichthof, der atmet; beim Allmächtigen eine ganze Sonne
        if (state.haloAt != null) {
            poses.pushPose();
            poses.translate(state.haloAt.x, state.haloAt.y, state.haloAt.z);
            float size = (form == 2 ? 9.0f : 5.4f + form) * s * (1.0f + Mth.sin(t * 0.07f) * 0.06f);
            DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, size, ARGB.color(Math.round((form == 2 ? 120 : 84) * fade), SHINE[form]), 0.0f);
            if (form == 2) {
                DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, size * 0.55f, ARGB.color(Math.round(110 * fade), 0xFFF0C0), 0.0f);
                DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.STAR4, size * 0.9f, ARGB.color(Math.round(90 * fade), 0xFFE0A0), t * 0.6f);
            }
            poses.popPose();
        }
        // seine Augen glimmen, und wenn er zürnt, gleißen sie
        boolean glare = (state.flags & SchrolliEntity.FLAG_GLARE) != 0;
        for (Vector3f eye : new Vector3f[] {state.leftEye, state.rightEye}) {
            if (eye != null) {
                poses.pushPose();
                poses.translate(eye.x, eye.y, eye.z);
                DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, (glare ? 1.6f : 0.55f) * s, ARGB.color(Math.round((glare ? 230 : 110) * fade), SHINE[form]), 0.0f);
                if (glare) {
                    DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.STAR4, 1.5f * s, ARGB.color(Math.round(200 * fade), 0xFFFFFF), 45.0f);
                }
                poses.popPose();
            }
        }
        if (state.heartAt != null) {
            // der Stern in seiner Brust, und um das ganze Wesen ein weiter, blasser Schein
            float beat = 1.0f + 0.10f * Mth.sin(t * 0.5f);
            poses.pushPose();
            poses.translate(state.heartAt.x, state.heartAt.y, state.heartAt.z);
            DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, 2.6f * s * beat, ARGB.color(Math.round(150 * fade), 0x9CE4FF), 0.0f);
            DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.STAR4, 2.0f * s * beat, ARGB.color(Math.round(170 * fade), 0xFFFFFF), t * 0.4f);
            DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, 13.0f * s, ARGB.color(Math.round(34 * fade), 0x6078FF), 0.0f);
            poses.popPose();
        }
        if (state.orbAt != null) {
            poses.pushPose();
            poses.translate(state.orbAt.x, state.orbAt.y, state.orbAt.z);
            DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, 2.3f * s, ARGB.color(Math.round(70 * fade), 0x80C0FF), 0.0f);
            poses.popPose();
        }
        if (state.bladeFrom != null && state.bladeTo != null) {
            glowBlade(state, poses, collector, camera, fade);
        }
        for (List<float[]> trail : state.trails) {
            trail(trail, poses, collector, SOFT[form], CORE[form], fade);
        }
    }

    /** Der Schein der Klinge: ein weiches Band, das sich immer dem Auge zudreht. */
    private static void glowBlade(SchrolliRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera, float fade) {
        Vector3f a = new Vector3f(state.bladeFrom);
        Vector3f b = new Vector3f(state.bladeTo);
        Vector3f eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
        Vector3f along = new Vector3f(b).sub(a);
        Vector3f side = new Vector3f(along).cross(eye.sub(new Vector3f(a).add(b).mul(0.5f)));
        if (side.lengthSquared() < 1.0e-6f || along.lengthSquared() < 1.0e-4f) {
            return;
        }
        float flicker = 0.88f + 0.08f * Mth.sin(state.ageInTicks * 0.7f) + 0.04f * Mth.sin(state.ageInTicks * 1.9f);
        side.normalize(0.5f * state.scale * state.look.wider);
        int color = SOFT[state.form - 1];
        int out = ARGB.color(0, color);
        // zwei Hüllen ineinander, innen schmal und hell, außen breit und matt; zur Spitze hin laufen sie aus
        collector.order(4).submitCustomGeometry(poses, RenderTypes.lightning(), (pose, buffer) -> {
            for (int shell = 0; shell < 2; shell++) {
                int in = ARGB.color(Math.round((shell == 0 ? 95 : 42) * fade * flicker), color);
                float wide = shell == 0 ? 0.55f : 1.25f;
                int parts = 8;
                for (int i = 0; i < parts; i++) {
                    float u = i / (float) parts;
                    float v = (i + 1) / (float) parts;
                    Vector3f p = new Vector3f(a).lerp(b, u * 1.04f);
                    Vector3f q = new Vector3f(a).lerp(b, v * 1.04f);
                    Vector3f ps = new Vector3f(side).mul(wide * taper(u));
                    Vector3f qs = new Vector3f(side).mul(wide * taper(v));
                    int pc = i == 0 ? out : in;
                    int qc = i == parts - 1 ? out : in;
                    band(pose, buffer, new Vector3f(p).add(ps), new Vector3f(q).add(qs), q, p, out, out, qc, pc);
                    band(pose, buffer, p, q, new Vector3f(q).sub(qs), new Vector3f(p).sub(ps), pc, qc, out, out);
                }
            }
        });
    }

    /** So breit ist der Schein je Stelle der Klinge: am Heft und an der Spitze schmal. */
    private static float taper(float u) {
        return (float) Math.sqrt(Math.max(0.0f, 4.0f * (0.06f + 0.94f * u) * (1.0f - u)));
    }

    /** Die Spur einer Waffe: ein weiches, breites Band und daran die gleißende Schneide (je Stelle Anfang, Spitze und wie hell, siehe {@link RulerAnimator#trail}). */
    private static void trail(List<float[]> points, PoseStack poses, SubmitNodeCollector collector, int soft, int core, float fade) {
        boolean any = false;
        for (float[] point : points) {
            any |= point[6] > 0.02f;
        }
        if (!any || points.size() < 2) {
            return;
        }
        List<float[]> round = io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerRenderer.round(points);
        collector.order(4).submitCustomGeometry(poses, RenderTypes.lightning(), (pose, buffer) -> {
            for (int i = 0; i + 1 < round.size(); i++) {
                float[] p = round.get(i);
                float[] q = round.get(i + 1);
                float a = Mth.clamp(p[6], 0.0f, 1.0f) * fade;
                float b = Mth.clamp(q[6], 0.0f, 1.0f) * fade;
                if (a <= 0.01f && b <= 0.01f) {
                    continue;
                }
                Vector3f p0 = new Vector3f(p[0], p[1], p[2]);
                Vector3f p1 = new Vector3f(p[3], p[4], p[5]);
                Vector3f q0 = new Vector3f(q[0], q[1], q[2]);
                Vector3f q1 = new Vector3f(q[3], q[4], q[5]);
                band(pose, buffer, p0, p1, q1, q0, ARGB.color(0, soft), ARGB.color(Math.round(190 * a), soft), ARGB.color(Math.round(190 * b), soft), ARGB.color(0, soft));
                Vector3f pe = new Vector3f(p0).lerp(p1, 0.72f);
                Vector3f qe = new Vector3f(q0).lerp(q1, 0.72f);
                band(pose, buffer, pe, p1, q1, qe, ARGB.color(Math.round(30 * a), core), ARGB.color(Math.round(255 * a), core), ARGB.color(Math.round(255 * b), core),
                        ARGB.color(Math.round(30 * b), core));
            }
        });
    }

    /** Ein Viereck mit Farben je Ecke, von beiden Seiten sichtbar. */
    private static void band(PoseStack.Pose pose, VertexConsumer buffer, Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, int c0, int c1, int c2, int c3) {
        buffer.addVertex(pose, p0.x, p0.y, p0.z).setColor(c0);
        buffer.addVertex(pose, p1.x, p1.y, p1.z).setColor(c1);
        buffer.addVertex(pose, p2.x, p2.y, p2.z).setColor(c2);
        buffer.addVertex(pose, p3.x, p3.y, p3.z).setColor(c3);
        buffer.addVertex(pose, p3.x, p3.y, p3.z).setColor(c3);
        buffer.addVertex(pose, p2.x, p2.y, p2.z).setColor(c2);
        buffer.addVertex(pose, p1.x, p1.y, p1.z).setColor(c1);
        buffer.addVertex(pose, p0.x, p0.y, p0.z).setColor(c0);
    }

    @Override
    protected void scale(SchrolliRenderState state, PoseStack poseStack) {
        poseStack.scale(SCALE, SCALE, SCALE);
    }

    /** Er kippt im Tod nicht zur Seite: er vergeht in Licht. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    /** Schwingen, Speer und Räder ragen weit über ihn hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(SchrolliEntity entity, float partialTicks) {
        double more = (entity.currentAttack() == Attack.WORLD_BLADE ? 24.0 : entity.isEternal() ? 9.0 : 6.0) * entity.getScale();
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(more);
    }

    @Override
    protected int getBlockLightLevel(SchrolliEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected float getShadowStrength(SchrolliRenderState state) {
        return 0.4f;
    }
}
