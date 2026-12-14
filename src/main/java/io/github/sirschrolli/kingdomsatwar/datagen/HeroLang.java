package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.ModItems;

/**
 * Texte zum eigenen Helden: Herz- und Manakristalle, Heldenstufe, Talentbaum und Charakterfenster (seit dem großen Talentbaum, 3.8.0,
 * ohne Ränge, Titel, Handwerkspunkte und den Heldenweg – alles steckt im Baum).
 */
final class HeroLang {
    @FunctionalInterface
    interface Text {
        void add(String key, String english, String deutsch);
    }

    private HeroLang() {}

    static void register(Text text) {
        // --- Herz- und Manakristalle ---
        text.add("item.kingdomsatwar.heart_crystal", "Heart Crystal", "Herzkristall");
        text.add(ModItems.loreKey("heart_crystal", 1), "Right-click: half a heart more, for good", "Rechtsklick: ein halbes Herz mehr, für immer");
        text.add(ModItems.loreKey("heart_crystal", 2), "Grows rarely in caves – at most 50", "Wächst selten in Höhlen – höchstens 50");
        text.add("item.kingdomsatwar.mana_crystal", "Mana Crystal", "Manakristall");
        text.add(ModItems.loreKey("mana_crystal", 1), "Right-click: 10 more mana, for good", "Rechtsklick: 10 Mana mehr, für immer");
        text.add(ModItems.loreKey("mana_crystal", 2), "Grows rarely deep in caves – at most 50", "Wächst selten tief in Höhlen – höchstens 50");
        text.add("block.kingdomsatwar.heart_crystal_formation", "Heart Crystal", "Herzkristall");
        text.add("block.kingdomsatwar.mana_crystal_formation", "Mana Crystal", "Manakristall");
        text.add("message.kingdomsatwar.crystal.heart.absorbed", "❤ Half a heart more! Now %1$s hearts (%2$s/%3$s heart crystals)",
                "❤ Ein halbes Herz mehr! Jetzt %1$s Herzen (%2$s/%3$s Herzkristalle)");
        text.add("message.kingdomsatwar.crystal.mana.absorbed", "◆ More mana! Now up to %1$s mana (%2$s/%3$s mana crystals)",
                "◆ Mehr Mana! Jetzt bis zu %1$s Mana (%2$s/%3$s Manakristalle)");
        text.add("message.kingdomsatwar.crystal.heart.full", "You have already absorbed all %s heart crystals",
                "Du hast schon alle %s Herzkristalle aufgenommen");
        text.add("message.kingdomsatwar.crystal.mana.full", "You have already absorbed all %s mana crystals",
                "Du hast schon alle %s Manakristalle aufgenommen");
        text.add("tooltip.kingdomsatwar.crystal.count", "Absorbed: %s/%s", "Aufgenommen: %s/%s");

        // --- Heldenstufe und Charakterfenster ---
        text.add("key.category.kingdomsatwar.hero", "Kingdoms at War: Hero", "Kingdoms at War: Held");
        text.add("key.kingdomsatwar.character", "Character & talent tree", "Charakter & Talentbaum");
        text.add("key.kingdomsatwar.pat", "Pat (talent)", "Streicheln (Talent)");
        text.add("key.kingdomsatwar.chronicle", "Open the Chronicle of the Seal", "Chronik des Siegels aufschlagen");
        text.add("gui.kingdomsatwar.character.title", "Character", "Charakter");
        text.add("gui.kingdomsatwar.character.level", "Hero Level %s", "Heldenstufe %s");
        text.add("gui.kingdomsatwar.character.level_of", "of %s", "von %s");
        text.add("gui.kingdomsatwar.character.level.tip", "Hero level %s of %s", "Heldenstufe %s von %s");
        text.add("gui.kingdomsatwar.character.level.hint", "Every level brings a talent point – and along the way new nodes open in the talent "
                + "tree. The level alone makes you no stronger: everything is in the tree.", "Jede Stufe bringt einen Talentpunkt – und unterwegs "
                + "öffnen sich neue Knoten im Talentbaum. Die Stufe allein macht nicht stärker: Alles steckt im Baum.");
        text.add("gui.kingdomsatwar.character.experience", "%s / %s", "%s / %s");
        text.add("gui.kingdomsatwar.character.experience.max", "%s – highest level", "%s – höchste Stufe");
        text.add("gui.kingdomsatwar.character.next", "%s more for hero level %s", "Noch %s bis Heldenstufe %s");
        text.add("gui.kingdomsatwar.character.spent", "%s of %s spent", "%s von %s verteilt");
        // die Heldenkraft – seit 3.8.0 Knoten im Baum (Heldenherz, Heldenhand, Heldengeist, Heldenhaut)
        text.add("gui.kingdomsatwar.character.might.health", "+%s hearts (Hero's Heart)", "+%s Herzen (Heldenherz)");
        text.add("gui.kingdomsatwar.character.might.damage", "+%s damage (Hero's Hand)", "+%s Schaden (Heldenhand)");
        text.add("gui.kingdomsatwar.character.might.mana", "+%s mana · recovers %s %% faster (Hero's Spirit)",
                "+%s Mana · erholt sich %s %% schneller (Heldengeist)");
        text.add("gui.kingdomsatwar.character.might.toughness", "+%s armour toughness (Hero's Hide)", "+%s Rüstungshärte (Heldenhaut)");
        text.add("gui.kingdomsatwar.character.immortal.ready", "Light of immortality: ready", "Licht der Unsterblichkeit: bereit");
        text.add("gui.kingdomsatwar.character.immortal.rest", "Light of immortality: rests for %s more minutes",
                "Licht der Unsterblichkeit: ruht noch %s Minuten");
        text.add("gui.kingdomsatwar.character.sources.title", "Hero experience", "Heldenerfahrung");
        // seit 2.0: die Werte mit Namen, wie viel bis zur nächsten Stufe fehlt, ein Hinweis zu den Punkten
        text.add("gui.kingdomsatwar.character.stat.health", "Health", "Leben");
        text.add("gui.kingdomsatwar.character.stat.mana", "Mana", "Mana");
        text.add("gui.kingdomsatwar.character.stat.armor", "Armor", "Rüstung");
        text.add("gui.kingdomsatwar.character.stat.damage", "Damage", "Schaden");
        text.add("gui.kingdomsatwar.character.to_next", "%s to go", "noch %s");
        text.add("hud.kingdomsatwar.hero.level", "Level %s", "Stufe %s");
        text.add("hud.kingdomsatwar.hero.points", "%s points free", "%s Punkte frei");
        text.add("hud.kingdomsatwar.hero.to_next", "%s to go", "noch %s");
        text.add("gui.kingdomsatwar.character.points.hint", "Every hero level brings one – %2$s in all at level %1$s",
                "Jede Heldenstufe bringt einen – auf Stufe %1$s zusammen %2$s");
        text.add("gui.kingdomsatwar.character.sources",
                "You gain it for defeated monsters and bosses (a quarter also for those your soldiers and dragons defeat), for ore you "
                        + "mine, for advancements, for every biome you set foot in for the first time, for every castle you conquer and for the "
                        + "quests of the guild heralds. Every level brings a talent point for the talent tree; the path leads up to level 1000 "
                        + "(about 20.9 million hero experience). Minecraft's own experience stays exactly as it is.",
                "Es gibt sie für besiegte Monster und Bosse (ein Viertel auch für die, die deine Soldaten und Drachen besiegen), für Erz, "
                        + "das du abbaust, für Fortschritte, für jedes Biom, das du zum ersten Mal betrittst, für jede eroberte Burg und für die "
                        + "Aufträge der Gildenherolde. Jede Stufe bringt einen Talentpunkt für den Talentbaum; der Weg führt bis Stufe 1000 "
                        + "(rund 20,9 Millionen Heldenerfahrung). Die Erfahrung von Minecraft bleibt genau, wie sie ist.");
        text.add("gui.kingdomsatwar.character.points", "Talent points: %s", "Talentpunkte: %s");
        text.add("gui.kingdomsatwar.character.points.none", "All talent points spent", "Alle Talentpunkte verteilt");
        text.add("gui.kingdomsatwar.character.talent.spend", "Click: spend a point · Shift-click: five", "Klick: einen Punkt verteilen · mit Umschalt: fünf");
        text.add("gui.kingdomsatwar.character.talent.no_points", "No talent point left – every hero level brings one",
                "Kein Talentpunkt frei – jede Heldenstufe bringt einen");
        text.add("gui.kingdomsatwar.character.talent.now", "Now: %s", "Jetzt: %s");
        text.add("gui.kingdomsatwar.character.reset", "Redistribute", "Neu verteilen");
        text.add("gui.kingdomsatwar.character.reset.none", "No points spent yet", "Noch keine Punkte verteilt");
        text.add("gui.kingdomsatwar.character.stats", "Your values", "Deine Werte");
        text.add("gui.kingdomsatwar.character.stats.hint", "Hearts, mana, armour and damage – with crystals, talents and what you wear and hold.",
                "Herzen, Mana, Rüstung und Schaden – mit Kristallen, Talenten und dem, was du trägst und hältst.");
        text.add("gui.kingdomsatwar.character.hearts", "Heart crystals %s/%s", "Herzkristalle %s/%s");
        text.add("gui.kingdomsatwar.character.mana", "Mana crystals %s/%s", "Manakristalle %s/%s");
        text.add("gui.kingdomsatwar.character.biomes", "Biomes found: %s", "Entdeckte Biome: %s");

        // --- der Aufstieg ---
        text.add("hero.kingdomsatwar.level_up.title", "Hero Level %s", "Heldenstufe %s");
        text.add("hero.kingdomsatwar.level_up.point", "+%s talent point for the talent tree – press %s",
                "+%s Talentpunkt für den Talentbaum – drücke %s");
        text.add("hero.kingdomsatwar.level_up.points", "+%s talent points for the talent tree – press %s",
                "+%s Talentpunkte für den Talentbaum – drücke %s");
        text.add("hero.kingdomsatwar.level_up.opened", "Opens in the tree: %s", "Öffnet sich im Baum: %s");
        text.add("hero.kingdomsatwar.level_up.goal", "Next goal: %s – hero level %s", "Nächstes Ziel: %s – Heldenstufe %s");
        text.add("hero.kingdomsatwar.tree_opened", "Now open in the talent tree: %s", "Jetzt offen im Talentbaum: %s");
        text.add("hero.kingdomsatwar.great_tree", "The great talent tree! The hero's path now leads up to level %2$s, and every level brings a "
                + "talent point. With the same hero experience you are now hero level %1$s. Everything the levels used to bring by themselves – "
                + "hero's might, abilities, patting, the light of immortality – is now in the tree, the stronger nodes opening only at higher "
                + "levels. You get all your points back, free of charge: %3$s talent points. Open the character window and the talent tree.",
                "Der große Talentbaum! Der Heldenweg führt jetzt bis Stufe %2$s, und jede Stufe bringt einen Talentpunkt. Mit derselben "
                        + "Heldenerfahrung bist du jetzt Heldenstufe %1$s. Alles, was die Stufen früher von selbst brachten – Heldenkraft, "
                        + "Fähigkeiten, Streicheln, das Licht der Unsterblichkeit –, steckt jetzt im Baum; die stärkeren Knoten öffnen sich erst "
                        + "auf höheren Stufen. Du bekommst alle Punkte kostenlos zurück: %3$s Talentpunkte. Öffne das Charakterfenster und den "
                        + "Talentbaum.");
        text.add("hero.kingdomsatwar.settled", "Your talent points no longer fit hero level %s – you get them all back to spend anew (free of "
                + "charge).", "Deine Talentpunkte passten nicht mehr zu Heldenstufe %s – du bekommst alle zurück und verteilst neu (kostenlos).");
        text.add("hero.kingdomsatwar.reward.immortal", "The light of immortality is yours! Once every %s minutes it saves you from death – "
                + "like a totem, when no totem helps any more.", "Das Licht der Unsterblichkeit ist dein! Einmal alle %s Minuten bewahrt es dich "
                + "vor dem Tod – wie ein Totem, wenn kein Totem mehr hilft.");
        text.add("hero.kingdomsatwar.immortal.title", "The Light of Immortality", "Das Licht der Unsterblichkeit");
        text.add("hero.kingdomsatwar.immortal.subtitle", "You rise again – now the light rests for %s minutes",
                "Du stehst wieder auf – nun ruht das Licht %s Minuten");
        text.add("hero.kingdomsatwar.immortal.kept", "✦ The light of immortality keeps everything you carried – it awaits you when you rise again",
                "✦ Das Licht der Unsterblichkeit bewahrt dein Hab und Gut – es wartet auf dich, wenn du wieder aufstehst");
        text.add("hero.kingdomsatwar.immortal.saved", "✦ The light of immortality saves you – now it rests for %s minutes",
                "✦ Das Licht der Unsterblichkeit bewahrt dich – nun ruht es %s Minuten");
        text.add("hero.kingdomsatwar.reward.pat",
                "You have learned to pat! Sneak and right-click any creature with an empty hand (or press %s) to pat it – hold to keep "
                        + "patting. Your own soldiers and animals get half a heart back.",
                "Du hast das Streicheln gelernt! Schleiche und klicke ein Wesen mit leerer Hand rechts an (oder drücke %s), um es zu "
                        + "streicheln – gedrückt halten streichelt weiter. Deine eigenen Soldaten und Tiere bekommen dabei ein halbes Herz zurück.");
        text.add("subtitles.kingdomsatwar.hero.pat", "Pat", "Streicheln");
        text.add("hero.kingdomsatwar.pat.locked", "Patting is a node in the talent tree (from hero level %s)",
                "Streicheln ist ein Knoten im Talentbaum (ab Heldenstufe %s)");
        text.add("hero.kingdomsatwar.discovered", "New biome discovered: %s", "Neues Biom entdeckt: %s");
        text.add("hud.kingdomsatwar.hero.plus", "+%s", "+%s");
        text.add("hud.kingdomsatwar.hero.goal", "%s more levels: %s", "Noch %s Stufen: %s");
        text.add("hud.kingdomsatwar.hero.goal.one", "Next level: %2$s", "Nächste Stufe: %2$s");
        text.add("commands.kingdomsatwar.hero.status", "%s: hero level %s · %s / %s hero experience · %s talent points free",
                "%s: Heldenstufe %s · %s / %s Heldenerfahrung · %s Talentpunkte frei");
        text.add("commands.kingdomsatwar.army.xp", "%s combat experience for each of your %s soldiers nearby",
                "%s Kampferfahrung für jeden deiner %s Soldaten in der Nähe");

        // --- die alten Talente: Grundknoten, Meisterschaft und Großmeisterschaft ---
        talent(text, "strength", "Strength", "Stärke", "+%s damage", "+%s Schaden",
                "+0.3 damage per point with every blow", "+0,3 Schaden je Punkt bei jedem Schlag");
        talent(text, "vitality", "Vitality", "Lebenskraft", "+%s health", "+%s Leben",
                "+1 health per point – a heart for every two", "+1 Leben je Punkt – ein Herz für je zwei");
        talent(text, "agility", "Agility", "Gewandtheit", "+%s %% speed", "+%s %% Tempo",
                "+1.25 % walking speed per point, +0.5 % in mastery", "+1,25 % Lauftempo je Punkt, in der Meisterschaft +0,5 %");
        talent(text, "toughness", "Toughness", "Zähigkeit", "+%s armour", "+%s Rüstung",
                "+0.4 armour per point, in mastery also +0.25 armour toughness", "+0,4 Rüstung je Punkt, in der Meisterschaft dazu +0,25 Rüstungshärte");
        text.add("hero.kingdomsatwar.talent.toughness.effect_mastery", "+%s armour · +%s toughness", "+%s Rüstung · +%s Härte");
        talent(text, "arcana", "Arcana", "Zauberkunst", "+%s mana", "+%s Mana",
                "+8 mana and 4 % faster mana recovery per point", "+8 Mana und 4 % schnellere Erholung des Manas je Punkt");
        talent(text, "fortune", "Fortune", "Glück", "+%s luck", "+%s Glück",
                "+0.2 luck per point: chests stay fuller, often you reach in a second time, and now and then a lucky find lies on top "
                        + "(gems, diamonds, books, accessories)",
                "+0,2 Glück je Punkt: Truhen bleiben voller, oft greifst du ein zweites Mal hinein, und mitunter liegt ein Glücksfund "
                        + "obendrauf (Edelsteine, Diamanten, Bücher, Zubehör)");
        text.add("loot.kingdomsatwar.luck.second", "✦ Luck: you reach into the chest a second time", "✦ Glück: ein zweiter Griff in die Truhe");
        text.add("loot.kingdomsatwar.luck.find", "✦ Luck: a lucky find!", "✦ Glück: ein Glücksfund!");
        text.add("loot.kingdomsatwar.luck.both", "✦ Luck: a second reach – and a lucky find!", "✦ Glück: ein zweiter Griff – und ein Glücksfund!");
        talent(text, "fishing", "Angling", "Angelkunst", "+%s %% bite", "+%s %% Biss",
                "Fish bite 1.5 % sooner and the catch zone in the fight grows by 1 % per point; in mastery 1 % sooner, 1 % more zone and "
                        + "0.1 luck for fishing per point (rarer fish, less junk, more chests)",
                "Die Fische beißen je Punkt 1,5 % schneller, und die Fangzone im Drill wird 1 % größer; in der Meisterschaft 1 % schneller, "
                        + "1 % mehr Zone und 0,1 Glück beim Angeln je Punkt (seltenere Fische, weniger Kram, öfter eine Truhe)");
        text.add("hero.kingdomsatwar.talent.fishing.effect_mastery", "+%s %% bite · +%s luck", "+%s %% Biss · +%s Glück");
        talent(text, "archery", "Archery", "Bogenschießen", "+%s %% arrow damage", "+%s %% Pfeile",
                "Arrows from bow and crossbow hit 2.5 % harder per point (1.25 % in mastery); in mastery each point also saves 1.5 % "
                        + "of your arrows",
                "Pfeile aus Bogen und Armbrust treffen je Punkt 2,5 % härter (in der Meisterschaft 1,25 %); in der Meisterschaft spart "
                        + "jeder Punkt dazu 1,5 % der Pfeile");
        text.add("hero.kingdomsatwar.talent.archery.effect_mastery", "+%s %% damage · %s %% saved", "+%s %% Schaden · %s %% gespart");
        talent(text, "mining", "Mining", "Bergbau", "+%s %% mining speed", "+%s %% Abbautempo",
                "The pickaxe digs 2 % faster per point (1 % in mastery); in mastery each point gives a 0.75 % chance of a second ore",
                "Die Spitzhacke baut je Punkt 2 % schneller ab (in der Meisterschaft 1 %); in der Meisterschaft bringt jeder Punkt "
                        + "0,75 % Aussicht auf ein zweites Erz");
        text.add("hero.kingdomsatwar.talent.mining.effect_mastery", "+%s %% speed · %s %% second ore", "+%s %% Tempo · %s %% zweites Erz");
        talent(text, "woodcutting", "Woodcutting", "Holzfällen", "+%s %% chopping speed", "+%s %% Fälltempo",
                "The axe fells logs 2.5 % faster per point (1.25 % in mastery); in mastery each point gives a 1 % chance of an extra log",
                "Die Axt fällt Stämme je Punkt 2,5 % schneller (in der Meisterschaft 1,25 %); in der Meisterschaft bringt jeder Punkt "
                        + "1 % Aussicht auf einen Stamm mehr");
        text.add("hero.kingdomsatwar.talent.woodcutting.effect_mastery", "+%s %% speed · %s %% extra log", "+%s %% Tempo · %s %% Stamm mehr");
        talent(text, "farming", "Farming", "Ackerbau", "+%s %% extra harvest", "+%s %% Mehrernte",
                "Ripe crops (also nether wart and cocoa) give one more harvest with a 2.5 % chance per point (1.5 % in mastery); in "
                        + "mastery each point gives a 2.5 % chance to sow again at once",
                "Reife Feldfrüchte (auch Netherwarzen und Kakao) geben je Punkt mit 2,5 % Aussicht eine Ernte mehr (in der "
                        + "Meisterschaft 1,5 %); in der Meisterschaft sät jeder Punkt mit 2,5 % Aussicht gleich wieder aus");
        text.add("hero.kingdomsatwar.talent.farming.effect_mastery", "+%s %% harvest · %s %% replanted", "+%s %% Ernte · %s %% Aussaat");

        // --- die Reiter des Charakterfensters und die Fähigkeiten ---
        text.add("gui.kingdomsatwar.character.tab.abilities", "Abilities", "Fähigkeiten");
        text.add("gui.kingdomsatwar.character.tab.abilities.hint", "Learn them in the talent tree – click one to put it on the ability key",
                "Du lernst sie im Talentbaum – ein Klick legt eine auf die Fähigkeitstaste");
        text.add("gui.kingdomsatwar.character.abilities", "Abilities: %s of %s", "Fähigkeiten: %s von %s");
        text.add("gui.kingdomsatwar.character.abilities.key", "Key %s · hold: wheel", "Taste %s · halten: Rad");
        text.add("gui.kingdomsatwar.character.ability.from", "from level %s", "ab Stufe %s");
        text.add("gui.kingdomsatwar.character.ability.in_tree", "waits in the tree", "wartet im Baum");
        text.add("gui.kingdomsatwar.character.ability.rest", "resting: %s s", "ruht noch %s s");
        text.add("gui.kingdomsatwar.character.ability.ready", "ready", "bereit");
        text.add("gui.kingdomsatwar.character.ability.chosen", "★ chosen", "★ gewählt");
        text.add("gui.kingdomsatwar.character.ability.cooldown", "Rests %s seconds after use", "Ruht nach dem Einsatz %s Sekunden");
        text.add("gui.kingdomsatwar.character.ability.rank", "Points in its node: %s/%s – every further point lets it rest a tenth shorter",
                "Punkte in ihrem Knoten: %s/%s – jeder weitere lässt sie ein Zehntel kürzer ruhen");
        text.add("gui.kingdomsatwar.character.ability.click", "Click: put it on the key (%s)", "Klicken: auf die Taste legen (%s)");
        text.add("gui.kingdomsatwar.character.ability.on_key", "On the key (%s) – tap it to use", "Liegt auf der Taste (%s) – kurz tippen");
        text.add("gui.kingdomsatwar.character.ability.waiting", "Its node is open in the talent tree – click to show it",
                "Ihr Knoten ist im Talentbaum offen – ein Klick zeigt ihn");
        text.add("gui.kingdomsatwar.character.ability.locked", "Its node in the talent tree opens at hero level %s",
                "Ihr Knoten im Talentbaum öffnet sich ab Heldenstufe %s");
        text.add("key.kingdomsatwar.ability", "Hero ability (hold: wheel)", "Heldenfähigkeit (halten: Rad)");
        ability(text, "sprint", "Storm Run", "Sturmlauf", "Six seconds of great speed and higher jumps.",
                "Sechs Sekunden lang viel schneller und höhere Sprünge.");
        ability(text, "war_cry", "War Cry", "Kampfschrei",
                "Monsters within 8 blocks are weakened and slowed for 6 seconds; your soldiers and tamed creatures grow stronger.",
                "Monster bis acht Blöcke sind sechs Sekunden geschwächt und langsam; deine Soldaten und gezähmten Tiere werden stärker.");
        ability(text, "iron_skin", "Iron Skin", "Eiserne Haut", "For six seconds you take much less damage (Resistance II).",
                "Sechs Sekunden lang viel weniger Schaden (Resistenz II).");
        ability(text, "second_wind", "Second Wind", "Zweiter Atem", "Heals three tenths of your health at once and removes every harmful effect.",
                "Heilt sofort drei Zehntel deiner Lebenspunkte und nimmt alle schädlichen Wirkungen.");
        ability(text, "whirlwind", "Whirlwind", "Wirbelschlag",
                "A spinning strike: every foe within 4 blocks takes one and a half times your weapon damage and is thrown back.",
                "Ein Rundumschlag: Jeder Feind bis vier Blöcke nimmt anderthalbfachen Waffenschaden und fliegt zurück.");
        ability(text, "eagle_eye", "Eagle Eye", "Adlerblick", "Foes within 48 blocks glow through walls for 12 seconds.",
                "Feinde bis 48 Blöcke leuchten zwölf Sekunden lang durch Wände.");
        ability(text, "skyfall", "Skyfall", "Himmelssturz",
                "A leap high and far ahead – where you land, a shockwave strikes all foes around you; no fall damage.",
                "Ein Satz hoch und weit nach vorn – wo du landest, trifft eine Schockwelle alle Feinde ringsum; kein Fallschaden.");
        ability(text, "last_stand", "Last Stand", "Letztes Gefecht",
                "For eight seconds you cannot fall below half a heart – then you are exhausted for a while.",
                "Acht Sekunden lang sinkst du nicht unter ein halbes Herz – danach bist du eine Weile erschöpft.");
        // kurz für die Mitte des Fähigkeitenrads
        text.add("hero.kingdomsatwar.ability.sprint.short", "Six seconds of speed and higher jumps", "Sechs Sekunden schneller, höhere Sprünge");
        text.add("hero.kingdomsatwar.ability.war_cry.short", "Monsters around weakened and slowed, allies stronger",
                "Monster ringsum schwach und langsam, Verbündete stärker");
        text.add("hero.kingdomsatwar.ability.iron_skin.short", "Six seconds of much less damage", "Sechs Sekunden viel weniger Schaden");
        text.add("hero.kingdomsatwar.ability.second_wind.short", "Heals three tenths and clears harmful effects",
                "Heilt drei Zehntel und nimmt schädliche Wirkungen");
        text.add("hero.kingdomsatwar.ability.whirlwind.short", "Spinning strike for one and a half times the damage",
                "Rundumschlag mit anderthalbfachem Schaden");
        text.add("hero.kingdomsatwar.ability.eagle_eye.short", "Foes glow through walls for twelve seconds",
                "Feinde leuchten zwölf Sekunden durch Wände");
        text.add("hero.kingdomsatwar.ability.skyfall.short", "Leap ahead – a shockwave where you land", "Satz nach vorn – Schockwelle bei der Landung");
        text.add("hero.kingdomsatwar.ability.last_stand.short", "Eight seconds unbeatable, then exhausted", "Acht Sekunden unbesiegbar, danach erschöpft");
        text.add("hero.kingdomsatwar.ability.locked", "%s: a node in the talent tree (from hero level %s)", "%s: ein Knoten im Talentbaum (ab Heldenstufe %s)");
        text.add("hero.kingdomsatwar.ability.resting", "%s is resting – %s s", "%s ruht noch %s s");
        text.add("hero.kingdomsatwar.ability.none", "Learn an ability in the talent tree – the first opens at hero level %s",
                "Lerne eine Fähigkeit im Talentbaum – die erste öffnet sich ab Heldenstufe %s");
        text.add("hero.kingdomsatwar.ability.last_stand.over", "The last stand is over – you are exhausted",
                "Das Letzte Gefecht ist vorbei – du bist erschöpft");
        text.add("hero.kingdomsatwar.ability_up", "New ability: %s – use it with %s", "Neue Fähigkeit: %s – einsetzen mit %s");

        // --- seit 1.12: die nächsten Ziele (seit 3.8.0 die Stufen, ab denen sich Knoten im Baum öffnen) ---
        text.add("gui.kingdomsatwar.character.goal", "Next goal", "Nächstes Ziel");
        text.add("gui.kingdomsatwar.character.goal.done", "Every node is open", "Jeder Knoten ist offen");
        text.add("gui.kingdomsatwar.character.goal.one", "next level", "nächste Stufe");
        text.add("gui.kingdomsatwar.character.goal.levels", "%s to go", "noch %s");
        text.add("gui.kingdomsatwar.character.goal.at", "%s – hero level %s", "%s – Heldenstufe %s");
        text.add("gui.kingdomsatwar.character.goal.experience", "%s hero experience to go", "Noch %s Heldenerfahrung");
        text.add("gui.kingdomsatwar.character.goal.later", "After that:", "Danach:");
        text.add("hero.kingdomsatwar.goal.talent", "%s new talent", "%s neues Talent");
        text.add("hero.kingdomsatwar.goal.talents", "%s new talents", "%s neue Talente");
        text.add("hero.kingdomsatwar.goal.reward.hidden", "%s new nodes open in the talent tree – which ones shows once you get close",
                "Im Talentbaum öffnen sich %s neue Knoten – welche, zeigt sich, wenn du nah genug bist");
        text.add("hero.kingdomsatwar.goal.reward.opens", "Opens in the talent tree: %s", "Öffnet sich im Talentbaum: %s");
        text.add("gui.kingdomsatwar.ability_wheel", "Ability wheel", "Fähigkeitenrad");
        text.add("gui.kingdomsatwar.ability_wheel.hint_hold", "Release over an ability to put it on the key",
                "Über einer Fähigkeit loslassen: Sie liegt dann auf der Taste");
        text.add("gui.kingdomsatwar.ability_wheel.hint_click", "Click an ability – right-click or Esc closes",
                "Eine Fähigkeit anklicken – Rechtsklick oder Esc schließt");
        text.add("gui.kingdomsatwar.ability_wheel.cooldown", "Cooldown %s s", "Abklingzeit %s s");
        text.add("gui.kingdomsatwar.ability_wheel.locked", "talent from level %s", "Talent ab Stufe %s");
        text.add("gui.kingdomsatwar.ability_wheel.resting", "resting: %s s", "ruht noch %s s");
        text.add("gui.kingdomsatwar.ability_wheel.ready", "Ready", "Bereit");

        // --- seit 3.6.2: der Talentbaum (seit 3.8.0 der große, bis Stufe 1000) ---
        text.add("gui.kingdomsatwar.tree.title", "Talent Tree", "Talentbaum");
        text.add("gui.kingdomsatwar.tree.subtitle", "You start in the middle – up combat, right mystic, down craft, left nature",
                "Du beginnst in der Mitte – oben Kampf, rechts Mystik, unten Handwerk, links Natur");
        text.add("gui.kingdomsatwar.tree.level_spent", "Hero level %s · %s of %s spent", "Heldenstufe %s · %s von %s verteilt");
        text.add("gui.kingdomsatwar.tree.capacity", "The tree holds %s points – more than the whole path gives: you have to choose",
                "Der Baum fasst %s Punkte – mehr, als der ganze Weg hergibt: Du musst wählen");
        text.add("hero.kingdomsatwar.arm.combat", "Combat", "Kampf");
        text.add("hero.kingdomsatwar.arm.combat.desc", "Upwards: warrior, guardian and ranger", "Nach oben: Krieger, Wächter und Waldläufer");
        text.add("hero.kingdomsatwar.arm.mystic", "Mystic", "Mystik");
        text.add("hero.kingdomsatwar.arm.mystic.desc", "To the right: mystic and fortune seeker", "Nach rechts: Mystiker und Glücksritter");
        text.add("hero.kingdomsatwar.arm.craft", "Craft", "Handwerk");
        text.add("hero.kingdomsatwar.arm.craft.desc", "Downwards: smith and woodcutter", "Nach unten: Schmied und Holzfäller");
        text.add("hero.kingdomsatwar.arm.nature", "Nature", "Natur");
        text.add("hero.kingdomsatwar.arm.nature.desc", "To the left: farmer and angler", "Nach links: Bauer und Angler");
        text.add("gui.kingdomsatwar.tree.back", "Character", "Zum Charakter");
        text.add("gui.kingdomsatwar.tree.hint", "Click: one point · Shift: five · Drag: move · Mouse wheel: zoom · What lies beyond shows "
                + "itself once the node before it is explored", "Klick: ein Punkt · Umschalt: fünf · Ziehen: verschieben · Mausrad: zoomen · Was "
                + "dahinter liegt, zeigt sich, wenn der Knoten davor erforscht ist");
        text.add("gui.kingdomsatwar.tree.whole", "Whole tree", "Ganzer Baum");
        text.add("gui.kingdomsatwar.tree.reset", "Take back every point of the tree – costs %s", "Alle Punkte des Baums zurücknehmen – kostet %s");
        text.add("gui.kingdomsatwar.tree.root", "Here you start. Four ways lead outwards – the further out, the deeper and the stronger; a node "
                + "shows itself only once the one before it has enough points, and the strongest open only at higher hero levels.", "Hier "
                + "beginnst du. Vier Wege führen nach außen – je weiter, desto tiefer und stärker; ein Knoten zeigt sich erst, wenn der vor ihm "
                + "genug Punkte hat, und die stärksten öffnen sich erst auf höheren Heldenstufen.");
        text.add("gui.kingdomsatwar.tree.arm_points", "%s points on this way", "%s Punkte auf diesem Weg");
        text.add("gui.kingdomsatwar.tree.mastery", "Mastery", "Meisterschaft");
        text.add("gui.kingdomsatwar.tree.grand", "Grand mastery", "Großmeisterschaft");
        text.add("gui.kingdomsatwar.tree.ability", "Ability", "Fähigkeit");
        text.add("gui.kingdomsatwar.tree.ability_effect", "rests %s s after use", "ruht %s s nach dem Einsatz");
        text.add("gui.kingdomsatwar.tree.next", "Next point: %s", "Nächster Punkt: %s");
        text.add("gui.kingdomsatwar.tree.locked", "Opens with %s points in %s (%s/%s)", "Öffnet sich mit %s Punkten in %s (%s/%s)");
        text.add("gui.kingdomsatwar.tree.sealed", "Sealed – opens at hero level %s (you are level %s)",
                "Versiegelt – öffnet sich ab Heldenstufe %s (du bist auf Stufe %s)");
        text.add("gui.kingdomsatwar.tree.from_level", "Lv %s", "ab %s");
        text.add("gui.kingdomsatwar.tree.full", "Full – this node holds no more points", "Voll – mehr Punkte fasst dieser Knoten nicht");
        text.add("gui.kingdomsatwar.tree.branch_points", "%s points in this branch", "%s Punkte in diesem Ast");
        text.add("gui.kingdomsatwar.character.tree.hint", "Spend points, start over and see what opens next",
                "Punkte verteilen, neu verteilen und sehen, was sich als Nächstes öffnet");
        // --- seit 3.7.2: nur noch der Talentbaum, und was dahinter liegt, ist verborgen ---
        text.add("gui.kingdomsatwar.character.tab.tree", "Talent tree", "Talentbaum");
        text.add("gui.kingdomsatwar.character.tab.tree.hint", "Your points go into the talent tree – here you see how far you have come on each way",
                "Deine Punkte steckst du in den Talentbaum – hier siehst du, wie weit du auf jedem Weg gekommen bist");
        text.add("gui.kingdomsatwar.character.tree.open", "Open the talent tree", "Talentbaum öffnen");
        text.add("gui.kingdomsatwar.character.tree.spent_talent", "Talent points: %s of %s spent", "Talentpunkte: %s von %s verteilt");
        text.add("gui.kingdomsatwar.character.tree.arm", "%s points · %s nodes explored", "%s Punkte · %s Knoten erforscht");
        text.add("gui.kingdomsatwar.character.tree.arm_ready", "points free", "Punkte frei");
        text.add("gui.kingdomsatwar.character.tree.arm_click", "Click: show this way in the talent tree", "Klick: diesen Weg im Talentbaum zeigen");
        text.add("gui.kingdomsatwar.character.tree.only", "Points are spent only in the talent tree. What lies further out shows itself once you "
                + "have explored the node before it – the strongest nodes open only at higher hero levels.", "Punkte verteilst du nur im "
                + "Talentbaum. Was weiter draußen liegt, zeigt sich erst, wenn du den Knoten davor erforscht hast – die stärksten öffnen sich "
                + "erst auf höheren Heldenstufen.");
        text.add("gui.kingdomsatwar.tree.opens_hidden", "At %1$s points something hidden appears beyond it (%2$s/%1$s)",
                "Ab %1$s Punkten zeigt sich dahinter etwas Verborgenes (%2$s/%1$s)");
        branch(text, "warrior", "Warrior", "Krieger", "Strength, war cry and crushing blows, the hero's hand – and far out the dragonslayer and "
                + "the berserker", "Stärke, Kampfschrei und Wuchtschläge, die Heldenhand – und weit draußen Drachentöter und Berserker");
        branch(text, "guardian", "Guardian", "Wächter", "Vitality, toughness, iron skin, the hero's heart – and far out the light of immortality",
                "Lebenskraft, Zähigkeit, eiserne Haut, das Heldenherz – und weit draußen das Licht der Unsterblichkeit");
        branch(text, "ranger", "Ranger", "Waldläufer", "Agility, archery, light feet and the storm run – and far out the eagle eye and the skyfall",
                "Gewandtheit, Bogenschießen, leichte Füße und der Sturmlauf – und weit draußen Adlerblick und Himmelssturz");
        branch(text, "mystic", "Mystic", "Mystiker", "Arcana, mana flow, rune lore, the mana spring and the hero's spirit – and far out the "
                + "mana shield", "Zauberkunst, Manafluss, Runenkunde, der Manaquell und der Heldengeist – und weit draußen der Manaschild");
        branch(text, "fortune", "Fortune Seeker", "Glücksritter", "Luck, blessings in dungeons and at the fortune teller, haggling, treasure and "
                + "an eager mind", "Glück, Segen in Dungeons und bei der Wahrsagerin, Feilschen, Schätze und ein lernbegieriger Kopf");
        branch(text, "angler", "Angler", "Angler", "Angling, a seafarer's breath, treasure from the water, swimming and diving",
                "Angelkunst, der Atem des Seefahrers, Schätze aus dem Wasser, Schwimmen und Tauchen");
        branch(text, "miner", "Smith", "Schmied", "Mining, smithing, tool skill and the master smith's hand – from ore to masterwork",
                "Bergbau, Schmiedekunst, Werkzeuggeschick und die Hand des Meisterschmieds – vom Erz zum Meisterstück");
        branch(text, "woodcutter", "Woodcutter", "Holzfäller", "Woodcutting, the forester's eye, the carpenter and a long reach",
                "Holzfällen, das Auge des Försters, der Zimmermann und ein weiter Griff");
        branch(text, "farmer", "Farmer", "Bauer", "Farming, cooking, herding and patting", "Ackerbau, Kochkunst, Viehzucht und Streicheln");
        // die Grundknoten heißen wie ihre Talente (ihr Hinweis steht beim Talent)
        text.add("hero.kingdomsatwar.skill.strength", "Strength", "Stärke");
        text.add("hero.kingdomsatwar.skill.vitality", "Vitality", "Lebenskraft");
        text.add("hero.kingdomsatwar.skill.agility", "Agility", "Gewandtheit");
        text.add("hero.kingdomsatwar.skill.toughness", "Toughness", "Zähigkeit");
        text.add("hero.kingdomsatwar.skill.arcana", "Arcana", "Zauberkunst");
        text.add("hero.kingdomsatwar.skill.fortune", "Fortune", "Glück");
        text.add("hero.kingdomsatwar.skill.fishing", "Angling", "Angelkunst");
        text.add("hero.kingdomsatwar.skill.archery", "Archery", "Bogenschießen");
        text.add("hero.kingdomsatwar.skill.mining", "Mining", "Bergbau");
        text.add("hero.kingdomsatwar.skill.woodcutting", "Woodcutting", "Holzfällen");
        text.add("hero.kingdomsatwar.skill.farming", "Farming", "Ackerbau");
        skill(text, "strength_mastery", "Mastery of Strength", "Meisterschaft der Stärke",
                "The second twenty points: +0.3 damage per point, as before", "Die zweiten zwanzig Punkte: +0,3 Schaden je Punkt wie bisher");
        skill(text, "vitality_mastery", "Mastery of Vitality", "Meisterschaft der Lebenskraft",
                "The second twenty points: +1 health per point", "Die zweiten zwanzig Punkte: +1 Leben je Punkt");
        skill(text, "agility_mastery", "Mastery of Agility", "Meisterschaft der Gewandtheit",
                "The second twenty points: +0.5 % walking speed per point", "Die zweiten zwanzig Punkte: +0,5 % Lauftempo je Punkt");
        skill(text, "toughness_mastery", "Mastery of Toughness", "Meisterschaft der Zähigkeit",
                "The second twenty points: +0.4 armour and +0.25 armour toughness per point",
                "Die zweiten zwanzig Punkte: +0,4 Rüstung und +0,25 Rüstungshärte je Punkt");
        skill(text, "arcana_mastery", "Mastery of Arcana", "Meisterschaft der Zauberkunst",
                "The second twenty points: +8 mana and 4 % faster recovery per point",
                "Die zweiten zwanzig Punkte: +8 Mana und 4 % schnellere Erholung je Punkt");
        skill(text, "fortune_mastery", "Mastery of Fortune", "Meisterschaft des Glücks",
                "The second twenty points: +0.2 luck per point", "Die zweiten zwanzig Punkte: +0,2 Glück je Punkt");
        skill(text, "fishing_mastery", "Mastery of Angling", "Meisterschaft der Angelkunst",
                "Per point fish bite 1 % sooner, the catch zone grows by 1 % and you get 0.1 luck for fishing",
                "Je Punkt beißen die Fische 1 % schneller, die Fangzone wächst um 1 %, und beim Angeln gibt es 0,1 Glück");
        skill(text, "archery_mastery", "Mastery of Archery", "Meisterschaft des Bogenschießens",
                "Per point arrows hit 1.25 % harder and 1.5 % of your arrows are saved",
                "Je Punkt treffen Pfeile 1,25 % härter, und 1,5 % der Pfeile bleiben dir");
        skill(text, "mining_mastery", "Mastery of Mining", "Meisterschaft des Bergbaus",
                "Per point 1 % faster and a 0.75 % chance of a second ore", "Je Punkt 1 % schneller und 0,75 % Aussicht auf ein zweites Erz");
        skill(text, "woodcutting_mastery", "Mastery of Woodcutting", "Meisterschaft des Holzfällens",
                "Per point 1.25 % faster and a 1 % chance of an extra log", "Je Punkt 1,25 % schneller und 1 % Aussicht auf einen Stamm mehr");
        skill(text, "farming_mastery", "Mastery of Farming", "Meisterschaft des Ackerbaus",
                "Per point 1.5 % more harvest and a 2.5 % chance to sow again at once",
                "Je Punkt 1,5 % Mehrernte und 2,5 % Aussicht, gleich wieder auszusäen");
        // die Großmeisterschaften (seit 3.8.0): vierzig Punkte, jeder halb so stark wie einer der Meisterschaft
        skill(text, "strength_grand", "Grand Mastery of Strength", "Großmeisterschaft der Stärke",
                "Forty more points: +0.15 damage per point", "Vierzig Punkte mehr: je Punkt +0,15 Schaden");
        skill(text, "vitality_grand", "Grand Mastery of Vitality", "Großmeisterschaft der Lebenskraft",
                "Forty more points: +0.5 health per point", "Vierzig Punkte mehr: je Punkt +0,5 Leben");
        skill(text, "agility_grand", "Grand Mastery of Agility", "Großmeisterschaft der Gewandtheit",
                "Forty more points: +0.25 % walking speed per point", "Vierzig Punkte mehr: je Punkt +0,25 % Lauftempo");
        skill(text, "toughness_grand", "Grand Mastery of Toughness", "Großmeisterschaft der Zähigkeit",
                "Forty more points: +0.2 armour and +0.125 armour toughness per point",
                "Vierzig Punkte mehr: je Punkt +0,2 Rüstung und +0,125 Rüstungshärte");
        skill(text, "arcana_grand", "Grand Mastery of Arcana", "Großmeisterschaft der Zauberkunst",
                "Forty more points: +4 mana and 2 % faster recovery per point", "Vierzig Punkte mehr: je Punkt +4 Mana und 2 % schnellere Erholung");
        skill(text, "fortune_grand", "Grand Mastery of Fortune", "Großmeisterschaft des Glücks",
                "Forty more points: +0.1 luck per point", "Vierzig Punkte mehr: je Punkt +0,1 Glück");
        skill(text, "fishing_grand", "Grand Mastery of Angling", "Großmeisterschaft der Angelkunst",
                "Forty more points: per point fish bite 0.5 % sooner (at most 60 %), the catch zone grows by 0.5 % and 0.05 luck for fishing",
                "Vierzig Punkte mehr: je Punkt beißen die Fische 0,5 % schneller (höchstens 60 %), die Fangzone wächst um 0,5 %, und beim "
                        + "Angeln gibt es 0,05 Glück");
        skill(text, "archery_grand", "Grand Mastery of Archery", "Großmeisterschaft des Bogenschießens",
                "Forty more points: per point arrows hit 0.625 % harder and 0.75 % of your arrows are saved",
                "Vierzig Punkte mehr: je Punkt treffen Pfeile 0,625 % härter, und 0,75 % der Pfeile bleiben dir");
        skill(text, "mining_grand", "Grand Mastery of Mining", "Großmeisterschaft des Bergbaus",
                "Forty more points: per point 0.5 % faster and a 0.375 % chance of a second ore",
                "Vierzig Punkte mehr: je Punkt 0,5 % schneller und 0,375 % Aussicht auf ein zweites Erz");
        skill(text, "woodcutting_grand", "Grand Mastery of Woodcutting", "Großmeisterschaft des Holzfällens",
                "Forty more points: per point 0.625 % faster and a 0.5 % chance of an extra log",
                "Vierzig Punkte mehr: je Punkt 0,625 % schneller und 0,5 % Aussicht auf einen Stamm mehr");
        skill(text, "farming_grand", "Grand Mastery of Farming", "Großmeisterschaft des Ackerbaus",
                "Forty more points: per point 0.75 % more harvest and a 1.25 % chance to sow again at once (at most always)",
                "Vierzig Punkte mehr: je Punkt 0,75 % Mehrernte und 1,25 % Aussicht, gleich wieder auszusäen (höchstens immer)");
        skill(text, "critical", "Crushing Blow", "Wuchtschlag", "Per point a 1.5 % chance that a blow hits one and a half times as hard",
                "Je Punkt 1,5 % Aussicht, dass ein Hieb anderthalbfach trifft");
        effect(text, "critical", "%s %% crushing blows", "%s %% Wuchtschlag");
        skill(text, "bloodlust", "Bloodlust", "Blutrausch", "Slay a monster and heal half a heart per point",
                "Wer ein Monster erschlägt, heilt je Punkt ein halbes Herz");
        effect(text, "bloodlust", "+%s hearts per kill", "+%s Herzen je Sieg");
        skill(text, "steadfast", "Steadfast", "Standhaft", "4 % knockback resistance per point", "Je Punkt 4 % Rückstoßfestigkeit");
        effect(text, "steadfast", "%s %% knockback resistance", "%s %% Rückstoßfestigkeit");
        skill(text, "featherfall", "Light Foot", "Leichtfuß", "5 % less fall damage per point", "Je Punkt 5 % weniger Fallschaden");
        effect(text, "featherfall", "-%s %% fall damage", "-%s %% Fallschaden");
        skill(text, "mana_flow", "Mana Flow", "Manafluss", "Spells cost 2 % less mana per point", "Zauber kosten je Punkt 2 % weniger Mana");
        effect(text, "mana_flow", "-%s %% mana per spell", "-%s %% Mana je Zauber");
        skill(text, "rune_lore", "Rune Lore", "Runenkunde", "Setting a rune at the rune forge costs one level less per point (at least two)",
                "Eine Rune an der Runenschmiede zu setzen kostet je Punkt eine Stufe weniger (mindestens zwei)");
        effect(text, "rune_lore", "runes -%s levels", "Runen -%s Stufen");
        skill(text, "blessed", "Blessed Luck", "Segensglück", "Dungeons you open have a 2 % better chance of a blessing per point; at the "
                + "fortune teller each point gives a 4 % chance to put a drawn curse back and draw again",
                "Dungeons, die du öffnest, haben je Punkt 2 % öfter einen Segen; bei der Wahrsagerin legst du je Punkt mit 4 % Aussicht einen "
                        + "gezogenen Fluch zurück und ziehst neu");
        effect(text, "blessed", "+%s %% blessing · %s %% redraw", "+%s %% Segen · %s %% neu ziehen");
        skill(text, "haggler", "Haggling", "Feilschen", "Traders give you 1.5 % off per point", "Händler geben dir je Punkt 1,5 % Rabatt");
        effect(text, "haggler", "-%s %% prices", "-%s %% Preise");
        skill(text, "smithing", "Smithing", "Schmiedekunst", "At the smithing anvil the zones are 3 % wider per point",
                "Am Schmiedeamboss sind die Zonen je Punkt 3 % breiter");
        effect(text, "smithing", "+%s %% wider zones", "+%s %% breitere Zonen");
        skill(text, "master_smith", "Master Smith", "Meisterschmied", "Per point a 2 % chance that a forged piece turns out one quality better",
                "Je Punkt 2 % Aussicht, dass ein geschmiedetes Stück eine Güte besser gerät");
        effect(text, "master_smith", "%s %% one quality better", "%s %% eine Güte besser");
        skill(text, "cooking", "Cooking", "Kochkunst", "Food keeps you full 5 % longer per point (saturation)",
                "Essen sättigt je Punkt 5 % länger");
        effect(text, "cooking", "+%s %% saturation", "+%s %% Sättigung");
        skill(text, "seafarer", "Seafarer", "Seefahrer", "Longer breath under water per point – like Respiration",
                "Je Punkt länger Atem unter Wasser – wie Atmung");
        effect(text, "seafarer", "Respiration %s", "Atmung %s");
        skill(text, "forester", "Forester", "Förster", "Per point a 3 % chance of a sapling of that tree when a log falls",
                "Je Punkt 3 % Aussicht auf einen Setzling des Baums, wenn ein Stamm fällt");
        effect(text, "forester", "%s %% sapling", "%s %% Setzling");
        skill(text, "executioner", "Executioner", "Vollstrecker", "Per point 4 % more weapon damage against foes below a third of their health",
                "Je Punkt 4 % mehr Schaden mit der Waffe gegen Gegner unter einem Drittel ihrer Lebenspunkte");
        effect(text, "executioner", "+%s %% against the wounded", "+%s %% gegen Angeschlagene");
        skill(text, "wellspring", "Mana Spring", "Manaquell", "Per point a 3 % chance that a spell costs no mana at all",
                "Je Punkt 3 % Aussicht, dass ein Zauber gar kein Mana kostet");
        effect(text, "wellspring", "%s %% free spells", "%s %% freie Zauber");
        skill(text, "treasure_hunter", "Treasure Hunter", "Schatzsucher", "Per point a 3 % chance that a slain monster drops a coin",
                "Je Punkt 3 % Aussicht, dass ein erschlagenes Monster eine Münze fallen lässt");
        effect(text, "treasure_hunter", "%s %% coin", "%s %% Münze");
        skill(text, "treasure_angler", "Treasure Angler", "Schatzangler", "Per point 0.15 more luck when fishing – rarer fish, more chests",
                "Je Punkt 0,15 Glück mehr beim Angeln – seltenere Fische, öfter eine Truhe");
        effect(text, "treasure_angler", "+%s fishing luck", "+%s Angelglück");
        skill(text, "carpenter", "Carpenter", "Zimmermann", "Planks and sticks turn out 5 % more plentiful per point",
                "Bretter und Stöcke geraten je Punkt 5 % reichlicher");
        effect(text, "carpenter", "+%s %% planks and sticks", "+%s %% Bretter und Stöcke");
        skill(text, "herder", "Herder", "Hirte", "Per point a 4 % chance of twins when you breed animals",
                "Je Punkt 4 % Aussicht auf Zwillinge, wenn du Tiere züchtest");
        effect(text, "herder", "%s %% twins", "%s %% Zwillinge");

        // --- seit 3.8.0: die neuen Knoten des großen Talentbaums ---
        skill(text, "frenzy", "Frenzy", "Kampfrausch", "Per point your blows come 2 % faster", "Je Punkt kommen deine Hiebe 2 % schneller");
        effect(text, "frenzy", "+%s %% attack speed", "+%s %% Angriffstempo");
        skill(text, "sweep", "Sword Wind", "Schwertwind", "The sweep of your sword hits the foes beside your target with 6 % more of the damage "
                + "per point", "Der Schwung deines Schwerts trifft die Gegner neben dem Ziel je Punkt mit 6 % des Schadens mehr");
        effect(text, "sweep", "+%s %% sweeping damage", "+%s %% Schwungschaden");
        skill(text, "hero_might", "Hero's Hand", "Heldenhand", "The hero's might of damage: +0.2 damage per point (forty points: +8)",
                "Die Heldenkraft des Schadens: je Punkt +0,2 Schaden (vierzig Punkte: +8)");
        effect(text, "hero_might", "+%s damage", "+%s Schaden");
        skill(text, "reach", "Long Arm", "Langer Arm", "Per point your blows reach 0.1 blocks further", "Je Punkt reichen deine Hiebe 0,1 Blöcke weiter");
        effect(text, "reach", "+%s blocks reach", "+%s Blöcke Reichweite");
        skill(text, "dragonslayer", "Dragonslayer", "Drachentöter", "Per point 1.5 % more damage against bosses and dragons",
                "Je Punkt 1,5 % mehr Schaden gegen Bosse und Drachen");
        effect(text, "dragonslayer", "+%s %% against bosses and dragons", "+%s %% gegen Bosse und Drachen");
        skill(text, "berserker", "Berserker", "Berserker", "Below half your health: per point 1.5 % more damage",
                "Unter der Hälfte deiner Lebenspunkte: je Punkt 1,5 % mehr Schaden");
        effect(text, "berserker", "+%s %% in rage", "+%s %% in Rage");
        skill(text, "fireproof", "Fireproof", "Feuerfest", "Per point you burn 8 % shorter", "Je Punkt brennst du 8 % kürzer");
        effect(text, "fireproof", "-%s %% burning", "-%s %% Brenndauer");
        skill(text, "bulwark", "Bulwark", "Felsenfest", "Per point 5 % less knockback from explosions", "Je Punkt 5 % weniger Rückstoß durch Explosionen");
        effect(text, "bulwark", "-%s %% blast knockback", "-%s %% Rückstoß durch Explosionen");
        skill(text, "hero_heart", "Hero's Heart", "Heldenherz", "The hero's might of life: +1 health per point (forty points: twenty hearts)",
                "Die Heldenkraft des Lebens: je Punkt +1 Leben (vierzig Punkte: zwanzig Herzen)");
        effect(text, "hero_heart", "+%s hearts", "+%s Herzen");
        skill(text, "hero_hide", "Hero's Hide", "Heldenhaut", "The hero's might of toughness: +0.25 armour toughness per point",
                "Die Heldenkraft der Härte: je Punkt +0,25 Rüstungshärte");
        effect(text, "hero_hide", "+%s toughness", "+%s Härte");
        skill(text, "immortal", "Light of Immortality", "Licht der Unsterblichkeit", "Once every 20 minutes the light saves you from death – like a "
                + "totem, when no totem helps any more – and if you fall in a battle dimension, you keep what you carry. Every further point: "
                + "two minutes sooner ready again.", "Einmal alle 20 Minuten bewahrt dich das Licht vor dem Tod – wie ein Totem, wenn kein Totem "
                + "mehr hilft –, und wer in einer Kampfdimension fällt, behält, was er bei sich trägt. Jeder weitere Punkt: zwei Minuten früher "
                + "wieder bereit.");
        effect(text, "immortal", "once every %s minutes", "einmal alle %s Minuten");
        skill(text, "leap", "Leap", "Sprungkraft", "Per point you jump a little higher", "Je Punkt springst du ein wenig höher");
        effect(text, "leap", "+%s %% jump power", "+%s %% Sprungkraft");
        skill(text, "stalker", "Stalker", "Schleicher", "Per point you move faster while sneaking", "Je Punkt bist du geduckt schneller");
        effect(text, "stalker", "+%s %% sneaking speed", "+%s %% Schleichtempo");
        skill(text, "sure_foot", "Sure Foot", "Trittsicher", "Per point you step 0.1 blocks higher without jumping – with five points whole blocks",
                "Je Punkt steigst du 0,1 Blöcke höher, ohne zu springen – mit fünf Punkten ganze Blöcke");
        effect(text, "sure_foot", "+%s blocks step height", "+%s Blöcke Schritthöhe");
        skill(text, "clarity", "Clear Mind", "Klarer Geist", "Per point your mana recovers 4 % faster", "Je Punkt erholt sich dein Mana 4 % schneller");
        effect(text, "clarity", "+%s %% mana recovery", "+%s %% Erholung des Manas");
        skill(text, "hero_spirit", "Hero's Spirit", "Heldengeist", "The hero's might of mana: +10 mana and 2.5 % faster recovery per point",
                "Die Heldenkraft des Manas: je Punkt +10 Mana und 2,5 % schnellere Erholung");
        effect(text, "hero_spirit", "+%s mana · +%s %% recovery", "+%s Mana · +%s %% Erholung");
        skill(text, "mana_shield", "Mana Shield", "Manaschild", "Per point mana pays 2 % of every hit instead of your health – four mana for "
                + "each health point, as long as it lasts", "Je Punkt zahlt das Mana 2 % jedes Treffers statt deines Lebens – vier Mana je "
                + "Lebenspunkt, solange es reicht");
        effect(text, "mana_shield", "%s %% of every hit", "%s %% jedes Treffers");
        skill(text, "learner", "Eager Learner", "Lernbegierig", "Per point 1 % more hero experience", "Je Punkt 1 % mehr Heldenerfahrung");
        effect(text, "learner", "+%s %% hero experience", "+%s %% Heldenerfahrung");
        skill(text, "toolcraft", "Tool Skill", "Werkzeuggeschick", "Per point your tools dig as much faster as a level of Efficiency at its start",
                "Je Punkt bauen deine Werkzeuge so viel schneller ab wie eine Stufe Effizienz am Anfang");
        effect(text, "toolcraft", "+%s efficiency", "+%s Effizienz");
        skill(text, "stonebreaker", "Stonebreaker", "Steinbrecher", "Per point you break everything 3 % faster – with every tool",
                "Je Punkt baust du alles 3 % schneller ab – mit jedem Werkzeug");
        effect(text, "stonebreaker", "+%s %% breaking speed", "+%s %% Abbautempo");
        skill(text, "builder", "Long Reach", "Weitgriff", "Per point you build and break 0.15 blocks further",
                "Je Punkt reichst du beim Bauen und Abbauen 0,15 Blöcke weiter");
        effect(text, "builder", "+%s blocks reach", "+%s Blöcke Reichweite");
        skill(text, "pat", "Patting", "Streicheln", "Pat animals, soldiers and dragons: sneak and right-click with an empty hand (or the pat key) – "
                + "your own get half a heart back", "Tiere, Soldaten und Drachen streicheln: Schleichen und mit leerer Hand rechts klicken (oder "
                + "die Taste fürs Streicheln) – deine eigenen bekommen ein halbes Herz zurück");
        effect(text, "pat", "pat any creature", "jedes Wesen streicheln");
        skill(text, "swimmer", "Swimmer", "Schwimmer", "Per point you swim 5 % faster", "Je Punkt schwimmst du 5 % schneller");
        effect(text, "swimmer", "+%s %% swimming speed", "+%s %% Schwimmtempo");
        skill(text, "diver", "Diver", "Taucher", "Under water you dig faster per point – with ten points as fast as on land",
                "Unter Wasser baust du je Punkt schneller ab – mit zehn Punkten wie an Land");
        effect(text, "diver", "%s %% of your speed on land", "%s %% des Tempos an Land");
    }

