// Hört mit, was erklingt – nur solange die Probe läuft (die Klangprobe sieht nach, ob tests/lib/names.js mithört):
//
//   probe("Priester", listening(async ({ ok }) => { …; ok(heard.some(h => h.id === "block.bell.hit")); }), { seconds: 180 });
import { Dimension } from "@minecraft/server";

/** Was seit dem letzten Leeren erklang: { id, at, volume, pitch } */
export const heard = [];
export const listening = run => async test => {
  const { playSound } = Dimension.prototype;
  Dimension.prototype.playSound = function (id, at, options) {
    heard.push({ id, at, ...options });
    return playSound.call(this, id, at, options);
  };
  try {
    await run(test);
  } finally {
    Dimension.prototype.playSound = playSound;
  }
};
