package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet die Herrscher der Reiche (seit 2.0): die vier großen und die vier Kampfarten der kleineren, jede mit eigenem Modell und eigenen
 * Bewegungen ({@link RulerMotion}); Umhang und Haar schwingen nach, und wo eine Klinge schnell durch die Luft fährt, blitzt für einen
 * Augenblick ihr Weg auf. Bei den kleineren sieht jeder anders aus ({@link LordTraits}, {@link LordTextures}).
 */
public class RulerRenderer extends MobRenderer<RealmWarriorEntity, RulerRenderState, RulerModel> {
    private static final RenderType TRAIL = RenderTypes.entityTranslucentEmissive(KingdomsAtWar.id("textures/entity/ruler/trail.png"));
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final Map<RulerLook, Identifier> WHOLE = new EnumMap<>(RulerLook.class);
    private static final Map<RulerLook, Identifier> BROKEN = new EnumMap<>(RulerLook.class);
    /** Was im Dunkeln leuchtet (nur manche haben etwas). */
    private static final Map<RulerLook, RenderType> GLOW = new EnumMap<>(RulerLook.class);

    static {
        for (RulerLook look : RulerLook.values()) {
            if (look.great()) {
                WHOLE.put(look, texture(look.id()));
                BROKEN.put(look, texture(look.id() + "_broken"));
            }
        }
        GLOW.put(RulerLook.MORWEN, RenderTypes.eyes(texture("morwen_glow")));
    }

    /** Die Herrscher, die man in dieser Welt sah (für ihre Bossleisten). */
    private static final Set<RealmLordEntity> SEEN = Collections.newSetFromMap(new WeakHashMap<>());
    private static long searched;

    private final Map<RulerLook, RulerModel> models = new EnumMap<>(RulerLook.class);
    /** Haltung und Schwung jedes Herrschers, den man gerade sieht. */
    private final Map<RealmWarriorEntity, RulerAnimator> animators = new WeakHashMap<>();

