package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.server.level.ServerLevel;

/**
 * Etwas, das ein Krieger im Kampf tut (seit 2.0): ein Hieb, ein Stoß, ein Schuss, ein Ruf. Welche Bewegung er dabei zeigt, wann er es wählt
 * und was in ihren Augenblicken geschieht – die Zeiten stehen in der Bewegung selbst ({@link TroopTimes}). Wie {@code RulerAttack} bei den
 * Herrschern, nur sparsamer: Es kämpfen viele zugleich.
 */
public final class TroopAct {
    /** Was in einem Augenblick geschieht; {@code index}: der wievielte dieser Art (0 = erster). */
    @FunctionalInterface
    public interface Effect {
        void run(TroopFighter fighter, ServerLevel level, int index);
    }

    /**
     * Wie es gerade um den Kampf steht (daraus wählt er).
     *
     * @param distance Abstand zum Ziel (Mitte zu Mitte)
     * @param angle    so viel Grad steht es neben seinem Blick
     * @param foes     Feinde in Reichweite eines Hiebs
     * @param friends  eigene Leute, die mit demselben Gegner kämpfen
     * @param blocking der Gegner hält den Schild hoch
     * @param busy     er isst oder trinkt
     * @param shooting er hat Bogen oder Armbrust in der Hand
     * @param fleeing  er läuft davon
     * @param rushing  er stürmt heran
     * @param mounted  er reitet
     * @param behind   der Krieger steht in seinem Rücken
     * @param seen     er ist zu sehen
     * @param health   eigene Lebenskraft (0 bis 1)
     * @param struck   so oft wurde er zuletzt rasch hintereinander getroffen
     * @param low      so wenig Lebenskraft hat der Gegner noch (0 bis 1)
     */
    public record Scene(double distance, float angle, int foes, int friends, boolean blocking, boolean busy, boolean shooting, boolean fleeing,
            boolean rushing, boolean mounted, boolean behind, boolean seen, float health, int struck, float low) {}

    /** Danach gleich weiter: mit dieser Chance, ab diesem Tick. */
    public record Follow(String clip, float chance, int at) {}

    final String clip;
    double min;
    double max = 2.6;
    float weight = 10.0f;
    int cooldown = 40;
    int pause = 18;
    int track = 7;
    float turn = 14.0f;
    boolean heavy;
    boolean flurry;
    boolean free;
    boolean mobile;
    boolean soft;
    int hold;
    float wide = 55.0f;
    Predicate<Scene> fits = s -> true;
    ToDoubleFunction<Scene> favor = s -> 1.0;
    final Map<String, Effect> marks = new LinkedHashMap<>();
    final List<Follow> follows = new ArrayList<>();
    Effect each = (fighter, level, tick) -> { };
    Effect begin = (fighter, level, index) -> { };

    private TroopAct(String clip) {
        this.clip = clip;
    }

    public static TroopAct of(String clip) {
        return new TroopAct(clip);
    }

    public String clip() {
        return this.clip;
    }

    /** (für Tests) */
    public java.util.Set<String> marks() {
        return this.marks.keySet();
    }

    public List<Follow> follows() {
        return this.follows;
    }

    /** Ein Abstand, aus dem er es gern beginnt. */
    public double favourite() {
        return Math.max(this.min + 0.1, Math.min(this.max - 0.3, this.min + (this.max - this.min) * 0.6));
    }

    public boolean isFree() {
        return this.free;
    }

    /** Abstand zum Ziel, in dem er es beginnt. */
    TroopAct range(double min, double max) {
        this.min = min;
        this.max = max;
        return this;
    }

    /** Wie gern er es tut (0: nur auf Befehl oder als Folge). */
    TroopAct weight(float weight) {
        this.weight = weight;
        return this;
    }

    /** Ruhezeit, bis er dasselbe wieder wählt; {@code pause}: Atempause danach (Ticks). */
    TroopAct rest(int cooldown, int pause) {
        this.cooldown = cooldown;
        this.pause = pause;
        return this;
    }

    /** Bis zu diesem Tick dreht er sich noch mit – danach kann man ausweichen. */
    TroopAct track(int ticks, float turn) {
        this.track = ticks;
        this.turn = turn;
        return this;
    }

    /** Wuchtig: schlägt einen Schild beiseite. */
    TroopAct heavy() {
        this.heavy = true;
        return this;
    }

    /** Eine Folge rascher Schnitte: Jeder zählt, auch wenn der letzte gerade erst saß. */
    TroopAct flurry() {
        this.flurry = true;
        return this;
    }

    /** Braucht keinen Platz am Gegner (Schüsse, Rufe, Heilen). */
    TroopAct free() {
        this.free = true;
        return this;
    }

    /** Dabei kann er gehen. */
    TroopAct mobile() {
        this.mobile = true;
        return this;
    }

    /** Verpflichtet ihn zu nichts: Er kann jederzeit etwas anderes beginnen. */
    TroopAct soft() {
        this.soft = true;
        return this;
    }

    /** Eine Dauerbewegung hält er so viele Ticks. */
    TroopAct hold(int ticks) {
        this.hold = ticks;
        return this;
    }

    /** Auch wenn das Ziel weiter seitlich steht (Grad). */
    TroopAct wide(float degrees) {
        this.wide = degrees;
        return this;
    }

    TroopAct when(Predicate<Scene> fits) {
        this.fits = fits;
        return this;
    }

    /** Wie gern er es in dieser Lage tut (Faktor auf das Gewicht). */
    TroopAct favor(ToDoubleFunction<Scene> favor) {
        this.favor = favor;
        return this;
    }

    TroopAct on(String mark, Effect effect) {
        this.marks.put(mark, effect);
        return this;
    }

    /** In jedem Tick ({@code index}: der Tick). */
    TroopAct each(Effect each) {
        this.each = each;
        return this;
    }

    TroopAct begin(Effect begin) {
        this.begin = begin;
        return this;
    }

    TroopAct follow(String clip, float chance, int at) {
        this.follows.add(new Follow(clip, chance, at));
        return this;
    }

    /** Der übliche Hieb: Schaden ({@code factor} mal seine Stärke) an allem vor ihm, höchstens {@code half} Grad seitlich. */
    TroopAct hit(float factor, float half, double knock) {
        return this.on("hit", (f, level, i) -> f.sweep(level, i, half, factor, knock, 0.0));
    }

    /** Wie gern er es jetzt täte (0: gar nicht). */
    double wish(Scene s) {
        if (this.weight <= 0.0f || s.distance() < this.min || s.distance() > this.max || s.angle() > this.wide || !this.fits.test(s)) {
            return 0.0;
        }
        return this.weight * Math.max(0.0, this.favor.applyAsDouble(s));
    }
}
