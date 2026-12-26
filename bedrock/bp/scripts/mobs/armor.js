// Rüstung der Wesen (Java: Attributes.ARMOR und ARMOR_TOUGHNESS): Was ihnen angewachsen ist – Schuppen, Panzer, ein Wams –, hält schwache Hiebe besser ab als starke, nach
// derselben Formel wie die Rüstung der Spieler (core/armor.js). Ein Zäher hat vier Punkte mehr. Soldaten, Krieger der Reiche und Bosse rechnen in ihren eigenen Gerüsten;
// was ein Untoter von Minecraft angezogen hat, rechnet das Spiel.
// Dazu ihre Standfestigkeit (KNOCKBACK_RESISTANCE): `applyKnockback` rechnet sie selbst, wer mit `applyImpulse` zieht oder stößt, fragt `ask("firm", { entity }, 0)`.
import { through } from "../core/armor.js";
import { ARMORED } from "../core/attributes.js";
import { answer } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { level } from "../core/effects.js";
import * as COMBAT from "../data/combat.js";
import { TAG } from "../dungeon/tags.js";
import { fights } from "./fight.js";

const STOUT = { armor: 4, firm: 0.4 }, CHAMPION = 0.5, STONE_SKIN = 0.25, BARE = [0, 0];
const FIRM = COMBAT.FIRM ?? {};
const stout = entity => fights.get(entity.id)?.style.temper === "ZAEH";
onDamage("Rüstung der Wesen", 108, hit => {
  if (hit.amount <= 0 || !ARMORED.has(hit.cause)) return;
  const [armor, hard] = COMBAT.ARMOR[hit.target.typeId] ?? BARE, points = armor + (stout(hit.target) ? STOUT.armor : 0);
  if (points > 0) hit.amount *= through(hit.amount, points, hard);
});

answer("firm", ({ entity }) => {
  if (entity.typeId === "minecraft:player") return undefined;
  if (level(entity, "petrified")) return 1;
  return Math.min(1, (FIRM[entity.typeId] ?? 0) + (stout(entity) ? STOUT.firm : 0) + (entity.hasTag(TAG.champion) ? CHAMPION : 0) + STONE_SKIN * level(entity, "stone_skin"));
});
