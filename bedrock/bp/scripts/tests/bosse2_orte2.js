// Die Horte der Weltenbosse in ihren echten Bauwerken (Aschenesse, Atoll, Thron, Schlund). Was geprüft wird, steht in lib/welten.js (braucht die Bauwerke im Paket).
import { probe } from "./lib/probe.js";
import { site } from "./lib/welten.js";
import { flat } from "../core/vec.js";

/**
 * Der Weltenfresser an der Grenze dessen, was seine Welt wach hält (56 Blöcke um die Mitte): Er wendet, ehe er sie verlässt, auch wenn er geradewegs hinausfliegt. Und wer doch einmal
 * draußen erstarrt, wo nichts tickt, ist gleich wieder da (boss/core/home.js). Am 28.12. hing er dort nach einem Leibhieb bis zum Ende des Kampfs.
 */
async function brink({ ok, wait }, { foe, me, body }) {
  const { home } = foe, outward = [];
  for (let k = 0; k < 8 && foe.valid; k++) {
    const a = k * Math.PI / 4 + 0.1, way = { x: Math.cos(a), y: 0, z: Math.sin(a) };
    let far = 0;
    if (foe.attack) foe.endAttack();
    foe.idle = 60;
    foe.place({ x: home.x + way.x * 44, y: home.y + 8, z: home.z + way.z * 44 });
    foe.data.heading = { ...way };
    foe.data.leib.reset();
    foe.vel = { x: way.x * 1.9, y: 0, z: way.z * 1.9 };
    for (let i = 0; i < 45 && foe.valid; i++) {
      await wait(1);
      far = Math.max(far, Math.abs(foe.pos.x - home.x), Math.abs(foe.pos.z - home.z));
    }
    outward.push(Math.round(far));
    body.heal();
  }
  // Dahinter tickt nichts mehr, wenn für das Ladegebiet des Kampfs kein Platz war: Hier nimmt er einfach keinen Anstoß mehr an, auf der anderen Seite des Rings
  const l = Math.max(1, flat(me.location, home)), away = { x: (home.x - me.location.x) / l, z: (home.z - me.location.z) / l };
  if (foe.attack) foe.endAttack();
  foe.idle = 60;
  foe.place({ x: home.x + away.x * 44, y: home.y + 6, z: home.z + away.z * 44 });
  foe.data.leib.reset();
  foe.move = () => {};
  let ticks = 0;
  for (; ticks < 300 && foe.valid && flat(foe.pos, home) > 8; ticks += 5) {
    await wait(5);
    if (ticks % 20 === 0) body.heal();
  }
  delete foe.move;
  // (beim Einsaugen und Speien steht er eine Weile still)
  let roams = 0;
  for (let i = 0, from = foe.pos; i < 40 && foe.valid && roams < 5; i++) {
    await wait(5);
    if (i % 8 === 0) body.heal();
    roams = Math.max(roams, Math.hypot(foe.pos.x - from.x, foe.pos.y - from.y, foe.pos.z - from.z));
  }
  console.warn(`[KAW] Weltenfresser am Rand: geradewegs hinaus bis ${outward.join(", ")} Blöcke; erstarrt und nach ${ticks} Ticks zurück; Spieler ${Math.round(l)} neben der Mitte`);
  ok(Math.max(...outward) < 57, `er fliegt ${Math.max(...outward)} Blöcke weit hinaus`);
  ok(ticks < 120, `draußen bleibt er stehen (${ticks} Ticks, ${Math.round(flat(foe.pos, home))} Blöcke)`);
  ok(roams >= 5, `danach fliegt er nicht weiter (${roams.toFixed(1)} Blöcke in zehn Sekunden)`);
}

probe("bosse2_ort_esse", t => site(t, "glutschmied", { realm: "nether", kind: "ash_forge", core: "glut_anvil", step: [0, 1, 0] }), { seconds: 260 });
probe("bosse2_ort_atoll", t => site(t, "reef_colossus", { realm: "overworld", kind: "sunken_atoll", core: "atoll_core", step: [6, 4, 0] }), { seconds: 260 });
probe("bosse2_ort_thron", t => site(t, "shattered_king", { realm: "void", kind: "void_throne", core: "throne_seal", step: [0, 4, 8], floats: true }), { seconds: 260 });
probe("bosse2_ort_schlund", t => site(t, "world_eater", { realm: "abyss", kind: "world_eater_hoard", core: "hoard_seal", step: [14, 5, 19], floats: true, seconds: 34, extra: brink }), { seconds: 300 });
