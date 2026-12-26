// Eigene Bausteine für Gegenstände, Blöcke und Befehle. Sie müssen beim Start angemeldet sein, noch bevor die Welt da ist – darum sammelt
// dieses Modul sie ein und meldet sie auf einmal an. Im JSON steht der Baustein mit seinen Werten: "kingdomsatwar:heal": { "amount": 4 }.
import { system } from "@minecraft/server";
import { guard } from "./time.js";

const items = new Map();
const blocks = new Map();
const commands = [], choices = [];
let done = false;

const wrap = (id, handler, around = fn => fn) => Object.fromEntries(Object.entries(handler).map(([name, fn]) => [name, guard(`${id}.${name}`, around(fn))]));

/** Am Rand des Geladenen sieht ein Block seinen Nachbarn nicht, und wer eben erst angekommen ist, kann noch nichts werfen: Dann geschieht diesmal nichts
 * (in Java wächst und fließt dort auch nichts) – kein Fehler. */
const EDGE = /LocationInUnloaded|OutOfWorldBoundar/;
const calm = fn => (...args) => {
  const edge = error => {
    if (!EDGE.test(String(error))) throw error;
  };
  try {
    const result = fn(...args);
    return result instanceof Promise ? result.catch(edge) : result;
  } catch (error) {
    return edge(error);
  }
};

/** `item("kingdomsatwar:heal", { onUse(event, { params }) { … } })` */
export function item(id, handler) {
  if (done) throw new Error(`${id} kommt zu spät`);
  items.set(id, wrap(id, handler, calm));
}

/** Hat schon jemand diesen Baustein angemeldet? `kind`: "item" oder "block". */
export const known = (kind, id) => (kind === "item" ? items : blocks).has(id);

export function block(id, handler) {
  if (done) throw new Error(`${id} kommt zu spät`);
  blocks.set(id, wrap(id, handler, calm));
}

/** Ein eigener Befehl: `command({ name: "kingdomsatwar:chronik", description, permissionLevel }, (origin, …args) => …)`. */
export function command(definition, run) {
  commands.push([definition, run]);
}
/** Eine Auswahl für Befehle: Wer tippt, bekommt sie vorgeschlagen. Benutzt wird sie von einem Wert `{ name, type: CustomCommandParamType.Enum }` mit demselben Namen. */
export const choice = (name, values) => void choices.push([name, values]);

system.beforeEvents.startup.subscribe(event => {
  done = true;
  for (const [id, handler] of items) event.itemComponentRegistry.registerCustomComponent(id, handler);
  for (const [id, handler] of blocks) event.blockComponentRegistry.registerCustomComponent(id, handler);
  for (const [name, values] of choices) event.customCommandRegistry.registerEnum(name, values);
  for (const [definition, run] of commands) event.customCommandRegistry.registerCommand(definition, guard(definition.name, run));
});
