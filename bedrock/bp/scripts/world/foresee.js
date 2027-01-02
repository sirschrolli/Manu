// Das Land kennen, bevor es entsteht: Landschaft und Höhe des Bodens an jeder Stelle der Oberwelt, allein aus dem Weltsamen – ohne einen Chunk zu laden oder zu
// erzeugen. Gemessen auf Mojangs Server (tests/lang/ahnung.js): in unerzeugtem Land auf den Block genau.
//
//   const land = yield* foresee(dimension, x, z);              // { biome: "kingdomsatwar:mc_plains", y: 66, low: false } oder undefined
//   const area = yield* survey(dimension, x0, z0, x1, z1);     // { least, most, low: Anteil am oder unter Wasser, spread, points }
//
// `y` ist der oberste Block des Bodens, bei Wasser dessen Spiegel (62); `low`: Wasser oder gerade eben am Ufer. In Land, das es schon gibt, zählen Baumkronen mit –
// dort lieber nachsehen (ground.js).
//
// So geht es: Die Suche des Spiels nach einer Landschaft fängt an der gefragten Stelle selbst an und nennt die Höhe des Bodens gleich mit. Man muss nur die richtige
// Landschaft nennen; darum stehen die, die zuletzt gestimmt haben, in der Liste vorn. Eine Frage kostet unter einer Millisekunde.
import { BiomeTypes } from "@minecraft/server";

const BOX = { boundingSize: { x: 128, y: 128, z: 128 } }, SEA = 62, STEP = 6;
/** Welt -> ihre Landschaften, die wahrscheinlichste zuerst */
const likely = new Map();
/** Fragt nach einer Landschaft genau hier; die Höhe oder undefined */
function ask(dimension, biome, x, z) {
  try {
    const at = dimension.calculateClosestBiomeFromSeed({ x, y: 64, z }, biome, BOX);
    return at && at.x === x && at.z === z ? at.y : undefined;
  } catch {
    return undefined;                                                      // (diese Landschaft gibt es in dieser Welt nicht)
  }
}

/** Landschaft und Höhe an einer Stelle. Gibt nach ein paar Fehlversuchen für den Tick ab. */
export function* foresee(dimension, x, z) {
  let list = likely.get(dimension.id);
  // (neues Land besteht aus den Zwillingslandschaften: zuerst nach ihnen fragen)
  if (!list) likely.set(dimension.id, (list = BiomeTypes.getAll().map(type => type.id).sort((a, b) => b.startsWith("kingdomsatwar:mc_") - a.startsWith("kingdomsatwar:mc_"))));
  [x, z] = [Math.floor(x), Math.floor(z)];
  for (let i = 0; i < list.length; i++) {
    const biome = list[i], y = ask(dimension, biome, x, z);
    if (y === undefined) {
      if (i % STEP === STEP - 1) yield;
      continue;
    }
    if (i) {
      list.splice(i, 1);
      list.unshift(biome);
    }
    return { biome, y: y - 1, low: y - 1 <= SEA };
  }
  return undefined;
}

/** Ein ganzes Stück Land, an `many` mal `many` Stellen befragt */
export function* survey(dimension, x0, z0, x1, z1, many = 5) {
  const points = [];
  let least = Infinity, most = -Infinity, low = 0;
  for (let i = 0; i < many; i++) {
    for (let k = 0; k < many; k++) {
      const x = Math.round(x0 + ((x1 - x0) * i) / (many - 1)), z = Math.round(z0 + ((z1 - z0) * k) / (many - 1)), land = yield* foresee(dimension, x, z);
      if (!land) continue;
      points.push({ x, z, ...land });
      least = Math.min(least, land.y);
      most = Math.max(most, land.y);
      if (land.low) low++;
      if (points.length % 4 === 0) yield;
    }
  }
  return points.length ? { least, most, low: low / points.length, spread: most - least, points } : undefined;
}
