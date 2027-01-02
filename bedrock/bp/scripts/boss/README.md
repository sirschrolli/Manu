# Bosse: das Gerüst

Ein Boss ist hier ein Körper ohne eigenen Verstand und eine Beschreibung in JavaScript. Das Gerüst bewegt ihn jeden Tick, wählt Ziele und Angriffe, spielt
Gesten, wechselt Phasen, zählt Mitstreiter, zeigt seine Leiste, verteilt den Lohn und überlebt das Speichern mitten im Kampf. Du schreibst nur auf, was
ihn besonders macht.

```
boss/core/      Gerüst: defineBoss, Boss, Schaden, Leiste, Lohn, Zorn, Himmelswacht, Geschosse, Kampfwelten …  (alles über core/index.js)
boss/bricks/    Bausteine für Angriffe: strike, sweep, charge, leap, grab, breath, beam, volley, stomp, nova, eruption, row, rainfall, field, summoning, blinks, ward, takeOff, land, diveBreath
boss/dragons/   die sechs Drachen und Nyxar – pyrrhon.js ist das Muster, common.js trägt, was sie gemeinsam haben
boss/mages/     die sechs Erzmagier – ignatius.js ist das Muster; Turm und Arkane Sphäre (tower.js), Spiegelbilder, Geschosse, die ihr Ziel verfolgen
boss/lairs.js   die Nester der Drachen und der Schattenthron: wecken, Heimkehr, Wiederkehr
boss/hueter/    Hüter, Mini-Bosse, Bosse in Räumen
tests/lib/boss.js   Prüfstand: `trial(t, kennung, { … })` löst jeden Angriff einmal aus, geht durch alle Phasen und besiegt ihn
```

## In drei Schritten zum eigenen Boss

**1. Körper.** Trag ihn in `tools/kaw/bosses/<thema>.json` ein (eigene Datei je Thema). Der Bauschritt `bosses` nimmt dem Wesen dann Verstand, Beute und
Erfahrung und gibt ihm Leiste, Physik und Trefferzonen; Leben, Rüstung und Tempo kommen aus der Java-Mod. Ohne diesen Eintrag geht nichts.

```json
{ "stone_keeper": { "hud": 64, "mouth": [0, 3.2, 1.4], "neck": [0, 2.6, 0.4],
                    "zones": [["kern", 0.9, 0.9, 1.6, [0, 2.2, 0.9]], ["head", 1.0, 1.0, 1.3, [0, 3.4, 0.4], null, 1]] } }
```

- `hud`: so weit sieht man die Leiste; `darken`: Es wird dunkel (Nebel `boss_dark`), solange man sie sieht. Orte in Blöcken vom Fuß aus: x links, y oben, z vorn.
- `mouth`: woher Odem, Strahl und Geschosse kommen (auch Hand oder Stab); mit `neck` folgt er dem Blick. Ohne `mouth`: die Augen.
- `zones`: Name, Breite, Höhe, Schadensfaktor, Ort am Boden, Ort im Flug (`null`: derselbe), folgt dem Kopf. Nur für große Bosse nötig.
- `ai: true` lässt den eigenen Verstand in der Gruppe `kaw:ki` (Ereignisse `kaw:ki_an`/`kaw:ki_aus`), falls er zeitweise selbst laufen soll.

**2. Beschreibung** (unten ganz). **3. Probe** mit `trial`. Dazu eine Zeile `import` im Thema, Texte in `rp/texts/<thema>.*`, und eine Leiste gibt es für alle
61 Bosse schon (`tools/kaw/bossbars.json`, Name wie in Java).

## Ein vollständiges Beispiel

