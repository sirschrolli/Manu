"""
Texte für die Erzählerstimme (Intro und Kapitel der Geschichte) und die Soldaten-Sprachzeilen.

Jede Zeile hat den angezeigten Text ("de"/"en") und – nur wo nötig – eine abweichende Schreibweise für die
Sprachsynthese ("de_tts"/"en_tts"), z. B. um die Aussprache zu verbessern. "style" beschreibt dem Sprachmodell, wie der
Erzähler die Zeile spricht (Englisch, seit 1.0 Beta 17).

Dieselben Texte stehen in src/main/java/.../datagen/NarrationTexts.java (Untertitel, erzeugt mit write_texts.py) – ob beide
übereinstimmen, prüft tools/audio/check_texts.py.

Die Geschichte (seit 1.0 Beta 17 mit einem Grund, die Drachen zu bezwingen): Sechs Drachen haben Nyxar, den Schattendrachen,
eingesperrt und das Siegel in ihren Herzen getragen. Doch die Dunkelheit sickerte hindurch, machte aus den Hütern Bestien und
lässt das Siegel zerfallen. Bricht es von selbst, verschlingt die Schattenwelt alles auf einmal. Also befreit der Spieler die
Drachen von ihrer Last, öffnet das Tor mit eigener Hand und beendet, was sie begannen. Danach führt das Herz der Schatten weiter:
in die Leere zum Zerbrochenen König, dem letzten König einer verschlungenen Welt, in den Abgrund zum Weltenfresser und zuletzt zum
Schöpfer selbst.
"""
from __future__ import annotations

# ---------------------------------------------------------------------------
# Erzähl-Intro „Das Siegel“ (10 Zeilen). Pause = Sekunden Stille NACH der Zeile (vor dem Ausrichten
# auf den Takt der Musik). "section" = Musikabschnitt, zu dem die Zeile gehört (die Namen sind die der
# Musik: world = die Schatten und Nyxar, dragons = die sechs Drachen und das Siegel, wonder = das Siegel zerfällt,
# knights = der Weg und das Königreich, finale = der Titel).
# "slow" = zusätzlicher Faktor für das Sprechtempo (größer = langsamer, feierlicher).
# ---------------------------------------------------------------------------
NARRATION = [
    dict(section="world", pause=1.0, slow=1.06, style="hushed, slow and mysterious, like the first words of an ancient legend",
         de="Bevor es Könige gab, gab es das Licht … und den Schatten.",
         en="Before there were kings, there was light … and there was shadow."),
    dict(section="world", pause=1.4, style="dark and foreboding, building tension, with weight on every short sentence",
         de="Er brach aus der Tiefe hervor, und mit ihm Nyxar, der Schattendrache. Wälder verdorrten. Flüsse wurden "
            "schwarz. Ganze Völker verschwanden.",
         en="It burst from the deep, and with it came Nyxar, the Shadow Dragon. Forests withered. Rivers ran black. Whole "
            "peoples vanished."),
    dict(section="dragons", pause=0.9, style="heroic, powerful and awestruck, then resolute",
         de="Sechs Drachen stellten sich ihm entgegen – geboren aus Feuer, Eis, Blitz, Natur, Erde und Wasser. Töten konnten sie "
            "ihn nicht. Also sperrten sie ihn ein.",
         en="Six dragons rose against him – born of fire, ice, lightning, nature, earth and water. They could not kill him. So "
            "they locked him away."),
    dict(section="dragons", pause=1.4, style="solemn and measured, with quiet admiration",
         de="Sie schmiedeten ein Siegel und teilten es in sechs Splitter. Jeder von ihnen trägt seitdem einen davon in seinem "
            "Herzen.",
         en="They forged a Seal and split it into six shards. Ever since, each of them has carried one in its heart."),
    # (lange Pause: Hier zeigt das Intro ohne Worte, wie die Drachen wild davonziehen)
    dict(section="wonder", pause=3.1, style="sorrowful, hushed and uneasy, as if revealing a terrible truth",
         de="Doch Schatten sind geduldig. Jahrhundertelang sickerte die Dunkelheit durch das Siegel in ihre Herzen – und machte "
            "aus Hütern Bestien.",
         en="But shadows are patient. For centuries the darkness seeped through the Seal into their hearts – and turned "
            "guardians into beasts."),
    dict(section="wonder", pause=1.4, style="grave and urgent, a warning that cannot wait",
         de="Das Siegel zerfällt. Bricht es von selbst, verschlingt die Schattenwelt alles – in einer einzigen Nacht.",
         en="The Seal is crumbling. If it breaks on its own, the Shadow World will swallow everything – in a single night."),
    dict(section="knights", pause=0.9, style="determined and stirring, giving a clear task, rising in strength",
         de="Es gibt nur einen Weg: Befreie die Drachen von ihrer Last. Bring ihre Splitter in den Kreis der Steine. Öffne das Tor "
            "mit eigener Hand – und beende, was sie begannen.",
         en="There is only one way: free the dragons from their burden. Bring their shards to the ring of stones. Open the gate by "
            "your own hand – and finish what they began."),
    dict(section="knights", pause=1.2, style="encouraging and proud, the voice of an old king calling to arms",
         de="Doch niemand bezwingt sechs Drachen allein. Gründe ein Königreich. Sammle Ritter um dich. Stell ein Heer auf.",
         en="But no one defeats six dragons alone. Found a kingdom. Gather knights around you. Raise an army."),
    dict(section="finale", pause=0.8, slow=1.06, style="quiet, warm and proud",
         de="Dies ist dein Königreich.",
         en="This is your kingdom."),
    dict(section="finale", pause=0.0, slow=1.12, style="dramatic, powerful and final, a slow deep declaration",
         de="Und dies ist dein Krieg.",
         en="And this is your war."),
]

