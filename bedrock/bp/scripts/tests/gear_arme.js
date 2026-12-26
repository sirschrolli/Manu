// Armhaltungen von außen (gear/arms.js): Was man spannt, hebt oder vorhält, legt beim Greifen seine Haltung bereit und räumt sie wieder weg.
import { probe } from "./lib/probe.js";
import { stage } from "./lib/fight.js";
import { sinceWave } from "../core/arm.js";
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
  // Benutzen: Wirkt etwas, holt der Arm aus – ruht es noch, bleibt er unten
  const use = async (ticks = 1) => {
    const before = sinceWave(me);
    await act("use", 0);
    await wait(ticks);
    const during = sinceWave(me);
    await act("stopUse");
    await wait(3);
    return [before, during, sinceWave(me)];
  };
  for (const name of ["flame_whip", "soul_chime", "serpent_fang", "creator_scepter", "sapphire_spear", "heart_crystal", "dragon_horn"]) {
    await s.hold(name);
    await wait(14);
    const [before, , after] = await use();
    ok(before > 12 && after <= 10, `${name}: der Arm bleibt unten (zuletzt vor ${after} Ticks)`);
    if (name !== "flame_whip") continue;
    await wait(8);
    const [, , again] = await use();
    ok(again > 14, `${name} ruht noch, und doch schwingt der Arm (vor ${again} Ticks)`);
  }
  // Der Kriegshammer: gehoben, gehalten, nieder
  await s.hold("draconium_warhammer");
  await wait(10);
  const [, raised, down] = await use(24);
  ok(raised > 20 && down <= 8, `Kriegshammer: gehoben vor ${raised}, nach dem Stoß vor ${down} Ticks`);
});