```js
import { AFFLICT, attack, charge, defineBoss, fx, hazards, leap, nova, skyOf, stomp, strike, summoning, uproar, volley, when } from "../core/index.js";

defineBoss("kingdomsatwar:stone_keeper", {
  name: "boss.kingdomsatwar.keeper", title: "boss.kingdomsatwar.keeper.title",      // Textschlüssel
  bar: "keeper", music: "beast", element: "earth", voice: "kingdomsatwar:entity.stone_keeper",
  reach: 28, leash: 40, phases: [0.5], pause: [14, 26], xp: 200, cap: 0.08,          // höchstens 8 % seines Lebens je Treffer
  wake: { radius: 6 },                                                                // schläft, bis jemand so nah kommt oder ihn schlägt
  awaken: {
    ticks: 60,
    start: boss => boss.gesture("attack_1"),
    tick: (boss, t) => t % 10 === 0 && fx.ring(boss.dimension, "dust", boss.pos, 1 + t / 15, { grow: 3, up: 1 }),
  },
  transition: { ...uproar({ sprite: "earth" }), text: () => "boss.kingdomsatwar.angered" },
  signature: () => "beben",                                                            // damit beginnt die zweite Phase
  fury: { element: "earth", attacks: ["rain", "lines"] }, sky: skyOf("earth"), hazards: hazards("earth"),
  attacks: [
    strike({ name: "hieb", clip: "attack_1", hit: 12, arc: 60, radius: 4.5, damage: 10, push: [1.1, 0.4], sound: ["PLAYER_ATTACK_SWEEP", 2, 0.5], warn: 8, weight: when(6, { far: 4.5 }) }),
    charge({ name: "ansturm", clip: "attack_2", damage: 12, wall: boss => boss.sound("GENERIC_EXPLODE", 2, 0.8) }),
    leap({ name: "sprung", clip: "attack_3", damage: 11, radius: 5 }),
    volley({ name: "brocken", clip: "attack_2", shot: "boulder", count: 3, every: 10, speed: 0.9, damage: 8, weight: when(4, { near: 7 }) }),
    stomp({ name: "beben", clip: "attack_3", hit: 18, spot: [0, 0, 1], radius: 8, damage: 9 }),
    nova({ name: "welle", clip: "attack_1", phase: 2, radius: 14, damage: 9, count: 2 }),
    summoning({ name: "rufe", clip: "attack_2", phase: 2, id: "minecraft:silverfish", count: 4, max: 6 }),
    // ganz von Hand: ein Blick, der versteinert – wegsehen hilft
    attack({
      name: "blick", ticks: 50, cooldown: 300, phase: 2, turn: 50, weight: when(4, { near: 3, far: 16 }),
      tick(boss, target, t) {
        if (t % 5 === 0 && t < 40) fx.line(boss.dimension, "glow", boss.mouth, target.getHeadLocation(), { color: 0xd0c0a0, size: 0.1 });
        if (t !== 40) return;
        const look = target.getViewDirection?.() ?? { x: 0, z: 0 }, d = { x: boss.pos.x - target.location.x, z: boss.pos.z - target.location.z };
        if (look.x * d.x + look.z * d.z > 0) boss.hit([target], { damage: 6, afflict: e => AFFLICT.stun(e, 3) });
      },
    }),
  ],
  death: { ticks: 60, tick: (boss, t) => t % 6 === 0 && fx.burst(boss.dimension, "dust", boss.center, { n: 20, radius: 1.5, speed: 3 }) },
});
```

`summonBoss("kingdomsatwar:stone_keeper", dimension, ort, { home, lair, awaken: false })` stellt ihn hin (schlafend, mit `awaken: true` gleich wach). `lair` ist
irgendetwas Speicherbares, woran du ihn wiedererkennst; es kommt in allen Ansagen zurück. Dazu, wenn nötig: `yaw`, `target`, `strength: { health, damage }` (Faktoren nur
für dieses Wesen) und `room: { min, max }` – sein Raum: Er verlässt ihn nicht, und nur wer darin steht, ist sein Gegner.

**Gerufen** (`boss.called`) ist, wer weder über `summonBoss` noch mit einem Bauwerk kam: aus dem Ei, über das Spielleiter-Menü, mit einem Befehl. Er erwacht sofort, auch wer sonst schläft, zeigt
seine Leiste und bleibt wach an seinem Platz, solange irgendein Spieler in der Nähe ist, auch im Kreativmodus; wechselt einer ins Überleben, greift er an. Erst wenn drei Minuten lang keiner mehr
da war, kehrt er heim und schläft ein oder verschwindet, wie es seine Art ist. Das alles macht das Gerüst (`core/home.js`: `appear`, `awaited`; Probe `tests/bosse_gerufen.js`). Wer ein Wesen selbst
mit `spawnEntity` an seinen Platz stellt, gibt ihm die Eigenschaft `kaw:place` oder meldet es mit `placed(boss)`.

