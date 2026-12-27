package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Übersetzungen der Magie (Aetherit-Stab, Zauber, Zaubertafeln, Zauberkreis, Magietisch, Erzmagier und ihre Türme) –
 * Englisch und Deutsch.
 */
final class MagicLang {
    private MagicLang() {}

    static void register(EconomyLang.Text t) {
        staff(t);
        spells(t);
        tablets(t);
        wheel(t);
        table(t);
        mages(t);
        books(t);
    }

    private static void staff(EconomyLang.Text t) {
        t.add("item.kingdomsatwar.aetherit_staff", "Aetherit Staff", "Aetherit-Stab");
        t.add("lore.kingdomsatwar.aetherit_staff.1", "Right-click: cast · hold: charge", "Rechtsklick: zaubern · halten: aufladen");
        t.add("lore.kingdomsatwar.aetherit_staff.2", "Learns new spells at the Magic Table", "Lernt neue Zauber am Magietisch");
        t.add("lore.kingdomsatwar.aetherit_staff.3", "Indestructible – grows stronger with its mastery",
                "Unzerstörbar – wird mit seiner Meisterschaft stärker");
        t.add("item.kingdomsatwar.aether_core", "Aether Core", "Aetherkern");
        t.add("lore.kingdomsatwar.aether_core.1", "The heart of an Aetherit Staff", "Das Herz eines Aetherit-Stabs");
        t.add("lore.kingdomsatwar.aether_core.2", "Aetherit and Wisp Dust around Draconium", "Aetherit und Irrlichtstaub um Draconium");
        t.add("tooltip.kingdomsatwar.staff.rank", "Mastery: %s (%s%% power)", "Meisterschaft: %s (%s %% Kraft)");
        t.add("tooltip.kingdomsatwar.staff.level", "Level %s – %s (%s%% power)", "Stufe %s – %s (%s %% Kraft)");
        t.add("tooltip.kingdomsatwar.staff.progress", "%s / %s experience until level %s (%s)", "%s / %s Erfahrung bis Stufe %s (%s)");
        t.add("tooltip.kingdomsatwar.staff.mastered", "Highest level reached (%s experience)", "Höchste Stufe erreicht (%s Erfahrung)");
        t.add("tooltip.kingdomsatwar.staff.mana", "Mana: %1$s · %3$s costs %2$s", "Mana: %1$s · %3$s kostet %2$s");
        t.add("message.kingdomsatwar.mana.empty", "Not enough mana (needs %s, you have %s)", "Nicht genug Mana (braucht %s, du hast %s)");
        t.add("tooltip.kingdomsatwar.staff.charge", "Hold to charge: up to +50% power", "Halten zum Aufladen: bis zu +50 % Kraft");
        t.add("staff.kingdomsatwar.rank.apprentice", "Apprentice", "Lehrling");
        t.add("staff.kingdomsatwar.rank.adept", "Adept", "Adept");
        t.add("staff.kingdomsatwar.rank.mage", "Mage", "Magier");
        t.add("staff.kingdomsatwar.rank.magister", "Magister", "Magister");
        t.add("staff.kingdomsatwar.rank.archmage", "Archmage", "Erzmagier");
        t.add("staff.kingdomsatwar.rank.aetherlord", "Aether Lord", "Aetherfürst");
        t.add("staff.kingdomsatwar.rank_up", "Your Aetherit Staff has reached level %s: %s – its spells grow stronger!",
                "Dein Aetherit-Stab hat Stufe %s erreicht: %s – seine Zauber werden stärker!");
        t.add("staff.kingdomsatwar.renewed",
                "Your staff starts anew. From now on it only learns by fighting and healing: %s experience per hit on a mob, %s for its death, %s per creature healed.",
                "Dein Zauberstab fängt von vorn an. Er lernt jetzt nur noch im Kampf und beim Heilen: %s Erfahrung je Treffer auf einen Mob, %s für seinen Tod, %s je Geheiltem.");
        t.add("tooltip.kingdomsatwar.staff.learns", "Learns: hit +%s · kill +%s · healing +%s", "Lernt: Treffer +%s · Tod +%s · Heilen +%s");
        t.add("staff.kingdomsatwar.rank_up.overlay", "Staff level %s: %s", "Stab-Stufe %s: %s");
        t.add("entity.kingdomsatwar.spell_fx", "Spell Effect", "Zauberwirkung");
        t.add("entity.kingdomsatwar.spell_projectile", "Spell Projectile", "Zaubergeschoss");
        t.add("tooltip.kingdomsatwar.staff.spells", "Spells:", "Zauber:");
        t.add("tooltip.kingdomsatwar.staff.wheel", "Hold %s: spell circle", "%s halten: Zauberkreis");
        t.add("lore.kingdomsatwar.old_rune.1", "Ancient – inscribe it at the Magic Table like a spell tablet",
                "Uralt – am Magietisch wie eine Zaubertafel einschreiben");
        t.add("item.kingdomsatwar.fire_rune", "Fire Rune", "Feuerrune");
        t.add("item.kingdomsatwar.ice_rune", "Ice Rune", "Eisrune");
        t.add("item.kingdomsatwar.lightning_rune", "Lightning Rune", "Blitzrune");
        t.add("item.kingdomsatwar.nature_rune", "Nature Rune", "Naturrune");
        t.add("item.kingdomsatwar.earth_rune", "Earth Rune", "Erdrune");
        t.add("item.kingdomsatwar.water_rune", "Water Rune", "Wasserrune");
    }

