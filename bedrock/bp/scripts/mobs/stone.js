// Versteinern (Java: StoneGaze): Der Blick des Basilisken sammelt sich in seinem Opfer. Erst wird es schwerfällig (petrifying I–III), bei hundert steht
// es ganz zu Stein da (petrified). Wen kein Blick mehr trifft, von dem bröckelt der Stein nach zwei Sekunden wieder ab.
//
//   gaze(opfer, 1)     ein Tick unter seinem Blick (2, wenn man ihm in die Augen sieht)
//   stoneOf(opfer)     0–99
//
// Ein Spieler sieht den Stein vom Rand des Bildschirms her wachsen („kaw:stein“, tools/kaw/szenen.py); ganz versteinert deckt er fast alles zu.
import { system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { clear, give, left, level } from "../core/effects.js";
import { sound } from "../core/fx.js";
import { digits, mark } from "../core/screen.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { dust } from "./fx.js";
import { height, middle } from "./strike.js";

const FULL = 100, PLAYER = 50, MOB = 80, FADE_DELAY = 40, STONE = 0x8a8a84, CRUMBLE = 7;
/** Kennung -> { victim, stone, at } */
const stones = new Map();
/** So weit (0–1) steht ihm der Stein vor den Augen, in Schritten von einem Zwanzigstel. */
const veil = (victim, share) => victim.typeId === "minecraft:player" && mark(victim, "kaw:stein", share > 0 ? `s${digits(50 * Math.ceil(share * 20), 4)}` : "");

export const stoneOf = victim => stones.get(victim?.id)?.stone ?? 0;
export const petrified = victim => level(victim, "petrified") > 0;
export const rubble = (entity, count) => dust(entity.dimension, middle(entity), STONE, { count, wide: 0.35, high: height(entity) * 0.35, speed: 0.9, rise: -2, size: 1.4 });

export function gaze(victim, amount) {
  if (petrified(victim)) return;
  const entry = stones.get(victim.id) ?? { victim, stone: 0 };
  entry.stone += amount;
  entry.at = system.currentTick;
  stones.set(victim.id, entry);
  if (entry.stone >= FULL) petrify(victim);
  else stage(entry);
}

export function petrify(victim, ticks = victim.typeId === "minecraft:player" ? PLAYER : MOB) {
  stones.delete(victim.id);
  clear(victim, "petrifying");
  if (!give(victim, "petrified", ticks, 0, { quiet: true })) return;
  victim.clearVelocity();
  sound(victim.dimension, "entity.basilisk.petrify", victim.location, { pitch: 0.9 + Math.random() * 0.2 });
  rubble(victim, 30);
  veil(victim, 1);
  if (victim.typeId === "minecraft:player") {
    actionbar(victim, "§7", t("message.kingdomsatwar.petrified"));
    // wer unsere Anzeigen nicht hat, dem wird es wenigstens einen Atemzug lang grau
    if (ask("plain_screen", { player: victim }, false)) victim.camera.fade({ fadeColor: { red: 0.46, green: 0.46, blue: 0.42 }, fadeTime: { fadeInTime: 0.15, holdTime: 0.35, fadeOutTime: 0.8 } });
  }
  later(ticks, () => {
    if (!victim.isValid) return;
    sound(victim.dimension, "entity.basilisk.crumble", victim.location, { pitch: 0.95 + Math.random() * 0.1 });
    rubble(victim, 36);
    for (let n = 1; n <= CRUMBLE; n++) later(4 * n, () => victim.isValid && !petrified(victim) && !stones.has(victim.id) && veil(victim, 1 - n / CRUMBLE), "Stein bröckelt");
  }, "Stein bröckelt");
}

function stage({ victim, stone }) {
  veil(victim, (0.9 * stone) / FULL);
  const want = Math.min(3, Math.floor(stone / 25)), now = level(victim, "petrifying");
  if (want === now && (!want || left(victim, "petrifying") > 20)) return;
  if (want !== now) clear(victim, "petrifying");
  if (want) give(victim, "petrifying", 60, want - 1, { quiet: want === now });
}

every(3, () => {
  for (const [id, entry] of stones) {
    if (!entry.victim.isValid) {
      stones.delete(id);
      continue;
    }
    if (system.currentTick - entry.at <= FADE_DELAY) continue;
    if (--entry.stone > 0) stage(entry);
    else stones.delete(id), clear(entry.victim, "petrifying"), veil(entry.victim, 0);
  }
}, "Versteinerung");
// Nach dem Tod ist der Stein fort, wie in Java
world.afterEvents.entityDie.subscribe(guard("Stein nach dem Tod", ({ deadEntity }) => stones.delete(deadEntity.id) && deadEntity.isValid && veil(deadEntity, 0)));
