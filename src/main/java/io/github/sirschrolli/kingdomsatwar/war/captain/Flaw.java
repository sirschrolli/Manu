package io.github.sirschrolli.kingdomsatwar.war.captain;

import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Die Schwäche eines Hauptmanns (Teil 10): Erst wer sie einmal ausgenutzt (oder ausspioniert) hat, kennt sie. */
public enum Flaw {
    /** Er fürchtet Feuer: Brennt er, verliert er die Nerven. */
    FIRE("fire"),
    /** Eine alte Wunde im Rücken. */
    REAR("rear"),
    /** Goldgier: Er bückt sich nach jeder Münze. */
    GOLD("gold"),
    /** Angst vor Wölfen und Hunden. */
    WOLVES("wolves"),
    /** Gicht: Bei Regen und im Wasser sind seine Knochen steif. */
    RAIN("rain"),
    /** Jähzorn: Wer ihn beschießt, dem läuft er allein hinterher. */
    TEMPER("temper"),
    /** Nachtblind. */
    NIGHT("night"),
    /** Schreckhaft: Ein lauter Knall lähmt ihn. */
    NOISE("noise"),
    /** Durst: Einen vollen Krug lässt er nicht stehen. */
    DRINK("drink");

    private final String id;

    Flaw(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public Component title() {
        return Component.translatable("captain.kingdomsatwar.flaw." + this.id);
    }

    /** Wie man sie ausnutzt, in einem Satz. */
    public Component description() {
        return Component.translatable("captain.kingdomsatwar.flaw." + this.id + ".desc");
    }

    public static @Nullable Flaw byId(String id) {
        for (Flaw flaw : values()) {
            if (flaw.id.equals(id)) {
                return flaw;
            }
        }
        return null;
    }
}
