package io.github.sirschrolli.kingdomsatwar.client.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Wie eine Waffe in der Faust liegt (seit 2.0). Die Bewegungen sagen, wohin Spitze und Schneide zeigen – jedes Modell liegt aber anders in seinem Bild: schräg
 * wie die Schwerter von Minecraft, aufrecht wie die eigenen Modelle. Hier wird aus den Ecken des Modells abgelesen, wo sein Schaft verläuft, welches Ende oben
 * ist und in welcher Ebene die Klinge liegt. So passt jede Waffe, auch die anderer Mods.
 *
 * @param turn  dreht das Modell (so, wie Minecraft es für die Hand hinlegt) in den Rahmen der Waffe: −y zur Spitze, −z zur Schneide
 * @param palm  dieser Punkt des Modells liegt in der Mitte der Faust (Blöcke)
 * @param above von der Faust bis zur Spitze (Modelleinheiten)
 * @param below von der Faust bis zum Knauf
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
record HeldGrip(Quaternionf turn, Vector3f palm, float above, float below) {
    /** Die Mitte der Faust in dem Raum, in den Minecraft das Modell legt. */
    private static final Vector3f FIST = new Vector3f(0.0f, -2.0f, 1.0f).div(16.0f);
    private static final HeldGrip PLAIN = new HeldGrip(new Quaternionf().rotationZ(Mth.PI), FIST, 14.0f, 3.0f);
    /** So steht ein gerade gebautes Modell der Waffenkammer in der Hand: aufrecht, zehn Grad nach vorn geneigt (siehe MonsterGearModels.Held.SWORD). */
    private static final Vector3f UPRIGHT = new Vector3f(0.0f, Mth.cos(10.0f * Mth.DEG_TO_RAD), -Mth.sin(10.0f * Mth.DEG_TO_RAD));

    private record Key(Item item, Object model, boolean left, HeroStyle style) {}

    private static final Map<Key, HeldGrip> KNOWN = new HashMap<>();

