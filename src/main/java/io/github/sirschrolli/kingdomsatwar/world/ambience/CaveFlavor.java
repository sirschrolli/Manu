package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;

/**
 * Wie es unter einer Landschaft klingt (seit 2.0): unter der Wüste rieselt Sand, unter Schnee arbeitet das Eis, unter dem Dschungel tropft und
 * zirpt es, unter dem Meer drückt die Brandung in den Fels. Dazu überall dasselbe Fundament: Tropfen, Luftzug, Steinchen, Fledermäuse – und je
 * tiefer, desto unheimlicher ({@link #scare}).
 *
 * @param name   Name
 * @param drips  wie viel es tropft (1 = gewöhnlich)
 * @param wind   wie sehr es zieht (1 = gewöhnlich)
 * @param alive  wie viele Tiere (1 = gewöhnlich, 0 = nichts lebt hier)
 * @param dread  wie unheimlich (1 = gewöhnlich)
 * @param loop   eine Schleife ringsum ({@code ambient.loop.*}), leer: keine
 * @param volume ihre Lautstärke
 * @param own    was nur hier klingt
 * @param walls  gilt auch zwischen gemauerten Wänden (Dungeons); sonst nur in gewachsenem Fels
 */
public record CaveFlavor(String name, float drips, float wind, float alive, float dread, String loop, float volume, List<Sound> own, boolean walls) {

    public CaveFlavor(String name, float drips, float wind, float alive, float dread, String loop, float volume, List<Sound> own) {
        this(name, drips, wind, alive, dread, loop, volume, own, false);
    }

    /** Woher ein Höhlenklang kommt. */
    public enum Where {
        /** irgendwo in der Luft ringsum */
        AIR,
        /** von der Decke auf den Boden */
        CEILING,
        /** um die Ecke, wo man nicht hinsieht */
        HIDDEN,
        /** mitten im Fels */
        ROCK,
        /** weit hinten in den Gängen */
        FAR,
        /** dicht hinter einem */
        BEHIND,
        /** auf dem eigenen Weg, ein Stück zurück (Schritte) */
        TRAIL,
        /** fliegt durch den Gang an einem vorbei */
        PASS,
        /** von unten */
        BELOW,
        /** hinter einer Tür, im Raum nebenan */
        DOOR
    }

    /** Welche Art Klang es ist (danach richten sich Regionen und der Schalter für Unheimliches). */
    public enum Kind { WATER, WIND, STONE, ANIMAL, EERIE, DANGER }

    /**
     * Ein Höhlenklang.
     *
     * @param sound     {@code ambient.spot.*}
     * @param kind      Art
     * @param where     Ort
     * @param perMinute wie oft im Schnitt
     * @param from      ab welchem Grad des Unheimlichen (0 oben, 1 ganz unten)
     * @param to        bis zu welchem
     * @param volume    Lautstärke
     */
    public record Sound(String sound, Kind kind, Where where, float perMinute, float from, float to, float volume) {
        /** Wie oft je Minute bei diesem Grad des Unheimlichen (0: gar nicht). */
        public float rate(float scare) {
            float in = this.from <= 0.0f ? 1.0f : Mth.clamp((scare - this.from) / 0.16f, 0.0f, 1.0f);
            float out = this.to >= 1.0f ? 1.0f : Mth.clamp((this.to - scare) / 0.16f, 0.0f, 1.0f);
            return this.perMinute * in * out;
        }
    }