    private static void spell(EconomyLang.Text t, String id, String nameEn, String nameDe, String descEn, String descDe,
            String level2En, String level2De, String level3En, String level3De) {
        String key = "spell.kingdomsatwar." + id;
        t.add(key, nameEn, nameDe);
        t.add(key + ".description", descEn, descDe);
        t.add(key + ".level2", level2En, level2De);
        t.add(key + ".level3", level3En, level3De);
    }

    private static void spells(EconomyLang.Text t) {
        spell(t, "aether_bolt", "Aether Bolt", "Aether-Blitz",
                "A beam of pure magic strikes the target you aim at.", "Ein Strahl reiner Magie trifft das anvisierte Ziel.",
                "More damage, greater reach", "Mehr Schaden, größere Reichweite",
                "Leaps to a second enemy", "Springt auf einen zweiten Feind über");
        spell(t, "fire", "Firebolt", "Feuerblitz",
                "Hurls a ball of living flame that sets enemies ablaze – but never your castle.",
                "Schleudert einen Ball aus lebendigen Flammen, der Feinde in Brand setzt – aber nie die eigene Burg.",
                "Three firebolts in a fan", "Drei Feuerblitze im Fächer",
                "A phoenix flies between them, and they burst into a cloud of flame",
                "Zwischen ihnen fliegt ein Phönix, und sie zerbersten in einer Feuerwolke");
        spell(t, "ice", "Frost Breath", "Frosthauch",
                "A breath of frost slows and chills enemies and turns water to ice.",
                "Ein Hauch aus Frost verlangsamt und unterkühlt Feinde und friert Wasser zu Eis.",
                "Colder and farther", "Kälter und weiter",
                "Freezes enemies solid", "Friert Feinde fest");
        spell(t, "lightning", "Lightning Strike", "Blitzschlag",
                "Calls down lightning where you aim.", "Ruft einen Blitz an die anvisierte Stelle.",
                "Leaps to two more enemies", "Springt auf zwei weitere Feinde über",
                "Chain lightning: up to four enemies", "Kettenblitz: bis zu vier weitere Feinde");
        spell(t, "nature", "Healing Bloom", "Heilende Blüte",
                "Instantly heals you and your allies nearby, keeps healing them for a while and makes plants sprout.",
                "Heilt dich und Verbündete in der Nähe sofort, heilt sie eine Weile weiter und lässt Pflanzen sprießen.",
                "Adds a protective barrier", "Dazu ein schützender Schild",
                "Roots seize nearby enemies", "Wurzeln packen Feinde in der Nähe");
        spell(t, "earth", "Earthquake", "Erdstoß",
                "The ground bursts open and hurls nearby enemies away.",
                "Der Boden bricht auf und schleudert Feinde in der Nähe von dir.",
                "Stronger and wider", "Stärker und weiter",
                "Rock spikes make enemies stagger", "Felsdornen lassen Feinde taumeln");
        spell(t, "water", "Tidal Wave", "Woge",
                "A wave pushes everything back, puts out fires and lets you breathe underwater.",
                "Eine Woge drängt alles zurück, löscht Feuer und lässt dich unter Wasser atmen.",
                "Also heals you", "Heilt dich dabei",
                "Water shield: you take less damage", "Wasserschild: du nimmst weniger Schaden");
    }

