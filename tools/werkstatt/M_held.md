# m-held: der Held und was er in der Hand und am Leib hat – Abgleich Java 1.1.1 / Bedrock (28.12.2026, ab 18:22)

Je Zeile: was er sähe · Java-Datei · Bedrock-Datei · Stand. Commits im Zweig agent/m-held. „Probe grün“ heißt: auf dem Prüfserver; „gezeichnet“: mit den Zeichenwerkzeugen. Auf einem Gerät hat es niemand gesehen.

## Behoben
1. Aufstieg (jede Heldenstufe, schon in der ersten Stunde): Java zeigt das große goldene Abzeichen mit Krone und Lorbeer, Strahlen, Funken, Titel, Punkte, was sich im Talentbaum öffnet (mit Bild) und das nächste Ziel; hier stand ein kleiner Ring über einem Balken mit zwei Zeilen · client/hero/HeroLevelUpOverlay · tools/kaw/szenen.py, hero/level.js · behoben in dc77c040, 049bb807 (zwei Größen: Fernseher und kleinere Bildschirme) · gezeichnet auf fünf Größen, Probe grün
2. Totem rettet: In Java fliegt das Totem groß ins Bild, hier nur ein Titel · relic/Totems, client/relic/RelicClient · tools/kaw/szenen.py, items/relics.js · dc77c040 · als Bild, das sich dreht (ein Modell kann die Oberfläche nicht zeigen) · Probe grün
3. Licht der Unsterblichkeit: Abzeichen, drei Ringe, Lichtfunken über den ganzen Schirm · client/hero/ImmortalOverlay · tools/kaw/szenen.py, hero/strikes.js · dc77c040, 049bb807 · gezeichnet, Probe grün
4. Wurzelgriff (Kleinod): drei Dornenranken, hier nur Staubpunkte · hero/HeroJewels.root · hero/jewels.js · 6cc3d383 · Probe grün
5. Sog der Tiefe: Wasserblase um den Angreifer fehlte · HeroJewels.undertow · hero/jewels.js · 6cc3d383
6. Sturmstoß, Unerschütterlich: Bebenring (Wand aus Licht), hier ein Bodenring · HeroJewels.storm/unshaken · hero/jewels.js · 6cc3d383
7. Runenmal: Runenkreis, der sich füllt, hier eine Welle; zweiter Klang · HeroJewels.rune · hero/jewels.js · 6cc3d383
8. Sternenkranz: Getroffener leuchtet fünf Sekunden und goldener Staub fehlten · HeroJewels.strike · hero/jewels.js · 6cc3d383 (leuchtet als Zeichen, einen Umriss kennt Bedrock nicht)
9. Hinrichtung als Schnitt, Jagdfieber als Wirbel, Unheilswolke mit Rand, Glückstreffer, Pfeffer, Spiegelbann, Schattentanz, Sturmritt: einzelne Teilchen fehlten · HeroJewels · hero/jewels.js · 6cc3d383
10. Himmelssturz: Wolkenspur im Flug fehlte · HeroAbilities.onTick · hero/abilities.js · 6cc3d383
11. Phönix ohne Ziel: 0,72 statt 0,9 Blöcke je Tick · SpellProjectile · magic/spells.js · 6cc3d383
12. Zauberkreis beim Aufladen: Zeichenkranz (gegenläufig) und Funken am Rand fehlten · SpellFxRenderer.castCircle · magic/fx.js, tools/kaw/spells.py · 675073d6 (neun Zeichen: der Blitz fehlt, er sähe aus wie eine Rune) · gezeichnet, Probe grün
13. Streicheln (Talent ab Stufe 100): Das Wesen duckt sich in Java unter der Hand, und wer selbst gestreichelt wird, dem wackelt kurz das Bild · client/hero/PatClient · hero/pat.js, rp/animations/held.animation.json · e89f0664, 5ad56e79 · gerechnet, nicht gesehen (der Shulker bleibt starr: Er trägt das Modell von Minecraft)
14. 356 kleine Dinge in der Hand – Speisen, Getränke, Barren, Münzen, Schmuck, Zutaten – sind in Java gewölbt, hier flache Bilder · tools/relief_models.py · tools/kaw/equipment.py · 00ec06dd · 239 Modelle (gleiche geteilt), keine neuen Bilder, +2,9 MB roh, +0,5 MB gepackt; 3332 Haltungen in Ich- und Außensicht geprüft, die neuen unter 1,6 Bildpunkte Abweichung
15. Rüstung anlegen klingt in Java nach dem Stoff (Eisen, Diamant, Netherit, Gold, Leder, Schwingen), hier immer gleich · equip_sound der Gegenstände · tools/kaw/items.py, gear/armor.js · 5466d0e4 · Probe grün
16. Talentbaum in den einfachen Listen: 235 von 379 Talenten hatten kein Bild · HeroSkill.icon · hero/tree.js `iconOf` · dc77c040 · Probe grün
17. Feier beim Aufstieg: Spirale, Totem-Funken und Feuerwerk flogen dem Helden selbst vor die Augen (Java zeigt sie nur den anderen); volles Hundert mit Explosion und Wackeln statt der Fanfare · hero/HeroLevel.celebrate · hero/level.js · dc77c040
18. Kleinod lernen: sechs Funkenlinien fehlten · HeroLevel · hero/learn.js · dc77c040
19. Bildmitte: Aufstieg, großer Titel und Titelkarte eines Kapitels lagen übereinander; in Java wartet eines auf das andere, und mehrere Aufstiege kommen in einem Zug · client/gui/CenterStage, HudTitleMixin · core/text.js, core/screen.js, hero/level.js · dc77c040, 049bb807, 855545f2
20. Punktzeile beim Aufstieg nennt in Java die Taste zum Talentbaum · HeroLang · hero/level.js: „– drücke die 9“, nur mit Tastatur · dc77c040
21. Verfluchte Waffe: Der violette Hauch stand dem Träger jede Sekunde mitten vor den Augen; in Java steigt er nur für die anderen von der Hand auf · client/curse/CurseClient · craft/curses.js · e89f0664
22. Blutpfad: der zweite Satz im Chat („Ein Punkt ist frei …“) und die roten Sporen fehlten · vampire/BloodPath.gain · events/vampire/path.js · e89f0664, aff38ca6
23. Draconium-Schwert und -Axt: Flammen beim Hieb fehlten · item/DraconiumWeaponItem · gear/blades.js · c28c73d3
24. Morgenstern, Meteorklinge, Draconium-Kriegshammer und Lichtsäule des Schöpfers ließen die Kamera beben (auch die der Umstehenden); in Java bebt bei keiner Waffe etwas · item/castle, sky, armory, creator · gear/arts.js, blades.js, creator.js · c28c73d3
25. Frostspeer und Reifbogen, dritter Treffer: Eissplitter, Knirschen und die beißende Kälte danach fehlten · dungeon/spoils/FrostSpearItem.freeze · items/shots.js · 5ad56e79
26. Spiegelschild, Sturmdreizack, Sargdeckel, Drachenkompass (Leere, Abgrund, Schattenwelt): Tonhöhe, Lautstärke oder der Klang selbst anders · ArmoryShields, StormTridentItem, CoffinBlock, DragonCompassItem · gear/shields.js, items/shots.js, events/vampire/coffin.js, companions/dragon/compass.js · 5ad56e79

