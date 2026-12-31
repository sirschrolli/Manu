package io.github.sirschrolli.kingdomsatwar.entity.crawl;

import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Klettermaschine der Spinnen (seit 2.0, nur auf dem Server): Ein Wesen läuft damit Wege über Wände und Decken ab ({@link CrawlPath}), hält sich fest, lässt
 * sich an einem Faden herab oder einfach fallen. Solange es sich hält, zieht es keine Schwerkraft, und sein Kasten ist klein genug für schmale Gänge. Wird die
 * Fläche unter ihm weggenommen oder trifft man es, fällt es herunter – und liegt dann kurz auf dem Rücken.
 *
 * <p>Am Boden, auf gewöhnlichen Wegen, tut sie nichts: Dann läuft es wie jedes andere Monster.
 */
public final class Crawler {
    public enum Mode {
        /** Am Boden, wie jedes Monster. */
        GROUND,
        /** Unterwegs auf einem Weg über Flächen. */
        CRAWL,
        /** Es hält sich fest. */
        CLING,
        /** Es fällt. */
        FALL,
        /** Es hängt an seinem Faden. */
        THREAD
    }

    /** So groß ist es höchstens, solange es klettert (es passt durch schmale Gänge). */
    private static final float WIDE = 0.95f;
    private static final float HIGH = 0.9f;
    /** Schneller seilt es sich nicht ab, schneller zieht es sich nicht hoch (Blöcke je Tick). */
    private static final double SINKS = 0.115;
    private static final double CLIMBS = 0.17;

    private final Mob mob;
    private Mode mode = Mode.GROUND;
    private Direction face = Direction.DOWN;
    private float yaw;
    private SpiderAct act = SpiderAct.NONE;
    private int actTicks;
    private long since;
    private @Nullable List<CrawlPath.Mark> path;
    private int next;
    private double speed;
    private int stuck;
    private Vec3 last = Vec3.ZERO;
    /** Der Faden: wo er oben hängt, bis wohin es hinab will. */
    private double anchor;
    private double bottom;
    private boolean up;
    /** Auf wen es fällt. */
    private @Nullable LivingEntity prey;
    private boolean struck;
    private boolean lurks;
    private int rest;
    private int dazed;

    public Crawler(Mob mob) {
        this.mob = mob;
    }

    // =====================================================================================
    // Was andere fragen
    // =====================================================================================

    public Mode mode() {
        return this.mode;
    }

    public Direction face() {
        return this.face;
    }

    /** Hält es sich irgendwo (nicht am Boden) – dann zieht es keine Schwerkraft? */
    public boolean holds() {
        return this.mode == Mode.CRAWL || this.mode == Mode.CLING || this.mode == Mode.THREAD;
    }

    /** Tut die Klettermaschine gerade etwas (und das gewöhnliche Laufen ruht)? */
    public boolean busy() {
        return this.mode != Mode.GROUND || this.dazed > 0;
    }

    public boolean lurking() {
        return this.lurks && (this.holds() || this.act == SpiderAct.HIDDEN || this.act == SpiderAct.HIDE);
    }

    /** Liegt es auf dem Rücken? */
    public boolean dazed() {
        return this.dazed > 0;
    }

    /** Hat es sich vom letzten Klettern erholt? */
    public boolean rested() {
        return this.rest <= 0 && this.dazed <= 0;
    }

    public void tire(int ticks) {
        this.rest = Math.max(this.rest, ticks);
    }

    public Vec3 center() {
        return this.mob.position().add(0.0, this.mob.getBbHeight() / 2.0, 0.0);
    }

    /** Sein Platz auf der Fläche; {@code null}: Es hängt in der Luft. */
    public CrawlPath.@Nullable Spot spot(ServerLevel level) {
        return CrawlPath.at(level, this.center(), this.face);
    }

    /** Seine Größe, solange es sich hält. */
    public static EntityDimensions slim(EntityDimensions usual) {
        return EntityDimensions.scalable(Math.min(usual.width(), WIDE), Math.min(usual.height(), HIGH)).withEyeHeight(Math.min(usual.eyeHeight(), HIGH * 0.7f));
    }

    // =====================================================================================
    // Was es tun soll
    // =====================================================================================

    /** Lauert es (reglos, bis jemand unter ihm steht)? */
    public void lurk(boolean yes) {
        this.lurks = yes;
    }

