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

## Land und Grenzen (3.0.1)

**Grenzsteine der Reiche** (`RealmBorders`): Auf den Linien eines Rasters von 64 Blöcken wird alle 16 Blöcke nachgesehen, wem das Land
gehört; wechselt der Herr, sucht eine Halbierung die Stelle auf den Block genau. Dort steht der Stein – seine Vorderseite zeigt zum
Reich davor, möglichst quer zur Grenze (dazu wird die Grenze acht Blöcke daneben noch einmal gesucht). Gesetzt wird zur Laufzeit,
sobald ein Spieler (kein Zuschauer) näher als 96 Blöcke ist und die Chunks geladen sind – nach dem Land, wie es gerade ist (mit den
stehenden Burgen), also auch in alten Welten. Nur auf gewachsenem Boden (Erde, Sand, Kies, Fels, Schnee, Terrakotta), auf einem freien
oder bewachsenen Platz, ohne Wasser und ohne Gebautes ringsum; nie in einer Siedlung oder im abgesteckten Land eines Spielers.
Erledigte Abschnitte merkt sich die Welt (`border_marks`), Abschnitte ohne Grenze kosten nichts.

**Grenzfrevel:** Wer einen Grenzstein der Reiche bricht (nicht im Kreativmodus), liegt mit beiden Reichen im Krieg (außer mit einem,
das er erobert hat); wer ihn anschlägt, liest vorher eine Warnung. Die Steine der Reiche geben nichts her.

**Wachtürme** (`RealmTowers`, Bauwerk `realm_tower`): Wo eine Grenze das Raster von 256 Blöcken kreuzt (nach dem Land, wie es bei der
Weltentstehung aussieht), steht bei etwa jeder zweiten Kreuzung ein Turm – auf der Seite eines der beiden Reiche, 10 bis 15 Blöcke
ins Land (±4 seitlich), nicht näher als 200 Blöcke an einem Sitz, nicht bei Dörfern, Nestern, Siegelkreis und Stammburgen, nie im
Wasser oder am Steilhang. Gebaut in der Bauweise des Reichs (nach dem Klima an seinem Sitz), Schritt „oberste Schicht“ (Schnee fällt
danach). Zwei Entwürfe:

| Entwurf | Gestalt | Plattform |
|---|---|---|
| eckig | Schaft 5 × 5 auf rauem Sockel, Eckquader, schmale Fenster | 7 × 7 auf Kragsteinen, Brüstung, vier Eckpfosten, Zeltdach, Glocke, zwei Laternen |
| rund | runder Turm (Halbmesser 3,2) mit rauem Sockel | Zinnenkranz, vier Pfosten, offener Umgang, Kegeldach, Glocke, Laterne |

Höhe der Plattform 10–12 (eckig) bzw. 11–13 (rund); innen Leiter, Luke, Zwischenboden und die Truhe der Wachstube
(`chests/realm/watchtower`: ein paar Pfeile, Brot, Fackeln, Schnur, Feuerstein, selten ein Fernrohr, ein paar Münzen); außen das Banner
des Reichs zur Grenze und über der Tür, die Fahne auf der Spitze.

**Die Turmwache:** ein Bogenschütze des Reichs auf der Plattform. Er sieht bis 48 Blöcke weit, greift aber nur an, wer mit seinem
Reich im Krieg liegt (Spieler, ihre Soldaten und Drachen; ist das Reich erobert, niemanden). Beim ersten Feind läutet er die Glocke,
und – höchstens alle fünf Minuten – zieht eine **Streife** aus: Bergfried 2, Burg 3, Festung und große Reiche 4 Krieger, ein großes Heer
einen mehr; vorn ein Fußknecht (mit Reiterei ein Ritter), dann Bogenschütze, Fußknecht, Armbrustschütze (gute Schützen: Bogenschütze).
Die Streife jagt den Entdeckten zwei Minuten lang, kehrt dann heim und verschwindet am Turm (spätestens nach weiteren zwei Minuten).
Eine gefallene Turmwache wird nicht ersetzt; in alten Welten prüft sie beim Laden, welchem Reich ihr Turm jetzt gehört.

**Das eigene Land** (`TownLand`): die Grenzsteine einer Siedlung (`town_lands`); ab drei Steinen die konvexe Hülle (dazu immer der
Umkreis der Siedlung). Höchstens 16 Steine, höchstens so weit vom Stadtbanner:

