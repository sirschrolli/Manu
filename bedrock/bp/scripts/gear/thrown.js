// Der Sturmdreizack: halten zum Ausholen, loslassen zum Werfen. Er kehrt immer zurück – so lange gehört er niemandem: Der Stapel steht im Buch des
// Spielers, damit er weder beim Ausloggen noch beim Tod verloren geht. Flug, Böe und Rückkehr: items/shots.js. Der Frostspeer wird vom Spiel selbst geworfen.
import { GameMode } from "@minecraft/server";
import { on } from "../core/bus.js";
import { hand as give } from "../core/coins.js";
import { alive } from "../core/combat.js";
import { onJoin } from "../core/stats.js";
import { read, write } from "../core/store.js";
import { every, report } from "../core/time.js";
import { chill, throwTrident } from "../items/shots.js";
import { pack, unpack } from "../items/stack.js";
import { gear, snd, wear } from "./lib.js";
import { gearItem } from "./use.js";

const KEY = "kaw:thrown";
/** Welche gerade unterwegs sind: Kennung des Geworfenen -> { player, trident } */
const flying = new Map();

/** Legt ihn zurück: in die leere Hand, sonst ins Inventar, sonst vor die Füße. */
function giveBack(player, stack) {
  const hand = gear(player)?.getEquipmentSlot("Mainhand");
  if (hand && !hand.hasItem()) hand.setItem(stack);
  else give(player, stack);
  snd(player.dimension, "ITEM_PICKUP", player.location, 0.3, 1.2);
}
function recall(player) {
  const away = read(player, KEY, []);
  if (!away.length) return;
  write(player, KEY, undefined);
  for (const note of away) {
    try {
      giveBack(player, unpack(note));
    } catch (error) {
      report("Sturmdreizack", error);
    }
  }
}

gearItem("storm_trident", {
  hold: {
    ready: 10,
    release({ player, stack }) {
      if (typeof throwTrident !== "function") return undefined;
      const life = stack.getComponent("minecraft:durability");
      if (life && life.damage + 1 >= life.maxDurability) {
        snd(player.dimension, "ITEM_BREAK", player.location, 0.4, 1.6);          // zu zerschlagen, um geworfen zu werden
        return 20;
      }
      wear(player, 1);
      const now = gear(player).getEquipment("Mainhand");
      const trident = throwTrident(player, 2.5);
      if (player.getGameMode() !== GameMode.Creative) {
        write(player, KEY, [...read(player, KEY, []), pack(now)]);
        gear(player).setEquipment("Mainhand", undefined);
        flying.set(trident.id, { player, trident });
      }
      return undefined;
    },
  },
});
on("trident_back", ({ owner }) => owner?.isValid && alive(owner) && recall(owner));
onJoin(recall);
// Selbst sagt er es nur, solange er geladen ist. Reist sein Werfer fort (und das Land hinter ihm geht), oder ist der Dreizack ins Nichts gefallen oder mit einer Kampfwelt aufgeräumt,
// dann kommt er von hier zurück. (Wer inzwischen starb, bekommt ihn, sobald er wieder lebt.)
every(10, () => {
  for (const [id, { player, trident }] of flying) {
    if (player.isValid && (trident.isValid || !alive(player))) continue;
    flying.delete(id);
    if (player.isValid) recall(player);          // (wer ging, bekommt ihn beim Wiederkommen)
  }
}, "Sturmdreizack");

gearItem("frost_spear", { hit: ({ target }) => alive(target) && typeof chill === "function" && chill(target) });
