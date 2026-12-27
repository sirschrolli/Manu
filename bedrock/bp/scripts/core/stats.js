// Was einen Spieler stärker oder schwächer macht. Heldenstufe, Talente, Zubehör, Rüstungssätze, Speisen, Flüche und Runen melden hier an, was
// sie geben; hier wird es zusammengezählt und angewendet – sonst überschriebe eines das andere.
//
//   setStats(player, "zubehoer", { health: 4, melee: 0.1, speed: 0.05 });   // ersetzt alles, was diese Quelle vorher gab
//   setStats(player, "zubehoer");                                          // gibt nichts mehr
//   stat(player, "luck")                                                   // Summe aller Quellen
//
// Nichts davon wird gespeichert: Jede Quelle meldet sich neu, wenn ein Spieler die Welt betritt (`onJoin` unten) oder sich etwas ändert.
//
//   health      Lebenspunkte über 20 (auch einzelne halbe Herzen, auch negativ)      health_share  Anteil auf alle zusammen (0.1 = +10 %; malgenommen)
//   melee, bow, magic, damage      Zuschlag auf Nahkampf-, Fern-, Zauber- und allen Schaden (0.1 = +10 %)
//   attack      feste Punkte auf jeden Nahkampftreffer
//   blow_share, pace_share     Anteil auf die ganze Kraft eines Hiebs (auch in Fähigkeiten) und auf sein Tempo (wer langsamer schlüge, trifft hier schwächer): Beides wird
//               nicht zusammengezählt, sondern malgenommen (`share`; in Java ADD_MULTIPLIED_TOTAL)
//   protection, protection_melee, _projectile, _magic, _explosion     weniger Schaden (0.1 = −10 %, zusammen höchstens −80 %)
//   protection_fire, protection_fall     dasselbe gegen Feuer und Stürze, für sich gerechnet und ohne Obergrenze: Ab 1 tut es gar nicht mehr weh (wie in Java)
//   speed       Lauftempo (0.1 = +10 %), sneak dazu beim Schleichen     mining  Abbautempo (0.2 = eine Stufe Eile)     jump  Stufen Sprungkraft
//   regen       Lebenspunkte je Minute         crit    Aussicht auf doppelten Schaden (0.05 = 5 %)      lifesteal  Anteil des Nahkampfschadens
//   luck, mana, mana_regen, cooldown, xp, coins, fishing, taming …   rechnet das jeweilige Thema mit `stat(player, …)` selbst ein
//   dragon      Zuschlag auf jeden Schaden an Drachen (gear/gems.js)
//   Rüstung, Härte, Rückstoß, Reichweite, Rundschlag, Brenndauer, Atem, Schwimmen, Magnet …   siehe core/attributes.js
import { EntityDamageCause, world } from "@minecraft/server";
import { reinforce } from "./armor.js";
import { afterDamage, onDamage } from "./damage.js";
import { alive, heal } from "./combat.js";
import { everyone } from "./everyone.js";
import { every, guard, soon } from "./time.js";

/** Spieler-Kennung -> { sources: Map(quelle -> werte), sum: {}, raw } */
const sheets = new Map();
const joiners = [];
const watchers = [];

const sheet = player => {
  let found = sheets.get(player.id);
  if (!found) sheets.set(player.id, (found = { sources: new Map(), sum: {} }));
  return found;
};

export const stat = (player, name) => sheets.get(player.id)?.sum[name] ?? 0;

/** Alle Quellen miteinander malgenommen (−0.3 in der einen und −0.5 in der anderen: 0.7 × 0.5). */
export const share = (player, name) => [...(sheets.get(player.id)?.sources.values() ?? [])].reduce((all, part) => all * Math.max(0, 1 + (part[name] ?? 0)), 1);

/** Was eine einzelne Quelle gibt (für Anzeigen). */
export const statsFrom = (player, source) => sheets.get(player.id)?.sources.get(source) ?? {};
export const allStats = player => ({ ...sheets.get(player.id)?.sum });

export function setStats(player, source, values) {
  const own = sheet(player);
  if (JSON.stringify(own.sources.get(source) ?? {}) === JSON.stringify(values ?? {})) return;
  if (values && Object.keys(values).length) own.sources.set(source, { ...values });
  else own.sources.delete(source);
  own.sum = {};
  for (const part of own.sources.values()) for (const [name, value] of Object.entries(part)) own.sum[name] = (own.sum[name] ?? 0) + value;
  if (!arriving.has(player.id)) apply(player);
  for (const fn of watchers) guard("Werte", fn)(player, own.sum);
}