**Ein Platz, ein Boss.** Zu jedem `lair` gibt es höchstens einen (`core/seat.js`): Wer neu aufgestellt wird, löst den alten ab; wer erst danach aus dem Speicher kommt, geht – es sei denn, er kämpft
noch, und der neue schläft bloß. Nach dem Sieg kommt keiner mehr nach. Gehen alle mitten im Kampf fort, liegt der Boss mit seinem Land im Speicher und kämpft weiter, sobald jemand zurückkommt, mit
dem Leben, das ihm blieb. Fällt er, bleibt das Land um ihn geladen, bis er zu Ende gestorben ist (`core/parting.js`): Sieg und Beute gibt es auch für den, der gleich heimreist, und nach einem
Neustart mitten in seinem Tod. Wer einen Platz führt, der seinen Zustand selbst zeigt, holt ihn nach, wenn der Block gerade nicht geladen war. Proben: `tests/hier_*.js`, `tests/lang/hier_neustart.js`.

## Felder der Beschreibung

| Feld | Bedeutung |
|---|---|
| `name`, `title` | Textschlüssel (Name ohne Angabe: der des Wesens; Titel nur, wenn es einen gibt – beide erscheinen groß beim Erwachen) |
| `bar`, `music`, `voice`, `element`, `color` | Leiste (`bossbars.json`), Kampfmusik (`dragon magic beast dark warrior`), Anfang der Klangnamen (`….roar/hurt/death/ambient`), Element (Funken, Farbe), Farbe |
| `health`, `difficulty`, `perAlly`, `solo` | anderes Leben als in Java; Faktor `{ Peaceful, Easy, Normal, Hard }`; mehr Leben je weiterem Mitstreiter (0,35; Mini-Bosse wachsen nicht: 0); `solo`: Sieg und Beute nur für den, der zuletzt traf |
| `cap`, `others`, `everyHit`, `guard(boss, hit)`, `onHurt` | Obergrenze je Treffer (Anteil des Lebens); wie viel alles schadet, was nicht von einem Spieler kommt (nur Drachen und Erzmagier: 0,4); jeder Treffer zählt, auch die eines ganzen Heeres auf einmal (nur die sieben Drachen, core/combat.js); eigener Schutz, kommt **vor** der Rüstung (gibt den neuen Schaden zurück); danach, mit dem Schaden, der ankommt. Beide laufen **vor** dem Treffer: Die Welt verändern nur mit `boss.after(1, …)` |
| `rest`, `restAfter` | so viele Lebenspunkte heilt er je Sekunde, wenn er so lange (200 Ticks) keinen Gegner hat |
| `reach`, `leash`, `tall`, `patience` | Kampfplatz um `home` (40), Leine, Höhe (48), Ticks ohne Gegner bis zur Heimkehr (200) |
| `phases`, `lastStand`, `transition`, `signature`, `onPhase` | Grenzen (`[0.6, 0.3]`), letztes Aufbäumen (`0.12`), Phasenwechsel `{ ticks, clip, text(phase), tick(boss, t, phase) }` (unverwundbar; `uproar()` macht Druckwelle und Gebrüll), Angriff danach |
| `attacks`, `pause`, `chain`, `power`, `tempo`, `keen` | Angriffe; Pause dazwischen `[kurz, lang]` (oder `boss => […]`); `chain: false` ohne Ketten; eigener Faktor für Schaden, Tempo (sonst mit der Wut); `keen`: im Zorn trifft er 12 % härter (nur wer seinen Schaden in Java aus dem Attribut liest) |
| `even`, `recharge` | alle außer den Drachen: Pausen, Abklingzeiten und Lauftempo hängen nicht an der Wut, sondern gelten je Phase (`pause: phased([34, 54], [22, 42])`), keine Ketten; `recharge: phased(1, 2 / 3)`: Faktor auf die Abklingzeiten |
| `move(boss, target)`, `stride`, `stopAt`, `turnRate` | eigene Bewegung – oder nur Tempo (Blöcke je Tick), Abstand, Drehen (Grad je Tick) |
| `floats`, `swims` | schwebt dicht über dem Boden; lebt im Wasser: In `boss.data.sea` steht die Höhe des Wasserspiegels, `boss.ground()` und `boss.feet` rechnen von da an damit |
| `flies` | `{ ground: [von, bis], air: […], height, radius, speed, takeOff: takeOff(), land: land() }`: wechselt zwischen Boden und Luft |
| `wake` | `{ radius, height, sight, hit, allow(boss, player), run(boss, player) }`: schläft bis dahin; `run` statt des Erwachens (etwa: in die Kampfwelt ziehen) |
| `awaken`, `slumber`, `death` | je `{ ticks, start, tick(boss, t), end }`; `slumber.vanish`: verschwindet beim Einschlafen |
| `hazards`, `fury`, `sky` | `hazards("fire")` ab Phase 2; `{ element, attacks: ["rain", "lines"] }` (`rain waves lines pull beams sectors`, dazu ab halbem Leben Zorn und Vernichtung); `skyOf("fire")` gegen Elytren |
| `loot`, `lootAt(boss)`, `xp`, `extra(boss, player, wievielter)` | Beutetabelle (sonst `entities/<name>`), Ort, Erfahrung, weitere Stapel. Beim ersten Sieg kommt `entities/<name>.first` von selbst dazu |
| `refuseDeath(boss, killer)`, `onFall`, `onSpawn`, `onLoad`, `onReset`, `tick`, `linger`, `goHome` | wahr: stirbt nicht (zweite Gestalt: `transform`); Einhängepunkte |
| `deep`, `comeBack(boss)` | Kein Boss bleibt unter oder weit neben seinem Platz (`home.js`, `astray`): Steckt er so tief (6 Blöcke) unter ihm und seinem Gegner fest, oder ist er weiter fort als `reach` und `leash`, steht er gleich wieder dort. `deep`: So tief taucht er von sich aus (Zahl oder `boss => …`); `comeBack`: sein eigener Auftritt dabei. Ein Angriff mit `away: true` darf ihn forttragen. An der `leash` brechen nur Drachen den Kampf ab |
| `party: "awaken"`, `immune: false`, `start: "sleep"` | Leben richtet sich nur danach, wie viele ihn wecken (Drachen, Erzmagier, Schrolli) – alle anderen wachsen auch mit jedem, der später einsteigt; Tränke wirken; nach dem Setzen nicht sofort wach |
| `party: "join"`, `immune: false`, `start: "sleep"` | Leben wächst mit jedem, der einsteigt (Bosse in der offenen Welt); Tränke wirken (`immune: ["wither"]`: nur diese nicht); nach dem Setzen nicht sofort wach |
| `placed(boss)` | wahr: Er steht hier, weil er hierher gehört, niemand hat ihn gerufen (Manuel vor einem Schlund) |
| `scene: false` | keine Kamerafahrt beim ersten Erwachen (sonst bekommt sie, wer mindestens vier Sekunden lang erwacht: `core/unveil.js`) |
| `clips`, `cause` | leiht sich die Gesten eines anderen Wesens (gleiche Knochennamen); Art seines Schadens (Vorgabe `entityAttack`; `magic` geht durch die Rüstung) |