    /** Was in jeder gewachsenen Höhle klingt. */
    public static final List<Sound> EVERYWHERE = List.of(
            // die Natur
            new Sound("cave_drip", Kind.WATER, Where.CEILING, 7.0f, 0.0f, 1.0f, 0.9f),
            new Sound("cave_trickle", Kind.WATER, Where.HIDDEN, 0.7f, 0.0f, 1.0f, 0.7f),
            new Sound("cave_gurgle", Kind.WATER, Where.ROCK, 0.35f, 0.1f, 1.0f, 0.8f),
            new Sound("cave_pebble", Kind.STONE, Where.HIDDEN, 1.4f, 0.0f, 1.0f, 0.9f),
            new Sound("cave_wind", Kind.WIND, Where.FAR, 0.9f, 0.05f, 1.0f, 0.9f),
            new Sound("cave_rockfall", Kind.STONE, Where.FAR, 0.3f, 0.12f, 1.0f, 0.9f),
            // die Tiere
            new Sound("bat_wings", Kind.ANIMAL, Where.PASS, 0.7f, 0.0f, 0.85f, 0.9f),
            new Sound("bat_squeak", Kind.ANIMAL, Where.CEILING, 0.8f, 0.0f, 0.85f, 0.7f),
            new Sound("cave_scuttle", Kind.ANIMAL, Where.HIDDEN, 0.9f, 0.1f, 1.0f, 0.9f),
            new Sound("cave_rat", Kind.ANIMAL, Where.HIDDEN, 0.4f, 0.0f, 0.6f, 0.7f),
            new Sound("cave_cricket", Kind.ANIMAL, Where.AIR, 0.6f, 0.0f, 0.5f, 0.7f),
            // das Unheimliche
            new Sound("cave_knock", Kind.EERIE, Where.ROCK, 0.45f, 0.35f, 1.0f, 1.0f),
            new Sound("cave_steps", Kind.EERIE, Where.HIDDEN, 0.3f, 0.4f, 1.0f, 0.9f),
            new Sound("trail", Kind.EERIE, Where.TRAIL, 0.45f, 0.45f, 1.0f, 1.0f),
            new Sound("cave_bones", Kind.EERIE, Where.HIDDEN, 0.2f, 0.35f, 1.0f, 0.8f),
            new Sound("cave_scrape", Kind.EERIE, Where.HIDDEN, 0.35f, 0.45f, 1.0f, 0.9f),
            new Sound("cave_whisper", Kind.EERIE, Where.BEHIND, 0.4f, 0.55f, 1.0f, 0.8f),
            new Sound("cave_breath", Kind.EERIE, Where.BEHIND, 0.28f, 0.68f, 1.0f, 0.75f),
            new Sound("cave_wail", Kind.EERIE, Where.FAR, 0.3f, 0.55f, 1.0f, 0.9f),
            new Sound("cave_dread", Kind.EERIE, Where.BELOW, 0.25f, 0.6f, 1.0f, 0.8f),
            new Sound("cave_strings", Kind.EERIE, Where.FAR, 0.18f, 0.7f, 1.0f, 0.7f),
            new Sound("cave_bell", Kind.EERIE, Where.FAR, 0.06f, 0.6f, 1.0f, 0.8f),
            // die ferne Gefahr
            new Sound("cave_rumble", Kind.DANGER, Where.BELOW, 0.35f, 0.2f, 1.0f, 1.0f),
            new Sound("cave_collapse", Kind.DANGER, Where.FAR, 0.12f, 0.3f, 1.0f, 1.0f),
            new Sound("cave_pick", Kind.DANGER, Where.FAR, 0.2f, 0.15f, 0.9f, 0.8f),
            new Sound("cave_growl", Kind.DANGER, Where.HIDDEN, 0.35f, 0.5f, 1.0f, 0.95f),
            new Sound("cave_snore", Kind.DANGER, Where.FAR, 0.12f, 0.4f, 0.9f, 0.9f),
            new Sound("cave_roar_far", Kind.DANGER, Where.FAR, 0.25f, 0.45f, 1.0f, 1.0f),
            new Sound("cave_drum", Kind.DANGER, Where.FAR, 0.1f, 0.7f, 1.0f, 0.9f));

