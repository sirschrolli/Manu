package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.arms.ArmorBreak;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.WarChariotEntity;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Zeichnet die Truppen der Reiche (seit 2.0): zweiundzwanzig Rollen aus einem gemeinsamen Kleiderschrank ({@link TroopModel}), jede mit ihrer
 * eigenen Waffe und eigenen Bewegungen wie die Herrscher ({@link RulerMotion}, {@link RulerAnimator}). Ein Krieger besteht aus zwei Teilen: der
 * Ausrüstung (eine Textur je Reich) und dem Menschen darin (eine Textur je Hautton und Haarfarbe) – so malt die Grafikkarte ein ganzes Heer in
 * wenigen Zügen.
 */
public class TroopRenderer extends MobRenderer<RealmWarriorEntity, TroopRenderState, TroopModel> {
    /** Bis hierher (Blöcke) sieht man Schnallen und Pfeile im Köcher, bis dort wehen Umhänge und blitzen Klingen. */
    private static final double FINE = 20.0;
    private static final double SWAYS = 40.0;
    /** So viel höher (Blöcke) als seine Füße sitzt ein Reiter im Sattel: Dort liegt der Ursprung seiner Haltungen. */
    private static final float SEAT = 0.7f;
    /** So lange (Ticks) reißt der Lenker eines Streitwagens an den Zügeln, bevor er die Rosse antreibt. */
    private static final float PULLS = 9.0f;
    /** (Auch für den, der die eigenen Soldaten zeichnet.) */
    static final float SADDLE = SEAT;
    static final double CLOSE = FINE;
    static final double WINDY = SWAYS;

    /** Die beiden Modelle; alle Krieger teilen sie sich. */
    private record Models(TroopModel gear, TroopModel folk) {}

    private static final Map<EntityModelSet, Models> MODELS = new WeakHashMap<>();

    private final TroopModel folk;
    private final Map<RealmWarriorEntity, RulerAnimator> animators = new WeakHashMap<>();

