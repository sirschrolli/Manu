package io.github.sirschrolli.kingdomsatwar.registry;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Zusätzliche Daten an Spielern und Welten, die mit dem Spielstand gespeichert werden. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, KingdomsAtWar.MODID);

    /** Hat der Spieler das Erzähl-Intro in dieser Welt schon gesehen? */
    public static final Supplier<AttachmentType<Boolean>> INTRO_SEEN = ATTACHMENTS.register("intro_seen",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("seen")).copyOnDeath().build());

    /**
     * Bis wann (Spielzeit in Ticks) der Spieler nach seinem Tod noch geschwächt ist (0: nicht). Die Schwäche ist kein
     * Statuseffekt, sondern ein stiller Abzug beim Angriffsschaden – siehe {@code Hardness#weaken}.
     */
    public static final Supplier<AttachmentType<Long>> WEAKENED_UNTIL = ATTACHMENTS.register("weakened_until",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG.fieldOf("until")).build());

    /** An welchem Tag der Spieler zuletzt bei der Wahrsagerin eine Karte zog (−1: nie; seit 3.6.1, siehe {@code Tarot}). */
    public static final Supplier<AttachmentType<Long>> TAROT_DAY = ATTACHMENTS.register("tarot_day",
            () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG.fieldOf("day")).copyOnDeath().build());

    /** Lage und Zustand der sechs Drachennester (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.world.LairRecords>> LAIRS = ATTACHMENTS.register("lairs",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.world.LairRecords::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.world.LairRecords.CODEC.fieldOf("lairs")).build());

    /** Die Horte der wilden Drachen und wer dort haust (seit 2.0; an der Welt, in der sie liegen). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairs>> WILD_LAIRS = ATTACHMENTS.register("wild_lairs",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairs::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairs.CODEC.fieldOf("lairs")).build());

    /** Zustand des Siegels: eingesetzte Splitter, Lage des Siegelkreises, Siegelbruch (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.world.SealState>> SEAL = ATTACHMENTS.register("seal",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.world.SealState::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.world.SealState.CODEC.fieldOf("seal")).build());

    /** Die Leerenrisse der Welt und wohin sie führen. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.voidrealm.RiftState>> RIFTS = ATTACHMENTS.register("rifts",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.voidrealm.RiftState::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.voidrealm.RiftState.CODEC.fieldOf("rifts")).build());

    /** Die Feenportale der Welt (Oberwelt und Feenreich). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.fae.FaeGateState>> FAE_GATES = ATTACHMENTS.register(
            "fae_gates", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.fae.FaeGateState::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.fae.FaeGateState.CODEC.fieldOf("gates")).build());

    /** Die Gezeitentore der Welt (Oberwelt und Urmeer, seit 0.89). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.urmeer.TideGateState>> TIDE_GATES = ATTACHMENTS.register(
            "tide_gates", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.urmeer.TideGateState::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.urmeer.TideGateState.CODEC.fieldOf("gates")).build());

    /** Das Fischbuch des Spielers (seit 0.79): welche Arten er gefangen hat, wie viele, und den größten jeder Art. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.fishing.FishLog>> FISH_LOG = ATTACHMENTS.register("fish_log",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.fishing.FishLog::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.fishing.FishLog.CODEC.fieldOf("log")).copyOnDeath().build());

    /** Fortschritt des Spielers in der Geschichte „Das Siegel“. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.story.StoryProgress>> STORY = ATTACHMENTS.register("story",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.story.StoryProgress::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.story.StoryProgress.CODEC.fieldOf("story")).copyOnDeath().build());

    /** Zeitweilige Blöcke der Boss-Angriffe (je Welt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.world.TemporaryBlocks.Store>> TEMPORARY_BLOCKS =
            ATTACHMENTS.register("temporary_blocks", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.world.TemporaryBlocks.Store::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.world.TemporaryBlocks.Store.CODEC.fieldOf("blocks")).build());

    /** Die eigenen Baupläne der Welt (Dragon Architect; an der Oberwelt, die Blöcke liegen in eigenen Dateien). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary>> PLANS = ATTACHMENTS.register("plans",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary.CODEC.fieldOf("plans")).build());

    /** Alle Siedlungen der Welt (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.economy.town.Towns>> TOWNS = ATTACHMENTS.register("towns",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.economy.town.Towns::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.economy.town.Towns.CODEC.fieldOf("towns")).build());

    /** Die gesuchten Banden der Welt (seit 2.3.2, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.bounty.Gangs>> GANGS = ATTACHMENTS.register("gangs",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.bounty.Gangs::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.bounty.Gangs.CODEC.fieldOf("gangs")).build());

    /** Die Stammrolle: welche Soldaten welchem Spieler gehören (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.army.ArmyRoster>> ARMY_ROSTER = ATTACHMENTS.register(
            "army_roster", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.army.ArmyRoster::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.army.ArmyRoster.CODEC.fieldOf("roster")).build());

    /** Zustand der vier fremden Reiche: Burgen, Herrscher, Eroberung, Krieg (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.RealmState>> REALMS = ATTACHMENTS.register("realms",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.RealmState::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.RealmState.CODEC.fieldOf("realms")).build());

    /** Fehden und laufende Heerhaufen der Reiche gegen die Siedlungen der Spieler (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.RealmRaids.State>> RAIDS = ATTACHMENTS.register("raids",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.RealmRaids.State::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.RealmRaids.State.CODEC.fieldOf("raids")).build());

    /** Die geplanten Kriege der Reiche (seit 2.0, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.WarState>> WARS = ATTACHMENTS.register("wars",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.WarState::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.WarState.CODEC.fieldOf("wars")).build());

    /** Die Hauptleute mit eigenem Namen (seit 2.0, Teil 10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.captain.Captains.Book>> CAPTAINS = ATTACHMENTS.register("captains",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.captain.Captains.Book::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.captain.Captains.Book.CODEC.fieldOf("captains")).build());

    /** Die Kriege der Reiche untereinander, die Vasallen und die Schlachtfelder (seit 2.0, Teil 10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.Book>> FEUDS = ATTACHMENTS.register("feuds",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.Book::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.Book.CODEC.fieldOf("feuds")).build());

    /** Welche Reiche untergegangen sind, was an ihre Stelle trat, und wie fest die anderen stehen (seit 2.0, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.fall.Successions.Book>> SUCCESSIONS = ATTACHMENTS.register("successions",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.fall.Successions.Book::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.fall.Successions.Book.CODEC.fieldOf("successions")).build());

    /** Welche Burg gerade belagert wird und wie es dort steht (seit 2.0, Teil 10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.Book>> LEAGUERS = ATTACHMENTS.register("leaguers",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.Book::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.Book.CODEC.fieldOf("leaguers")).build());

    /** Das Buch der Gefallenen: wer für welchen Herrn fiel (seit 2.0, Teil 10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook>> FALLEN_BOOK = ATTACHMENTS.register("fallen_book",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook())
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook.CODEC.fieldOf("rolls")).build());

    /** Welche Siege noch nicht gefeiert sind und wer zuletzt im Triumph einzog (seit 2.0, Teil 10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.honour.Triumph.Book>> TRIUMPHS = ATTACHMENTS.register("triumphs",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.war.honour.Triumph.Book())
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.honour.Triumph.Book.CODEC.fieldOf("triumphs")).build());

    /** Die geplünderten Dörfer mit allem, was dort einmal stand, und wer vor dem Krieg flieht (seit 2.0, Teil 10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins.Book>> RUINS = ATTACHMENTS.register("ruins",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins.Book())
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins.Book.CODEC.fieldOf("ruins")).build());
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees.Book>> REFUGEES = ATTACHMENTS.register("refugees",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees.Book())
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees.Book.CODEC.fieldOf("refugees")).build());

    /** Die Hofbücher der Spieler (Audienz und Gericht) und wovon die Herolde erzählen (seit 2.0, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.court.Court.Book>> COURT = ATTACHMENTS.register("court",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.court.Court.Book())
                    .serialize(io.github.sirschrolli.kingdomsatwar.court.Court.Book.CODEC.fieldOf("court")).build());
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.court.Nobles.Book>> NOBLES = ATTACHMENTS.register("nobles",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.court.Nobles.Book())
                    .serialize(io.github.sirschrolli.kingdomsatwar.court.Nobles.Book.CODEC.fieldOf("nobles")).build());
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.court.Heralds.Book>> HERALDS = ATTACHMENTS.register("heralds",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.court.Heralds.Book())
                    .serialize(io.github.sirschrolli.kingdomsatwar.court.Heralds.Book.CODEC.fieldOf("heralds")).build());

    /** Die eroberten Burgen der Spieler und wie sie verwaltet werden (seit 2.0, Teil 10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.holding.Holdings.Book>> HOLDINGS = ATTACHMENTS.register("holdings",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.holding.Holdings.Book::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.holding.Holdings.Book.CODEC.fieldOf("holdings")).build());

    /** Was an den Burgen der Reiche zu Bruch ging (seit 2.0, Teil 10, an der Oberwelt): Nach ein paar ruhigen Tagen mauern sie es wieder zu. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.siege.WallCollapse.Scars>> CASTLE_SCARS = ATTACHMENTS.register("castle_scars",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.siege.WallCollapse.Scars::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.siege.WallCollapse.Scars.CODEC.fieldOf("castles")).build());

    /** Wann die Burgen zuletzt Kanonen bekamen (seit 2.0, Teil 10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.siege.CastleGuns.Supply>> CASTLE_GUNS = ATTACHMENTS.register("castle_guns",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.siege.CastleGuns.Supply::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.siege.CastleGuns.Supply.CODEC.fieldOf("castles")).build());

    /** Was die Reiche aus den Kämpfen mit den Spielern gelernt haben (seit 2.0, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.WarLessons.Book>> WAR_LESSONS = ATTACHMENTS.register("war_lessons",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.WarLessons.Book::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.WarLessons.Book.CODEC.fieldOf("players")).build());

    /** Die laufenden Kämpfe in der Arkanen Sphäre (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.arena.ArenaFights>> ARENA_FIGHTS = ATTACHMENTS.register(
            "arena_fights", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.arena.ArenaFights::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.arena.ArenaFights.CODEC.fieldOf("fights")).build());

    /** Die Spiegelreiche (seit 3.2.2, an der Oberwelt): je alter Spiegel ein Saal, was darin geschah und wohin man heimkehrt. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.mirror.MirrorWorlds>> MIRROR_WORLDS = ATTACHMENTS.register(
            "mirror_worlds", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.mirror.MirrorWorlds::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.mirror.MirrorWorlds.CODEC.fieldOf("mirrors")).build());

    /** Das gemietete Zimmer einer Herberge (seit 3.2.6, am Spieler): welches Gästebett bis zu welchem Morgen. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.inn.Inn.Room>> INN_ROOM = ATTACHMENTS.register(
            "inn_room", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.inn.Inn.Room.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.inn.Inn.Room.CODEC.fieldOf("room")).copyOnDeath().build());

    /** Wann an welchem Gästebuch zuletzt Reisende einkehrten (seit 3.2.12, an der Oberwelt; {@code Travelers}): je Abend nur einmal. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.inn.Travelers.Arrivals>> INN_ARRIVALS = ATTACHMENTS.register(
            "inn_arrivals", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.inn.Travelers.Arrivals::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.inn.Travelers.Arrivals.CODEC.fieldOf("days")).build());

    /** Die Dungeons (seit 3.2.5, an der Oberwelt): je Schlund ein Dungeon, was darin geschah und wohin man heimkehrt. */
    /** Die Stände der Dungeonhändler (seit 3.2.9): je Dorf, wo sein Händler steht. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraders.Stands>> DUNGEON_TRADERS = ATTACHMENTS.register(
            "dungeon_traders", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraders.Stands::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraders.Stands.CODEC.fieldOf("stands")).build());

    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds>> DUNGEON_WORLDS = ATTACHMENTS.register(
            "dungeon_worlds", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds.CODEC.fieldOf("dungeons")).build());

    /**
     * Was ein Spieler, der im Dungeon starb, behält (seit 3.2.5, am Spieler; übersteht den Tod und einen Neustart): Er bekommt es nach
     * dem Wiedererwachen zurück.
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot.Keep>> DUNGEON_KEEP = ATTACHMENTS.register(
            "dungeon_keep", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot.Keep.EMPTY)
                    .serialize(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot.Keep.CODEC.fieldOf("keep")).copyOnDeath().build());

    /**
     * Der Fluch oder Segen des Dungeons, in dem der Spieler gerade ist (seit 3.2.5; leer: keiner). Nur er selbst bekommt ihn
     * zugeschickt – für das, was nur sein Spiel zeigt (keine Namen über den Köpfen, Nebel, Grau). Nicht gespeichert: Wer im Dungeon
     * wieder einsteigt, bekommt ihn mit dem nächsten Takt.
     */
    public static final Supplier<AttachmentType<String>> DUNGEON_BANE = ATTACHMENTS.register("dungeon_bane",
            () -> AttachmentType.builder(() -> "").sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                    .build());

    /** Wer im Dungeon gefallen ist und den anderen zusieht (seit 3.2.13, {@code DungeonWatch}): in welchem, in welcher Spielart vorher. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch.Watch>> DUNGEON_WATCH = ATTACHMENTS.register(
            "dungeon_watch", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch.Watch.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch.Watch.CODEC.fieldOf("watch"), watch -> watch.active()).build());

    /** Dungeonrang (seit 3.3.2, {@code DungeonRanks}): die Punkte – allen zugeschickt, denn der Titel steht hinter dem Namen. */
    public static final Supplier<AttachmentType<Integer>> DUNGEON_RANK = ATTACHMENTS.register("dungeon_rank",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("points"))
                    .sync((holder, to) -> true, net.minecraft.network.codec.ByteBufCodecs.VAR_INT).copyOnDeath().build());

    /** Welche Stücke der Beute Schrollis ein Spieler schon bekam (seit 2.0, {@code CreatorTrophies}; ein Bit je Stück). Übersteht den Tod. */
    public static final Supplier<AttachmentType<Integer>> CREATOR_SPOILS = ATTACHMENTS.register("creator_spoils",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("had")).copyOnDeath().build());

    /**
     * Was ein Gefallener bei sich hatte (seit 3.3.0, {@code DungeonWatch}): Fiel er in einem Dungeon, in dem noch andere waren, bekommt er
     * es am Wiederbelebungsschrein ganz zurück. Übersteht den Tod.
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch.Fallen>> DUNGEON_FALLEN = ATTACHMENTS.register(
            "dungeon_fallen", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch.Fallen.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch.Fallen.CODEC.fieldOf("fallen"), fallen -> fallen.active())
                    .copyOnDeath().build());

    /**
     * „Beute für jeden“ (seit 3.2.5): was in den Truhen der Dungeons für diesen Spieler liegt – je Truhe ({@code <Dungeon>:<Ort>})
     * ihr Inhalt. Bleibt über den Tod hinaus.
     */
    public static final Supplier<AttachmentType<java.util.Map<String, java.util.List<net.minecraft.world.item.ItemStack>>>> DUNGEON_CHESTS =
            ATTACHMENTS.register("dungeon_chests", () -> AttachmentType.<java.util.Map<String, java.util.List<net.minecraft.world.item.ItemStack>>>builder(
                            () -> new java.util.HashMap<>())
                    .serialize(Codec.unboundedMap(Codec.STRING, net.minecraft.world.item.ItemStack.OPTIONAL_CODEC.listOf())
                            .xmap(map -> (java.util.Map<String, java.util.List<net.minecraft.world.item.ItemStack>>) new java.util.HashMap<>(map),
                                    map -> map)
                            .fieldOf("chests"))
                    .copyOnDeath().build());

    /**
     * „Grabesruhe“ (seit 3.2.5, ein Buch der Tiefe aus den Dungeons): was ein Spieler beim Tod behielt – er bekommt es beim
     * Wiedererwachen zurück. Übersteht den Tod und einen Neustart.
     */
    public static final Supplier<AttachmentType<java.util.List<io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot.Slot>>> GRAVE_KEEP =
            ATTACHMENTS.register("grave_keep", () -> AttachmentType.<java.util.List<io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot.Slot>>builder(
                            () -> java.util.List.of())
                    .serialize(io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot.Slot.CODEC.listOf().fieldOf("items")).copyOnDeath().build());

    /** Die laufenden Kämpfe in den Kampfdimensionen der großen Bosse (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.arena.BossFights>> BOSS_FIGHTS = ATTACHMENTS.register(
            "boss_fights", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.arena.BossFights::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.arena.BossFights.CODEC.fieldOf("fights")).build());

    /** Welche fremden Reiche der Spieler schon betreten hat (Kennungen; bleibt nach dem Tod). */
    /** Die Fahnenmasten der Dörfer (seit 3.0, an der Oberwelt): welches Dorf schon einen hat und wo sein Banner steht. */
    public static final Supplier<AttachmentType<java.util.List<io.github.sirschrolli.kingdomsatwar.war.RealmVillages.Pole>>> REALM_VILLAGES =
            ATTACHMENTS.register("realm_villages", () -> AttachmentType.<java.util.List<io.github.sirschrolli.kingdomsatwar.war.RealmVillages.Pole>>builder(
                    () -> java.util.List.of()).serialize(io.github.sirschrolli.kingdomsatwar.war.RealmVillages.Pole.CODEC.listOf().fieldOf("poles")).build());

    /** Die Abschnitte des Grenzrasters, deren Grenzsteine schon gesetzt sind (seit 3.0.1, {@code RealmBorders}). */
    public static final Supplier<AttachmentType<java.util.List<Long>>> BORDER_MARKS = ATTACHMENTS.register("border_marks",
            () -> AttachmentType.<java.util.List<Long>>builder(() -> java.util.List.of())
                    .serialize(Codec.LONG.listOf().fieldOf("segments")).build());

    /** Das abgesteckte Land der Siedlungen: je Siedlung ihre Grenzsteine (seit 3.0.1, {@code TownLand}). */
    public static final Supplier<AttachmentType<java.util.Map<java.util.UUID, java.util.List<net.minecraft.core.BlockPos>>>> TOWN_LANDS =
            ATTACHMENTS.register("town_lands", () -> AttachmentType.<java.util.Map<java.util.UUID, java.util.List<net.minecraft.core.BlockPos>>>builder(
                    () -> java.util.Map.of()).serialize(Codec.unboundedMap(net.minecraft.core.UUIDUtil.STRING_CODEC,
                            net.minecraft.core.BlockPos.CODEC.listOf()).fieldOf("lands")).build());

    /** Was zwischen den Reichen der Spieler gilt: Bündnisse, Fehden, Waffenruhen, Lehen (seit 3.0.3, {@code PlayerRealms}). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.LordBonds>> LORD_BONDS = ATTACHMENTS.register("lord_bonds",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.LordBonds::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.LordBonds.CODEC.fieldOf("bonds")).build());

    /** Die Gruppen der Spieler und ihre verliehenen Truppen (seit 1.0 Beta 17, {@code Groups}). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.group.Groups>> GROUPS = ATTACHMENTS.register("groups",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.group.Groups::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.group.Groups.CODEC.fieldOf("groups")).build());

    /** Wie jede Siedlung regiert wird: Steuern, Stimmung, Stadtkasse, Erlass, Aufstand, Heerbann, Spione (seit 3.0.4, {@code Reign}). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.war.ReignState>> REIGN = ATTACHMENTS.register("reign",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.war.ReignState::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.war.ReignState.CODEC.fieldOf("rules")).build());

    /** Die Rangliste der Turnierritter (seit 3.0.5, {@code Ranking}). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.tourney.Ranking>> RANKING = ATTACHMENTS.register("tourney_ranking",
            () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.tourney.Ranking::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.tourney.Ranking.CODEC.fieldOf("ranking")).build());

    public static final Supplier<AttachmentType<java.util.List<String>>> REALMS_SEEN = ATTACHMENTS.register("realms_seen",
            () -> AttachmentType.<java.util.List<String>>builder(() -> java.util.List.of())
                    .serialize(Codec.STRING.listOf().fieldOf("realms")).copyOnDeath().build());

    /** Ehrentitel „Weltenretter“: wer beim Sieg über den Weltenfresser dabei war (für alle sichtbar, bleibt nach dem Tod). */
    public static final Supplier<AttachmentType<Boolean>> WORLD_SAVIOR = ATTACHMENTS.register("world_savior",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("savior"))
                    .sync((holder, to) -> true, net.minecraft.network.codec.ByteBufCodecs.BOOL).copyOnDeath().build());

    /** Ehrentitel „Gottbezwinger“: wer beim Sieg über Schrolli den Schöpfer dabei war. */
    public static final Supplier<AttachmentType<Boolean>> GODSLAYER = ATTACHMENTS.register("godslayer",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("godslayer"))
                    .sync((holder, to) -> true, net.minecraft.network.codec.ByteBufCodecs.BOOL).copyOnDeath().build());

    /**
     * Das Zubehör des Spielers (seit 2.0): Rucksack, Amulette, Ringe, Armreife, Gürtel. Alle, die ihn sehen, bekommen es
     * zugeschickt (ohne den Inhalt des Rucksacks) – der Rucksack hängt sichtbar auf seinem Rücken. Bleibt nach dem Tod nur, wo
     * auch das Inventar bleibt (sonst fällt es vorher zu Boden, siehe {@link io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories}).
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.accessory.Worn>> ACCESSORIES = ATTACHMENTS.register("accessories",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.accessory.Worn.EMPTY)
                    .serialize(io.github.sirschrolli.kingdomsatwar.accessory.Worn.CODEC.fieldOf("worn"), worn -> !worn.isEmpty())
                    .sync((holder, to) -> true, io.github.sirschrolli.kingdomsatwar.accessory.Worn.STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    /** Die Aufträge der Abenteurergilde (seit 2.0): Angebote des Tages, eigene Aufträge, wie viele erfüllt (bleibt nach dem Tod). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.quest.QuestLog>> QUEST_LOG = ATTACHMENTS.register("quest_log",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.quest.QuestLog.EMPTY)
                    .serialize(io.github.sirschrolli.kingdomsatwar.quest.QuestLog.CODEC.fieldOf("quests"))
                    .copyOnDeath()
                    .build());

    /** Ansehen des Spielers (Punkte; bleibt nach dem Tod) – auch sein Spiel kennt es, für Rang und Rabatt in den Fenstern. */
    public static final Supplier<AttachmentType<Integer>> REPUTATION = ATTACHMENTS.register("reputation",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("points"))
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.VAR_INT).copyOnDeath().build());

    /**
     * Mana des Spielers (für die Zauber des Aetherit-Stabs). Nur er selbst bekommt es zugeschickt – für die Mana-Leiste.
     * Nach dem Tod beginnt er mit vollem Mana.
     */
    public static final Supplier<AttachmentType<Float>> MANA = ATTACHMENTS.register("mana",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.magic.Mana.BASE_MAX)
                    .serialize(Codec.FLOAT.fieldOf("mana"))
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.FLOAT)
                    .build());

    /** Das eigene Levelsystem des Helden: Heldenerfahrung, Talente, Zahl der entdeckten Biome (nur der Spieler selbst sieht es). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Hero>> HERO = ATTACHMENTS.register("hero",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Hero.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Hero.CODEC.fieldOf("hero"))
                    .sync((holder, to) -> holder == to, io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Hero.STREAM_CODEC)
                    .copyOnDeath()
                    .build());
    /** Welche Biome der Held schon betreten hat (nur auf dem Server). */
    public static final Supplier<AttachmentType<java.util.List<String>>> HERO_BIOMES = ATTACHMENTS.register("hero_biomes",
            () -> AttachmentType.<java.util.List<String>>builder(() -> java.util.List.of())
                    .serialize(com.mojang.serialization.Codec.STRING.listOf().fieldOf("biomes"))
                    .copyOnDeath()
                    .build());
    /** Die aktiven Fähigkeiten (seit 1.11): welche gewählt ist und wann jede wieder bereit ist – nur der Spieler selbst sieht es. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities.State>> HERO_ABILITIES =
            ATTACHMENTS.register("hero_abilities", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities.State.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities.State.CODEC.fieldOf("abilities"))
                    .sync((holder, to) -> holder == to, io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities.State.STREAM_CODEC)
                    .copyOnDeath()
                    .build());
    /** Was ein Unsterblicher bei sich trug, als er in einer Kampfdimension fiel – liegt beim Wiedererscheinen wieder im Inventar. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.hero.ImmortalKeep.Kept>> KEPT_INVENTORY =
            ATTACHMENTS.register("kept_inventory", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.hero.ImmortalKeep.Kept.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.hero.ImmortalKeep.Kept.CODEC.fieldOf("items"))
                    .build());
    /**
     * Wann das Licht der Unsterblichkeit den Spieler zuletzt bewahrt hat (Spielzeit; -1: nie) – bleibt nach dem Tod. Sein
     * Spiel bekommt es zugeschickt: Das Heldenfenster zeigt, wie lange das Licht noch ruht.
     */
    /**
     * Ruhm (seit 1.12): die Heldenstufe, die alle sehen – vor dem Namen über dem Kopf, im Chat und in der Spielerliste. Allen
     * zugeschickt, aber nur, wenn sich die Stufe ändert (siehe {@link io.github.sirschrolli.kingdomsatwar.hero.HeroFame}). Seit 1.0
     * Beta 11 beginnt die Stufe bei 0; „noch nicht bekannt“ ist −1.
     */
    public static final Supplier<AttachmentType<Integer>> HERO_FAME = ATTACHMENTS.register("hero_fame",
            () -> AttachmentType.builder(() -> -1).serialize(Codec.INT.fieldOf("level"))
                    .sync((holder, to) -> true, net.minecraft.network.codec.ByteBufCodecs.VAR_INT).copyOnDeath().build());
    public static final Supplier<AttachmentType<Long>> HERO_IMMORTAL = ATTACHMENTS.register("hero_immortal",
            () -> AttachmentType.builder(() -> -1L)
                    .serialize(com.mojang.serialization.Codec.LONG.fieldOf("last"))
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.VAR_LONG)
                    .copyOnDeath()
                    .build());
    /**
     * Zeigt der Held seine Aura (seit 3.9.0: wer eine Krone trägt, leuchtet in den Farben seiner Äste, ein voller Ast golden)? Er kann sie
     * im Charakterfenster abschalten; nur er selbst bekommt den Schalter zugeschickt.
     */
    public static final Supplier<AttachmentType<Boolean>> HERO_AURA = ATTACHMENTS.register("hero_aura",
            () -> AttachmentType.builder(() -> Boolean.TRUE)
                    .serialize(Codec.BOOL.fieldOf("on"))
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.BOOL)
                    .copyOnDeath()
                    .build());
    /**
     * Wie viele Herz- und Manakristalle der Spieler aufgenommen hat (bleibt nach dem Tod; nur er selbst bekommt es
     * zugeschickt – für die Mana-Leiste und die Anzeige im Tooltip).
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.hero.Crystals.Count>> CRYSTALS = ATTACHMENTS.register("crystals",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.hero.Crystals.Count.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.hero.Crystals.Count.CODEC.fieldOf("crystals"))
                    .sync((holder, to) -> holder == to, io.github.sirschrolli.kingdomsatwar.hero.Crystals.Count.STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    /**
     * Die Mitstreiter im Kampf gegen einen Boss (seit 1.11.6, siehe
     * {@link io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty}) – nur auf dem Server, mit dem Boss gespeichert.
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty.Party>> BOSS_PARTY =
            ATTACHMENTS.register("boss_party", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty.Party.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty.Party.CODEC.fieldOf("party"))
                    .build());

    /**
     * Der Kampfstil eines Monsters (seit 1.14, siehe {@link io.github.sirschrolli.kingdomsatwar.entity.combat.Style}):
     * Temperament und besondere Angriffe – einmal ausgewürfelt, mit dem Monster gespeichert.
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.combat.Style>> COMBAT_STYLE =
            ATTACHMENTS.register("combat_style", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.entity.combat.Style.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.entity.combat.Style.CODEC.fieldOf("style"), style -> !style.isNone())
                    .build());

    /**
     * Was ein Monster gerade tut (seit 1.14) – nur für die Haltung im Spiel: geht an alle, die es sehen, und wird nicht
     * gespeichert.
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.combat.Act>> COMBAT_ACT =
            ATTACHMENTS.register("combat_act", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.entity.combat.Act.NONE)
                    .sync((holder, to) -> true, io.github.sirschrolli.kingdomsatwar.entity.combat.Act.STREAM_CODEC)
                    .build());

    /** Woran sich eine Spinne gerade hält: Boden, Wand, Decke oder Faden (seit 2.0, siehe {@link io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler}). Nicht gespeichert. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.crawl.Cling>> CLING =
            ATTACHMENTS.register("cling", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.entity.crawl.Cling.NONE)
                    .sync((holder, to) -> true, io.github.sirschrolli.kingdomsatwar.entity.crawl.Cling.STREAM_CODEC)
                    .build());

    /** Wie fest jemand in Spinnenseide steckt (seit 2.0, siehe {@link io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing}). Nicht gespeichert. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbed>> WEBBED =
            ATTACHMENTS.register("webbed", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbed.NONE)
                    .sync((holder, to) -> true, io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbed.STREAM_CODEC)
                    .build());

    /** Was einem Zombie fehlt (seit 2.0, siehe {@link io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody}): Arme und Beine, die ihm abgefallen sind. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody>> ZOMBIE_BODY =
            ATTACHMENTS.register("zombie_body", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody.WHOLE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody.CODEC.fieldOf("lost"), body -> !body.isWhole())
                    .sync((holder, to) -> true, io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody.STREAM_CODEC)
                    .build());

    /** Welche Bewegung ein Zombie gerade macht (seit 2.0) – nur für die, die ihn sehen; wird nicht gespeichert. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieAct>> ZOMBIE_ACT =
            ATTACHMENTS.register("zombie_act", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieAct.NONE)
                    .sync((holder, to) -> true, io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieAct.STREAM_CODEC)
                    .build());

    /** Bis zu welcher Spielzeit einer umgeworfen am Boden liegt (seit 2.0, siehe {@link io.github.sirschrolli.kingdomsatwar.entity.combat.Floored}). */
    public static final Supplier<AttachmentType<Long>> FLOORED = ATTACHMENTS.register("floored",
            () -> AttachmentType.builder(() -> 0L).sync((holder, to) -> true, net.minecraft.network.codec.ByteBufCodecs.VAR_LONG).build());

    /**
     * Der Modus der Welt (seit 2.0, siehe {@link io.github.sirschrolli.kingdomsatwar.rules.WorldModes}): beim ersten Start aus
     * dem Fenster „Welt erstellen“ festgeschrieben – „standard“ oder „vampire“ (leer: noch nicht festgelegt). Hängt an der
     * Oberwelt.
     */
    public static final Supplier<AttachmentType<String>> WORLD_MODE = ATTACHMENTS.register("world_mode",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING.fieldOf("mode"), mode -> !mode.isEmpty()).build());

    /**
     * Allein oder gemeinsam (seit 1.0 Beta 17, siehe {@link io.github.sirschrolli.kingdomsatwar.group.Lobby}): was sich die Welt für ihren
     * Start gemerkt hat. Hängt an der Oberwelt; ältere Welten haben es nicht und fragen beim nächsten Betreten.
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.group.Lobby.Memory>> START_MEMORY = ATTACHMENTS.register(
            "start_memory", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.group.Lobby.Memory.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.group.Lobby.Memory.CODEC.fieldOf("start"),
                            memory -> !memory.equals(io.github.sirschrolli.kingdomsatwar.group.Lobby.Memory.NONE)).build());

    /**
     * Ob in dieser Welt der Schlaf-Anteil schon auf die Hälfte gestellt wurde (seit 1.0 Beta 11, siehe
     * {@link io.github.sirschrolli.kingdomsatwar.rules.SleepRule}) – einmal je Welt, danach darf man ihn umstellen. Hängt an der
     * Oberwelt.
     */
    public static final Supplier<AttachmentType<Boolean>> SLEEP_RULE_SET = ATTACHMENTS.register("sleep_rule_set",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("set"), set -> set).build());

    /**
     * Die Kochrezepte, die man auf dieser Welt gelernt hat (seit 1.0 Beta 11, an der Oberwelt): für alle Spieler zusammen – die
     * Kennungen der Gerichte (ohne die Grundgerichte, die man von Anfang an kann). Siehe
     * {@link io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes}.
     */
    public static final Supplier<AttachmentType<java.util.List<String>>> KITCHEN_RECIPES = ATTACHMENTS.register("kitchen_recipes",
            () -> AttachmentType.<java.util.List<String>>builder(() -> java.util.List.of())
                    .serialize(Codec.STRING.listOf().fieldOf("known"), known -> !known.isEmpty()).build());

    /**
     * Der Vampir in einem Spieler (seit 2.0, siehe {@link io.github.sirschrolli.kingdomsatwar.vampire.Vampirism}): ob er einer
     * ist und wann seine Blutpunkte verfallen. Alle, die ihn sehen, bekommen es zugeschickt (seine Augen glühen rot); bleibt
     * nach dem Tod.
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.State>> VAMPIRE = ATTACHMENTS.register("vampire",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.State.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.State.CODEC.fieldOf("vampire"), state -> state.vampire())
                    .sync((holder, to) -> true, io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.State.STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    /**
     * Die Fledermausgestalt eines Vampirs (seit 2.1.1, siehe {@link io.github.sirschrolli.kingdomsatwar.vampire.BatForm}): seit
     * wann, wann der nächste Blutpunkt fällig ist, ab wann er sich wieder verwandeln kann. Alle, die ihn sehen, bekommen es
     * zugeschickt (sie sehen eine Fledermaus); gespeichert wird es nur, solange er eine ist – nach dem Tod ist er es nicht mehr.
     */
    /** Der Blutpfad eines Vampirs (seit 2.3.1): aufgenommene Tropfen und die Ränge seiner Fähigkeiten – nur er selbst sieht ihn. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path>> BLOOD_PATH = ATTACHMENTS.register("blood_path",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path.CODEC.fieldOf("path"),
                            path -> path.essence() > 0 || !path.ranks().isEmpty())
                    .sync((holder, to) -> holder == to, io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path.STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.vampire.BatForm.State>> BAT_FORM = ATTACHMENTS.register("bat_form",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.vampire.BatForm.State.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.vampire.BatForm.State.CODEC.fieldOf("bat"),
                            io.github.sirschrolli.kingdomsatwar.vampire.BatForm.State::active)
                    .sync((holder, to) -> true, io.github.sirschrolli.kingdomsatwar.vampire.BatForm.State.STREAM_CODEC)
                    .build());

    /** Der Rausch eines Spielers (seit 2.2, siehe {@link io.github.sirschrolli.kingdomsatwar.brewing.Drinks}) – nur auf dem Server; der Tod macht nüchtern. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.brewing.Drinks.Tipsy>> TIPSY = ATTACHMENTS.register("tipsy",
            () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.brewing.Drinks.Tipsy.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.brewing.Drinks.Tipsy.CODEC.fieldOf("tipsy"), tipsy -> tipsy.level() > 0.0f)
                    .build());

    /** Die Orte der Rätselkarten, die noch entstehen müssen (seit 2.6.0, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.riddle.RiddleSites>> RIDDLE_SITES = ATTACHMENTS.register(
            "riddle_sites", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.riddle.RiddleSites::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.riddle.RiddleSites.CODEC.fieldOf("sites")).build());

    /** Wie weit ein Spieler mit den Questreihen ist (seit 3.1.0, bleibt nach dem Tod). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.quest.ChainLog>> QUEST_CHAINS = ATTACHMENTS.register(
            "quest_chains", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.quest.ChainLog.EMPTY)
                    .serialize(io.github.sirschrolli.kingdomsatwar.quest.ChainLog.CODEC.fieldOf("chains"))
                    .copyOnDeath()
                    .build());

    /** Die Spuren der Questreihen, die noch entstehen müssen (seit 3.1.0, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.quest.QuestSites>> QUEST_SITES = ATTACHMENTS.register(
            "quest_sites", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.quest.QuestSites::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.quest.QuestSites.CODEC.fieldOf("sites")).build());

    /** Die Spuren der verschollenen Expedition: Basislager, Samen, wo die Lager liegen und welche gebaut sind (seit 3.3.10, an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionTrails>> EXPEDITIONS =
            ATTACHMENTS.register("expedition_trails", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionTrails::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionTrails.CODEC.fieldOf("trails")).build());

    /** Welche Geister des Geisterdorfs ein Spieler zu Ende gehört hat (Bit je Geist; seit 3.3.11, bleibt nach dem Tod). */
    public static final Supplier<AttachmentType<Integer>> GHOST_STORIES = ATTACHMENTS.register("ghost_stories",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("heard")).copyOnDeath().build());

    /**
     * Wie weit der Blick eines Basilisken jemanden schon versteinert hat (seit 3.4.0; 0 bis 100). Nur er selbst bekommt es zugeschickt –
     * für die Steinschicht am Rand des Bildschirms (siehe {@code entity.creature.basilisk.StoneGaze}). Nach dem Tod ist der Stein fort.
     */
    public static final Supplier<AttachmentType<Integer>> STONE_GAZE = ATTACHMENTS.register("stone_gaze",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("stone"))
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());

    /** Wie viele vergebliche Versuche, es zu zähmen, ein wildes Tier schon erlebt hat (seit 1.1, siehe {@code entity.creature.Taming}). */
    public static final Supplier<AttachmentType<Integer>> TAMING = ATTACHMENTS.register("taming",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("attempts")).build());

    /** Wann der Blick zuletzt traf (Spielzeit; nicht gespeichert – erst danach bröckelt der Stein). */
    public static final Supplier<AttachmentType<Long>> STONE_GAZE_AT = ATTACHMENTS.register("stone_gaze_at",
            () -> AttachmentType.builder(() -> 0L).build());

    /** Ein Wesen, das als Stein still steht (seine Gedanken ruhen, bis der Stein aufspringt; seit 3.4.0). */
    public static final Supplier<AttachmentType<Boolean>> STONE_FROZEN = ATTACHMENTS.register("stone_frozen",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("frozen")).build());

    /** Die Taubenpost (seit 3.4.9, an der Oberwelt): alle Brieftauben, die gerade unterwegs sind, mit ihrer Post. */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.PigeonPost>> PIGEON_POST =
            ATTACHMENTS.register("pigeon_post", () -> AttachmentType.builder(io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.PigeonPost::new)
                    .serialize(io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.PigeonPost.CODEC.fieldOf("post")).build());

    /**
     * Bei welchen Reichen ein Spieler in ihren Farben enttarnt ist – und bis wann (Spielzeit; seit 3.7.7, siehe
     * {@code war.Disguise}). Bleibt nach dem Tod.
     */
    /**
     * Die Sagen vom Lagerfeuer (seit 3.7.9): von welchen Orten Wanderer dem Spieler erzählt haben, wo sie liegen und ob er schon dort war
     * ({@link io.github.sirschrolli.kingdomsatwar.campfire.Sagas}).
     */
    public static final Supplier<AttachmentType<java.util.List<io.github.sirschrolli.kingdomsatwar.campfire.Sagas.Legend>>> LEGENDS =
            ATTACHMENTS.register("legends", () -> AttachmentType.<java.util.List<io.github.sirschrolli.kingdomsatwar.campfire.Sagas.Legend>>builder(
                    () -> java.util.List.of())
                    .serialize(io.github.sirschrolli.kingdomsatwar.campfire.Sagas.Legend.CODEC.listOf().fieldOf("legends")).copyOnDeath().build());

    public static final Supplier<AttachmentType<java.util.Map<String, Long>>> DISGUISE_BURNT = ATTACHMENTS.register("disguise_burnt",
            () -> AttachmentType.<java.util.Map<String, Long>>builder(() -> new java.util.HashMap<>())
                    .serialize(Codec.unboundedMap(Codec.STRING, Codec.LONG)
                            .xmap(map -> (java.util.Map<String, Long>) new java.util.HashMap<>(map), map -> map)
                            .fieldOf("burnt"))
                    .copyOnDeath().build());

    /**
     * Die Strichliste für die Fortschritte (seit 1.0 Beta 17): wie oft der Spieler etwas getan hat, das Minecraft nicht zählt
     * ({@link io.github.sirschrolli.kingdomsatwar.advancement.Tally}). Bleibt nach dem Tod.
     */
    public static final Supplier<AttachmentType<java.util.Map<String, Integer>>> TALLY = ATTACHMENTS.register("tally",
            () -> AttachmentType.<java.util.Map<String, Integer>>builder(() -> java.util.Map.of())
                    .serialize(Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("tally"), tally -> !tally.isEmpty())
                    .copyOnDeath().build());

    /** Der Kalender der Jahreszeiten (an der Oberwelt; seit 1.1, geht auch an die Spieler dort). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.season.SeasonCalendar>> SEASON_CALENDAR = ATTACHMENTS.register(
            "season_calendar", () -> AttachmentType.builder(() -> io.github.sirschrolli.kingdomsatwar.season.SeasonCalendar.NONE)
                    .serialize(io.github.sirschrolli.kingdomsatwar.season.SeasonCalendar.CODEC, io.github.sirschrolli.kingdomsatwar.season.SeasonCalendar::known)
                    .sync(io.github.sirschrolli.kingdomsatwar.season.SeasonCalendar.STREAM_CODEC).build());

    /**
     * Das Schloss an einem Fass von Minecraft (seit 1.1, {@link io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks}): Nur verschlossene
     * Fässer tragen diesen Anhang. Zum Spiel gelangt er ohne die PIN.
     */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.lock.BarrelLock>> BARREL_LOCK = ATTACHMENTS.register("barrel_lock",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.lock.BarrelLock(net.minecraft.util.Util.NIL_UUID, 0))
                    .serialize(io.github.sirschrolli.kingdomsatwar.lock.BarrelLock.CODEC)
                    .sync(io.github.sirschrolli.kingdomsatwar.lock.BarrelLock.STREAM_CODEC).build());

    private ModAttachments() {}
}
