# Gegenprobe: Hüter, Mini-Bosse und Manuel (be_bosse3)

Geprüft von be_dungeon am 25.12.: die mit „fertig“ gekennzeichneten Kapitel von `be_bosse3.md`, Satz für Satz gegen README, Java-Quelltext und Addon gehalten. Bei jedem Boss kam dazu, ob
sein Kampf fair und spannend ist (Ansage, Phasen, Musik, Gelände, Beute, Tod). Gezählt sind nachprüfbare Aussagen (Zahlen, Regeln, Orte, Texte), nicht das Aussehen. Was gefehlt hat, prüft
jetzt `tests/gegenprobe_bosse3.js`; dazu liefen `bosse3_schreine`, `bosse3_tempel`, `bosse3_hueter` und `bosse3_besonderes` noch einmal.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 3.5.1: Der Zyklop | rund 25 | Er schlief mit offenem Auge; jetzt schließt er das Lid und blinzelt, wenn er wach ist. | – |
| Neu in 3.5.0: Der Nekromant | rund 25 | – | – |
| Der Seelenhirte und der Seelenpferch (seit 0.98) | rund 35 | Seine Tarnung endete nach höchstens einer Sekunde. Im Zorn schlug er nicht härter zu, sein Bannpfeil brachte die falsche Wirkung. | – |
| Die Sternenweberin und das Sternennetz (seit 0.99) | rund 30 | Im Zorn schlug sie nicht härter zu, ihr Bannpfeil brachte die falsche Wirkung. | – |
| Der Stundenwächter und der Uhrturm (seit 1.1) | rund 35 | Die Sanduhr schlug im Zorn nicht härter zu, sein Bannpfeil brachte gar nichts. | – |
| Die Hallen der Tiefe und ihre Mini-Bosse (seit 1.15) | rund 40 | Die Runen des Runenwächters leuchteten nie auf, und er zeigte keine Risse. | – |
| Sordin, der Kantor der Stille (seit 1.7) | rund 35 | In der „Stille“ war er nach einer Sekunde wieder zu sehen. | – |
| Kuno von Rabenfels, der Raubritter (seit 1.8) | rund 45 | Sein Rappe floh ohne Sattel und ließ sich nicht zureiten, sein Bannpfeil brachte nichts, und sein Horn schwieg schon bei drei statt vier Gefolgsleuten. Wer die Lanze mit dem Schild abfing, dessen Schild litt nicht. Dem Rabenbanner fehlten Querholz und Tuch; jetzt weht es, zerrissen nach seinem Fall. | – |
| Ventor, der Gladiator der Winde (seit 1.9) | rund 45 | Pfeile flogen durch Böe und Zyklon hindurch; jetzt prallen sie ab. Über dem Arenasiegel fehlten die Windsiegel, je Käfig eines. | – |
| Quetzara, die Gefiederte Schlange (seit 1.10) | rund 45 | Ihre Tarnung nach der Häutung hielt höchstens eine Sekunde statt sieben. | – |
| Ignara, die Flammenpriesterin, und das Flammenheiligtum (seit 1.2) | rund 30 | – | – |
| Phasmor, der Leerwandlerkönig, und das Phasenheiligtum (seit 1.5) | rund 35 | Dem Sprung und dem Phasensturm konnte man nicht ausweichen: Wo er landet, stand erst fest, wenn er schon zuschlug. Jetzt glüht der Boden dort rund zehn Ticks vorher. | – |
| Die Meerhexe und die Hexengrotte (seit 0.97) | rund 40 | Im Zorn fehlten die zweite Blase, die Tintenspur und der höhere Schaden, ihr Bannpfeil brachte die falsche Wirkung. | – |
| Der Steinhüter und der alte Mondsteinbruch (seit 0.96) | rund 35 | Der Mondsteinkäfig bestand aus Fäusten statt aus Kristallen, sein Strahl brachte weder Leuchten noch Langsamkeit. Im Zorn schlug er nicht härter zu, sein Bannpfeil brachte die falsche Wirkung. | – |

Der Kampf gegen Manuel (rund 35 Aussagen) und der Minotaurus (rund 20) sind ebenso geprüft; gefunden wurde nichts.

An keinem Hüter haftete eine Wirkung. Jetzt schaden ihm Gift und Verdorren, und Langsamkeit bremst ihn, außer dort, wo er in Java gefeit ist (Quetzara gegen Gift, Sordin gegen Dunkelheit).
Schlafende Hüter leuchten matt statt hell.

Nebenbei gefunden: Was Java nicht als Blockmodell speichert, sondern mit eigenen Zeichnern malt, konnte der Umwandler nicht sehen. Alle zwölf solcher Zeichner sind durchgesehen: Sieben
hatten hier schon einen Ersatz, fünf nicht. Das waren neben Banner und Siegeln die Kronensplitter, der Kopf auf der Trophäe des Weltenretters und die kleinen Figuren auf den acht
Trophäen der Dungeons. Alle fünf baut jetzt `tools/kaw/zierrat.py`.

Ebenfalls nebenbei: Unter den leuchtenden Runen des Runenwächters, des Windgeists und des Nekromanten war ein Zeichen, das wie ein Kreuz aussieht (21-mal). `tools/kaw/dazu_zeichen.py` malt es
um, bevor irgendein Schritt des Baus die Bilder liest.

Schlafende und betende Hüter gaben hier ihre Ruhelaute von sich, in Java schweigen sie: behoben (`tools/kaw/voices.py`, moods). Zyklop, Minotaurus und Trollvater schnarchen, aber nicht mehr doppelt.

Nur ein echtes Gerät kann zeigen, wie das Banner weht, ob die Windsiegel richtig zu ihren Käfigen blicken, und wie Lid, Runen und Risse wirken. Geprüft sind dort die erzeugten Dateien,
Vorschaubilder und dass der Server sie annimmt.
