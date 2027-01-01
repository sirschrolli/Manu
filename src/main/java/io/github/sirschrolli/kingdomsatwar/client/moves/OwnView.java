package io.github.sirschrolli.kingdomsatwar.client.moves;

import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Hält Hand und Waffe aus der eigenen Sicht im Bild (seit 2.0): Die Hiebe sind dieselben wie von außen, und dort holen sie weit aus. Vor dem eigenen Auge bleibt die
 * Hand deshalb in Reichweite des Bildrandes und die Spitze der Waffe in einem Oval um die Bildmitte – unten eng, zur Seite weiter, oben weit. In der Mitte ändert
 * sich nichts. Dieselbe Rechnung wie in tools/entitygen/held/ich.py.
 */
final class OwnView {
    /** Wo das Auge im Gerüst sitzt (Modelleinheiten; y nach unten; x zur Seite der freien Hand). */
    static final float EYE_X = 0.8f;
    static final float EYE_Y = -0.8f;
    static final float EYE_Z = 7.0f;

    /**
     * Grenzen einer Waffe: so nah kommt die Hand ({@code near}, Modelleinheiten), so hoch ({@code floor}) und so tief ({@code rim}, beides Gefälle vom Auge), so weit
     * darf die Spitze zur Seite und nach oben (Grad).
     */
    record Limits(float near, float floor, float rim, float side, float up) {
        static final Limits PLAIN = new Limits(12.0f, -0.10f, 0.74f, 43.0f, 80.0f);
        /** Lange Stangen: Beide Hände bleiben unten, sonst verdecken Arme und Schaft den Gegner. */
        static final Limits POLE = new Limits(12.0f, 0.62f, 1.05f, 43.0f, 80.0f);
        /** Schwere Waffen in zwei Händen: Zwei Arme vor dem Auge wären zu viel. */
        static final Limits HEAVY = new Limits(13.0f, 0.34f, 0.74f, 43.0f, 80.0f);
        static final Limits TOOL = new Limits(14.0f, 0.30f, 0.74f, 36.0f, 42.0f);

        static Limits of(HeroStyle style, boolean digging) {
            return digging || style == HeroStyle.TOOL ? TOOL
                    : style == HeroStyle.POLE || style == HeroStyle.STAFF || style == HeroStyle.HEAVEN ? POLE : style.two ? HEAVY : PLAIN;
        }

        /** Mitten im Hieb ({@code k} = 1) darf die Klinge weit ausholen, auch einmal aus dem Bild heraus. */
        Limits wide(float k) {
            return k < 0.01f ? this : new Limits(this.near, this.floor - 0.14f * k, this.rim + 0.10f * k, this.side + 24.0f * k, this.up + 8.0f * k);
        }
    }

    /** So weit (Grad) darf die Spitze unter die Bildmitte. */
    private static final float DOWN = 9.0f;

    private OwnView() {}

    /** Bis {@code from} unverändert, danach immer langsamer auf {@code to} zu. */
    private static float soft(float x, float from, float to) {
        return x <= from ? x : from + (to - from) * (1.0f - (float) Math.exp(-(x - from) / (to - from)));
    }

    /**
     * Beugt er sich in den Hieb, geht das Auge mit: So weit sind die Schultern gerade von ihrer Ruhelage weg. Ohne das würde die Waffe mitten im Hieb klein, weil
     * nur die Arme mit dem Leib nach vorn gehen.
     */
    static Vector3f lean(Vector3f chest, Quaternionf turn) {
        return turn.transform(new Vector3f(0.0f, -7.0f, 0.0f)).add(chest).sub(0.0f, 2.0f, 0.0f).mul(0.9f);
    }

    /** Hält die Hand im Bild; {@code eye}: wo das Auge zur Seite sitzt. */
    static void keep(Limits limits, float eye, Vector3f palm) {
        float wide = 0.95f + 0.20f * Mth.clamp((limits.side - 43.0f) / 24.0f, 0.0f, 1.0f);
        float ahead = EYE_Z - palm.z;
        if (ahead < limits.near) {
            ahead = limits.near - soft(limits.near - ahead, 0.0f, 3.0f);
        }
        float down = soft((palm.y - EYE_Y) / ahead, limits.rim - 0.14f, limits.rim);
        down = -soft(-down, -limits.floor - 0.16f, -limits.floor);
        float aside = (palm.x - eye) / ahead;
        aside = Math.copySign(soft(Math.abs(aside), wide - 0.19f, wide), aside);
        palm.set(eye + aside * ahead, EYE_Y + down * ahead, EYE_Z - ahead);
    }

    /** Hält die Hand und die Spitze der Waffe ({@code reach} vor der Hand) im Bild; die zweite Hand geht mit und liegt genau am Schaft. */
    static void tame(Limits limits, float eye, float reach, Vector3f palm, Quaternionf turn, @Nullable Vector3f other) {
        Vector3f up = turn.transform(new Vector3f(0.0f, -1.0f, 0.0f));
        Vector3f along = null;
        Vector3f beside = null;
        if (other != null) {
            Vector3f way = new Vector3f(other).sub(palm);
            along = new Vector3f(up).mul(way.dot(up));
            beside = way.sub(along);
            beside.mul(Mth.clamp((beside.length() - 4.0f) / 3.0f, 0.0f, 1.0f));
        }
        keep(limits, eye, palm);
        Vector3f hand = new Vector3f(palm.x - eye, palm.y - EYE_Y, palm.z - EYE_Z);
        Vector3f tip = new Vector3f(up).mul(reach).add(hand).normalize();
        // wie weit die Spitze von der Bildmitte weg ist und in welche Richtung
        float out = (float) Math.sqrt(tip.x * tip.x + tip.y * tip.y);
        if (out > 1.0e-4f) {
            float high = -tip.y / out;
            float most = limits.side + (high > 0.0f ? (limits.up - limits.side) * high : (limits.side - DOWN) * high);
            float angle = soft((float) Math.atan2(out, -tip.z) * Mth.RAD_TO_DEG, most * 0.7f, most) * Mth.DEG_TO_RAD;
            float sin = (float) Math.sin(angle) / out;
            tip.set(tip.x * sin, tip.y * sin, -(float) Math.cos(angle));
        }
        float far = tip.dot(hand);
        float rest = far * far - hand.lengthSquared() + reach * reach;
        Vector3f to = tip.mul(far + (float) Math.sqrt(Math.max(0.0f, rest))).sub(hand).normalize();
        Quaternionf more = new Quaternionf().rotationTo(up, to);
        turn.premul(more);
        if (other != null) {
            other.set(more.transform(along.add(beside))).add(palm);
        }
    }
}
