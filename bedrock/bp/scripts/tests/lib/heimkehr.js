// Wer unter oder weit neben seinem Platz steht, kommt zurück (boss/core/home.js, `astray`): Handgriffe für ../bossheimkehr.js, ../lang/heimkehr_alle.js und lib/welten.js.
import { system } from "@minecraft/server";
import { summonBoss } from "../../boss/core/index.js";
import { flat } from "../../core/vec.js";
import { stage, steel } from "./boss.js";

const OWN = "kingdomsatwar:";
/** So tief gehört er von sich aus unter seinen Platz (`def.deep`). */
const own = boss => (typeof boss.def.deep === "function" ? boss.def.deep(boss) : boss.def.deep ?? 6);
/** Steht er an seinem Platz: nicht darunter, nicht weit daneben? */
export const atHome = boss => boss.pos.y > boss.home.y - own(boss) && flat(boss.pos, boss.home) <= boss.reach;

/**
 * Setzt jeden Boss fort (`side` Blöcke daneben, `down` Blöcke tiefer) und wartet: Nach höchstens `most` Ticks steht er wieder an seinem Platz, kämpft weiter und bleibt dort.
 * `each`: läuft alle zwei Ticks. Gibt je Boss zurück, nach wie vielen Ticks er da war und wieder angriff.
 */
export async function outcast({ ok, wait }, bosses, { side = 0, down = 0 }, { most = 200, fight = 500, each } = {}) {
  const what = down ? `${down} Blöcke tiefer` : `${side} Blöcke daneben`, rows = bosses.map(boss => ({ boss, name: boss.id.replace(OWN, "") }));
  for (const { boss } of rows) {
    if (boss.attack) boss.endAttack();
    const { x, y, z } = boss.home;
    boss.place({ x: x + side, y: y - (down && down + own(boss) - 6), z });
  }
  const begin = system.currentTick, now = () => system.currentTick - begin;
  while (now() < fight && rows.some(row => row.boss.valid && row.strikes === undefined)) {
    await wait(2);
    each?.();
    for (const row of rows) {
      if (!row.boss.valid) continue;
      if (atHome(row.boss)) row.back ??= now();
      if (row.back !== undefined && row.boss.fighting && row.boss.attack) row.strikes ??= now();
    }
    if (now() > most && rows.every(row => row.back === undefined)) break;
  }
  for (const { boss, name, back, strikes } of rows) {
    const { pos, home } = boss, off = home ? `${Math.round(flat(pos, home))} daneben, ${Math.round(pos.y - home.y)} hoch, ${boss.state}` : "ohne Platz";
    if (!ok(boss.valid, `${name}, ${what}: ist fort`)) continue;
    ok(back <= most, `${name}, ${what}: ${back === undefined ? `kommt nicht zurück (${off})` : `erst nach ${back} Ticks zurück`}`);
    if (back !== undefined) ok(strikes !== undefined && atHome(boss), `${name}, ${what}: kämpft danach nicht an seinem Platz weiter (${off})`);
  }
  console.warn(`[KAW] HEIMKEHR ${what}: ${rows.map(r => `${r.name} ${r.back ?? "nie"}/${r.strikes ?? "nie"}`).join(", ")}`);
  return rows;
}

/**
 * Bis zu acht Bosse zugleich auf einem Kampfplatz, in der Mitte ein Spieler: erst alle `down` Blöcke tiefer (57 unter dem Kampfplatz liegt das natürliche Land), dann `side` Blöcke
 * daneben. Dort ist das Land geladen.
 */
export async function parade(t, names, { x, z = 0, down = 55, side = 100 }) {
  const { player, wait, ok } = t, field = await stage(t.dimension, { x, z, size: 24 }), far = await stage(t.dimension, { x: x + side, z, size: 16, floor: undefined }), { at } = field;
  const { me } = await player({ at: { x: at.x, y: at.y, z: at.z } }), body = steel(me);
  const bosses = names.map((name, i) => {
    const a = i * Math.PI * 2 / names.length, spot = { x: at.x + Math.cos(a) * 14, y: at.y, z: at.z + Math.sin(a) * 14 };
    return summonBoss(OWN + name, t.dimension, spot, { home: spot, awaken: true });
  });
  // (sie stoßen ihn hin und her: Fiele er hinunter, hätten sie dort unten einen Gegner und blieben zu Recht)
  const hold = () => {
    body.heal();
    const l = me.location;
    if (l.y < at.y - 2 || flat(l, at) > 14) me.teleport(at);
  };
  const ready = boss => !boss?.valid || boss.fighting && boss.transition <= 0 && !boss.scene;
  for (let i = 0; i < 200 && !bosses.every(ready); i++) {
    await wait(2);
    hold();
  }
  const awake = bosses.filter((boss, i) => ok(boss?.fighting, `${names[i]}: erwacht nicht (${boss?.state})`));
  await outcast(t, awake, { down }, { each: hold });
  // (hundert Blöcke daneben hat sich ein Drache noch nicht verirrt: Er fliegt selbst zurück, und das dauert)
  await outcast(t, awake, { side }, { most: 300, each: hold });
  for (const boss of bosses) if (boss?.valid) boss.leave();
  far.clean();
  field.clean();
}
