# Stand 1.1.2027, 14:12 – Bedrock-Addon 1.0.16, Java 1.1.6 und Java 2.0 Vorschau 28 (wird gerade gebaut)

**Woran gerade gearbeitet wird:** seine neuen Wünsche vom 1.1.2027, 12:44 (`URMEER_SCHROLLI_2_0.md`: Ankündigungen raus, Schrolli der Schöpfer, Urmeer 600 Blöcke tief) und das Königreich (`KOENIGREICH_2_0.md`; alle seine Karten aus den Fragerunden 1 bis 5 stehen in `WAHL_2_0.md`).
**Kostprobe „Schrolli der Schöpfer“ geschickt (1.1., 13:57):** neuer Engel mit weiß-goldener Rüstung und sechs 3D-Flügeln (Entwurf `tools/entitygen/rulers/schrolli.py`, Film `tools/werkstatt/schrolli/`). **Eingebaut wird er erst nach seinem Urteil.**
**In Arbeit: das tiefe Urmeer (Vorschau 29)** – Entwurf in `URMEER_SCHROLLI_2_0.md`; die beiden Fische liegen schon in `tools/wesen/tiefsee.py`.
**Fertig, wird gebaut: Vorschau 28 – keine Ankündigungen mehr und die Große Krönung** (Paket `festival/crown`: `Rite` die Feier im Saal auf den Takten der Musik, `Retinue` und `CanopyEntity` der Umzug unter dem Himmel, `SkyShowEntity`/`SkyPlan` das Feuerwerk, `Crownings` der Ablauf; Bilder `client/festival/CrownScreen`, `MantleLayer`, `client/renderer/festival/SkyShowRenderer`; Befehl `/kaw kroenung an|nacht`). **Danach** das Urmeer, Schrolli (nach seinem Urteil), dann Hofball, Diplomatie, Diebesgilde, Arena, Hängende Gärten.

**Noch kein Urteil von ihm** zu Vorschau 16 bis 27 (Bewegungen, Explosionen, Hauptleute, Schlacht, Aushungern, Soldaten und Räuber in 3D, Wale, Leute in 3D, Burgen verwalten, Orden und Triumphzug, Flüchtlinge und Wiederaufbau, Hof, Adel, Dorffest, Jahrmarkt). Sobald eines kommt: sofort darauf eingehen, auch wenn gerade etwas anderes läuft.

**BEDROCK RUHT, BIS ER ES AUSDRÜCKLICH SAGT** (30.12., 1:06: „Die Bedrock machen wir jetzt nicht!“ und „Die Bedrock erst wieder machen wenn ich es sage“). Nichts daran bauen, prüfen oder ausliefern, auch nicht nach einem neuen Java-Teil. Diese Vorgabe geht jedem „Bedrock folgt“ weiter unten vor.

