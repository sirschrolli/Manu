package io.github.sirschrolli.kingdomsatwar.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Einstellungen, die nur das eigene Spiel betreffen (Mods → Kingdoms at War → Konfiguration,
 * Datei {@code config/kingdomsatwar-client.toml}).
 */
public final class ModClientConfig {
    public static final ModConfigSpec SPEC;
    /** Erzähl-Intro beim ersten Betreten einer Welt zeigen. */
    public static final ModConfigSpec.BooleanValue SHOW_INTRO;
    /** Die Stimme des Erzählers zu den Kapiteln der Geschichte abspielen. */
    /** Der Erzähler meldet sich auch abseits der Geschichte: besondere Augenblicke und Bosse (seit 1.0 Beta 17). */
    public static final ModConfigSpec.BooleanValue NARRATOR_MOMENTS;
    /** Wie Spinnen aussehen: detailliert, klassisch (Minecraft) oder – im Arachnophobie-Modus – als Mooslinge. */
    public static final ModConfigSpec.EnumValue<SpiderLook> SPIDER_LOOK;
    /** Die Klangwelten der Biome (Wind, Laub, Vögel, Brandung …) abspielen. */
    public static final ModConfigSpec.BooleanValue BIOME_AMBIENCE;
    /** Wie laut die Klangwelten der Biome sind (Prozent). */
    public static final ModConfigSpec.IntValue BIOME_AMBIENCE_VOLUME;
    /** Ab 21 Herzen die Lebensleiste als eine Reihe in farbigen Schichten zeigen (sonst stapelt Minecraft die Reihen). */
    public static final ModConfigSpec.BooleanValue HERO_HEARTS;
    /** Die eigenen Musikstücke der Welten im Wechsel mit der Musik von Minecraft spielen (seit 4.0.10). */
    public static final ModConfigSpec.BooleanValue WORLD_MUSIC;
    /** Kampfmusik bei den Bossen der Mod, mit Siegesklang (seit 4.0.11). */
    public static final ModConfigSpec.BooleanValue BATTLE_MUSIC;
    /** Raumklang: Geräusche aus ihrer Richtung, Nachhall je Raum, dumpf hinter Wänden und unter Wasser (seit 1.0 Beta 17). */
    public static final ModConfigSpec.BooleanValue SPATIAL_SOUND;
    /** Mit Kopfhörern (Kopfmodell) oder über Lautsprecher (links und rechts)? (seit 2.0) */
    public static final ModConfigSpec.BooleanValue HEADPHONES;
    /** Unheimliche Klänge in Höhlen, Dungeons, unter Wasser und in fremden Welten (seit 2.0). */
    public static final ModConfigSpec.BooleanValue CAVE_SCARES;
    /** Die Zeichen über den Köpfen der Monster (seit 2.0). */
    public static final ModConfigSpec.BooleanValue MONSTER_SIGNS;
    /** Neue Bewegungen der Spieler: Gang, Kampf, Reiten … (seit 2.0). */
    public static final ModConfigSpec.BooleanValue HERO_MOVES;
    /** … und dieselben Hiebe aus der eigenen Sicht, mit den Händen an der Waffe. */
    public static final ModConfigSpec.BooleanValue HERO_HANDS;
    public static final ModConfigSpec.BooleanValue ARMOR_BREAKS;
    public static final ModConfigSpec.BooleanValue SLOW_MOTION;
    /** Ob die Mod den Raumklang schon einmal eingeschaltet hat (danach entscheidet nur noch der Spieler). */
    public static final ModConfigSpec.BooleanValue SPATIAL_SOUND_SET;

    /** Aussehen der Spinnen. */
    public enum SpiderLook implements net.neoforged.neoforge.common.TranslatableEnum {
        /** Das eigene, lebensechte Modell der Mod. */
        DETAILED,
        /** Das schlichte Standard-Aussehen von Minecraft. */
        CLASSIC,
        /**
         * Arachnophobie-Modus: statt aller Spinnen der Mod (auch der besonderen) Geckos und Echsen, jede Art eine andere. (Bis Version 1 waren es runde Moosbälle, die
         * Mooslinge; der Name bleibt, damit alte Einstellungen weiter gelten.)
         */
        MOOSLING;

