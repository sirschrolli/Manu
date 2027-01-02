package io.github.sirschrolli.kingdomsatwar.world.music;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Die Musik der Kämpfe (seit 4.0.11): Welcher Boss welches Kampfthema hat. Der Client erkennt den Boss an seiner Bossleiste
 * ({@code boss.kingdomsatwar.<boss>}, bei den Mini-Bossen {@code boss.kingdomsatwar.<art>.named}, beim Herrscher eines Reichs
 * {@code entity.kingdomsatwar.realm_warrior.of}). Jedes Thema hat zwei Stufen: Stufe 1, solange der Boss mehr als die Hälfte
 * seines Lebens hat, Stufe 2 darunter (und dabei bleibt es). Verschwindet die Leiste, nachdem der Boss fast besiegt war, endet die
 * Musik mit dem Siegesklang. Die Stücke entstehen mit {@code tools/audio/battle_music.py}; Schrolli der Schöpfer behält seine
 * eigene Musik.
 */
public final class BattleThemes {
    /** Die Themen (Teil des Namens der Stücke: {@code music.battle_<thema>_<stufe>}). */
    public static final List<String> THEMES = List.of("dragon", "magic", "beast", "dark", "warrior", "royal", "glass");
    /** Unter diesem Anteil seines Lebens kämpft der Boss in Stufe 2. */
    public static final float STAGE_TWO = 0.5f;
    /** Verschwindet die Leiste unter diesem Anteil, ist der Boss gefallen: der Siegesklang. */
    public static final float FALLEN = 0.12f;
    public static final String VICTORY = "music.victory";

    private static final Map<String, String> BOSSES = new HashMap<>();
    private static final Map<String, String> MINI_BOSSES = new HashMap<>();

    static {
        put(BOSSES, "dragon", "fire", "ice", "lightning", "nature", "earth", "water", "shadow");
        put(BOSSES, "magic", "mage_fire", "mage_ice", "mage_lightning", "mage_nature", "mage_earth", "mage_water", "mystic",
                "sea_witch", "ignara", "star", "dungeon_master");
        put(BOSSES, "beast", "world_eater", "kraken", "reef", "quetzara", "moth", "star_weaver", "keeper", "anni", "anni2");
        put(BOSSES, "dark", "phasmor", "sordin", "soul_shepherd", "void", "magpie");
        put(BOSSES, "warrior", "forge", "robber_knight", "ventor", "hour_warden");
        put(BOSSES, "warrior", "arena_baecker", "arena_kessel", "arena_netz", "arena_fuchs", "arena_eber", "arena_nord", "arena_turm", "arena_fecht", "arena_loewe");       // seit 2.0
        put(BOSSES, "royal", "ruler_harald", "ruler_morwen", "ruler_kasimir", "ruler_ansgar");       // seit 2.0: Krone und Klinge
        put(BOSSES, "glass", "iridia_raupe", "iridia_kokon", "iridia");       // seit 2.0: der gläserne Walzer
        put(MINI_BOSSES, "beast", "brood_mother", "chorus_warden", "cyclops", "fungal_colossus", "jackal_warden", "keeper", "minotaur",
                "moth", "mycelium_mother", "spider_queen", "star_weaver", "thorn_queen", "troll_father", "anni", "anni2", "urkriecher");
        put(MINI_BOSSES, "dark", "chain_lord", "crypt_king", "ghost_captain", "necromancer", "sand_pharaoh", "shadow_archivist",
                "soul_shepherd", "void_keeper", "wild_huntsman");
        put(MINI_BOSSES, "magic", "rune_warden", "sea_witch");
        // seit 2.0: die Herrscher der kleineren Reiche nach ihrem Rang (ihre Leiste trägt ihren Namen)
        put(MINI_BOSSES, "royal", "ruler_barony", "ruler_county", "ruler_march", "ruler_principality", "ruler_duchy", "ruler_kingdom");
        put(MINI_BOSSES, "dragon", "wild_fire", "wild_ice", "wild_lightning", "wild_nature", "wild_earth", "wild_water");       // seit 2.0
        put(MINI_BOSSES, "warrior", "brass_sentinel", "clockmaker", "gorrak", "hour_warden", "spider_knight");
    }

    private BattleThemes() {}

    private static void put(Map<String, String> map, String theme, String... bosses) {
        for (String boss : bosses) {
            map.put(boss, theme);
        }
    }

    /** Bosse mit eigener Musik (sie bekommen keine Kampfmusik): Schrolli der Schöpfer in allen Gestalten. */
    public static boolean ownMusic(String boss) {
        return boss.startsWith("schrolli");
    }

    /** Das Thema zum Übersetzungsschlüssel einer Bossleiste, sonst {@code null} (fremde Leisten, Wettbewerbe, Überfälle …). */
    public static @Nullable String themeOf(@Nullable String barKey) {
        if (barKey == null) {
            return null;
        }
        if (barKey.equals("entity.kingdomsatwar.realm_warrior.of")) {
            return "warrior";
        }
        String prefix = "boss.kingdomsatwar.";
        if (!barKey.startsWith(prefix)) {
            return null;
        }
        String rest = barKey.substring(prefix.length());
        if (rest.endsWith(".named")) {
            return MINI_BOSSES.get(rest.substring(0, rest.length() - ".named".length()));
        }
        return BOSSES.get(rest);
    }

    /** Alle Bosse und Mini-Bosse mit Kampfmusik (für den Test). */
    public static Map<String, String> bosses() {
        return Map.copyOf(BOSSES);
    }

    public static Map<String, String> miniBosses() {
        return Map.copyOf(MINI_BOSSES);
    }

    /** Die Stufe nach dem Anteil des Lebens. */
    public static int stage(float progress) {
        return progress < STAGE_TWO ? 2 : 1;
    }

    /** Die Stufe zu einer Bossleiste: Iridia spielt als Raupe und als Puppe die erste, als Falter die zweite; bei allen anderen entscheidet ihre Kraft. */
    public static int stage(@Nullable String barKey, float progress) {
        if (barKey != null && barKey.startsWith("boss.kingdomsatwar.iridia")) {
            return barKey.equals("boss.kingdomsatwar.iridia") ? 2 : 1;
        }
        return stage(progress);
    }

    /** Das Stück (Klangereignis ohne Namensraum). */
    public static String piece(String theme, int stage) {
        return "music.battle_" + theme + "_" + stage;
    }

    /** Alle Stücke der Kämpfe samt Siegesklang. */
    public static List<String> pieces() {
        List<String> out = new java.util.ArrayList<>();
        for (String theme : THEMES) {
            out.add(piece(theme, 1));
            out.add(piece(theme, 2));
        }
        out.add(VICTORY);
        return out;
    }

    /** Ist dieses Klangereignis (Pfad) eines der Stücke der Kämpfe? */
    public static boolean isPiece(String path) {
        return path.startsWith("music.battle_") || path.equals(VICTORY);
    }
}
