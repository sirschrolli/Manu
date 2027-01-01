package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeldItems;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierMoves;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet die eigenen Soldaten (seit 2.0 räumlich wie die Truppen der Reiche, aus demselben Kleiderschrank): Blau mit goldener Krone, jeder mit eigenem Gesicht und Helm, seinen Rang sieht man
 * an Schärpe, Armbinde, Schulterstücken, Orden und Lorbeerkranz. Die Waffe seiner Art gehört zum Modell; gibt man ihm eine andere, hält er genau diese.
 */
public class OwnTroopRenderer extends MobRenderer<SoldierEntity, TroopRenderState, TroopModel> {
    /** So lange (Ticks) braucht er zum Spannen der Armbrust, und so lange die Bewegung dafür. */
    private static final float CROSSBOW_TICKS = 25.0f;

    private final TroopModel folk;
    private final TroopModel own;
    private final Map<SoldierEntity, Track> tracks = new WeakHashMap<>();

    /** Was er zuletzt tat: Daraus ergibt sich, welche Bewegung gerade läuft. */
    private static final class Track {
        private RulerAnimator animator;
        private String clip = "";
        private float since;
        private int count;
        private boolean drawing;
        private boolean charging;
        private boolean charged;
        private boolean swinging;
        private float shot = -100.0f;
        private float swung = -100.0f;

        Track(RulerMotion motion) {
            this.animator = new RulerAnimator(motion);
        }
    }