    /** Unter Wiesen und Hügeln: das Fundament. */
    public static final CaveFlavor PLAIN = flavor("plain", 1.0f, 1.0f, 1.0f, 1.0f);
    /** Unter dem Wald: Wurzeln knarren, es tropft und zirpt. */
    public static final CaveFlavor ROOTS = flavor("roots", 1.3f, 0.8f, 1.3f, 1.0f,
            sound("cave_wood", Kind.STONE, Where.ROCK, 0.7f, 0.8f), sound("cave_cricket", Kind.ANIMAL, Where.AIR, 0.6f, 0.7f));
    /** Unter der Wüste: Sand rieselt, kaum Wasser, trockene Luft zieht, manchmal eine Klapperschlange. */
    public static final CaveFlavor SAND = flavor("sand", 0.15f, 1.5f, 0.8f, 1.0f,
            sound("cave_sand", Kind.STONE, Where.CEILING, 3.4f, 1.0f), sound("snake_rattle", Kind.ANIMAL, Where.HIDDEN, 0.35f, 0.8f),
            sound("snake_hiss", Kind.ANIMAL, Where.HIDDEN, 0.3f, 0.8f), sound("rock_grind", Kind.STONE, Where.FAR, 0.2f, 0.7f));
    /** Unter den Tafelbergen: Sand, alte Stollen, Holz ächzt, irgendwo wird geschürft. */
    public static final CaveFlavor MESA = flavor("mesa", 0.3f, 1.3f, 0.9f, 1.0f,
            sound("cave_sand", Kind.STONE, Where.CEILING, 1.6f, 0.9f), sound("cave_wood", Kind.STONE, Where.HIDDEN, 1.2f, 0.9f),
            sound("cave_pick", Kind.DANGER, Where.FAR, 0.5f, 0.8f), sound("snake_rattle", Kind.ANIMAL, Where.HIDDEN, 0.2f, 0.8f));
    /** Unter Schnee: Eis knackt, ächzt und singt. */
    public static final CaveFlavor ICE = flavor("ice", 0.6f, 1.4f, 0.5f, 1.0f,
            sound("cave_ice", Kind.STONE, Where.ROCK, 1.8f, 1.0f), sound("ice_crack", Kind.STONE, Where.AIR, 0.9f, 0.7f),
            sound("ice_sing", Kind.STONE, Where.FAR, 0.4f, 0.8f));
    /** Unter dem Dschungel: Es tropft, rinnt, quakt und zirpt überall. */
    public static final CaveFlavor JUNGLE = flavor("jungle", 2.2f, 0.7f, 1.8f, 1.0f,
            sound("cave_frog", Kind.ANIMAL, Where.HIDDEN, 1.3f, 0.8f), sound("cave_cricket", Kind.ANIMAL, Where.AIR, 1.6f, 0.8f),
            sound("cave_trickle", Kind.WATER, Where.HIDDEN, 1.4f, 0.8f), sound("cave_wood", Kind.STONE, Where.ROCK, 0.4f, 0.8f),
            sound("snake_hiss", Kind.ANIMAL, Where.HIDDEN, 0.25f, 0.8f));
    /** Unter dem Sumpf: Es gluckst im Schlamm, Kröten rufen. */
    public static final CaveFlavor MUD = flavor("mud", 1.6f, 0.6f, 1.3f, 1.1f,
            sound("cave_gurgle", Kind.WATER, Where.ROCK, 1.8f, 0.9f), sound("bog_burp", Kind.WATER, Where.HIDDEN, 1.2f, 0.8f),
            sound("cave_frog", Kind.ANIMAL, Where.HIDDEN, 1.0f, 0.8f));
    /** Im Gebirge: Es zieht durch alle Spalten, Steine poltern. */
    public static final CaveFlavor MOUNTAIN = flavor("mountain", 0.8f, 2.0f, 0.9f, 1.0f,
            sound("cave_rockfall", Kind.STONE, Where.FAR, 0.6f, 1.0f), sound("cave_pebble", Kind.STONE, Where.HIDDEN, 1.2f, 0.9f),
            sound("rock_grind", Kind.STONE, Where.ROCK, 0.3f, 0.8f));
    /** Unter dem Meer: Die See drückt in den Fels, es gluckst und tropft. */
    public static final CaveFlavor SEA = new CaveFlavor("sea", 1.8f, 0.9f, 0.6f, 1.0f, "sea_cave", 0.4f, List.of(
            sound("cave_sea", Kind.WATER, Where.ROCK, 2.2f, 1.0f), sound("cave_gurgle", Kind.WATER, Where.ROCK, 1.0f, 0.9f),
            sound("whale_far", Kind.ANIMAL, Where.FAR, 0.15f, 0.5f)));
    /** Unter der Savanne: trocken, mit Käfern und Fledermäusen. */
    public static final CaveFlavor DRY = flavor("dry", 0.4f, 1.2f, 1.4f, 1.0f,
            sound("cave_sand", Kind.STONE, Where.CEILING, 1.0f, 0.8f), sound("cave_scuttle", Kind.ANIMAL, Where.HIDDEN, 0.8f, 0.9f),
            sound("bat_squeak", Kind.ANIMAL, Where.CEILING, 0.8f, 0.7f));
    /** Unter den Pilzinseln: Es blubbert und ploppt weich. */
    public static final CaveFlavor FUNGAL = flavor("fungal", 1.5f, 0.6f, 0.8f, 0.8f,
            sound("bog_burp", Kind.WATER, Where.HIDDEN, 1.6f, 0.8f), sound("water_plop", Kind.WATER, Where.HIDDEN, 1.0f, 0.7f));
    /** Unter dem blassen Garten: Niemand lebt hier, aber es knarrt und flüstert. */
    public static final CaveFlavor PALE = flavor("pale", 0.7f, 1.0f, 0.2f, 1.7f,
            sound("pale_moss", Kind.EERIE, Where.HIDDEN, 1.0f, 0.8f), sound("cave_wood", Kind.STONE, Where.ROCK, 0.9f, 0.8f),
            sound("cave_whisper", Kind.EERIE, Where.HIDDEN, 0.4f, 0.7f));
    /** Unter Asche und Vulkanen: Lava blubbert, der Berg grollt, Dampf faucht. */
    public static final CaveFlavor EMBER = flavor("ember", 0.1f, 1.0f, 0.4f, 1.1f,
            sound("lava_glug", Kind.STONE, Where.HIDDEN, 2.0f, 0.9f), sound("cave_rumble", Kind.DANGER, Where.BELOW, 1.0f, 1.0f),
            sound("steam_vent", Kind.STONE, Where.HIDDEN, 0.8f, 0.7f));
    /** Tropfsteinhöhlen: ein ganzes Glockenspiel aus Tropfen. */
    public static final CaveFlavor DRIPSTONE = new CaveFlavor("dripstone", 4.0f, 0.9f, 1.0f, 1.0f, "drips", 0.5f, List.of(
            sound("cave_gurgle", Kind.WATER, Where.ROCK, 0.7f, 0.8f), sound("cave_pebble", Kind.STONE, Where.HIDDEN, 0.8f, 0.9f)));
    /** Üppige Höhlen: warm, feucht und voller Leben. */
    public static final CaveFlavor LUSH = new CaveFlavor("lush", 2.4f, 0.5f, 1.8f, 0.35f, "drips", 0.35f, List.of(
            sound("cave_frog", Kind.ANIMAL, Where.HIDDEN, 1.8f, 0.8f), sound("cave_cricket", Kind.ANIMAL, Where.AIR, 2.0f, 0.8f),
            sound("cave_trickle", Kind.WATER, Where.HIDDEN, 1.6f, 0.8f), sound("water_plop", Kind.WATER, Where.HIDDEN, 0.8f, 0.7f),
            sound("frog", Kind.ANIMAL, Where.HIDDEN, 0.6f, 0.6f)));
    /** Kristallhöhlen (Amethyst): Es klingt leise nach. */
    public static final CaveFlavor CRYSTAL = flavor("crystal", 0.9f, 0.8f, 0.5f, 0.8f,
            sound("cave_crystal", Kind.STONE, Where.AIR, 1.8f, 0.8f), sound("amethyst", Kind.STONE, Where.AIR, 0.8f, 0.7f));
    /** Schwefelhöhlen: Es zischt und blubbert giftig. */
    public static final CaveFlavor SULFUR = flavor("sulfur", 0.9f, 0.8f, 0.4f, 1.1f,
            sound("steam_vent", Kind.STONE, Where.HIDDEN, 1.3f, 0.7f), sound("bog_burp", Kind.WATER, Where.HIDDEN, 1.8f, 0.8f),
            sound("cave_gurgle", Kind.WATER, Where.ROCK, 1.0f, 0.9f));
    /** Das Tiefe Dunkel: kein Tier, kein Wind – nur das, was da unten wartet. */
    public static final CaveFlavor DEEP_DARK = new CaveFlavor("deep_dark", 0.35f, 0.4f, 0.0f, 2.2f, "cave_dread", 0.5f, List.of(
            sound("cave_dread", Kind.EERIE, Where.BELOW, 0.6f, 0.9f), sound("cave_breath", Kind.EERIE, Where.HIDDEN, 0.5f, 0.8f),
            sound("cave_wail", Kind.EERIE, Where.FAR, 0.4f, 0.8f)));
    /** In der Schattenwelt. */
    public static final CaveFlavor SHADOW = new CaveFlavor("shadow", 0.9f, 1.0f, 0.3f, 2.0f, "cave_dread", 0.35f, List.of(
            sound("shadow_owl", Kind.EERIE, Where.FAR, 0.4f, 0.8f), sound("soul_voices", Kind.EERIE, Where.HIDDEN, 0.6f, 0.8f),
            sound("cave_whisper", Kind.EERIE, Where.HIDDEN, 0.6f, 0.8f)));
    /** In den Hügeln des Feenreichs: Kristalle, Glöckchen, Tropfen. */
    public static final CaveFlavor FAE = flavor("fae", 1.6f, 0.5f, 0.6f, 0.15f,
            sound("fae_chime", Kind.STONE, Where.AIR, 1.4f, 0.7f), sound("cave_crystal", Kind.STONE, Where.AIR, 1.4f, 0.8f),
            sound("sparkle", Kind.STONE, Where.AIR, 1.2f, 0.7f));
    /** In den Felsen der Leere, des Endes und des Abgrunds. */
    public static final CaveFlavor VOID = flavor("void", 0.0f, 1.2f, 0.0f, 1.2f,
            sound("rock_grind", Kind.STONE, Where.ROCK, 0.9f, 0.9f), sound("void_song", Kind.EERIE, Where.FAR, 0.4f, 0.7f),
            sound("cave_crystal", Kind.STONE, Where.AIR, 0.8f, 0.8f));
    // ------------------------------------------------------------------ der Nether: Dort ist überall Höhle

