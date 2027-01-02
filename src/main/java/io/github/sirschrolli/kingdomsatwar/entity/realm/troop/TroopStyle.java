package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.EnumMap;
import java.util.Map;

/**
 * Wie eine Rolle kämpft (seit 2.0).
 *
 * @param kind     Kampfart: welche Bewegungen sie hat ({@link TroopTimes})
 * @param way      was sie im Kampf will
 * @param distance der Abstand (Blöcke), den ihre Waffe braucht
 * @param run      Tempo, mit dem sie heranläuft (Faktor für die Wegfindung)
 * @param guard    wie oft sie einen Schlag von vorn auffängt (0 bis 1)
 * @param poise    Standfestigkeit: so viel Schaden kurz hintereinander, dann taumelt sie
 * @param tempo    Faktor auf die Atempausen zwischen zwei Angriffen (kleiner: schneller)
 * @param courage  Mut (0 bis 1): Wer wenig hat, zieht sich verwundet eher zurück; ab 1 weicht er nie
 */
public record TroopStyle(String kind, Way way, double distance, double run, float guard, float poise, float tempo, float courage) {
    public enum Way {
        /** Geht heran und kämpft Mann gegen Mann. */
        LINE,
        /** Bogen und Armbrust: hält Abstand und braucht freie Schussbahn. */
        SHOOTER,
        /** Wirft im Bogen über die eigenen Leute hinweg. */
        THROWER,
        /** Bleibt hinter den eigenen Leuten und hilft ihnen. */
        SUPPORT,
        /** Schleicht sich in den Rücken des Feindes. */
        SNEAK,
        /** Reitet Angriffe: Anlauf, Stoß, vorbei, wenden. */
        RIDER,
        /** Umkreist den Feind im Sattel und schießt. */
        SKIRMISHER,
        /** Schießt vom Rücken seines Drachen; wohin es geht, entscheidet der. */
        SKY
    }

    private static final Map<WarriorRole, TroopStyle> ALL;

    static {
        Map<WarriorRole, TroopStyle> all = new EnumMap<>(WarriorRole.class);
        put(all, WarriorRole.FOOTMAN, "sword", Way.LINE, 1.95, 1.12, 0.45f, 18.0f, 0.88f, 0.5f);
        put(all, WarriorRole.KNIGHT, "sword", Way.LINE, 1.95, 1.12, 0.52f, 36.0f, 0.9f, 0.9f);
        put(all, WarriorRole.CAPTAIN, "long", Way.LINE, 2.25, 1.15, 0.42f, 46.0f, 0.8f, 1.0f);
        put(all, WarriorRole.PIKEMAN, "pike", Way.LINE, 3.5, 1.05, 0.0f, 18.0f, 1.05f, 0.6f);
        put(all, WarriorRole.GREATSWORD, "great", Way.LINE, 2.8, 1.15, 0.28f, 32.0f, 1.0f, 0.9f);
        put(all, WarriorRole.HALBERDIER, "halberd", Way.LINE, 2.55, 1.1, 0.30f, 26.0f, 1.0f, 0.7f);
        put(all, WarriorRole.GUARD, "halberd", Way.LINE, 2.55, 1.15, 0.45f, 48.0f, 0.85f, 1.0f);
        put(all, WarriorRole.BERSERKER, "axes", Way.LINE, 1.6, 1.25, 0.12f, 44.0f, 0.75f, 1.0f);
        put(all, WarriorRole.SCOUT, "scout", Way.LINE, 1.7, 1.2, 0.35f, 12.0f, 1.0f, 0.2f);
        put(all, WarriorRole.ASSASSIN, "knives", Way.SNEAK, 1.45, 1.2, 0.35f, 16.0f, 0.9f, 0.5f);
        put(all, WarriorRole.ARCHER, "bow", Way.SHOOTER, 14.0, 1.1, 0.0f, 12.0f, 1.0f, 0.4f);
        put(all, WarriorRole.LONGBOWMAN, "bow", Way.SHOOTER, 20.0, 1.1, 0.0f, 14.0f, 1.0f, 0.4f);
        put(all, WarriorRole.CROSSBOWMAN, "xbow", Way.SHOOTER, 14.0, 1.1, 0.0f, 16.0f, 1.0f, 0.5f);
        put(all, WarriorRole.PAVISIER, "xbow", Way.SHOOTER, 15.0, 1.05, 0.0f, 18.0f, 1.0f, 0.6f);
        put(all, WarriorRole.DRAGONHUNTER, "xbow", Way.SHOOTER, 16.0, 1.15, 0.0f, 28.0f, 0.9f, 1.0f);
        put(all, WarriorRole.FIREPOT, "pot", Way.THROWER, 10.0, 1.1, 0.0f, 14.0f, 1.0f, 0.4f);
        put(all, WarriorRole.BATTLEMAGE, "staff", Way.THROWER, 12.0, 1.1, 0.0f, 20.0f, 1.0f, 0.7f);
        put(all, WarriorRole.HEALER, "heal", Way.SUPPORT, 9.0, 1.2, 0.0f, 12.0f, 1.0f, 0.3f);
        put(all, WarriorRole.DRUMMER, "drum", Way.SUPPORT, 9.0, 1.1, 0.0f, 14.0f, 1.0f, 0.4f);
        put(all, WarriorRole.BANNERMAN, "banner", Way.SUPPORT, 4.5, 1.1, 0.0f, 30.0f, 1.0f, 1.0f);
        put(all, WarriorRole.LANCER, "rider", Way.RIDER, 3.2, 1.2, 0.0f, 40.0f, 1.0f, 0.9f);
        put(all, WarriorRole.HORSE_ARCHER, "riderbow", Way.SKIRMISHER, 12.0, 1.2, 0.0f, 20.0f, 1.0f, 0.6f);
        put(all, WarriorRole.DRAGON_RIDER, "riderbow", Way.SKY, 20.0, 1.2, 0.0f, 60.0f, 0.9f, 1.0f);
        ALL = Map.copyOf(all);
    }

    private static void put(Map<WarriorRole, TroopStyle> all, WarriorRole role, String kind, Way way, double distance, double run, float guard, float poise, float tempo,
            float courage) {
        all.put(role, new TroopStyle(kind, way, distance, run, guard, poise, tempo, courage));
    }

    /** Ein Hauptmann mit dieser Waffe (Teil 10): Reichweite und Schritt seiner Truppe, aber zäher und wachsamer. */
    public static TroopStyle captain(io.github.sirschrolli.kingdomsatwar.war.captain.CaptainKit kit) {
        TroopStyle own = of(WarriorRole.CAPTAIN);
        TroopStyle like = of(kit.like());
        return new TroopStyle(like.kind, Way.LINE, like.distance, Math.max(own.run, like.run), Math.max(own.guard - 0.06f, like.guard), Math.max(own.poise, like.poise), own.tempo, 1.0f);
    }

    /** Wie {@code role} kämpft (die Herrscher haben ihre eigene Art, siehe RealmLordEntity). */
    public static TroopStyle of(WarriorRole role) {
        return ALL.getOrDefault(role, ALL.get(WarriorRole.FOOTMAN));
    }
}
