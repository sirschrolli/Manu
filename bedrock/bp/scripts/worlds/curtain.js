// Zwischen den Welten: Solange drüben das Land entsteht, steht der Reisende im Dunkeln – mit dem Namen der Welt, in die es geht, einem Satz über sie und einem
// Balken, der zeigt, wie weit es ist. (In Java ist der Wechsel ein Augenblick; auf Bedrock setzt ein Script das Land.) Die Schrift bleibt über dem dunklen
// Bild sichtbar. Drüben steht der Name noch, während sich der Nebel lichtet (air.js). Wer im Dunkeln steht, den trifft nichts.
//
//   await veiled(player, versprechen, { to: "fae", share: () => 0.4 })      `after`: so lange (Ticks) steht der Name danach noch, `rest`: so lange (s) bleibt es noch dunkel
import { system } from "@minecraft/server";
import { onDamage } from "../core/damage.js";
import { soundTo } from "../core/fx.js";
import { mark, marked } from "../core/screen.js";
import { actionbar, hold, join, t, title } from "../core/text.js";
import { later } from "../core/time.js";

const world = name => `dimension.kingdomsatwar.${name}`;
/** Welt -> Farbe der Schrift, Farbe des Dunkels, Name, ein Satz */
const BOARDS = {
  fae: ["§d", [0.11, 0.03, 0.1], world("fae_realm"), "kaw.reise.fae"],
  shadow: ["§5", [0.03, 0.01, 0.07], "kaw.reise.shadow", "kaw.reise.shadow.d"],
  void: ["§d", [0.02, 0.01, 0.06], world("the_void"), "kaw.reise.void"],
  abyss: ["§c", [0.08, 0.01, 0.01], world("the_abyss"), "kaw.reise.abyss"],
  urmeer: ["§3", [0.0, 0.05, 0.09], world("urmeer"), "kaw.reise.urmeer"],
  mirror: ["§b", [0.06, 0.06, 0.1], "kaw.reise.mirror", "kaw.reise.mirror.d"],
  home: ["§a", [0.02, 0.03, 0.05], "kaw.reise.home", "kaw.reise.home.d"],
  // die Kampfwelten (boss/core/arena.js)
  arcane_sphere: ["§d", [0.1, 0.03, 0.2], world("arcane_sphere"), "kaw.reise.arcane_sphere"],
  moon_stage: ["§b", [0.04, 0.05, 0.13], world("moon_stage"), "kaw.reise.moon_stage"],
  ember_forge: ["§6", [0.12, 0.04, 0.0], world("ember_forge"), "kaw.reise.ember_forge"],
  star_canopy: ["§e", [0.02, 0.03, 0.12], world("star_canopy"), "kaw.reise.star_canopy"],
  error_space: ["§a", [0.0, 0.03, 0.02], world("error_space"), "kaw.reise.error_space"],
  throne_realm: ["§5", [0.05, 0.02, 0.09], world("throne_realm"), "kaw.reise.throne_realm"],
  world_maw: ["§c", [0.1, 0.0, 0.01], world("world_maw"), "kaw.reise.world_maw"],
  creation: ["§e", [0.12, 0.1, 0.05], world("creation"), "kaw.reise.creation"],
};
/** Aus so vielen Stücken besteht der Balken */
const STEPS = 10;

const hidden = new Map();
onDamage("im Dunkeln zwischen zwei Welten", 250, hit => {
  if (hidden.has(hit.target.id) && hit.cause !== "void") hit.cancel = true;
});

/** Verdunkelt den Blick, solange `promise` läuft. `to`: wohin es geht (ohne: nur dunkel), `share`: wie weit es ist (0 bis 1). */
export async function veiled(player, promise, { to, share, after = 70, rest = 1 } = {}) {
  let over = false;
  const { id } = player, [ink, [red, green, blue], name, words] = BOARDS[to] ?? BOARDS.shadow, done = promise.finally(() => (over = true));
  // (nur beim ersten Mal wird es allmählich dunkel: Jedes weitere hält es dunkel, ohne dass es dazwischen aufblitzt)
  const dark = (hold, rise = 0) => player.camera.fade({ fadeColor: { red, green, blue }, fadeTime: { fadeInTime: rise, holdTime: hold, fadeOutTime: 1.2 } });
  let shown = 0;
  hidden.set(id, (hidden.get(id) ?? 0) + 1);
  try {
    for (let i = 0; !over && player.isValid; i++) {
      if (i % 4 === 0) dark(2.6, i ? 0 : 0.4);
      // (dauert es nur einen Augenblick, blitzt keine Tafel auf)
      if (BOARDS[to] && i === 1) {
        title(player, join(ink, t(name)), join("§7", t(words)), { stay: 1200, fadeIn: 0, fadeOut: 0 });
        soundTo(player, "PORTAL_TRAVEL", { volume: 0.25, pitch: 1.15 });
      }
      if (share && i > 2) {
        shown = Math.max(shown, Math.min(STEPS, Math.floor(share() * STEPS + 0.2)));
        actionbar(player, "§7", t("kaw.reise.land"), `  ${ink}${"■".repeat(shown)}§8${"■".repeat(STEPS - shown)}`);
      }
      await Promise.race([done.catch(() => undefined), system.waitTicks(10)]);
    }
  } finally {
    if (hidden.get(id) > 1) hidden.set(id, hidden.get(id) - 1);
    else hidden.delete(id);
  }
  if (player.isValid) {
    // einen Augenblick noch dunkel, bis sein Gerät das Land gezeichnet hat, dann lichtet es sich; der Name steht noch ein wenig
    dark(rest);
    const card = marked(player, "kaw:titel");
    if (card) {
      hold(player, after, "title");
      later(after, () => player.isValid && marked(player, "kaw:titel") === card && mark(player, "kaw:titel", ""), "Reisetafel");
    }
  }
  return done;
}
