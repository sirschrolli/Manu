| Kapitel | Stand | was anders ist als in Java |
|---|---|---|
| Neu in 1.0 Beta 10: Noch mehr Essen | fertig | Die 14 Pflanzen wachsen auch in den eigenen Welten wild (craft/wild.js). Meisterhafte Gerichte schimmern nicht (Bedrock: Schimmer nur fest am Gegenstand), die Güte steht in der Beschreibung. |
| Neu in 1.0 Beta 9: Die große Küche | fertig | Die vier Spiele als Bild wie in Java (Topf, Backofen, Pfanne, Schneidebrett), gespielt mit Leertaste, Mausklick, WASD, Stick oder Tippen: Das Gerät bewegt Messer, Bräune, Löffel und Thermometer selbst, mit voller Bildrate; der Server sagt nur an. Etwas langsamer als in Java, weil jeder Druck übers Netz geht; wer weit weg vom Server spielt, bekommt breitere Felder. Besser als dort: Hitze halten dauert acht statt zehn Sekunden, Volltreffer in Folge klettern die Tonleiter hinauf, man hört, wenn die Hitze stimmt und der Topf umkehrt, die Sterne liegen frei, und auf großen Bildschirmen wachsen die Spiele mit. Rückweg: „einfache Anzeige“ in den Einstellungen (Textzeilen über der Schnellleiste). Dazu ein Kochbuch im Hauptmenü. Der freche Kobold gehört zu den Monstern. |
| Neu in 3.7.9: Lagerfeuer-Geschichten | fertig | Die Sagenkarte weist mit Pfeil und Entfernung (Bedrock kann ungesehenes Land nicht auf Karten zeichnen). |
| Neu in 3.7.8: Der Angelwettbewerb | fertig | Stand als Zeile über der Schnellleiste statt als Bossleiste. |
| Neu in 3.7.6: Der Fallensteller | fertig | Freigelassene Hasen und Füchse bekommen ihr Fell vom Biom. |
| Neu in 3.7.5: Der Pfeilmacher | fertig | Die Geschosse stehen in items/shots.js. Spektralpfeile gibt es in Bedrock nicht; dieses eine Angebot entfällt. |
| Neu in 3.6.3: Verfluchte Gegenstände | fertig | Kein farbiger Name und kein Schimmer, stattdessen Zeilen in der Beschreibung und violetter Dunst an der Waffe. Der Priester trägt Namen und Stimme, ist unverwundbar und kehrt an seinen Platz zurück (`town/keepers.js`). Bis Fassung 1.0.4 konnte er sterben: Wer ein Dorf betritt, dem er fehlt, trifft dort wieder einen an. |
| Neu in 3.6.0: Die Runenschmiede | fertig | Wahl von Stein und Stück als Liste statt mit Fächern. |
| Dazu: Schimmer und kleine Rune in der Ecke des Fachs | entfällt | Bewusste Ausnahme: Bild und Schimmer gelten in Bedrock für eine ganze Gegenstandsart, nie für ein einzelnes Stück. Dafür beginnt die Beschreibung mit dem Zeichen der Rune in ihrer Farbe, dahinter Name, Bedeutung und Wirkung (`craft/runes.js`, `runeTitle`). |
| Neu in 3.2.14: Glasbläserei | fertig | Elf Muster; das Kreuzfenster entfällt mit Absicht (keine religiösen Zeichen). Wahl als Liste. |
| Neu in 2.2.3: Schneiderei | fertig | Farbe nach Farbstoff oder Banner; das Muster des Banners erscheint nicht auf dem Stoff (Bedrock: eigene Rüstung kennt nur eine Farbe), es steht in der Beschreibung. An der Werkbank färbt ein Farbstoff wie in Java: Weil ein Rezept hier weder färben noch etwas behalten kann, kommt ein Zwischenstück heraus („Roter Umhang“), und im Gepäck wird daraus sofort das gefärbte Kleidungsstück mit allem, was an dem alten hing. Die Farbe aus dem Kessel steht in der Beschreibung. |
| Neu in 2.2.2: Schmieden im Takt | fertig | Amboss, Hammer und Funken als Bild wie in Java, der Zeiger läuft mit voller Bildrate – etwas langsamer als dort, dafür gleicht das Spiel die Verzögerung jedes Spielers aus und merkt sie sich. |
| Neu in 2.2.1: Räucherei und Vorrat | fertig | An den Haken sieht man die Ware, die am häufigsten hängt, in vier Füllstufen statt jeden Stapel einzeln. Trichter speist ein Script (Bedrock: sie kennen eigene Behälter nicht); der untere nimmt nur Fertiges. |
| Neu in 2.2: Brauerei und Brennerei | fertig | Jeder Tipp gibt eine Zutat hinein, das Rezeptfenster alle auf einmal; ausgekippt wird im Fenster. Ist niemand da, kocht nichts über. |
| Verzauberungen | fertig | Die eigenen Verzauberungen stehen als Zeilen am Gegenstand (Bedrock kennt keine eigenen); Bücher trägt man am Amboss oder Schmiedeamboss über ein Fenster auf. |
| Angeln (seit 0.79) | fertig | Eigener Schwimmer für alle Ruten (auch die von Minecraft), weil ein Script den echten nicht lenken kann; 8.369 Arten in 400 Gestalten, die Art steht in der Beschreibung. Der Biss dauert etwas länger (Handy). Die Schnur endet an der gezeichneten Rutenspitze: in der Ich-Sicht rechnet das Gerät sie in jedem Bild nach (dafür stellt der Auswurf das Sichtfeld sanft auf 60, oder man trägt in den Einstellungen sein eigenes ein), von außen aus Körperdrehung und Haltung. Dass an der ausgeworfenen Rute kein Haken mehr hängt, sieht nur der Angler selbst. Der Drill als Bild wie in Java, links neben der Schnur, und mit Javas Werten; wer weit weg vom Server spielt, bekommt etwas Luft (bis ein Zehntel langsamer). Wie es geht, steht die ersten dreieinhalb Sekunden auf der Karte (in Java nur einen Augenblick). |
| Landwirtschaft und Nahrung | fertig | – |
| Beute in Truhen | fertig | Was sich 23 Truhen und die Hortfesten aus Minecrafts Truhen borgen, würfelt ein Script beim ersten Öffnen aus (`craft/borrowed.js`): Eine Beutetabelle kann es nicht ausdünnen. Bis dahin liegt dort ein gestempelter Zettel; wer ihn aus einem Trichter nimmt, bekommt die Beute. Was schon einmal offen war, bleibt, wie es ist. Nur in Bedrock teilen sich bei Waffen aus Eisen manche Truhen das Gewicht mit Bronze. |
| Karten in Truhen | fertig | Sie zeigen Pfeil und Entfernung und suchen ihr Ziel, sobald man sie in die Hand nimmt. Köhlereien und Muscheln haben eigene Zusammenstellungen statt Minecrafts Tabellen (`tools/kaw/strewn.py`); dieselben gelten in Wracks und Ruinen aus der Zeit vor dem Addon. Auch die Kartografen von Minecraft, die es nur noch in alten Dörfern und aus dem Ei gibt, haben einen eigenen Handel. |
| Braurezepte | fertig | 105 von 108. Leuchtgelee ergibt immer Tiefenatem; in Java stehen für dieselben Zutaten drei weitere Rezepte (Nachtsicht), die dort nie an die Reihe kommen. |

