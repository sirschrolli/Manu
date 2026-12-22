package io.github.sirschrolli.kingdomsatwar.advancement;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Wo man etwas findet – die Ortsangaben in den Beschreibungen des {@link Catalogue}. */
public enum Where {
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
    SEA("in the sea", "im Meer"),
    WARM_SEA("in warm seas", "in warmen Meeren"),
    DEEP_SEA("in the deep sea", "in der Tiefsee"),
    MONUMENT("in the ruins on the seabed", "in den Ruinen am Meeresgrund"),
    CAVES("in caves", "in Höhlen"),
    LUSH("in lush caves", "in üppigen Höhlen"),
    DRIPSTONE("in dripstone caves", "in Tropfsteinhöhlen"),
    SULFUR("in sulfur caves", "in Schwefelhöhlen"),
    DEEP_DARK("in the deep dark", "in der Tiefen Dunkelheit"),
    CHAMBERS("in the trial vaults of the deep", "in den Prüfungsgewölben der Tiefe"),
    PALE("in the pale garden", "im Bleichen Garten"),
    NIGHT("at night in the Overworld", "nachts in der Oberwelt"),
    SLEEPLESS("above those who do not sleep", "über denen, die nicht schlafen"),
    THUNDER("in thunderstorms", "bei Gewitter"),
    CHEST("disguised as a chest underground", "unter Tage, als Truhe getarnt"),
    VILLAGE("in villages", "in Dörfern"),
    TOWN("in your settlement, built by hand", "in deiner Siedlung, von Hand gebaut"),
    ROADS("on the roads of the Overworld", "auf den Straßen der Oberwelt"),
    INN("in inns and on the roads", "in Herbergen und unterwegs"),
    DIG("at dig sites and in the expedition camp", "an Ausgrabungen und im Lager der Expedition"),
    TENT("in her tent", "in ihrem Zelt"),
    CAMPFIRE("at a campfire at night", "nachts am Lagerfeuer"),
    TOURNEY("at tournaments", "beim Turnier"),
    COURT("at the courts of the realms", "an den Höfen der Reiche"),
    CASTLES("in the castles of the realms", "in den Burgen der Reiche"),
    BANDITS("on lonely roads and in bandit camps", "auf einsamen Straßen und in Räuberlagern"),
    PIRATES("on pirate ships and in pirate bays", "auf Piratenschiffen und in Piratenbuchten"),
    RAIDS("in patrols and raids", "in Streifen und bei Überfällen"),
    GHOSTS("in the ghost village", "im Geisterdorf"),
    HUNT("in the Wild Hunt", "in der Wilden Jagd"),
    NETHER("in the Nether", "im Nether"),
    NETHER_LAVA("on the lava seas of the Nether", "auf den Lavaseen des Nethers"),
    NETHER_FORT("in the ash forges of the Nether", "in den Aschenessen des Nethers"),
    END("in the End", "im End"),
    SHADOW("in the Shadow World", "in der Schattenwelt"),
    FAE("in the Fae Realm", "im Feenreich"),
    VOID("in the Void", "in der Leere"),
    ABYSS("in the Abyss", "im Abgrund"),
    URMEER("in the Primordial Sea", "im Urmeer"),
    OVERWORLD("in the Overworld", "in der Oberwelt"),
    UNDERGROUND("deep under the Overworld", "tief unter der Oberwelt"),
    MIRROR("behind the old mirror", "hinter dem alten Spiegel"),
    TOWER("in its mage tower", "in seinem Magierturm"),
    LAIR("in its lair, the dragon compass knows the way", "in seinem Nest, der Drachenkompass kennt den Weg"),
    CRYPT("in the dungeon “Crypt”", "im Dungeon „Gruft“"),
    FORGE("in the dungeon “Forge”", "im Dungeon „Schmiede“"),
    ICE_VAULT("in the dungeon “Ice Vault”", "im Dungeon „Eisgewölbe“"),
    SUNKEN("in the dungeon “Sunken Temple”", "im Dungeon „Versunkener Tempel“"),
    TOMB("in the dungeon “Sand Tomb”", "im Dungeon „Sandgrab“"),
    NEST("in the dungeon “Spider Nest”", "im Dungeon „Spinnennest“"),
    FUNGAL("in the dungeon “Mushroom Cave”", "im Dungeon „Pilzhöhle“"),
    CLOCKWORK("in the dungeon “Clockwork”", "im Dungeon „Uhrwerk“"),
    DUNGEON("at the end of a dungeon", "am Ende eines Dungeons"),
    DUNGEONS("in the chests of the dungeons", "in den Truhen der Dungeons"),
    TOWERS("in the towers of the archmages", "in den Türmen der Erzmagier"),
    FIELD("on fields and in village chests", "auf Feldern und in Dorftruhen");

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
