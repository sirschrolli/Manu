package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Zubehörs (2.0): Ringe, Amulette, Armreife, Gürtel, ihre Wirkungen, das Zubehörfenster und der getragene Rucksack. */
final class AccessoryLang {
    private AccessoryLang() {}

    private static void item(HeroLang.Text text, String id, String english, String deutsch, String loreEnglish, String loreDeutsch) {
        text.add("item.kingdomsatwar." + id, english, deutsch);
        text.add("lore.kingdomsatwar." + id + ".1", loreEnglish, loreDeutsch);
    }

    static void register(HeroLang.Text text) {
        // --- Ringe ---
        item(text, "strength_ring", "Ring of Strength", "Ring der Stärke",
                "A fire opal that glows in the fist.", "Ein Feueropal, der in der Faust glüht.");
        item(text, "life_ring", "Ring of Life", "Ring des Lebens",
                "Fae rose quartz beats like a second heart.", "Rosenquarz aus dem Feenreich schlägt wie ein zweites Herz.");
        item(text, "swiftness_ring", "Ring of Haste", "Ring der Eile",
                "Phasite leaps ahead of every step.", "Phasit springt jedem Schritt voraus.");
        item(text, "warding_ring", "Ring of Warding", "Ring des Schutzes",
                "A diamond that turns blows aside.", "Ein Diamant, der Hiebe abweist.");
        item(text, "miner_ring", "Miner's Ring", "Ring des Bergmanns",
                "The echo crystal hears where the stone gives way.", "Der Hallkristall hört, wo der Stein nachgibt.");
        item(text, "fortune_ring", "Ring of Fortune", "Ring des Glücks",
                "An emerald clover – luck for every chest.", "Ein Kleeblatt aus Smaragd – Glück für jede Truhe.");
        item(text, "reach_ring", "Ring of Reach", "Ring der Weite",
                "With an ender pearl, the hand reaches farther.", "Mit einer Enderperle greift die Hand weiter.");
        item(text, "vampire_ring", "Vampire Ring", "Ring des Vampirs",
                "Dusk quartz drinks what the blade spills.", "Dämmerquarz trinkt, was die Klinge vergießt.");
        // --- Amulette ---
        item(text, "ember_amulet", "Ember Amulet", "Glutamulett",
                "An ember wyrm scale that fears no flame.", "Eine Glutwurmschuppe, die keine Flamme fürchtet.");
        item(text, "tide_amulet", "Tide Amulet", "Gezeitenamulett",
                "Aquamarine from the primal sea holds its breath.", "Aquamarin aus dem Urmeer hält den Atem an.");
        item(text, "moon_amulet", "Moon Amulet", "Mondamulett",
                "Moonstone sees even in the darkest night.", "Mondstein sieht auch in der dunkelsten Nacht.");
        item(text, "heart_amulet", "Heart Amulet", "Herzamulett",
                "It heals slowly, but it never tires.", "Es heilt langsam, aber es wird nie müde.");
        item(text, "summit_amulet", "Summit Amulet", "Gipfelamulett",
                "Its wearer climbs like a mountain goat.", "Wer es trägt, steigt wie eine Gämse.");
        item(text, "feather_amulet", "Feather Amulet", "Federamulett",
                "Light as a feather – even when falling.", "Leicht wie eine Feder – auch im Fallen.");
        item(text, "chaos_amulet", "Chaos Amulet", "Chaosamulett",
                "More strength, less armor: the abyss always takes something.", "Mehr Kraft, weniger Schutz: Der Abgrund nimmt immer etwas.");
        item(text, "blood_moon_amulet", "Blood Moon Amulet", "Blutmondamulett",
                "Four shards of the blood moon, still warm and thirsty.", "Vier Splitter des Blutmonds, noch warm und durstig.");
        // --- Armreife ---
        item(text, "force_bracelet", "Bracelet of Force", "Wuchtreif",
                "Every blow drives the foe back.", "Jeder Schlag treibt den Feind zurück.");
        item(text, "steadfast_bracelet", "Steadfast Bracelet", "Standreif",
                "Obsidian yields to no push.", "Obsidian weicht keinem Stoß.");
        item(text, "bulwark_bracelet", "Bulwark Bracelet", "Bollwerkreif",
                "Mithril and diamond harden any armor.", "Mithril und Diamant härten jeden Panzer.");
        item(text, "quick_bracelet", "Quick Bracelet", "Flinkreif",
                "Sea silver, quick as the current.", "Seesilber, flink wie die Strömung.");
        item(text, "magnet_bracelet", "Magnet Bracelet", "Magnetreif",
                "What lies on the ground comes by itself – sneak to stop it.", "Was am Boden liegt, kommt von selbst – Schleichen hält es auf.");
        item(text, "thorn_bracelet", "Thorn Bracelet", "Dornenreif",
                "Whoever strikes gets pricked.", "Wer zuschlägt, sticht sich selbst.");
        // --- Gürtel ---
        item(text, "traveler_belt", "Traveler's Belt", "Wandergürtel",
                "For long roads and short falls.", "Für lange Wege und kurze Stürze.");
        item(text, "power_belt", "Belt of Power", "Kraftgürtel",
                "The blaze rod in the buckle glows with strength.", "Die Lohenrute in der Schnalle glüht vor Kraft.");
        item(text, "leaper_belt", "Leaper's Belt", "Sprunggürtel",
                "A slimeball in the buckle springs every jump.", "Ein Schleimball in der Schnalle federt jeden Sprung.");
        item(text, "swimmer_belt", "Swimmer's Belt", "Schwimmgürtel",
                "A pearl from the primal sea carries you through the water.", "Eine Perle aus dem Urmeer trägt durchs Wasser.");
        item(text, "vitality_belt", "Belt of Vitality", "Lebensgürtel",
                "A golden apple set in leather.", "Ein goldener Apfel, in Leder gefasst.");
        // --- Relikte der Hüter ---
        item(text, "jailer_bracelet", "Jailer's Cuff", "Kerkerreif",
                "Gorrak's shackle – it no longer fears the embers.", "Gorraks Fessel – sie fürchtet keine Glut mehr.");
        item(text, "chorus_ring", "Chorus Ring", "Chorusring",
                "A blossom from the warden's garden: light steps, long reach.", "Eine Blüte aus dem Garten des Hüters: leichte Schritte, weiter Griff.");
        item(text, "archivist_amulet", "Archivist's Amulet", "Amulett des Archivars",
                "It reads in the dark and reaches the highest shelves.", "Es liest im Dunkeln und reicht bis ins oberste Regal.");
        item(text, "beacon_ring", "Beacon Ring", "Leuchtfeuerring",
                "The keeper's lantern flickers – and the hand with it.", "Die Laterne des Wärters flackert – und die Hand mit ihr.");
        item(text, "chain_belt", "Chain Lord's Belt", "Kettengürtel",
                "Links that never let go – not even of their wearer.", "Glieder, die nie loslassen – auch ihren Träger nicht.");
        item(text, "captain_amulet", "Captain's Compass", "Kompass des Kapitäns",
                "It always points down – to where the treasure lies.", "Er zeigt immer nach unten – dorthin, wo der Schatz liegt.");
        item(text, "rose_bracelet", "Queen's Rose", "Rosenreif der Königin",
                "Beautiful, alive – and it stings.", "Schön, lebendig – und sie sticht.");
        item(text, "magpie_ring", "Ring of the Magpie", "Ring der Elster",
                "Whatever glitters comes to it all by itself.", "Was glänzt, kommt ganz von allein zu ihm.");
        // --- Dungeonbeute (seit 3.2.5): nur in den Dungeons ---
        item(text, "trap_finder_amulet", "Trapfinder Amulet", "Fallenfinder-Amulett",
                "An iron eye that never closes – it sees what lies in wait.", "Ein eisernes Auge, das sich nie schließt – es sieht, was lauert.");
        text.add("lore.kingdomsatwar.trap_finder_amulet.2", "In a dungeon, every trap within 10 blocks glows",
                "Im Dungeon leuchten alle Fallen im Umkreis von 10 Blöcken auf");
        item(text, "mirror_ring", "Ring of Mirror Images", "Ring der Spiegelbilder",
                "A sliver of an ancient mirror, set in moon silver.", "Ein Splitter eines alten Spiegels, in Mondsilber gefasst.");
        text.add("lore.kingdomsatwar.mirror_ring.2", "When you are hit, your mirror image sometimes steps out and fights for you",
                "Wirst du getroffen, tritt manchmal dein Spiegelbild hervor und kämpft für dich");
        item(text, "truth_talisman", "Talisman of Truth", "Talisman der Wahrheit",
                "A golden eye that sees through every curse.", "Ein goldenes Auge, das jeden Fluch durchschaut.");
        text.add("lore.kingdomsatwar.truth_talisman.2", "Reveals a dungeon's curse or blessing, and weakens curses",
                "Verrät den Fluch oder Segen eines Dungeons und schwächt Flüche ab");
        // seit 3.2.7: je Dungeonart ein Kleinod
        item(text, "deathwatch_ring", "Ring of the Deathwatch", "Ring der Totenwache",
                "Bone and black silver, a soul stone that never sleeps – found only in the crypts.",
                "Knochen und Schwarzsilber, ein Seelenstein, der nie schläft – nur in den Grüften zu finden.");
        text.add("lore.kingdomsatwar.deathwatch_ring.2", "Undead strike you a third weaker", "Untote treffen dich um ein Drittel schwächer");
        item(text, "forge_heart", "Forgeheart", "Essenherz",
                "A glowing coal in a cage of black iron – found only in the forges.",
                "Eine glühende Kohle in einem Käfig aus Schwarzeisen – nur in den Schmieden zu finden.");
        text.add("lore.kingdomsatwar.forge_heart.2", "Whoever strikes you in melee catches fire", "Wer dich im Nahkampf trifft, fängt Feuer");
        item(text, "frost_heart", "Frostheart", "Frostherz",
                "A heart of glacier ice in a silver frame – found only in the ice vaults.",
                "Ein Herz aus Gletschereis in silberner Fassung – nur in den Eisgewölben zu finden.");
        text.add("lore.kingdomsatwar.frost_heart.2", "You never freeze; whoever strikes you in melee stiffens with cold",
                "Du erfrierst nie; wer dich im Nahkampf trifft, erstarrt vor Kälte");
        item(text, "abyss_pearl", "Pearl of the Deep", "Tiefenperle",
                "A black pearl that glows under water – found only in the sunken temples.",
                "Eine schwarze Perle, die unter Wasser leuchtet – nur in den versunkenen Tempeln zu finden.");
        text.add("lore.kingdomsatwar.abyss_pearl.2", "In water: Conduit Power – breathe, see and dig under water",
                "Im Wasser: Meereskraft – atmen, sehen und graben unter Wasser");
        // seit 3.3.3: das Kleinod der Sandgräber
        item(text, "scarab_amulet", "Scarab Amulet", "Skarabäus-Amulett",
                "A scarab of lapis and gold that rolls the sun up every morning – found only in the sand tombs.",
                "Ein Skarabäus aus Lapislazuli und Gold, der jeden Morgen die Sonne heraufrollt – nur in den Sandgräbern zu finden.");
        text.add("lore.kingdomsatwar.scarab_amulet.2", "Only bosses can blind you; fall below two hearts and you rise anew (every 2 minutes)",
                "Nur Bosse können dich blenden; fällst du unter zwei Herzen, erwachst du neu (alle 2 Minuten)");
        // seit 3.3.4: das Kleinod der Spinnennester
        item(text, "weaver_ring", "Weaver's Ring", "Ring der Weberin",
                "A spider of black stone in a setting of moon silver – found only in the spider nests.",
                "Eine Spinne aus schwarzem Stein in einer Fassung aus Mondsilber – nur in den Spinnennestern zu finden.");
        text.add("lore.kingdomsatwar.weaver_ring.2", "Cobwebs no longer hold you; only bosses can poison you",
                "Spinnweben halten dich nicht mehr fest; nur Bosse können dich vergiften");
        // seit 3.3.5: das Kleinod der Pilzhöhlen
        item(text, "mycel_amulet", "Mycelium Amulet", "Myzelamulett",
                "A glowcap on a cushion of moss, strung on braided mycelium – found only in the fungal caves.",
                "Ein Glimmhütchen auf einem Moospolster, an geflochtenem Myzel – nur in den Pilzhöhlen zu finden.");
        text.add("lore.kingdomsatwar.mycel_amulet.2", "Spores no longer make you dizzy (only bosses can); on earth, moss or mycelium you slowly heal",
                "Sporen machen dich nicht mehr schwindlig (nur Bosse können es); auf Erde, Moos oder Myzel heilst du langsam");
        // seit 3.3.6: das Kleinod des Uhrwerks (am Gürtel)
        item(text, "pocket_watch", "Pocket Watch", "Taschenuhr",
                "A brass watch on a short chain whose hands run backwards – found only in the clockworks.",
                "Eine Messinguhr an einer kurzen Kette, deren Zeiger rückwärts laufen – nur im Uhrwerk zu finden.");
        text.add("lore.kingdomsatwar.pocket_watch.2", "When a foe strikes you, time stands still around you (every 30 seconds)",
                "Trifft dich ein Gegner, bleibt um dich die Zeit stehen (alle 30 Sekunden)");
        text.add("message.kingdomsatwar.pocket_watch.stop", "Tick … tock … time stands still!", "Tick … tack … die Zeit steht still!");

        // --- Plätze und Tooltip ---
        text.add("accessory.kingdomsatwar.slot.back", "Back (backpack)", "Rücken (Rucksack)");
        text.add("accessory.kingdomsatwar.slot.necklace", "Amulet", "Amulett");
        text.add("accessory.kingdomsatwar.slot.ring", "Ring", "Ring");
        text.add("accessory.kingdomsatwar.slot.bracelet", "Bracelet", "Armreif");
        text.add("accessory.kingdomsatwar.slot.belt", "Belt", "Gürtel");
        text.add("accessory.kingdomsatwar.worn_as.necklace", "Worn as an amulet:", "Als Amulett getragen:");
        text.add("accessory.kingdomsatwar.worn_as.ring", "Worn on a finger:", "Am Finger getragen:");
        text.add("accessory.kingdomsatwar.worn_as.bracelet", "Worn on the wrist:", "Am Handgelenk getragen:");
        text.add("accessory.kingdomsatwar.worn_as.belt", "Worn around the waist:", "Um die Hüfte getragen:");
        text.add("accessory.kingdomsatwar.hint", "Right-click: equip · %s: accessories", "Rechtsklick: anlegen · %s: Zubehör");
        text.add("accessory.kingdomsatwar.relic", "Relic of a wonder's guardian", "Relikt eines Hüters der Wunder");
        text.add("accessory.kingdomsatwar.dungeon", "Spoils of the dungeons", "Beute aus den Dungeons");
        text.add("accessory.kingdomsatwar.decimal", "%s.%s", "%s,%s");

        // --- Wirkungen ---
        stat(text, "attack_damage", "%s Attack Damage", "%s Angriffsschaden");
        stat(text, "attack_speed", "%s%% Attack Speed", "%s %% Angriffstempo");
        stat(text, "attack_knockback", "%s Knockback", "%s Schlagrückstoß");
        stat(text, "lifesteal", "%s%% Life Steal", "%s %% Lebensraub");
        stat(text, "max_health", "%s Hearts", "%s Herzen");
        stat(text, "regeneration", "Heals 1 heart every 8 s", "Heilt 1 Herz je 8 s");
        stat(text, "armor", "%s Armor", "%s Rüstung");
        stat(text, "armor_toughness", "%s Armor Toughness", "%s Rüstungshärte");
        stat(text, "knockback_resistance", "%s%% Knockback Resistance", "%s %% Standfestigkeit");
        stat(text, "thorns", "%s%% Thorns Damage", "%s %% Dornenschaden");
        stat(text, "fire_damage", "%s%% Fire Damage", "%s %% Feuerschaden");
        stat(text, "burning_time", "%s%% Burning Time", "%s %% Brenndauer");
        stat(text, "movement_speed", "%s%% Movement Speed", "%s %% Lauftempo");
        stat(text, "jump_strength", "%s%% Jump Strength", "%s %% Sprungkraft");
        stat(text, "step_height", "Steps up full blocks", "Steigt Blöcke hinauf");
        stat(text, "safe_fall", "%s Blocks Safe Fall", "%s Blöcke Fallhöhe");
        stat(text, "fall_damage", "%s%% Fall Damage", "%s %% Fallschaden");
        stat(text, "block_break_speed", "%s%% Mining Speed", "%s %% Abbautempo");
        stat(text, "block_reach", "%s Block Reach", "%s Blockreichweite");
        stat(text, "entity_reach", "%s Attack Reach", "%s Kampfreichweite");
        stat(text, "luck", "%s Luck", "%s Glück");
        stat(text, "oxygen", "%s%% Breath", "%s %% Atemluft");
        stat(text, "swim_speed", "%s%% Swim Speed", "%s %% Schwimmtempo");
        stat(text, "submerged_mining", "Mines fast underwater", "Baut unter Wasser schnell ab");
        stat(text, "night_vision", "Night Vision", "Nachtsicht");
        stat(text, "magnet", "Item magnet (%s blocks)", "Magnet (%s Blöcke)");

        // --- Fenster, Tasten, Rucksack ---
        text.add("gui.kingdomsatwar.accessories.title", "Accessories", "Zubehör");
        text.add("gui.kingdomsatwar.accessories.open", "Accessories", "Zubehör");
        text.add("gui.kingdomsatwar.accessories.effects", "Effects", "Wirkungen");
        text.add("gui.kingdomsatwar.accessories.backpack", "Backpack: %s slots (%s)", "Rucksack: %s Plätze (%s)");
        text.add("gui.kingdomsatwar.accessories.none", "Nothing worn yet. Right-click a piece or place it in a slot.",
                "Noch nichts angelegt. Rechtsklick auf ein Teil – oder auf einen Platz legen.");
        text.add("gui.kingdomsatwar.accessories.once", "Identical pieces only count once.", "Gleiche Teile wirken nur einmal.");
        text.add("gui.kingdomsatwar.accessories.twice", "A piece is worn twice – it only counts once!",
                "Ein Teil ist doppelt – es wirkt nur einmal!");
        text.add("gui.kingdomsatwar.accessories.turn", "Drag to turn the hero", "Ziehen, um den Helden zu drehen");
        text.add("key.kingdomsatwar.accessories", "Accessories", "Zubehör");
        text.add("key.kingdomsatwar.backpack", "Open worn backpack", "Getragenen Rucksack öffnen");
        text.add("message.kingdomsatwar.backpack.none", "You are not wearing a backpack.", "Du trägst keinen Rucksack auf dem Rücken.");
        text.add("message.kingdomsatwar.backpack.worn", "Backpack on your back – open it with %s or the button in your inventory.",
                "Rucksack auf dem Rücken – öffnen mit %s oder dem Knopf im Inventar.");
        text.add("gui.kingdomsatwar.backpack.open", "Open backpack", "Rucksack öffnen");
    }

    private static void stat(HeroLang.Text text, String key, String english, String deutsch) {
        text.add("accessory.kingdomsatwar.stat." + key, english, deutsch);
    }
}
