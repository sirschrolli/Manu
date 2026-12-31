package io.github.sirschrolli.kingdomsatwar.war.leaguer;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWagonEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Für Tests, Befehle und Vorführungen: an die Stellen der Belagerung, die sonst niemand von außen braucht. */
public final class LeaguerTestAccess {
    private LeaguerTestAccess() {}

    /** Eine Belagerung ohne Burg: Camp, Mitte und Tor liegen, wo man will. */
    public static Leaguer fake(ServerLevel level, Realm realm, ServerPlayer player, BlockPos camp, BlockPos castle, BlockPos gate, int reach) {
        Leaguer leaguer = new Leaguer(realm, player.getUUID());
        leaguer.camp = camp;
        leaguer.castle = castle;
        leaguer.gate = gate;
        leaguer.reach = reach;
        leaguer.began = Leaguers.clock(level);
        leaguer.last = leaguer.began;
        leaguer.full = Leaguers.larder(realm);
        leaguer.stores = leaguer.full;
        leaguer.dawn = Math.floorDiv(leaguer.began, Leaguers.DAY);
        leaguer.train = leaguer.began + 2 * Leaguers.DAY;
        leaguer.night = Math.floorDiv(leaguer.began, Leaguers.DAY);
        Leaguers.book(level).leaguers.add(leaguer);
        return leaguer;
    }

    /** Gleich hier, ohne Zelte und Soldaten. */
    public static @Nullable Leaguer begin(ServerLevel level, ServerPlayer player, BlockPos table) {
        RealmCastlePiece piece = Leaguers.castleNear(level, table);
        return piece == null ? null : Leaguers.begin(level, player, table, piece);
    }

    /** Eine Sekunde vergeht – und dazu so viele Tage (höchstens einer). */
    public static void pass(ServerLevel level, Leaguer leaguer, float days) {
        leaguer.last -= (long) (days * Leaguers.DAY);
        Leaguers.second(level, leaguer);
    }

    public static void stores(Leaguer leaguer, float stores) {
        leaguer.stores = stores;
    }

    /** Ein Nachschubzug an dieser Stelle ({@code at} {@code null}: dort, wo er herkäme). */
    public static @Nullable SiegeWagonEntity train(ServerLevel level, Leaguer leaguer, ServerPlayer player, @Nullable BlockPos at, float yaw) {
        return at == null ? SupplyTrains.send(level, leaguer, player) : SupplyTrains.load(level, leaguer, at, yaw);
    }

    public static List<RealmWarriorEntity> guards(ServerLevel level, Leaguer leaguer) {
        return SupplyTrains.men(level, leaguer);
    }

    public static int sortie(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        leaguer.night = Math.floorDiv(Leaguers.clock(level), Leaguers.DAY);
        return Sorties.send(level, leaguer, player);
    }

    public static List<RealmWarriorEntity> raiders(ServerLevel level, Leaguer leaguer) {
        return Sorties.men(level, leaguer);
    }

    /** Eine Sekunde des Ausfalls, als wäre es diese Tageszeit. */
    public static void night(ServerLevel level, Leaguer leaguer, ServerPlayer player, long time) {
        Sorties.run(level, leaguer, player, time);
    }

    public static boolean sallying(Leaguer leaguer) {
        return leaguer.sortie != null;
    }

    public static void flag(ServerLevel level, Leaguer leaguer, ServerPlayer player) {
        leaguer.stores = 0.0f;
        Leaguers.raise(level, leaguer, player);
    }

    public static @Nullable MessengerEntity herald(ServerLevel level, Leaguer leaguer) {
        return leaguer.herald != null && level.getEntity(leaguer.herald) instanceof MessengerEntity herald ? herald : null;
    }

    public static int cloth(Leaguer leaguer) {
        return leaguer.cloth.size();
    }

    public static int ransom(Realm realm) {
        return Leaguers.ransom(realm);
    }

    public static void lift(ServerLevel level, Leaguer leaguer) {
        Leaguers.close(level, leaguer);
    }
}
