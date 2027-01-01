package io.github.sirschrolli.kingdomsatwar.client.moves;

import io.github.sirschrolli.kingdomsatwar.arms.BattleStaffItem;
import io.github.sirschrolli.kingdomsatwar.arms.BlunderbussItem;
import io.github.sirschrolli.kingdomsatwar.arms.Dragonbone;
import io.github.sirschrolli.kingdomsatwar.arms.DragonboneItem;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonRiders;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerMotion;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Choreography;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Bewegt einen Spieler auf dem Bildschirm (seit 2.0). Die Beine richten sich nach dem Weg, den er wirklich zurücklegt, und nach seiner Richtung; der Oberkörper
 * nach dem, was er in der Hand hält; jeder Klick ist der nächste Hieb einer Folge. Die Bewegungen stehen in assets/kingdomsatwar/held/held.moves (erzeugt von
 * tools/entitygen/held), hier werden sie gemischt.
 */
final class HeroAnimator {
    static RulerMotion MOTION = RulerMotion.at("held/held");
    private static final int CHEST = HeroPose.CHEST;
    private static final int ARMS = HeroPose.ARM_R;
    private static final int ALL = HeroPose.BONES;
    /** So lange (Ticks) bleibt er nach einem Hieb oder Treffer kampfbereit. */
    private static final float ALERT = 70.0f;
    /** Die Waffe, wie Minecraft sie am Unterarm zeigt. */
    private static final Quaternionf REST = new Quaternionf().rotationX(Mth.HALF_PI);

    /** Wo er ist: Dazwischen wird übergeblendet. */
    private enum Ground {
        LAND, CLIMB, WATER, SWIM, CRAWL, GLIDE, RIDE, DRAGON, SIT, FLAT, ROW, HANG,
        /** Er macht auf dem Dorffest mit: im Reigen, im Sack, beim Wettessen. */
        REVEL;

        boolean seated() {
            return this == RIDE || this == DRAGON || this == SIT || this == FLAT || this == ROW;
        }

        /** Beide Arme gehören der Bewegung, die Waffe geht nur mit. */
        boolean busy() {
            return this == CLIMB || this == SWIM || this == CRAWL || this == GLIDE || this == HANG || this == REVEL;
        }
    }

    /** Was er gerade benutzt und in welcher Hand. */
    private enum Use {
        NONE, BOW, CHARGE, AIM, THROW, ROD,
        /** Eine eigene Waffe, gehalten: Der Stab wirbelt, das Blasrohr ist am Mund, die Büchse wird geladen oder liegt an der Schulter. */
        HOLD
    }

    /**
     * Eine Haltung, in die alles Neue fließt: Beim Wechsel nimmt er seinen Schwung mit. Gemerkt wird nur, wie weit die alte Bewegung von der neuen entfernt ist und
     * wie schnell sie war; dieser Rest verklingt wie eine gedämpfte Feder. So gibt es keinen Ruck, egal wann der nächste Hieb kommt.
     */
    private static final class Blend {
        /** So schnell darf ein Rest höchstens weiterlaufen (Bogenmaß je Tick). */
        private static final float FASTEST = 1.2f;
        final float[] now = new float[MOTION.size()];
        private final float[] before = new float[MOTION.size()];
        private final float[] gap = new float[ALL * 3 + MOTION.moved * 3];
        private final float[] drift = new float[ALL * 3 + MOTION.moved * 3];
        private final float[] a = new float[3];
        private final float[] b = new float[3];
        private float step = 1.0f;
        private float stiff;
        private boolean cut;

        /** Ab jetzt kommt etwas anderes; nach so vielen Ticks ist davon nichts mehr zu sehen. */
        void cut(float ticks) {
            this.cut = true;
            this.stiff = 4.6f / ticks;
        }

        void show(float[] next, float dt, boolean fresh) {
            if (fresh) {
                System.arraycopy(next, 0, this.now, 0, this.now.length);
                System.arraycopy(next, 0, this.before, 0, this.before.length);
                this.stiff = 0.0f;
                this.cut = false;
                return;
            }
            int turns = ALL * 4;
            if (this.cut) {
                this.cut = false;
                for (int i = 0; i < ALL; i++) {
                    apart(this.now, next, i * 4, this.a);
                    apart(this.before, next, i * 4, this.b);
                    for (int c = 0; c < 3; c++) {
                        this.gap[i * 3 + c] = this.a[c];
                        this.drift[i * 3 + c] = Mth.clamp((this.a[c] - this.b[c]) / this.step, -FASTEST, FASTEST);
                    }
                }
                for (int i = 0; i < MOTION.moved * 3; i++) {
                    this.gap[ALL * 3 + i] = this.now[turns + i] - next[turns + i];
                    this.drift[ALL * 3 + i] = Mth.clamp((this.now[turns + i] - this.before[turns + i]) / this.step, -3.0f, 3.0f);
                }
            }
            if (dt > 1.0e-4f) {
                System.arraycopy(this.now, 0, this.before, 0, this.before.length);
                this.step = dt;
            }
            System.arraycopy(next, 0, this.now, 0, this.now.length);
            if (this.stiff == 0.0f) {
                return;
            }
            float fade = (float) Math.exp(-this.stiff * dt);
            float most = 0.0f;
            for (int i = 0; i < this.gap.length; i++) {
                float more = (this.drift[i] + this.stiff * this.gap[i]) * dt;
                this.drift[i] = (this.drift[i] - this.stiff * more) * fade;
                this.gap[i] = (this.gap[i] + more) * fade;
                most = Math.max(most, Math.abs(this.gap[i]) + Math.abs(this.drift[i]));
            }
            for (int i = 0; i < ALL; i++) {
                push(this.now, i * 4, this.gap[i * 3], this.gap[i * 3 + 1], this.gap[i * 3 + 2]);
            }
            for (int i = 0; i < MOTION.moved * 3; i++) {
                this.now[turns + i] += this.gap[ALL * 3 + i];
            }
            if (most < 1.0e-4f) {
                this.stiff = 0.0f;
            }
        }

        /** Welche Drehung (Achse mal Winkel) führt von {@code to} zu {@code from}? */
        private static void apart(float[] from, float[] to, int o, float[] out) {
            float bx = -to[o];
            float by = -to[o + 1];
            float bz = -to[o + 2];
            float bw = to[o + 3];
            float ax = from[o];
            float ay = from[o + 1];
            float az = from[o + 2];
            float aw = from[o + 3];
            float x = aw * bx + ax * bw + ay * bz - az * by;
            float y = aw * by - ax * bz + ay * bw + az * bx;
            float z = aw * bz + ax * by - ay * bx + az * bw;
            float w = aw * bw - ax * bx - ay * by - az * bz;
            if (w < 0.0f) {
                x = -x;
                y = -y;
                z = -z;
                w = -w;
            }
            float n = Mth.sqrt(x * x + y * y + z * z);
            float k = n < 1.0e-6f ? 0.0f : 2.0f * (float) Math.atan2(n, w) / n;
            out[0] = x * k;
            out[1] = y * k;
            out[2] = z * k;
        }

