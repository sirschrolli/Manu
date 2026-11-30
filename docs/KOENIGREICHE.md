# Königreiche (3.0) – Plan

Der große Umbau der Reiche, gewünscht am 30. November 2026: Jedes Dorf gehört zu einem Reich, es gibt viele Reiche, jedes
sieht anders aus und hat Stärken und Schwächen, die Burgen sind verschieden groß, man kann verhandeln und Grenzen setzen,
und im Mehrspieler spielt man mit- oder gegeneinander. Die Schritte stehen in [FAHRPLAN.md](FAHRPLAN.md).

## Grundsätze

- **Alte Welten bleiben ganz:** Die vier großen Reiche (Eisenmark, Rabenstein, Dornfels, Silberau) mit ihren Stammburgen und
  allem, was dort schon geschehen ist (erobert, im Krieg, Tribut), bleiben, wie sie sind. Ihr Zustand ist unter ihrer
  Kennung gespeichert, und die ändert sich nicht.
- **Neue Reiche ohne Speicherballast:** Ein kleineres Reich lässt sich allein aus seiner Kennung wieder erzeugen – Name,
  Herrscher, Wappen, Bauweise, Größe der Burg, Stärke und Schwäche. Gespeichert wird nur, was geschieht (erobert, Krieg,
  Tribut, Verträge).
- **Schwer und karg bleibt es:** Tribut, Beute und Verträge folgen der kargen Beute der Mod.

## Das Land

Die Oberwelt ist in Felder von 1024 × 1024 Blöcken geteilt. In jedem Feld kann der Sitz eines kleineren Reichs liegen –
an einer leicht verschobenen Stelle fast überall an Land (Biom-Tag `has_realm_seat`; auch am Hang bis 14, notfalls 20 Blöcke
Unterschied), nicht im Meer, an der Küste, im Fluss, im Sumpf oder im Hochgebirge, weit genug von Drachennestern, dem
Siegelkreis, den Stammburgen und den Dörfern. Felder, in denen oder nahe denen eine Stammburg steht, gehören zum Stammland ihres
großen Reichs.

Wem ein Ort gehört, entscheidet der nächste Sitz (gewichtet: große Reiche und große Burgen reichen weiter). So gehört
jeder Ort – und damit jedes Dorf – zu einem Reich.

Alte Welten: Ein Sitz zählt nur, wenn seine Burg steht oder ihr Chunk noch nicht erzeugt ist (dieselbe Prüfung wie beim
Suchen von Bauwerken). In schon erkundeten Gegenden entstehen keine neuen Burgen; ihr Land fällt an die nächsten Reiche.

## Die Kennung

- große Reiche: `eisenmark`, `rabenstein`, `dornfels`, `silberau` (wie bisher);
- kleinere Reiche: `r_<x>_<z>_<prüfwert>` – das Feld und ein Wert aus dem Startwert der Welt, aus dem alles Übrige
  folgt. So kennt auch der Spielclient Farben und Namen der Krieger, ohne dass mehr übertragen wird.

## Ein Reich

| Eigenschaft | Auswahl |
|---|---|
| Art | Königreich, Herzogtum, Fürstentum, Grafschaft, Markgrafschaft, Baronie |
| Name | zusammengesetzt (etwa Falkenstein, Eschenau, Wolfsgrund) |
| Herrscher | König/Königin, Herzog/Herzogin … mit Vornamen und Beinamen |
| Wappen | Feld- und Zeichenfarbe, Bordüre, Wappenzeichen |
| Bauweise | Stein, Dach und Holz (passend zur Gegend: Sandstein in der Wüste, Fichte im Schnee) |
| Burg | Bergfried, Burg oder Festung |
| Stärke | etwa reiche Schatzkammer, starke Besatzung, gute Schützen, Reiterei, großes Heer, Händler |
| Schwäche | etwa arm, kleine Besatzung, schwache Schützen, langsam, uneinig, karge Vorräte |

## Die Burgen

Jede Burg hat ihren eigenen Entwurf (`CastleDesign`), der aus der Kennung des Reichs folgt – keine gleicht der anderen:

| Größe | Ringmauer | Besatzung | Was dazugehört |
|---|---|---|---|
| Bergfried | 23–29 × 21–29, ohne Wehrgang | 7 | hoher Wohnturm mit Thronsaal, kleine Ringmauer mit Ecktürmchen, Torbogen oder Torturm, Unterstand, Brunnen |
| Burg | 31–43 × 31–41, mit Wehrgang | 14 | Ecktürme, oft Schalentürme, Torturm oder Torhaus, Bergfried mit Thronsaal, Kaserne, Stall, Schmiede, Brunnen |
| Festung | 47–57 × 45–55, mit Wehrgang | 22 | große Ecktürme, Schalentürme, Torhaus, großer Bergfried, zwei Kasernen, Stall, Schmiede, Brunnen |

Was wechselt: Größe und Seitenverhältnis der Ringmauer, Mauerhöhe, Strebepfeiler, runde oder eckige Ecktürme mit Kegel-, Helm-,
Zelt- oder Zinnendach, Schalentürme, das Tor (Torbogen, Torturm, Torhaus aus zwei Türmen), Lage (Mitte oder Ecke), Größe, Höhe und
Dach des Bergfrieds (Zeltdach, Spitzdach, flach mit Wachtürmchen) und die Lage der Gebäude im Hof.

**Im Gelände:** Mauern, Türme und Torbau stehen auf einem Fundament aus dem Sockelstein des Reichs bis zum Boden; nur der Hof wird
eingeebnet und bekommt den Boden der Gegend; zu hohes Gelände dicht an der Mauer wird abgetragen; der Weg zum Tor führt als Rampe
oder Hohlweg ins Land. Die Burg entsteht erst nach Bäumen und Pflanzen (Schritt „oberste Schicht“): innen wird freigeräumt, außen
bleibt der Wald stehen, und Schnee fällt danach auf Mauern und Dächer.

## Die Schritte

1. **Umbau ohne neue Inhalte:** Das Reich ist kein festes Aufzählungsglied mehr, sondern ein Wert mit Kennung; der Zustand
   ist nach Kennung gespeichert, Krieger tragen die Kennung. Alle Spieltests laufen wie vorher.
2. **Erzeugte Reiche und das Land:** Felder, Sitze, Gewichtung, Namen, Wappen, Bauweise, Stärken und Schwächen;
   `/kaw realms` zeigt die Reiche der Umgebung.
3. **Die Burgen:** Bergfried und Burg neu, die Festung aus der Stammburg; Besatzung, Herrscher, Eroberung und Tribut für
   jedes Reich.
4. **Dörfer:** Jedes Dorf zeigt das Banner seines Reichs; wer ein Dorf betritt, erfährt, wem es gehört; Krieg mit einem
   Reich spüren auch seine Dörfer.
5. **Stärken und Schwächen wirken** (Besatzung, Tribut, Heerhaufen, Handel).
6. Spieltests, Vorführung, Bildtafel, Doku – Version 3.0.0 (alles erledigt).