    private static void tablets(EconomyLang.Text t) {
        t.add("item.kingdomsatwar.fire_spell_tablet", "Fire Spell Tablet", "Zaubertafel des Feuers");
        t.add("item.kingdomsatwar.ice_spell_tablet", "Ice Spell Tablet", "Zaubertafel des Eises");
        t.add("item.kingdomsatwar.lightning_spell_tablet", "Lightning Spell Tablet", "Zaubertafel des Blitzes");
        t.add("item.kingdomsatwar.nature_spell_tablet", "Nature Spell Tablet", "Zaubertafel der Natur");
        t.add("item.kingdomsatwar.earth_spell_tablet", "Earth Spell Tablet", "Zaubertafel der Erde");
        t.add("item.kingdomsatwar.water_spell_tablet", "Water Spell Tablet", "Zaubertafel des Wassers");
        t.add("tooltip.kingdomsatwar.spell_tablet.use", "Inscribe it into an Aetherit Staff at the Magic Table",
                "Am Magietisch in einen Aetherit-Stab einschreiben");
    }

    private static void wheel(EconomyLang.Text t) {
        t.add("key.category.kingdomsatwar.magic", "Kingdoms at War: Magic", "Kingdoms at War: Magie");
        t.add("key.kingdomsatwar.spell_wheel", "Spell Circle (hold)", "Zauberkreis (halten)");
        t.add("gui.kingdomsatwar.spell_wheel", "Spell Circle", "Zauberkreis");
        t.add("gui.kingdomsatwar.spell_wheel.hint_hold", "Release to choose · 1–7 · Right-click: cancel",
                "Loslassen: wählen · 1–7 · Rechtsklick: abbrechen");
        t.add("gui.kingdomsatwar.spell_wheel.hint_click", "Click a spell · Esc: cancel", "Zauber anklicken · Esc: abbrechen");
        t.add("gui.kingdomsatwar.spell_wheel.level", "Level %s", "Stufe %s");
        t.add("gui.kingdomsatwar.spell_wheel.locked", "Not learned yet", "Noch nicht gelernt");
        t.add("gui.kingdomsatwar.spell_wheel.learn",
                "Defeat the archmage of this element in his tower and inscribe his spell tablet at the Magic Table.",
                "Besiege den Erzmagier dieses Elements in seinem Turm und schreibe seine Zaubertafel am Magietisch ein.");
        t.add("gui.kingdomsatwar.spell_wheel.learn_short", "Defeat the archmage, inscribe his tablet",
                "Erzmagier besiegen, seine Tafel einschreiben");
        // kurz für die Mitte des Zauberkreises (die ganze Beschreibung steht am Stab und am Magietisch)
        String[][] shorts = {
                {"aether_bolt", "A bolt of pure magic at your target", "Ein Strahl reiner Magie aufs Ziel"},
                {"earth", "The ground bursts and hurls foes away", "Der Boden bricht auf, Feinde fliegen"},
                {"fire", "A fireball sets foes ablaze", "Ein Flammenball setzt Feinde in Brand"},
                {"ice", "Frost slows foes and freezes water", "Frost bremst Feinde, friert Wasser"},
                {"lightning", "Lightning strikes your target", "Ein Blitz schlägt am Ziel ein"},
                {"nature", "Heals you and allies, plants sprout", "Heilt dich und Verbündete, Pflanzen sprießen"},
                {"water", "A wave pushes back and douses fire", "Eine Woge drängt zurück, löscht Feuer"}};
        for (String[] s : shorts) {
            t.add("spell.kingdomsatwar." + s[0] + ".short", s[1], s[2]);
        }
        t.add("gui.kingdomsatwar.spell_wheel.cooldown", "Recharging: %s s", "Lädt: %s s");
        t.add("gui.kingdomsatwar.spell_wheel.ready", "Ready", "Bereit");
    }

