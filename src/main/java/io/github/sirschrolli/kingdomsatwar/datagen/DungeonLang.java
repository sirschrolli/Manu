package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der Dungeons (3.2.5): Schlund und Rückweg, die vier Arten und ihre Namen, die Flüche und Segen (auch die für Gruppen), was im
 * Dungeon geschieht (Wächter, Gitter, Spiegel, Tod) und die Beute.
 */
final class DungeonLang {
    private DungeonLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.dungeon_gate", "Dungeon Maw", "Dungeonschlund");
        text.add("lore.kingdomsatwar.dungeon_gate.1", "Whoever steps in is pulled into the dungeon beyond", "Wer hineintritt, wird in den Dungeon dahinter gezogen");
        text.add("lore.kingdomsatwar.dungeon_gate.2", "Each maw leads to a dungeon of its own", "Jeder Schlund führt in einen eigenen Dungeon");
        text.add("block.kingdomsatwar.dungeon_exit", "Way Back", "Rückweg");
        text.add("lore.kingdomsatwar.dungeon_exit.1", "Leads back to the maw you came through", "Führt zurück vor den Schlund, durch den du kamst");
        text.add("block.kingdomsatwar.bed.dungeon", "No one sleeps in a dungeon.", "Im Dungeon schläft niemand.");
        text.add("block.kingdomsatwar.dungeon_spikes", "Spike Trap", "Stachelfalle");
        text.add("lore.kingdomsatwar.dungeon_spikes.1", "Spikes shoot out of it to the beat of the trap", "Im Takt der Falle schnellen Stacheln heraus");
        text.add("block.kingdomsatwar.dungeon_dart_trap", "Dart Slit", "Pfeilschlitz");
        text.add("lore.kingdomsatwar.dungeon_dart_trap.1", "A stone face that spits arrows", "Eine steinerne Fratze, die Pfeile spuckt");
        text.add("block.kingdomsatwar.dungeon_vent", "Trap Vent", "Fallendüse");
        text.add("lore.kingdomsatwar.dungeon_vent.1", "Flames, frost, steam or poison – depending on the dungeon",
                "Flammen, Frost, Dampf oder Gift – je nach Dungeon");
        text.add("death.attack.kingdomsatwar.dungeon_trap", "%1$s fell victim to a trap", "%1$s fiel einer Falle zum Opfer");
        text.add("death.attack.kingdomsatwar.dungeon_trap.player", "%1$s fell victim to a trap while fleeing %2$s",
                "%1$s fiel auf der Flucht vor %2$s einer Falle zum Opfer");
        text.add("entity.kingdomsatwar.mirror_image.shade", "Shadow of %s", "Schatten von %s");
        text.add("container.kingdomsatwar.dungeon_chest", "Your Share", "Deine Beute");
        text.add("tooltip.kingdomsatwar.dungeon_loot", "Dungeon loot – lost if you die in the dungeon", "Dungeonbeute – verloren, wenn du im Dungeon stirbst");

        // seit 3.3.4: die Seide des Spinnennests
        text.add("block.kingdomsatwar.silk_block", "Block of Silk", "Seidenblock");
        text.add("lore.kingdomsatwar.silk_block.1", "Spider silk, woven tight – soft as wool, pale as bone",
                "Dicht gewobene Spinnenseide – weich wie Wolle, bleich wie Knochen");
        text.add("block.kingdomsatwar.spider_eggs", "Spider Eggs", "Spinneneier");
        text.add("lore.kingdomsatwar.spider_eggs.1", "Something stirs inside", "Darin regt sich etwas");
        text.add("lore.kingdomsatwar.spider_eggs.2", "They hatch when you come too close – or touch them",
                "Sie schlüpfen, wenn man ihnen zu nahe kommt – oder sie berührt");
        text.add("block.kingdomsatwar.silk_cocoon", "Silk Cocoon", "Kokon");
        text.add("lore.kingdomsatwar.silk_cocoon.1", "The spiders keep their prey in it – hanging from the ceiling or lying on the floor",
                "Darin bewahren die Spinnen ihre Beute auf – von der Decke hängend oder am Boden liegend");
        text.add("lore.kingdomsatwar.silk_cocoon.2", "Cut it open, and now and then something crawls out",
                "Schneidet man ihn auf, kriecht hin und wieder etwas heraus");
        // seit 3.3.5: der Riesenbovist der Pilzhöhle
        text.add("block.kingdomsatwar.puffball", "Giant Puffball", "Riesenbovist");
        text.add("lore.kingdomsatwar.puffball.1", "Plump and pale, and full to bursting with spores",
                "Prall und bleich, und bis zum Platzen voller Sporen");
        text.add("lore.kingdomsatwar.puffball.2", "Bump into it and it puffs a cloud in your face – it grows back soon after",
                "Stößt man ihn an, pufft er einem eine Wolke ins Gesicht – bald darauf wächst er nach");
        // seit 3.3.6: die Sprungfeder des Uhrwerks
        text.add("block.kingdomsatwar.spring_plate", "Spring Plate", "Sprungfeder");
        text.add("lore.kingdomsatwar.spring_plate.1", "A brass plate on a mighty spring – step on it and up you go",
                "Eine Messingplatte auf einer starken Feder – wer drauftritt, fliegt hinauf");
        text.add("lore.kingdomsatwar.spring_plate.2", "Sneak to cross it safely; whoever falls onto it is caught unharmed",
                "Schleichend kommt man heil darüber; wer auf sie fällt, den fängt sie sanft ab");

