// Gesetzlose: Banditen und Piraten werfen aus ein paar Schritten ein Messer, Piraten rufen einander herbei. Wer sich ergeben hat, kämpft nicht mehr –
// alles Weitere über Gefangene steht in war/bounty/captive.js.
import { onDamage } from "../../core/damage.js";
import { all } from "../../core/kinds.js";
import { chance, dist, rand } from "../../core/vec.js";
import { BANDITS, PIRATES, captiveOf, rouse } from "../../war/bounty/captive.js";
import { beast } from "../fight.js";
import { foeOf, remember } from "../foes.js";
import { snd } from "../fx.js";
import { gravity, shoot } from "../shots.js";
import { middle } from "../strike.js";

const PIRATE = "kingdomsatwar:pirate";

const knife = {
  windup: 3, recover: 5, root: false, cooldown: [82, 80], first: () => rand(40, 120), reach: [5, 14], sight: true, ready: () => chance(0.35),
  act(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.5, 0.8), to = middle(target), dx = to.x - from.x, dz = to.z - from.z, flat = Math.hypot(dx, dz) || 1, dy = to.y - from.y + flat * 0.06;
    const len = Math.hypot(dx, dy, dz), off = () => rand(-0.035, 0.035);
    shoot(mob, "KNIFE", from, { x: (dx / len + off()) * 1.9, y: (dy / len + off() * 0.6) * 1.9, z: (dz / len + off()) * 1.9 }, 4, { gravity: gravity("KNIFE") });
    snd(mob, "mob.witch.throw", 0.8, rand(0.9, 1.1));
    return false;
  },
};

const foe = f => (captiveOf(f.mob) ? undefined : foeOf(f.mob, f.range));
beast("kingdomsatwar:bandit", { foe, arts: { knife: { ...knife } } });
beast("kingdomsatwar:bandit_archer", { foe });
onDamage("Gefangene", 4, hit => {
  if (BANDITS.includes(hit.attacker?.typeId) && captiveOf(hit.attacker)) hit.cancel = true;
});

beast(PIRATE, {
  arts: { knife: { ...knife } },
  think(f, foe) {
    if (!foe || foe.id === f.data.called) return;
    f.data.called = foe.id;
    if (foe.typeId === "minecraft:player") return rouse(f.mob, foe, PIRATES, 16);
    for (const mate of all(PIRATE)) if (mate.id !== f.id && mate.dimension.id === f.dimension.id && dist(mate.location, f.mob.location) <= 16) remember(mate, foe);
  },
});
