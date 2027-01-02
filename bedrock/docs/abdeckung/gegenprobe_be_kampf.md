# Gegenprobe: Monster, Kampfstile, besondere Wesen (be_kampf)

Geprüft von be_handwerk am 25. und 26.12.: jeder Satz und jede Tabellenzeile der sechzehn Kapitel aus `be_kampf.md` gegen den Java-Quelltext und das Addon gehalten, dazu alle 270 Beutetabellen,
die Abstände zwischen den Angriffen, ihre Klänge und die Bilder aller Monster. Was gefehlt hatte, prüfen jetzt `tests/gegenprobe_kampf.js` und `tests/ansteckung.js`; `besondere` und `monster`
liefen noch einmal, und jede Probe meldet seither, wenn derselbe Klang doppelt erklingt. Zuletzt dienten auch die Prüfungen der Java-Mod selbst (`gametest/`) als Liste.

| Kapitel | Sätze und Zeilen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Kampfstile der Monster (seit 1.14) | 47 | Die Feuerbälle aus dem Ghast-Fächer ließen sich nicht zurückschlagen; jetzt tötet einer den Ghast wie bei Minecraft. | – |
| Neu in 1.0 Beta 8: Ein Angriff, viele Arten | 23 | – | – |
| Neu in 1.0 Beta 5: Wünsche aus dem Test | 13 | – | – |
| Neu in 1.0 Beta 2: Spinnen wie echte | 17 | Tote Spinnen blieben ausgestreckt; jetzt krümmen sie die Beine an den Leib. | Dass sie dabei auf dem Rücken liegen, sieht man nur auf dem Gerät. |
| Monster | 80 | Untote steckten keine Dorfbewohner an: Jetzt steht der Erschlagene als Untoter in seiner Tracht auf und ist nach Trank und goldenem Apfel wieder genau, wer er war (Name, Beruf, Bett, Arbeitsplatz). Die besonderen Angriffe kamen sechsmal zu selten, und viele klangen doppelt oder im falschen Augenblick. Nachtwidder und Seelenreiher trafen zweimal statt einmal. Der Griff des Moorschlurfers kam zu seinem Hieb dazu statt an dessen Stelle; versunken ließ er sich schieben. Dem Moorgebein ließen sich die Pilze abscheren, sie blieben aber sichtbar. | – |
| Das Nether-Volk | 33 | Von Weitem steckten die zwölf Klingen des Glutgeists in seinem Leib; jetzt kreisen sie. | – |
| Seltene Wesen und der fahrende Händler | 9 | – | In den Dörfern von Minecraft wohnen weiter dessen Dorfbewohner (be_siedlung). |
| Wilde Kreaturen | 8 | Der Höhlentroll versteinerte auch im Regen; der Lindwurm schlug zu selten mit dem Schwanz. | – |
| Neu in 3.4.6: Die Zentauren | 18 | Der Trupp hatte keinen Anführer: Jetzt reitet einer weit hinaus, und die anderen galoppieren ihm nach. Man konnte sie an die Leine nehmen (auch Wanderpriester, Karawanenführer und Meervolk). | – |
| Neu in 3.4.3: Der Yeti | 22 | Er fror im Pulverschnee; seine Eisbrocken ließen niemanden frieren; er zielte dorthin, wohin man lief, und traf so auch, wer auswich; im Pulverschnee sank er ein. | – |
| Neu in 3.4.2: Die Kobolde | 17 | – | – |
| Neu in 3.4.1: Die Mimik | 16 | – | – |
| Neu in 3.4.0: Der Basilisk | 23 | Man sah nicht, dass er zu Stein wird, und seinem Opfer wuchs keine Kruste vom Bildrand. Sein Blick nutzt jetzt den Schild ab, der ihn zurückwirft (den Spiegelschild nicht). | – |
| Neu in 3.2.11: Dungeon-Monster | 25 | Einige froren oder nahmen Fallschaden, obwohl Java sie davon ausnimmt. Ein neues Netz verschwand mit dem alten. | – |
| Das lebendige Meer (nur die Wesen) | 23 | Der Hai jagte keine Fische. | – |
| Das Feenreich, Die Leere, Schattenwelt, Abgrund (nur die Wesen) | 13 | Das Feen-Irrlicht führte nie zu einer Ruinentruhe; eine beschenkte Fee vergaß ihr Geschenk. Der Splitterwächter stand nicht still wie eine Statue, ging nach dem Kampf nicht an seinen Platz zurück und warf Kugeln aus Leere statt Splitter; jetzt schickt ein Schlag sie ihm zurück. Der Leerenschlund kreist, saugt und schnappt wie in Java; der Rissjäger weicht Geschossen aus; der Schattenpirscher ist durchscheinend, statt ein- und auszublenden. | Der Sternenrochen gleitet ohne „vorwärts“ nicht von selbst weiter (be_begleiter): Der Server müsste ihn schieben, und das ruckelt auf einem Realm. |

Nebenbei gefunden:

- **Waffen der Besiegten:** Der Piratenkapitän ließ sein Entermesser nie fallen (Java: ein Viertel), der Räuberhauptmann sein Schwert nicht (8 %), die Krieger der Reiche nichts von ihrer Ausrüstung
  (je Stück 5 %) und die Herrscher ihr Schwert nicht (große Reiche immer, kleine ein Viertel). Die Zahlen liest der Umwandler jetzt aus dem Java-Quelltext (`tools/kaw/entity_minds.py`).
- **Merkmale der Java-Mod** (`tags/entity_type`) durchgesehen: Tritonwachen griffen Haie, Anglerfische, Ertrunkene und Wächter erst an, wenn eine Meerjungfrau verletzt
  war; jetzt halten sie sie von selbst fern. Vier Wesen ohne Blut (Hilfsgeist, Schlacken- und Korallengolem, Messingwächter) bluteten. Eisdrachenschuppen hielten gegen Frostkünste nicht warm.
  Gruftkönig und Zersplitterter König konnten erfrieren.
- **Untote:** Heiltränke heilten unsere Untoten, Schadenstränke verletzten sie; jetzt ist es umgekehrt wie bei den Untoten von Minecraft (`mobs/undead.js`).
- **Schutz vor Zuständen:** Das Spiel nennt einen Zustand mit Anzeigename und Stufe („Poison II“). Der Ring der Weberin, der Skarabäus, das Myzelamulett, „Giftfest“ und der Helm der Lauscher
  hielten deshalb nur die erste Stufe ab; jetzt jede, auch auf einem Gerät mit anderer Sprache (`refuse` in `core/effects.js`).
- **Doppelte Klänge:** Die Hiebe der Soldaten und Tritonwachen und das Platschen beim Landen eines Fischs erklangen zweimal zugleich.
- **In der Java-Mod selbst:** Den Splittern des Splitterwächters fehlt die Marke `minecraft:redirectable_projectile`; das Zurückschlagen, das die README verspricht, geht dort nicht.