    /** Nether: Der Fels lebt – er reißt, Glut rieselt von der Decke, und hinter den Wänden schreit etwas. */
    public static final CaveFlavor NETHER = flavor("nether", 0.0f, 0.5f, 0.0f, 0.55f,
            sound("ember_fall", Kind.STONE, Where.CEILING, 2.4f, 0.9f), sound("nether_crack", Kind.STONE, Where.ROCK, 0.6f, 0.9f),
            sound("nether_scream", Kind.EERIE, Where.FAR, 0.6f, 0.95f));
    /** Seelensandtal: Rings um einen flüstern Seelen, Knochen klappern. */
    public static final CaveFlavor SOULS = flavor("souls", 0.0f, 1.2f, 0.0f, 0.9f,
            sound("soul_whisper", Kind.EERIE, Where.BEHIND, 1.2f, 0.9f), sound("soul_whisper", Kind.EERIE, Where.AIR, 1.4f, 0.8f),
            sound("cave_bones", Kind.STONE, Where.HIDDEN, 0.6f, 0.8f), sound("cave_sand", Kind.STONE, Where.CEILING, 1.0f, 0.8f),
            sound("nether_scream", Kind.EERIE, Where.FAR, 0.3f, 0.85f));
    /** Karmesinwald: Es krabbelt im Dickicht, hinter den Stämmen grunzt etwas. */
    public static final CaveFlavor CRIMSON = flavor("crimson", 0.0f, 0.4f, 0.0f, 0.6f,
            sound("cave_scuttle", Kind.ANIMAL, Where.HIDDEN, 1.2f, 0.9f), sound("piglin_grunt", Kind.DANGER, Where.HIDDEN, 0.45f, 0.8f),
            sound("ember_fall", Kind.STONE, Where.CEILING, 0.8f, 0.8f), sound("nether_scream", Kind.EERIE, Where.FAR, 0.35f, 0.85f));
    /** Wirrwald: Etwas schnarrt und ist gleich darauf woanders. */
    public static final CaveFlavor WARPED = flavor("warped", 0.0f, 0.5f, 0.0f, 0.6f,
            sound("end_chatter", Kind.EERIE, Where.FAR, 0.5f, 0.85f), sound("end_blink", Kind.EERIE, Where.HIDDEN, 0.4f, 0.8f),
            sound("warped_creak", Kind.STONE, Where.ROCK, 0.7f, 0.9f));
    /** Basaltdeltas: Der Boden reißt, Dampf faucht, es rieselt ohne Pause. */
    public static final CaveFlavor DELTAS = flavor("deltas", 0.0f, 0.7f, 0.0f, 0.5f,
            sound("ember_fall", Kind.STONE, Where.CEILING, 3.4f, 0.9f), sound("nether_crack", Kind.STONE, Where.ROCK, 1.0f, 0.95f),
            sound("steam_vent", Kind.STONE, Where.HIDDEN, 1.0f, 0.8f), sound("rock_grind", Kind.STONE, Where.ROCK, 0.4f, 0.8f));

