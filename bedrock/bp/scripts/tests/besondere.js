// Proben für die besonderen Wesen und die Monster der Dungeons: Jede eigene Kunst wird einmal ausgelöst – sie muss tun, was sie soll, wenn man stehen
// bleibt, und danebengehen, wenn man ausweicht. Dazu die Eigenheiten: Basilisk und Schild, Zentauren und ihre Freunde, Kobolde und ihr Sack.
import { ItemStack, world } from "@minecraft/server";
import { isTame, owns } from "../companions/bond.js";
import { mountOf, mountUp } from "../companions/ride.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { level } from "../core/effects.js";
import { marked } from "../core/screen.js";
import { fightOf } from "../mobs/fight.js";
import { stoneOf } from "../mobs/stone.js";
import { dealing, might } from "../mobs/strike.js";
import { digUp } from "../mobs/beasts/kobold.js";
import { probe } from "./lib/probe.js";

/** Ausweichen zur Seite – bei Sätzen und Sprüngen erst nach dem Absprung */
const LANES = 5, SIDE = { side: -2.6 }, LATE = { side: -2.6, when: 1 };
/** Schaden ist hier die Zahl aus Java vor Härte und Schwierigkeit; m: Vielfaches des eigenen Hiebs, plus: Hieb und so viel mehr. */
const m = factor => ({ m: factor }), plus = more => ({ plus: more });
/** Wirkung statt Schaden: am Spieler, am Wesen selbst, oder eine eigene Prüfung */
const on = (...effects) => ({ effects }), self = (...effects) => ({ self: effects }), does = check => ({ check });
const nearer = (from, to) => does(({ mob, me }) => Math.hypot(mob.location.x - me.location.x, mob.location.z - me.location.z) >= from && Math.hypot(mob.location.x - me.location.x, mob.location.z - me.location.z) <= to);

/** Frost und Funken: In Java nennt dieser Schaden niemanden, darum wächst er weder mit „Schwer“ noch mit der Härte. */
const FREE = { frost_breath: "freezing", shell_up: "freezing", spark_burst: "lightning" };

