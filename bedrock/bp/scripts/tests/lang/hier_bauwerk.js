// Zu zweit in einem echten Bauwerk, das nur die beiden geladen halten: ein Hüter an seinem Schrein und ein Mini-Boss, den das Bauwerk selbst aufstellt. Dieselben drei Fragen wie auf
// freiem Feld (tests/lib/hier.js).
import { allBosses } from "../../boss/core/index.js";
import { flat } from "../../core/vec.js";
import { journey, standBy } from "../lib/bosse3.js";
import { askPair } from "../lib/hier.js";
import { probe } from "../lib/probe.js";

const PHASE = { awake: 1, defeated: 2, fallen: 2 };
async function inside(t, name, { kind, core, ...spec }) {
  const { ok, wait } = t, trip = await journey(t, { realm: "overworld", kind, core, guest: name });
  if (!trip) return;
  const { me, dimension, mark } = trip, other = await t.player({ name: `${name}_b`, mode: "Creative" }), pair = [me, other.me];
  const act = async (action, ...args) => t.wait(2);                       // (die Reise nennt keinen Befehlsweg für den ersten; gebraucht wird er nur beim Sterben)
  const own = () => allBosses().filter(b => b.name === name && flat(b.home ?? b.pos, mark) < 40), above = () => pair.forEach((one, i) => one.teleport({ x: mark.x + 0.5 + i, y: mark.y + 14, z: mark.z + 0.5 }));
  for (let i = 0; i < 80 && !own().length; i++) {
    if (i % 4 === 0) above();
    await wait(5);
  }
  if (!ok(own().length === 1, `${name}: ${own().length} an seinem Platz`)) return;
  const stand = standBy(dimension, own()[0].home), spots = [stand(4, 8), stand(4, 8)];
  if (!ok(spots.every(Boolean), `${name}: nirgends Platz für zwei`)) return;
  above();
  await wait(20);
  trip.home();                                               // (ab hier halten nur noch die beiden das Land)
  const step = () => pair.forEach((one, i) => one.teleport(spots[i], { dimension }));
  const state = () => (core ? PHASE[dimension.getBlock(mark)?.permutation.getState("kaw:phase")] ?? 0 : null);
  pair.forEach(one => one.setGameMode("Survival"));
  await askPair(t, name, spec, { dimension, at: { x: mark.x + 0.5, y: mark.y, z: mark.z + 0.5 }, both: pair.map(one => ({ me: one, act })), own, place: { state }, step });
}
probe("hier_raubritterburg", t => inside(t, "robber_knight", { kind: "robber_castle", core: "raven_banner" }), { seconds: 420 });
probe("hier_gruft", t => inside(t, "crypt_king", { kind: "crypt", solo: true, awake: null, after: null }), { seconds: 420 });
