// Die Ausrüstung des Schöpfers: Götterschlächter (Zepter), Heiligenschein, Augenringe. Die Schwingen stehen in wings.js. Zahlen aus creator/CreatorGear
// und item/creator der Java-Mod.
import { system } from "@minecraft/server";
import { alive, dooms, heal } from "../core/combat.js";
import { epitaph } from "../core/epitaph.js";
import { later } from "../core/time.js";
import { burstOf, circle, flash, pillar, shake, shock } from "../magic/fx.js";
import { aimed, away, ahead, body, burn, eyes, foe, fx, gear, hostile, inflict, near, pierce, roll, short, shove, sight, snd, strike, undead } from "./lib.js";
import { whileWorn } from "./armor.js";
import { shoot } from "./shots.js";
import { gearItem, miss } from "./use.js";

const GOLD = 0xffd24a, HOLY = 0xffe89a;
const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });
const sparks = (dimension, at, n, spread, speed) => fx(dimension, "kingdomsatwar:divine_spark", at, n, spread, speed);

/** Treffer in Folge: Kennung -> { last, hits } */
const combos = new Map();
gearItem("creator_scepter", {
  hit(ctx) {
    const { player, target } = ctx, now = system.currentTick, combo = combos.get(player.id) ?? { last: 0, hits: 0 };
    combo.hits = now - combo.last <= 50 ? combo.hits + 1 : 1;
    combo.last = now;
    combos.set(player.id, combo);
    if (combo.hits < 3) return;
    combo.hits = 0;
    lightWave(ctx, { ...target.location });
  },
  use(ctx) {
    const { player, dimension, sneaking } = ctx, from = eyes(player), look = player.getViewDirection();
    snd(dimension, "kingdomsatwar:item.creator_scepter.cast", player.location, 1, sneaking ? 0.7 : roll(0.95, 0.15));
    if (!sneaking) {
      lightSpear(ctx, up(aimed(from, look, 0.9), -0.15), look);
      return 10;
    }
    const hit = sight(dimension, from, look, 32);
    if (!hit.block) return miss(player, "far");
    lightPillar(ctx, hit.at);
    return 120;
  },
});
/** Ein Lichtspeer, der geradeaus fliegt. */
function lightSpear({ player, dimension, power }, from, look) {
  const land = at => {
    sparks(dimension, at, 14, 0.2, 0.08);
    fx(dimension, "END_ROD", at, 8, 0.1, 0.08);
    snd(dimension, "kingdomsatwar:entity.schrolli.star", at, 1, 1.6);
  };
  shoot("kingdomsatwar:divine_shot", player, from, { x: look.x * 3, y: look.y * 3, z: look.z * 3 }, {
    life: 80, gravity: 0, inertia: 1, look: 0,
    trail(at) {
      fx(dimension, "END_ROD", at, 2, 0.08, 0.01);
      sparks(dimension, at, 1, 0.05, 0);
    },
    strike(victim, shot, at) {
      const hit = dooms("divine", () => pierce(victim, power(victim, 18), player, shot));
      epitaph(victim, "divine");
      if (hit) shove(victim, look.x * 0.5, 0.15, look.z * 0.5);
      land(at);
    },
    ground: at => land(at),
  });
}
/** Jeder dritte Treffer in Folge entfesselt eine Lichtwelle. */
function lightWave({ player, dimension, power }, at) {
  shock(dimension, up(at, 0.1), 0.6, 0.32, 16, GOLD, "star");
  flash(dimension, up(at, 1), HOLY);
  burstOf(dimension, "star", up(at, 1), { n: 8, radius: 0.3, speed: 5, size: 0.3, ticks: 10, color: HOLY, glow: true });
  sparks(dimension, up(at, 0.8), 30, { x: 1.2, y: 0.5, z: 1.2 }, 0.2);
  fx(dimension, "END_ROD", up(at, 0.6), 20, { x: 1.6, y: 0.3, z: 1.6 }, 0.08);
  snd(dimension, "kingdomsatwar:entity.schrolli.blast", at, 1, 1.3);
  for (const other of near(dimension, at, 4, 2.5, e => foe(player, e))) if (strike(other, power(other, 10), player, "magic")) away(other, at, 0.9, 0.35, ahead(player));
}
/** Eine Säule aus Licht: Kreis am Boden, vierzehn Ticks später fährt sie herab. */
function lightPillar({ player, dimension, power }, at) {
  circle(dimension, up(at, 0.02), 3.2, 14, GOLD);
  later(14, () => {
    if (!player.isValid) return;
    pillar(dimension, at, 3.2, 24, 18, HOLY);
    shock(dimension, at, 3.2, 0.25, 14, GOLD, "star");
    flash(dimension, up(at, 1), HOLY);
    fx(dimension, "END_ROD", up(at, 1), 16, { x: 1, y: 2, z: 1 }, 0.2);
    shake(dimension, at, 14, 1, 8);
    snd(dimension, "kingdomsatwar:entity.schrolli.pillar", at, 1.8, 1.2);
    for (const other of near(dimension, up(at, 9), 3.5, 11, e => foe(player, e))) if (strike(other, power(other, 30), player, "magic")) shove(other, 0, 0.8, 0);
  }, "Lichtsäule");
}

// ------------------------------------------------------------------------------------------- Heiligenschein und Augenringe
const worn = (player, slot) => short(gear(player)?.getEquipment(slot)?.typeId);
export const hasHalo = player => worn(player, "Head") === "creator_halo";
export const hasRings = player => worn(player, "Legs") === "creator_rings";
export const hasWings = player => ["creator_wings"].includes(worn(player, "Chest")) || flying.has(player.id);
/** Wer gerade mit den Schwingen des Schöpfers gleitet (dann liegt eine Elytra am Leib) – wings.js trägt es ein. */
export const flying = new Set();
/** Das ganze Ebenbild des Schöpfers: Heiligenschein, Ringe, Schwingen. */
export const image = player => hasHalo(player) && hasRings(player) && hasWings(player);

whileWorn("Schöpfer", 20, own => own.head === "creator_halo" || own.legs === "creator_rings", player => {
  if (!alive(player)) return;
  const { dimension } = player, turn = Math.floor(system.currentTick / 20);
  if (hasHalo(player)) {
    for (const id of ["blindness", "darkness"]) if (player.getEffect(id)) player.removeEffect(id);
    const life = player.getComponent("minecraft:health");
    if (turn % 3 === 0 && life.currentValue < life.effectiveMax) heal(player, image(player) ? 2 : 1);
    if (turn % 2 === 0) for (const other of near(dimension, player.location, 6, 6, e => undead(e) && foe(player, e))) {
      burn(other, 3);
      strike(other, 2, player, "magic");
      fx(dimension, "END_ROD", body(other, 0.6), 6, { x: 0.3, y: 0.4, z: 0.3 }, 0.03);
    }
    sparks(dimension, up(player.location, 2.15), 2, { x: 0.25, y: 0.05, z: 0.25 }, 0);
  }
  if (hasRings(player)) for (const other of near(dimension, player.location, 20, 20, e => hostile(e) && foe(player, e))) inflict(other, "glowing", 50);
});
