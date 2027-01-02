// Misst, wie früh man sieht, was kommt: vom Beginn einer Kunst bis zum ersten Treffer (das Ausholen) und vom ersten Zeichen am Boden, das den Getroffenen
// umfasst, bis zum Treffer. Der Prüfstand (boss.js) druckt daraus je Boss eine Zeile; was zu knapp ist, steht unter „knapp“.
import { system } from "@minecraft/server";
import { signs } from "../../boss/core/fx.js";
import { flat } from "../../core/vec.js";

/** So viel Zeit braucht jeder, um auszuweichen (Ticks); weiter als `ARM` Blöcke vom Körper muss ein Zeichen am Boden stehen. */
const LEAST = 10, ARM = 6;
const listeners = new Set();
signs.heard = (...sign) => listeners.forEach(hear => hear(...sign));

/** Hört an einem Kampfplatz mit. `begin(name)` vor jeder Kunst, `end()` danach, `line()` am Schluss. */
export function warnings(boss, me, reach = 120) {
  const rows = [], { hurt } = boss;
  let now;
  const hear = (shape, at, radius, ticks) => {
    if (now && flat(at, boss.pos) < reach) now.signs.push({ shape, at: { ...at }, radius, ticks, tick: system.currentTick });
  };
  listeners.add(hear);
  boss.hurt = function (target, damage, cause) {
    if (now && !now.hit && target.id === me.id) {
      const tick = system.currentTick, l = target.location;
      now.hit = tick;
      now.far = flat(l, boss.pos) - boss.body.width / 2;
      // welches Zeichen lag zuerst auf ihm (oder zeigte als Linie auf ihn)?
      const seen = now.signs.filter(s => tick - s.tick <= s.ticks + 12 && flat(s.at, l) <= s.radius + 1.2 && tick > s.tick).sort((a, b) => a.tick - b.tick)[0];
      now.sign = seen && { shape: seen.shape, early: tick - seen.tick };
    }
    return hurt.call(this, target, damage, cause);
  };
  return {
    begin: name => (now = { name, start: system.currentTick, signs: [] }),
    end() {
      if (now) rows.push(now);
      now = undefined;
    },
    line() {
      listeners.delete(hear);
      delete boss.hurt;
      const text = r => (r.hit ? `${r.name} ${r.hit - r.start}t${r.sign ? `/${r.sign.shape} ${r.sign.early}t` : ""} (${r.far.toFixed(0)})` : `${r.name} –`);
      const poor = rows.filter(r => r.hit && (r.hit - r.start < LEAST || (r.far > ARM && (r.sign?.early ?? 0) < LEAST)));
      return { rows, poor, text: `${rows.map(text).join(" | ")}${poor.length ? ` || knapp: ${poor.map(text).join(", ")}` : ""}` };
    },
  };
}
