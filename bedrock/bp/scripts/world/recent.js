// Was eben erst entstand. Das Spiel sichert Eigenschaften der Welt, Blöcke und Wesen jeweils für sich, etwa alle halbe Minute (core/store.js). Nach einem Absturz gilt darum
// manches als fertig, was es nie auf die Platte schaffte: Im Feenreich blieben Löcher über dem Nichts, und wo ein Bauwerk stehen sollte, stand keins. Die Welt merkt sich deshalb,
// was in den letzten Minuten fertig wurde; nach einem Absturz sieht dort jemand nach.
//
//   recent("boden/fae/12,-4")        // ist eben fertig geworden – im selben Tick zu vermerken wie das Fertigsein selbst: Beides kommt zusammen auf die Platte
//   doubts("boden/")                 // [„fae/12,-4“, …]: was der Absturz vielleicht verschluckt hat; nach einem ordentlichen Ende nichts (erst nach dem Laden der Welt fragen)
import { system } from "@minecraft/server";
import { guard } from "../core/time.js";
import { book, crashed } from "../core/store.js";

/** So lange (Sekunden) gilt etwas als eben erst entstanden: ein Mehrfaches dessen, was das Spiel zum Sichern braucht */
const LASTS = 180;
const list = book("kaw:frisch", () => ({})), now = () => Math.floor(Date.now() / 1000);
let left;

/** Was der letzte Lauf hinterließ. (Es bleibt noch eine Weile stehen: Stürzt das Spiel gleich wieder ab, ist es immer noch fraglich.) */
function inherited() {
  if (!left) {
    left = crashed() ? Object.keys(list.data) : [];
    list.value = Object.fromEntries(left.map(key => [key, now()]));
    list.now();
  }
  return left;
}
export function recent(key) {
  inherited();
  const { data } = list, time = now();
  for (const old in data) if (data[old] < time - LASTS) delete data[old];
  data[key] = time;
  list.now();
}
export const doubts = start => inherited().filter(key => key.startsWith(start)).map(key => key.slice(start.length));

// (geht die Welt ordentlich zu, ist alles gesichert)
system.beforeEvents.shutdown.subscribe(guard("Eben Entstandenes", () => {
  list.value = {};
  list.now();
}));
