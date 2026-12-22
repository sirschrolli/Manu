// Wer ist was? Feind, Boss, Drache, untot, Tier … (FOES aus der Java-Mod, bei Wesen von Minecraft ergänzt durch ihre Familien) – und wem gehört es.
import { world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { FOES, HARD } from "../data/foes.js";
import { LEVEL } from "../data/hero.js";

const guessed = new Map();
/** Merkmale als Buchstaben: E Feind, B Boss, M Mini-Boss, D Drache, U untot, A Gliederfüßer, W Wasserwesen, I Illager, T Tier. */
export function traits(entity) {
  const type = entity.typeId;
  let flags = guessed.get(type);
  if (flags !== undefined) return flags;
  flags = FOES[type]?.[0] ?? "";
  const family = entity.getComponent("minecraft:type_family");
  if (family) {
    const add = (letter, ...names) => {
      if (!flags.includes(letter) && names.some(name => family.hasTypeFamily(name))) flags += letter;
    };
    add("E", "monster");
    add("B", "kaw_boss", "wither", "dragon");
    add("U", "undead");
    add("A", "arthropod");
    add("W", "aquatic");
    add("I", "illager");
    if (type === "minecraft:player") flags = "";
  }
  guessed.set(type, flags);
  return flags;
}
export const is = (entity, letter) => traits(entity).includes(letter);
export const isEnemy = entity => is(entity, "E") && !owner(entity);
export const isBoss = entity => is(entity, "B");
/** Boss oder Drache (für den Drachentöter, den Glückstreffer …). */
export const isMighty = entity => is(entity, "B") || is(entity, "D");
export const isPlayer = entity => entity?.typeId === "minecraft:player";

/**
 * Kennung des Besitzers: gezähmt (ein zahmes Wesen verliert „tameable“ und trägt dafür „is_tamed“), die Eigenschaft „kaw:owner“ (Gefährten der
 * Mod) oder was ein anderes Thema dazu weiß (`answer("owner", ({ entity }) => Kennung)`, Soldaten, Bürger).
 */
export function ownerId(entity) {
  return entity.getComponent("minecraft:is_tamed")?.tamedToPlayerId ?? entity.getComponent("minecraft:tameable")?.tamedToPlayerId
    ?? entity.getDynamicProperty("kaw:owner") ?? ask("owner", { entity });
}
export function owner(entity) {
  const id = ownerId(entity);
  if (!id) return undefined;
  const found = world.getEntity(id);
  return found?.isValid && isPlayer(found) ? found : undefined;
}
export const belongs = (entity, player) => ownerId(entity) === player.id;

/** Heldenerfahrung für einen Sieg: die Hälfte der Lebenspunkte (mit der Härte der Mod), Bosse doppelt, höchstens 500. */
export function killXp(entity) {
  const known = FOES[entity.typeId];
  if (known?.[1]) return known[1];
  if (!is(entity, "E")) return 0;
  const most = entity.getComponent("minecraft:health")?.effectiveMax ?? 20;
  return Math.min(LEVEL.MAX_KILL, Math.round(Math.max(1, most * (1 + HARD.ENEMY_HEALTH) * LEVEL.KILL_SHARE) * (is(entity, "B") ? 2 : 1)));
}

/** Gegen wen eine Kraft gehen darf: Feinde und wer gerade mit dem Helden kämpft – nie Spieler, nie die Eigenen. */
const fights = new Map();       // Spieler -> Map(Wesen -> bis Tick)
export function fighting(player, entity, now) {
  if (!fights.has(player.id)) fights.set(player.id, new Map());
  fights.get(player.id).set(entity.id, now + 200);
}
export function isFoe(player, entity, now) {
  if (!alive(entity) || entity.id === player.id || isPlayer(entity) || entity.typeId === "minecraft:armor_stand" || !entity.getComponent("minecraft:health")) return false;
  if (belongs(entity, player)) return false;
  return is(entity, "E") || (fights.get(player.id)?.get(entity.id) ?? 0) > now;
}
export const foes = (player, at, radius, now) =>
  player.dimension.getEntities({ location: at, maxDistance: radius, excludeTypes: ["minecraft:item", "minecraft:xp_orb", "minecraft:arrow"] }).filter(e => isFoe(player, e, now));
world.afterEvents.playerLeave.subscribe(event => fights.delete(event.playerId));