        /** Dreht den Knochen um diesen Rest weiter. */
        private static void push(float[] pose, int o, float rx, float ry, float rz) {
            float angle = Mth.sqrt(rx * rx + ry * ry + rz * rz);
            if (angle < 1.0e-5f) {
                return;
            }
            float s = (float) Math.sin(angle * 0.5f) / angle;
            float ax = rx * s;
            float ay = ry * s;
            float az = rz * s;
            float aw = (float) Math.cos(angle * 0.5f);
            float bx = pose[o];
            float by = pose[o + 1];
            float bz = pose[o + 2];
            float bw = pose[o + 3];
            pose[o] = aw * bx + ax * bw + ay * bz - az * by;
            pose[o + 1] = aw * by - ax * bz + ay * bw + az * bx;
            pose[o + 2] = aw * bz + ax * by - ay * bx + az * bw;
            pose[o + 3] = aw * bw - ax * bx - ay * by - az * bz;
        }
    }

    private final int seed;
    private final Blend body = new Blend();
    private final Blend hands = new Blend();
    private final float[] base = new float[MOTION.size()];
    private final float[] act = new float[MOTION.size()];
    private final float[] step = new float[MOTION.size()];
    private final float[] free = new float[MOTION.size()];
    private final float[] spare = new float[MOTION.size()];
    private float time = Float.NaN;
    private Ground ground = Ground.LAND;
    private HeroStyle style = HeroStyle.NONE;
    private Use use = Use.NONE;
    private boolean useOff;
    private float useTicks;
    // Weg und Takt
    private float vx;
    private float vz;
    private float speed;
    private float gait;
    private float loop;
    private float moving;
    private float walking;
    private float running;
    private float ahead = 1.0f;
    private float right;
    private float crouch;
    // in der Luft
    private float airborne;
    private float air;
    private float jumped = 99.0f;
    private double top;
    private float landed = 99.0f;
    private float impact;
    // was er tut
    private RulerMotion.@Nullable Clip clip;
    private float at;
    private float rate = 1.0f;
    private boolean swing;
    private boolean leftHand;
    private int combo;
    private float lastHit = -999.0f;
    private LivingEntity.@Nullable SwingDescription seen;
    private float lastSwing = -999.0f;
    private int quick;
    private String digging = "werkzeug_hackt";
    private float dig;
    private float alert = -999.0f;
    private float guard;
    private float square;
    private float yawShare = 0.3f;
    private float pitchShare = 0.1f;
    private ItemStack held = ItemStack.EMPTY;

    HeroAnimator(LivingEntity entity) {
        this.seed = entity.getUUID().hashCode();
        this.gait = (this.seed & 255) / 256.0f;
        this.loop = this.seed >>> 9 & 63;
    }

    /** Rechnet die Haltung für diesen Augenblick aus ({@code viewed}: Durch seine Augen wird geschaut). */
    HeroPose update(LivingEntity entity, HumanoidRenderState state, float partialTicks, boolean viewed) {
        float now = Float.isNaN(HeroMoves.devClock) ? entity.tickCount + partialTicks : HeroMoves.devClock;
        float dt = now - this.time;
        boolean fresh = Float.isNaN(this.time) || dt > 10.0f || dt < -1.0f;
        if (fresh) {
            dt = 0.0f;
            this.clip = null;
            this.lastHit = this.lastSwing = this.alert = now - 999.0f;
        }
        if (fresh || dt > 1.0e-4f) {
            this.time = now;
            this.advance(entity, state, dt, fresh, partialTicks);
        }
        // im Kampf und beim Zielen steht der Leib zum Ziel, nicht zum Weg
        if (this.square > 0.01f && !entity.isPassenger()) {
            float look = state.bodyRot + state.yRot;
            state.bodyRot = Mth.rotLerp(this.square, state.bodyRot, look);
            state.yRot = Mth.wrapDegrees(look - state.bodyRot);
        }
        HeroPose pose = new HeroPose(MOTION.size());
        pose.style = this.style;
        // (Bogen, Armbrust, Wurf und Angel liegen in der Hand, wie Minecraft sie zeigt)
        pose.aligned = this.style.authored() && (this.use == Use.NONE || this.use == Use.HOLD) && (this.clip == null || this.swing || !this.clip.name.endsWith("_los") || this.shows());
        pose.holding = this.use == Use.HOLD || this.shows();

        pose.yawShare = this.yawShare;
        pose.pitchShare = this.pitchShare;
        pose.prone = this.ground == Ground.SWIM || this.ground == Ground.CRAWL ? state.swimAmount : this.ground == Ground.GLIDE ? 1.0f : 0.0f;
        boolean left = entity.getMainArm() == HumanoidArm.LEFT;
        System.arraycopy(this.body.now, 0, this.act, 0, this.act.length);
        this.flinch(entity, partialTicks);
        if (this.ground == Ground.DRAGON) {
            // im Steigflug beugt er sich vor, statt mit dem Drachen nach hinten zu kippen, und schaut trotzdem dorthin, wohin er schaut
            float climb = DragonRiders.climb(entity, partialTicks, state.bodyRot);
            float lean = Mth.clamp(climb * 0.65f, -12.0f, 28.0f);
            this.nudge(CHEST, lean, 0.0f, 0.0f);
            this.nudge(HeroPose.HEAD, climb - lean, 0.0f, 0.0f);
        }
        if (left) {
            HeroPose.mirror(MOTION, this.act, this.spare);
        }
        pose.take(MOTION, this.act);
        pose.busy = this.ground.busy();
        ItemStack weapon = entity.getMainHandItem();
        boolean whirls = this.use == Use.HOLD && this.holds.endsWith("_wirbel");
        pose.trail = weapon.getItem() instanceof DragonboneItem bone ? Dragonbone.glow(bone.type())
                : this.style == HeroStyle.HEAVEN ? HeroTrailLayer.HEAVEN : this.style == HeroStyle.LIGHT ? HeroTrailLayer.LIGHT : HeroTrailLayer.STEEL;
        if (this.slashing()) {
            pose.ribbon = this.ribbon(left, HeldGrip.reach(weapon, left, this.style), null);
        } else if (whirls) {
            pose.ribbon = this.wheel(clip(this.holds), left, HeldGrip.reach(weapon, left, this.style));
            pose.counter = this.wheel(clip(this.holds), left, -HeldGrip.tail(weapon, left, this.style));
        }
        if (viewed) {
            HeroPose own = new HeroPose(MOTION.size());
            own.style = this.style;
            own.aligned = pose.aligned;
            own.sprint = this.running;
            own.gait = this.gait;
            own.going = this.moving;
            System.arraycopy(this.hands.now, 0, this.act, 0, this.act.length);
            if (left) {
                HeroPose.mirror(MOTION, this.act, this.spare);
            }
            own.take(MOTION, this.act);
            own.limits = OwnView.Limits.of(this.style, this.dig > 0.0f).wide(this.sweep);
            own.tame = this.tame;
            own.holding = pose.holding;
            own.trail = pose.trail;
            if (whirls) {
                own.ribbon = this.wheel(clip(this.holds + "_ich"), left, HeldGrip.reach(weapon, left, this.style));
                own.counter = this.wheel(clip(this.holds + "_ich"), left, -HeldGrip.tail(weapon, left, this.style));
            } else if (pose.ribbon != null) {
                own.ribbon = this.ribbon(left, HeldGrip.reach(weapon, left, this.style), own.limits);
            }
            pose.own = own;
        }
        return pose;
    }

