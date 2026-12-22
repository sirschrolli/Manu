package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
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
        // seit 3.9.1 öffnet die Taste nur noch den Talentbaum (Kennung unverändert, damit eigene Belegungen bleiben)
        text.add("key.kingdomsatwar.character", "Talent tree", "Talentbaum");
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
                        + "(about 31.5 million hero experience). Minecraft's own experience stays exactly as it is.",
                "Es gibt sie für besiegte Monster und Bosse (ein Viertel auch für die, die deine Soldaten und Drachen besiegen), für Erz, "
                        + "das du abbaust, für Fortschritte, für jedes Biom, das du zum ersten Mal betrittst, für jede eroberte Burg und für die "
                        + "Aufträge der Gildenherolde. Jede Stufe bringt einen Talentpunkt für den Talentbaum; der Weg führt bis Stufe 1000 "
                        + "(rund 31,5 Millionen Heldenerfahrung). Die Erfahrung von Minecraft bleibt genau, wie sie ist.");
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
                + "levels. You get all your points back, free of charge: %3$s talent points. Open the talent tree (K).",
                "Der große Talentbaum! Der Heldenweg führt jetzt bis Stufe %2$s, und jede Stufe bringt einen Talentpunkt. Mit derselben "
                        + "Heldenerfahrung bist du jetzt Heldenstufe %1$s. Alles, was die Stufen früher von selbst brachten – Heldenkraft, "
                        + "Fähigkeiten, Streicheln, das Licht der Unsterblichkeit –, steckt jetzt im Baum; die stärkeren Knoten öffnen sich erst "
                        + "auf höheren Stufen. Du bekommst alle Punkte kostenlos zurück: %3$s Talentpunkte. Öffne den Talentbaum (K).");
        text.add("hero.kingdomsatwar.zero_based", "Hero levels now start at 0, and every level is worth as many talent points as its number. "
                + "You stay at hero level %s – and get one talent point on top. Open the talent tree (K).",
                "Die Heldenstufen beginnen jetzt bei 0, und jede Stufe bringt so viele Talentpunkte, wie ihre Zahl sagt. Du bleibst auf "
                        + "Heldenstufe %s – und bekommst einen Talentpunkt dazu. Öffne den Talentbaum (K).");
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
        text.add("gui.kingdomsatwar.tree.subtitle", "You start in the middle – eight ways lead outwards like the rays of a star, and every "
                + "branch ends in a crown", "Du beginnst in der Mitte – acht Wege führen hinaus wie die Strahlen eines Sterns, und jeder Ast endet "
                + "in einer Krone");
        text.add("gui.kingdomsatwar.tree.level_spent", "Hero level %s · %s of %s spent", "Heldenstufe %s · %s von %s verteilt");
        text.add("gui.kingdomsatwar.tree.capacity", "The tree holds %s points – more than twice what the whole path gives: you have to choose",
                "Der Baum fasst %s Punkte – mehr als doppelt so viele, wie der ganze Weg hergibt: Du musst wählen");
        // seit 3.9.0: acht Wege
        arm(text, "combat", "Combat", "Kampf", "Upwards: ranger, warrior and guardian", "Nach oben: Waldläufer, Krieger und Wächter");
        arm(text, "spellblade", "Spellblade", "Zauberklinge", "Up and to the right: rune knight and storm caller – steel and magic in one",
                "Nach rechts oben: Runenritter und Sturmrufer – Stahl und Zauber in einem");
        arm(text, "mystic", "Mystic", "Mystik", "To the right: mystic, stargazer and fortune seeker", "Nach rechts: Mystiker, Sterndeuter und Glücksritter");
        arm(text, "alchemy", "Alchemy", "Alchemie", "Down and to the right: alchemist and enchanter", "Nach rechts unten: Alchemist und Verzauberer");
        arm(text, "craft", "Craft", "Handwerk", "Downwards: smith, miner and woodcutter", "Nach unten: Schmied, Bergmann und Holzfäller");
        arm(text, "settler", "Settlement", "Siedlung", "Down and to the left: cook and herdsman", "Nach links unten: Koch und Hirte");
        arm(text, "nature", "Nature", "Natur", "To the left: farmer, druid and angler", "Nach links: Bauer, Druide und Angler");
        arm(text, "hunt", "Hunt", "Jagd", "Up and to the left: tamer and hunter", "Nach links oben: Tierbändiger und Jäger");
        // unten links im Baum (seit 3.9.1, als K nur noch den Baum öffnet): der Charakter und für Vampire der Blutpfad
        text.add("gui.kingdomsatwar.tree.character", "Character", "Charakter");
        text.add("gui.kingdomsatwar.tree.character.hint", "Your hero: values, finds, abilities and the aura of your crowns",
                "Dein Held: Werte, Funde, Fähigkeiten und die Aura deiner Kronen");
        text.add("gui.kingdomsatwar.tree.blood_path", "Blood path", "Blutpfad");
        text.add("gui.kingdomsatwar.tree.blood_path.hint", "Your vampire powers: blood level, drops and the five abilities",
                "Deine Vampirkräfte: Blutstufe, Tropfen und die fünf Fähigkeiten");
        text.add("gui.kingdomsatwar.tree.hint", "Click: one point · Shift: five · Drag: move · Mouse wheel: zoom · What lies beyond shows "
                + "itself once the node before it is explored", "Klick: ein Punkt · Umschalt: fünf · Ziehen: verschieben · Mausrad: zoomen · Was "
                + "dahinter liegt, zeigt sich, wenn der Knoten davor erforscht ist");
        text.add("gui.kingdomsatwar.tree.whole", "Whole tree", "Ganzer Baum");
        text.add("gui.kingdomsatwar.tree.reset", "Take back every point of the tree – costs %s", "Alle Punkte des Baums zurücknehmen – kostet %s");
        text.add("gui.kingdomsatwar.tree.root", "Here you start. Eight ways lead outwards – the further out, the deeper and the stronger; a node "
                + "shows itself only once the one before it has enough points, and the strongest open only at higher hero levels. At the very "
                + "end of every branch waits its crown.", "Hier beginnst du. Acht Wege führen nach außen – je weiter, desto tiefer und stärker; "
                + "ein Knoten zeigt sich erst, wenn der vor ihm genug Punkte hat, und die stärksten öffnen sich erst auf höheren Heldenstufen. "
                + "Ganz am Ende jedes Asts wartet seine Krone.");
        text.add("gui.kingdomsatwar.tree.arm_points", "%s points on this way", "%s Punkte auf diesem Weg");
        text.add("gui.kingdomsatwar.tree.mastery", "Mastery", "Meisterschaft");
        text.add("gui.kingdomsatwar.tree.grand", "Grand mastery", "Großmeisterschaft");
        text.add("gui.kingdomsatwar.tree.ability", "Ability", "Fähigkeit");
        text.add("gui.kingdomsatwar.tree.ability_effect", "rests %s s after use", "ruht %s s nach dem Einsatz");
        text.add("gui.kingdomsatwar.tree.next", "Next point: %s", "Nächster Punkt: %s");
        text.add("gui.kingdomsatwar.tree.locked", "Opens with %s points in %s (%s/%s)", "Öffnet sich mit %s Punkten in %s (%s/%s)");
        text.add("gui.kingdomsatwar.tree.locked_one", "Opens with %s point in %s (%s/%s)", "Öffnet sich mit %s Punkt in %s (%s/%s)");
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
        text.add("gui.kingdomsatwar.character.tree.only", "Points are spent only in the talent tree. What lies beyond shows itself bit by bit – "
                + "the strongest only at high levels.", "Punkte verteilst du nur im Talentbaum. Was dahinter liegt, zeigt sich nach und nach – "
                + "das Stärkste erst auf hohen Stufen.");
        text.add("gui.kingdomsatwar.tree.opens_hidden", "At %1$s points something hidden appears beyond it (%2$s/%1$s)",
                "Ab %1$s Punkten zeigt sich dahinter etwas Verborgenes (%2$s/%1$s)");
        // seit 3.9.0 zwanzig Äste, jeder mit seiner Krone ganz außen (die Stämme der Wege heißen wie ihre Wege)
        branch(text, "ranger", "Ranger", "Waldläufer", "Agility, archery, light feet, the storm run, eagle eye and skyfall – and at the very end "
                + "the crown: Arrow Hail", "Gewandtheit, Bogenschießen, leichte Füße, Sturmlauf, Adlerblick und Himmelssturz – und ganz außen die "
                + "Krone: Pfeilhagel");
        branch(text, "warrior", "Warrior", "Krieger", "Strength, war cry and crushing blows, the hero's hand, dragonslayer and berserker – and at "
                + "the very end the crown: Flame Blade", "Stärke, Kampfschrei und Wuchtschläge, die Heldenhand, Drachentöter und Berserker – und "
                + "ganz außen die Krone: Flammenklinge");
        branch(text, "guardian", "Guardian", "Wächter", "Vitality, toughness, iron skin, the hero's heart and the light of immortality – and at the "
                + "very end the crown: Thorn Armour", "Lebenskraft, Zähigkeit, eiserne Haut, das Heldenherz und das Licht der Unsterblichkeit – und "
                + "ganz außen die Krone: Dornenpanzer");
        branch(text, "runeknight", "Rune Knight", "Runenritter", "Blows that bring mana, runes that shield you while your mana lasts, strength "
                + "against the undead – and at the very end the crown: Arcane Blade", "Hiebe, die Mana bringen, Runen, die schützen, solange das "
                + "Mana reicht, Kraft gegen Untote – und ganz außen die Krone: Arkane Klinge");
        branch(text, "stormcaller", "Storm Caller", "Sturmrufer", "Storm power for your spells, a lightning rod and strength in the rain – and at "
                + "the very end the crown: Chain Lightning", "Sturmgewalt für deine Zauber, ein Blitzableiter und Kraft im Regen – und ganz außen "
                + "die Krone: Kettenblitz");
        branch(text, "mystic", "Mystic", "Mystiker", "Arcana, mana flow, rune lore, the mana spring, the hero's spirit and the mana shield – and at "
                + "the very end the crown: Soul Well", "Zauberkunst, Manafluss, Runenkunde, der Manaquell, der Heldengeist und der Manaschild – und "
                + "ganz außen die Krone: Seelenquell");
        branch(text, "stargazer", "Stargazer", "Sterndeuter", "Luck under the stars, the night eye and strength by night and full moon – and at the "
                + "very end the crown: Shooting Star", "Glück unter den Sternen, das Nachtauge und Kraft bei Nacht und Vollmond – und ganz außen die "
                + "Krone: Sternschnuppe");
        branch(text, "fortune", "Fortune Seeker", "Glücksritter", "Luck, blessings in dungeons and at the fortune teller, haggling, treasure and an "
                + "eager mind – and at the very end the crown: Golden Rain", "Glück, Segen in Dungeons und bei der Wahrsagerin, Feilschen, Schätze "
                + "und ein lernbegieriger Kopf – und ganz außen die Krone: Goldregen");
        branch(text, "alchemist", "Alchemist", "Alchemist", "Potions that last longer, stronger healing, strength against the afflicted and in the "
                + "Nether – and at the very end the crown: Eternal Draught", "Tränke, die länger wirken, stärkere Heilung, Kraft gegen Geschwächte "
                + "und im Nether – und ganz außen die Krone: Ewiger Trank");
        branch(text, "enchanter", "Enchanter", "Verzauberer", "More from experience orbs and a ward against spells – and at the very end the crown: "
                + "Wisdom of the Ancients", "Mehr aus Erfahrungskugeln und ein Schutz vor Zaubern – und ganz außen die Krone: Weisheit der Alten");
        branch(text, "smith", "Smith", "Schmied", "Smithing, the master smith's hand and the armoursmith – and at the very end the crown: Masterwork",
                "Schmiedekunst, die Hand des Meisterschmieds und der Rüstschmied – und ganz außen die Krone: Meisterstück");
        branch(text, "miner", "Miner", "Bergmann", "Mining, tool skill and the stonebreaker, strength underground and against spiders – and at the "
                + "very end the crown: Ore Vein", "Bergbau, Werkzeuggeschick und Steinbrecher, Kraft unter Tage und gegen Spinnen – und ganz außen "
                + "die Krone: Erzader");
        branch(text, "woodcutter", "Woodcutter", "Holzfäller", "Woodcutting, the forester's eye, the carpenter and a long reach – and at the very end "
                + "the crown: Timber", "Holzfällen, das Auge des Försters, der Zimmermann und ein weiter Griff – und ganz außen die Krone: Baumfäller");
        branch(text, "cook", "Cook", "Koch", "Cooking, the gourmet and strength on a full stomach – and at the very end the crown: Feast",
                "Kochkunst, der Feinschmecker und Kraft mit vollem Magen – und ganz außen die Krone: Festmahl");
        branch(text, "herdsman", "Herdsman", "Hirte", "Herding, the yield of the herd and strength in the saddle – and at the very end the crown: "
                + "Fruitful Herd", "Viehzucht, der Ertrag des Viehs und Kraft im Sattel – und ganz außen die Krone: Fruchtbare Herde");
        branch(text, "farmer", "Farmer", "Bauer", "Farming and strength by day – and at the very end the crown: Great Harvest",
                "Ackerbau und Kraft am Tag – und ganz außen die Krone: Große Ernte");
        branch(text, "druid", "Druid", "Druide", "A green thumb, mending flesh, a ward against poison and strength in the forest – and at the very end "
                + "the crown: Root Power", "Grüner Daumen, Selbstheilung, ein Schutz vor Gift und Kraft im Wald – und ganz außen die Krone: "
                + "Wurzelkraft");
        branch(text, "angler", "Angler", "Angler", "Angling, a seafarer's breath, treasure from the water, swimming, diving and strength in the "
                + "water – and at the very end the crown: Child of the Sea", "Angelkunst, der Atem des Seefahrers, Schätze aus dem Wasser, "
                + "Schwimmen, Tauchen und Kraft im Wasser – und ganz außen die Krone: Kind des Meeres");
        branch(text, "tamer", "Tamer", "Tierbändiger", "Stronger and tougher companions, and patting – and at the very end the crown: Pack Leader",
                "Stärkere und zähere Gefährten und das Streicheln – und ganz außen die Krone: Rudelführer");
        branch(text, "hunter", "Hunter", "Jäger", "Tracks, strength against beasts and from behind – and at the very end the crown: Blood Trail",
                "Spuren, Kraft gegen wilde Tiere und von hinten – und ganz außen die Krone: Blutspur");
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            String id = arm.getSerializedName();
            text.add(arm.trunk().translationKey(), "Trunk of " + ARMS_EN.get(id), "Stamm: " + ARMS_DE.get(id));
            text.add(arm.trunk().translationKey() + ".desc", "Three small nodes from the middle to the fork of the branches",
                    "Drei kleine Knoten von der Mitte bis zur Gabelung der Äste");
        }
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
        skill(text, "cooking", "Cooking", "Kochkunst",
                "Food keeps you full 5 % longer per point (saturation) – and in the kitchen the minigames are 3 % more forgiving",
                "Essen sättigt je Punkt 5 % länger – und in der Küche sind die Minispiele 3 % gnädiger");
        effect(text, "cooking", "+%s %% saturation · +%s %% kitchen leeway", "+%s %% Sättigung · +%s %% Küche");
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

        // --- seit 3.9.0: der riesige Talentbaum – neue Knoten, kleine Knoten, Knoten der Lage, Kronen ---
        skill(text, "mana_strike", "Mana Strike", "Manahieb", "Every blow that hits brings back 0.5 mana per point",
                "Jeder Hieb, der trifft, bringt je Punkt 0,5 Mana zurück");
        effect(text, "mana_strike", "+%s mana per blow", "+%s Mana je Hieb");
        skill(text, "rune_guard", "Rune Guard", "Runenwacht", "While at least half your mana is left, you take 3 % less damage per point",
                "Solange dir mindestens die Hälfte deines Manas bleibt, nimmst du je Punkt 3 % weniger Schaden");
        effect(text, "rune_guard", "-%s %% damage taken", "-%s %% Schaden");
        skill(text, "spell_power", "Storm Power", "Sturmgewalt", "Your spells hit 4 % harder per point", "Je Punkt treffen deine Zauber 4 % härter");
        effect(text, "spell_power", "+%s %% spell damage", "+%s %% Zauberschaden");
        skill(text, "lightning_rod", "Lightning Rod", "Blitzableiter", "Lightning harms you 20 % less per point – with five points not at all",
                "Blitze schaden dir je Punkt 20 % weniger – mit fünf Punkten gar nicht");
        effect(text, "lightning_rod", "-%s %% lightning damage", "-%s %% Blitzschaden");
        skill(text, "star_luck", "Star Luck", "Sternenglück", "At night in the overworld you have 0.5 more luck per point",
                "Nachts in der Oberwelt hast du je Punkt 0,5 Glück mehr");
        effect(text, "star_luck", "+%s luck at night", "+%s Glück bei Nacht");
        skill(text, "starsight", "Night Eye", "Nachtauge", "In the dark – at night and deep underground – you see as by night vision",
                "Im Dunkeln – nachts und tief unter Tage – siehst du wie mit Nachtsicht");
        skill(text, "potion_time", "Potion Lore", "Trankkunde", "Potions you drink last 5 % longer per point",
                "Tränke, die du trinkst, wirken je Punkt 5 % länger");
        effect(text, "potion_time", "+%s %% potion duration", "+%s %% Wirkdauer");
        skill(text, "healing_power", "Healer's Lore", "Heilkunde", "Every healing heals you 3 % more per point",
                "Jede Heilung heilt dich je Punkt 3 % mehr");
        effect(text, "healing_power", "+%s %% healing", "+%s %% Heilung");
        skill(text, "orb_bonus", "Orb Collector", "Kugelsammler", "Experience orbs bring 5 % more experience per point",
                "Erfahrungskugeln bringen je Punkt 5 % mehr Erfahrung");
        effect(text, "orb_bonus", "+%s %% experience", "+%s %% Erfahrung");
        skill(text, "spell_ward", "Spell Ward", "Zauberschutz", "Spells and magic harm you 4 % less per point",
                "Zauber und Magie schaden dir je Punkt 4 % weniger");
        effect(text, "spell_ward", "-%s %% magic damage", "-%s %% Zauberschaden");
        skill(text, "armorsmith", "Armoursmith", "Rüstschmied", "All your armour – also what you wear – counts 2 % more per point",
                "All deine Rüstung – auch die, die du trägst – zählt je Punkt 2 % mehr");
        effect(text, "armorsmith", "+%s %% armour", "+%s %% Rüstung");
        skill(text, "gourmet", "Gourmet", "Feinschmecker", "Every meal heals a quarter heart per point", "Jede Mahlzeit heilt je Punkt ein Viertelherz");
        effect(text, "gourmet", "+%s hearts per meal", "+%s Herzen je Mahlzeit");
        skill(text, "animal_yield", "Yield of the Herd", "Ertrag des Viehs", "Per point a 10 % chance that an animal you slay drops everything "
                + "once more", "Je Punkt 10 % Aussicht, dass ein Tier, das du erlegst, alles noch einmal fallen lässt");
        effect(text, "animal_yield", "%s %% double yield", "%s %% doppelter Ertrag");
        skill(text, "growth", "Green Thumb", "Grüner Daumen", "Plants within four blocks of you grow faster – every point a little more",
                "Pflanzen bis vier Blöcke um dich wachsen schneller – jeder Punkt ein Stück mehr");
        effect(text, "growth", "growth power %s", "Wuchskraft %s");
        skill(text, "mending_flesh", "Mending Flesh", "Selbstheilung", "Every five seconds you heal a tenth of a heart per point",
                "Alle fünf Sekunden heilst du je Punkt ein Zehntelherz");
        effect(text, "mending_flesh", "+%s hearts every 5 s", "+%s Herzen alle 5 s");
        skill(text, "poison_ward", "Poison Ward", "Giftfest", "Per point a 15 % chance to shrug off poison, wither, hunger and bleeding",
                "Je Punkt 15 % Aussicht, Gift, Verdorren, Hunger und Blutung abzuschütteln");
        effect(text, "poison_ward", "%s %% shrugged off", "%s %% abgeschüttelt");
        skill(text, "pack_damage", "Sharp Fangs", "Scharfe Fänge", "Your tamed creatures and dragons hit 3 % harder per point",
                "Deine gezähmten Tiere und Drachen treffen je Punkt 3 % härter");
        effect(text, "pack_damage", "+%s %% companion damage", "+%s %% Schaden der Gefährten");
        skill(text, "pack_armor", "Thick Hide", "Dickes Fell", "Your tamed creatures and dragons take 3 % less damage per point",
                "Deine gezähmten Tiere und Drachen nehmen je Punkt 3 % weniger Schaden");
        effect(text, "pack_armor", "-%s %% companion damage taken", "-%s %% Schaden an Gefährten");
        skill(text, "hunt_track", "Tracker", "Fährtenleser", "Whatever you hit glows for a second per point – also through walls",
                "Was du triffst, leuchtet je Punkt eine Sekunde lang – auch durch Wände");
        effect(text, "hunt_track", "glows %s s", "leuchtet %s s");
        // die Kronen
        crown(text, "hail", "Arrow Hail", "Pfeilhagel", "A fully drawn bow shoots two more arrows in a fan (they cannot be picked up).",
                "Ein voll gespannter Bogen schießt zwei Pfeile mehr im Fächer (aufheben kann man sie nicht).");
        crown(text, "flame_blade", "Flame Blade", "Flammenklinge", "Your blows set foes on fire for 4 seconds – and you hit burning foes 15 % "
                + "harder.", "Deine Hiebe setzen Feinde 4 Sekunden in Brand – und Brennende triffst du 15 % härter.");
        crown(text, "thorn_armor", "Thorn Armour", "Dornenpanzer", "Whoever strikes you up close takes 30 % of the damage back.",
                "Wer dich aus der Nähe trifft, nimmt 30 % des Schadens selbst.");
        crown(text, "arcane_blade", "Arcane Blade", "Arkane Klinge", "Your blows hit harder by a hundredth of your highest mana (300 mana: +3 "
                + "damage).", "Deine Hiebe treffen um ein Hundertstel deines höchsten Manas härter (300 Mana: +3 Schaden).");
        crown(text, "chain_lightning", "Chain Lightning", "Kettenblitz", "Blows and spells have a 20 % chance to call a lightning that leaps to up "
                + "to three foes around (6 damage each).", "Hiebe und Zauber rufen mit 20 % Aussicht einen Blitz, der zu bis zu drei Feinden "
                + "ringsum springt (je 6 Schaden).");
        crown(text, "soul_well", "Soul Well", "Seelenquell", "When you fall below a quarter of your health, your mana becomes life (five mana per "
                + "health point, up to half your health) – once a minute.", "Fällst du unter ein Viertel deiner Lebenspunkte, wird dein Mana zu "
                + "Leben (fünf Mana je Lebenspunkt, bis zur Hälfte deiner Lebenspunkte) – einmal je Minute.");
        crown(text, "shooting_star", "Shooting Star", "Sternschnuppe", "At night your hits have a 12 % chance to call down a star on the foe – "
                + "10 damage to all foes around where it strikes.", "Nachts rufen deine Treffer mit 12 % Aussicht einen Stern auf den Feind herab – "
                + "10 Schaden für alle Feinde, wo er einschlägt.");
        crown(text, "golden_rain", "Golden Rain", "Goldregen", "Monsters you slay have a 20 % chance to drop everything twice – and coins rain "
                + "down (not bosses and dragons).", "Monster, die du erschlägst, lassen mit 20 % Aussicht alles doppelt fallen – und Münzen regnen "
                + "(nicht Bosse und Drachen).");
        crown(text, "eternal_draught", "Eternal Draught", "Ewiger Trank", "Potions you drink last twice as long – and a quarter of the time the "
                + "bottle stays full.", "Tränke, die du trinkst, wirken doppelt so lange – und jedes vierte Mal bleibt die Flasche voll.");
        crown(text, "ancient_wisdom", "Wisdom of the Ancients", "Weisheit der Alten", "Experience orbs bring twice as much experience.",
                "Erfahrungskugeln bringen doppelt so viel Erfahrung.");
        crown(text, "masterwork", "Masterwork", "Meisterstück", "Every piece you forge well turns out one quality better.",
                "Jedes Stück, das dir am Amboss gelingt, gerät eine Güte besser.");
        crown(text, "ore_vein", "Ore Vein", "Erzader", "A pickaxe breaks the whole vein at once – up to 24 ores of the same kind (sneak: just the "
                + "one block).", "Eine Spitzhacke baut die ganze Ader auf einmal ab – bis zu 24 Erze derselben Art (geduckt: nur der eine Block).");
        crown(text, "timber", "Timber", "Baumfäller", "An axe fells the whole tree at once – up to 96 logs, only real trees with their leaves "
                + "(sneak: just the one log).", "Eine Axt fällt den ganzen Baum auf einmal – bis zu 96 Stämme, nur echte Bäume mit ihrem Laub "
                + "(geduckt: nur der eine Stamm).");
        crown(text, "feast", "Feast", "Festmahl", "Every meal strengthens you for a minute with a good effect.",
                "Jede Mahlzeit stärkt dich eine Minute lang mit einer guten Wirkung.");
        crown(text, "herd_blessing", "Fruitful Herd", "Fruchtbare Herde", "Animals you breed always get twins, and the young grow up twice as "
                + "fast.", "Tiere, die du züchtest, bekommen immer Zwillinge, und die Jungen wachsen doppelt so schnell.");
        crown(text, "harvest", "Great Harvest", "Große Ernte", "Harvest ripe crops with a hoe and you harvest everything ripe around too – and "
                + "always sow again.", "Wer Reifes mit der Hacke erntet, erntet alles Reife ringsum mit – und sät immer gleich wieder aus.");
        crown(text, "root_power", "Root Power", "Wurzelkraft", "On grass, earth and moss you heal a heart every four seconds, and plants around "
                + "you grow much faster.", "Auf Gras, Erde und Moos heilst du alle vier Sekunden ein Herz, und Pflanzen ringsum wachsen viel "
                + "schneller.");
        crown(text, "sea_child", "Child of the Sea", "Kind des Meeres", "In the water you breathe for ever, see clearly and swim like a dolphin.",
                "Im Wasser atmest du ewig, siehst klar und schwimmst wie ein Delfin.");
        crown(text, "pack_leader", "Pack Leader", "Rudelführer", "Your tamed creatures and dragons hit 25 % harder, take 20 % less damage and "
                + "heal themselves near you.", "Deine gezähmten Tiere und Drachen treffen 25 % härter, nehmen 20 % weniger Schaden und heilen sich "
                + "in deiner Nähe.");
        crown(text, "blood_trail", "Blood Trail", "Blutspur", "Your blows and arrows make foes bleed – and you hit bleeding foes 15 % harder.",
                "Deine Hiebe und Pfeile lassen Feinde bluten – und Blutende triffst du 15 % härter.");
        // die Kleinode (seit 1.0 Beta 4): am Ende des längsten Seitenstrangs jedes Asts eine Fähigkeit, die von selbst wirkt
        skill(text, "shadow_dance", "Shadow Dance", "Schattentanz", "A 20 % chance to dodge a blow or a shot completely – a shadow stays behind, "
                + "you glide aside, and your next hit within three seconds strikes 50 % harder. At most every four seconds.", "Mit 20 % Aussicht "
                + "weichst du einem Hieb oder Geschoss ganz aus – ein Schatten bleibt zurück, du gleitest zur Seite, und dein nächster Treffer binnen "
                + "drei Sekunden trifft 50 % härter. Höchstens alle vier Sekunden.");
        skill(text, "execution", "Execution", "Hinrichtung", "A blow that would leave a foe below 15 % of its health fells it at once – a red "
                + "slash, a heavy thud. Not bosses, dragons and players.", "Ein Hieb, der einen Feind unter 15 % seiner Lebenspunkte brächte, fällt "
                + "ihn sofort – ein roter Schnitt, ein dumpfer Schlag. Nicht Bosse, Drachen und Spieler.");
        skill(text, "unshaken", "Unshakeable", "Unerschütterlich", "A single hit that would take more than a quarter of your health glances off "
                + "by half – sparks fly, and for five seconds nothing knocks you back. At most every 30 seconds.", "Ein Treffer, der dir mehr als ein "
                + "Viertel deiner Lebenspunkte nähme, prallt zur Hälfte ab – Funken stieben, und fünf Sekunden lang wirft dich nichts zurück. "
                + "Höchstens alle 30 Sekunden.");
        skill(text, "rune_mark", "Rune Mark", "Runenmal", "Every fifth blow that lands burns a rune into the ground: a moment later it bursts – 8 "
                + "damage to all foes within three blocks, and you get 10 mana back.", "Jeder fünfte Hieb, der trifft, brennt eine Rune in den "
                + "Boden: Einen Augenblick später zerbirst sie – 8 Schaden für alle Feinde bis drei Blöcke, und dir kommen 10 Mana zurück.");
        skill(text, "storm_burst", "Storm Burst", "Sturmstoß", "A blow out of a sprint unleashes a gust: the target and all foes within three "
                + "blocks of it are blown back and slowed for two seconds – the others also take 4 damage. At most every three seconds.", "Ein Hieb "
                + "aus dem Sprint entlädt einen Windstoß: Das Ziel und alle Feinde bis drei Blöcke darum fliegen zurück und sind zwei Sekunden lang "
                + "langsam – die anderen nehmen dazu 4 Schaden. Höchstens alle drei Sekunden.");
        skill(text, "spell_echo", "Spell Echo", "Zauberecho", "A 20 % chance that a spell from your staff echoes: a breath later it works a second "
                + "time – without mana.", "Mit 20 % Aussicht hallt ein Zauber aus deinem Stab nach: Einen Atemzug später wirkt er ein zweites Mal – "
                + "ohne Mana.");
        skill(text, "star_wreath", "Wreath of Stars", "Sternenkranz", "At night up to three stars circle you. Whenever a foe hits you, a star "
                + "strikes it: 8 damage, and it glows. A new star grows every 15 seconds.", "Nachts kreisen bis zu drei Sterne um dich. Trifft dich "
                + "ein Feind, fährt ein Stern auf ihn nieder: 8 Schaden, und er leuchtet. Alle 15 Sekunden wächst ein neuer Stern nach.");
        skill(text, "lucky_strike", "Lucky Strike", "Glückstreffer", "An 8 % chance that a blow or arrow becomes a lucky strike: triple damage "
                + "(double against bosses and dragons), golden sparks, a bright bell – and sometimes a coin pops out.", "Mit 8 % Aussicht wird ein "
                + "Hieb oder Pfeil zum Glückstreffer: dreifacher Schaden (gegen Bosse und Drachen doppelter), Goldfunken, ein helles Glöckchen – und "
                + "mitunter springt eine Münze heraus.");
        skill(text, "bane_cloud", "Bane Cloud", "Unheilswolke", "Slay a foe that suffered a harmful effect, and a cloud bursts over it: for five "
                + "seconds it gives all foes within three blocks the same effects.", "Erschlägst du einen Feind, der unter einer schädlichen Wirkung "
                + "stand, platzt über ihm eine Wolke: Fünf Sekunden lang gibt sie allen Feinden bis drei Blöcke dieselben Wirkungen.");
        skill(text, "spell_mirror", "Mirror Ward", "Spiegelbann", "A 25 % chance that a projectile which would hit you glances off in a shower of "
                + "sparks and flies back to its shooter.", "Mit 25 % Aussicht prallt ein Geschoss, das dich träfe, in einem Funkenregen ab und fliegt "
                + "zu seinem Schützen zurück.");
        skill(text, "anvil_blow", "Anvil Blow", "Ambossschlag", "A 12 % chance that a blow lands like a smith's hammer: 50 % more damage, sparks "
                + "fly, and the foe is dazed for two seconds (it can barely move and hits weaker).", "Mit 12 % Aussicht trifft ein Hieb wie ein "
                + "Schmiedehammer: 50 % mehr Schaden, Funken sprühen, und der Feind ist zwei Sekunden lang wie betäubt (er kommt kaum vom Fleck und "
                + "schlägt schwächer).");
        skill(text, "rock_breaker", "Rock Breaker", "Felsbrecher", "A pickaxe breaks three by three at once – across your view (looking up or "
                + "down: flat). Nothing harder than the block you mine, no chests (sneak: just the one block).", "Eine Spitzhacke bricht drei mal "
                + "drei auf einmal – quer zu deinem Blick (nach oben oder unten geschaut: waagrecht). Nichts Härteres als der Block, den du abbaust, "
                + "keine Truhen (geduckt: nur der eine Block).");
        skill(text, "regrowth", "New Green", "Neues Grün", "When you fell a grown tree, its sapling sprouts at once where the trunk stood.",
                "Fällst du einen gewachsenen Baum, keimt gleich sein Setzling, wo der Stamm stand.");
        skill(text, "pepper_cloud", "Pepper Cloud", "Pfefferwolke", "If a foe strikes you up close while you are full, a cloud of pepper bursts: "
                + "all foes within four blocks must sneeze – blind, slow and weak for three seconds. At most every 15 seconds.", "Trifft dich ein "
                + "Feind aus der Nähe, solange du satt bist, stiebt eine Wolke aus Pfeffer: Alle Feinde bis vier Blöcke müssen niesen – drei Sekunden "
                + "lang blind, langsam und schwach. Höchstens alle 15 Sekunden.");
        skill(text, "trample", "Storm Ride", "Sturmritt", "Gallop through foes in the saddle and you run them down: 5 damage and far back – each at "
                + "most once a second. And your mount always lands softly.", "Galoppierst du im Sattel durch Feinde, rennst du sie um: 5 Schaden und "
                + "weit zurück – jeden höchstens einmal je Sekunde. Und dein Reittier landet immer sanft.");
        skill(text, "golden_harvest", "Golden Harvest", "Goldene Ernte", "When you harvest something ripe, gold grows with it now and then (5 %): "
                + "carrots turn golden, melons glisten, other crops drop gold nuggets – and very rarely a golden apple falls (0.5 %).", "Erntest du "
                + "Reifes, wächst mitunter Gold mit (5 %): Karotten werden golden, Melonen glitzern, anderes lässt Goldklumpen fallen – und ganz "
                + "selten fällt ein goldener Apfel (0,5 %).");
        skill(text, "root_grasp", "Root Grasp", "Wurzelgriff", "Whoever strikes you up close has a 30 % chance to be seized by roots: for two "
                + "seconds it cannot move. At most every eight seconds.", "Wer dich aus der Nähe trifft, wird mit 30 % Aussicht von Wurzeln gepackt: "
                + "Zwei Sekunden lang kommt er nicht vom Fleck. Höchstens alle acht Sekunden.");
        skill(text, "undertow", "Undertow", "Sog der Tiefe", "A foe in the water that attacks you is seized by a whirlpool: for three seconds it is "
                + "dragged down into the depths. At most every ten seconds.", "Greift dich ein Feind im Wasser an, packt ihn ein Strudel: Drei "
                + "Sekunden lang wird er in die Tiefe gezogen. Höchstens alle zehn Sekunden.");
        skill(text, "inseparable", "Inseparable", "Unzertrennlich", "If one of your tamed creatures or dragons would die, it stays standing with "
                + "two hearts, heals in a rain of hearts and is protected for ten seconds. Once every five minutes per creature.", "Würde eines "
                + "deiner gezähmten Tiere oder Drachen sterben, bleibt es mit zwei Herzen stehen, heilt in einem Herzenregen und ist zehn Sekunden "
                + "lang geschützt. Für jedes Tier einmal je fünf Minuten.");
        skill(text, "hunting_fever", "Hunting Fever", "Jagdfieber", "Every foe or animal you slay kindles the hunting fever: for eight seconds you "
                + "are faster and hit 10 % harder – stacking up to three times, each new prey renews it.", "Jeder Feind und jedes Tier, das du "
                + "erlegst, entfacht das Jagdfieber: Acht Sekunden lang bist du schneller und triffst 10 % härter – bis dreifach gestapelt, jede neue "
                + "Beute frischt es auf.");
        // die kleinen Knoten und die Knoten der Lage: je Knoten Name, Hinweis und Wirkung nach seinem Wert bzw. seiner Lage
        for (HeroSkill skill : HeroSkill.values()) {
            HeroSkill.Stat stat = skill.stat();
            HeroSkill.Situation situation = skill.situation();
            String[] t = stat != null ? STATS.get(stat) : situation != null ? SITUATIONS.get(situation) : null;
            if (t == null) {
                continue;
            }
            String key = skill.translationKey();
            text.add(key, t[0], t[1]);
            text.add(key + ".desc", t[2], t[3]);
            text.add(key + ".effect", t[4], t[5]);
        }
        // Feiern, Aura, Baum
        text.add("hero.kingdomsatwar.crown.won", "♛ A crown is yours! %s: %s", "♛ Eine Krone ist dein! %s: %s");
        text.add("hero.kingdomsatwar.crown.announce", "♛ %1$s has won a crown – %2$s: %3$s", "♛ %1$s hat eine Krone errungen – %2$s: %3$s");
        text.add("hero.kingdomsatwar.crown.full", "★ Branch completed: %s – every node is full", "★ Ast vollendet: %s – jeder Knoten ist voll");
        text.add("hero.kingdomsatwar.crown.full_announce", "★ %1$s has completed a branch: %2$s", "★ %1$s hat einen Ast vollendet: %2$s");
        text.add("hero.kingdomsatwar.crown.soul_well", "Soul Well: your mana becomes life", "Seelenquell: dein Mana wird zu Leben");
        text.add("hero.kingdomsatwar.crown.feast", "Feast: %s for a minute", "Festmahl: eine Minute %s");
        text.add("hero.kingdomsatwar.crown.eternal", "Eternal Draught: the bottle stays full", "Ewiger Trank: die Flasche bleibt voll");
        text.add("hero.kingdomsatwar.aura.on", "♛ Aura of your crowns: on", "♛ Aura deiner Kronen: an");
        text.add("hero.kingdomsatwar.aura.off", "Aura of your crowns: off", "Aura deiner Kronen: aus");
        text.add("gui.kingdomsatwar.character.aura.on", "Aura of your crowns: on", "Aura deiner Kronen: an");
        text.add("gui.kingdomsatwar.character.aura.off", "Aura of your crowns: off", "Aura deiner Kronen: aus");
        text.add("gui.kingdomsatwar.character.aura.hint", "Click: switch it – a ring of light in the colours of your crowns at your feet, a full "
                + "branch golden; others see it rise around you", "Klick: umschalten – ein Ring aus Licht in den Farben deiner Kronen zu deinen "
                + "Füßen, ein voller Ast golden; die anderen sehen es um dich aufsteigen");
        text.add("gui.kingdomsatwar.character.tree.arm_points", "%s points", "%s Punkte");
        text.add("gui.kingdomsatwar.tree.crown", "Crown", "Krone");
        text.add("gui.kingdomsatwar.tree.situation", "Situation", "Lage");
        text.add("gui.kingdomsatwar.tree.crown_won", "A crown is yours!", "Eine Krone ist dein!");
        text.add("gui.kingdomsatwar.tree.branch_full", "Branch completed", "Ast vollendet");
        text.add("gui.kingdomsatwar.tree.crowns", "Crowns: %s of %s", "Kronen: %s von %s");
        text.add("gui.kingdomsatwar.tree.crowns.hint", "At the very end of every branch waits its crown: one point, a special power – opened only "
                + "at a high hero level and with 40 points in its branch. Whoever wears crowns wears their aura (switch it in the character "
                + "window).", "Ganz am Ende jedes Asts wartet seine Krone: ein Punkt, eine besondere Kraft – offen erst auf hoher Heldenstufe und "
                + "mit 40 Punkten in ihrem Ast. Wer Kronen trägt, trägt ihre Aura (umschalten im Charakterfenster).");
        text.add("gui.kingdomsatwar.tree.crown_of", "Crown: %s", "Krone: %s");
        text.add("gui.kingdomsatwar.tree.crown_points", "Needs %s points in this branch (%s/%s)", "Braucht %s Punkte in diesem Ast (%s/%s)");
        text.add("gui.kingdomsatwar.tree.crown_hidden", "Crown: still hidden", "Krone: noch verborgen");
        text.add("gui.kingdomsatwar.tree.crown_worn", "You wear this crown", "Diese Krone trägst du");
        // die Kleinode (seit 1.0 Beta 4)
        text.add("hero.kingdomsatwar.jewel.won", "◆ A jewel is yours! %s: %s", "◆ Ein Kleinod ist dein! %s: %s");
        text.add("hero.kingdomsatwar.jewel.bond", "%s holds on – inseparable!", "%s hält durch – unzertrennlich!");
        text.add("hero.kingdomsatwar.jewel.apple", "Golden Harvest: a golden apple!", "Goldene Ernte: ein goldener Apfel!");
        text.add("gui.kingdomsatwar.tree.jewel", "Jewel", "Kleinod");
        text.add("gui.kingdomsatwar.tree.jewel_won", "A jewel is yours!", "Ein Kleinod ist dein!");
        text.add("gui.kingdomsatwar.tree.jewel_worn", "You carry this jewel", "Dieses Kleinod trägst du");
        text.add("gui.kingdomsatwar.tree.jewel_of", "Jewel: %s", "Kleinod: %s");
        text.add("gui.kingdomsatwar.tree.jewel_hidden", "Jewel: still hidden", "Kleinod: noch verborgen");
        text.add("gui.kingdomsatwar.tree.jewels", "Jewels: %s of %s", "Kleinode: %s von %s");
        text.add("gui.kingdomsatwar.tree.jewels.hint", "At the end of the longest side strand of every branch waits its jewel: one point, an "
                + "ability that works by itself – opened once that strand is full, at a high hero level.", "Am Ende des längsten Seitenstrangs "
                + "jedes Asts wartet sein Kleinod: ein Punkt, eine Fähigkeit, die von selbst wirkt – offen, wenn der Strang voll ist, auf hoher "
                + "Heldenstufe.");
        text.add("gui.kingdomsatwar.tree.full_branch", "★ Completed – every node is full", "★ Vollendet – jeder Knoten ist voll");
        // die Legende in der Mitte (seit 1.0 Beta 7)
        skill(text, "legend", "Legend", "Legende", "From hero level 800: every point brings half a percent more damage – with everything you "
                + "strike with – and half a percent more health. With every level above 800 the legend holds one point more; at level 1000 all "
                + "200 (double damage, double health).", "Ab Heldenstufe 800: Jeder Punkt bringt ein halbes Prozent mehr Schaden – mit allem, "
                + "womit du triffst – und ein halbes Prozent mehr Leben. Mit jeder Stufe über 800 fasst die Legende einen Punkt mehr, auf Stufe "
                + "1000 alle 200 (doppelter Schaden, doppeltes Leben).");
        effect(text, "legend", "+%s%% damage and health", "+%s %% Schaden und Leben");
        text.add("gui.kingdomsatwar.tree.legend_place", "The heart of the tree · Legend", "Die Mitte des Baums · Legende");
        text.add("gui.kingdomsatwar.tree.legend_room", "At level %s the legend holds %s points – one more with every level",
                "Auf Stufe %s fasst die Legende %s Punkte – mit jeder Stufe einer mehr");
        text.add("gui.kingdomsatwar.tree.legend_full", "All 200 points – a living legend", "Alle 200 Punkte – eine lebende Legende");
        text.add("gui.kingdomsatwar.tree.legend_won", "The legend awakens!", "Die Legende erwacht!");
        text.add("gui.kingdomsatwar.character.legend", "+%s%% damage and health (Legend)", "+%s %% Schaden und Leben (Legende)");
        text.add("hero.kingdomsatwar.huge_tree", "The huge talent tree! Eight ways now lead out of the middle, twenty branches with 358 nodes – small "
                + "ones that raise a value, nodes for every situation and at the end of every branch a crown with a special power. You get all "
                + "your points back, free of charge: %s talent points. Open the talent tree (K).", "Der riesige "
                + "Talentbaum! Acht Wege führen jetzt aus der Mitte, zwanzig Äste mit 358 Knoten – kleine, die einen Wert heben, Knoten für jede "
                + "Lage und am Ende jedes Asts eine Krone mit einer besonderen Kraft. Du bekommst alle Punkte kostenlos zurück: %s Talentpunkte. "
                + "Öffne den Talentbaum (K).");
    }

    /** Die Namen der Wege (für die Stämme). */
    private static final java.util.Map<String, String> ARMS_EN = new java.util.HashMap<>();
    private static final java.util.Map<String, String> ARMS_DE = new java.util.HashMap<>();

    private static void arm(Text text, String id, String english, String deutsch, String descEn, String descDe) {
        String key = "hero.kingdomsatwar.arm." + id;
        text.add(key, english, deutsch);
        text.add(key + ".desc", descEn, descDe);
        ARMS_EN.put(id, english);
        ARMS_DE.put(id, deutsch);
    }

    private static void crown(Text text, String id, String english, String deutsch, String descEn, String descDe) {
        skill(text, id, english, deutsch, descEn, descDe);
    }

    /** Die kleinen Knoten (seit 3.9.0): Name, Hinweis und Wirkung je Wert – englisch und deutsch im Wechsel. */
    private static final java.util.Map<HeroSkill.Stat, String[]> STATS = new java.util.EnumMap<>(HeroSkill.Stat.class);
    /** Die Knoten der Lage (seit 3.9.0): Name, Hinweis und Wirkung je Lage. */
    private static final java.util.Map<HeroSkill.Situation, String[]> SITUATIONS = new java.util.EnumMap<>(HeroSkill.Situation.class);

    static {
        stat(HeroSkill.Stat.DAMAGE, "Edge", "Schärfe", "+0.2 damage per point", "+0,2 Schaden je Punkt", "+%s damage", "+%s Schaden");
        stat(HeroSkill.Stat.HEALTH, "Endurance", "Ausdauer", "+1 health per point – half a heart", "+1 Leben je Punkt – ein halbes Herz",
                "+%s hearts", "+%s Herzen");
        stat(HeroSkill.Stat.ARMOR, "Plating", "Panzerung", "+0.5 armour per point", "+0,5 Rüstung je Punkt", "+%s armour", "+%s Rüstung");
        stat(HeroSkill.Stat.TOUGHNESS, "Hardness", "Härte", "+0.25 armour toughness per point", "+0,25 Rüstungshärte je Punkt", "+%s toughness",
                "+%s Rüstungshärte");
        stat(HeroSkill.Stat.SPEED, "Swiftness", "Flinkheit", "+1 % walking speed per point", "+1 % Lauftempo je Punkt", "+%s %% speed",
                "+%s %% Lauftempo");
        stat(HeroSkill.Stat.ATTACK_SPEED, "Swing", "Schwung", "+1.5 % attack speed per point", "+1,5 % Angriffstempo je Punkt",
                "+%s %% attack speed", "+%s %% Angriffstempo");
        stat(HeroSkill.Stat.MANA, "Mana Vein", "Manaader", "+10 mana per point", "+10 Mana je Punkt", "+%s mana", "+%s Mana");
        stat(HeroSkill.Stat.MANA_REGEN, "Composure", "Sammlung", "Your mana recovers 3 % faster per point", "Dein Mana erholt sich je Punkt 3 % "
                + "schneller", "+%s %% mana recovery", "+%s %% Erholung des Manas");
        stat(HeroSkill.Stat.LUCK, "Lucky Break", "Glücksfall", "+0.2 luck per point", "+0,2 Glück je Punkt", "+%s luck", "+%s Glück");
        stat(HeroSkill.Stat.MINING, "Strong Grip", "Kraftgriff", "You break blocks 2 % faster per point", "Je Punkt baust du 2 % schneller ab",
                "+%s %% breaking speed", "+%s %% Abbautempo");
        stat(HeroSkill.Stat.KNOCKBACK, "Footing", "Standfestigkeit", "+2 % knockback resistance per point", "+2 % Rückstoßfestigkeit je Punkt",
                "+%s %% knockback resistance", "+%s %% Rückstoßfestigkeit");
        stat(HeroSkill.Stat.ARROW, "Draw Strength", "Schussgewalt", "Your arrows hit 2 % harder per point", "Je Punkt treffen deine Pfeile 2 % "
                + "härter", "+%s %% arrow damage", "+%s %% Pfeilschaden");
        stat(HeroSkill.Stat.XP, "Curiosity", "Wissbegier", "+1 % hero experience per point", "+1 % Heldenerfahrung je Punkt",
                "+%s %% hero experience", "+%s %% Heldenerfahrung");
        stat(HeroSkill.Stat.FALL, "Tumbling", "Fallkunst", "4 % less fall damage per point", "Je Punkt 4 % weniger Fallschaden",
                "-%s %% fall damage", "-%s %% Fallschaden");
        stat(HeroSkill.Stat.HEAL, "Restoration", "Heilkraft", "Every healing heals you 3 % more per point", "Jede Heilung heilt dich je Punkt 3 % "
                + "mehr", "+%s %% healing", "+%s %% Heilung");
        stat(HeroSkill.Stat.SPELL, "Spell Might", "Zauberkraft", "Your spells hit 3 % harder per point", "Je Punkt treffen deine Zauber 3 % härter",
                "+%s %% spell damage", "+%s %% Zauberschaden");
        situation(HeroSkill.Situation.NIGHT, "Night Hunter", "Nachtjäger", "at night in the overworld", "nachts in der Oberwelt", "at night", "bei Nacht");
        situation(HeroSkill.Situation.FULL_MOON, "Moon Fury", "Mondzorn", "in a full moon night", "in einer Vollmondnacht", "at full moon",
                "bei Vollmond");
        situation(HeroSkill.Situation.DAY, "Sun Strength", "Sonnenkraft", "by day under the open sky", "am Tag unter freiem Himmel", "by day",
                "am Tag");
        situation(HeroSkill.Situation.UNDEAD, "Bane of the Dead", "Totenbann", "against the undead", "gegen Untote", "against the undead",
                "gegen Untote");
        situation(HeroSkill.Situation.ARTHROPOD, "Spider Bane", "Spinnenfeind", "against spiders, insects and their kin", "gegen Spinnen, "
                + "Insekten und ihresgleichen", "against arthropods", "gegen Gliederfüßer");
        situation(HeroSkill.Situation.ILLAGER, "Raider's Bane", "Plünderertod", "against illagers and witches", "gegen Illager und Hexen",
                "against illagers", "gegen Illager");
        situation(HeroSkill.Situation.BEAST, "Big Game", "Großwild", "against animals", "gegen Tiere", "against beasts", "gegen Tiere");
        situation(HeroSkill.Situation.AQUATIC, "Deep Bane", "Tiefenbann", "against creatures of the water", "gegen Wesen des Wassers",
                "against sea creatures", "gegen Wasserwesen");
        situation(HeroSkill.Situation.AIRBORNE, "Plunging Blow", "Sturzhieb", "with blows while you fall", "mit Hieben im Fallen",
                "while falling", "im Fallen");
        situation(HeroSkill.Situation.BEHIND, "Ambush", "Hinterhalt", "from behind", "von hinten", "from behind", "von hinten");
        situation(HeroSkill.Situation.FIRST_STRIKE, "First Strike", "Erstschlag", "against foes still unhurt", "gegen noch unverletzte Feinde",
                "on the first strike", "beim ersten Schlag");
        situation(HeroSkill.Situation.FULL_HEALTH, "Unbroken", "Ungebrochen", "while your health is full", "solange deine Lebenspunkte voll sind",
                "at full health", "bei vollem Leben");
        situation(HeroSkill.Situation.OUTNUMBERED, "Against the Odds", "Gegen die Übermacht", "when three or more monsters are near",
                "wenn drei oder mehr Monster nahe sind", "outnumbered", "in der Unterzahl");
        situation(HeroSkill.Situation.BURNING, "Fanned Flames", "Glutschlag", "against burning foes", "gegen brennende Feinde",
                "against the burning", "gegen Brennende");
        situation(HeroSkill.Situation.IN_WATER, "Water Fighter", "Wasserkämpfer", "while you are in water", "solange du im Wasser bist",
                "in the water", "im Wasser");
        situation(HeroSkill.Situation.RAIN, "Storm Strength", "Sturmkraft", "in rain and thunderstorms", "bei Regen und Gewitter", "in the rain",
                "im Regen");
        situation(HeroSkill.Situation.UNDERGROUND, "Deep Delver", "Tiefengräber", "underground, below the sea level", "unter Tage, unterhalb "
                + "des Meeresspiegels", "underground", "unter Tage");
        situation(HeroSkill.Situation.NETHER, "Hellfire", "Höllenglut", "in the Nether", "im Nether", "in the Nether", "im Nether");
        situation(HeroSkill.Situation.FOREIGN, "Wanderer of Worlds", "Weltenwanderer", "in other worlds than the overworld and the Nether",
                "in anderen Welten als Oberwelt und Nether", "in other worlds", "in anderen Welten");
        situation(HeroSkill.Situation.SNEAKING, "Silent Blade", "Leise Klinge", "while you sneak", "solange du schleichst", "while sneaking",
                "im Schleichen");
        situation(HeroSkill.Situation.MOUNTED, "Rider's Might", "Reiterkraft", "in the saddle", "im Sattel", "mounted", "im Sattel");
        situation(HeroSkill.Situation.FOREST, "Forest Strength", "Waldkraft", "in forests, taigas and jungles", "in Wäldern, Taigas und "
                + "Dschungeln", "in the forest", "im Wald");
        situation(HeroSkill.Situation.AFFLICTED, "Twist the Knife", "Nachsetzen", "against foes under a harmful effect", "gegen Feinde unter "
                + "einer schädlichen Wirkung", "against the afflicted", "gegen Geschwächte");
        situation(HeroSkill.Situation.FULL_MANA, "Brimming", "Randvoll", "while your mana is nearly full", "solange dein Mana fast voll ist",
                "with full mana", "mit vollem Mana");
        situation(HeroSkill.Situation.SHIELD, "Shield Bearer", "Schildträger", "with a shield in your off hand", "mit einem Schild in der "
                + "Zweithand", "with a shield", "mit Schild");
        situation(HeroSkill.Situation.FAR_SHOT, "Far Shot", "Fernschuss", "with arrows and bolts from twenty blocks away", "mit Pfeilen und "
                + "Bolzen aus zwanzig Blöcken Entfernung", "from afar", "aus der Ferne");
        situation(HeroSkill.Situation.FULL_FOOD, "Well Fed", "Wohlgenährt", "while you are full", "solange du satt bist", "when well fed",
                "wenn satt");
    }

    private static void stat(HeroSkill.Stat stat, String english, String deutsch, String descEn, String descDe, String effectEn, String effectDe) {
        STATS.put(stat, new String[] {english, deutsch, descEn, descDe, effectEn, effectDe});
    }

    /** Ein Knoten der Lage: je Punkt so viel mehr Schaden ({@code whenEn}/{@code whenDe} im Hinweis, {@code shortEn}/{@code shortDe} in der Wirkung). */
    private static void situation(HeroSkill.Situation situation, String english, String deutsch, String whenEn, String whenDe, String shortEn,
            String shortDe) {
        String per = decimal(situation.perPoint() * 100.0);
        // der Sturzhieb gilt nur für Hiebe, der Fernschuss nur für Geschosse – das steht schon in ihrer Lage
        boolean all = situation != HeroSkill.Situation.AIRBORNE && situation != HeroSkill.Situation.FAR_SHOT;
        SITUATIONS.put(situation, new String[] {english, deutsch, "Per point " + per.replace(',', '.') + " % more damage " + whenEn
                + (all ? " – with blows, arrows and spells" : ""), "Je Punkt " + per + " % mehr Schaden " + whenDe
                + (all ? " – mit Hieben, Pfeilen und Zaubern" : ""), "+%s %% damage " + shortEn, "+%s %% Schaden " + shortDe});
    }

    /** Eine Zahl mit höchstens einer Nachkommastelle, deutsch geschrieben (3 oder 2,5). */
    private static String decimal(double value) {
        double rounded = Math.round(value * 10.0) / 10.0;
        return rounded == Math.rint(rounded) ? String.valueOf((long) Math.rint(rounded)) : String.valueOf(rounded).replace('.', ',');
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
