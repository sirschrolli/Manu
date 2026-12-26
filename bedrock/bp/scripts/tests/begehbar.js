// Begehbarkeit auf dem echten Server (README der Java-Mod, „Begehbarkeit aller Bauwerke“). Ob jede Truhe und jedes Stockwerk zu erreichen ist, rechnet tools/begehen.py
// an den fertigen Kacheln aus; hier zeigt sich, ob seine Annahmen stimmen:
//   Formen     Ein winziges Lot fällt an neun Stellen auf jeden Block, der in einem Bauwerk steht. Wo es liegen bleibt, ist seine Kollision zu Ende.
//   Wege       Ein Probenspieler geht in Bauwerken der Welt wirklich die Treppen und Leitern hinauf, auf dem Weg, den begehen.py gefunden hat.
//   Ranken     An unseren Ranken klettert man wie an einer Leiter.
//   Pfahldorf  Der Bauhof setzt es auf eine Wiese und an ein Ufer: Liegen Steg und Haustür gleich hoch, kommen die Bewohner hinein und heraus, kommt ein Spieler vom Land hinauf?
// Die Daten legt tools/begehen_probe.py in das gebaute Paket (hier im Quellbaum sind sie leer, dann sagt die Probe es und prüft nur den Rest).
import { BlockPermutation, system } from "@minecraft/server";
import { jumping } from "../blocks/touch.js";
import { lead } from "../core/mind.js";
import { WALK, standNear, stopWalk, walkTo } from "../core/walk.js";
import { empty, raise } from "../world/build.js";
import { SITES } from "../world/generated/sites.js";
import { withLoaded } from "../world/load.js";
import { DORF, FORMEN, WEGE } from "./lib/begehbar_daten.js";
import { probe } from "./lib/probe.js";

const say = text => console.warn(`[KAW] MESS ${text}`), LOT = "kingdomsatwar:lot", K = "kingdomsatwar:";
const send = (me, action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: me.name, action, args }));

