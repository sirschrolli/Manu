# Version 2.0, Teil 6: Creeper (Kriecher), danach Teil 7: Spinnen

Angefangen am 30.12.2026, 22:54. **Nur Java.** Bedrock ruht, bis er es ausdrücklich sagt. Reihenfolge von ihm: erst die Creeper, „direkt danach“ die Spinnen.

## Sein Auftrag (wörtlich, 30.12., 22:54)
„Ich möchte das die Creeper verändert werden. Neue Animationen und mehr Designs die aktuellen Designs sind eine 1/10 zudem sollen unterschiedliche Creeper unterschiedliche Attacken haben und auch anders funktionieren. Creeper sollen zudem kein blockschaden mehr machen dafür aber stärker sein.
Direkt danach möchte ich das die Spinnen noch besser werden. Die Designs sind eine 7/10 und die Animationen eine 8/10 beides soll eine 10/10 sein. Spinnen sollen auch an Decken krabbeln können und eigene Attacken und Verhaltensweisen haben.“

## Seine Wahl (Karten, 30.12., 23:00)
**Creeper**
- Designs: **jede Art ganz anders** – eigener Körper je Gegend, mal Pflanze, mal Tier, mal Stein oder Pilz. *(überholt, siehe KURSWECHSEL)*
- Neue Arten zu Wald, Wüste, Schnee, Höhle, Dschungel: **alle vier Gruppen** – Sumpf (voller Faulgas) und Küste (Tang und Muscheln, schwimmt), Berge (aus Fels, rollt) und Tiefe (Kristall mit scharfen Splittern), Nether (Magma) und Ende (teleportiert sich zu dir),
  ein **seltener Riese** (doppelt so groß, eigene Lebensleiste, gute Beute).
- Attacken: **Sprengsamen werfen** (auf Abstand, die Samen gehen am Boden hoch), **sich tarnen** (als Busch, Kaktus, Schneehaufen oder Stein warten, bis du nah bist), **packen und festhalten** (Ranken oder Arme, während die Lunte brennt). **Nicht gewählt:** zerplatzen und nachwachsen.
- „Stärker“ heißt: **zäher, mit Nachwirkung** – viel mehr Leben, und Feuer, Gift, Frost oder Dornen bleiben am Boden; in guter Rüstung überlebt man einen Volltreffer knapp.
- Kein Blockschaden, bei keinem Creeper.

**Spinnen**
- Decke: **alles** – lauern und fallen lassen, am Faden abseilen (und wieder hinauf), von oben angreifen (Netze und Gift), dich über Wände und Decken jagen.
- Attacken und Verhalten: **alles** – einspinnen (freistrampeln, ein Freund schneidet dich los), Netze als Falle in Gängen, Falltür im Boden (Sand, Moos), Brut auf dem Rücken.
- Aussehen: **alles** – mehr verschiedene Körper (Springspinne, Schwarze Witwe, Weberknecht), gruseliger und echter (Haare, glänzende Augen, bewegliche Kiefer, tropfendes Gift), schönere Muster und Farben je Gegend, unterschiedliche Größen (handgroß bis Pferd).
- Für: alle in der freien Welt, auch die in Dungeons (Eisspinne, Spinnlinge, Brutmutter), auch die Bosse (Spinnenkönigin, Spinnenritter, Sternenweberin).
- Dazu schrieb er: „Die mooslibge sind zwar ganz gut aber es sollte etwas besseres angepassteres dafür geben was auch besser aussieht“ (die Mooslinge vertreten die Spinnen im Arachnophobie-Modus). Zweite Karte, 23:03: **Geckos und Echsen** statt der Mooslinge.