    private static void table(EconomyLang.Text t) {
        t.add("block.kingdomsatwar.magic_table", "Magic Table", "Magietisch");
        t.add("lore.kingdomsatwar.magic_table.1", "Inscribes spell tablets into an Aetherit Staff",
                "Schreibt Zaubertafeln in einen Aetherit-Stab ein");
        t.add("lore.kingdomsatwar.magic_table.2", "Without a tablet: strengthens the Aether Bolt", "Ohne Tafel: stärkt den Aether-Blitz");
        t.add("container.kingdomsatwar.magic_table", "Magic Table", "Magietisch");
        t.add("gui.kingdomsatwar.magic_table.tablet", "Spell tablet", "Zaubertafel");
        t.add("gui.kingdomsatwar.magic_table.catalyst", "Aetherit", "Aetherit");
        t.add("gui.kingdomsatwar.magic_table.inscribe", "Inscribe", "Einschreiben");
        t.add("gui.kingdomsatwar.magic_table.learn", "The staff learns this spell", "Der Stab lernt diesen Zauber");
        t.add("gui.kingdomsatwar.magic_table.status.no_staff", "Place an Aetherit Staff in the centre of the circle.",
                "Lege einen Aetherit-Stab in die Mitte des Kreises.");
        t.add("gui.kingdomsatwar.magic_table.status.max_level", "This spell has already reached its highest level.",
                "Dieser Zauber hat schon die höchste Stufe.");
        t.add("gui.kingdomsatwar.magic_table.status.need_aetherit", "Not enough Aetherit", "Zu wenig Aetherit");
        t.add("gui.kingdomsatwar.magic_table.status.need_experience", "Not enough experience levels", "Zu wenige Erfahrungsstufen");
        t.add("gui.kingdomsatwar.magic_table.status.ready", "Ready", "Bereit");
    }

    private static void mage(EconomyLang.Text t, String element, String name, String titleEn, String titleDe, String phase2En,
            String phase2De, String phase3En, String phase3De) {
        t.add("entity.kingdomsatwar." + element + "_mage", name, name);
        t.add("item.kingdomsatwar." + element + "_mage_spawn_egg", name + " Spawn Egg", name + "-Spawn-Ei");
        t.add("boss.kingdomsatwar.mage_" + element, name + ", " + titleEn, name + ", " + titleDe);
        t.add("boss.kingdomsatwar.mage_" + element + ".title", titleEn, titleDe);
        t.add("boss.kingdomsatwar.mage_" + element + ".phase2", phase2En, phase2De);
        t.add("boss.kingdomsatwar.mage_" + element + ".phase3", phase3En, phase3De);
    }

    private static void mages(EconomyLang.Text t) {
        mage(t, "fire", "Ignatius", "Archmage of Flames", "Erzmagier der Flammen",
                "»You will burn!«", "»Ihr werdet brennen!«", "»Feel the wrath of the flames!«", "»Spürt den Zorn der Flammen!«");
        mage(t, "ice", "Isolde", "Archmage of Frost", "Erzmagierin des Frosts",
                "»Your blood shall freeze.«", "»Euer Blut soll gefrieren.«", "»The eternal winter awakens!«", "»Der ewige Winter erwacht!«");
        mage(t, "lightning", "Fulgor", "Archmage of Storms", "Erzmagier der Stürme",
                "»Hear the thunder!«", "»Hört den Donner!«", "»The storm obeys me!«", "»Der Sturm gehorcht mir!«");
        mage(t, "nature", "Sylvana", "Archmage of the Wilds", "Erzmagierin der Wildnis",
                "»The forest does not forget.«", "»Der Wald vergisst nicht.«", "»Root and thorn, take them!«", "»Wurzel und Dorn, holt sie!«");
        mage(t, "earth", "Gorvan", "Archmage of Stone", "Erzmagier des Gesteins",
                "»The mountain does not yield.«", "»Der Berg weicht nicht.«", "»Let the earth tremble!«", "»Die Erde soll beben!«");
        mage(t, "water", "Marena", "Archmage of the Tides", "Erzmagierin der Gezeiten",
                "»The tide is turning.«", "»Die Flut wendet sich.«", "»Sink into the deep!«", "»Versinkt in der Tiefe!«");
        t.add("entity.kingdomsatwar.mage_image", "Mirror Image", "Spiegelbild");
        t.add("entity.kingdomsatwar.magic_missile", "Magic Missile", "Magisches Geschoss");
        t.add("boss.kingdomsatwar.mage.defeated", "%s has been defeated. The spell tablet is yours.",
                "%s ist besiegt. Die Zaubertafel gehört dir.");
    }

