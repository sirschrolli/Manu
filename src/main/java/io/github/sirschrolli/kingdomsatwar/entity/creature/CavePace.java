package io.github.sirschrolli.kingdomsatwar.entity.creature;

import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Takt unter Tage (seit 1.1): Er zählt für einen Spieler, wie lange er in der Tiefe unterwegs ist, und würfelt, wann ihm etwas begegnet –
 * der Kobold ({@code KoboldBurrows}) oder die Mimik ({@code MimicLairs}). Der natürliche Spawn allein reicht dafür nicht: Unter all den
 * anderen Monstern, die unter der Erde leben dürfen, wären es ein, zwei im ganzen Umkreis von 128 Blöcken.
 *
 * <p>Wer sich nicht vom Fleck rührt (zehn Sekunden lang keine drei Blöcke), bei dem steht der Takt still: Am Ofen in der eigenen Halle
 * unter der Erde soll nicht alle paar Minuten ein Dieb auftauchen.
 */
public final class CavePace {
    private static final double STEP = 3.0;
    private static final int PATIENCE = 10;
    /** So viele Sekunden lang wird ein Platz gesucht, wenn es so weit ist (im engen Gang findet sich nicht gleich einer). */
    private static final int SEARCH = 15;
    /** So nahe (Blöcke) beieinander gilt man als gemeinsam unterwegs. */
    private static final double TOGETHER = 48.0;

    private final int settle;
    private final int check;
    private final int odds;
    private final int pause;
    private int walked;
    private int rest;
    private int awake;
    private int due;
    private @Nullable Vec3 anchor;

    /**
     * Alles in Sekunden: Erst nach {@code settle} unterwegs, dann alle {@code check} mit einer Aussicht von eins zu {@code odds}, danach
     * {@code pause} Ruhe. Im Mittel liegen {@code pause + check · odds} dazwischen.
     */
    public CavePace(int settle, int check, int odds, int pause) {
        this.settle = settle;
        this.check = check;
        this.odds = odds;
        this.pause = pause;
    }

    /** Jede Sekunde einmal: Soll ihm jetzt etwas begegnen? Gelingt es, gehört {@link #met()} gerufen. */
    public boolean second(boolean underground, Vec3 at, RandomSource random) {
        if (this.rest > 0) {
            this.rest--;
        }
        if (!underground) {
            this.walked = 0;
            this.due = 0;
            return false;
        }
        if (this.anchor == null || this.anchor.distanceToSqr(at) > STEP * STEP) {
            this.anchor = at;
            this.awake = PATIENCE;
        } else if (this.awake > 0) {
            this.awake--;
        }
        if (this.awake <= 0) {
            return false;
        }
        this.walked++;
        if (this.due > 0) {
            this.due--;
            return true;
        }
        if (this.walked < this.settle || this.rest > 0 || this.walked % this.check != 0 || random.nextInt(this.odds) != 0) {
            return false;
        }
        this.due = SEARCH - 1;
        return true;
    }

    /** Es ist ihm begegnet: Jetzt ist eine Weile Ruhe. */
    public void met() {
        this.due = 0;
        this.rest = this.pause;
    }

    /** Es ist {@code player} begegnet – und allen, die mit ihm unterwegs sind: Zu zweit kommt nicht doppelt so viel. */
    public static void met(Map<UUID, CavePace> paces, ServerPlayer player) {
        for (ServerPlayer other : player.level().players()) {
            CavePace pace = other.distanceToSqr(player) < TOGETHER * TOGETHER ? paces.get(other.getUUID()) : null;
            if (pace != null) {
                pace.met();
            }
        }
    }
}