    private static void branch(Text text, String id, String english, String deutsch, String descEn, String descDe) {
        String key = "hero.kingdomsatwar.branch." + id;
        text.add(key, english, deutsch);
        text.add(key + ".desc", descEn, descDe);
    }

    private static void skill(Text text, String id, String english, String deutsch, String descEn, String descDe) {
        String key = "hero.kingdomsatwar.skill." + id;
        text.add(key, english, deutsch);
        text.add(key + ".desc", descEn, descDe);
    }

    private static void effect(Text text, String id, String english, String deutsch) {
        text.add("hero.kingdomsatwar.skill." + id + ".effect", english, deutsch);
    }

    /** Eine Fähigkeit – und seit 3.8.0 ihr Knoten im Talentbaum (gleicher Name; im Hinweis dazu, was weitere Punkte bringen). */
    private static void ability(Text text, String id, String english, String deutsch, String descEn, String descDe) {
        String key = "hero.kingdomsatwar.ability." + id;
        text.add(key, english, deutsch);
        text.add(key + ".desc", descEn, descDe);
        skill(text, id, english, deutsch, descEn + " The first point teaches it, every further one lets it rest a tenth shorter.",
                descDe + " Der erste Punkt lehrt sie, jeder weitere lässt sie ein Zehntel kürzer ruhen.");
    }

    private static void talent(Text text, String id, String english, String deutsch, String effectEn, String effectDe, String descEn,
            String descDe) {
        String key = "hero.kingdomsatwar.talent." + id;
        text.add(key, english, deutsch);
        text.add(key + ".effect", effectEn, effectDe);
        text.add(key + ".desc", descEn, descDe);
    }
}
