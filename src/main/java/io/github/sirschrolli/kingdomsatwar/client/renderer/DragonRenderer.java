package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModel;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModels;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonBanner;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonDye;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonFooting;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonGear;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonPoser;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonRiders;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonSkin;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonMarks;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Zeichnet die Drachen (seit 2.0 geformt wie auf dem Bild, mit dem die Mod begann): je Art und Altersstufe eine eigene Gestalt aus tools/wesen/drache.py,
 * bewegt von {@link DragonPoser}, dazu die Flughaut ({@link DragonSkin}) und alles, was an ihnen leuchtet.
 */
public class DragonRenderer extends MobRenderer<DragonEntity, DragonRenderState, BeastModel<DragonRenderState>> {
    /** So groß ist ein ausgewachsener Drache im Vergleich zu einem gewöhnlichen Wesen (für die Wahl der Feinheit). */
    private static final float GREAT = 1.7f;
    private static final BeastModels<DragonRenderState> MODELS = new BeastModels<>(state -> state.pose);
    private static final Map<Identifier, RenderType> SKINS = new HashMap<>();

    private final Map<DragonEntity, DragonPoser> posers = new WeakHashMap<>();
    private final DragonPoser.Input in = new DragonPoser.Input();

    public DragonRenderer(EntityRendererProvider.Context context) {
        super(context, MODELS.get(new BeastPose(shape(DragonBreed.FIRE, DragonStage.ADULT)), BeastModel.Layer.BODY), 1.5f);
        DragonDye.reset();                                                             // (neue Ressourcen, neue Zeichner)
        this.addLayer(new DragonGear(this));
        this.addLayer(new DragonBanner(this, context.getSprites()));
        this.addLayer(new Wings());
        this.addLayer(new Glow());
    }

    /** Die Gestalt dieser Art in diesem Alter. */
    public static BeastShape shape(DragonBreed breed, DragonStage stage) {
        return BeastShape.of("drache_" + breed.shape() + "_" + stage.ordinal());
    }

    /** Sein Gedächtnis für Bewegungen (auch für alles, was wissen muss, wo Maul oder Sattel gerade sind). */
    public DragonPoser poser(DragonEntity dragon) {
        BeastShape shape = shape(dragon.getBreed(), dragon.getStage());
        DragonPoser poser = this.posers.get(dragon);
        if (poser == null || poser.shape != shape) {
            poser = new DragonPoser(shape, dragon.getUUID().hashCode());
            this.posers.put(dragon, poser);
        }
        return poser;
    }

    @Override
    public DragonRenderState createRenderState() {
        return new DragonRenderState();
    }

    @Override
    public void extractRenderState(DragonEntity dragon, DragonRenderState state, float partialTicks) {
        super.extractRenderState(dragon, state, partialTicks);
        LivingEntity owner = dragon.perchedOn();
        if (owner != null) {
            // genau dort, wo die Schulter in diesem Bild ist (sein eigener Platz hinkt der Bewegung des Spielers hinterher)
            Vec3 at = DragonRiders.perch(owner, dragon.perchRight(), partialTicks);
            state.x = at.x;
            state.y = at.y;
            state.z = at.z;
            state.bodyRot = Mth.rotLerp(partialTicks, owner.yBodyRotO, owner.yBodyRot);
        }
        state.dragonType = dragon.getDragonType();
        state.stage = dragon.getStage();
        state.dye = dragon.dye();
        state.armor = dragon.getBodyArmorItem();
        DragonPoser poser = this.pose(dragon, partialTicks);
        state.pose = poser.out;
        state.pose.cull = BeastView.culls();
        state.skin = new DragonSkin(poser);
        String armor = dragon.rideable() ? DragonGear.armor(state.armor) : null;
        state.armorPose = armor == null ? null : poser.dress(armor);
        state.saddlePose = dragon.rideable() && dragon.isSaddled() ? poser.dress("sattel") : null;
        if (state.saddlePose != null) {
            poser.show(state.saddlePose, "taschen", dragon.hasBags());
            poser.show(state.saddlePose, "fahne", !dragon.banner().isEmpty());
        }
        state.banner = state.saddlePose == null || dragon.banner().isEmpty() ? null : DragonBanner.hang(poser, dragon.banner());
        int scars = dragon.scars();
        int rings = dragon.rings();
        state.marksPose = scars + rings > 0 && (dragon.getStage().ordinal() >= 2 || dragon.getBreed() == DragonBreed.PYGMY) ? poser.dress("zeichen") : null;
        if (state.marksPose != null) {
            for (int i = 1; i <= DragonMarks.SCARS; i++) {
                poser.show(state.marksPose, "narbe" + i, i <= scars);
                poser.show(state.marksPose, "narbe" + i + "_b", i <= scars);
            }
            for (int i = 1; i <= DragonMarks.RINGS; i++) {
                poser.show(state.marksPose, "ring" + i, i <= rings);
            }
        }
        if (dragon.deathTime > 9) {
            state.hasRedOverlay = false;                                               // (nur kurz rot, nicht die ganze Zeit)
        }
    }