# ---------------------------------------------------------------------------
# Der Erzähler zu den Kapiteln der Geschichte (dieselbe Stimme wie im Intro). Die Titelkarte eines Kapitels
# zeigt den Text und spielt die Stimme dazu; mehrere Kennungen (durch Kommas) sprechen nacheinander – nach einem Sieg über
# einen Drachen etwa „fallen_<element>“ und „remaining_<n>“ (wie viele Drachen noch gefangen sind).
# Datei: sounds/story/<id>_<de|en>.ogg.
# ---------------------------------------------------------------------------
STORY = [
    dict(id="kingdom", style="warm and inviting, encouraging a young hero to begin",
         de="Niemand bezwingt sechs Drachen allein. Such dir ein Stück Land, pflanze dort dein Banner – und gewinne den Ersten, "
            "der dir sein Schwert anvertraut.",
         en="No one defeats six dragons alone. Find a piece of land, plant your banner there – and win the first who will entrust "
            "you with his sword."),
    dict(id="chronicle", style="intrigued and mysterious, pointing the way",
         de="Die Ersten folgen dir. Nun schlag die Chronik auf: Die letzten Hüter des Siegels haben sie hinterlassen. Sie führt "
            "dich zu einem Kreis aus sechs Steinen – dorthin, wo das Siegel einst geschmiedet wurde.",
         en="The first now follow you. Open the Chronicle, left behind by the last keepers of the Seal. It leads you to a ring of "
            "six stones – to the place where the Seal was forged."),
    dict(id="dragon_1", style="solemn, then resolute, handing over a great task",
         de="Sechs Steine, sechs leere Nischen. Hierher muss jeder Splitter zurückkehren. Der Drachenkompass zeigt dir, wo die "
            "Drachen schlafen. Befreie sie – einen nach dem anderen.",
         en="Six stones, six empty niches. Every shard must return here. The dragon compass shows you where the dragons sleep. "
            "Free them – one by one."),
    dict(id="fallen_fire", style="relieved and gentle, almost tender, as if a storm has passed",
         de="Pyrrhon, der Aschenfürst, ist frei. Sein Zorn ist erloschen – und in der Asche wartet ein neues Leben.",
         en="Pyrrhon, the Ash Lord, is free. His rage has burned out – and in the ashes a new life waits."),
    dict(id="fallen_ice", style="quiet and moved, soft like falling snow",
         de="Glaciara, die Frostkönigin, ist frei. Zum ersten Mal seit Jahrhunderten taut das Eis um ihr Herz.",
         en="Glaciara, the Frost Queen, is free. For the first time in centuries, the ice around her heart is thawing."),
    dict(id="fallen_lightning", style="awed and calm, after great thunder",
         de="Voltarion, der Sturmbringer, ist frei. Über den Gipfeln verhallt sein letzter Donner.",
         en="Voltarion, the Stormbringer, is free. Above the peaks, his last thunder fades away."),
    dict(id="fallen_nature", style="gentle and hopeful",
         de="Verdantis, die Hüterin des Hains, ist frei. Wo sie fiel, treiben schon neue Blüten.",
         en="Verdantis, Guardian of the Grove, is free. Where she fell, new blossoms are already opening."),
    dict(id="fallen_earth", style="deep, calm and relieved",
         de="Terragon, der Bergbrecher, ist frei. Die Erde atmet auf.",
         en="Terragon, the Mountainbreaker, is free. The earth breathes again."),
    dict(id="fallen_water", style="soft and peaceful, like still water",
         de="Thalassa, die Herrin der Tiefe, ist frei. Das Meer liegt still wie ein Spiegel.",
         en="Thalassa, Mistress of the Deep, is free. The sea lies still as glass."),
    dict(id="remaining_5", style="steady and encouraging",
         de="Fünf Drachen tragen die Last noch immer. Bring den Splitter zu seinem Stein im Kreis.",
         en="Five dragons still carry the burden. Bring the shard to its stone in the circle."),
    dict(id="remaining_4", style="lower and uneasy, a hint of dread",
         de="Noch vier Drachen. Mit jedem Splitter regt sich etwas unter den Steinen. Es spürt dich.",
         en="Four dragons remain. With every shard, something stirs beneath the stones. It can feel you."),
    dict(id="remaining_3", style="hushed and tense, a serious warning",
         de="Die Hälfte ist geschafft. Drei Drachen sind frei. Doch nachts flüstert eine Stimme aus der Tiefe – hör nicht auf sie.",
         en="Half the task is done. Three dragons are free. But at night a voice whispers from the deep – do not listen to it."),
    dict(id="remaining_2", style="urgent and tense, time running out",
         de="Noch zwei Drachen. Das Siegel ächzt wie altes Eis. Viel Zeit bleibt nicht.",
         en="Two dragons remain. The Seal groans like old ice. There is not much time left."),
    dict(id="remaining_1", style="grave and rallying, before the last battle",
         de="Der letzte Drache wartet. Danach gibt es kein Zurück: Mit seinem Splitter öffnest du das Tor. Rüste dein Heer.",
         en="The last dragon waits. After that there is no turning back: with its shard you will open the gate. Arm your army."),
    dict(id="all_fallen", style="triumphant, then urgent",
         de="Alle sechs Drachen sind frei! Nun setze die letzten Splitter ein – und öffne das Tor, bevor es sich von selbst öffnet.",
         en="All six dragons are free! Now set the last shards in place – and open the gate before it opens on its own."),
    dict(id="seal", style="awestruck and ominous, slow",
         de="Das Siegel ist gebrochen – durch deine Hand, nicht durch seine. Das Tor steht offen. Dahinter liegt die Schattenwelt. "
            "Und dort wartet Nyxar.",
         en="The Seal is broken – by your hand, not by his. The gate stands open. Beyond it lies the Shadow World. And there Nyxar "
            "waits."),
    dict(id="shadow", style="hushed and tense, speaking low in enemy land",
         de="Die Schattenwelt. Seit Jahrhunderten lebt hier das Volk der Umbrer, gefangen mit seinem Peiniger. Finde die Zitadelle. "
            "Finde Nyxar. Und beende es.",
         en="The Shadow World. For centuries the Umbran folk have lived here, trapped with their tormentor. Find the citadel. Find "
            "Nyxar. And end this."),
    dict(id="nyxar", style="triumphant, then suddenly uneasy at the end",
         de="Nyxar ist gefallen! Die Schatten weichen, und die Umbrer sind frei. Doch sein Herz schlägt noch in deiner Hand.",
         en="Nyxar has fallen! The shadows recede, and the Umbrans are free. Yet his heart still beats in your hand."),
    dict(id="crown", style="warm, proud and homely",
         de="Kehr heim. Dein Volk hat einen Helden gefunden – nun braucht es eine Krone.",
         en="Return home. Your people have found a hero – now they need a crown."),
    dict(id="crowned", style="joyful and majestic, then dark and quiet at the end",
         de="Lang lebe die Krone! Doch in der Nacht schlägt das Herz der Schatten lauter als je zuvor. Es ruft an einen Ort ohne "
            "Sterne.",
         en="Long live the crown! Yet at night the Heart of Shadows beats louder than ever before. It calls to a place without "
            "stars."),
    dict(id="void", style="hollow, slow and lonely, in awe of endless emptiness",
         de="Die Leere. Hier endet alles, was einmal war. Und auf einem zerbrochenen Thron wartet der letzte König einer toten Welt.",
         en="The Void. Here, everything that once was comes to an end. And on a broken throne waits the last king of a dead world."),
    dict(id="king_fallen", style="sorrowful and respectful, a eulogy, then a sense of dread",
         de="Der Zerbrochene König hat Frieden gefunden. Aus den Splittern seiner Krone wird ein Schlüssel – zu dem Ort, an dem "
            "seine Welt starb.",
         en="The Shattered King has found peace. The shards of his crown become a key – to the place where his world died."),
    dict(id="abyss", style="deep, horrified and tense, almost a whisper",
         de="Der Abgrund. Hier nagt der Weltenfresser an den Wurzeln der Welten. Eine hat er schon verschlungen. Deine ist die "
            "nächste.",
         en="The Abyss. Here the World-Eater gnaws at the roots of the worlds. One it has already devoured. Yours is next."),
    dict(id="eater_fallen", style="triumphant and full of wonder",
         de="Der Weltenfresser ist tot! Und tief in ihm glimmt ein Funke, älter als alle Welten: der Funke des Schöpfers.",
         en="The World-Eater is dead! And deep within it glows a spark older than all worlds: the spark of the Creator."),
    dict(id="creator", style="solemn, honored and expectant",
         de="Wer Welten rettet, den will der Schöpfer selbst sehen. Lege den Funken in seinen Altar – und zeig ihm, wer du bist.",
         en="Whoever saves worlds, the Creator himself wishes to see. Lay the spark in his altar – and show him who you are."),
    dict(id="end", style="warm and wise, moved, a slow farewell with a smile",
         de="Und so endet die Chronik. Ein Wanderer, der mit nichts begann, hat Drachen befreit, Schatten vertrieben und Welten "
            "gerettet. Die nächste Geschichte … schreibst du.",
         en="And so the Chronicle ends. A wanderer who began with nothing freed dragons, drove back the shadows and saved worlds. "
            "The next story … is yours to write."),
]