probe("Begehbar: Formen", async ({ ok, dimension, at, wait }) => {
  if (!FORMEN.length) return say("keine Formen im Paket (tools/begehen_probe.py)");
  const PLACES = [];
  for (let x = -15; x <= 15; x += 3) for (let z = -15; z <= 15; z += 3) PLACES.push([at.x + x, at.z + z]);
  const POINTS = [1.6, 8, 14.4], wrong = [], gone = [], changed = [], SIDES = { north: [0, -1], south: [0, 1], west: [-1, 0], east: [1, 0] };
  // Zäune, Mauern und Scheiben schließen sich an, was wirklich neben ihnen steht: Verglichen wird mit der Form des Zustands, den der Block am Ende hat
  const named = permutation => permutation.type.id + JSON.stringify(Object.entries(permutation.getAllStates()).sort(([a], [b]) => (a < b ? -1 : 1))), known = new Map();
  for (const [id, states, heights] of FORMEN) {
    try {
      known.set(named(BlockPermutation.resolve(id, states)), heights);
    } catch { /* (das meldet gleich der Versuch, ihn zu setzen) */ }
  }
  const plain = states => JSON.stringify(states).replaceAll("minecraft:", "").replaceAll('"', "");
  let seen = 0, joined = 0;
  for (let from = 0; from < FORMEN.length; from += PLACES.length) {
    const batch = FORMEN.slice(from, from + PLACES.length), lots = [];
    dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} stone`);
    dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 3} ${at.z + 16} air`);
    await wait(2);
    const put = batch.map(([id, states], i) => {
      const spot = { x: PLACES[i][0], y: at.y, z: PLACES[i][1] };
      try {
        const permutation = BlockPermutation.resolve(id, states);
        for (const [side, [dx, dz]] of Object.entries(SIDES)) {
          const joint = states[`minecraft:connection_${side}`] ?? (states[`wall_connection_type_${side}`] ?? "none") !== "none";
          if (joint) dimension.setBlockType({ x: spot.x + dx, y: spot.y, z: spot.z + dz }, "minecraft:stone");
        }
        dimension.setBlockPermutation(spot, permutation);
        return [spot, permutation];
      } catch (error) {
        gone.push(`${id} (${String(error).slice(0, 60)})`);
        return undefined;
      }
    });
    for (const [i, [, , heights]] of batch.entries()) {
      if (!put[i]) continue;
      const [spot] = put[i];
      for (let k = 0; k < 9; k++) {
        if (heights.length === 2 && k !== 4 && k !== 0) continue;
        lots.push([i, k, dimension.spawnEntity(LOT, { x: spot.x + POINTS[k % 3] / 16, y: spot.y + 1.8, z: spot.z + POINTS[Math.floor(k / 3)] / 16 })]);
      }
      if (i % 12 === 11) await wait(1);
    }
    await wait(34);
    const got = batch.map(() => []);
    for (const [i, k, lot] of lots) {
      if (!lot.isValid) continue;
      got[i][k] = Math.max(0, Math.round((lot.location.y - at.y) * 160) / 10);          // (tiefer als sein Fuß: Hier hat der Block keinen Körper)
      lot.remove();
    }
    for (const [i, [id, states, heights]] of batch.entries()) {
      if (!put[i]) continue;
      const [spot, permutation] = put[i], now = dimension.getBlock(spot);
      seen++;
      if (now.typeId !== id) {
        gone.push(`${id}→${now.typeId}`);
        continue;
      }
      let real = heights, shown = states;
      if (now.permutation !== permutation && !now.permutation.matches(id, states)) {
        shown = now.permutation.getAllStates();
        real = known.get(named(now.permutation));
        if (!real) {
          changed.push(`${id.replace("minecraft:", "")} ${plain(states)} → ${plain(shown)}`);
          continue;
        }
      }
      if (/connection_/.test(JSON.stringify(shown)) && /true|short|tall/.test(JSON.stringify(shown))) joined++;
      const want = real.length === 2 ? Object.assign([], { 0: real[0], 4: real[1] }) : real, off = [];
      for (let k = 0; k < 9; k++) if (want[k] !== undefined && got[i][k] !== undefined && Math.abs(got[i][k] - want[k]) > 0.35) off.push(`${k}:${want[k]}→${got[i][k]}`);
      if (off.length) wrong.push([`${id.replace("minecraft:", "")} ${plain(shown)}`, off.join(" ")]);
    }
  }
  say(`Formen: ${seen} Zustände gemessen (${joined} mit Anschluss an Nachbarn), ${wrong.length} anders als angenommen, ${gone.length} blieben nicht stehen, ${changed.length} nahmen einen Zustand an, der in keinem Bauwerk vorkommt`);
  for (const [name, off] of wrong) say(`FORM ${name} | ${off}`);
  for (let i = 0; i < gone.length; i += 8) say(`FORT ${gone.slice(i, i + 8).join(", ").replaceAll("minecraft:", "")}`);
  for (const line of changed.slice(0, 40)) say(`ANDERS ${line}`);
  ok(seen > FORMEN.length * 0.8, `nur ${seen} von ${FORMEN.length} Zuständen gemessen`);
  // (diese geben unter dem Lot nach, das ist ihr Zweck: Treibsand trägt nicht, die brüchige Fliese bricht, der Bovist stäubt)
  const own = wrong.filter(([name]) => name.startsWith(K) && !/:(?:quicksand|mire|brittle_\w+|puffball) /.test(name));
  ok(own.length === 0, `${own.length} eigene Blöcke haben eine andere Kollision, als in ihrer Datei steht: ${own.slice(0, 6).map(([name]) => name).join("; ")}`);
}, { seconds: 240 });

