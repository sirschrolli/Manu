// Stehen die Baupläne der Java-Mod in Bedrock wirklich so da? Setzt jeden Entwurf und sieht nach, was nach einer Weile noch steht.
import { probe } from "./lib/probe.js";
import { PLANS } from "../data/town_plans.js";
import { bounds, designs, plan, put, spot, stands } from "../town/plans.js";

// true: jeder Entwurf in allen vier Drehungen (dauert drei Minuten; am 22.12.2026 fehlerfrei bei 235.176 Blöcken)
const ALL = false;

probe("town_plans", async ({ ok, dimension, at, wait }) => {
  const wrong = new Map();
  let blocks = 0, houses = 0;
  const note = (what, where) => {
    const entry = wrong.get(what) ?? { n: 0, where };
    entry.n++;
    wrong.set(what, entry);
  };
  let turn = 0;
  for (const type of Object.keys(PLANS)) {
    for (const d of designs(type)) {
      for (const r of ALL ? [0, 1, 2, 3] : [turn++ & 3]) {
        const b = { type, d, r, at: [at.x, at.y + 1, at.z] }, p = plan(type, d);
        const under = bounds(b);
        dimension.runCommand(`fill ${under.x0} ${under.y0 - 1} ${under.z0} ${under.x1} ${under.y0 - 1} ${under.z1} stone`);
        for (const [x, z] of [...p.foot, ...p.yard]) dimension.getBlock(spot(b, [x, -1, z]))?.setPermutation(p.base);
        for (let i = 0; i < p.n; i++) {
          if (!put(dimension, spot(b, [p.x[i], p.y[i], p.z[i]]), p.piece(i), r)) note("nicht geladen", `${type}/${d}`);
        }
        await wait(ALL ? 6 : 2);
        for (let i = 0; i < p.n; i++) {
          const block = dimension.getBlock(spot(b, [p.x[i], p.y[i], p.z[i]])), piece = p.piece(i);
          blocks++;
          if (block && !stands(block, piece, r)) {
            const have = block.permutation.getAllStates(), want = piece.permutation(r).getAllStates();
            const differs = block.typeId !== piece.id ? `ist ${block.typeId}` : Object.keys(want).filter(k => have[k] !== want[k]).map(k => `${k}=${have[k]} statt ${want[k]}`).join(" ");
            note(`${piece.id} ${differs}`, `${type}/${d} r${r} ${p.x[i]} ${p.y[i]} ${p.z[i]}`);
          }
        }
        houses++;
        const box = bounds(b);
        for (let y = box.y0 - 1; y <= box.y1; y += 8) {
          dimension.runCommand(`fill ${box.x0} ${y} ${box.z0} ${box.x1} ${Math.min(y + 7, box.y1)} ${box.z1} air`);
        }
        for (const e of dimension.getEntities({ location: at, maxDistance: 60, type: "minecraft:item" })) e.remove();
        dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} stone`);
        await wait(1);
      }
    }
  }
  console.warn(`[KAW] ${houses} Bauten mit ${blocks} Blöcken, ${wrong.size} Arten von Abweichungen`);
  for (const [what, { n, where }] of [...wrong].sort((a, b) => b[1].n - a[1].n).slice(0, 40)) console.warn(`[KAW] ${n}× ${what} (${where})`);
  ok(!wrong.size, `${wrong.size} Arten von Blöcken stehen nicht wie im Plan`);
}, { seconds: ALL ? 240 : 60 });