    /** Auf der eigenen Schulter sieht man ihn nur von außen, nicht mit den eigenen Augen (sonst stünde er mitten im Bild). */
    @Override
    public boolean shouldRender(DragonEntity dragon, Frustum culler, double camX, double camY, double camZ, float partialTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (dragon.isPerched() && dragon.perchedOn() == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) {
            return false;
        }
        return super.shouldRender(dragon, culler, camX, camY, camZ, partialTicks);
    }

    /** Seine Haltung in diesem Augenblick (wer zuerst fragt, rechnet; danach steht sie für dieses Bild fest). */
    public DragonPoser pose(DragonEntity dragon, float partialTicks) {
        DragonPoser poser = this.poser(dragon);
        DragonPoser.Input in = this.in;
        in.time = dragon.tickCount + partialTicks;
        in.x = Mth.lerp(partialTicks, dragon.xo, dragon.getX());
        in.y = Mth.lerp(partialTicks, dragon.yo, dragon.getY());
        in.z = Mth.lerp(partialTicks, dragon.zo, dragon.getZ());
        in.yaw = Mth.rotLerp(partialTicks, dragon.yBodyRotO, dragon.yBodyRot);
        in.scale = Math.max(0.05f, dragon.getScale());
        in.air = Mth.lerp(partialTicks, dragon.airBlendO, dragon.airBlend);
        in.flap = Mth.lerp(partialTicks, dragon.flapPhaseO, dragon.flapPhase) / Mth.TWO_PI;
        double dx = dragon.isPassenger() ? 0.0 : dragon.getX() - dragon.xo;
        double dz = dragon.isPassenger() ? 0.0 : dragon.getZ() - dragon.zo;
        in.speed = (float) Math.sqrt(dx * dx + dz * dz);
        in.climb = (float) (dragon.getY() - dragon.yo);
        in.bank = Mth.lerp(partialTicks, dragon.bankO, dragon.bank);
        in.pitch = Mth.lerp(partialTicks, dragon.flightPitchO, dragon.flightPitch);
        in.spin = dragon.flight().spin(partialTicks);
        in.over = dragon.flight().over(partialTicks) + 0.95f * Mth.lerp(partialTicks, dragon.lockBlendO, dragon.lockBlend);      // (im Knäuel steil aufgerichtet)
        in.pace = Mth.lerp(partialTicks, dragon.strideSpeedO, dragon.strideSpeed);
        in.sit = Mth.lerp(partialTicks, dragon.sitBlendO, dragon.sitBlend) * (1.0f - in.air);
        in.sleep = Mth.lerp(partialTicks, dragon.sleepBlendO, dragon.sleepBlend) * (1.0f - in.air);
        in.daze = Mth.lerp(partialTicks, dragon.dazeBlendO, dragon.dazeBlend) * (1.0f - in.air);
        in.hurt = dragon.hurtTime > 0 && dragon.hurtDuration > 0 ? Mth.clamp((dragon.hurtTime - partialTicks) / dragon.hurtDuration, 0.0f, 1.0f) : 0.0f;
        in.death = dragon.deathTime > 0 ? dragon.deathTime + partialTicks : 0.0f;
        in.lookYaw = Mth.wrapDegrees(Mth.rotLerp(partialTicks, dragon.yHeadRotO, dragon.yHeadRot) - in.yaw);
        in.lookPitch = dragon.getXRot(partialTicks);
        in.aims = dragon.breathes();
        if (in.aims) {
            org.joml.Vector3fc aim = dragon.breathAim();
            in.lookYaw = Mth.wrapDegrees((float) (-Mth.atan2(aim.x(), aim.z()) * Mth.RAD_TO_DEG) - in.yaw);
            in.lookPitch = (float) (-Mth.atan2(aim.y(), Mth.sqrt(aim.x() * aim.x() + aim.z() * aim.z())) * Mth.RAD_TO_DEG);
        }
        in.perched = dragon.isPerched();
        LivingEntity owner = dragon.perchedOn();
        if (owner != null) {
            in.x = Mth.lerp(partialTicks, owner.xo, owner.getX());
            in.y = Mth.lerp(partialTicks, owner.yo, owner.getY());
            in.z = Mth.lerp(partialTicks, owner.zo, owner.getZ());
            in.yaw = Mth.rotLerp(partialTicks, owner.yBodyRotO, owner.yBodyRot);
            in.lookYaw = Mth.wrapDegrees(Mth.rotLerp(partialTicks, dragon.yHeadRotO, dragon.yHeadRot) - in.yaw);
            in.speed = 0.0f;
            in.climb = 0.0f;
        }
        in.ridden = dragon.isVehicle();
        in.mount = Mth.lerp(partialTicks, dragon.mountBlendO, dragon.mountBlend);
        in.act = dragon.act();
        in.since = in.act == null ? 0.0f : dragon.actTime(partialTicks);
        if (in.perched) {
            java.util.Arrays.fill(in.ground, 0.0f);
        } else {
            DragonFooting.fill(in.ground, dragon, in.yaw, in.scale);
        }
        poser.update(in);
        return poser;
    }

