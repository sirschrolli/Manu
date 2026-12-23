# Abdeckung: Siedlung, Dörfer, Handel, Herberge, Karawane, Architekt, Umbrer, Meervolk

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft (`tests/town*.js`, `tests/walk*.js`, lange Läufe in `tests/lang/town_*.js` und
`tests/lang/absturz_siedlung.js`).

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Neu in 1.0 Beta 17: Eine Geschichte, die man zusammen erlebt | fertig | (Teil Siedlung:) „Was jetzt hilft“, Bilder über den Köpfen (Hunger, Bett, Arbeit, Baum, Lager voll), Reihenfolge der Baustellen, Ausbessern, Abreißen, Glocke, Stimmung. Alles in Fenstern zum Antippen statt in Reitern. |
| Neu in 1.0 Beta 16: Schneller und ohne Altlasten | fertig | (Teil Siedlung:) Was hängt, kommt zuletzt; am Ende sieht der Baumeister noch einmal nach. Reste aus einer vorigen Welt gibt es nicht: Bedrock startet die Scripts mit jeder Welt neu. |
| Neu in 1.0 Beta 15: Die Siedlung arbeitet weiter, auch ohne dich | fertig | Auch nach einem Absturz des Servers geht nichts verloren und nichts doppelt (`absturz_siedlung`). |
| Neu in 1.0 Beta 14: Die Arbeit läuft wieder | fertig |  |
| Neu in 1.0 Beta 13: Bauen ohne Rätsel, Bewohner ohne Hänger | fertig | Was fehlt, steht als Bild mit Menge über dem Baumeister, über dem Banner, im Stadtfenster und im Chat. Den Rahmen hält man durch Antippen fest und kann ihn dann verschieben und drehen (am Handy mit einem Finger). |
| Neu in 3.2.12: Herberge | fertig | In drei von fünf Dörfern (Fachwerk und Norden; im Marktflecken immer) steht sie am Dorfrand, nach dem Plan der eigenen Siedlung – sofern sich ein ebener Platz findet; Lehm- und Pfahldörfer haben keine. Die Karte der Reisenden zeigt wie alle Karten der Mod Richtung und Entfernung statt eines gezeichneten Landes. |
| Neu in 2.3.1: Kartentisch und Handelskarawane | fertig | Die Landkarte besteht aus Zeichen (Dörfer, Bandenlager, das gewählte Ziel in Gold; ein Zeichen je 480 Blöcke), denn das Land unerzeugter Gegenden verrät Bedrock den Scripts nicht. Vor der Karawane laufen Händlerlamas mit ihren eigenen Decken. Kasse und Ladung leert man im Fenster, nicht mit einem Trichter. |
| Neu in 2.3.0: Marktstand und Blutpfad | fertig | (Teil Marktstand:) Auf der Theke liegen sechs Waren der Warengruppe, von der am meisten ausliegt, nicht jede einzelne. Kasse und Auslage im Fenster, nicht mit einem Trichter. |
| Die Dörfer der Umbrer | fertig | (Teil Bewohner:) tauschen, erzählen, Wachen. Die Dörfer selbst: Bauwerke. |
| Dörfer und Dorfbewohner | fertig | (Teil Bewohner:) 17 Berufe mit Bett, Arbeitsplatz und Tageslauf, Handel gegen Münzen, Gerüchte (geduckt antippen oder der erste Knopf im Laden). Hängt eine Haustür am Hang in der Luft, legt das Dorf Stufen davor an; führt auch dann kein Weg hinein (selten, am Steilhang), steht der Bewohner nach zwei Sekunden drinnen. (Im tiefen Schnee unter Ästen bleibt selten einer ein paar Sekunden stecken, dann hebt es ihn weiter.) Die Dörfer selbst: Bauwerke. |
| Münzen, Siedlung und Krönung | fertig |  |
| Dragon Architect: eigene Baupläne | fertig | Schematiken einlesen und ablegen **entfällt**: Ein Addon darf keine Dateien lesen oder schreiben. Statt gemalter Ansicht und Grundriss nennt der Plan Größe, Preis und Baustoffe. Eine Großbaustelle (ab 40 Blöcken Breite) wächst wie in Java Abschnitt für Abschnitt (16 × 16), hier von der Vorderseite nach hinten: Alle Baumeister arbeiten zusammen am selben, nicht jeder an seinem eigenen; ihre Karte steht im Fenster der Baustelle. Die Königsburg (300 × 300) liegt als fertiger Bauplan bereit – gebaut wird immer der Abschnitt, in dessen Nähe ein Spieler ist. |
| Das Meervolk und die Meeresdörfer | fertig | (Teil Bewohner:) vier Berufe in dreißig Gestalten, handeln, singen; Tritonwachen stoßen und werfen. Die Dörfer selbst: Bauwerke. |