probe("Begehbar: Ranken", async ({ ok, dimension, at, player, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } });
  for (const id of ["glow_vines_plant", "star_vines_plant", "glimmer_vines_plant", "minecraft:ladder"]) {
    const ladder = id.includes(":"), x = at.x + 4, z = at.z;
    dimension.runCommand(`fill ${x - 1} ${at.y} ${z - 1} ${x + 1} ${at.y + 9} ${z + 1} air`);
    for (let y = 0; y < 9; y++) {
      dimension.setBlockType({ x, y: at.y + y, z: z - 1 }, "minecraft:stone");
      if (!ladder) dimension.setBlockType({ x, y: at.y + 9, z }, "minecraft:stone");
    }
    for (let y = 8; y >= 0; y--) dimension.setBlockPermutation({ x, y: at.y + y, z }, BlockPermutation.resolve(ladder ? id : K + id, ladder ? { facing_direction: 3 } : {}));
    await wait(5);
    me.teleport({ x: x + 0.5, y: at.y, z: z + 0.5 });
    await wait(5);
    const from = me.location.y;
    let keys = "";
    send(me, "jump");
    for (let i = 0; i < 40; i++) {
      if (ladder) send(me, "move", 0, -1, 1);          // gegen die Wand dahinter
      else if (i > 2) jumping.add(me.id);              // (er hält die Sprungtaste)
      await wait(1);
      if (i === 1) keys = `isJumping ${me.isJumping}, Taste ${me.inputInfo.getButtonState("Jump")}`;
    }
    const high = me.location.y - from;
    jumping.delete(me.id);
    send(me, "stop");
    const top = me.location.y;
    await wait(10);
    const slid = top - me.location.y;
    send(me, "sneak", true);
    await wait(3);
    const held = me.location.y;
    let sunk = 0;
    for (let i = 0; i < 60; i++) {
      await wait(1);
      if (Math.abs(held - me.location.y) > Math.abs(sunk)) sunk = held - me.location.y;
    }
    send(me, "sneak", false);
    await wait(40);
    const health = me.getComponent("minecraft:health").currentValue;
    say(`Ranke ${id}: in 40 Ticks ${high.toFixed(2)} hinauf, dann in 10 Ticks ${slid.toFixed(2)} hinab, geduckt in 60 Ticks höchstens um ${sunk.toFixed(2)} verrutscht, am Ende ${(me.location.y - from).toFixed(2)}, Leben ${health} (${keys})`);
    ok(high > 2.5, `${id}: nur ${high.toFixed(2)} Blöcke hinaufgeklettert`);
    if (!ladder) ok(Math.abs(sunk) < 0.2 && health >= 20, `${id}: geduckt um ${sunk.toFixed(2)} verrutscht, Leben ${health}`);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await wait(5);
  }
}, { seconds: 90 });

const OPEN = [["open_bit", true], ["kaw:open", true]];
/** Öffnet, was auf seinem Weg liegt: Türen, Tore, Klappen (das täte er mit einem Klick) */
function unlock(dimension, { x, y, z }) {
  for (let dy = 0; dy < 2; dy++) {
    const block = dimension.getBlock({ x: Math.floor(x), y: Math.floor(y + 0.05) + dy, z: Math.floor(z) });
    if (!block || !/door|gate|shutters|carpet|_rug/.test(block.typeId)) continue;
    if (/carpet|_rug/.test(block.typeId)) {
      if (/trapdoor/.test(block.below()?.typeId ?? "")) block.setType("minecraft:air");
      continue;
    }
    for (const [name, value] of OPEN) if (block.permutation.getState(name) === false) block.setPermutation(block.permutation.withState(name, value));
  }
}

