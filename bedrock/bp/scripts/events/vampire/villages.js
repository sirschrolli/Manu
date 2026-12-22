// Dörfer und Vampire (wie VillagerEntity, SoldierEntity, IronSentinel und die Händler der Java-Mod): Sieht ein Bewohner einen Vampir, schreit er, und
// die Wachen und Eisengolems des Dorfs greifen ihn an; handeln will niemand mit ihm. In den Vampirdörfern ist es umgekehrt: Dort zischt man beim
// Anblick eines Sterblichen, und die Vampire der Nacht kommen.
//
// Andere Themen:
//   on("village_alarm", ({ player, villager, at, vampires }) => …)      Es wird Alarm geschlagen (vampires: im Vampirdorf). Bewohner können fliehen,
//                                                                       Wachen mit eigenem Script `player` angreifen; alle anderen bekommen hier einen Stups.
//   Wer in einem Vampirdorf wohnt, trägt das Schlagwort „kaw_vampire“, wer ein Dorf bewacht, „kaw_village_guard“.
// Wer mit diesem Spieler nicht spricht, den erreicht sein Antippen gar nicht erst: Kein anderes Thema muss danach fragen.
import { system, world } from "@minecraft/server";
import { emit, on } from "../../core/bus.js";
import { alive, hurt } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { everyone } from "../../core/everyone.js";
import { sound } from "../../core/fx.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard, soon } from "../../core/time.js";
import { fighter } from "../frame.js";
import { VAMPIRE, sees } from "./mob.js";
import { isVampire, shunned, TAG, vampireMode } from "./state.js";

export const GUARD = "kaw_village_guard", OWN_GOLEM = "kaw_own_golem";
const VILLAGER = "kingdomsatwar:villager", GOLEM = "minecraft:iron_golem";
const FOLK = new Set([VILLAGER, "minecraft:villager_v2"]);
const SIGHT = 10, HELP = 32, ALARM = 200;
/** Wer mit einem Vampir nichts zu schaffen haben will, und was er sagt. */
const SHY = {
  "kingdomsatwar:guild_herald": "herald", "kingdomsatwar:traveler": "merchant", "kingdomsatwar:traveling_merchant": "merchant", "minecraft:wandering_trader": "merchant",
  "kingdomsatwar:priest": "priest", "kingdomsatwar:dungeon_trader": "dungeon_trader",
};

on("person_placed", ({ entity, place, occasion }) => {
  if (!place.kind?.startsWith("village_")) return;
  if (occasion === "wache") entity.addTag(GUARD);
  if (place.kind !== "village_vampire" || entity.typeId !== VILLAGER) return;
  entity.addTag(TAG);
  entity.setProperty("kingdomsatwar:vampire", 1);
});
// Der Golem, den ein Spieler gebaut hat, dient ihm auch als Vampir
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity }) => entity.isValid && entity.addTag(OWN_GOLEM), { entityTypes: [GOLEM], eventTypes: ["minecraft:from_player"] });

export const nameOf = entity => (entity.nameTag ? entity.nameTag : { translate: entity.localizationKey });
const voice = (entity, line) => sound(entity.dimension, `entity.human_${entity.getProperty("kingdomsatwar:look") % 4 === 2 ? "female" : "male"}.${line}`, entity.location, { volume: 1.2, pitch: 0.95 + Math.random() * 0.1 });

// ------------------------------------------------------------------------------------------- Zu den Waffen
/** Der Stups: Wer keinem Script gehorcht, nimmt sich nur den vor, der ihn verletzt – also trifft ihn ein Hauch in dessen Namen. */
let nudging = false;
onDamage("Alarm", 299, hit => {
  if (nudging) hit.amount = 0.01;
});
export function provoke(entity, foe) {
  if (!alive(entity)) return;
  nudging = true;
  try {
    hurt(entity, 1, foe, "entityAttack", { quiet: true });
  } finally {
    nudging = false;
  }
}

/** Bewohner -> bis wann er schon geschrien hat (Tick) */
const cried = new Map();
/** Er ruft um Hilfe: im Dorf der Menschen die Wachen, im Vampirdorf die Vampire der Nacht. */
export function callHelp(villager, player) {
  const { dimension, location: at } = villager, vampires = villager.hasTag(TAG);
  cried.set(villager.id, system.currentTick + ALARM);
  emit("village_alarm", { player, villager, at, vampires });
  const near = options => dimension.getEntities({ location: at, maxDistance: HELP, ...options });
  const helpers = vampires ? near({ type: VAMPIRE }) : [...near({ tags: [GUARD] }), ...near({ type: GOLEM, excludeTags: [OWN_GOLEM] })];
  for (const helper of helpers) provoke(helper, player);
  return helpers.length;
}
/** Wen er hier nicht sehen will: im Dorf der Menschen Vampire, im Vampirdorf Sterbliche. */
const unwanted = (villager, player) => (villager.hasTag(TAG) ? fighter(player) && !isVampire(player) : shunned(player));

every(20, () => {
  const now = system.currentTick;
  for (const [id, until] of cried) if (until < now) cried.delete(id);
  for (const player of everyone()) {
    // Vampirdörfer gibt es nur im Vampir-Modus
    if (!isVampire(player) && !vampireMode() || !fighter(player)) continue;
    const here = { location: player.location, maxDistance: SIGHT, families: ["villager"] };
    const villager = player.dimension.getEntities(isVampire(player) ? here : { ...here, tags: [TAG] })
      .find(v => FOLK.has(v.typeId) && !cried.has(v.id) && unwanted(v, player) && !v.isSleeping && sees(v, player));
    if (!villager) continue;
    const vampire = villager.hasTag(TAG);
    actionbar(player, "§4", t(`message.kingdomsatwar.villager.alarm_${vampire ? "human" : "vampire"}`, nameOf(villager)));
    if (vampire) sound(villager.dimension, "ILLUSIONER_PREPARE_MIRROR", villager.location, { volume: 1.2, pitch: 1 });
    else voice(villager, "hurt");
    callHelp(villager, player);
  }
}, "Dorf: Alarm");

// ------------------------------------------------------------------------------------------- Kein Handel
/** Warum er nicht mit ihm spricht (Schlüssel) – oder nichts, wenn er es tut. */
export function refusal(entity, player) {
  if (FOLK.has(entity.typeId)) {
    const vampire = entity.hasTag(TAG);
    if (player.getGameMode() === "Creative" || vampire === !!isVampire(player)) return undefined;
    return `message.kingdomsatwar.villager.${vampire ? "human" : "vampire"}`;
  }
  return SHY[entity.typeId] && shunned(player) ? `message.kingdomsatwar.${SHY[entity.typeId]}.vampire` : undefined;
}
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Dorf: Absage", event => {
  const { target, player } = event, answer = refusal(target, player);
  if (!answer) return;
  event.cancel = true;
  soon(() => {
    if (!target.isValid || !player.isValid) return;
    actionbar(player, "§4", t(answer, nameOf(target)));
    if (target.hasTag(TAG)) sound(target.dimension, "entity.vampire.ambient", target.location, { volume: 1, pitch: 1 });
    else voice(target, "no");
    if (FOLK.has(target.typeId)) callHelp(target, player);
  }, "Dorf: Absage");
}));
