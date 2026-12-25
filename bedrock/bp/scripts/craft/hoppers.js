// Trichter an Räucherkammer, Gärfass und Marktstand. Die von Minecraft kennen die Behälter eigener Bausteine nicht, darum reicht hier das Script hinein und heraus:
// Ein Trichter darüber oder daneben hängt nur ein, was sich verarbeiten lässt; der darunter nimmt, was fertig ist. (In Java zieht der untere auch
// Unfertiges heraus – so läuft hier beides von selbst.)
import { gameTime } from "../core/clock.js";

/** Wo der Trichter steht und wohin er dann zeigen muss (facing_direction). */
const MOUTHS = [["above", 0], ["north", 3], ["south", 2], ["west", 5], ["east", 4]];
const bagOf = block => block.getComponent("minecraft:inventory")?.container;
/** Ein Trichter, den kein Redstone anhält. */
const open = block => block?.typeId === "minecraft:hopper" && !block.permutation.getState("toggle_bit");

/** Reicht ein einziges Stück weiter, auf das `fits` passt; false: nichts dabei oder kein Platz. */
function pass(from, to, fits) {
  if (!from || !to) return false;
  for (let i = 0; i < from.size; i++) {
    const stack = from.getItem(i);
    if (!stack || !fits(stack)) continue;
    const one = stack.clone();
    one.amount = 1;
    if (to.addItem(one)) continue;
    if (stack.amount > 1) {
      stack.amount -= 1;
      from.setItem(i, stack);
    } else from.setItem(i);
    return true;
  }
  return false;
}

const piecesNow = () => 2 + (Math.floor(gameTime() / 20) & 1);

/**
 * Dasselbe für einen Baustein, dessen Ware nicht in einem Behälter liegt (der Marktstand): `take(stack)` nimmt ein Stück davon an oder sagt false, `give(trichter)`
 * legt ein Stück in den Behälter darunter oder sagt false. Wahr, wenn sich etwas bewegt hat.
 */
export function spouts(block, take, give) {
  let moved = false;
  for (const [side, facing] of MOUTHS) {
    const hopper = block[side]();
    if (!open(hopper) || hopper.permutation.getState("facing_direction") !== facing) continue;
    const bag = bagOf(hopper);
    for (let i = 0, left = piecesNow(); bag && i < bag.size && left > 0; i++) {
      const stack = bag.getItem(i);
      if (!stack) continue;
      let taken = 0;
      while (left > 0 && taken < stack.amount && take(stack)) taken++, left--;
      if (!taken) continue;
      moved = true;
      if (taken === stack.amount) bag.setItem(i);
      else stack.amount -= taken, bag.setItem(i, stack);
    }
  }
  const below = block.below(), bag = open(below) && bagOf(below);
  for (let left = piecesNow(); bag && left > 0 && give(bag); left--) moved = true;
  return moved;
}

/** Einmal je Sekunde: `takes(stack)` – was hineindarf, `gives(stack)` – was unten herauskommt; je Trichter zwei bis drei Stück wie in Minecraft. */
export function hoppers(block, takes, gives) {
  const pieces = piecesNow();
  const move = (from, to, fits) => {
    for (let i = 0; i < pieces; i++) if (!pass(from, to, fits)) return;
  };
  for (const [side, facing] of MOUTHS) {
    const hopper = block[side]();
    if (open(hopper) && hopper.permutation.getState("facing_direction") === facing) move(bagOf(hopper), bagOf(block), takes);
  }
  const below = block.below();
  if (open(below)) move(bagOf(block), bagOf(below), gives);
}
