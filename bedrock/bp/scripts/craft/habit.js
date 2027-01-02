// Aus alter Gewohnheit: Wer Essen noch in der Werkbank, im Ofen oder am Lagerfeuer machen will, erfährt, an welcher Kochstelle es jetzt entsteht (Java: HomeCooking.hint und onUseBlock, dieselben
// Zeilen) – das Spiel selbst täte wortlos nichts. Trägt er Rohes hin, steht es sofort über der Leiste. Was jemand in ein offenes Fenster legt, meldet Bedrock keinem Script; aber was in der Werkbank
// liegt, fehlt solange in seinem Gepäck, und in einen Ofen kann man hineinsehen. Gesagt wird das, wenn er sich wieder rührt: Dann ist das Fenster zu, und er kann es lesen.
import { system, world } from "@minecraft/server";
import { HOME } from "../data/recipes_home.js";
import { actionbar, t } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { creative, nameOf, stock } from "./bag.js";
import { grills, lay } from "./grill.js";
import { roast, suits } from "./home.js";
import { mainhand } from "./station.js";

const OVEN = /^minecraft:(lit_)?(furnace|smoker)$/, FIRE = /^minecraft:(soul_)?campfire$/, BENCH = "minecraft:crafting_table";
const place = d => t(`kitchen.kingdomsatwar.station.${d.station}`);
const elsewhere = (player, d) => actionbar(player, "§6", t("kitchen.kingdomsatwar.home.elsewhere", place(d)));

world.beforeEvents.playerInteractWithBlock.subscribe(guard("Kochen am alten Platz", event => {
  const { player, block, itemStack, isFirstEvent } = event, fire = FIRE.test(block.typeId);
  if (!itemStack || player.isSneaking || !fire && !OVEN.test(block.typeId)) return;
  const d = roast(itemStack), grill = fire && d?.fire && grills();
  // Gart das Lagerfeuer in dieser Welt (grill.js), liegt das Stück dort – und er beißt nicht hinein, wenn er die Taste hält
  if (grill) event.cancel = true;
  if (d && isFirstEvent) system.run(guard("Hinweis zur Küche", () => {
    if (!player.isValid) return;
    if (!grill) elsewhere(player, d);
    else if (roast(mainhand(player)) === d) lay(player, block, d);
  }));
}));

// ------------------------------------------------------------------------------------------- Vor einem offenen Fenster
/** Gerichte, die man bis 1.0.12 an der Werkbank machte */
const CRAFTED = HOME.filter(d => !d.xp), size = d => d.needs.reduce((sum, need) => sum + need.count, 0);
/** Welches Gericht jemand meint, der genau das ins Gitter legt ([{ stack, count }]): jede Zutat da, nichts anderes dabei. Passen mehrere, das mit den meisten Zutaten. */
export function meant(gone) {
  const fits = d => gone.every(({ stack }) => d.needs.some(need => suits(need, stack)))
    && d.needs.every(need => gone.reduce((sum, { stack, count }) => sum + (suits(need, stack) ? count : 0), 0) >= need.count);
  return gone.length ? CRAFTED.filter(fits).sort((a, b) => size(b) - size(a))[0] : undefined;
}

/** So lange (Ticks) müssen die Zutaten im Gitter liegen: Wer nur sein Gepäck sortiert, meint nichts. */
const LONG = 20, REST = 6;
/** Spieler -> { player, block, had: Kennung -> { stack, count }, pose, still: so lange rührt er sich nicht, d: was er hineinlegte, since, back: alles ist wieder in seinem Gepäck } */
const standing = new Map();
const carried = player => {
  const sums = new Map();
  for (const { stack } of stock(player)) sums.set(stack.typeId, { stack, count: (sums.get(stack.typeId)?.count ?? 0) + stack.amount });
  return sums;
};
const pose = player => {
  const { x, y, z } = player.location, look = player.getRotation();
  return [x, y, z, look.x, look.y].map(n => n.toFixed(1)).join();
};

export function begin(player, block) {
  standing.set(player.id, { player, block, had: carried(player), pose: pose(player), still: 0, d: undefined, since: 0, born: system.currentTick });
}
/** In seinem Gepäck hat sich etwas bewegt: Was fehlt, liegt im Gitter (oder hängt am Mauszeiger). Was dazukommt, hob er nebenbei auf (oder er hat etwas gewerkt: Dann kommen die Zutaten nicht wieder). */
export function look(own) {
  const now = carried(own.player), gone = [];
  for (const [id, more] of now) if (more.count > (own.had.get(id)?.count ?? 0)) own.had.set(id, more);
  for (const [id, { stack, count }] of own.had) if (count > (now.get(id)?.count ?? 0)) gone.push({ stack, count: count - (now.get(id)?.count ?? 0) });
  const d = meant(gone), tick = system.currentTick;
  own.back = !gone.length;
  if (d) return void (d === own.d || Object.assign(own, { d, since: tick }));
  // wieder alles da: Er hat es herausgenommen, oder das Fenster ging zu. Fehlt etwas anderes, meinte er es nicht so
  if (gone.length || tick - own.since < LONG) own.d = undefined;
}
/** Das Fenster ist zu. Gibt zurück, was ihm gesagt wurde. */
export function done(own) {
  const { player, block, d } = own;
  standing.delete(player.id);
  if (d && own.back && block.typeId === BENCH) {
    actionbar(player, "§6", t("kitchen.kingdomsatwar.home.instead", nameOf(d.item), place(d)));
    return d;
  }
  const raw = OVEN.test(block.typeId) ? roast(block.getComponent("minecraft:inventory")?.container?.getItem(0)) : undefined;
  if (raw) elsewhere(player, raw);
  return raw;
}
export const stands = player => standing.get(player.id);

world.afterEvents.playerInteractWithBlock.subscribe(guard("Fenster einer Werkbank", ({ player, block, isFirstEvent }) => {
  if (isFirstEvent && player.isValid && block.isValid && !creative(player) && !player.isSneaking && (block.typeId === BENCH || OVEN.test(block.typeId))) begin(player, block);
}));
world.afterEvents.playerInventoryItemChange.subscribe(guard("Zutaten in der Werkbank", ({ player }) => {
  const own = standing.get(player.id);
  if (!own || own.due || own.block.typeId !== BENCH) return;
  own.due = true;                                                       // (ein Handgriff meldet sich je Fach einmal: einmal nachsehen genügt)
  system.run(guard("Zutaten in der Werkbank", () => {
    own.due = false;
    if (player.isValid && standing.get(player.id) === own) look(own);
  }));
}));
every(2, () => {
  for (const [id, own] of standing) {
    if (!own.player.isValid || !own.block.isValid) {
      standing.delete(id);
      continue;
    }
    const now = pose(own.player), same = now === own.pose;
    own.pose = now;
    if (same) own.still += 2;
    else if (own.still >= REST) done(own);                              // er stand still und rührt sich wieder
    else if (system.currentTick - own.born > 100) standing.delete(id);  // er ist nie stehen geblieben: Da ging kein Fenster auf
    else own.still = 0;
  }
}, "Vor der Werkbank");
