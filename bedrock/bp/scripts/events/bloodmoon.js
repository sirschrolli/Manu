// Der Blutmond (wie BloodMoon in der Java-Mod): Manchmal geht der volle Mond blutrot auf – im Schnitt jeder dritte Vollmond, frühestens in der
// zweiten Woche, angekündigt erst kurz vor Sonnenuntergang. Mehr und stärkere Monster, niemand findet Schlaf, Vampire nährt er. Wer ein Monster
// des Blutmonds besiegt, findet selten einen Splitter.
import { ItemStack, system, world } from "@minecraft/server";
import { answer, ask } from "../core/bus.js";
import { harder } from "../core/armor.js";
import { alive } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { apply } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { t, tell } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { bloodMoonDay, day, sunDirection, time } from "./clock.js";
import { defineEvent, feat, fighters, memory, once, overworldPlayers, remember, running, tellAll, titleAll } from "./frame.js";
import { isMonster, summonAround } from "./monsters.js";
import { onSky } from "./sky.js";
import { noSleep } from "./sleep.js";
import { fog, veil } from "./veil.js";
import { raining } from "./weather.js";

export const RISE = 12600, SET = 23400, WARN = 11200;
/** Das Schlagwort der Monster, die er gestärkt hat. */
export const TAG = "kaw_blood_moon";
/** So wahrscheinlich lässt eines einen Splitter fallen, wenn ein Spieler es besiegt. */
export const odds = { shard: 0.05 };
const CROWD = 14, HUNT = 25;

/** day: herbeigerufen für diesen Tag; witnesses: wer die Nacht miterlebt und noch lebt; kills: Spieler -> besiegte Monster */
const own = () => memory("blood_moon", { day: -1, witnesses: [], kills: {} });
const due = d => d === own().day || bloodMoonDay(d);
export const isBloodMoon = () => !!running("blood_moon");

/** Ruft ihn herbei (für diese oder die kommende Nacht) oder schickt den herbeigerufenen fort. */
export function callBloodMoon(wanted) {
  own().day = wanted ? day() + (time() >= SET ? 1 : 0) : -1;
  remember();
}

defineEvent("blood_moon", {
  due: () => (time() >= RISE && time() < SET && due(day()) ? { day: day() } : undefined),
  start(data, { resumed }) {
    if (resumed) return void overworldPlayers().forEach(dress);
    Object.assign(own(), { witnesses: overworldPlayers().filter(p => p.getGameMode() !== "Spectator").map(p => p.id), kills: {} });
    remember();
    titleAll(["§4§l", t("title.kingdomsatwar.blood_moon")], ["§c", t("title.kingdomsatwar.blood_moon.subtitle")], { fadeIn: 20, stay: 70, fadeOut: 30 });
    for (const player of overworldPlayers()) {
      sound(player.dimension, "RAID_HORN", player.location, { volume: 1.6, pitch: 0.55 });
      dress(player);
    }
  },
  second(data, seconds) {
    if (seconds % 5) return;
    // er nährt die Vampire
    for (const player of overworldPlayers()) if (ask("vampire", { player })) apply(player, "strength", 140);
    for (const player of fighters()) summonAround(player, { count: 2, crowd: CROWD });
  },
  end() {
    // wer ihn von Anfang an erlebt und überlebt hat
    const players = overworldPlayers().filter(player => own().witnesses.includes(player.id) && alive(player));
    for (const player of overworldPlayers()) {
      undress(player);
      tell(player, "§6", t("message.kingdomsatwar.blood_moon.over"));
    }
    for (const player of players) feat(player, "adventure/blood_moon");
    Object.assign(own(), { witnesses: [], kills: {}, day: own().day >= 0 && day() >= own().day ? -1 : own().day });
    remember();
    return { players };
  },
  join: dress,
  leave: undress,
});

function dress(player) {
  fog(player, "blood_moon", "blood_moon", 20);
  veil(player, "blood_moon", "rot", 5);
}
function undress(player) {
  fog(player, "blood_moon");
  veil(player, "blood_moon");
}

// kurz vor Sonnenuntergang: „Der Mond geht heute blutrot auf …“
every(20, () => {
  const now = time();
  if (now >= WARN && now < RISE && due(day()) && once("blood_moon:warn", day())) tellAll("§4", t("message.kingdomsatwar.blood_moon.warning"));
}, "Blutmond: Warnung");

// ------------------------------------------------------------------------------------------- Der Mond
/** Wie rot es gerade ist: in der Dämmerung auf- und abschwellend, bei Regen halb so sehr. */
const strength = () => Math.min(1, Math.max(0, (time() - (RISE - 600)) / 1200), Math.max(0, (SET + 600 - time()) / 1200)) * (raining() ? 0.4 : 1);

