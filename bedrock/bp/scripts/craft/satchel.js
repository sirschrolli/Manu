// Die Fächer in den Fenstern der Werkbänke (Glasbläsertisch, Runenschmiede, Schneidertisch; gemalt in tools/kaw/boards_craft.py). In Java zieht man seine Sachen aus dem Inventar hinein. Hier liegt
// unten, was von ihnen hierher passt: Ein Klick legt es ein, ein Klick auf das Fach nimmt es heraus. Bewegt wird dabei nichts – erst wer das fertige Stück nimmt, verbraucht etwas.
import { WORN } from "./pieces.js";

/** So viele Fächer hat das Gepäck. */
export const ROOM = 36;

/** Alles, was er bei sich hat und auf das `test` passt: [{ key, slot, stack }] – erst, was er am Leib trägt, dann zweite Hand und Inventar. `key` bleibt gleich, solange das Stück liegen bleibt. */
export function belongings(player, test) {
  const worn = player.getComponent("minecraft:equippable"), bag = player.getComponent("minecraft:inventory").container;
  const all = [...[...Object.values(WORN), "Offhand"].map(name => [name, worn.getEquipmentSlot(name)]), ...Array.from({ length: bag.size }, (_, i) => [i, bag.getSlot(i)])];
  return all.flatMap(([key, slot]) => {
    const stack = slot.hasItem() ? slot.getItem() : undefined;
    return stack && test(stack) ? [{ key, slot, stack }] : [];
  });
}

/** Ein Fach: Bild, Anzahl (eins schreibt niemand hin), Hinweis unter der Maus und was ein Klick tut. `over`: weitere Bilder darüber ({ motiv: Pfad }). Ohne Bild bleibt es leer, der Hinweis steht trotzdem da. */
export const place = (name, { icon, n = 1, tip, run, over = {} } = {}) => ({
  ...(icon ? { [name]: { icon, text: n > 1 ? String(n) : " " } } : {}), ...Object.fromEntries(Object.entries(over).map(([part, picture]) => [`${name}_${part}`, { icon: picture }])),
  ...(tip || run ? { [`${name}_tipp`]: { text: tip, run } } : {}),
});

/** Das Gepäck: Fach für Fach, was hierher passt. */
export const satchel = goods => Object.assign({}, ...goods.slice(0, ROOM).map((one, i) => place(`tasche${i}`, one)));
