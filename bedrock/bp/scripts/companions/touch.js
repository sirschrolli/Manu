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
import { guard, now, report, soon } from "../core/time.js";
import { dist } from "../core/vec.js";

const rules = new Map();
export function touch(ids, list) {
  for (const id of [ids].flat()) rules.set(id, [...(rules.get(id) ?? []), ...list]);
}

const lately = new Map();                                                    // Wesen -> wann zuletzt angetippt (gedrückt halten zählt einmal)
const PAUSE = 5;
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
  const last = lately.get(target.id);
  lately.set(target.id, now());
  if (last === undefined || now() - last > PAUSE) run(rule, target, player);
}));

// Der zweite Weg über das Verhalten: Simulierte Spieler lösen das Ereignis oben nicht aus.
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (!eventId.startsWith("kaw:touch_") || !entity.isValid || !rules.has(entity.typeId)) return;
  if (now() - (lately.get(entity.id) ?? -100) <= PAUSE) return;
  lately.set(entity.id, now());
  const player = entity.dimension.getPlayers({ location: entity.location, maxDistance: 12 }).sort((a, b) => dist(a.location, entity.location) - dist(b.location, entity.location))[0];
  const rule = player && find(entity, player, handOf(player), eventId.slice(10));
  if (rule) run(rule, entity, player);
});
world.afterEvents.entityRemove.subscribe(event => lately.delete(event.removedEntityId));

/** Nimmt ein Stück aus der Hand (im Kreativmodus nicht). */
export function consume(player) {
  if (player.getGameMode() === "Creative") return;
  const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
  if (!slot?.hasItem()) return;
  if (slot.amount > 1) slot.amount -= 1;
  else slot.setItem(undefined);
}
