package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.server.level.ServerLevel;

/**
 * Eine Attacke eines Herrschers (seit 2.0): welche Bewegung sie zeigt, wann er sie wählt und was in ihren Augenblicken geschieht. Die Zeiten
 * stehen in der Bewegung selbst ({@link RulerTimes}) – so trifft der Hieb genau dann, wenn man die Waffe ankommen sieht.
 */
public final class RulerAttack {
    /** Was in einem Augenblick geschieht; {@code index}: der wievielte dieser Art (0 = erster). */
    @FunctionalInterface
    public interface Effect {
        void run(RealmLordEntity lord, ServerLevel level, int index);
    }

    /** Was in jedem Tick geschieht. */
    @FunctionalInterface
    public interface Tick {
        void run(RealmLordEntity lord, ServerLevel level, int tick);
    }

    /** Wie es gerade um den Kampf steht (daraus wählt er). */
    public record Situation(double distance, float angle, double height, int foes, boolean blocking, boolean busy, boolean shooting, boolean fleeing,
            int struck, int arrows, boolean open, boolean seen) {}

    /** Danach gleich weiter: mit dieser Chance, ab diesem Tick. */
    public record Follow(String clip, float chance, int at) {}

    private final String clip;
    private double min;
    private double max = 4.0;
    private float weight = 10.0f;
    private int cooldown = 60;
    private int pause = 14;
    private int track = 8;
    private float turn = 12.0f;
    private int phases = 3;
    private boolean heavy;
    private float wide = 60.0f;
    private Predicate<Situation> fits = s -> true;
    private ToDoubleFunction<Situation> favor = s -> 1.0;
    private final Map<String, Effect> marks = new HashMap<>();
    private final List<Follow> follows = new ArrayList<>();
    private Tick each = (lord, level, tick) -> { };
    private Effect begin = (lord, level, index) -> { };

    private RulerAttack(String clip) {
        this.clip = clip;
    }

    public static RulerAttack of(String clip) {
        return new RulerAttack(clip);
    }

    /** Abstand zum Ziel (Blöcke, von Rand zu Rand ungefähr), in dem er sie beginnt. */
    public RulerAttack range(double min, double max) {
        this.min = min;
        this.max = max;
        return this;
    }

    public RulerAttack weight(float weight) {
        this.weight = weight;
        return this;
    }

    /** Ruhezeit, bis er dieselbe Attacke wieder wählt; {@code pause}: Atempause danach (Ticks). */
    public RulerAttack rest(int cooldown, int pause) {
        this.cooldown = cooldown;
        this.pause = pause;
        return this;
    }

    /** Bis zu diesem Tick dreht er sich noch mit ({@code turn} Grad je Tick) – danach kann man ausweichen. */
    public RulerAttack track(int ticks, float turn) {
        this.track = ticks;
        this.turn = turn;
        return this;
    }

    /** Nur in der ersten Phase. */
    public RulerAttack first() {
        this.phases = 1;
        return this;
    }

    /** Nur in der zweiten Phase. */
    public RulerAttack second() {
        this.phases = 2;
        return this;
    }

    /** Wuchtig: schlägt einen Schild beiseite. */
    public RulerAttack heavy() {
        this.heavy = true;
        return this;
    }

    /** Auch wenn das Ziel weiter seitlich steht (Winkel in Grad). */
    public RulerAttack wide(float degrees) {
        this.wide = degrees;
        return this;
    }

    public RulerAttack when(Predicate<Situation> fits) {
        this.fits = fits;
        return this;
    }

    /** Wie gern er sie in dieser Lage wählt (Faktor auf das Gewicht). */
    public RulerAttack favor(ToDoubleFunction<Situation> favor) {
        this.favor = favor;
        return this;
    }

    public RulerAttack on(String mark, Effect effect) {
        this.marks.put(mark, effect);
        return this;
    }

    public RulerAttack each(Tick each) {
        this.each = each;
        return this;
    }

    public RulerAttack begin(Effect begin) {
        this.begin = begin;
        return this;
    }

    public RulerAttack follow(String clip, float chance, int at) {
        this.follows.add(new Follow(clip, chance, at));
        return this;
    }

    public String clip() {
        return this.clip;
    }

    public int cooldown() {
        return this.cooldown;
    }

    public int pause() {
        return this.pause;
    }

    public int track() {
        return this.track;
    }

    public float turn() {
        return this.turn;
    }

    public boolean isHeavy() {
        return this.heavy;
    }

    public List<Follow> follows() {
        return this.follows;
    }

    public Effect begin() {
        return this.begin;
    }

    public Tick each() {
        return this.each;
    }

    public Effect effect(String mark) {
        return this.marks.get(mark);
    }

    public Iterable<String> marks() {
        return this.marks.keySet();
    }

    /** Gibt es sie in dieser Phase? */
    public boolean in(int phase) {
        return (this.phases & phase) != 0;
    }

    /** Wie gern er sie jetzt wählt (0: gar nicht). */
    public double wish(Situation s, int phase) {
        if (!this.in(phase) || this.weight <= 0.0f || s.distance() < this.min || s.distance() > this.max || s.angle() > this.wide || !this.fits.test(s)) {
            return 0.0;
        }
        return this.weight * Math.max(0.0, this.favor.applyAsDouble(s));
    }
}
