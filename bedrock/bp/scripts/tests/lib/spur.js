// Fahrtenschreiber für den Dauerlauf: Vor jedem Eingriff in die Welt schreibt er eine kurze Zeile („[KAW]~ …“). tools/spur.py behält davon nur die
// letzten und zeigt sie, falls der Server abstürzt – so weiß man, was er zuletzt tun sollte.
import * as server from "@minecraft/server";
import { trail } from "../../core/time.js";

const QUIET = /^(get|has|is|matches|clone|find|contains|constructor|to|equals|subscribe|unsubscribe|run|clearRun|clearJob|waitTicks|startTick|translate|setVector3|setFloat|setColor|resolve|first|send|seconds|localization|playSound|spawnParticle|setDynamicProperty|setTitle|updateSubtitle|setActionBar|setSpeed)/;
const what = thing => {
  try {
    return thing?.typeId ? `${thing.typeId.replace("kingdomsatwar:", "")}${thing.id ? "#" + thing.id : ""}` : thing?.x !== undefined ? `${Math.round(thing.x)},${Math.round(thing.y)},${Math.round(thing.z)}` : typeof thing === "object" ? "{}" : String(thing).slice(0, 60);
  } catch {
    return "?";
  }
};
/** Schaltet ihn ein; gibt an, wie viele Eingriffe er mitschreiben kann. */
export function record() {
  let n = 0;
  trail.say = name => console.log(`[KAW]~ ${server.system.currentTick} ${name}`);
  for (const [name, type] of Object.entries(server)) {
    if (typeof type !== "function" || !type.prototype) continue;
    for (const key of Object.getOwnPropertyNames(type.prototype)) {
      const found = Object.getOwnPropertyDescriptor(type.prototype, key);
      if (typeof found?.value !== "function" || QUIET.test(key)) continue;
      const { value } = found;
      try {
        Object.defineProperty(type.prototype, key, { ...found, value(...args) {
          console.log(`[KAW]~ ${server.system.currentTick}   ${name}.${key} ${what(this)} (${args.map(what).join(" | ")})`);
          return value.apply(this, args);
        } });
        n++;
      } catch {
        // eingefroren
      }
    }
  }
  return n;
}
