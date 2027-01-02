package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
import java.util.LinkedHashMap;
import java.util.Map;

/** Texte von {@code /kaw boss}, {@code /kaw structure} und {@code /kaw dim} (seit 1.1.2): Namen aller Orte und Meldungen. */
final class PlaceLang {
    private PlaceLang() {}

    static void register(HeroLang.Text text) {
        // die Dimensionen, die noch fehlten
        text.add("command.kingdomsatwar.dim.name.abgrund", "in the Abyss", "im Abgrund");
        text.add("command.kingdomsatwar.dim.name.urmeer", "in the Primordial Sea", "im Urmeer");
        text.add("command.kingdomsatwar.dim.name.feenreich", "in the Fae Realm", "im Feenreich");

        // Suchen und Reisen
        text.add("command.kingdomsatwar.locate.where", "%s %s", "%s %s");
        text.add("command.kingdomsatwar.locate.site", "%s: %s", "%s: %s");
        text.add("command.kingdomsatwar.locate.boss", "%s – %s: %s", "%s – %s: %s");
        text.add("command.kingdomsatwar.locate.distance", " (%s blocks away)", " (%s Blöcke entfernt)");
        text.add("command.kingdomsatwar.locate.none", "Nothing found: %s %s.", "Nichts gefunden: %s %s.");
        text.add("command.kingdomsatwar.locate.click", "Click to travel there: %s %s", "Klicken, um hinzureisen: %s %s");
        text.add("command.kingdomsatwar.locate.arrived", "Arrived: %s %s (%s, %s, %s).", "Angekommen: %s %s (%s, %s, %s).");
        text.add("command.kingdomsatwar.locate.denied", "Travelling by click needs cheats (operator rights).",
                "Zum Hinreisen per Klick brauchst du Cheats (Operator-Rechte).");

        // Bosse wecken und zurücksetzen
        text.add("command.kingdomsatwar.boss.awakened", "%s awakens!", "%s erwacht!");
        text.add("command.kingdomsatwar.boss.already_awake", "%s is already awake.", "%s ist schon wach.");
        text.add("command.kingdomsatwar.boss.reset", "%s rests again – the lair is reset.", "%s ruht wieder – der Hort ist zurückgesetzt.");
        text.add("command.kingdomsatwar.boss.no_lair", "%1$s: the heart of the lair is missing (%2$s).",
                "%1$s: Der Kern des Horts fehlt (%2$s).");
        text.add("command.kingdomsatwar.boss.cannot_awaken", "%s cannot be awakened right now.", "%s lässt sich gerade nicht wecken.");

        Map<String, String[]> names = names();
        // die Bauwerke von 2.0 bringen ihre Namen mit
        for (var wonder : io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders.all()) {
            names.put(wonder.place(), new String[] {wonder.english(), wonder.deutsch()});
        }
        for (KawPlaces.Site site : KawPlaces.sites()) {
            String[] name = names.remove(site.id());
            if (name == null) {
                throw new IllegalStateException("Kein Name für den Ort " + site.id());
            }
            text.add("place.kingdomsatwar." + site.id(), name[0], name[1]);
        }
        if (!names.isEmpty()) {
            throw new IllegalStateException("Namen ohne Ort: " + names.keySet());
        }
    }