    /** Läuft diesen Weg ab ({@code speed}: Blöcke je Tick). */
    public void follow(List<CrawlPath.Spot> spots, double speed) {
        this.hold();
        this.path = CrawlPath.marks(spots, this.mob.getBbWidth(), this.mob.getBbHeight());
        this.next = 0;
        this.speed = speed;
        this.stuck = 0;
        this.last = this.center();
        this.play(SpiderAct.NONE);
    }

    /** Ist es noch unterwegs? */
    public boolean underway() {
        return this.mode == Mode.CRAWL && this.path != null;
    }

    /** Hält an, wo es ist. */
    public void halt() {
        if (this.mode == Mode.CRAWL) {
            this.path = null;
            this.mode = this.face == Direction.DOWN ? Mode.GROUND : Mode.CLING;
            this.resize();
        }
    }

    private void hold() {
        boolean fresh = !this.holds();
        this.mode = Mode.CRAWL;
        this.mob.getNavigation().stop();
        this.mob.setDeltaMovement(Vec3.ZERO);
        if (fresh) {
            this.face = Direction.DOWN;
            this.yaw = this.mob.yBodyRot;
            this.resize();
        }
    }

    /** Lässt los und fällt – mit Absicht auf {@code prey} oder, weil es muss. */
    public void drop(@Nullable LivingEntity prey) {
        if (this.mode == Mode.GROUND) {
            return;
        }
        this.prey = prey;
        this.struck = false;
        this.path = null;
        this.lurks = false;
        this.mode = Mode.FALL;
        this.turn(Direction.DOWN, prey == null ? this.mob.getYRot() : Surface.yaw(Direction.DOWN, prey.position().subtract(this.mob.position())));
        this.resize();
        Vec3 push = Vec3.ZERO;
        if (prey != null) {
            Vec3 to = prey.position().add(prey.getDeltaMovement().scale(6.0)).subtract(this.mob.position()).multiply(1.0, 0.0, 1.0);
            double fall = Math.max(1.0, this.mob.getY() - prey.getEyeY());
            push = to.scale(1.0 / Math.max(4.0, Math.sqrt(2.0 * fall / 0.08)));
            push = push.length() > 0.32 ? push.normalize().scale(0.32) : push;
        }
        this.mob.setDeltaMovement(push.x, -0.12, push.z);
        this.mob.needsSync = true;
        this.play(SpiderAct.FALL);
    }

    /** Lässt sich an einem Faden bis zu dieser Höhe herab (die Mitte seines Leibs). */
    public void descend(double bottom, @Nullable LivingEntity prey) {
        this.prey = prey;
        this.path = null;
        this.mode = Mode.THREAD;
        this.anchor = this.mob.getBoundingBox().maxY;
        this.bottom = bottom;
        this.up = false;
        this.play(SpiderAct.THREAD);
    }

    /** Klettert an seinem Faden wieder hinauf. */
    public void ascend() {
        if (this.mode == Mode.THREAD) {
            this.up = true;
        }
    }

    /** Hängt es am Faden still (unten angekommen)? */
    public boolean dangles() {
        return this.mode == Mode.THREAD && !this.up && this.center().y <= this.bottom + 0.05;
    }

    /** Eine Bewegung beginnt. */
    public void play(SpiderAct act) {
        if (this.act != act) {
            this.act = act;
            this.actTicks = 0;
            this.since = this.mob.level().getGameTime();
            this.sync();
        }
    }

    public SpiderAct act() {
        return this.act;
    }