    /** (Neue Bilder, neue Modelle: neu messen.) */
    @SubscribeEvent
    static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        KNOWN.clear();
    }

    static void forget() {
        KNOWN.clear();
    }

    static HeldGrip of(ItemStack stack, ItemStackRenderState item, HumanoidArm arm, HeroStyle style) {
        Object model = stack.get(DataComponents.ITEM_MODEL);
        return KNOWN.computeIfAbsent(new Key(stack.getItem(), model == null ? "" : model, arm == HumanoidArm.LEFT, style), key -> measure(item, style));
    }

    /** Wie lang die Waffe über der Faust ist – falls sie schon einmal zu sehen war. */
    static float reach(ItemStack stack, boolean left, HeroStyle style) {
        Object model = stack.get(DataComponents.ITEM_MODEL);
        HeldGrip grip = KNOWN.get(new Key(stack.getItem(), model == null ? "" : model, left, style));
        return grip == null ? 14.0f : grip.above;
    }

    /** … und wie lang unter ihr. */
    static float tail(ItemStack stack, boolean left, HeroStyle style) {
        Object model = stack.get(DataComponents.ITEM_MODEL);
        HeldGrip grip = KNOWN.get(new Key(stack.getItem(), model == null ? "" : model, left, style));
        return grip == null ? 10.0f : grip.below;
    }

    void apply(PoseStack pose) {
        pose.rotate(this.turn);
        pose.translate(-this.palm.x, -this.palm.y, -this.palm.z);
    }

    private static HeldGrip measure(ItemStackRenderState item, HeroStyle style) {
        List<Vector3f> points = new ArrayList<>();
        item.visitExtents(point -> points.add(new Vector3f(point).sub(FIST).mul(16.0f)));
        if (points.size() < 8) {
            return PLAIN;
        }
        // 1. der Schaft: die Richtung, in der die Punkte von der Faust aus am weitesten liegen, dann nur noch nach denen, die nah an ihr liegen
        // (Büchse und Blasrohr sind eigene Modelle, gerade gebaut: Der krumme Kolben und der Trichter würden nur täuschen)
        boolean straight = style == HeroStyle.GUN || style == HeroStyle.BLOWPIPE;
        Vector3f up = straight ? new Vector3f(UPRIGHT) : main(points);
        Vector3f flat = sprite(points, up);
        if (flat == null && !straight) {
            for (int i = 0; i < 6; i++) {
                List<Vector3f> near = near(points, up, 2.6f - 0.25f * i);
                if (near.size() < 6) {
                    break;
                }
                up = main(near);
            }
        }
        if (up.y < 0.0f) {
            up.negate();
        }
        // 2. die Ebene der Klinge: dort, wo der Kopf am schmalsten ist
        Vector3f thin = flat != null ? flat : straight ? new Vector3f(1.0f, 0.0f, 0.0f) : thin(points, up);
        Vector3f edge = new Vector3f(thin).cross(up).normalize();
        if (edge.z > 0.0f) {
            edge.negate();
        }
        // 3. die Mitte des Schafts in der Faust, die Enden
        Vector3f middle = new Vector3f();
        List<Vector3f> shaft = near(points, up, 2.2f);
        if (flat == null && shaft.size() >= 8) {
            float loU = Float.MAX_VALUE;
            float hiU = -Float.MAX_VALUE;
            float loV = Float.MAX_VALUE;
            float hiV = -Float.MAX_VALUE;
            Vector3f side = new Vector3f(edge).cross(up).normalize();
            for (Vector3f p : shaft) {
                loU = Math.min(loU, p.dot(edge));
                hiU = Math.max(hiU, p.dot(edge));
                loV = Math.min(loV, p.dot(side));
                hiV = Math.max(hiV, p.dot(side));
            }
            middle.set(edge).mul((loU + hiU) * 0.5f).add(new Vector3f(side).mul((loV + hiV) * 0.5f));
        } else if (flat != null) {
            Vector3f sum = new Vector3f();
            for (Vector3f p : points) {
                sum.add(new Vector3f(flat).mul(p.dot(flat)));
            }
            middle.set(sum.div(points.size()));
        }
        float above = 0.0f;
        float below = 0.0f;
        for (Vector3f p : points) {
            above = Math.max(above, p.dot(up));
            below = Math.max(below, -p.dot(up));
        }
        // beide Hände brauchen Platz am Griff
        float want = switch (style) {
            case GREAT -> 5.2f;
            case HAMMER, SCYTHE -> 6.8f;
            case STAFF -> 12.0f;
            default -> 0.0f;
        };
        float slide = switch (style) {
            // am Hals des Kolbens, der Finger am Abzug
            case GUN -> -2.2f;
            // dicht hinter dem Mundstück
            case BLOWPIPE -> -4.5f;
            default -> Mth.clamp(want - below, 0.0f, 4.0f);
        };
        middle.add(new Vector3f(up).mul(slide));
        // die Achsen des Modells auf die der Waffe
        Vector3f across = new Vector3f(up).cross(edge).normalize();
        Matrix3f from = new Matrix3f(across, new Vector3f(up).negate(), new Vector3f(edge).negate());
        Quaternionf turn = new Quaternionf().setFromNormalized(from.transpose());
        return new HeldGrip(turn, middle.div(16.0f).add(FIST), above - slide, below + slide);
    }

    private static List<Vector3f> near(List<Vector3f> points, Vector3f up, float far) {
        List<Vector3f> near = new ArrayList<>();
        for (Vector3f p : points) {
            float along = p.dot(up);
            if (p.lengthSquared() - along * along < far * far) {
                near.add(p);
            }
        }
        return near;
    }

    /** Die Hauptrichtung der Punkte, von der Faust aus gesehen. */
    private static Vector3f main(List<Vector3f> points) {
        float xx = 0.0f;
        float yy = 0.0f;
        float zz = 0.0f;
        float xy = 0.0f;
        float xz = 0.0f;
        float yz = 0.0f;
        for (Vector3f p : points) {
            xx += p.x * p.x;
            yy += p.y * p.y;
            zz += p.z * p.z;
            xy += p.x * p.y;
            xz += p.x * p.z;
            yz += p.y * p.z;
        }
        Vector3f v = new Vector3f(0.05f, 1.0f, -0.15f).normalize();
        for (int i = 0; i < 40; i++) {
            v.set(xx * v.x + xy * v.y + xz * v.z, xy * v.x + yy * v.y + yz * v.z, xz * v.x + yz * v.y + zz * v.z).normalize();
        }
        return v;
    }

    /**
     * Ein flaches Bild (16 × 16, einen Punkt dick)? Dann verläuft der Schaft genau in seiner Diagonale. Gibt die Senkrechte auf dem Bild zurück und stellt
     * {@code up} auf die Diagonale – oder null.
     */
    private static @Nullable Vector3f sprite(List<Vector3f> points, Vector3f up) {
        Vector3f a = points.getFirst();
        Vector3f b = a;
        float far = 0.0f;
        for (int round = 0; round < 3; round++) {
            Vector3f from = b;
            for (Vector3f p : points) {
                float d = p.distanceSquared(from);
                if (d > far + 1.0e-3f) {
                    far = d;
                    a = from;
                    b = p;
                }
            }
        }
        Vector3f long1 = new Vector3f(b).sub(a);
        float size = long1.length();
        Vector3f center = new Vector3f(a).add(b).mul(0.5f);
        Vector3f axis = long1.normalize(new Vector3f());
        // die zweite Diagonale: der Punkt, der am weitesten neben der ersten liegt
        Vector3f other = null;
        float wide = 0.0f;
        for (Vector3f p : points) {
            Vector3f off = new Vector3f(p).sub(center);
            off.sub(new Vector3f(axis).mul(off.dot(axis)));
            if (off.length() > wide) {
                wide = off.length();
                other = off;
            }
        }
        if (other == null || Math.abs(wide * 2.0f - size) > size * 0.12f) {
            return null;
        }
        other.normalize();
        Vector3f normal = new Vector3f(axis).cross(other).normalize();
        float lo = Float.MAX_VALUE;
        float hi = -Float.MAX_VALUE;
        for (Vector3f p : points) {
            lo = Math.min(lo, p.dot(normal));
            hi = Math.max(hi, p.dot(normal));
        }
        if (hi - lo > size * 0.09f) {
            return null;
        }
        // (die Ecken liegen vorn und hinten: die Diagonale ohne die Dicke)
        axis.sub(new Vector3f(normal).mul(axis.dot(normal))).normalize();
        other.sub(new Vector3f(axis).mul(other.dot(axis))).normalize();
        up.set(Math.abs(axis.dot(up)) >= Math.abs(other.dot(up)) ? axis : other);
        return normal;
    }

    /** Quer zum Schaft: In welcher Richtung ist die obere Hälfte am dünnsten? */
    private static Vector3f thin(List<Vector3f> points, Vector3f up) {
        float top = 0.0f;
        for (Vector3f p : points) {
            top = Math.max(top, p.dot(up));
        }
        Vector3f first = new Vector3f(1.0f, 0.0f, 0.0f);
        first.sub(new Vector3f(up).mul(first.dot(up)));
        if (first.lengthSquared() < 0.01f) {
            first.set(0.0f, 0.0f, 1.0f);
        }
        first.normalize();
        Vector3f second = new Vector3f(up).cross(first).normalize();
        Vector3f best = first;
        float least = Float.MAX_VALUE;
        for (int i = 0; i < 60; i++) {
            float angle = i * Mth.PI / 60.0f;
            Vector3f d = new Vector3f(first).mul(Mth.cos(angle)).add(new Vector3f(second).mul(Mth.sin(angle)));
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;
            for (Vector3f p : points) {
                if (p.dot(up) > top * 0.35f) {
                    lo = Math.min(lo, p.dot(d));
                    hi = Math.max(hi, p.dot(d));
                }
            }
            // im Zweifel so, wie Minecraft Waffen hält: die flache Seite nach links und rechts
            float width = (hi - lo) * (1.0f + 0.16f * Math.abs(Mth.sin(angle)));
            if (width < least) {
                least = width;
                best = d;
            }
        }
        return best;
    }
}
