// Eigene Bausteine für Gegenstände, Blöcke und Befehle. Sie müssen beim Start angemeldet sein, noch bevor die Welt da ist – darum sammelt
// dieses Modul sie ein und meldet sie auf einmal an. Im JSON steht der Baustein mit seinen Werten: "kingdomsatwar:heal": { "amount": 4 }.
import { system, world } from "@minecraft/server";
import { again, deaf, occupied, onUse } from "./press.js";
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

/** Baustein -> was er beim Benutzen tut. Schweigt das Spiel, weil das Fadenkreuz auf einem Wesen liegt, erfährt er es von uns (core/press.js). */
const handy = new Map();
onUse(({ source, itemStack, target }) => {
  if (!target) return;
  for (const [id, use] of handy) if (itemStack.hasComponent(id)) use({ source, itemStack }, { params: itemStack.getComponent(id).customComponentParameters.params });
});
/** `item("kingdomsatwar:heal", { onUse(event, { params }) { … } })` */
export function item(id, handler) {
  if (done) throw new Error(`${id} kommt zu spät`);
  const own = wrap(id, handler, calm), { onUse: use } = own;
  items.set(id, use ? { ...own, onUse: (event, data) => (deaf(event.source) ? undefined : use(event, data)) } : own);
  if (use) handy.set(id, use);
}

/** Hat schon jemand diesen Baustein angemeldet? `kind`: "item" oder "block". */
export const known = (kind, id) => (kind === "item" ? items : blocks).has(id);

/** Ein Druck auf die Benutzen-Taste tut an jedem Block nur einmal etwas, und solange er ein Fenster vor sich hat, keiner (core/press.js). */
const once = fn => (event, data) => (event.player && (occupied(event.player) || again(event.player, event.block)) ? undefined : fn(event, data));

/** Bausteine, deren Block man benutzt -> tut er mit diesen Werten überhaupt etwas (`hears`)? */
const used = new Map();
/** `holds`: Mit gehaltener Taste geschieht es immer weiter (einen Vorrat füllen). `hears(params)`: Nicht jeder Block mit diesem Baustein hört auf Antippen. */
export function block(id, { onPlayerInteract: use, ...handler }, { holds = false, hears = () => true } = {}) {
  if (done) throw new Error(`${id} kommt zu spät`);
  blocks.set(id, wrap(id, use ? { ...handler, onPlayerInteract: holds ? use : once(use) } : handler, calm));
  if (use) used.set(id, hears);
}

/** Welcher Baustein dieses Blocks auf Antippen hört: [Kennung, Werte] – oder nichts. */
function listener(at) {
  if (!at.typeId.startsWith("kingdomsatwar:")) return undefined;
  const id = [...used.keys()].find(one => at.hasComponent(one)), params = id && at.getComponent(id).customComponentParameters.params;
  return id && used.get(id)(params) ? [id, params] : undefined;
}
/** Tut dieser Block der Mod etwas, wenn man ihn antippt? */
export const usable = block => !!listener(block);

// Hält er einen Eimer, erfährt ein eigener Block nichts vom Antippen: Das Spiel gösse das Wasser daneben aus – und der Braukessel bliebe leer. Dann sagen wir es ihm
// selbst. (Geduckt gießt man wie immer aus; was ein eigenes Fach hat, öffnet das Spiel.)
export function bucketAt(event) {
  const { player, block: at, blockFace: face, faceLocation, itemStack } = event, { typeId } = at;
  if (event.cancel || player.isSneaking || !/bucket$/.test(itemStack?.typeId ?? "") || at.getComponent("minecraft:inventory")) return;
  const [id, params] = listener(at) ?? [];
  if (!id) return;
  event.cancel = true;
  system.run(() => player.isValid && at.isValid && at.typeId === typeId && blocks.get(id).onPlayerInteract({ player, block: at, dimension: at.dimension, face, faceLocation }, { params }));
}
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Eimer am Block", bucketAt));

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