# Der doppelte Refrain des Liedes, mit dem das Intro endet (seit 1.0 Beta 17). Deutsch singt ein Barde alle acht Zeilen, Englisch eine
# Sängerin die ersten vier im halben Tempo (lied_refrain.py)
SONG = [
    dict(de="Flieg, Drache, flieg durch die Nacht!", en="Fly, dragon, fly through the night!"),
    dict(de="Sechs Steine halten die Wacht.", en="The final morning is bright."),
    dict(de="Und wenn das Siegel zerbricht,", en="And when the seal breaks apart,"),
    dict(de="dann trägst du das Licht!", en="bring the fire in your heart!"),
    dict(de="Flieg, Drache, flieg durch die Nacht!", en="Fly, dragon, fly through the night!"),
    dict(de="Der letzte Morgen erwacht.", en="Six stones are guarding the light."),
    dict(de="Und wenn das Siegel zerbricht,", en="And when the seal breaks apart,"),
    dict(de="dann trägst du das Licht!", en="bring the fire in your heart!"),
]

# Mehr vom Erzähler: besondere Augenblicke, die Bosse und die Seiten der Chronik zum Vorlesen (eigene Datei, eigener Lauf)
from lines_mehr import BOSSES, MOMENTS, PAGES, paragraphs  # noqa: E402,F401
EXTRA = MOMENTS + BOSSES