| Stufe | Lager | Weiler | Dorf | Marktflecken | Stadt |
|---|---|---|---|---|---|
| Reichweite der Steine | 80 | 112 | 144 | 176 | 208 |

Wer darf: wer die Siedlung regiert (Herr oder Mitregent), in ihrer Welt. Wessen Land es ist: erobert (vom Spieler oder einem
Verbündeten) – frei; von anderen erobert oder abgesteckt – nein; dicht an einer Burg (ihr Bauplatz plus 32 Blöcke) – nein; ein
fremdes Reich – **Landnahme**: der erste Stein wird mit einer Warnung zurückgegeben, wer ihn binnen einer Minute noch einmal setzt,
nimmt das Land, und das Reich liegt mit ihm und dem Herrn der Siedlung im Krieg; liegt man schon im Krieg, gilt es ohne Warnung.

Die Steine zeigen vorn ins Land das Wappen der Spieler (blau, goldenes Kreuz, goldener Rand), hinten den Nachbarn; abbauen können sie
nur die Herren der Siedlung; fällt einer (auch gesprengt), schrumpft das Land. Wer einen Grenzstein hält, sieht die Grenze (golden),
die Steine (kleine Säulen) und die Reichweite (blass) bis 64 Blöcke weit.

Im eigenen Land: Meldung beim Betreten (über der Leiste), Dörfer mit dem Wappen der Spieler und 10 % Rabatt für die Herren, keine
Grenzsteine der Reiche. **Wachen** (`LandWatch`): Ein Soldat, der Wache hält oder Streife geht und im Land einen Krieger eines Reichs,
einen Banditen oder einen Plünderer angreift, meldet es den Herren der Siedlung (wer, wie viele, wo vom Stadtbanner aus) und läutet
eine Glocke in bis zu sechs Blöcken – höchstens einmal je Minute und Siedlung.

## Verhandeln (3.0.2)

**Der Gesandte** (`RealmEnvoyEntity`, `realm_envoy`): An jedem Hof steht neben dem Herrscher ein Gesandter (Thron + (2, −1, 2) in
Burgkoordinaten, `CastlePlan#envoy`) – im Rock seines Reichs mit dem Zeichen auf der Brust, Barett mit Goldband und weißer Feder,
Umhang und einer gesiegelten Urkunde in der Hand. Er kommt mit der Burg (beim Bau) und in alten Welten, sobald die Burg geladen ist
und niemand im Saal zusieht; nicht in eroberten Reichen (bei der Eroberung verlässt er den Hof). Er kämpft nicht. Wer ihn angreift,
liegt mit dem Reich im Krieg und kann drei Tage nicht verhandeln; fällt er, kommt nach einem Tag ein neuer. Ist der Herrscher gefallen,
gibt es niemanden mehr, mit dem man verhandeln könnte.

**Wer durch das Tor darf** (`Diplomacy#welcome`): wer eine **weiße Fahne** hält (ein weißes Banner ohne Muster) – auch im Krieg –, und
wer im Frieden einen Vertrag mit dem Reich hat oder dem es Tribut zahlt. Die Krieger lassen sie in Ruhe (auch Turmwachen und
Streifen). Wer unter der weißen Fahne einen Krieger angreift, begeht **Verrat**: einen Tag gilt seine Fahne nichts, drei Tage
verhandelt das Reich nicht, und es ist Krieg. Wer mit einem Vertrag einen Krieger angreift, bricht ihn (Krieg). Eigene Soldaten
greifen die Krieger eines Reichs nur an, wenn ihr Herr mit ihm im Krieg liegt.

**Das Fenster des Gesandten** (Rechtsklick): der Gesandte im Bilderrahmen, darunter das Wappen, daneben Reich, Herrscher, Stärke und
Schwäche und wie man zueinander steht (im Krieg auch, wie viel seiner Besatzung das Reich verloren hat); darunter die Angebote, die
gerade passen (was noch nicht geht, mit dem Grund), unten Börse, Gefangene und Ehrenworte.

