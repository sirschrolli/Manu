// Was klingt zugleich? Ein Dorf am Tag, eine Schlacht und die erste Hälfte der Bosse (die zweite: klangbild2.js). Auswerten: tools/klangbild.py
//   BETA=1 TESTS=klangbild … 1400
import { world } from "@minecraft/server";
import { BOSSES } from "../../data/music.js";
import { raise } from "../../war/army/men.js";
import { fights, record, ring } from "../lib/klangbild.js";
import { stay } from "../lib/ortschaft.js";
import { probe } from "../lib/probe.js";

const names = Object.keys(BOSSES).filter(name => name !== "realm_lord");
probe("Klangbild", async ({ ok, player, dimension, wait }) => {
  const { me } = await player({ name: "Ohr", mode: "Creative" });
  world.setAbsoluteTime(24000 * 30 + 2500);
  await wait(60);
  ok(await stay("village_timber", [me], wait, () => record("dorf", me, wait, 2400)), "kein Dorf");

  const place = await ring(me, dimension, wait), { at, back, gone } = place;
  const foes = [], kinds = ["kingdomsatwar:bandit", "kingdomsatwar:bandit", "kingdomsatwar:bandit_archer"];
  const fill = () => {
    for (let i = foes.length - 1; i >= 0; i--) if (!foes[i].isValid || !(foes[i].getComponent("minecraft:health")?.currentValue > 0)) foes.splice(i, 1);
    while (foes.length < 10) foes.push(dimension.spawnEntity(kinds[foes.length % 3], { x: at.x + 12 * Math.cos(foes.length), y: at.y, z: at.z + 12 * Math.sin(foes.length) }));
  };
  ["knight", "swordsman", "swordsman", "spearman", "lancer", "man_at_arms", "shieldbearer", "archer", "archer", "crossbowman"].forEach((type, i) => raise(me, type, dimension, { x: at.x + 4 * Math.cos(i), y: at.y, z: at.z + 4 * Math.sin(i) }));
  await record("schlacht", me, wait, 800, s => (back(), s % 3 === 0 && fill()));
  gone();
  await wait(40);
  await fights(names.slice(0, names.length / 2), me, dimension, wait, place);
  place.clean();
}, { seconds: 1400 });
