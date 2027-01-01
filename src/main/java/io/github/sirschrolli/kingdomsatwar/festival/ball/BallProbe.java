package io.github.sirschrolli.kingdomsatwar.festival.ball;

import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Was Prüfungen und Vorführungen vom laufenden Ball wissen wollen. */
public final class BallProbe {
    private BallProbe() {}

    /** Die Gäste, Paar für Paar: erst der Herr, dann die Dame. */
    public static List<RevellerEntity> guests(UUID host) {
        BallNight night = Balls.night(host);
        return night == null ? List.of() : night.guests.stream().filter(guest -> !guest.gone).map(guest -> guest.who).toList();
    }

    public static @Nullable Realm realm(RevellerEntity who) {
        int bar = who.garb().indexOf('|');
        return bar < 0 ? null : io.github.sirschrolli.kingdomsatwar.war.RulerHead.byKey(who.garb().substring(0, bar)).realm();
    }

    public static boolean ask(ServerPlayer player, RevellerEntity who) {
        BallNight night = Balls.night(player.getUUID());
        BallNight.Guest guest = night == null ? null : night.guest(who);
        return guest != null && night.ask(player.level(), player, guest);
    }

    public static List<Realm.Trait> praise(RevellerEntity who) {
        for (ServerPlayer player : ((ServerLevel) who.level()).players()) {
            BallNight night = Balls.night(player.getUUID());
            BallNight.Guest guest = night == null ? null : night.guest(who);
            if (guest != null) {
                return guest.praise;
            }
        }
        return List.of();
    }

    /** Der laufende Tanz springt zu diesem Achtel (wer mittanzt, hat von Anfang an mitgetanzt). */
    public static void skip(ServerPlayer host, double beat) {
        BallNight night = Balls.night(host.getUUID());
        if (night != null) {
            night.skip(host.level(), beat);
        }
    }

    /** Beim wievielten Achtel der Tanz gerade ist (−1: Es wird nicht getanzt). */
    public static double beat(ServerPlayer host) {
        BallNight night = Balls.night(host.getUUID());
        return night == null || night.stage != BallNight.Stage.DANCE ? -1.0 : night.beat(host.level());
    }

    public static void bye(UUID host) {
        BallNight night = Balls.night(host);
        if (night != null) {
            night.bye();
        }
    }

    public static @Nullable RevellerEntity stranger(UUID host) {
        BallNight night = Balls.night(host);
        return night == null || night.trouble == null ? null : night.trouble.stranger();
    }

    public static List<RevellerEntity> quarrellers(UUID host) {
        BallNight night = Balls.night(host);
        return night == null || night.trouble == null ? List.of() : night.trouble.quarrellers().stream().map(guest -> guest.who).toList();
    }

    /** Wartet der Zwischenfall auf ein Wort des Gastgebers? */
    public static boolean offering(UUID host) {
        BallNight night = Balls.night(host);
        return night != null && night.trouble != null && night.trouble.offering();
    }

    public static boolean calm(UUID host) {
        BallNight night = Balls.night(host);
        return night == null || night.trouble == null;
    }

    /** Für Vorführungen: Hier stehen nur die, um die es geht. */
    public static void clear(ServerPlayer host, Vec3 center, double wide) {
        BallNight night = Balls.night(host.getUUID());
        if (night != null) {
            night.makeRoom(host.level(), center, wide);
        }
    }

    /** Alle Beteiligten stehen gleich da, wo es losgeht. */
    public static void hurryTrouble(ServerPlayer host) {
        BallNight night = Balls.night(host.getUUID());
        if (night != null && night.trouble != null) {
            night.trouble.hurry(host.level(), host);
        }
    }

    /** Wie viel Wohlwollen nach so vielen Tagen noch da ist. */
    public static int later(ServerLevel level, Realm realm, UUID player, int days) {
        return Goodwill.after(Goodwill.of(level, realm, player), days);
    }
}