| Angebot | wann | Preis | Wirkung |
|---|---|---|---|
| Frieden | im Krieg | Sühnegeld: 4 Silber × Größe, weniger, je mehr Krieger das Reich verloren hat (bei der Hälfte nichts) | kein Krieg mehr; drei Tage Waffenruhe – wer sie bricht, ist wortbrüchig (drei Tage keine Verhandlung) |
| Unterwerfung | im Krieg, wenn das Reich die Hälfte seiner Besatzung verloren hat | – | Frieden, und das Reich ist tributpflichtig |
| Tribut | tributpflichtig | – (man bekommt) | je Tag 6 Bronze nach dem Reichtum des Reichs (halb so viel wie ein erobertes), höchstens sieben Tage, beim Gesandten abzuholen |
| Handelsvertrag | im Frieden | 3 Silber × Größe | 10 % Rabatt in den Dörfern des Reichs; seine Krieger lassen einen ziehen |
| Bündnis | Handelsvertrag seit drei Tagen | 1 Gold × Größe | 15 % Rabatt; seine Krieger greifen an, wer einen in der Nähe angreift; Waffenhilfe |
| Waffenhilfe | im Bündnis, alle drei Tage | – | 2–4 Krieger (Bergfried 2, Burg 3, sonst 4) folgen einen Tag lang und kämpfen an der Seite |
| Gefangene austauschen | Ehrenworte des Reichs und eigene Gefangene | – | je ein Ehrenwort gegen einen eigenen Soldaten |
| Lösegeld fordern | Ehrenworte des Reichs | – (man bekommt) | Ritter 2 Silber, Hauptmann 3 Silber (reiche Reiche anderthalbmal, arme halb so viel) |
| Freikaufen | eigene Gefangene | 3 Silber je Rang (der Grundrang zählt mit) | ein eigener Soldat kommt frei |

Größe: Bergfried 1, Burg 2, Festung 3, Stammburg 4. Was mit wem abgemacht ist, steht je Spieler im Zustand des Reichs
(`RealmState.Pact`: Vertrag und seit wann, Tribut und ab wann, letzter Frieden, Verweigerung, Waffenhilfe, Verrat).

**Krieg bricht Verträge:** Wer mit einem Reich in den Krieg zieht (einen Krieger erschlagen, Grenzfrevel, Landnahme, Verrat), dessen
Handelsvertrag, Bündnis und Tribut sind nichtig (`Diplomacy#war` statt `RealmState#declareWar`).

**Gefangene und Ehrenwort:** Ritter (30 %) und Hauptleute (20 %), die ein Spieler besiegt, ergeben sich manchmal, statt zu fallen: Sie
sinken auf ein Knie, legen Schwert und Schild ab, geben ihr **Ehrenwort** (ein gesiegelter Brief mit Rang, Name und Reich) und ziehen ab – für ihr Reich
wie gefallen, und es ist Krieg. Eigene Soldaten, die gegen Krieger eines Reichs fallen, geraten zu 40 % in **Gefangenschaft** – mit
allem, was sie sind (Rang, Erfahrung, Ausrüstung); höchstens sechs je Reich und Spieler, sonst geht der älteste verloren. Beim Gesandten
kommen sie frei (Austausch oder Freikaufen) und folgen wieder ihrem Herrn.

Drei neue Fortschritte: **Am Verhandlungstisch** (Frieden oder einen Vertrag schließen), **Auf mein Ehrenwort** (ein Ritter ergibt
sich) und **Waffenbrüder** (ein Bündnis).

## Reiche der Spieler (3.0.3)

**Was gilt** (`war/LordBonds`, Anhang `lord_bonds` an der Oberwelt): Bündnisse und Fehden zwischen zwei Siedlungen (mit Beginn), die
Waffenruhe nach einem Frieden (drei Tage) und je Vasall sein Lehen: Lehnsherr, Beginn, letzter abgerechneter Tag, offener Tribut
(höchstens sieben Tage) und gezahlter, der den Lehnsherrn noch nicht erreicht hat. Wird eine Siedlung aufgelöst, ist alles vergessen.

**Wie zwei stehen** (`war/PlayerRealms`): Das Reich eines Spielers ist die Siedlung, die er (als Herr oder Mitregent) regiert, wenn sie ein
Banner hat. Ein Lehen gehört zu seinem Herrn: Gezählt wird zwischen den obersten Siedlungen – derselbe Herr heißt „zusammen“, ein
Bündnis „verbündet“, eine Fehde „Feind“, sonst neutral. Daraus folgen die Heere (verbündet: `considersEntityAsAlly`; Feind: Soldaten
jagen die Soldaten des anderen und – nur mit PvP – ihn selbst), die Wachen (`LandWatch`: Feinde sind Eindringlinge, die Meldung geht
auch an den Lehnsherrn; wer als Feind das Land betritt, wird gemeldet) und der Grenztitel („verbündet“, „Feindesland!“, „dein Lehen“,
„dein Lehnsherr“).

