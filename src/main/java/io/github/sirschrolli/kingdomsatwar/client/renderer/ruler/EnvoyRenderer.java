package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.army.EnvoyScreen;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Zeichnet den Gesandten eines Reichs (seit 2.0 räumlich wie die Truppen): Samtwams, offener Überrock mit Pelz, Amtskette und Sendelbinde in den
 * Farben seines Reichs, dazu die Urkunde. Er verneigt sich, redet mit den Händen und rollt die Urkunde zum Lesen auf (Bewegungen „court“).
 */
public class EnvoyRenderer extends MobRenderer<RealmEnvoyEntity, TroopRenderState, TroopModel> {
    private static final double FINE = 20.0;
    private static final double SWAYS = 40.0;

    private final TroopModel folk;
    private final Map<RealmEnvoyEntity, RulerAnimator> animators = new WeakHashMap<>();

    public EnvoyRenderer(EntityRendererProvider.Context context) {
        super(context, TroopRenderer.gear(context), 0.5f);
        this.folk = TroopRenderer.folk(context);
        TroopModel flag = TroopRenderer.flag(context);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, TroopRenderState state, float yRot, float xRot) {
                if (state.flag != null && !state.isInvisible) {
                    collector.order(0).submitModel(flag, state, poseStack, RenderTypes.entityCutout(state.flag), light, LivingEntityRenderer.getOverlayCoords(state, 0.0f), -1, null,
                            state.outlineColor);
                }
            }
        });
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, TroopRenderState state, float yRot, float xRot) {
                if (state.folk != null && !state.isInvisible) {
                    collector.order(0).submitModel(EnvoyRenderer.this.folk, state, poseStack, RenderTypes.entityCutout(state.folk), light,
                            LivingEntityRenderer.getOverlayCoords(state, 0.0f), -1, null, state.outlineColor);
                }
            }
        });
    }

    @Override
    public TroopRenderState createRenderState() {
        return new TroopRenderState();
    }

    @Override
    public Identifier getTextureLocation(TroopRenderState state) {
        return state.gear == null ? MissingTextureAtlasSprite.getLocation() : state.gear;
    }

    @Override
    public void extractRenderState(RealmEnvoyEntity envoy, TroopRenderState state, float partialTicks) {
        super.extractRenderState(envoy, state, partialTicks);
        // ein Herold kommt unter der weißen Fahne (Teil 10)
        boolean white = envoy.getMainHandItem().is(Items.BANNER.pick(DyeColor.WHITE));
        TroopLook look = white ? TroopLook.herald(envoy.getUUID().hashCode()) : TroopLook.envoy(envoy.getUUID().hashCode());
        state.flag = white ? TroopTextures.white() : null;
        RulerMotion motion = RulerMotion.of("troop_" + look.moves());
        state.look = look;
        state.motion = motion;
        state.gear = TroopTextures.gear(envoy.realm(), false);
        state.folk = TroopTextures.folk(look.people());
        state.near = state.distanceToCameraSq < FINE * FINE;
        state.move = -1;
        int gesture = envoy.gesture();
        if (gesture > 0 && gesture < RealmEnvoyEntity.CLIPS.size()) {
            RulerMotion.Clip clip = motion.clip(RealmEnvoyEntity.CLIPS.get(gesture));
            state.moveTime = envoy.gestureTime(partialTicks);
            if (clip != null && state.moveTime < clip.ticks) {
                state.move = motion.number(clip.name);
            }
        }
        if (envoy.deathTime > 0) {
            state.hasRedOverlay = false;
            RulerMotion.Clip fall = motion.clip("faellt2", "faellt");
            state.move = motion.number(fall.name);
            state.moveTime = state.deathTime * fall.ticks / RealmEnvoyEntity.FALL_TICKS;
        }
        RulerAnimator animator = this.animators.compute(envoy, (e, known) -> known == null || known.motion() != motion ? new RulerAnimator(motion) : known);
        RulerAnimator.Input in = state.input;
        Vec3 at = envoy.getPosition(partialTicks);
        in.time = envoy.tickCount + partialTicks;
        in.x = at.x;
        in.y = at.y;
        in.z = at.z;
        in.dx = envoy.getX() - envoy.xo;
        in.dz = envoy.getZ() - envoy.zo;
        in.bodyYaw = state.bodyRot;
        in.headYaw = state.yRot;
        in.headPitch = state.xRot;
        in.scale = state.scale;
        in.broken = false;
        in.eases = true;
        in.move = state.move;
        in.moveStart = envoy.deathTime > 0 ? -1 : envoy.gestureCount();
        in.moveTime = state.moveTime;
        in.hurt = envoy.hurtDuration <= 0 ? 0.0f : Mth.clamp((envoy.hurtTime - partialTicks) / envoy.hurtDuration, 0.0f, 1.0f);
        in.looks = envoy.deathTime <= 0 && gesture != RealmEnvoyEntity.READS;
        in.chains = look.chains();
        in.simple = state.distanceToCameraSq > SWAYS * SWAYS;
        state.animator = animator;
        state.pose = animator.update(in);
    }

    @Override
    public void submit(TroopRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.gear != null && state.folk != null) {                                     // (sonst werden seine Farben gerade erst gemischt)
            super.submit(state, poseStack, collector, camera);
        }
    }

    /** Er kippt im Tod nicht zur Seite: Er fällt, wie es seine Bewegung sagt. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    @Override
    protected AABB getBoundingBoxForCulling(RealmEnvoyEntity envoy, float partialTicks) {
        return super.getBoundingBoxForCulling(envoy, partialTicks).inflate(0.8, 0.4, 0.8);
    }

    /** In seinem eigenen Fenster (sein Bild im Rahmen) steht kein Namensschild über ihm. */
    @Override
    protected boolean shouldShowName(RealmEnvoyEntity envoy, double distanceSquared) {
        return !(Minecraft.getInstance().gui.screen() instanceof EnvoyScreen) && !(Minecraft.getInstance().gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.army.FeudOfferScreen)
                && super.shouldShowName(envoy, distanceSquared);
    }
}