    public OwnTroopRenderer(EntityRendererProvider.Context context) {
        super(context, TroopRenderer.gear(context), 0.5f);
        this.folk = TroopRenderer.folk(context);
        this.own = new TroopModel(context.bakeLayer(ModModelLayers.TROOP_OWN), TroopModel.Part.OWN);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, TroopRenderState state, float yRot, float xRot) {
                if (state.isInvisible) {
                    return;
                }
                int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
                if (state.folk != null) {
                    collector.order(0).submitModel(OwnTroopRenderer.this.folk, state, poseStack, RenderTypes.entityCutout(state.folk), light, overlay, -1, null, state.outlineColor);
                }
                if (state.badges != null) {
                    collector.order(0).submitModel(OwnTroopRenderer.this.own, state, poseStack, RenderTypes.entityCutout(state.badges), light, overlay, -1, null, state.outlineColor);
                }
                if (!state.held.isEmpty() && state.animator != null) {
                    poseStack.pushPose();
                    state.animator.enter("weapon_r", poseStack);
                    HeldItems.hold(state.held, state.heldStack, HumanoidArm.RIGHT, poseStack, collector, light, state.outlineColor);
                    poseStack.popPose();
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

    /** Welche Waffe des Kleiderschranks er hält: {@code null} die seiner Art, leer keine (dann liegt der Gegenstand selbst in seiner Hand). */
    private static @Nullable String weapon(SoldierEntity soldier, String kind) {
        ItemStack held = soldier.getMainHandItem();
        if (held.getItem() instanceof CrossbowItem) {
            return held.is(Items.CROSSBOW) ? "wp_crossbow" : "wp_arbalest";
        }
        if (held.getItem() instanceof BowItem) {
            return held.is(Items.BOW) ? "wp_bow" : "wp_longbow";
        }
        return !held.isEmpty() && SoldierMoves.standard(soldier) ? null : "";
    }

    @Override
    public void extractRenderState(SoldierEntity soldier, TroopRenderState state, float partialTicks) {
        super.extractRenderState(soldier, state, partialTicks);
        SoldierType type = soldier.getSoldierType();
        String kind = SoldierMoves.kind(soldier);
        String weapon = weapon(soldier, kind);
        TroopLook look = TroopLook.soldier(type, soldier.getUUID().hashCode() + soldier.getVariant() * 31, soldier.getRank(), kind, weapon, SoldierMoves.shielded(soldier), soldier.isFeminine());
        RulerMotion motion = RulerMotion.of("troop_" + kind);
        state.look = look;
        state.motion = motion;
        state.gear = TroopTextures.army();
        state.folk = TroopTextures.folk(look.people());
        state.badges = TroopTextures.own();
        state.near = state.distanceToCameraSq < TroopRenderer.CLOSE * TroopRenderer.CLOSE;
        state.loaded = CrossbowItem.isCharged(soldier.getMainHandItem());
        state.pavise = false;
        state.held.clear();
        state.heldStack = ItemStack.EMPTY;
        if (weapon != null && weapon.isEmpty() && !soldier.getMainHandItem().isEmpty()) {
            state.heldStack = soldier.getMainHandItem();
            this.itemModelResolver.updateForLiving(state.held, state.heldStack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, soldier);
        }
        float time = soldier.tickCount + partialTicks;
        Track track = this.tracks.get(soldier);
        if (track == null) {
            track = new Track(motion);
            this.tracks.put(soldier, track);
        } else if (track.animator.motion() != motion) {
            track.animator = new RulerAnimator(motion);
            track.clip = "";
        }
        boolean asleep = state.hasPose(Pose.SLEEPING);
        boolean loops = this.move(soldier, state, track, motion, time, partialTicks, asleep);
        RulerAnimator.Input in = state.input;
        Vec3 at = soldier.getPosition(partialTicks);
        in.time = time;
        state.sitting = soldier.isPassenger();
        in.x = at.x;
        in.y = at.y + (state.sitting ? TroopRenderer.SADDLE : 0.0);
        in.z = at.z;
        Entity mover = state.sitting ? soldier.getVehicle() : soldier;
        in.dx = mover == null || asleep ? 0.0 : mover.getX() - mover.xo;
        in.dz = mover == null || asleep ? 0.0 : mover.getZ() - mover.zo;
        in.bodyYaw = state.bodyRot;
        in.headYaw = asleep ? 0.0f : state.yRot;
        in.headPitch = asleep ? 0.0f : state.xRot;
        in.scale = state.scale;
        in.broken = soldier.isAggressive() || soldier.hurtTime > 0;
        in.eases = true;
        in.gait = soldier.flees() ? "flieht" : null;
        in.move = state.move;
        in.moveStart = soldier.deathTime > 0 ? -1 : track.count;
        in.moveTime = state.moveTime;
        in.hurt = soldier.hurtDuration <= 0 ? 0.0f : Mth.clamp((soldier.hurtTime - partialTicks) / soldier.hurtDuration, 0.0f, 1.0f);
        in.looks = soldier.deathTime <= 0 && !asleep && !loops;
        in.chains = look.chains();
        in.simple = asleep || state.distanceToCameraSq > TroopRenderer.WINDY * TroopRenderer.WINDY;
        state.animator = track.animator;
        state.pose = track.animator.update(in);
        int trails = in.simple ? 0 : track.animator.trailCount();
        while (state.trails.size() < trails) {
            state.trails.add(new ArrayList<>());
        }
        for (int i = 0; i < state.trails.size(); i++) {
            List<float[]> points = state.trails.get(i);
            points.clear();
            if (i < trails && soldier.deathTime == 0 && state.move >= 0) {
                track.animator.trail(i, in, points);
            }
        }
        state.trail = 0xFFF4D8;
    }

    /** Sucht die Bewegung, die zu dem passt, was er gerade tut. Gibt zurück, ob der Kopf dabei geradeaus schaut. */
    private boolean move(SoldierEntity soldier, TroopRenderState state, Track track, RulerMotion motion, float time, float partialTicks, boolean asleep) {
        state.move = -1;
        state.moveTime = 0.0f;
        if (soldier.deathTime > 0) {
            state.hasRedOverlay = false;
            RulerMotion.Clip fall = motion.clip((soldier.getId() & 1) == 0 ? "faellt" : "faellt2", "faellt");
            state.move = motion.number(fall.name);
            state.moveTime = state.deathTime * fall.ticks / SoldierEntity.FALL_TICKS;
            return true;
        }
        ItemStack using = soldier.isUsingItem() ? soldier.getUseItem() : ItemStack.EMPTY;
        float used = soldier.getTicksUsingItem() + partialTicks;
        // losgelassen: Der Pfeil ist fort
        boolean drawing = using.getItem() instanceof BowItem;
        if (track.drawing && !drawing) {
            track.shot = time;
        }
        track.drawing = drawing;
        if (track.charged && !state.loaded) {
            track.shot = time;
        }
        track.charged = state.loaded;
        // zugeschlagen, ohne dass der Server die Bewegung ansagte (der Pionier am Gerüst, der Feldscher am Verband)
        boolean swinging = soldier.isSwinging();
        if (swinging && !track.swinging) {
            track.swung = time;
        }
        track.swinging = swinging;

        String clip = null;
        float at = 0.0f;
        int act = soldier.actNumber();
        RulerMotion.Clip told = act < 0 ? null : motion.clip(act);
        if (told != null && soldier.actTime(partialTicks) < told.ticks) {
            clip = told.name + "#" + soldier.actSequence();
            at = soldier.actTime(partialTicks);
        } else if (drawing && motion.clip("spannt") != null) {
            clip = "spannt";
            at = Math.min(used, 19.4f);
        } else if (using.getItem() instanceof CrossbowItem && motion.clip("laedt") != null) {
            clip = "laedt";
            at = Math.min(used / CROSSBOW_TICKS, 0.99f) * motion.clip("laedt").ticks;
        } else if (time - track.shot < 12.0f && motion.clip("schiesst") != null && time - track.shot < motion.clip("schiesst").ticks) {
            clip = "schiesst";
            at = time - track.shot;
        } else if (!using.isEmpty() && SoldierMoves.shielded(soldier) && using == soldier.getOffhandItem() && motion.clip("schildwall") != null) {
            clip = "schildwall";
            at = used;
        } else if (!asleep && soldier.cheerProgress(partialTicks) > 0.0f) {
            clip = "jubelt";
            at = soldier.cheerProgress(partialTicks) * motion.clip("jubelt").ticks;
        } else if (!asleep && soldier.saluteProgress(partialTicks) > 0.0f && motion.clip("gruesst") != null) {
            clip = "gruesst";
            at = soldier.saluteProgress(partialTicks) * motion.clip("gruesst").ticks;
        } else if (time - track.swung < 30.0f) {
            String name = motion.clip("verbindet") != null ? "verbindet" : motion.clip("oberhau") != null ? "oberhau" : motion.clip("stoss") != null ? "stoss" : "";
            float skip = name.equals("verbindet") ? 0.0f : 6.0f;
            if (!name.isEmpty() && time - track.swung + skip < motion.clip(name).ticks) {
                clip = name;
                at = time - track.swung + skip;
            }
        }
        if (clip == null) {
            track.clip = "";
            return false;
        }
        if (!clip.equals(track.clip) || at < track.since - 1.0f) {
            track.clip = clip;
            track.count++;
        }
        track.since = at;
        int mark = clip.indexOf('#');
        state.move = motion.number(mark < 0 ? clip : clip.substring(0, mark));
        state.moveTime = at;
        return false;
    }

    @Override
    public void submit(TroopRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.gear == null || state.folk == null || state.badges == null) {
            return;                                                                         // seine Farben werden gerade erst gemischt
        }
        poseStack.pushPose();
        if (state.sitting) {
            poseStack.translate(0.0f, TroopRenderer.SADDLE, 0.0f);
        }
        super.submit(state, poseStack, collector, camera);
        if (!state.isInvisible) {
            RulerRenderer.trails(state.trails, state.trail, poseStack, collector);
        }
        poseStack.popPose();
    }

    /** Er kippt im Tod nicht zur Seite: Er fällt, wie es seine Bewegung sagt. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    /** Lanze und Spieß ragen weit über ihn hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(SoldierEntity soldier, float partialTicks) {
        return super.getBoundingBoxForCulling(soldier, partialTicks).inflate(1.6, 1.2, 1.6);
    }
}
