// Ist jeder Fortschritt zu schaffen? Hier begegnet ein Spieler allem, was es auf diesem Server wirklich gibt – jedem Wesen, Gegenstand, Block, Bauwerk,
// jeder Landschaft und Welt –, und zwar über dieselben Funktionen, die auch im Spiel zuschauen. Was danach noch offen ist, kann niemand erreichen.
// (Ob jemand ein Kunststück auch meldet und ob ein Gegenstand zu bekommen ist, prüft tools/erreichbar.py am gebauten Paket.)
import { BiomeTypes, BlockTypes, DimensionTypes, EntityTypes, ItemTypes, system } from "@minecraft/server";
import { LAIRS } from "../ambience/land.js";
import { ask, emit, known } from "../core/bus.js";
import { catalogue } from "../progress/catalogue.js";
import { counted, gaugeAll, give, happened } from "../progress/engine.js";
import { asked, OWN, QUESTIONS } from "../progress/meters.js";
import { add, done, has, reset } from "../progress/store.js";
import { BENCHES, END_GROUNDS, END_LANDS, endLand, inLand, inWorld } from "../progress/watch.js";
import { SITES } from "../world/places.js";
import { REALMS } from "../worlds/realms.js";
import { probe } from "./lib/probe.js";

/** Zahlen, die progress/meters.js aus anderem errechnet. */
const COMPUTED = new Set(["hours", "days_alive", "lands", "places", "jewels", "tasted", "advancements", "bosses", "trades", "branches"]);
const ids = types => types.getAll().map(type => type.id ?? type.typeId);

probe("Fortschritte: alle", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ name: "Alina" });
  await wait(40);
  reset(me);
  const { all, meters, wears } = catalogue();
  const rest = async () => void await system.waitTicks(1);

  // --- allem einmal begegnen
  const entities = ids(EntityTypes), items = ids(ItemTypes), blocks = ids(BlockTypes);
  for (const id of entities) {
    happened(me, "s", id);
    for (const entry of all) if (entry.kind.toLowerCase() === "k" && entry.list.includes(id)) counted(me, "k", id, entry.amount);
    for (const kind of ["t", "b", "r"]) happened(me, kind, id);
  }
  for (const [i, id] of items.entries()) {
    happened(me, "h", id);
    if (all.some(entry => entry.kind.toLowerCase() === "u" && entry.list.includes(id))) counted(me, "u", id, 1000);
    if (i % 40 === 0) await rest();
  }
  for (const id of blocks) if (all.some(entry => entry.kind.toLowerCase() === "m" && entry.list.includes(id))) counted(me, "m", id, 1000);
  await rest();
  const have = new Set(items);
  for (const entry of wears) if (entry.list.every(id => have.has(id))) give(me, entry);
  for (const id of ids(BiomeTypes)) inLand(me, id);
  for (const id of [...ids(DimensionTypes), "minecraft:nether", "minecraft:the_end"]) inWorld(me, id);
  for (const realm of REALMS) for (const land of realm.lands) inLand(me, land);
  // Gegenden, die man am Boden oder am Bauwerk erkennt
  const top = (id, y = 60) => ({ id, y }), lawn = id => Array.from({ length: 25 }, () => top(id));
  for (const ground of Object.keys(END_GROUNDS)) inLand(me, endLand(lawn(`kingdomsatwar:${ground}`), 60));
  inLand(me, endLand([...lawn("kingdomsatwar:ender_moss"), undefined], 60));
  for (const y of [70, 58, 50, 40]) inLand(me, endLand(lawn("minecraft:end_stone"), y));
  equal(endLand(lawn("minecraft:end_stone"), 70), END_LANDS[0], "Hochland des Endes");
  for (const land of Object.values(LAIRS)) inLand(me, land);
  for (const kind of Object.keys(SITES)) emit("place_entered", { player: me, id: kind });
  await rest();

  // --- was gemeldet wird: Kunststücke, Schritte, Verzauberungen
  for (const entry of all) {
    if (entry.kind === "f") emit("feat", { player: me, id: entry.id, amount: 1000 });
    if (entry.kind === "F") for (const step of entry.list) emit("feat", { player: me, id: entry.id, step });
    if (entry.kind === "x") for (const name of entry.list) happened(me, "x", name);
  }
  await rest();
  // --- was gezählt wird: eigene Zähler laufen, fremde Zahlen muss jemand kennen
  const own = new Set([...OWN, ...Object.values(BENCHES)]), silent = [];
  for (const [name, entries] of meters) {
    if (name.startsWith("#") || own.has(name)) add(me, name, Math.max(...entries.map(entry => entry.amount)));
    else if (QUESTIONS[name] ? known(QUESTIONS[name]) : typeof ask("meter", { player: me, id: name }) === "number" || name.startsWith("chapter/") || name === "coins") entries.forEach(entry => give(me, entry));
    else if (asked(name) && !COMPUTED.has(name)) silent.push(name);
  }
  // … und was sich aus alldem ergibt: Stunden, Tage, Bosse, Handel, gesammelte Orte, Länder, Schmuckstücke, Gerichte
  add(me, "played", 1e8);
  add(me, "alive", 1e8);
  add(me, "#trade", 1e6);
  gaugeAll(me);
  await wait(5);
  equal(silent, [], "Zahlen, die niemand kennt");

  const open = all.filter(entry => !has(me, entry) && !["g", "c", "a"].includes(entry.kind));
  const groups = {};
  for (const entry of open) (groups[entry.kind] ??= []).push(`${entry.id} (${entry.list.join(",") || entry.meter})`);
  for (const [kind, list] of Object.entries(groups)) for (let i = 0; i < list.length; i += 6) ok(false, `offen ${kind}: ${list.slice(i, i + 6).join("  ")}`);
  ok(!open.length, `${done(me).size} von ${all.length} erreicht, ${open.length} offen`);
  reset(me);
}, { seconds: 90 });
