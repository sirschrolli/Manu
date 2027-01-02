// Jeder Platz hat höchstens einen Boss. Wer zu einem Nest, Schrein, Siegel oder Hort gehört, trägt dessen Kennung (`lair`), und hier steht, welchem Wesen der Platz gerade gehört.
//
// Gehen mitten im Kampf alle fort, liegt der Boss mit seinem Land im Speicher – vielleicht weit neben seinem Platz, und dann noch nicht wieder da, wenn jemand zurückkommt. Nach einer
// Weile darf dort ein neuer erwachen. Kommt danach der alte aus dem Speicher, ist er übrig: auch dann, wenn der neue schon besiegt ist, sonst stünde nach dem Sieg gleich der nächste da.
// (In Java merkt sich der Block die Kennung seines Bosses ebenso; den alten vergisst er dort.)
import { book } from "../../core/store.js";

/** Kennung des Platzes -> Wesen, dem er gehört; 0: niemandem, seit der letzte besiegt oder gegangen ist */
const seats = book("kaw:boss_platz", () => ({}));
const nameOf = lair => (typeof lair === "string" ? lair : lair?.nest);
/** Nur Plätze der Welt („Welt|x,y,z“): Die Räume der Dungeons führen selbst Buch und vergehen wieder. */
const keyOf = lair => (nameOf(lair)?.includes("|") ? nameOf(lair) : undefined);

/** Gehören beide zum selben Platz? (Räume und Proben kennen auch andere Kennungen als Orte.) */
export const together = (a, b) => !!a.lair && !!b.lair && (nameOf(a.lair) ?? JSON.stringify(a.lair)) === (nameOf(b.lair) ?? JSON.stringify(b.lair));

function note(lair, id) {
  const key = keyOf(lair);
  if (!key || seats.data[key] === id) return;
  seats.data[key] = id;
  seats.touch();
}
/** Er nimmt seinen Platz ein. */
export const settle = boss => note(boss.lair, boss.entityId);
/** Er ist besiegt oder gegangen: Der Platz ist leer – wenn er ihm noch gehörte. */
export function vacate({ lair, entityId }) {
  if (seats.data[keyOf(lair)] === entityId) note(lair, 0);
}
/** Gehört sein Platz inzwischen einem anderen oder, seit einem Sieg, niemandem? (Wer aus einer älteren Fassung kommt, steht noch nicht im Buch: Er darf ihn einnehmen.) */
export const ousted = ({ lair, entityId }) => ![undefined, entityId].includes(seats.data[keyOf(lair)]);
