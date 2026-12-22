// Mana (magic/Mana der Java-Mod): wie viel ein Spieler hat, wie viel er fasst, wie schnell es wiederkehrt. Die Kosten der Zauber rechnet die
// Magie aus; bezahlen und zurückgeben geht hier.
//
//   mana(player), maxMana(player)                     Stand und Fassungsvermögen
//   addMana(player, 5), spendMana(player, 20)         `spendMana` sagt, ob es gereicht hat; danach kommt kurz nichts zurück
//
// Mehr fassen und schneller erholen: `setStats(player, "…", { mana: 20, mana_regen: 0.1 })`. Der Stab gibt seine Stufe über
// `answer("staff_level", ({ player }) => 0…)` an (20 Mana und 1 Mana je Sekunde mehr je Stufe); wer das Mana versiegen lässt (ein Fluch), über
// `answer("no_mana_regen", …)`.
import { GameMode, system, world } from "@minecraft/server";
import { ask } from "./bus.js";
import { alive } from "./combat.js";
import { stat } from "./stats.js";
import { read, write } from "./store.js";
import { every } from "./time.js";

const BASE = 100, PER_LEVEL = 20, REGEN = 4, REGEN_PER_LEVEL = 1;
/** Nach einem Zauber so lange keine Erholung (Ticks). */
const REST = 30;
const KEY = "kaw:mana";

/** Spieler -> { value, until, saved } */
const pools = new Map();
function pool(player) {
  let own = pools.get(player.id);
  if (!own) {
    const value = read(player, KEY, BASE);
    pools.set(player.id, (own = { value, until: 0, saved: value }));
  }
  return own;
}

const staff = player => ask("staff_level", { player }, 0);
export const mana = player => pool(player).value;
export const maxMana = player => Math.max(0, BASE + PER_LEVEL * staff(player) + stat(player, "mana"));
export const manaShare = player => (maxMana(player) > 0 ? mana(player) / maxMana(player) : 0);

export function setMana(player, value) {
  pool(player).value = Math.max(0, Math.min(maxMana(player), value));
}
export const addMana = (player, amount) => setMana(player, mana(player) + amount);

export const freeMana = player => player.getGameMode() === GameMode.Creative;
export const hasMana = (player, cost) => freeMana(player) || mana(player) + 1e-3 >= cost;

/** Zieht die Kosten ab; `false`, wenn es nicht reicht. */
export function spendMana(player, cost) {
  if (!hasMana(player, cost)) return false;
  pool(player).until = system.currentTick + REST;
  if (!freeMana(player)) setMana(player, mana(player) - cost);
  return true;
}

every(5, () => {
  for (const player of world.getAllPlayers()) {
    const own = pool(player), max = maxMana(player);
    if (own.value > max) own.value = max;
    if (own.value >= max || system.currentTick < own.until || !alive(player) || ask("no_mana_regen", { player }, false)) continue;
    own.value = Math.min(max, own.value + ((REGEN + REGEN_PER_LEVEL * staff(player)) * (1 + stat(player, "mana_regen"))) / 4);
  }
}, "Mana");
every(200, () => {
  for (const player of world.getAllPlayers()) {
    const own = pools.get(player.id);
    if (own && Math.abs(own.saved - own.value) > 1) write(player, KEY, (own.saved = Math.round(own.value)));
  }
}, "Mana sichern");
world.beforeEvents.playerLeave.subscribe(({ player }) => {
  const own = pools.get(player.id);
  if (own) write(player, KEY, Math.round(own.value));
});
world.afterEvents.playerLeave.subscribe(event => pools.delete(event.playerId));
