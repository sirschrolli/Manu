# Version 2.0, Teil 8: Die Drachen (seit 31.12.2026, 7:10)

**Warum:** Creeper und Spinnen sind geschickt. Für die Drachen hat er in Fragerunde 2 (21./22.12.) schon gewählt, also darf daran gebaut werden, ohne neu zu fragen. Angekündigt am 31.12. um 7:08 („Ich fange jetzt mit den Drachen an … Willst du lieber etwas anderes,
schreib es einfach.“), um 7:31 zwei Bildtafeln geschickt („Drachen 1 Die sechs Arten.jpg“, „Drachen 2 Die Köpfe.jpg“ in `/home/claude/werk/ausgabe/drachen/`) mit der Frage, ob sie ihm so gefallen. **Sein Urteil ist offen.**

**Seine Wahl (Fragerunde 2):** Sattel für zwei · Wappen am Drachen · Satteltaschen · Drache gegen Drache · Flugkunststücke · Abspringen im Kampf · feindliche Drachenreiter · eigener Charakter · Narben und Zeichen · Kristall-, Knochen-, Zwerg- und
zweiköpfiger Drache · Drachenhorst als Bau · Drachenpfleger · Wilde überfallen Dörfer, horten Gold, kämpfen um Reviere · fremdfärben. Dazu der feste Teil „Echte Bewegung“.

**Vorbild für das Aussehen:** `docs/bilder/dragon-warfare-drachenarten.jpg` (sein Bild mit den sechs Arten). Regel bleibt: keine fremden, glatten Drachenmodelle in die Mod.

## Bauplan
1. **Gestalt** (`tools/wesen/drache.py`): Jedes Glied ist für sich gerade gebaut (Hals und Schwanz längs z, Beine längs y, Flügel längs x), erst die Haltung biegt es. `Rohr` + `Schuppung` = Leib mit Schuppenreihen, `Bau` = alles, was eine Art ausmacht, `ALTERSMASSE` = fünf
   Altersstufen mit eigenen Maßen (Schlüpfling: großer Kopf, runde Augen). Die rechte Seite ist das Spiegelbild der linken (`info["spiegel"]` in `gestalt.py`, spart ein Drittel der Bilder). Würfel 1,5 Bildpunkte, Kopf 0,5.
   `python3 drache.py schau|kopf AUS.jpg [ART…] [-alter N]`.
2. **Flughaut** (`Haut` in `drache.py`, im Spiel `BeastShape.Skin` und `client/dragon/DragonSkin`): ein Gitter, dessen Punkte an mehreren Knochen hängen; der Wind wölbt es.
3. **Bewegungen** (`tools/wesen/drache_clips.py`, 29 Stück, eine Datei für alle: `drache_bewegung.beast`): Die Beine stehen darin als Ziele ihrer Füße; jeder Drache beugt seine eigenen Beine danach (`loese` in Python, `DragonPoser.step` in Java).
   `python3 drache_clips.py bogen AUS.jpg CLIP [ART] [-alter N]`.
4. **Im Spiel:** `client/dragon/DragonPoser` mischt Stehen, Gehen, Galopp, Sitzen, Schlafen, Flug, Gleiten, Schweben, Sturz und legt darüber, was er gerade tut (`DragonEntity.act()`); Füße stehen auf dem wirklichen Boden (`DragonFooting`), der Schwanz folgt der Bahn.
   `client/renderer/DragonRenderer` zeichnet. Ausgeben: `cd tools/wesen; python3 ausgeben.py drache [ART…] [bewegung]`.
5. **Vorführungen:** `drachen_arten`, `drachen_alter`, `drachen_hang`, `dragonanim_NAME` (walk, run, fly, glide, bank, land, breath, roar, bite …).

## Fertig (Vorschau 13)
- **Die sechs Arten** in fünf Altersstufen, 31 Bewegungen, Füße auf dem wirklichen Boden, Hals und Schwanz folgen.
- **Ausrüstung** (`tools/wesen/drachenzeug.py`): Stahl- und Draconiumpanzer, Drachensattel für zwei, Satteltaschen (27 Fächer); `client/dragon/DragonGear`. Reiter sitzen im bewegten Sattel (`DragonRiders`, Mixin `HumanoidModelMixin`).
- **Drachenfenster** (Inventartaste auf seinem Rücken; Rechtsklick auf Drachen, die noch zu jung zum Reiten sind): `entity/dragon/DragonMenu`, `client/dragon/DragonScreen`.
- **Hiebe:** Biss vor ihm, Pranke dicht vor der Brust, Schwanz hinter ihm (`DragonEntity.strike`); getroffen wird erst, wenn die Bewegung dort ankommt.
- **Odem** aus dem wirklichen Maul (`client/dragon/DragonBreathFx`), wen er trifft, entscheidet `DragonBreath`.
- **Vier seltene** (`dragon/DragonBreed`, `tools/wesen/drachen_selten.py`): Kristall (Odem geht durch Rüstung), Knochen (zehrt, heilt ihn), Zwerg (Schulter, `entity/dragon/Perch`), zwei Köpfe (Feuer und Eis). Eier aus den Eiern der Elementdrachen (Rezepte), jedes brütet an seinem eigenen Ort (`ElementalDragonEggBlock.canIncubate`).

## Danach
- **Boss-Drachen** (Pyrrhon, Glaciara, Voltarion, Verdantis, Terragon, Thalassa, Nyxar): Sie haben noch die alten Kastenmodelle und fallen neben den neuen ab. Plan: neue Haut aus demselben Baukasten; ihre Angriffe stehen als Winkel in `client/boss/DragonMotion` und werden darübergelegt.
- Dann: Charakter, Narben, Färben, Wappen, Kunststücke, Abspringen und Auffangen, Drache gegen Drache, Horst, Pfleger, wilde Drachen (Hort, Überfälle, Reviere), feindliche Reiter.
- Aufräumen: `DragonModel`, `DragonArmorLayer`, `DragonGeometry`, `DragonArmorGeometry` und ihre Bilder, sobald nichts mehr sie benutzt.
