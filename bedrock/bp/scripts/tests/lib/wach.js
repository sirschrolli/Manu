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
    await manager.createTickingArea(next, { dimension: me.dimension, from: { x: (cx - chunks) * 16, y: 0, z: (cz - chunks) * 16 }, to: { x: (cx + chunks) * 16 + 15, y: 0, z: (cz + chunks) * 16 + 15 } });
    if (before && manager.hasTickingArea(before)) manager.removeTickingArea(before);
    id = next;
    await system.waitTicks(4);
  }
  go.end = drop;
  return go;
}