    public RulerRenderer(EntityRendererProvider.Context context) {
        super(context, model(context, RulerLook.HARALD), 0.6f);
        this.models.put(RulerLook.HARALD, this.model);
        for (RulerLook look : RulerLook.values()) {
            if (look != RulerLook.HARALD) {
                this.models.put(look, model(context, look));
            }
        }
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, RulerRenderState state, float yRot, float xRot) {
                RenderType glow = GLOW.get(RulerLook.byId(state.look));
                if (glow != null && !state.isInvisible) {
                    collector.order(1).submitModel(this.getParentModel(), state, poseStack, glow, light, OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
                }
            }
        });
    }

    /**
     * Der Herrscher zu einer Bossleiste: {@code key} ist bei den großen die Gestalt, sonst der Rang seines Reichs, {@code name} der Name auf
     * der Leiste (zwei Grafen zugleich hat jeder seine eigene). Gibt es mehrere, der nächste.
     */
    public static @Nullable RealmLordEntity nearest(String key, @Nullable Component name) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return null;
        }
        RealmLordEntity best = best(key, name);
        if (best == null && Util.getMillis() - searched > 400L) {
            searched = Util.getMillis();                                                    // er steht vielleicht im Rücken und wurde noch nie gezeichnet
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof RealmLordEntity lord) {
                    SEEN.add(lord);
                }
            }
            best = best(key, name);
        }
        return best != null || name == null ? best : best(key, null);
    }

    private static @Nullable RealmLordEntity best(String key, @Nullable Component name) {
        Minecraft minecraft = Minecraft.getInstance();
        RealmLordEntity best = null;
        double near = Double.MAX_VALUE;
        for (RealmLordEntity lord : SEEN) {
            if (lord.isRemoved() || lord.level() != minecraft.level || !key.equals(lord.head().great() ? lord.look().id() : lord.realm().kind().id())
                    || name != null && !name.equals(lord.rulerName())) {
                continue;
            }
            double d = lord.distanceToSqr(minecraft.player);
            if (d < near) {
                near = d;
                best = lord;
            }
        }
        return best;
    }

    private static Identifier texture(String name) {
        return KingdomsAtWar.id("textures/entity/ruler/" + name + ".png");
    }

    private static RulerModel model(EntityRendererProvider.Context context, RulerLook look) {
        return new RulerModel(context.bakeLayer(ModModelLayers.ruler(look.id())), RulerMotion.of(look.id()), look.great() ? Set.of() : LordTraits.options(look.id()));
    }

    @Override
    public RulerRenderState createRenderState() {
        return new RulerRenderState();
    }

    @Override
    public Identifier getTextureLocation(RulerRenderState state) {
        return state.texture == null ? WHOLE.get(RulerLook.HARALD) : state.texture;
    }

    @Override
    public void extractRenderState(RealmWarriorEntity entity, RulerRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        if (!(entity instanceof RealmLordEntity lord)) {
            return;
        }
        RulerLook look = lord.look();
        RulerMotion motion = RulerMotion.of(look.id());
        SEEN.add(lord);
        state.look = look.id();
        state.broken = lord.isBroken();
        if (look.great()) {
            state.texture = (state.broken ? BROKEN : WHOLE).get(look);
            state.hidden = Set.of();
            state.trail = trailColor(look);
        } else {
            LordTraits traits = LordTraits.of(lord.head());
            state.texture = LordTextures.get(traits, state.broken);
            state.hidden = traits.hidden(state.broken);
            state.trail = ARGB.srgbLerp(0.30f, 0xFFFFFFFF, 0xFF000000 | traits.bright(0.8f)) & 0xFFFFFF;
        }
        state.move = lord.moveNumber();
        state.moveTime = lord.moveTime(partialTicks);
        if (entity.deathTime > 0) {
            state.hasRedOverlay = false;
            state.move = look.moves().number("faellt");
            state.moveTime = state.deathTime;
        }
        RulerAnimator animator = this.animators.get(entity);
        if (animator == null || animator.motion() != motion) {
            animator = new RulerAnimator(motion);
            this.animators.put(entity, animator);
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
        in.scale = look.scale() * state.scale;
        in.broken = state.broken;
        in.move = state.move;
        in.moveStart = entity.deathTime > 0 ? -1 : lord.moveSequence();
        in.moveTime = state.moveTime;
        in.hurt = entity.hurtDuration <= 0 ? 0.0f : Mth.clamp((entity.hurtTime - partialTicks) / entity.hurtDuration, 0.0f, 1.0f);
        in.looks = looks(motion.clip(state.move));
        state.animator = animator;
        state.pose = animator.update(in);
        int trails = animator.trailCount();
        while (state.trails.size() < trails) {
            state.trails.add(new ArrayList<>());
        }
        for (int i = 0; i < state.trails.size(); i++) {
            List<float[]> points = state.trails.get(i);
            points.clear();
            if (i < trails && entity.deathTime == 0) {
                animator.trail(i, in, points);
            }
        }
    }

    /** Wer kniet, taumelt oder fällt, sieht niemandem nach. */
    private static boolean looks(RulerMotion.Clip clip) {
        if (clip == null) {
            return true;
        }
        return switch (clip.name) {
            case "taumelt", "kniet_nieder", "kniet", "faellt", "bruch", "steht_auf" -> false;
            default -> true;
        };
    }

    @Override
    public void submit(RulerRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.texture == null) {
            return;                                                                         // seine Farben werden gerade erst gemischt
        }
        this.model = this.models.get(RulerLook.byId(state.look));
        super.submit(state, poseStack, collector, camera);
        if (!state.isInvisible) {
            trails(state.trails, state.trail, poseStack, collector);
        }
    }

    /** Die Wege der Klingen durch die Luft. */
    public static void trails(List<List<float[]>> trails, int color, PoseStack poseStack, SubmitNodeCollector collector) {
        for (List<float[]> points : trails) {
            if (visible(points)) {
                List<float[]> copy = round(points);
                collector.order(2).submitCustomGeometry(poseStack, TRAIL, (pose, buffer) -> ribbon(pose, buffer, copy, color));
            }
        }
    }

    /** Runde Bögen statt Ecken: zwischen je zwei Stationen der Klinge noch drei auf der Kurve durch ihre Nachbarn. */
    private static List<float[]> round(List<float[]> points) {
        int last = points.size() - 1;
        List<float[]> out = new ArrayList<>(last * 4 + 1);
        for (int i = 0; i < last; i++) {
            float[] b = points.get(i);
            float[] c = points.get(i + 1);
            out.add(b);
            if (b[6] <= 0.01f && c[6] <= 0.01f) {
                continue;
            }
            float[] a = points.get(Math.max(0, i - 1));
            float[] d = points.get(Math.min(last, i + 2));
            for (float t = 0.25f; t < 0.9f; t += 0.25f) {
                float[] between = new float[7];
                for (int k = 0; k < 6; k++) {
                    between[k] = b[k] + 0.5f * t * (c[k] - a[k] + t * (2.0f * a[k] - 5.0f * b[k] + 4.0f * c[k] - d[k] + t * (3.0f * (b[k] - c[k]) + d[k] - a[k])));
                }
                between[6] = Mth.lerp(t, b[6], c[6]);
                out.add(between);
            }
        }
        out.add(points.get(last));
        return out;
    }

    private static boolean visible(List<float[]> points) {
        for (float[] point : points) {
            if (point[6] > 0.02f) {
                return points.size() > 1;
            }
        }
        return false;
    }

    /** Stahl in der Farbe seines Reichs, sehr hell. */
    private static int trailColor(RulerLook look) {
        return switch (look) {
            case HARALD -> 0xFFF1DC;
            case MORWEN -> 0xFFD9DC;
            case KASIMIR -> 0xFFE7B0;
            case ANSGAR -> 0xE4F6FF;
            default -> 0xFFFFFF;
        };
    }

    /** Das Band, das die Klinge in die Luft zeichnet: vom Heft (durchsichtig) zur Spitze (hell), nach hinten verblassend. */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, List<float[]> points, int color) {
        for (int i = 0; i + 1 < points.size(); i++) {
            float[] a = points.get(i);
            float[] b = points.get(i + 1);
            int ca = ARGB.color(Math.round(205.0f * Mth.clamp(a[6], 0.0f, 1.0f)), color);
            int cb = ARGB.color(Math.round(205.0f * Mth.clamp(b[6], 0.0f, 1.0f)), color);
            if (a[6] <= 0.01f && b[6] <= 0.01f) {
                continue;
            }
            float ua = i / (float) points.size();
            float ub = (i + 1) / (float) points.size();
            for (int side = 0; side < 2; side++) {
                float n = side == 0 ? 1.0f : -1.0f;
                if (side == 0) {
                    vertex(pose, buffer, a[0], a[1], a[2], ua, 1.0f, ca, n);
                    vertex(pose, buffer, a[3], a[4], a[5], ua, 0.0f, ca, n);
                    vertex(pose, buffer, b[3], b[4], b[5], ub, 0.0f, cb, n);
                    vertex(pose, buffer, b[0], b[1], b[2], ub, 1.0f, cb, n);
                } else {
                    vertex(pose, buffer, b[0], b[1], b[2], ub, 1.0f, cb, n);
                    vertex(pose, buffer, b[3], b[4], b[5], ub, 0.0f, cb, n);
                    vertex(pose, buffer, a[3], a[4], a[5], ua, 0.0f, ca, n);
                    vertex(pose, buffer, a[0], a[1], a[2], ua, 1.0f, ca, n);
                }
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, float ny) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0f, ny, 0.0f);
    }

    @Override
    protected void scale(RulerRenderState state, PoseStack poseStack) {
        float scale = RulerLook.byId(state.look).scale();
        poseStack.scale(scale, scale, scale);
    }

    /** Er kippt im Tod nicht zur Seite: Er sinkt in die Knie und fällt vornüber (die Bewegung „faellt“). */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    /** Waffe und Umhang ragen weit über ihn hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(RealmWarriorEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(3.0, 1.5, 3.0);
    }
}