**Was geht** (nur der Herr; Mitregenten sehen es): Bündnis anbieten (Frieden oder Waffenruhe), Fehde ansagen (nur im Frieden, nicht in
der Waffenruhe), um Frieden bitten (in der Fehde), den Lehnseid anbieten (wer Vasallen hat, nicht), Bündnis lösen, einen Vasallen
freilassen, sich vom Lehnsherrn lossagen (Lehnsbruch: Fehde). Ein Vasall verhandelt nicht selbst; mit ihm verhandelt man über seinen
Herrn. Angebote gelten fünf Minuten (nicht gespeichert); bieten beide dasselbe an, gilt es gleich. Der Herold ruft Bündnis, Fehde,
Frieden, Lehnseid, Freilassen, Lehnsbruch und Lösen für alle aus. Annehmen und Ablehnen gehen auch im Chat
(`/kaw reich annehmen|ablehnen <Kennung>`, zum Anklicken).

**Tribut:** je Tag nach der Stufe des Vasallen (Lager 3, Weiler 6, Dorf 9, Marktflecken 14, Stadt 18 Bronze), alle fünf Sekunden
abgerechnet: Die Schuld wächst je neuem Tag, der Vasall zahlt aus seinem Geldbeutel, sobald er da ist (im Kreativmodus nicht), der
Lehnsherr bekommt es, sobald er da ist.

**Das Fenster:** `TownView.LordView` je anderes Reich (Stand, über den Lehnsherrn bestimmt, Angebote, Waffenruhe in Tagen, Tribut und
Schuld, ob der Herr da ist, was der Betrachter tun kann); im Stadtfenster der Reiter „Reiche“ (`TownActions.REALM`).

## Herrschen (3.0.4)

**Wie regiert wird** (`war/ReignState`, Anhang `reign` an der Oberwelt, nach der Kennung der Siedlung): Steuer, Stimmung (0–100,
anfangs 60), Stadtkasse, der zuletzt abgerechnete Tag, Erlass (mit dem Tag seiner letzten Änderung), wann zuletzt der Heerbann kam,
wer sich gerade erhoben hat (und wie viele es anfangs waren), der Spion unterwegs (Reich, Mission, wer ihn schickte, wann er zurück
ist), der letzte Bericht und die Zahl der Lehensdörfer. Wird eine Siedlung aufgelöst, ist alles vergessen.

**Jeden Morgen** (`war/Reign`, alle fünf Sekunden aus `RealmWar` geprüft; nach einem Zeitsprung höchstens sieben Tage): Steuern
(je Bürger 0, 1, 2, 3, 4 Bronze; Marktrecht ein Viertel mehr) und der Zins der Lehensdörfer (4 Bronze je Dorf) fließen in die Kasse
(höchstens eine Woche Einkommen, mindestens 1 Gold; im Aufstand nichts); Festtage kosten 9 Bronze (oder enden); die Stimmung ändert
sich nach Steuer (+3, +1, 0, −3, −6), Erlass und Hunger (−5, wenn ein Drittel der anwesenden Bürger hungert). Unter 25 bricht mit
(25 − Stimmung) × 4 % ein Aufstand los (nicht mit strengem Recht, erst ab drei Bürgern), sonst wird der Herr gewarnt.

**Aufstand:** Ein Drittel der anwesenden Bürger (2 bis 6) erhebt sich (`CitizenEntity`, Zustand 1): Werkzeug oder Fackel in der Hand,
vorrangige Ziele (`RebelGoals`): zuschlagen (immer 3 Schaden), sonst auf der eigenen Seite des Banners zusammenrotten und Zuschauer
anfunkeln. Ziele sind Herr, Mitregenten (nicht im Kreativmodus) und deren Soldaten; die Soldaten des Herrn greifen sie ihrerseits an.
Bei 30 % Gesundheit gibt ein Aufständischer auf (Zustand 2: sitzt mit erhobenen Händen; Herr, Mitregenten und ihre Leute können ihm
nichts mehr tun). Sind alle besiegt (oder fort), ist der Aufstand niedergeschlagen: Stimmung mindestens 40, alle kommen zur Ruhe und zu
Kräften. Steuer „keine“ beendet ihn sofort (Stimmung +10). Wer nicht geladen war, kommt beim Laden zur Ruhe.

