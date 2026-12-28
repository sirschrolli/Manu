// Wer mitkämpft, bekommt seine Erfahrung (core/credit.js; Java: hero/KillCredit, geprüft in Fix112GameTests): Setzt eine Wache, ein Soldat, ein Mitspieler oder das Feuer den letzten Schlag,
// gehört der Sieg trotzdem jedem, der den Gegner in den letzten zwei Minuten selbst getroffen hat – Heldenerfahrung, Erfahrungskugeln, Zauberstab, Jagden. Der Herr der Wache bekommt sein Viertel,
// wer nur zusieht, nichts.
import { system, world } from "@minecraft/server";
import { hurt } from "../core/combat.js";
import { LEVEL } from "../data/hero.js";
import { killXp } from "../hero/foes.js";
import { hero } from "../hero/state.js";
import { LEARNS, staffXp, withSpells } from "../magic/staff.js";
import { accept as join, invite, resetGroups } from "../story/group.js";
import { accept as takeQuest, log, resetQuests, roll, TEMPLATES } from "../story/quests.js";
import { dismiss, raise } from "../war/army/men.js";
import { stage } from "./lib/fight.js";
import { answers, probe } from "./lib/probe.js";

const HUSK = "minecraft:husk", xpOf = players => players.map(player => hero(player).xp);
/** Drei Spieler: Anna kämpft, Bert gehört die Wache, Cora sieht zu. Zwei Feinde stehen vor ihnen, wenn man sie ruft. */
async function scene({ player, dimension, at, wait }) {
  resetGroups();
  const all = [];
  for (const [i, name] of ["Anna", "Bert", "Cora"].entries()) all.push(await player({ name, at: { x: at.x - 3.5 + i * 4, y: at.y, z: at.z - 6.5 } }));
  const [{ me: anna, act }] = all, s = stage({ me: anna, act, dimension, at, wait }), men = all.map(({ me }) => me);
  await wait(20);
  for (const me of men) {
    resetQuests(me);
    me.addEffect("resistance", 9999, { amplifier: 9, showParticles: false });
  }
  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 9, y: at.y, z: at.z + 9 });
  for (const [effect, n] of [["slowness", 9], ["resistance", 255]]) cow.addEffect(effect, 99999, { amplifier: n, showParticles: false });      // (die Hunde fallen auch sie an)
  /** Was jeder an Heldenerfahrung bekam, während `fn` lief */
  const gains = async fn => {
    const before = xpOf(men);
    await fn();
    await wait(4);
    return xpOf(men).map((xp, i) => xp - before[i]);
  };
  const strike = (victim, killer) => victim.applyDamage(100000, killer ? { cause: "entityAttack", damagingEntity: killer } : { cause: "fireTick" });
  return { s, men, act, cow, gains, strike };
}