/** Wer gerade die Welt betritt: Seine Quellen melden sich eine nach der anderen, angewendet wird erst die Summe. */
const arriving = new Set();
/** `fn(player)` läuft, sobald ein Spieler in der Welt steht, und nach jedem Wiederbeleben. */
export const onJoin = fn => void joiners.push(fn);
/** `fn(player, summe)` läuft nach jeder Änderung. */
export const onStats = fn => void watchers.push(fn);

const isPlayer = entity => entity?.typeId === "minecraft:player";
const LONG = 20 * 60 * 60 * 10;

function keep(player, id, level) {
  const now = player.getEffect(id);
  if (level < 0) {
    if (now && now.duration > 20 * 60 * 60) player.removeEffect(id);      // nur unsere eigene, nie einen Trank
  } else if (!now || now.amplifier < level || (now.amplifier === level && now.duration < 1200) || (now.amplifier > level && now.duration > 20 * 60 * 60)) {
    if (now && now.amplifier > level) player.removeEffect(id);
    player.addEffect(id, LONG, { amplifier: level, showParticles: false });
  }
}

// Herzen gibt es im Spiel nur paarweise (die Wirkung „Extraenergie“ schenkt je Stufe vier Punkte). Was dazwischen liegt, rechnen wir als
// etwas kleineren oder größeren Schaden: Wer 23 Punkte haben soll und 20 sieht, nimmt 20/23 des Schadens.
const wanted = player => Math.max(2, (20 + stat(player, "health")) * share(player, "health_share"));
const shown = player => player.getComponent("minecraft:health").effectiveMax;

function apply(player) {
  if (!player.isValid) return;
  const extra = Math.floor((wanted(player) - 20) / 4);
  const before = shown(player);
  keep(player, "health_boost", extra - 1);
  if (extra > 0) {
    soon(() => {
      if (!player.isValid || !alive(player)) return;
      const more = shown(player) - before;
      if (more > 0) heal(player, more, { plain: true });                  // ein neues Herz kommt gefüllt
    });
  }
  keep(player, "haste", Math.floor(stat(player, "mining") / 0.2 + 0.5 + 1e-6) - 1);         // die Hälfte einer Stufe zählt ganz
  keep(player, "jump_boost", jumpSteps(player) - 1);
}
/** Ganze Stufen Sprungkraft: Ab 0,3 zählt die nächste ganz; was darunter bleibt, gibt core/attributes.js beim Absprung dazu. */
export const jumpSteps = player => Math.max(0, Math.floor(stat(player, "jump") + 0.7 + 1e-6));

// Tempo: Das Spiel setzt den Wert bei jedem Losrennen und jedem Trank zurück, darum schauen wir viermal in der Sekunde nach.
const BASE = 0.1;
function pace(player) {
  const own = sheets.get(player.id);
  if (!own) return;
  const { speed = 0, sneak = 0 } = own.sum;
  const bonus = speed + (sneak && player.isSneaking ? sneak : 0);
  // (die meisten: nichts zu tun, keine Frage ans Spiel – außer beim ersten Mal, denn das Spiel sichert sein Tempo mit: Wer sich kriechend abmeldete, schliche sonst weiter)
  if (!bonus && own.paced === false) return;
  const movement = player.getComponent("minecraft:movement");
  let value = BASE * (player.isSprinting ? 1.3 : 1);
  const fast = player.getEffect("speed");
  const slow = player.getEffect("slowness");
  if (fast) value *= 1 + 0.2 * (fast.amplifier + 1);
  if (slow) value *= Math.max(0, 1 - 0.15 * (slow.amplifier + 1));
  value *= Math.max(0.1, 1 + bonus);
  if (Math.abs(movement.currentValue - value) > 0.0005) movement.setCurrentValue(value);
  own.paced = !!bonus;
}
every(5, () => everyone().forEach(guard("Tempo", pace)), "Tempo");
every(40, () => {
  for (const player of everyone()) {
    if (!sheets.get(player.id)?.sources.size || !alive(player)) continue;
    apply(player);                                                       // Milch oder der Tod nehmen Wirkungen fort
    const regen = stat(player, "regen");
    if (regen > 0) heal(player, regen / 30);
  }
}, "Werte");

/**
 * Alle Quellen melden sich neu. Angewendet wird erst die Summe: Sonst sänke die Zahl seiner Herzen mit der ersten Quelle und stiege mit der letzten wieder,
 * und weil ein neues Herz gefüllt kommt, wäre er nach jedem Betreten der Welt geheilt.
 */
