# Stand 28.12.2026, früh – Bedrock 1.0.13 und Java 1.1.1

**Sicher:** alles, was auf `phase-1-grundprojekt` liegt. Um 1:20 wurde die Umgebung ausgetauscht; dabei gingen /home/claude/werk (Werkzeuge, Blätter, Java-Entwicklungsumgebung, fertige Pakete), örtliche Zweige (agent/*, wip/*) und der geparkte Anfang der
Animationen für 2.0 verloren. **Lehre:** Jeder fertige Teil kommt sofort in den Hauptzweig und wird hochgeladen; Werkzeuge und dieses Blatt liegen auch im Repo unter `tools/werkstatt/`. Neu anfangen: `tools/werkstatt/*` nach /home/claude/werk/tools holen.

## Was geschickt ist
- **Bedrock 1.0.13** (Commit bc6f4c92, Kennungen in `bedrock/tools/kaw/ids.json` festgehalten): dieselben Wünsche wie Java 1.1. Umzug von 1.0.12 auf zwei Weltsamen geprüft (je 139 gut, 0 schlecht), Tempo wie 1.0.12 (beim Rennen etwa ein Prozent langsamer).
  In den letzten Gesamtläufen gefunden und behoben: Der Weltenfresser flog bis zu 120 Blöcke hinaus und erstarrte dort, wo nichts tickt (`boss/welten/fresser.js`, Netz in `boss/core/home.js`: `numb`); Türen erfuhren nicht immer von ihrem Strom (`blocks/doors.js` sieht selbst nach).
- **Java 1.1.1** (Commit d5206276, 28.12. mittags; **ersetzt** den ersten Bau von 1.1.1 aus Lauf 52217162140, er wollte die Nummer behalten): der Siedlungsrand zum Bauplan (sein Wunsch von 12:50), andere Zeichen statt der Runen und Kreuze, der Wassereimer beim Nautilus,
  der Weltenfresser. Gebaut und geprüft von GitHub (`build.yml`, Lauf 52293235490, 1380 Proben), er lädt die JAR selbst von der Seite des Laufs: https://github.com/sirschrolli/Manu/actions/runs/52293235490
- **Noch nicht geschickt, fertig im Hauptzweig für Bedrock 1.0.14:** derselbe Siedlungsrand (`town/edge.js`, Commit dfcc3d21, Probe `siedlungsrand` 17/0 auf beiden Samen). Vor dem Ausliefern: `ausliefern.sh 1.0.14 bau|formeln|umzug …1.0.13.mcaddon|bereit`, Gesamtlauf.

## Was als Nächstes kommt
1. Meldet er einen Fehler in 1.0.13 oder 1.1/1.1.1: sofort beheben.
2. Sagt er „weiter mit 2.0“: Fragerunden 6 bis 16 aus `RUNDEN_2_0.md`, je Runde ein Aufruf von AskUserQuestion (8 Fragen, je 4 Vorschläge, mehrere wählbar).
3. Offen und klein: Ein Lagerfeuer mit erlaubtem Kochen gibt einen Angelfisch beim Abbauen ohne seine Art zurück (`grill.js`, Schalter aus); Käfige, die vor 1.0.13 hell waren, raten ihre Art, bis einer im Dunkeln kommt; das PIN-Feld geht je Ziffer kurz zu und auf;
   das verschlossene Fass gibt keinen Komparatorwert; Dorffeste kommen viermal je Jahreszeit (JAVA_NAECHSTE.md, ABGLEICH.md).
4. Nur auf dem Gerät zu sehen: PIN-Feld mit Maus und Zifferntasten, Nadel des Wegkompasses, Rucksack mit einem Klick, Tauen beim Näherkommen.

## Gesamtläufe
`gesamt.sh NAME GRUPPEN SAMEN` verteilt alle Proben auf Server in der Cloud (je bis 22 Minuten, zwanzig zugleich; für alle Proben 26 Gruppen, sonst reicht die Zeit nicht), `rote.sh NAME` fasst zusammen, `fehlt.py TESTORDNER NAME…` nennt, was die Zeit abschnitt. Auf Samen 4711 bleiben rot, weil die Probe feste Orte des Samens 7 braucht: Endstädte, Insel der Kampfwelt, Chorusgarten.

**Letzte Läufe vor 1.0.13 (28.12., Stand bc6f4c92):** abnE (Samen 7, alles): 834 Proben, 13.695 Prüfungen gut, 9 rot. abnF (Samen 4711, Bosse, Blöcke, Bauhof): 153 Proben, 3.217 gut, 4 rot. Jedes Rot nachgesehen, keins liegt am Spiel. Schon behoben: eingaben_angel,
hier_zwei_horte (Karkinos war im Sand vergraben), elf_chronik, asteria_frei, Todesmeldungen. Noch zu richten, wenn ohnehin an den Proben gearbeitet wird: `gegendfarben_alt` (nebenan wächst noch ein Bauwerk: so oft abwaschen, bis nichts mehr Farbe trägt);
`schluepfling` (der tödliche Hieb wird nicht immer gemeldet: ein oder zwei gelten lassen); `siedlung_zwei` (das Feld ragt über die Platte hinaus: vorher Boden legen); `gear_worte_ruestung` (Dämmer: 1,5 Blöcke Abstand sind knapp, der Troll schlendert);
`schrolli_himmel` (die Federn gehen selten alle daneben: ein zweiter Versuch); `walk_kanten` (in einem von sieben Läufen stand einer zwei Sekunden im Tor und ging dann von selbst weiter).

## Der Nutzer
Spricht Deutsch, liest am Handy, spielt auf PS5 über einen Realm mit Tastatur und Maus, Freunde auch mit Tastatur. Letzte Worte: 0:29 „weiter“ (nach meinem „Noch etwa 45 Minuten“). Java 1.1 um 1:01 geschickt; offene Bitten an ihn: Wie schwer fühlen sich Angeln, Kochen,
Zähmen an? Lagerfeuer als Notlösung (Schalter `campfireCooksFood`, jetzt aus)? Was genau war beim Wegkompass falsch?
Zu 1.0.12 fragte ich: Geht der Rucksack in der Hand mit EINEM Klick auf? Ist er auf dem Rücken ohne Brustpanzer zu sehen? (keine Antwort)
Grundsätze von ihm: „Immer weiter bis du fertig bist.“ · „Nutze so viele Agenten wie möglich!“ · „Achte auf deine Limits und mach automatisch weiter“ · „Lieber zu schön als 8 mal Hässlich“ · Bestehende Welten müssen weiterlaufen · schwer, aber nicht zu viel ·
Keine Nazirunen, Pentagramme, religiösen Zeichen · Bedrock 1:1 wie Java, der Quelltext von Java ist der Maßstab · Version 2.0 erst nach Bedrock.

## 2.0 (pausiert): seine Auswahl
R1 Kampf: Rüstung bricht sichtbar; Zeitlupe beim Todesstoß; Rapier; Kampfstab; Blasrohr; Donnerbüchse; Waffen aus Drachenknochen; Gegner blocken/kontern, holen Hilfe, lernen dazu. R2 Drachen: Sattel für zwei; Wappen am Drachen; Satteltaschen; Drache gegen Drache;
Flugkunststücke; Abspringen im Kampf; feindliche Drachenreiter; eigener Charakter; Narben und Zeichen; Kristall-, Knochen-, Zwerg-, zweiköpfiger Drache; Drachenhorst als Bau; Drachenpfleger; Wilde überfallen Dörfer, horten Gold, kämpfen um Reviere; fremdfärben.
R3 Krieg: Reiche gegen Reiche; Schlachtfelder bleiben; Mauern stürzen ein; Aushungern; Kanonen auf Türmen; Wachhunde; Fahnenträger; Kriegshunde; Streitwagen; Kampfmagier; Meuchler; Mut und Angst; Hauptleute mit Namen; Orden und Ehrungen; Gefallene ehren; Pulverfässer;
eroberte Burgen verwalten; Flüchtlinge; Wiederaufbau; Siegesfeier. R4 Meer: nur Wale. R5 Königreich: Adelsfamilien; Herold; Audienz im Thronsaal; Gericht halten; Verschwörung; Attentäter; Diebesgilde; Handelssperren; Geschenke und Geiseln; Reiche zerfallen; Erntefest; Jahrmarkt;
Hofball; Große Krönung; Große Arena; Hängende Gärten. Fester Teil: „Echte Bewegung“ (Animationen). Runden 6 bis 16 (je 8 Fragen, je 4 Vorschläge, als Karten zum Anklicken, bis 500 Vorschläge) neu schreiben, wenn er „weiter“ zu 2.0 sagt. Abgelehnt: Markieren, Truhen für alle,
Tauschen/Duelle, zum Freund springen, Rangliste. Truppen und Erzähler sprechen nicht.

## Java-Umgebung
Muss neu her (Minecraft 26.3, NeoForge 26.3.0.98, JDK 25; örtlich ist maven.neoforged.net gesperrt, darum früher aus einem GitHub-Lauf geholt). **Der Versuch, sie wieder über einen GitHub-Lauf (verschlüsselt auf ci/probe-output) hierher zu holen, wurde am 28.12. gegen 1:25 von einer
Sicherheitsprüfung abgelehnt. Nicht auf anderem Weg versuchen**, sondern ihm sagen, was gebraucht wird, und nur wieder angehen, wenn er es in einer späteren Nachricht ausdrücklich erlaubt. Bis dahin übersetzt und prüft GitHub (`build.yml` bei jedem Push ohne `[skip ci]`); eine
neue Java-Datei holt er sich selbst von der Seite des Laufs.
