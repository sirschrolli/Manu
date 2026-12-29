// Die Bossleiste, wie sie am Bildschirm ankommt: Auftritt, weiches Gleiten, Treffer, Spur, Phase, Heilung, Schild, mehrere zugleich, Entfernung, Abgang.
import { probe } from "./lib/probe.js";
import { bars, decode } from "./lib/leiste.js";
import { stage, steel } from "./lib/boss.js";
import { message, openGauge } from "../boss/core/gauge.js";
import { summonBoss } from "../boss/core/index.js";
import { FIELDS, LETTERS, MARKS } from "../data/bars.js";

const ID = "kingdomsatwar:fire_dragon_boss";

probe("bossleiste", async ({ ok, equal, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 300, size: 40 }), { at } = place;
  const { me } = await player({ at: { x: at.x + 8, y: at.y, z: at.z } });
  const body = steel(me);
  equal(message(me), "", "ohne Boss gibt es keine Nachricht");
  const boss = summonBoss(ID, dimension, at, { home: at });
  /** Merkt sich `ticks` Ticks lang, was dort steht. */
  const film = async ticks => {
    const out = [];
    for (let i = 0; i < ticks; i++) {
      out.push(bars(me)?.[0]);
      await wait(1);
    }
    return out;
  };

  // Auftritt: erst senkt sie sich herab, dann lädt sie sich auf
  const cards = [], watch = (async () => {
    for (let i = 0; i < 150; i++) {
      cards.push(message(me).slice(-5));
      await wait(1);
    }
  })();
  const start = (await film(60)).filter(Boolean);
  equal([start[0]?.bar, [...new Set(start.map(p => p.steht))].join(""), start[0]?.jetzt], ["fire", "vio", 0], "erst lädt das Gerät den Bogen, dann Auftritt");
  await watch;
  equal([...new Set(cards.filter(Boolean))], ["b001v", "b001i", "b001s", "b001x", "b000o"], "die große Karte: laden, kommen, stehen, gehen, fort");
  for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
  boss.idle = boss.data.hazard = 1e6;
  body.heal();
  await wait(30);
  const full = bars(me)[0];
  equal([full.jetzt, full.gleich, full.spur, full.stein1 + full.stein2 + full.stein3, full.mehr, full.sturm, full.treffer + full.heilt + full.phase], [1000, 1000, 1000, "xxo", "c000", "d000", "ooo"], "voll und in Ruhe");
  ok(message(me).length === 6 + 3 * FIELDS.reduce((n, [, w]) => n + w, 0) + 13 && !/[^\x20-\x7e]/.test(message(me)), "feste Breite, nur einfache Zeichen");

  // Treffer: Füllung gleitet, die Spur steht erst und schließt dann auf; „gleich“ sagt voraus, wo „jetzt“ in fünf Ticks ist
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.8);
  const hit = await film(60), life = hit.map(p => p.jetzt), trail = hit.map(p => p.spurjetzt), first = life.findIndex(v => v < 1000);
  ok(life.every((v, i) => !i || v <= life[i - 1]) && life.at(-1) === 800, `die Füllung gleitet nicht: ${life.join(" ")}`);
  ok(Math.max(...life.slice(1).map((v, i) => life[i] - v)) < 90, `sie springt: ${life.join(" ")}`);
  ok(trail.slice(first, first + 9).every(v => v === 1000) && trail.at(-1) === 800 && trail.every((v, i) => !i || v <= trail[i - 1]), `die Spur läuft nicht nach: ${trail.join(" ")}`);
  const off = hit.slice(first + 1, 50).map((p, i) => Math.abs(p.gleich - hit[first + 6 + i].jetzt) + Math.abs(p.spurgleich - hit[first + 6 + i].spurjetzt));
  ok(Math.max(...off) <= 2, `„gleich“ trifft nicht zu: ${off.join(" ")}`);
  ok(hit.every(p => p.deckt === Math.max(p.jetzt, p.gleich)), "die Deckbilder ohne Bewegung stehen falsch");
  ok(hit.some(p => "ab".includes(p.treffer)) && hit.at(-1).treffer === "o", "der Treffer blitzt nicht auf");
  const before = hit.find(p => p.treffer !== "o").treffer;
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.79);
  ok((await film(8)).some(p => p.treffer !== "o" && p.treffer !== before), "der zweite Treffer hat dasselbe Zeichen: Das Gerät sähe ihn nicht");

  // Phase: Edelstein zerspringt, es schwebt mehr
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.5);
  const broken = await film(12), crack = broken.map(p => p.bricht).find(c => c !== "o");
  equal([LETTERS.indexOf(crack) % MARKS.length, broken.at(-1).stein1, broken.at(-1).stein2, broken.at(-1).mehr, broken.at(-1).sturm], [MARKS.indexOf(0.6), "o", "x", "c001", "d000"], "neue Phase");
  ok(broken.some(p => p.phase !== "o"), "die neue Phase blitzt nicht auf");
  boss.heal(boss.health.effectiveMax * 0.05);
  ok((await film(10)).some(p => p.heilt !== "o"), "Heilung schimmert nicht");
  boss.shield({ left: 50 });
  await wait(4);
  equal(bars(me)[0].schild, "x", "Schild");
  boss.shield();
  await wait(4);
  equal(bars(me)[0].schild, "o", "Schild wieder fort");
  equal(boss.entity.nameTag, "", "am Wesen steht kein Name mehr");
  ok(!boss.entity.getComponent("minecraft:boss"), "Minecrafts Balken ist noch da");

  // Mehrere zugleich: höchstens drei
  const others = ["ice", "minotaur", "anni"].map((bar, i) => openGauge({ bar, range: 40, life: () => 0.9 - i * 0.2, at: () => ({ where: dimension, spot: { x: at.x + 4 + i, y: at.y, z: at.z } }) }));
  await wait(20);
  equal(bars(me).map(p => p.bar), ["fire", "anni", "minotaur"], "die drei nächsten, die erste bleibt oben");
  others.forEach(gauge => gauge.close());
  await wait(50);
  equal(bars(me).map(p => p.bar), ["fire"], "danach wieder nur seine");

  // Wer fortgeht, sieht sie vergehen, und das Gerät bekommt noch ausdrücklich „leer“
  const left = [];
  for (let i = 0; i < 60; i++) {
    if (i % 5 === 0) me.teleport({ x: at.x + 8, y: at.y + 150, z: at.z });
    left.push(message(me));
    await wait(1);
  }
  const places = left.map(decode);
  ok(places.some(p => p?.plaetze[0]?.steht === "x") && places.some(p => p && !p.plaetze.length) && left.at(-1) === "", `Abgang: vergehen, leer, nichts: ${places.map(p => (p ? p.plaetze.map(q => q.steht).join("") || "-" : "~")).join("")}`);
  me.teleport({ x: at.x + 8, y: at.y, z: at.z });
  await wait(20);
  equal(bars(me)?.map(p => p.bar), ["fire"], "zurück in der Nähe");

  // Besiegt: Sie läuft leer und vergeht (erst abwarten, bis sie nach der Rückkehr wieder ganz dasteht)
  body.heal();
  await wait(30);
  boss.collapse(me);
  const end = (await film(70)).filter(Boolean);
  ok(end.some(p => p.steht === "o" && p.jetzt < 60) && end.at(-1).steht === "x", `Tod: ${end.map(p => p.steht + p.jetzt).join(" ")}`);
  await wait(20);
  equal(message(me), "", "danach steht nichts mehr da");
  // Er stirbt zu Ende, ehe die nächste Probe denselben Platz nimmt (sonst zählte sie seine Beute und sein Ei mit)
  for (let i = 0; i < 80 && boss.valid; i++) await wait(5);
  place.clean();
});
