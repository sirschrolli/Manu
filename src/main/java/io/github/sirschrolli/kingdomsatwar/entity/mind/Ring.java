package io.github.sirschrolli.kingdomsatwar.entity.mind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Kreis der Nahkämpfer um einen Spieler (seit 2.0). Sie drängeln sich nicht mehr in einem Haufen vor ihm: Schon zu zweit kommen sie von verschiedenen
 * Seiten, und sind es mehr als drei, schlagen nicht alle zugleich zu; die anderen halten den Kreis und rücken nach. An die Reihe kommt am ehesten, wer nahe
 * ist, lange wartet und hinter ihm steht.
 * (Die Truppen der Reiche haben dafür ihr eigenes Gefecht.)
 */
final class Ring {
    /** Bis zu so vielen schlagen alle zu, wann sie wollen (sie kommen nur von verschiedenen Seiten). */
    static final int LOOSE = 3;
    /** So lange (Ticks) ist einer an der Reihe, wenn er bis dahin nicht zugeschlagen hat. */
    static final int TURN = 80;
    /** So lange bleibt er nach seinem Schlag noch dran. */
    static final int AFTER_BLOW = 10;
    /** Wer so lange nichts von sich hören ließ, kämpft nicht mehr mit. */
    private static final int FORGET = 20;
    private static final int REORDER = 10;

    private static final class Seat {
        final Mob who;
        long seen;
        /** Bis dahin ist er an der Reihe (sonst wartet er seit {@code since}). */
        long turn = -1L;
        long since;
        double angle;

        Seat(Mob who, long now) {
            this.who = who;
            this.since = now;
        }
    }

    private final List<Seat> seats = new ArrayList<>();
    private long ordered = -1000L;
    /** Von welcher Seite sie kommen (Winkel um den Spieler). */
    private double middle = Double.NaN;

    private @Nullable Seat seat(Mob who) {
        for (Seat seat : this.seats) {
            if (seat.who == who) {
                return seat;
            }
        }
        return null;
    }

    /** Er kämpft mit (jeden Tick zu melden, solange er nahe am Ziel ist). {@code rush}: Gerade dürfen alle ran. */
    void join(Mob who, LivingEntity target, long now, boolean rush) {
        Seat seat = this.seat(who);
        if (seat == null) {
            seat = new Seat(who, now);
            seat.angle = angle(who, target);
            this.seats.add(seat);
            this.ordered = -1000L;
        }
        seat.seen = now;
        if (now - this.ordered >= REORDER || now < this.ordered) {
            this.ordered = now;
            this.order(target, now, rush);
        }
    }

    void leave(Mob who) {
        this.seats.removeIf(s -> s.who == who);
    }

    int size() {
        return this.seats.size();
    }

    /** Wie viele zugleich zuschlagen. */
    static int allowed(int fighters, Difficulty difficulty) {
        if (fighters <= LOOSE) {
            return fighters;
        }
        return LOOSE + (fighters - LOOSE) / 3 + (difficulty == Difficulty.HARD ? 1 : 0);
    }

    private void order(LivingEntity target, long now, boolean rush) {
        this.seats.removeIf(s -> !s.who.isAlive() || s.who.isRemoved() || now - s.seen > FORGET || now < s.seen || s.who.getTarget() != target);
        int n = this.seats.size();
        if (n == 0) {
            return;
        }
        // Plätze: gleichmäßig rings um ihn, jeder ungefähr da, wo er schon steht (so kreuzen sich ihre Wege nicht)
        this.seats.sort(Comparator.comparingDouble(s -> angle(s.who, target)));
        double[] stands = this.seats.stream().mapToDouble(s -> angle(s.who, target)).toArray();
        this.middle = Circle.middle(stands, this.middle);
        double[] places = Circle.places(stands, this.middle);
        for (int i = 0; i < n; i++) {
            this.seats.get(i).angle = places[i];
        }
        // Reihenfolge
        int free = rush ? n : allowed(n, target.level().getDifficulty());
        for (Seat seat : this.seats) {
            if (seat.turn >= now) {
                free--;
            } else if (seat.turn >= 0L) {
                seat.turn = -1L;
                seat.since = now;
            }
        }
        Vec3 look = target.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        look = look.lengthSqr() < 1.0e-4 ? Vec3.ZERO : look.normalize();
        while (free > 0) {
            Seat next = null;
            double best = 0.0;
            for (Seat seat : this.seats) {
                if (seat.turn >= 0L) {
                    continue;
                }
                Vec3 to = seat.who.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
                double far = to.length();
                double behind = far < 1.0e-3 ? 0.0 : -look.dot(to.scale(1.0 / far));
                if (far > 8.0) {
                    continue;                                                     // so weit weg nützt es ihm nichts
                }
                double score = (now - seat.since) * 0.05 - far * 1.2 + behind * 2.0;
                if (next == null || score > best) {
                    next = seat;
                    best = score;
                }
            }
            if (next == null) {
                return;
            }
            next.turn = now + TURN;
            free--;
        }
    }

    /** Ist er an der Reihe? (Zu dritt warten sie noch nicht aufeinander.) */
    boolean turn(Mob who, long now) {
        Seat seat = this.seat(who);
        return this.seats.size() <= LOOSE || seat == null || seat.turn >= now;
    }

    /** Der Spieler hat ihn getroffen, während er noch wartete: Das lässt er sich nicht bieten. */
    void provoke(Mob who, long now) {
        Seat seat = this.seat(who);
        if (seat != null && seat.turn < now) {
            seat.turn = now + TURN;
        }
    }

    /** Er hat zugeschlagen: Gleich ist der Nächste dran. */
    void struck(Mob who, long now) {
        Seat seat = this.seat(who);
        if (seat != null && seat.turn > now + AFTER_BLOW) {
            seat.turn = now + AFTER_BLOW;
        }
    }

    /** Sein Platz im Kreis (Winkel um den Spieler, Bogenmaß). */
    double place(Mob who, LivingEntity target) {
        Seat seat = this.seat(who);
        return seat == null ? angle(who, target) : seat.angle;
    }

    /** Für die Fehlersuche: wer wo steht (Grad, Blöcke), wohin er soll und ob er an der Reihe ist (+). */
    String state(LivingEntity target, long now) {
        StringBuilder out = new StringBuilder();
        for (Seat seat : this.seats) {
            out.append(Math.round(Math.toDegrees(angle(seat.who, target)))).append('/').append(Math.round(Mind.flat(seat.who, target) * 10.0) / 10.0).append("->")
                    .append(Math.round(Mth.wrapDegrees(Math.toDegrees(seat.angle)))).append(seat.turn >= now ? "+" : "").append(Minds.step(seat.who) == null ? "" : Minds.step(seat.who).name().substring(0, 1)).append("  ");
        }
        return out.toString();
    }

    static double angle(Mob who, LivingEntity target) {
        return Math.atan2(who.getZ() - target.getZ(), who.getX() - target.getX());
    }
}
