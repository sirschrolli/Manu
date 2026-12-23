// Was bekommt ein Gerät jede Sekunde zu tun, wenn jemand nur dasteht (und danach, wenn er läuft)? Zählt je Sekunde jeden Aufruf, der beim Spieler ankommt:
// Anzeigen, Klänge, Teilchen, Blöcke, Bauwerke, Wesen, Nebel, Kamera … (Der Nutzer meldete am 23.12.2026 „alle paar Sekunden Ruckler“, auch im Stehen.)
//   TESTS=stille … 420
import * as server from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { skipStart } from "../../story/start.js";

const { system, world } = server;
const WATCH = /^(set|play|queue|spawn|stop|update|add|remove|trigger|apply|teleport|place|fill|create|reset|push|pop|send|fade|clear|kill|run|give|lookAt)/;
const LOUD = { setTitle: a => String(typeof a[0] === "string" ? a[0] : a[0]?.rawtext?.[0]?.text ?? "?").slice(0, 12), playSound: a => String(a[0]).slice(0, 40), spawnParticle: a => String(a[0]).replace("kingdomsatwar:", ""), playMusic: a => a[0], queueMusic: a => a[0], setType: a => String(a[0]?.id ?? a[0]).replace(/^.*:/, ""), setPermutation: a => a[0]?.type?.id?.replace(/^.*:/, ""), setBlockType: a => String(a[1]?.id ?? a[1]).replace(/^.*:/, ""),
  setBlockPermutation: a => a[1]?.type?.id?.replace(/^.*:/, ""), spawnEntity: a => String(a[0]).replace(/^.*:/, ""), place: a => String(a[0]?.id ?? a[0]).slice(0, 40), addEffect: a => String(a[0]?.getName?.() ?? a[0]), setProperty: a => String(a[0]).replace("kingdomsatwar:", ""), runCommand: a => String(a[0]).slice(0, 50), playAnimation: a => String(a[0]).slice(0, 40), createTickingArea: a => a[0], setDynamicProperty: a => `${String(a[0]).slice(0, 14)}=${String(a[1] ?? "").length}` };
let counts = new Map();
function wrap() {
  for (const [name, type] of Object.entries(server)) {
    if (typeof type !== "function" || !type.prototype) continue;
    for (const key of Object.getOwnPropertyNames(type.prototype)) {
      const found = Object.getOwnPropertyDescriptor(type.prototype, key);
      if (typeof found?.value !== "function" || !WATCH.test(key) || /^(System|MolangVariableMap|ItemStack|Container|.*Event.*Signal.*)$/.test(name)) continue;
      const { value } = found;
      try {
        Object.defineProperty(type.prototype, key, { ...found, value(...args) {
          let what = "";
          try {
            what = LOUD[key]?.(args) ?? "";
          } catch {
            // unwichtig
          }
          const id = `${name.replace("ScreenDisplay", "")}.${key}${what ? ` ${what}` : ""}`;
          counts.set(id, (counts.get(id) ?? 0) + 1);
          return value.apply(this, args);
        } });
      } catch {
        // eingefroren
      }
    }
  }
}

probe("stille", async ({ ok, player, dimension, wait }) => {
  for (const rule of ["domobspawning true", "dodaylightcycle true", "doweathercycle true"]) dimension.runCommand(`gamerule ${rule}`);
  world.setTimeOfDay(3000);
  // wirkliches Land statt der Steinplatte
  const x = 300.5, z = 300.5;
  dimension.runCommand(`tickingarea add circle ${x} 64 ${z} 4 stille true`);
  for (let i = 0; i < 200; i++) {
    await wait(5);
    try {
      if (dimension.getTopmostBlock({ x, z })) break;
    } catch {
      // noch nicht
    }
  }
  const y = dimension.getTopmostBlock({ x, z }).y + 1, { me } = await player({ name: "Stiller", at: { x, y, z } });
  try {
    skipStart?.(me);
  } catch {
    // schon begonnen
  }
  await wait(200);
  wrap();
  let last = Date.now(), slow = 0;
  const line = async (label, seconds, each) => {
    for (let s = 0; s < seconds; s++) {
      counts = new Map();
      each?.(s);
      await wait(20);
      const took = Date.now() - last, list = [...counts].sort((a, b) => b[1] - a[1]);
      last = Date.now();
      if (took > 1100) slow++;
      console.warn(`[KAW] ${label} ${String(s).padStart(3)} ${took > 1100 ? `(${took} ms) ` : ""}${list.slice(0, 14).map(([id, n]) => `${n > 1 ? `${n}× ` : ""}${id}`).join(" | ") || "–"}`);
    }
  };
  await line("STEHT", 90);
  let at = { x, z };
  await line("LÄUFT", 90, () => {
    at = { x: at.x + 4.3, z: at.z + 1.5 };
    try {
      const top = dimension.getTopmostBlock(at);
      if (top) me.teleport({ x: at.x, y: top.y + 1, z: at.z });
    } catch {
      // noch nicht geladen
    }
  });
  ok(slow < 4, `${slow} Sekunden zu lang`);
}, { seconds: 400 });
