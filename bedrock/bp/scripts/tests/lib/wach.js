// Ein Probenspieler lädt kein Land. Hier folgt ihm ein Ladegebiet, so weit, wie auf einem Realm alles tickt (vier Chunks): Was in einem echten Spiel von selbst
// geschieht – der Weltgenerator arbeitet, Blöcke ticken –, geschieht dann auch in der Probe.
//
//   const go = awake(me);
//   await go({ x, y, z });          // dorthin, und warten, bis das Land da ist
//   go.end();
import { system, world } from "@minecraft/server";

export function awake(me, chunks = 4) {
  const manager = world.tickingAreaManager;
  let id, n = 0;
  const drop = () => id && manager.hasTickingArea(id) && manager.removeTickingArea(id);
  async function go(to) {
    me.teleport(to);
    const before = id, cx = Math.floor(to.x / 16), cz = Math.floor(to.z / 16), next = `kaw_wach_${me.id.replace(/\W/g, "")}_${n++}`;
    const area = { dimension: me.dimension, from: { x: (cx - chunks) * 16, y: 0, z: (cz - chunks) * 16 }, to: { x: (cx + chunks) * 16 + 15, y: 0, z: (cz + chunks) * 16 + 15 } };
    // (alles zusammen darf ein Paket nur 300 Chunks geladen halten: Baut der Bauhof gerade etwas Großes, wird das alte Gebiet zuerst frei, und dann heißt es warten)
    for (let left = 90; !manager.hasCapacity(area) && left; left--) {
      drop();
      await system.waitTicks(20);
    }
    // (wird ein Chunk im selben Augenblick entladen und wieder verlangt, kommt er auf 1.26.71 nie an: Dann noch einmal, ein Stück später)
    for (let attempt = 0; ; attempt++) {
      let there = false;
      manager.createTickingArea(next, area).then(() => (there = true), () => {});
      for (let i = 0; i < 400 && !there; i++) await system.waitTicks(1);
      if (there || attempt === 3) break;
      if (manager.hasTickingArea(next)) manager.removeTickingArea(next);
      await system.waitTicks(40);
    }
    if (before && manager.hasTickingArea(before)) manager.removeTickingArea(before);
    id = next;
    await system.waitTicks(4);
  }
  go.end = drop;
  return go;
}
