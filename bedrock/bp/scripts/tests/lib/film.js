// Schreibt mit, was ein Spieler während einer Kunst sieht: den Boss und seine Geste, Teilchen, Geschosse, Requisiten. tools/kampf_schau.py zeichnet daraus
// Bilder aus seinen Augen. Läuft nur, wenn die Probe „film“ dabei ist (tests/film.js).
import { system } from "@minecraft/server";
import { signs } from "../../boss/core/fx.js";

const reels = new Set(), PIECE = 1500, REACH = 60, SHAPE = ["form", "count", "size", "far", "life", "yaw", "tint", "pace", "h0", "h1"];
const r = (v, n = 100) => Math.round(v * n) / n;
const property = (entity, name) => {
  try {
    return entity.getProperty(`kingdomsatwar:${name}`);
  } catch {
    return undefined;
  }
};

/** `begin(name)` vor jeder Kunst, `end()` danach (druckt den Film); `at`: Mitte des Kampfplatzes, von dort wird gezählt. */
export function film(boss, me, at) {
  const { gesture, rest, hurt } = boss, spot = p => [r(p.x - at.x), r(p.y - at.y), r(p.z - at.z)];
  let now;
  const since = () => system.currentTick - now.start;
  const reel = {
    drawn(id, p, color, values, dir) {
      if (!now || Math.hypot(p.x - at.x, p.z - at.z) > REACH || now.p.length > 900) return;
      const v = {};
      for (const k in values) v[k] = r(values[k], 1000);
      now.p.push([since(), id, ...spot(p), color, dir ? [r(dir.x), r(dir.y), r(dir.z)] : 0, v]);
    },
    look() {
      if (!now || !boss.valid || since() > 260) return;
      const t = since(), head = me.getRotation();
      now.b.push([t, ...spot(boss.entity.location), r(boss.yaw, 10), r(boss.head, 10), r(boss.pitch, 10)]);
      now.m.push([t, ...spot(me.location), r(head.y, 10), r(head.x, 10)]);
      for (const e of boss.dimension.getEntities({ location: at, maxDistance: REACH })) {
        if (e.id === boss.entity.id || e.id === me.id || e.typeId === "minecraft:item" || e.typeId === "minecraft:xp_orb") continue;
        let thing = now.o.get(e.id);
        if (!thing) {
          if (now.o.size > 60) continue;
          now.o.set(e.id, (thing = [e.typeId.replace("kingdomsatwar:", ""), 0, []]));
        }
        thing[1] = property(e, "look") || thing[1];                  // (im selben Tick, in dem sie gesetzt wird, nennt das Spiel noch die alte)
        const turn = e.getRotation();
        thing[2].push([t, ...spot(e.location), r(turn.y, 1), r(turn.x, 1), property(e, "stage") ?? 0]);
        if (thing[0] === "spell_fx" && thing[2].length < 3) thing[3] = Object.fromEntries(SHAPE.map(name => [name, property(e, name)]));      // (Zauberform: was, wie groß, wohin)
      }
    },
  };
  reels.add(reel);
  boss.gesture = function (clip, tempo = 1) {
    gesture.call(this, clip, tempo);
    now?.g.push([since(), this.data.gesture ?? clip, r(tempo)]);
  };
  boss.rest = function () {
    if (this.data.gesture !== undefined) now?.g.push([since(), "", 1]);
    rest.call(this);
  };
  boss.hurt = function (target, ...more) {
    if (now && target.id === me.id) now.x.push(since());
    return hurt.call(this, target, ...more);
  };
  return {
    begin(name) {
      now = { start: system.currentTick, n: name, e: boss.name, c: boss.def.clips ?? boss.name, h: boss.body.height, l: property(boss.entity, "look") ?? 0, s: property(boss.entity, "poses") ?? 0, b: [], m: [], g: [], x: [], p: [], o: new Map() };
      reel.look();
    },
    end() {
      if (!now) return;
      const { start, ...film } = now, text = JSON.stringify({ ...film, o: [...now.o.values()] }), n = Math.ceil(text.length / PIECE);
      for (let i = 0; i < n; i++) console.warn(`[KAW] FILM ${boss.name}.${now.n} ${i + 1}/${n} ${text.slice(i * PIECE, (i + 1) * PIECE)}`);
      now = undefined;
    },
    close() {
      reels.delete(reel);
      delete boss.gesture, delete boss.rest, delete boss.hurt;
    },
  };
}
signs.drawn = (...call) => reels.forEach(reel => reel.drawn(...call));
system.runInterval(() => reels.forEach(reel => reel.look()), 2);