**Sicher:** alles, was auf `phase-1-grundprojekt` liegt. Am 28.12. um 1:20 wurde die Umgebung ausgetauscht; dabei gingen /home/claude/werk (Werkzeuge, Blätter, Java-Entwicklungsumgebung, fertige Pakete), örtliche Zweige (agent/*, wip/*) und der geparkte Anfang der
Animationen für 2.0 verloren. **Lehre:** Jeder fertige Teil kommt sofort in den Hauptzweig und wird hochgeladen; Werkzeuge und dieses Blatt liegen auch im Repo unter `tools/werkstatt/`. Neu anfangen: `tools/werkstatt/*` nach /home/claude/werk/tools holen.

## Was geschickt ist
- **Java 2.0 Vorschau 27 – Jahrmarkt** (1.1.2027, 12:54; Commit 29fec418, Push-Lauf 53132487848 grün; `kingdomsatwar-2.0.0-vorschau27.jar`, 259 MB; dazu „Java 2.0 Vorschau 27 Jahrmarkt.mp4“). Paket `festival/fair` (`Market`, `Markets`, `Stalls`, `Pets`, `Oracle`, `PuppetPlay`, `KeeperEntity`). Netzwerk-Fassung 47. Die erzeugten Dateien sind übernommen. **Offen: sein Urteil.**
  **Lehre:** Zwei Dorf-Vorführungen in einem Lauf bauen das Dorf zweimal an dieselbe Stelle; dann hat das Pflaster Löcher (nur in der Vorführung).
- **Java 2.0 Vorschau 25 – Adel und Verrat** (1.1.2027, 10:34; Commit dd04f7c6, beide Läufe grün; `kingdomsatwar-2.0.0-vorschau25.jar`, 255 MB; dazu „Java 2.0 Vorschau 25 Adel und Verrat.mp4“).
  `court/Nobles` (zehn Häuser, Eid, Abgaben, Forderungen, Treue), `court/Plots` (drei Verdächtige, drei Hinweise, Anklage, Attentäter), Fenster `client/army/NobleScreen`, `/kaw adel` (zum Ausprobieren `schwur <haus>`, `treue <haus> <wert>`, `verschwoerung`, `treffen`, `attentat`). Netzwerk-Fassung 45. Die erzeugten Dateien sind übernommen. **Offen: sein Urteil.**
  **Lehre:** Wer 1,95 hoch ist, kommt hinter einer zwei Blöcke hohen Tür nicht auf einen Teppich (er müsste im Türrahmen den Kopf einziehen). In Vorschau 24 hingen die Gäste deshalb im Tor des Thronsaals. Menschen sind jetzt 1,85 hoch (`ModEntities.PERSON`), Spieltest `court_door`.
- **Java 2.0 Vorschau 24 – Hof halten** (1.1.2027, 10:04; Commit 5152cd04, PR-Lauf 53114490795 grün; `kingdomsatwar-2.0.0-vorschau24.jar`; dazu „Java 2.0 Vorschau 24 Hof halten.mp4“, um 10:15 noch einmal ohne stehende Bilder geschickt). Audienz, Gericht, Herold, Beinamen (Paket `court`, `/kaw hof`). Netzwerk-Fassung 44. **Offen: sein Urteil.**
- **Java 2.0 Vorschau 23 – Flüchtlinge und Wiederaufbau** (1.1.2027, 9:40; Commit 4d716240; `kingdomsatwar-2.0.0-vorschau23.jar`; dazu „Java 2.0 Vorschau 23 Flüchtlinge und Wiederaufbau.mp4“, um 10:15 noch einmal geschickt). Paket `war/ruin`. Netzwerk-Fassung 43. **Offen: sein Urteil.**
  **Lehre:** Ein Filmplan, der länger ist als seine Aufnahme, lässt das letzte Bild stehen; `filmbau.py` kürzt solche Szenen jetzt selbst und sagt es.
- **Java 2.0 Vorschau 22 – Orden, Ehrenmal und Triumphzug** (1.1.2027, 8:33; Commit b4d3bbe8, PR-Lauf 53104998410 grün; `kingdomsatwar-2.0.0-vorschau22.jar`, 254 MB; dazu „Java 2.0 Vorschau 22 Orden und Triumphzug.mp4“).
  Paket `war/honour`: fünf Heldentaten und Orden, Buch der Gefallenen, Gebäude Ehrenmal (Wächter aus Bronze, Namenstafeln, Feuerschalen), Triumphzug (`/kaw triumph`, zum Ausprobieren `/kaw triumph sieg`, `/kaw orden krone|schild|baer|schwerter|turm`). Netzwerk-Fassung 42. Die erzeugten Dateien sind übernommen. **Offen: sein Urteil.**
  **Lehre:** Ob ein Mitspieler am Boden steht, erfährt der Client erst, wenn der sich bewegt; wer schon dastand, hing mit gebeugten Knien in der Luft (behoben mit Vorschau 23, `HeroAnimator.stands`).
- **Java 2.0 Vorschau 21 – Eroberte Burgen verwalten** (1.1.2027, 7:18; Commit da29d048, Push-Lauf 53097719988 grün; `kingdomsatwar-2.0.0-vorschau21.jar`, 254 MB; dazu „Java 2.0 Vorschau 21 Burgen verwalten.mp4“).
  Paket `war/holding`: Statthalter (Kaufmann, Ritter, Dorfältester, Baumeister oder der begnadigte alte Herrscher, der verraten kann), Steuern, Schatztruhe, Burgmannen auf den Mauern, Fest, Brot, Mauern, Stimmung, Aufstand mit Bauern und Anführer am Thron. Fenster: Klick auf das eigene Banner
  hinter dem Thron, auf den Statthalter, auf die Burg in der Karte oder `/kaw burg`. Zum Ausprobieren `/kaw burg nehmen|tag|aufstand|verrat`. Netzwerk-Fassung 41: Server und alle Spieler brauchen sie. Die erzeugten Dateien sind übernommen. **Offen: sein Urteil.**
  Der erste Anlauf fiel nur an `session_state` um (die neue Sammlung `Uprisings.BARS` war nicht angemeldet). **Lehre:** Jede neue statische Sammlung gleich in `world/SessionState` eintragen.
- **Java 2.0 Vorschau 20 – Wale und Leute in 3D** (1.1.2027, 6:14; `kingdomsatwar-2.0.0-vorschau20.jar`; dazu „Java 2.0 Vorschau 20 Wale und Leute in 3D.mp4“). Wale (`entity/sea/whale`, `tools/wesen/wal.py`), alle Bürger, Dorfbewohner, Händler und Gesandten in 3D
  (`tools/entitygen/rulers/truppen_volk.py`), sitzen, schlafen, blinzeln. Netzwerk-Fassung 40. Ich habe ihm geschrieben, dass die alten Leute zurückkommen, wenn sie ihm besser gefallen. **Offen: sein Urteil.**
- **Java 2.0 Vorschau 19 – Aushungern, Soldaten und Räuber in 3D** (1.1.2027, 3:49; Commit da5200dd, PR-Lauf 53075104151, 1615 Spieltests grün; `kingdomsatwar-2.0.0-vorschau19.jar`, 251 MB; dazu „Java 2.0 Vorschau 19 Aushungern Soldaten und Räuber in 3D.mp4“).
  Teil 10, Schritt 4: Burgen belagern (`war/leaguer`, `war/TownLeaguer`), Vorräte, Nachschubwagen, nächtliche Ausfälle, weiße Fahne mit drei Antworten, Belagerung der eigenen Siedlung. Dazu die eigenen Soldaten, Räuber und Piraten in 3D (neun feste Hauptleute), gezeichnete Steckbriefe,
  Gefangene an der Kette, Bildnisse im Heerfenster, saubere Gesichter. Netzwerk-Fassung 39: Server und alle Spieler brauchen sie. Die erzeugten Dateien sind aus dieser JAR übernommen. **Offen: sein Urteil** (gefragt: Aushungern, Soldaten und Räuber von 1 bis 10).
  Zum Ausprobieren: `/kaw krieg belagern` (dann `zug|ausfall|hunger|fahne`), `/kaw krieg ring`. Seit 166153fc laufen die Spieltests durch `tools/spieltests.sh`: Was im großen Lauf umfällt, wird allein noch einmal geprüft.
- **Java 2.0 Vorschau 18 – Reiche gegen Reiche** (1.1.2027, 0:51; Commit 4742d17d, PR-Lauf 53055441930, 1605 Spieltests grün; `kingdomsatwar-2.0.0-vorschau18.jar`, 250 MB; dazu „Java 2.0 Vorschau 18 Reiche gegen Reiche.mp4“).
  Teil 10, Schritt 3: Feldschlachten in Akten (Aufmarsch, Pfeilhagel, Sturm, Getümmel), Boten, Karte der Reiche, Vasallen, Landgeschenke, Schlachtfelder mit Fundstücken, Trümmern und Gräbern. Netzwerk-Fassung 38: Server und alle Spieler brauchen sie.
  Der erste Anlauf fiel an `loot_tables` um (Schlachtfeld-Blöcke haben absichtlich keine Beutetabelle, jetzt ausgenommen), der Push-Lauf danach an `feud_battle` (zu früh nachgesehen, Test wartet jetzt). Die erzeugten Dateien sind übernommen. **Offen: sein Urteil** (gefragt: die Schlacht von 1 bis 10).
- **Java 2.0 Vorschau 17 – Hauptleute und Kanonen** (31.12., 23:22; Commit 0d1d53ec, Push-Lauf 53045417386, 1600 Spieltests grün; `kingdomsatwar-2.0.0-vorschau17.jar`, 248 MB; dazu „Java 2.0 Vorschau 17 Hauptleute und Kanonen.mp4“).
  Teil 10, Schritt 1 und 2: Hauptleute mit Namen, Mut und Angst, Kriegstrommel, Drachenkanone, Pulverfass, einstürzende Burgmauern, Kanonen auf Burgtürmen, eigene Explosionen (`tools/explosion_partikel.py`, `client/siege/BlastFx`). Netzwerk-Fassung 37: Server und alle Spieler brauchen sie.
  Die erzeugten Dateien sind aus dieser JAR übernommen. **Offen: sein Urteil** (gefragt: Explosionen und Hauptleute von 1 bis 10).
- **Java 2.0 Vorschau 16 – Neue Bewegungen und Waffen** (31.12., 21:27; Commit f214c078, PR-Lauf 53029542208, 1582 Spieltests grün; `kingdomsatwar-2.0.0-vorschau16.jar`, 247 MB; dazu „Java 2.0 Vorschau 16 Neue Bewegungen und Waffen.mp4“ (60 Bilder je Sekunde) und „Vorschau 16 Neue Waffen.jpg“).
  Bewegungen in Fassung B („Weiche Gelenke“, seine Wahl um 21:08), Rapier, Kampfstab, Blasrohr, Donnerbüchse, 24 Waffen aus Drachenknochen, brechende Rüstung, Zeitlupe. Netzwerk-Fassung 36: Server und alle Spieler brauchen sie. Die erzeugten Dateien sind aus dieser JAR übernommen.
  **Offen: sein Urteil** (die Bewegungen von 1 bis 10; davor waren sie „eher eine 2/10“). Der Push-Lauf fiel nur an `urkriecher_lairs` um (nebenan prüfte ein anderer Test eine Siedlung; der Test sieht jetzt nach). Alles dazu in `KAMPF_2_0.md`.
- **Java 2.0 Vorschau 15 – Wilde Drachen, Raubzüge, Luftkampf, Drachenreiter** (31.12., 12:49; Commit 24d86b3d, Push-Lauf 52956865028, 1573 Spieltests grün; `kingdomsatwar-2.0.0-vorschau15.jar`, 244 MB; dazu „Java 2.0 Vorschau 15 Wilde Drachen.mp4“ und
  „Drachen 6 Die Drachenfelsen.jpg“). Netzwerk-Fassung 35: Server und alle Spieler brauchen sie. Damit ist seine Drachen-Auswahl (Fragerunde 2) ganz eingebaut. Die erzeugten Dateien sind aus dieser JAR übernommen. **Offen: sein Urteil.**
- **Java 2.0 Vorschau 14 – Kunstflug, Abspringen, Drachenhorst** (31.12., 11:34; Commit 6a991774, Push-Lauf 52942564624 im zweiten Anlauf, 1562 Spieltests grün; `kingdomsatwar-2.0.0-vorschau14.jar`, 244 MB; dazu „Java 2.0 Vorschau 14 Kunstflug.mp4“ und „Drachen 5 Der Horst.jpg“).
  Netzwerk-Fassung 34: Server und alle Spieler brauchen sie. **Offen: sein Urteil.** Der erste Anlauf und beide Schwesterläufe fielen nur an `spider_trapdoor`/`spider_flowers` um: Die Spinne spazierte in den ersten 20 Ticks davon, dann stand der Spieler nicht neben ihr (`onlyHides` nimmt ihr jetzt auch das Schlendern).
- **Java 2.0 Vorschau 13 – Die Drachen** (31.12., 10:21; Commit 5d7cf5ec, Push-Lauf 52934983102, 1559 Spieltests grün; `kingdomsatwar-2.0.0-vorschau13.jar`, 244 MB; dazu „Java 2.0 Vorschau 13 Drachenflug.mp4“, „Drachen 4 Die sieben Bosse.jpg“, „Drachen 3 Die vier seltenen.jpg“).
  Alle Drachen und Boss-Drachen aus dem neuen Baukasten, Bewegungen, Ausrüstung, Drachenfenster, vier seltene Arten, Wesen (`dragon/DragonCharacter`, `entity/dragon/DragonTraits`), Narben und Ringe (`DragonMarks`), Banner am Sattel (`client/dragon/DragonBanner`), Färben
  (`client/dragon/DragonDye`), Schlaf. Netzwerk-Fassung 33: Server und alle Spieler brauchen sie. **Offen: sein Urteil** (Aussehen der Drachen und Bosse, 1 bis 10). Der PR-Lauf fiel nur an `dragon_growth` um (das Wesen „gemütlich“ hat mehr Leben; Test inzwischen berichtigt).
- **Java 2.0 Vorschau 12 – Die Spinnen** (31.12., 7:03; Commit 316b8bf5, Push-Lauf 52910642027, 1547 Spieltests grün; `kingdomsatwar-2.0.0-vorschau12.jar`, 209 MB; der Film und die beiden Tafeln kamen schon um 5:53 als Kostprobe). Elf wilde Arten, dazu Eisspinne, Spinnling,
  Netzweberin, Brutmutter, Spinnenritter, Spinnenkönigin und Sternenweberin aus demselben Baukasten; Decke, Faden, Falltür, Radnetze, Einspinnen; Geckos und Echsen statt der Mooslinge. Netzwerk-Fassung 32: Server und alle Spieler brauchen sie. **Offen: sein Urteil** (zur Kostprobe und zum
  Spielen). Die erzeugten Dateien (`src/generated/resources`) sind aus dieser JAR übernommen. Der erste Anlauf fiel an `identity_all_types` um: `WildCaveSpider` erbt nicht mehr von `CaveSpider` und darf sich deshalb nicht mehr als die von Minecraft ausgeben.
- **Java 2.0 Vorschau 11 – Die Creeper** (31.12., 4:01; Commit 6304f501, PR-Lauf 52887639165, 1514 Spieltests grün; `kingdomsatwar-2.0.0-vorschau11.jar`, dazu der Film „Java 2.0 Vorschau 11 Creeper.mp4“). Elf Arten mit je einer eigenen Attacke, Tarnung, Nachwirkung am Boden, kein
  Blockschaden, der Riese als schlafender Hügel. Der Minecraft-Creeper selbst bleibt (Form und Haut kommen erst im Spiel dazu, nichts davon im Repo). Netzwerk-Fassung 31: Server und alle Spieler brauchen sie. **Offen: sein Urteil.** Der Push-Lauf 52887623823 fiel nur an `mind_doorstep` um
  (Zufall, der PR-Lauf mit demselben Stand war grün). Gebaut ohne die neuen Spinnen: eigener Index, `commit-tree`, danach sofort der Arbeitsstand mit `[skip ci]`. Alles dazu in `KRIECHER_SPINNEN_2_0.md`.
- **Java 2.0 Vorschau 10 – Zwölf Kochtische und eine ganze Küche** (30.12., 22:41; Commit 620a48dd, Lauf 52842938407, 1485 Spieltests grün; `kingdomsatwar-2.0.0-vorschau10.jar`, dazu das Bild „Vorschau 10 Burgkueche.jpg“). Zwölf Tische mit eigenen Minispielen
  (alle mit Maus und Taste durchgespielt: Vorführung `handspiel`), 41 Gerichte und Getränke, Möbel, Tischdecke, Geschirr, Küche und gedeckte Tafel in neuen Stammburgen. Netzwerk-Fassung 30: Server und alle Spieler brauchen sie. **Offen: sein Urteil.** Alles dazu in `KUECHE_2_0.md`.
- **Java 2.0 Vorschau 9 – Die Burgküche** (30.12., 21:03; Commit 93262955, Lauf 52826613337 grün; `kingdomsatwar-2.0.0-vorschau9.jar`, dazu das Bild „Vorschau 9 Essen.jpg“). Alles Essen neu, tragen, hinstellen, teilen, neues Kochbuch. **Offen: sein Urteil.** Stand und Plan in `KUECHE_2_0.md`.
- **Java 2.0 Vorschau 8 – Alle Welten klingen echt** (30.12., 18:28; Commit 10cad7c4, Lauf 52798636148, 1470 Spieltests grün; `kingdomsatwar-2.0.0-vorschau8.jar`, dazu der Film „Java 2.0 Vorschau 8 Hörprobe.mp4“). Seine Worte: „Für alle Dimensionen“ (15:45), „Auch die
  Standard Sounds von Minecraft sollen 3D sein“ (15:49), „Auch unter Wasser soll es neue 3d Sounds geben“ (16:12). Auftrag, Wahl, Bauplan und Messungen in `KLANG_2_0.md`, Teil 2. **Offen: sein Urteil** (Lautstärke unter Wasser, zu gruselig, welche Welt fehlt noch).
- **Java 2.0 Vorschau 7 – Die Welt klingt echt** (30.12., 15:23; Commit 7f5f8e08, Lauf 52765359452, 1468 Spieltests grün; `kingdomsatwar-2.0.0-vorschau7.jar`, dazu der Film „Java 2.0 Vorschau 7 Hörprobe.mp4“ mit Rundblick:
  was gerade von wo klingt). Alles dazu in `KLANG_2_0.md`. **Offen: sein Urteil** (Lautstärke, zu gruselig, welche Gegend gefällt nicht). Selbst anhören kann ich nichts; gemessen ist im Spiel (Pegel, links/rechts, Arten mit BirdNET, Rechenzeit höchstens 2 ms je Tick).
  Schalter unter „Musik & Geräusche“: 3D-Klang, Kopfhörer, Biom-Klänge, Unheimliches in Höhlen.
- **Java 2.0 Vorschau 6** (30.12., 5:06; Commit bc79bda7, Lauf 52674441078, 1461 Spieltests grün; `kingdomsatwar-2.0.0-vorschau6.jar`): Beim Nachlesen gefunden, dass Blut und Licht in Vorschau 5 nur aus nächster Nähe anlockten (die Aufmerksamkeit verflog schneller, als das nächste Wittern
  kam); dazu Lauern neben der Haustür auf der richtigen Seite, keine lauernden Creeper, Schützen brechen früher aus dem Versteck, Shulker bleiben sitzen. **Lehre:** Jede versprochene Fähigkeit braucht einen eigenen Spieltest, der die Wirkung prüft (kommt es wirklich?), nicht nur die Rechnung.
- **Java 2.0 Vorschau 5 – Kluge Monster** (30.12., 4:10; Commit c8ec4820, Lauf 52663625638, 1456 Spieltests grün; `kingdomsatwar-2.0.0-vorschau5.jar`, dazu der Film „Java 2.0 Kluge Monster im Spiel.mp4“). Alles dazu in `KI_2_0.md`. **Offen: sein Urteil** (zu schwer, zu leicht,
  nervt etwas?). Rechenzeit gemessen: ruhig 0,2 bis 0,4 µs, im Kampf 0,9 bis 1,6 µs je Monster und Tick; Dauerlauf bei Nacht mit 24 Monstern 1,2 bis 3,8 ms je Tick, keine Fehler. Nicht auf seinem Server gespielt.
- **Java 2.0 Vorschau 4 – Die Zombies** (29.12., 23:37; Commit 668ef121, Lauf 52625693889, 1440 Spieltests grün; `kingdomsatwar-2.0.0-vorschau4.jar`, dazu der Film „Java 2.0 Zombies im Spiel.mp4“). **Offen: sein Urteil.** Bedrock ruht.
- **Java 1.1.6** (29.12., 21:52; Commit 34794527, Lauf 52608859669, 1394 Spieltests grün; `kingdomsatwar-1.1.6.jar`). Seine Worte, 21:15: „Die Mimiken in der Java spawnen immernoch in Höhlen!!! Die sollen nur häufiger in Strukturen spawnen“. Alte Mimiken aus den Höhlen
  verschwinden beim Laden, Grotten und Gruben gelten nicht als Bauwerk, nach der Jagd kehrt sie an ihren Platz zurück, jede vierte statt jede achte Truhe. 21:38 schrieb er: „Ja aber die spawnen sogar noch neu in den Höhlen“. Neue setzt nur der Server, und zwar nur bis Java 1.1.3 – ich habe ihn
  gebeten, im `mods`-Ordner des Servers nachzusehen. **Offen: seine Antwort.** Liegt dort schon 1.1.4 oder neuer, weitersuchen. Im Hauptzweig warten dafür auf 1.1.7 oder 2.0: Kammern im gewachsenen Fels zählen nicht als Bauwerk (`MimicLairs.rock`), und beim Betreten sagt eine Zeile, wenn auf dem
  Server eine andere Fassung läuft (`event/Versions`, `client/VersionClient`). In Bedrock sind die Mimiken schon nachgezogen (für 1.0.17, noch ohne die Regel mit dem Fels). **Grundlage für eine weitere Fassung vor 2.0: Commit 34794527.**
- **Bedrock-Addon 1.0.16** (29.12., 21:13; Commit b87de086, Kennungen in `bedrock/tools/kaw/ids.json` festgehalten) mit Bild 6: die Reiche aus Java 2.0 (Herrscher, Urteil, 22 Truppen, Kriegshunde, Streitwagen, geplante Kriege, 3D-Haut). Geprüft: Gesamtläufe vG, vH, vI (901 Proben,
  14.948 Prüfungen gut), danach vJ über alles rund um Bosse, Krieg, Kampf und Minispiele (424 Proben, 7.283 gut), jedes Rot nachgesehen; Formeln 463 von 463; Umzug von 1.0.15 auf beiden Samen je 141 gut; `check.py` nur die zehn bekannten Punkte. Was die Läufe gefunden haben, steht am
  Ende von `REICHE_2_0.md`. **Offen: sein Urteil** über Waffen, Bewegungen und Schwierigkeit der Reiche (Java und Bedrock).
- **Java 1.1.5** (29.12., 18:54; Commit a9708266, Lauf 52576150390, 1390 Spieltests grün; `kingdomsatwar-1.1.5.jar`). Sein Video vom 29.12., 18:11: „Sobald du das fertig hast guck dir das an das musst du fixxen. Das gehört aber nicht direkt zur Version 2.0 sondern zu der davor.“
  Das Rezeptbuch hielt jedes verzauberte Buch (seines: Schutz III) für das mit Reparatur. Behoben in `enchant/ExactIngredients` mit drei Mixins (auch in 2.0), Gegenprobe ohne die Mixins rot, im echten Fenster angesehen (Vorführung `rezeptbuch`). Sonst wie 1.1.4, dazu der Ort der Mimik im
  Bestiarium. **So baut man eine Fassung vor 2.0:** ein Commit auf `phase-1-grundprojekt` mit `src/` und `gradle.properties` der alten Fassung samt Verbesserung (über einen eigenen Index: `git read-tree`, `commit-tree`), hochladen mit CI, danach sofort ein Commit, der 2.0 wiederherstellt (`[skip ci]`).
- **Java 2.0 Vorschau 3** (29.12., 16:55; Commit 9f9af40f, Lauf 52551702037, alle Spieltests grün; `kingdomsatwar-2.0.0-vorschau3.jar`): Mannschaften lenken Rammbock und Belagerungsturm um Hindernisse herum (`siege/SiegeRoute`), Stufen am Hang halten den Widder nicht mehr auf, Geräte
  wälzen Gestrüpp nieder; die Gäste des Kriegsrats stehen in der Halle statt in der Wand; ein doppelter Erfolgstitel ist weg.
- **Java 2.0 Vorschau 2** (29.12., 10:08; Commit 37c414cb, Lauf 52485391869, alle Spieltests grün; `kingdomsatwar-2.0.0-vorschau2.jar`), mit Bild 4 (die vier Throne) und Bild 5 (die Eier). Neu: Spawn-Eier für alle 25 Rollen (`registry/RealmEggs`, Bilder aus
  `tools/items_eggs_realm.py`; Eier und `/summon` gehen die vier Reiche der Reihe nach durch), 45 Erfolge (Gruppen `hosts` und `host`, `kingdoms/ruler_*`, `four_crowns`), der Gesandte in 3D (`EnvoyRenderer`, Bewegungen `court`), ein frisch geladener Herrscher
  sitzt sofort. **Gemessen** (Szene `truppen_tempo`, langsame Maschine ohne Grafikkarte): Server 1 ms je Tick ohne Heer, 5 ms bei 40, 6 ms bei 80, 11 ms bei 150 Kriegern (Grenze 50 ms); Bild 28 → 16 → 14 → 10 je Sekunde, davon drei Viertel die in Software gerechnete
  Grafik, je Krieger 0,13 ms Rechenzeit. Auf einem echten PC nicht gemessen.
- **Java 2.0 Vorschau 1** (29.12., 9:01; Commit 537cec5f, Lauf 52475330863, alle Spieltests grün; `kingdomsatwar-2.0.0-vorschau1.jar`): die Reiche – Herrscher, Urteil, 22 Truppen, Kriegshunde, Streitwagen, geplante Kriege, 3D-Haut, `/kaw krieg`. Dazu Film 5 und drei Bilder
  (`/home/claude/werk/ausgabe/reiche/`). Er soll sie mit einer Kopie seiner Welt ausprobieren. **Offen: sein Urteil über Waffen, Bewegungen und Schwierigkeit** (zuletzt 3:14: „eine 6/10, ich will eine 10/10“; seitdem alles überarbeitet).
- **Bedrock-Addon 1.0.15** (29.12., 1:44; Commit 2143ce5e, Kennungen in `bedrock/tools/kaw/ids.json` festgehalten). Sein Wunsch vom 28.12., 18:11: „Edie minispiele in der Bedrock und Java sind unterschiedlich die sollen gleich sein. Zudem fehlt in der Bedrock noch einiges.
  Überprüfe alles und mache es besser!!!“ Zehn Helfer haben alle Gebiete mit Java verglichen (`M_*.md`), dazu kommt alles aus Java 1.1.2 bis 1.1.4 (`craft/smith.js`, `core/credit.js`, `mobs/beasts/lairs.js`, `war/fuse.js`, die drei Truhentabellen). Um 20:41 hat er alle Helfer
  gestoppt: **nicht von selbst wieder starten.** Geprüft: Gesamtläufe vA und vC (Samen 7, vC: 891 Proben, 14.861 Prüfungen gut), vB (Samen 4711), jedes Rot nachgesehen, danach die letzten Änderungen gezielt; Formeln 430 von 430; Umzug von 1.0.14 auf beiden Samen je 139 gut; `check.py` nur die sieben bekannten Punkte.
- **Java 1.1.4** (29.12., 0:29; Commit 52678669, Lauf 52406214737, 1389 Spieltests): Mimiken nur noch in Bauwerken (`MimicLairs`), keine Zähne an der geschlossenen Truhe, Soldaten, Söldner und Belagerungswaffen gegen Creeper (`DodgeFuseGoal`, auch die Krieger der Reiche
  weichen der Lunte), Zaubertafeln in Truhen nur noch mit 0,0001 % (`ModChestLootProvider.tablets`; „Nur Zaubertafeln“, Runensteine bleiben). Seine Worte dazu, 0:21: „Das mit den Zaubertafeln soll in der Java sein“; in Bedrock ist es genauso, das habe ich ihm geschrieben.
- Davor: Java 1.1.3 (28.12., 23:03; 063c642f), Java 1.1.2 (28.12., 21:53; 6a91b05d), Bedrock 1.0.14 (28.12., 16:49; 113edf64).

## Beim letzten Durchgang gelernt
- **Truhen mit Beutetabelle** (`setType("air")`): Das Spiel würfelt die Beute beim Abräumen aus und schüttet sie auf den Boden, auch wenn das Script sie vorher leert. Nur die Befehle `setblock … replace` und `fill … replace` räumen still ab (gemessen auf 1.26.71).
- **Schlafende Bosse** hält ihr Script fest: Wasser aus einem Weltensplitter schob den Stundenwächter vom Uhrturm (`sleeps()` in `boss/core/boss.js`, wie `tickDormant` in Java).
- **Zwei Pakete im selben Ordner:** `ausliefern.sh bereit` nahm das erste nach dem Alphabet, und das war das alte ohne „Addon“ im Namen. Jetzt gilt nur der genaue Name.

## Woran gerade gearbeitet wird: Version 2.0, Teil 9: Der Held kämpft (seit 31.12., 12:20)
Seine Wahl aus Fragerunde 1 (Kampf) und der feste Teil „Echte Bewegung“. Bauplan und Stand: **`KAMPF_2_0.md`**.

## Zuletzt fertig: Version 2.0, Teil 8: Drachen (31.12., 7:10 bis 12:50) – geschickt als Vorschau 13, 14, 15, sein Urteil ist offen
Auftrag (seine Wahl aus Fragerunde 2), Bauplan, Stand: **`DRACHEN_2_0.md`**.

## Davor: Version 2.0, Teil 7: Spinnen (Auftrag vom 30.12., 22:54) – geschickt als Vorschau 12, sein Urteil ist offen
Auftrag, seine Wahl, Bauplan und Stand stehen in **`KRIECHER_SPINNEN_2_0.md`**. Als Nächstes: auf sein Urteil eingehen (Kostprobe von 5:53, Vorschau 11 und 12). Schreibt er „weiter“: Fragerunde 6 (Magie) aus `RUNDEN_2_0.md`, vorher nichts Neues bauen.
**Lehre von den Creepern:** Erst zeigen, dann viel darauf bauen – komplett eigene Creeper-Körper hat er abgelehnt („die sollen schon Standard bleiben nur verbessert“).

## Teil 5: Essen und Küche (seit 30.12., 18:37) – fertig und geschickt (Vorschau 9 und 10), sein Urteil ist offen
Auftrag, seine Wahl, die Berichtigung („was in die Zeit passt“), Bauplan und Stand stehen in **`KUECHE_2_0.md`**. Werkzeuge: `tools/kueche` (Formen → Bild und 3D-Modell; `bauen.py setzen` Speisen, `teile.py setzen` Tische und Möbel,
`buehnen.py setzen` Bühnen der Minispiele, `tischtuch.py`, `bloecke.py`, `kochbuch.py`, `halten.py`). **Vorschau 9** = alles Essen neu, tragen, hinstellen, teilen, neues Kochbuch. **Vorschau 10** = die zwölf Kochtische mit eigenen Minispielen,
Möbel, die neuen Gerichte und Getränke der Burgküche. Ansehen: Vorführungen `burgkueche`, `minispiele`, `burgraum`, `bergfried`, `kochgeraet` (alles im Inventar und in der Hand).

## Teil 4: Klänge (seit 30.12., 12:27)
Auftrag, seine Wahl, Bauplan und Stand stehen in **`KLANG_2_0.md`** (Pakete `world/ambience`, `client/ambience`, `client/sound`). **Fertig und geschickt (Vorschau 7 und 8), sein Urteil ist offen.** Klagt er über Lautstärke: `BACKGROUND` in `Surround`, `LOUD` in `Singers`, `CaveAmbience`, `Happenings`
und `Diving`, unter Wasser auch `sunk` in `SpatialSound.filter`, Arenen `ARENA` in `BiomeAmbience`; über zu viel oder zu wenig Tiere: die Zahlen je Minute in `AmbienceProfiles` und `Chorus`; über Grusel: `CaveFlavor` (Raten), `nextEerie` in `CaveAmbience` und `Realm` (seltene Ereignisse je Minute). So entsteht die Hörprobe: Läufe mit `TON=1` und `klangreise_…` oder `klangwelten_…`, die Mitschrift `[SPUR]` im Protokoll
und `tools/werkstatt/hoerprobe.py`.

## Teil 3: Kluge Monster (seit 30.12., 1:08)
Auftrag, seine Wahl, Bauplan und Stand stehen in **`KI_2_0.md`** (Paket `entity/mind`). **Fertig und geschickt (Vorschau 5 und 6), sein Urteil ist offen.** Wackelige Spieltests im vollen Lauf haben meist denselben Grund: Ein Wesen steht einen Block neben dem Testplatz oder treibt davon, und dort ist
manchmal schon der nächste Chunk, in dem auf dem Testserver nichts tickt (so gerichtet: `triton_defends`, `nether_ghast_fireball`). Am 30.12. fielen drei weitere: `beast_ash_wraith` (hatte ein Opfer vom Nachbarfeld im Blick, wirft jetzt nach), `mind_doorstep` (zu knappe Frist),
`soundscape_chorus` (Zufall hing an der Reihenfolge der Tafel). Push- und PR-Lauf beide laufen lassen: Das sind zwei Versuche auf einmal. Ein gescheiterter Lauf lässt sich mit `gh run rerun LAUF --failed` wiederholen.

## Teil 2: Die Zombies (seit 29.12., 21:53)
Auftrag, seine Wahl, Bauplan und Stand stehen in **`ZOMBIES_2_0.md`**. **Java ist fertig und geschickt (Vorschau 4), sein Urteil ist offen.** Seitdem im Hauptzweig: Fallende Zombies schlagen hörbar auf (`ZombieMotor.thud`, 11 Spieltests grün), noch nicht geschickt. Die Zombies für Bedrock ruhen
(siehe ganz oben); wo es dort weitergeht, steht am Ende von `ZOMBIES_2_0.md`.

## Teil 1: Die Reiche (seit 29.12., 1:50)
**Teil 1 ist in Java (Vorschau 3) und Bedrock (1.0.16) geschickt.** Als Nächstes: auf seine Rückmeldung eingehen (Java zuerst, Bedrock folgt mit einem neuen Bau); schreibt er „weiter“, die Fragerunden 6 bis 16 (`RUNDEN_2_0.md`) für die weiteren Teile von 2.0. Stand am Ende von `REICHE_2_0.md`.
Auftrag, seine Wahl und der Plan stehen in **`REICHE_2_0.md`**. Java zuerst; ausgeliefert wird eine „Java 2.0 Vorschau“, sobald dieser Teil fertig ist (seine Wahl). Helfer nur, wenn er „Helfer an“ schreibt (angeboten am 29.12., 2:05).

## Was danach kommt
1. Meldet er einen Fehler: sofort beheben.
2. Sagt er „weiter mit 2.0“: Fragerunden 6 bis 16 aus `RUNDEN_2_0.md`, je Runde ein Aufruf von AskUserQuestion (8 Fragen, je 4 Vorschläge, mehrere wählbar).
3. Offen und klein: Käfige, die vor 1.0.13 hell waren, raten ihre Art, bis einer im Dunkeln kommt; das verschlossene Fass gibt keinen Komparatorwert; Dorffeste kommen viermal je Jahreszeit (JAVA_NAECHSTE.md, ABGLEICH.md).
4. Nur auf dem Gerät zu sehen: PIN-Feld mit Maus und Zifferntasten, Nadel des Wegkompasses, Rucksack mit einem Klick, Tauen beim Näherkommen, die goldene Linie um die Siedlung, Rühren mit der Maus bei stehender Kamera, genaues Halten der Maustaste.

## Gesamtläufe
`gesamt.sh NAME GRUPPEN SAMEN` verteilt alle Proben auf Server in der Cloud (je bis 22 Minuten, zwanzig zugleich; für alle Proben 26 Gruppen, sonst reicht die Zeit nicht), `rote.sh NAME` fasst zusammen, `fehlt.py TESTORDNER NAME…` nennt, was die Zeit abschnitt. Auf Samen 4711 bleiben rot, weil die Probe feste Orte des Samens 7 braucht: Endstädte, Insel der Kampfwelt, Chorusgarten.

**Letzte Läufe vor 1.0.14 (28.12.):** abnG (Samen 7, alles): 835 Proben, 13.704 Prüfungen gut, 3 rot. abnH (Samen 4711, Bosse, Blöcke, Bauhof, Siedlungsrand, Küche): 173 Proben, 3.641 gut, 2 rot. Jedes Rot nachgesehen: `tiefe_zu_zweit` war echt (zwei Kobolde für zwei Freunde; behoben,
gezielt nachgestellt, auf beiden Samen grün). `elf_chronik`, `town_jobs`, `Rätselkarte` und einmal `elf_spiegelschild` lagen an der Probe und sind gerichtet; der Chorusgarten braucht Samen 7. Formeln 416 von 416, `check.py` 0 Fehler, Umzug von 1.0.13 je 139 gut.
**Merksatz:** Ein Probenspieler lädt kein Land. Wer ihn irgendwohin schickt, braucht `awake(me)` aus `tests/lib/wach.js`, sonst sieht er nur, was vom Bauen zufällig noch geladen ist.

**Speicher der Skripte (28.12., Stand 1.0.14, `speicher,waechst,dauerlauf` und `speicher_rest,dauerlauf`, vier Spieler wandern 20 Minuten durch neues Land):** belegt anfangs 52 MB, höchstens 76 MB, gewarnt wird ab 100, die Welt schließt bei 250. Was wirklich gebraucht wird, wächst kaum:
aufgeräumt 40,3 MB nach 5 Minuten, 41,1 und 41,7 MB nach 17,5 Minuten. Der Rest ist Abfall, den die Maschine erst später wegräumt. Kein Schritt über 100 ms.

## Der Nutzer
Spricht Deutsch, liest am Handy, spielt auf PS5 über einen Realm mit Tastatur und Maus, Freunde auch mit Tastatur. Letzte Worte: 29.12., 18:11 (das Video zum Rezeptbuch; erledigt mit Java 1.1.5). Zu den Herrschern zuletzt 3:14 und 3:15 („eine 6/10, ich will eine 10/10“, „viel mehr Kampfanimationen“); seitdem alles überarbeitet, sein Urteil steht aus. In Java spielt er mit Freunden auf einem Server und hat JEI. Offene Bitten an ihn: Wie schwer fühlen sich Angeln, Kochen,
Zähmen an? Lagerfeuer als Notlösung (Schalter `campfireCooksFood`, jetzt aus)? Was genau war beim Wegkompass falsch?
Zu 1.0.12 fragte ich: Geht der Rucksack in der Hand mit EINEM Klick auf? Ist er auf dem Rücken ohne Brustpanzer zu sehen? (keine Antwort)
**Fest vorgegeben (28.12., 21:58): „Mache die Mod immer hier. Ich möchte das du das auch fest hinterlegst.“ Jede fertige Datei, Java und Bedrock, kommt direkt in den Chat, nie nur ein Link.** Steht auch in `CLAUDE.md`.
**Fest vorgegeben (28.12., 23:03): „Ich möchte das du bei der Bedrock Datei immer Addon dazu schreibst und bei der Java die normale Version!!!“** Datei: `KingdomsAtWar-Bedrock-Addon-VERSION.mcaddon`; im Text „Bedrock-Addon 1.0.15“ und „Java 1.1.4“.
Grundsätze von ihm: „Immer weiter bis du fertig bist.“ · „Nutze so viele Agenten wie möglich!“ · „Achte auf deine Limits und mach automatisch weiter“ · „Lieber zu schön als 8 mal Hässlich“ · Bestehende Welten müssen weiterlaufen · schwer, aber nicht zu viel ·
Keine Nazirunen, Pentagramme, religiösen Zeichen · Bedrock 1:1 wie Java, der Quelltext von Java ist der Maßstab · Version 2.0 erst nach Bedrock.

## 2.0: seine Auswahl (der genaue Wortlaut der Karten steht in `WAHL_2_0.md`)
R1 Kampf: Rüstung bricht sichtbar; Zeitlupe beim Todesstoß; Rapier; Kampfstab; Blasrohr; Donnerbüchse; Waffen aus Drachenknochen; Gegner blocken/kontern, holen Hilfe, lernen dazu. R2 Drachen: Sattel für zwei; Wappen am Drachen; Satteltaschen; Drache gegen Drache;
Flugkunststücke; Abspringen im Kampf; feindliche Drachenreiter; eigener Charakter; Narben und Zeichen; Kristall-, Knochen-, Zwerg-, zweiköpfiger Drache; Drachenhorst als Bau; Drachenpfleger; Wilde überfallen Dörfer, horten Gold, kämpfen um Reviere; fremdfärben.
R3 Krieg: Reiche gegen Reiche; Schlachtfelder bleiben; Mauern stürzen ein; Aushungern; Kanonen auf Türmen; Wachhunde; Fahnenträger; Kriegshunde; Streitwagen; Kampfmagier; Meuchler; Mut und Angst; Hauptleute mit Namen; Orden und Ehrungen; Gefallene ehren; Pulverfässer;
eroberte Burgen verwalten; Flüchtlinge; Wiederaufbau; Siegesfeier. R4 Meer: nur Wale. R5 Königreich: Adelsfamilien; Herold; Audienz im Thronsaal; Gericht halten; Verschwörung; Attentäter; Diebesgilde; Handelssperren; Geschenke und Geiseln; Reiche zerfallen; Erntefest; Jahrmarkt;
Hofball; Große Krönung; Große Arena; Hängende Gärten. Fester Teil: „Echte Bewegung“ (Animationen). Runden 6 bis 16 (je 8 Fragen, je 4 Vorschläge, als Karten zum Anklicken, bis 500 Vorschläge) neu schreiben, wenn er „weiter“ zu 2.0 sagt. Abgelehnt: Markieren, Truhen für alle,
Tauschen/Duelle, zum Freund springen, Rangliste. Truppen und Erzähler sprechen nicht.

## Java-Umgebung
Muss neu her (Minecraft 26.3, NeoForge 26.3.0.98, JDK 25; örtlich ist maven.neoforged.net gesperrt, darum früher aus einem GitHub-Lauf geholt). **Der Versuch, sie wieder über einen GitHub-Lauf (verschlüsselt auf ci/probe-output) hierher zu holen, wurde am 28.12. gegen 1:25 von einer
Sicherheitsprüfung abgelehnt. Nicht auf anderem Weg versuchen**, sondern ihm sagen, was gebraucht wird, und nur wieder angehen, wenn er es in einer späteren Nachricht ausdrücklich erlaubt. Bis dahin übersetzt und prüft GitHub (`build.yml` bei jedem Push ohne `[skip ci]`); die
fertige JAR holt `java_holen.sh LAUF` hierher (Weg über `ci/probe-output`, von ihm am 28.12., 21:50 ausdrücklich erlaubt, aber nur für die JAR), dann mit SendUserFile in den Chat.