/** Hängt er in einem Netz? Er steht in den Bahnen genau auf einer Blockgrenze: Es zählt jeder Block, den er berührt, nicht nur der unter seinem Mittelpunkt. */
const webbed = (dimension, { x, y, z }) => [-0.25, 0.25].some(dx => [-0.25, 0.25].some(dz => dimension.getBlock({ x: x + dx, y: y + 0.1, z: z + dz })?.typeId === "minecraft:web"));
/** Wesen -> Kunst -> [Abstand, was geschehen muss, wie man ausweicht ({ step, side, when, jump }); ohne: gar nicht] */
const CASES = {
  werewolf: { howl: [8, self("speed", "strength")], pounce: [6, m(9 / 7), LATE] },
  mire_shambler: { throwing: [8, 5, { ...SIDE, when: 1 }], grasp: [2.6, 2.5, { step: 6, when: 2 }] },
  ember_wyrm: { surface: [5, m(1), { step: 6, when: 4 }] },
  ash_wraith: { slash: [2.2, m(1), { step: 5 }], cloud: [5, on("blindness", "slowness"), { step: 7, when: 0 }], bolt: [8, 5, { ...SIDE, when: 0 }] },
  night_ram: { charge: [8, m(9 / 7), SIDE], stomp: [2.4, 5, { step: 5 }] },
  soul_heron: { stab: [3, m(1), { step: 5 }], buffet: [2.2, 3, { step: 5 }], flight: [9, m(11 / 8)] },
  rift_hound: { howl: [8, on("darkness")], phase: [8, m(1)] },
  chorus_maw: { bite: [2.2, m(8 / 6), { step: 4 }], lash_left: [4, m(1), { step: 4 }], lash_right: [4, m(1)], spit: [8, 3, { ...SIDE, when: 1 }] },
  distortling: { blink: [8, nearer(0, 4)] },
  shard_warden: { slam: [2.6, m(0.85), { step: 6 }], volley: [9, 6] },
  void_maw: { bite: [2.2, m(1), { step: 4 }], inhale: [6, m(1), { step: 7, when: 4 }] },
  lindworm: { tail: [3, 6, { step: 5 }] },
  yeti: { roar: [8, does(() => true)], ice: [11, 7, { step: 4, when: 19 }] },
  thorn_wight: { volley: [9, 4, { ...SIDE, when: 0 }] },
  bandit: { knife: [8, 4, { ...SIDE, when: 0 }] },
  pirate: { knife: [9, 4] },
  grave_warden: { shield_bash: [2.2, 4, { step: 4 }], grave_call: [3, on("slowness"), { step: 6 }] },
  crypt_crawler: { pounce: [5, 6, LATE] },
  bone_caller: { bone_volley: [9, 4, { side: -3, when: 0 }], raise_bones: [8, does(({ near }) => near("minecraft:skeleton").length === 2)], blink: [3, nearer(5, 14)] },
  wailing_spirit: { wail: [6, on("darkness", "slowness", "weakness"), { step: 7 }], drain: [2.2, 4, { step: 4 }] },
  slag_golem: { ground_slam: [3, 8, { step: 6 }], magma_lob: [9, 6, { step: 4, when: 1 }] },
  spark_imp: { spark: [8, 3, { ...SIDE, when: 0 }], hop_back: [2, nearer(3, 12)] },
  hammer_thrall: { armor_breaker: [3, 11, { step: 5 }] },
  soot_wing: { dive: [7, 5, LATE] },
  frost_spirit: { ice_shards: [8, 3, { side: -3, when: 0 }], frost_breath: [3.5, 1.5, { step: 7 }] },
  ice_spider: { frost_web: [8, 2, { step: 4, when: 1 }] },
  rime_wolf: { howl: [6, self("speed", "strength")], lunge: [5, plus(1), LATE] },
  frost_tortoise: { spike_volley: [8, 3], shell_up: [3, 5, { step: 6, when: 40 }] },
  shell_warrior: { lunge_thrust: [4, plus(1), LATE], shell_guard: [8, does(({ fight }) => fight.data !== undefined)], coral_spear: [11, 6, { ...SIDE, when: 1 }] },
  deep_eel: { shock: [3, 5, { step: 5 }], lunge: [4, plus(1), LATE] },
  coral_golem: { coral_burst: [9, 4, { step: 7, side: -3, when: 1 }], tide_slam: [3, 6, { step: 6 }] },
  silt_kraken: { ink: [7, 2, { ...SIDE, when: 1 }], tentacle_grab: [5, 3, { step: 7 }] },
  scarab: { leap: [6, nearer(0, 4)], swarm: [6, self("speed")] },
  sand_wraith: { sand_blast: [5, 3, { step: 7 }], dissolve: [7, nearer(1, 4)] },
  spiderling: { pounce: [5, nearer(0, 3.6)], brood: [6, self("speed")] },
  web_weaver: { web_spit: [8, 2, { step: 4, when: 1 }], web_trap: [6, does(({ me, dimension }) => webbed(dimension, me.location))] },
  spore_puffer: { spore_cloud: [2.4, on("nausea", "poison"), { step: 7 }], spore_burst: [2.2, 3, { step: 5 }] },
  shroom_walker: { cap_slam: [2.2, 6, { step: 5 }], root_grab: [6, 3, { step: 4 }] },
  clockwork_soldier: { spring_lunge: [5, plus(2), LATE], gear_spin: [2, 5, { step: 5 }], run_down: [6, does(() => true)] },
  gear_roller: { roll_charge: [7, 6, LATE], spark_burst: [2.2, 4, { step: 5 }] },
};

let log = [], calm = false;
onDamage("Probe besondere Wesen: nur Künste", 0, hit => {
  if (calm && hit.attacker && hit.target.typeId === "minecraft:player" && !dealing()) hit.cancel = true;
});
afterDamage("Probe besondere Wesen", hit => log.push({ to: hit.target.id, amount: hit.amount, cause: hit.cause, by: hit.attacker?.id, health: hit.health }));
const round = v => Math.round(v * 100) / 100;
const SHOTS = "throwing bolt spit volley ice knife bone_volley magma_lob spark ice_shards frost_web spike_volley coral_spear coral_burst ink web_spit".split(" ");

