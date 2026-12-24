// Zählt, was bei den Geräten der Spieler ankommt: Anzeigen, Klänge, Teilchen, Blöcke, Wesen, Eigenschaften, Kamera … – je Aufruf ein Paket.
//
//   const load = arrivals();   …   load.take()  -> Map(„Entity.setProperty poses“ -> Anzahl) seit dem letzten Mal;   load.stop()
//   arrivals((self, args) => name)     zählt nur, was einen Namen bekommt, und hängt ihn an („Dimension.spawnParticle crit @3“)
import * as server from "@minecraft/server";

const WATCH = /^(set|play|queue|spawn|stop|update|add|remove|trigger|apply|teleport|place|fill|create|reset|push|pop|send|fade|clear|kill|run|give|lookAt)/;
const short = value => String(value).replace(/^.*:/, "");
/** Woran man einen Aufruf erkennt */
const WHAT = {
  setTitle: a => String(typeof a[0] === "string" ? a[0] : a[0]?.rawtext?.[0]?.text ?? "?").slice(0, 12), playSound: a => a[0], spawnParticle: a => short(a[0]), playMusic: a => a[0], queueMusic: a => a[0],
  setType: a => short(a[0]?.id ?? a[0]), setPermutation: a => short(a[0]?.type?.id), setBlockType: a => short(a[1]?.id ?? a[1]), setBlockPermutation: a => short(a[1]?.type?.id), spawnEntity: a => short(a[0]),
  place: a => String(a[0]?.id ?? a[0]).slice(0, 40), addEffect: a => String(a[0]?.getName?.() ?? a[0]), setProperty: a => short(a[0]), runCommand: a => String(a[0]).slice(0, 50), playAnimation: a => String(a[0]).slice(0, 40),
  setItem: a => short((typeof a[0] === "number" ? a[1] : a[0])?.typeId ?? "leer"), setEquipment: a => short(a[1]?.typeId ?? "leer"),
  createTickingArea: a => a[0], setDynamicProperty: a => `${String(a[0]).slice(0, 14)}=${String(a[1] ?? "").length}`,
};

export function arrivals(owner) {
  let counts = new Map();
  const undo = [];
  for (const [name, type] of Object.entries(server)) {
    if (typeof type !== "function" || !type.prototype || /^(System|MolangVariableMap|ItemStack|Structure|.*Event.*Signal.*)$/.test(name)) continue;     // (eine Struktur im Speicher zu beschreiben schickt niemandem etwas)
    for (const key of Object.getOwnPropertyNames(type.prototype)) {
      const found = Object.getOwnPropertyDescriptor(type.prototype, key), { value } = found;
      if (typeof value !== "function" || !WATCH.test(key) || key === "createEmpty") continue;
      try {
        Object.defineProperty(type.prototype, key, { ...found, value(...args) {
          let what = "";
          try {
            what = WHAT[key]?.(args) ?? "";
          } catch {
            // unwichtig
          }
          const whose = owner?.(this, args), id = `${name.replace("ScreenDisplay", "")}.${key}${what ? ` ${what}` : ""}${owner ? ` @${whose}` : ""}`;
          if (!owner || whose !== undefined) counts.set(id, (counts.get(id) ?? 0) + 1);
          return value.apply(this, args);
        } });
        undo.push(() => Object.defineProperty(type.prototype, key, found));
      } catch {
        // eingefroren
      }
    }
  }
  return {
    take() {
      const old = counts;
      counts = new Map();
      return old;
    },
    stop: () => undo.forEach(back => back()),
  };
}
/** Die häufigsten zuerst, als eine Zeile. */
export const listed = (counts, most = 14, per = 1) => [...counts].sort((a, b) => b[1] - a[1]).slice(0, most).map(([id, n]) => (per === 1 ? `${n > 1 ? `${n}× ` : ""}${id}` : `${(n / per).toFixed(1)}/s ${id}`)).join(" | ") || "–";