## Angriffe

`{ name, clip, ticks, lands, cooldown, phase, where, weight, turn, turnRate, holds, steady, again, lunge, start, at: { 12(boss, target, run) {} }, tick(boss, target, t, run), stop(boss, run) }`

- `clip`: Geste aus `CLIPS` (`data/looks.js`); im Flug nimmt er von selbst `<clip>_air`. Sie läuft im Tempo des Angriffs mit und endet mit ihm.
- `weight`: Zahl oder `(boss, target, abstand, winkel) => zahl`; `when(6, { near, far, angle })` ist die Kurzform. `where`: `"ground"` (Vorgabe), `"air"`, `"water"`, `"any"`.
- `turn`: so viele Ticks dreht er sich noch zum Ziel – danach kann man ausweichen. `holds: false`: Der Angriff bewegt ihn selbst (`boss.vel`). `steady`: immer in gleichem Tempo.
- `run` ist der Zettel dieses einen Angriffs. Was darüber hinaus weiterläuft (Felder, Einschläge), gehört in `boss.during(ticks, i => …, ende)` oder `boss.after(ticks, …)`.
- Jeder Baustein gibt so eine Beschreibung zurück; alles darin darfst du überschreiben, `start`/`at`/`tick`/`stop` laufen zusätzlich. Ihre Maße stehen über jeder Funktion.
- **Ausweichbar**: Jede Fläche zeigt sich mindestens eine halbe Sekunde vorher am Boden, und von da an dreht er sich nicht mehr mit – `fx.circle(d, ort, radius, ticks, { color })` (voll heißt: jetzt; `fill: false`, solange er noch zielt),
  `fx.fan(d, ort, richtung, halberWinkel, reichweite, ticks)` für Hieb, Biss und Odem, `fx.lane(d, von, bis, halbeBreite, ticks)` für Ansturm und Reihen. `strike` und `sweep` tun es von selbst (`warn`). Diese Zeichen sind gemalt, mit dunklem
  Saum: Auf Schnee und Quarz sieht man sie so gut wie auf Schlacke. Steht jemand in einem Kreis, ragen von dessen Rand Lichtstäbe auf: So sieht ihn auch, wer zu einem fliegenden Boss hinaufschaut. Ringe überspringt man (`jump`), hinter Mauern ist man vor Strahl und Vernichtung sicher.