## KURSWECHSEL (31.12., 00:31, wörtlich) – geht allem darüber vor
„**Die Creeper sollen nicht so aussehen… die sollen schon Standard bleiben nur verbessert**“ (Antwort auf die Kostprobe mit den ganz eigenen Körpern).
Karten dazu (01:16): **Farbe und Details** je Gegend (Wüste sandfarben mit Stacheln, Schnee weiß mit Eiszapfen, Höhle mit Leuchtpilzen …) · **3D-Haut** (dieselbe Haut wie in
Minecraft, aber die Pixel stehen leicht hervor) · Riese: **riesiger normaler Creeper** mit Moos und kleinen Bäumen auf Kopf und Rücken.
→ Die ganz eigenen Körper kommen nicht in die Mod (sie stehen noch in der Git-Geschichte, Commit 09c94ab8). Form, Gesicht und Haut holt sich die Mod beim Start aus dem Spiel des Spielers (nichts davon liegt im Projekt oder wird
nachgezeichnet), darauf kommen Farbe, Relief, eigene Details je Gegend und neue Bewegungen. Attacken, Felder, Tarnung, Leben: bleiben wie zugesagt.
**Lehre für die Spinnen:** erst eine Kostprobe zeigen und sein Urteil abwarten, bevor viel darauf gebaut wird.

## Zugesagt
Erst eine **Kostprobe** (Bild der neuen Creeper), dann **Vorschau 11** (elf Arten und der Riese), dann **Vorschau 12** (die Spinnen samt Geckos).

## Heute (Stand Vorschau 10), damit man weiß, was sich ändert
- `entity/creature/monster/PlantCreeper` (id `creeper`, Look wald/wueste/schnee/hoehle/dschungel im NBT) erbt den Creeper von Minecraft: 20 Leben (mal 2 durch `Hardness`), Sprengkraft 3 mit Blockschaden; Schaden schwer mal 1,5 mal 1,5: aus einem Block Abstand 74 Rohschaden, in Diamantrüstung rund 62.
  Gestalt: die Quader von Minecraft mit einer Hülle aus Blättern (`CreeperGeometry`), Attacken ausgewürfelt aus FEINT, FUSE_LEAP, SPORES, VINE (`Family.KRIECHER`).
- `WildSpider` (wald/wueste/dschungel/schnee), `WildCaveSpider`, Eisspinne, Spinnling, Weberin, Brutmutter (Mini-Boss), Königin, Ritter, Sternenweberin und ihre Kleinen. Beine setzen sich einzeln (`client/renderer/monster/SpiderRig`), Attacken SPIT, LUNGE, BITE, SKITTER, LEECH.

---

# Bauplan der Kriecher (Vorschau 11)

**Werkstatt `tools/wesen/`** (Bildpunkte, 16 = 1 Block; x links des Wesens, y oben, z vorn). Formen aus Abstandsfunktionen (`formen.py`) werden zu Würfelflächen mit gemalter,
beschatteter Oberfläche (`gestalt.py`); Bewegungen sind kleine Python-Funktionen je Bild (`bewegung.py`), Beine über Beinrechnung mit festen Füßen.

| Datei | Inhalt |
|---|---|
| `creeper.py` | nur die Einzelheiten je Gegend (Efeu, Stacheln, Eiszapfen, Pilze, Kristalle …) und die Verstecke, an einer grauen Gliederpuppe als Maß – **kein Creeper**; `python3 creeper.py schau\|deckung AUS.jpg [ART…]` |
| `creeper_clips.py` | alle Bewegungen (gemeinsamer Bausatz `Wer`, `ruhe`, `gang`, `verstecken`, `zuenden`, `tod` …, je Art eigene Attacke); `pruefen` (kommen die Füße an, gehen Schleifen auf?), `bogen AUS.jpg ART [CLIP@TICK…]`, `film AUS.mp4 [ART…] [-- CLIP…]` |
| `felder.py` | elf Felder am Boden, Wurzelgriff, Samen, Stachel, Kristallspeer, Tangseil, Blasen im Faulgas |
| `ausgeben.py` | `creeper`, `felder` → `assets/kingdomsatwar/beast/*.beast` und `textures/entity/beast/*`; `zeiten` → `CreeperClips.java` |

**Die Haut** macht das Spiel selbst: `client/beast/CreeperHide` liest beim ersten Anblick Modell (`ModelLayers.CREEPER`) und Textur (`minecraft:textures/entity/creeper/creeper.png`)
aus dem Minecraft des Spielers (auch aus seinem Ressourcenpaket), legt sie auf die Knochen (huefte, taille, bauch, brust, kopf, Beine aus zwei Stücken), hebt helle Bildpunkte
bis 0,7 Pixel an, lässt Augen und Maul einsinken und klebt alles mit den Einzelheiten in ein Bild (drei Feinheiten). `CreeperTint` färbt je Gegend (Farbleiter nach Helligkeit, dazu
Muster: Sandschichten, Risse, Adern, Schuppen …). Augen und Maul glühen auf eigenen Knochen (`augen`, `rachen`), sonst sind es die dunklen Löcher, die man kennt.
Neue Ressourcen (F3+T): `CreeperHide.reset()` im Zeichner. Der Creeperkopf als Block ist wieder der von Minecraft; das Bildnis der Riesenleiste holt sein Gesicht ebenfalls dort
(`BossBarRenderer.CREEPER`, das Bild lässt ein Fenster frei).

