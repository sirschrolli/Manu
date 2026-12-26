// Namen der Vampirdörfer und ihrer Bewohner (wie VampireNames in der Java-Mod): Die Dörfer heißen nach Nacht, Nebel, Raben und Stein, die Bewohner tragen
// alte Namen aus dem Osten – jeder fünfte mit einem Titel aus der Zeit, als sie noch Herren über Land und Leute waren.
import { chance, pick, randInt } from "../../core/vec.js";

const FIRST = "Raben Nebel Nacht Schatten Blut Mond Krähen Grab Dorn Asch Schwarz Wolfs Eulen Distel Moder Kerzen Gruft Dämmer".split(" ");
const LAST = "fels grund moor stein tal hain burg wald brück heim eck bühl kuhl rode furt".split(" ");
const MEN = "Vlad Radu Mircea Bogdan Anton Viktor Lucian Dragomir Casimir Konrad Lazar Stefan Emil Ignaz Valerian Wenzel Matei Sorin Corvin Lorenz".split(" ");
const WOMEN = "Mirela Ilinca Carmilla Elisabeta Ludmila Viorica Raluca Sabina Theodora Irina Zorica Mara Nadja Vesna Livia Ottilie Morana Severina".split(" ");
const LORDS = ["Graf", "Baron", "Fürst", "Junker"], LADIES = ["Gräfin", "Baronin", "Fürstin"];

export const villageOfNight = () => pick(FIRST) + pick(LAST);
/** Der Name eines Bewohners; `own`: was sich das Dorf merkt – im selben Dorf heißen keine zwei gleich. */
export function resident(own, woman) {
  const names = woman ? WOMEN : MEN, slot = woman ? "ladies" : "lords";
  own[slot] = (own[slot] ?? randInt(0, names.length - 1)) + 1;
  // (sieben teilt keine der beiden Längen: So kommt jeder Name einmal dran, ehe sich einer wiederholt)
  const name = names[(own[slot] * 7) % names.length];
  return chance(0.2) ? `${pick(woman ? LADIES : LORDS)} ${name}` : name;
}
