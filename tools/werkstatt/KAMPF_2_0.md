# Version 2.0, Teil 9: Der Held kämpft (seit 31.12.2026, 12:20)

**Warum:** Die Drachen sind fertig (Vorschau 13 bis 15). Als Nächstes kommt, was er in Fragerunde 1 (Kampf) gewählt hat, dazu der feste Teil „Echte Bewegung“ (22.12.: Animationen gehören in 2.0).
Am 28.12. gingen die ersten Versuche dazu verloren; davon liegt nichts mehr vor.

**Seine Wahl (Fragerunde 1):** Rüstung bricht sichtbar · Zeitlupe beim Todesstoß · Rapier · Kampfstab · Blasrohr · Donnerbüchse · Waffen aus Drachenknochen · Gegner blocken/kontern, holen Hilfe, lernen dazu (das ist seit Vorschau 5 fertig, `KI_2_0.md`).

**Regel aus den Creepern:** Erst zeigen, dann viel darauf bauen. Also zuerst eine Kostprobe (Film) der neuen Bewegungen des Spielers, dann die Waffen.

## Bauplan
1. **Bewegungen des Spielers** – nur auf dem Bildschirm (kein Server, keine Welt betroffen), abschaltbar in den Einstellungen.
   - Gerüst: die Maße des Minecraft-Menschen wie bei den Zombies (`tools/entitygen/zombies/rig.py`), dazu die Lage der Waffe in der Hand. Sprache der Bewegungen: `rulers/moves.py` (`Clip`: `to`, `swing`, `through`, `spin` …).
     Neuer Ordner `tools/entitygen/held` (rig, moves, clips, film, export) → `assets/kingdomsatwar/held/held.moves`, gelesen von `RulerMotion`.
   - Im Spiel: `client/moves`. Das Modell des Spielers und seine Rüstungen bekommen Ellbogen, Knie, Taille über `ZombieJoints.split` (die Bilder der Skins bleiben), die Haltung legt `HeroAnimator` darauf, die Waffe folgt dem Handgelenk.
   - Was er tut: stehen, laufen, rennen, schleichen, springen, fallen, landen, schwimmen, klettern; je Waffenart eine eigene Haltung und eine Folge von Hieben (jeder Klick der nächste). Der Treffer fällt wie bisher im Augenblick des Klicks:
     Die Hiebe holen darum kaum aus und schwingen lang nach. Bogen, Armbrust, Schild, Essen behalten die Arme von Minecraft.
   - Eigene Sicht (erste Person): Die Waffe fährt denselben Bogen.
2. **Neue Waffen:** Rapier, Kampfstab, Blasrohr mit Pfeilen, Donnerbüchse, Waffen aus Drachenknochen (Knochen von wilden Drachen, `entity/dragon/wild`; je Art eine Farbe und eine kleine Eigenheit). Modelle mit `tools/kueche` (Formen → Bild und 3D-Modell).
3. **Rüstung bricht sichtbar:** Gegner verlieren Helm, Schulterstücke, Schild; beim Spieler zeigen sich Risse.
4. **Zeitlupe beim Todesstoß** eines Bosses.

## Stand
- 12:40: Plan steht, Schnittstellen nachgesehen (Protokoll `sig1`).
- 14:42: Bewegungen fertig, Kostprobe geschickt („Java 2.0 Kostprobe Neue Bewegungen.mp4“). **Offen: sein Urteil, 1 bis 10.**
- 15:45: Neue Waffen, brechende Rüstung und Zeitlupe gebaut (Spieltests `hero_arms_*` grün), Film in Arbeit.

- 16:21, sein Urteil: **„Die Animationen von Spielern sehen noch sehr klobig aus und sind eher eine 2/10“.** Auf der Karte (≈17:55) hat er alles vier angekreuzt: Knicke in Arm und Bein, es ruckelt, die Hiebe,
  Laufen und Rennen. Stil: **drei Fassungen derselben Szene als Film zeigen, er wählt.** Die Vorschau 16 (Waffen fertig) kommt erst, wenn die Bewegungen passen.
  Woran es lag: Ellbogen und Knie sind harte Scharniere (zwei Kisten), ein Hieb dauerte nur 2 bis 3 Bilder und stand danach still, und die Filme hatten 20 Bilder je Sekunde (`ShowcaseRunner.Step.record` mit
  `parts` zeichnet jetzt echte Zwischenbilder).
