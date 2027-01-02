package io.github.sirschrolli.kingdomsatwar.advancement;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Wo man etwas findet – die Ortsangaben in den Beschreibungen des {@link Catalogue}. Sie folgen den Daten der Welt (Biome der Wesen, Erze
 * und wilden Pflanzen); die Bauwerke von Minecraft gibt es in der Mod nicht mehr, also nennt sie auch keiner.
 */
public enum Where {
    // ---- Landschaften der Oberwelt
    FARM("on pastures and in villages", "auf Weiden und in Dörfern"),
    MEADOW("on meadows and plains", "auf Wiesen und in Ebenen"),
    FOREST("in forests", "in Wäldern"),
    NORTH("in the forests of the north", "in den Wäldern des Nordens"),
    JUNGLE("in the jungle", "im Dschungel"),
    SAVANNA("in the savanna", "in der Savanne"),
    HILLS("in the mountains", "in den Bergen"),
    SNOW("in snow and ice", "in Schnee und Eis"),
    PEAKS("on icy peaks", "auf vereisten Gipfeln"),
    SWAMP("in swamps and moors", "in Sümpfen und Mooren"),
    DESERT("in the desert", "in der Wüste"),
    FLOWERS("where flowers bloom", "wo Blumen blühen"),
    ASH("in the ash fields", "in den Aschefeldern"),
    GORGES("in rock gorges and on windswept heights", "in Felsschluchten und auf windigen Höhen"),
    PRIMEVAL("in the primeval forest", "im Urhain"),
    CORAL("on coral coasts and in mangroves", "an Korallenküsten und in Mangroven"),
    COAST("on the coasts", "an den Küsten"),
    RIVER("in rivers and ponds", "in Flüssen und Teichen"),
    SHALLOWS("in the shallow water of rivers and swamps", "im seichten Wasser der Flüsse und Sümpfe"),
    BANKS("on the banks of rivers and lakes", "am Ufer von Flüssen und Seen"),
    SEA("in the sea", "im Meer"),
    WARM_SEA("in warm seas", "in warmen Meeren"),
    DEEP_SEA("in the deep sea", "in der Tiefsee"),
    COLD_SEA("in cold seas", "in kalten Meeren"),
    ICE_SEA("in the frozen ocean", "im Eismeer"),
    SHELLS("in the shells on the seabed", "in den Muscheln am Meeresgrund"),
    GUARDED("in coral palaces and sunken temples", "in Korallenpalästen und versunkenen Tempeln"),
    CAVES("in caves", "in Höhlen"),
    DRIPSTONE("in dripstone caves", "in Tropfsteinhöhlen"),
    SULFUR("in sulfur caves", "in Schwefelhöhlen"),
    DEEP_DARK("in the deep dark", "im Tiefen Dunkel"),
    INFESTED("in the infested stone of the mountains", "im befallenen Gestein der Berge"),
    UNDERGROUND("deep under the Overworld", "tief unter der Oberwelt"),
    PALE("in the pale garden", "im Blassen Garten"),
    OVERWORLD("in the Overworld", "in der Oberwelt"),
    WOODS("in forests and on meadows", "in Wäldern und auf Wiesen"),
    HOT("in deserts and badlands", "in Wüsten und Tafelbergen"),
    WINDY("on windswept heights and stormy coasts", "auf windigen Höhen und an Sturmküsten"),
    STEPPES("on wide plains and in savannas", "in weiten Ebenen und Savannen"),
    WETLANDS("on beaches and in swamps", "an Stränden und in Sümpfen"),
    COMPASS("where the dragon compass points", "dort, wohin der Drachenkompass zeigt"),
    FIELD("on the fields and in the chests of the villages", "auf den Feldern und in den Truhen der Dörfer"),
    WILD("wild on meadows and in forests", "wild auf Wiesen und in Wäldern"),
    // ---- Zeiten
    NIGHT("at night in the Overworld", "nachts in der Oberwelt"),
    SLEEPLESS("above those who do not sleep", "über denen, die nicht schlafen"),
    THUNDER("in thunderstorms", "bei Gewitter"),
    BLOOD_MOON("with the monsters of the blood moon", "bei den Ungeheuern des Blutmonds"),
    HUNT("in the Wild Hunt", "in der Wilden Jagd"),
    // ---- Unter Leuten
    VILLAGE("in villages", "in Dörfern"),
    VILLAGE_EDGE("at a dark stall in the villages", "an einem dunklen Stand in den Dörfern"),
    SETTLEMENT("in your own settlement", "in deiner eigenen Siedlung"),
    HANDMADE("where someone builds it from blocks and a carved pumpkin", "wo ihn jemand aus Blöcken und einem geschnitzten Kürbis baut"),
    ROADS("on the roads of the Overworld", "auf den Straßen der Oberwelt"),
    INN("in inns and on the roads", "in Herbergen und unterwegs"),
    DIG("at dig sites and in the expedition camp", "an Ausgrabungen und im Lager der Expedition"),
    TENT("in the fortune teller's tent", "im Zelt der Wahrsagerin"),
    CAMPFIRE("at a campfire at night", "nachts am Lagerfeuer"),
    TOURNEY("at tournaments", "beim Turnier"),
    COURT("at the courts of the realms", "an den Höfen der Reiche"),
    CASTLES("in the castles of the realms", "in den Burgen der Reiche"),
    HOSTS("in the armies the realms send to war", "in den Heeren, die die Reiche in den Krieg schicken"),
    BORDERS("on the borders of the realms", "an den Grenzen der Reiche"),
    BANDITS("on lonely roads and in bandit camps", "auf einsamen Straßen und in Räuberlagern"),
    PIRATES("on pirate ships and in pirate bays", "auf Piratenschiffen und in Piratenbuchten"),
    PATROLS("in roaming patrols and in bandit camps", "in umherziehenden Streifen und in Räuberlagern"),
    RAVENROCK("in the Robber Baron's Castle", "in der Raubritterburg"),
    CAPTIVE("captive in the jail of the Robber Baron's Castle", "gefangen im Verlies der Raubritterburg"),
    ARENA("in the Arena of Trials", "in der Arena der Prüfungen"),
    GHOSTS("in the ghost village", "im Geisterdorf"),
    // ---- Wie man an sie kommt
    CROSSBREED("where a horse and a donkey fall in love", "wo Pferd und Esel zueinanderfinden"),
    SNIFFER_EGG("where a buried egg from a clam field hatches", "wo ein vergrabenes Ei aus einem Muschelfeld schlüpft"),
    DRIED_GHAST("where a dried ghast lies in water", "wo ein ausgetrockneter Ghast im Wasser liegt"),
    ASTRAY("where an ember boar strays into the Overworld", "wo sich ein Glutkeiler in die Oberwelt verirrt"),
    DRAGON_EGG("where a dragon egg hatches", "wo ein Drachenei schlüpft"),
    SUMMONED("where soul sand and three skulls summon it", "wo ihn Seelensand und drei Schädel beschwören"),
    BUTTERFLIES("where someone strikes down one butterfly too many", "wo jemand einen Schmetterling zu viel erschlägt"),
    CHEST("in structures, disguised as a chest", "in Bauwerken, als Truhe getarnt"),
    VERDANTIS("with the nature dragon Verdantis", "beim Naturdrachen Verdantis"),
    MOTHS("with the moth queen", "bei der Mottenkönigin"),
    WEAVER("with the star weaver", "bei der Sternenweberin"),
    TOWER("in the mage tower", "im Magierturm"),
    TOWERS("in the towers of the archmages", "in den Türmen der Erzmagier"),
    LAIR("in its lair, the dragon compass knows the way", "in seinem Nest, der Drachenkompass kennt den Weg"),
    HOARD("in the hoards of the great dragons", "in den Schätzen der großen Drachen"),
    MIRROR("behind the old mirrors", "hinter den alten Spiegeln"),
    CREATION("at the end of all paths", "am Ende aller Wege"),
    ENCHANTING("at the enchanting table", "am Zaubertisch"),
    // ---- Die anderen Welten
    NETHER("in the Nether", "im Nether"),
    NETHER_LAVA("on the lava seas of the Nether", "auf den Lavaseen des Nethers"),
    NETHER_FORT("in the ash forges of the Nether", "in den Aschenessen des Nethers"),
    NETHER_GOLD("in the hoard fortresses of the Nether", "in den Hortfesten des Nethers"),
    END("in the End", "im End"),
    SHADOW("in the Shadow World", "in der Schattenwelt"),
    FAE("in the Fae Realm", "im Feenreich"),
    VOID("in the Void", "in der Leere"),
    ABYSS("in the Abyss", "im Abgrund"),
    URMEER("in the Primordial Sea", "im Urmeer"),
    // ---- Dungeons
    CRYPT("in the dungeon “Crypt”", "im Dungeon „Gruft“"),
    FORGE("in the dungeon “Forge”", "im Dungeon „Schmiede“"),
    ICE_VAULT("in the dungeon “Ice Vault”", "im Dungeon „Eisgewölbe“"),
    SUNKEN("in the dungeon “Sunken Temple”", "im Dungeon „Versunkener Tempel“"),
    TOMB("in the dungeon “Sand Tomb”", "im Dungeon „Sandgrab“"),
    NEST("in the dungeon “Spider Nest”", "im Dungeon „Spinnennest“"),
    FUNGAL("in the dungeon “Fungal Cave”", "im Dungeon „Pilzhöhle“"),
    CLOCKWORK("in the dungeon “Clockwork”", "im Dungeon „Uhrwerk“"),
    DUNGEON("at the end of a very hard dungeon", "am Ende eines sehr schweren Dungeons"),
    DUNGEON_ROOMS("in the rooms of the dungeons", "in den Räumen der Dungeons"),
    DUNGEONS("in the chests of the dungeons", "in den Truhen der Dungeons");

    public final String en;
    public final String de;

    Where(String en, String de) {
        this.en = en;
        this.de = de;
    }

    /** Ohne {@code advancements.kingdomsatwar.}: So nennt ihn {@link Catalogue.Words#pattern}. */
    public String key() {
        return "advancements.kingdomsatwar.where." + this.name().toLowerCase(Locale.ROOT);
    }

    public Component text() {
        return Component.translatable(this.key());
    }
}
