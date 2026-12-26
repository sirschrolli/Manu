# Gegenprobe: Die Bosse der Welten (be_bosse2)

Geprüft von be_dungeon am 25.12.: die mit „fertig“ gekennzeichneten Kapitel von `be_bosse2.md`, Satz für Satz gegen README, Java-Quelltext und Addon gehalten. Bei jedem Boss kam dazu, ob
sein Kampf fair und spannend ist (Ansage, Phasen, Musik, Gelände, Beute, Tod). Gezählt sind nachprüfbare Aussagen (Zahlen, Regeln, Orte, Texte), nicht das Aussehen. Was gefehlt hat, prüft
jetzt `tests/gegenprobe_bosse2.js`; dazu liefen `bosse2_horte` und `bosse2_koenig` noch einmal.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Die Tiefe des Meeres: Karkinos, der Riffkoloss | rund 25 | Die Ahnung im Atoll war stumm; jetzt gurgelt ein Strudel wie in Java. | – |
| Das Feenreich: Noctua, die Mottenkönigin | rund 25 | – | – |
| Der Zerbrochene König | rund 40 | Dem Sternenstrahl entging niemand durch einen Sprung: Er zielte auf die Brust und senkte sich dem Springenden hinterher. Jetzt streift er die Füße und folgt nur, wer am Boden steht. Auch die Ahnung am Thron war stumm. | – |
| Der Weltenfresser | rund 40 | Über den Kronensplittern am Schlund fehlten der schwebende Kristall und die Lichtketten zum Siegelstern, der Herzschlag der Ahnung und auf der Trophäe sein Kopf (es war ein leerer Sockel). | – |
| Der Kraken | rund 45 | – | – |
| Malleus, der Glutschmied | rund 35 | Traf man den schlafenden Schmied von weit her, verschwand er, weil niemand nah genug für seine Kampfwelt stand; jetzt kämpft er auf seinem Dach. Der Glutspeer lag nicht auf dem Amboss, bis er ihn nimmt. Sieg und Rückruf waren am Amboss weder zu hören noch zu sehen. | – |
| Asteria, die Sternenreiterin | rund 35 | Der Wanderstern, der über der Sternwarte aufsteigt, fehlte, ebenso Klang und Funken bei Sieg und Rückruf. | – |
| MissMystik, die Feen-Zauberkünstlerin | rund 35 | Die Spieluhr der Bühne schwieg; jetzt weht ihr Walzer alle halbe Minute über die Lichtung. Klang und Funken bei Sieg und Rückruf fehlten. | – |
| Anni der Troll | rund 40 | Der Fehlerkern brummte nicht, Ahnung, Absturz und Neustart waren stumm. | – |
| Schrolli der Schöpfer | rund 90 | Tränke wirkten auf ihn; jetzt prallen Gift, Verdorren und Wurftränke ab wie in Java. | – |
| Neue Angriffe der Bosse (Anteil der zehn Weltenbosse) | 13 Angriffe, bei ihren Bossen mitgezählt | – | – |
| Der Zorn der Bosse, Die Himmelswacht der Bosse, Die Bossleisten (Anteil der zehn Weltenbosse) | rund 60 | – | Leisten: be_bosse baut sie gerade neu, darum hier nicht geprüft. |
| Die Kampfdimensionen der großen Bosse (Anteil) | rund 25 | – | – |

Die Ehrentitel „Weltenretter“ und „Gottbezwinger“ standen hinter dem Namen, beide zugleich und in derselben Farbe. Jetzt stehen sie davor wie in Java, golden und violett, und der höhere
ersetzt den anderen. Im Chat und in der Spielerliste erscheinen sie nicht: An beides kommt ein Addon nur mit der Beta-Schnittstelle.

Fairness: Aufgefallen ist ein Angriff, dem man trotz Ansage nicht entkam, der Sternenstrahl. In der Probe trifft er jetzt den, der stehen bleibt; wer springt, kurz bevor er da ist, bleibt
unversehrt, wer zu früh springt, nicht. Nachtrag 26.12.: Das galt nur ohne Verzögerung. Kommt der Sprung drei bis fünf Ticks später an (Realm), traf er trotzdem, ebenso die Ringe der Hüter,
die Spindel und der Feuerring der Monster. Jetzt treffen sie erst, wenn man sie bei sich sieht, und wer in der Luft ist, ist darüber (`over` in core/body.js; Probe `springen.js`).

README und Java widersprechen sich an zwei Stellen; das Addon folgt dem Java-Quelltext: Der König ruft zwei, drei und drei Wachen (README: zwei, zwei, drei), Annis Rückruck dauert zwei
Sekunden (README: drei).

Offen am gemeinsamen Gerüst (be_bosse, gemeldet): In Java wirken Gift und Verdorren auf alle Weltenbosse außer Schrolli. Hier streift das Gerüst jede Sekunde jede Wirkung von ihnen ab.

Nur ein echtes Gerät kann zeigen, wie Kristalle, Lichtketten und der Kopf auf der Trophäe aussehen; geprüft sind die erzeugten Dateien, Vorschaubilder und dass der Server sie annimmt.
