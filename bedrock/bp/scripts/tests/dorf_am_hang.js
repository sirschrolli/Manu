// Ein Dorf am Hang (world/build.js: village, street): Der Platz ist eben wie in Java, und was auf den Wegen gebaut ist – Torbogen, Laterne mit Arm –, bleibt in einem Stück,
// statt Säule für Säule am Hang zu zerscheren. Quer durchs Land läuft ein schmaler Graben: Die Wege überbrücken ihn.
import { BlockVolume, world } from "@minecraft/server";
import { raise } from "../world/build.js";
import { SITES } from "../world/generated/sites.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";

const R = 78, X = 34000, short = id => id.replace(/^.*:/, "");
/** Alle Blöcke eines Wegs: { a, dy, c, id } – `dy` ab seinem Belag (0 = der erste Block darüber), `y`: Lage im Muster */
function* cells(spec, part, n) {
  const [dx, dz, ox, oz, ...rise] = part.slope ?? [];
  for (const [i, [a, b, c]] of part.tiles.entries()) {
    const tile = world.structureManager.get(`kaw:${spec.name}/${part.n ?? n}_${i}`), { x: sx, y: sy, z: sz } = tile.size;
    for (let x = 0; x < sx; x++) for (let z = 0; z < sz; z++) {
      const base = rise.length ? rise[Math.max(0, Math.min(rise.length - 1, (a + x - ox) * dx + (c + z - oz) * dz))] + 1 : 0;
      for (let y = 0; y < sy; y++) {
        const block = tile.getBlockPermutation({ x, y, z });
        if (block && !/:(?:air|chain|iron_chain)$/.test(block.type.id)) yield { a: a + x, y: b + y, dy: b + y - base, c: c + z, id: block.type.id };
      }
    }
  }
}
for (const [n, [kind, variant]] of [["village_nordic", 12], ["village_timber", 2], ["village_clay", 1]].entries()) {
  probe(`Dorf am Hang: ${kind}/${variant}`, async ({ ok, equal, wait }) => {
    const d = world.getDimension("kingdomsatwar:the_void"), x = X + n * 400, z = X, spec = SITES[kind].variants[variant], land = px => 70 + Math.floor((px + R) / 6);
    await withLoaded(d, { x0: x - R - 8, z0: z - R - 8, x1: x + R + 8, z1: z + R + 8 }, async () => {
      const lay = (x0, y0, z0, x1, y1, z1, id) => d.fillBlocks(new BlockVolume({ x: x0, y: y0, z: z0 }, { x: x1, y: y1, z: z1 }), id);
      for (let px = -R; px <= R; px++) {
        const h = land(px);
        lay(x + px, h + 1, z - R, x + px, h + 40, z + R, "minecraft:air"), lay(x + px, 50, z - R, x + px, h - 1, z + R, "minecraft:dirt"), lay(x + px, h, z - R, x + px, h, z + R, "minecraft:grass_block");
        // (der Graben: drei Blöcke breit, zwölf tief)
        lay(x + px, h - 12, z - 18, x + px, h, z - 16, "minecraft:air");
        if (px % 20 === 0) await wait(1);
      }
      const y = land(0) + 1, { lifts } = await raise(kind, { dimension: d, x, y, z, variant });
      await wait(40);
      const square = spec.parts.findIndex(part => part.kind === "square");
      ok(typeof lifts?.[square] === "number" || lifts === undefined, `der Platz hat eine Höhe (${JSON.stringify(lifts?.[square])})`);
      let things = 0, bent = [];
      const float = [], depth = [];
      for (const [i, part] of spec.parts.entries()) {
        if (part.floor !== undefined || part.kind === "square" || part.kind === "wall") continue;
        // Was im Muster nebeneinander auf einer Höhe liegt, muss es auch in der Welt: Der Versatz jeder Säule gegen das Muster ist in einem Ding überall gleich
        const all = [...cells(spec, part, i)], list = all.filter(cell => cell.dy >= 3), shift = new Map();
        for (const { a, y: py, c, id } of list) for (let s = -24; s <= 24; s++) if (d.getBlock({ x: x + a, y: y + py + s, z: z + c })?.typeId === id) shift.set(`${a},${c},${py}`, [...(shift.get(`${a},${c},${py}`) ?? []), s]);
        for (const { a, y: py, c, id } of list) {
          const next = shift.get(`${a + 1},${c},${py}`) ?? shift.get(`${a},${c + 1},${py}`), own = shift.get(`${a},${c},${py}`);
          if (!next || !own) continue;
          things++;
          if (!own.some(s => next.includes(s))) bent.push(`${short(id)} ${a} ${py} ${c}: ${own}/${next}`);
        }
        // Der Belag liegt auf dem Land (auch wo der Weg im Muster steigt), über dem Graben auf einer Brücke
        for (const { a, dy, c, id } of all) {
          if (dy !== -1 || (a + c) % 5) continue;
          let top = land(a) + 7;
          while (top > 40 && d.getBlock({ x: x + a, y: top, z: z + c })?.typeId !== id) top--;
          (c >= -18 && c <= -16 ? depth : float).push(top - land(a));
        }
      }
      ok(things > 20, `zu wenig Tor gefunden (${things})`);
      equal(bent.slice(0, 5), [], `nichts ist zerschert (${bent.length} von ${things})`);
      // Am Tor steht der Name des Dorfs
      const boards = spec.parts.flatMap(part => (part.floor === undefined ? part.signs ?? [] : [])), read = boards.map(([a, dy, c]) => {
        for (let s = -14; s <= 14; s++) {
          const sign = d.getBlock({ x: x + a, y: y + dy + s, z: z + c })?.getComponent("minecraft:sign");
          if (sign) return JSON.stringify(sign.getRawText("Front") ?? sign.getText("Front") ?? "");
        }
        return "keine Tafel";
      });
      ok(boards.length > 0 && read.every((text, i) => text.includes(boards[i][3].find(Boolean))), `der Dorfname am Tor (${read.slice(0, 4)})`);
      const far = list => `${list.filter(up => Math.abs(up) > 2).length} von ${list.length}: ${list.filter(up => Math.abs(up) > 2).slice(0, 8)}`;
      ok(float.length > 40 && float.filter(up => Math.abs(up) <= 2).length >= float.length * 0.95, `der Belag liegt auf dem Land (${far(float)})`);
      ok(depth.filter(up => Math.abs(up) <= 3).length >= depth.length * 0.9, `über den Graben führt eine Brücke (${far(depth)})`);
      for (const e of d.getEntities({ location: { x: x - R, y: 40, z: z - R }, volume: { x: 2 * R, y: 80, z: 2 * R } })) if (e.typeId !== "minecraft:player") e.remove();
    }, "probe");
  }, { seconds: 120 });
}
