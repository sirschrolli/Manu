// Große Bosse und Doppelgänger stehen nie in der Kamera: Wer in ihrer Figur steht, wird sanft hinausgeschoben, Klone erscheinen und stürzen drei Blöcke vor einem ab.
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";
import { summonBoss } from "../boss/core/index.js";
import { propsOf } from "../boss/welten/props.js";
import { flat } from "../core/vec.js";

const BIG = ["stone_keeper", "minotaur", "fire_dragon_boss", "hour_warden", "anni_troll"];

probe("bossabstand", async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 300, size: 30 }), { at } = place;
  const { me, act } = await player({ at: { x: at.x + 12, y: at.y, z: at.z } }), body = steel(me), seen = [];
  for (const name of BIG) {
    me.teleport({ x: at.x + 12, y: at.y, z: at.z });
    const boss = summonBoss(`kingdomsatwar:${name}`, dimension, at, { home: at });
    for (let i = 0; i < 80 && !boss.fighting; i++) await wait(5);
    // still stehen lassen: Nur der Abstand zählt
    const calm = () => (body.heal(), boss.idle = boss.data.hazard = 1e6, boss.fury?.hold(1e6));
    calm();
    await wait(10);
    boss.def.move ? (boss.data.stutter = 0) : 0;
    me.teleport({ x: boss.pos.x + 0.4, y: boss.pos.y, z: boss.pos.z });
    let inside = 0;
    for (let i = 0; i < 40; i++) {
      calm();
      await wait(1);
      if (flat(me.location, boss.pos) < boss.berth * 0.8) inside++;
    }
    const out = flat(me.location, boss.pos);
    // jetzt läuft er mit aller Kraft hinein
    let nearest = 99;
    for (let i = 0; i < 40; i++) {
      calm();
      const l = me.location, d = Math.max(0.1, flat(l, boss.pos));
      if (i % 4 === 0) act("move", (boss.pos.x - l.x) / d, (boss.pos.z - l.z) / d, 1);
      await wait(1);
      nearest = Math.min(nearest, flat(me.location, boss.pos));
    }
    await act("stop");
    seen.push(`${name}: Platz ${boss.berth.toFixed(1)}, draußen nach ${inside} Ticks bei ${out.toFixed(1)}, hineinlaufend ${nearest.toFixed(1)}`);
    ok(boss.berth > 1.5 && out > boss.berth * 0.85 && inside < 25, `${name} schiebt niemanden hinaus: ${seen.at(-1)}`);
    ok(nearest > boss.berth * 0.5, `${name} lässt sich durchlaufen: ${seen.at(-1)}`);
    if (name === "anni_troll") {
      // Klone: beim Erscheinen und bis zuletzt drei Blöcke fort
      me.teleport({ x: boss.pos.x + 2.7, y: boss.pos.y, z: boss.pos.z });
      calm();
      ok(boss.force("clones", me), "Klone lassen sich nicht auslösen");
      const near = new Map(), born = [];
      for (let i = 0; i < 90; i++) {
        await wait(1);
        for (const p of propsOf(boss, "klon")) {
          const d = flat(p.at, me.location);
          if (!near.has(p)) born.push(d);
          // (was ihn hochwirft, wirft ihn auch über die nächsten hinweg: Das zählt nicht)
          near.set(p, Math.min(near.get(p) ?? 99, Math.abs(me.location.y - p.at.y) < 2 ? d : 99));
        }
      }
      ok(born.length >= 3 && Math.min(...born) > 2.9, `Klone erscheinen im Gesicht: ${born.map(d => d.toFixed(1)).join(" ")}`);
      ok(Math.min(...near.values()) > 2.2, `Klone laufen in die Kamera: ${[...near.values()].map(d => d.toFixed(1)).join(" ")}`);
    }
    boss.leave();
    await wait(5);
  }
  place.clean();
  console.warn(`[KAW] Abstand: ${seen.join(" | ")}`);
}, { seconds: 150 });
