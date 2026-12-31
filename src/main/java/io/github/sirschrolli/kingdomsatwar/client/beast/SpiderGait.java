package io.github.sirschrolli.kingdomsatwar.client.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Der Gang der Spinnen und Echsen (seit 2.0), nur auf dem Bildschirm: Jeder Fuß steht auf einem Platz in der Welt und bleibt dort, bis er an der Reihe ist. Dann
 * hebt er sich und setzt sich vor dem Leib wieder auf – auf Stufen, an Wänden, an der Decke und um Kanten herum. Zwei Gruppen wechseln sich ab, mit einer
 * kleinen Welle von vorn nach hinten. Ausprobiert in tools/wesen/gang.py.
 */
public final class SpiderGait {
    /** So lange (Teil einer Runde) trägt jedes Bein. */
    private static final float CARRY = 0.58f;

    private final BeastShape shape;
    private final int count;
    /** Je Bein x, y, z in der Welt: im letzten Tick, jetzt, woher und wohin es gerade tritt. */
    private final double[] was;
    private final double[] now;
    private final double[] from;
    private final double[] to;
    /** Wie weit ein Tritt ist (kleiner 0: der Fuß steht) und wie viele Ticks er dauert. */
    private final float[] swing;
    private final float[] lasts;
    private final float[] shift;
    /** So weit kommt es in einer Runde aller Beine, so hoch heben sich die Füße, so hoch liegt der Leib (Blöcke bei gewöhnlicher Größe). */
    private final float round;
    private final float lift;
    private final float body;
    private final float[] out;
    private Vec3 at = Vec3.ZERO;
    private final Quaternionf turned = new Quaternionf();
    private final Quaternionf turn = new Quaternionf();
    private final Vector3f v = new Vector3f();
    private float phase;
    private float phaseWas;
    private int still;
    private boolean stands;

    public SpiderGait(BeastShape shape, int seed) {
        this.shape = shape;
        this.count = shape.legs.length;
        this.was = new double[this.count * 3];
        this.now = new double[this.count * 3];
        this.from = new double[this.count * 3];
        this.to = new double[this.count * 3];
        this.swing = new float[this.count];
        this.lasts = new float[this.count];
        this.shift = new float[this.count];
        this.out = new float[this.count * 3];
        float reach = 0.0f;
        int carry = 0;
        for (int k = 0; k < this.count; k++) {
            BeastShape.Leg leg = shape.legs[k];
            // die Beine kommen der Reihe nach: links 1, rechts 1, links 2, rechts 2 …
            int pair = k / 2;
            this.shift[k] = ((pair + (leg.side() > 0 ? 0 : 1)) % 2) * 0.5f - 0.05f * pair;
            this.swing[k] = -1.0f;
            if (!leg.feeler()) {
                reach += leg.reach();
                carry++;
            }
        }
        reach /= Math.max(1, carry) * 16.0f;
        this.round = reach * 0.86f;
        this.lift = reach * 0.16f;
        int trunk = shape.bone("leib");
        this.body = trunk < 0 ? 0.4f : (24.0f - shape.bones[trunk].y()) / 16.0f;
        this.phase = (seed & 255) / 255.0f;
    }

    /** Wo in einer Runde aller Beine sie gerade ist (0–1; bei 0 setzt das linke Vorderbein weit vorn auf): Danach richtet sich, was der Leib beim Gehen tut. */
    public float pace(float partialTicks) {
        return Mth.positiveModulo(Mth.lerp(partialTicks, this.phaseWas, this.phase), 1.0f);
    }

    /** So hoch liegt ihr Leib über dem Boden (Blöcke bei gewöhnlicher Größe). */
    public float body() {
        return this.body;
    }

    /** Es kommt neu ins Bild oder wurde versetzt: Die Füße stehen gleich auf ihren Plätzen. */
    public void reset() {
        this.stands = false;
    }

