// Kommt etwas doppelt an? Manche Regel der Java-Mod hat hier mehr als ein Modul in der Hand (Härte, Erfahrung, Beute). Darum alle der Reihe nach: Jeder Boss trifft und hält aus wie in
// Java, und jeder erlegte Feind zählt höchstens einmal – als Heldenerfahrung, als Erfahrungskugeln und als Beute (die Mengen stehen im Protokoll, „DOPPELT“).
// (Leben und Hiebe aller Feinde misst tests/monster.js, das Leben aller Bosse tests/haerte.js.)
import { world } from "@minecraft/server";
import { summonBoss } from "../boss/core/index.js";
import { rescale } from "../boss/core/party.js";
import { answer } from "../core/bus.js";
import { alive, hurt } from "../core/combat.js";
import { BODIES } from "../data/bosses.js";
import { ENEMIES } from "../data/combat.js";
import { bloodMoonDay, day } from "../events/clock.js";
import { hero } from "../hero/state.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", round = v => Math.round(v * 100) / 100;
const say = (...parts) => console.warn(`[KAW] DOPPELT ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
/** Wer für die Härte in Java kein Boss ist (rules/Hardness.isBoss), sondern ein gewöhnlicher Feind – aus dem Quelltext, nicht aus unseren Daten. */
const PLAIN = new Set(["reef_colossus", "moth_queen", "glutschmied", "asteria", "miss_mystik", "anni_troll", "world_eater", "kraken", "ignara", "phasmor", "sordin", "robber_knight", "ventor", "quetzara",
  "stone_keeper", "sea_witch", "soul_shepherd", "star_weaver", "hour_warden", "dungeon_master", "schrolli"]);

probe("doppelt_bosse", async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 300, size: 24 }), { at } = place, far = { x: at.x, y: at.y, z: at.z - 18 }, { me } = await player({ at: far }), body = steel(me), odd = [], all = {};
  /** Was der Treffer den Getroffenen kostet, in seinen eigenen Lebenspunkten. */
  const costs = async (target, amount, by) => {
    const life = target.getComponent("minecraft:health"), before = life.currentValue;
    hurt(target, amount, by, "magic");
    const lost = before - life.currentValue;
    await wait(11);
    return lost;
  };
  for (const name of Object.keys(BODIES)) {
    let boss, golem;
    try {
      body.heal();
      me.teleport(far, { facingLocation: { x: at.x, y: at.y + 1, z: at.z - 80 } });
      boss = summonBoss(OWN + name, dimension, at, { home: at, awaken: false, target: me });
      // (ohne sein Erwachen, solange man ihm dabei zusieht, schadet einem niemand; wie zäh er gegen einen Einzelnen ist, rechnet er sonst dort aus)
      boss.begin();
      rescale(boss, true, 1);
      golem = dimension.spawnEntity("minecraft:iron_golem", { x: at.x + 18, y: at.y, z: at.z + 18 });
      await wait(3);
      const got = [];
      for (const [target, amount, by] of [[me, 10, boss.entity], [boss.entity, 20, me], [boss.entity, 20, golem]]) {
        // er steht da und tut nichts; er versteckt sich nicht und hat keinen Panzer beschworen
        if (boss.attack) boss.endAttack();
        boss.idle = 1e6;
        boss.fury?.hold(1e6);
        Object.assign(boss.data, { hazard: 1e6, next: 1e6, hidden: false, ward: 0, armor: 0 });
        got.push(round(await costs(target, amount, by) * (target === me ? 1 : boss.tough)));
      }
      // (was ein Feind austeilt, macht das Spiel auf „Schwer“ noch anderthalbmal so stark, auch in Java)
      const want = [(PLAIN.has(name) ? 1.5 : 1.15) * 15, 20, /_dragon_boss$|_mage$/.test(name) ? 8 : 20];
      if (name === "earth_mage") want.splice(1, 2, 15, 6);                   // (Gorvans Steinhaut lässt drei Viertel durch)
      if (name === "shadow_dragon_boss") want[2] = 0;                        // (Nyxar schadet kein Zauber, der nicht von einem Spieler kommt)
      all[name] = got;
      if (got.some((v, i) => Math.abs(v - want[i]) > 0.02 * want[i] + 0.1)) odd.push(`${name} ${got} statt ${want}`);
    } catch (error) {
      odd.push(`${name}: ${error}`);
    }
    if (golem?.isValid) golem.remove();
    boss?.leave();
    // (wer Isoldes Frostpanzer schlägt, friert noch zwei Sekunden: Das zählte sonst in das Trefferfenster des Nächsten)
    await wait(name === "ice_mage" ? 60 : 2);
  }
  say("Bosse [teilt aus von 10, nimmt von 20, vom Golem von 20]", all);
  ok(!odd.length, `${Object.keys(BODIES).length} Bosse; anders als in Java: ${odd.join("; ") || "keiner"}`);
  body.heal();
  place.clean();
}, { seconds: 300 });

const calls = [];
answer("hero_xp_factor", ({ player, reason }) => void calls.push([player.id, reason]));

probe("doppelt_beute", async ({ ok, player, dimension, at, wait }) => {
  const time = world.getTimeOfDay(), queue = Object.keys(ENEMIES), TIMES = 8, odd = [], plain = id => id.replace(/^minecraft:/, "");
  while (bloodMoonDay(day())) world.setAbsoluteTime(world.getAbsoluteTime() + 24000);
  world.setTimeOfDay(18000);
  async function lane(i) {
    const spot = { x: at.x + (i % 2 ? 12.5 : -11.5), y: at.y, z: at.z + (i > 1 ? 12.5 : -11.5) }, { me } = await player({ name: `Beute${i}`, at: spot });
    me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
    const near = more => dimension.getEntities({ location: spot, maxDistance: 9, ...more });
    while (queue.length) {
      const id = queue.shift(), pack = [];
      me.getComponent("minecraft:health").resetToMaxValue();
      me.teleport(spot);
      for (const e of near({ excludeTypes: ["minecraft:player"] })) e.remove();
      const xp = me.getTotalXp(), glory = hero(me).xp;
      calls.splice(0, calls.length, ...calls.filter(([who]) => who !== me.id));
      for (let n = 0; n < TIMES; n++) {
        const a = n / TIMES * Math.PI * 2;
        try {
          pack.push(dimension.spawnEntity(id, { x: spot.x + Math.cos(a) * 2.6, y: spot.y + 0.1, z: spot.z + Math.sin(a) * 2.6 }));
        } catch (error) {
          odd.push(`${id}: ${error}`);
        }
      }
      await wait(5);                                                         // (die Härte kommt nach zwei Ticks)
      const there = pack.filter(mob => mob.isValid && alive(mob));
      for (const mob of there) hurt(mob, 1e5, me);
      await wait(8);
      const loot = {};
      for (const item of near({ type: "minecraft:item" })) {
        const stack = item.getComponent("minecraft:item")?.itemStack;
        if (stack) loot[plain(stack.typeId)] = (loot[plain(stack.typeId)] ?? 0) + stack.amount;
        item.remove();
      }
      await wait(20);                                                        // (die Kugeln kommen erst, wenn sie umgefallen sind)
      for (const e of near({ excludeTypes: ["minecraft:player", "minecraft:xp_orb"] })) e.remove();      // (was aus ihnen wurde: kleine Schleime …)
      for (let n = 0; n < 40 && near({ type: "minecraft:xp_orb" }).length; n++) await wait(4);
      const mine = calls.filter(([who]) => who === me.id).map(([, reason]) => reason), kills = mine.filter(reason => reason === "kill").length, other = mine.filter(reason => reason !== "kill");
      say(id, { n: there.length, siege: kills, held: hero(me).xp - glory, ...(other.length ? { sonst: other } : {}), kugeln: me.getTotalXp() - xp, beute: loot });
      if (kills > there.length) odd.push(`${id}: ${kills} statt ${there.length} Siege`);      // (weniger dürfen es sein: Räuber ergeben sich, Trugbilder zerfallen)
    }
  }
  await Promise.all([0, 1, 2, 3].map(lane));
  ok(!odd.length, `jeder Sieg zählt einmal; anders: ${odd.join("; ") || "keiner"}`);
  world.setTimeOfDay(time);
}, { seconds: 420 });
