// Ruckel-Test: Wo hängt das Spiel auf dem Gerät eines Spielers, und woran liegt es? Er läuft anderthalb Minuten herum und dreht sich dabei ohne Pause; sein Gerät
// meldet in jedem Tick Blick und Ort. Bleiben beide ein paar Ticks stehen und springen dann weiter, hing es. Währenddessen fehlt abwechselnd etwas – die Klänge,
// die Anzeigen, die Teilchen –, und zu jedem Hänger wird gemerkt, was kurz davor bei ihm ankam. Am Ende steht alles in einem Fenster (zum Fotografieren).
// Sonst kostet das nichts: Nur solange der Test läuft, sind die Wege zum Spieler überwacht.
import { Block, Dimension, Player, ScreenDisplay, StructureManager, system } from "@minecraft/server";
import { list } from "../core/menu.js";
import { refresh } from "../core/screen.js";
import { join, lines, t, tell } from "../core/text.js";
import { report, soon } from "../core/time.js";
import { setting } from "../story/chronicle.js";

const PART = 240, ORDER = ["all", "sounds", "screens", "particles", "all", "sounds", "screens", "particles"];
/** So viele Ticks ohne jede Bewegung sind ein Hänger (weniger kommt auch ohne vor); wer länger steht, steht wirklich. */
const LEAST = 3, MOST = 40;
/** So lange vor einem Hänger zählt, was ankam. */
const BEFORE = 10;

const plain = id => String(id?.id ?? id).replace(/^(kingdomsatwar|minecraft):/, "");
const field = text => /kaw:\w+/.exec(typeof text === "string" ? text : JSON.stringify(text))?.[0] ?? "Titel";
/** Wege zum Spieler: Klasse, Aufruf, was in welchem Teil fehlt, Name im Ergebnis */
const PATHS = [
  [Dimension, "playSound", "sounds", plain], [Player, "playSound", "sounds", plain], [Player, "playMusic", "sounds", plain], [Player, "queueMusic", "sounds", plain],
  [ScreenDisplay, "setTitle", "screens", field], [ScreenDisplay, "setActionBar", "screens", () => "Zeile unten"],
  [Dimension, "spawnParticle", "particles", plain], [Player, "spawnParticle", "particles", plain],
  [Dimension, "spawnEntity", "", plain], [StructureManager, "place", "", () => "Bauwerk"], [Dimension, "fillBlocks", "", () => "Blöcke"], [Dimension, "setBlockType", "", () => "Blöcke"],
  [Dimension, "setBlockPermutation", "", () => "Blöcke"], [Block, "setType", "", () => "Block"], [Block, "setPermutation", "", () => "Block"],
];

/** Überwacht die Wege; `off()` stellt alles zurück. */
function watchPaths(test) {
  const undo = [];
  for (const [type, key, group, name] of PATHS) {
    const found = Object.getOwnPropertyDescriptor(type.prototype, key), call = found?.value;
    if (typeof call !== "function") continue;
    Object.defineProperty(type.prototype, key, { ...found, value(...args) {
      if (group && test.part === group) return undefined;
      const id = name(args[0]);
      let ticks = test.events.get(id);
      if (!ticks) test.events.set(id, (ticks = []));
      if (ticks[ticks.length - 1] !== system.currentTick) ticks.push(system.currentTick);
      return call.apply(this, args);
    } });
    undo.push(() => Object.defineProperty(type.prototype, key, found));
  }
  return () => undo.forEach(back => back());
}

/** Was kam auffällig oft kurz vor den Hängern? [Name, wie oft, wie oft es Zufall wäre] */
export function suspects(events, stops, from, to) {
  const out = [];
  for (const [id, ticks] of events) {
    const hits = stops.filter(({ tick }) => ticks.some(at => at >= tick - BEFORE && at <= tick)).length;
    let covered = 0, end = from;
    for (const at of ticks) {
      covered += Math.max(0, Math.min(to, at + BEFORE + 1) - Math.max(end, at));
      end = Math.max(end, at + BEFORE + 1);
    }
    const luck = stops.length * covered / Math.max(1, to - from);
    if (hits >= 2 && hits > 1.5 * luck) out.push([id, hits, luck]);
  }
  return out.sort((a, b) => b[1] / (b[2] + 0.5) - a[1] / (a[2] + 0.5)).slice(0, 5);
}