    private static void book(EconomyLang.Text t, String element, String titleEn, String titleDe, String[] en, String[] de) {
        String key = "book.kingdomsatwar.mage_notes." + element;
        t.add(key + ".title", titleEn, titleDe);
        for (int i = 0; i < en.length; i++) {
            t.add(key + ".page" + (i + 1), en[i], de[i]);
        }
    }

    /** Fünfte Seite der Aufzeichnungen: die Meisterzauber und die besondere Fähigkeit des Erzmagiers. */
    private static void signatures(EconomyLang.Text t) {
        signature(t, "fire",
                "My phoenixes hunt you through the hall and burst into fire where they strike. Glowing circles beneath your feet "
                        + "become pillars of flame – leave them!\n\nWhoever comes too close to me catches fire.",
                "Meine Phönixe jagen dich durch den Saal und zerbersten in Flammen, wo sie treffen. Glühende Kreise unter deinen "
                        + "Füßen werden zu Feuersäulen – verlass sie!\n\nWer mir zu nahe kommt, fängt Feuer.");
        signature(t, "ice",
                "I hurl fans of frost lances. Whoever lingers in my circle freezes in a prison of ice and is struck when it "
                        + "shatters.\n\nA wreath of ice blades shields me – break it, it grows back.",
                "Ich schleudere Fächer aus Frostlanzen. Wer in meinem Kreis verweilt, erstarrt in einem Kerker aus Eis und wird "
                        + "getroffen, wenn er zerspringt.\n\nEin Kranz aus Eisklingen schützt mich – zerbrich ihn, er wächst nach.");
        signature(t, "lightning",
                "Ball lightning circles me before it strikes. My lightning beam holds you as long as I can see you – break my "
                        + "line of sight.\n\nStrike me up close and you will feel the charge.",
                "Kugelblitze kreisen um mich, ehe sie zuschlagen. Mein Blitzstrahl hält dich, solange ich dich sehe – brich die "
                        + "Sichtlinie.\n\nTriffst du mich aus der Nähe, spürst du die Ladung.");
        signature(t, "nature",
                "Thorned vines burst from my circles. My poison bloom breathes spores – and feeds me while it blossoms; stay far "
                        + "from it.\n\nLeave me be for a while and I heal.",
                "Dornenranken brechen aus meinen Kreisen. Meine Giftblüte atmet Sporen – und nährt mich, solange sie blüht; "
                        + "bleib ihr fern.\n\nLässt man mich eine Weile in Ruhe, heile ich.");
        signature(t, "earth",
                "Stone spikes break from the ground in a line towards you – step aside. From my circle a fist of rock hurls you "
                        + "into the air.\n\nMy skin is stone: your blows hit me only weakly.",
                "Felsspitzen brechen in einer Linie zu dir aus dem Boden – tritt zur Seite. Aus meinem Kreis schleudert dich eine "
                        + "Faust aus Fels in die Luft.\n\nMeine Haut ist Stein: Deine Hiebe treffen mich nur schwach.");
        signature(t, "water",
                "My tidal wave rolls through the hall and sweeps you away. Whoever stays in my circle is lifted in a bubble and "
                        + "gasps for air.\n\nArrows often glide off my shell of water.",
                "Meine Flutwelle rollt durch den Saal und reißt dich mit. Wer in meinem Kreis bleibt, wird in einer Blase "
                        + "emporgehoben und ringt nach Luft.\n\nPfeile gleiten oft an meiner Hülle aus Wasser ab.");
    }