    /** Der Ruheplatz eines Fußes in der Welt. */
    private Vec3 home(int k, Vec3 ground, Quaternionf basis, float size) {
        BeastShape.Bone foot = this.shape.bones[this.shape.legs[k].foot()];
        // (im Modell: y nach unten, −z vorn; hier: x links, y oben, z vorn)
        basis.transform(this.v.set(foot.x() / 16.0f, (24.0f - foot.y()) / 16.0f, -foot.z() / 16.0f).mul(size));
        return ground.add(this.v.x, this.v.y, this.v.z);
    }

    /**
     * Ein Tick.
     *
     * @param ground der Punkt der Fläche unter ihrem Leib
     * @param basis  wohin links (x), oben (y) und vorn (z) zeigen
     * @param flies  in der Luft: Die Beine hängen frei
     * @param water  Wasser trägt sie
     * @param rough  weit weg: nicht nachsehen, wo wirklich Boden ist
     */
    public void tick(Level level, Entity self, Vec3 ground, Quaternionf basis, float size, boolean flies, boolean water, boolean rough) {
        System.arraycopy(this.now, 0, this.was, 0, this.now.length);
        this.phaseWas = this.phase;
        this.v.set(0.0f, 1.0f, 0.0f);
        basis.transform(this.v);
        Vec3 up = new Vec3(this.v.x, this.v.y, this.v.z);
        if (!this.stands || ground.distanceToSqr(this.at) > 9.0) {
            this.stands = true;
            this.at = ground;
            this.turned.set(basis);
            for (int k = 0; k < this.count; k++) {
                this.swing[k] = -1.0f;
                put(this.now, k, this.place(level, self, this.home(k, ground, basis, size), ground, up, size, water, rough || flies));
            }
            System.arraycopy(this.now, 0, this.was, 0, this.now.length);
            return;
        }
        Vec3 moved = ground.subtract(this.at);
        float angle = 2.0f * (float) Math.acos(Math.min(1.0f, Math.abs(this.turned.conjugate(this.turn).mul(basis).w)));
        this.at = ground;
        this.turned.set(basis);
        double far = moved.length();
        float round = this.round * size;
        float way = Math.max((float) far, angle * 0.94f * size);
        float before = this.phase;
        this.phase += way / round;
        boolean walks = way > 0.0094f * size;
        this.still = walks ? 0 : this.still + 1;
        Vec3 ahead = walks && far > 0.003 ? moved.scale(round * CARRY * 0.5f / far) : Vec3.ZERO;
        for (int k = 0; k < this.count; k++) {
            if (this.shape.legs[k].feeler()) {
                continue;
            }
            Vec3 home = this.home(k, ground, basis, size);
            if (flies) {
                // im Sprung ziehen die Füße dem Leib nach
                Vec3 foot = get(this.now, k);
                put(this.now, k, foot.add(moved).lerp(home.subtract(up.scale(0.18 * size)), 0.35));
                this.swing[k] = -1.0f;
                continue;
            }
            Vec3 foot = get(this.now, k);
            if (this.swing[k] < 0.0f && this.lifts(k, before, foot.distanceTo(home), round, size, walks)) {
                this.swing[k] = 0.0f;
                put(this.from, k, foot);
                this.lasts[k] = walks ? Mth.clamp((1.0f - CARRY) * round / Math.max(0.0125f, way), 1.6f, 5.0f) : 4.5f;
            }
            if (this.swing[k] >= 0.0f) {
                this.swing[k] += 1.0f / this.lasts[k];
                float left = Math.max(0.0f, 1.0f - this.swing[k]) * this.lasts[k];
                Vec3 aim = this.place(level, self, home.add(moved.scale(left)).add(ahead), ground, up, size, water, rough);
                put(this.to, k, aim);
                if (this.swing[k] >= 1.0f) {
                    this.swing[k] = -1.0f;
                    put(this.now, k, aim);
                } else {
                    float t = this.swing[k];
                    float e = t * t * (3.0f - 2.0f * t);
                    put(this.now, k, get(this.from, k).lerp(aim, e).add(up.scale(Mth.sin(t * Mth.PI) * this.lift * size)));
                }
            }
        }
    }

