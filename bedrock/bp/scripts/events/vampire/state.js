// Der Vampir: was er ist und was gerade für ihn gilt (Zahlen aus Vampirism und BloodPath der Java-Mod). Nur Abfragen und Speicher – was geschieht,
// steht in blood.js, path.js, bat.js, coffin.js.
//
// Andere Themen fragen über den Bus:
//   ask("vampire", { player })         ist er einer?                   ask("vampire_mode")   gibt es in dieser Welt Vampire?
//   ask("shunned", { player })         jagen ihn die Dörfer der Menschen davon (nicht im Kreativmodus)?
//   ask("blood", { player })           seine Blutpunkte               ask("bat", { player }) ist er gerade eine Fledermaus?
// und hören: vampire_turned { player }. Für Filter im Verhalten der Wesen trägt er das Schlagwort „kaw_vampire“, wer nach Knoblauch riecht „kaw_garlic“.
import { world } from "@minecraft/server";
import { answer, on } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { book, playerBook } from "../../core/store.js";
import { biomeAt, openSky, overworld, sandy } from "../land.js";
import { realWeather } from "../weather.js";

export const MAX_BLOOD = 20, BLOOD_TICKS = 2400, MAX_LEVEL = 15;
export const TAG = "kaw_vampire", GARLIC = "kaw_garlic";
/** Die Fähigkeiten des Blutpfads: ab welcher Blutstufe es sie gibt. */
export const SKILLS = { bloodthirst: 1, sunskin: 1, night_hunter: 5, life_drain: 5, shadow_wings: 10 };
export const MAX_RANK = 3;

/** vampire: ist er einer; fresh: eben gebissen, sieht beim Aufwachen den Titel; blood: wann jeder Blutpunkt verfliegt (Spielzeit, aufsteigend);
 *  essence: alle Tropfen je; ranks: Fähigkeiten; bat: { until, ready } der Fledermausgestalt; coffin: Sarg, in dem er zuletzt schlief */
export const vampires = playerBook("kaw:vampire", () => ({ vampire: false, fresh: false, blood: [], essence: 0, ranks: {}, bat: { on: false, drain: 0, ready: 0 } }));
export const of = player => vampires.of(player);
export const isVampire = player => player?.typeId === "minecraft:player" && of(player).vampire;
/** Nur wer im Überleben oder Abenteuer spielt, wird gejagt und verbrannt. */
export const mortal = player => {
  const mode = player.getGameMode();
  return mode === "Survival" || mode === "Adventure";
};
export const shunned = player => isVampire(player) && mortal(player);

export function bloodOf(player) {
  const now = gameTime();
  return of(player).blood.filter(until => until > now).length;
}
/** Wie lange der nächste Punkt noch hält (Ticks). */
export const nextExpiry = player => Math.max(0, (of(player).blood.find(until => until > gameTime()) ?? gameTime()) - gameTime());
export const rank = (player, skill) => of(player).ranks[skill] ?? 0;

/** Blutstufe k+1 kostet 20·k + 5·k² Tropfen: zusammen 350 bis Stufe 5, 2325 bis Stufe 10, 7175 bis Stufe 15. */
export function total(level) {
  let sum = 0;
  for (let k = 1; k < Math.min(level, MAX_LEVEL); k++) sum += 20 * k + 5 * k * k;
  return sum;
}
export function levelFor(essence) {
  let level = 1;
  while (level < MAX_LEVEL && essence >= total(level + 1)) level++;
  return level;
}
export const levelOf = player => levelFor(of(player).essence);
export const spent = player => Object.values(of(player).ranks).reduce((sum, n) => sum + n, 0);
export const unspent = player => Math.max(0, levelOf(player) - spent(player));

// ------------------------------------------------------------------------------------------- Tag und Nacht
/** „day“, „night“ – oder „none“ in Welten ohne Tag und Nacht. Im Gewitter und in der Sonnenfinsternis ist für ihn Nacht. */
export function phase(player) {
  // Das Urmeer hat in Java weder eine feste Zeit noch einen Sonnenlauf (UrmeerDimension: keine Zeitleiste): Dort ist immer Tag, aber keine Sonne brennt
  if (player.dimension.id === "kingdomsatwar:urmeer") return "day";
  if (player.dimension.id !== overworld().id) return "none";
  const t = ((world.getTimeOfDay() % 24000) + 24000) % 24000;
  return t < 12542 || t > 23460 ? (realWeather() === "Thunder" ? "night" : "day") : "night";
}
/** Steht er in der Sonne? Schatten, Regen und Wasser schützen (Schnee nicht). */
export function inSun(player) {
  if (player.dimension.id !== overworld().id || phase(player) !== "day" || player.isInWater) return false;
  const head = player.getHeadLocation();
  if (!openSky(player.dimension, head)) return false;
  return realWeather() === "Clear" || sandy(biomeAt(player.dimension, head));
}

// ------------------------------------------------------------------------------------------- Die Art der Welt
const mode = book("kaw:vampire_mode", () => ({ on: false }));
export const vampireMode = () => mode.data.on;
export function setVampireMode(value) {
  if (mode.data.on === !!value) return;
  mode.data.on = !!value;
  mode.touch();
}
on("world_ready", ({ mode: name, vampire }) => setVampireMode(vampire ?? name === "vampire"));

answer("vampire", ({ player }) => isVampire(player) || undefined);
answer("vampire_mode", () => vampireMode() || undefined);
answer("shunned", ({ player }) => shunned(player) || undefined);
answer("blood", ({ player }) => (isVampire(player) ? bloodOf(player) : undefined));
answer("bat", ({ player }) => of(player).bat.on || undefined);
// Kein Aufstieg mehr: Blut ist seine Kraft
answer("no_hero_xp", ({ player }) => isVampire(player) || undefined);