    /** Name jedes Orts: englisch, deutsch. */
    private static Map<String, String[]> names() {
        Map<String, String[]> map = new LinkedHashMap<>();
        // Oberwelt
        map.put("sternensturz", new String[] {"Fallen Star", "Sternensturz"});
        map.put("wasserstollen", new String[] {"Aqueduct of the Ancients", "Wasserstollen der Alten"});
        map.put("gezeitenschrein", new String[] {"Tide Shrine", "Gezeitenschrein"});
        map.put("seedrachengebeine", new String[] {"Sea Dragon Bones", "Gebeine eines Seedrachen"});
        map.put("karawanserei", new String[] {"Caravanserai", "Karawanserei"});
        map.put("schlangentempel", new String[] {"Serpent Temple", "Schlangentempel"});
        map.put("hexenbaum", new String[] {"Witch Tree", "Hexenbaum"});
        map.put("frostgrotte", new String[] {"Frost Grotto", "Frostgrotte"});
        map.put("raeuberlager", new String[] {"Bandit Camp", "Räuberlager"});
        map.put("koehlerei", new String[] {"Charcoal Burners' Camp", "Köhlerei"});
        map.put("glutpforte", new String[] {"Ember Gate", "Glutpforte"});
        map.put("muschelfeld", new String[] {"Clam Field", "Muschelfeld"});
        map.put("korallenpalast", new String[] {"Coral Palace", "Korallenpalast"});
        map.put("verschuettetes_kloster", new String[] {"Buried Abbey", "Verschüttetes Kloster"});
        map.put("stille_kathedrale", new String[] {"Silent Cathedral", "Stille Kathedrale"});
        map.put("pruefungsarena", new String[] {"Arena of Trials", "Arena der Prüfungen"});
        map.put("gruft", new String[] {"Crypt of the Forgotten", "Gruft der Vergessenen"});
        map.put("brutgrotte", new String[] {"Brood Grotto", "Brutgrotte"});
        map.put("zwergenhalle", new String[] {"Dwarven Hall", "Zwergenhalle"});
        map.put("trollhoehle", new String[] {"Troll Den", "Trollhöhle"});
        map.put("labyrinth", new String[] {"Labyrinth", "Labyrinth"});
        map.put("spiegel", new String[] {"Ancient Mirror", "Alter Spiegel"});
        map.put("dungeon", new String[] {"Dungeon Entrance", "Dungeoneingang"});
        // seit 3.4.2: die Eingänge je Art des Dungeons
        map.put("dungeon_gruft", new String[] {"Dungeon Entrance (Crypt)", "Dungeoneingang (Gruft)"});
        map.put("dungeon_schmiede", new String[] {"Dungeon Entrance (Forge)", "Dungeoneingang (Schmiede)"});
        map.put("dungeon_eisgewoelbe", new String[] {"Dungeon Entrance (Ice Vault)", "Dungeoneingang (Eisgewölbe)"});
        map.put("dungeon_versunkener_tempel", new String[] {"Dungeon Entrance (Sunken Temple)", "Dungeoneingang (Versunkener Tempel)"});
        map.put("dungeon_sandgrab", new String[] {"Dungeon Entrance (Sand Tomb)", "Dungeoneingang (Sandgrab)"});
        map.put("dungeon_spinnennest", new String[] {"Dungeon Entrance (Spider Nest)", "Dungeoneingang (Spinnennest)"});
        map.put("dungeon_pilzhoehle", new String[] {"Dungeon Entrance (Fungal Cave)", "Dungeoneingang (Pilzhöhle)"});
        map.put("dungeon_uhrwerk", new String[] {"Dungeon Entrance (Clockwork)", "Dungeoneingang (Uhrwerk)"});
        map.put("fallentempel", new String[] {"Trap Temple", "Fallentempel"});
        map.put("duenenruine", new String[] {"Dune Ruin", "Dünenruine"});
        map.put("ausgrabung", new String[] {"Dig Site", "Ausgrabung"});
        map.put("expeditionslager", new String[] {"Expedition Base Camp", "Basislager der Expedition"});
        map.put("geisterdorf", new String[] {"Ghost Village", "Geisterdorf"});
        map.put("basiliskenbrunnen", new String[] {"Basilisk Well", "Basiliskenbrunnen"});
        map.put("totenacker", new String[] {"Forsaken Graveyard", "Totenacker"});
        map.put("zyklopeninsel", new String[] {"Cyclops' Isle", "Zyklopeninsel"});
        map.put("wahrsagerzelt", new String[] {"Fortune Teller's Tent", "Wahrsagerzelt"});
        map.put("vulkan", new String[] {"Volcano", "Vulkan"});
        map.put("drachenfels", new String[] {"Dragon's Crag", "Drachenfels"});
        map.put("tiefer_kerker", new String[] {"Deep Dungeon", "Tiefer Kerker"});
        map.put("piratenschiff", new String[] {"Pirate Ship", "Piratenschiff"});
        map.put("piratenbucht", new String[] {"Pirate Bay", "Piratenbucht"});
        map.put("schatzinsel", new String[] {"Treasure Isle", "Schatzinsel"});
        map.put("raubritterburg", new String[] {"Robber Baron's Castle", "Raubritterburg"});
        map.put("fehlerzone", new String[] {"Error Zone", "Fehlerzone"});
        map.put("versunkener_tempel", new String[] {"Sunken Temple", "Versunkener Tempel"});
        map.put("atoll", new String[] {"Sunken Atoll", "Versunkenes Atoll"});
        map.put("vulkankrater", new String[] {"Pyrrhon's Volcanic Crater", "Pyrrhons Vulkankrater"});
        map.put("gletscherkessel", new String[] {"Glaciara's Glacier Basin", "Glaciaras Gletscherkessel"});
        map.put("sturmgipfel", new String[] {"Voltarion's Storm Peaks", "Voltarions Sturmgipfel"});
        map.put("uralter_hain", new String[] {"Verdantis' Ancient Grove", "Verdantis' Uralter Hain"});
        map.put("felsschlucht", new String[] {"Terragon's Rift", "Terragons Felsschlucht"});
        map.put("versunkene_grotte", new String[] {"Thalassa's Sunken Grotto", "Thalassas Versunkene Grotte"});
        map.put("magierturm_feuer", new String[] {"Mage Tower of Fire", "Magierturm des Feuers"});
        map.put("magierturm_eis", new String[] {"Mage Tower of Ice", "Magierturm des Eises"});
        map.put("magierturm_blitz", new String[] {"Mage Tower of Lightning", "Magierturm des Blitzes"});
        map.put("magierturm_natur", new String[] {"Mage Tower of Nature", "Magierturm der Natur"});
        map.put("magierturm_erde", new String[] {"Mage Tower of Earth", "Magierturm der Erde"});
        map.put("magierturm_wasser", new String[] {"Mage Tower of Water", "Magierturm des Wassers"});
        map.put("fachwerkdorf", new String[] {"Timber-Frame Village", "Fachwerkdorf"});
        map.put("nordisches_dorf", new String[] {"Nordic Village", "Nordisches Dorf"});
        map.put("lehmdorf", new String[] {"Clay Village", "Lehmdorf"});
        map.put("pfahldorf", new String[] {"Stilt Village", "Pfahldorf"});
        map.put("vampirdorf", new String[] {"Vampire Village", "Vampirdorf"});
        map.put("stammburg", new String[] {"Realm Castle", "Stammburg"});
        map.put("wachturm", new String[] {"Watchtower", "Wachturm"});
        map.put("siegelkreis", new String[] {"Seal Circle", "Siegelkreis"});
        // Nether
        map.put("aschenesse", new String[] {"Ash Forge", "Aschenesse"});
        map.put("flammenheiligtum", new String[] {"Flame Sanctuary", "Flammenheiligtum"});
        map.put("phasenheiligtum", new String[] {"Phase Sanctuary", "Phasenheiligtum"});
        map.put("hortfeste", new String[] {"Hoard Fortress", "Hortfeste"});
        map.put("riesengebeine", new String[] {"Giant Bones", "Riesengebeine"});
        map.put("verlorene_pforte", new String[] {"Lost Gate", "Verlorene Pforte"});
        // End
        map.put("sternwarte", new String[] {"Starwatch", "Sternwarte"});
        // Schattenwelt
        map.put("zitadelle", new String[] {"Shadow Citadel", "Schattenzitadelle"});
        map.put("seelenpferch", new String[] {"Soul Pen", "Seelenpferch"});
        map.put("umbrerdorf", new String[] {"Umbran Village", "Dorf der Umbrer"});
        map.put("mondtempel", new String[] {"Moon Temple", "Mondtempel"});
        map.put("kristallmine", new String[] {"Crystal Mine", "Kristallmine"});
        map.put("leuchtturm", new String[] {"Lighthouse", "Leuchtturm"});
        map.put("ruine_der_alten_welt", new String[] {"Ruin of the Old World", "Ruine der alten Welt"});
        // Leere
        map.put("thron", new String[] {"Throne of the Ancients", "Thron der Alten"});
        map.put("sternennetz", new String[] {"Star Web", "Sternennetz"});
        // Abgrund
        map.put("schlund_der_welten", new String[] {"Maw of Worlds", "Schlund der Welten"});
        map.put("uhrturm", new String[] {"Clock Tower", "Uhrturm"});
        // Urmeer
        map.put("krakenschlund", new String[] {"Kraken's Maw", "Krakenschlund"});
        map.put("meeresdorf", new String[] {"Sea Village", "Meeresdorf"});
        map.put("hexengrotte", new String[] {"Witch Grotto", "Hexengrotte"});
        // Feenreich
        map.put("mondhain", new String[] {"Moon Grove", "Mondhain"});
        map.put("zauberbuehne", new String[] {"Magic Stage", "Zauberbühne"});
        map.put("mondsteinbruch", new String[] {"Moonstone Quarry", "Mondsteinbruch"});
        return map;
    }
}