## Geht nicht
- Was am Boden liegt, ist in Java gewölbt oder ein ganzes Modell: Bedrock zeichnet Fallengelassenes immer aus dem Inventarbild.
- Fluchmal am Gegenstand im Inventar (kleine Flamme): Bedrock lässt ein Fach im Inventar nicht nach den Daten eines einzelnen Stücks zeichnen. An der Schnellleiste zeigt es m-anzeige/m-handwerk (craft/slot_marks.js).
- Schilde mit der rechten Maustaste heben: Auch Minecrafts eigener Schild geht in Bedrock mit dem Ducken; der Hinweis darauf steht einmal je Sitzung da.

## Mit Absicht anders, belassen
Hämmer und Sensen mit eigenem Schwung; Ich-Sicht großer Waffen etwas kleiner (Rückmeldung vom 27.12.); leichte Waffen ein Punkt mehr Schaden statt des Angriffstempos; Zauberkreis als Blüte statt Stern; Leuchten durch Wände als Zeichen statt Umriss; manche Teilchenwolken um ein Fünftel bis ein Drittel dünner.

## Verglichen: Java-Klasse → was sie tut → Bedrock → stimmt
| Java | was | Bedrock | stimmt |
|---|---|---|---|
| magic/Spell, magic/fx/SpellProjectile | sieben Zauber in drei Stufen, Geschosse | magic/spells.js, fx.js | ja, nach Nr. 11 |
| magic/AetheritStaffItem, StaffMastery, Mana | Aufladen, Rang, Blättern, Mana | magic/staff.js, core/mana.js | ja, nach Nr. 12 |
| client/magic/MagicTableRenderer, MagicTable* | Zeichen und Stab über dem Tisch, Einschreiben | magic/table.js, tools/kaw/spells.py | ja |
| hero/HeroLevel, HeroSkills | Erfahrung, Talente, Werte | hero/level.js, tree.js, powers.js, situations.js | ja, nach Nr. 16–20 |
| hero/HeroAbilities, HeroCrowns | Fähigkeiten, Kronen | hero/abilities.js, crowns.js | ja, nach Nr. 10 |
| hero/HeroJewels | Kleinode | hero/jewels.js | Zahlen ja, Bilder nach Nr. 4–9 |
| hero/HeroPat, Crystals | Streicheln, Kristalle | hero/pat.js, crystals.js | ja, nach Nr. 13 |
| accessory/* | Zubehör: Werte und Wirkungen | hero/worn.js, worn_effects.js (Werte aus Java gelesen) | ja |
| item/armory/* | Waffenkammer: Hämmer, Dolche, Hellebarde, Großschwert, Bergbauwerkzeuge, Schilde | gear/arts.js, blades.js, tools.js, shields.js | ja, nach Nr. 24, 26 |
| item/castle, serpent, monster, glitch, end, nether, sea, sky, fae, shadow, abyss, voidrealm, creator | 24 Einzelwaffen | gear/arts.js, blades.js, spears.js, bows.js, creator.js | ja, nach Nr. 23, 24 |
| dungeon/spoils/* | Beute der Dungeons | gear/blades.js, items/shots.js, dungeon/spoils.js | ja, nach Nr. 25 |
| knight/ThrowingWeapon*, item/arena/* | Wurfwaffen, Netz, Sturmdreizack | gear/thrown.js, items/shots.js | ja, nach Nr. 26 |
| Rüstungssätze (item/*Armor) | Satzboni | gear/sets.js, armor.js | ja |
| relic/* | neun Totems, vier Äpfel | items/relics.js | ja, nach Nr. 2 |
| curse/* | Flüche, Priester | craft/curses.js, gear.js | ja, nach Nr. 21 |
| vampire/* | Blut, Blutpfad, Fledermaus, Sarg | events/vampire/* | ja, nach Nr. 22, 26 |
| rules/*, mixin/* | Härte, Verzauberungen, Lapislazuli, Rüstung über 30, Schlaf | hero/rules/*, craft/gear.js, enchant.js | hat alles sein Gegenstück |
| client/armor/*, renderer/OwnHeads | 3D-Teile der Rüstungen (auch der von Minecraft), Köpfe | tools/kaw/armor.py, heads.py | ja (anprobe.py: Unterschied 0) |
| entity/combat/*, client/combat/CombatPoses | besondere Angriffe der Monster | mobs/fight.js, mobs/moves/*, tools/kaw/combat_poses.py | vorhanden, nicht einzeln verglichen (m-wesen) |

Gemessen über alle Klassen dieser Pakete (Rechenwege in /tmp/held):
- 750 Gegenstände: Schimmer, Seltenheit, Stapelgröße, Haltbarkeit, Verzauberbarkeit, Reparatur, Nahrung, Sättigung, Essdauer, was übrig bleibt, Kompost, Brennstoff, feuerfest – gleich bis auf eines (die Parole eines Gefangenen stapelt hier nicht: 1 statt 16).
- 262 Klangaufrufe, Lautstärke und Tonhöhe: 246 gleich, 9 angeglichen (Nr. 25, 26), 6 gehören anderen Bereichen (Truhenschloss, Messerwerfer, Eislanze, Bauplan), einer ist nur ähnlich (Sandsack der Stechpuppe).
- 84 Wirkungen (Dauer und Stufe): alle gleich. 524 feste Zahlen: alle haben ihr Gegenstück. 345 Teilchenaufrufe: jede Art kommt vor.
- Haltung in der Hand: 3332 Lagen, größte Abweichung 2,2 Bildpunkte (Sturmdreizack beim Ausholen); 483 Hiebe wie in Java. Flug der Geschosse: 70 Lagen, größte Abweichung 4,4 Bildpunkte (Gladiatorennetz).

## Funde in der Java-Mod (nicht geändert)
- `textures/entity/mage/sigil.png`: Der Zauberkreis ist dort noch ein siebenzackiger Stern mit runenähnlichen Zeichen; in Bedrock längst durch eine Blüte ersetzt.
- `textures/block/magic_table_glyphs.png`: Das Zeichen für den Blitz sieht aus wie eine Rune.