onSky("Blutmond", (player, tick) => {
  if (!isBloodMoon()) return undefined;
  const sun = sunDirection(), dir = { x: -sun.x, y: -sun.y, z: -sun.z }, power = strength();
  if (dir.y < 0.03 || power <= 0.02) return undefined;
  const pulse = 0.9 + 0.1 * Math.sin(tick * 0.05);
  return [
    { image: "halo", dir, size: 22, color: { red: 1, green: 0.12, blue: 0.07 }, alpha: 0.5 * power * pulse },
    { image: "halo", dir, size: 9, color: { red: 1, green: 0.2, blue: 0.1 }, alpha: 0.55 * power * pulse },
    { image: "moon", dir, size: 3.7, alpha: Math.min(1, power * 1.5), glow: false },
  ];
});

// ------------------------------------------------------------------------------------------- Stärkere Monster
/** 40 % mehr Leben, ein Viertel mehr Schaden – und roter Dunst steigt von ihm auf. */
export function empower(mob) {
  if (!mob.isValid || mob.hasTag(TAG)) return;
  mob.addTag(TAG);
  steaming = true;
  const health = mob.getComponent("minecraft:health");
  if (!health) return;
  // die Wirkung „Extraenergie“ schenkt je Stufe vier Punkte; was die Härte der Monster (mobs/hardness.js) schon gab, bleibt – die 40 % gelten dem, was es von Natur aus hat
  const given = (mob.getEffect("health_boost")?.amplifier ?? -1) + 1, steps = given + Math.max(1, Math.round(((health.effectiveMax - 4 * given) * 0.4) / 4));
  mob.addEffect("health_boost", 20000000, { amplifier: Math.min(steps, 250) - 1, showParticles: false });
  system.run(() => {
    if (mob.isValid && alive(mob)) mob.getComponent("minecraft:health").resetToMaxValue();
  });
}

world.afterEvents.entitySpawn.subscribe(guard("Blutmond", ({ entity, cause }) => {
  if (!isBloodMoon() || cause !== "Spawned" || !entity.isValid || !entity.dimension.id.endsWith("overworld")) return;
  // erst wenn alle anderen ihm gegeben haben, was ihm zusteht
  if (isMonster(entity) && !entity.getComponent("minecraft:type_family").hasTypeFamily("kaw_boss")) later(3, () => empower(entity), "Blutmond");
}));

onDamage("Blutmond", 30, hit => {
  if (hit.attacker?.hasTag(TAG)) harder(hit, 1.25);
});

/** Ging beim letzten Nachsehen noch einer um? (Auch nach der Nacht dampfen sie weiter; nach dem Neuladen einmal nachsehen.) */
let steaming = true;
every(12, () => {
  if (!steaming && !isBloodMoon()) return;
  const seen = new Set();
  for (const player of overworldPlayers()) {
    for (const mob of player.dimension.getEntities({ location: player.location, maxDistance: 32, tags: [TAG] })) {
      if (seen.has(mob.id)) continue;
      seen.add(mob.id);
      const { x, y, z } = mob.location;
      particle(mob.dimension, "kingdomsatwar:dust", { x, y: y + 1.1, z }, {
        "variable.count": 3, "variable.spread": { x: 0.25, y: 0.35, z: 0.25 }, "variable.size": 1.5, "variable.color": { red: 0.7, green: 0.09, blue: 0.11 },
      });
    }
  }
  if (overworldPlayers().length) steaming = seen.size > 0;
}, "Blutmond: Dunst");

world.afterEvents.entityDie.subscribe(guard("Blutmond", ({ deadEntity, damageSource }) => {
  if (!deadEntity.isValid) return;
  if (deadEntity.typeId === "minecraft:player") {
    const { witnesses } = own();
    if (isBloodMoon() && witnesses.includes(deadEntity.id)) {
      own().witnesses = witnesses.filter(id => id !== deadEntity.id);
      remember();
    }
    return;
  }
  const hunter = damageSource.damagingEntity;
  if (!hunter?.isValid || hunter.typeId !== "minecraft:player") return;
  if (deadEntity.hasTag(TAG) && Math.random() < odds.shard) {
    deadEntity.dimension.spawnItem(new ItemStack("kingdomsatwar:blood_moon_shard"), { ...deadEntity.location, y: deadEntity.location.y + 0.5 });
  }
  if (isBloodMoon() && isMonster(deadEntity)) {
    const kills = own().kills;
    kills[hunter.id] = (kills[hunter.id] ?? 0) + 1;
    remember();
    if (kills[hunter.id] === HUNT) feat(hunter, "adventure/blood_moon_hunter");
  }
}));
export const bloodMoonKills = player => own().kills[player.id] ?? 0;

// Niemand heißt niemand: Auch Dorfbewohner, Bürger und Soldaten fragen danach, ehe sie sich hinlegen – und stehen auf, wenn er aufgeht
answer("sleepless", () => isBloodMoon() || undefined);
noSleep(() => (isBloodMoon() ? ["§c", t("message.kingdomsatwar.blood_moon.no_sleep")] : undefined));