    @Override
    public void submit(DragonRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        state.pose.detail(state.distanceToCameraSq, state.scale * GREAT);
        this.model = MODELS.get(state.pose, BeastModel.Layer.BODY);
        super.submit(state, poses, collector, camera);
    }

    @Override
    protected RenderType getRenderType(DragonRenderState state, boolean visible, boolean seeThrough, boolean outlined) {
        return !visible || seeThrough ? super.getRenderType(state, visible, seeThrough, outlined)
                : state.dye == null ? MODELS.body(state.pose) : RenderTypes.entityCutoutCull(this.getTextureLocation(state));
    }

    @Override
    public Identifier getTextureLocation(DragonRenderState state) {
        return DragonDye.texture(state.pose.shape.texture(state.pose.detail), state.dye);
    }

    /** Er fällt, wie es seine Bewegung sagt, und kippt nicht zur Seite. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    @Override
    protected AABB getBoundingBoxForCulling(DragonEntity dragon, float partialTicks) {
        return super.getBoundingBoxForCulling(dragon, partialTicks).inflate(9.0 * dragon.size());
    }

    private static RenderType skin(BeastShape shape, boolean shine) {
        return SKINS.computeIfAbsent(shape.skinTexture(shine), shine ? RenderTypes::eyes : RenderTypes::entityCutout);
    }

    /** Die Flughaut zwischen den Fingern. */
    private final class Wings extends RenderLayer<DragonRenderState, BeastModel<DragonRenderState>> {
        Wings() {
            super(DragonRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, DragonRenderState state, float yRot, float xRot) {
            if (state.isInvisible || state.skin == null) {
                return;
            }
            DragonSkin skin = state.skin;
            BeastShape shape = state.pose.shape;
            int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
            RenderType cloth = state.dye == null ? skin(shape, false) : RenderTypes.entityCutout(DragonDye.texture(shape.skinTexture(false), state.dye));
            collector.submitCustomGeometry(poses, cloth, (pose, buffer) -> skin.draw(pose, buffer, light, overlay, -1));
            int alpha = Math.clamp(Math.round(state.pose.glow * 205.0f), 0, 255);
            if (alpha > 3) {
                int color = ARGB.color(alpha, alpha, alpha, alpha);
                collector.order(1).submitCustomGeometry(poses, skin(shape, true), (pose, buffer) -> skin.draw(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, color));
            }
        }
    }

    /** Was an ihm leuchtet: Augen, Rachen, Glut in den Ritzen. */
    private final class Glow extends RenderLayer<DragonRenderState, BeastModel<DragonRenderState>> {
        Glow() {
            super(DragonRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, DragonRenderState state, float yRot, float xRot) {
            if (!state.isInvisible) {
                MODELS.shine(state, poses, collector, OverlayTexture.NO_OVERLAY);
            }
        }
    }
}
