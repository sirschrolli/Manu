# Abdeckung: Klänge, Musik, Umgebung, Teilchen, Nebel und Himmel

„fertig“ heißt: im Addon und mit Proben auf Mojangs Server geprüft (`tests/ambience.js`, `tests/ambience_welten.js`), die Dateien selbst mit `tools/pruefe_klaenge.py --ton`
gegen die Originale. Gehört und gesehen hat es dort niemand: Das kann nur ein echtes Gerät.

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Neu in 4.0.11: Musik der Kämpfe | fertig | Schalter in der Chronik („Klänge und Teilchen“) statt in den Klangoptionen. Kämpfen zwei Bosse, bleibt es wie in Java bei dem, mit dem es begann. Wechselt das Stück, verklingt das alte in einem Drittel einer Sekunde (vorher war es im Film zwei Sekunden still). |
| Neu in 4.0.10: Musik der Welten | fertig | Die Titel stehen im Fenster „Klänge und Teilchen“ („Jetzt läuft: …“): Bedrock kennt diese Anzeige nicht. Die Pausen bestimmt Bedrock; das erste Stück einer Welt ist ihr eigenes, danach jedes zweite (Oberwelt, Nether, End: jedes dritte). |
| Neu in 4.0.9: Eigene Stimmen – die letzten Leihgaben | fertig | |
| Neu in 4.0.8: Eigene Stimmen – die Ungeheuer | fertig | |
| Neu in 4.0.7: Eigene Stimmen – die Bosse in Menschengestalt | fertig | |
| Neu in 4.0.6: Eigene Stimmen – die Erzmagier | fertig | |
| Neu in 4.0.5: Eigene Stimmen – die Drachen | fertig | |
| Neu in 4.0.4: Eigene Stimmen – Menschen und Wesen der Nacht | fertig | Bis Fassung 1.0.4 sprachen Priesterin, Archäologin, Wanderin, Heroldin, Händlerinnen, Bürgerinnen und Dorfbewohnerinnen mit Männerstimmen. Soldaten und Krieger schreien aus dem Script (nur das kennt ihre Namen), nicht mehr doppelt. |
| Neu in 4.0.3: Eigene Stimmen – Wildnis, Wüste und Meer | fertig | |
| Neu in 4.0.2: Eigene Stimmen – Dungeons und Kerker | fertig | |
| Neu in 4.0.1: Natürlichere Klänge | fertig | |
| Neu in 4.0.0: Ein Maß für alle Klänge | fertig | Pegel wie die Originale (im Mittel 0,2 dB daneben), dieselben Reichweiten: Rufe und Gesten der Wesen tragen wie in Java 16 Blöcke mal ihre Lautstärke, Schmerz und Tod mindestens so weit. Bei Bossen, Zaubern und Orten zählt die Weite, für die die Klangdatei gemacht ist – in Java endet mancher davon früher, weil ihr Server ihn nicht weiter schickt. |
| Klänge der Welt | fertig | Auf Wunsch des Auftraggebers seltener und nicht dauerhaft: Teppiche schweigen zwischendurch ganz (in Java nur leiser), Einzelklänge erklingen gut halb so oft. Geprüft wird alle zwei Sekunden, darum setzt ein Biom bis zu zwei Sekunden nach dem Betreten ein (Java: eine halbe). |

Zu den Stimmen: Ruhe, Schmerz, Tod und Schritte spielt das Spiel selbst (`rp/sounds.json`), Brüllen, Biss, Hieb und Zauber gehören zu den Gesten (`scripts/data/voices.js`), alle mit den
Untertiteln der Java-Mod (Bedrock: Einstellungen → Bedienungshilfen). Was zu einer Tat gehört (der Blick des Basilisken, das Lachen des Kobolds, das Netz des Ventor), spielt das Thema, das
die Tat baut; `tools/pruefe_klaenge.py ZIEL --still` nennt, was davon noch niemand spielt.

Was kein eigenes Kapitel hat:

| Was | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Untertitel | fertig | Alle 1.072, deutsch und englisch. |
| Teilchen | fertig | Alle eigenen und jedes aus Minecraft, das die Mod benutzt, unter ihrem Java-Namen. Neu: „Teilchen: viele, wenige, keine“ (fürs Handy). |
| Nebel, Himmels- und Wasserfarben | fertig | Alle 69 Biome. |
| Gemalter Himmel über Abgrund, Weltenschlund und Schöpfung | fertig | Bedrock lässt den Himmel selbst nicht bemalen: Risse, Sonnenrad, Galaxie und Planeten sind große Leuchtbilder rund um den Spieler, an derselben Stelle wie in Java. Berge, die mehr als 60 Blöcke entfernt sind, liegen dahinter. Mit „Teilchen: keine“ entfällt er. |
| Schwebendes in der Luft (Sporen, Funken, Asche) | fertig | Rund um jeden Spieler höchstens 16 Teilchen je zwei Sekunden (in Java bis zu 300 je Sekunde). Auch in den elf Landschaften von Minecraft, die in Java etwas dazubekommen; die weiße Asche der Tafelländer zeigt das Spiel selbst. |
| Wer schläft, schweigt | fertig | Bosse geben Laute erst, wenn sie erwacht sind (die sechs Magier raunen wie in Java auch vorher); im Bett redet kein Dorfbewohner; ein Dorfbewohner, der zum Vampir wurde, klingt wie einer. |
| Musik der Kämpfe und Siegesklang | fertig | Themen und Stufen wie in Java. Bei zwei Bossen bleibt es beim Stück des ersten; gewonnen ist erst, wenn beide liegen. Die Musik läuft, bis der Boss seinen Tod ausgespielt hat, dann der Siegesklang – auch nach Schrolli (in Java folgt auf ihn nichts). |
| Lautstärken und Schleifen | fertig | Alle 2.104 Verweise auf unsere Klangdateien haben Lautstärke und Tonhöhe der Java-Fassung. Die 48 Dateien, die in der Schleife laufen (Klangteppiche, Kampfmusik), haben an der Naht weder Loch noch Knacks, Länge und Pegel sind die des Originals. |
| Raumklang (Hall in Höhlen und Hallen) | entfällt | Bedrock bietet Addons keinen Zugriff auf den Klangraum. |
| Ton 37,3 MB statt 99 MB | fertig | Musik stereo mit 32 kHz (rund 60 kbit/s), Klänge im Raum mono; je Laut zwei Spielarten (Rufe drei) statt bis zu vier, unhörbare Enden sind ab. Alles ab drei Sekunden streamt das Gerät, statt es beim ersten Mal ganz auszupacken. |

