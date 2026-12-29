// Härte der Monster (Java: rules/Hardness, rules/HardCombat): doppelt so viel Leben, 50 % härtere Treffer, giftige Hiebe, und wer sie in Ruhe
// lässt, muss von vorn anfangen. Bosse haben ihre eigenen Zahlen (boss/, der Wilde Jäger in events/hunt) – nur die beiden, die das Spiel selbst führt, haben
// sie hier: der Enderdrache und der Aschenkönig. Wie weit Feinde wittern, steht in tools/kaw/combat.py und scent.js.
import { Difficulty, system, world } from "@minecraft/server";
import { alive, effect, heal, health } from "../core/combat.js";
import { answer, ask } from "../core/bus.js";
import { afterDamage, measure, onDamage } from "../core/damage.js";
import { all, kind } from "../core/kinds.js";
import { ENEMIES, MEMBERS } from "../data/combat.js";
import { every, later } from "../core/time.js";
import { dist } from "../core/vec.js";
import { isEnemy, isMonster, players } from "./foes.js";
import { dealing, difficulty } from "./strike.js";

const HEALTH = 2;
const DAMAGE = 1.5;
const FOREVER = 20000000;

/** So viel Leben hat ein Wesen, und so viel davon ist geschenkt (Extraleben: vier Punkte je Stufe). */
const lifeOf = (mob, life = health(mob)) => life && { most: life.effectiveMax, given: 4 * ((mob.getEffect("health_boost")?.amplifier ?? -1) + 1), share: life.currentValue / life.effectiveMax };
/** Hebt sein Leben auf `most` (in Schritten von vier Punkten). Wer verwundet ist, bleibt es zum selben Anteil. */
function raise(mob, { most: now, given, share }, most) {
  const steps = Math.round((most - now + given) / 4);
  if (steps < 1) return;
  mob.addEffect("health_boost", FOREVER, { amplifier: Math.min(255, steps - 1), showParticles: false });
  later(1, () => {
    if (!mob.isValid || !alive(mob)) return;      // (wer in diesem Tick schon fiel, bleibt tot)
    const life = health(mob);
    life.setCurrentValue(share >= 0.999 ? life.effectiveMax : Math.max(1, share * life.effectiveMax));
  }, "Leben der Monster");
}
/** Gibt einem Monster beim ersten Erscheinen sein volles Leben. Zweimal aufgerufen ändert nichts: Gerechnet wird mit dem, was es von Natur aus hat. */
export function toughen(mob, more = 1) {
  const own = lifeOf(mob);
  if (own) raise(mob, own, (own.most - own.given) * HEALTH * more);
}
/** Hebt es auf so viel Leben, falls es weniger hat: für ein Wesen aus einer Welt, in der seinesgleichen noch schwächer war. */
export function raiseTo(mob, most) {
  const own = lifeOf(mob);
  if (own && own.most < most - 2) raise(mob, own, most);
}
/** Vervielfacht das Leben, das es mit der Härte schon hat (Zähe Brut, Manuels Stufe …: In Java wird das malgenommen, nicht addiert). */
export function fortify(mob, factor) {
  const own = lifeOf(mob);
  if (own) raise(mob, own, own.most * factor);
}

/**
 * Wer einen Kampfstil hat, bekommt sein Leben mit ihm (mobs/fight.js: Ein Anführer ist noch zäher). Alle übrigen Feinde – Wächter, Schreinlinge,
 * Plagegeister, Silberlinge, der Tiefenhüter, Kobolde, Vampire, Geisterreiter … – bekommen es hier, sobald feststeht, dass es ihnen sonst niemand gibt;
 * auch die, die schon vor dieser Regel in der Welt waren. Eigene Zahlen haben die Krieger der Reiche (war/realm/warriors.js) und die Spiegelbilder
 * (dungeon/mirror/image.js).
 */
const harden = mob => later(2, () => mob.isValid && alive(mob) && !mob.getEffect("health_boost") && toughen(mob), "Härte");
kind(Object.keys(ENEMIES).filter(id => !MEMBERS[id] && !/:(realm_|mirror_image)/.test(id)), { spawn: harden, load: harden });

/**
 * Die beiden Bosse des Spiels: ein Viertel mehr Leben, 15 % härtere Treffer, und in Ruhe gelassen heilen sie sich wie jeder Boss. Sie behalten das Leben, das das Spiel
 * ihnen gibt (der Drache zweihundert wie in Java, der Aschenkönig sechshundert statt dreihundert), denn mit dem rechnen ihre Leisten, Kristalle und Gestalten. Dafür kommt
 * von jedem Treffer so viel an, dass sie genau so viel aushalten wie dort: 250 und 375.
 */
const WITHER = "minecraft:wither", BORN = { "minecraft:ender_dragon": 200, [WITHER]: 300 }, CHIEF = { health: 1.25, damage: 1.15 };
/** So viel von seinem Leben hier ist einer seiner Lebenspunkte in Java. */
const worth = boss => (health(boss)?.effectiveMax ?? BORN[boss.typeId]) / (BORN[boss.typeId] * CHIEF.health);
onDamage("Härte: Bosse des Spiels", 30, hit => {
  if (BORN[hit.attacker?.typeId] && !isMonster(hit.target)) hit.amount *= CHIEF.damage;
});
onDamage("Zähigkeit: Bosse des Spiels", 210, hit => {
  if (BORN[hit.target.typeId]) hit.amount *= worth(hit.target);
});
measure((target, amount) => (BORN[target.typeId] ? amount / worth(target) : amount));
// Der Aschenkönig heilt in Java außerdem jede Sekunde einen Punkt, auch mitten im Kampf (WitherBoss.customServerAiStep); in Bedrock tut er es nicht (gemessen)
answer("regeneration", asked => (BORN[asked.entity.typeId] ? bossRest(asked) + (asked.entity.typeId === WITHER ? worth(asked.entity) : 0) : undefined));

