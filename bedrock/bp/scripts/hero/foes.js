// Wer ist was? Feind, Boss, Drache, untot, Tier … (FOES aus der Java-Mod, bei Wesen von Minecraft ergänzt durch ihre Familien).
import { world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { belongs, owner } from "../core/owner.js";
import { FOES, HARD } from "../data/foes.js";
import { LEVEL } from "../data/hero.js";

const guessed = new Map();
/** Merkmale als Buchstaben: E Feind, B Boss (siehe unten), M Mini-Boss, D Drache, U untot, A Gliederfüßer, W Wasserwesen, I Illager, T Tier. */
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
    // „Boss“ meint hier Javas `HeroSkills.mighty`: Drachen, Erzmagier, König, Herrscher, Aschenkönig, Enderdrache. Die stehen so in FOES – Hüter, Weltenbosse und
    // Mini-Bosse gehören nicht dazu, auch wenn sie dasselbe Gerüst haben (kaw_boss). Hinrichtung und Goldregen wirken auf sie
    // (und „wither“ heißt bei Minecraft auch die Familie des gewöhnlichen Witherskeletts)
    if (!FOES[type]) add("B", "kaw_boss", "wither", "dragon");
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
export { belongs, owner };
export const isPlayer = entity => entity?.typeId === "minecraft:player";


/** Schleime teilen sich, und jeder zählt nach seiner Größe (1, 2 oder 4): Der große hat 16 Lebenspunkte, der kleine einen. */
const SLIME = /^minecraft:(slime|magma_cube)$/;
/**
 * Heldenerfahrung für einen Sieg: die Hälfte der Lebenspunkte (mit der Härte der Mod), Bosse doppelt, höchstens 500.
 * `life`: So viel Leben hatte ein Boss gerade (Dungeonstufe, Mitstreiter); ohne die Angabe zählt das übliche.
 */
export function killXp(entity, life) {
  if (SLIME.test(entity.typeId)) return Math.max(1, Math.round((entity.getComponent("minecraft:variant")?.value ?? 1) ** 2 * (1 + HARD.ENEMY_HEALTH) * LEVEL.KILL_SHARE));
  const known = FOES[entity.typeId];
  if (life && known) return Math.min(LEVEL.MAX_KILL, Math.round(Math.max(1, life * LEVEL.KILL_SHARE) * (known[0].includes("B") ? 2 : 1)));
  if (known?.[1]) return known[1];
  if (!is(entity, "E")) return 0;
  const most = entity.getComponent("minecraft:health")?.effectiveMax ?? 20;
  return Math.min(LEVEL.MAX_KILL, Math.round(Math.max(1, most * (1 + HARD.ENEMY_HEALTH) * LEVEL.KILL_SHARE) * (is(entity, "B") ? 2 : 1)));
}

/** Schleudert ein Wesen mit dieser Geschwindigkeit (Blöcke je Tick, wie in Java): Waagerecht gibt das Spiel nur vier Zehntel weiter (gemessen). */
export const fling = (entity, dir, speed, lift) => alive(entity) && entity.applyKnockback({ x: (dir.x * speed) / 0.4, z: (dir.z * speed) / 0.4 }, lift);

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
