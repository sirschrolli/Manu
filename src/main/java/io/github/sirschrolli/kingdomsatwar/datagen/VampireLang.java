package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Weltmodi und des Vampir-Modus (2.0): Modi im Fenster „Welt erstellen“, Vampire, Blut, Särge, Sonne. */
final class VampireLang {
    private VampireLang() {}

    static void register(HeroLang.Text text) {
        // die Weltmodi
        text.add("worldmode.kingdomsatwar.standard", "Standard", "Standard");
        text.add("worldmode.kingdomsatwar.standard.info", "Survival with all the hardships of Kingdoms at War – heroes rise level by level, monsters hit hard.",
                "Überleben mit allen Härten von Kingdoms at War – Helden steigen Stufe um Stufe auf, Monster schlagen hart zu.");
        text.add("worldmode.kingdomsatwar.hardcore", "Hardcore", "Hardcore");
        text.add("worldmode.kingdomsatwar.hardcore.info", "One life. Whoever dies loses the world.",
                "Ein Leben. Wer stirbt, verliert die Welt.");
        text.add("worldmode.kingdomsatwar.creative", "Creative", "Kreativ");
        text.add("worldmode.kingdomsatwar.creative.info", "Build freely – unlimited blocks, flight, no danger.",
                "Frei bauen – unbegrenzte Blöcke, Fliegen, keine Gefahr.");
        text.add("worldmode.kingdomsatwar.vampire", "Vampire", "Vampir");
        text.add("worldmode.kingdomsatwar.vampire.info",
                "Survival with vampires: whoever they kill rises as one of them. Vampires no longer level up, burn in the sun, grow strong at night – and live on blood.",
                "Überleben mit Vampiren: Wen sie töten, der kehrt als einer von ihnen zurück. Vampire steigen nicht mehr auf, die Sonne verbrennt sie, nachts sind sie stark – und sie leben von Blut.");
        text.add("worldmode.kingdomsatwar.difficulty", "Kingdoms at War is always hard.", "Kingdoms at War ist immer schwer.");
        text.add("gamerule.kingdomsatwar.vampire_mode", "Vampire mode", "Vampir-Modus");
        text.add("gamerule.kingdomsatwar.vampire_mode.description",
                "Vampires roam the night, and whoever they kill becomes a vampire. Fixed when the world is created.",
                "Vampire gehen nachts um, und wen sie töten, der wird zum Vampir. Wird beim Erstellen der Welt festgelegt.");
        text.add("kingdomsatwar.configuration.vampireModeForNewWorlds", "Vampire mode for new worlds (servers)", "Vampir-Modus für neue Welten (Server)");
        text.add("kingdomsatwar.configuration.vampireModeForNewWorlds.tooltip",
                "A dedicated server has no “Create World” screen: if this is on, a new world starts in vampire mode.",
                "Ein Server hat kein Fenster „Welt erstellen“: Ist das an, beginnt eine neue Welt im Vampir-Modus.");
        // die Verwandlung
        text.add("vampire.kingdomsatwar.turned", "YOU ARE A VAMPIRE", "DU BIST EIN VAMPIR");
        text.add("vampire.kingdomsatwar.turned.sub", "No more leveling – blood is your strength. Beware the sun.",
                "Kein Aufstieg mehr – Blut ist deine Kraft. Hüte dich vor der Sonne.");
        text.add("death.attack.kingdomsatwar.sunlight", "%1$s crumbled to ash in the sunlight", "%1$s zerfiel im Sonnenlicht zu Asche");
        text.add("death.attack.kingdomsatwar.sunlight.player", "%1$s crumbled to ash in the sunlight while fleeing %2$s",
                "%1$s zerfiel auf der Flucht vor %2$s im Sonnenlicht zu Asche");
        // die Anzeige des Vampirs
        text.add("hud.kingdomsatwar.vampire.title", "VAMPIRE", "VAMPIR");
        text.add("hud.kingdomsatwar.vampire.blood", "Blood %s/%s", "Blut %s/%s");
        text.add("hud.kingdomsatwar.vampire.day", "Day – weakened", "Tag – geschwächt");
        text.add("hud.kingdomsatwar.vampire.night", "Night – strengthened", "Nacht – gestärkt");
        text.add("hud.kingdomsatwar.vampire.timeless", "No day here", "Hier gibt es keinen Tag");
        text.add("hud.kingdomsatwar.vampire.sun", "THE SUN BURNS!", "DIE SONNE BRENNT!");
        text.add("hud.kingdomsatwar.vampire.fades", "next drop fades in %s", "nächster Tropfen verfliegt in %s");
        text.add("hud.kingdomsatwar.vampire.hungry", "Kill to drink blood", "Töte, um Blut zu trinken");
        text.add("hud.kingdomsatwar.vampire.bonus", "+%s damage · +%s%% speed · %s%% lifesteal", "+%s Schaden · +%s %% Tempo · %s %% Lebensraub");
        text.add("screen.kingdomsatwar.character.vampire", "Vampire – the blood replaces leveling", "Vampir – das Blut ersetzt den Aufstieg");
        // der Blutpfad (2.3.1)
        text.add("gui.kingdomsatwar.blood_path.title", "The Blood Path", "Der Blutpfad");
        text.add("gui.kingdomsatwar.blood_path.level", "Blood level %s of %s", "Blutstufe %s von %s");
        text.add("gui.kingdomsatwar.blood_path.drops", "%s / %s drops", "%s / %s Tropfen");
        text.add("gui.kingdomsatwar.blood_path.max", "highest level", "höchste Stufe");
        text.add("gui.kingdomsatwar.blood_path.point", "1 point free", "1 Punkt frei");
        text.add("gui.kingdomsatwar.blood_path.points", "%s points free", "%s Punkte frei");
        text.add("gui.kingdomsatwar.blood_path.none", "All points spent", "Alle Punkte verteilt");
        text.add("gui.kingdomsatwar.blood_path.tier", "from level %s", "ab Stufe %s");
        text.add("gui.kingdomsatwar.blood_path.rank", "Rank %s: %s", "Rang %s: %s");
        text.add("gui.kingdomsatwar.blood_path.locked", "From blood level %s", "Ab Blutstufe %s");
        text.add("gui.kingdomsatwar.blood_path.learn", "A point is free – click +", "Ein Punkt ist frei – klick auf +");
        // seit 3.9.1 kommt man aus dem Talentbaum hierher – der Knopf führt zurück
        text.add("gui.kingdomsatwar.blood_path.hero_path", "Talent tree", "Talentbaum");
        text.add("vampire.kingdomsatwar.path.level_up", "Blood level %s!", "Blutstufe %s!");
        text.add("vampire.kingdomsatwar.path.title", "Blood level %s", "Blutstufe %s");
        text.add("vampire.kingdomsatwar.path.level_up.hint", "A point is free – K, then “Blood path”.",
                "Ein Punkt ist frei – Taste K, dann „Blutpfad“.");
        text.add("vampire.kingdomsatwar.path.reset", "The blood path now demands far more blood: you are blood level %s, your points have been returned – spend them anew (K, then “Blood path”).",
                "Der Blutpfad verlangt jetzt viel mehr Blut: Du bist Blutstufe %s, deine Punkte sind zurückgegeben – verteile sie neu (K, dann „Blutpfad“).");
        text.add("hud.kingdomsatwar.vampire.path","Blood level %s · %s drops to go", "Blutstufe %s · noch %s Tropfen");
        text.add("hud.kingdomsatwar.vampire.path.max", "Blood level %s · complete", "Blutstufe %s · vollendet");
        text.add("hud.kingdomsatwar.vampire.path.points", "+%s (%s)", "+%s (%s)");
        text.add("vampire.kingdomsatwar.skill.bloodthirst", "Bloodthirst", "Blutdurst");
        text.add("vampire.kingdomsatwar.skill.bloodthirst.desc", "Your blood points last longer.", "Deine Blutpunkte halten länger.");
        text.add("vampire.kingdomsatwar.skill.bloodthirst.rank", "blood lasts %s", "Blut hält %s");
        text.add("vampire.kingdomsatwar.skill.sunskin", "Sun Skin", "Sonnenhaut");
        text.add("vampire.kingdomsatwar.skill.sunskin.desc", "The sun burns you less.", "Die Sonne brennt dich weniger.");
        text.add("vampire.kingdomsatwar.skill.sunskin.rank", "the sun burns %s %% less", "die Sonne brennt %s %% weniger");
        text.add("vampire.kingdomsatwar.skill.night_hunter", "Night Hunter", "Nachtjäger");
        text.add("vampire.kingdomsatwar.skill.night_hunter.desc", "Fist and weapon: stronger at night, less weakened by day.",
                "Faust und Waffe: nachts stärker, am Tag weniger geschwächt.");
        text.add("vampire.kingdomsatwar.skill.night_hunter.rank", "night +%s %%, day only −%s %%", "nachts +%s %%, am Tag nur −%s %%");
        text.add("vampire.kingdomsatwar.skill.life_drain", "Life Drain", "Lebensraub");
        text.add("vampire.kingdomsatwar.skill.life_drain.desc", "Every hit heals you – even without blood.",
                "Jeder Treffer heilt dich – auch ohne Blut.");
        text.add("vampire.kingdomsatwar.skill.life_drain.rank", "+%s %% life drain", "+%s %% Lebensraub");
        text.add("vampire.kingdomsatwar.skill.shadow_wings", "Shadow Wings", "Schattenschwinge");
        text.add("vampire.kingdomsatwar.skill.shadow_wings.desc", "As a bat, each drop of blood carries you longer.",
                "Als Fledermaus trägt dich jeder Tropfen länger.");
        text.add("vampire.kingdomsatwar.skill.shadow_wings.rank", "a drop carries you %s seconds", "ein Tropfen trägt %s Sekunden");
        text.add("gui.kingdomsatwar.character.vampire.keeps", "As a vampire you keep all your hero's might – day and night only touch fist and weapon",
                "Als Vampir behältst du deine ganze Heldenkraft – Tag und Nacht wirken nur auf Faust und Waffe");
        text.add("gui.kingdomsatwar.character.vampire.day", "Day: fist and weapon 25 % weaker", "Tag: Faust und Waffe 25 % schwächer");
        text.add("gui.kingdomsatwar.character.vampire.night", "Night: fist and weapon 25 % stronger", "Nacht: Faust und Waffe 25 % stärker");
        text.add("gui.kingdomsatwar.character.vampire.blood", "Blood: +%s damage", "Blut: +%s Schaden");
        // der Vampir, die Blutphiole und der Sarg
        text.add("item.kingdomsatwar.blood_vial", "Blood Vial", "Blutphiole");
        text.add("lore.kingdomsatwar.blood_vial.1", "Vampires: +3 blood and two hearts", "Vampire: +3 Blut und zwei Herzen");
        text.add("lore.kingdomsatwar.blood_vial.2", "Anyone else: nausea and hunger", "Alle anderen: Übelkeit und Hunger");
        text.add("block.kingdomsatwar.coffin", "Coffin", "Sarg");
        text.add("lore.kingdomsatwar.coffin.1", "A vampire sleeps through the day in it", "Ein Vampir verschläft darin den Tag");
        text.add("lore.kingdomsatwar.coffin.2", "Becomes the vampire's respawn point", "Wird zum Wiedereinstiegspunkt des Vampirs");
        text.add("block.kingdomsatwar.coffin.no_sleep", "The night calls – a vampire finds no rest now.",
                "Die Nacht ruft – jetzt findet ein Vampir keine Ruhe.");
        text.add("block.kingdomsatwar.coffin.not_vampire", "Only a vampire finds rest in a coffin.", "Nur ein Vampir findet in einem Sarg Ruhe.");
        text.add("block.kingdomsatwar.coffin.sleeper", "%s sleeps in this coffin – come back after dusk.",
                "%s schläft in diesem Sarg – komm nach der Dämmerung wieder.");
        // die Fledermausgestalt (2.1.1)
        text.add("key.kingdomsatwar.bat_form", "Bat form (vampires)", "Fledermausgestalt (Vampire)");
        text.add("vampire.kingdomsatwar.bat_hint", "Press %s to take the shape of a bat – it costs blood, and the sun brings you down.",
                "Mit %s nimmst du die Gestalt einer Fledermaus an – das kostet Blut, und die Sonne holt dich herunter.");
        text.add("hud.kingdomsatwar.vampire.bat", "Bat form · blood carries you %s", "Fledermaus · das Blut trägt dich noch %s");
        text.add("hud.kingdomsatwar.vampire.bat_free", "Bat form", "Fledermausgestalt");
        text.add("message.kingdomsatwar.bat.not_vampire", "Only a vampire can take the shape of a bat.",
                "Nur ein Vampir kann die Gestalt einer Fledermaus annehmen.");
        text.add("message.kingdomsatwar.bat.no_blood", "Too little blood – kill to drink.", "Zu wenig Blut – töte, um zu trinken.");
        text.add("message.kingdomsatwar.bat.sun", "Not in the sunlight!", "Nicht im Sonnenlicht!");
        text.add("message.kingdomsatwar.bat.water", "Bats don't swim.", "Fledermäuse schwimmen nicht.");
        text.add("message.kingdomsatwar.bat.riding", "Not while riding.", "Nicht, solange du reitest.");
        text.add("message.kingdomsatwar.bat.no_ability", "A bat has no hero abilities.", "Eine Fledermaus hat keine Heldenfähigkeiten.");
        text.add("message.kingdomsatwar.bat.gathering", "Your shape is still gathering …", "Deine Gestalt sammelt sich noch …");
        text.add("message.kingdomsatwar.bat.forced.sun", "The sun forces you back into your own shape!",
                "Die Sonne zwingt dich in deine Gestalt zurück!");
        text.add("message.kingdomsatwar.bat.forced.blood", "Your blood is spent – you fall back into your own shape.",
                "Dein Blut ist verbraucht – du fällst in deine Gestalt zurück.");
        text.add("message.kingdomsatwar.bat.forced.hit", "Struck – the bat shape breaks!", "Getroffen – die Fledermausgestalt zerbricht!");
        text.add("message.kingdomsatwar.bat.forced.water", "The water washes the bat shape away.", "Das Wasser spült die Fledermausgestalt fort.");
        // Handel unter Vampiren, Dörfer der Menschen und der Vampire (2.1)
        text.add("entity.kingdomsatwar.vampire.trader", "Night Wanderer", "Nachtwandler");
        text.add("message.kingdomsatwar.vampire.hunting", "%s is on the hunt – no trading now.", "%s ist auf der Jagd – jetzt wird nicht gehandelt.");
        text.add("message.kingdomsatwar.villager.vampire", "%s backs away: “A vampire! Guards!”", "%s weicht zurück: „Ein Vampir! Wachen!“");
        text.add("message.kingdomsatwar.villager.human", "%s eyes you hungrily: “We do not deal with mortals.”",
                "%s mustert dich hungrig: „Mit Sterblichen handeln wir nicht.“");
        text.add("message.kingdomsatwar.villager.alarm_vampire", "%s screams: “A vampire!”", "%s schreit: „Ein Vampir!“");
        text.add("message.kingdomsatwar.villager.alarm_human", "%s hisses: “A mortal …”", "%s zischt: „Ein Sterblicher …“");
        text.add("message.kingdomsatwar.herald.vampire", "%s: “No quests for your kind, bloodsucker.”",
                "%s: „Für deinesgleichen gibt es hier keine Aufträge, Blutsauger.“");
        text.add("message.kingdomsatwar.merchant.vampire", "%s: “Keep away from me, creature of the night!”",
                "%s: „Bleib mir vom Leib, Kreatur der Nacht!“");
    }
}
