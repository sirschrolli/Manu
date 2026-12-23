// Der Weltenfresser auf dem Prüfstand; danach ein freier Kampf, ein Treffer auf ein Glied und der offene Rachen.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";
import { headOf } from "../boss/welten/body.js";

const ID = "kingdomsatwar:world_eater";
probe("fresser", async t => {
  const { dimension } = t;
  let limbs = 0;
  const { boss } = await trial(t, ID, { x: 400, size: 72, spots: { bite: 18, spit: 18, devour: 20, sweep: 16, breath: 16, gravity: 16, call: 18, wrath: 18 }, maybe: ["call", "wrath"], linger: 50,
    prepare(boss) {
      const c = boss.home;
      boss.place({ x: c.x + 30, y: c.y + 10, z: c.z + 10 });
      boss.data.heading = { x: 0, y: 0, z: 1 };
      boss.data.leib.reset();
      limbs = Math.max(limbs, boss.data.leib.parts.length);
    } });
  t.ok(limbs === 13, `Glieder: ${limbs}`);
  t.ok(!dimension.getEntities({ families: ["kaw_prop"], location: boss.home, maxDistance: 200 }).length, "nach dem Tod bleiben Glieder zurück");
}, { seconds: 220 });

probe("fresser_frei", async t => {
  const { ok, wait } = t;
  const { boss, me, act, body, place, at } = await field(t, ID, { x: 1000, size: 72, away: 18 });
  await brawl(t, boss, me, act, body, { seconds: 40, walk: false });
  if (boss.attack) boss.endAttack();
  boss.idle = 1e6;
  boss.fury.hold(1e6);
  // ein Treffer auf ein Glied zählt gut halb so viel wie einer auf den Kopf
  const part = boss.data.leib.parts[3], before = boss.health.currentValue;
  part.prop.entity.applyDamage(20, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  const limb = before - boss.health.currentValue;
  await wait(12);
  const again = boss.health.currentValue;
  boss.entity.applyDamage(20, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  const head = again - boss.health.currentValue;
  ok(limb > 0.5 && head > limb * 1.4, `Glied ${limb.toFixed(2)}, Kopf ${head.toFixed(2)}`);
  // die Glieder folgen dem Kopf in festen Abständen
  await wait(40);
  const h = headOf(boss), p = boss.data.leib.parts, gap = i => Math.hypot(p[i].at.x - (i ? p[i - 1].at.x : h.x), p[i].at.y - (i ? p[i - 1].at.y : h.y), p[i].at.z - (i ? p[i - 1].at.z : h.z));
  const real = p.map(({ prop, at }) => Math.hypot(prop.entity.location.x - at.x, prop.entity.location.y + 2.2 - at.y, prop.entity.location.z - at.z));
  ok(p.length === 13 && [1, 2, 5, 9].every(i => gap(i) > 3 && gap(i) < 4.1), `Abstände ${[0, 1, 2, 5, 9].map(i => gap(i).toFixed(1))}`);
  ok(Math.max(...real) < 2.2, `Glieder hängen hinterher: ${real.map(v => v.toFixed(1))}`);
  boss.leave();
  await wait(4);
  ok(!t.dimension.getEntities({ families: ["kaw_prop"], location: at, maxDistance: 200 }).length, "Glieder bleiben zurück");
  place.clean();
}, { seconds: 150 });