probe("Künste der besonderen Wesen", async ({ ok, player, dimension, at, wait }) => {
  const queue = Object.entries(CASES).flatMap(([name, arts]) => Object.entries(arts).map(([art, rest]) => [name, art, ...rest])), lines = [];
  for (let i = 1; i < LANES; i++) dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 17 + i * 7} ${at.x + 16} ${at.y + 6} ${at.z - 17 + i * 7} glass`);
  calm = true;
  const time = world.getTimeOfDay();
  world.setTimeOfDay(18000);
  dimension.setWeather("Clear");
  async function lane(i) {
    const spot = { x: at.x - 8.5, y: at.y, z: at.z - 12.5 + i * 7 - (i ? 0.5 : 0) };
    const { me, act } = await player({ name: `Kunst${i}`, at: spot });
    me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
    await wait(2);
    const life = me.getComponent("minecraft:health");
    while (queue.length) {
      const [name, art, far, want, dodge] = queue.shift(), number = typeof want === "number" || want.m || want.plus;
      for (const aside of dodge ? [false, true] : [false]) {
        for (const e of me.getEffects()) if (!e.typeId.endsWith("health_boost")) me.removeEffect(e.typeId);
        life.resetToMaxValue();
        me.extinguishFire(false);
        // Was ihn eben noch fortschleuderte, muss erst zur Ruhe kommen
        for (let n = 0, last = me.location; n < 40; n += 2) {
          me.teleport(spot, { rotation: { x: 0, y: -90 } });
          await wait(2);
          last = me.location;
          if (Math.hypot(last.x - spot.x, last.z - spot.z) < 0.04 && me.isOnGround) break;
        }
        const mob = dimension.spawnEntity(`kingdomsatwar:${name}`, { x: spot.x + far, y: spot.y, z: spot.z });
        await wait(1);
        const fight = fightOf(mob);
        if (!ok(!!fight?.beast.arts?.[art], `${name} kennt die Kunst ${art} nicht`)) break;
        // was er sonst noch könnte, bleibt aus – auch in den ersten Augenblicken
        for (const other of Object.keys(fight.beast.arts)) fight.next[other] = Infinity;
        fight.stop(true);
        for (const other of Object.keys(fight.beast.arts)) fight.next[other] = Infinity;
        fight.setStyle({ temper: null, move: null, tempo: 1 });
        await wait(5);
        me.teleport(spot, { rotation: { x: 0, y: -90 } });
        mob.teleport({ x: spot.x + far, y: spot.y, z: spot.z }, { rotation: { x: 0, y: 90 } });
        await wait(1);
        log = log.filter(h => h.to !== me.id);
        const own = mob.id, power = might(mob), step = dodge?.step ?? 0, side = dodge?.side ?? 0, when = dodge?.when ?? -1, before = life.currentValue;
        let ticks = 0, moved = false, seen = new Set(), marks = new Set();
        fight.start(fight.beast.arts[art], me);
        while (mob.isValid && fight.phase !== "idle" && ticks < 170) {
          await wait(1);
          ticks++;
          for (const e of me.getEffects()) seen.add(e.typeId.slice(10));
          for (const e of mob.isValid ? mob.getEffects() : []) marks.add(e.typeId.slice(10));
          if (aside && !moved && (when < 0 ? fight.phase === "act" || fight.windup - fight.t <= 1 : fight.phase === "recover" || fight.phase === "act" && fight.t > when)) {
            moved = true;
            if (dodge.jump) act("jump");
            else me.teleport({ x: spot.x - Math.min(step, 7), y: spot.y, z: spot.z + side });
            for (const e of me.getEffects()) if (!e.typeId.endsWith("health_boost")) me.removeEffect(e.typeId);
            seen = new Set();
          }
        }
        for (let n = SHOTS.includes(art) ? 26 : 4; n > 0; n -= 2) {
          await wait(2);
          for (const e of me.getEffects()) seen.add(e.typeId.slice(10));
        }
        const hits = log.filter(h => h.to === me.id && (FREE[art] ? !h.by && h.cause === FREE[art] : h.by === own)), first = hits[0]?.amount ?? 0;
        const near = type => dimension.getEntities({ type, location: spot, maxDistance: 20 }).filter(e => Math.abs(e.location.z - spot.z) < 3.4);
        let good, told = "";
        if (number) {
          const base = typeof want === "number" ? want : want.m ? want.m * power : power + want.plus;
          good = aside ? first === 0 : first >= base * 0.95 && first <= base * (FREE[art] ? 1.05 : 2.45);
          told = `Treffer ${hits.map(h => `${round(h.amount)}${h.cause === "entityAttack" ? "" : ` ${h.cause}`}`).join(", ") || "keiner"} (Java ${round(base)}), am Ende (Spieler ${round(Math.hypot(me.location.x - spot.x, me.location.z - spot.z))} verschoben) ${mob.isValid ? round(Math.hypot(mob.location.x - me.location.x, mob.location.y - me.location.y, mob.location.z - me.location.z)) : "–"}`;
        } else if (want.effects) good = want.effects.every(e => aside ? !seen.has(e) : seen.has(e)), (told = [...seen].join(" "));
        else if (want.self) good = want.self.every(e => marks.has(e)), (told = [...marks].join(" "));
        else good = !!want.check({ mob, me, dimension, near, fight }), (told = mob.isValid ? `am Ende ${round(Math.hypot(mob.location.x - me.location.x, mob.location.z - me.location.z))} entfernt` : "fort");
        lines.push(`${name}.${art}${aside ? " (ausgewichen)" : ""}: ${ticks} T, ${told}, verlor ${round(before - life.currentValue)}`);
        ok(ticks < 170, `${name}.${art} endet nicht`);
        ok(good, `${name}.${art}${aside ? " ausgewichen" : ""}: ${told}`);
        if (mob.isValid) mob.remove();
        for (const type of ["kingdomsatwar:monster_shot", "minecraft:skeleton"]) for (const e of near(type)) e.remove();
        for (let dx = -2; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) for (let dy = 0; dy < 2; dy++) {
          const block = dimension.getBlock({ x: spot.x + dx, y: spot.y + dy, z: spot.z + dz });
          // (auch Feuer: Ein Magmawurf, dem er auswich, zündet seinen Platz an, und das brennt noch viele Künste lang – in ein Feuer setzt niemand ein Netz)
          if (/:(web|fire)$/.test(block?.typeId ?? "")) block.setType("minecraft:air");
        }
        await wait(2);
      }
    }
  }
  await Promise.all(Array.from({ length: LANES }, (_, i) => lane(i)));
  calm = false;
  world.setTimeOfDay(time);
  for (const line of lines) console.warn(`[KAW] WESEN ${line}`);
}, { seconds: 170 });

probe("Eigenheiten der besonderen Wesen", async ({ ok, equal, player, dimension, at, wait }) => {
  const time = world.getTimeOfDay(), spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  world.setTimeOfDay(18000);
  const { me, act } = await player({ at: spot }), life = me.getComponent("minecraft:health"), gear = me.getComponent("minecraft:equippable");
  me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
  await wait(2);
  life.resetToMaxValue();
  const summon = (name, dx, dz = 0) => dimension.spawnEntity(`kingdomsatwar:${name}`, { x: spot.x + dx, y: spot.y, z: spot.z + dz });
  const until = async (test, ticks, step = 2) => {
    for (let t = 0; t < ticks; t += step) {
      if (test()) return t || 1;
      await wait(step);
    }
    return test() ? ticks : 0;
  };

  // --- Basilisk: Sein Blick versteinert, ein Schild wirft ihn zurück
  let mob = summon("basilisk", 8);
  me.teleport(spot, { facingLocation: { ...mob.location, y: mob.location.y + 1.2 } });
  await wait(4);
  let fight = fightOf(mob);
  fight.start(fight.beast.arts.stare, me);
  await until(() => stoneOf(me) >= 50, 60);
  ok(level(me, "petrifying") >= 1, `Versteinerung: Stein ${stoneOf(me)}, Stufe ${level(me, "petrifying")}`);
  ok(/^s0[4-9]/.test(marked(me, "kaw:stein")), `der Stein wächst vor seinen Augen: ${marked(me, "kaw:stein")}`);
  ok(await until(() => level(me, "petrified") > 0, 80), `ganz zu Stein: ${stoneOf(me)}`);
  equal(marked(me, "kaw:stein"), "s1000", "ganz zu Stein: der Schleier");
  fight.stop(true);
  ok(await until(() => !level(me, "petrified"), 80), "der Stein löst sich");
  ok(await until(() => marked(me, "kaw:stein") !== "s1000", 20), `auch vor den Augen: ${marked(me, "kaw:stein")}`);
  // (auch der Buckler ist ein Schild)
  gear.setEquipment("Offhand", new ItemStack("kingdomsatwar:steel_buckler"));
  me.teleport(spot, { facingLocation: { ...mob.location, y: mob.location.y + 1.2 } });
  await act("sneak", true);
  await wait(4);
  fight.start(fight.beast.arts.stare, me);
  ok(await until(() => fight.b !== undefined, 60), `der Schild wirft den Blick zurück (${fight.n}, Stein ${stoneOf(me)})`);
  const held = gear.getEquipment("Offhand"), dents = held?.getComponent("minecraft:durability")?.damage;
  ok(dents > 0, `und nutzt sich dabei ab (${held?.typeId}: ${dents})`);
  await act("sneak", false);
  gear.setEquipment("Offhand", undefined);
  mob.remove();
  ok(await until(() => marked(me, "kaw:stein") === undefined, 400), `ohne seinen Blick bröckelt auch der Rest: ${marked(me, "kaw:stein")}`);

  // --- Panzer und Schilde: Treffer während der Kunst
  mob = summon("frost_tortoise", 2.4);
  await wait(4);
  fight = fightOf(mob);
  fight.start(fight.beast.arts.shell_up, me);
  await wait(12);
  log = [];
  // (hat ihn eben etwas anderes verletzt, prallt der Dorn an seiner Schonfrist ab: dann noch einmal)
  for (let i = 0; i < 3 && !log.some(h => h.to === me.id && h.cause === "thorns"); i++) {
    const { x, y, z } = mob.location;
    me.teleport({ x: x + 2, y, z });                                              // (weiter als vier Blöcke fort sticht ihn nichts)
    await wait(1);
    mob.applyDamage(8, { damagingEntity: me, cause: "entityAttack" });
    await until(() => log.some(h => h.to === me.id && h.cause === "thorns"), 12);
  }
  ok(log.some(h => h.to === mob.id && h.amount < 3) && log.some(h => h.to === me.id && h.cause === "thorns"), `Frostpanzer: ${log.map(h => `${round(h.amount)} ${h.cause}`).join(", ")}`);
  mob.remove();
  for (const [name, art] of [["grave_warden"], ["shell_warrior", "shell_guard"]]) {
    mob = summon(name, 7);
    await wait(4);
    fight = fightOf(mob);
    fight.stop(true);
    if (art) fight.start(fight.beast.arts[art], me);
    await wait(6);
    mob.setRotation({ x: 0, y: 90 });
    log = [];
    const arrow = dimension.spawnEntity("minecraft:arrow", { x: mob.location.x - 1.6, y: mob.location.y + 1.2, z: mob.location.z });
    arrow.getComponent("minecraft:projectile").owner = me;
    arrow.getComponent("minecraft:projectile").shoot({ x: 1.6, y: 0, z: 0 });
    await wait(6);
    ok(!log.some(h => h.to === mob.id), `${name} wehrt den Pfeil von vorn ab`);
    mob.remove();
  }

  // --- Zentauren jagen Monster, nie Menschen; eine goldene Karotte macht Freunde
  const zombie = dimension.spawnEntity("minecraft:zombie", { x: spot.x + 9, y: spot.y, z: spot.z });
  zombie.addEffect("fire_resistance", 2000);
  const band = [summon("centaur", -4, 4), summon("centaur", -5, 1)];
  log = [];
  // (gefragt ist, wen sie jagen: Ein Pfeil, der den Zombie neben ihm verfehlt, trifft wie in Java auch einen Menschen in der Schusslinie)
  const hunted = new Set(), aim = () => band.forEach(c => c.isValid && fightOf(c)?.target?.isValid && hunted.add(fightOf(c).target.id));
  ok(await until(() => (aim(), log.some(h => h.to === zombie.id && band.some(c => c.id === h.by))), 200, 4), "ein Zentaur schießt auf den Untoten");
  if (zombie.isValid) zombie.remove();
  for (let i = 0; i < 10; i++) aim(), await wait(2);
  ok(hunted.has(zombie.id) && !hunted.has(me.id), `Zentauren jagen den Untoten, nie den Menschen (${hunted.size} Ziele)`);
  gear.setEquipment("Mainhand", new ItemStack("minecraft:golden_carrot", 2));
  const near = band.find(c => c.isValid);
  me.teleport({ x: near.location.x - 1.6, y: spot.y, z: near.location.z }, { facingLocation: { ...near.location, y: near.location.y + 1 } });
  await wait(2);
  await act("interact", near.id);
  await wait(4);
  ok((near.getDynamicProperty("kaw:friends") ?? "").includes(me.id), "Freund der Steppe");
  gear.setEquipment("Mainhand", undefined);
  for (const c of band) if (c.isValid) c.remove();

  // --- Sternenrochen: Mit Leerenblüten gezähmt trägt er seinen Freund
  const ray = summon("star_ray", 3);
  gear.setEquipment("Mainhand", new ItemStack("kingdomsatwar:void_bloom", 60));
  for (let n = 0; n < 40 && !isTame(ray); n++) {
    ray.clearVelocity();
    ray.teleport({ x: spot.x + 2.5, y: spot.y + 0.5, z: spot.z });
    me.teleport(spot, { facingLocation: ray.location });
    await act("interactEntity", ray.id);
    await wait(5);
  }
  ok(isTame(ray) && owns(me, ray), `Sternenrochen gezähmt (${60 - (gear.getEquipment("Mainhand")?.amount ?? 0)} Blüten)`);
  gear.setEquipment("Mainhand", undefined);
  await wait(4);
  const sits = mountUp(ray, me);
  await wait(14);
  ok(mountOf(ray)?.rider?.id === me.id && mountOf(ray).air, `sein Freund reitet auf ihm, gleich in der Luft (sitzt: ${sits}, in der Luft: ${mountOf(ray)?.air}, Höhe ${round(ray.location.y - spot.y)})`);
  ray.remove();
  await wait(4);

  // --- Kobold: nimmt die Fackel, greift in die Tasche, lässt im Tod alles fallen
  me.teleport({ x: spot.x - 14, y: spot.y, z: spot.z }, { rotation: { x: 0, y: 90 } });
  const torch = dimension.getBlock({ x: at.x + 8, y: at.y, z: at.z });
  torch.setType("minecraft:torch");
  mob = digUp(dimension, { x: spot.x + 4, y: spot.y, z: spot.z });
  const sack = () => mob.isValid && mob.getDynamicProperty("kaw:sack") || "";
  ok(await until(() => sack().includes("torch"), 360, 4), "der Kobold stiehlt die Fackel");
  ok(torch.typeId === "minecraft:air", "die Fackel ist fort");
  if (mob.isValid) mob.kill();
  await wait(4);
  ok(dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 24 }).some(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:torch"), "im Tod gibt er sie zurück");
  const bag = me.getComponent("minecraft:inventory").container;
  bag.setItem(9, new ItemStack("minecraft:coal", 20));
  mob = summon("kobold", -9);
  me.teleport(spot, { rotation: { x: 0, y: -90 } });
  log = [];
  const took = await until(() => (bag.getItem(9)?.amount ?? 0) < 20, 500, 4);
  await wait(3);
  ok(took && log.some(h => h.to === me.id && h.by === mob.id), `der Kobold greift in die Tasche (${took} T) und zwickt`);
  if (mob.isValid) mob.remove();
  for (const e of dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 24 })) e.remove();
  world.setTimeOfDay(time);
}, { seconds: 120 });
