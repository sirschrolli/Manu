// Ein Wesen antippen (rechte Maustaste, Knopf auf dem Handy):
//
//   touch("kingdomsatwar:raven", [
//     { name: "feed", when: ({ entity, player, item, sneaking }) => …, run: ({ entity, player, item }) => … },
//   ]);
//
// Die erste Regel, die passt, gewinnt; dann geschieht sonst nichts (kein Aufsitzen). Passt keine, macht das Spiel weiter wie immer. Damit am
// Handy ein Knopf erscheint, steht dieselbe Regel auch im Verhalten des Wesens (minecraft:interact, Ereignis „kaw:touch_<name>“, Text
// „action.interact.kaw.<name>“). `when` darf nur lesen.
import { world } from "@minecraft/server";
import { onDamage } from "../core/damage.js";
import { ownerId } from "../core/owner.js";
import { mountBelow } from "../core/riding.js";
import { guard, now, report, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { isWeapon } from "../gear/use.js";
import { touches } from "./inputs.js";

const rules = new Map();
export function touch(ids, list) {
  for (const id of [ids].flat()) rules.set(id, [...(rules.get(id) ?? []), ...list]);
}

/** Wesen -> { at: wann zuletzt angetippt, acted: wann zuletzt etwas geschah } */
const lately = new Map();
/** Was dichter aufeinander folgt (Ticks), ist die gehaltene Taste: Sie zählt einmal und erst nach einer Sekunde wieder. Wer Futter oder Knochen gibt, klickt aber gern, so
 *  schnell er kann – das kommt genauso dicht. Da zählt es alle acht Ticks, sonst nähme das Tier nur das erste Stück. */
const PAUSE = 5, SECOND = 20, SERVES = 8, GIVES = new Set(["bone", "feed", "gem", "treat", "repair"]);
export function counts(entity, rule) {
  const tick = now(), last = lately.get(entity.id), holds = !!last && tick - last.at <= PAUSE && tick - last.acted < (GIVES.has(rule.name) ? SERVES : SECOND);
  lately.set(entity.id, { at: tick, acted: holds ? last.acted : tick });
  return !holds;
}
const handOf = player => player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");

function find(entity, player, item, only) {
  const touchOf = { entity, player, item, sneaking: player.isSneaking };
  for (const rule of rules.get(entity.typeId) ?? []) {
    if (only && rule.name !== only) continue;
    try {
      if (!rule.when || rule.when(touchOf)) return rule;
    } catch (error) {
      report(`Antippen ${entity.typeId} ${rule.name}`, error);
    }
  }
  return undefined;
}

function run(rule, entity, player) {
  soon(() => {
    if (entity.isValid && player.isValid) rule.run({ entity, player, item: handOf(player), sneaking: player.isSneaking });
  }, `Antippen ${rule.name}`);
}

world.beforeEvents.playerInteractWithEntity.subscribe(guard("Antippen", event => {
  const { target, player, itemStack } = event;
  if (!target?.isValid || !rules.has(target.typeId)) return;
  const rule = find(target, player, itemStack);
  if (!rule) return;
  event.cancel = true;
  if (counts(target, rule)) run(rule, target, player);
}));

// Der zweite Weg über das Verhalten: Simulierte Spieler lösen das Ereignis oben nicht aus.
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (!eventId.startsWith("kaw:touch_") || !entity.isValid || !rules.has(entity.typeId)) return;
  if (now() - (lately.get(entity.id)?.at ?? -100) <= PAUSE) return;
  lately.set(entity.id, { at: now(), acted: now() });
  const player = entity.dimension.getPlayers({ location: entity.location, maxDistance: 12 }).sort((a, b) => dist(a.location, entity.location) - dist(b.location, entity.location))[0];
  const rule = player && find(entity, player, handOf(player), eventId.slice(10));
  if (rule) run(rule, entity, player);
});
world.afterEvents.entityRemove.subscribe(event => lately.delete(event.removedEntityId));

// Am Handy ist ein Tipp auf ein Wesen für das Spiel ein Schlag. Wer so sein eigenes Tier berührt oder einem wilden Futter hinhält, meint es gut: Der
// Schlag fällt aus, und es geschieht, was sonst der Knopf täte (aufsitzen, füttern, Befehl). Mit einer Waffe in der Hand geschieht dem eigenen Tier nichts.
const TREATS = new Set(["feed", "bone", "gem", "treat"]);
const ARMS = /_(sword|axe|pickaxe|shovel|hoe|spear)$|trident|mace$|bow$/;
/** Hält er etwas in der Hand, womit man zuschlägt? */
export const armed = stack => !!stack && (isWeapon(stack) || ARMS.test(stack.typeId));
/** Damit will er etwas anderes als aufsitzen (das kann nur der Knopf des Spiels). */
const TACK = /saddle|barding|armor|lead$|shears|name_tag|chest$|apple|carrot|wheat|hay|sugar/;
onDamage("Antippen am Handy", 1, hit => {
  const { target, attacker, weapon } = hit;
  if (!hit.melee || hit.scripted || attacker.typeId !== "minecraft:player" || !touches(attacker)) return;
  const own = ownerId(target) === attacker.id, strikes = armed(weapon);
  const rule = strikes || !rules.has(target.typeId) ? undefined : find(target, attacker, weapon);
  if (!own && !(rule && TREATS.has(rule.name))) return;
  hit.cancel = true;
  if (strikes || mountBelow(attacker)?.id === target.id) return;
  if (!counts(target, rule ?? {})) return;
  if (rule) run(rule, target, attacker);
  else if (!attacker.isSneaking && !TACK.test(weapon?.typeId ?? "")) soon(() => target.isValid && attacker.isValid && !mountBelow(attacker) && target.getComponent("minecraft:rideable")?.addRider(attacker), "Aufsitzen am Handy");
});

/** Nimmt ein Stück aus der Hand (im Kreativmodus nicht). */
export function consume(player) {
  if (player.getGameMode() === "Creative") return;
  const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
  if (!slot?.hasItem()) return;
  if (slot.amount > 1) slot.amount -= 1;
  else slot.setItem(undefined);
}