- 18:55, neu gerechnet: **runde Gelenke** (`client/moves/SoftCube`: Arme, Beine und Leib biegen sich im Bogen statt an einer Kante, auch unter Rüstung; `ZombieJoints.splitInPlace`), **träges Mischen**
  (`HeroAnimator.Blend`: Schwung bleibt erhalten), Gang mit festen Füßen und Hiebe, bei denen Hüfte, Brust, Arm und Klinge nacheinander kommen und jeder Hieb dort beginnt, wo der letzte endet.
  Werkzeug: `tools/entitygen/held/stil.py` (drei Fassungen des Schwerts), `fluss.py` + `alle.py` (dieselbe Rechnung für alle Waffen, Stationen aus den alten Beschreibungen), `weich.py` (Vorschau ohne Spiel).
  Die drei Fassungen A (gerade Glieder), B (runde Gelenke), C (Actionspiel) liegen als `held/stil_a|b|c.moves` im Spiel, **nur für die Vorführungen** `seite_*`, `vorn_*`, `stil_*`: vor der nächsten Datei löschen
  (`cd tools; python3 -m entitygen.held.export --stil a` baut sie wieder).
- **19:15: Film „Java 2.0 Bewegungen Drei Fassungen.mp4“ geschickt. Offen: schreibt er A, B oder C** (auch gemischt, etwa „Laufen wie B, Hiebe wie C“)?
- 19:20 bis 20:00, für jede der drei gleich nötig und fertig: alle Waffen und Grundbewegungen neu (`waffen.py`, `grund.py`; `held.moves` enthält sie in Fassung B). Was die alten Bewegungen klobig machte, war vor allem dies:
  der Unterarm klappte bei starker Beugung um 180 Grad um (`rig.limb`; auch bei Herrschern, Truppen, Zombies, dort mit `tools/moves_glatt.py` geheilt), der Ellbogen sprang, sobald der Arm an seiner festen Richtung vorbeikam
  (`rig.ellbogen`), und der vorgebeugte Leib überholte die Hände, die Arme blieben eingeknickt (`stil.schulter`: Die Hände gehen jetzt mit den Schultern). Zwischen zwei Bildern rechnet das Spiel auf einer Kurve
  (`RulerMotion.Clip.curve`), jeder Hieb hat seinen Takt in der Datei. **Fassung C für alle:** `stil.waehle("c")` vor dem Ausgeben; **Fassung A:** jede Bewegung durch `stil.Gerade`.
  Prüfen: `/tmp/vs/pruefe_moves.py` (Sprünge zwischen den Bildern), im Spiel `schau_1` bis `schau_4` (alle Waffen), `schau_gang`, `schau_gang2`, `schau_ich1` bis `schau_ich3` (eigene Sicht), alle mit `DATEN=1` (sonst fehlen die Waffenarten).

- **≈21:08, seine Wahl (Karte): „B: Weiche Gelenke“.** Das ist der Stand von `held.moves`. Die drei Vergleichsdateien `stil_*.moves` sind aus der Mod genommen (wieder bauen: `export --stil a|b|c`).
- 20:20 bis 21:00: eigene Sicht beim Ausholen über den Kopf (der zweite Arm taucht nach unten weg, `FirstPersonMoves.draw`), runde Schweife (`RulerRenderer.round`), Hiebe im Laufen geprüft (`schau_lauf1` bis `3`): Beim Drehhieb drehen sich
  die laufenden Beine mit (`HeroAnimator.over`, `around`).

- **21:27: Vorschau 16 geschickt** (JAR, Film, Waffentafel). Offen: sein Urteil zu den Bewegungen. Filmszenen: `film16_*`, `schau_1` bis `3`, `schau_lauf1`; zusammengesetzt mit `tools/werkstatt/filme/film16_60.py`.

