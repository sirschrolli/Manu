// Eigene Bausteine für Gegenstände, Blöcke und Befehle. Sie müssen beim Start angemeldet sein, noch bevor die Welt da ist – darum sammelt
// dieses Modul sie ein und meldet sie auf einmal an. Im JSON steht der Baustein mit seinen Werten: "kingdomsatwar:heal": { "amount": 4 }.
import { system } from "@minecraft/server";
import { guard } from "./time.js";

const items = new Map();
const blocks = new Map();
const commands = [];
let done = false;

const wrap = (id, handler) => Object.fromEntries(Object.entries(handler).map(([name, fn]) => [name, guard(`${id}.${name}`, fn)]));

/** `item("kingdomsatwar:heal", { onUse(event, { params }) { … } })` */
export function item(id, handler) {
  if (done) throw new Error(`${id} kommt zu spät`);
  items.set(id, wrap(id, handler));
}

export function block(id, handler) {
  if (done) throw new Error(`${id} kommt zu spät`);
  blocks.set(id, wrap(id, handler));
}

/** Ein eigener Befehl: `command({ name: "kingdomsatwar:chronik", description, permissionLevel }, (origin, …args) => …)`. */
export function command(definition, run) {
  commands.push([definition, run]);
}

system.beforeEvents.startup.subscribe(event => {
  done = true;
  for (const [id, handler] of items) event.itemComponentRegistry.registerCustomComponent(id, handler);
  for (const [id, handler] of blocks) event.blockComponentRegistry.registerCustomComponent(id, handler);
  for (const [definition, run] of commands) event.customCommandRegistry.registerCommand(definition, guard(definition.name, run));
});
