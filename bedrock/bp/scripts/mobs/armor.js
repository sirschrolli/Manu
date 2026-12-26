// Rüstung der Wesen (Java: Attributes.ARMOR und ARMOR_TOUGHNESS): Was ihnen angewachsen ist – Schuppen, Panzer, ein Wams –, hält schwache Hiebe besser ab als starke, nach
// derselben Formel wie die Rüstung der Spieler (core/armor.js). Ein Zäher hat vier Punkte mehr. Soldaten, Krieger der Reiche und Bosse rechnen in ihren eigenen Gerüsten;
// was ein Untoter von Minecraft angezogen hat, rechnet das Spiel.
import { through } from "../core/armor.js";
import { ARMORED } from "../core/attributes.js";
import { onDamage } from "../core/damage.js";
import { ARMOR } from "../data/combat.js";
import { fights } from "./fight.js";

const STOUT = 4, BARE = [0, 0];
onDamage("Rüstung der Wesen", 108, hit => {
  if (hit.amount <= 0 || !ARMORED.has(hit.cause)) return;
  const [armor, hard] = ARMOR[hit.target.typeId] ?? BARE, points = armor + (fights.get(hit.target.id)?.style.temper === "ZAEH" ? STOUT : 0);
  if (points > 0) hit.amount *= through(hit.amount, points, hard);
});
