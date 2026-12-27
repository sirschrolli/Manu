// Das Trefferfenster wie in Java (core/combat.js): Kurz nach einem Treffer zählt vom nächsten nur, was darüber hinausgeht, gleich von wem er kommt – außer wenn unter Freunden die
// Kombo wechselt, und an den Drachen: Dort zählt jeder Treffer, auch die eines ganzen Heeres auf einmal.
import { ItemStack, system } from "@minecraft/server";
import { summonBoss } from "../boss/core/index.js";
import { rescale } from "../boss/core/party.js";
import { hurt } from "../core/combat.js";
import { setStats } from "../core/stats.js";
import { resetGroups } from "../story/group.js";
import { shoot } from "../war/blows.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const round = v => Math.round(v * 100) / 100;

probe("abgleich1_fenster", async ({ ok, player, dimension, at, wait }) => {
  resetGroups();
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 2.5 }, { me: anna, act } = await player({ name: "Anna", at: { ...spot, z: spot.z - 2 } }), { me: bert } = await player({ name: "Bert", at: { ...spot, x: spot.x + 3 } });
  const cow = dimension.spawnEntity("minecraft:cow", spot), sheep = dimension.spawnEntity("minecraft:sheep", { ...spot, x: spot.x - 6 }), life = cow.getComponent("minecraft:health");
  for (const e of [cow, sheep]) e.addEffect("slowness", 20000, { amplifier: 200, showParticles: false });
  cow.addEffect("health_boost", 20000, { amplifier: 100, showParticles: false });
  await wait(5);
  /** Teilt der Reihe nach aus ([Tick, wer, Schaden]) und misst, was jeder Treffer kostet. (Eine Kombo verfällt nach fünfzig Ticks.) */
  const costs = async (steps, strike = (who, amount) => hurt(cow, amount, who)) => {
    await wait(60);
    life.resetToMaxValue();
    const start = system.currentTick, lost = [];
    for (const [tick, ...what] of steps) {
      while (system.currentTick < start + tick) await wait(1);
      const before = life.currentValue;
      strike(...what);
      lost.push(round(before - life.currentValue));
    }
    return lost;
  };
  const check = async (name, steps, want) => {
    const lost = await costs(steps);
    say("Trefferfenster,", name, lost, "soll", want);
    ok(lost.every((v, i) => Math.abs(v - want[i]) < 0.05), `${name}: ${JSON.stringify(lost)} statt ${JSON.stringify(want)}`);
  };
  await check("neben einem Soldaten", [[0, sheep, 4], [3, anna, 9], [5, sheep, 4], [7, sheep, 10], [11, sheep, 4]], [4, 5, 0, 1, 4]);
  await check("eigene Treffer", [[0, anna, 9], [3, anna, 4], [5, anna, 12], [11, anna, 3]], [9, 0, 3, 3]);
  // (Berts erster Hieb verfällt: Er kommt weniger als vier Ticks nach Annas. Mit dem nächsten wechselt die Kombo)
  await check("ein Freund", [[0, anna, 9], [2, bert, 9], [5, bert, 12]], [9, 0, 12.72]);
  await check("ein Freund trifft härter", [[0, anna, 9], [2, bert, 12], [3, bert, 12], [7, anna, 9], [11, bert, 9]], [9, 3, 0, 0, 9.54]);
  await check("Kombo neben einem Soldaten", [[0, anna, 9], [12, sheep, 4], [14, bert, 9]], [9, 4, 9.54]);
  // Dasselbe mit dem Schwert in der Hand
  anna.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:iron_sword"));
  anna.selectedSlotIndex = 0;
  const swing = async (first, gap = 1) => {
    await wait(60);
    cow.teleport(spot);
    anna.teleport({ ...spot, z: spot.z - 2 }, { facingLocation: spot });
    await wait(10);
    life.resetToMaxValue();
    first?.();
    await wait(gap);
    const before = life.currentValue;
    await act("attack", cow.id);
    await wait(5);
    return round(before - life.currentValue);
  };
  const alone = await swing(), beside = await swing(() => hurt(cow, 2, sheep)), after = await swing(() => hurt(cow, 2, anna)), friend = await swing(() => hurt(cow, 2, bert)), turn = await swing(() => hurt(cow, 2, bert), 5);
  say("Trefferfenster, Schwerthieb: allein", alone, "neben einem Soldaten (2)", beside, "nach einem eigenen Zauber (2)", after, "gleich nach einem Freund (2)", friend, "fünf Ticks nach ihm", turn);
  ok(alone > 4 && [beside, after, friend].every(n => Math.abs(n - (alone - 2)) < 0.05) && Math.abs(turn - alone * 1.06) < 0.05, `Schwerthieb: ${[alone, beside, after, friend, turn]}`);
  // Kraftflüche wirken auf das Ganze: 160 Prozent aus Talenten, davon zwei Drittel, davon die Hälfte (zusammengezählt wären es 77 Prozent)
  await wait(60);
  setStats(anna, "probe", { melee: 0.6 });
  setStats(anna, "probe_fluch", { blow_share: -0.33 });
  setStats(anna, "probe_lahm", { pace_share: -0.5 });
  const [cursed] = await costs([[0]], () => cow.applyDamage(10, { cause: "entityAttack", damagingEntity: anna }));
  for (const source of ["probe", "probe_fluch", "probe_lahm"]) setStats(anna, source);
  say("Kraftflüche: zehn Punkte kosten", cursed, "Java", 5.36);
  ok(Math.abs(cursed - 5.36) < 0.05, `Kraftflüche: ${cursed} statt 5.36`);
  // Nur zum Nachlesen: was das Spiel selbst tut, wenn dazwischen ein Treffer mit „override“ fällt
  const plain = (amount, cause = "entityAttack") => cow.applyDamage(amount, { cause, damagingEntity: sheep });
  for (const steps of [[[0, 4], [9, 4]], [[0, 4], [10, 4]], [[0, 4], [5, 9], [7, 9]], [[0, 4], [3, 2, "override"], [6, 4]], [[0, 4], [3, 2, "override"], [11, 4]], [[0, 4], [3, 9, "override"], [11, 4]]]) say("Das Spiel selbst:", steps, "kostet", await costs(steps, plain));
}, { seconds: 120 });

