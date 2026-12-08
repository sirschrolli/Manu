package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte zu den neuen Flüchen (3.2.10): ihre Namen und Wirkungen (für den Talisman der Wahrheit und Manuels Spieltisch) und was sie
 * sagen, wenn sie zuschlagen. Ausgewählt hat sie der Spieler im Chat: 49 für jeden, 13 für Gruppen.
 */
final class DungeonCurseLang {
    private DungeonCurseLang() {}

    static void register(HeroLang.Text text) {
        // ---- Leib und Leben
        bane(text, "fever_dream", "Fever Dream", "Fiebertraum", "Every few minutes you feel sick for a few seconds – the world sways.",
                "Alle paar Minuten wird dir für einige Sekunden übel – das Bild schwankt.");
        bane(text, "pale_blood", "Pale Blood", "Bleiches Blut", "Healing potions, golden apples and healing springs heal only half as much.",
                "Heiltränke, goldene Äpfel und Heilquellen heilen nur halb so viel.");
        bane(text, "dusty_throat", "Dusty Throat", "Staubige Kehle", "Sprinting makes you three times as hungry.",
                "Sprinten macht dreimal so hungrig.");
        bane(text, "plague_boils", "Plague Boils", "Pestbeulen", "Hits from the undead poison you.", "Treffer von Untoten vergiften dich.");
        bane(text, "mortality", "Mortality", "Sterblichkeit", "Totems of Undying don't work here.", "Totems der Unsterblichkeit wirken hier nicht.");
        // ---- Kampf
        bane(text, "dull_blades", "Dull Blades", "Stumpfe Klingen", "Weapons wear out three times as fast.", "Waffen nutzen sich dreimal so schnell ab.");
        bane(text, "rusty_armor", "Rusty Armour", "Rostige Rüstung", "Armour wears out three times as fast.", "Rüstung nutzt sich dreimal so schnell ab.");
        bane(text, "cowards_arm", "Coward's Arm", "Feiger Arm", "There are no critical hits.", "Kritische Treffer gibt es nicht.");
        bane(text, "luckless_hand", "Luckless Hand", "Glücklose Hand", "Every fifth swing hits nothing but air.", "Jeder fünfte Schlag geht ins Leere.");
        bane(text, "recoil", "Recoil", "Rückschlag", "A quarter of your melee damage hits you.", "Ein Viertel deines Nahkampfschadens trifft dich selbst.");
        bane(text, "guardians_wrath", "Wrath of the Guardians", "Wut der Wächter", "The guardians have twice as much health.",
                "Die Wächter haben doppelt so viel Leben.");
        bane(text, "armored_foes", "Armoured Foes", "Gepanzerte Feinde", "Foes wear armour as if made of iron.", "Gegner tragen Rüstung wie aus Eisen.");
        bane(text, "fatigue", "Fatigue", "Ermüdung", "Every swing costs hunger.", "Jeder Schlag kostet Hunger.");
        // ---- Sinne und Sicht
        bane(text, "wrong_direction", "Wrong Direction", "Falsche Richtung", "Sounds come from the wrong side.", "Geräusche kommen von der falschen Seite.");
        bane(text, "blind_trust", "Blind Trust", "Blindes Vertrauen", "Health and hunger are not shown.", "Leben und Hunger werden nicht angezeigt.");
        bane(text, "dying_torches", "Dying Torches", "Verlöschende Fackeln", "Torches you carry or find go out after a minute.",
                "Fackeln, die du trägst oder findest, erlöschen nach einer Minute.");
        bane(text, "ghost_light", "Ghost Light", "Geisterlicht", "Foes cannot be made to glow – no soul chime, no spectral arrow.",
                "Gegner lassen sich nicht aufleuchten – kein Seelenglöckchen, kein Leuchtpfeil.");
        bane(text, "deceptive_signs", "Deceptive Signs", "Trügerische Zeichen", "The trap finder amulet also shows traps that aren't there.",
                "Das Fallenfinder-Amulett zeigt auch Fallen, die es nicht gibt.");
        bane(text, "shadow_behind", "Shadow at Your Back", "Schatten im Rücken",
                "Now and then a foe stands behind you for a moment – one that isn't there.",
                "Ab und zu steht für einen Augenblick ein Gegner hinter dir, der nicht da ist.");
        // ---- Bewegung und Wege
        bane(text, "tough_mud", "Sticky Mud", "Zäher Schlamm", "In some rooms mud slows every step.", "In manchen Räumen bremst Schlamm jeden Schritt.");
        bane(text, "no_sprint", "No Sprinting", "Kein Sprint", "You cannot sprint.", "Du kannst nicht sprinten.");
        bane(text, "chasms", "Chasms", "Abgründe", "More chasms and pits in the corridors.", "Mehr Schluchten und Abgründe in den Gängen.");
        bane(text, "locked_stairs", "Locked Stairs", "Verschlossene Treppe", "The stairs down open only when no foe of the level is left standing.",
                "Die Treppe hinab öffnet sich erst, wenn kein Gegner der Ebene mehr steht.");
        bane(text, "hexed_doors", "Hexed Doors", "Verhexte Türen", "Some passages lead into a completely different room.",
                "Manche Durchgänge führen in einen ganz anderen Raum.");
        bane(text, "no_way_back", "Way Back Barred", "Rückweg versperrt", "The gate back opens only when the first guardian falls.",
                "Das Tor zurück öffnet sich erst, wenn der erste Wächter fällt.");
        // ---- Magie, Tränke, Ausrüstung
        bane(text, "sour_potions", "Sour Potions", "Saure Tränke", "Potions randomly work differently from what the bottle says.",
                "Tränke wirken zufällig anders, als auf der Flasche steht.");
        bane(text, "cursed_rings", "Cursed Rings", "Verfluchte Ringe", "Accessories don't work – rings, amulets, bracers, belts.",
                "Zubehör wirkt nicht – Ringe, Amulette, Armreife, Gürtel.");
        bane(text, "faded_runes", "Faded Runes", "Verblasste Runen", "Enchantments work only half.", "Verzauberungen wirken nur halb.");
        bane(text, "dried_mana", "Dried-up Mana", "Versiegtes Mana", "Mana does not come back on its own.", "Mana kehrt nicht von selbst zurück.");
        bane(text, "empty_stomach", "Empty Stomach", "Leerer Magen", "Food fills you only half as much.", "Essen macht nur halb so satt.");
        bane(text, "mute_bells", "Mute Bells", "Stumme Glocken", "Soul chimes, horns and war horns have no effect.",
                "Seelenglöckchen, Hörner und Kriegshörner bleiben ohne Wirkung.");
        // ---- Gegner
        bane(text, "vengeance", "Vengeance", "Rachsucht", "When a foe falls, the others in the room grow faster and stronger.",
                "Fällt ein Gegner, werden die anderen im Raum schneller und stärker.");
        bane(text, "death_priest", "Death Priests", "Totenpriester", "In many rooms stands a priest who heals the others.",
                "In vielen Räumen steht ein Priester, der die anderen heilt.");
        bane(text, "undead_guardians", "Undead Guardians", "Untote Wächter", "The guardian of every level rises once more.",
                "Der Wächter jeder Ebene steht einmal wieder auf.");
        bane(text, "living_barrels", "Living Barrels", "Lebendige Fässer", "Barrels and pots can bite too.", "Auch Fässer und Töpfe können beißen.");
        // ---- Fallen und Gemäuer
        bane(text, "flood", "Flood", "Flut", "Some rooms slowly fill with water.", "Manche Räume laufen langsam voll Wasser.");
        bane(text, "trapdoors", "Trapdoors", "Falltüren", "Some floors drop away – spikes below.", "Mancher Boden klappt weg – darunter Stacheln.");
        bane(text, "bone_hands", "Bone Hands", "Knochenhände", "Hands reach up from the ground and hold you fast.",
                "Aus dem Boden greifen Hände und halten dich fest.");
        bane(text, "swapped_levers", "Swapped Levers", "Vertauschte Hebel", "Levers open doors in another room.", "Hebel öffnen Türen in einem anderen Raum.");
        bane(text, "thorn_vines", "Thorn Vines", "Dornenranken", "Thorny vines overgrow the passages.", "Dornige Ranken überwuchern Durchgänge.");
        // ---- Beute und Gier
        bane(text, "meager_inheritance", "Meagre Legacy", "Mageres Erbe", "Chests hold only half as much.", "Truhen halten nur halb so viel.");
        bane(text, "cursed_gold", "Cursed Gold", "Verfluchtes Gold", "Gold from chests burns in your pack: a little damage each minute.",
                "Gold aus Truhen brennt im Gepäck: ein wenig Schaden je Minute.");
        bane(text, "brittle_treasures", "Brittle Treasures", "Brüchige Schätze", "Hard hits sometimes shatter a piece of dungeon loot.",
                "Bei harten Treffern zerfällt manchmal ein Stück Dungeonbeute.");
        bane(text, "greedy_death", "Greedy Death", "Gieriger Tod", "Whoever dies loses everything they brought.",
                "Wer stirbt, verliert alles, was er mitbrachte.");
        bane(text, "fools_gold", "Fool's Gold", "Katzengold", "Some gold ingots are really copper – you only notice outside.",
                "Manche Goldbarren sind in Wahrheit Kupfer – das merkst du erst draußen.");
        bane(text, "hungry_chests", "Hungry Chests", "Hungrige Truhen", "A chest opens only once you feed it something.",
                "Eine Truhe öffnet sich erst, wenn du ihr etwas Essen gibst.");
        bane(text, "blood_price", "Blood Price", "Blutpreis", "Every chest costs a heart to open.", "Jede Truhe kostet beim Öffnen ein Herz.");
        // ---- Zeit und Seltsames
        bane(text, "hourglass", "Hourglass", "Sanduhr", "After 45 minutes the dungeon casts you out – without its loot – and collapses.",
                "Nach 45 Minuten wirft dich der Dungeon hinaus – ohne seine Beute – und stürzt ein.");
        bane(text, "shifting_curses", "Shifting Curses", "Wechselnde Flüche", "Every ten minutes the curse changes.", "Alle zehn Minuten wechselt der Fluch.");
        // ---- Gruppe
        bane(text, "shared_suffering", "Shared Suffering", "Geteiltes Leid", "Poison, burning and slowness spread to companions nearby.",
                "Gift, Brand und Verlangsamung springen auf Gefährten in der Nähe über.");
        bane(text, "the_chosen", "The Chosen One", "Der Auserwählte", "Only one can open chests – who, changes every level.",
                "Nur einer kann Truhen öffnen – wer, wechselt jede Ebene.");
        bane(text, "key_bearer", "Key Bearer", "Schlüsselträger", "Only one can open gates and doors.", "Nur einer kann Gitter und Türen öffnen.");
        bane(text, "separate_ways", "Separate Ways", "Getrennte Wege", "On entering, each of you lands in a different room of the level.",
                "Beim Betreten landet jeder in einem anderen Raum der Ebene.");
        bane(text, "mirror_gang", "Mirror Gang", "Spiegelbande", "In the great hall each of you meets your own double.",
                "Im großen Saal tritt jedem sein eigener Doppelgänger entgegen.");
        bane(text, "envious_chests", "Envious Chests", "Neidische Truhen", "When one opens a chest, a brief curse strikes the others.",
                "Öffnet einer eine Truhe, trifft die anderen ein kurzer Fluch.");
        bane(text, "shared_loop", "Shared Loop", "Gemeinsame Schleife", "The time loop pulls everyone back at once.",
                "Die Zeitschleife reißt alle zugleich zurück.");
        bane(text, "soul_pledge", "Soul Pledge", "Seelenpfand", "If one dies, all lose their dungeon loot.", "Stirbt einer, verlieren alle ihre Dungeonbeute.");
        bane(text, "chained", "Chained Together", "Zusammengekettet", "Each two of you are chained together: six blocks apart at most.",
                "Je zwei von euch sind aneinander gekettet: höchstens sechs Blöcke Abstand.");
        bane(text, "distrust", "Distrust", "Misstrauen", "Companions sometimes see each other as foes for a few seconds.",
                "Gefährten sehen einander manchmal für Sekunden als Gegner.");
        bane(text, "pack_mule", "Pack Mule", "Lastesel", "Only one can take loot from chests and carries it for all.",
                "Nur einer kann Beute aus Truhen nehmen und trägt sie für alle.");
        bane(text, "unequal_powers", "Unequal Powers", "Ungleiche Kräfte", "On every level one is strong and one is weak – by chance.",
                "Je Ebene ist einer stark und einer schwach – zufällig verteilt.");
        bane(text, "shared_homecoming", "Shared Homecoming", "Gemeinsame Heimkehr", "The scroll of homecoming takes everyone along – or no one.",
                "Die Schriftrolle der Heimkehr nimmt alle mit – oder niemanden.");

        // ---- was sie sagen, wenn sie zuschlagen
        String m = "message.kingdomsatwar.dungeon.";
        text.add(m + "shifting", "The curse shifts …", "Der Fluch wandelt sich …");
        text.add(m + "mortality", "The totem stays cold – here, death is final.", "Das Totem bleibt kalt – hier ist der Tod endgültig.");
        text.add(m + "luckless", "Your blow hits nothing but air.", "Dein Schlag geht ins Leere.");
        text.add(m + "sour_potion", "The potion tastes sour …", "Der Trank schmeckt sauer …");
        text.add(m + "mute_bells", "Not a sound – it stays mute.", "Kein Laut – es bleibt stumm.");
        text.add(m + "undead_guardian", "The guardian rises once more!", "Der Wächter erhebt sich noch einmal!");
        text.add(m + "vengeance", "The others fly into a rage!", "Die anderen geraten in Raserei!");
        text.add(m + "hungry_chest", "The chest growls – it wants something to eat. Hold some food in your hand.",
                "Die Truhe knurrt – sie will etwas zu essen. Nimm etwas Essbares in die Hand.");
        text.add(m + "hungry_chest_fed", "The chest gulps it down and opens.", "Die Truhe schlingt es hinunter und öffnet sich.");
        text.add(m + "blood_price", "The chest drinks your blood.", "Die Truhe trinkt dein Blut.");
        text.add(m + "blood_price_weak", "You have too little blood left for this chest.", "Für diese Truhe hast du zu wenig Blut.");
        text.add(m + "living_barrel", "The barrel bites!", "Das Fass beißt zu!");
        text.add(m + "living_pot", "The pot bites!", "Der Topf beißt zu!");
        text.add(m + "swapped_lever", "Somewhere a door creaks open …", "Irgendwo knarrt eine Tür …");
        text.add(m + "swapped_lever_self", "The door next to you creaks …", "Die Tür neben dir knarrt …");
        text.add(m + "cursed_gold", "The gold burns in your pack!", "Das Gold brennt im Gepäck!");
        text.add(m + "brittle", "%s crumbles to dust.", "%s zerfällt zu Staub.");
        text.add(m + "fools_gold", "Fool's gold! %s of your gold ingots were copper.", "Katzengold! %s deiner Goldbarren waren Kupfer.");
        text.add(m + "bone_hands", "Bony hands hold you fast!", "Knochenhände halten dich fest!");
        text.add(m + "hourglass", "The sand is running out: %s minutes left.", "Der Sand rinnt: noch %s Minuten.");
        text.add(m + "hourglass_last", "The sand is running out: one minute left.", "Der Sand rinnt: noch eine Minute.");
        text.add(m + "hourglass_out", "The sand has run out – the dungeon casts you out and collapses; its loot stays behind.",
                "Der Sand ist verronnen – der Dungeon wirft dich hinaus und stürzt ein; seine Beute bleibt zurück.");
        text.add(m + "hexed_door", "The passage twists – this is not where you were going.", "Der Durchgang verdreht sich – hier wolltest du nicht hin.");
        text.add(m + "flood", "The doors slam shut – water pours in!", "Die Türen fallen zu – Wasser strömt herein!");
        text.add(m + "flood_drained", "The water drains away, the doors open.", "Das Wasser fließt ab, die Türen gehen auf.");
        text.add(m + "no_way_back", "The gate stays shut – there is no way back until the first guardian falls.",
                "Das Tor bleibt zu – zurück geht es erst, wenn der erste Wächter fällt.");
        text.add(m + "locked_stairs", "The gate stays down: %s foes still stand on this level.", "Das Gitter bleibt unten: Auf dieser Ebene stehen noch %s Gegner.");
        text.add(m + "the_chosen", "On this level, %s is the chosen one – only they can open chests.",
                "Auf dieser Ebene ist %s der Auserwählte – nur er kann Truhen öffnen.");
        text.add(m + "the_chosen_only", "Only %s, the chosen one, can open chests here.", "Nur %s, der Auserwählte, kann hier Truhen öffnen.");
        text.add(m + "key_bearer", "%s is the key bearer – only they can open gates and doors.",
                "%s ist der Schlüsselträger – nur er kann Gitter und Türen öffnen.");
        text.add(m + "key_bearer_only", "Only %s, the key bearer, can open this.", "Nur %s, der Schlüsselträger, kann das öffnen.");
        text.add(m + "pack_mule", "%s is the pack mule – only they can take loot from chests.",
                "%s ist der Lastesel – nur er kann Beute aus Truhen nehmen.");
        text.add(m + "pack_mule_only", "Only %s, the pack mule, can take loot from chests.", "Nur %s, der Lastesel, kann Beute aus Truhen nehmen.");
        text.add(m + "unequal_powers", "On this level %s is strong and %s is weak.", "Auf dieser Ebene ist %s stark und %s schwach.");
        text.add(m + "mirror_gang", "Your doubles step out of the shadows!", "Eure Doppelgänger treten aus den Schatten!");
        text.add(m + "shared_loop", "Time snaps back – for all of you.", "Die Zeit springt zurück – für euch alle.");
        text.add(m + "chained", "The chain drags you to %s.", "Die Kette reißt dich zu %s.");
        text.add(m + "envious_chests", "%s opened a chest – envy strikes you!", "%s hat eine Truhe geöffnet – der Neid trifft dich!");
        text.add(m + "soul_pledge", "%s has fallen – the soul pledge takes your dungeon loot.", "%s ist gefallen – das Seelenpfand nimmt dir deine Beute.");
        text.add(m + "separate_ways", "You are alone – the others are somewhere else on this level.",
                "Du bist allein – die anderen sind anderswo auf dieser Ebene.");
        text.add(m + "homecoming_missing", "The scroll takes everyone – or no one: %s are too far away.",
                "Die Schriftrolle nimmt alle mit – oder niemanden: %s sind zu weit fort.");
        text.add(m + "homecoming_along", "%s reads the scroll – you are going home together.", "%s liest die Schriftrolle – ihr kehrt gemeinsam heim.");
        text.add("entity.kingdomsatwar.death_priest", "Death Priest", "Totenpriester");
    }

    private static void bane(HeroLang.Text text, String id, String en, String de, String enDesc, String deDesc) {
        text.add("dungeon.kingdomsatwar.bane." + id, en, de);
        text.add("dungeon.kingdomsatwar.bane." + id + ".desc", enDesc, deDesc);
    }
}