        // die Arten und ihre Welten
        String[][] themes = {
                {"crypt", "Crypt", "Gruft"},
                {"forge", "Forge", "Schmiede"},
                {"ice", "Ice Vault", "Eisgewölbe"},
                {"sunken", "Sunken Temple", "Versunkener Tempel"},
                {"tomb", "Sand Tomb", "Sandgrab"},
                {"nest", "Spider Nest", "Spinnennest"},
                {"fungal", "Fungal Cave", "Pilzhöhle"},
                {"clockwork", "Clockwork", "Uhrwerk"}};
        for (String[] theme : themes) {
            text.add("dungeon.kingdomsatwar.theme." + theme[0], theme[1], theme[2]);
            text.add("biome.kingdomsatwar.dungeon_" + theme[0], theme[1], theme[2]);
        }

        // die Namen (je Art acht)
        String[][] names = {
                {"crypt", "The Catacombs of Morhal", "Die Katakomben von Morhal"},
                {"crypt", "The Ossuary of the Grey Brothers", "Das Beinhaus der Grauen Brüder"},
                {"crypt", "The Crypt of Silence", "Die Gruft des Schweigens"},
                {"crypt", "The Halls of the Dead of Varn", "Die Totenhallen von Varn"},
                {"crypt", "The Tomb of the Seven Seals", "Das Grab der Sieben Siegel"},
                {"crypt", "The Chambers of the Weeping", "Die Kammern der Klagenden"},
                {"crypt", "The Mausoleum of the Black Rose", "Das Mausoleum der Schwarzen Rose"},
                {"crypt", "The Bone Keep", "Die Gebeinfeste"},
                {"forge", "The Ember Forge", "Die Glutschmiede"},
                {"forge", "The Halls of the Iron King", "Die Hallen des Eisenkönigs"},
                {"forge", "The Maw of the Furnace", "Der Schlund der Esse"},
                {"forge", "The Slag Pits", "Die Schlackengruben"},
                {"forge", "The Anvil Deep", "Die Ambosstiefe"},
                {"forge", "The Keep of the Ash Lord", "Die Feste des Ascheherrn"},
                {"forge", "The Hammer Halls of Brakk", "Die Hammerhallen von Brakk"},
                {"forge", "The Lava Vaults", "Die Lavakammern"},
                {"ice", "The Rime Tomb", "Das Raureifgrab"},
                {"ice", "The Frost Halls", "Die Frosthallen"},
                {"ice", "The Glacier Maw", "Der Gletscherschlund"},
                {"ice", "The Palace of the Ice Queen", "Der Palast der Eiskönigin"},
                {"ice", "The Crystal Crypt", "Die Kristallgruft"},
                {"ice", "The Halls of Eternal Winter", "Die Hallen des Ewigen Winters"},
                {"ice", "The Snow Dungeon", "Das Schneeverlies"},
                {"ice", "The Icicle Chambers", "Die Zapfenkammern"},
                {"sunken", "The Sunken Temple", "Der Versunkene Tempel"},
                {"sunken", "The Halls of the Tide", "Die Hallen der Flut"},
                {"sunken", "The Tomb of the Sea King", "Das Grab des Seekönigs"},
                {"sunken", "The Coral Crypt", "Die Korallengruft"},
                {"sunken", "The Deep of Ys", "Die Tiefe von Ys"},
                {"sunken", "The Drowned Keep", "Die Ertrunkene Feste"},
                {"sunken", "The Reef of Silence", "Das Riff der Stille"},
                {"sunken", "The Tidal Chambers", "Die Gezeitenkammern"},
                {"tomb", "The Tomb of the Sun King", "Das Grab des Sonnenkönigs"},
                {"tomb", "The Halls of Akhet", "Die Hallen von Achet"},
                {"tomb", "The Sand Pharaoh's Rest", "Die Ruhestatt des Sandpharaos"},
                {"tomb", "The Necropolis of the Dunes", "Die Totenstadt der Dünen"},
                {"tomb", "The Chambers of the Scarab", "Die Kammern des Skarabäus"},
                {"tomb", "The Buried Pyramid", "Die Verschüttete Pyramide"},
                {"tomb", "The Vault of the Golden Mask", "Das Gewölbe der Goldenen Maske"},
                {"tomb", "The Tomb of a Thousand Jars", "Das Grab der Tausend Krüge"},
                {"nest", "The Brood Halls of Arachna", "Die Bruthallen der Arachna"},
                {"nest", "The Silken Deep", "Die Seidene Tiefe"},
                {"nest", "The Hollow of a Thousand Eyes", "Die Höhle der Tausend Augen"},
                {"nest", "The Webbed Mine", "Der Verwobene Stollen"},
                {"nest", "The Weaver's Lair", "Der Bau der Weberin"},
                {"nest", "The Root Nest of Mirkwald", "Das Wurzelnest von Finsterwald"},
                {"nest", "The Cocoon Vaults", "Die Kokongewölbe"},
                {"nest", "The Queen's Larder", "Die Speisekammer der Königin"},
                {"fungal", "The Mycelium Halls of Sporenheim", "Die Myzelhallen von Sporenheim"},
                {"fungal", "The Glowing Grotto", "Die Glimmgrotte"},
                {"fungal", "The Puffball Deeps", "Die Bovisttiefen"},
                {"fungal", "The Garden of Rot", "Der Garten der Fäulnis"},
                {"fungal", "The Hollow Beneath the Moss", "Die Höhle unter dem Moos"},
                {"fungal", "The Spore Cathedral", "Die Sporenkathedrale"},
                {"fungal", "The Witch's Cellar of Morchel", "Der Hexenkeller von Morchel"},
                {"fungal", "The Mother's Weave", "Das Gewebe der Mutter"},
                {"clockwork", "The Clockworks of Zahnfeld", "Das Uhrwerk von Zahnfeld"},
                {"clockwork", "The Brass Halls", "Die Messinghallen"},
                {"clockwork", "The Workshop of the Last Hour", "Die Werkstatt der Letzten Stunde"},
                {"clockwork", "The Pendulum Deeps", "Die Pendeltiefen"},
                {"clockwork", "The Gearworks of Unruh", "Das Räderwerk von Unruh"},
                {"clockwork", "The Steam Vaults", "Die Dampfgewölbe"},
                {"clockwork", "The Hall of a Thousand Clocks", "Die Halle der Tausend Uhren"},
                {"clockwork", "The Clockmaker's Heart", "Das Herz des Uhrmachers"}};
        int[] counter = new int[8];
        for (String[] name : names) {
            int t = switch (name[0]) {
                case "crypt" -> 0;
                case "forge" -> 1;
                case "ice" -> 2;
                case "sunken" -> 3;
                case "tomb" -> 4;
                case "nest" -> 5;
                case "fungal" -> 6;
                default -> 7;
            };
            text.add("dungeon.kingdomsatwar.name." + name[0] + "." + counter[t]++, name[1], name[2]);
        }

