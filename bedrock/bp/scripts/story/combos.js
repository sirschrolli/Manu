// Kombo-Schläge (wie `Combos` in Java): Treffen zwei Spieler abwechselnd denselben Gegner, wächst eine Kombo – jeder Wechsel macht den Hieb um
// sechs Prozent stärker. Der achte entlädt sie: ein wuchtiger Schlag, der auch die Umstehenden trifft, dann beginnt sie von vorn. Schlägt nur
// einer weiter, bleibt sie stehen und verfällt nach zweieinhalb Sekunden.
import { system, world } from "@minecraft/server";
import { ask, emit } from "../core/bus.js";
import { alive, hurt, push } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { ownerId } from "../core/owner.js";
import { large, mark, marked } from "../core/screen.js";
import { t } from "../core/text.js";
import { every, soon } from "../core/time.js";

/** So lange (Ticks) wartet die Kombo auf den Hieb eines anderen; schneller als `GAP` wächst sie nicht (sonst triebe ein Zauber mit vielen
 *  kleinen Treffern sie in einem Augenblick hoch). */
export const WINDOW = 50, BURST = 8;
const GAP = 4, SHARE = 0.06, BONUS = 0.75, SPLASH = 0.35, WIDE = 3.5;
const FIELD = "kaw:kombo", LINGER = 22;

const isPlayer = entity => entity?.typeId === "minecraft:player";
/** Gegner -> { fighters: Set, last, count, at } */
const chains = new Map();

/** Wie viele Hiebe die Kombo gegen dieses Wesen hat (0: keine). */
export function count(victim) {
  const chain = chains.get(victim.id);
  return !chain || system.currentTick - chain.at > WINDOW ? 0 : chain.count;
}

// Nach allem, was der Angreifer selbst dazulegt; was den Hieb nur noch abschwächt, kommt danach
onDamage("Kombo", 90, hit => {
  const { attacker: player, target: victim, now } = hit;
  if (hit.quiet || !isPlayer(player) || isPlayer(victim) || hit.amount <= 0 || victim.typeId === "minecraft:armor_stand" || ownerId(victim)) return;
  const chain = chains.get(victim.id);
  if (!chain || now - chain.at > WINDOW) {
    if (everyone().length > 1) chains.set(victim.id, { fighters: new Set([player.id]), last: player.id, count: 1, at: now });
    return;
  }
  if (chain.last === player.id || now - chain.at < GAP) return;
  const other = everyone().find(found => found.id === chain.last);
  if (other && ask("feud", { player, other }, false)) return;
  chain.last = player.id;
  chain.at = now;
  chain.count++;
  chain.fighters.add(player.id);
  hit.fresh = true;                                                         // (er zählt ganz, auch neben Soldaten, die eben erst trafen)
  const burst = chain.count >= BURST, base = hit.amount, { count: hits } = chain;
  hit.amount = base * (burst ? 1 + BONUS : 1 + (hits - 1) * SHARE);
  if (burst) chains.delete(victim.id);
  const fighters = [...chain.fighters];
  soon(() => {
    if (!victim.isValid) return;
    sound(victim.dimension, "SoundEvents.NOTE_BLOCK_BIT", victim.location, { volume: 0.4, pitch: 0.6 + 0.14 * hits });
    if (burst && player.isValid) unleash(player, victim, base * SPLASH);
    for (const fighter of everyone()) {
      if (!fighters.includes(fighter.id) || fighter.dimension.id !== victim.dimension.id) continue;
      show(fighter, hits, burst);
      if (burst) emit("feat", { player: fighter, id: "group/combo" });
    }
  }, "Kombo");
});

function unleash(player, victim, splash) {
  const { dimension } = victim, { center: middle } = victim.getAABB();
  particle(dimension, "sweep_attack", middle, { count: 5, spread: { x: 0.8, y: 0.3, z: 0.8 } });
  particle(dimension, "crit", middle, { count: 40, spread: 0.6, speed: 0.6 });
  particle(dimension, "electric_spark", middle, { count: 24, spread: 0.5, speed: 0.4 });
  sound(dimension, "SoundEvents.PLAYER_ATTACK_CRIT", victim.location, { volume: 1.2, pitch: 0.7 });
  sound(dimension, "SoundEvents.MACE_SMASH_GROUND", victim.location, { volume: 0.9, pitch: 1.1 });
  for (const other of dimension.getEntities({ location: victim.location, maxDistance: WIDE + 1, families: ["monster"] })) {
    if (other.id === victim.id || !alive(other) || ownerId(other) || Math.abs(other.location.y - victim.location.y) > 2.5) continue;
    if (hurt(other, splash, player, undefined, { quiet: true })) push(other, victim.location, 0.6, 0.3);
  }
}

// ------------------------------------------------------------------------------------------------------------------ Anzeige unter dem Fadenkreuz
/** Spieler -> Tick, in dem die Zahl verschwindet */
const shown = new Map();
function show(player, hits, burst) {
  if (marked(player, "kaw:hilfe")) return;                       // (er hilft gerade jemandem auf: Das steht an derselben Stelle)
  // von Gold (die Grundfarbe der Zeile) über Orange nach Rot, je höher die Kombo
  const color = burst || hits < 4 ? "§r" : hits < 6 ? "§6" : "§c";
  // vorn auf festen Stellen (tools/kaw/mitte.py): die Größe, der wievielte Hieb (im Wechsel, damit die Bewegung von vorn beginnt), ob sie sich entlädt
  mark(player, FIELD, [`k${large(player) ? 1 : 0}${1 + (hits % 2)}${burst ? 1 : 0}`, color, burst ? t("hud.kingdomsatwar.combo.burst") : t("hud.kingdomsatwar.combo", hits)]);
  shown.set(player.id, system.currentTick + (burst ? LINGER : WINDOW));
}
every(10, () => {
  if (!shown.size) return;
  for (const player of everyone()) {
    if ((shown.get(player.id) ?? Infinity) > system.currentTick) continue;
    shown.delete(player.id);
    mark(player, FIELD, "");
  }
  if (chains.size > 64) for (const [id, chain] of chains) if (system.currentTick - chain.at > WINDOW) chains.delete(id);
}, "Kombo");
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => chains.delete(removedEntityId));
world.afterEvents.playerLeave.subscribe(({ playerId }) => shown.delete(playerId));