## Damit die Spiele auf der PS5 über einen Realm flüssig laufen (24./25.12.)

Gemessen am Film vom Gerät: Wechselt eine Anzeige zu einem Bild, das es noch nicht geladen hat, ist sie elf Bilder lang ganz weg. Darum gilt für alle Minispiele (`tools/kaw/spiele.py`,
`craft/play.js`, `craft/games.js`):

- Die 187 Bilder der sechs Spiele stehen nach jedem Neuaufbau der Anzeige ein paar Sekunden lang als fast durchsichtige Punkte da, zusammen mit dem Vorrat der übrigen Anzeigen
  (`kaw:vorrat`, `tools/kaw/anzeigen.py`), und bleiben danach unsichtbar geladen. Kein Spiel wechselt mehr zu einem unbekannten Bild; was sich bewegt, sind feste Bilder, die verschoben
  oder beschnitten werden.
- Zeiger, Messer und Fisch bewegt das Gerät selbst. Der Server schickt nur Wendepunkte und Ergebnisse, je Sekunde eine bis neun Nachrichten: Schneiden 1,3, Wenden 0,8, Schmieden 1,6,
  Rühren 5,8, Drill 6,0, Hitze halten höchstens 8,5.
- Kommt eine Nachricht spät, gleitet der Zeiger in höchstens drei Bildpunkten je Bild (Realm: sechs) an seinen Platz, statt zu springen.
- Wie lange ein Druck bis zum Server braucht, lernt das Spiel aus den ersten Schlägen jedes Spielers und merkt es sich. Geübte treffen meisterhaft: eigene Welt 71 bis 73 %, Realm 76 bis 77 %
  (vorher 67 %); beim Schneiden erreichen auf dem Realm 72 bis 96 % mindestens neunzig Punkte (vorher 47 %).

Brauen, Knacken und Melken sind in Java keine Geschicklichkeitsspiele und hier auch nicht.