**Spielfenster `client/beast/`** (für alle künftigen Wesen): `BeastShape` (liest `.beast`), `BeastCube` (viele Vierecke, Abgewandtes fällt weg), `BeastPose`, `BeastAnimator`
(Schritte, Überblendung, Federn, Blick, Blinzeln, Zerplatzen), `BeastModel(s)`, `BeastRenderer` (Grundlage jedes Zeichners), `BeastView`. Feinheit nach Entfernung: 13 und 36 Blöcke.

**Server `entity/creature/creeper/`:** `CreeperMotor` (was er gerade tut: `CreeperAct`), `CreeperGoals` (Tarnen, Zünden, Abstand halten, Verfolgen), `Detonation` (nur Lebewesen, keine Blöcke,
keine Gegenstände), `Aftermath` (Feld je Art), `CreeperShot`, `RootSnare`, `CrystalSpear`, `KelpRope`, `GasCloud`. Attacken: `combat/moves/CreeperMoves`, je Art eine Familie `KRIECHER_*`.
Der Knall läuft über `CreeperMixin` → `PlantCreeper.burst()`.

| Art | Attacke | bleibt zurück | Tarnung | Verhalten |
|---|---|---|---|---|
| wald | Wurzeln halten fest | Dornenranken | Busch mit Beeren | |
| wueste | Stachelfächer | Stachelfeld (sticht, wer läuft) | Kaktus | wer ihn schlägt, sticht sich |
| schnee | stürmt mit gesenktem Kopf | Eis und Frost | Schneehaufen | läuft mit brennender Lunte weiter |
| hoehle | Sporen: blind und vergiftet | Pilzfeld | Pilzgruppe | hört nur (schleichen!) |
| dschungel | schleudert Sprengsamen vom Rücken (Katapult) | Säurepfütze | Blattrosette | hält Abstand |
| sumpf | Faulgas, das zündet | Morast mit Stichflammen | Schlammhügel mit Seerosen | schwimmt |
| kueste | Tangarm zieht heran | Seeigel und Quallen | große Muschel | schwimmt |
| berg | rollt als Fels, Pfeile prallen ab | Geröll | Felsblock | |
| tiefe | springt, Reihe Kristallspeere | Splitter | Kristallgruppe | Pfeile prallen oft ab |
| glut | rennt hindurch, der Boden brennt | Lavafeld | erkalteter Brocken | feuerfest, Nether |
| leere | Sog: seine Stücke gehen auseinander, dazwischen klafft die Leere | Riss, der zieht | Klumpen Endstein | schwebt, taucht hinter einem auf, End |

In jedem Versteck glimmen ab und zu zwei Augen auf (`Wer.spaeht`: wo sie herausschauen); solange er sich verbirgt, ist sein Kasten nur knapp einen Block hoch.

**Urkriecher** (`entity/miniboss/UrkriecherEntity`, gezeichnet 2,15-mal so groß wie ein Creeper: `GROWN`): schläft als Hügel, `world/HillLairs` legt ihn sehr selten auf eine Waldlichtung (auch in alten Welten). Erdstoß mit Welle zum Überspringen,
Wurzelwald, Samenregen, Gebrüll (ruft Waldkriecher). Feuer 1,5-fach, Äxte 1,25-fach. Eigene Leiste: `tools/bossbar_textures.py` (`WESEN_PORTRAIT`: Moos und Bäumchen aus der Werkstatt, das Gesicht kommt aus dem Spiel).

**Klänge:** `tools/audio/kriecher_klang.py` (alle zischen heiser, dazu der Klang ihrer Gegend; aus denselben freien Aufnahmen, Nennung über `kriecher_quellen.txt`).
**Eier:** `tools/items_eggs_kriecher.py` (nur Farbe und Einzelheiten, kein Gesicht).

