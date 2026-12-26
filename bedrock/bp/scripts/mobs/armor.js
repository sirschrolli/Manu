// Rüstung der Wesen (Java: Attributes.ARMOR und ARMOR_TOUGHNESS): Was ihnen angewachsen ist – Schuppen, Panzer, ein Wams –, hält schwache Hiebe besser ab als starke, nach
// derselben Formel wie die Rüstung der Spieler (core/armor.js). Ein Zäher hat vier Punkte mehr, andere legen mit `moreArmor` dazu (dungeon/mobs.js: Champions, Gepanzerte Feinde).
// Gerechnet wird mit allen Punkten zusammen, nach den Regeln des Getroffenen. Soldaten, Krieger der Reiche und Bosse rechnen in ihren eigenen Gerüsten;
// was ein Untoter von Minecraft angezogen hat, rechnet das Spiel.
// Dazu ihre Standfestigkeit (KNOCKBACK_RESISTANCE): `applyKnockback` rechnet sie selbst, wer mit `applyImpulse` zieht oder stößt, fragt `ask("firm", { entity }, 0)`.
import { ARMORED, clad, dented } from "../core/armor.js";
import { answer } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { level } from "../core/effects.js";
import * as COMBAT from "../data/combat.js";
import { TAG } from "../dungeon/tags.js";
import { fights } from "./fight.js";

const STOUT = { armor: 4, firm: 0.4 }, CHAMPION = 0.5, STONE_SKIN = 0.25, BARE = [0, 0];
const FIRM = COMBAT.FIRM ?? {};
const stout = entity => fights.get(entity.id)?.style.temper === "ZAEH";
/** Wer Wesen weitere Rüstungspunkte gibt: `fn(wesen)` nennt sie. */
const sources = [];
export const moreArmor = fn => void sources.push(fn);
onDamage("Rüstung der Wesen", 160, hit => {
  const { target } = hit;
  if (hit.amount <= 0 || !ARMORED.has(hit.cause) || target.typeId === "minecraft:player") return;
  const [own, tough] = COMBAT.ARMOR[target.typeId] ?? BARE, all = sources.reduce((sum, fn) => sum + (fn(target) || 0), own + (stout(target) ? STOUT.armor : 0));
  const [armor, hard] = dented(hit, all, tough);
  if (armor > 0) hit.amount = clad(hit, armor, hard);
});

answer("firm", ({ entity }) => {
  if (entity.typeId === "minecraft:player") return undefined;
  if (level(entity, "petrified")) return 1;
  return Math.min(1, (FIRM[entity.typeId] ?? 0) + (stout(entity) ? STOUT.firm : 0) + (entity.hasTag(TAG.champion) ? CHAMPION : 0) + STONE_SKIN * level(entity, "stone_skin"));
});