/** Führt ihn Stelle für Stelle (halbe Blöcke) über den Weg; gibt zurück, wie weit er kam. */
async function follow(me, dimension, base, path, wait) {
  let ticks = 0, i = 1, stuck = 0, best = Infinity;
  while (i < path.length && ticks < 1200 && me.isValid) {
    const [a, b, h] = path[i], goal = { x: base.x + a / 2, y: base.y + h / 100, z: base.z + b / 2 }, p = me.location, dx = goal.x - p.x, dz = goal.z - p.z, far = Math.hypot(dx, dz), up = goal.y - p.y;
    unlock(dimension, goal);
    if (far < 0.32 && Math.abs(up) < 0.65) {
      i++;
      stuck = 0;
      best = Infinity;
      continue;
    }
    const block = [dimension.getBlock(p), dimension.getBlock({ x: p.x, y: p.y - 0.4, z: p.z })].find(b => /ladder$|vines/.test(b?.typeId ?? "")), rung = Boolean(block);
    if (rung && far < 0.75 && Math.abs(up) >= 0.3) {
      // an der Leiter: hinauf drückt er gegen die Wand und hält sich in der Mitte (sonst stößt sein Kopf an den Rand des Lochs in der Decke), hinab lässt er los (steht er
      // noch auf der Kante des Schachts, tritt er ganz in dessen Mitte)
      const side = [undefined, undefined, [0, 1], [0, -1], [1, 0], [-1, 0]][block.permutation.getState("facing_direction") ?? -1] ?? [0, 0];
      if (up > 0) send(me, "move", side[0] || 4 * dx, side[1] || 4 * dz, 1), send(me, "jump");
      else if (me.isOnGround && far > 0.02) send(me, "move", dx / far, dz / far, 0.3);
      else send(me, "stop");
    } else {
      send(me, "move", far ? dx / far : 0, far ? dz / far : 0, far > 1 ? 1 : 0.7);
      if (up > 0.6 && far < 1.1 || rung && up > 0.05) send(me, "jump");
    }
    await wait(1);
    ticks++;
    const rest = far + Math.abs(up);
    if (rest < best - 0.05) best = rest, stuck = 0;
    else if (++stuck > 60) break;
  }
  send(me, "stop");
  return { done: i >= path.length, step: i, ticks, at: { ...me.location } };
}

const Y = 120;
for (const [n, { name, kind, variant, box, start, fill, path, what }] of WEGE.entries()) {
  probe(`Begehbar: ${what}`, async ({ ok, dimension, player, wait }) => {
    const base = { x: 640 + n * 176, y: Y - Math.min(0, box[1]), z: 640 }, [x0, y0, z0, x1, y1, z1] = box;
    await withLoaded(dimension, { x0: base.x + x0 - 8, z0: base.z + z0 - 8, x1: base.x + x1 + 8, z1: base.z + z1 + 8 }, async () => {
      await empty(dimension, { x: base.x + x0 - 4, y: base.y + y0 - 1, z: base.z + z0 - 4 }, { x: base.x + x1 + 4, y: Math.min(318, base.y + y1 + 4), z: base.z + z1 + 4 });
      for (const [x, y, z] of fill) dimension.setBlockType({ x: base.x + x, y: base.y + y, z: base.z + z }, "minecraft:stone");
      await raise(kind, { dimension, ...base, variant, level: false });
      await wait(20);
      for (const e of dimension.getEntities({ location: base, maxDistance: 120 })) if (e.typeId !== "minecraft:player") e.remove();
      const first = { x: base.x + start[0] / 2, y: base.y + start[2] / 100 + 0.05, z: base.z + start[1] / 2 };
      const { me } = await player({ at: first });
      me.teleport(first);
      await wait(8);
      const from = me.location.y, result = await follow(me, dimension, base, path, wait), goal = path.at(-1);
      const l = result.at, local = [l.x - base.x, l.y - base.y, l.z - base.z].map(v => v.toFixed(1)).join(", ");
      say(`WEG ${name}: ${result.done ? "angekommen" : `steckt bei Schritt ${result.step} von ${path.length}`} nach ${result.ticks} Ticks, Höhe ${from.toFixed(1)} → ${l.y.toFixed(1)} (Ziel ${(base.y + goal[2] / 100).toFixed(1)}), zuletzt bei ${local}`);
      if (!result.done) {
        const [a, b, h] = path[Math.min(result.step, path.length - 1)], want = { x: base.x + a / 2, y: base.y + h / 100, z: base.z + b / 2 };
        const near = [];
        for (let dy = -1; dy <= 2; dy++) for (const [q, tag] of [[l, "hier"], [want, "dort"]]) near.push(`${tag}${dy}:${dimension.getBlock({ x: q.x, y: q.y + dy, z: q.z })?.typeId.replace("minecraft:", "")}`);
        say(`WEG ${name}: wollte nach ${a / 2}, ${h / 100}, ${b / 2} – ${near.join(" ")}`);
      }
      ok(result.done, `${name}: ${what} – kam nur bis Schritt ${result.step} von ${path.length}`);
      await empty(dimension, { x: base.x + x0 - 4, y: base.y + y0 - 1, z: base.z + z0 - 4 }, { x: base.x + x1 + 4, y: Math.min(318, base.y + y1 + 4), z: base.z + z1 + 4 });
    }, "probe");
  }, { seconds: 150 });
}

