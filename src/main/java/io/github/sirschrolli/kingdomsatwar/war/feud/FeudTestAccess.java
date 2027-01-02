package io.github.sirschrolli.kingdomsatwar.war.feud;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/** Für Tests und Vorführungen: an die Stellen des Reichskriegs, die sonst niemand von außen braucht. */
public final class FeudTestAccess {
    private FeudTestAccess() {}

    public static @Nullable MessengerEntity dispatch(ServerLevel level, Feud feud, int side, ServerPlayer player) {
        return Feuds.dispatch(level, feud, side, player);
    }

    /** Ein Streit, bei dem noch die Boten unterwegs sind. */
    public static Feud quarrel(ServerLevel level, Realm a, Realm b, BlockPos field) {
        Feud feud = Feuds.force(level, a, b, field, 0.0f);
        feud.stage = Feud.Stage.TENSION;
        feud.round = 0;
        feud.due = Feuds.clock(level) + 100_000L;
        return feud;
    }

    /** Ein Krieg zwischen diesen beiden Burgen, das Feld auf halbem Weg. */
    public static Feud between(ServerLevel level, io.github.sirschrolli.kingdomsatwar.war.RealmMap.Site one, io.github.sirschrolli.kingdomsatwar.war.RealmMap.Site two) {
        return Feuds.force(level, one.realm(), two.realm(), new BlockPos((one.x() + two.x()) / 2, 70, (one.z() + two.z()) / 2), 0.0f);
    }

    /** Der Stand der Dinge: Siege und Stufe ({@link Feud.Stage}). */
    public static void score(Feud feud, int winsA, int winsB, int stage) {
        feud.winsA = winsA;
        feud.winsB = winsB;
        feud.stage = Feud.Stage.values()[stage];
    }

    /** Die Hörner blasen gleich. */
    public static void hurry(ServerLevel level, Feud feud) {
        feud.due = Feuds.clock(level);
        feud.drawn = level.getGameTime() - 1000L;
    }

    /** In welchem Akt die Schlacht ist (MARCH, STAND, HAIL, STORM, FRAY). */
    public static String act(Feud feud) {
        return String.valueOf(BattleActs.act(feud));
    }

    /** Eine Seite ist so gut wie geschlagen. */
    public static void rout(ServerLevel level, Feud feud, int side, int left) {
        drain(feud);
        List<RealmWarriorEntity> men = FieldBattle.men(level, feud, side);
        for (int i = left; i < men.size(); i++) {
            men.get(i).damageCooldownTime = 0;
            men.get(i).hurtServer(level, level.damageSources().generic(), 100_000.0f);
        }
    }

    public static List<RealmWarriorEntity> men(ServerLevel level, Feud feud, int side) {
        return FieldBattle.men(level, feud, side);
    }

    public static int left(Feud feud, int side) {
        return side > 0 ? feud.leftA : feud.leftB;
    }

    /** Kein Nachschub mehr. */
    public static void drain(Feud feud) {
        feud.leftA = 0;
        feud.leftB = 0;
    }

    public static boolean charged(Feud feud) {
        return feud.charged;
    }

    public static int fallen(Feud feud) {
        return feud.fallenA + feud.fallenB;
    }

    public static int price(Feud feud, int side) {
        return Feuds.price(feud, side, false);
    }

    public static boolean take(ServerLevel level, Realm loser, Realm victor) {
        return Vassals.take(level, loser, victor);
    }

    public static int paint(ServerLevel level, BoundingBox box, Realm realm) {
        return Vassals.paint(level, box, realm);
    }

    public static void side(Feud feud, ServerPlayer player, int side) {
        feud.sides.put(player.getUUID(), side);
    }

    /** Er hat in diesem Krieg schon einmal mitgekämpft. */
    public static void helped(Feud feud, ServerPlayer player) {
        feud.helped.put(player.getUUID(), 1);
    }

    /** Der ganze Krieg ist entschieden. */
    public static void conclude(ServerLevel level, Feud feud, int winner) {
        Feuds.conclude(level, feud, winner);
    }

    public static Battlefields.@Nullable Field field(ServerLevel level, BlockPos center) {
        for (Battlefields.Field field : Feuds.book(level).fields) {
            if (field.center.distSqr(center) < 60.0 * 60.0) {
                return field;
            }
        }
        return null;
    }

    /** Hier wurde gerade gekämpft, und niemand sah zu. */
    public static Battlefields.Field fought(ServerLevel level, Realm a, Realm b, BlockPos center, int fallenA, int fallenB) {
        Battlefields.Field field = new Battlefields.Field(java.util.UUID.randomUUID(), center, a, b, 0.0f);
        field.since = Feuds.clock(level);
        field.fallenA = fallenA;
        field.fallenB = fallenB;
        field.unseen = true;
        Feuds.book(level).fields.add(field);
        Feuds.save(level);
        return field;
    }

    public static void own(ServerLevel level, Battlefields.Field field, ServerPlayer player, List<String> names) {
        field.own.put(player.getUUID(), new java.util.ArrayList<>(names));
    }

    public static int crows(ServerLevel level, Battlefields.Field field) {
        return Battlefields.flock(level, field).size();
    }

    public static void discardCrows(ServerLevel level, Battlefields.Field field) {
        Battlefields.flock(level, field).forEach(net.minecraft.world.entity.Entity::discard);
    }
}
