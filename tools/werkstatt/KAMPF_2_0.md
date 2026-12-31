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
