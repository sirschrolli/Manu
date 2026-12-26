// Anni der Troll auf dem Prüfstand; danach ein freier Kampf, die Zeilen (springen, ducken), die Klone und die Wiederherstellung als Anni 2.0.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";
import { propsOf } from "../boss/welten/props.js";

const ID = "kingdomsatwar:anni_troll";
probe("anni", async t => {
  const { ok, wait } = t;
  const { boss, me, place, said, body } = await trial(t, ID, { x: 400, finish: false, maybe: ["laugh"],
    spots: { smash: 4, rubberband: 9, clones: 8, missing: 6, pixel_rain: 6, rollback: 7, scanline: 7, crash: 7, speedhack: 9, revive: 7 },
    prepare: (boss, me, name) => (boss.data.keep = name === "speedhack" ? { crashed: 1, v2: 1 } : undefined) });
  // der erste letzte Treffer: Er lädt seine Sicherung
  boss.data.keep = { crashed: 1 };
  boss.tough = 1;
  boss.phase = 2;
  body.heal();
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  await wait(5);
  ok(boss.valid && boss.fighting && boss.attack?.name === "revive", `stirbt sofort (${boss.state}, ${boss.attack?.name})`);
  boss.entity.applyDamage(50, { cause: "entityAttack", damagingEntity: me });
  await wait(40);
  ok(boss.data.hidden, "zerfällt nicht in Pixel");
  await wait(115);
  ok(boss.data.keep.v2 && boss.bar === "anni2" && boss.share > 0.99 && !boss.data.hidden && Math.abs(boss.tough - 0.6) < 0.01, `wird nicht zu Anni 2.0 (${boss.bar}, ${boss.share}, ${boss.tough})`);
  boss.idle = 1e6;
  if (boss.attack) boss.endAttack();
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  ok(boss.state === "dying", `fällt beim zweiten Mal nicht (${boss.state})`);
  for (let i = 0; i < 25 && boss.valid; i++) await wait(5);
  ok(!boss.valid && said("boss_defeated").length === 1 && said("enemy_killed").length === 1, `Sieg: ${boss.valid}, ${said("boss_defeated").length}, ${said("enemy_killed").length}`);
  const loot = t.dimension.getEntities({ type: "minecraft:item", location: me.location, maxDistance: 50 }).map(e => e.getComponent("minecraft:item").itemStack).map(s => `${s.typeId.replace("kingdomsatwar:", "")}×${s.amount}`);
  console.warn(`[KAW] anni: Beute ${loot.join(", ")}`);
  ok(loot.length > 0, "keine Beute");
  place.clean();
}, { seconds: 200 });

probe("anni_frei", async t => {
  const { ok, wait } = t;
  const { boss, me, act, body, place, at } = await field(t, ID, { x: 700 });
  await brawl(t, boss, me, act, body, { seconds: 26 });
  const calm = async () => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury.hold(1e6);
    boss.jobs = [];
    boss.data.stutter = boss.data.clip = 0;
    boss.setMode("ground");
    propsOf(boss).forEach(p => p.remove());
    boss.place(at, -90);
    me.teleport({ x: at.x + 6, y: at.y, z: at.z });
    boss.data.nextStutter = 1e6;
    await wait(4);
    body.heal();
    body.take();
  };
  // ein Schlag zerplatzt einen Klon, die anderen stürzen ab
  await calm();
  boss.data.keep = undefined;
  boss.phase = 1;
  me.teleport({ x: at.x + 14, y: at.y, z: at.z });
  boss.force("clones", me);
  await wait(17);
  const copies = propsOf(boss, "klon");
  ok(copies.length === 3, `Klone: ${copies.length}`);
  if (copies[0]?.valid) {
    me.teleport({ x: copies[0].at.x + 1.8, y: copies[0].at.y, z: copies[0].at.z }, { facingLocation: { ...copies[0].at, y: copies[0].at.y + 1.5 } });
    await act("attack", copies[0].entity.id);
    await wait(3);
    ok(!copies[0].valid, "der geschlagene Klon zerplatzt nicht");
  }
  await wait(70);
  ok(!propsOf(boss, "klon").length && body.take().length, "die Klone stürzen nicht ab");
  // die blaue Zeile in Kopfhöhe: Wer sich duckt, entgeht ihr
  // (Wo die Zeilen losfahren, würfelt er sonst: `red` und `blue` von 0 – gleich da – bis 1 – zuletzt)
  const lines = async (red, blue, { sneak, jump }) => {
    await calm();
    await wait(12);
    if (sneak) await act("sneak", true);
    const dice = Math.random;
    boss.force("scanline", me);
    Math.random = () => (boss.t < 24 ? red : blue);
    try {
      for (let i = 0; i < 90; i++) {
        if (boss.t === jump) act("jump");
        await wait(1);
      }
    } finally {
      Math.random = dice;
    }
    if (sneak) await act("sneak", false);
    return body.take().length;
  };
  const ways = { "steht: beide": await lines(0, 0.999, {}), "geduckt: nur die rote": await lines(0, 0.999, { sneak: true }), "gesprungen und geduckt: keine": await lines(0, 0.999, { sneak: true, jump: 29 }),
    "geduckt, von der roten noch in der Luft: nur die rote": await lines(0.999, 0, { sneak: true }) };
  console.warn(`[KAW] Zeilen: ${JSON.stringify(ways)}`);
  t.equal(Object.values(ways), [2, 1, 0, 1], `Treffer der roten und blauen Zeile (${Object.keys(ways).join(" | ")})`);
  // hinter einer Mauer läuft er durch die Wand
  await calm();
  const x = Math.floor(at.x) + 5, z = Math.floor(at.z);
  t.dimension.runCommand(`fill ${x} ${at.y} ${z - 12} ${x} ${at.y + 5} ${z + 12} stone`);
  me.teleport({ x: at.x + 14, y: at.y, z: at.z });
  boss.data.nextStutter = 1e6;
  let clip = false;
  for (let i = 0; i < 120 && boss.pos.x - at.x < 7; i++) {
    await wait(2);
    boss.idle = 1e6;
    clip ||= boss.mode === "ghost";
  }
  await wait(30);
  ok(clip && boss.pos.x - at.x > 7 && boss.mode === "ground" && Math.abs(boss.pos.y - at.y) < 0.6, `läuft nicht durch die Wand (${clip}, ${boss.mode}, ${JSON.stringify(boss.pos)})`);
  t.dimension.runCommand(`fill ${x} ${at.y} ${z - 12} ${x} ${at.y + 5} ${z + 12} air`);
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 150 });
