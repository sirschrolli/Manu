// Zahme Begleiter (Java: Companions, CompanionBird und die TamableAnimals der Mod). Alle gehorchen gleich:
//   ihr Lieblingsfutter     zähmt sie (mit Glück; Scheue nur, wer sich geduckt nähert), später heilt es
//   Antippen                sitzen oder folgen
//   Junge zahmer Eltern     gehören demselben Herrn
// Was eine Art besonders macht, steht in ihrer eigenen Datei:
//
//   pet("kingdomsatwar:raven", {
//     food: ["minecraft:gold_nugget"], chance: 5,      bis 1.0 zähmte einer von so vielen Bissen; seit Java 1.1 rechnet taming.js daraus
//     shy: state => …,                                 nur geduckt; wer aufrecht kommt, vor dem geschieht das
//     refuses: (state, player) => …,                   von dem nimmt er nichts (true)
//     heal: 4,                                         so viel heilt ein Bissen (Zahl oder item => Zahl)
//     rest: "sit",                                     Haltung beim Sitzen (data/looks.js)
//     sits: true,                                      setzt sich nach dem Zähmen erst einmal hin
//     hint: "kaw.begleiter.raven.hint",                Hinweis im Chat nach dem Zähmen
//     tick: (state, owner) => …, every: 10,            solange er geladen ist (`owner`: sein Herr, wenn er da ist)
//     order: (state, mode) => …                        schaltet selbst um (Vögel, Mimik); sonst die Ereignisse kaw:be_follow und kaw:be_sit
//     ordered: (state, mode) => …                      danach, wenn noch etwas zu tun ist
//     rules: [ … ]                                     weitere Regeln fürs Antippen (companions/touch.js), vor „Befehl“
//   });
import { ItemStack } from "@minecraft/server";
import { answer, on } from "../core/bus.js";
import { pose } from "../core/body.js";
import { heal, health } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { later, report } from "../core/time.js";
import { facing } from "../core/vec.js";
import { bond, companionButton, feelings, isTame, nameOf, note, onCall, ownerId, ownerName, ownerOf, owns, presentOwner, welcome } from "./bond.js";
import { creature, creatureOf } from "./creatures.js";
import { wins } from "./taming.js";
import { consume, touch } from "./touch.js";

export const FOLLOW = 0, SIT = 1, WILD = 2;
const MODE = "kingdomsatwar:mode";

const pets = new Set();
export const petOf = creatureOf;
export const isPet = entity => pets.has(entity?.typeId);
export const modeOf = entity => entity.getProperty(MODE) ?? WILD;
export const isYoung = entity => entity.hasComponent("minecraft:is_baby");

// ------------------------------------------------------------------------------------------- Befehle
/** Folgen oder sitzen. */
export function order(state, mode, player) {
  const { pet, kind: k } = state;
  state.foe = undefined;
  if (k.order) k.order(state, mode);
  else pet.triggerEvent(mode === SIT ? "kaw:be_sit" : "kaw:be_follow");
  if (k.rest) pose(pet, k.rest, mode === SIT);
  k.ordered?.(state, mode);
  note(pet, mode);
  if (player) actionbar(player, "§7", nameOf(pet), "§7: ", t(mode === SIT ? "kaw.begleiter.mode.sit" : "kaw.begleiter.mode.follow"));
}

/** Ab jetzt führt ihn das Script (keine eigenen Wege) – bis `resume`. */
export function busy(state) {
  state.busy = true;
  state.pet.triggerEvent("kaw:be_busy");
}
/** Zurück zu dem, was sein Herr ihm aufgetragen hat – oder, wild, zu seinen eigenen Wegen. */
export function resume(state) {
  state.busy = false;
  if (state.pet.isValid) state.pet.triggerEvent(!isTame(state.pet) ? "kaw:go" : modeOf(state.pet) === SIT ? "kaw:be_sit" : "kaw:be_follow");
}

