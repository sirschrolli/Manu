// Proben auf Mojangs Server, nacheinander, mit einem echten (simulierten) Spieler:
//
//   import { probe } from "./lib/probe.js";
//   probe("coins", async ({ ok, equal, player, dimension, at, wait }) => {
//     const { me, act } = await player();                 // steht auf einer Steinplatte bei `at`; `me` ist ein ganz normaler Player
//     await act("attack", zombie.id);                      // schlagen, benutzen, gehen … (Liste: tools/spieler/scripts/main.js)
//     answers(me, ["Kaufen", 3, true]);                    // Fenster beantworten: Text eines Knopfs, Werte eines Formulars, Ja/Nein
//     equal(total(me), 12, "Wechselgeld");
//   });
//
// Schreibt je Probe „[KAW] PROBE name: n gut, m schlecht“ und am Ende „[KAW] PROBEN ENDE“.
import { system, world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { pretendLag } from "../../core/lag.js";
import { clearAnswers } from "../../core/menu.js";
import { weatherNow } from "../../core/sky.js";
import { watchKeys } from "../../core/text.js";
import { trail } from "../../core/time.js";
import { forgetGround } from "../../core/walk.js";
import { KEYS } from "../../data/keys.js";
import { LINES } from "../../data/lines.js";
import { atHand } from "../../hero/backpack.js";
import { skipStart } from "../../story/start.js";
import { scene } from "./augen.js";
import { settle } from "../../world/places.js";
import { tally } from "./names.js";

// Was die Scripts sonst zu berichten haben (der Kalender einer alten Welt, alter Schnee), steht nur in Probenläufen im Protokoll
trail.note = text => console.warn(`[KAW] ${text}`);
// In den Proben fragt niemand „allein oder gemeinsam?“, und es läuft kein Intro (das prüft tests/start.js für sich)
skipStart();
// Der Rucksack liegt in der Hand nicht von selbst bereit (das prüft tests/rucksack_griff.js): Sonst stünde neben jedem, der einen hält, noch ein Wesen
atHand(false);
// Jeder Text, den ein Script sagt, muss es geben: Sonst stünde der rohe Schlüssel auf dem Bildschirm
const strange = new Set();
watchKeys(key => {
  if (KEYS.has(key) || LINES[key] || strange.has(key)) return;
  strange.add(key);
  console.error(`[KAW] TEXT FEHLT: ${key}\n${new Error().stack}`);
});
const probes = [];
export { answers } from "../../core/menu.js";
/** `seconds`: so lange darf sie dauern; `first`: Sie braucht eine Welt, in der noch niemand war, und kommt vor allen anderen dran */
export const probe = (name, run, { seconds = 60, first = false } = {}) => void probes[first ? "unshift" : "push"]({ name, run, seconds });

const HOME = { x: 0, y: 120, z: 0 };
let spawned = 0;
// Stirbt ein Probenspieler, ohne dass die Probe es will, sagt das Protokoll wenigstens, woran
world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource: { cause, damagingEntity, damagingProjectile } }) => {
  if (!deadEntity.isValid || deadEntity.typeId !== "minecraft:player") return;          // (er meldete sich im selben Augenblick ab)
  const { x, y, z } = deadEntity.location, by = [damagingEntity, damagingProjectile].filter(e => e?.isValid).map(e => e.typeId).join(" mit ");
  console.warn(`[KAW] TOT ${deadEntity.name}: ${cause}${by ? ` durch ${by}` : ""} bei ${[x, y, z].map(n => n.toFixed(1))}`);
}, { entityTypes: ["minecraft:player"] });

/** Wartet, bis der ganze Platz geladen ist: Fehlt nur eine Ecke, schlägt `fill` fehl, und alle fallen ins Leere. */
async function loaded(dimension, { x, y, z }) {
  const corners = [[0, 0], [-16, -16], [-16, 16], [16, -16], [16, 16]];
  for (let i = 0; i < 80; i++) {
    if (corners.every(([east, south]) => dimension.getBlock({ x: x + east, y, z: z + south }))) return;
    await system.waitTicks(10);
  }
  throw new Error("Das Gebiet wird nicht geladen");
}

/** Die Platte, auf der alles steht. Sind noch nicht alle Chunks da, füllt der Befehl nichts – dann noch einmal, bis alle vier Ecken stehen. */
async function floor(dimension) {
  const corners = [[-16, -16], [16, -16], [-16, 16], [16, 16]].map(([x, z]) => ({ x: HOME.x + x, y: HOME.y - 1, z: HOME.z + z }));
  for (let i = 0; i < 80; i++) {
    dimension.runCommand(`fill ${HOME.x - 16} ${HOME.y - 1} ${HOME.z - 16} ${HOME.x + 16} ${HOME.y - 1} ${HOME.z + 16} stone`);
    dimension.runCommand(`fill ${HOME.x - 16} ${HOME.y} ${HOME.z - 16} ${HOME.x + 16} ${HOME.y + 12} ${HOME.z + 16} air`);
    if (corners.every(at => dimension.getBlock(at)?.typeId === "minecraft:stone")) return forgetGround();
    await system.waitTicks(10);
  }
  throw new Error("Die Platte für die Proben lässt sich nicht legen");
}

