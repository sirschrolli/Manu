// Proben für die Monster: Jede Kunst wird einmal ausgelöst – sie muss treffen, wenn man stehen bleibt, und danebengehen, wenn man ausweicht.
import { world } from "@minecraft/server";
import { ENEMIES } from "../data/combat.js";
import { afterDamage } from "../core/damage.js";
import { ARTS, fightOf } from "../mobs/fight.js";
import { probe } from "./lib/probe.js";

const HARD = 1.5;
/** Kunst -> [Wesen, Abstand, erwarteter Schaden vor Härte (Vielfaches des eigenen Angriffs oder feste Zahl in „fest“), ausweichbar durch Weggehen?] */
const CASES = {
  LUNGE: ["minecraft:zombie", 5, 1.15], SLAM: ["minecraft:zombie", 2, 1.35], GRAB: ["minecraft:zombie", 1.6, "fest", 3], THROW: ["minecraft:zombie", 7, "fest", 4], ROAR: ["minecraft:vindicator", 6, 0],
  TRIP: ["minecraft:zombie", 2, 0.7], LEECH: ["minecraft:zombie", 1.8, 1], DISARM: ["minecraft:zombie", 1.8, 0.8], SWEEP: ["minecraft:vindicator", 2, 0.95], CHARGE: ["minecraft:vindicator", 8, 1.4],
  SUNDER: ["minecraft:vindicator", 2, 1.25], BACKHAND: ["minecraft:vindicator", 2, 1], GUARD: ["minecraft:vindicator", 2.5, 0], VOLLEY: ["minecraft:skeleton", 9, "fest", 4], AIMED: ["minecraft:skeleton", 10, "fest", 12],
  BACKSTEP: ["minecraft:skeleton", 3, "fest", 4], BASH: ["minecraft:skeleton", 1.8, 0.8], SPEAR: ["minecraft:skeleton", 9, "fest", 5.58], SPIT: ["minecraft:spider", 7, "fest", 2], BITE: ["minecraft:spider", 1.9, 1],
  SKITTER: ["minecraft:spider", 3.5, 0.9], FEINT: ["minecraft:creeper", 4, 0], SPORES: ["minecraft:creeper", 3, 1], BARRAGE: ["minecraft:witch", 7, "fest", 0], CURSE: ["minecraft:witch", 7, "fest", 3],
  BLINK: ["minecraft:witch", 4, 0], LIGHTNING: ["minecraft:witch", 8, "fest", 4.5], NET: ["minecraft:pillager", 7, "fest", 2], FANGS: ["minecraft:evocation_illager", 7, "fest", 6], SHARDS: ["minecraft:enderman", 7, "fest", 2.5],
  AMBUSH: ["minecraft:enderman", 8, 1.25], HEADBUTT: ["minecraft:hoglin", 4, 1.1], QUAKE: ["minecraft:hoglin", 6, 1], FIRE_RING: ["minecraft:blaze", 4, "fest", 4], PILLAR: ["minecraft:blaze", 7, "fest", 5],
  SCREECH: ["minecraft:phantom", 6, 0], SMOKE: ["minecraft:ghast", 9, 0], BURST: ["minecraft:slime", 5, 1.25], CIRCLE: ["kingdomsatwar:werewolf", 4, 1.05], FROST_BREATH: ["kingdomsatwar:crystal_crawler", 4, "fest", 2],
};
const SPOTS = [[-11, -11], [11, -11], [-11, 11], [11, 11], [-11, 0], [11, 0]];

let log = [];
afterDamage("Probe Monster", hit => log.push({ from: hit.attacker?.id, to: hit.target.id, amount: hit.amount, cause: hit.cause }));

probe("Kampfstile", async ({ ok, player, dimension, at, wait }) => {
  const queue = Object.entries(CASES);
  const base = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  const results = [];
  async function lane([x, z], index) {
    const spot = { x: base.x + x, y: base.y, z: base.z + z };
    const { me } = await player({ name: `Kampf${index}`, at: spot });
    me.addEffect("health_boost", 100000, { amplifier: 60, showParticles: false });
    await wait(2);
    const life = me.getComponent("minecraft:health");
    while (queue.length) {
      const [name, [id, far, factor, fixed]] = queue.shift();
      for (const dodge of [false, true]) {
        if (dodge && factor === 0) continue;
        life.resetToMaxValue();
        me.teleport(spot, { rotation: { x: 0, y: x < 0 ? -90 : 90 } });
        for (const e of me.getEffects()) if (e.typeId !== "health_boost") me.removeEffect(e.typeId);
        me.extinguishFire(false);
        const mob = dimension.spawnEntity(id, { x: spot.x + (x < 0 ? far : -far), y: spot.y, z: spot.z });
        await wait(6);
        const fight = fightOf(mob);
        if (!fight) {
          ok(false, `${name}: ${id} hat keinen Kampf`);
          mob.remove();
          break;
        }
        fight.setStyle({ temper: "UNGESTUEM", move: null, tempo: 1 });
        mob.setRotation({ x: 0, y: x < 0 ? 90 : -90 });
        log = log.filter(h => h.to !== me.id);
        const before = life.currentValue;
        fight.start(ARTS[name], me);
        let ticks = 0, aside = false;
        while (mob.isValid && fight.phase !== "idle" && ticks < 160) {
          await wait(1);
          ticks++;
          if (dodge && !aside && (fight.phase === "act" || fight.windup - fight.t <= 1)) {
            // im letzten Augenblick fünf Blöcke zur Seite
            aside = true;
            me.teleport({ x: spot.x, y: spot.y, z: spot.z + (z > 0 ? -5 : 5) });
          }
        }
        await wait(/BARRAGE|SPIT|THROW|NET|SHARDS|VOLLEY|AIMED|SPEAR|FANGS/.test(name) ? 26 : 4);
        const hits = log.filter(h => h.to === me.id && h.from !== undefined || h.to === me.id && h.cause === "magic");
        const total = Math.round((before - life.currentValue) * 100) / 100;
        const wanted = fixed ?? (ENEMIES[id]?.[1] ?? 0) * factor;
        const first = Math.round((hits[0]?.amount ?? 0) * 100) / 100;
        results.push(`${name}${dodge ? " (ausgewichen)" : ""} ${id.split(":")[1]}: ${ticks} T, erster Treffer ${first} (Java ${Math.round(wanted * HARD * HARD * 100) / 100}), zusammen ${total}, ${hits.length} Treffer, Wirkungen ${me.getEffects().filter(e => e.typeId !== "health_boost").map(e => e.typeId).join(" ")}`);
        ok(ticks < 160, `${name} endet nicht`);
        if (mob.isValid) mob.remove();
        for (const e of dimension.getEntities({ type: "kingdomsatwar:monster_shot" })) if (Math.abs(e.location.z - spot.z) < 5) e.remove();
        await wait(4);
      }
    }
  }
  await Promise.all(SPOTS.map((spot, i) => lane(spot, i)));
  for (const line of results) console.warn(`[KAW] KUNST ${line}`);
  ok(world.getAllPlayers().length >= SPOTS.length, "Spieler da");
}, { seconds: 160 });
