// Szenen für die Messung der Leistung: Der Server schreibt das Profil der Skripte mit (tools/bds.sh, profil.py), und die Ticks je Sekunde werden gezählt.
// Jede Szene liegt in einer eigenen Datei tests/leistung_<name>.js. Auf einem Handy läuft all das auf einem Kern, der drei- bis fünfmal langsamer ist als
// der des Servers in der Cloud.
//
//   probe("Leistung Schlacht", async ({ ok, player, dimension, at, wait }) => {
//     const { me } = await player();
//     spawn(dimension, "minecraft:zombie", at, 20, 14);
//     ok(await scene("Schlacht (20 gegen 20)", 20, wait) > 19, "unter 19 Ticks je Sekunde");
//     clear(dimension);
//   }, { seconds: 90 });
import { EntityTypes, system, world } from "@minecraft/server";

/** Stellt `count` Wesen in Kreisen um `at` auf. */
export function spawn(dimension, id, at, count, spread = 10) {
  const out = [];
  for (let i = 0; i < count && EntityTypes.get(id); i++) {
    const a = (i / count) * Math.PI * 2, r = 3 + (i % 3) * (spread / 3);
    try {
      out.push(dimension.spawnEntity(id, { x: at.x + Math.cos(a) * r, y: at.y, z: at.z + Math.sin(a) * r }));
    } catch (error) {
      console.warn(`[KAW] ${id}: ${error}`);
    }
  }
  return out;
}

export const clear = dimension => dimension.getEntities({ excludeTypes: ["minecraft:player"] }).forEach(e => e.remove());

/** Misst `seconds` Sekunden lang und gibt die Ticks je Sekunde zurück. */
export async function scene(name, seconds, wait) {
  await wait(40);
  console.warn(`[KAW] PROFIL AN ${name}`);
  await wait(40);
  const from = Date.now(), tick = system.currentTick;
  await wait(seconds * 20);
  const rate = ((system.currentTick - tick) / (Date.now() - from)) * 1000;
  console.warn("[KAW] PROFIL AUS");
  await wait(60);
  const count = {};
  for (const { typeId } of world.getDimension("overworld").getEntities()) count[typeId] = (count[typeId] ?? 0) + 1;
  const most = Object.entries(count).sort((a, b) => b[1] - a[1]);
  console.warn(`[KAW] LEISTUNG ${name}: ${rate.toFixed(1)} Ticks je Sekunde, ${most.reduce((n, [, c]) => n + c, 0)} Wesen: ${most.slice(0, 12).map(([id, c]) => `${c} ${id.replace(/^.*:/, "")}`).join(", ")}`);
  return rate;
}
