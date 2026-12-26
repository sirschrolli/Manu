// Das Auge eines Spielers (tools/bds.sh, STRECKE): Simulierte Spieler laden kein Land. Darum hält dieses Paket die Chunks um einen von ihnen geladen, wie es der
// Server für einen echten Spieler täte – das nächste zuerst. Jeder hat sein eigenes Paket, denn ein Paket darf nur 300 Chunks halten.
//   kawauge:sieh { n, dimension, cx, cz, r }      n: welches Auge; r: Sichtweite in Chunks (0: Augen zu)
import { system, world } from "@minecraft/server";

const ME = Number("NUMMER"), held = new Map();
let wish, busy = false;
const tell = (id, data) => system.sendScriptEvent(`kawstrecke:${id}`, JSON.stringify({ n: ME, ...data }));

function look() {
  if (!wish || busy) return;
  busy = true;
  try {
    const manager = world.tickingAreaManager, { dimension, cx, cz, r } = wish, want = [], id = (x, z) => `${dimension}/${x},${z}`;
    for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) if (x * x + z * z <= r * r + r && r) want.push([x * x + z * z, cx + x, cz + z]);
    want.sort((a, b) => a[0] - b[0]);
    const keep = new Set(want.map(([, x, z]) => id(x, z)));
    for (const key of held.keys()) {
      if (keep.has(key)) continue;
      if (manager.hasTickingArea(key)) manager.removeTickingArea(key);
      held.delete(key);
    }
    let fresh = 0;
    for (const [, x, z] of want) {
      const key = id(x, z);
      if (held.has(key) || manager.chunkCount >= manager.maxChunkCount) continue;
      const asked = Date.now();
      held.set(key, false);
      fresh++;
      manager.createTickingArea(key, { dimension: world.getDimension(dimension), from: { x: x * 16, y: 0, z: z * 16 }, to: { x: x * 16 + 15, y: 0, z: z * 16 + 15 } })
        .then(() => held.has(key) && (held.set(key, true), tell("da", { x, z, ms: Date.now() - asked })))
        .catch(() => held.delete(key));
    }
    if (fresh) tell("verlangt", { fresh });
  } catch (error) {
    console.error(`[KAW] Auge ${ME}: ${error}`);
  } finally {
    busy = false;
  }
}
system.afterEvents.scriptEventReceive.subscribe(({ message }) => {
  const data = JSON.parse(message);
  if (data.n !== ME) return;
  wish = data;
  look();
}, { namespaces: ["kawauge"] });