    // ------------------------------------------------------------------ die Dungeons: gemauert, und jede Ebene unheimlicher

    /** Gruft: Stöhnen in den Gängen, etwas kratzt nebenan am Holz. */
    public static final CaveFlavor CRYPT = halls("crypt", 0.8f, 0.6f, 0.4f, 1.1f,
            sound("dungeon_moan", Kind.EERIE, Where.FAR, 0.7f, 0.9f), sound("door_scratch", Kind.EERIE, Where.DOOR, 0.7f, 0.95f),
            sound("door_snort", Kind.DANGER, Where.DOOR, 0.35f, 0.9f), sound("cave_bones", Kind.STONE, Where.HIDDEN, 0.6f, 0.8f),
            sound("chain", Kind.STONE, Where.HIDDEN, 0.3f, 0.7f));
    /** Schmiede: Weit hinten schlägt jemand auf Metall, Ketten, Glut, etwas Großes schnaubt. */
    public static final CaveFlavor FORGE = halls("forge", 0.0f, 0.3f, 0.0f, 0.9f,
            sound("hammer_far", Kind.STONE, Where.FAR, 0.9f, 0.9f), sound("chain", Kind.STONE, Where.HIDDEN, 0.8f, 0.85f),
            sound("ember_fall", Kind.STONE, Where.CEILING, 1.6f, 0.85f), sound("steam_vent", Kind.STONE, Where.HIDDEN, 0.8f, 0.75f),
            sound("door_snort", Kind.DANGER, Where.DOOR, 0.7f, 0.95f), sound("nether_crack", Kind.STONE, Where.ROCK, 0.25f, 0.8f));
    /** Eisgruft: Die Wände knacken und singen, es zieht eisig. */
    public static final CaveFlavor FROST = halls("frost", 0.3f, 1.2f, 0.0f, 0.9f,
            sound("cave_ice", Kind.STONE, Where.ROCK, 1.5f, 0.95f), sound("ice_sing", Kind.STONE, Where.FAR, 0.5f, 0.8f),
            sound("ice_creak", Kind.STONE, Where.ROCK, 0.6f, 0.9f), sound("door_scratch", Kind.EERIE, Where.DOOR, 0.5f, 0.9f),
            sound("door_snort", Kind.DANGER, Where.DOOR, 0.35f, 0.9f));
    /** Versunken: Das Wasser drückt gegen die Mauern, leiser Gesang. */
    public static final CaveFlavor SUNKEN = halls("sunken", 2.0f, 0.4f, 0.3f, 0.9f,
            sound("sub_creak", Kind.STONE, Where.ROCK, 0.8f, 0.9f), sound("cave_gurgle", Kind.WATER, Where.ROCK, 1.4f, 0.9f),
            sound("ruin_song", Kind.EERIE, Where.FAR, 0.45f, 0.8f), sound("door_snort", Kind.DANGER, Where.DOOR, 0.5f, 0.9f));
    /** Sandgrab: Sand rieselt aus der Decke, es krabbelt und zischt. */
    public static final CaveFlavor BURIED = halls("buried", 0.0f, 0.7f, 0.3f, 1.0f,
            sound("cave_sand", Kind.STONE, Where.CEILING, 2.4f, 0.95f), sound("cave_scuttle", Kind.ANIMAL, Where.HIDDEN, 1.2f, 0.9f),
            sound("snake_hiss", Kind.ANIMAL, Where.HIDDEN, 0.3f, 0.8f), sound("rock_grind", Kind.STONE, Where.ROCK, 0.4f, 0.85f),
            sound("door_scratch", Kind.EERIE, Where.DOOR, 0.8f, 0.95f), sound("dungeon_moan", Kind.EERIE, Where.FAR, 0.35f, 0.85f));
    /** Spinnennest: Überall krabbelt es, auch in den Wänden. */
    public static final CaveFlavor WEBS = halls("webs", 0.6f, 0.2f, 0.4f, 1.1f,
            sound("cave_scuttle", Kind.ANIMAL, Where.HIDDEN, 2.6f, 0.95f), sound("cave_scuttle", Kind.ANIMAL, Where.ROCK, 1.6f, 0.9f),
            sound("pale_moss", Kind.STONE, Where.HIDDEN, 0.7f, 0.7f), sound("door_scratch", Kind.EERIE, Where.DOOR, 1.1f, 0.95f));
    /** Pilzhöhle: Es ploppt und brummt weich, etwas Schweres schläft nebenan. */
    public static final CaveFlavor SPORES = halls("spores", 1.3f, 0.3f, 0.5f, 0.8f,
            sound("bog_burp", Kind.WATER, Where.HIDDEN, 1.4f, 0.8f), sound("mushroom_hum", Kind.STONE, Where.HIDDEN, 1.0f, 0.8f),
            sound("water_plop", Kind.WATER, Where.HIDDEN, 0.8f, 0.7f), sound("door_snort", Kind.DANGER, Where.DOOR, 0.6f, 0.9f));
    /** Uhrwerk: Es tickt, schlägt und zischt hinter den Wänden. */
    public static final CaveFlavor GEARS = halls("gears", 0.0f, 0.2f, 0.0f, 0.7f,
            sound("clock_far", Kind.STONE, Where.ROCK, 1.8f, 0.9f), sound("hammer_far", Kind.STONE, Where.FAR, 0.7f, 0.85f),
            sound("steam_vent", Kind.STONE, Where.HIDDEN, 0.8f, 0.75f), sound("chain", Kind.STONE, Where.ROCK, 0.6f, 0.85f),
            sound("zap", Kind.STONE, Where.HIDDEN, 0.3f, 0.7f), sound("door_scratch", Kind.EERIE, Where.DOOR, 0.35f, 0.9f));