        @Override
        public net.minecraft.network.chat.Component getTranslatedName() {
            return net.minecraft.network.chat.Component.translatable("kingdomsatwar.configuration.spiderLook." + this.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    /** Geckos und Echsen statt Spinnen? */
    public static boolean lizards() {
        return SPIDER_LOOK.get() == SpiderLook.MOOSLING;
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        SHOW_INTRO = builder
                .comment("Zeigt beim ersten Betreten einer Welt das Erzähl-Intro (jederzeit wieder mit /kaw intro).")
                .translation("kingdomsatwar.configuration.showIntro")
                .define("showIntro", true);
        NARRATOR_MOMENTS = builder
                .comment("Der Erzähler meldet sich auch abseits der Kapitel: beim Erwachen der Bosse, zum ersten Mal in einer anderen Welt,"
                        + " wenn die eigene Siedlung wächst … (aus: nur die Kapitel der Geschichte).")
                .translation("kingdomsatwar.configuration.narratorMoments")
                .define("narratorMoments", true);
        SPIDER_LOOK = builder
                .comment("Aussehen der Spinnen: DETAILED (eigenes Modell), CLASSIC (Standard von Minecraft; besondere Spinnen behalten"
                        + " ihr Aussehen) oder MOOSLING (Arachnophobie-Modus: alle Spinnen – auch Eisspinne, Spinnennest und"
                        + " Sternenweberin – werden zu Geckos und Echsen).")
                .translation("kingdomsatwar.configuration.spiderLook")
                .defineEnum("spiderLook", SpiderLook.DETAILED);
        BIOME_AMBIENCE = builder
                .comment("Spielt die Klangwelten der Biome: Wind, rauschendes Laub, Vögel, Brandung, Grollen … – in jedem Biom,"
                        + " sofort beim Betreten.")
                .translation("kingdomsatwar.configuration.biomeAmbience")
                .define("biomeAmbience", true);
        BIOME_AMBIENCE_VOLUME = builder
                .comment("Lautstärke der Biom-Klänge in Prozent (0 = stumm). Derselbe Wert wie der Regler „Biom-Klänge“ in den Musik-"
                        + " und Toneinstellungen von Minecraft; der Regler „Umgebung“ gilt für sie nicht mehr.")
                .translation("kingdomsatwar.configuration.biomeAmbienceVolume")
                .defineInRange("biomeAmbienceVolume", 70, 0, 100);
        HERO_HEARTS = builder
                .comment("Ab 21 Herzen (oder 21 Rüstungspunkten) zeigt die Leiste eine einzige Reihe in farbigen Schichten (je zehn"
                        + " Herzen bzw. zwanzig Punkte eine Farbe) und daneben die Zahl, statt die Herzen zu einer Wand aus Reihen zu stapeln.")
                .translation("kingdomsatwar.configuration.heroHearts")
                .define("heroHearts", true);
        WORLD_MUSIC = builder
                .comment("Spielt die eigenen Musikstücke der Welten (Oberwelt bei Tag und Nacht, Nether, End, Schattenwelt, Leere,"
                        + " Feenreich, Urmeer, Abgrund) im Wechsel mit der Musik von Minecraft.")
                .translation("kingdomsatwar.configuration.worldMusic")
                .define("worldMusic", true);
        BATTLE_MUSIC = builder
                .comment("Spielt Kampfmusik, sobald die Leiste eines Bosses der Mod erscheint – unter der Hälfte seines Lebens voller, und"
                        + " wenn er fällt, ein Siegesklang.")
                .translation("kingdomsatwar.configuration.battleMusic")
                .define("battleMusic", true);
        SPATIAL_SOUND = builder
                .comment("Raumklang, am besten mit Kopfhörern: Geräusche kommen aus ihrer Richtung (auch von hinten und oben), hallen in Höhlen"
                        + " und Hallen nach und klingen hinter Wänden und unter Wasser dumpf. Derselbe Schalter steht in den Musik- und"
                        + " Toneinstellungen von Minecraft.")
                .translation("kingdomsatwar.configuration.spatialSound")
                .define("spatialSound", true);
        HEADPHONES = builder
                .comment("An: 3D-Klang für Kopfhörer (oben, unten, hinten). Aus: für Lautsprecher – dort klingen die Richtungen so klarer. Hall, Wege"
                        + " durch Türen und Dämpfung bleiben. Derselbe Schalter steht in den Musik- und Toneinstellungen von Minecraft.")
                .translation("kingdomsatwar.configuration.headphones")
                .define("headphones", true);
        CAVE_SCARES = builder
                .comment("Unheimliche Klänge: Schritte hinter dir, Flüstern, Klopfen im Fels, Stimmen aus der Tiefe – in Höhlen, Dungeons, unter Wasser und"
                        + " in fremden Welten. Aus: Tropfen, Wind und Tiere bleiben, das Gruseln nicht. Derselbe Schalter steht in den Musik- und"
                        + " Toneinstellungen von Minecraft.")
                .translation("kingdomsatwar.configuration.caveScares")
                .define("caveScares", true);
        MONSTER_SIGNS = builder
                .comment("Zeigt kurz ein Zeichen über dem Kopf eines Monsters: Fragezeichen (es hat etwas gehört), Ausrufezeichen (es hat dich entdeckt),"
                        + " Auge (es hat einen deiner Kniffe durchschaut).")
                .translation("kingdomsatwar.configuration.monsterSigns")
                .define("monsterSigns", true);
        HERO_MOVES = builder
                .comment("Neue Bewegungen für alle Spieler: Sie gehen, rennen, springen, klettern, schwimmen und reiten mit Knien und Ellbogen und führen jede Waffe"
                        + " auf ihre Art. Aus: die Bewegungen von Minecraft.")
                .translation("kingdomsatwar.configuration.heroMoves")
                .define("heroMoves", true);
        HERO_HANDS = builder
                .comment("Zeigt die Hiebe auch aus der eigenen Sicht, mit den Händen an der Waffe. Aus: die Hand von Minecraft.")
                .translation("kingdomsatwar.configuration.heroHands")
                .define("heroHands", true);
        ARMOR_BREAKS = builder
                .comment("Rüstung bricht sichtbar: Gegner verlieren im Kampf Schulterstücke, Helm und Schild, die Rüstung der Spieler bekommt Risse, je mehr sie"
                        + " verbraucht ist. Nur zum Ansehen – der Schutz bleibt gleich.")
                .translation("kingdomsatwar.configuration.armorBreaks")
                .define("armorBreaks", true);
        SLOW_MOTION = builder
                .comment("Fällt ein Boss, vergeht die Zeit auf deinem Bildschirm einen Augenblick lang langsamer (du bist solange geschützt).")
                .translation("kingdomsatwar.configuration.slowMotion")
                .define("slowMotion", true);
        SPATIAL_SOUND_SET = builder
                .comment("Merkt sich, dass die Mod den Raumklang schon einmal eingeschaltet hat (nicht ändern).")
                .translation("kingdomsatwar.configuration.spatialSoundSet")
                .define("spatialSoundSet", false);
        SPEC = builder.build();
    }

    private ModClientConfig() {}
}
