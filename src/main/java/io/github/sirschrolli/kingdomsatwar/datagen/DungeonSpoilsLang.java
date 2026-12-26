package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der Dungeonbeute (seit 3.2.5): Waffen, Wächterrüstung, Schriftrolle, Schlüssel, Glocke, Truhe, Trophäen, Schätze, die Bücher
 * der Tiefe und was dabei gesagt wird. (Das Zubehör steht bei {@link AccessoryLang}.)
 */
final class DungeonSpoilsLang {
    private DungeonSpoilsLang() {}

    static void register(HeroLang.Text text) {
        // --- Waffen ---
        text.add("item.kingdomsatwar.crypt_blade", "Crypt Blade", "Gruftklinge");
        text.add("lore.kingdomsatwar.crypt_blade.1", "Dark steel with a guard of bone – it thirsts for the undead",
                "Dunkler Stahl mit einer Parierstange aus Knochen – er dürstet nach Untoten");
        text.add("lore.kingdomsatwar.crypt_blade.2", "Undead take half again as much damage; every hit heals you a little",
                "Untote nehmen die Hälfte mehr Schaden; jeder Treffer heilt dich ein wenig");
        text.add("item.kingdomsatwar.frost_spear", "Frost Spear", "Frostspeer");
        text.add("lore.kingdomsatwar.frost_spear.1", "Its tip is ice that never melts – hold to wind up, release to throw",
                "Seine Spitze ist Eis, das nie schmilzt – halten zum Ausholen, loslassen zum Werfen");
        text.add("lore.kingdomsatwar.frost_spear.2", "Slows every foe it hits; every third hit freezes them solid",
                "Verlangsamt jeden, den er trifft; jeder dritte Treffer friert ein");
        text.add("item.kingdomsatwar.tide_anchor", "Tide Anchor", "Gezeitenanker");
        text.add("lore.kingdomsatwar.tide_anchor.1", "Heavy as lead, and the chain is long – right-click: hurl it and drag a foe to you",
                "Schwer wie Blei, und die Kette ist lang – Rechtsklick: werfen und einen Gegner heranreißen");
        text.add("lore.kingdomsatwar.tide_anchor.2", "In water and rain it hits harder, reaches further and returns sooner",
                "Im Wasser und im Regen trifft er härter, reicht weiter und ist schneller wieder bereit");
        // seit 3.2.7: je Dungeonart eine eigene Waffe
        text.add("item.kingdomsatwar.grave_sickle", "Grave Sickle", "Grabsichel");
        text.add("lore.kingdomsatwar.grave_sickle.1", "Pale soul steel on a haft of coffin wood – found only in the crypts",
                "Fahler Seelenstahl an einem Stiel aus Sargholz – nur in den Grüften zu finden");
        text.add("lore.kingdomsatwar.grave_sickle.2", "Catches the souls of foes it fells (up to 5) – right-click: release them into every foe nearby",
                "Fängt die Seelen der Gefallenen (bis zu 5) – Rechtsklick: Sie fahren in alle Feinde ringsum");
        text.add("item.kingdomsatwar.grave_sickle.souls", "Souls: %s / %s", "Seelen: %s / %s");
        text.add("item.kingdomsatwar.ember_hammer", "Emberheart Hammer", "Glutkernhammer");
        text.add("lore.kingdomsatwar.ember_hammer.1", "Black iron around a core of embers that never cools – found only in the forges",
                "Schwarzeisen um einen Kern aus Glut, der nie erkaltet – nur in den Schmieden zu finden");
        text.add("lore.kingdomsatwar.ember_hammer.2", "Sets foes ablaze; a jump strike sends a wave of embers across the ground",
                "Setzt in Brand; ein Sprungschlag schickt eine Glutwelle über den Boden");
        text.add("item.kingdomsatwar.rime_bow", "Rime Bow", "Raureifbogen");
        text.add("lore.kingdomsatwar.rime_bow.1", "Its limbs wear a crust of hoarfrost that never thaws – found only in the ice vaults",
                "Seine Arme tragen eine Kruste aus Raureif, die nie taut – nur in den Eisgewölben zu finden");
        text.add("lore.kingdomsatwar.rime_bow.2", "Its arrows slow every foe they hit; every third hit freezes them solid",
                "Seine Pfeile verlangsamen jeden, den sie treffen; jeder dritte Treffer friert ein");
        text.add("item.kingdomsatwar.tide_dagger", "Tide Dagger", "Gezeitendolch");
        text.add("lore.kingdomsatwar.tide_dagger.1", "Sea silver, a guard like a breaking wave, a pearl for a pommel – found only in the sunken temples",
                "Meersilber, die Parierstange eine brechende Welle, der Knauf eine Perle – nur in den versunkenen Tempeln zu finden");
        text.add("lore.kingdomsatwar.tide_dagger.2", "Quick; strikes three quarters harder from behind, and harder still in water and rain",
                "Schnell; trifft von hinten um drei Viertel härter, im Wasser und im Regen noch mehr");
        // seit 3.3.3: die Waffe der Sandgräber
        text.add("item.kingdomsatwar.khopesh", "Khopesh", "Chepesch");
        text.add("lore.kingdomsatwar.khopesh.1", "A sickle sword of sun bronze, its hook worn bright – found only in the sand tombs",
                "Ein Sichelschwert aus Sonnenbronze, der Haken blank gewetzt – nur in den Sandgräbern zu finden");
        text.add("lore.kingdomsatwar.khopesh.2", "Its curve cuts the foes beside your target too; its hook tears shields aside",
                "Sein Bogen trifft auch die Gegner neben dem Ziel; sein Haken reißt Schilde beiseite");
        text.add("message.kingdomsatwar.scarab_amulet.rebirth", "The scarab stirs – the sun rises in you once more!",
                "Der Skarabäus regt sich – die Sonne geht in dir wieder auf!");
        // seit 3.3.4: die Waffe der Spinnennester
        text.add("item.kingdomsatwar.venom_fang", "Venom Fang", "Giftzahn");
        text.add("lore.kingdomsatwar.venom_fang.1", "A spider's fang as long as a forearm, its channel still wet – found only in the spider nests",
                "Ein Spinnenzahn, so lang wie ein Unterarm, seine Rinne noch feucht – nur in den Spinnennestern zu finden");
        text.add("lore.kingdomsatwar.venom_fang.2", "Quick; poisons every foe it hits and strikes poisoned foes harder",
                "Schnell; vergiftet jeden, den er trifft, und trifft Vergiftete härter");
        // seit 3.3.5: die Waffe der Pilzhöhlen
        text.add("item.kingdomsatwar.spore_club", "Spore Club", "Sporenkeule");
        text.add("lore.kingdomsatwar.spore_club.1", "A club of root wood crowned with a hard red cap – found only in the fungal caves",
                "Eine Keule aus Wurzelholz mit einem harten roten Pilzhut – nur in den Pilzhöhlen zu finden");
        text.add("lore.kingdomsatwar.spore_club.2", "Slow and heavy; weakens every foe it hits, and when one falls, its spores heal you and your companions",
                "Langsam und wuchtig; schwächt jeden, den sie trifft – fällt einer, heilen seine Sporen dich und deine Gefährten");
        // seit 3.3.6: die Waffe des Uhrwerks
        text.add("item.kingdomsatwar.wind_key", "Wind-Up Key", "Aufziehschlüssel");
        text.add("lore.kingdomsatwar.wind_key.1", "A brass key as long as a sword, its bit a cogwheel – found only in the clockworks",
                "Ein Messingschlüssel, so lang wie ein Schwert, der Bart ein Zahnrad – nur im Uhrwerk zu finden");
        text.add("lore.kingdomsatwar.wind_key.2", "Every hit winds it up; the fourth releases the spring – a harder blow that hurls the foe away and stuns it",
                "Jeder Treffer zieht ihn auf; der vierte lässt die Feder los – ein härterer Schlag, der den Gegner fortschleudert und lähmt");

        // --- Die Wächterrüstung ---
        text.add("item.kingdomsatwar.dungeon_warden_helmet", "Dungeon Warden Helmet", "Wächterhelm");
        text.add("item.kingdomsatwar.dungeon_warden_chestplate", "Dungeon Warden Chestplate", "Wächterharnisch");
        text.add("item.kingdomsatwar.dungeon_warden_leggings", "Dungeon Warden Leggings", "Wächterbeinschienen");
        text.add("item.kingdomsatwar.dungeon_warden_boots", "Dungeon Warden Boots", "Wächterstiefel");
        text.add("lore.kingdomsatwar.dungeon_warden_armor.1", "Worn by those who guarded the dungeons – they knew every trap",
                "Getragen von denen, die die Dungeons bewachten – sie kannten jede Falle");
        text.add("lore.kingdomsatwar.dungeon_warden_armor.2", "Each piece: a quarter less damage from traps – the full set: none at all",
                "Je Teil ein Viertel weniger Schaden durch Fallen – der ganze Satz: gar keiner mehr");

        // --- Zauber und Schlüssel ---
        text.add("item.kingdomsatwar.return_scroll", "Scroll of Homecoming", "Schriftrolle der Heimkehr");
        text.add("lore.kingdomsatwar.return_scroll.1", "Read it inside a dungeon, and you stand outside – with all your loot",
                "Lies sie in einem Dungeon, und du stehst draußen – mit aller Beute");
        text.add("lore.kingdomsatwar.return_scroll.2", "Works even where the gate won't let you leave; then it crumbles to dust",
                "Wirkt auch, wo der Schlund nicht gehen lässt; danach zerfällt sie zu Staub");
        text.add("item.kingdomsatwar.vault_key", "Vault Key", "Gewölbeschlüssel");
        text.add("lore.kingdomsatwar.vault_key.1", "The guardians of the dungeons carry it on their belts",
                "Die Wächter der Dungeons tragen ihn am Gürtel");
        text.add("lore.kingdomsatwar.vault_key.2", "Opens a locked treasure chest – and stays in the lock",
                "Öffnet eine verschlossene Schatztruhe – und bleibt im Schloss stecken");
        text.add("item.kingdomsatwar.soul_chime", "Soul Chime", "Seelenglöckchen");
        text.add("lore.kingdomsatwar.soul_chime.1", "Dark bronze, a soul flame for a clapper – its ring carries through walls",
                "Dunkle Bronze, eine Seelenflamme als Klöppel – sein Klang geht durch Wände");
        text.add("lore.kingdomsatwar.soul_chime.2", "Ring it: all monsters (and in a dungeon, all traps) nearby glow for 10 s",
                "Läuten: alle Monster (und im Dungeon alle Fallen) ringsum leuchten 10 s lang auf");
        text.add("item.kingdomsatwar.depth_compass", "Compass of the Depths", "Kompass der Tiefe");
        text.add("lore.kingdomsatwar.depth_compass.1", "Black iron around a dial of deep glass – it knows the way down",
                "Schwarzeisen um ein Zifferblatt aus Tiefenglas – er kennt den Weg hinab");
        text.add("lore.kingdomsatwar.depth_compass.2", "In a dungeon it points to the guardian's gate – once the guardian falls, to the stairs down",
                "Zeigt im Dungeon zum Tor des Wächters – ist er gefallen, zur Treppe hinab");

        // --- Truhe, Trophäen, Schätze ---
        text.add("block.kingdomsatwar.dungeon_locked_chest", "Locked Treasure Chest", "Verschlossene Schatztruhe");
        text.add("lore.kingdomsatwar.dungeon_locked_chest.1", "Iron bands, a golden lock – inside, the best a dungeon holds",
                "Eisenbänder, ein goldenes Schloss – darin das Beste, was ein Dungeon birgt");
        text.add("lore.kingdomsatwar.dungeon_locked_chest.2", "Only a Vault Key opens it", "Nur ein Gewölbeschlüssel öffnet sie");
        trophy(text, "crypt_king_trophy", "Crypt King Trophy", "Trophäe des Gruftkönigs");
        trophy(text, "rune_warden_trophy", "Rune Warden Trophy", "Trophäe des Runenwächters");
        trophy(text, "troll_father_trophy", "Troll Father Trophy", "Trophäe des Trollvaters");
        trophy(text, "ghost_captain_trophy", "Ghost Captain Trophy", "Trophäe des Geisterkapitäns");
        trophy(text, "sand_pharaoh_trophy", "Sand Pharaoh Trophy", "Trophäe des Sandpharaos");
        trophy(text, "spider_queen_trophy", "Spider Queen Trophy", "Trophäe der Spinnenkönigin");
        trophy(text, "mycelium_mother_trophy", "Mycelium Mother Trophy", "Trophäe der Myzelmutter");
        trophy(text, "clockmaker_trophy", "Clockmaker Trophy", "Trophäe des Uhrmachers");
        text.add("block.kingdomsatwar.golden_chalice", "Golden Chalice", "Goldkelch");
        text.add("lore.kingdomsatwar.golden_chalice.1", "Heavy gold set with rubies – a merchant pays well for it",
                "Schweres Gold mit Rubinen – ein Händler zahlt gut dafür");
        text.add("block.kingdomsatwar.jeweled_crown", "Jeweled Crown", "Juwelenkrone");
        text.add("lore.kingdomsatwar.jeweled_crown.1", "Once a forgotten king's – a merchant pays a fortune for it",
                "Einst die eines vergessenen Königs – ein Händler zahlt ein Vermögen dafür");
        text.add("block.kingdomsatwar.gem_casket", "Gem Casket", "Edelsteinschatulle");
        text.add("lore.kingdomsatwar.gem_casket.1", "Gold fittings, the lid ajar, and something glitters inside – a merchant pays well",
                "Goldbeschläge, der Deckel einen Spalt offen, darin funkelt es – ein Händler zahlt gut");

        // --- Die Bücher der Tiefe ---
        enchantment(text, "trap_sense", "Trap Sense", "Fallengespür",
                "Boots: a quarter less damage from dungeon traps per level, and spikes no longer slow you.",
                "Stiefel: je Stufe ein Viertel weniger Schaden durch die Fallen der Dungeons, und Stacheln bremsen nicht mehr.");
        enchantment(text, "mirror_strike", "Mirror Strike", "Spiegelschlag",
                "Sometimes a mirror image of the blade strikes again a moment later (half the damage).",
                "Manchmal schlägt kurz darauf ein Spiegelbild der Klinge noch einmal zu (halber Schaden).");
        enchantment(text, "grave_rest", "Grave Rest", "Grabesruhe",
                "The item stays with you when you die – even in a dungeon.",
                "Der Gegenstand bleibt beim Tod bei dir – auch im Dungeon.");
        enchantment(text, "guardian_bane", "Guardian's Bane", "Wächterbann",
                "More damage against the guardians and lords of the dungeons, and against other bosses.",
                "Mehr Schaden gegen die Wächter und Endgegner der Dungeons und gegen andere Bosse.");

        // --- Was gesagt wird ---
        text.add("message.kingdomsatwar.return_scroll.outside", "The scroll only works inside a dungeon.",
                "Die Schriftrolle wirkt nur in einem Dungeon.");
        text.add("message.kingdomsatwar.return_scroll.home", "The scroll crumbles – you are home, with all your loot.",
                "Die Schriftrolle zerfällt – du bist daheim, mit aller Beute.");
        text.add("message.kingdomsatwar.dungeon_locked_chest.locked", "Locked – a Vault Key opens it (the guardians carry them).",
                "Verschlossen – ein Gewölbeschlüssel öffnet sie (die Wächter tragen sie).");
        text.add("message.kingdomsatwar.mirror_ring.ally", "Your mirror image steps out of the ring and fights at your side!",
                "Dein Spiegelbild tritt aus dem Ring und kämpft an deiner Seite!");
        text.add("message.kingdomsatwar.grave_rest.kept", "Grave Rest: %s item(s) stayed with you.",
                "Grabesruhe: %s Gegenstand/Gegenstände blieben bei dir.");
        text.add("message.kingdomsatwar.truth_talisman.reveal", "The Talisman of Truth glows: %s",
                "Der Talisman der Wahrheit glüht: %s");
        text.add("message.kingdomsatwar.truth_talisman.none", "The Talisman of Truth stays dark – no curse, no blessing lies on this dungeon.",
                "Der Talisman der Wahrheit bleibt dunkel – auf diesem Dungeon liegt weder Fluch noch Segen.");
        text.add("message.kingdomsatwar.truth_talisman.weakened", "As long as you wear it, the curse only strikes you by half.",
                "Solange du ihn trägst, trifft dich der Fluch nur halb.");
        text.add("tooltip.kingdomsatwar.truth_talisman.here", "Here: %s", "Hier: %s");
    }

    private static void trophy(HeroLang.Text text, String id, String english, String deutsch) {
        text.add("block.kingdomsatwar." + id, english, deutsch);
        text.add("lore.kingdomsatwar." + id + ".1", "Taken from the lord of a dungeon – it still breathes, a little",
                "Dem Herrn eines Dungeons abgerungen – er atmet noch, ein wenig");
    }

    private static void enchantment(HeroLang.Text text, String id, String english, String deutsch, String descEnglish, String descDeutsch) {
        text.add("enchantment.kingdomsatwar." + id, english, deutsch);
        text.add("enchantment.kingdomsatwar." + id + ".desc", descEnglish, descDeutsch);
    }
}
