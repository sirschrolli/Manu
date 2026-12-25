// Armhaltungen von außen (gear/arms.js): Was man spannt, hebt oder vorhält, legt beim Greifen seine Haltung bereit und räumt sie wieder weg.
import { probe } from "./lib/probe.js";
import { stage } from "./lib/fight.js";
import { poseOf } from "../gear/arms.js";

probe("gear_arme", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  for (const [name, clip] of [["star_bow", "bow"], ["rime_bow", "bow"], ["meteor_crossbow", "crossbow"], ["javelin", "raise"], ["storm_trident", "raise"], ["aetherit_staff", "cast"], ["tower_shield", "guard_right"]]) {
    s.put("Mainhand", name);
    await wait(70);
    ok(poseOf(me).right === clip, `${name}: ${poseOf(me).right} statt ${clip}`);
  }
  s.put("Mainhand", "steel_sword");
  s.put("Offhand", "mirror_shield");
  await wait(70);
  ok(poseOf(me).right === "none" && poseOf(me).left === "guard_left", `Schild in der zweiten Hand: ${JSON.stringify(poseOf(me))}`);
  s.put("Offhand", undefined);
  await wait(30);
  ok(poseOf(me).left === "none", `Schild abgelegt: ${JSON.stringify(poseOf(me))}`);
});
