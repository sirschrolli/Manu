package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.entity.mind.Minds;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wer gerade gegen denselben Gegner kämpft (seit 2.0). Die Krieger drängeln sich nicht mehr in einem Haufen vor ihm: Sie verteilen sich rings
 * um ihn (umzingeln), und nur wenige schlagen zugleich zu – die anderen halten den Kreis, warten auf ihre Gelegenheit und rücken nach. Hier
 * steht auch, wie schnell er sich bewegt, damit Schützen vorhalten können.
 */
public final class Engagement {
    /** Wer so lange (Ticks) nichts von sich hören ließ, kämpft nicht mehr mit. */
    private static final int FORGET = 30;
    /** So oft (Ticks) werden die Plätze im Kreis neu verteilt. */
    private static final int REORDER = 16;

    private static final Map<LivingEntity, Engagement> ALL = new WeakHashMap<>();

    private static final class Place {
        final RealmWarriorEntity who;
        int seen;
        /** Sein Platz im Kreis (Winkel um den Gegner, Bogenmaß). */
        double angle;
        /** Bis dahin (Ticks) schlägt er zu. */
        int strikes = -1;

        Place(RealmWarriorEntity who) {
            this.who = who;
        }
    }

    private final List<Place> ring = new ArrayList<>();
    private int ordered = -1000;
    private int measured = -1000;
    private Vec3 last = Vec3.ZERO;
    private Vec3 speed = Vec3.ZERO;

    private Engagement() {}

    public static Engagement of(LivingEntity target) {
        return ALL.computeIfAbsent(target, t -> new Engagement());
    }

    private static int now(LivingEntity target) {
        return target.tickCount;
    }

    /** Er kämpft Mann gegen Mann mit (jeden Tick zu melden). */
    void join(RealmWarriorEntity who, LivingEntity target) {
        int now = now(target);
        Place place = this.place(who);
        if (place == null) {
            place = new Place(who);
            place.angle = Math.atan2(who.getZ() - target.getZ(), who.getX() - target.getX());
            this.ring.add(place);
            this.ordered = -1000;
        }
        place.seen = now;
        if (now - this.ordered >= REORDER || now < this.ordered) {
            this.ordered = now;
            this.order(target, now);
        }
    }

    void leave(RealmWarriorEntity who) {
        this.ring.removeIf(p -> p.who == who);
    }

    private @Nullable Place place(RealmWarriorEntity who) {
        for (Place place : this.ring) {
            if (place.who == who) {
                return place;
            }
        }
        return null;
    }

    /** Gleichmäßig rings um den Gegner, jeder ungefähr da, wo er schon steht (so kreuzen sich ihre Wege nicht). */
    private void order(LivingEntity target, int now) {
        for (Iterator<Place> it = this.ring.iterator(); it.hasNext();) {
            Place place = it.next();
            if (!place.who.isAlive() || place.who.isRemoved() || now - place.seen > FORGET || now < place.seen || place.who.getTarget() != target) {
                it.remove();
            }
        }
        int n = this.ring.size();
        if (n == 0) {
            return;
        }
        double[] stands = new double[n];
        this.ring.sort(Comparator.comparingDouble(p -> Math.atan2(p.who.getZ() - target.getZ(), p.who.getX() - target.getX())));
        double sin = 0.0;
        double cos = 0.0;
        for (int i = 0; i < n; i++) {
            Place p = this.ring.get(i);
            stands[i] = Math.atan2(p.who.getZ() - target.getZ(), p.who.getX() - target.getX());
            // Um so viel müsste der ganze Kreis gedreht werden, damit dieser auf seinem Platz stünde; davon die Mitte
            double off = stands[i] - Mth.TWO_PI * i / n;
            sin += Math.sin(off);
            cos += Math.cos(off);
        }
        double turn = Math.atan2(sin, cos);
        // Zu zweit und zu dritt schließen sie den Kreis nicht ganz: Sie nehmen ihn in die Zange
        for (int i = 0; i < n; i++) {
            this.ring.get(i).angle = turn + Mth.TWO_PI * i / n;
        }
    }

    /** Sein Platz im Kreis: der Winkel um den Gegner. */
    double angle(RealmWarriorEntity who, LivingEntity target) {
        Place place = this.place(who);
        return place == null ? Math.atan2(who.getZ() - target.getZ(), who.getX() - target.getX()) : place.angle;
    }

    int fighters() {
        return this.ring.size();
    }

    /** So viele dürfen zugleich auf {@code target} einschlagen: gegen Spieler je nach Schwierigkeit, gegen alle anderen mehr. */
    static int limit(LivingEntity target) {
        if (!(target instanceof Player)) {
            return 4;
        }
        Difficulty difficulty = target.level().getDifficulty();
        return difficulty == Difficulty.HARD ? 3 : 2;
    }

    /** Darf er jetzt zuschlagen? Dann ist er für {@code ticks} Ticks an der Reihe. */
    boolean strike(RealmWarriorEntity who, LivingEntity target, int ticks) {
        int now = now(target);
        int busy = 0;
        Place mine = null;
        for (Place place : this.ring) {
            if (place.who == who) {
                mine = place;
            } else if (place.strikes > now && place.strikes < now + 400 && place.who.isAlive()) {
                busy++;
            }
        }
        if (busy >= limit(target) + (Minds.opening(target) ? 2 : 0)) {
            return false;
        }
        if (mine != null) {
            mine.strikes = now + ticks;
        }
        return true;
    }

    /** Sein Angriff ist vorbei (oder abgebrochen): Der Nächste ist an der Reihe. */
    void done(RealmWarriorEntity who) {
        Place place = this.place(who);
        if (place != null) {
            place.strikes = -1;
        }
    }

    /** Wie schnell sich der Gegner bewegt (Blöcke je Tick, geglättet). */
    Vec3 speed(LivingEntity target) {
        int now = now(target);
        int since = now - this.measured;
        if (since > 0 || since < 0) {
            Vec3 at = target.position();
            if (since > 0 && since <= 10) {
                Vec3 moved = at.subtract(this.last).scale(1.0 / since);
                this.speed = moved.lengthSqr() > 9.0 ? Vec3.ZERO : this.speed.lerp(moved, 0.35);
            } else {
                this.speed = Vec3.ZERO;
            }
            this.last = at;
            this.measured = now;
        }
        return this.speed;
    }
}