    /** So viele Ticks läuft sie schon. */
    public int actTicks() {
        return this.actTicks;
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    /** Vor dem, was Minecraft tut: Es soll weder laufen noch von selbst fallen. */
    public void before() {
        if (this.holds()) {
            this.mob.getNavigation().stop();
            this.mob.setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Danach: weiter auf dem Weg, am Faden, im Fall. */
    public void after() {
        this.actTicks++;
        if (this.rest > 0) {
            this.rest--;
        }
        if (this.dazed > 0 && --this.dazed == 0) {
            this.play(SpiderAct.NONE);
        }
        if (!(this.mob.level() instanceof ServerLevel level) || !this.mob.isAlive()) {
            return;
        }
        switch (this.mode) {
            case GROUND -> {
                if (this.act == SpiderAct.LAND && this.actTicks >= 8) {
                    this.play(SpiderAct.NONE);
                }
            }
            case CRAWL -> this.crawl(level);
            case CLING -> {
                if (!this.firm(level)) {
                    this.drop(null);
                }
            }
            case FALL -> this.fall(level);
            case THREAD -> this.hang(level);
        }
        if (this.holds()) {
            this.mob.setDeltaMovement(Vec3.ZERO);
            this.mob.resetFallDistance();
        }
    }

    private boolean firm(ServerLevel level) {
        if (this.face == Direction.DOWN) {
            return true;
        }
        Vec3 c = this.center();
        double r = Surface.reach(this.face, this.mob.getBbWidth(), this.mob.getBbHeight()) + 0.12;
        net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(c.x + this.face.getStepX() * r, c.y + this.face.getStepY() * r, c.z + this.face.getStepZ() * r);
        return CrawlPath.firm(level, at, this.face.getOpposite());
    }

    private void crawl(ServerLevel level) {
        List<CrawlPath.Mark> marks = this.path;
        if (marks == null) {
            this.halt();
            return;
        }
        double left = this.speed;
        while (left > 1.0e-4 && this.next < marks.size()) {
            CrawlPath.Mark mark = marks.get(this.next);
            Vec3 way = mark.center().subtract(this.center());
            double far = way.length();
            if (mark.face() != this.face) {
                this.turn(mark.face(), this.carry(mark.face(), way));
            }
            double step = Math.min(left, far);
            if (far > 1.0e-4) {
                this.head(way, false);
                this.mob.move(MoverType.SELF, way.scale(step / far));
            }
            left -= step;
            if (far - step < 0.03) {
                this.next++;
            }
        }
        this.mob.setDeltaMovement(Vec3.ZERO);
        // kommt es nicht mehr voran (jemand hat etwas in den Weg gebaut), lässt es los
        Vec3 now = this.center();
        this.stuck = now.distanceToSqr(this.last) < 1.0e-4 ? this.stuck + 1 : 0;
        this.last = now;
        if (this.next >= marks.size()) {
            this.path = null;
            if (this.face == Direction.DOWN) {
                this.mode = Mode.GROUND;
                this.resize();
                this.sync();
            } else {
                this.mode = Mode.CLING;
            }
        } else if (this.stuck > 10) {
            if (this.face == Direction.DOWN) {
                this.path = null;
                this.mode = Mode.GROUND;
                this.resize();
                this.sync();
            } else {
                this.drop(null);
            }
        }
    }

    private void fall(ServerLevel level) {
        this.mob.resetFallDistance();
        LivingEntity prey = this.prey;
        if (!this.struck) {
            AABB box = this.mob.getBoundingBox().inflate(0.35, 0.25, 0.35);
            LivingEntity hit = prey != null && prey.isAlive() && box.intersects(prey.getBoundingBox()) ? prey : null;
            if (hit != null) {
                this.struck = true;
                this.mob.doHurtTarget(level, hit);
                hit.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this.mob);
            }
        }
        if (this.mob.onGround() || this.mob.isInWater() || this.actTicks > 100) {
            this.mode = Mode.GROUND;
            this.prey = null;
            this.resize();
            if (this.dazed > 0) {
                this.play(SpiderAct.BACK);
            } else {
                this.play(SpiderAct.LAND);
            }
            this.sync();
        }
    }

    private void hang(ServerLevel level) {
        double y = this.center().y;
        double top = this.anchor - this.mob.getBbHeight() / 2.0;
        double goal = this.up ? top : this.bottom;
        double step = Mth.clamp(goal - y, -SINKS, CLIMBS);
        // unten angekommen pendelt es ein wenig
        if (Math.abs(step) > 1.0e-3) {
            this.mob.move(MoverType.SELF, new Vec3(0.0, step, 0.0));
            this.mob.setDeltaMovement(Vec3.ZERO);
        }
        net.minecraft.core.BlockPos hook = net.minecraft.core.BlockPos.containing(this.mob.getX(), this.anchor + 0.2, this.mob.getZ());
        if (!CrawlPath.firm(level, hook, Direction.DOWN)) {
            this.drop(this.prey);
            return;
        }
        if (this.up && top - this.center().y < 0.05) {
            this.mode = Mode.CLING;
            this.face = Direction.UP;
            this.play(SpiderAct.NONE);
            this.sync();
        } else if (this.mob.tickCount % 2 == 0) {
            this.sync();
        }
    }

    // =====================================================================================
    // Ausrichtung
    // =====================================================================================

    /** Dreht sich dorthin, wohin es sich bewegt ({@code at} einmal, sonst nach und nach). */
    private void head(Vec3 way, boolean atOnce) {
        Vec3 flat = way.subtract(Surface.up(this.face).scale(way.dot(Surface.up(this.face))));
        if (flat.lengthSqr() < 1.0e-5) {
            return;
        }
        float wanted = Surface.yaw(this.face, flat);
        float turned = atOnce ? wanted : Mth.approachDegrees(this.yaw, wanted, 34.0f);
        if (Math.abs(Mth.wrapDegrees(turned - this.yaw)) > 0.5f) {
            this.yaw = turned;
            this.sync();
        }
    }

    /** Schaut (an seiner Fläche) zu diesem Ort. */
    public void watch(Vec3 at) {
        if (this.holds() && this.mode != Mode.THREAD) {
            Vec3 way = at.subtract(this.center());
            Vec3 flat = way.subtract(Surface.up(this.face).scale(way.dot(Surface.up(this.face))));
            if (flat.lengthSqr() > 0.4) {
                float wanted = Surface.yaw(this.face, flat);
                float off = Mth.wrapDegrees(wanted - this.yaw);
                if (Math.abs(off) > 14.0f) {
                    this.yaw = Mth.approachDegrees(this.yaw, wanted, 9.0f);
                    this.sync();
                }
            }
        }
    }

    /** Kommt es auf eine neue Fläche, zeigt es dort in die Richtung weiter, in die es sich um die Kante dreht. */
    private float carry(Direction to, Vec3 way) {
        Vec3 ahead = Surface.forward(this.face, this.yaw);
        // was vorn war, wird an der neuen Fläche zu „weg von der alten“ (Ecke) oder „hinab an ihr“ (Kante)
        Vec3 turned = ahead.dot(Surface.up(to)) < -0.3 ? Surface.up(this.face) : ahead.dot(Surface.up(to)) > 0.3 ? Surface.up(this.face).scale(-1.0) : ahead;
        Vec3 flat = turned.subtract(Surface.up(to).scale(turned.dot(Surface.up(to))));
        return flat.lengthSqr() < 1.0e-4 ? Surface.yaw(to, way) : Surface.yaw(to, flat);
    }

    private void turn(Direction face, float yaw) {
        this.face = face;
        this.yaw = yaw;
        this.sync();
    }

    private void resize() {
        this.mob.refreshDimensions();
    }

    /** Sagt den Spielern in der Nähe, woran es sich hält. */
    private void sync() {
        if (this.mob.level().isClientSide()) {
            return;
        }
        float thread = this.mode == Mode.THREAD ? (float) Math.max(0.02, this.anchor - this.mob.getBoundingBox().maxY) : 0.0f;
        Direction shown = this.mode == Mode.THREAD ? Direction.UP : this.holds() ? this.face : Direction.DOWN;
        Cling cling = new Cling(shown, this.yaw, thread, this.act, this.since);
        if (!cling.equals(this.mob.getData(ModAttachments.CLING.get()))) {
            this.mob.setData(ModAttachments.CLING.get(), cling);
        }
        if (this.mode != Mode.GROUND) {
            float flat = shown.getAxis() == Direction.Axis.Y ? this.yaw : this.mob.getYRot();
            this.mob.setYRot(flat);
            this.mob.setYBodyRot(flat);
            this.mob.setYHeadRot(flat);
        }
    }

    // =====================================================================================
    // Getroffen
    // =====================================================================================

    /** Ein Treffer: Wer an der Wand, an der Decke oder am Faden hängt, fällt meist herunter und liegt dann auf dem Rücken. */
    public void struck(float amount) {
        if (!this.holds() || this.face == Direction.DOWN && this.mode != Mode.THREAD) {
            return;
        }
        if (this.mode == Mode.THREAD || this.mob.getRandom().nextFloat() < 0.35f + amount / Math.max(1.0f, this.mob.getMaxHealth()) * 2.5f) {
            this.drop(null);
            this.dazed = 34;
            this.tire(160);
        }
    }

    /** Ein Laut, der nicht zu oft kommen soll. */
    public void sound(SoundEvent sound, float volume, float pitch) {
        this.mob.playSound(sound, volume, pitch);
    }

    /** Alles vergessen (es ist in eine andere Welt gewechselt oder wurde versetzt). */
    public void reset() {
        this.mode = Mode.GROUND;
        this.face = Direction.DOWN;
        this.path = null;
        this.prey = null;
        this.lurks = false;
        this.resize();
        this.play(SpiderAct.NONE);
        this.sync();
    }
}
