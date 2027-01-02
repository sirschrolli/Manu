// Standfestigkeit der Wesen (Java: KNOCKBACK_RESISTANCE): Hirtenstab und Gezeitenanker holen einen Husk ganz heran, einen Verwüster kaum und einen Eisengolem gar nicht
// (Stab) oder nur zu drei Zehnteln (Anker); ein Zäher und ein Meistergegner stehen fester als ihresgleichen. Und wer kein Boss ist, der wird auch zu Stein.
import { TAG } from "../dungeon/tags.js";
import { boss, firm } from "../gear/lib.js";
import { stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const round = v => Math.round(v * 100) / 100;

probe("standfest", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  /** Zieht ein Wesen aus zehn Blöcken heran: wie schnell es losfliegt, wie hoch, und wie fest es steht. */
  const pull = async (name, type, tweak) => {
    const target = await s.dummy(10, 0, type);
    tweak?.(target);
    await s.hold(name);
    await s.face(target);
    const held = round(firm(target)), from = target.location.z;
    await act("use", 0);
    await act("stopUse");
    let speed = 0, lift = 0;
    for (let i = 0; i < 4; i++) {
      await wait(1);
      const v = target.getVelocity();
      speed = Math.max(speed, -v.z);
      lift = Math.max(lift, v.y);
    }
    await wait(10);
    const way = round(from - target.location.z);
    await s.reset();
    await wait(80);
    return { held, speed: round(speed), lift: round(lift), way };
  };
  const champion = e => e.addTag(TAG.champion);
  const cases = [["Husk", "minecraft:husk", 0], ["Meister-Husk", "minecraft:husk", 0.5, champion], ["Verwüster", "minecraft:ravager", 0.75], ["Eisengolem", "minecraft:iron_golem", 1]];
  for (const [item, grip, held] of [["shepherd_crook", 1, 1], ["tide_anchor", 0.7, 0]]) {
    let full;
    for (const [label, type, want, tweak] of cases) {
      const got = await pull(item, type, tweak);
      say(item, label, got);
      equal(got.held, want, `${label}: Standfestigkeit`);
      full ??= got;
      const share = 1 - grip * want;
      ok(Math.abs(got.speed - full.speed * share) < 0.12, `${item}: ${label} fliegt mit ${got.speed} statt ${round(full.speed * share)}`);
      ok(Math.abs(got.lift - full.lift * (1 - held * want)) < 0.12, `${item}: ${label} hebt ab mit ${got.lift} statt ${round(full.lift * (1 - held * want))}`);
    }
  }
  const kinds = [];
  for (const type of ["minecraft:warden", "minecraft:elder_guardian", "minecraft:husk"]) {
    const e = dimension.spawnEntity(type, s.spot(8));
    await wait(1);
    kinds.push(boss(e));
    e.remove();
  }
  equal(kinds, [false, false, false], "Tiefenhüter und Großer Wächter sind keine Bosse");
}, { seconds: 90 });
