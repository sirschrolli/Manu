// Misst, was das Bauen den Geräten der Spieler zumutet: Jeder Aufruf, der Blöcke ändert, ist ein eigenes Paket, und jeder Tick, in dem sich in einem
// 16er-Würfel etwas ändert, lässt das Gerät diesen Würfel neu zeichnen. Beides wird je Sekunde gezählt – nur im Umkreis von `far` Blöcken um einen Spieler.
//
//   const load = measure(() => spieler, 160);   …   load.report()  ->  { seconds, calls: [höchste je Sekunde …], cubes: […], late: ["12.3s:210", …] }
import * as server from "@minecraft/server";

const { system } = server, cube = v => Math.floor(v / 16);

export function measure(players, far = 160) {
  const seconds = [], late = [];
  let calls = 0, cubes = 0, tick = new Set(), last = Date.now(), first = last, begun = system.currentTick, around = [];
  const near = (dimension, x, z) => around.some(p => p.d === dimension && Math.max(Math.abs(p.x - x), Math.abs(p.z - z)) <= far);
  const touch = (dimension, a, b = a) => {
    const id = dimension?.id;
    let counted = false;
    for (let x = cube(Math.min(a.x, b.x)); x <= cube(Math.max(a.x, b.x)); x++) {
      for (let z = cube(Math.min(a.z, b.z)); z <= cube(Math.max(a.z, b.z)); z++) {
        if (!near(id, x * 16 + 8, z * 16 + 8)) continue;
        counted = true;
        for (let y = cube(Math.min(a.y, b.y)); y <= cube(Math.max(a.y, b.y)); y++) tick.add(`${id}|${x},${y},${z}`);
      }
    }
    if (counted) calls++;
  };
  const undo = [];
  const wrap = (type, key, where) => {
    const found = Object.getOwnPropertyDescriptor(type.prototype, key), { value } = found;
    Object.defineProperty(type.prototype, key, { ...found, value(...args) {
      try {
        where(this, args);
      } catch {
        // unwichtig
      }
      return value.apply(this, args);
    } });
    undo.push(() => Object.defineProperty(type.prototype, key, found));
  };
  wrap(server.Dimension, "setBlockType", (self, [at]) => touch(self, at));
  wrap(server.Dimension, "setBlockPermutation", (self, [at]) => touch(self, at));
  wrap(server.Dimension, "fillBlocks", (self, [volume]) => (volume.from ? touch(self, volume.from, volume.to) : touch(self, volume.getMin(), volume.getMax())));
  wrap(server.Block, "setType", self => touch(self.dimension, self.location));
  wrap(server.Block, "setPermutation", self => touch(self.dimension, self.location));
  wrap(server.StructureManager, "place", (self, [what, dimension, at]) => {
    const { size } = typeof what === "string" ? self.get(what) ?? { size: { x: 1, y: 1, z: 1 } } : what;
    touch(dimension, at, { x: at.x + size.x - 1, y: at.y + size.y - 1, z: at.z + size.z - 1 });
  });
  const run = system.runInterval(() => {
    const now = Date.now(), gap = now - last;
    last = now;
    if (gap > 75) late.push(`${((now - first) / 1000).toFixed(1)}s:${gap}`);
    cubes += tick.size;
    tick = new Set();
    if ((system.currentTick - begun) % 20) return;
    around = players().filter(p => p.isValid).map(p => ({ d: p.dimension.id, x: p.location.x, z: p.location.z }));
    seconds.push([calls, cubes]);
    calls = cubes = 0;
  }, 1);
  const top = (list, n = 12) => [...list].sort((a, b) => b - a).slice(0, n);
  return {
    stop() {
      system.clearRun(run);
      for (const back of undo) back();
    },
    report: () => ({ seconds: seconds.length, calls: top(seconds.map(s => s[0])), cubes: top(seconds.map(s => s[1])), sum: seconds.reduce(([a, b], [c, d]) => [a + c, b + d], [0, 0]), busy: seconds.filter(s => s[1] > 20).length, late }),
  };
}