**Prüfen:** `TESTS='kingdomsatwar:creeper_* kingdomsatwar:urkriecher_*'`; Bilder `kriecher`, Filme `film_kriecher_angriff1–4`, `film_kriecher_knall1–3`, `film_kriecher_gang`,
`film_kriecher_tarnung`, `film_kriecher_riese`.

# Bauplan der Spinnen (Vorschau 12)

**Werkstatt `tools/wesen/`:** `spinne.py` (Baukasten und elf Arten; `python3 spinne.py schau|nah AUS.jpg [ART…] [-brut]`), `spinne_clips.py` (Bewegungen; `bogen AUS.jpg ART [CLIP…]`), `gang.py` (Gang zum Ausprobieren), `seide.py` (Faden, Netz, Fangball, Gespinst),
`ausgeben.py spinne [ART…]`. Gesicht, Kiefer und Taster sind von Nahem in halb so großen Würfeln gebaut (`info["feiner"]`).

**Im Spiel:** `client/beast/SpiderGait` (jeder Fuß steht auf einem wirklichen Platz), `SpiderStance` (liegt auf Boden, Wand, Decke; hängt am Faden), `CrawlerRenderer`, `client/renderer/spider/*` (`Silk` zeichnet Seide). Auf dem Server `entity/crawl`: `CrawlPath` (Wege über Flächen, um Ecken und
Kanten), `Crawler` (klettern, halten, abseilen, fallen, heruntergeschlagen auf dem Rücken liegen), `CrawlGoals` (`Lurk` lauert an der Decke, `Stalk` jagt über die Decke), `Cling` (was die Bildschirme wissen müssen), `SpiderAct` (Bewegungen). Grundklasse `entity/creature/spider/CrawlingSpider`, Werte je
Art in `SpiderKind`.

| Art | Wo | Verhalten | eigener Angriff (jede genau einen) |
|---|---|---|---|
| Wolfsspinne | Wald | rennt offen, trägt Brut | **Brut**: Die Jungen springen ab, beißen, klettern später wieder auf |
| Vogelspinne (groß) | Wüste | sitzt unter einem Deckel im Sand | **Falltür**: gräbt sich ein, bricht unter dir hervor |
| Springspinne | Dschungel | klettert, sieht dich an | **Dreisprung**: links, rechts, auf dich |
| Schneespinne | Schnee | hält Abstand | **Frostnetz**: Fangball, der friert und bremst |
| Jagdspinne | Sumpf | läuft über Wasser | **Zupacken**: blitzschneller Vorstoß, schleppt dich fort |
| Wespenspinne | Wiese | webt Radnetze als Fallen | **Fangnetz** zwischen den Vorderbeinen |
| Krabbenspinne | Blüten | sitzt getarnt in Blumen | **Umklammern** mit Gift |
| Weberknecht (hoch) | Dunkelwald | stelzt zu mehreren, verliert Beine | **Stelzenstiche** auf markierte Stellen |
| Schwarze Witwe | Höhle | Decke, Faden | **Einspinnen**: freistrampeln, ein Freund schneidet dich los |
| Geißelspinne (groß) | Tiefe | tastet mit langen Fühlern | **Peitschenhiebe**, schlagen den Schild weg |
| Höhlenspinne (klein) | Höhle | in Gruppen über die Decke | **Giftspritzer** |

**Dungeons und Bosse** (derselbe Baukasten): `spinne_nest.py` (Körper) und `spinne_nest_clips.py` (Bewegungen: `kunst1` … in der Reihenfolge ihrer Künste, `schlaf`, `erwachen`, `hieb`; bei der Sternenweberin heißen sie wie ihre Angriffe).
Im Spiel: `entity/dungeon/monster/DungeonSpider` (Eisspinne, Spinnling, Netzweberin klettern, lauern, seilen sich ab), `entity/miniboss/SpiderBoss` (was der Zeichner wissen muss), `SilkDrop` (neue sechste Kunst der Königin: an die Decke, Kreis am Boden, Sturz),
`client/renderer/spider/DungeonSpiderRenderer`, `SpiderBossRenderer`, `client/renderer/voidrealm/StarWeaverRenderer`. Die alten Modelle, Bemalungen und die Mooslinge sind fort.