/** Wo der gewöhnliche Hieb in Bedrock schwächer oder stärker ausfällt als in der Java-Fassung (Waffen zählen dort anders). Gemessen. */
export const HITS = { "minecraft:piglin_brute": 13 / 10, "minecraft:wither_skeleton": 8 / 9, "minecraft:zombie_pigman": 8 / 9 };
onDamage("Härte: gewöhnlicher Hieb", 24, hit => {
  if (hit.melee && HITS[hit.attacker.typeId] && !dealing()) hit.amount *= HITS[hit.attacker.typeId];
});
onDamage("Härte", 30, hit => {
  if (hit.attacker && isEnemy(hit.attacker) && !isMonster(hit.target)) hit.amount *= DAMAGE;
});

/** Fangzähne beißen für den Beschwörer: Andere Monster verschonen sie, alle übrigen trifft es wie jeden Zauber eines Feindes. */
onDamage("Fangzähne", 31, hit => {
  if (hit.attacker?.typeId !== "minecraft:evocation_fang") return;
  if (isMonster(hit.target)) hit.cancel = true;
  else hit.amount = difficulty(hit.amount) * DAMAGE;
});

// ------------------------------------------------------------------------------------------- Giftige Treffer
const ZOMBIES = new Set(["zombie", "husk", "drowned", "zombie_villager_v2", "zombie_villager", "zombie_pigman", "zoglin"].map(n => `minecraft:${n}`));
const SKELETONS = new Set(["skeleton", "stray", "bogged", "parched", "wither_skeleton"].map(n => `minecraft:${n}`));
const arthropod = mob => /spider|silverfish|endermite|scarab/.test(mob.typeId) || mob.getComponent("minecraft:type_family")?.hasTypeFamily("arthropod");

afterDamage("Giftige Treffer", hit => {
  const { attacker, target } = hit;
  if (target.typeId !== "minecraft:player" || hit.amount <= 0 || !attacker || !isEnemy(attacker)) return;
  const shot = !!hit.projectile || !!dealing()?.shot;
  if (shot) {
    if (SKELETONS.has(attacker.typeId) && Math.random() < 0.25) effect(target, "slowness", 60);
  } else if (!hit.melee) return;
  else if (ZOMBIES.has(attacker.typeId)) Math.random() < 0.3 && effect(target, "hunger", 200);
  else if (arthropod(attacker)) Math.random() < 0.3 && effect(target, "poison", 100);
  else if (Math.random() < 0.15) effect(target, "weakness", 80);
});

// ------------------------------------------------------------------------------------------- Heilung
/**
 * Verwundete Monster und Bosse: Kennung -> { mob, last }. Nur sie werden nachgesehen. Ein Monster heilt je Sekunde ein halbes Leben, wenn es fünf
 * Sekunden lang niemand verletzt hat und es nicht brennt. Wer es anders will, antwortet auf die Frage „regeneration“ ({ entity, quiet }: Ticks seit
 * der letzten Wunde) mit den Leben je Sekunde – Bosse etwa mit `answer("regeneration", bossRest)`.
 */
const wounded = new Map();
const isBoss = entity => !!BORN[entity.typeId] || (entity.getComponent("minecraft:type_family")?.hasTypeFamily("kaw_boss") ?? false);
afterDamage("Wunden", hit => {
  if (isEnemy(hit.target) || isBoss(hit.target)) wounded.set(hit.target.id, { mob: hit.target, last: system.currentTick });
});

/** Bosse der Java-Mod: zwei Hundertstel ihres Lebens je Sekunde, wenn zehn Sekunden Ruhe ist und kein Kämpfer näher als 32 Blöcke steht. */
export function bossRest({ entity, quiet }) {
  if (!isBoss(entity)) return undefined;
  const near = players().some(p => p.fair && p.dimension === entity.dimension.id && dist(p.at, entity.location) < 32);
  return quiet >= 200 && !near ? health(entity).effectiveMax * 0.02 : 0;
}

every(20, () => {
  const now = system.currentTick;
  for (const [id, { mob, last }] of wounded) {
    if (!mob.isValid || !alive(mob)) {
      wounded.delete(id);
      continue;
    }
    const life = health(mob), quiet = now - last;
    if (life.currentValue >= life.effectiveMax) wounded.delete(id);
    else if (!mob.getComponent("minecraft:onfire")) {
      const amount = ask("regeneration", { entity: mob, quiet }, quiet >= 100 && isEnemy(mob) ? 0.5 : 0);
      if (amount > 0) heal(mob, amount);
    }
  }
}, "Heilung der Monster");

// ------------------------------------------------------------------------------------------- Friedlich
/** Im friedlichen Spiel gibt es keine Monster: Unsere verschwinden dann wie die von Minecraft. (Krieger der Reiche und Trugbilder der Bosse gehören nicht dazu.) */
const WILD = Object.keys(ENEMIES).filter(id => id.startsWith("kingdomsatwar:") && !/:(realm_|mirror_image|mage_image|mystik_image|phasmor_illusion|glitch_clone|seraphling|moon_moth|star_spiderling|vineling)/.test(id));
every(40, () => {
  if (world.getDifficulty() !== Difficulty.Peaceful) return;
  for (const id of WILD) for (const mob of all(id)) mob.remove();
}, "Friedlich");