- **Gerecht**: Über einen Realm sieht der Spieler alles ein paar Ticks später, und wir erfahren ebenso spät, wohin er läuft (`fx.DELAY` für alle zugleich, `core/lag.js` für jeden einzeln). `boss.around` und `boss.cone` verschonen darum, wer gerade hinausläuft,
  Warnkreise sind so viel früher voll, und was über den Boden läuft (Welle, Sichel, Strahl), trifft dort, wo man es sieht: Eigene Wellen prüfen ihre Front von vor `DELAY` Ticks. Für eigene Formen (Bogen, Bahn, Kugel):
  `boss.foes.all().filter(stands((ort, wesen) => …))`, nie `e.location` von Hand – im eigenen Spiel zählt damit genau, wo er steht. Was sein Ziel bis zuletzt verfolgt (ein Strahl), zielt auf `foreseen(target)` und trifft auch dort.
- **`lands`**: der Tick des ersten Treffers bei allem, was nur die Bewegung ankündigt und dem man ausweichen soll (Biss, Hieb, Stoß; `strike` und `grab` setzen es selbst). Gegen jemanden weit weg holt er dann gerade so viel langsamer aus, dass dieselbe Reaktion reicht wie
  im eigenen Spiel; dort ändert sich nichts (`slower` in `core/boss.js`, geprüft in `tests/verzug_mehr.js`).
- **Freie Sicht**: Niemandem füllt seine eigene Niederlage den Bildschirm. `spray` macht seine Funken dort klein, wo jemandes Augen sind, `beam`, `line` und `arc` verblassen eine Armlänge vor
  ihm, `blast` zeigt die Wolke nur denen, die nicht in ihr stehen. Körper bleiben drei Blöcke weg (`tests/bossabstand.js`).

Der Boss kann: `boss.hit(liste, { damage, push: [weg, hoch], from, afflict, once })`, `boss.around(ort, radius, höhe)`, `boss.cone(…)`, `boss.foes.all()`, `boss.hurt`, `boss.push`, `boss.fling`,
`boss.mouth`, `boss.point(x, y, z)`, `boss.center`, `boss.forward`, `boss.angleTo(ort)`, `boss.sees(wesen)`, `boss.ground(ort)`, `boss.inside(ort, radius)`, `boss.arena`, `boss.gesture`, `boss.pose`,
`boss.sound(name, laut, hoch, ort)`, `boss.say("roar")`, `boss.shake(radius, stärke, ticks)`, `boss.announce("§c", t(…))`, `boss.walk`, `boss.chase`, `boss.flyTo`, `boss.glide`, `boss.jump`, `boss.place`,
`boss.setMode("ground"|"air"|"water"|"ghost")`, `boss.summon(id, ort)`, `boss.minionCount()`, `boss.stun(ticks)`, `boss.shield({ left })` oder `({ hits })`, `boss.armor(true)` (zeigt einen Panzer an), `boss.phase`, `boss.share`, `boss.rage`, `boss.data` (frei; `boss.data.keep` wird gespeichert).
Schaden nennst du mit den Zahlen aus Java: Schwierigkeit, Rüstung und Schild rechnet das Spiel, Wut, Zorn und Härte das Gerüst.