probe("mitgekaempft", async t => {
  const { ok, equal, dimension, at, wait } = t, { s, men, cow, gains, strike } = await scene(t), [anna, bert, cora] = men;
  const man = raise(bert, "swordsman", dimension, { x: at.x + 8, y: at.y, z: at.z - 8 }), guard = man.entity;
  await wait(6);
  const foe = await s.dummy(6, 0, HUSK), full = killXp(foe), share = Math.max(1, Math.round(full * LEVEL.FOLLOWER_SHARE));
  ok(full >= 4, `ein Wüstenzombie bringt ${full}`);
  equal(await gains(async () => {
    hurt(foe, 1, anna);
    strike(foe, guard);
  }), [full, share, 0], "Anna trifft, Berts Soldat setzt den letzten Schlag: Anna alles, Bert sein Viertel, Cora nichts");
  dismiss(man.me);                                                     // (sonst greift er von sich aus an, und Bert bekommt überall sein Viertel)

  const second = await s.dummy(6, 0, HUSK);
  equal(await gains(async () => {
    hurt(second, 1, cora);
    await wait(12);
    hurt(second, 100000, anna);
  }), [full, 0, full], "beide schlagen zu: Der letzte Schlag und der erste zählen gleich");

  const third = await s.dummy(6, 0, HUSK);
  equal(await gains(async () => {
    hurt(third, 1, anna);
    await wait(130);
    strike(third, cow);
  }), [full, 0, 0], "nach sechseinhalb Sekunden fällt ihn eine fremde Wache");

  // (der Wolf kommt erst jetzt: Auch er griffe sonst von sich aus an)
  const fourth = await s.dummy(6, 0, HUSK), wolf = dimension.spawnEntity("minecraft:wolf", { x: at.x - 8, y: at.y, z: at.z - 8 });
  wolf.getComponent("minecraft:tameable").tame(bert);
  await wait(2);
  equal(await gains(async () => {
    wolf.isValid && fourth.applyDamage(1, { cause: "entityAttack", damagingEntity: wolf });
    await wait(12);
    hurt(fourth, 1, anna);
    await wait(12);
    strike(fourth);
  }), [full, share, 0], "getroffen, dann verbrannt; Berts Wolf hat mitgekämpft");
  wolf.remove();

  const fifth = await s.dummy(6, 0, HUSK), causes = [], listen = world.afterEvents.entityDie.subscribe(({ damageSource }) => causes.push(damageSource.cause));
  equal(await gains(async () => {
    hurt(fifth, 1, anna);
    await wait(12);
    fifth.runCommand("kill @s");
  }), [0, 0, 0], "was /kill holt, hat niemand besiegt");
  world.afterEvents.entityDie.unsubscribe(listen);
  console.warn(`[KAW] MESSUNG /kill nennt als Ursache: ${causes}`);

  // Der Zauberstab lernt mit; wer nur zusah oder den Gegner nie mit dem Stab traf, bekommt dafür nichts
  s.bag.setItem(0, withSpells({}, 0));
  anna.selectedSlotIndex = 0;
  await wait(6);
  const sixth = await s.dummy(6, 0, HUSK), before = staffXp(s.bag.getItem(0));
  hurt(sixth, 1, anna, "magic");
  await wait(12);
  strike(sixth, cow);
  await wait(4);
  equal(staffXp(s.bag.getItem(0)) - before, LEARNS.hit + LEARNS.kill, "Zauberstab: der Treffer und der Tod durch die Wache");

  // Jagden: Jeder, der mitkämpfte, zählt einen – auch Freunde nur einmal, und ihre halbe Erfahrung kommt nicht noch dazu
  const quest = roll(TEMPLATES.find(entry => entry.target === "undead"));
  for (const me of [anna, bert]) {
    log(me).offers = [{ ...quest, amount: 9, progress: 0 }];
    ok(takeQuest(me, log(me).offers[0]), `${me.name} nimmt die Jagd an`);
  }
  const hunts = () => [anna, bert].map(me => log(me).active[0]?.progress);
  const seventh = await s.dummy(6, 0, HUSK);
  hurt(seventh, 1, anna);
  await wait(12);
  strike(seventh, cow);
  await wait(4);
  equal(hunts(), [1, 0], "Jagden, wenn eine fremde Wache den letzten Schlag setzt");
  answers(bert, []);
  invite(anna, bert);
  await wait(6);
  ok(join(bert, anna.id).ok, "Bert kommt in die Gruppe");
  const eighth = await s.dummy(6, 0, HUSK);
  equal(await gains(async () => {
    hurt(eighth, 1, bert);
    await wait(12);
    hurt(eighth, 100000, anna);
  }), [full, full, 0], "Freunde, die beide zuschlagen: jeder die ganze Erfahrung, keine halbe dazu");
  equal(hunts(), [2, 1], "… und jedem zählt die Jagd einmal");
  const ninth = await s.dummy(6, 0, HUSK);
  equal(await gains(async () => {
    hurt(ninth, 1, anna);
    await wait(12);
    strike(ninth, cow);
  }), [full, Math.max(1, Math.round(full / 2)), 0], "Anna kämpft, eine fremde Wache schlägt zu, Bert steht dabei: die Hälfte für ihn");
  equal(hunts(), [3, 2], "… und ihre Jagd zählt für beide");
  resetGroups();
  if (cow.isValid) cow.remove();
  await s.reset();
}, { seconds: 90 });

