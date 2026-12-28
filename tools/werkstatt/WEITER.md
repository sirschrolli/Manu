# Stand 28.12.2026, 1:30 – neu geschrieben, nachdem die Umgebung um 1:20 ausgetauscht wurde

**Sicher:** alles, was auf `phase-1-grundprojekt` lag (f1aa6f60 = Java 1.1, wie um 1:01 geschickt, samt Bedrock-Hauptzweig nach 1.0.12). **Verloren:** /home/claude/werk (Werkzeuge, Blätter, Java-Entwicklungsumgebung, fertige Pakete), örtliche Zweige
(agent/*, wip/*), der geparkte Anfang der Animationen für 2.0, die Fragerunden 6 bis 16 zu 2.0. **Lehre:** Jeder fertige Teil kommt sofort in den Hauptzweig und wird hochgeladen; Werkzeuge und dieses Blatt liegen auch im Repo unter `tools/werkstatt/`.

## Was gerade läuft
Bedrock 1.0.13 = dieselben Wünsche wie Java 1.1 (Blatt BEDROCK_1013.md). Helfer (Arbeitsbäume /home/claude/werk/agenten/NAME, Zweige agent/NAME, Schluss 3:15): q-welt (A Jahreszeiten, Tauen, Spawner, Boote, Weglaterne), b13-kueche (B), b13-schloss (C Fassschloss,
Reparatur, Zauberstab, Splitter), b13-wesen (D Kobold, Mimik, Zähmen), q-drachenbild (E Wegkompass, Wappen, Bilder, Rucksack). Danach: `tools/uebernehmen.sh NAME…` (lädt gleich hoch), `pruefe_js.sh`, `vollbau.sh`, Gesamtlauf auf Mojangs Server,
Umzugsprobe von 1.0.12 (Paket 1.0.12 aus Commit 8ecf6371/bac5711a neu bauen), `bedrock/tools/ids.py ORDNER --festhalten 1.0.13`, .mcaddon packen, schicken, pushen.
Im Hauptzweig schon drin und noch nicht ausgeliefert: Rucksack-Aussehen (Riemen, Umhang, Schwingen), Mitregent-Texte, Drachen, Werkzeugabnutzung, Schild im Sattel, Rucksack auf Stufen.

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
Muss neu her (Minecraft 26.3, NeoForge 26.3.0.98, JDK 25; örtlich ist maven.neoforged.net gesperrt, darum früher aus einem GitHub-Lauf geholt). Bis dahin übersetzt und prüft GitHub (`build.yml` bei jedem Push ohne `[skip ci]`), eine Datei zum Verschicken braucht aber die örtliche Umgebung
oder einen anderen Weg vom Lauf hierher.
