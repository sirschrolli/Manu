package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte des neuen Zubehörs (1.0 Beta 11): sechzig Ringe, Amulette, Armreife und Gürtel aus allen Welten, Meteorring, Meteoramulett und
 * Meteorarmbrust, die sechs neuen Werte und woher die Funde, die Beute der Bosse und die Ware des Händlers kommen.
 */
final class JewelryLang {
    private JewelryLang() {}

    private static void item(HeroLang.Text text, String id, String english, String deutsch, String loreEnglish, String loreDeutsch) {
        text.add("item.kingdomsatwar." + id, english, deutsch);
        text.add("lore.kingdomsatwar." + id + ".1", loreEnglish, loreDeutsch);
    }

    /** Wer das Stück als Beute trägt (der Boss mit seinem Namen). */
    private static void boss(HeroLang.Text text, String id, String english, String deutsch) {
        text.add("accessory.kingdomsatwar.boss." + id, "Rare spoils of " + english, "Seltene Beute: " + deutsch);
    }

    static void register(HeroLang.Text text) {
        // --- Meteoreisen ---
        item(text, "meteor_ring", "Meteor Ring", "Meteorring",
                "Heavy meteoric iron that remembers its fall.", "Schweres Meteoreisen, das sich an seinen Sturz erinnert.");
        text.add("lore.kingdomsatwar.meteor_ring.2", "Land from 4 blocks or higher and you strike like a meteor: a shock wave throws foes back",
                "Landest du aus 4 Blöcken oder höher, schlägst du ein wie ein Meteorit: eine Druckwelle wirft Feinde zurück");
        item(text, "meteor_amulet", "Meteor Amulet", "Meteoramulett",
                "A shard of a falling star, still glowing in its cracks.", "Ein Splitter einer Sternschnuppe, in den Rissen glüht er noch.");
        text.add("lore.kingdomsatwar.meteor_amulet.2", "Below 4 hearts a star shield wraps around you (4 hearts, 10 s – then it rests 3 minutes)",
                "Unter 4 Herzen legt sich ein Sternenschild um dich (4 Herzen, 10 s – dann ruht es 3 Minuten)");
        text.add("message.kingdomsatwar.meteor_amulet.shield", "A star shield wraps around you!", "Ein Sternenschild legt sich um dich!");
        text.add("item.kingdomsatwar.meteor_crossbow", "Meteor Crossbow", "Meteorarmbrust");
        text.add("lore.kingdomsatwar.meteor_crossbow.1", "Meteoric iron and blaze rods: heavy to draw, its bolts glow",
                "Meteoreisen und Lohenruten: schwer zu spannen, ihre Bolzen glühen");
        text.add("lore.kingdomsatwar.meteor_crossbow.2", "Bolts set foes alight and strike with a small shock wave",
                "Die Bolzen setzen in Brand und schlagen mit einer kleinen Druckwelle ein");

        // --- Oberwelt ---
        item(text, "hewer_ring", "Hewer's Ring", "Hauerring",
                "Plain copper, the way the hewers wear it underground.", "Schlichtes Kupfer, wie es die Hauer unter Tage tragen.");
        item(text, "fencer_amulet", "Fencer's Amulet", "Fechteramulett",
                "A flint edge on a steel chain – every swing reaches further.", "Eine Feuersteinschneide an Stahl – jeder Schwung reicht weiter.");
        item(text, "hunter_bracelet", "Hunter's Bracelet", "Jägerreif",
                "A rabbit's foot for quick, quiet feet.", "Eine Hasenpfote für flinke, leise Füße.");
        item(text, "ranger_belt", "Ranger's Belt", "Waldläufergürtel",
                "Mud, snow and soul sand barely slow its wearer.", "Schlamm, Schnee und Seelensand bremsen seinen Träger kaum.");
        item(text, "crown_jewel_ring", "Crown Jewel Ring", "Kronjuwelring",
                "Once the pride of a forgotten king.", "Einst der Stolz eines vergessenen Königs.");
        item(text, "knight_amulet", "Knight's Amulet", "Ritteramulett",
                "A small shield of steel, worn over the heart.", "Ein kleiner Schild aus Stahl, über dem Herzen getragen.");
        item(text, "raven_signet", "Raven Signet", "Rabensiegel",
                "The seal ring of Ravenrock – heavy, like its owner's fist.", "Der Siegelring derer von Rabenfels – schwer wie die Faust seines Herrn.");
        item(text, "jade_ring", "Jade Ring", "Jadering",
                "Green stone from distant lands, cool on the skin.", "Grüner Stein aus fernen Ländern, kühl auf der Haut.");
        item(text, "amber_amulet", "Amber Amulet", "Bernsteinamulett",
                "A drop of ancient resin with a tiny beetle inside – a lucky charm.", "Ein Tropfen uraltes Harz mit einem Käfer darin – ein Glücksbringer.");
        item(text, "silver_bracelet", "Silver Bracelet", "Silberreif",
                "Good silver, hammered thick.", "Gutes Silber, dick gehämmert.");
        item(text, "merchant_belt", "Merchant's Belt", "Kaufmannsgürtel",
                "Every lost coin rolls back to its wearer.", "Jede verlorene Münze rollt zu seinem Träger zurück.");
        // --- Nether ---
        item(text, "cinder_ring", "Cinder Ring", "Glutring",
                "Blaze powder fused into gold – it never cools.", "Lohenstaub, in Gold geschmolzen – er kühlt nie ab.");
        item(text, "ghast_amulet", "Ghast Tear Amulet", "Ghastträne",
                "A ghast's tear: no blast can push its wearer far.", "Eine Träne des Ghasts: Keine Explosion wirft ihren Träger weit.");
        item(text, "magma_bracelet", "Magma Bracelet", "Magmareif",
                "Whoever grabs its wearer burns their fingers.", "Wer seinen Träger packt, verbrennt sich die Finger.");
        item(text, "strider_belt", "Strider Belt", "Schreitergürtel",
                "Steady steps, even on soul sand.", "Sichere Schritte, auch auf Seelensand.");
        item(text, "fortress_ring", "Fortress Ring", "Festungsring",
                "Taken from the barracks of an old fortress in the Nether.", "Aus den Kasernen einer alten Festung im Nether.");
        item(text, "quartz_amulet", "Quartz Amulet", "Quarzamulett",
                "A cluster of Nether quartz, sharp as a blade.", "Eine Druse aus Netherquarz, scharf wie eine Klinge.");
        item(text, "glutsmith_bracelet", "Ember Smith's Bracelet", "Ambossreif des Glutschmieds",
                "Forged on Malleus' own anvil – it weighs on the arm.", "Auf Malleus' eigenem Amboss geschmiedet – er wiegt schwer am Arm.");
        // --- End ---
        item(text, "shulker_ring", "Shulker Ring", "Shulkerring",
                "A sliver of shulker shell that softens every fall.", "Ein Stück Shulkerschale, das jeden Sturz abfedert.");
        item(text, "ender_amulet", "Ender Amulet", "Enderamulett",
                "An ender eye that sees a little further.", "Ein Enderauge, das ein Stück weiter sieht.");
        item(text, "phasit_bracelet", "Phasite Bracelet", "Phasitreif",
                "It flickers – and so do the steps of its wearer.", "Er flackert – und die Schritte seines Trägers mit ihm.");
        item(text, "hover_belt", "Hover Belt", "Schwebegürtel",
                "Popped chorus fruit makes its wearer lighter.", "Geplatzte Chorusfrüchte machen seinen Träger leichter.");
        item(text, "star_shard_ring", "Star Shard Ring", "Sternsplitterring",
                "A splinter of starlight from the outer islands.", "Ein Splitter Sternenlicht von den äußeren Inseln.");
        item(text, "purpur_amulet", "Purpur Amulet", "Purpuramulett",
                "From the treasure of a Purpur Watchtower – it pulls gently upward.", "Aus dem Schatz einer Purpurwarte – es zieht sanft nach oben.");
        item(text, "phasmor_ring", "Ring of the Voidwalker King", "Ring des Leerwandlerkönigs",
                "Phasmor wore it on his blade hand.", "Phasmor trug ihn an der Schwerthand.");
        // --- Feenreich ---
        item(text, "dew_ring", "Dewdrop Ring", "Tauring",
                "Fae dust in gold, fresh as morning dew.", "Feenstaub in Gold, frisch wie Morgentau.");
        item(text, "moth_amulet", "Moth Amulet", "Mottenamulett",
                "Spun from moth silk: quiet and light.", "Aus Mottenseide gesponnen: leise und leicht.");
        item(text, "rose_quartz_bracelet", "Rose Quartz Bracelet", "Rosenquarzreif",
                "Warm stone that beats in time with the heart.", "Warmer Stein, der im Takt des Herzens schlägt.");
        item(text, "pixie_belt", "Pixie Belt", "Wichtelgürtel",
                "Fae dust in every seam – its wearer hops like a pixie.", "Feenstaub in jeder Naht – sein Träger hüpft wie ein Wichtel.");
        item(text, "glimmer_ring", "Glimmer Ring", "Glimmerring",
                "It glimmers – and what glitters comes to it.", "Er glimmt – und was glitzert, kommt zu ihm.");
        item(text, "elder_amulet", "Elder Amulet", "Ältestenamulett",
                "The fae elders wear it until their thousandth spring.", "Die Ältesten der Feen tragen es bis zu ihrem tausendsten Frühling.");
        item(text, "moth_queen_bracelet", "Moth Queen's Bracelet", "Reif der Mottenkönigin",
                "Noctua's wings, cast in silver – soundless and swift.", "Noctuas Flügel in Silber gegossen – lautlos und schnell.");
        // --- Schattenwelt ---
        item(text, "dusk_ring", "Dusk Ring", "Dämmerring",
                "A night crystal in moonsilver drinks a little of every wound.", "Ein Nachtkristall in Mondsilber trinkt ein wenig von jeder Wunde.");
        item(text, "umbra_amulet", "Umbral Amulet", "Schattenamulett",
                "Shadow essence sees in the dark and walks without a sound.", "Schattenessenz sieht im Dunkeln und geht ohne Laut.");
        item(text, "soul_bracelet", "Soul Bracelet", "Seelenreif",
                "A soul crystal that hungers.", "Ein Seelenkristall, der hungert.");
        item(text, "nightsteel_belt", "Nightsteel Belt", "Nachtstahlgürtel",
                "Black plates on dark leather – armor and shadow at once.", "Schwarze Platten auf dunklem Leder – Panzer und Schatten zugleich.");
        item(text, "wisp_ring", "Will-o'-Wisp Ring", "Irrlichtring",
                "A tiny light that leads its wearer through the dark.", "Ein kleines Licht, das seinen Träger durchs Dunkel führt.");
        item(text, "abyssite_amulet", "Abyssite Amulet", "Abyssitamulett",
                "Abyssite from the deepest shafts of the shadow world.", "Abyssit aus den tiefsten Schächten der Schattenwelt.");
        item(text, "shepherd_ring", "Soul Shepherd's Ring", "Ring des Seelenhirten",
                "With it the shepherd gathered the lost souls.", "Mit ihm sammelte der Hirte die verlorenen Seelen.");
        // --- Leere ---
        item(text, "sky_iron_ring", "Sky Iron Ring", "Himmelseisenring",
                "Sky iron weighs almost nothing.", "Himmelseisen wiegt fast nichts.");
        item(text, "void_amulet", "Void Amulet", "Leerenamulett",
                "A void shard pulls stone toward the hand.", "Ein Leerensplitter zieht den Stein zur Hand.");
        item(text, "comet_bracelet", "Comet Bracelet", "Kometenreif",
                "Its tail of light trails every blow.", "Sein Schweif aus Licht folgt jedem Schlag.");
        item(text, "orbit_belt", "Orbit Belt", "Umlaufgürtel",
                "Its wearer falls as slowly as the stars.", "Sein Träger fällt so langsam wie die Sterne.");
        item(text, "nebula_ring", "Nebula Ring", "Nebelring",
                "A swirl of star mist held in sky iron.", "Ein Wirbel aus Sternennebel, in Himmelseisen gefasst.");
        item(text, "starlight_amulet", "Starlight Amulet", "Sternlichtamulett",
                "It shines for its wearer, even in the void.", "Es leuchtet seinem Träger, auch in der Leere.");
        item(text, "star_weaver_bracelet", "Star Weaver's Bracelet", "Reif der Sternenweberin",
                "Woven from threads of starlight – the arm strikes faster.", "Aus Fäden von Sternenlicht gewebt – der Arm schlägt schneller.");
        // --- Abgrund ---
        item(text, "chaos_ring", "Chaos Ring", "Chaosring",
                "Great strength for a thin skin – the abyss always takes something.", "Große Kraft für eine dünne Haut – der Abgrund nimmt immer etwas.");
        item(text, "hourglass_amulet", "Hourglass Amulet", "Stundenglas",
                "A clock on a chain: for its wearer, time runs a little faster.", "Eine Uhr an der Kette: Für ihren Träger läuft die Zeit ein wenig schneller.");
        item(text, "rift_bracelet", "Rift Bracelet", "Rissreif",
                "A crack in the world – it strikes hard and takes its toll.", "Ein Riss in der Welt – er schlägt hart zu und fordert seinen Preis.");
        item(text, "chronit_belt", "Chronite Belt", "Chronitgürtel",
                "Chronite plates that hurry every step.", "Chronitplatten, die jeden Schritt antreiben.");
        item(text, "paradox_ring", "Paradox Ring", "Paradoxring",
                "It strikes before the arm moves.", "Er schlägt zu, bevor der Arm sich rührt.");
        item(text, "abyss_eye_amulet", "Eye of the Abyss", "Auge des Abgrunds",
                "It never closes – and nothing knocks it over.", "Es schließt sich nie – und nichts wirft es um.");
        item(text, "hour_warden_belt", "Hour Warden's Belt", "Gürtel des Stundenwächters",
                "Clockwork plates from the warden's armor.", "Uhrwerkplatten aus der Rüstung des Wächters.");
        // --- Urmeer ---
        item(text, "coral_ring", "Coral Ring", "Korallenring",
                "Living coral in sea silver – the sea carries its wearer.", "Lebende Koralle in Seesilber – das Meer trägt seinen Träger.");
        item(text, "nautilus_amulet", "Nautilus Amulet", "Nautilusamulett",
                "A nautilus shell, hard as a helmet.", "Eine Nautilusschale, hart wie ein Helm.");
        item(text, "pearl_bracelet", "Pearl Bracelet", "Perlenreif",
                "Pearls of the merfolk, strung on gold.", "Perlen des Meervolks, auf Gold gefädelt.");
        item(text, "crab_belt", "Crab Belt", "Krabbengürtel",
                "Crab claws on the buckle – they pinch back.", "Krabbenscheren an der Schnalle – sie zwicken zurück.");
        item(text, "undertow_ring", "Undertow Ring", "Sogring",
                "It pulls its wearer through the water like a current.", "Er zieht seinen Träger wie eine Strömung durchs Wasser.");
        item(text, "leviathan_amulet", "Leviathan Amulet", "Leviathanamulett",
                "A scale of the great sea beast.", "Eine Schuppe des großen Meeresungeheuers.");
        item(text, "sea_witch_bracelet", "Sea Witch's Bracelet", "Reif der Meerhexe",
                "The witch's bracelet – the deep sea obeys it.", "Der Reif der Hexe – die Tiefsee gehorcht ihm.");

        // --- Woher es kommt ---
        text.add("accessory.kingdomsatwar.found", "Rare find in chests of %s", "Seltener Fund in Truhen %s");
        text.add("accessory.kingdomsatwar.world.overworld", "the Overworld", "der Oberwelt");
        text.add("accessory.kingdomsatwar.world.nether", "the Nether", "des Nethers");
        text.add("accessory.kingdomsatwar.world.end", "the End", "des Ends");
        text.add("accessory.kingdomsatwar.world.shadow", "the Shadow World", "der Schattenwelt");
        text.add("accessory.kingdomsatwar.world.void", "the Void", "der Leere");
        text.add("accessory.kingdomsatwar.world.abyss", "the Abyss", "des Abgrunds");
        text.add("accessory.kingdomsatwar.world.urmeer", "the Primal Sea", "des Urmeers");
        text.add("accessory.kingdomsatwar.world.fae", "the Fae Realm", "des Feenreichs");
        text.add("accessory.kingdomsatwar.merchant", "Sold by the merchant (expensive)", "Beim Händler zu kaufen (teuer)");
        boss(text, "raven_signet", "Kuno of Ravenrock", "Kuno von Rabenfels");
        boss(text, "glutsmith_bracelet", "Malleus, the Ember Smith", "Malleus, der Glutschmied");
        boss(text, "phasmor_ring", "Phasmor, the Voidwalker King", "Phasmor, der Leerwandlerkönig");
        boss(text, "moth_queen_bracelet", "Noctua, the Moth Queen", "Noctua, die Mottenkönigin");
        boss(text, "shepherd_ring", "the Soul Shepherd", "der Seelenhirte");
        boss(text, "star_weaver_bracelet", "the Star Weaver", "die Sternenweberin");
        boss(text, "hour_warden_belt", "the Hour Warden", "der Stundenwächter");
        boss(text, "sea_witch_bracelet", "the Sea Witch", "die Meerhexe");

        // --- die neuen Werte ---
        stat(text, "sweeping", "%s%% Sweeping Damage", "%s %% Schwungschaden");
        stat(text, "mining_efficiency", "%s Mining Efficiency", "%s Abbaugeschick");
        stat(text, "sneaking_speed", "%s%% Sneaking Speed", "%s %% Schleichtempo");
        stat(text, "sure_footed", "%s%% Sure-Footedness", "%s %% Trittsicherheit");
        stat(text, "gravity", "%s%% Gravity", "%s %% Schwerkraft");
        stat(text, "blast_steady", "%s%% Blast Resistance", "%s %% Halt gegen Explosionen");
    }

    private static void stat(HeroLang.Text text, String key, String english, String deutsch) {
        text.add("accessory.kingdomsatwar.stat." + key, english, deutsch);
    }
}