/** Ein Bissen aus der Hand: Krümel vor dem Maul, ein Laut. */
export function nibble(state, id) {
  const { pet, kind: k } = state, ahead = facing(pet.getRotation().y), size = pet.getAABB().extent;
  particle(pet.dimension, "item", { x: pet.location.x + ahead.x * size.x, y: pet.location.y + size.y * 1.4, z: pet.location.z + ahead.z * size.x }, { block: FOOD_COLOR[id] ?? "minecraft:hay_block", count: 5, spread: 0.1, speed: 0.04 });
  if (k.eats) k.eats(state);
  else sound(pet.dimension, "random.eat", pet.location, { volume: 0.7, pitch: 1.1 });
}
/** Farbe der Krümel: ein Block, der so aussieht wie das Futter. */
const FOOD_COLOR = {
  "minecraft:gold_nugget": "minecraft:gold_block", "minecraft:gold_ingot": "minecraft:gold_block", "minecraft:magma_cream": "minecraft:magma", "minecraft:red_mushroom": "minecraft:red_mushroom_block",
  "minecraft:brown_mushroom": "minecraft:brown_mushroom_block", "minecraft:seagrass": "minecraft:dried_kelp_block", "minecraft:kelp": "minecraft:dried_kelp_block",
  ...Object.fromEntries(["rabbit", "chicken", "mutton", "beef", "porkchop"].map(id => [`minecraft:${id}`, "minecraft:pink_terracotta"])), "kingdomsatwar:venison": "minecraft:nether_wart_block",
};

/** Gehört ab jetzt `player`: volles Leben, Herzen, Begrüßung. Für Proben und andere Themen auch ohne Futter. */
export function tame(state, player, mode = state.kind.sits === false ? FOLLOW : SIT) {
  const { pet, kind: k } = state;
  bond(pet, player, mode);
  const taming = pet.getComponent("minecraft:tameable");
  if (taming) taming.tame(player);
  else pet.triggerEvent("minecraft:on_tame");
  later(1, () => {
    if (!pet.isValid) return;
    const h = health(pet);
    h?.setCurrentValue(h.effectiveMax);
  }, "Leben nach dem Zähmen");
  order(state, mode);
  k.tamed?.(state, player);
  feelings(pet, true);
  if (k.welcome) k.welcome(state, player);
  else welcome(player, pet, k.hint);
}

/** Er hält einem Wilden sein Lieblingsfutter hin (Proben rufen es selbst). */
export function offer(state, player, item) {
  const { pet, kind: k } = state;
  if (k.refuses?.(state, player)) return undefined;
  if (k.shy && !player.isSneaking) return k.shy(state, player);
  consume(player);
  nibble(state, item.typeId);
  if (wins(pet, player, k.chance)) return tame(state, player);
  feelings(pet, false);
  return k.refused?.(state, player);
}

/** Was das Spiel selbst mit einem Tier anstellt: Namensschild, Leine … */
const TOOLS = new Set(["name_tag", "lead", "shears", "saddle", "chest"].map(id => `minecraft:${id}`));
const hurtNow = entity => {
  const h = health(entity);
  return !!h && h.currentValue < h.effectiveMax;
};

/** Kennung -> womit man es zähmt; die drei von Minecraft, die mit Futter zahm werden, stehen gleich da. Was sich erst einen Kampf liefert, steht nicht dabei. */
const FOODS = new Map([["minecraft:wolf", "minecraft:bone"], ["minecraft:cat", "minecraft:cod"], ["minecraft:parrot", "minecraft:wheat_seeds"]]);
answer("tames", ({ id }) => FOODS.get(id));