        // Fluch und Segen
        text.add("dungeon.kingdomsatwar.curse", "Curse", "Fluch");
        text.add("dungeon.kingdomsatwar.blessing", "Blessing", "Segen");
        bane(text, "blood_thin", "Thin Blood", "Dünnes Blut",
                "Health does not regenerate on its own – only potions, golden apples and healing springs help.",
                "Leben heilt nicht von selbst – nur Tränke, goldene Äpfel und Heilquellen helfen.");
        bane(text, "glass_bones", "Glass Bones", "Gläserne Knochen", "Falls hurt three times as much.", "Stürze schmerzen dreifach.");
        bane(text, "thin_skin", "Thin Skin", "Dünne Haut", "You take half again as much damage.", "Du nimmst die Hälfte mehr Schaden.");
        bane(text, "half_heart", "Half a Heart", "Halbes Herz", "You have only half your hearts.", "Du hast nur die Hälfte deiner Herzen.");
        bane(text, "wolf_hunger", "Wolf's Hunger", "Wolfshunger", "You get hungry three times as fast.", "Du wirst dreimal so schnell hungrig.");
        bane(text, "rotten_meat", "Rotten Meat", "Verdorbenes Fleisch", "Any food may poison you.", "Jedes Essen kann dich vergiften.");
        bane(text, "leaden_limbs", "Leaden Limbs", "Bleierne Glieder", "You move slower.", "Du bist langsamer.");
        bane(text, "lame_arms", "Lame Arms", "Lahme Arme", "Your weapons recover half as fast.", "Deine Waffen laden halb so schnell auf.");
        bane(text, "feeble", "Feeble", "Kraftlos", "A third less melee damage.", "Ein Drittel weniger Nahkampfschaden.");
        bane(text, "burning_blood", "Burning Blood", "Brennendes Blut", "Fire and lava hurt twice as much; fire resistance doesn't help.",
                "Feuer und Lava schmerzen doppelt, Feuerschutz hilft nicht.");
        bane(text, "spoiled_potions", "Stale Potions", "Schale Tränke", "Potions work half as strong and half as long.",
                "Tränke wirken halb so stark und halb so lang.");
        bane(text, "eternal_night", "Eternal Night", "Ewige Nacht", "Darkness falls over you again and again.", "Immer wieder fällt Dunkelheit über dich.");
        bane(text, "thick_fog", "Thick Fog", "Dichter Nebel", "You can barely see eight blocks.", "Du siehst kaum acht Blöcke weit.");
        bane(text, "flickering_lights", "Flickering Lights", "Flackernde Lichter", "The lights keep going out.", "Die Lichter erlöschen immer wieder.");
        bane(text, "phantoms", "Phantoms", "Trugbilder", "False foes stand among the real ones and vanish at a touch.",
                "Zwischen den Gegnern stehen falsche, die bei Berührung zerstieben.");
        bane(text, "grey_veil", "Grey Veil", "Grauer Schleier", "The world loses its colours.", "Die Welt verliert ihre Farben.");
        bane(text, "silent_traps", "Silent Traps", "Stumme Fallen", "Traps make no sound.", "Fallen machen kein Geräusch.");
        bane(text, "whispering_walls", "Whispering Walls", "Flüsternde Mauern", "Footsteps behind you, whispers, clicks – sometimes real.",
                "Schritte hinter dir, Flüstern, Klicken – manchmal echt.");
        bane(text, "time_loop", "Time Loop", "Zeitschleife", "Every two minutes you are back where you stood twenty seconds ago.",
                "Alle zwei Minuten stehst du wieder, wo du vor zwanzig Sekunden warst.");
        bane(text, "horde", "Horde", "Horde", "Twice as many foes.", "Doppelt so viele Gegner.");
        bane(text, "tough_brood", "Tough Brood", "Zähe Brut", "Foes have half again as much health.", "Gegner haben die Hälfte mehr Leben.");
        bane(text, "frenzy", "Frenzy", "Raserei", "Foes are faster and hit harder.", "Gegner sind schneller und schlagen härter zu.");
        bane(text, "risen_dead", "Risen Dead", "Auferstehung", "Every foe rises once more.", "Jeder Gegner steht einmal wieder auf.");
        bane(text, "bloodsuckers", "Bloodsuckers", "Blutsauger", "Foes heal with every hit.", "Gegner heilen sich mit jedem Treffer.");
        bane(text, "shadow_stalkers", "Shadow Stalkers", "Schattenpirscher", "Foes are invisible until they are close.",
                "Gegner sind unsichtbar, bis sie ganz nah sind.");
        bane(text, "arrow_proof", "Arrow-Proof", "Pfeilfest", "Arrows bounce off foes – only melee helps.", "Pfeile prallen an Gegnern ab – nur der Nahkampf hilft.");
        bane(text, "mimics", "Mimics", "Truhenmonster", "Every third chest is a mimic.", "Jede dritte Truhe ist eine Mimik.");
        bane(text, "the_pursuer", "The Pursuer", "Der Verfolger", "An invulnerable shadow follows you through the dungeon.",
                "Ein unverwundbarer Schatten folgt dir durch den Dungeon.");
        bane(text, "doppelganger", "Doppelganger", "Doppelgänger", "In every great hall your own shadow faces you.",
                "In jedem großen Saal tritt dir dein Schatten entgegen.");
        bane(text, "trap_master", "Trap Master", "Fallenmeister", "Twice as many traps.", "Doppelt so viele Fallen.");
        bane(text, "hidden_plates", "Hidden Plates", "Verborgene Platten", "Pressure plates lie hidden in the floor.", "Druckplatten liegen unsichtbar im Boden.");
        bane(text, "crumbling_ground", "Crumbling Ground", "Bröckelnder Boden", "Floor tiles break away soon after you step on them.",
                "Bodenplatten brechen kurz nach dem Betreten weg.");
        bane(text, "cave_in", "Cave-In", "Steinschlag", "Stones fall from the ceiling.", "Steine fallen von der Decke.");
        bane(text, "sealed_halls", "Sealed Halls", "Versiegelte Hallen", "Doors slam shut until no foe is left standing.",
                "Türen fallen zu, bis kein Gegner mehr steht.");
        bane(text, "false_doors", "False Doors", "Falsche Türen", "Some doors lead only into a trap.", "Manche Türen führen nur in eine Falle.");
        bane(text, "wandering_walls", "Wandering Walls", "Wandernde Mauern", "Every few minutes, passages shift.", "Alle paar Minuten verschieben sich Gänge.");
        bane(text, "collapse", "Collapse", "Einsturz", "After thirty minutes the dungeon collapses and buries everyone inside – then its maw is gone.",
                "Nach dreißig Minuten stürzt der Dungeon ein und begräbt alle darin – danach ist sein Schlund verschüttet.");
        bane(text, "dead_magic", "Dead Magic", "Tote Magie", "Enchantments don't work.", "Verzauberungen wirken nicht.");
        bane(text, "light_fingers", "Light Fingers", "Langfinger", "A goblin steals something from you and flees.", "Ein Kobold stiehlt dir etwas und flieht.");
        bane(text, "greed", "Greed", "Gier", "Every chest you open makes the foes stronger.", "Mit jeder geöffneten Truhe werden die Gegner stärker.");
        bane(text, "no_return", "No Return", "Kein Zurück", "The way out opens only when the final boss falls.",
                "Der Ausgang öffnet sich erst, wenn der Endgegner fällt.");
        bane(text, "bear_strength", "Bear Strength", "Bärenkraft", "More melee damage.", "Mehr Nahkampfschaden.");
        bane(text, "weasel_speed", "Weasel Speed", "Wieselflink", "You move faster.", "Du bist schneller.");
        bane(text, "iron_skin", "Iron Skin", "Eisenhaut", "A quarter less damage.", "Ein Viertel weniger Schaden.");
        bane(text, "cat_eyes", "Cat Eyes", "Katzenaugen", "You see in the dark.", "Du siehst im Dunkeln.");
        bane(text, "feather_fall", "Feather Fall", "Federfall", "No fall damage.", "Kein Fallschaden.");
        bane(text, "will_o_wisp", "Will-o'-the-Wisp", "Irrlicht", "A light shows you the way to the final boss.", "Ein Licht weist dir den Weg zum Endgegner.");
        bane(text, "blood_thirst", "Blood Thirst", "Blutdurst", "Every hit heals you a little.", "Jeder Treffer heilt dich ein wenig.");
        bane(text, "guardian_angel", "Guardian Angel", "Schutzengel", "Once, you do not die.", "Einmal stirbst du nicht.");
        bane(text, "lucky", "Lucky", "Glückspilz", "Richer chests.", "Reichere Truhen.");
        bane(text, "wisdom", "Wisdom", "Weisheit", "Double experience.", "Doppelte Erfahrung.");
        bane(text, "unbreakable", "Unbreakable", "Unverwüstlich", "Your gear doesn't wear out.", "Deine Ausrüstung nutzt sich nicht ab.");
        bane(text, "sated", "Sated", "Satt", "You don't get hungry.", "Du wirst nicht hungrig.");
        bane(text, "healing_springs", "Healing Springs", "Heilquellen", "A healing spring bubbles in every third room.",
                "In jedem dritten Raum sprudelt eine heilende Quelle.");
        bane(text, "cartographer", "Cartographer", "Kartograph", "The map shows the whole dungeon.", "Die Karte zeigt den ganzen Dungeon.");
        bane(text, "mercy", "Mercy", "Gnade", "Whoever dies here loses nothing they brought along.", "Wer hier stirbt, verliert nichts von dem, was er mitbrachte.");
        bane(text, "light_bearer", "Light Bearer", "Lichtträger", "It is always bright around you.", "Um dich herum ist es immer hell.");
        bane(text, "mimic_hunter", "Mimic Hunter", "Truhenjäger", "Mimics turn into treasure chests.", "Aus Truhenmonstern werden Schatztruhen.");
        // für Gruppen
        bane(text, "blood_bond", "Blood Bond", "Blutsbande", "Damage one of you takes hits all companions by half.",
                "Schaden, den einer nimmt, trifft alle Gefährten zur Hälfte mit.");
        bane(text, "shared_fate", "Shared Fate", "Schicksalsgemeinschaft", "If one dies, all others lose half their hearts.",
                "Stirbt einer, verlieren alle anderen die Hälfte ihrer Herzen.");
        bane(text, "invisible_chain", "Invisible Chain", "Unsichtbare Kette",
                "Stray more than 16 blocks from your nearest companion and you are yanked back and hurt.",
                "Wer sich mehr als 16 Blöcke vom nächsten Gefährten entfernt, wird zurückgerissen und verletzt.");
        bane(text, "lonely_paths", "Lonely Paths", "Einsame Pfade", "Come closer than five blocks to a companion and you become slow and weak.",
                "Wer einem Gefährten näher als fünf Blöcke kommt, wird langsam und schwach.");
        bane(text, "traitor", "The Traitor", "Der Verräter",
                "One of you is secretly a traitor: hitting companions heals them, and when one dies, the traitor gets their loot.",
                "Einer von euch ist heimlich Verräter: Treffer an Gefährten heilen ihn, und stirbt einer, bekommt er dessen Beute.");
        bane(text, "strife", "Strife", "Bruderzwist", "Companions can always hit each other, for double damage.",
                "Gefährten können sich immer treffen und richten doppelten Schaden an.");
        bane(text, "soul_swap", "Soul Swap", "Seelentausch", "Every three minutes, two of you swap places.", "Alle drei Minuten tauschen zwei von euch die Plätze.");
        bane(text, "the_mark", "The Mark", "Die Zielscheibe", "One of you is marked: all foes hunt only them, and every two minutes the mark moves on.",
                "Einer ist gezeichnet: Alle Gegner jagen nur ihn, und alle zwei Minuten wechselt das Zeichen.");
        bane(text, "fallen_shadows", "Fallen Shadows", "Gefallene Schatten", "From whoever falls rises a hostile shadow wielding their gear.",
                "Wer fällt, aus dem erhebt sich ein feindlicher Schatten mit seiner Ausrüstung.");
        bane(text, "shared_hunger", "Shared Hunger", "Gemeinsamer Hunger", "When one gets hungry, all do.", "Verliert einer Hunger, verlieren ihn alle.");
        bane(text, "host_per_head", "A Host per Head", "Heerschar je Kopf", "Each additional companion brings more foes, and tougher ones.",
                "Für jeden weiteren Gefährten mehr Gegner, und sie sind zäher.");
        bane(text, "strange_faces", "Strange Faces", "Fremde Gesichter", "No one wears a name above their head – know each other by your armour.",
                "Niemand trägt einen Namen über dem Kopf – erkennt euch an der Rüstung.");
        bane(text, "black_peter", "Black Peter", "Schwarzer Peter", "A curse mark jumps to whoever you strike; whoever carries it for a minute is struck hard.",
                "Ein Fluchmal springt auf den, den man schlägt; wer es eine Minute trägt, den trifft es schwer.");
        bane(text, "only_together", "Only Together", "Nur gemeinsam", "You can only leave when everyone stands at the gate.",
                "Hinaus geht es nur, wenn alle am Tor stehen.");
        bane(text, "life_bond", "Life Bond", "Lebensband", "When one of you heals, nearby companions heal by half.",
                "Heilt sich einer, heilen die Gefährten in der Nähe zur Hälfte mit.");
        bane(text, "comrades_aid", "Comrade's Aid", "Kameradenhilfe",
                "Whoever falls lies down for half a minute first – a companion can pick them up with a right-click.",
                "Wer fällt, liegt erst eine halbe Minute am Boden – ein Gefährte kann ihn mit Rechtsklick aufheben.");
        bane(text, "shining_companions", "Shining Companions", "Leuchtende Gefährten", "You see each other through walls.", "Ihr seht einander durch die Wände.");
        bane(text, "loot_for_all", "Loot for All", "Beute für jeden", "Every chest holds its own loot for each of you.",
                "Jede Truhe hat für jeden ihre eigene Beute.");
        bane(text, "shared_experience", "Shared Experience", "Geteilte Erfahrung", "Everyone gets the experience from every fight, plus half again.",
                "Erfahrung aus jedem Kampf bekommen alle, und die Hälfte mehr.");