    public TroopRenderer(EntityRendererProvider.Context context) {
        super(context, models(context).gear, 0.5f);
        this.folk = models(context).folk;
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, TroopRenderState state, float yRot, float xRot) {
                if (state.folk != null && !state.isInvisible) {
                    collector.order(0).submitModel(TroopRenderer.this.folk, state, poseStack, RenderTypes.entityCutout(state.folk), light,
                            LivingEntityRenderer.getOverlayCoords(state, 0.0f), -1, null, state.outlineColor);
                }
            }
        });
    }

    /** Der Kleiderschrank und die Leute, auch für andere, die sich daraus anziehen (der Gesandte). */
    static TroopModel gear(EntityRendererProvider.Context context) {
        return models(context).gear;
    }

    static TroopModel folk(EntityRendererProvider.Context context) {
        return models(context).folk;
    }

    /** Die weiße Fahne eines Herolds: derselbe Kleiderschrank, von dem nur die Fahne zu sehen ist (sie hat ihre eigene Farbe). */
    static TroopModel flag(EntityRendererProvider.Context context) {
        return new TroopModel(context.bakeLayer(ModModelLayers.TROOP_GEAR), TroopModel.Part.GEAR) {
            @Override
            protected TroopLook look(TroopRenderState state) {
                return TroopLook.whiteFlag();
            }
        };
    }

    private static Models models(EntityRendererProvider.Context context) {
        return MODELS.computeIfAbsent(context.getModelSet(), set -> new Models(new TroopModel(context.bakeLayer(ModModelLayers.TROOP_GEAR), TroopModel.Part.GEAR),
                new TroopModel(context.bakeLayer(ModModelLayers.TROOP_FOLK), TroopModel.Part.FOLK)));
    }

    @Override
    public TroopRenderState createRenderState() {
        return new TroopRenderState();
    }

    @Override
    public Identifier getTextureLocation(TroopRenderState state) {
        return state.gear == null ? net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation() : state.gear;
    }

    @Override
    public void extractRenderState(RealmWarriorEntity entity, TroopRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        int person = entity.getUUID().hashCode() + entity.variant() * 31;
        boolean aboard = entity.aboard();
        boolean drives = aboard && entity.drives() && entity.deathTime == 0;
        ArmorBreak.Step worn = ArmorBreak.step(entity);
        io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge badge = entity.badge();
        TroopLook look = drives ? TroopLook.driver(entity.role(), person, worn.now()) : badge != null ? TroopLook.captain(badge, worn.now())
                : TroopLook.of(entity.role(), entity.livery(), person, worn.now());
        if (aboard) {
            // auf dem Streitwagen steht er frei: Er dreht sich, wohin er will (im Sattel dreht sich nur der Rumpf)
            float head = Mth.rotLerp(partialTicks, entity.yHeadRotO, entity.yHeadRot);
            state.bodyRot = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
            state.yRot = Mth.wrapDegrees(head - state.bodyRot);
        }
        RulerMotion motion = RulerMotion.of("troop_" + look.moves());
        state.look = look;
        state.motion = motion;
        state.gear = TroopTextures.gear(entity.livery(), worn.now() > 0);
        if (worn.breaks() && state.gear != null) {
            TroopLook was = drives ? TroopLook.driver(entity.role(), person, worn.before()) : badge != null ? TroopLook.captain(badge, worn.before())
                    : TroopLook.of(entity.role(), entity.livery(), person, worn.before());
            ArmorBreak.shed(entity, look.lost(was), state.gear, worn.now());
        }
        state.folk = TroopTextures.folk(look.people());
        state.near = state.distanceToCameraSq < FINE * FINE;
        state.blink(entity, partialTicks);
        state.loaded = entity.isLoaded();
        state.pavise = entity.role() == WarriorRole.PAVISIER && !entity.hasPlanted();
        state.trail = ARGB.srgbLerp(0.22f, 0xFFFFFFFF, 0xFF000000 | entity.livery().color()) & 0xFFFFFF;
        state.move = entity.actNumber();
        state.moveTime = entity.actTime(partialTicks);
        int sequence = entity.actSequence();
        if (drives && entity.getVehicle() instanceof WarChariotEntity chariot) {
            // was er tut, sagt der Wagen: Steigen die Rosse, reißt er an den Zügeln, dann treibt er sie an
            state.move = -1;
            if (chariot.actNumber() == WarChariotEntity.REAR) {
                float time = chariot.actTime(partialTicks);
                boolean pulls = time < PULLS;
                state.move = motion.number(pulls ? "reisst" : "treibt");
                state.moveTime = pulls ? time : time - PULLS;
                sequence = chariot.actSequence() * 2 + (pulls ? 0 : 1);
            }
        }
        if (entity.deathTime > 0) {
            state.hasRedOverlay = false;
            RulerMotion.Clip fall = motion.clip((entity.getId() & 1) == 0 ? "faellt" : "faellt2", "faellt");
            state.move = motion.number(fall.name);
            state.moveTime = state.deathTime * fall.ticks / RealmWarriorEntity.FALL_TICKS;
        }
        RulerAnimator animator = this.animators.get(entity);
        if (animator == null || animator.motion() != motion) {
            animator = new RulerAnimator(motion);
            this.animators.put(entity, animator);
        }
        RulerAnimator.Input in = state.input;
        Vec3 at = entity.getPosition(partialTicks);
        in.time = entity.tickCount + partialTicks;
        state.sitting = entity.isPassenger() && !aboard;
        in.x = at.x;
        in.y = at.y + (state.sitting ? SEAT : 0.0);
        in.z = at.z;
        // (der Lenker federt im Takt der Fahrt; der Schütze steht)
        net.minecraft.world.entity.Entity mover = state.sitting || drives ? entity.getVehicle() : aboard ? null : entity;
        in.dx = mover == null ? 0.0 : mover.getX() - mover.xo;
        in.dz = mover == null ? 0.0 : mover.getZ() - mover.zo;
        in.bodyYaw = state.bodyRot;
        in.headYaw = state.yRot;
        in.headPitch = state.xRot;
        in.scale = state.scale;
        in.broken = entity.isAlert();
        in.eases = true;
        in.gait = entity.isPanicking() ? "flieht" : entity.isSneaking() ? "schleicht" : null;
        if (entity.isPanicking()) {
            // er schaut sich im Laufen um, ob noch jemand hinter ihm ist
            float look360 = Mth.sin(in.time * 0.14f + entity.getId());
            in.headYaw = 70.0f * Math.signum(look360) * Mth.clamp((Math.abs(look360) - 0.55f) * 3.0f, 0.0f, 1.0f);
            in.headPitch = 0.0f;
        }
        in.move = state.move;
        in.moveStart = entity.deathTime > 0 ? -1 : sequence;
        in.moveTime = state.moveTime;
        in.hurt = entity.hurtDuration <= 0 ? 0.0f : Mth.clamp((entity.hurtTime - partialTicks) / entity.hurtDuration, 0.0f, 1.0f);
        in.looks = entity.deathTime <= 0 && !entity.hasYielded();
        in.chains = look.chains();
        in.simple = state.distanceToCameraSq > SWAYS * SWAYS;
        state.animator = animator;
        state.pose = animator.update(in);
        int trails = in.simple ? 0 : animator.trailCount();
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

    @Override
    public void submit(TroopRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.gear == null || state.folk == null) {
            return;                                                                         // seine Farben werden gerade erst gemischt
        }
        poseStack.pushPose();
        if (state.sitting) {
            poseStack.translate(0.0f, SEAT, 0.0f);
        }
        super.submit(state, poseStack, collector, camera);
        if (!state.isInvisible) {
            RulerRenderer.trails(state.trails, state.trail, poseStack, collector);
        }
        poseStack.popPose();
    }

    /** Ein Hauptmann mit Namen (Teil 10) trägt ihn über dem Kopf, sobald man nahe genug ist. */
    @Override
    protected boolean shouldShowName(RealmWarriorEntity entity, double distanceSquared) {
        return entity.badge() != null && entity.isAlive() && distanceSquared < 26.0 * 26.0 && !(net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.army.CaptainsScreen)
                || super.shouldShowName(entity, distanceSquared);
    }

    /** Er kippt im Tod nicht zur Seite: Er fällt, wie es seine Bewegung sagt. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    /** Spieße, Lanzen und Banner ragen weit über ihn hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(RealmWarriorEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(2.5, 1.5, 2.5);
    }
}
