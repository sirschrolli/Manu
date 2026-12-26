// Der Zerbrochene König auf dem Prüfstand; danach ein freier Kampf, seine Wächter und der Strahl hinter einer Säule.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";
import { propsOf } from "../boss/welten/props.js";

const ID = "kingdomsatwar:shattered_king";
probe("koenig", async t => {
  await trial(t, ID, { x: 400, spots: { slam: 5, sweep: 5, volley: 9, gravity: 6, summon: 7, beam: 12, rift: 9, quake: 8, crash: 6 }, maybe: ["summon"], linger: 40,
    prepare: (boss, me, name) => boss.place({ ...boss.pos, y: boss.home.y + 2.5 }) });
}, { seconds: 160 });

probe("koenig_frei", async t => {
  const { ok, wait } = t;
  const { boss, me, act, body, place, at } = await field(t, ID, { x: 700 });
  await brawl(t, boss, me, act, body, { seconds: 26 });
  const calm = async (x = 8) => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury.hold(1e6);
    boss.jobs = [];
    propsOf(boss).forEach(p => p.remove());
    boss.place({ x: at.x, y: at.y + 2.5, z: at.z }, -90);
    me.teleport({ x: at.x + x, y: at.y, z: at.z });
    await wait(4);
    body.heal();
    body.take();
  };
  // Unter 70 von hundert ruft er zwei Wächter; sie greifen an
  await calm(9);
  boss.phase = 1;
  boss.data.keep = undefined;
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.66);
  await wait(70);
  ok(boss.data.keep?.calls === 1 && boss.minionCount() === 2, `ruft keine Wächter (${boss.data.keep?.calls}, ${boss.minionCount()})`);
  boss.idle = 1e6;
  body.take();
  let bites = 0;
  for (let i = 0; i < 60 && !bites; i++) {
    await wait(4);
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    bites = body.take().length;
  }
  ok(bites > 0, "die Wächter greifen nicht an");
  boss.dismiss();
  // ein zurückgeschlagener Splitter trifft ihn
  await calm(10);
  boss.force("volley", me);
  await wait(22);
  const splinter = propsOf(boss, "kronensplitter")[2], life = boss.health.currentValue;
  ok(!!splinter, "keine Splitter");
  splinter?.hit(splinter, { attacker: me });
  await wait(16);
  ok(boss.health.currentValue < life, `der zurückgeschlagene Splitter trifft ihn nicht (${life} -> ${boss.health.currentValue})`);
  // hinter einer Säule trifft der Strahl nicht
  await calm(12);
  for (const h of [0, 1, 2, 3, 4]) t.dimension.runCommand(`fill ${Math.floor(at.x) + 10} ${at.y + h} ${Math.floor(at.z) - 2} ${Math.floor(at.x) + 10} ${at.y + h} ${Math.floor(at.z) + 2} stone`);
  me.teleport({ x: at.x + 11.5, y: at.y, z: at.z });
  boss.phase = 2;
  boss.force("beam", me);
  await wait(112);
  const wounds = body.take();
  ok(!wounds.length, `die Säule schützt nicht vor dem Strahl (${wounds})`);
  for (const h of [0, 1, 2, 3, 4]) t.dimension.runCommand(`fill ${Math.floor(at.x) + 10} ${at.y + h} ${Math.floor(at.z) - 2} ${Math.floor(at.x) + 10} ${at.y + h} ${Math.floor(at.z) + 2} air`);
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 150 });
