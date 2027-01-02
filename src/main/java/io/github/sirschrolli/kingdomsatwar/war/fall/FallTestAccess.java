package io.github.sirschrolli.kingdomsatwar.war.fall;

import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import net.minecraft.server.level.ServerLevel;

/** Zugang für Prüfungen und Vorführungen. */
public final class FallTestAccess {
    private FallTestAccess() {}

    public static Realm pretender(ServerLevel level, Realm old) {
        return Successions.pretender(level, old);
    }

    public static Successions.Book book(ServerLevel level) {
        return Successions.book(level);
    }

    public static int saved() {
        return Hold.SAVED;
    }

    public static void day(ServerLevel level, long today) {
        Hold.day(level, today);
    }

    /** Der neue Herrscher hält gleich jetzt Einzug in dieser Burg. */
    public static boolean enter(ServerLevel level, RealmCastlePiece piece, Realm old, Realm now) {
        return Takeover.begin(level, piece, old, now);
    }
}