    private static void signature(EconomyLang.Text t, String element, String en, String de) {
        t.add("book.kingdomsatwar.mage_notes." + element + ".page5", en, de);
    }

    /** Sechste Seite: das Heilritual (alle) und die zweite Gabe des Erzmagiers. */
    private static void gifts(EconomyLang.Text t) {
        String renewEn = "When my strength wanes, I gather life force in a circle of runes. Strike me hard and the ritual breaks – then I "
                + "stagger, and your blows hit deeper.";
        String renewDe = "Schwindet meine Kraft, sammle ich Lebenskraft in einem Kreis aus Runen. Schlag hart zu, dann zerbricht das "
                + "Ritual – ich taumle, und deine Hiebe treffen tiefer.";
        gift(t, "fire", renewEn + "\n\nAnd should you strike me down: the phoenix within me burns once more. From the ashes I rise again.",
                renewDe + "\n\nUnd streckst du mich nieder: Der Phönix in mir brennt noch einmal. Aus der Asche erhebe ich mich wieder.");
        gift(t, "ice", renewEn + "\n\nWhen death draws near, I wrap myself in eternal ice and heal within. Shatter the cocoon quickly!",
                renewDe + "\n\nNaht der Tod, hülle ich mich in ewiges Eis und heile darin. Zerschlag den Kokon schnell!");
        gift(t, "lightning", renewEn + "\n\nIn the fury of the storm I call lightning down upon myself. It strengthens me – and its charge "
                        + "strikes all who stand too close.",
                renewDe + "\n\nIm Zorn des Sturms rufe ich den Blitz auf mich selbst herab. Er stärkt mich – und seine Ladung trifft "
                        + "alle, die zu nah stehen.");
        gift(t, "nature", renewEn + "\n\nMy skin bears thorns: whoever strikes me with a blade pricks himself and is poisoned.",
                renewDe + "\n\nMeine Haut trägt Dornen: Wer mich mit der Klinge trifft, sticht sich und wird vergiftet.");
        gift(t, "earth", renewEn + "\n\nThe earth feels every footstep. Whoever shoots at me from afar is seized by a fist of stone.",
                renewDe + "\n\nDie Erde spürt jeden Schritt. Wer mich aus der Ferne beschießt, den packt eine Faust aus Stein.");
        gift(t, "water", renewEn + "\n\nCrowd me, and the tide answers: a wave washes all of you away.",
                renewDe + "\n\nBedrängt mich, und die Flut antwortet: Eine Welle spült euch alle fort.");
        // Meldungen im Kampf
        t.add("boss.kingdomsatwar.mage.renew", "%s gathers life force – break the ritual!", "%s sammelt Lebenskraft – brich das Ritual!");
        t.add("boss.kingdomsatwar.mage.renew_broken", "The ritual shatters – %s staggers!", "Das Ritual zerbricht – %s taumelt!");
        t.add("boss.kingdomsatwar.mage.rebirth_burn", "Ignatius burns – but the flames do not die out …",
                "Ignatius verbrennt – doch die Flammen erlöschen nicht …");
        t.add("boss.kingdomsatwar.mage.rebirth", "Ignatius rises from the ashes!", "Ignatius erhebt sich aus der Asche!");
        t.add("boss.kingdomsatwar.mage.cocoon", "%s seals herself in eternal ice – shatter the cocoon!",
                "%s hüllt sich in ewiges Eis – zerschlag den Kokon!");
        t.add("boss.kingdomsatwar.mage.cocoon_broken", "The cocoon shatters – %s is defenceless!", "Der Kokon zerspringt – %s ist schutzlos!");
        t.add("boss.kingdomsatwar.mage.cocoon_free", "Isolde breaks free from the ice!", "Isolde bricht aus dem Eis hervor!");
        t.add("boss.kingdomsatwar.mage.earthward", "The earth senses you – a fist of stone rises beneath you!",
                "Die Erde spürt dich – unter dir bricht eine Steinfaust hervor!");
    }

