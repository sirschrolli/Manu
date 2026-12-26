// Was die Bosse werfen: Jede Art hat ihre eigene Gestalt (tools/kaw/bossshots.py), und ihr Wesen kennt sie. Früher sah alles aus wie die Eislanze.
import { KINDS } from "../boss/core/index.js";
import { LOOKS } from "../data/looks.js";
import { probe } from "./lib/probe.js";

const ID = "kingdomsatwar:boss_projectile", LOOK = "kingdomsatwar:look";

probe("geschosse_gestalt", async ({ ok, equal, player, dimension, at, wait }) => {
  await player();
  const plain = Object.entries(KINDS).filter(([, kind]) => !kind.entity);
  equal(plain.map(([, kind]) => kind.look).sort((a, b) => a - b), [...plain.keys()], "jede Art hat eine eigene Nummer");
  const wrong = [];
  for (const [name, { entity = ID, look }] of Object.entries(KINDS)) {
    const number = typeof look === "number" ? look : LOOKS[entity.split(":")[1]]?.findIndex(keys => keys.includes(look ?? name)) ?? 0;
    if (number < 0) {
      if (look !== undefined) wrong.push(`${name}: ${look} fehlt an ${entity}`);
      continue;
    }
    try {
      const shot = dimension.spawnEntity(entity, { x: at.x + 0.5, y: at.y + 2, z: at.z + 0.5 });
      if (number) shot.setProperty(LOOK, number);
      await wait(1);
      if (shot.isValid && number && shot.getProperty(LOOK) !== number) wrong.push(`${name}: ${shot.getProperty(LOOK)} statt ${number}`);
      if (shot.isValid) shot.remove();
    } catch (error) {
      wrong.push(`${name}: ${error}`);
    }
  }
  ok(!wrong.length, wrong.join("; "));
}, { seconds: 40 });
