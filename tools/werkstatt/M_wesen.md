# M-wesen: Unterschiede bei Tieren, Monstern, Begleitern, Reittieren, Drachen (28.12.2026)

Je Zeile: was er sähe · Java · Bedrock · Stand. „Behoben" heißt: Tafel angesehen und von Mojangs Server gelesen, im Spiel selbst (Farbmischung, Klang) nicht gesehen.

Zwei Ursachen erklären fast alles:
- **A:** `entity/<wesen>.entity.json` von uns ersetzt die Beschreibung von Minecraft ganz. In Java erweitern unsere Zeichner die des Spiels, dort blieb alles erhalten.
- **B:** Der Java-Export nahm jede Bewegung nur im Ruhezustand des Wesens auf. Wer dabei schlief, an Land lag oder aufrecht stand, dem fehlte sie im Wachen, Schwimmen oder Rennen.

## Funde
| Nr | Was er sieht oder hört | Java | Bedrock | Stand |
|---|---|---|---|---|
| 1 | **Kriecher blitzt vor dem Explodieren nicht weiß auf** | `monster/PlantCreeperRenderer` | `kaw/mitgift.py: creeper` | behoben in 0e01a740 |
| 2 | Vom Blitz geladener Kriecher ohne blaue Hülle | CreeperPowerLayer | ebenso | behoben in 0e01a740 |
| 3 | Aschenkönig unter halbem Leben ohne Schutzhülle | `nether/AschenkoenigRenderer.ShieldLayer` | `mitgift.py: wither` | behoben in 0e01a740 |
| 4 | Wolfsrüstung (mit Rissen, gefärbt) am Wolf unsichtbar; Halsbänder von Wolf und Katze immer rot; Schwanz zeigt die Gesundheit nicht; schüttelt sich nicht | `wild/WildWolfRenderer` | `mitgift.py: wolf, cat` | behoben in 0e01a740 |
| 5 | Geschirr und Brille der Wolkenqualle unsichtbar | `rare/CloudJellyRenderer` | `mitgift.py: ghast` | behoben in 0e01a740 |
| 6 | Tiefenhüter stumm (Auftauchen, Schnüffeln, Brüllen, Graben), keine Erdkrumen | Klänge des Spiels | `mitgift.py: warden` | behoben in 0e01a740 |
| 7 | Stumm auch Gürteltier, Kamel, Schnüffler, Knarz, Windgeist, Nautilus | ebenso | `mitgift.py` | behoben in 0e01a740 |
| 8 | Nachtmahr ohne Staubfahnen, Biene ohne Nektar, Magier ohne Funken, Verwüster ohne Sterne, Delfin und Nautilus ohne Blasen | Teilchen des Spiels | `mitgift.py` | behoben in 0e01a740 |
| 9 | Reiter (Zombie, Skelett, Borstling … auf Spinne, Pferd, Schreiter) STEHEN auf dem Reittier | HumanoidModel `isPassenger` | `mitgift.py: rider` | behoben in 0e01a740 |
| 10 | Enderman hält den Block nicht, zittert nicht; Keiler stoßen nicht; Papagei sitzt und tanzt nicht; Magmawürfel streckt sich nicht; Panda frisst und niest nicht; Axolotl gleitet starr; Ertrunkene schwimmen nicht | Modelle des Spiels | `mitgift.py` | behoben in 0e01a740 |
| 11 | Pferde ohne Schweifschlag und ohne gefärbte Lederrüstung; Wildkatze trug ein Halsband (in Java nicht) | `farm/FarmHorseRenderer` | `mitgift.py: horse, wildcat` | behoben in 0e01a740 |
| 12 | 29 eigene Wesen rieselten und glimmten nicht (Irrlicht, Feen, Seelenreiher, Aschengeist, Vampir, Geister …) | `isClientSide`-Teile der Wesen | `kaw/schimmer.py` | behoben in 0e01a740 |
| 13 | **Strahl des Wächters** hatte kein Bild (Name „beam" fehlte), er schoss vermutlich unsichtbar; Auge schielte fest zur Seite; Schwanz stand krumm und still; Fluch des Uralten nicht durchscheinend | `monster/ReefGuardianRenderer` | `mitgift.py: guardian` | behoben in e046f988 |
| 14 | Tintenfische: Fangarme stehen beim Schwimmen starr ab, statt zu schlagen; keine Drehung | `water/InkfishRenderer`, SquidModel | `mitgift.py: squid` | behoben in e046f988 |
| 15 | Lohe brennt vor dem Schuss nicht (daran sieht man ihn kommen) | Blaze.isOnFire | `mitgift.py: blaze` | behoben in e046f988 |
| 16 | Junge Borstlinge (auch zombifizierte) sind schmale halbe Erwachsene statt Ferkel mit großem Kopf | `BorstlingBabyGeometry` | `entity_looks.py: OWN_YOUNG` | behoben in e046f988 |
| 17 | Schwefelwürfel zeigt den verschluckten Block nicht, blitzt mit TNT nicht | `monster/BrimstoneCubeRenderer` | `mitgift.py: cube` | behoben in e046f988 |
| 18 | Biene dreht sich beim Stich nicht, behält den Stachel | BeeModel | `mitgift.py: bee` | behoben in e046f988 |
| 19 | Hühnerreiter gibt es nicht (Huhn nicht reitbar für junge Zombies); vom Blitz getroffenes Schwein verwandelt sich nicht | Spiel | `minds/chicken.json`, `minds/pig.json` | behoben in e046f988 (Probe grün) |
| 20 | Beim Zähmen steht „Wolf" statt „Timberwolf" (ebenso Katze, Pferd, Papagei, Lama, Fuchs, Esel, Maultier) | `getTypeName` der Tiere | `companions/breeds.js`, `bond.js` | behoben in 20f9a3b1 (Probe grün) |
| 21 | Kaltblut, Falbe und Pony laufen gleich schnell wie alle | `farm/FarmHorse.applyBreedBuild` | `beasts/horse.js` (nur neue Pferde) | behoben in 20f9a3b1 (Probe grün) |
| 22 | Schwanz des sitzenden Drachen liegt nicht so eng um ihn wie seit Java 1.1 | `DragonEntityMotion.sit` | `entity_looks.py: curled` | behoben in e046f988 |
| 23 | **Mimik gleitet auf starren Beinen**, wenn sie einen jagt, und die Zunge steht wie ein Brett heraus (B) | `MimicModel` | `kaw/gangart.py: mimic` | behoben in e046f988 |
| 24 | **Zyklop gleitet**: wach bewegt er kein Bein (Bereich m-bosse, Ursache B) | `CyclopsRenderer.Model` | `gangart.py: cyclops` | behoben in e046f988 |
| 25 | **Vögel und Greif rudern im Flug mit den Beinen**, als liefen sie (Eule, Rabe, Brieftaube, Möwe, Flamingo, Greif, Seelenreiher) | Modelle: `speed * (1 - fly)` | `gangart.py: STRIDE` | behoben in e046f988 |
| 26 | Spinnen, Salamander, Moorschnapper, Pilzling, Kristallkriecher, Magier und einige Bosse machen zu kleine Schritte | `Math.min(1, walkAnimationSpeed * 1.4f … 2f)` | `gangart.py: STRIDE` | behoben in e046f988 |
| 27 | Papagei trippelt zu Fuß nicht | ParrotModel | `gangart.py: parrot` | behoben in e046f988 |
| 28 | **Lohe und Magmawürfel sind im Dunkeln schwarz** (in Java leuchten sie voll), Aschenkönig, Leuchtkrake und Mondmotte zu dunkel | `getBlockLightLevel` = 15 | `mitgift.py: BRIGHT` | behoben in e046f988 |
| 29 | Reiter des Urelchs schwebt einen Drittelblock über dem Sattel | `passengerAttachments(1.82)` | `minds/primeval_elk.json` | behoben in e046f988 (Probe grün) |
| 30 | Gestohlener Fisch im Schnabel der Sturmmöwe und die Beute im Maul des Fuchses sind unsichtbar | `StormGullRenderer.CarryLayer`, `WildFoxHeldItemLayer` | `mitgift.py: gull, fox` | behoben in e046f988 |
| 31 | Leine sitzt vermutlich am Boden statt am Hals: Keine unserer Gestalten hatte den Haken dafür | `Leashable` | `mitgift.py: leash` (80 Wesen) | behoben in e046f988 |
| 32 | **119 Wesen verschwinden am Bildrand**, während ihr halber Leib noch zu sehen sein müsste: Drachenbosse mit offenen Schwingen (bis zwölf Blöcke zu schmal, halb so hoch wie nötig), Ghast, Zyklop, Höhlentroll, Tiefenhüter … | (Java misst den Leib) | `kaw/sichtkasten.py`, gemessen in jeder Bewegung | Ghast, Wolkenqualle, Aschenkönig in e046f988, alle in 83b502a6 (*) |
| 33 | **Splitterwächter, alle sechs Erzmagier und acht Wächter der Dungeons sehen einen nie an**, auch mitten im Kampf (Uhrmacher, Spinnenkönigin, Spinnenritter, Pilzkoloss, Myzelmutter, Messingwächter, Sandpharao, Schakalwächter). Sie sind schlafend aufgezeichnet (B) | Modelle: `yRot * wake` | `gangart.py: GAZE` | 83b502a6 (*) |
| 34 | **Werwolf** jagt auf allen vieren im Schritt eines Aufrechten statt im Galopp (B) | `WerewolfModel`, `run` | `gangart.py: werewolf` | 83b502a6 (*) |
| 35 | **Hai und Anglerfisch beißen mit geschlossenem Maul** (B: an Land aufgezeichnet) | `SharkModel`, `AnglerfishModel` | `kaw/gesten.py`, `beasts/sea.js` | 83b502a6 (*) |
| 36 | Nachtwidder scharrt vor dem Ansturm nicht, taumelt nach dem Aufprall nicht, keine Sterne um den Kopf | `NightRamModel` | `gesten.py`, `beasts/shadow.js` | 83b502a6 (*) |
| 37 | Kobold gräbt mit leerer Hand und ohne einen Schlag | `KoboldModel`, `pick` | `entity_table.py`, `gesten.py`, `beasts/kobold.js` | 83b502a6 (*) |
| 38 | Riesenschildkröte kriecht im Wasser weiter, die Flossen schlagen auch in voller Fahrt nur im Ruhetakt, der Stoß (Springen) hat keine Bewegung (B) | `GiantTurtleModel`, `swim`, `dash` | `gangart.py: giant_turtle`, `gesten.py: dash` | 83b502a6 (*) |
| 39 | Seelenreiher stürzt mit schlagenden Flügeln statt mit angelegten | `SoulHeronModel`, `tuck` | `gesten.py: dive` | 83b502a6 (*) |
| 40 | Nachtschwinge 15 bis 30 % zu klein, Biss 6 statt 7 bis 8 | `NightWingEntity`: Phantomgröße 1 oder 2 | `minds/night_wing.json` | 83b502a6 (*) |
| 41 | Trächtige Meeresschildkröte ohne Eier am Bauch | TurtleModel `hasEgg` | `entity_table.py: turtle` | 83b502a6 (*) |
| 42 | Glutwurm schlängelt in der Lava doppelt; Tiefenaal und Schlickkrake schwimmen schief; Vampir schlenkert beim Jagen mit den Armen; Kobold hält die Fackel beim Schleichen zu hoch (B) | Modelle | `gangart.py` | 83b502a6 (*) |

(*) an einzelnen Wesen gezeichnet und angesehen, die Formeln hat Mojangs Server gelesen (32 von 32 Dateien); im ganzen Paket noch nicht gebaut und dort nicht geprobt.

Geprüft an e046f988: Formelprobe 427 von 427 Dateien, Serverprobe `wesen_mitgift` 7 gut, `wesen_rassen` 304 gut, keine Fehlerzeile im Protokoll.

## Geht nicht oder anders
- Leben und Sprungkraft je Pferderasse (Kaltblut +6 Leben, Pony springt niedriger): Beides lost das Spiel dem normalen Pferd selbst aus, ein Script kann es nicht ändern.
- Hai spritzt an der Oberfläche: Das Gerät weiß nicht, wann ein Wesen die Oberfläche durchbricht.
- Spielarten von Minecrafts Wesen lost jedes Gerät für sich aus (steht schon in früheren Berichten): Zwei Spieler können denselben Zombie verschieden sehen.
- Vampir ohne Lederschritte: Bedrock kennt je Schritt nur einen Klang. Mit dem Leder (in Java kaum hörbar, 12 %) verlöre er die Schritte auf dem Boden.
- Auf dem normalen Pferd sitzt der Reiter gut einen Zehntelblock tiefer als in Java: Unser Pferd ist wie dort ein Zehntel größer als das von Minecraft, den Sitz bestimmt das Spiel.

## Ohne Befund (verglichen, gleich)
- Formen, Bilder, Leuchten aller Wesen und Spielarten gegen den Java-Export (`wesen_schau.py --vergleich`), Junge, Gezähmte, Gesattelte.
- Drachen: sechs Arten, alle Stufen, zwölf Bewegungen gegen neue Java-Bilder (`dragonanim`, `drachen_kampf`). Zentaur (fünf Gestalten, Galopp, Tritt), Riesenschildkröte (verkriecht sich), Basilisk (Versteinern).
- Beute aller 137 eigenen Wesen mit Beutetabelle (Gegenstände, Mengen, Aussichten), Münzen und karge Beute der Monster. Bosse lassen ihre Beute aus Scripts fallen, die habe ich nicht geprüft.
- 205 Wesen: Leben, Schaden, Tempo, Rückstoß, Rüstung, Sichtweite, Erfahrung, Körpermaße, Feuerfestigkeit, Stufenhöhe, Atmen, Untote und Gliederfüßer, Rufabstände, Stimmen, Schritte.
- Spawns: Gewichte, Rudelgrößen, Licht, Höhe, Boden, Aussichten je Art; Verteilung der Spielarten (Graugans 75 %, Hausgans 25 % …), auch nach Biom.
- Futter, Zucht, Aufwachsen, Locken; Sitzhöhen aller Reittiere; Spawn-Eier (250, jedes mit eigenem Bild).
- Wer seine Art ruft, wenn er geschlagen wird: Hirsch, Keiler, Gans, Mammut, Krabbe, Zentaur, Umbrer-Wächter, Triton, Drache.
- Java 1.1 gegen Bedrock (Stichproben): Zähmen, Kobold, Mimik, junge Drachen weichen aus, Odem verschont Umstehende, zurückgeschlagener Splitter.

## Offen
- Zombies mit Speer (selten) halten ihn wie eine Keule.
- Der Rissjäger ruft sein Rudel nicht, wenn man ihn schlägt. Er jagt ohnehin jeden, den er sieht.

Werkzeug: `bedrock/tools/wesen_schau.py` (neu) zeichnet jedes Wesen in jeder Lage wie das Gerät, legt es neben die Java-Aufzeichnung und misst die Sichtkästen.