let running;
/** Misst einen Spieler. Gibt { parts: { all: { stops, longest } … }, world, causes, lazy } zurück, oder nichts (gegangen, schon belegt). */
export async function measure(player, { part = PART, order = ORDER } = {}) {
  if (running) return undefined;
  const test = (running = { part: "all", events: new Map() }), off = watchPaths(test), stops = [], from = system.currentTick;
  const parts = Object.fromEntries(order.map(name => [name, { stops: 0, longest: 0 }]));
  let last, still = 0, lazy = 0, clock = Date.now(), world = 0;
  const run = system.runInterval(() => {
    const now = Date.now();
    if (now - clock > 130) world++;
    clock = now;
    if (!player.isValid) return;
    const { x: pitch, y: yaw } = player.getRotation(), { x, y, z } = player.location, here = [pitch, yaw, x, y, z];
    if (last && here.every((value, i) => value === last[i])) {
      still++;
      if (still > MOST) lazy++;
    } else {
      if (still >= LEAST && still <= MOST) {
        const own = parts[test.part];
        own.stops++;
        own.longest = Math.max(own.longest, still);
        if (test.part === "all") stops.push({ tick: system.currentTick - still });
      }
      still = 0;
    }
    last = here;
  }, 1);
  try {
    for (const [i, name] of order.entries()) {
      if (!player.isValid) return undefined;
      test.part = name;
      if (name !== "screens" && order[i - 1] === "screens") refresh(player);
      tell(player, "§7", t("kaw.helfer.ruckel.step", i + 1, order.length));
      await system.waitTicks(part);
      still = 0;
    }
  } finally {
    system.clearRun(run);
    off();
    running = undefined;
    if (player.isValid) refresh(player);
  }
  return { parts, world, lazy, causes: suspects(test.events, stops, from, system.currentTick) };
}

const seconds = ticks => (ticks / 20).toFixed(1).replace(".", ",");
async function show(player) {
  tell(player, "§a", t("kaw.helfer.ruckel.run"));
  const found = await measure(player);
  if (!player.isValid) return undefined;
  if (!found) return void tell(player, "§c", t("kaw.helfer.ruckel.busy"));
  tell(player, "§a", t("kaw.helfer.ruckel.done"));
  const { parts, world, lazy, causes } = found, rows = Object.entries(parts).map(([name, { stops, longest }]) => join(t(`kaw.helfer.ruckel.${name}`), " §e", t("kaw.helfer.ruckel.stops", stops, seconds(longest)), "§r"));
  console.warn(`[KAW] Ruckel-Test ${JSON.stringify(found)}`);
  return list(player, {
    title: t("kaw.helfer.ruckel"),
    body: lines(...rows, join(t("kaw.helfer.ruckel.world"), " §e", world, "§r"), "", ...(lazy > 100 ? [join("§c", t("kaw.helfer.ruckel.lazy"), "§r")] : []), t("kaw.helfer.ruckel.cause"),
      ...(causes.length ? causes.map(([id, hits, luck]) => join("§6", id, "§r ", hits, " / ", luck.toFixed(1).replace(".", ","))) : [t("kaw.helfer.ruckel.none")]), "", join("§a", t("kaw.helfer.ruckel.photo"), "§r")),
    entries: [{ text: t("gui.done"), run: () => undefined }],
  });
}

setting({ text: t("kaw.helfer.ruckel"), icon: "textures/items/clock_item", run: player => list(player, {
  title: t("kaw.helfer.ruckel"), body: t("kaw.helfer.ruckel.body"),
  entries: [{ text: t("kaw.helfer.ruckel.go"), icon: "textures/ui/confirm", run: () => void soon(() => show(player).catch(error => report("Ruckel-Test", error)), "Ruckel-Test") }],
}) });
