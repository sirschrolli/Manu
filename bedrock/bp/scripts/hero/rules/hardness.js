// Die Härte von Kingdoms at War (rules/Hardness, HardCombat, HardWorld, SleepRule der Java-Mod) – fest eingebaut, nicht abschaltbar:
//   – immer „Schwer“, keine Koordinaten; wohin es geht, sagen Himmelsrichtungen
//   – die natürliche Heilung ist halbiert (nur wer in einer Herberge ausgeruht aufwacht, heilt wie gewohnt)
//   – nach dem Tod sind die Schläge zwei Minuten lang um vier Punkte schwächer: kein Symbol, keine Teilchen, Milch hilft nicht
//   – Stürze tun anderthalbmal so weh, jeder zweite Pfeil im Block zersplittert, Tränke wirken halb so lange
//   – zum Schlafen genügt die Hälfte der Spieler (einmal je Welt eingestellt; wer es ändert, behält seine Wahl)
// Leben, Schaden und Gift der Monster und ihre Heilung: mobs/hardness.js; seltenere Erze: ores.js; langsamere Felder: events/fields.js; langsamere
// Zucht: breeding.js. Teureres Verzaubern: craft/enchant.js.
import { Difficulty, EntityDamageCause as Cause, world } from "@minecraft/server";
import { answer } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { alive } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import * as effects from "../../core/effects.js";
import { everyone } from "../../core/everyone.js";
import { swap } from "../../core/quiet.js";
import { onJoin, setStats } from "../../core/stats.js";
import { book } from "../../core/store.js";
import { t, tell } from "../../core/text.js";
import { every, guard, later, soon } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { isPlayer } from "../foes.js";
import { cloud, sound } from "../light.js";
import { hero, save, saveNow } from "../state.js";

export const RULES = { HEALING: -0.5, WEAK_TICKS: 2400, WEAK: -4, FALL: 1.5, ARROW: 0.5, POTION: 0.5, SLEEPING: 50 };

// ------------------------------------------------------------------------------------------------ Die Welt
const done = book("kaw:rules", () => ({ sleep: false }));
export function enforce() {
  if (world.getDifficulty() !== Difficulty.Hard) world.setDifficulty(Difficulty.Hard);
  if (world.gameRules.showCoordinates) world.gameRules.showCoordinates = false;
  if (done.data.sleep) return;
  world.gameRules.playersSleepingPercentage = RULES.SLEEPING;
  done.data.sleep = true;
  done.touch();
}
world.afterEvents.worldLoad.subscribe(guard("Regeln der Welt", enforce));
every(200, enforce, "Regeln der Welt");

// ------------------------------------------------------------------------------------------------ Heilung, Schwäche nach dem Tod
/** `data.weak`: Spielzeit, bis zu der er schwach ist; −1: gerade gestorben, die Zeit beginnt mit der Wiederkehr. */
const DEAD = -1;
export const weakened = player => hero(player).weak > gameTime();
function settle(player) {
  const data = hero(player), left = data.weak - gameTime();
  // abgelaufen – oder die Spielzeit lief zurück (nach einem Absturz ist sie älter): Länger als zwei Minuten ist nie jemand schwach
  if (data.weak > 0 && (left <= 0 || left > RULES.WEAK_TICKS)) {
    data.weak = 0;
    save(player);
  }
  setStats(player, "schwäche", data.weak > 0 ? { attack: RULES.WEAK } : undefined);
  setStats(player, "härte", effects.level(player, "well_rested") ? undefined : { natural_heal: RULES.HEALING });
}
onJoin(player => {
  const data = hero(player);
  if (data.weak === DEAD) {
    data.weak = gameTime() + RULES.WEAK_TICKS;
    saveNow(player);
    tell(player, "§4", t("message.kingdomsatwar.hardness.weakened"));
    // Er kehrt mit allen Herzen zurück, und mit vollen
    later(5, () => player.isValid && alive(player) && player.getComponent("minecraft:health").resetToMaxValue(), "volle Herzen");
  }
  settle(player);
});
every(40, () => everyone().forEach(guard("Härte", settle)), "Härte");
world.afterEvents.entityDie.subscribe(guard("Härte: Tod", ({ deadEntity: player }) => {
  if (!isPlayer(player) || !player.isValid) return;
  hero(player).weak = DEAD;
  saveNow(player);
}));

// ------------------------------------------------------------------------------------------------ Stürze und Pfeile
onDamage("Härte: Sturz", 111, hit => {
  if (hit.cause === Cause.fall && isPlayer(hit.target)) hit.amount *= RULES.FALL;
});
/** Der Pfeil zersplittert: ein paar Splitter, ein trockenes Knacken, weg ist er. */
export function shatter(arrow) {
  if (!arrow.isValid) return;
  const { dimension, location: at } = arrow;
  cloud(dimension, "crit", at, 5, 0.06, 0.05);
  sound(dimension, "entity.item.break", at, { volume: 0.35, pitch: 1.5 + Math.random() * 0.3 });
  arrow.remove();
}
world.afterEvents.projectileHitBlock.subscribe(guard("Härte: Pfeil", ({ projectile, source }) => {
  if (projectile?.isValid && projectile.typeId === "minecraft:arrow" && isPlayer(source) && Math.random() < RULES.ARROW) soon(() => shatter(projectile), "Härte: Pfeil");
}));

// ------------------------------------------------------------------------------------------------ Tränke
// Getrunkene kürzt der Tisch des Helden (table.js: Dort zählen auch die Talente mit); hier alles, was aus einer geworfenen Flasche kommt.
// (Wer Trankkunde gelernt hat, dem hält ein getrunkener wie in Java die volle Zeit und seinen Zuschlag dazu: `bonus`)
answer("potion_time", ({ bonus = 0 }) => (bonus > 0 ? 1 + bonus : RULES.POTION));
/** Fliegende Flaschen und die Wolken, die sie hinterlassen: Kennung -> { entity, at, dimension, reach, gone: Ticks, seit sie zersprang }. Wenn sie wirkt,
 *  ist die Flasche schon fort – darum merken wir uns, wo sie zuletzt war. */
const bottles = new Map();
const REACH = { "minecraft:splash_potion": 6, "minecraft:lingering_potion": 6, "minecraft:area_effect_cloud": 4.5 };
world.afterEvents.entitySpawn.subscribe(({ entity }) => {
  if (entity.isValid && entity.typeId in REACH) bottles.set(entity.id, { entity, at: { ...entity.location }, dimension: entity.dimension.id, reach: REACH[entity.typeId], gone: 0 });
});
every(1, () => {
  if (!bottles.size) return;
  for (const [id, own] of bottles) {
    if (own.entity.isValid) own.at = { ...own.entity.location };
    else if (++own.gone > 3) bottles.delete(id);
  }
}, "Flaschen");
const splashed = entity => [...bottles.values()].some(({ at, dimension, reach }) => dimension === entity.dimension.id && dist(at, entity.location) <= reach);
/** Kommt, was dieses Wesen gerade trifft, wohl aus einer Flasche? (mobs/undead.js) */
answer("splashed", ({ entity }) => bottles.size > 0 && splashed(entity));
world.beforeEvents.effectAdd.subscribe(event => {
  if (bottles.size && !swap.on && event.duration > 1 && splashed(event.entity)) event.duration = Math.max(1, Math.round(event.duration * RULES.POTION));
});