**Szene** (Wiedergeburt, Kokon, Steinschlaf): `boss.perform({ ticks, clip, tick(boss, i), end(boss, ganz), hurt(boss, hit) })` – so lange tut er nichts anderes, und `hurt` gibt zurück, wie
viel von einem Treffer durchkommt (ohne: nichts). `boss.endScene()` bricht sie ab.

Geschosse: `shoot(boss, "fireball", von, richtung, tempo, schaden)`; Arten in `core/shots.js`, eigene mit `defineShot("karte", { entity, look, radius, hit, burst(shot, ort), falls, rolls, … })`:
`direct` trifft nur den, den es berührt, `flat` alle im Umkreis gleich stark, `least` lässt am Rand noch so viel übrig, `guided` mit `guide(shot)` lenkt selbst, `returns` lässt sich zurückschlagen, `cause: "magic"`.
Mehrere zugleich starten mit `fanOut(von, richtung, anzahl, grad)` nebeneinander – aus einem Punkt abgeschossen träfen sie sich gegenseitig. Durch eigene Diener fliegen sie hindurch.
Eigene Bilder für `fx.flat` und `fx.stand`: `fx.defineShapes("hueter", ["web", …])`.
Zu sehen und zu hören: `fx.burst spray ring disc sector column helix line flat beam fan lane circle castCircle wave stand pillar bolt arc blast` (ein Aufruf zeichnet eine ganze Form); Blöcke auf Zeit: `placeFor(dimension, ort, block, ticks)`.
`fx.beam` (und `fx.line` mit „glow“) zieht eine klare Linie aus wenigen Bildern statt aus vielen Funken. Leuchtendes (`glow`) leuchtet nur im Dunkeln: Vor hellem Himmel würde aus Feuer blasses Weiß.
Ansehen ohne Spiel: `python3 tools/kunst_schau.py BILD.png --grund schnee,sculk "fx.circle(d, at(0, 7), 3, 30, { color: 0x9fe8ff })"` zeichnet einzelne Aufrufe aus den Augen eines Spielers.
Zweite Gestalt: `refuseDeath: boss => !!transform(boss, "kingdomsatwar:…", { awaken: true })` (dasselbe Wesen: `boss.data.keep`, Leben auffüllen, `setBar(boss, "schrolli_true")`).

**Leiste:** Sie ergibt sich ganz aus dem Leben (`core/gauge.js`): Füllung, helle Spur, Treffer, Heilung, zerspringende Edelsteine, Schild (`shield`, `armor`) und Zorn. Mitten im
Kampf eine andere: `setBar(boss, "schrolli_true")`. Für Wesen ohne dieses Gerüst: `openGauge({ bar, range, life, at, state })`, am Ende `close({ fallen })`. Die Herrscher der Reiche
(`war/realm/lordbar.js`) malt `tools/kaw/lordbars.py` aus ihrem Wappen („wappen“ in `bossbars.json`); wer keinen festen Namen hat („frei“), gibt ihn mit: `title: german => "…"`. Gemalt wird sie in
`tools/kaw/bossbars.py` (dort steht auch, wie die Nachricht aufgebaut ist und warum nie ein Bild wechselt); was um sie schwebt, liest `barlife.py` aus der Java-Mod. Ansehen:
`python3 tools/leisten_schau.py PAKET BILD.png fire:0.4:0.1:treffer` (oder `--alle halb`, `--karte anni2`, `--visier 6:0.5`); prüfen: Probe `bossleiste`.
**Große Karte:** `title(player, name, beiname, { draw: bossCard("anni2") })` zeigt statt des gewöhnlichen Titels die Karte dieser Leiste (`core/card.js`, `tools/kaw/bosscard.py`).
**Abstand:** Große Figuren schieben jeden sanft aus sich heraus (`berth`: Blöcke von der Mitte, ergibt sich aus der Größe; `berth: 0` schaltet es ab). Wer sich oder einen Doppelgänger
irgendwohin setzt, nimmt `boss.apart(ort)`: Dann erscheint niemand im Gesicht eines Spielers (Probe `bossabstand`).
**Sieg:** Gewonnen hat, wer beim letzten Treffer dabei ist – auch wenn er noch stirbt, während der Boss vergeht (`boss.victors`); von da an schadet der Boss niemandem mehr.