## Anzeigen am Bildschirm

Alle 22 Anzeigen der Java-Mod (`registerAbove`/`registerBelow` in `client/`), geprüft am Rechenmodell in drei Lagen (Tastatur, Tippen, Handy; `tools/leiste_vorschau.py`) und mit Proben auf dem
Server (`tests/anzeige.js`, `held.js`, `besondere.js`, `tore.js`, `ereignisse_sterne.js`, `dungeon_gruppe.js`). Die Regeln dazu – feste Etagen, kein Bildwechsel im Spiel, alles in einer Nachricht –
stehen im Kopf von `tools/kaw/anzeigen.py`, `tools/kaw/leiste.py` und `bp/scripts/core/screen.js`.

| Anzeige in Java | Stand | was anders ist |
|---|---|---|
| Heldenleiste, Herzen, Rüstung (`HeroHud`, `HeroHearts`, `HeroArmor`) | fertig | Herzen und Rüstung in Schichten mit Farbe und Zahl; Gift, Wither, Frost färben sie. |
| Mana, Zauber, Fähigkeit (`ManaHud`, `SpellHud`, `AbilityHud`) | fertig | Rechts neben der Schnellleiste zusammen; der Schatten läuft ab, bei „bereit“ blitzt die Fassung auf. Die Taste steht nicht dabei: Bedrock verrät sie nicht. |
| Vampir (`VampireHud`) | fertig | Fledermaus und zwanzig Tropfen statt Stufe und Erfahrung, der Tagesstand als Hinweis darüber. |
| Aufstieg, Unsterblichkeit (`HeroLevelUpOverlay`, `ImmortalOverlay`) | fertig | Ring, Strahlen, Funken und Medaille spielt das Gerät selbst ab. |
| Gruppe, am Boden, Treffer in Folge (`GroupHud`, `DownedOverlay`, `ComboHud`) | fertig | |
| Kapitelkarte (`ChapterCardOverlay`) | fertig | |
| Sanduhr, Flüche des Dungeons (`HourglassHud`, `DungeonCurseClient`) | fertig | |
| Soldat im Blick (`SoldierHud`) | fertig | Zwei Zeilen über der Schnellleiste. |
| Himmelswacht (`SkyWardHud`) | fertig | gehört den Bossen (`tools/kaw/skyward.py`). |
| Fernrohr (`StargazeHud`) | fertig | Name, Segen und Faden oben im Bild. |
| Zusehen im Dungeon (`DungeonWatchClient`) | fertig | Name, zehn Herzen und Tasten unten im Bild, wo sonst die Schnellleiste ist. |
| Stein unter dem Blick des Basilisken (`BasiliskClient`) | fertig | Der Stein wächst in Schritten von fünf Hundertsteln; langsamer umsehen kann Bedrock nicht. |
| Schimmer im Feentor und Gezeitentor (`FaePortalOverlay`, `TideGateOverlay`) | besser | Ziehende Schwaden und Funken statt des groben Blockbilds, dazu eigene Farben für Schattentor, Leeren- und Abgrundriss. |
| Lichtblitze des Schöpfers, Name der neuen Bühne (`CreatorClient`) | fertig | Das weiße Licht kommt von der Kamera und liegt zugleich über der Anzeige; darin steht, wohin der Hof sich wandelt: „Das Firmament“, „Das Herz der Sonne“. |

Wegweiser, Wegkompass, Aufträge, Ruf und Belagerung haben auch in Java keine eigene Anzeige, nur Zeilen über der Schnellleiste. Hier zeigen Wegweiser und Kompass dazu Pfeil und Entfernung und einen
Stern auf der Ortungsleiste.

**Was das kostet** (`tools/anzeige_kosten.py`, Bilder und Texte je gezeichnetem Bild in Ruhe): Minecraft allein 30, die Fassung 1.0.3 42, heute 50 (45 Bilder und 5 Texte, geschätzt 257 µs; Minecraft 175, 1.0.3 240). Eine Nachricht löst 109 Rechnungen aus (1.0.3: 110).