        // was im Dungeon geschieht
        String m = "message.kingdomsatwar.dungeon.";
        text.add(m + "forbidden", "Nothing can be built or broken in a dungeon.", "Im Dungeon lässt sich nichts bauen und nichts abbauen.");
        text.add(m + "no_wings", "No wings carry you here.", "Hier tragen dich keine Flügel.");
        text.add(m + "no_leap", "No leap carries you here.", "Hier trägt dich kein Sprung.");
        text.add(m + "collapse", "The dungeon is collapsing – %s minutes left!", "Der Dungeon stürzt ein – noch %s Minuten!");
        // Einsturz und Zusehen (3.2.13)
        text.add(m + "collapse_last", "The dungeon is collapsing – one minute left!", "Der Dungeon stürzt ein – noch eine Minute!");
        text.add(m + "collapse_now", "The ceiling comes down – the dungeon collapses!", "Die Decke bricht herab – der Dungeon stürzt ein!");
        text.add(m + "collapsed", "The dungeon has collapsed – you stand outside its maw.", "Der Dungeon ist eingestürzt – du stehst draußen vor seinem Schlund.");
        text.add(m + "collapsed_gate", "This dungeon has collapsed – its maw is buried.", "Dieser Dungeon ist eingestürzt – sein Schlund ist verschüttet.");
        text.add("death.attack.kingdomsatwar.dungeon_collapse", "%1$s was buried by the collapsing dungeon",
                "%1$s wurde vom einstürzenden Dungeon begraben");
        text.add("death.attack.kingdomsatwar.dungeon_collapse.player", "%1$s was buried by the collapsing dungeon while fighting %2$s",
                "%1$s wurde im Kampf mit %2$s vom einstürzenden Dungeon begraben");
        text.add(m + "watch_offer", "The others fight on – you can watch them. Only those who watch can be brought back at a revive shrine.",
                "Die anderen kämpfen weiter – du kannst ihnen zusehen. Nur wer zusieht, kann am Wiederbelebungsschrein zurückgeholt werden.");
        text.add("block.kingdomsatwar.revive_shrine", "Revive Shrine", "Wiederbelebungsschrein");
        text.add("lore.kingdomsatwar.revive_shrine.1", "Brings back the companions who are watching", "Holt die Gefährten zurück, die zusehen");
        text.add("lore.kingdomsatwar.revive_shrine.2", "Once per dungeon floor – then it goes dark", "Einmal je Ebene – dann erlischt er");
        text.add(m + "shrine_revived", "%s brought you back at the revive shrine – with everything you had lost.",
                "%s hat dich am Wiederbelebungsschrein zurückgeholt – mit allem, was du verloren hattest.");
        text.add(m + "fallen_barred", "You fell in this dungeon – it won't let you back in while others are still inside.",
                "Du bist in diesem Dungeon gefallen – solange noch andere darin sind, lässt er dich nicht mehr hinein.");
        text.add(m + "shrine_used", "The crystal goes dark – your companions return!", "Der Kristall erlischt – deine Gefährten kehren zurück!");
        text.add(m + "shrine_nobody", "No one is watching – the shrine only brings back those who watch.",
                "Niemand sieht zu – der Schrein holt nur zurück, wer zusieht.");
        text.add(m + "shrine_spent", "This shrine has gone dark.", "Dieser Schrein ist erloschen.");
        // 3.3.2: der Goblin-Händler
        text.add("entity.kingdomsatwar.goblin_trader", "Goblin Trader", "Goblin-Händler");
        text.add("entity.kingdomsatwar.goblin_trader.profession", "Trader of the Depths", "Händler der Tiefe");
        // 3.3.2: Dungeonränge
        text.add("dungeon_rank.kingdomsatwar.novice", "Novice", "Neuling");
        text.add("dungeon_rank.kingdomsatwar.crypt_walker", "Crypt Walker", "Gruftgänger");
        text.add("dungeon_rank.kingdomsatwar.deep_delver", "Deep Delver", "Tiefenläufer");
        text.add("dungeon_rank.kingdomsatwar.warden_slayer", "Warden Slayer", "Wächterbezwinger");
        text.add("dungeon_rank.kingdomsatwar.dungeon_lord", "Dungeon Lord", "Dungeonfürst");
        text.add("dungeon_rank.kingdomsatwar.lord_of_the_depths", "Lord of the Depths", "Herr der Tiefe");
        text.add("dungeon_rank.kingdomsatwar.legend", "Dungeon Legend", "Dungeonlegende");
        text.add("title.kingdomsatwar.dungeon_rank", "New dungeon rank!", "Neuer Dungeonrang!");
        text.add("message.kingdomsatwar.dungeon_rank.up", "%s is now %s.", "%s ist jetzt %s.");
        text.add("message.kingdomsatwar.dungeon_rank.points", "+%s dungeon points (%s in total)", "+%s Dungeonpunkte (insgesamt %s)");
        // 3.3.1: die besonderen Räume
        text.add("block.kingdomsatwar.sacrifice_altar", "Sacrificial Altar", "Opferaltar");
        text.add("lore.kingdomsatwar.sacrifice_altar.1", "Offer three hearts, gold or a diamond", "Opfere drei Herzen, Gold oder einen Diamanten");
        text.add("lore.kingdomsatwar.sacrifice_altar.2", "and it grants a blessing – once", "und er gibt einen Segen – einmal");
        text.add("block.kingdomsatwar.wishing_well", "Wishing Well", "Wunschbrunnen");
        text.add("lore.kingdomsatwar.wishing_well.1", "Toss in a coin and make a wish", "Wirf eine Münze hinein und wünsch dir etwas");
        text.add("lore.kingdomsatwar.wishing_well.2", "Blessing or curse, half and half – three wishes",
                "Segen oder Fluch, halb und halb – drei Wünsche");
        text.add(m + "dark_enter", "A dark chamber – the darkness swallows every light.", "Eine Dunkelkammer – die Finsternis verschluckt jedes Licht.");
        text.add(m + "altar_blessed", "The altar accepts your offering – blessing of the altar!", "Der Altar nimmt dein Opfer an – Segen des Altars!");
        text.add(m + "altar_great", "A great offering – the altar's great blessing!", "Ein großes Opfer – der große Segen des Altars!");
        text.add(m + "altar_spent", "The altar is sated.", "Der Altar ist gesättigt.");
        text.add(m + "altar_weak", "You are too weak for a blood offering.", "Du bist zu schwach für ein Blutopfer.");
        text.add(m + "well_hint", "Toss in a coin and make a wish …", "Wirf eine Münze hinein und wünsch dir etwas …");
        text.add(m + "well_dry", "The well has run dry.", "Der Brunnen ist versiegt.");
        text.add(m + "well_curse", "The water darkens – a curse!", "Das Wasser trübt sich – ein Fluch!");
        text.add(m + "well_blessing", "The water shimmers – a blessing!", "Das Wasser schimmert – ein Segen!");
        text.add(m + "well_healing", "Fresh strength flows through you.", "Frische Kraft durchströmt dich.");
        text.add(m + "well_gift", "The well gives something back!", "Der Brunnen gibt etwas zurück!");
        text.add(m + "well_wrath", "The well is angry!", "Der Brunnen zürnt!");
        text.add("deathScreen.kingdomsatwar.watch", "Watch your companions", "Den Gefährten zusehen");
        text.add(m + "watch_none", "No one is left in the dungeon to watch.", "Im Dungeon ist niemand mehr, dem du zusehen könntest.");
        text.add(m + "doomed", "This dungeon has been conquered – in ten minutes it collapses!",
                "Dieser Dungeon ist bezwungen – in zehn Minuten stürzt er ein!");
        text.add(m + "watch_begin", "You watch your companions through their eyes. Sneak: next one · Jump: return home.",
                "Du siehst deinen Gefährten durch ihre Augen zu. Schleichen: der Nächste · Springen: heimkehren.");
        text.add(m + "watch_end", "No one is left in the dungeon – you stand before its maw again.",
                "Im Dungeon ist niemand mehr – du stehst wieder vor seinem Schlund.");
        text.add(m + "watch_left", "You stop watching and return to the maw.", "Du hörst auf zuzusehen und kehrst zum Schlund zurück.");
        text.add("hud.kingdomsatwar.dungeon_watch.watching", "Watching %s", "Du siehst %s zu");
        text.add("hud.kingdomsatwar.dungeon_watch.hint", "%s: next player · %s: return home", "%s: nächster Spieler · %s: heimkehren");
        text.add(m + "time_loop", "Time snaps back …", "Die Zeit springt zurück …");
        text.add(m + "guardian_angel", "Your guardian angel catches you!", "Dein Schutzengel fängt dich auf!");
        text.add(m + "greed", "The dungeon senses your greed – the foes grow stronger.", "Der Dungeon spürt deine Gier – die Gegner werden stärker.");
        text.add(m + "died", "You died in the dungeon: its loot is lost, and half of what you brought.",
                "Du bist im Dungeon gestorben: Seine Beute ist verloren – und die Hälfte von dem, was du mitbrachtest.");
        text.add(m + "died_empty", "You died in the dungeon and lost everything you carried.",
                "Du bist im Dungeon gestorben und hast alles verloren, was du dabeihattest.");
        text.add(m + "no_return", "The gate stays shut – there is no way back until the final boss falls.",
                "Das Tor bleibt verschlossen – kein Zurück, bis der Endgegner fällt.");
        text.add(m + "only_together", "Only together: %s of %s at the gate.", "Nur gemeinsam: %s von %s am Tor.");
        text.add(m + "dismount", "Dismount – only players may pass through the maw.", "Steig ab – durch den Schlund gehen nur Spieler.");
        text.add(m + "follower_out", "%s waits outside the dungeon – only players may enter.",
                "%s wartet draußen vor dem Dungeon – hinein dürfen nur Spieler.");
        text.add(m + "guardian_slain", "The guardian has fallen – the gate rises. The way down to level %s is open.",
                "Der Wächter ist gefallen – das Gitter hebt sich. Der Weg hinab zur Ebene %s ist frei.");
        text.add(m + "boss_slain", "The final boss has fallen – the treasury is open! In ten minutes the dungeon collapses.",
                "Der Endgegner ist gefallen – die Schatzkammer ist offen! In zehn Minuten stürzt der Dungeon ein.");
        text.add(m + "traitor_was", "The traitor was %s.", "Der Verräter war %s.");
        text.add(m + "traitor_among", "One of you is a traitor …", "Einer von euch ist ein Verräter …");
        text.add("title.kingdomsatwar.dungeon.something", "Something lies over this place …", "Etwas liegt über diesem Ort …");
        text.add("title.kingdomsatwar.dungeon.traitor", "You are the traitor", "Du bist der Verräter");
        text.add("title.kingdomsatwar.dungeon.traitor.sub", "Hitting companions heals you – their loot falls to you",
                "Treffer an Gefährten heilen dich – ihre Beute fällt dir zu");
        text.add(m + "mirror_awake", "Your reflections step out of the glass!", "Deine Spiegelbilder treten aus dem Glas!");
        text.add(m + "mirror_shattered", "The great mirror shatters – what it hid is free.", "Der große Spiegel zerspringt – was er verbarg, ist frei.");
        text.add(m + "chain", "The chain tears you towards %s!", "Die Kette reißt dich zu %s!");
        text.add(m + "lonely", "Too close – the curse weakens you.", "Zu nah – der Fluch schwächt dich.");
        text.add(m + "soul_swap", "%s and %s swap places!", "%s und %s tauschen die Plätze!");
        text.add(m + "soul_swap_soon", "Your souls stir …", "Eure Seelen regen sich …");
        text.add(m + "marked", "%s is marked – every foe hunts them!", "%s ist gezeichnet – alle Gegner jagen ihn!");
        text.add(m + "peter", "%s now carries the curse mark!", "%s trägt jetzt das Fluchmal!");
        text.add(m + "peter_left", "Curse mark: %s seconds left – strike someone!", "Fluchmal: noch %s Sekunden – schlag jemanden!");
        text.add(m + "peter_struck", "The curse mark strikes %s!", "Das Fluchmal trifft %s!");
        text.add(m + "shared_fate", "%s has fallen – their fate is yours.", "%s ist gefallen – sein Schicksal ist eures.");
        text.add(m + "downed", "You are down – %s seconds until help comes too late.", "Du liegst am Boden – noch %s Sekunden, bis Hilfe zu spät kommt.");
        text.add(m + "fallen", "%s has fallen! Right-click them within %s seconds to pick them up.",
                "%s ist gefallen! Ein Rechtsklick auf ihn in den nächsten %s Sekunden hebt ihn auf.");
        text.add(m + "revived", "%s picks %s up again.", "%s hebt %s wieder auf.");
        // die übrigen Flüche und Segen (Ende 3.2.5)
        text.add(m + "thief", "A goblin snatched your %s – catch it!", "Ein Kobold hat dir %s gestohlen – fang ihn!");
        text.add(m + "thief_gone", "The goblin got away with your %s.", "Der Kobold ist mit %s entkommen.");
        text.add(m + "mimic", "The chest bites!", "Die Truhe beißt zu!");
        text.add(m + "treasure_chest", "A treasure chest – twice the loot!", "Eine Schatztruhe – doppelte Beute!");
        text.add("item.kingdomsatwar.dungeon_map", "Map: %s", "Karte: %s");

