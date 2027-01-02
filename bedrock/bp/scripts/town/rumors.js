// Was man sich im Dorf erzählt: vom Wetter, vom Beruf, vom nächsten Dorf, vom Siegelkreis und vom Drachennest – mit Himmelsrichtung und Schritten.
// So wird jedes Dorf zu einem Ort, an dem man erfährt, wohin die Reise gehen kann.
import { weatherNow } from "../core/sky.js";
import { join, t, tell } from "../core/text.js";
import { flat } from "../core/vec.js";
import { gesture, say, welcome } from "./people.js";
import { villageAt, villageName } from "./villagers.js";
import { ask } from "../core/bus.js";

const GENERIC = 16, PER_JOB = 2, R = "villager.kingdomsatwar.rumor.";
const DRAGONS = ["fire", "ice", "lightning", "nature", "earth", "water"].map(d => `${d}_dragon_lair`), VILLAGES = ["village_timber", "village_clay", "village_nordic", "village_stilt"];
const NAMES = ["north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"];
/** Der nächste Ort einer Sorte: { x, z } – `far`: der, an dem man gerade steht, zählt nicht. (Gesucht wird nebenher: Beim ersten Mal weiß er es oft noch nicht.) */
function nearest(ids, from, dimension, far = 0) {
  let best;
  const look = at => {
    for (const id of ids) {
      const found = ask("locate", { id, from: at, dimension: dimension.id });
      if (found && (found.dimension ?? dimension.id) === dimension.id && flat(found, from) >= far && (!best || flat(found, from) < flat(best, from))) best = found;
    }
  };
  look(from);
  if (!best && far) for (let i = 0; i < 8; i++) look({ x: from.x + Math.cos(i * Math.PI / 4) * 700, y: from.y, z: from.z + Math.sin(i * Math.PI / 4) * 700 });
  return best;
}

/** Himmelsrichtung, wie man sie im Dorf nennt. */
export const toward = (from, to) => t(`direction.kingdomsatwar.${NAMES[((Math.round(Math.atan2(to.x - from.x, from.z - to.z) * 4 / Math.PI) % 8) + 8) % 8]}`);
/** Ungefähre Entfernung in Schritten, wie man sie schätzt. */
export function steps(from, to) {
  const d = flat(from, to), step = d < 500 ? 50 : d < 3000 ? 100 : 500;
  return Math.max(step, Math.round(d / step) * step);
}

/** „Agnes, Bäckerin aus Weidenbach“ */
export function who(body) {
  const { entity, folk, woman } = body, job = t(`villager.kingdomsatwar.profession.${folk.job}${woman ? ".female" : ""}`), name = entity.nameTag || "?";
  return folk.village ? t("message.kingdomsatwar.villager.who", name, job, folk.village) : t("message.kingdomsatwar.villager.who_alone", name, job);
}

/** Ein Satz des Bewohners. */
export function line(body, roll = Math.floor(Math.random() * 100)) {
  const { entity, folk } = body, { dimension, location: from } = entity;
  if (weatherNow() !== "Clear" && roll < 12) return t(`${R}rain`);
  if (dimension.id === "minecraft:overworld") {
    if (roll < 28) {
      const nest = nearest(DRAGONS, from, dimension);
      if (nest) return t(`${R}nest`, toward(from, nest), steps(from, nest));
    } else if (roll < 38) {
      const seal = nearest(["seal_circle"], from, dimension);
      if (seal) return t(`${R}seal`, toward(from, seal), steps(from, seal));
    } else if (roll < 52) {
      const other = nearest(VILLAGES, from, dimension, 200), place = other && villageAt(dimension, { ...from, x: other.x, z: other.z });
      if (place) return t(`${R}village`, toward(from, other), villageName(place), steps(from, other));
    }
  }
  if (roll < 78) return t(`${R}${folk.job}.${1 + Math.floor(Math.random() * PER_JOB)}`);
  return t(`${R}generic.${1 + Math.floor(Math.random() * GENERIC)}`);
}

export function gossip(player, body, roll) {
  welcome(body, player, 160);
  tell(player, t("message.kingdomsatwar.villager.says", join("§6", who(body), "§r"), join("§f", line(body, roll))));
  say(body, "ambient", 0.6);
  gesture(body.entity, "talk");
}
