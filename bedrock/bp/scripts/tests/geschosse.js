// Was die Bosse werfen: Jede Art hat ihre eigene Gestalt (tools/kaw/bossshots.py), und ihr Wesen kennt sie. Früher sah alles aus wie die Eislanze.
import { system, world } from "@minecraft/server";
import { KINDS, shoot as cast } from "../boss/core/index.js";
import { LOOKS } from "../data/looks.js";
import { shoot } from "../mobs/shots.js";
import { probe } from "./lib/probe.js";

const ID = "kingdomsatwar:boss_projectile", LOOK = "kingdomsatwar:look";

// Jedes Geschoss, das ankommt, wirkt auch – gleich, in welchem Tick es einschlägt und ob sein Ziel steht, ihm entgegenläuft oder gerade versetzt wird.
probe("geschosse_treffen", async ({ ok, equal, player, dimension, at, wait }) => {
  const spot = { x: at.x + 6.5, y: at.y, z: at.z + 0.5 }, { me, act } = await player({ at: spot }), from = { x: at.x - 1.5, y: at.y + 1.2, z: at.z + 0.5 }, MANY = 12;
  me.addEffect("resistance", 2000, { amplifier: 4, showParticles: false });
  const thrower = dimension.spawnEntity("minecraft:pig", { x: at.x - 4.5, y: at.y, z: at.z + 0.5 });
  await wait(5);
  const body = () => ({ x: me.location.x, y: me.location.y + 0.9, z: me.location.z });
  const told = [];
  for (const [how, walks, moves] of [["steht", false, false], ["läuft ihnen entgegen", true, false], ["wird jeden Tick versetzt", false, true]]) {
    let ends = 0, hits = 0, met = 0;
    const odd = [0, 0], { id } = me, sub = world.afterEvents.projectileHitEntity.subscribe(event => {
      if (event.getEntityHit()?.entity?.id === id) met++, odd[system.currentTick % 2]++;
    });
    for (let i = 0; i < MANY; i++) {
      me.teleport(spot, { rotation: { x: 0, y: 90 } });
      if (walks) act("walk", 0, 1, 1);
      shoot(thrower, "ROCK", from, { x: 0.9, y: 0.08, z: 0 }, 0, { hit: () => void hits++, end: () => void ends++ });
      for (let k = 0; k < 13 + i % 2; k++) {                       // (mal in geraden, mal in ungeraden Ticks)
        if (moves) me.teleport(spot);
        await wait(1);
      }
      if (walks) act("stop");
    }
    await wait(10);
    world.afterEvents.projectileHitEntity.unsubscribe(sub);
    told.push(`${how}: das Spiel meldet ${met} (gerade ${odd[0]}, ungerade ${odd[1]}), ${hits} wirken, ${ends} Einschläge`);
    ok(met >= MANY - 1 && hits === met && ends >= met, `Geschosse der Monster, er ${told[told.length - 1]} von ${MANY}`);
  }
  // die der Bosse: Sie zerplatzen an ihm, nicht davor
  const far = [], boss = { power: 1, dimension, entity: thrower, get valid() { return thrower.isValid; }, def: {}, foes: { all: () => [me], is: e => e.id === me.id }, join() {}, push() {}, color: 0xffffff };
  for (let i = 0; i < MANY; i++) {
    me.teleport(spot);
    cast(boss, "ice_spear", from, { x: 1, y: 0, z: 0 }, 1.4, 1, { done: p => { const b = body(); far.push(Math.hypot(p.x - b.x, p.y - b.y, p.z - b.z)); } });
    await wait(7 + i % 2);
  }
  await wait(20);
  console.warn(`[KAW] Geschosse: Monster, er ${told.join(" | ")}; Bosse ${far.length} von ${MANY}, von seiner Mitte ${far.map(d => d.toFixed(1)).join(" ")}`);
  equal(far.length, MANY, "Geschosse der Bosse: Einschläge");
  ok(far.every(d => d < 1.1), `Geschosse der Bosse zerplatzen zu weit vor ihm: ${far.map(d => d.toFixed(1)).join(" ")}`);
  thrower.remove();
}, { seconds: 90 });

probe("geschosse_gestalt", async ({ ok, equal, player, dimension, at, wait }) => {
  await player();
  const plain = Object.entries(KINDS).filter(([, kind]) => !kind.entity);
  equal(plain.map(([, kind]) => kind.look).sort((a, b) => a - b), [...plain.keys()], "jede Art hat eine eigene Nummer");
  const wrong = [];
  for (const [name, { entity = ID, look }] of Object.entries(KINDS)) {
    const number = typeof look === "number" ? look : LOOKS[entity.split(":")[1]]?.findIndex(keys => keys.includes(look ?? name)) ?? 0;
    if (number < 0) {
      if (look !== undefined) wrong.push(`${name}: ${look} fehlt an ${entity}`);
      continue;
    }
    try {
      const shot = dimension.spawnEntity(entity, { x: at.x + 0.5, y: at.y + 2, z: at.z + 0.5 });
      if (number) shot.setProperty(LOOK, number);
      await wait(1);
      if (shot.isValid && number && shot.getProperty(LOOK) !== number) wrong.push(`${name}: ${shot.getProperty(LOOK)} statt ${number}`);
      if (shot.isValid) shot.remove();
    } catch (error) {
      wrong.push(`${name}: ${error}`);
    }
  }
  ok(!wrong.length, wrong.join("; "));
}, { seconds: 40 });
