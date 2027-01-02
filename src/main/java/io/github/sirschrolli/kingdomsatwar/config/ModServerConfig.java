package io.github.sirschrolli.kingdomsatwar.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Einstellungen der Welt bzw. des Servers (im Weltordner unter {@code serverconfig}); der Server gibt sie an alle Spieler weiter.
 */
public final class ModServerConfig {
    public static final ModConfigSpec SPEC;
    /** Wie viele Soldaten ein Spieler höchstens anwerben kann. */
    public static final ModConfigSpec.IntValue ARMY_LIMIT;
    /** Wie oft man mit einem Bürger handeln kann, bevor sein Laden Pause macht. */
    public static final ModConfigSpec.IntValue TRADES_BEFORE_PAUSE;
    /** Wie lange die Pause dauert (Minuten Echtzeit). */
    public static final ModConfigSpec.IntValue TRADE_PAUSE_MINUTES;
    /** Zerschlagen Belagerungswaffen Blöcke (Mauern, Tore)? */
    public static final ModConfigSpec.BooleanValue SIEGE_BLOCK_DAMAGE;
    /** Schicken Reiche, mit denen man im Krieg liegt, Heerhaufen gegen die eigene Siedlung? */
    public static final ModConfigSpec.BooleanValue REALM_RAIDS;
    /** So viele Spieltage vergehen mindestens zwischen zwei Heerhaufen eines Reichs. */
    public static final ModConfigSpec.IntValue RAID_INTERVAL_DAYS;
    public static final ModConfigSpec.IntValue DRAGON_RAID_DAYS;
    /** Sprechen die eigenen Truppen (Anwerben, Befehle, Angriff, Sieg)? Seit 0.79 aus. */
    public static final ModConfigSpec.BooleanValue SOLDIER_VOICES;
    /**
     * Neue Welten im Vampir-Modus (seit 2.0; für Server, deren Welt nicht im Fenster „Welt erstellen“ entsteht): gilt nur beim
     * ersten Start einer Welt, danach hält die Welt ihren Modus fest.
     */
    public static final ModConfigSpec.BooleanValue VAMPIRE_MODE_FOR_NEW_WORLDS;
    /** Öffnet sich jeder Abschnitt der Geschichte erst, wenn der davor geschafft ist (seit 1.0 Beta 17)? */
    public static final ModConfigSpec.BooleanValue STORY_IN_ORDER;
    /** Werden Bosse und Ereignisse angekündigt (seit 2.0 von Haus aus nicht, {@link io.github.sirschrolli.kingdomsatwar.world.Tidings})? */
    public static final ModConfigSpec.BooleanValue ANNOUNCEMENTS;
    /** So viele Chunks freies Land liegen mindestens zwischen zwei Bauwerken (seit 1.0 Beta 17); 0: keine Rücksicht aufeinander. */
    public static final ModConfigSpec.IntValue STRUCTURE_GAP;
    /** Mehrspieler: Wer fällt, liegt erst am Boden, und ein Mitspieler kann ihm aufhelfen (seit 1.0 Beta 17). */
    public static final ModConfigSpec.BooleanValue HELP_UP;
    /** Eigener Server: Der erste Spieler einer frischen Welt darf wählen, ob er auf Freunde wartet (seit 1.0 Beta 17). */
    public static final ModConfigSpec.BooleanValue ASK_FIRST_PLAYER;
    /** Wird am Lagerfeuer noch Essen gar (seit 1.1 von Haus aus nicht – gekocht wird an den Kochstellen)? */
    public static final ModConfigSpec.BooleanValue CAMPFIRE_COOKS_FOOD;
    /** Klügere Monster (seit 2.0): Sinne, Suchen, Lauern, Umzingeln, Dazulernen. */
    public static final ModConfigSpec.BooleanValue CLEVER_MONSTERS;
    /** So viele Tage dauert eine Jahreszeit (seit 1.1; vorher waren es immer acht). */
    public static final ModConfigSpec.IntValue SEASON_DAYS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ARMY_LIMIT = builder
                .comment("Wie viele Soldaten ein Spieler höchstens gleichzeitig anwerben kann.")
                .translation("kingdomsatwar.configuration.armyLimit")
                .defineInRange("armyLimit", 32, 1, 256);
        TRADES_BEFORE_PAUSE = builder
                .comment("Wie oft man mit einem Bürger handeln kann, bevor sein Laden eine Pause macht.")
                .translation("kingdomsatwar.configuration.tradesBeforePause")
                .defineInRange("tradesBeforePause", 16, 1, 1000);
        TRADE_PAUSE_MINUTES = builder
                .comment("Wie lange (Minuten Echtzeit) ein Laden nach Erreichen der Handelsgrenze geschlossen bleibt.")
                .translation("kingdomsatwar.configuration.tradePauseMinutes")
                .defineInRange("tradePauseMinutes", 180, 0, 10_080);
        SIEGE_BLOCK_DAMAGE = builder
                .comment("Belagerungswaffen zerschlagen Mauern, Tore und Türen (nie in Siedlungen, am Siegelkreis oder am Reichsbanner).")
                .translation("kingdomsatwar.configuration.siegeBlockDamage")
                .define("siegeBlockDamage", true);
        REALM_RAIDS = builder
                .comment("Reiche, mit denen ein Spieler im Krieg liegt, schicken Heerhaufen gegen seine Siedlung (nur, wenn er dort ist).")
                .translation("kingdomsatwar.configuration.realmRaids")
                .define("realmRaids", true);
        RAID_INTERVAL_DAYS = builder
                .comment("So viele Spieltage vergehen mindestens zwischen zwei Heerhaufen desselben Reichs.")
                .translation("kingdomsatwar.configuration.raidIntervalDays")
                .defineInRange("raidIntervalDays", 3, 1, 30);
        DRAGON_RAID_DAYS = builder
                .comment("So viele Spieltage ruht ein wilder Drache mindestens zwischen zwei Raubzügen gegen ein Dorf oder eine Siedlung (0: Sie kommen nie).")
                .translation("kingdomsatwar.configuration.dragonRaidDays")
                .defineInRange("dragonRaidDays", 6, 0, 100);
        SOLDIER_VOICES = builder
                .comment("Die eigenen Truppen sprechen (beim Anwerben, bei Befehlen, im Angriff, nach dem Sieg). Seit 0.79 aus: Sie salutieren und kämpfen stumm.")
                .translation("kingdomsatwar.configuration.soldierVoices")
                .define("soldierVoices", false);
        VAMPIRE_MODE_FOR_NEW_WORLDS = builder
                .comment("Neue Welten im Vampir-Modus: nachts jagen Vampire, und wen sie töten, der wird selbst einer. Gilt nur beim ersten Start einer Welt.")
                .translation("kingdomsatwar.configuration.vampireModeForNewWorlds")
                .define("vampireModeForNewWorlds", false);
        STORY_IN_ORDER = builder
                .comment("Die Geschichte geht der Reihe nach: Drachen erwachen erst, wenn der Siegelkreis gefunden ist, gekrönt wird erst nach Nyxars Fall,",
                        "die Leere öffnet sich erst nach der Krönung, und der Schöpfer kommt erst, wenn der Weltenfresser besiegt ist.")
                .translation("kingdomsatwar.configuration.storyInOrder")
                .define("storyInOrder", true);
        ANNOUNCEMENTS = builder
                .comment("Bosse und Ereignisse (Blutmond, Finsternis, Feste, Jahrmärkte, Vulkane, Schlachten der Reiche …) werden im Chat und mit großen Titeln angekündigt.",
                        "Aus: Alles geschieht still; nur ein Angriff auf die eigene Siedlung und der Name eines Bosses beim Kampfbeginn werden gemeldet.")
                .translation("kingdomsatwar.configuration.announcements")
                .define("announcements", false);
        STRUCTURE_GAP = builder
                .comment("So viele Chunks freies Land liegen mindestens zwischen den Rändern zweier Bauwerke (1 Chunk = 16 Blöcke). 0: Bauwerke nehmen",
                        "keine Rücksicht aufeinander, wie in Minecraft. Gilt für Gegenden, die noch niemand betreten hat.")
                .translation("kingdomsatwar.configuration.structureGap")
                .defineInRange("structureGap", 5, 0, 16);
        HELP_UP = builder
                .comment("Mehrspieler: Wer fällt, während ein Mitspieler in der Nähe ist, liegt erst eine halbe Minute am Boden; der andere kann ihm aufhelfen.")
                .translation("kingdomsatwar.configuration.helpUp")
                .define("helpUp", true);
        ASK_FIRST_PLAYER = builder
                .comment("Eigener Server: In einer frischen Welt treffen sich alle zuerst im Warteraum und starten gemeinsam. Gastgeber ist, wer zuerst",
                        "da war, oder wer den Server verwaltet (op). Aus: Alle legen gleich los, wenn sie kommen.")
                .translation("kingdomsatwar.configuration.askFirstPlayer")
                .define("askFirstPlayer", true);
        CAMPFIRE_COOKS_FOOD = builder
                .comment("Am Lagerfeuer wird Essen gar wie in Minecraft. Aus: Gekocht wird nur an Herd, Grill, Steinofen und den anderen Kochtischen.",
                        "Gilt nach /reload oder beim nächsten Start.")
                .translation("kingdomsatwar.configuration.campfireCooksFood")
                .define("campfireCooksFood", false);
        CLEVER_MONSTERS = builder
                .comment("Monster hören, sehen Licht, riechen Blut und folgen Spuren, suchen und lauern, umzingeln den Spieler und stellen sich im Kampf auf ihn",
                        "ein. Aus: Sie verhalten sich wie in Minecraft. Gilt für Monster, die danach geladen werden.")
                .translation("kingdomsatwar.configuration.cleverMonsters")
                .define("cleverMonsters", true);
        SEASON_DAYS = builder
                .comment("So viele Tage dauert eine Jahreszeit (ein Jahr hat vier). Beim Ändern springt nichts: Die laufende Jahreszeit geht an derselben",
                        "Stelle weiter.")
                .translation("kingdomsatwar.configuration.seasonDays")
                .defineInRange("seasonDays", 32, 4, 120);
        SPEC = builder.build();
    }

    private ModServerConfig() {}
}
