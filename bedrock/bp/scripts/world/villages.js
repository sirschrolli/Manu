// Uferdörfer (Gasse zum Kai, Stege, Boote, Fischerhütten) gehören ans Wasser: In Java entsteht dieser Grundriss nur dort (VillageLayout). Hier würfelt der Same die
// Spielart, bevor jemand das Land kennt. Darum sieht der Bauhof kurz vor dem Bauen nach, ob die Stege wirklich im Wasser enden – sonst nimmt er ein anderes Dorf
// derselben Bauweise, das auf denselben Platz passt.
import { SITES } from "./generated/sites.js";

const piersOf = spec => spec.parts?.filter(part => part.kind === "pier") ?? [];
/** Das äußere Ende eines Stegs: die Schmalseite, die weiter vom Dorfplatz weg ist */
const endOf = ({ box: [x0, , z0, x1, , z1] }) => {
  const far = (a, b) => (Math.abs(a) > Math.abs(b) ? a : b);
  return x1 - x0 > z1 - z0 ? [far(x0, x1), Math.round((z0 + z1) / 2)] : [Math.round((x0 + x1) / 2), far(z0, z1)];
};
const reach = spec => [0, 2, 3, 5].map(i => Math[i < 3 ? "min" : "max"](...spec.parts.map(part => part.box[i])));

/** Setzt an die Stelle eines Uferdorfs auf dem Trockenen ein anderes. `spot`: { x, z, variant }; `relief`: das geladene Land; `cell`: worin der Ursprung liegen muss */
export function suit(kind, spot, relief, cell) {
  const { variants } = SITES[kind], { x, z, variant } = spot, piers = piersOf(variants[variant]);
  if (!piers.length) return;
  const wet = piers.filter(pier => {
    const [a, c] = endOf(pier);
    return relief.at(x + a, z + c)?.water > 0;
  }).length;
  if (wet * 2 >= piers.length) return;
  const [x0, z0, x1, z1] = reach(variants[variant]), fits = [];
  for (const [i, spec] of variants.entries()) {
    if (!spec.parts || piersOf(spec).length) continue;
    const [a0, c0, a1, c1] = reach(spec), px = x + Math.round((x0 + x1 - a0 - a1) / 2), pz = z + Math.round((z0 + z1 - c0 - c1) / 2);
    // (Mitte auf Mitte, und höchstens ein paar Blöcke größer: So weit ist das Land geladen und frei)
    if (a1 - a0 <= x1 - x0 + 10 && c1 - c0 <= z1 - z0 + 10 && px >= cell.x0 && px <= cell.x1 && pz >= cell.z0 && pz <= cell.z1) fits.push([i, px, pz]);
  }
  if (fits.length) [spot.variant, spot.x, spot.z] = fits[Math.abs(x * 31 + z * 17) % fits.length];
}