**Erlasse** (nur gekrönt, höchstens eine Änderung am Tag; ohne Krone gilt keiner): Marktrecht (Steuern +25 %, Händler im eigenen Land
+5 % Rabatt; −1), Frondienst (Baumeister: kürzere Pausen zwischen den Blöcken; −2), Wehrpflicht (Heerbann 3 statt 2 Mann je Dorf, alle
zwei statt drei Tage; −2), strenges Recht (kein Aufstand; −3), Festtage (+5; 9 Bronze am Tag). Ein Herold verkündet sie in der Siedlung.

**Lehen und Heerbann:** Lehensdörfer sind die Dörfer (keine Vampirdörfer) im abgesteckten Land (Hülle der Grenzsteine), einmal je
Minute gezählt. Der Heerbann: 2 Mann je Dorf (höchstens drei Dörfer) – Spießträger und Bogenschützen, Rekruten –, die dem Herrn
folgen und nach einem Tag heimgehen (`SoldierEntity.levyUntil`).

**Spione:** in die Reiche, die der Spieler gesehen hat (ohne eroberte und herrscherlose), 18 Bronze, einer je Siedlung, zurück nach
einem halben Tag. Gelingen zu 65 % (zerstritten +15, schwach besetzt +10, wehrhaft −10; 30–90 %), sonst je zur Hälfte vergebens oder
gefasst (`Diplomacy.war`). Pläne: Lage der Burg (Richtung, Entfernung von der Siedlung, Koordinaten) und Wachen; drei Tage +15 %
Schaden der eigenen Soldaten gegen seine Krieger (`Pact.intelUntil` für Herr, Mitregenten und Absender). Sabotage: drei Tage kein
Nachschub, seine Krieger −20 % Schaden (`sabotagedUntil` am Reich). Gerüchte: drei Tage ergeben sich Ritter und Hauptleute doppelt
so oft, Frieden ein Drittel billiger (`Pact.rumourUntil`).

**Das Fenster:** `TownView.ReignView` (nur für Herr und Mitregenten); im Stadtfenster der Reiter „Herrschaft“ mit vier Feldern
(`TownActions.TAX`, `DECREE`, `TREASURY`, `LEVY`, `SPY`); hat das Fenster viele Reiter, zeigen die nicht gewählten nur ihr Bild.

## Ritterturniere (3.0.5)

**Die Schranken** (`tourney/Lists`): eine gerade Reihe aus 16 bis 64 Turnierschranken (`TiltBlock`, Achse x oder z, richtet sich
nach der Schranke daneben; Kollision 1,5 Blöcke hoch) auf einer Höhe; gesucht wird die nächste Schranke bis 4 Blöcke um die
Turniertafel, dann die ganze Reihe. Die Bahnen liegen 1,6 Blöcke neben der Mitte der Schranke; frei sein müssen zwei Blöcke zu jeder
Seite und sieben über die Enden hinaus (drei Blöcke hoch, die Tafel zählt nicht), neben der Schranke mit festem Boden. Die Reiter
warten 2 Blöcke vor ihrem Ende, der Ritter reitet 4,5 Blöcke hinaus und wendet im Halbkreis um das Ende auf die andere Seite.

**Das Turnier** (`tourney/Tourney`, im Blockobjekt der Tafel gespeichert): Spieler, drei Gegner, Bahn, Startgeld, Runde, Phase,
Gang, Punkte, wer aus dem Sattel ist, Ritter und Ross (nach Kennung), Ende und Seite des Ritters. Melden (`Tournament.join`): Bahn
in Ordnung, einmal am Tag, 18 Bronze (im Kreativmodus frei), mindestens drei Ritter aus Reichen, die nicht mit dem Spieler im Krieg
liegen; Gegner je einer aus dem schwächeren, mittleren und stärksten Drittel der Rangliste. Ist der Spieler 15 Sekunden weiter als 64
Blöcke fort (oder tot), hat er aufgegeben (die Tjost zählt als verloren). Bricht die Tafel weg oder ist die Schranke nicht mehr ganz,
ist das Turnier ohne Wertung aus.

