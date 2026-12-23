// Was bekommt ein Gerät zu tun, wenn neben einem zehn Soldaten gegen zehn Räuber kämpfen? (Gegenstück zu stille.js; fallen Räuber, kommen neue nach.)
//   TESTS=last_kampf … 240
import { skipStart } from "../../story/start.js";
import { raise } from "../../war/army/men.js";
import { menOf } from "../../war/army/roster.js";
import { probe } from "../lib/probe.js";
import { listen } from "../lib/zaehler.js";

const MEN = ["knight", "knight", "swordsman", "swordsman", "swordsman", "lancer", "lancer", "archer", "archer", "archer"];
probe("last_kampf", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Feldherr", at: { x: at.x + 0.5, y: at.y, z: at.z + 10.5 } });
  skipStart();
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  MEN.forEach((type, i) => raise(me, type, dimension, { x: at.x - 7 + i * 1.5, y: at.y, z: at.z + 6 }, { rank: 2 }));
  const foes = [];
  const fill = () => {
    for (let i = foes.length - 1; i >= 0; i--) if (!foes[i].isValid || foes[i].getComponent("minecraft:health")?.currentValue <= 0) foes.splice(i, 1);
    while (foes.length < 10) foes.push(dimension.spawnEntity(foes.length % 3 ? "kingdomsatwar:bandit" : "kingdomsatwar:bandit_archer", { x: at.x - 8 + Math.random() * 16, y: at.y, z: at.z - 9 - Math.random() * 3 }));
  };
  fill();
  await wait(60);
  const slow = await listen(wait, "KAMPF", 90, s => s % 5 === 0 && fill());
  console.warn(`[KAW] am Ende stehen ${menOf(me.id).length} Soldaten und ${foes.filter(f => f.isValid).length} Räuber`);
  ok(slow < 4, `${slow} Sekunden zu lang`);
}, { seconds: 200 });
