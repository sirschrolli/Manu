// Die Rollen der Krieger eines Reichs, mit den Zahlen aus der Java-Mod (WarriorRole). Eine eigene Datei ohne jede Abhängigkeit: Schon beim Laden der Scripts wird danach gefragt.
const S = "kingdomsatwar:", M = "minecraft:";
/** engage: so weit vom Posten stellt er jemanden; walks: geht umher; posted: bleibt auf dem Wehrgang stehen. */
export const ROLES = {
  footman: { health: 30, armor: 9, tough: 0, attack: 3, speed: 0.3, stand: 0.1, faces: 3, engage: 40, walks: true, shielded: true, main: `${M}iron_sword` },
  archer: { health: 24, armor: 4, tough: 0, attack: 2, speed: 0.31, stand: 0, faces: 3, engage: 4, ranged: true, posted: true, main: `${M}bow` },
  crossbowman: { health: 28, armor: 9, tough: 0, attack: 2, speed: 0.28, stand: 0.1, faces: 2, engage: 4, ranged: true, crossbow: true, posted: true, main: `${M}crossbow` },
  knight: { health: 50, armor: 16, tough: 4, attack: 4, speed: 0.28, stand: 0.5, faces: 2, engage: 14, shielded: true, main: `${S}steel_sword` },
  captain: { health: 60, armor: 14, tough: 3, attack: 5, speed: 0.3, stand: 0.4, faces: 1, engage: 40, walks: true, main: `${S}steel_axe` },
  lord: { health: 1200, armor: 12, tough: 4, attack: 8, speed: 0.3, stand: 0.95, faces: 1, engage: 12 },
};
for (const [id, role] of Object.entries(ROLES)) role.id = id;
export const WARRIORS = Object.keys(ROLES).map(id => `${S}realm_${id}`);