export function arrive(player) {
  arriving.add(player.id);
  for (const fn of joiners) guard("beim Betreten", fn)(player);
  arriving.delete(player.id);
  apply(player);
}
/** Nur für Proben: als stünde er noch gar nicht in der Welt – was ihm die Quellen gaben, ist vergessen (die Wirkungen trägt er noch). */
export const strip = player => void sheets.delete(player.id);
world.afterEvents.playerSpawn.subscribe(guard("Werte beim Betreten", ({ player }) => arrive(player)));
world.afterEvents.playerLeave.subscribe(event => sheets.delete(event.playerId));

const MAGIC = new Set([EntityDamageCause.magic, EntityDamageCause.wither, EntityDamageCause.sonicBoom]);
const FIRE = new Set([EntityDamageCause.fire, EntityDamageCause.fireTick, EntityDamageCause.lava, EntityDamageCause.magma, EntityDamageCause.campfire, EntityDamageCause.soulCampfire]);
const BLAST = new Set([EntityDamageCause.blockExplosion, EntityDamageCause.entityExplosion]);

/** Spieler -> sein letzter Hieb, ehe Lage, Kräfte und Glück dazukamen: Davon nimmt der Rundschlag seinen Teil (core/attributes.js). */
const swings = new Map();
export const swingOf = player => swings.get(player.id) ?? 0;
world.afterEvents.playerLeave.subscribe(event => swings.delete(event.playerId));

// Angriff, Nahkampf und kritische Treffer gehören zum Hieb des Spielers. Was ein Script austeilt (`hit.scripted`: eine Fähigkeit, ein Funke, ein Rundschlag, ein
// Belagerungsgeschoss), nennt seinen ganzen Schaden selbst – sonst zählte die Stärke des Helden dort noch einmal.
onDamage("Werte des Angreifers", 20, hit => {
  if (!isPlayer(hit.attacker)) return;
  const s = name => stat(hit.attacker, name), smash = hit.cause === EntityDamageCause.maceSmash;
  if (hit.projectile || hit.cause === EntityDamageCause.projectile) {
    if (!hit.projectile || /arrow/.test(hit.projectile.typeId)) hit.amount *= 1 + s("bow");              // Bogenschießen: Pfeile, kein Dreizack, kein Wurfmesser
  } else if ((hit.melee || smash) && !hit.scripted) {
    reinforce(hit, s("attack"));
    hit.amount *= (1 + s("melee")) * share(hit.attacker, "blow_share") * share(hit.attacker, "pace_share");
    swings.set(hit.attacker.id, hit.amount);
    if (Math.random() < s("crit")) hit.amount *= 2;
  } else if (MAGIC.has(hit.cause)) hit.amount *= 1 + s("magic");
  hit.amount *= 1 + s("damage");
});

/** Was übrig bleibt, wenn jede Quelle ihren Teil von dem nimmt, was die vorige durchließ. */
const remains = (player, name) => [...(sheets.get(player.id)?.sources.values() ?? [])].reduce((rest, part) => rest * Math.max(0, 1 - (part[name] ?? 0)), 1);

onDamage("Werte des Ziels", 162, hit => {
  if (!isPlayer(hit.target)) return;
  const s = name => stat(hit.target, name);
  let less = s("protection"), rest = 1;
  if (hit.projectile || hit.cause === EntityDamageCause.projectile) less += s("protection_projectile");
  else if (hit.melee) less += s("protection_melee");
  else if (MAGIC.has(hit.cause)) less += s("protection_magic");
  else if (FIRE.has(hit.cause)) rest = remains(hit.target, "protection_fire");
  else if (BLAST.has(hit.cause)) less += s("protection_explosion");
  else if (hit.cause === EntityDamageCause.fall) rest = Math.max(0, 1 - s("protection_fall"));
  hit.amount *= (1 - Math.min(0.8, less)) * rest;
  if (rest <= 0) hit.cancel = true;                                         // gar kein Schaden: dann auch kein Rucken und kein Klang
});

onDamage("Herzen dazwischen", 290, hit => {
  if (!isPlayer(hit.target) || !stat(hit.target, "health") && !stat(hit.target, "health_share")) return;
  hit.amount *= shown(hit.target) / wanted(hit.target);
});

afterDamage("Lebensraub", hit => {
  if (hit.melee && isPlayer(hit.attacker)) {
    const share = stat(hit.attacker, "lifesteal");
    if (share > 0) heal(hit.attacker, Math.min(2, hit.amount * share), { plain: true });      // höchstens ein Herz je Treffer, wie in Java
  }
});