## Die ersten zwei Stunden für jemanden, der die Mod nicht kennt (26.12.)

Mitgelesen mit `tests/lang/neuling.js` und `tools/augen.py`, geprüft mit `tests/erste_schritte.js`. Die Geschichte ist dieselbe; in Java gibt es diese Hilfen nicht.

| Wo man hängen blieb | Was jetzt geschieht |
|---|---|
| Das erste Ziel (eine Siedlung gründen) liegt ein bis zwei Stunden entfernt, dazwischen führte nichts | Kleine Schritte (`story/steps.js`): erste Nacht, Dorf, Auftrag, Lohn, Siedlung, erster Getreuer, nebenbei Talent, Gefährte, Räuberhauptmann. Der nächste steht im Hauptmenü und in der Chronik samt „so geht es“, alle neun auf einer eigenen Seite. Verlangt wird keiner, und wer schon weiter ist, bekommt sie still abgehakt. |
| Den Weg zum ersten Dorf zeigte nur ein versteckter Knopf | Der goldene Stern zeigt in Kapitel I von selbst zum nächsten Dorf, dort zum Gildenherold, später zur eigenen Siedlung. Am Anfang einer Welt meint er genau das Dorf, das `story/first.js` für die Neuen baut und ansagt. Die Suche danach beginnt, sobald der erste Neue da ist, noch vor der Frage „allein oder gemeinsam“, und so lange lässt der Bauhof die Felder ringsum in Ruhe (vorher hakte er die besten als leer ab; stand der Spieler erst vierzig Sekunden da, lag das Dorf mit Samen 7 413 Blöcke weit). Gemessen mit Herberge und fast ohne Wasser auf dem Weg: Samen 7: 257 Blöcke, 4711: 297, 20261224: 274, 31337: 313; mit Samen 99 dagegen 384 und in dem Hangdorf keine Herberge. Die Probe `anfang` verlangt 250 bis 350 Blöcke. Sonst gilt ein schon bekanntes in der Nähe oder das nächste aller vier Arten: von acht Startorten 115 bis 1097 Blöcke, die Mitte bei 467 (steht das erste Dorf schon, bei 709). |
| In der ersten Minute sechs Nachrichten im Chat, vier davon über Burgen und Tasten | Drei Nachrichten, nacheinander. Wie man eine Burg erobert, steht erst da, wenn man auf eine zugeht; die Begrüßung nennt mit der Tastatur gleich die Zahl fürs Menü; die Taste der Fähigkeit nennt das Spiel, wenn man die erste lernt. |
| Niemand warnte vor der ersten Nacht (Monster halten doppelt so viel aus) | Ein Hinweis am ersten Abend, solange es noch hell ist. |
| Nach dem Tod war unklar, wo die eigenen Sachen liegen | Der Stern führt zehn Minuten lang dorthin, danach wieder zum alten Ziel (nicht aus Kampfwelten, Dungeons und der Leere). |
| Das Rezept des Stadtbanners erschien erst, wenn man ein Banner besaß | Es steht von Anfang an im Rezeptbuch. |
| „Nächstes Ziel: 18 neue Talente – Heldenstufe 20“ schon auf Stufe 0; beim ersten Aufstieg acht Namen, manche doppelt | „Noch 170 Heldenerfahrung bis zu deinem ersten Talentpunkt“, und beim ersten Aufstieg nur der Hinweis auf den Baum. |
| Ein Wolf nahm Knochen um Knochen, ohne dass man sah, ob es hilft | Eine Zeile sagt, dass er zutraulicher wird. Steht zum ersten Mal ein zähmbares Tier in der Nähe, nennt das Spiel sein Lieblingsfutter (zwei Arten, dann nicht mehr). |
| Aufträge verlangten Salz oder Rosenquarz, ohne zu sagen, wo es das gibt | Bei Waren der Mod steht der Fundort dabei. Der allererste Auftrag ist halb so groß und bringt halb so viel. |
| Der erste Hauptmann stand mit vier Leuten im Lager; ein einzelner Neuling in Eisen fiel in wenigen Sekunden | Kommt man allein und unter Heldenstufe 8, steht nur sein Schütze bei ihm, danach je acht Stufen und je Gefährten einer mehr, höchstens vier wie in Java. Gemessen mit einem simulierten Spieler, der nur draufschlägt (Eisen, Schild): gegen Hauptmann und Schützen 0 von 5, hält aber bis zu 18 Sekunden durch und bringt ihn auf 6 bis 39 von 80; gegen den Hauptmann allein 3 von 4. |
| Was hier anders ist als in Minecraft, musste jeder selbst herausfinden | Acht kurze Seiten „Was hier anders ist“ bei den Büchern und in der Chronik (`story/primer.js`). |
