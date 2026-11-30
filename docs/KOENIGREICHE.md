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
an einer leicht verschobenen Stelle auf ebenem, offenem Land, nicht im Meer, weit genug von Drachennestern, dem
Siegelkreis und den Stammburgen. Felder, in denen oder nahe denen eine Stammburg steht, gehören zum Stammland ihres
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

| Größe | Bauplatz | Besatzung | Was dazugehört |
|---|---|---|---|
| Bergfried | etwa 25 × 25 | 6–8 | hoher Wohnturm mit Saal und Banner, kleine Ringmauer, Tor |
| Burg | etwa 45 × 45 | 12–16 | Ringmauer mit Ecktürmen, Torhaus, Bergfried mit Thronsaal, Kaserne, Stall |
| Festung | wie die Stammburg | 20–28 | die große Burg in der Bauweise des Reichs |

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
6. Spieltests, Vorführung, Bildtafel, Doku – Version 3.0.0.