**Sparsam bleiben:** Ein Aufruf für Teilchen kostet etwa 0,02 ms – gleich, wie viele er zeichnet. Also lieber eine Form mit vielen Teilchen als viele kleine Aufrufe, Spuren nur jeden zweiten bis
vierten Tick, `boss.foes.all()` je Angriff und Tick nur einmal. Ziel: höchstens etwa 0,3 ms je Boss und Tick (`tests/leistung_bosse.js` misst es).

## Härte

Wie in Java (`rules/Hardness`, `rules/HardCombat`) trägt jeder Boss einen festen Zuschlag; du musst nichts dafür tun (`core/mettle.js`, Kennzeichen `hard` in `data/bosses.js`).

| | Leben | Schaden | heilt von selbst | Soldaten, Drachen, Golems |
|---|---|---|---|---|
| Drachen, Erzmagier | +25 % | +15 % | 2 % je Sekunde: zehn Sekunden kein Treffer und kein Kämpfer in 32 Blöcken | 40 % |
| Mini-Bosse, der Zerbrochene König | +25 % | +15 % | ebenso | voll |
| Weltenbosse, Hüter, Manuel (`hard`) | +100 % | +50 % | ein halbes Leben je Sekunde: fünf Sekunden kein Treffer, auch wenn jemand danebensteht | voll |

Gedachtes Leben = Grundwert × `strength.health` × zweite Gestalt × (Schwierigkeit × Mitstreiter + Zuschlag): Die Zuschläge werden addiert. Die Leiste bleibt so lang, wie sie ist; dafür zählt
jeder Treffer weniger (`boss.tough`). Was in Java in Lebenspunkten heilt, heilt hier mit `boss.mend(punkte)`, was in Anteilen heilt, mit `boss.heal(…)`. In `afterDamage` steht wieder der
Schaden, den der Treffer in Java gemacht hätte. Hiebe und Zauber der `hard`-Bosse schwächen mitunter (15 %, vier Sekunden), die Sternenweberin vergiftet (30 %, fünf Sekunden), Geschosse nicht.

## Drachen und Erzmagier

- **Ein Drache** ist `defineBoss("kingdomsatwar:fire_dragon_boss", dragon("fire", { attacks, tick, death, afflict, egg }))`. `dragon` (`dragons/common.js`) bringt Schritt, Flug, Aufbäumen, Launen, Ei und
  Siegelsplitter mit, dazu die gewöhnlichen Angriffe mit den Zahlen aus Java. Neue Nester stehen in `lairs.js`.
- **Ein Erzmagier** ist `defineBoss("kingdomsatwar:fire_mage", mage("fire", { spell, reach, strike, trap, ultimate, tick, struck, immune, fury, more }))` (`mages/common.js`, dort steht, was jedes Feld tut).
  Er schläft in der Spitze seines Turms; wer seinen Saal betritt, steht mit ihm in der Arkanen Sphäre (`tower.js`). Verliert man, sitzt er danach geheilt wieder oben.
- **Spiegelbilder** (`images.js`): `mirror(boss, ort)`, `imagesOf(boss)`. Ein Treffer zerbricht sie. **Geschosse, die ihr Ziel verfolgen** (`missiles.js`): `missile(boss, ziel, von, richtung, tempo, schaden)`.

## Hüter, Mini-Bosse, Bosse in Räumen (`hueter/`)

- `mini("sand_pharaoh", { speed, melee, wakes, rages, attacks })` (`mini.js`) und `guardian("sea_witch", { arena, wakeAt, rage, … })` (`guardian.js`) bringen mit, was diese Bosse gemeinsam haben: schlafen,
  erwachen, Zorn bei 40 % oder halbem Leben, Heimkehr. Sieben fertige Künste mit Zahlen wie in Java: `nova rift barrage vortex step bind call` (`arts.js`).
