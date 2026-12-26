// Der Körper eines Wesens: Gesten abspielen, Haltungen ein- und ausschalten, Gestalt wählen. Welche es gibt, steht in data/looks.js
// (erzeugt aus den Bewegungen der Java-Mod).
import { system } from "@minecraft/server";
import { CLIPS, LOOKS, POSES } from "../data/looks.js";
import { VOICES } from "../data/voices.js";
import { sound } from "./fx.js";
import { report } from "./time.js";

/** Kurzer Name eines Wesens: „kingdomsatwar:cave_troll“ -> „cave_troll“. */
export const short = entity => entity.typeId.slice(entity.typeId.indexOf(":") + 1);

/** Wie lange eine Geste dauert (Ticks); 0, wenn es sie nicht gibt. */
export const clipTicks = (name, clip) => CLIPS[name]?.[clip] ?? 0;

/**
 * Spielt eine Geste für alle in der Nähe: `play(boss, "attack_3")`, `play(dragon, "roar")`. Gibt die Dauer in Ticks zurück.
 * `blend`: Sekunden, in denen sie ausklingt; `stop`: Molang-Bedingung, die sie vorzeitig beendet. Gehört ein Klang dazu (Brüllen, Schnappen …,
 * data/voices.js), erklingt er mit – außer mit `quiet: true`.
 */
export function play(entity, clip, { blend = 0.25, stop, quiet = false } = {}) {
  const name = short(entity);
  const ticks = clipTicks(name, clip);
  if (!ticks) {
    report("play", `${name} hat keine Bewegung „${clip}“ (nur ${Object.keys(CLIPS[name] ?? {}).join(", ")})`);
    return 0;
  }
  entity.playAnimation(`animation.kaw.${name}.${clip}`, { blendOutTime: blend, controller: `kaw_${clip}`, ...(stop ? { stopExpression: stop } : {}) });
  if (!quiet) voice(entity, clip);
  return ticks;
}

/** Der Klang einer Geste allein („roar“, „howl“ …); falsch, wenn keiner dazugehört. */
export function voice(entity, clip) {
  const [id, volume, low, high] = VOICES[short(entity)]?.[clip.replace(/_air$/, "")] ?? [];
  if (!id) return false;
  sound(entity.dimension, id, entity.location, { volume, pitch: low + Math.random() * (high - low), exact: true });
  return true;
}

// Was in diesem Tick schon geschaltet wurde: Das Spiel zeigt den neuen Wert erst im nächsten – zwei Haltungen auf einmal gingen sonst verloren.
const switched = new Map();
let switchedAt = -1;
function posesOf(entity) {
  if (switchedAt !== system.currentTick) {
    switchedAt = system.currentTick;
    switched.clear();
  }
  return switched.get(entity.id) ?? entity.getProperty("kingdomsatwar:poses") ?? 0;
}

/** Schaltet eine dauernde Haltung: `pose(soldier, "salute", true)`. Mehrere zugleich sind möglich. */
export function pose(entity, name, on = true) {
  const bit = POSES[short(entity)]?.[name];
  if (bit === undefined) return report("pose", `${short(entity)} hat keine Haltung „${name}“`);
  const now = posesOf(entity);
  const next = on ? now | (1 << bit) : now & ~(1 << bit);
  if (next === now) return;
  entity.setProperty("kingdomsatwar:poses", next);
  switched.set(entity.id, next);
}

export const hasPose = (entity, name) => {
  const bit = POSES[short(entity)]?.[name];
  return bit !== undefined && (posesOf(entity) >> bit) % 2 === 1;
};
/** Kennt es diese Haltung überhaupt? */
export const canPose = (entity, name) => POSES[short(entity)]?.[name] !== undefined;

/** Wählt die Gestalt: Nummer oder Schlüssel aus LOOKS („smith/1“, „fleckvieh“). */
export function look(entity, key) {
  const looks = LOOKS[short(entity)];
  if (!looks) return;
  const number = typeof key === "number" ? key : looks.findIndex(keys => keys.includes(key));
  if (number < 0) return report("look", `${short(entity)} hat keine Gestalt „${key}“`);
  entity.setProperty("kingdomsatwar:look", Math.min(number, looks.length - 1));
}

export const lookKeys = entity => LOOKS[short(entity)]?.[entity.getProperty("kingdomsatwar:look") ?? 0] ?? [];

/**
 * Ist er über dem, was bei der Höhe `floor` über den Boden läuft (Ring, Faden, Strahl)? Wer in der Luft ist, oder wer höher steht als `clear`. In Java zählt allein die Höhe 0,9 –
 * so hoch ist ein Sprung aber nur sechs Ticks lang, und ein langsamer Ring braucht fünf, um vorbeizulaufen: Über einen Realm traf er auch den, der auf seinem Bildschirm genau
 * richtig sprang. Dazu gehört, dass die Welle erst trifft, wenn man sie bei sich sieht (DELAY in boss/core/fx.js).
 */
export const over = (entity, floor, clear = 0.9) => entity.location.y - floor >= clear || !entity.isOnGround && !entity.isInWater;