/** Acht Hiebe in einem Augenblick und drei Pfeile kurz nacheinander: an einem Drachen zählen alle, an einem anderen Boss einer. */
probe("abgleich1_heer", async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 8700, size: 24 }), { at } = place, { me } = await player({ at: { x: at.x + 16, y: at.y, z: at.z } }), body = steel(me);
  for (const [name, all] of [["fire_dragon_boss", true], ["crypt_king", false]]) {
    const boss = summonBoss(`kingdomsatwar:${name}`, dimension, at, { home: at, awaken: false, target: me });
    if (!boss.fighting) boss.begin();
    rescale(boss, true, 1);
    // (der Schütze: ein Schaf auf dem Weg, den der Boss zum Spieler nimmt; am Gruftkönig steht es näher, der ist schmaler)
    const near = { x: at.x + (all ? 11 : 5), y: at.y, z: at.z }, sheep = dimension.spawnEntity("minecraft:sheep", near), archer = { entity: sheep, id: "probe", side: { lord: me.id } };
    sheep.addEffect("slowness", 20000, { amplifier: 200, showParticles: false });
    sheep.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
    const cost = async (strike, after = 0) => {
      await wait(25);
      if (boss.attack) boss.endAttack();
      boss.idle = 1e6;
      boss.fury?.hold(1e6);
      boss.data.hazard = 1e6;
      body.heal();
      boss.entity.teleport(at);
      sheep.teleport(near);
      await wait(2);
      const before = boss.health.currentValue;
      await strike();
      if (after) await wait(after);
      return before - boss.health.currentValue;
    };
    const blows = (n, who) => () => {
      for (let i = 0; i < n; i++) hurt(boss.entity, 10, who);
    };
    const volley = n => async () => {
      for (let i = 0; i < n; i++) {
        if (i) await wait(3);
        shoot(archer, boss.entity, { amount: 10, speed: 2, spread: 0 });
      }
    };
    const lost = { eins: await cost(blows(1, sheep)), acht: await cost(blows(8, sheep)), zauber: await cost(blows(1, me)), drei: await cost(blows(3, me)), pfeil: await cost(volley(1), 25), pfeile: await cost(volley(3), 25) };
    const times = { heer: round(lost.acht / lost.eins), zauber: round(lost.drei / lost.zauber), pfeile: round(lost.pfeile / lost.pfeil) }, want = all ? { heer: 8, zauber: 3, pfeile: 3 } : { heer: 1, zauber: 1, pfeile: 1 };
    say("Heer gegen", name, "ein Hieb kostet", round(lost.eins * boss.tough), "ein Pfeil", round(lost.pfeil * boss.tough), "so viel zählen acht Hiebe, drei Zauber, drei Pfeile:", times, "Java", want);
    for (const key in want) ok(Math.abs(times[key] - want[key]) < 0.05, `${name}, ${key}: ${times[key]}-fach statt ${want[key]}-fach`);
    boss.leave();
    if (sheep.isValid) sheep.remove();
    await wait(4);
  }
  place.clean();
}, { seconds: 120 });