**Geckos und Echsen** (Einstellung „Aussehen der Spinnen“, intern weiter `MOOSLING`, damit alte Einstellungen gelten; `ModClientConfig.lizards()`): zu jeder Spinne eine Echse mit denselben Namen, Längen und Marken ihrer Bewegungen
(`echse.py`, `echse_clips.py`, `echse_nest.py`, `echse_nest_clips.py`; `python3 echse_clips.py pruefe` vergleicht alle mit den Spinnen). Statt des Fadens eine Ranke, statt eines Beins verliert sie den Schwanz, auch die Bossleisten zeigen Echsen
(`textures/gui/boss_bar/echse_*.png`).

**Jagdspinne und Basilisk laufen über Wasser** (`CrawlingSpider.floats`, `getLiquidCollisionShape` 14 von 16 hoch). **Eingesponnen** (`Webbing`, `Webbed`, `client/spider/WebClient`): COCOON und NET halten fest, FROST bremst, GRIP ist der Griff der Spinne; vier bis zwölf Rucke mit der
Sprungtaste, ein Freund schneidet auf einen Hieb los. Wer kein Spieler ist, strampelt von selbst; Bosse und alles über 300 Leben zerreißt die Seide.

**Nach Änderungen an den Körpern:** `cd tools/wesen; python3 ausgeben.py spinne ART…` und `python3 ausgeben.py echse ART…`, Seide mit `python3 seide.py`, Bossleisten mit `bossbar_textures` (Elemente `spider_queen`, `spider_knight`, `brood_mother`, `star_weaver`), Eier mit `tools/items_eggs_spinnen.py`.

**Vorführungen:** Bilder `spinnen_natur`, `echsen_natur` (jede Art in ihrer Heimat), `spinnen`, `echsen`, `nestspinnen`, `nestechsen`, `nestleisten`, `spinnen_netz` (eingesponnen, eigener Blick), `spinnen_nacht`, `spinnen_tempo` (Rechenzeit); Filme `film_spinnen_…` und `film_echsen_…`
(`angriff1..4`, `falltuer`, `decke`, `faden`, `wasser`, `gang1..3`, `kante`), `film_nest_…` und `film_nestechse_…` (`koenigin`, `ritter`, `brutmutter`, `sternweberin`, `dungeon`). In den Filmen steht die Zeit still und geht je Bild einen Tick weiter: Was an `ServerTickEvent` hängt,
muss `tickRateManager().runsNormally()` fragen, sonst läuft es dort fünfmal so schnell.
Tests: `spider_*` (32), `miniboss_*`, `nest_*`, `dungeon_monster_*`, `star_weaver_*`, `voices_*`.

**Licht auf Seide:** Der Zeichner von Minecraft beleuchtet Vorder- und Rückseite einer Fläche getrennt (Rückseite: Licht von unten, also dunkel). Seide ist deshalb immer so gewickelt, dass die Vorderseite zum Betrachter zeigt (`Silk.behind`); der Kokon hat
außen die Vorderseite, innen ist er dunkel. Beim ersten Versuch war er verkehrt herum gewickelt und sah aus wie grauer Stein. Haltefäden zum Boden reißen mit jedem Ruck (`WebClient.stays`).

**Stand 31.12., 7:05: Vorschau 12 ist geschickt** (Commit 316b8bf5, 1547 Spieltests grün), sein Urteil ist offen.

**Stand 31.12., 6:05:** Die Kostprobe (Film „Spinnen Kostprobe.mp4“, Tafeln „Spinnen 1 Freie Welt.jpg“ und „Spinnen 2 Bosse und Geckos.jpg“, alles in `/home/claude/werk/ausgabe/spinnen/`) ist um 5:53 geschickt, mit der Frage, ob es eine 10/10 ist. **Offen: sein Urteil.**
Übersetzt und geprüft (Läufe ns1 bis ns6: alle Tests grün, jede Attacke im Film gesehen). Als Nächstes: Vorschau 12 bauen (Netzwerk-Fassung 32) und schicken; dann auf sein Urteil eingehen.

---

## Folgen für Bedrock (ruht, erst wenn er es sagt)
Alles hier ist neu (Gestalten, Attacken, Felder, Riese). Die alten Kriechertexturen `textures/entity/creeper/` und `CreeperGeometry` gibt es nicht mehr.