    /** Ist dieses Bein an der Reihe? */
    private boolean lifts(int k, float before, double far, float round, float size, boolean walks) {
        int others = 0;
        for (int j = 0; j < this.count; j++) {
            if (this.swing[j] >= 0.0f && Math.abs(Mth.positiveModulo(this.shift[j] - this.shift[k] + 0.25f, 1.0f) - 0.75f) < 0.25f) {
                others++;
            }
        }
        if (walks && Mth.floor(this.phase + this.shift[k] + 1.0f - CARRY) > Mth.floor(before + this.shift[k] + 1.0f - CARRY)) {
            return true;
        }
        if (far > round * 0.52f) {
            return others < 3;                                                         // zu weit zurückgeblieben
        }
        // im Stehen rücken die Füße nach und nach auf ihre Plätze
        return this.still > 5 && far > 0.16f * size && others == 0 && (this.still + k * 3) % 4 == 0;
    }

    /** Wohin sich ein Fuß setzt, der nach {@code p} soll: auf die nächste Fläche. */
    private Vec3 place(Level level, Entity self, Vec3 p, Vec3 ground, Vec3 up, float size, boolean water, boolean rough) {
        if (rough) {
            return p;
        }
        Vec3 trunk = ground.add(up.scale(this.body * size));
        Vec3 over = p.add(up.scale(0.32 * size));
        Vec3 hit = ray(level, self, trunk, over, water);
        if (hit != null) {
            return hit;                                                                 // eine Wand dazwischen: Der Fuß steht an ihr
        }
        hit = ray(level, self, over, p.subtract(up.scale(1.12 * size)), water);
        if (hit != null) {
            return hit;
        }
        hit = ray(level, self, p.subtract(up.scale(0.38 * size)), ground.subtract(up.scale(0.38 * size)), water);
        return hit != null ? hit : p.subtract(up.scale(0.12 * size));                      // über die Kante hinaus: Er greift um sie herum
    }

    private static @Nullable Vec3 ray(Level level, Entity self, Vec3 a, Vec3 b, boolean water) {
        BlockHitResult hit = level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, water ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, self));
        if (hit.getType() == HitResult.Type.MISS || hit.isInside()) {
            return null;
        }
        Vec3 at = hit.getLocation();
        if (hit.getDirection() == Direction.UP) {
            // in Schlamm und Seelensand sinkt man ein Stück ein, zu sehen ist aber ein voller Block: Die Füße stehen obenauf
            BlockPos pos = hit.getBlockPos();
            double top = level.getBlockState(pos).getVisualShape(level, pos, CollisionContext.empty()).max(Direction.Axis.Y);
            if (top <= 1.0 && pos.getY() + top > at.y) {
                return new Vec3(at.x, pos.getY() + top, at.z);
            }
        }
        return at;
    }

    private static Vec3 get(double[] a, int k) {
        return new Vec3(a[k * 3], a[k * 3 + 1], a[k * 3 + 2]);
    }

    private static void put(double[] a, int k, Vec3 v) {
        a[k * 3] = v.x;
        a[k * 3 + 1] = v.y;
        a[k * 3 + 2] = v.z;
    }

    /** Wo die Füße in diesem Bild stehen, im Modell (je Bein x, y, z). {@code ground} und {@code basis} gelten für dieses Bild. */
    public float[] feet(float partialTicks, Vec3 ground, Quaternionf basis, float size) {
        Quaternionf back = basis.conjugate(this.turn);
        for (int k = 0; k < this.count; k++) {
            this.v.set((float) (Mth.lerp(partialTicks, this.was[k * 3], this.now[k * 3]) - ground.x),
                    (float) (Mth.lerp(partialTicks, this.was[k * 3 + 1], this.now[k * 3 + 1]) - ground.y),
                    (float) (Mth.lerp(partialTicks, this.was[k * 3 + 2], this.now[k * 3 + 2]) - ground.z));
            back.transform(this.v).mul(16.0f / size);
            this.out[k * 3] = this.v.x;
            this.out[k * 3 + 1] = 24.016f - this.v.y;
            this.out[k * 3 + 2] = -this.v.z;
        }
        return this.out;
    }
}