    /** Gebautes: Dort gelten nur die Klänge des Bioms. */
    public static final CaveFlavor NONE = flavor("none", 0.0f, 0.0f, 0.0f, 0.0f);

    /** Alle Gegenden. */
    public static final List<CaveFlavor> ALL = List.of(PLAIN, ROOTS, SAND, MESA, ICE, JUNGLE, MUD, MOUNTAIN, SEA, DRY, FUNGAL, PALE, EMBER, DRIPSTONE, LUSH,
            CRYSTAL, SULFUR, DEEP_DARK, SHADOW, FAE, VOID, NETHER, SOULS, CRIMSON, WARPED, DELTAS, CRYPT, FORGE, FROST, SUNKEN, BURIED, WEBS, SPORES, GEARS, NONE);

    private static Sound sound(String sound, Kind kind, Where where, float perMinute, float volume) {
        return new Sound(sound, kind, where, perMinute, 0.0f, 1.0f, volume);
    }

    private static CaveFlavor flavor(String name, float drips, float wind, float alive, float dread, Sound... own) {
        return new CaveFlavor(name, drips, wind, alive, dread, "", 0.0f, List.of(own));
    }

    private static CaveFlavor halls(String name, float drips, float wind, float alive, float dread, Sound... own) {
        return new CaveFlavor(name, drips, wind, alive, dread, "", 0.0f, List.of(own), true);
    }