        // die Dungeon-Räume (3.2.6): Bauformen, Fallgitter, Abgrund
        text.add("dungeon.kingdomsatwar.shape.net", "Web of Halls", "Hallennetz");
        text.add("dungeon.kingdomsatwar.shape.labyrinth", "Labyrinth", "Labyrinth");
        text.add("dungeon.kingdomsatwar.shape.ring", "Ring around a Courtyard", "Ring um den Innenhof");
        text.add("dungeon.kingdomsatwar.shape.tower", "Shaft Tower", "Schacht-Turm");
        text.add("dungeon.kingdomsatwar.shape.caves", "Cave System", "Höhlensystem");
        text.add("dungeon.kingdomsatwar.shape.palace", "Palace", "Palast");
        text.add("dungeon.kingdomsatwar.shape.citadel", "Citadel", "Zitadelle");
        text.add("dungeon.kingdomsatwar.shape.islands", "Islands in the Abyss", "Inseln im Abgrund");
        text.add(m + "layout", "%s · %s levels", "%s · %s Ebenen");
        text.add(m + "locked_in", "The portcullis crashes down behind you – no way out until the guardian falls!",
                "Hinter dir kracht das Fallgitter herab – kein Weg hinaus, bis der Wächter fällt!");
        text.add(m + "admitted", "The portcullis lets you in – out only once the guardian falls!",
                "Das Fallgitter lässt dich ein – hinaus erst, wenn der Wächter fällt!");
        text.add(m + "abyss", "The abyss spits you back out.", "Der Abgrund speit dich wieder aus.");
        text.add(m + "renewed", "This dungeon has changed from the ground up – it casts you out.",
                "Dieser Dungeon hat sich von Grund auf verändert – er speit dich aus.");
    }

    private static void bane(HeroLang.Text text, String id, String en, String de, String enDesc, String deDesc) {
        text.add("dungeon.kingdomsatwar.bane." + id, en, de);
        text.add("dungeon.kingdomsatwar.bane." + id + ".desc", enDesc, deDesc);
    }
}