    private float follow(float dt, boolean fresh, float rate) {
        return fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * rate);
    }

    // =====================================================================================
    // Ein Bild weiter
    // =====================================================================================

    private void advance(LivingEntity entity, HumanoidRenderState state, float dt, boolean fresh, float partial) {
        ItemStack main = entity.getMainHandItem();
        this.offhand = !entity.getOffhandItem().isEmpty();
        HeroStyle now = HeroStyle.of(main);
        if (now != this.style || !ItemStack.isSameItem(main, this.held)) {
            if (now != this.style && !fresh) {
                this.body.cut(5.0f);
                this.hands.cut(5.0f);
            }
            if (this.swing) {
                this.clip = null;
            }
            this.style = now;
            this.combo = 0;
        }
        this.where(entity, state, fresh);
        this.travel(entity, state, dt, fresh);
        this.swings(entity, state, main, partial);
        this.using(entity, state, main, fresh);
        this.held = main;
        if (entity.hurtTime > 0) {
            this.alert = this.time;
        }
        boolean alarmed = this.time - this.alert < ALERT && this.ground == Ground.LAND;
        this.guard += ((alarmed ? 1.0f : 0.0f) - this.guard) * this.follow(dt, fresh, 0.30f);
        this.steady(entity, state, dt, fresh);
        boolean struck = this.strike(dt);
        boolean points = this.use == Use.HOLD && !this.holds.endsWith("_laedt") || struck && this.shows();
        float aims = this.use == Use.BOW || this.use == Use.AIM || this.use == Use.THROW || points || struck && this.swing ? 1.0f : 0.0f;
        float ready = this.style.authored() ? this.guard * (1.0f - this.running) : 0.0f;
        boolean stands = this.ground == Ground.LAND || this.ground == Ground.WATER;
        this.square += ((stands ? Math.max(aims, ready) : 0.0f) - this.square) * this.follow(dt, fresh, 0.35f);
        float share = this.follow(dt, fresh, 0.45f);
        boolean flat = this.ground == Ground.SWIM || this.ground == Ground.CRAWL || this.ground == Ground.GLIDE || this.ground == Ground.REVEL;
        this.yawShare += ((flat ? 0.0f : aims > 0.0f ? 1.0f : Mth.lerp(ready, 0.30f, 0.65f)) - this.yawShare) * share;
        this.pitchShare += ((flat ? 0.0f : aims > 0.0f ? this.use == Use.NONE && !points ? 0.75f : 1.0f : Mth.lerp(ready, 0.10f, 0.35f)) - this.pitchShare) * share;
        this.body.show(this.base, dt, fresh);
        this.first(state, dt, fresh);
    }

    private void where(LivingEntity entity, HumanoidRenderState state, boolean fresh) {
        Ground was = this.ground;
        Entity vehicle = entity.getVehicle();
        this.revel = entity instanceof Player player ? Revel.of(player) : Revel.NONE;
        if (!this.revel.is(Revel.Kind.NONE)) {
            this.ground = Ground.REVEL;
        } else if (vehicle != null) {
            this.ground = vehicle instanceof DragonEntity dragon ? dragon.grips() ? Ground.HANG : Ground.DRAGON
                    : vehicle instanceof AbstractBoat boat ? boat.getPaddleState(0) || boat.getPaddleState(1) ? Ground.ROW : Ground.FLAT
                    : vehicle instanceof SeatEntity ? Ground.SIT : vehicle instanceof AbstractMinecart || !(vehicle instanceof LivingEntity) ? Ground.FLAT : Ground.RIDE;
        } else if (state.isFallFlying) {
            this.ground = Ground.GLIDE;
        } else if (entity.isVisuallySwimming()) {
            this.ground = entity.isInWater() ? Ground.SWIM : Ground.CRAWL;
        } else if (entity.onClimbable() && !entity.onGround()) {
            this.ground = Ground.CLIMB;
        } else if (entity.isInWater() && !entity.onGround()) {
            this.ground = Ground.WATER;
        } else {
            this.ground = Ground.LAND;
        }
        if (was != this.ground && !fresh) {
            this.body.cut(5.0f);
        }
    }

    private void travel(LivingEntity entity, HumanoidRenderState state, float dt, boolean fresh) {
        Entity mover = entity.getVehicle() != null ? entity.getVehicle() : entity;
        float follow = this.follow(dt, fresh, 0.55f);
        this.vx += ((float) (HeroMoves.devWay != null ? HeroMoves.devWay.x : mover.getX() - mover.xo) - this.vx) * follow;
        this.vz += ((float) (HeroMoves.devWay != null ? HeroMoves.devWay.z : mover.getZ() - mover.zo) - this.vz) * follow;
        float up = (float) (entity.getY() - entity.yo);
        float yaw = Mth.rotLerp(this.square, state.bodyRot, state.bodyRot + state.yRot) * Mth.DEG_TO_RAD;
        float size = Math.max(0.05f, state.scale);
        this.speed = Mth.sqrt(this.vx * this.vx + this.vz * this.vz) / size;
        float slow = this.follow(dt, fresh, 0.40f);
        this.moving += (Mth.clamp((this.speed - 0.006f) / 0.045f, 0.0f, 1.0f) - this.moving) * slow;
        this.walking += (Mth.clamp((this.speed - 0.085f) / 0.085f, 0.0f, 1.0f) - this.walking) * slow;
        float sprint = entity.isSprinting() ? Mth.clamp((this.speed - 0.17f) / 0.06f, 0.0f, 1.0f) : Mth.clamp((this.speed - 0.262f) / 0.04f, 0.0f, 1.0f);
        this.running += (sprint - this.running) * slow;
        if (this.speed > 0.01f) {
            float ahead = (-this.vx * Mth.sin(yaw) + this.vz * Mth.cos(yaw)) / (this.speed * size);
            float right = (-this.vx * Mth.cos(yaw) - this.vz * Mth.sin(yaw)) / (this.speed * size);
            this.ahead += (ahead - this.ahead) * slow;
            this.right += (right - this.right) * slow;
        }
        float stride = Mth.lerp(this.running, Mth.lerp(this.walking, clip("schlendert").stride, clip("laeuft").stride), clip("rennt").stride);
        stride = Mth.lerp(this.crouch, stride, clip("duckt_geht").stride);
        this.gait = Mth.positiveModulo(this.gait + dt * this.speed / stride, 1.0f);
        this.crouch += ((state.isCrouching && this.ground == Ground.LAND ? 1.0f : 0.0f) - this.crouch) * this.follow(dt, fresh, 0.55f);
        // Sprung, Fall und Landung
        boolean grounded = entity.onGround() || this.ground != Ground.LAND || fresh || Math.abs(up) < 0.02f && stands(entity);
        if (!grounded) {
            if (this.airborne == 0.0f) {
                this.top = entity.getY();
                this.jumped = up > 0.18f ? 0.0f : 99.0f;
            }
            this.airborne += dt;
            this.top = Math.max(this.top, entity.getY());
        } else {
            if (this.airborne > 3.0f && this.ground == Ground.LAND) {
                float fell = (float) (this.top - entity.getY());
                if (fell > 0.75f) {
                    this.landed = 0.0f;
                    this.impact = Mth.clamp(0.35f + (fell - 1.0f) / 3.5f, 0.35f, 1.0f);
                }
            }
            this.airborne = 0.0f;
        }
        this.jumped += dt;
        this.landed += dt;
        boolean floats = this.airborne > (this.jumped < 30.0f ? 0.0f : 3.0f);
        this.air += ((floats ? 1.0f : 0.0f) - this.air) * this.follow(dt, fresh, floats ? 0.75f : 0.60f);
        this.fall += (Mth.clamp((-up - 0.22f) / 0.38f, 0.0f, 1.0f) - this.fall) * this.follow(dt, fresh, 0.35f);
        this.hover += ((this.airborne > 8.0f && Math.abs(up) < 0.02f ? 1.0f : 0.0f) - this.hover) * this.follow(dt, fresh, 0.25f);
        this.loop += dt * switch (this.ground) {
            case SWIM -> 0.55f + this.speed * 4.0f;
            case CRAWL -> this.speed * 26.0f;
            case CLIMB -> Math.abs(up) * 17.0f + this.speed * 8.0f;
            case WATER -> 0.9f + this.speed * 2.0f;
            default -> 1.0f;
        };
    }

    private float fall;
    private float hover;

    /** Was er gerade tut, in Zahlen (für Vorführungen). */
    public String debug() {
        return this.style + " " + this.ground + String.format(java.util.Locale.ROOT, " geht %.2f duckt %.2f Luft %.2f schwebt %.2f wacht %.2f Schlag %s", this.moving, this.crouch, this.air, this.hover, this.guard,
                this.swing);
    }

    /**
     * Steht er auf etwas? Ob ein anderer Spieler am Boden ist, sagt der Server erst, wenn er sich bewegt: Wer schon dastand, als man ihn zum ersten Mal sah, hing sonst mit gebeugten Knien in der Luft
     * (bis Vorschau 22).
     */
    private static boolean stands(LivingEntity entity) {
        net.minecraft.world.phys.AABB box = entity.getBoundingBox();
        return !entity.level().noCollision(entity, new net.minecraft.world.phys.AABB(box.minX, box.minY - 0.07, box.minZ, box.maxX, box.minY, box.maxZ));
    }

    // =====================================================================================
    // Klicks: Hiebe, Griffe, Abbauen
    // =====================================================================================

    private void swings(LivingEntity entity, HumanoidRenderState state, ItemStack main, float partial) {
        LivingEntity.SwingDescription swing = entity.getCurrentSwing();
        if (swing != null && swing != this.seen) {
            float since = this.time - this.lastSwing;
            this.lastSwing = this.time;
            boolean again = since < swing.durationTicks() * 0.5f + 2.6f;
            this.quick = again ? this.quick + 1 : 0;
            this.start(entity, swing, main, partial);
        }
        this.seen = swing;
        // solange er gräbt, folgt ein Schlag dem anderen
        if (this.dig > 0.0f && this.time - this.lastSwing > 6.5f) {
            this.dig = 0.0f;
            this.body.cut(5.0f);
            this.hands.cut(5.0f);
        }
    }

    private void start(LivingEntity entity, LivingEntity.SwingDescription swing, ItemStack main, float partial) {
        if (swing.hand() == InteractionHand.OFF_HAND) {
            ItemStack off = entity.getOffhandItem();
            this.play(throwable(off) ? "wirft" : "greift", 1.0f, false, true);
            return;
        }
        HeroClicks.Kind kind = HeroClicks.kind(entity, partial);
        boolean tool = this.style == HeroStyle.TOOL || this.style == HeroStyle.FIST || this.style == HeroStyle.AXE || this.style == HeroStyle.HAMMER || this.style == HeroStyle.NONE;
        if (kind == HeroClicks.Kind.USE || this.style == HeroStyle.NONE && kind != HeroClicks.Kind.DIG || kind == HeroClicks.Kind.WORK && this.style == HeroStyle.FIST) {
            // greifen, hinstellen, werfen: mit der Rechten – oder mit der Linken, wenn die Rechte eine Waffe führt
            this.play(throwable(this.held) ? "wirft" : "greift", 1.0f, false, this.style.authored());
            return;
        }
        if (kind == HeroClicks.Kind.WORK && tool) {
            this.play("werkzeug_1", 1.1f, true, false);
            return;
        }
        if (kind == HeroClicks.Kind.DIG && (tool || this.quick > 1) || this.quick > (tool ? 1 : 3) && kind != HeroClicks.Kind.HIT) {
            if (this.dig == 0.0f) {
                this.body.cut(3.0f);
                this.hands.cut(3.0f);
                this.loop = 0.0f;
                this.clip = null;
            }
            this.dig = 1.0f;
            this.digging = this.style == HeroStyle.HAMMER ? "werkzeug_hackt" : HeroStyle.digging(main);
            return;
        }
        if (this.dig > 0.0f && kind != HeroClicks.Kind.HIT) {
            return;
        }
        this.dig = 0.0f;
        if (this.style.hits.length == 0) {
            this.play("greift", 1.0f, false, false);
            return;
        }
        this.alert = this.time;
        float delay = entity instanceof Player player ? player.getCurrentItemAttackStrengthDelay() : 14.0f;
        String next;
        if (this.style.leap != null && this.air > 0.3f && this.jumped < 40.0f && this.jumped > 3.0f) {
            next = this.style.leap;
        } else if (this.style.charge != null && entity.isSprinting() && this.running > 0.6f) {
            next = this.style.charge;
        } else {
            this.combo = this.time - this.lastHit < delay + 16.0f ? this.combo + 1 : 0;
            next = this.style.hits[this.combo % this.style.hits.length];
        }
        this.lastHit = this.time;
        // jeder Hieb ist für einen bestimmten Takt gezeichnet; wer schneller oder langsamer schlägt, für den läuft er schneller oder langsamer
        RulerMotion.Clip hit = clip(next);
        this.play(next, Mth.clamp((entry(hit, "takt") ? hit.hides[1].from() : hit.ticks - 2.0f) / Math.max(5.0f, delay), 0.75f, 1.7f), true, false);
    }

    /** Steht an zweiter Stelle dieser Eintrag? */
    private static boolean entry(RulerMotion.Clip clip, String name) {
        return clip.hides.length > 1 && clip.hides[1].bone().equals(name);
    }

    /** Eine kurze Bewegung, die kein Hieb ist: die Parade, der Stoß ins Blasrohr, der Schuss der Donnerbüchse. */
    void gesture(String name) {
        if (this.ground.busy() || Float.isNaN(this.time)) {
            return;
        }
        this.dig = 0.0f;
        this.alert = this.time;
        // (die Lichtsichel ist ein Hieb wie jeder andere, nur eben auf die rechte Taste)
        boolean blow = name.equals("licht_sichel");
        this.play(name, 1.0f, blow, false);
        if (!blow) {
            this.at = 0.0f;
        }
    }

    /** Bewegungen mit beiden Händen und eigener Sicht ({@code …_ich}), die kein gewöhnlicher Hieb sind. */
    private static final java.util.Set<String> SHOWN = java.util.Set.of("rapier_parade", "rohr_los", "buechse_los", "himmel_stoss", "licht_welt");

    /** Läuft gerade so eine Bewegung? */
    private boolean shows() {
        return this.clip != null && !this.swing && SHOWN.contains(this.clip.name);
    }

    /** Beginnt eine Bewegung – bei Hieben so weit vorn, dass die Klinge gut zwei Ticks nach dem Klick beim Gegner ist. */
    private void play(String name, float rate, boolean blow, boolean left) {
        RulerMotion.Clip next = clip(name);
        this.body.cut(blow ? 1.8f : 2.5f);
        this.hands.cut(blow ? 1.8f : 2.5f);
        this.clip = next;
        this.rate = rate;
        this.at = next.stride;
        this.returned = false;
        this.swing = blow;
        this.leftHand = left;
    }

    private static boolean throwable(ItemStack stack) {
        return stack.getItem() instanceof ProjectileItem;
    }

    static RulerMotion.Clip clip(String name) {
        return MOTION.clip(name, "steht");
    }

    // =====================================================================================
    // Stehen, gehen, schwimmen, sitzen
    // =====================================================================================

    /** Legt eine Bewegung ohne Waffe in {@code into}: Was er hält, geht mit dem Unterarm. */
    private void plain(String name, float t, float[] into) {
        clip(name).sample(t, into);
        rest(into, HeroPose.WEAPON_R);
        rest(into, HeroPose.WEAPON_L);
    }

    private static void rest(float[] pose, int bone) {
        int o = bone * 4;
        pose[o] = REST.x;
        pose[o + 1] = REST.y;
        pose[o + 2] = REST.z;
        pose[o + 3] = REST.w;
    }

    private void steady(LivingEntity entity, HumanoidRenderState state, float dt, boolean fresh) {
        switch (this.ground) {
            case LAND -> this.land(entity);
            case CLIMB -> this.plain("klettert", this.loop, this.base);
            case WATER -> this.plain("tritt", this.loop, this.base);
            case SWIM -> this.plain("krault", this.loop, this.base);
            case CRAWL -> this.plain("kriecht", this.loop, this.base);
            case GLIDE -> this.plain("gleitet", this.loop, this.base);
            case HANG -> this.plain("faellt", this.loop, this.base);
            case REVEL -> this.revels(entity, state);
            case RIDE -> {
                this.plain("reitet", this.loop, this.base);
                float fast = Mth.clamp((this.speed - 0.16f) / 0.14f, 0.0f, 1.0f);
                if (fast > 0.01f) {
                    this.plain("galoppiert", this.loop, this.act);
                    MOTION.mix(this.base, this.act, fast);
                }
            }
            case DRAGON -> this.plain("reitet_drachen", this.loop, this.base);
            case SIT -> this.plain("sitzt", this.loop, this.base);
            case FLAT -> this.plain("sitzt_flach", this.loop, this.base);
            case ROW -> {
                float phase = entity.getVehicle() instanceof AbstractBoat boat ? Math.max(boat.getRowingTime(0, state.partialTick), boat.getRowingTime(1, state.partialTick)) : 0.0f;
                this.plain("rudert", phase / Mth.TWO_PI * clip("rudert").ticks, this.base);
            }
        }
        // sitzend oder im Wasser hält er die Waffe wie im Stehen
        if (this.style.authored() && !this.ground.busy() && this.ground != Ground.LAND) {
            clip(this.style.moves + "_steht").sample(this.loop, this.act);
            this.arm(this.act, HeroPose.ARM_R, 1.0f);
        }
        if (this.use != Use.NONE) {
            this.useful(state);
        }
        if (this.dig > 0.0f && !this.ground.busy()) {
            clip(this.digging).sample(this.loop, this.act);
            this.over(this.act, this.legs());
        }
    }

    private Revel revel = Revel.NONE;
    private String figure = "";

    /** Auf dem Dorffest: im Takt der Musik, im Sack (am Boden oder in der Luft) oder über den Teller gebeugt. */
    private void revels(LivingEntity entity, HumanoidRenderState state) {
        double ticks = entity.level().getGameTime() - 1 + state.partialTick - this.revel.since();
        String name;
        float at = this.time;
        switch (this.revel.kind()) {
            case DANCE -> {
                double beat = Choreography.beat(ticks);
                name = Choreography.figure(beat).clip;
                at = (float) Choreography.phase(beat) * clip(name).ticks;
            }
            case BALL -> {
                io.github.sirschrolli.kingdomsatwar.festival.ball.BallDance.Step step = this.revel.step(ticks);
                name = step.clip();
                if (step.phase() >= 0.0) {
                    at = (float) step.phase() * clip(name).ticks;
                }
            }
            case SACK -> name = entity.onGround() ? "sack_steht" : "sack_fliegt";
            default -> name = ticks < 0.0 ? "steht" : "wettisst";
        }
        if (!name.equals(this.figure)) {
            this.body.cut(4.0f);
            this.figure = name;
        }
        this.plain(name, at, this.base);
    }

    /** Nimmt einen Arm samt dem, was er hält, aus {@code from}. */
    private void arm(float[] from, int arm, float k) {
        MOTION.mix(this.base, from, k, arm, arm + 2);
        int weapon = arm == HeroPose.ARM_R ? HeroPose.WEAPON_R : HeroPose.WEAPON_L;
        MOTION.mix(this.base, from, k, weapon, weapon + 1);
    }

    private void land(LivingEntity entity) {
        String own = this.style.moves;
        boolean both = this.style.two && !entity.getOffhandItem().isEmpty();
        // stehen: ruhig oder kampfbereit
        if (own == null) {
            this.plain("steht", this.time, this.base);
            if (this.style == HeroStyle.FIST && this.guard > 0.01f) {
                this.plain("faust_wacht", this.time, this.act);
                MOTION.mix(this.base, this.act, this.guard);
            }
        } else {
            clip(own + "_steht").sample(this.time, this.base);
            if (this.guard > 0.01f) {
                clip(own + "_wacht").sample(this.time, this.act);
                MOTION.mix(this.base, this.act, this.guard);
            }
        }
        System.arraycopy(this.base, 0, this.free, 0, this.free.length);
        if (this.moving > 0.004f) {
            this.stride(own);
            MOTION.mix(this.base, this.step, this.moving);
        }
        // wer etwas trägt, hält es vor sich, statt damit zu schlenkern
        boolean right = this.style == HeroStyle.NONE && !this.held.isEmpty();
        boolean left = !entity.getOffhandItem().isEmpty() && !both;
        if (right || left) {
            this.plain("traegt", this.time, this.act);
            if (right) {
                this.arm(this.act, HeroPose.ARM_R, 0.75f);
            }
            if (left) {
                this.arm(this.act, HeroPose.ARM_L, 0.75f);
            }
        }
        if (both) {
            // in der Linken ist schon etwas: Sie lässt die große Waffe los
            this.plain("steht", this.time, this.act);
            this.arm(this.act, HeroPose.ARM_L, 1.0f);
        }
        if (this.crouch > 0.004f) {
            this.plain("duckt", this.time, this.step);
            if (this.moving > 0.004f) {
                RulerMotion.Clip creep = clip("duckt_geht");
                this.plain("duckt_geht", this.gait * creep.ticks, this.act);
                MOTION.mix(this.step, this.act, this.moving);
            }
            if (own == null) {
                MOTION.mix(this.base, this.step, this.crouch);
            } else {
                MOTION.mix(this.base, this.step, this.crouch, 0, ARMS);
                clip(own + "_wacht").sample(this.time, this.act);
                MOTION.mix(this.base, this.act, this.crouch * 0.85f, ARMS, ALL);
            }
        }
        if (this.air > 0.004f) {
            this.plain("springt", this.jumped < 30.0f ? this.jumped + 1.3f : 9.0f, this.step);
            if (this.fall > 0.01f) {
                this.plain("faellt", this.time, this.act);
                MOTION.mix(this.step, this.act, this.fall);
            }
            if (this.hover > 0.01f) {
                this.plain("schwebt", this.time, this.act);
                MOTION.mix(this.step, this.act, this.hover);
            }
            MOTION.mix(this.base, this.step, this.air, 0, ARMS);
            if (own == null) {
                MOTION.mix(this.base, this.step, this.air, ARMS, ALL);
            } else if (!this.style.two) {
                this.arm(this.step, HeroPose.ARM_L, this.air);
                MOTION.mix(this.base, this.step, this.air * 0.3f, HeroPose.ARM_R, HeroPose.ARM_R + 2);
            }
        }
        RulerMotion.Clip down = clip("landet");
        if (this.landed < down.ticks) {
            this.plain("landet", this.landed, this.act);
            float k = this.impact * (1.0f - this.landed / down.ticks) * (1.0f - 0.6f * this.moving);
            MOTION.mix(this.base, this.act, k, 0, ARMS);
            if (own == null) {
                MOTION.mix(this.base, this.act, k, ARMS, ALL);
            }
        }
    }

    /** Der Schritt: vorwärts, rückwärts und seitwärts im selben Takt gemischt, der Oberkörper nach der Waffe. */
    private void stride(@Nullable String own) {
        float forward = Math.max(0.0f, this.ahead);
        float back = Math.max(0.0f, -this.ahead);
        float side = Math.abs(this.right);
        float sum = Math.max(0.01f, forward + back + side);
        forward /= sum;
        back /= sum;
        side /= sum;
        float done = 0.0f;
        done = this.add("schlendert", forward * (1.0f - this.walking) * (1.0f - this.running), done);
        done = this.add("laeuft", forward * this.walking * (1.0f - this.running), done);
        done = this.add("rennt", forward * this.running, done);
        done = this.add("weicht", back, done);
        this.add(this.right > 0.0f ? "rechts" : "links", side, done);
        rest(this.step, HeroPose.WEAPON_R);
        rest(this.step, HeroPose.WEAPON_L);
        if (own == null) {
            return;
        }
        RulerMotion.Clip jog = clip(own + "_laeuft");
        jog.sample(this.gait * jog.ticks, this.act);
        if (this.running > 0.01f) {
            RulerMotion.Clip run = clip(own + "_rennt");
            run.sample(this.gait * run.ticks, this.spare);
            MOTION.mix(this.act, this.spare, this.running);
        }
        // langsam und kampfbereit hält er sie fast wie im Stehen, sie wippt nur mit
        float calm = (1.0f - this.running) * Math.max(this.guard * 0.88f, 1.0f - this.walking);
        MOTION.mix(this.act, this.free, calm, ARMS, ALL);
        MOTION.mix(this.step, this.act, 1.0f, ARMS, ALL);
        MOTION.mix(this.step, this.free, this.guard * (1.0f - this.running) * 0.8f, CHEST, ARMS);
    }

    private float add(String name, float weight, float done) {
        if (weight <= 0.002f) {
            return done;
        }
        RulerMotion.Clip clip = clip(name);
        clip.sample(this.gait * clip.ticks, this.act);
        if (done == 0.0f) {
            System.arraycopy(this.act, 0, this.step, 0, this.step.length);
        } else {
            MOTION.mix(this.step, this.act, weight / (done + weight));
        }
        return done + weight;
    }

    // =====================================================================================
    // Bogen, Armbrust, Wurf, Angel
    // =====================================================================================

    private void using(LivingEntity entity, HumanoidRenderState state, ItemStack main, boolean fresh) {
        HumanoidArm arm = entity.getMainArm();
        Use now = Use.NONE;
        boolean off = false;
        for (HumanoidArm side : new HumanoidArm[] {arm, arm.getOpposite()}) {
            HumanoidModel.ArmPose pose = state.getArmPose(side);
            Use found = pose == HumanoidModel.ArmPose.BOW_AND_ARROW ? Use.BOW : pose == HumanoidModel.ArmPose.CROSSBOW_CHARGE ? Use.CHARGE
                    : pose == HumanoidModel.ArmPose.CROSSBOW_HOLD ? Use.AIM : pose == HumanoidModel.ArmPose.THROW_TRIDENT ? Use.THROW : Use.NONE;
            if (found != Use.NONE) {
                now = found;
                off = side != arm;
                break;
            }
        }
        if (now == Use.NONE && this.style == HeroStyle.ROD && entity instanceof Player player && player.fishing != null) {
            now = Use.ROD;
        }
        String holds = now == Use.NONE ? this.holds(entity, main) : "";
        if (!holds.isEmpty()) {
            now = Use.HOLD;
        }
        if (this.ground.busy()) {
            now = Use.NONE;
        }
        boolean changed = now != this.use || !holds.equals(this.holds);
        if (changed && (now == Use.HOLD || this.use == Use.HOLD) && !fresh) {
            this.body.cut(4.0f);
            this.hands.cut(4.0f);
            // (erst holt er Luft, dann zielt er: Eine Schleife beginnt nicht irgendwo)
            this.heldSince = this.time;
        }
        this.holds = holds;
        if (now != this.use) {
            if (!fresh) {
                this.body.cut(3.0f);
                ItemStack used = this.useOff ? entity.getOffhandItem() : main;
                if (this.use == Use.BOW && this.useTicks > 3.0f && now == Use.NONE) {
                    this.play("bogen_los", 1.0f, false, this.useOff);
                } else if (this.use == Use.AIM && now == Use.NONE && used.getItem() instanceof CrossbowItem) {
                    this.play("armbrust_los", 1.0f, false, this.useOff);
                } else if (this.use == Use.THROW && now == Use.NONE && this.useTicks > 8.0f) {
                    this.play("wurf_los", 1.0f, false, this.useOff);
                }
            }
            this.use = now;
            this.useOff = off;
        }
        this.useTicks = now == Use.BOW || now == Use.CHARGE || now == Use.THROW || now == Use.HOLD ? state.ticksUsingItem(off ? arm.getOpposite() : arm) : 0.0f;
        if (now == Use.HOLD && !Float.isNaN(HeroMoves.devClock) && entity == net.minecraft.client.Minecraft.getInstance().player) {
            this.useTicks = this.time - this.heldSince;                                 // (Vorführung: der eigene Spieler lebt schneller als der Film)
        }
        if (now != Use.NONE && !this.swing && (now != Use.HOLD || changed && !this.shows())) {
            // (wer neu ansetzt, hört mit dem Nachschwingen auf)
            this.clip = this.clip != null && now != Use.ROD && this.at > 2.0f ? null : this.clip;
        }
        this.charge = state.maxCrossbowChargeDuration;
    }

    private float charge;
    /** Die Bewegung, in der er eine eigene Waffe gerade hält ({@code ""}: keine), und seit wann. */
    private String holds = "";
    private float heldSince;
    private float loading = 44.0f;

    private String holds(LivingEntity entity, ItemStack main) {
        boolean uses = entity.isUsingItem() && entity.getUsedItemHand() == InteractionHand.MAIN_HAND;
        if (this.style == HeroStyle.STAFF) {
            return uses && main.getItem() instanceof BattleStaffItem ? "stab_wirbel" : "";
        }
        if (this.style == HeroStyle.HEAVEN) {
            return uses ? "himmel_wirbel" : "";
        }
        if (this.style == HeroStyle.BLOWPIPE) {
            return uses ? "rohr_zielt" : "";
        }
        if (this.style == HeroStyle.GUN && main.getItem() instanceof BlunderbussItem) {
            if (uses) {
                this.loading = BlunderbussItem.loading(main, entity);
                return "buechse_laedt";
            }
            return BlunderbussItem.loaded(main) && this.running < 0.5f ? "buechse_zielt" : "";
        }
        return "";
    }

    /** Wie weit die gehaltene Bewegung ist: Das Laden geht einmal durch, alles andere ist eine Schleife. */
    private float held() {
        return this.holds.equals("buechse_laedt") ? Mth.clamp(this.useTicks / this.loading, 0.0f, 0.999f) * clip("buechse_laedt").ticks : this.time - this.heldSince;
    }

    private void useful(HumanoidRenderState state) {
        if (this.use == Use.HOLD) {
            clip(this.holds).sample(this.held(), this.act);
            this.grip(state, this.act);
            return;
        }
        switch (this.use) {
            case BOW -> clip("bogen_spannt").sample(Math.min(this.useTicks, 20.0f), this.act);
            case CHARGE -> clip("armbrust_spannt").sample(Mth.clamp(this.useTicks / Math.max(1.0f, this.charge), 0.0f, 1.0f) * 25.0f, this.act);
            case AIM -> clip("armbrust_zielt").sample(this.time, this.act);
            case THROW -> clip("wurf_zielt").sample(this.time, this.act);
            case ROD -> clip("angel_wartet").sample(this.time, this.act);
            default -> {
                return;
            }
        }
        if (this.useOff) {
            HeroPose.mirror(MOTION, this.act, this.spare);
        }
        this.over(this.act, this.legs());
    }

    // =====================================================================================
    // Hiebe
    // =====================================================================================

    /** So sehr gehören Hüfte und Beine weiter dem Gang. */
    private float legs() {
        if (this.ground != Ground.LAND) {
            return 1.0f;
        }
        return Math.max(Mth.clamp(this.moving * 1.4f, 0.0f, 1.0f), Math.max(this.air * 0.75f, this.crouch));
    }

    /** Der laufende Hieb (oder Griff) über der Grundhaltung. */
    private boolean strike(float dt) {
        if (this.clip == null) {
            return false;
        }
        this.at += dt * this.rate;
        if (this.at >= this.clip.ticks || this.ground.busy()) {
            this.clip = null;
            this.body.cut(this.swing ? 5.0f : 3.0f);
            if (!this.returned) {
                this.hands.cut(6.0f);
            }
            return false;
        }
        this.clip.sample(this.at, this.act);
        if (this.swing) {
            this.over(this.act, this.legs());
            return true;
        }
        if (this.leftHand) {
            HeroPose.mirror(MOTION, this.act, this.spare);
        }
        boolean shot = this.clip.name.endsWith("_los") || this.clip.name.startsWith("angel");
        if (this.shows()) {
            this.grip(null, this.act);
        } else if (shot) {
            this.over(this.act, this.legs());
        } else {
            // ein Griff bewegt nur einen Arm und ein wenig den Rumpf
            MOTION.mix(this.base, this.act, 0.7f * (1.0f - this.legs()), CHEST, CHEST + 1);
            int arm = this.leftHand ? HeroPose.ARM_L : HeroPose.ARM_R;
            MOTION.mix(this.base, this.act, 1.0f, arm, arm + 2);
        }
        return true;
    }

    /** Eine eigene Bewegung über der Grundhaltung – hält die Linke schon etwas (Schild, Fackel), bleibt sie dabei. */
    private void grip(@Nullable HumanoidRenderState state, float[] from) {
        if (this.offhand) {
            System.arraycopy(this.base, 0, this.spare, 0, this.spare.length);
        }
        this.over(from, this.legs());
        if (this.offhand) {
            this.arm(this.spare, HeroPose.ARM_L, 1.0f);
        }
    }

    private boolean offhand;
    private final Quaternionf hip = new Quaternionf();
    private final Quaternionf waist = new Quaternionf();
    private final Quaternionf chest = new Quaternionf();

    /**
     * Legt eine Bewegung über die Grundhaltung. Gehören die Beine weiter dem Gang, dreht sich der Oberkörper trotzdem genau so, wie die Bewegung es will – auch
     * den Teil, den sonst die Hüfte dreht.
     */
    private void over(float[] from, float legs) {
        this.hip.set(from[0], from[1], from[2], from[3]);
        this.chest.set(from[CHEST * 4], from[CHEST * 4 + 1], from[CHEST * 4 + 2], from[CHEST * 4 + 3]).premul(this.hip);
        MOTION.mix(this.base, from, 1.0f - legs, 0, CHEST);
        MOTION.mix(this.base, from, 1.0f, CHEST, ALL);
        float around = this.swing && legs > 0.01f ? around(from) * legs : 0.0f;
        if (around != 0.0f) {
            // dreht er sich im Hieb um sich selbst, drehen sich die laufenden Beine mit – sonst säße der Rumpf wie ein Kreisel auf der Hüfte
            this.waist.set(this.base[0], this.base[1], this.base[2], this.base[3]).premul(new Quaternionf().rotationY(around));
            this.base[0] = this.waist.x;
            this.base[1] = this.waist.y;
            this.base[2] = this.waist.z;
            this.base[3] = this.waist.w;
        }
        this.waist.set(this.base[0], this.base[1], this.base[2], this.base[3]).conjugate().mul(this.chest);
        this.base[CHEST * 4] = this.waist.x;
        this.base[CHEST * 4 + 1] = this.waist.y;
        this.base[CHEST * 4 + 2] = this.waist.z;
        this.base[CHEST * 4 + 3] = this.waist.w;
    }

    // =====================================================================================
    // Die Hände aus der eigenen Sicht
    // =====================================================================================

    private void first(HumanoidRenderState state, float dt, boolean fresh) {
        HeroStyle now = this.style;
        if (now.own == null) {
            return;
        }
        // Zielen, Laden, Wirbeln, Parade und Schuss sind für die eigene Sicht eigens gezeichnet
        String drawn = this.shows() ? this.clip.name + "_ich" : this.use == Use.HOLD && (this.clip == null || !this.swing) ? this.holds + "_ich" : "";
        this.tame += ((drawn.isEmpty() ? 1.0f : 0.0f) - this.tame) * this.follow(dt, fresh, 0.6f);
        if (!drawn.isEmpty()) {
            clip(drawn).sample(this.shows() ? this.at : this.held(), this.act);
            this.hands.show(this.act, dt, fresh);
            return;
        }
        boolean busy = this.clip != null && (this.swing || now == HeroStyle.FIST && !this.leftHand);
        if (busy && this.swing && this.at > last(this.clip) + 2.4f) {
            // (aus der eigenen Sicht wäre die Waffe beim Ausschwingen lange aus dem Bild: Sie kommt gleich zurück)
            if (!this.returned) {
                this.returned = true;
                this.hands.cut(5.0f);
            }
            busy = false;
        }
        this.sweep += ((busy && this.swing && now != HeroStyle.TOOL ? 1.0f : 0.0f) - this.sweep) * this.follow(dt, fresh, 0.75f);
        if (busy) {
            this.clip.sample(this.at, this.act);
            still(this.act);
        } else if (this.dig > 0.0f) {
            clip(this.digging).sample(this.loop, this.act);
        } else {
            clip(now.own).sample(this.time, this.act);
        }
        this.hands.show(this.act, dt, fresh);
    }

    /** Dreht er sich im Hieb um sich selbst, bleibt sein eigener Blick doch vorn: Die Drehung des ganzen Leibs fällt für die eigene Sicht weg. */
    private static void still(float[] pose) {
        float around = around(pose);
        if (around == 0.0f) {
            return;
        }
        Quaternionf turn = new Quaternionf().rotationY(-around);
        Quaternionf hips = new Quaternionf(pose[0], pose[1], pose[2], pose[3]).premul(turn);
        pose[0] = hips.x;
        pose[1] = hips.y;
        pose[2] = hips.z;
        pose[3] = hips.w;
        int at = MOTION.bones[0].moved();
        if (at >= 0) {
            int o = ALL * 4 + at * 3;
            Vector3f off = turn.transform(new Vector3f(pose[o], pose[o + 1], pose[o + 2]));
            pose[o] = off.x;
            pose[o + 1] = off.y;
            pose[o + 2] = off.z;
        }
    }

    /** Wie weit sich der ganze Leib in dieser Haltung um sich selbst gedreht hat (Bogenmaß; 0, solange er nur ausholt). */
    private static float around(float[] pose) {
        float around = Mth.wrapDegrees(2.0f * (float) Math.atan2(pose[1], pose[3]) * Mth.RAD_TO_DEG);
        float k = Mth.clamp((Math.abs(around) - 38.0f) / 24.0f, 0.0f, 1.0f);
        return around * k * k * (3.0f - 2.0f * k) * Mth.DEG_TO_RAD;
    }

    private boolean returned;
    private float tame = 1.0f;
    /** Wie weit die Klinge aus der eigenen Sicht gerade ausholen darf (1: mitten im Hieb). */
    private float sweep;

    /** Wann die Klinge zum letzten Mal beim Gegner ist. */
    private static float last(RulerMotion.Clip clip) {
        for (RulerMotion.Hide hide : clip.hides) {
            if (hide.bone().equals("hit")) {
                return hide.to();
            }
        }
        return clip.stride + 2.0f;
    }

    // =====================================================================================
    // Treffer, Arme von Minecraft
    // =====================================================================================

    private final Quaternionf turn = new Quaternionf();
    private final Quaternionf extra = new Quaternionf();

    /** Jeder Treffer geht durch den Oberkörper. */
    private void flinch(LivingEntity entity, float partialTicks) {
        if (entity.hurtTime <= 0 || entity.hurtDuration <= 0) {
            return;
        }
        float a = Mth.clamp((entity.hurtTime - partialTicks) / entity.hurtDuration, 0.0f, 1.0f);
        a *= a;
        float side = (this.seed + entity.tickCount / 11 & 1) == 0 ? 1.0f : -1.0f;
        this.nudge(CHEST, -12.0f * a, 8.0f * a * side, 0.0f);
        this.nudge(HeroPose.HEAD, 9.0f * a, 0.0f, 5.0f * a * side);
    }

    private void nudge(int bone, float x, float y, float z) {
        int o = bone * 4;
        this.turn.set(this.act[o], this.act[o + 1], this.act[o + 2], this.act[o + 3])
                .mul(this.extra.rotationZYX(z * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, x * Mth.DEG_TO_RAD));
        this.act[o] = this.turn.x;
        this.act[o + 1] = this.turn.y;
        this.act[o + 2] = this.turn.z;
        this.act[o + 3] = this.turn.w;
    }

    /** Schild, Fernrohr, Horn, Essen, Speisen: Diese Arme hält Minecraft (oder die Küche) schon richtig. */
    static boolean kept(HumanoidRenderState state, HumanoidArm arm) {
        HumanoidModel.ArmPose pose = state.getArmPose(arm);
        if (pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM || pose == HumanoidModel.ArmPose.BOW_AND_ARROW
                || pose == HumanoidModel.ArmPose.CROSSBOW_CHARGE || pose == HumanoidModel.ArmPose.CROSSBOW_HOLD || pose == HumanoidModel.ArmPose.THROW_TRIDENT) {
            return false;
        }
        return pose != HumanoidModel.ArmPose.SPEAR || state.ticksUsingItem(arm) > 0.0f;
    }

    /** Läuft gerade ein Hieb? Dann zieht die Klinge eine Spur. */
    boolean slashing() {
        return this.clip != null && this.swing && this.style.authored() && this.style != HeroStyle.TOOL;
    }

    private static final Quaternionf[] TURN = new Quaternionf[ALL];
    private static final Vector3f[] PLACE = new Vector3f[ALL];

    static {
        for (int i = 0; i < ALL; i++) {
            TURN[i] = new Quaternionf();
            PLACE[i] = new Vector3f();
        }
    }

    /** Das Rad, das der wirbelnde Stab in die Luft zeichnet: ein halber Kreis hinter jedem Ende ({@code reach} vor der Hand, negativ: das untere Ende). */
    private List<float[]> wheel(RulerMotion.Clip clip, boolean left, float reach) {
        List<float[]> out = new ArrayList<>();
        int bone = left ? HeroPose.WEAPON_L : HeroPose.WEAPON_R;
        Vector3f up = new Vector3f();
        int most = 16;
        for (int i = 0; i < most; i++) {
            clip.sample(Mth.positiveModulo(this.held() - i * 0.2f, clip.ticks), this.act);
            if (left) {
                HeroPose.mirror(MOTION, this.act, this.spare);
            }
            HeroPose.place(MOTION, this.act, TURN, PLACE);
            TURN[bone].transform(up.set(0.0f, -1.0f, 0.0f));
            Vector3f palm = PLACE[bone];
            out.add(new float[] {palm.x + up.x * reach * 0.55f, palm.y + up.y * reach * 0.55f, palm.z + up.z * reach * 0.55f,
                    palm.x + up.x * reach, palm.y + up.y * reach, palm.z + up.z * reach, 0.34f * (1.0f - i / (float) most)});
        }
        return out;
    }

    /** Die Spur der Klinge: Heft und Spitze jetzt und in den Augenblicken davor; hell ist nur, was sich schnell bewegt ({@code own}: aus der eigenen Sicht). */
    private List<float[]> ribbon(boolean left, float reach, OwnView.@Nullable Limits own) {
        List<float[]> out = new ArrayList<>();
        int bone = left ? HeroPose.WEAPON_L : HeroPose.WEAPON_R;
        Vector3f up = new Vector3f();
        Vector3f tip = new Vector3f();
        Vector3f last = new Vector3f();
        float gap = 0.22f;
        int most = 15;
        for (int i = 0; i < most; i++) {
            float at = this.at - i * gap * this.rate;
            if (at < this.clip.stride) {
                break;
            }
            this.clip.sample(at, this.act);
            if (own != null) {
                still(this.act);
            }
            if (left) {
                HeroPose.mirror(MOTION, this.act, this.spare);
            }
            HeroPose.place(MOTION, this.act, TURN, PLACE);
            if (own != null) {
                PLACE[bone].sub(OwnView.lean(PLACE[CHEST], TURN[CHEST]));
                OwnView.tame(own, left ? -OwnView.EYE_X : OwnView.EYE_X, reach, PLACE[bone], TURN[bone], null);
            }
            TURN[bone].transform(up.set(0.0f, -1.0f, 0.0f));
            Vector3f palm = PLACE[bone];
            tip.set(up).mul(reach * 0.97f).add(palm);
            float fast = i == 0 ? 0.0f : Mth.clamp((tip.distance(last) / gap - 4.0f) / 9.0f, 0.0f, 1.0f);
            last.set(tip);
            out.add(new float[] {palm.x + up.x * reach * 0.38f, palm.y + up.y * reach * 0.38f, palm.z + up.z * reach * 0.38f, tip.x, tip.y, tip.z,
                    0.62f * fast * (1.0f - i / (float) most)});
        }
        if (out.size() > 1) {
            out.getFirst()[6] = out.get(1)[6];
        }
        return out;
    }
}
