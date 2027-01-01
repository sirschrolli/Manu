package io.github.sirschrolli.kingdomsatwar.war.holding;

import io.github.sirschrolli.kingdomsatwar.network.HoldingViewPayload;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** Für Spieltests und Vorführungen: Tage vergehen lassen, einen Aufstand ausrufen, nachsehen, wer wo steht. */
public final class HoldingTestAccess {
    private HoldingTestAccess() {}

    /** Die Burg dieses Reichs gehört dem Spieler, als hätte er sie eben erobert. */
    public static Holding own(ServerLevel level, ServerPlayer player, Realm realm) {
        RealmState state = RealmState.of(level);
        state.conquer(realm, player.getUUID(), level.getGameTime());
        return Holdings.take(level, realm, player.getUUID());
    }

    public static void mood(Holding holding, int mood) {
        holding.mood(mood);
    }

    public static void coffers(Holding holding, int coins) {
        holding.coffers = coins;
    }

    public static void plot(Holding holding, long day) {
        holding.plot = day;
    }

    /** So viele Tage vergehen auf einmal. */
    public static void days(ServerLevel level, Holding holding, int days) {
        holding.day = Holdings.day(level) - days;
        Holdings.newDay(level, holding, Holdings.day(level));
    }

    public static @Nullable Component order(ServerLevel level, Holding holding, ServerPlayer player, int order, int value) {
        return holding.risen && order != Holdings.YIELD ? Component.empty() : Holdings.obey(level, holding, player, order, value);
    }

    public static HoldingViewPayload view(ServerLevel level, Holding holding, ServerPlayer player) {
        return Holdings.view(level, holding, player);
    }

    public static void settle(ServerLevel level, Holding holding, RealmCastlePiece piece) {
        Holdings.settle(level, holding, piece);
    }

    public static int muster(ServerLevel level, Holding holding, RealmCastlePiece piece) {
        return Holdings.muster(level, holding, piece);
    }

    public static @Nullable Entity steward(ServerLevel level, Holding holding) {
        return holding.body == null ? null : level.getEntity(holding.body);
    }

    public static List<UUID> men(Holding holding) {
        return List.copyOf(holding.men);
    }

    public static List<UUID> rebels(Holding holding) {
        return List.copyOf(holding.rebels);
    }

    public static @Nullable UUID head(Holding holding) {
        return holding.head;
    }

    public static void rise(ServerLevel level, Holding holding, boolean led) {
        Uprisings.rise(level, holding, led);
    }

    public static void place(ServerLevel level, Holding holding, RealmCastlePiece piece) {
        Uprisings.place(level, holding, piece);
    }

    /** Eine Sekunde im Aufstand; {@code left}: So viel Zeit bleibt danach noch (−1: wie es kommt). */
    public static void second(ServerLevel level, Holding holding, ServerPlayer owner, int left) {
        if (left >= 0) {
            holding.left = left;
        }
        Uprisings.second(level, holding, owner);
    }

    /** Nachzählen, wer noch steht (ohne dass die Burg wirklich geladen sein muss); sind alle besiegt, ist es vorbei. */
    public static void count(ServerLevel level, Holding holding, ServerPlayer owner, RealmCastlePiece piece) {
        Uprisings.reckon(level, holding, owner, piece);
    }

    /** Ein einzelner Bauer, der sich hier erhebt. */
    public static @Nullable InsurgentEntity peasant(ServerLevel level, Holding holding, BlockPos at) {
        InsurgentEntity one = io.github.sirschrolli.kingdomsatwar.registry.Envoys.INSURGENT.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        if (one == null) {
            return null;
        }
        one.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        one.rise(holding.realm, holding.owner, at);
        level.addFreshEntity(one);
        holding.rebels.add(one.getUUID());
        return one;
    }

    /** Er gibt auf (für die Vorführung). */
    public static void surrender(InsurgentEntity one) {
        if (one.level() instanceof ServerLevel level) {
            one.surrender(level, null);
        }
    }

    public static boolean known(ServerLevel level, Holding holding) {
        return Holdings.all(level).contains(holding);
    }
}