- **Einen Boss in einen Raum stellen**: `startBossRoom("crypt_king", { dimension, at, yaw, box, id, health, damage }, spieler)`, dazu `resetBossRoom(id)`, `clearBossRoom(id)` (`rooms.js`, dort steht alles).
- **Schreine** (`shrines.js`): Hüterstein, Hexenkessel, Seelenglocke, Sternengelege, Uhrwerkherz, Rabenbanner. Wo so ein Block steht, schläft sein Hüter; eine Gabe ruft ihn nach dem Sieg zurück.
- **Bilder, Gesten, Haltungen**, die beim Umwandeln fehlten: `tools/kaw/hueter.py` und `hueter_poses.py` (Schritt „hueter“).

## Kampfwelten

```js
wake: { radius: 8, run: boss => startArena({ world: "moon_stage", island: { radius: 31, below: 18, above: 32, taper: 0.86 }, dimension: boss.dimension, focus: boss.home, lair: boss.lair,
  boss: (dimension, center) => summonBoss("kingdomsatwar:miss_mystik", dimension, center, { awaken: true }) }) },
```

`startArena` baut die Bühne (`stage`: gebaut, aus `STAGES`; `island`: Abbild des Horts), holt alle am Hort hinüber, lässt den Boss erwachen und bringt am Ende alle samt Beute heim –
auch nach einem Absturz. Stürze, Tod, Bauverbot, Nachzügler (`joinArena(fightAt(lair), player)`) und mehrere Kämpfe zugleich sind geregelt; `changeStage(fight, 1)` wechselt die Bühne mitten im Kampf.
Den Ausgang meldet `on("arena_over", ({ lair, won, players }) => …)`. Welten und Maße: `tools/kaw/arenas.py`.
Orte außerhalb der Kampfwelten stellt `protect({ active, test, color, key })` unter denselben Schutz (nichts bauen, abbauen, sprengen, keine Enderperle) – so der Saal eines Erzmagiers, solange sein Bannsiegel hält.

## Ansagen

`boss_started`, `boss_phase`, `boss_defeated`, `boss_left`, `boss_asleep`, `boss_transformed`, `arena_started`, `arena_over`, `fight_music`, dazu `enemy_killed` je Sieger (mit `boss: true`, `first`) –
Felder in `core/bus.js`. Ob jemand einen Boss schon wecken darf, fragt man mit `ask("may_fight", { player, id }, true)`.

## Prüfen

```js
probe("keeper", async t => {
  await trial(t, "kingdomsatwar:stone_keeper", { x: 400, spots: { sprung: 9 }, maybe: ["rufe"] });
}, { seconds: 90 });
```

`trial` meldet je Angriff Dauer, Treffer und Schaden, dazu Phasen, Sieg, Ansagen und Beute (`linger: { sanduhr: 95 }`: so lange wirkt er nach; neue Diener zählen als Erfolg; `water: { radius, depth }`: ein See
in der Mitte; `prepare(boss, me, name)`: vor jedem Angriff; `before`/`after`: vor dem letzten Treffer und nach dem Sieg). `boss.force("name", ziel)` löst einen Angriff sofort aus; `boss.fury.start("rain")` einen Zornangriff.
Gemessen auf 1.26.71: Ein Wesen bewegt sich mit `clearVelocity()` und `applyImpulse(v)` genau `v` je Tick (das macht `boss.vel`); Trefferkästen drehen sich nicht mit, darum schaltet das Gerüst acht Fassungen um;
`applyDamage` mit Angreifer rechnet die Schwierigkeit mit ein (schwer: das Anderthalbfache).

**Vorwarnzeiten:** `trial` druckt je Boss „Ansagen“: wie viele Ticks vom Beginn bis zum Treffer vergehen, welches Zeichen wie früh auf dem Getroffenen lag, und unter „knapp“, was kürzer als eine halbe Sekunde ist oder weit trifft, ohne sich zu zeigen.
**Der Kampf in Bildern:** Mit der Probe `film` dazu (`film,drachen1`) schreibt der Prüfstand jede Kunst mit – Boss, Geste, Teilchen, Geschosse, Requisiten –, und
`python3 tools/kampf_schau.py PAKET PROTOKOLL BILD.png fire_dragon_boss --grund netherrack` zeichnet daraus, was der Spieler sah: Zeichen, kurz vor dem Treffer, Treffer, Nachhall.
