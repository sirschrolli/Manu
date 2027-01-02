// Kurz nach einem Treffer zählt auch gegen Spieler, was der nächste über ihn hinaus wert ist: Wer brennt, den trifft der Boss fast mit voller Wucht.
//
// Gemessen (26.12.): Im Fenster nennt das Ereignis den Überschuss. Schreibt eine Regel etwas anderes zurück, gilt es ganz, wenn es mehr ist als der letzte Treffer, sonst gar nicht:
// Nach vier Punkten kommen von neun (Überschuss fünf) fünf an, aus fünf werden acht oder zwölf, wenn man sie hineinschreibt, aus fünf werden null, wenn man drei hineinschreibt.
// Ist der zweite Treffer also nicht einmal doppelt so hart und ändert ihn eine Regel, verfällt sein Rest (in Java zählt er).
import { hurt } from "../core/combat.js";
import { setStats } from "../core/stats.js";
import { deal } from "../mobs/strike.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const round = v => Math.round(v * 100) / 100;

probe("abgleich1_schonzeit", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), spot = { x: at.x + 5.5, y: at.y, z: at.z + 0.5 }, life = me.getComponent("minecraft:health");
  const [sheep, pig] = ["sheep", "pig"].map((id, i) => dimension.spawnEntity(`minecraft:${id}`, { ...spot, z: spot.z + 10 * i - 5 }));
  for (const e of [sheep, pig]) e.addEffect("slowness", 20000, { amplifier: 200, showParticles: false });
  me.addEffect("health_boost", 20000, { amplifier: 24, showParticles: false });
  await wait(5);
  // Erst vier Punkte, drei Ticks später zwanzig, so wie Bosse und wie Monster treffen (Schwierigkeit schwer: mal anderthalb): der Überschuss kostet 24, mit einem Fünftel Schutz 19,2
  for (const [name, strike] of [["Boss", (amount, by) => hurt(me, amount, by)], ["Monster", (amount, by) => deal(by, me, amount)]]) {
    for (const [shield, due] of [[0, 24], [0.2, 19.2]]) {
      setStats(me, "probe", shield ? { protection: shield } : undefined);
      await wait(25);
      life.resetToMaxValue();
      strike(4, sheep);
      await wait(3);
      const before = life.currentValue;
      strike(20, pig);
      const lost = round(before - life.currentValue);
      say(`Schonzeit, ${name}, Schutz ${shield}: der zweite Treffer kostet`, lost, "Java", due);
      ok(Math.abs(lost - due) < 0.06 * due, `${name}, Schutz ${shield}: ${lost} statt ${due}`);
    }
  }
  // In Flammen: zehn Hiebe zu zehn, jeder verliert höchstens den einen Punkt des Feuers
  setStats(me, "probe", { protection: 0.2 });
  let all = 0;
  for (let i = 0; i < 10; i++) {
    life.resetToMaxValue();
    me.setOnFire(8, false);
    await wait(21);
    const before = life.currentValue;
    hurt(me, 10, pig);
    all += before - life.currentValue;
  }
  me.extinguishFire(false);
  setStats(me, "probe");
  say("Schonzeit, in Flammen: zehn Hiebe kosten", round(all), "Java 112 bis 120");
  ok(all > 110 && all < 121, `In Flammen: ${round(all)} statt 112 bis 120`);
}, { seconds: 90 });
