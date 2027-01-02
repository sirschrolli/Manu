// Nimmt je eigener Welt ein Stück Land von oben auf (oberster Block und Höhe je Säule); tools/weltkarte.py zeichnet daraus schräge Ansichten. Zum Ansehen, keine Prüfung.
import { ask } from "../../core/bus.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { REALMS } from "../../worlds/realms.js";
import { clearing } from "../../worlds/settle.js";
import { probe } from "../lib/probe.js";

const HALF = 72, SIGNS = [..."abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,./:;<=>?@^_`{|}~äöüÄÖÜßéèêáàâóòôúùûñçøåæœÉÈÊÁÀÂÓÒÔÚÙÛÑÇØÅÆŒ"];
function* shot(dimension, name, cx, cz, sea) {
  const signs = new Map(), rows = [];
  for (let z = cz - HALF; z < cz + HALF; z++) {
    let row = "";
    for (let x = cx - HALF; x < cx + HALF; x++) {
      const top = dimension.getTopmostBlock({ x, z });
      if (!top) {
        row += "-- ";
        continue;
      }
      // (`getTopmostBlock` lässt Laub, Gras und Wasser weg: darum noch einmal von oben; im Meer der Grund, nicht der Spiegel)
      const block = dimension.getBlockBelow({ x, y: Math.min(dimension.heightRange.max - 1, top.y + 24), z }, { includePassableBlocks: true, includeLiquidBlocks: !sea, maxDistance: 80 });
      const id = (block ?? top).typeId.replace("minecraft:", "").replace("kingdomsatwar:", "kaw:");
      if (!signs.has(id)) signs.set(id, SIGNS[signs.size] ?? "…");
      row += `${signs.get(id)}${(block ?? top).y.toString(36)} `;
    }
    rows.push(row);
    yield;
  }
  console.warn(`[KAW] KARTE AN ${JSON.stringify({ name, x: cx - HALF, z: cz - HALF, signs: Object.fromEntries([...signs].map(([id, sign]) => [sign, id])) })}`);
  for (const [i, row] of rows.entries()) {
    console.warn(`[KAW] KARTE ${row}`);
    if (i % 12 === 11) yield;
  }
  console.warn("[KAW] KARTE AUS");
}

probe("Weltkarten", async ({ ok, player, wait }) => {
  const { me } = await player({ mode: "Creative" });
  for (const realm of REALMS) {
    for (const [k, at] of [{ x: 300, z: 300 }, { x: -1400, z: 900 }].entries()) {
      await ask("travel", { player: me, to: realm.id, at: { ...at, y: 90 } });
      const { x, z } = me.location;
      for (let i = 0; i < 80 && clearing(realm, x, z, 120) < 118; i++) await wait(20);
      const cx = Math.floor(x), cz = Math.floor(z);
      await withLoaded(me.dimension, { x0: cx - HALF, z0: cz - HALF, x1: cx + HALF, z1: cz + HALF }, () => work(shot(me.dimension, `${realm.name}_${k}`, cx, cz, realm.name === "urmeer"), "Karte"), "probe");
    }
  }
  ok(true, "");
}, { seconds: 900 });
