// Die Rollen der Krieger eines Reichs (Java: war/WarriorRole). Ihre Zahlen kommen aus der Java-Mod (data/reiche.js), hier steht, was die Scripts sonst von ihnen wissen müssen. Eine
// eigene Datei, die sonst von nichts abhängt: Schon beim Laden der Scripts wird danach gefragt.
import { ROLES as NUMBERS } from "../../data/reiche.js";

const S = "kingdomsatwar:", M = "minecraft:", set = text => new Set(text.split(" "));
/** Wer umhergeht, solange ihn niemand braucht; wer mit dem Bogen schießt, mit der Armbrust, wirft oder zaubert; wer den anderen hilft; wer im Sattel sitzt. */
const WALKS = set("footman captain pikeman greatsword halberdier berserker healer lancer horse_archer scout"), ARCHERS = set("archer longbowman horse_archer"), CROSSBOWS = set("crossbowman pavisier dragonhunter"),
  THROWERS = set("firepot battlemage"), HELPERS = set("healer drummer bannerman"), RIDERS = set("lancer horse_archer"), CLOSE = set("knight guard");
/** Was er als Waffe führt: Ihr Schaden zählt zu seinem, und selten lässt er sie fallen (zu sehen ist sie an seiner Gestalt). */
const ARMS = {
  footman: `${M}iron_sword`, scout: `${M}iron_sword`, archer: `${M}bow`, longbowman: `${M}bow`, horse_archer: `${M}bow`, crossbowman: `${M}crossbow`, pavisier: `${M}crossbow`, dragonhunter: `${M}crossbow`, pikeman: `${M}iron_spear`,
  halberdier: `${S}steel_halberd`, guard: `${S}steel_halberd`, greatsword: `${S}steel_sword`, knight: `${S}steel_sword`, captain: `${S}steel_sword`, berserker: `${S}steel_axe`,
};
/** engage: so weit vom Posten stellt er jemanden; walks: geht umher; posted: bleibt auf dem Wehrgang stehen. */
export const ROLES = {};
for (const [id, own] of Object.entries(NUMBERS)) {
  if (!own.health) continue;                                               // (der Gesandte kämpft nicht)
  const archer = ARCHERS.has(id), crossbow = CROSSBOWS.has(id), mounted = RIDERS.has(id), ranged = archer || crossbow || THROWERS.has(id), { health, armor, tough, attack, speed, stand } = own;
  ROLES[id] = { id, health, armor, tough, attack, speed, stand, faces: 96, archer, crossbow, ranged, mounted, support: HELPERS.has(id), walks: WALKS.has(id), posted: ranged && !mounted,
    engage: CLOSE.has(id) ? 14 : ranged && !mounted ? 4 : 40, shielded: id === "footman" || id === "knight", main: ARMS[id], beast: id === "hound" || id === "chariot" };
}
ROLES.lord = { id: "lord", health: 1200, armor: 12, tough: 4, attack: 8, speed: 0.3, stand: 0.95, faces: 1, engage: 12 };
export const WARRIORS = Object.keys(ROLES).map(id => `${S}realm_${id}`);