/**
 * Holt einen Spieler herbei. Vorsicht: Ein simulierter Spieler lädt keine Chunks, auch nicht seinen eigenen (gemessen auf 1.26.71). Wer weit weg von der
 * Steinplatte etwas nachsehen will, hält das Gebiet selbst geladen: `await withLoaded(dimension, kasten, async () => { … }, "probe")` (world/load.js).
 * `mode`: Survival, Creative …; `id`: genau diese Kennung (lib/nachlass.js) */
async function player({ name = `Probe${++spawned}`, at = { x: HOME.x + 0.5, y: HOME.y, z: HOME.z + 0.5 }, mode = "Survival", id } = {}) {
  system.sendScriptEvent("kawprobe:spawn", JSON.stringify({ name, at, mode, id }));
  let me;
  for (let i = 0; i < 200 && !me; i++) {
    await system.waitTicks(1);
    me = world.getAllPlayers().find(p => p.name === name);
  }
  if (!me) throw new Error("Kein Probenspieler (läuft die Probe ohne BETA=1?)");
  await system.waitTicks(10);
  pretendLag(me, 1);                                             // er sitzt auf dem Server selbst: wie im eigenen Spiel (andere Wege: tests/verzug.js)
  me.teleport(at);
  await system.waitTicks(5);
  const act = async (action, ...args) => {
    system.sendScriptEvent("kawprobe:do", JSON.stringify({ name, action, args }));
    await system.waitTicks(2);
  };
  return { me, act };
}

/** Welches Land hält das Addon noch geladen? Mehr als 300 Chunks bekommt es nicht: Bleibt etwas liegen, entsteht irgendwann nirgends mehr neues. */
function areas(when) {
  const { chunkCount } = world.tickingAreaManager, names = world.tickingAreaManager.getAllTickingAreas().map(area => area.identifier);
  if (names.length) console.warn(`[KAW] GEBIETE ${when}: ${chunkCount} Chunks – ${names.join(" ")}`);
}

async function runAll() {
  const dimension = world.getDimension("overworld");
  emit("world_mode", { mode: "standard" });                      // sonst fragte die Welt den ersten Probenspieler, wie sie sein soll (hero/rules/modes.js)
  for (const rule of ["domobspawning false", "dodaylightcycle false", "doweathercycle false", "doimmediaterespawn true"]) dimension.runCommand(`gamerule ${rule}`);
  // Der Bauhof hielte die Steinplatte für den ebensten Bauplatz weit und breit
  for (const [cx, cz] of [[-1, -1], [-1, 0], [0, -1], [0, 0]]) settle("overworld", cx, cz);
  dimension.runCommand(`tickingarea add circle ${HOME.x} 0 ${HOME.z} 3 kaw_probe true`);
  for (const [dx, dz] of [[0, 0], [-17, -17], [17, -17], [-17, 17], [17, 17]]) await loaded(dimension, { x: HOME.x + dx, y: HOME.y, z: HOME.z + dz });   // die ganze Platte, sonst scheitert „fill“
  const totals = [0, 0];
  let last = "dem Start";
  for (const { name, run, seconds } of probes) {
    await floor(dimension);
    // (Das Wetter wechselt hier nie von selbst: Regen oder Gewitter einer früheren Probe bliebe – dann stellen sich die Leute unter, und am Tag darf man schlafen)
    if (weatherNow() !== "Clear") {
      console.warn(`[KAW] WETTER: nach ${last} noch ${weatherNow()}, jetzt wieder klar`);
      dimension.setWeather("Clear");
      await system.waitTicks(5);
    }
    last = name;
    scene(name);
    let good = 0;
    const bad = [];
    const ok = (condition, text) => {
      if (condition) good++;
      else bad.push(text);
      return !!condition;
    };
    const equal = (is, wanted, text) => ok(JSON.stringify(is) === JSON.stringify(wanted), `${text}: ${JSON.stringify(is)} statt ${JSON.stringify(wanted)}`);
    let over = false;
    const limit = async () => {
      for (let i = 0; i < seconds && !over; i++) await system.waitTicks(20);
      if (!over) bad.push(`dauert länger als ${seconds} s`);
    };
    try {
      await Promise.race([run({ ok, equal, player, dimension, at: { ...HOME }, wait: ticks => system.waitTicks(ticks) }), limit()]);
    } catch (error) {
      bad.push(`${error}\n${error?.stack ?? ""}`);
    }
    over = true;
    totals[0] += good;
    totals[1] += bad.length;
    console.warn(`[KAW] PROBE ${name}: ${good} gut, ${bad.length} schlecht`);
    for (const line of bad.slice(0, 40)) console.error(`[KAW] PROBE ${name}: ${line}`);
    tally(name);
    clearAnswers();
    for (const e of dimension.getEntities({ location: HOME, maxDistance: 80 })) {
      if (e.typeId !== "minecraft:player" && e.isValid) e.remove();
    }
    for (const p of world.getAllPlayers()) system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: p.name, action: "leave" }));
    await system.waitTicks(10);
    areas(`nach ${name}`);
  }
  await system.waitTicks(400);
  areas("ganz am Ende");
  console.warn(`[KAW] PROBEN ENDE: ${totals[0]} gut, ${totals[1]} schlecht`);
}

world.afterEvents.worldLoad.subscribe(() => system.runTimeout(() => runAll().catch(error => console.error(`[KAW] PROBEN ENDE mit Fehler: ${error}`)), 40));
