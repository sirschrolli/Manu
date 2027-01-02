// Wer bewegt sich? Jedes Wesen, das in einem Tick seinen Ort oder seine Blickrichtung ändert, ist für jeden Spieler in der Nähe ein Paket – und jedes, das
// hinter ihm, unter der Erde oder weit weg herumläuft, eines, das niemand sieht.
//
//   const motion = stirring(() => spieler, 80);   …   motion.report(sekunden)  ->  Zeilen „12.4/s gehen, 3.1/s nur drehen  kingdomsatwar:citizen (16)“
import { system } from "@minecraft/server";

export function stirring(player, far = 80) {
  const last = new Map(), kinds = new Map();
  let ticks = 0;
  const run = system.runInterval(() => {
    const me = player();
    if (!me?.isValid) return;
    ticks++;
    const here = me.location, look = me.getViewDirection();
    for (const e of me.dimension.getEntities({ location: here, maxDistance: far, excludeTypes: ["minecraft:player"] })) {
      const p = e.location, r = e.getRotation(), before = last.get(e.id);
      last.set(e.id, { p, r });
      let kind = kinds.get(e.typeId);
      if (!kind) kinds.set(e.typeId, (kind = { ids: new Set(), moves: 0, turns: 0, falls: 0, hidden: 0 }));
      kind.ids.add(e.id);
      if (!before) continue;
      const moved = Math.abs(p.x - before.p.x) + Math.abs(p.z - before.p.z) > 0.002, fell = Math.abs(p.y - before.p.y) > 0.002, turned = Math.abs(r.y - before.r.y) > 0.5 || Math.abs(r.x - before.r.x) > 0.5;
      if (moved) kind.moves++;
      else if (fell) kind.falls++;
      else if (turned) kind.turns++;
      // hinter dem Rücken oder deutlich unter den Füßen
      if ((moved || fell || turned) && ((p.x - here.x) * look.x + (p.z - here.z) * look.z < -4 || p.y < here.y - 8)) kind.hidden++;
    }
  }, 1);
  return {
    stop: () => system.clearRun(run),
    report: () => [...kinds].sort((a, b) => b[1].moves + b[1].turns + b[1].falls - a[1].moves - a[1].turns - a[1].falls).slice(0, 14).map(([id, k]) => {
      const per = n => ((n * 20) / Math.max(1, ticks)).toFixed(1);
      return `${id.replace("kingdomsatwar:", "")} (${k.ids.size}): ${per(k.moves)}/s gehen, ${per(k.falls)}/s nur auf und ab, ${per(k.turns)}/s nur drehen, davon ${per(k.hidden)}/s ungesehen`;
    }),
  };
}