### So sind die Bewegungen gebaut (`client/moves`)
- `HeroStyle` (Waffenart nach Tags `moves/…`), `HeroAnimator` (mischt Gang, Haltung, Hieb, Halten), `HeroPose` (Haltung eines Bildes), `HeldGrip` (misst, wie ein Modell in der Faust liegt), `FirstPersonMoves` + `OwnView` (eigene Sicht: Hand und Spitze bleiben im Bild,
  dieselbe Rechnung wie `tools/entitygen/held/ich.py`), `HeroClicks` (Hieb, Griff oder Abbauen?). Bewegungen: `tools/entitygen/held` (`clips.py`, `mehr.py`, `neu.py`) → `held/held.moves`; Vorschau `cd tools; python3 -m entitygen.held.ich AUS.jpg CLIP[:WAFFE],…`.
- Kurze Bewegungen, die kein Hieb sind, schickt der Server als `HeroGesturePayload` (`arms/Gestures`: Parade, Blasrohr, Rückstoß). Was man hält (Stabwirbel, Zielen, Laden), liest `HeroAnimator.holds` aus dem Gegenstand; Namen auf `_ich` sind für die eigene Sicht gezeichnet und werden nicht gezähmt.
- Vorführungen: `helden_*` (Bewegungen), `waffen_neu`, `waffen_tun`, `waffen_ich` (neue Waffen), `film16_*` (Film zu Vorschau 16), `bruch`, `risse`, `zeitlupe`.

### Die neuen Waffen (`arms`, `registry/HeroArms`)
- **Rapier** (`RapierItem`, `Riposte`): rechte Taste pariert 9 Ticks lang Hiebe von vorn (Bosse: ein Viertel kommt durch), danach binnen 50 Ticks ein doppelter Stich.
- **Kampfstab** (`BattleStaffItem`): fegt durch alle vor dir (65 %); gehalten wirbelt er bis zu 5 Sekunden: Geschosse prallen ab, Hiebe von vorn halb, alle 8 Ticks ein Schlag für jeden, der nahe kommt.
- **Blasrohr** (`BlowgunItem`, `DartEntity`, `Slumber`): lautlos (kein `PROJECTILE_SHOOT`); Pfeile, Gift (7 s, Stufe II), Schlaf (4,5 bis 13 s je nach Größe, wacht bei einem Treffer auf; Bosse und alles über 400 Leben nicht; `LivingEntityMixin` macht reglos).
- **Donnerbüchse** (`BlunderbussItem`): 44 Ticks laden, zehn Kugeln (2,6 bis 0,6 Schaden, 20 Blöcke), Rückstoß, 48 Blöcke weit zu hören (`Senses.noise`, `WildDragon.noise`), unter Wasser nichts, im Regen zündet es in 18 % der Fälle nicht.
- **Drachenknochen** (`Dragonbone`, `DragonboneItem`, `DragonboneBowItem`, `DragonArrowEntity`): je Art Schwert, Axt, Speer, Bogen; Feuer brennt, Eis friert beim dritten Treffer ein, Blitz springt beim dritten über, Natur vergiftet und heilt, Erde verbeult, Wasser stößt fort. Knochen von wilden Drachen
  (1 bis 3) und Drachenbossen (3 bis 5).
- Formen, Bilder, Pfeile: `tools/kampf_waffen.py` → `HeroWeaponShapes`; Klänge: `tools/audio/waffen_klang.py` → `sounds/item/arms`.

### Rüstung bricht, Zeitlupe (`client/arms`)
- `ArmorBreak`: Stufen nach dem Leben (unter 70, 42, 18 %): Schultern ab, Helm ab, Schild und Beintaschen ab. Truppen ziehen die Stücke aus dem Kleiderschrank aus (`TroopLook`, `worn`), wer echte Rüstung trägt, verliert den Helm und bekommt Risse; die Stücke fliegen als `ArmorDebris` davon (nur auf
  dem Bildschirm). Spieler: Risse nach Verbrauch (50, 75, 90 %), `CrackedArmor` malt sie auf jedes Rüstungsbild (`ArmorTextureMixin` an NeoForges `ClientHooks.getArmorTexture`; Vorlage `tools/ruestung_risse.py`).
- `FinalBlow` (Server: wer dabei war, ist kurz geschützt) und `SlowMotion` (Bildschirm: `MinecraftMixin` streckt die Dauer eines Ticks, Balken, näherer Blick; danach holt die Uhr mit 120 % auf). Beides abschaltbar (`armorBreaks`, `slowMotion`).
