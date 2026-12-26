// Die Belagerungswaffen und Fahrzeuge und ihre Werte (Java: siege/SiegeType). Reine Zahlen.
//   health, speed (Blöcke je Tick), turn (Grad je Tick), reload (Ticks), release (Ticks vom Abzug bis zum Abwurf), ammo, per (Stück je Schuss), capacity,
//   min/max (Abschusstempo), angle (Abwurfwinkel), damage, breaks (Halbmesser der Bresche), blast (Halbmesser gegen Wesen), firm (bis zu dieser Festigkeit bricht Mauerwerk),
//   fall (Schwerkraft des Geschosses je Tick; ein Bolzen fliegt fast gerade, siehe tools/kaw/minds/siege_projectile.json),
//   wide, tall, hitch (wo die Leine angreift, vor der Mitte), drag (Langsamkeit des Zugtiers, −1: keine)
const S = "kingdomsatwar:";
export const GRAVITY = 0.05, DRAG = 0.99;
export const SIEGE = {
  catapult: { health: 120, speed: 0.055, turn: 2.2, reload: 100, release: 4, ammo: `${S}siege_stone`, per: 1, capacity: 16, min: 1, max: 2.2, angle: 42, damage: 14, breaks: 1.5, blast: 3, firm: 6, wide: 2.2, tall: 2.35, hitch: 1.15, drag: 1, lobs: true, shot: 0 },
  trebuchet: { health: 220, speed: 0.03, turn: 1, reload: 220, release: 9, ammo: `${S}siege_stone`, per: 2, capacity: 16, min: 1.6, max: 3.2, angle: 50, damage: 24, breaks: 2.3, blast: 4, firm: 9, wide: 2.7, tall: 5, hitch: 1.45, drag: 2, lobs: true, shot: 1 },
  ballista: { health: 90, speed: 0.075, turn: 3, reload: 60, release: 1, ammo: `${S}ballista_bolt`, per: 1, capacity: 24, min: 3.6, max: 3.6, damage: 18, wide: 1.8, tall: 1.5, hitch: 0.95, drag: 0, shot: 2, fall: 0.02 },
  battering_ram: { health: 260, speed: 0.065, turn: 2, reload: 34, release: 5, per: 0, capacity: 0, damage: 9, wide: 2.4, tall: 2.6, hitch: 2.7, drag: 1, key: "ram" },
  siege_tower: { health: 300, speed: 0.035, turn: 0.9, reload: 20, per: 0, capacity: 0, wide: 2.9, tall: 11.5, hitch: 1.5, drag: 3, vehicle: true, seats: 9 },
  wagon: { health: 90, speed: 0, turn: 3, reload: 20, per: 0, capacity: 0, wide: 2.4, tall: 2.6, hitch: 3.15, drag: -1, vehicle: true, seats: 5, sits: true },
};
for (const [id, type] of Object.entries(SIEGE)) Object.assign(type, { id, fall: type.fall ?? GRAVITY, key: type.key ?? id, entity: S + id, seats: type.seats ?? 1 });
export const ENGINES = Object.values(SIEGE).map(type => type.entity);
export const typeOf = entity => SIEGE[entity.typeId.slice(S.length)];
/** So weit vor der Mitte geht das Zugtier – mindestens so weit, dass es auch schräg davor nicht ins Gestell gerät. */
export const towLength = type => Math.max(type.hitch + 0.8, (type.wide / 2 + 0.75) * 1.42);
/** Was von einer zerschlagenen Waffe übrig bleibt: [Kennung, mindestens, höchstens]. */
export const SALVAGE = {
  catapult: [["oak_planks", 3, 5], ["stick", 2, 4], ["string", 0, 1], ["iron_nugget", 2, 4]],
  trebuchet: [["oak_planks", 6, 9], ["stick", 3, 6], ["iron_nugget", 4, 8], ["iron_ingot", 0, 1]],
  ballista: [["oak_planks", 2, 4], ["stick", 2, 3], ["string", 0, 1], ["iron_nugget", 2, 4]],
  battering_ram: [["oak_planks", 4, 7], ["stick", 2, 4], ["iron_nugget", 3, 6]],
  siege_tower: [["oak_planks", 8, 13], ["stick", 4, 7], ["leather", 1, 3], ["ladder", 0, 2], ["iron_nugget", 4, 8]],
  wagon: [["oak_planks", 3, 6], ["stick", 2, 4], ["white_wool", 0, 2], ["iron_nugget", 2, 4]],
};