# ---------------------------------------------------------------------------
# Soldaten-Sprachzeilen. Pro Kategorie mehrere Sätze; jeder Satz wird in zwei
# Stimmfärbungen erzeugt (Varianten a/b), damit mehrere Soldaten nicht gleich klingen.
# "emotion" gilt für die deutsche Stimme thorsten_emotional.
# ---------------------------------------------------------------------------
SOLDIER = {
    "recruit": dict(emotion="neutral", de=["Zu Befehl!", "Ich diene Euch, mein Herr!", "Mein Schwert gehört Euch!"],
                    en=["At your command!", "I serve you, my lord!", "My sword is yours!"]),
    "follow": dict(emotion="neutral", de=["Ich folge Euch!", "Wie Ihr befehlt!", "Direkt hinter Euch!"],
                   en=["I will follow you!", "As you command!", "Right behind you!"]),
    "hold": dict(emotion="neutral", de=["Ich halte die Stellung!", "Hier kommt keiner durch!", "Verstanden, ich bleibe hier."],
                 en=["I will hold this position!", "None shall pass!", "Understood, I will stay here."]),
    "attack": dict(emotion="angry", de=["Für das Königreich!", "Angriff!", "Zu den Waffen!"],
                   en=["For the kingdom!", "Attack!", "To arms!"]),
    "victory": dict(emotion="angry", de=["Der Feind ist besiegt!", "Sieg!", "Sie fliehen!"],
                    en=["The enemy is defeated!", "Victory!", "They are fleeing!"]),
    "idle": dict(emotion="neutral", de=["Alles ruhig.", "Keine Feinde in Sicht.", "Eine lange Wache heute."],
                 en=["All quiet.", "No enemies in sight.", "A long watch today."]),
}

# Untertitel (Schlüssel -> Deutsch/Englisch) für die Übersetzungsdateien
SUBTITLES = {
    "subtitles.kingdomsatwar.intro.narration": ("Erzähler spricht", "Narrator speaks"),
    "subtitles.kingdomsatwar.intro.music": ("Intro-Musik spielt", "Intro music plays"),
    "subtitles.kingdomsatwar.story.narration": ("Erzähler spricht", "Narrator speaks"),
    "subtitles.kingdomsatwar.voice.soldier.recruit": ("Soldat meldet sich zum Dienst", "Soldier reports for duty"),
    "subtitles.kingdomsatwar.voice.soldier.follow": ("Soldat folgt", "Soldier follows"),
    "subtitles.kingdomsatwar.voice.soldier.hold": ("Soldat hält die Stellung", "Soldier holds position"),
    "subtitles.kingdomsatwar.voice.soldier.attack": ("Soldat ruft zum Angriff", "Soldier battle cry"),
    "subtitles.kingdomsatwar.voice.soldier.victory": ("Soldat jubelt", "Soldier cheers"),
    "subtitles.kingdomsatwar.voice.soldier.idle": ("Soldat murmelt", "Soldier mutters"),
}
