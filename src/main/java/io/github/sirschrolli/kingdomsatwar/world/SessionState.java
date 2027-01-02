package io.github.sirschrolli.kingdomsatwar.world;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

/**
 * Vergisst beim Verlassen einer Welt alles, was nur zu ihr gehörte (seit 1.0 Beta 16).
 *
 * <p>Viele Teile der Mod merken sich Dinge nur für den Augenblick: wann eine Fähigkeit wieder bereit ist, wer gerade angelt, welche
 * Bodenplatte gleich bricht. Im Einzelspieler läuft das Programm aber weiter, wenn man die Welt wechselt oder neu lädt – Spieler und
 * Kennungen sind dieselben, nur die Uhr der Welt steht anders. Ein Amulett, das in der alten Welt „bei Tick 200.000 wieder bereit“ war,
 * hätte in der neuen stundenlang geschwiegen, und wer in der einen Welt aus einem Dungeon verbannt war, wäre es in der anderen auch
 * gewesen. Deshalb wird hier alles geleert, sobald ein Server endet, und zur Sicherheit noch einmal, bevor der nächste startet.
 *
 * <p>Neue statische Sammlungen gehören in {@link #COLLECTIONS} oder, wenn sie für jede Welt gleich sind (Register, Baupläne …), in
 * {@link #SAME_EVERYWHERE}; der Spieltest {@code session_state} meldet jede, die in keiner der beiden Listen steht.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class SessionState {
    private static final String BASE = "io.github.sirschrolli.kingdomsatwar.";

    /** Sammlungen, die nur für die laufende Welt gelten – je Zeile „Klasse: Felder“. */
    private static final List<String> COLLECTIONS = List.of(
            // die Waffen des Helden (2.0): Parade, Gegenstoß, Trefferfolge, Schutz beim Todesstoß
            "arms.Riposte: RAISED READY",
            "arms.Dragonbone: HITS",
            "arms.FinalBlow: SAFE",
            "war.feud.FieldBattle: BARS",
            "war.feud.BattleActs: SCENES",
            "war.leaguer.Leaguers: BARS",
            "war.holding.Uprisings: BARS",
            "war.honour.Triumph: RUNNING", "war.honour.Triumph: VIGILS", "festival.crown.Crownings: RUNNING", "festival.ball.Balls: RUNNING",
            "embassy.Embassies: RUNNING", "embassy.Gifts: SHOW", "embassy.Wards: LIVE", "embassy.Smugglers: RUNNING FLEEING",
            "war.ruin.Ruins: RAIDS", "war.ruin.Ruins: PARTIES",
            "court.Court: SESSIONS", "court.Heralds: CRIES", "court.Plots: WHISPERS", "court.Plots: STRIKES", "economy.town.Coronation: TOLD", "festival.fair.Fairs: FAIRS",
            "war.feud.RealmChart: JOBS",
            "war.fall.Successions: NOW", "war.fall.Takeover: RUNNING",
            "magpie.Heists: RUNNING", "magpie.Smoke: CLOUDS", "magpie.Nest: DENS WORKS PATIENCE", "magpie.Contacts: ASKS VISITS TOLD",
            "games.Arenas: OPEN", "games.ArenaTalk: ASKED", "gardens.GardenSites: OPEN", "gardens.GardenTalk: ASKED",
            // Tore, Kampfdimensionen, Fallen
            "abyss.AbyssGate: OPENINGS",
            "voidrealm.VoidGate: OPENINGS",
            "arena.BossArenas: PENDING", "iridia.IridiaCall: CALLS",
            "arena.MageArena: PENDING",
            "temple.TempleTraps: MOVING",
            "worldgen.StructureSpacing: WORLDS",
            "worldgen.lair.LairCleanup: QUEUE",
            "worldgen.site.DeepDungeonWatch: LAST",
            "worldgen.site.DesertWard: MANUAL NOTICED",
            "worldgen.site.LabyrinthWard: MANUAL NOTICED",
            // Dungeons (nach der Nummer des Dungeons, dem Spieler oder dem Ort)
            "dungeon.DungeonBane: ENTERED",
            "dungeon.DungeonBaneEvents: SAVED TRAIL LIGHT RISING SPOILING",
            "dungeon.DungeonCurses: LAST SWINGS HELD MEALS ROOM HEXED TORCHES SHADOWS FLOODS FLOODED",
            "dungeon.DungeonGroupBanes: FOOD MARK MARK_SINCE PETER PETER_SINCE PETER_FROM SWAPPED",
            "dungeon.DungeonGroupCurses: FLOOR POWERS_FLOOR TOLD HALLS TRAIL CAUGHT LOCKED_TOLD",
            "dungeon.DungeonHaunts: HAUNTS",
            "dungeon.DungeonMap: PAINTED GIVEN",
            "dungeon.DungeonRooms: IN_DARK",
            "dungeon.DungeonShifts: LAST WARNINGS ROCKS SEALED_SINCE SHIFTED SPRUNG",
            "dungeon.DungeonTraps: LAYOUTS VOLLEY CRUMBLING",
            "dungeon.DungeonWatch: FALLEN BARRED WANTS PENDING TARGET SWITCH JUMPING",
            "dungeon.DungeonWorlds: LAST_PASS JOBS",
            "dungeon.spoils.CryptBladeItem: LAST_HEAL",
            "dungeon.spoils.EmberHammerItem: SLAM",
            "dungeon.spoils.FrostSpearItem: HITS",
            "dungeon.spoils.SpoilsEvents: ECHOES RING_READY WATCH_READY SCARAB_READY REVEAL TOLD",
            // Abklingzeiten und Zustände der Helden und ihrer Ausrüstung
            "hero.HeroAbilities: SKYFALL LAST_STAND",
            "hero.HeroCrowns: CHAIN_READY SOUL_READY STAR_READY STARS",
            "hero.HeroJewels: ALWAYS DODGE_READY COUNTER_UNTIL UNSHAKEN_READY UNSHAKEN_UNTIL RUNE_HITS STORM_READY WREATH PEPPER_READY "
                    + "ROOT_READY UNDERTOW_READY BOND_READY TRAMPLED LAST_MOUNT FEVER LATER CLOUDS PULLS STUNS",
            "hero.HeroPat: LAST_PAT",
            "item.abyss.TimewardenArmor: HISTORY",
            "item.armory.ArmoryMining: BREAKING",
            "item.creator.CreatorScepterItem: COMBO",
            "creator.CreatorArts: DASHES CUTS COMBO",
            "item.glitch.BannhammerItem: TRAILS",
            "item.sky.MeteorGear: AMULET_READY",
            "item.voidrealm.StarwalkerArmor: AIRBORNE",
            "magic.AetheritStaffItem: CIRCLES",
            "magic.Mana: LAST_CAST",
            "relic.PowerApples: SHIELDED",
            "relic.Totems: LAST_HAND SAFE",
            "rules.DeathCounter: PENDING",
            "rules.HardCombat: BREAKING",
            "vampire.Vampirism: REWEIGH",
            // Fortschritte
            "advancement.Collector: STATES",
            "advancement.Feats: MOVES",
            // Handwerk, Kochen, Angeln
            "fishing.Fishing: SESSIONS",
            "entity.dragon.Perch: SITTING",
            "entity.dragon.DragonLeap: LEAPS",
            "fishing.FishingContest: CONTESTS",
            "kitchen.Cooking: SESSIONS",
            "kitchen.KitchenRecipes: CHEFS",
            "smithing.Forging: SESSIONS",
            // Wesen
            "entity.boss.sky.SkyWard: RESERVED",
            "entity.creator.TimeFreeze: FROZEN",
            "entity.creature.farm.FarmAnimalConversion: RECENT LOADED_BEES PENDING",
            "entity.creature.kobold.KoboldBurrows: STATE",
            "entity.creature.spider.Webbing: BOUND",
            "entity.fae.CrystalLine: ACTIVE",
            // Siedlung, Reiche, Heer, Reisende
            "architect.Architect: PENDING",
            "architect.PlanLibrary: CACHE MISSING SCANS",
            "bounty.Bounties: MISSING",
            "camp.Camp: CLAIMS",
            "campfire.Campfires: CHECKED",
            "economy.citizen.CatchUp: SEEN WAITING PACE",
            "economy.town.TownLife: ALARMS WARNED NEEDS",
            "economy.town.Upkeep: STATES GONE",
            "festival.Festivals: GREETED", "festival.fair.Markets: GREETED", "festival.fair.Oracle: TOLD", "festival.ball.Balls: OFFERED",
            "group.Combos: CHAINS",
            "group.Downed: FALLS FINISHING",
            "group.GroupEvents: SHOWN",
            "group.Groups: INVITES CHAT_ONLY",
            "group.Lobby: WAITING WATCHING GREETINGS",
            "group.SharedQuests: OFFERS",
            "inn.Inn: SLEEPING",
            "lock.BarrelLocks: FAILS",
            "siege.SiegeCrew: SELECTED",
            "siege.WallCollapse: RUNNING",
            "tourney.Tournament: BARS",
            "war.Disguise: SUSPICION TOLD",
            "war.LandWatch: LAST",
            "war.PlayerRealms: OFFERS",
            "war.RealmBorders: WARNED",
            "war.RealmRaids: BARS",
            "entity.realm.troop.Engagement: ALL",
            "entity.mind.Minds: MINDS",
            "entity.mind.Prey: ALL",
            "entity.mind.Lessons: ALL",
            "war.WarPlans: BARS",
            "war.RealmVillages: IN",
            "war.RealmWar: WHERE",
            "war.TownLand: HULLS WARNINGS",
            // Himmel und Wetter
            "sky.BloodMoon: WITNESSES KILLS",
            "sky.Eclipse: WITNESSES KILLS",
            "sky.Meteorites: IMPACTS PENDING",
            "sky.Stargazing: WATCHING",
            "sky.WildHunt: HUNTED",
            "season.Thaw: ARRIVED FRESH LOADED",
            "volcano.Volcanoes: KNOWN TOLD WITNESSES LAST",
            "entity.dragon.wild.WildRaids: THREATS",
            "wildfire.ForestFires: BLAZES ACTIVE SHELTERED DOUSED");

    /** Sammlungen, die in jeder Welt gleich sind (Register, Kataloge, aus einem Samen Errechnetes) – sie bleiben. */
    public static final Set<String> SAME_EVERYWHERE = Set.of(
            "entity.mind.Lessons#STRIKES",       // welche Angriffe der Bosse überhaupt treffen können
            "arena.StagePlan#PLANS",             // die Baupläne von Schrollis vier Bühnen (Dateien der Mod)
            "magpie.FlockEntity#perches",        // wo man auf dem Baum der Elstern sitzen kann (aus dem Bauplan)
            "games.ArenaPlan#seats",             // die Plätze auf den Rängen der Großen Arena (aus dem Bauplan)
            "gardens.GardenPlan#beds", "gardens.GardenPlan#benches", "gardens.Bloom#ALL",   // die Beete, die Bänke und die zwanzig Blumen der Hängenden Gärten
            "architect.WonderPlans#PLANS",       // die Baupläne der Wunder
            "abyss.AbyssFeatures#ENTRIES", "army.Formation#OFFSETS", "command.DimensionCommand#NAMES", "command.KawPlaces#SITES",
            "command.KawPlaces#BOSSES", "dungeon.DungeonPlan#CACHE", "economy.town.BuildingType#PLANS", "end.EndRealms#ENTRIES",
            // die Häuser der Dörfer: aus demselben Entwurf in denselben Farben wird überall dasselbe Haus
            "economy.town.VillagePlans#PLANS", "economy.town.VillagePlans#BY_KIND", "worldgen.village.VillageStamps#STAMPS",
            "fae.FaeFeatures#ENTRIES", "fishing.FishSpecies#ALL", "fishing.FishSpecies#BY_ID", "fishing.FishSpecies#BY_BIOME",
            "hero.HeroSkill#BY_TALENT", "court.Pleas#ALL", "court.Pleas#NOBLE", "court.Trials#ALL", "kitchen.Dishes#BY_ID", "kitchen.Dishes#ALL", "kitchen.Served#ALL", "kitchen.FishGroup#SAMPLES", "network.ModNetwork#REGISTERED",
            "shadow.ShadowFeatures#ENTRIES", "voidrealm.VoidFeatures#ENTRIES", "war.Realm#LESSER", "war.RealmNames#HEIRS",
            "world.ambience.AmbienceProfiles#PROFILES",
            "world.ambience.AmbienceProfiles#FALLBACKS", "world.music.BattleThemes#BOSSES", "world.music.BattleThemes#MINI_BOSSES",
            // alle Stimmen der Landschaft und woraus ein Block ist
            "world.ambience.Voices#ALL", "world.ambience.Matter#KNOWN", "world.ambience.AmbienceProfiles#UNDER", "world.ambience.AmbienceProfiles#PLACES",
            "world.ambience.Landmark#KNOWN",
            // wie ein Hauptmann aussieht (aus seiner Zeile gelesen) und welche Stufe zu welchem Stein gehört
            "war.captain.CaptainBadge#KNOWN", "siege.WallCollapse#SLABS", "entity.realm.troop.TroopArts#CAPTAINS",
            "worldgen.lair.LairDesigns#DESIGNS", "worldgen.overworld.OverworldFeatures#ENTRIES", "worldgen.overworld.StandardBiomes#TOUCHES",
            "worldgen.overworld.StandardBiomes#PARTICLES", "worldgen.overworld.StandardBiomes#COLORS", "worldgen.realm.CastleDesign#CACHE",
            "worldgen.site.Wonders#ALL", "world.SessionState#FIELDS", "entity.creature.farm.FarmAnimalConversion$Originals#MAP",
            // Tabellen, die erst beim ersten Nachschlagen entstehen (vorher leer)
            "brewing.Drinks#table", "event.ModLogStripping#stripped", "registry.Pantry#SMOKED", "trade.MarketPrices#ITEMS",
            "trade.MarketPrices#CATEGORIES",
            // werden beim ersten Zugriff bzw. beim Start in der neuen Welt neu gebaut
            "war.RealmBorders#doneSet", "war.RealmBorders#doneList", "season.Seasons#feels");

    /** Einzelne Werte, die beim Wechsel der Welt auf ihren Anfang zurückgehen. */
    private record Start(String owner, String field, @Nullable Object value) {}

    private static final List<Start> VALUES = List.of(
            new Start("abyss.SkyFlare", "flareAt", Long.MIN_VALUE / 2),
            new Start("dungeon.DungeonBaneEvents", "deadMagic", Set.of()),
            new Start("dungeon.DungeonBaneEvents", "halfMagic", Set.of()),
            new Start("dungeon.DungeonCurses", "now", 0L),
            new Start("festival.Festivals", "forcedDay", -1L),
            new Start("festival.Festivals", "announcedDay", Long.MIN_VALUE),
            new Start("festival.fair.Markets", "forcedDay", -1L),
            new Start("festival.fair.Markets", "announcedDay", Long.MIN_VALUE),
            new Start("festival.fair.Markets", "heraldedDay", Long.MIN_VALUE),
            new Start("group.Groups", "side", java.util.Map.of()),
            new Start("group.Lobby", "room", null),
            new Start("group.Lobby", "question", null),
            new Start("group.Lobby", "heldAt", -1L),
            new Start("siege.WallCollapse", "lastCastle", null),
            new Start("siege.WallCollapse", "devCastle", null),
            new Start("war.RealmWar", "activeCache", List.of()),
            new Start("war.RealmWar", "activeTime", Long.MIN_VALUE));

    private static final List<Field> FIELDS = new ArrayList<>();
    private static boolean resolved;

    private SessionState() {}

    /** Vor allen anderen: Was beim Start der neuen Welt eingetragen wird, bleibt stehen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onServerAboutToStart(ServerAboutToStartEvent event) {
        forget();
    }

    /** Nach allen anderen: Die Welt ist gespeichert und geschlossen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onServerStopped(ServerStoppedEvent event) {
        forget();
    }

    private static void forget() {
        for (Field field : fields()) {
            clear(field);
        }
        for (Start start : VALUES) {
            Field field = field(start.owner(), start.field());
            if (field != null) {
                try {
                    field.set(null, start.value());
                } catch (IllegalAccessException e) {
                    KingdomsAtWar.LOGGER.error("Der Wert {} ließ sich nicht zurücksetzen", field, e);
                }
            }
        }
    }

    /** Leert die statische Sammlung in {@code field}. */
    public static void clear(Field field) {
        try {
            Object value = field.get(null);
            if (value instanceof Map<?, ?> map) {
                map.clear();
            } else if (value instanceof Collection<?> collection) {
                collection.clear();
            }
        } catch (IllegalAccessException | UnsupportedOperationException e) {
            KingdomsAtWar.LOGGER.error("Die Sammlung {} ließ sich nicht leeren", field, e);
        }
    }

    /** Alle Felder aus {@link #COLLECTIONS} (einmal gesucht, dann gemerkt). */
    public static List<Field> fields() {
        if (!resolved) {
            resolved = true;
            for (String line : COLLECTIONS) {
                int colon = line.indexOf(':');
                for (String name : line.substring(colon + 1).trim().split("\\s+")) {
                    Field field = field(line.substring(0, colon), name);
                    if (field != null) {
                        FIELDS.add(field);
                    }
                }
            }
        }
        return FIELDS;
    }

    /** Für den Spieltest: die Kennungen („Klasse#Feld“) aller Sammlungen und Werte, die geleert werden sollen. */
    public static List<String> names() {
        List<String> out = new ArrayList<>();
        for (String line : COLLECTIONS) {
            int colon = line.indexOf(':');
            for (String name : line.substring(colon + 1).trim().split("\\s+")) {
                out.add(line.substring(0, colon) + "#" + name);
            }
        }
        for (Start start : VALUES) {
            out.add(start.owner() + "#" + start.field());
        }
        return out;
    }

    /** Ein statisches Feld der Mod ({@code null} und eine Zeile im Protokoll, wenn es das nicht gibt). */
    public static @Nullable Field field(String owner, String name) {
        try {
            Field field = Class.forName(BASE + owner).getDeclaredField(name);
            if (!Modifier.isStatic(field.getModifiers())) {
                throw new NoSuchFieldException(name + " ist nicht statisch");
            }
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            KingdomsAtWar.LOGGER.error("Zustand der Welt: {}#{} gibt es nicht", owner, name, e);
            return null;
        }
    }
}