export function pet(ids, k) {
  const list = [ids].flat();
  for (const id of list) {
    pets.add(id);
    if (k.food && !k.refuses) FOODS.set(id, k.food[0]);
  }
  const foods = new Set(k.food);
  touch(list, [
    {
      name: "feed", when: ({ entity, item }) => foods.has(item?.typeId) && (isTame(entity) ? hurtNow(entity) : !isYoung(entity)),
      run({ entity, player, item }) {
        const state = petOf(entity);
        if (!foods.has(item?.typeId)) return;
        if (!isTame(entity)) return offer(state, player, item);
        consume(player);
        nibble(state, item.typeId);
        heal(entity, typeof k.heal === "function" ? k.heal(item) : k.heal ?? 4, { plain: true });
        k.healed?.(state, player);
      },
    },
    ...(k.rules ?? []),
    {
      name: "command", when: ({ entity, player, item }) => k.tap !== false && owns(player, entity) && !TOOLS.has(item?.typeId) && !foods.has(item?.typeId),
      run: ({ entity, player }) => order(petOf(entity), modeOf(entity) === SIT ? FOLLOW : SIT, player),
    },
    {
      name: "stranger", when: ({ entity, player, item }) => isTame(entity) && !owns(player, entity) && !item,
      run: ({ entity, player }) => actionbar(player, "§7", t("kaw.begleiter.not_yours", nameOf(entity), ownerName(entity))),
    },
  ]);
  creature(list, {
    ...k,
    spawn(state, cause) {
      if (cause === "Born") later(2, () => state.pet.isValid && inherit(state), "Junges");
      k.spawn?.(state, cause);
    },
    tick: state => k.tick?.(state, isTame(state.pet) ? presentOwner(state.pet) : undefined),
  });
}

/** Auch der Zwilling, den das Talent „Hirte“ dazugibt, gehört dem Herrn seiner Eltern (in Java bringt ihn das Spiel selbst zur Welt; hier ist er nur erschienen). */
on("twin_born", ({ baby, twin }) => later(4, () => {
  if (!baby.isValid || !twin.isValid || !isTame(baby) || isTame(twin)) return;
  if (isPet(twin)) inherit(petOf(twin));
  else if (ownerOf(baby)) twin.getComponent("minecraft:tameable")?.tame(ownerOf(baby));
}, "Zwilling"));
/** Ein Junges zahmer Eltern gehört ihrem Herrn. Meist weiß das Spiel schon, wem; sonst sagen es die Eltern daneben (sie laufen ihrem Herrn bald nach, darum gleich fragen). */
function inherit(state) {
  const { pet: young } = state;
  const parent = young.dimension.getEntities({ location: young.location, maxDistance: 5, type: young.typeId }).find(e => e.id !== young.id && isTame(e));
  const id = ownerId(young) ?? (parent && ownerId(parent)), owner = ownerOf(young) ?? (parent && ownerOf(parent));
  if (id === undefined) return;
  if (owner) {
    bond(young, owner, FOLLOW);
    young.getComponent("minecraft:tameable")?.tame(owner);
  } else {                                                                   // der Herr ist gerade nicht im Spiel
    young.setDynamicProperty("kaw:owner", id);
    young.setDynamicProperty("kaw:owner_name", parent && ownerName(parent));
  }
  // Hält das Spiel es schon für zahm, schweigt es dazu: Was Zahme ausmacht, bekommt es darum auf jeden Fall
  young.triggerEvent("minecraft:on_tame");
  order(state, FOLLOW);
}

// ------------------------------------------------------------------------------------------- Rufen und Menü
onCall(entity => {
  if (isPet(entity)) order(petOf(entity), FOLLOW);
});
companionButton(entity => {
  if (!isPet(entity)) return undefined;
  const sits = modeOf(entity) === SIT;
  return [{ text: t(sits ? "kaw.begleiter.do.follow" : "kaw.begleiter.do.sit"), run: player => order(petOf(entity), sits ? FOLLOW : SIT, player) }];
});

// ------------------------------------------------------------------------------------------- Kleine Helfer für die Arten
/** Lässt etwas aus dem Maul fallen, zum Herrn hin. */
export function present(entity, id, owner, amount = 1) {
  const ahead = facing(entity.getRotation().y), size = entity.getAABB().extent;
  try {
    const item = entity.dimension.spawnItem(new ItemStack(id, amount), { x: entity.location.x + ahead.x * size.x, y: entity.location.y + size.y * 1.2, z: entity.location.z + ahead.z * size.x });
    if (owner) {
      const d = { x: owner.location.x - entity.location.x, z: owner.location.z - entity.location.z }, l = Math.hypot(d.x, d.z) || 1;
      item.applyImpulse({ x: d.x / l * 0.12, y: 0.18, z: d.z / l * 0.12 });
    }
    return item;
  } catch (error) {
    report("Fund", error);
    return undefined;
  }
}
