package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.ModItems;

/** Texte zum eigenen Helden: Herz- und Manakristalle, Heldenstufe, Talente und Charakterfenster. */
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

        // --- Heldenstufe und Talente ---
        text.add("key.category.kingdomsatwar.hero", "Kingdoms at War: Hero", "Kingdoms at War: Held");
        text.add("key.kingdomsatwar.character", "Hero's path & character", "Heldenweg & Charakter");
        text.add("key.kingdomsatwar.pat", "Pat (Legend reward)", "Streicheln (Belohnung der Legende)");
        text.add("key.kingdomsatwar.chronicle", "Open the Chronicle of the Seal", "Chronik des Siegels aufschlagen");
        text.add("gui.kingdomsatwar.character.title", "Character", "Charakter");
        text.add("gui.kingdomsatwar.character.level", "Hero Level %s", "Heldenstufe %s");
        text.add("gui.kingdomsatwar.character.experience", "%s / %s", "%s / %s");
        text.add("gui.kingdomsatwar.character.experience.max", "%s – highest level", "%s – höchste Stufe");
        text.add("gui.kingdomsatwar.character.next", "%s more for hero level %s", "Noch %s bis Heldenstufe %s");
        text.add("gui.kingdomsatwar.character.spent", "%s of %s spent", "%s von %s verteilt");
        text.add("gui.kingdomsatwar.character.rank.from", "From hero level %s (%s hero experience)", "Ab Heldenstufe %s (%s Heldenerfahrung)");
        text.add("gui.kingdomsatwar.character.rank.bonus", "+%s talent points on reaching it", "+%s Talentpunkte, wenn du ihn erreichst");
        text.add("gui.kingdomsatwar.character.rank.reward", "Reward: pat any creature (Sneak + right-click or %s)",
                "Belohnung: jedes Wesen streicheln (Schleichen + Rechtsklick oder %s)");
        text.add("gui.kingdomsatwar.character.rank.reward.immortal", "Reward: once every %s minutes the light saves you from death",
                "Belohnung: Einmal alle %s Minuten bewahrt dich das Licht vor dem Tod");
        text.add("gui.kingdomsatwar.character.rank.reached", "Reached", "Erreicht");
        text.add("gui.kingdomsatwar.character.rank.ahead", "Still ahead of you", "Liegt noch vor dir");
        text.add("gui.kingdomsatwar.character.talent.max", "At %s points: %s", "Mit %s Punkten: %s");
        text.add("gui.kingdomsatwar.character.talent.mastery", "Mastery: points %s to %s glow golden", "Meisterschaft: die Punkte %s bis %s leuchten golden");
        text.add("gui.kingdomsatwar.character.might", "Hero's might", "Heldenkraft");
        text.add("gui.kingdomsatwar.character.might.hint", "Grows by itself along the hero's path up to level 500 – no talent points needed.",
                "Wächst auf dem Heldenweg bis Stufe 500 von selbst – ohne Talentpunkte.");
        text.add("gui.kingdomsatwar.character.might.health", "+%s hearts (one about every 25 levels)", "+%s Herzen (eins etwa alle 25 Stufen)");
        text.add("gui.kingdomsatwar.character.might.damage", "+%s damage", "+%s Schaden");
        text.add("gui.kingdomsatwar.character.might.mana", "+%s mana · recovers %s %% faster", "+%s Mana · erholt sich %s %% schneller");
        text.add("gui.kingdomsatwar.character.might.toughness", "+%s armour toughness (one about every 63 levels)",
                "+%s Rüstungshärte (eins etwa alle 63 Stufen)");
        text.add("gui.kingdomsatwar.character.might.next", "Next heart at hero level %s", "Nächstes Herz auf Heldenstufe %s");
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
        text.add("hud.kingdomsatwar.hero.to_next", "%s to go", "noch %s");
        text.add("gui.kingdomsatwar.character.points.hint", "The hero's path brings one about every two and a half levels, every new rank two more",
                "Der Heldenweg bringt etwa alle zweieinhalb Stufen einen, jeder neue Rang zwei dazu");
        text.add("gui.kingdomsatwar.character.points.hint_craft", "The hero's path brings a craft point every few levels",
                "Der Heldenweg bringt alle paar Stufen einen Handwerkspunkt");
        text.add("gui.kingdomsatwar.character.sources",
                "You gain it for defeated monsters and bosses (a quarter also for those your soldiers and dragons defeat), for ore you "
                        + "mine, for advancements, for every biome you set foot in for the first time, for every castle you conquer and for the "
                        + "quests of the guild heralds. "
                        + "About every two and a half levels bring a talent point, every new rank two more, and every level makes you a little "
                        + "stronger by itself (hero's might). Hero level 100 – the Legend – takes about 1.17 million hero experience, hero "
                        + "level 200 – the Immortal – about 4.3 million, the end of the path at level 500 about 20.9 million. Minecraft's own "
                        + "experience stays exactly as it is.",
                "Es gibt sie für besiegte Monster und Bosse (ein Viertel auch für die, die deine Soldaten und Drachen besiegen), für Erz, "
                        + "das du abbaust, für Fortschritte, für jedes Biom, das du zum ersten Mal betrittst, für jede eroberte Burg und für die "
                        + "Aufträge der Gildenherolde. "
                        + "Etwa alle zweieinhalb Stufen gibt es einen Talentpunkt, jeder neue Rang bringt zwei dazu, und jede Stufe macht von "
                        + "selbst ein wenig stärker (Heldenkraft). Heldenstufe 100 – die Legende – braucht rund 1,17 Millionen Heldenerfahrung, "
                        + "Heldenstufe 200 – der Unsterbliche – rund 4,3 Millionen, das Ende des Weges auf Stufe 500 rund 20,9 Millionen. Die "
                        + "Erfahrung von Minecraft bleibt genau, wie sie ist.");
        text.add("gui.kingdomsatwar.character.points", "Talent points: %s", "Talentpunkte: %s");
        text.add("gui.kingdomsatwar.character.points.none", "All talent points spent", "Alle Talentpunkte verteilt");
        text.add("gui.kingdomsatwar.character.talent.spend", "Click: spend a point · Shift-click: five", "Klick: einen Punkt verteilen · mit Umschalt: fünf");
        text.add("gui.kingdomsatwar.character.talent.no_points", "No talent point left – the hero's path brings one about every two and a half "
                + "levels", "Kein Talentpunkt frei – der Heldenweg bringt etwa alle zweieinhalb Stufen einen");
        text.add("gui.kingdomsatwar.character.talent.full", "This talent is mastered (%s points)", "Dieses Talent ist gemeistert (%s Punkte)");
        text.add("gui.kingdomsatwar.character.reset", "Redistribute", "Neu verteilen");
        text.add("gui.kingdomsatwar.character.reset.hint", "Take back all points – costs %s", "Alle Punkte zurücknehmen – kostet %s");
        text.add("gui.kingdomsatwar.character.reset.none", "No points spent yet", "Noch keine Punkte verteilt");
        text.add("gui.kingdomsatwar.character.done", "Done", "Fertig");
        text.add("gui.kingdomsatwar.character.path", "Path", "Zum Weg");
        text.add("gui.kingdomsatwar.path.title", "The Hero's Path", "Der Heldenweg");
        text.add("gui.kingdomsatwar.path.talents", "Talents & values", "Talente & Werte");
        text.add("gui.kingdomsatwar.path.way", "%s %% of the path · %s / %s", "%s %% des Weges · %s / %s");
        text.add("gui.kingdomsatwar.path.next_level", "To level %s", "Bis Stufe %s");
        text.add("gui.kingdomsatwar.path.missing_short", "%s to go", "noch %s");
        text.add("gui.kingdomsatwar.path.complete", "The path is complete", "Der Weg ist vollendet");
        text.add("gui.kingdomsatwar.path.to_me", "To me", "Zu mir");
        text.add("gui.kingdomsatwar.path.you", "YOU", "DU");
        text.add("gui.kingdomsatwar.path.status.here", "You are here", "Hier stehst du");
        text.add("gui.kingdomsatwar.path.status.reached", "Reached", "Erreicht");
        text.add("gui.kingdomsatwar.path.start", "The beginning of the path", "Der Anfang des Weges");
        text.add("gui.kingdomsatwar.path.vampire", "As a vampire you no longer rise on the path", "Als Vampir steigst du nicht mehr auf");
        text.add("gui.kingdomsatwar.path.reward.rank", "New rank: %s", "Neuer Rang: %s");
        text.add("gui.kingdomsatwar.path.milestones", "Next milestones", "Die nächsten Meilensteine");
        text.add("gui.kingdomsatwar.path.next_levels", "Coming up", "Als Nächstes");
        text.add("gui.kingdomsatwar.path.at_level", "Level %s", "Stufe %s");
        text.add("gui.kingdomsatwar.path.levels_left", "%s levels to go", "noch %s Stufen");
        text.add("gui.kingdomsatwar.path.level_left", "1 level to go", "noch 1 Stufe");
        text.add("gui.kingdomsatwar.path.so_far", "Up to here: %s talent points · %s craft points", "Bis hierhin: %s Talentpunkte · %s Handwerkspunkte");
        text.add("gui.kingdomsatwar.path.reward.title_named", "Title: %s", "Titel: %s");
        text.add("gui.kingdomsatwar.path.reward.points", "+%s talent points", "+%s Talentpunkte");
        text.add("gui.kingdomsatwar.path.reward.pat", "Reward: patting", "Belohnung: Streicheln");
        text.add("gui.kingdomsatwar.path.reward.immortal", "Reward: immortality", "Belohnung: Unsterblichkeit");
        text.add("gui.kingdomsatwar.path.needs", "From %s hero experience", "Ab %s Heldenerfahrung");
        text.add("gui.kingdomsatwar.path.missing", "%s hero experience to go", "Noch %s Heldenerfahrung");
        text.add("gui.kingdomsatwar.path.point", "+1 talent point", "+1 Talentpunkt");
        text.add("gui.kingdomsatwar.character.stats", "Your values", "Deine Werte");
        text.add("gui.kingdomsatwar.character.stats.hint", "Hearts, mana, armour and damage – with crystals, talents and what you wear and hold.",
                "Herzen, Mana, Rüstung und Schaden – mit Kristallen, Talenten und dem, was du trägst und hältst.");
        text.add("gui.kingdomsatwar.character.hearts", "Heart crystals %s/%s", "Herzkristalle %s/%s");
        text.add("gui.kingdomsatwar.character.mana", "Mana crystals %s/%s", "Manakristalle %s/%s");
        text.add("gui.kingdomsatwar.character.biomes", "Biomes found: %s", "Entdeckte Biome: %s");
        text.add("hero.kingdomsatwar.level_up.title", "Hero Level %s", "Heldenstufe %s");
        text.add("hero.kingdomsatwar.level_up.rank", "New rank: %s", "Neuer Rang: %s");
        text.add("hero.kingdomsatwar.level_up.point", "+%s talent point for the talent tree – press %s",
                "+%s Talentpunkt für den Talentbaum – drücke %s");
        text.add("hero.kingdomsatwar.level_up.points", "+%s talent points for the talent tree – press %s",
                "+%s Talentpunkte für den Talentbaum – drücke %s");
        text.add("hero.kingdomsatwar.level_up.reward", "Reward unlocked: patting – Sneak + right-click or %s",
                "Belohnung freigeschaltet: Streicheln – Schleichen + Rechtsklick oder %s");
        text.add("hero.kingdomsatwar.level_up.reward.immortal", "Reward unlocked: the light of immortality",
                "Belohnung freigeschaltet: das Licht der Unsterblichkeit");
        text.add("hero.kingdomsatwar.level_up.might", "Hero's might: %s", "Heldenkraft: %s");
        text.add("hero.kingdomsatwar.might.heart", "+%s heart", "+%s Herz");
        text.add("hero.kingdomsatwar.might.hearts", "+%s hearts", "+%s Herzen");
        text.add("hero.kingdomsatwar.might.damage", "+%s damage", "+%s Schaden");
        text.add("hero.kingdomsatwar.might.mana", "+%s mana", "+%s Mana");
        text.add("hero.kingdomsatwar.might.toughness", "+%s toughness", "+%s Härte");
        text.add("hero.kingdomsatwar.reward.immortal", "You are Immortal! Once every %s minutes the light saves you from death – "
                + "like a totem, when no totem helps any more.", "Du bist unsterblich! Einmal alle %s Minuten bewahrt dich das Licht vor dem "
                + "Tod – wie ein Totem, wenn kein Totem mehr hilft.");
        text.add("hero.kingdomsatwar.immortal.title", "The Light of Immortality", "Das Licht der Unsterblichkeit");
        text.add("hero.kingdomsatwar.immortal.subtitle", "You rise again – now the light rests for %s minutes",
                "Du stehst wieder auf – nun ruht das Licht %s Minuten");
        text.add("hero.kingdomsatwar.immortal.kept", "✦ The light of immortality keeps everything you carried – it awaits you when you rise again",
                "✦ Das Licht der Unsterblichkeit bewahrt dein Hab und Gut – es wartet auf dich, wenn du wieder aufstehst");
        text.add("hero.kingdomsatwar.immortal.saved", "✦ The light of immortality saves you – now it rests for %s minutes",
                "✦ Das Licht der Unsterblichkeit bewahrt dich – nun ruht es %s Minuten");
        text.add("hero.kingdomsatwar.rank_up", "New rank: %s – %s extra talent points!", "Neuer Rang: %s – %s Talentpunkte extra!");
        text.add("hero.kingdomsatwar.reward.pat",
                "You are a Legend! Sneak and right-click any creature with an empty hand (or press %s) to pat it – hold to keep patting. "
                        + "Your own soldiers and animals get half a heart back.",
                "Du bist eine Legende! Schleiche und klicke ein Wesen mit leerer Hand rechts an (oder drücke %s), um es zu streicheln – "
                        + "gedrückt halten streichelt weiter. Deine eigenen Soldaten und Tiere bekommen dabei ein halbes Herz zurück.");
        text.add("subtitles.kingdomsatwar.hero.pat", "Pat", "Streicheln");
        text.add("hero.kingdomsatwar.pat.locked", "Patting is the reward of the Legend (hero level %s)",
                "Streicheln ist die Belohnung der Legende (Heldenstufe %s)");
        text.add("hero.kingdomsatwar.stretched", "The hero's path now leads up to level %s – your might stays the same, you are now "
                + "hero level %s.", "Der Heldenweg führt jetzt bis Stufe %s – deine Kraft bleibt, wie sie war: Du bist jetzt Heldenstufe %s.");
        text.add("hero.kingdomsatwar.settled", "The hero levels have changed – you are now hero level %s and get all talent points back to "
                + "spend anew (free of charge).", "Die Heldenstufen haben sich geändert – du bist jetzt Heldenstufe %s und bekommst alle "
                + "Talentpunkte zurück, um sie neu zu verteilen (kostenlos).");
        text.add("hero.kingdomsatwar.rank.squire", "Squire", "Knappe");
        text.add("hero.kingdomsatwar.rank.warrior", "Warrior", "Recke");
        text.add("hero.kingdomsatwar.rank.knight", "Knight", "Ritter");
        text.add("hero.kingdomsatwar.rank.hero", "Hero", "Held");
        text.add("hero.kingdomsatwar.rank.warlord", "Warlord", "Kriegsherr");
        text.add("hero.kingdomsatwar.rank.legend", "Legend", "Legende");
        text.add("hero.kingdomsatwar.rank.myth", "Myth", "Mythos");
        text.add("hero.kingdomsatwar.rank.demigod", "Demigod", "Halbgott");
        text.add("hero.kingdomsatwar.rank.titan", "Titan", "Titan");
        text.add("hero.kingdomsatwar.rank.starwalker", "Starwalker", "Sternenwanderer");
        text.add("hero.kingdomsatwar.rank.immortal", "Immortal", "Unsterblicher");
        text.add("hero.kingdomsatwar.discovered", "New biome discovered: %s", "Neues Biom entdeckt: %s");
        text.add("hud.kingdomsatwar.hero.gained", "+%s hero experience", "+%s Heldenerfahrung");
        text.add("hud.kingdomsatwar.hero.plus", "+%s", "+%s");
        text.add("hud.kingdomsatwar.hero.goal", "%s more levels: %s", "Noch %s Stufen: %s");
        text.add("hud.kingdomsatwar.hero.goal.one", "Next level: %2$s", "Nächste Stufe: %2$s");
        text.add("commands.kingdomsatwar.hero.status", "%s: hero level %s (%s) · %s / %s hero experience · %s talent points free",
                "%s: Heldenstufe %s (%s) · %s / %s Heldenerfahrung · %s Talentpunkte frei");
        text.add("commands.kingdomsatwar.army.xp", "%s combat experience for each of your %s soldiers nearby",
                "%s Kampferfahrung für jeden deiner %s Soldaten in der Nähe");
        talent(text, "strength", "Strength", "Stärke", "+%s damage", "+%s Schaden",
                "+0.3 damage per point with every blow", "+0,3 Schaden je Punkt bei jedem Schlag");
        talent(text, "vitality", "Vitality", "Lebenskraft", "+%s health", "+%s Leben",
                "+1 health per point – a heart for every two", "+1 Leben je Punkt – ein Herz für je zwei");
        talent(text, "agility", "Agility", "Gewandtheit", "+%s %% speed", "+%s %% Tempo",
                "+1.25 % walking speed per point, +0.5 % in mastery", "+1,25 % Lauftempo je Punkt, in der Meisterschaft +0,5 %");
        talent(text, "toughness", "Toughness", "Zähigkeit", "+%s armour", "+%s Rüstung",
                "+0.4 armour per point, in mastery also +0.25 armour toughness", "+0,4 Rüstung je Punkt, in der Meisterschaft dazu +0,25 Rüstungshärte");
        text.add("hero.kingdomsatwar.talent.toughness.effect_mastery", "+%s armour · +%s toughness", "+%s Rüstung · +%s Härte");
        text.add("hero.kingdomsatwar.talent.toughness.effect_hard", "+%s toughness", "+%s Rüstungshärte");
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

        // --- seit 1.11: Bogenschießen und das Handwerk mit eigenen Punkten ---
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
        text.add("hero.kingdomsatwar.pot.combat", "Combat", "Kampf");
        text.add("hero.kingdomsatwar.pot.craft", "Craft", "Handwerk");
        text.add("gui.kingdomsatwar.character.craft_points", "Craft points: %s", "Handwerkspunkte: %s");
        text.add("gui.kingdomsatwar.character.craft_points.none", "All craft points spent", "Alle Handwerkspunkte verteilt");
        text.add("gui.kingdomsatwar.character.craft.hint", "One craft point every %s levels (%s at level 500). Craft makes you no stronger "
                + "in battle – and no weaker either: it has points of its own.", "Alle %s Stufen ein Handwerkspunkt (auf Stufe 500: %s). Handwerk "
                + "macht dich im Kampf nicht stärker – aber auch nicht schwächer: Es hat eigene Punkte.");
        text.add("gui.kingdomsatwar.character.talent.no_craft", "No craft points left", "Keine Handwerkspunkte frei");
        text.add("gui.kingdomsatwar.character.reset.hint_craft", "Take back all craft points – costs %s", "Alle Handwerkspunkte zurücknehmen – kostet %s");
        text.add("gui.kingdomsatwar.character.talent.now", "Now: %s", "Jetzt: %s");
        text.add("gui.kingdomsatwar.character.tab.combat", "Combat talents", "Kampftalente");
        text.add("gui.kingdomsatwar.character.tab.combat.hint", "Strength, vitality … and archery – from your talent points",
                "Stärke, Lebenskraft … und Bogenschießen – aus den Talentpunkten");
        text.add("gui.kingdomsatwar.character.tab.craft", "Craft", "Handwerk");
        text.add("gui.kingdomsatwar.character.tab.craft.hint", "Angling, mining, woodcutting and farming – from craft points of their own",
                "Angeln, Bergbau, Holzfällen und Ackerbau – aus eigenen Handwerkspunkten");
        text.add("gui.kingdomsatwar.character.tab.abilities", "Abilities", "Fähigkeiten");
        text.add("gui.kingdomsatwar.character.tab.abilities.hint", "They come along the hero's path – click one to put it on the ability key",
                "Kommen auf dem Heldenweg dazu – ein Klick legt eine auf die Fähigkeitstaste");
        text.add("gui.kingdomsatwar.character.abilities", "Abilities: %s of %s", "Fähigkeiten: %s von %s");
        text.add("gui.kingdomsatwar.character.abilities.key", "Key %s · hold: wheel", "Taste %s · halten: Rad");
        text.add("gui.kingdomsatwar.character.ability.from", "from level %s", "ab Stufe %s");
        text.add("gui.kingdomsatwar.character.ability.rest", "resting: %s s", "ruht noch %s s");
        text.add("gui.kingdomsatwar.character.ability.ready", "ready", "bereit");
        text.add("gui.kingdomsatwar.character.ability.chosen", "★ chosen", "★ gewählt");
        text.add("gui.kingdomsatwar.character.ability.cooldown", "Rests %s seconds after use", "Ruht nach dem Einsatz %s Sekunden");
        text.add("gui.kingdomsatwar.character.ability.click", "Click: put it on the key (%s)", "Klicken: auf die Taste legen (%s)");
        text.add("gui.kingdomsatwar.character.ability.on_key", "On the key (%s) – tap it to use", "Liegt auf der Taste (%s) – kurz tippen");
        text.add("gui.kingdomsatwar.character.ability.locked", "Unlocked at hero level %s", "Ab Heldenstufe %s");
        text.add("gui.kingdomsatwar.character.title.hint", "Title from hero level %s – it shows how far you have come",
                "Titel ab Heldenstufe %s – er zeigt, wie weit du gekommen bist");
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
        text.add("hero.kingdomsatwar.ability.locked", "%s: from hero level %s", "%s: ab Heldenstufe %s");
        text.add("hero.kingdomsatwar.ability.resting", "%s is resting – %s s", "%s ruht noch %s s");
        text.add("hero.kingdomsatwar.ability.none", "Your first ability comes at hero level %s", "Deine erste Fähigkeit kommt auf Heldenstufe %s");
        text.add("hero.kingdomsatwar.ability.last_stand.over", "The last stand is over – you are exhausted",
                "Das Letzte Gefecht ist vorbei – du bist erschöpft");
        text.add("hero.kingdomsatwar.ability_up", "New ability: %s – use it with %s", "Neue Fähigkeit: %s – einsetzen mit %s");
        text.add("hero.kingdomsatwar.title_up", "New title: %s!", "Neuer Titel: %s!");
        text.add("hero.kingdomsatwar.news_111", "New since 1.11: craft points for angling, mining, woodcutting and farming, the archery talent, "
                + "titles beyond the Immortal and active abilities – open the character window with %s, use an ability with %s (hold it for the "
                + "wheel).", "Neu seit 1.11: Handwerkspunkte für Angeln, Bergbau, Holzfällen und Ackerbau, das Bogenschießen, Titel hinter dem "
                + "Unsterblichen und aktive Fähigkeiten – das Charakterfenster öffnest du mit %s, eine Fähigkeit setzt du mit %s ein (halten: Rad).");
        text.add("hero.kingdomsatwar.settled.craft", "Your craft points no longer fit hero level %s – you get them back and can spend them anew.",
                "Deine Handwerkspunkte passten nicht mehr zu Heldenstufe %s – du bekommst sie zurück und verteilst neu.");
        text.add("hero.kingdomsatwar.level_up.craft_point", "+%s craft point for the talent tree", "+%s Handwerkspunkt für den Talentbaum");
        text.add("hero.kingdomsatwar.level_up.craft_points", "+%s craft points for the talent tree", "+%s Handwerkspunkte für den Talentbaum");
        text.add("hero.kingdomsatwar.level_up.ability", "New ability: %s – %s", "Neue Fähigkeit: %s – %s");
        text.add("hero.kingdomsatwar.level_up.title_new", "New title: %s", "Neuer Titel: %s");
        text.add("hero.kingdomsatwar.level_up.goal", "Next goal: %s – hero level %s", "Nächstes Ziel: %s – Heldenstufe %s");
        text.add("hero.kingdomsatwar.rank_up.others", "⚔ %s is now %s (hero level %s)!", "⚔ %s ist jetzt %s (Heldenstufe %s)!");

        // --- seit 1.12: die nächsten Ziele auf dem Weg ---
        text.add("gui.kingdomsatwar.character.goal", "Next goal", "Nächstes Ziel");
        text.add("gui.kingdomsatwar.character.goal.done", "The path is complete", "Der Weg ist vollendet");
        text.add("gui.kingdomsatwar.character.goal.one", "next level", "nächste Stufe");
        text.add("gui.kingdomsatwar.character.goal.levels", "%s to go", "noch %s");
        text.add("gui.kingdomsatwar.character.goal.at", "%s – hero level %s", "%s – Heldenstufe %s");
        text.add("gui.kingdomsatwar.character.goal.experience", "%s hero experience to go", "Noch %s Heldenerfahrung");
        text.add("gui.kingdomsatwar.character.goal.later", "After that:", "Danach:");
        text.add("hero.kingdomsatwar.goal.rank", "Rank %s", "Rang %s");
        text.add("hero.kingdomsatwar.goal.ability", "Ability %s", "Fähigkeit %s");
        text.add("hero.kingdomsatwar.goal.title", "Title %s", "Titel %s");
        text.add("hero.kingdomsatwar.goal.reward.rank", "+%s talent points, a new emblem and more hero's might",
                "+%s Talentpunkte, ein neues Abzeichen und mehr Heldenkraft");
        text.add("hero.kingdomsatwar.goal.reward.ability", "A new ability for your ability wheel", "Eine neue Fähigkeit für dein Fähigkeitenrad");
        text.add("hero.kingdomsatwar.goal.reward.title", "A title with its seal – it stands under your rank",
                "Ein Titel mit seinem Siegel – er steht unter deinem Rang");
        text.add("hero.kingdomsatwar.goal.reward.legend", "+%s talent points and the Legend's reward: patting",
                "+%s Talentpunkte und die Belohnung der Legende: Streicheln");
        text.add("hero.kingdomsatwar.goal.reward.immortal", "The light of immortality: once every %s minutes it saves you from death",
                "Das Licht der Unsterblichkeit: Einmal alle %s Minuten bewahrt es dich vor dem Tod");
        text.add("hero.kingdomsatwar.title.lightbringer", "Lightbringer", "Lichtbringer");
        text.add("hero.kingdomsatwar.title.dragonslayer", "Dragonslayer", "Drachenbezwinger");
        text.add("hero.kingdomsatwar.title.sunwarden", "Sunwarden", "Sonnenwächter");
        text.add("hero.kingdomsatwar.title.starforger", "Starforger", "Sternenschmied");
        text.add("hero.kingdomsatwar.title.worldkeeper", "Worldkeeper", "Weltenhüter");
        text.add("hero.kingdomsatwar.title.eternal", "The Eternal", "Der Ewige");
        text.add("gui.kingdomsatwar.path.ability", "New ability: %s", "Neue Fähigkeit: %s");
        text.add("gui.kingdomsatwar.path.craft_point", "+1 craft point", "+1 Handwerkspunkt");
        text.add("gui.kingdomsatwar.ability_wheel", "Ability wheel", "Fähigkeitenrad");
        text.add("gui.kingdomsatwar.ability_wheel.hint_hold", "Release over an ability to put it on the key",
                "Über einer Fähigkeit loslassen: Sie liegt dann auf der Taste");
        text.add("gui.kingdomsatwar.ability_wheel.hint_click", "Click an ability – right-click or Esc closes",
                "Eine Fähigkeit anklicken – Rechtsklick oder Esc schließt");
        text.add("gui.kingdomsatwar.ability_wheel.cooldown", "Cooldown %s s", "Abklingzeit %s s");
        text.add("gui.kingdomsatwar.ability_wheel.locked", "from hero level %s", "ab Heldenstufe %s");
        text.add("gui.kingdomsatwar.ability_wheel.resting", "resting: %s s", "ruht noch %s s");
        text.add("gui.kingdomsatwar.ability_wheel.ready", "Ready", "Bereit");

        // --- seit 3.6.2: der Talentbaum ---
        text.add("gui.kingdomsatwar.tree.title", "Talent Tree", "Talentbaum");
        text.add("gui.kingdomsatwar.tree.subtitle", "You start in the middle – up combat, right mystic, down craft, left nature",
                "Du beginnst in der Mitte – oben Kampf, rechts Mystik, unten Handwerk, links Natur");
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
        text.add("gui.kingdomsatwar.tree.root", "Here you start. Four ways lead outwards – the further out, the deeper; a node shows itself "
                + "only once the one before it has enough points.", "Hier beginnst du. Vier Wege führen nach außen – je weiter, desto tiefer; ein "
                + "Knoten zeigt sich erst, wenn der vor ihm genug Punkte hat.");
        text.add("gui.kingdomsatwar.tree.costs_talent", "costs talent points", "kostet Talentpunkte");
        text.add("gui.kingdomsatwar.tree.costs_craft", "costs craft points", "kostet Handwerkspunkte");
        text.add("gui.kingdomsatwar.tree.next", "Next point: %s", "Nächster Punkt: %s");
        text.add("gui.kingdomsatwar.tree.locked", "Opens with %s points in %s (%s/%s)", "Öffnet sich mit %s Punkten in %s (%s/%s)");
        text.add("gui.kingdomsatwar.tree.opens", "Opens %s at %s points", "Öffnet %s ab %s Punkten");
        text.add("gui.kingdomsatwar.tree.full", "Full – this node holds no more points", "Voll – mehr Punkte fasst dieser Knoten nicht");
        text.add("gui.kingdomsatwar.tree.branch_points", "%s points in this branch", "%s Punkte in diesem Ast");
        text.add("gui.kingdomsatwar.character.tree", "Talent Tree", "Talentbaum");
        text.add("gui.kingdomsatwar.character.tree.hint", "Spend points, start over and see what opens next",
                "Punkte verteilen, neu verteilen und sehen, was sich als Nächstes öffnet");
        text.add("gui.kingdomsatwar.character.talent.tree", "Click: spend in the talent tree", "Klick: im Talentbaum verteilen");
        // --- seit 3.7.2: nur noch der Talentbaum, und was dahinter liegt, ist verborgen ---
        text.add("gui.kingdomsatwar.character.tab.tree", "Talent tree", "Talentbaum");
        text.add("gui.kingdomsatwar.character.tab.tree.hint", "Your points go into the talent tree – here you see how far you have come on each way",
                "Deine Punkte steckst du in den Talentbaum – hier siehst du, wie weit du auf jedem Weg gekommen bist");
        text.add("gui.kingdomsatwar.character.tree.open", "Open the talent tree", "Talentbaum öffnen");
        text.add("gui.kingdomsatwar.character.tree.spent_talent", "Talent points: %s of %s spent", "Talentpunkte: %s von %s verteilt");
        text.add("gui.kingdomsatwar.character.tree.spent_craft", "Craft points: %s of %s spent", "Handwerkspunkte: %s von %s verteilt");
        text.add("gui.kingdomsatwar.character.tree.arm", "%s points · %s nodes explored", "%s Punkte · %s Knoten erforscht");
        text.add("gui.kingdomsatwar.character.tree.arm_ready", "points free", "Punkte frei");
        text.add("gui.kingdomsatwar.character.tree.arm_click", "Click: show this way in the talent tree", "Klick: diesen Weg im Talentbaum zeigen");
        text.add("gui.kingdomsatwar.character.tree.only", "Points are spent only in the talent tree. What lies further out shows itself once you "
                + "have explored the node before it.", "Punkte verteilst du nur im Talentbaum. Was weiter draußen liegt, zeigt sich erst, wenn du "
                + "den Knoten davor erforscht hast.");
        text.add("gui.kingdomsatwar.tree.opens_hidden", "At %1$s points something hidden appears beyond it (%2$s/%1$s)",
                "Ab %1$s Punkten zeigt sich dahinter etwas Verborgenes (%2$s/%1$s)");
        text.add("hero.kingdomsatwar.tree_refund", "New: the talent tree! Points are no longer spent freely – every branch opens step by step "
                + "as you invest in it. You get all your points back once, free of charge: %s talent points and %s craft points. Open the "
                + "character window and the talent tree.", "Neu: der Talentbaum! Punkte werden nicht mehr frei verteilt – jeder Ast öffnet "
                + "sich Schritt für Schritt, wenn du in seine Richtung gehst. Du bekommst einmal alle Punkte kostenlos zurück: %s Talentpunkte "
                + "und %s Handwerkspunkte. Öffne das Charakterfenster und den Talentbaum.");
        branch(text, "warrior", "Warrior", "Krieger", "Strength, crushing blows, bloodlust and the executioner",
                "Stärke, Wuchtschläge, Blutrausch und der Vollstrecker");
        branch(text, "guardian", "Guardian", "Wächter", "Vitality, toughness and standing firm", "Lebenskraft, Zähigkeit und Standhaftigkeit");
        branch(text, "ranger", "Ranger", "Waldläufer", "Agility, archery and light feet", "Gewandtheit, Bogenschießen und leichte Füße");
        branch(text, "mystic", "Mystic", "Mystiker", "Arcana, mana flow, rune lore and the mana spring",
                "Zauberkunst, Manafluss, Runenkunde und der Manaquell");
        branch(text, "fortune", "Fortune Seeker", "Glücksritter", "Luck, blessings in dungeons and at the fortune teller, haggling and treasure",
                "Glück, Segen in Dungeons und bei der Wahrsagerin, Feilschen und Schätze");
        branch(text, "angler", "Angler", "Angler", "Angling, a seafarer's breath and treasure from the water",
                "Angelkunst, der Atem des Seefahrers und Schätze aus dem Wasser");
        branch(text, "miner", "Smith", "Schmied", "Mining, smithing and the master smith's hand – from ore to masterwork",
                "Bergbau, Schmiedekunst und die Hand des Meisterschmieds – vom Erz zum Meisterstück");
        branch(text, "woodcutter", "Woodcutter", "Holzfäller", "Woodcutting, the forester's eye and the carpenter",
                "Holzfällen, das Auge des Försters und der Zimmermann");
        branch(text, "farmer", "Farmer", "Bauer", "Farming, cooking and herding", "Ackerbau, Kochkunst und Viehzucht");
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

    private static void ability(Text text, String id, String english, String deutsch, String descEn, String descDe) {
        String key = "hero.kingdomsatwar.ability." + id;
        text.add(key, english, deutsch);
        text.add(key + ".desc", descEn, descDe);
    }

    private static void talent(Text text, String id, String english, String deutsch, String effectEn, String effectDe, String descEn,
            String descDe) {
        String key = "hero.kingdomsatwar.talent." + id;
        text.add(key, english, deutsch);
        text.add(key + ".effect", effectEn, effectDe);
        text.add(key + ".desc", descEn, descDe);
    }
}