    private static void gift(EconomyLang.Text t, String element, String en, String de) {
        t.add("book.kingdomsatwar.mage_notes." + element + ".page6", en, de);
    }

    /** Die Aufzeichnungen der Erzmagier auf den Lesepulten ihrer Bibliotheken – mit Hinweisen für den Kampf. */
    private static void books(EconomyLang.Text t) {
        signatures(t);
        gifts(t);
        String hintEn = "My missiles follow you, yet a bold strike sends them back. My rune shield breaks after a few blows, my mirror "
                + "images after a single one.";
        String hintDe = "Meine Geschosse folgen dir, doch ein beherzter Schlag wirft sie zurück. Mein Runenschild bricht nach einigen "
                + "Hieben, meine Spiegelbilder schon nach einem.";
        book(t, "fire", "Notes of Ignatius", "Aufzeichnungen des Ignatius", new String[] {
                "Notes of Ignatius, Archmage of Flames.\n\nI raised this tower on black stone, far from forest and grass – fire tolerates "
                        + "no neighbours.",
                "The fire spell tablet rests in my sanctum. Whoever writes it into an Aetherit staff hurls firebolts that set foes "
                        + "ablaze – but never one's own roof.",
                hintEn,
                "When the sky glows, I call down meteors. Watch for the rings of smoke on the ground and never stand still.\n\nFire "
                        + "does not burn me."}, new String[] {
                "Aufzeichnungen des Ignatius, Erzmagier der Flammen.\n\nDiesen Turm habe ich auf schwarzem Stein errichtet, fern von Wald "
                        + "und Gras – das Feuer duldet keine Nachbarn.",
                "Die Zaubertafel des Feuers ruht in meinem Sanktum. Wer sie in einen Aetherit-Stab schreibt, schleudert Feuerblitze, die "
                        + "Feinde entzünden – doch nie das eigene Dach.",
                hintDe,
                "Glüht der Himmel, rufe ich Meteore herab. Achte auf die Kreise aus Rauch am Boden und bleib nie stehen.\n\nFeuer "
                        + "brennt mich nicht."});
        book(t, "ice", "Notes of Isolde", "Aufzeichnungen der Isolde", new String[] {
                "Notes of Isolde, Archmage of Frost.\n\nIn the eternal snow the air is clear and still. Here I can hear the ice grow.",
                "The frost spell tablet teaches Frost Breath: it slows foes, freezes them solid and turns water into ice. I keep it "
                        + "in my sanctum.",
                hintEn,
                "When I call the blizzard, icicles fall from above. A ring on the ground shows where they strike. Keep moving, or you "
                        + "will freeze.\n\nCold does not harm me."}, new String[] {
                "Aufzeichnungen der Isolde, Erzmagierin des Frosts.\n\nIm ewigen Schnee ist die Luft klar und still. Hier höre ich "
                        + "das Eis wachsen.",
                "Die Zaubertafel des Frosts lehrt den Frosthauch: Er verlangsamt Feinde, lässt sie erstarren und legt Wasser in Eis. "
                        + "Ich hüte sie in meinem Sanktum.",
                hintDe,
                "Rufe ich den Blizzard, fallen Eiszapfen aus der Höhe. Ein Kreis am Boden zeigt, wo sie treffen. Bleib in Bewegung, "
                        + "sonst gefrierst du.\n\nKälte schadet mir nicht."});
        book(t, "lightning", "Notes of Fulgor", "Aufzeichnungen des Fulgor", new String[] {
                "Notes of Fulgor, Archmage of Storms.\n\nOn the windy heights lightning strikes most gladly. My tower wears copper so "
                        + "that it listens to me.",
                "The storm spell tablet calls lightning to any spot you aim at. At higher levels the bolt leaps from foe to foe.",
                hintEn,
                "In my thunderstorm every strike is heralded by crackling sparks. Where they circle, it is about to crash.\n\n"
                        + "Lightning does not hurt me."}, new String[] {
                "Aufzeichnungen des Fulgor, Erzmagier der Stürme.\n\nAuf den windigen Höhen schlägt der Blitz am liebsten ein. Mein "
                        + "Turm trägt Kupfer, damit er mir zuhört.",
                "Die Zaubertafel der Stürme ruft Blitze an jede Stelle, die du anvisierst. In höheren Stufen springt der Blitz von "
                        + "Feind zu Feind.",
                hintDe,
                "Im Gewittersturm kündigt sich jeder Einschlag mit knisternden Funken an. Wo sie kreisen, kracht es gleich.\n\n"
                        + "Blitze treffen mich nicht."});
        book(t, "nature", "Notes of Sylvana", "Aufzeichnungen der Sylvana", new String[] {
                "Notes of Sylvana, Archmage of the Wilds.\n\nThe trees around my tower are older than any kingdom. They whisper to me "
                        + "who is coming.",
                "The wild spell tablet makes a healing bloom open: it heals you and your companions and lets plants sprout.",
                hintEn,
                "In my overgrowth vinelings burst from the ground and thorns hold you fast while I heal. Strike the vinelings "
                        + "quickly, or they will surround you."}, new String[] {
                "Aufzeichnungen der Sylvana, Erzmagierin der Wildnis.\n\nDie Bäume um meinen Turm sind älter als jedes Königreich. "
                        + "Sie flüstern mir zu, wer kommt.",
                "Die Zaubertafel der Wildnis lässt eine heilende Blüte erblühen: Sie heilt dich und deine Gefährten und lässt "
                        + "Pflanzen sprießen.",
                hintDe,
                "Im Wildwuchs brechen Ranklinge aus dem Boden, und Dornen halten dich fest, während ich heile. Schlag die Ranklinge "
                        + "rasch, sonst umringen sie dich."});
        book(t, "earth", "Notes of Gorvan", "Aufzeichnungen des Gorvan", new String[] {
                "Notes of Gorvan, Archmage of Stone.\n\nStone is patient. My tower of tuff will still stand when the castles of kings "
                        + "have crumbled to dust.",
                "The stone spell tablet teaches Earthquake: the ground bursts open and hurls foes away from you. I keep it in my "
                        + "sanctum.",
                hintEn,
                "In my rockquake I hurl boulders at you, and at the end the whole hall shakes. Keep your distance when rings of dust "
                        + "gather around me."}, new String[] {
                "Aufzeichnungen des Gorvan, Erzmagier des Gesteins.\n\nStein ist geduldig. Mein Turm aus Tuff steht noch, wenn die "
                        + "Burgen der Könige längst zu Staub zerfallen sind.",
                "Die Zaubertafel des Gesteins lehrt den Erdstoß: Der Boden bricht auf und schleudert Feinde von dir. Ich verwahre sie "
                        + "in meinem Sanktum.",
                hintDe,
                "Im Felsbeben werfe ich Brocken nach dir, und zum Schluss bebt der ganze Saal. Halte Abstand, wenn sich Staubringe um "
                        + "mich ziehen."});
        book(t, "water", "Notes of Marena", "Aufzeichnungen der Marena", new String[] {
                "Notes of Marena, Archmage of the Tides.\n\nOn the shore I hear the sea breathe. It comes and goes – and takes what "
                        + "it will.",
                "The tide spell tablet calls a wave: it pushes everything back, puts out fires and lets you breathe underwater.",
                hintEn,
                "In my maelstrom the whirl drags you towards me. Fight the pull and get away before the fountain bursts up in the "
                        + "middle."}, new String[] {
                "Aufzeichnungen der Marena, Erzmagierin der Gezeiten.\n\nAm Ufer höre ich das Meer atmen. Es kommt und geht – und "
                        + "nimmt mit, was es will.",
                "Die Zaubertafel der Gezeiten ruft eine Woge: Sie drängt alles zurück, löscht Feuer und lässt dich unter Wasser atmen.",
                hintDe,
                "Im Mahlstrom zieht dich der Wirbel zu mir. Stemm dich gegen den Sog und weiche, ehe in der Mitte die Fontäne "
                        + "emporschießt."});
    }
}
