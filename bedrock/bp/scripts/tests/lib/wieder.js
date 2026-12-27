// Ein Probenspieler, der geht und wiederkommt. Das Spiel gibt einem simulierten Spieler bei jedem Betreten eine neue Kennung und hat ihn ganz vergessen; bei
// einem echten bleiben Kennung, Gepäck, Ort, Wirkungen, Eigenschaften und der Nebelstapel. Darum merken wir uns beim Gehen alles und geben es ihm beim Kommen zurück, ehe ihn
// sonst jemand begrüßt (diese Datei lädt als allererste) – und überall, wo die Welt oder ein Wesen seine alte Kennung kennt, steht danach die neue.
//
//   const back = await away(me, async () => { … });      er geht (mitten in allem), das geschieht inzwischen, und er kommt an derselben Stelle zurück
//
// Was ein Thema nur im Kopf behält (Karten nach Kennung), kennt weiter die alte: Wer so etwas prüft, gibt es mit – `away(me, …, { memory: rename => … })`.
import { InputPermissionCategory, system, world } from "@minecraft/server";
import { shelves } from "../../core/store.js";

const wanted = new Map(), gone = new Map(), coming = new Map();
const SLOTS = ["Head", "Chest", "Legs", "Feet", "Offhand"], LOCKS = Object.values(InputPermissionCategory).filter(v => typeof v === "number");
const bag = player => player.getComponent("minecraft:inventory").container;

/** Sein Nebelstapel: [Nebel, Schlagwort] */
const fogsOf = ({ fogSettings: fog }) => {
  const tags = fog.getTags();
  return fog.getStack().map((id, i) => [id, tags[i] ?? tags.at(-1)]);
};

function remember({ player }) {
  const kept = wanted.get(player.name);
  if (!kept) return;
  wanted.delete(player.name);
  const life = player.getComponent("minecraft:health"), worn = player.getComponent("minecraft:equippable");
  gone.set(player.name, {
    id: player.id, at: { ...player.location }, dimension: player.dimension.id, mode: player.getGameMode(), slot: player.selectedSlotIndex, life: life.currentValue,
    props: player.getDynamicPropertyIds().map(key => [key, player.getDynamicProperty(key)]), tags: player.getTags(),
    items: Array.from({ length: bag(player).size }, (_, i) => bag(player).getItem(i)), worn: SLOTS.map(slot => worn.getEquipment(slot)),
    effects: player.getEffects().map(({ typeId, duration, amplifier }) => ({ typeId, duration, amplifier })), ...kept,
  });
}
// später angemeldet als alle anderen: Er sieht, was sie beim Gehen noch geschrieben haben
system.run(() => world.beforeEvents.playerLeave.subscribe(remember));

/** Tauscht in einem gespeicherten Wert überall die Kennung, an Ort und Stelle: Wer ihn sich gemerkt hat, sieht es auch. */
export function rename(value, old, fresh) {
  const swap = text => (text.includes(old) ? text.split(old).join(fresh) : text);
  if (typeof value === "string") return swap(value);
  if (!value || typeof value !== "object") return value;
  if (value instanceof Map) {
    for (const [key, one] of [...value]) {
      const next = typeof key === "string" ? swap(key) : key;
      if (next !== key) value.delete(key);
      value.set(next, rename(one, old, fresh));
    }
    return value;
  }
  if (value instanceof Set) {
    for (const one of [...value]) if (typeof one === "string" && one.includes(old)) value.delete(one), value.add(swap(one));
    return value;
  }
  if (Array.isArray(value)) value.forEach((one, i) => (value[i] = rename(one, old, fresh)));
  else if (Object.getPrototypeOf(value) === Object.prototype) {
    for (const key of Object.keys(value)) {
      const next = swap(key), one = rename(value[key], old, fresh);
      if (next !== key) delete value[key];
      value[next] = one;
    }
  }
  return value;
}

world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  const back = initialSpawn && coming.get(player.name);
  if (!back) return;
  coming.delete(player.name);
  const { was, memory } = back, change = value => rename(value, was.id, player.id);
  // die Bücher der Welt – die gelesenen im Speicher, der Rest, wie er gespeichert ist – und alle Wesen
  const open = new Set();
  for (const one of shelves.books) {
    if (!one.loaded) continue;
    open.add(one.key);
    change(one.value);
    one.touch();
  }
  const raw = holder => holder.getDynamicPropertyIds().forEach(key => {
    const value = holder.getDynamicProperty(key);
    if (typeof value === "string" && value.includes(was.id) && !(holder === world && open.has(key.split("#")[0]))) holder.setDynamicProperty(key, change(value));
  });
  raw(world);
  for (const name of ["overworld", "nether", "the_end", was.dimension]) for (const entity of world.getDimension(name).getEntities()) if (entity.isValid && entity.typeId !== "minecraft:player") raw(entity);
  memory?.(change);
  // und er selbst
  for (const [key, value] of was.props) player.setDynamicProperty(key, value);
  for (const tag of was.tags) player.addTag(tag);
  was.items.forEach((stack, i) => bag(player).setItem(i, stack));
  const worn = player.getComponent("minecraft:equippable");
  SLOTS.forEach((slot, i) => worn.setEquipment(slot, was.worn[i]));
  for (const { typeId, duration, amplifier } of was.effects) player.addEffect(typeId, Math.max(1, duration), { amplifier, showParticles: false });
  for (const what of was.locks) player.inputPermissions.setPermissionCategory(what, false);
  for (const [id, tag] of was.fogs) player.fogSettings.push(id, tag);
  player.selectedSlotIndex = was.slot;
  player.getComponent("minecraft:health").setCurrentValue(Math.max(1, was.life));
  for (const one of shelves.playerBooks) one.forget(player.id);
});

/** Welche Eingaben sind ihm gerade verwehrt? (Nach dem Wiederkommen darf nichts davon übrig sein.) */
export const locked = player => LOCKS.filter(what => !player.inputPermissions.isPermissionCategoryEnabled(what));

/** Er verlässt die Welt, `between` geschieht, und er kommt an derselben Stelle zurück. Gibt seinen neuen Körper. */
export async function away(me, between, { memory } = {}) {
  const { name } = me, there = () => world.getAllPlayers().find(p => p.name === name);
  wanted.set(name, { locks: locked(me), fogs: fogsOf(me) });       // (im Augenblick des Gehens verrät das Spiel sie nicht mehr – und niemand kann sie noch ändern)
  system.sendScriptEvent("kawprobe:do", JSON.stringify({ name, action: "leave" }));
  for (let i = 0; i < 100 && (there() || !gone.has(name)); i++) await system.waitTicks(1);
  const was = gone.get(name);
  if (!was) throw new Error(`${name} ist nicht gegangen`);
  gone.delete(name);
  await between?.(was);
  coming.set(name, { was, memory });
  system.sendScriptEvent("kawprobe:spawn", JSON.stringify({ name, at: { ...was.at, dimension: was.dimension }, mode: was.mode }));
  for (let i = 0; i < 200 && (!there() || coming.has(name)); i++) await system.waitTicks(1);
  return there();
}
