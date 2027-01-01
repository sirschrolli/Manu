package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeldItems;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.Fencer;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelLayerLocation;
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
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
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
 * Zeichnet, wer aus dem Kleiderschrank der Truppen angezogen ist (seit 2.0): die eigenen Soldaten ({@link OwnTroopRenderer}), Räuber und Piraten ({@link RogueRenderer}), die Leute im
 * Alltag ({@link CivilRenderer}). Dazu gehört je ein drittes, kleines Modell mit dem, was nur sie tragen. Die Waffe ihrer Art gehört zum Modell; halten sie eine andere, liegt genau diese
 * in der Faust. Wer ficht ({@link Fencer}), zeigt die Hiebe, die der Server ansagt.
 */
abstract class WardrobeRenderer<T extends Mob> extends MobRenderer<T, TroopRenderState, TroopModel> {
    /** So lange (Ticks) braucht er zum Spannen der Armbrust, und so lange die Bewegung dafür. */
    private static final float CROSSBOW_TICKS = 25.0f;
    /** So lange (Ticks) fällt einer und bleibt liegen. */
    private static final float FALL_TICKS = SoldierEntity.FALL_TICKS;
    /** Wer schläft, tut das, wie alle es tun: ohne Waffe, Schild und Helm (siehe {@link TroopLook}). */
    static final String ASLEEP = "alltag";

    final TroopModel folk;
    private final TroopModel extra;
    private final Map<T, Track> tracks = new WeakHashMap<>();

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

    WardrobeRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, TroopModel.Part part) {
        super(context, TroopRenderer.gear(context), 0.5f);
        this.folk = TroopRenderer.folk(context);
        this.extra = new TroopModel(context.bakeLayer(layer), part);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, TroopRenderState state, float yRot, float xRot) {
                if (state.isInvisible) {
                    return;
                }
                int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
                if (state.folk != null) {
                    collector.order(0).submitModel(WardrobeRenderer.this.folk, state, poseStack, RenderTypes.entityCutout(state.folk), light, overlay, -1, null, state.outlineColor);
                }
                if (state.badges != null) {
                    collector.order(0).submitModel(WardrobeRenderer.this.extra, state, poseStack, RenderTypes.entityCutout(state.badges), light, overlay, -1, null, state.outlineColor);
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

    /** Name seiner Bewegungen ({@code ruler/troop_<name>.moves}). */
    String motions(T mob) {
        return ((Fencer) mob).fencing();
    }

    /** Ein Handgriff, der zu sehen ist, sobald er die Hand schwingt, und wie viel vom Ausholen dabei schon vorbei ist (Ticks). */
    record Stroke(String clip, float skip) {}

    /** Wie er zuschlägt, wenn der Server nur sagt, dass er die Hand schwingt ({@code null}: gar nicht). */
    @Nullable Stroke stroke(T mob, RulerMotion motion) {
        for (String name : new String[] {"verbindet", "oberhau", "stoss", "hieb"}) {
            if (motion.clip(name) != null) {
                return new Stroke(name, name.equals("verbindet") ? 0.0f : 6.0f);
            }
        }
        return null;
    }

    /** Folgt sein Kopf seinem Blick? */
    boolean glances(T mob, @Nullable String stance) {
        return stance == null;
    }

    /** Welche Waffe des Kleiderschranks er hält: {@code null} die seiner Art, leer keine (dann liegt der Gegenstand selbst in seiner Hand). */
    abstract @Nullable String weapon(T mob);

    /** Was er trägt; dazu legt er die drei Texturen in den Zustand ({@code gear}, {@code folk}, {@code badges}). */
    abstract TroopLook dress(T mob, TroopRenderState state, String kind, @Nullable String weapon);

    /** Statt des gewöhnlichen Gangs und statt des Stehens diese Bewegung ({@code null}: wie immer). */
    @Nullable String gait(T mob) {
        return null;
    }

    @Nullable String stance(T mob) {
        return null;
    }

    /** So viel höher sitzt er als seine Füße (im Sattel, auf einer Bank). */
    float seat(T mob) {
        return TroopRenderer.SADDLE;
    }

    /** Hält er seinen Schild vor sich? */
    boolean shielded(T mob) {
        return false;
    }

    /** Steht er im Bild woanders als in der Welt, oder gibt ihm eine Musik den Takt vor? Dann kommt das hier dazu, bevor seine Haltung ausgerechnet wird. */
    void adjust(T mob, TroopRenderState state, float partialTicks) {}

    /** Eine Geste, die er gerade macht ({@code null}: keine); {@code at[0]}: wie weit sie ist (0 bis 1). */
    @Nullable String gesture(T mob, float partialTicks, float[] at) {
        return null;
    }

    @Override
    public void extractRenderState(T soldier, TroopRenderState state, float partialTicks) {
        super.extractRenderState(soldier, state, partialTicks);
        this.adjust(soldier, state, partialTicks);
        boolean asleep = state.hasPose(Pose.SLEEPING);
        String kind = asleep ? ASLEEP : this.motions(soldier);
        String weapon = asleep ? "" : this.weapon(soldier);
        TroopLook look = this.dress(soldier, state, kind, weapon);
        RulerMotion motion = RulerMotion.of("troop_" + kind);
        state.look = look;
        state.motion = motion;
        state.near = state.distanceToCameraSq < TroopRenderer.CLOSE * TroopRenderer.CLOSE;
        state.blink(soldier, partialTicks);
        state.loaded = CrossbowItem.isCharged(soldier.getMainHandItem());
        state.pavise = false;
        state.held.clear();
        state.heldStack = ItemStack.EMPTY;
        if (!asleep && weapon != null && weapon.isEmpty() && !soldier.getMainHandItem().isEmpty()) {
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
        boolean loops = this.move(soldier, state, track, motion, time, partialTicks, asleep);
        RulerAnimator.Input in = state.input;
        Vec3 at = new Vec3(state.x, state.y, state.z);
        in.time = time;
        state.sitting = soldier.isPassenger();
        in.x = at.x;
        in.y = at.y + (state.sitting ? this.seat(soldier) : 0.0);
        state.seat = this.seat(soldier);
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
        in.gait = this.gait(soldier);
        in.stance = !asleep ? this.stance(soldier) : (soldier.getId() & 1) == 0 ? "schlaeft" : "schlaeft2";
        in.move = state.move;
        in.moveStart = soldier.deathTime > 0 ? -1 : track.count;
        in.moveTime = state.moveTime;
        in.hurt = soldier.hurtDuration <= 0 ? 0.0f : Mth.clamp((soldier.hurtTime - partialTicks) / soldier.hurtDuration, 0.0f, 1.0f);
        in.looks = soldier.deathTime <= 0 && !asleep && !loops && this.glances(soldier, in.stance);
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
    private boolean move(T soldier, TroopRenderState state, Track track, RulerMotion motion, float time, float partialTicks, boolean asleep) {
        state.move = -1;
        state.moveTime = 0.0f;
        if (soldier.deathTime > 0) {
            state.hasRedOverlay = false;
            RulerMotion.Clip fall = motion.clip((soldier.getId() & 1) == 0 ? "faellt" : "faellt2", "faellt");
            state.move = motion.number(fall.name);
            state.moveTime = state.deathTime * fall.ticks / FALL_TICKS;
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
        float[] share = new float[1];
        String gesture;
        Fencer fencer = soldier instanceof Fencer f ? f : null;
        int act = fencer == null ? -1 : fencer.actNumber();
        RulerMotion.Clip told = act < 0 ? null : motion.clip(act);
        if (told != null && fencer.actTime(partialTicks) < told.ticks) {
            clip = told.name + "#" + fencer.actSequence();
            at = fencer.actTime(partialTicks);
        } else if (drawing && motion.clip("spannt") != null) {
            clip = "spannt";
            at = Math.min(used, 19.4f);
        } else if (using.getItem() instanceof CrossbowItem && motion.clip("laedt") != null) {
            clip = "laedt";
            at = Math.min(used / CROSSBOW_TICKS, 0.99f) * motion.clip("laedt").ticks;
        } else if (time - track.shot < 12.0f && motion.clip("schiesst") != null && time - track.shot < motion.clip("schiesst").ticks) {
            clip = "schiesst";
            at = time - track.shot;
        } else if (!using.isEmpty() && this.shielded(soldier) && using == soldier.getOffhandItem() && motion.clip("schildwall") != null) {
            clip = "schildwall";
            at = used;
        } else if (!asleep && (gesture = this.gesture(soldier, partialTicks, share)) != null && motion.clip(gesture) != null) {
            clip = gesture;
            at = share[0] * motion.clip(gesture).ticks;
        } else if (time - track.swung < 60.0f) {
            Stroke stroke = this.stroke(soldier, motion);
            if (stroke != null && motion.clip(stroke.clip()) != null && time - track.swung + stroke.skip() < motion.clip(stroke.clip()).ticks) {
                clip = stroke.clip();
                at = time - track.swung + stroke.skip();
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
            poseStack.translate(0.0f, state.seat, 0.0f);
        }
        super.submit(state, poseStack, collector, camera);
        if (!state.isInvisible) {
            RulerRenderer.trails(state.trails, state.trail, poseStack, collector);
        }
        poseStack.popPose();
    }

    /** Liegt der, der gerade gezeichnet wird, im Bett? */
    private boolean lying;

    @Override
    protected void setupRotations(TroopRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
        this.lying = state.hasPose(Pose.SLEEPING);
        super.setupRotations(state, poseStack, bodyRot, entityScale);
    }

    /** Er kippt im Tod nicht zur Seite: Er fällt, wie es seine Bewegung sagt. Nur wer schläft, liegt. */
    @Override
    protected float getFlipDegrees() {
        return this.lying ? 90.0f : 0.0f;
    }

    /** Lanze und Spieß ragen weit über ihn hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(T soldier, float partialTicks) {
        return super.getBoundingBoxForCulling(soldier, partialTicks).inflate(1.6, 1.2, 1.6);
    }
}