**Die Tjost** (`tourney/Joust`, jeden Tick aus der Tafel): ENTER (der Ritter erscheint 12 Blöcke hinter dem Ende fern vom Spieler, auf
der anderen Seite, und reitet im Trab ein), READY (bereit ist der Spieler am anderen Ende – 4 Blöcke davor bis 9 dahinter –, zu Pferd,
eine Lanze oder einen Speer in der Hand, 0,6 bis 5 Blöcke neben der Schranke; steht er auf derselben Seite, wendet der Ritter: SWITCH),
COUNTDOWN (60 Ticks: drei, zwei, eins mit der Glocke, dann „Los! – Lanze einlegen!“ und das Horn), CHARGE (der Ritter beschleunigt um 0,06 bis 0,40 + 0,10 × Übung Blöcke je Tick, legt nach 4 Ticks die Lanze ein
und zielt mit dem Kopf auf den Spieler; hinter dem anderen Ende bremst er), TURN (Wende auf die andere Seite), RESULT (120 Ticks:
Verkündung, Gruß oder Jubel, Abritt, dann der nächste Gegner). Ritter und Ross bewegt die Tafel (das Ross ist ohne eigenen Willen und
unverwundbar, `kingdomsatwar.tourney_horse`: niemand steigt auf).

**Wertung:** Der Stoß des Spielers zählt einmal je Gang – sobald seine eingelegte, bereite Lanze im Sattel in ihrer Reichweite auf den
Ritter zeigt (vom Helm bis zum Sattel, bis 0,55 Blöcke daneben) oder die Lanze selbst trifft. Gezielt wird auf das Bild: Es zählt auch,
wo der Ritter in den letzten fünf Ticks war (so weit hinkt sein Bild beim Spieler hinterher). Die Punkte nach der eigenen
Geschwindigkeit (`KineticWeapon.getMotion`): unter 4 Blöcken je Sekunde nichts, sonst 1, ab 8 einer mehr, und einer mehr, wenn die
Blicklinie 0,42 Blöcke oder näher an der Mitte des Helms vorbeigeht; ein Meisterstoß (3) hebt den Ritter mit 0,5 − 0,3 × Übung
aus dem Sattel. Übung = (Ruhm − 800) / 800, zwischen 0 und 1. Der Stoß des Ritters fällt, wo sie aneinander vorbei sind (Spieler zu
Pferd auf der anderen Seite, 1 bis 5,5 Blöcke quer): trifft mit 0,45 + 0,4 × Übung; 3 Punkte mit 0,08 + 0,17 × Übung, sonst 2 mit
0,35 + 0,25 × Übung, sonst 1; ein Schild in der anderen Hand nimmt einen Punkt; ein Meisterstoß hebt mit (0,25 + 0,25 × Übung) aus dem
Sattel (mit Schild × 0,4). Stumpfe Lanzen: 1 + Punkte Schaden, nie unter ein Herz; die echte Wirkung der eingelegten Lanze des
Ritters ist aus (`stabAttack`), und Lanzenstöße heben Turnierritter nicht aus dem Sattel (`cannot_be_dismounted_by_item_usage`). Nach
drei Gängen gewinnt, wer mehr Punkte hat; wer aus dem Sattel fliegt, verliert sofort; nach sechs Gängen gleich: der Ritter.

**Rangliste und Ruhm** (`tourney/Ranking`, Anhang `tourney_ranking` an der Oberwelt): je zwei Ritter der großen Reiche und je einer aus
bis zu acht kleineren Reichen, die ein Spieler kennt – Name und Ruhm aus der Kennung des Reichs (groß 1120, der erste +60, ±60,
Reiterei +80, wehrhaft +30, schwach besetzt −30, zerstritten −20); Spieler fangen mit 1000 an. Ruhm wie beim Schach (K = 32, bei den
täglichen zwei Tjosten der Ritter untereinander 20). Preisgeld: Finale erreicht 18 Bronze, Turniersieg 81 Bronze, ein Turniersieg
in der Liste (die Krone neben dem Ruhm) und fünf Raketen längs der Schranken.

**Das Fenster:** `OpenTourneyPayload` (Rangliste, eigene Zeile, Lage, ob man sich melden kann und warum nicht), `TourneyActionPayload`
(`join`, `leave`; bis 8 Blöcke von der Tafel); `TourneyScreen` im Pergament des Heeres.