// Was Minecraft selbst tut, wenn nach dem Treffer eines Spielers ein anderer den Gegner fällt: Kugeln und die Beute, die es nur für Spieler gibt. (Riesenschildkröten: Sie wehren sich nicht,
// laufen kaum und lassen in 35 von 100 Fällen eine Hornplatte fallen, wenn ein Spieler kämpfte)
probe("mitgekaempft_beute", async t => {
  const { ok, equal, dimension, at, wait } = t, { s, men: [anna], cow, strike } = await scene(t), report = [], found = {};
  const TURTLE = "kingdomsatwar:giant_turtle", PACK = 12, SCUTE = "minecraft:turtle_scute";
  // Kugeln und Platten zählen, wenn sie erscheinen (Spieler ziehen sie an sich). `early`: im selben Tick, in dem das Wesen starb – das sind unsere, das Spiel legt seine erst danach hin
  let died = 0;
  const seen = {}, spawns = world.afterEvents.entitySpawn.subscribe(({ entity }) => {
    if (!entity.isValid) return;
    const what = entity.typeId === "minecraft:xp_orb" ? "" : entity.typeId === "minecraft:item" && entity.getComponent("minecraft:item").itemStack.typeId === SCUTE ? "Plate" : undefined;
    if (what !== undefined) seen[(system.currentTick === died ? "early" : "later") + what]++;
  });
  const near = type => dimension.getEntities({ type, location: s.spot(6), maxDistance: 20 });
  for (const [name, pause, killer, own] of [["Anna selbst", 12, () => anna], ["eine Wache nach 0,6 s", 12, () => cow], ["4,5 s", 90, () => cow], ["6,5 s", 130, () => cow], ["10 s", 200, () => cow], ["15 s", 300, () => cow],
    ["30 s", 600, () => cow], ["55 s", 1100, () => cow], ["85 s", 1700, () => cow], ["eine Wache, Anna traf nie", 12, () => cow, false]]) {
    Object.assign(seen, { early: 0, later: 0, earlyPlate: 0, laterPlate: 0 });
    const pack = Array.from({ length: PACK }, (_, k) => {
      const one = dimension.spawnEntity(TURTLE, s.spot(4 + (k % 3) * 3, (k % 4) * 3 - 4));
      one.addEffect("slowness", 9999, { amplifier: 9, showParticles: false });
      return one;
    });
    await wait(4);
    if (own !== false) for (const one of pack) if (one.isValid) hurt(one, 1, anna);
    await wait(pause);
    const left = pack.filter(one => one.isValid);
    died = system.currentTick;
    for (const one of left) strike(one, killer());
    await wait(33);
    ["minecraft:xp_orb", "minecraft:item"].forEach(type => near(type).forEach(e => e.remove()));
    for (const one of pack) if (one.isValid) one.remove();
    found[name] = { ...seen };
    report.push(`${name}: ${left.length} gefallen, Kugeln ${seen.early}/${seen.later}, Platten ${seen.earlyPlate}/${seen.laterPlate}`);
  }
  world.afterEvents.entitySpawn.unsubscribe(spawns);
  console.warn(`[KAW] MESSUNG je ${PACK} Schildkröten, vorher von Anna getroffen (von uns/vom Spiel hingelegt) – es fällt sie … ${report.join(" | ")}`);
  for (const [name, one] of Object.entries(found)) {
    if (name.includes("nie")) equal(Object.values(one), [0, 0, 0, 0], "Kugeln oder Platten, obwohl kein Spieler kämpfte");
    else {
      ok(!!one.early !== !!one.later, `${name}: Kugeln genau einmal, von uns oder vom Spiel (${one.early}/${one.later})`);
      // (Dass von zwölf keine eine fallen lässt, kommt in einem von hundertfünfundsiebzig Fällen vor: Rot ist nur, was doppelt käme)
      ok(!(one.earlyPlate && one.laterPlate), `${name}: Hornplatten von uns und vom Spiel (${one.earlyPlate}/${one.laterPlate})`);
    }
  }
  await s.reset();
}, { seconds: 330 });