    /** Die Klänge dieser Gegend bei diesem Grad des Unheimlichen: Fundament und Eigenes, mit ihrer Häufigkeit je Minute. */
    public Map<Sound, Float> rates(float scare, float wet, boolean eerie) {
        Map<Sound, Float> all = new LinkedHashMap<>();
        for (Sound sound : EVERYWHERE) {
            all.put(sound, sound.rate(scare) * this.share(sound, wet, eerie));
        }
        for (Sound sound : this.own) {
            // Was hinter der Tür scharrt, wird mit jeder Ebene unruhiger
            float worse = this.walls && (sound.kind() == Kind.EERIE || sound.kind() == Kind.DANGER) ? 0.5f + scare : 1.0f;
            all.put(sound, sound.rate(scare) * worse * (sound.kind() == Kind.EERIE && !eerie ? 0.0f : 1.0f));
        }
        all.values().removeIf(rate -> rate <= 0.0f);
        return all;
    }

    private float share(Sound sound, float wet, boolean eerie) {
        return switch (sound.kind()) {
            case WATER -> this.drips * (0.55f + 0.9f * wet);
            case WIND -> this.wind;
            case STONE -> this == NONE ? 0.0f : this.walls ? 0.5f : 1.0f;
            case ANIMAL -> this.alive;
            case EERIE -> eerie ? this.dread : 0.0f;
            case DANGER -> eerie ? this.dread : this.dread * 0.35f;
        };
    }

    /**
     * Wie unheimlich es hier ist (0 bis 1): je tiefer, desto schlimmer – oben ruhig, im Tiefenschiefer richtig unheimlich. Licht hilft ein wenig.
     *
     * @param y     Höhe
     * @param top   Höhe der Oberfläche darüber
     * @param light Fackellicht am Ohr (0 bis 15)
     */
    public static float scare(double y, double top, int light) {
        // 45 (gleich unter der Oberfläche) bis -45: dort unten ist es am schlimmsten
        float depth = (float) Mth.clamp((45.0 - y) / 90.0, 0.0, 1.0);
        // wer hoch im Berg tief im Fels steckt, fürchtet sich auch ein bisschen
        float buried = (float) Mth.clamp((top - y) / 160.0, 0.0, 0.35);
        float dark = Mth.clamp(1.12f - light / 15.0f * 0.45f, 0.67f, 1.12f);
        return Mth.clamp(Math.max(depth, buried) * dark, 0.0f, 1.0f);
    }
}