## Heerlager (3.0.6)

**Das Zelt** (`camp/TentBlock`, ein `AbstractBedBlock`): zwei Teile wie ein Bett (das Kopfteil hinten, nur es gibt beim Abbauen das
Zelt); Schlafhöhe 1,5/16 (die Oberkante der Bettrolle); wo ein Bett zerspränge (`BedRule.destroyOnUse`), bleibt das Zelt heil und
meldet nur „hier nicht“. Das Modell (`datagen/CampModels`): zwei um ±24,6° geneigte Bahnen (`eulerXYZ` um den First), Rückwand und
Eingangswand als Texturen mit durchsichtigen Pixeln (Minecraft wählt dafür selbst das Ausschnitt-Rendern), Pfosten mit Wimpel; der
Gegenstand setzt Kopf- und Fußteil zusammen (das Fußteil einen Block dahinter). Jedes Kopfteil ist ein Merkpunkt (`Camps.TENT_POI`).
Wer darin schläft, wird nicht gezeichnet (`client/army/TentSleeper`, wie im Sarg): Ein liegender Mensch ist samt Armen 15 Pixel breit,
der Giebel über der Bettrolle schmaler – Arme und Kopf ragten durch die Leinwand. Stattdessen zeigt das belegte Zelt (`OCCUPIED`,
beide Teile) die Decke über dem Schläfer, bis über den Kopf gezogen.

**Nachtruhe** (`SoldierEntity.RestGoal`): bei Dunkelheit, mit Herrn, ohne Ziel, 10 s ohne Treffer, kein Söldner, nicht auf einem
Fahrzeug, nicht im Heerbann; daheim auf Patrouille oder im Gefolge des schlafenden Herrn (bis 48 Blöcke). Das nächste freie Zelt bis
24 Blöcke (`Camp.freeTent`, belegte und von anderen beanspruchte – `Camp.claim`, 10 s – zählen nicht), hingehen bis vor den Eingang,
`startSleeping`. Im Schlaf heilt er doppelt so oft; wer am Morgen nach mindestens 2 s Schlaf und nicht hungrig aufsteht, ist heil
(Fortschritt `kingdoms/camp_rest`). Kein `isImmobile()` im Schlaf (sonst liefen die Ziele nicht und niemand stünde auf) –
stattdessen `travel()` und `isPushable()`. `TentBlock.useWithoutItem`: liegt ein eigener Soldat darin, steht er auf
(`yieldTent`, heute Nacht ein anderes Zelt); liegt niemand mehr darin, ist es wieder frei.

**Die Feldküche** (`camp/FieldKitchenBlock`, Blockobjekt mit `Stock` bis 300 Nährwert, eine Mahlzeit = 6): Essen hinein nach
`TownFood.nutrition` (Schleichen: der Stapel), Reste (Schüsseln) zurück; Schüssel → Feldeintopf (8 Hunger). Zustand `STEW` ab einer
Mahlzeit (Dampf, Blasen, belebte Textur). `SoldierEntity.rationTick` isst zuerst aus einer Küche bis 24 Blöcke (`Camp.kitchenWithMeal`):
satt für den Tag ohne Ration, und den Tag über (`hotMealDay`) heilt er doppelt so oft (Fortschritt `kingdoms/hot_meal`).

**Der Feldscher** (`SoldierType.FIELD_SURGEON`, aus dem Bogenschützen: 36 Bronze und 8 Verbände; Söldner mit Gewicht 4):
`BandageGoal` – der schwerste Verwundete unter den Leuten seines Herrn bis 16 Blöcke (mindestens 3 Lebenspunkte fehlen), hingehen
bis 2,3 Blöcke, alle 60 Ticks 3 Lebenspunkte (sich selbst halb so oft; Fortschritt `kingdoms/field_surgeon`).
`Training.healCost(…, surgeon)`: mit einem Feldscher im Lager kostet die Pflege die Hälfte (aufgerundet, das Ross nicht). Verband aus
der Hand: Rechtsklick auf einen eigenen Verwundeten, 6 Lebenspunkte.

**Am Tisch:** `OpenRecruitScreenPayload` trägt `Camp.info` (Zelte bis 24 Blöcke, Mahlzeiten in den Küchen oder −1); im Band oben
links neben der Armee je ein kleines Bild mit Zahl und Hinweis.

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
