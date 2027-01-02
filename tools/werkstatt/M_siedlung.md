# M_siedlung – Unterschiede Java / Bedrock: Siedlung, Bauen, Bewohner, Dörfer, Handel

Angefangen 28.12.2026, 18:25. Je Zeile: was er sähe · Java · Bedrock · Stand. „grün“ heißt: in einem Probenlauf bestanden; „angesehen“: mit unserem Zeichenwerkzeug aus echten Formulardaten gezeichnet, nicht auf der Konsole; „ungeprüft“: geschrieben, aber noch in keinem Lauf.

## Gefunden (der Reihe nach, wie es ihm auffiele)

| Nr | Was er sähe | Java | Bedrock | Stand |
|---|---|---|---|---|
| 1 | Siedlung gegründet, Haus fertig: in Java steigen Feuerwerksfunken und zwei Dutzend grüne Funken auf, in Bedrock nur ein Dutzend grüne | TownManager.celebrate | town/sites.js celebrate | behoben in 7be2f890, grün |
| 2 | Der Baumeister baut ohne Splitter und Staub; jeder Block klingt nur nach Holz, Stein oder Gras (Java: jeder nach sich selbst, je Block fünf Splitter, je Abschnitt eine Staubwolke) | Jobs.BuilderJob.place/section | town/work.js apply, jobs/builder.js, strokes.js | behoben in 7be2f890, grün |
| 3 | Gerüst: Java setzt und besteigt es mit Gerüstklang und baut es am Ende von oben nach unten ab; in Bedrock war es auf einen Schlag fort | Jobs raise/climb/finish | jobs/builder.js, sites.js | behoben in 7be2f890, grün |
| 4 | Bauer, Holzfäller, Bergmann schlagen ohne Splitter; umgegrabener Acker und Saat klingen gleich; der Schmied zischt nicht beim Schmelzen | Jobs strike, FarmerJob, ShopJob | jobs/*.js | behoben in 7be2f890, grün |
| 5 | Hungernder Bauer oder Baumeister zeigt in Java das Brot über dem Kopf, in Bedrock nicht; das Bild steht in Java groß über der Zeile, in Bedrock klein darin | CitizenEntity.updateWoe, CitizenRenderer | citizens.js showWoe, signs.js | behoben in 7be2f890, grün |
| 6 | Bauplan in der Hand: Java zeigt einen goldenen Rahmen, den Namen darüber, einen grünen Pfeil zur Tür und die Grundfläche getönt; Bedrock einen grünen Rahmen mit goldenem Pfosten. Ebenso der Vermessungsstab: Ecken, Maße, Bodenlinie, Vorderseite | ArchitectClient | town/ink.js, blueprint.js, architect.js | behoben in 8fbaf452; Bauplan grün, beim Stab zwei Prüfungen rot (der Testspieler neigte den Kopf nicht), neue Probe läuft |
| 7 | Kartentisch: Java zeigt eine gezeichnete Landkarte (Meer, Wald, Wüste, Berge), Bedrock nur braune Kacheln. Dasselbe bei den Karten zu einem Ort | TerrainMap, MapTableTexture | town/landmap.js, maptable.js, finds/maps.js, tools/kaw/landmap.py | behoben in 8fbaf452, 8eb0a071, 60a92b8c; Kartentisch grün und angesehen; Ortskarte angesehen, schnelleres Vermessen läuft gerade |
| 8 | Marktstand: auf der Theke liegen in Java die Waren, die man auslegt, und die Münzen der Kasse; in Bedrock sechs Muster der häufigsten Warengruppe | MarketStallRenderer | stall.js, tools/kaw/shelf.py | behoben in 8fbaf452, grün (msiedlung_6), Modell angesehen |
| 9 | Eigene Baupläne: Java zeigt Ansicht und Grundriss als Bild, Bedrock nur Zahlen. (Java malt beide spiegelverkehrt, hier stehen sie richtig) | ClientPlanTooltip, PlanTextures, PlanScan.front/top | town/planart.js, architect.js, blueprint.js | behoben in eb20d058, grün (msiedlung_5), angesehen |
| 10 | Wer von selbst zuzieht, begrüßt in Java mit „Ja“; in Bedrock kommt er stumm. Wölkchen beim Entlassen und Entkommen sind in Java weiß (Poof), in Bedrock dunkler Rauch | TownManager.spawnCitizen, farewell | citizens.js | behoben in 7be2f890, grün |
| 11 | Am Siedlungsrand steht in Java, wessen Rand es ist („Rand von Buchenhausen“) | TownEdgeLine.name | town/edge.js | behoben in 8fbaf452, grün (msiedlung_4 und _5) |
| 12 | Ein selbst gezeichneter Bauplan ist in Java blau, in Bedrock sah er aus wie jeder andere | models/item/blueprint_custom | blueprint.js, tools/kaw/landmap.py own_blueprint | behoben in eb20d058, grün (msiedlung_5); alte werden in der Hand blau |
| 13 | Krönung: In Java muss man sitzen bleiben, eine Lichtspirale steigt auf, das Feuerwerk ist farbig | Coronation | town/coronation.js | geschrieben in 7be2f890; lief in msiedlung_2 durch, angesehen hat es noch niemand |
| 14 | Bürger erholen sich in Java am Tag langsam von Verletzungen | CitizenEntity | citizens.js recover, tick.js | geschrieben in 7be2f890; lief mit (town, town_jobs grün), eine eigene Prüfung fehlt |
| 15 | Auf der Karte zu einem Ort ist man in Java ein Zeiger, der in die Blickrichtung zeigt | MapItem | finds/maps.js, tools/kaw/landmap.py | behoben in 52962ad6, angesehen |
| 16 | Reisende nehmen in Java zum Schlafen den Hut ab, in Bedrock steckte die Krempe im Kissen | TravelerRenderer | tools/kaw/town.py headwear | behoben in 87322b5d, am Modell angesehen |
| 17 | „Bauplan zeichnen“: Java zeigt vorher Ansicht, Grundriss, Bodenlinie, Eingang und Kosten und lässt Vorderseite und Bodenlinie ändern; Bedrock hatte nur ein Formular | SavePlanScreen | architect.js ponder, planart.js | geschrieben in a856c9c8, ungeprüft |

## Nur gelesen und für gleichwertig befunden

Handel und Preise, Dungeonhändler, fahrender Händler, Archäologe, Gildenherold, Herberge, Gästebuch und Zimmerschlüssel, Reisende und ihre Neuigkeiten, Gerüchte, Münzwechsel, Lager, Ausbessern und Abreißen, Ratschläge, Nachholen bei Abwesenheit, Brieftaube, Dorfbewohner und Tageslauf, Karawane, Siedlungsregeln, Aussehen der Bürger.

## Fehler in der Java-Mod (nicht geändert)

- Ansicht und Grundriss eigener Baupläne sind spiegelverkehrt: PlanScan.front und top malen x nach rechts, wer vor der Vorderseite (−z) steht, hat x aber links.
