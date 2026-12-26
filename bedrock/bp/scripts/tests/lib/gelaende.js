// Ein Stück Welt ins Protokoll schreiben, Block für Block – tools/gelaende.py malt daraus Karten und Schnitte, die man ansehen kann (vorher – nachher).
//
//   await work(record(dimension, "Dorf vorher", { x0, y0, z0, x1, y1, z1 }), "Aufnahme");
import { BlockVolume } from "@minecraft/server";

/** Je Blockart ein Zeichen (ohne Ziffern, Leerzeichen und das, was im Protokoll stört) */
const SIGNS = [..."abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-./:;<=>?@^_`{|}~äöüÄÖÜßéèêáàâóòôúùûñçøåæœÉÈÊÁÀÂÓÒÔÚÙÛÑÇØÅÆŒ", ...Array.from({ length: 400 }, (_, i) => String.fromCharCode(0x100 + i))];
const short = id => id.replace("minecraft:", "").replace("kingdomsatwar:", "kaw:");

/** Die unterste und die oberste Schicht, in der etwas anderes liegt als Luft (für einen Kasten, der nicht höher ist als nötig) */
export function ceiling(dimension, { x0, z0, x1, z1 }, step = 4) {
  let high = -64;
  for (let x = x0; x <= x1; x += step) for (let z = z0; z <= z1; z += step) high = Math.max(high, dimension.getTopmostBlock({ x, z })?.y ?? -64);
  return high;
}

export function* record(dimension, name, { x0, y0, z0, x1, y1, z1 }) {
  const signs = new Map(), signOf = id => {
    let sign = signs.get(id);
    if (!sign) signs.set(id, (sign = SIGNS[signs.size] ?? "…"));
    return sign;
  };
  signOf("minecraft:air");
  const rows = [];
  let work = 0;
  for (let z = z0; z <= z1; z++) {
    const row = [];
    for (let x = x0; x <= x1; x++) {
      let text = "", last = "", many = 0;
      for (let y = y1; y >= y0; y--) {
        const block = dimension.getBlock({ x, y, z }), sign = block ? signOf(block.typeId) : "…";
        if (sign === last) many++;
        else {
          text += last + (many > 1 ? many : "");
          [last, many] = [sign, 1];
        }
        if (++work % 300 === 0) yield;
      }
      row.push(text + last + (many > 1 ? many : ""));
    }
    rows.push(row.join(" "));
  }
  console.warn(`[KAW] GELAENDE AN ${JSON.stringify({ name, x0, y0, z0, x1, y1, z1, signs: Object.fromEntries([...signs].map(([id, sign]) => [sign, short(id)])) })}`);
  for (const [i, row] of rows.entries()) {
    console.warn(`[KAW] GELAENDE ${z0 + i} ${row}`);
    if (i % 8 === 7) yield;
  }
  console.warn("[KAW] GELAENDE AUS");
}

/** Wie oft kommen diese Blöcke in dem Kasten vor? { Kennung: Anzahl }; `keep(ort)`: nur diese */
export function count(dimension, { x0, y0, z0, x1, y1, z1 }, types, keep = () => true) {
  const out = {};
  for (let y = y0; y <= y1; y += 32) for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) {
    const box = new BlockVolume({ x, y, z }, { x: Math.min(x + 15, x1), y: Math.min(y + 31, y1), z: Math.min(z + 15, z1) });
    for (const at of dimension.getBlocks(box, { includeTypes: types }, true).getBlockLocationIterator()) {
      if (!keep(at)) continue;
      const id = short(dimension.getBlock(at).typeId);
      out[id] = (out[id] ?? 0) + 1;
    }
  }
  return out;
}
