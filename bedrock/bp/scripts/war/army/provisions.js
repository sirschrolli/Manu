// Proviant: Jeder Soldat isst morgens – warm aus einer Feldküche in der Nähe, daheim aus dem Lager der Siedlung, sonst eine Ration aus dem Gepäck.
// Wer nichts hat, hungert: Er heilt nicht mehr von selbst und schlägt nur noch mit 70 Prozent zu.
import { particle, sound } from "../../core/fx.js";
import { t } from "../../core/text.js";
import { nutrition } from "../food.js";
import { townContains, townEat, townOf, townPantry } from "../links.js";
import { kitchenMeal } from "../camp/kitchen.js";
import { nameOf, report } from "./men.js";
import { save, today } from "./roster.js";
import { MAX_RATIONS, MEAL } from "./types.js";

export function mealtime(f) {
  const { me, entity } = f, day = today();
  if (me.fed === undefined || me.fed > day) me.fed = day;
  if (me.fed >= day) return;
  if (kitchenMeal(entity.dimension, entity.location, f)) {
    me.hm = day;
    return feed(me, day);
  }
  const town = !me.ca && townOf(me.o);
  if (town && townContains(town, entity.dimension.id, entity.location) && townPantry(town) >= MEAL && townEat(town, MEAL) >= MEAL) return feed(me, day);
  if (me.ra > 0) {
    me.ra--;
    return feed(me, day);
  }
  if (!me.hu) {
    me.hu = true;
    save();
    report(me, entity.location, ["§c", t("message.kingdomsatwar.soldier_hungry", nameOf(me))], { range: 64 });
  }
}
/** Satt für diesen Tag. */
export function feed(me, day = today()) {
  me.fed = day;
  delete me.hu;
  save();
}

/** Wie viele Rationen bis zum Vollen fehlen. */
export const missing = men => men.reduce((sum, me) => sum + Math.max(0, MAX_RATIONS - me.ra) + (me.hu ? 1 : 0), 0);
/** Wie viel Nährwert der Spieler bei sich trägt. */
export function carried(player) {
  const bag = player.getComponent("minecraft:inventory").container;
  let sum = 0;
  for (let i = 0; i < bag.size; i++) {
    const slot = bag.getSlot(i);
    if (slot.hasItem()) sum += nutrition(slot.typeId) * slot.amount;
  }
  return sum;
}
/** Nimmt Essen für mindestens so viel Nährwert aus dem Gepäck, das Einfache zuerst. */
export function takeCarried(player, points) {
  const bag = player.getComponent("minecraft:inventory").container;
  let got = 0;
  for (let most = 2; most <= 20 && got < points; most += 2) {
    for (let i = 0; i < bag.size && got < points; i++) {
      const slot = bag.getSlot(i), each = slot.hasItem() ? nutrition(slot.typeId) : 0;
      if (each <= most - 2 || each > most) continue;
      const n = Math.min(slot.amount, Math.ceil((points - got) / each));
      got += n * each;
      if (n >= slot.amount) slot.setItem(undefined);
      else slot.amount -= n;
    }
  }
  return got;
}
/**
 * Teilt den Leuten Proviant zu, reihum, die Hungrigen zuerst; das Essen kommt erst aus dem Lager der Siedlung (steht der Tisch darin), dann aus
 * dem Gepäck. Gibt „supplied“, „no_food“ oder „nothing_needed“ zurück.
 */
export function supply(player, men, table) {
  const wanted = missing(men.map(f => f.me)) * MEAL;
  if (!wanted) return "nothing_needed";
  let points = 0;
  if (player.getGameMode() === "Creative") points = wanted;
  else {
    const town = townOf(player.id);
    if (town && townContains(town, player.dimension.id, table)) points += townEat(town, wanted);
    if (points < wanted) points += takeCarried(player, wanted - points);
  }
  let meals = Math.floor(points / MEAL);
  if (!meals) return "no_food";
  for (let given = true; meals && given;) {
    given = false;
    for (const { me } of men) {
      if (!meals) break;
      if (me.hu) feed(me);
      else if (me.ra < MAX_RATIONS) me.ra++;
      else continue;
      meals--;
      given = true;
    }
  }
  save();
  for (const { entity } of men) {
    const p = entity.location;
    particle(entity.dimension, "item", { ...p, y: p.y + 1.2 }, { count: 5, spread: 0.25, speed: 0.04 });
  }
  sound(player.dimension, "bundle.insert", table, { volume: 1, pitch: 0.9 });
  return "supplied";
}
