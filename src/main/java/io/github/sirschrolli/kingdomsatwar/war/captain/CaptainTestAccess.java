package io.github.sirschrolli.kingdomsatwar.war.captain;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/** Was Tests und Vorführungen von den Hauptleuten brauchen (im Spiel benutzt es niemand). */
public final class CaptainTestAccess {
    private CaptainTestAccess() {}

    /** Ein bestimmter Hauptmann, sofort in diesem Lebewesen. */
    public static Captain put(ServerLevel level, RealmWarriorEntity warrior, String name, boolean female, Quirk quirk, Flaw flaw, CaptainKit kit, int rank, int scars, int face) {
        Captain captain = new Captain(UUID.randomUUID(), warrior.realm(), name, female, quirk, flaw, kit, face);
        captain.level = rank;
        captain.scars = scars;
        captain.status = Captain.Status.FIELD;
        captain.bearer = warrior.getUUID();
        Captains.book(level).all.add(captain);
        warrior.lead(level, captain);
        return captain;
    }

    /** Als wären seine Wunden schon geheilt. */
    public static void heal(ServerLevel level, Captain captain) {
        captain.until = level.getGameTime();
        Captains.pass(level);
    }

    public static void forget(ServerLevel level, Captain captain) {
        Captains.book(level).all.remove(captain);
        Captains.book(level).vacant.remove(captain.realm.id());
        Captains.save(level);
    }

    public static Captain.Memory memory(Captain captain, UUID player) {
        return captain.memory(player);
    }

    public static void fill(ServerLevel level, Realm realm) {
        Captains.fill(level, realm, level.getRandom());
    }
}