/**
 * Ein ganzes Dorf auf Stelzen, wie der Bauhof es setzt: Steg und Haustür liegen gleich hoch, wer dort wohnt, kommt vom Steg an seine Arbeit, ans Bett und wieder heraus,
 * und ein Spieler geht vom Land auf den Steg und im Wirtshaus bis unters Dach.
 */
const STILTS = [
  { where: "auf der Wiese", variant: 0, base: { x: 640, y: Y, z: 1100 }, land: () => Y - 1 },
  { where: "am Ufer", variant: 3, base: { x: 640, y: 63, z: 1500 }, land: x => Math.round(61 + 3 * Math.sin(x / 19)) }      // von vier Blöcken Wasser bis zwei über seinem Spiegel
];
for (const { where, variant, base, land } of STILTS) {
  probe(`Begehbar: Pfahldorf ${where}`, async ({ ok, dimension, player, wait }) => {
    const kind = "village_stilt", spec = SITES[kind].variants[variant], wide = 88, west = base.x - wide, east = base.x + wide, north = base.z - wide, south = base.z + wide;
    await withLoaded(dimension, { x0: west, z0: north, x1: east, z1: south }, async () => {
      await empty(dimension, { x: west, y: base.y - 8, z: north }, { x: east, y: base.y + 60, z: south });
      for (let x = west, to; x <= east; x = to + 1) {
        const h = land(x - base.x);
        for (to = x; to < east && land(to + 1 - base.x) === h;) to++;
        await empty(dimension, { x, y: base.y - 8, z: north }, { x: to, y: h - 1, z: south }, "minecraft:dirt");
        await empty(dimension, { x, y: h, z: north }, { x: to, y: h, z: south }, "minecraft:grass_block");
        if (h < 62) await empty(dimension, { x, y: h + 1, z: north }, { x: to, y: 62, z: south }, "minecraft:water");
      }
      await wait(5);
      const { lifts } = await raise(kind, { dimension, ...base, variant });
      await wait(20);
      const rows = [], folk = [];
      for (const [i, part] of spec.parts.entries()) {
        if (part.floor === undefined || !part.front || /^(field|fishing_hut)$/.test(part.kind)) continue;
        const [x, z] = part.front, mx = (part.box[0] + part.box[3]) / 2, mz = (part.box[2] + part.box[5]) / 2, lift = lifts?.[i] ?? 0;
        const dx = Math.abs(mx - x) > Math.abs(mz - z) ? Math.sign(mx - x) : 0, dz = dx ? 0 : Math.sign(mz - z), feet = base.y + lift + part.floor + 1;
        // vom Steg zwei Schritte vor der Tür bis hinein: Wie hoch steht man dort?
        const tread = [-2, -1, 0, 1, 2, 3].map(k => standNear(dimension, { x: base.x + x + dx * k, y: feet, z: base.z + z + dz * k }, { to: 0, up: 3, down: 4 }));
        rows.push(`${part.kind} ${tread.map(t => (t ? +(t.y - feet).toFixed(2) : "-")).join(" ")}`);
        ok(tread[2] && Math.abs(tread[2].y - feet) < 0.6, `${part.kind}: vor der Tür steht man ${tread[2] ? (tread[2].y - feet).toFixed(1) : "gar nicht"} Blöcke neben der Schwelle`);
        const own = part.people?.find(p => p[5]?.work && p[5]?.bed), spot = ([a, b, c]) => ({ x: base.x + a + 0.5, y: base.y + lift + b, z: base.z + c + 0.5 }), out = tread[0] ?? tread[1] ?? tread[2];
        if (own && out) folk.push({ name: part.kind, out, goals: [["zur Arbeit", spot(own[5].work)], ["ans Bett", spot(own[5].bed)], ["hinaus", out]], done: [] });
      }
      say(`Pfahldorf ${where}, Höhe gegen die Schwelle, vom Steg bis ins Haus: ${rows.join(" | ")}`);
      ok(rows.length > 3 && folk.length > 3, `nur ${rows.length} Häuser und ${folk.length} Bewohner gefunden`);
      for (const one of folk) one.entity = dimension.spawnEntity("kingdomsatwar:citizen", one.out), lead(one.entity);
      await wait(10);
      for (let t = 0; t < 1800 && folk.some(one => one.done.length < 3); t += 4) {
        for (const one of folk) {
          const goal = one.goals[one.done.length];
          if (!goal || !one.entity.isValid) continue;
          one.since ??= t;
          const state = walkTo(one.entity, goal[1], { speed: WALK, reach: 1.7, jump: false, strict: true });
          if (state === "going" && t - one.since < 600) continue;
          const p = one.entity.location;
          one.done.push(state === "there" ? `${t - one.since}` : `${state} bei ${(p.x - base.x).toFixed(1)} ${(p.y - base.y).toFixed(1)} ${(p.z - base.z).toFixed(1)}`);
          ok(state === "there", `${one.name}: ${goal[0]} geht es nicht (${one.done.at(-1)}, Ziel ${(goal[1].x - base.x).toFixed(1)} ${(goal[1].y - base.y).toFixed(1)} ${(goal[1].z - base.z).toFixed(1)})`);
          stopWalk(one.entity);
          one.since = undefined;
          if (state !== "there") one.entity.teleport(goal[1]);         // (der nächste Weg wird trotzdem geprüft)
        }
        await wait(4);
      }
      say(`Pfahldorf ${where}, Ticks zur Arbeit, ans Bett, hinaus: ${folk.map(one => `${one.name} ${one.done.join(", ")}`).join(" | ")}`);
      for (const one of folk) if (one.entity.isValid) one.entity.remove();
      // Die Treppen vom Land auf die Stege: wo ein Steg ins Freie läuft, eine Reihe Stufen, die zum Dorf hin ansteigen
      const flights = [];
      for (const { floor, box: [x0, , z0, x1, , z1] } of spec.parts) {
        if (floor !== undefined) continue;
        for (const [side, [dx, dz]] of [[1, 0], [-1, 0], [0, 1], [0, -1]].entries()) {                       // (dx, dz): hinein, so zählt auch weirdo_direction
          const row = [];
          for (let k = 0; k <= (dx ? z1 - z0 : x1 - x0); k++) {
            const x = base.x + (dx > 0 ? x0 : dx < 0 ? x1 : x0 + k), z = base.z + (dz > 0 ? z0 : dz < 0 ? z1 : z0 + k);
            for (let y = base.y + 5; y > base.y - 6; y--) {
              const block = dimension.getBlock({ x, y, z });
              if (!/_stairs$/.test(block?.typeId ?? "") || block.permutation.getState("upside_down_bit") || block.permutation.getState("weirdo_direction") !== side) continue;
              row.push({ x, y, z, dx, dz });
              break;
            }
          }
          if (row.length) flights.push({ ...row[row.length >> 1], wide: row.length });
        }
      }
      ok(flights.length > 1, `nur ${flights.length} Treppen vom Land auf die Stege`);
      const { me: guest } = await player({ at: { x: base.x + 0.5, y: base.y + 3, z: base.z + 0.5 } }), climbs = [];
      for (const { x, y, z, dx, dz, wide: broad } of flights) {
        guest.teleport({ x: x - dx * 4 + 0.5, y: y + 1.5, z: z - dz * 4 + 0.5 });
        await wait(25);
        const wet = guest.isInWater;
        if (wet && guest.location.y < y - 1.5) {
          // (in tiefem Wasser kann ein simulierter Spieler nicht auftauchen: Er beginnt auf der untersten Stufe, bis zu der ein Schwimmer von selbst kommt)
          let k = 0;
          while (/_stairs$/.test(dimension.getBlock({ x: x - dx * (k + 1), y: y - k - 1, z: z - dz * (k + 1) })?.typeId ?? "")) k++;
          guest.teleport({ x: x - dx * k + 0.5, y: y - k + 1, z: z - dz * k + 0.5 });
          await wait(10);
        }
        const low = guest.location.y;
        let t = 0;
        for (; t < 160 && !((guest.location.x - x - 0.5) * dx + (guest.location.z - z - 0.5) * dz > 2 && guest.isOnGround); t++) {
          send(guest, "move", dx, dz, 1);
          if (guest.isInWater) send(guest, "jump");                    // (an Land ohne einen einzigen Sprung)
          await wait(1);
        }
        send(guest, "stop");
        climbs.push(`${x - base.x} ${z - base.z} (${broad} breit): ${wet ? "aus dem Wasser" : "vom Land"} ${(low - y).toFixed(1)} → ${(guest.location.y - y).toFixed(1)} in ${t} Ticks`);
        ok(t < 160, `Treppe bei ${x - base.x} ${z - base.z}: Der Spieler kommt nicht hinauf (${climbs.at(-1)})`);
        // und jemand aus dem Dorf: hinunter aufs Land und wieder herauf
        const deck = standNear(dimension, { x: x + dx * 4, y: y + 1, z: z + dz * 4 }, { to: 1 }), land = wet ? undefined : standNear(dimension, { x: x - dx * 4, y, z: z - dz * 4 }, { to: 1, down: 6 });
        if (!deck || !land) continue;
        const walker = dimension.spawnEntity("kingdomsatwar:citizen", deck);
        lead(walker);
        await wait(5);
        for (const [what, goal] of [["hinunter", land], ["herauf", deck]]) {
          let state = "going", ticks = 0;
          for (; state === "going" && ticks < 300; ticks += 2) {
            state = walkTo(walker, goal, { speed: WALK, reach: 0.8, jump: false, strict: true });
            await wait(2);
          }
          climbs.push(`${what} ${ticks}`);
          ok(state === "there" && Math.abs(walker.location.y - goal.y) < 0.6, `Treppe bei ${x - base.x} ${z - base.z}: Der Bewohner kommt nicht ${what} (${state}, Höhe ${(walker.location.y - goal.y).toFixed(1)})`);
          stopWalk(walker);
        }
        walker.remove();
      }
      say(`Pfahldorf ${where}, Treppen: ${climbs.join(" | ")}`);
      if (DORF?.variant === variant) {
        const { path } = DORF, [a, b, h] = path[0], first = { x: base.x + a / 2, y: base.y + h / 100 + 0.05, z: base.z + b / 2 }, { me } = await player({ at: first });
        me.teleport(first);
        await wait(8);
        const { done, step, ticks, at } = await follow(me, dimension, base, path, wait);
        say(`Pfahldorf ${where}, Spieler vom Land bis unters Dach: ${done ? "angekommen" : `steckt bei Schritt ${step} von ${path.length}`} nach ${ticks} Ticks, Höhe ${(at.y - base.y).toFixed(1)} (Ziel ${(path.at(-1)[2] / 100).toFixed(1)})`);
        ok(done, `Spieler: kam nur bis Schritt ${step} von ${path.length}`);
      }
    }, "probe");
  }, { seconds: 240 });
}
