// Was es nur in der Bedrock-Fassung gibt: Rubinklinge (Glutstoß), Saphirspeer (Wasserschild), Drachenzahnkette. Werte, Rezepte und Texte stehen in
// tools/kaw/dazu_kampf.py. Nichts davon läuft dauernd: Alles hängt an einem Treffer oder am Benutzen.
import { system, world } from "@minecraft/server";
import { wave } from "../core/arm.js";
import { onDamage } from "../core/damage.js";
import { addMana, mana, maxMana } from "../core/mana.js";
import { stat } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { later, soon } from "../core/time.js";
import { dragon } from "../craft/gear.js";
import { bubble, burstOf, flatOf, lineOf, ringOf, sprayOf } from "../magic/fx.js";
import { couched } from "../war/knight/couch.js";
import { ahead, aimed, away, body, burn, cone, fx, isPlayer, ready, resting, roll, snd, strike } from "./lib.js";
import { gearItem, miss } from "./use.js";

const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });

// ------------------------------------------------------------------------------------------- Rubinklinge
export const BLAST = { range: 5, cos: Math.cos(Math.PI / 4), damage: 6, sharp: 0.5, burn: 4, push: 0.9, lift: 0.28, pause: 160 };
gearItem("ruby_blade", {
  hit({ target, dimension }) {
    burn(target, 3);
    fx(dimension, "FLAME", body(target, 0.6), 6, 0.25, 0.02);
  },
  /** Glutstoß: drei Wellen aus Hitze laufen vor ihm her; wen sie treffen, der brennt und fliegt zurück. */
  use({ player, dimension, sharp, power, wear }) {
    const from = { ...player.location }, look = ahead(player), side = { x: -look.z, z: look.x };
    for (const other of cone(player, BLAST.range, BLAST.cos)) {
      if (!strike(other, power(other, BLAST.damage + BLAST.sharp * sharp), player)) continue;
      burn(other, BLAST.burn);
      away(other, from, BLAST.push, BLAST.lift, look);
    }
    for (let i = 0; i < 3; i++) {
      later(1 + i * 2, () => {
        const at = aimed(from, look, 1.3 + i * 1.5), half = 0.6 + i * 0.75;
        lineOf(dimension, "flame", { x: at.x - side.x * half, y: at.y + 0.3, z: at.z - side.z * half }, { x: at.x + side.x * half, y: at.y + 0.3, z: at.z + side.z * half },
          { n: 7 + i * 3, spread: 0.15, up: 1.8, size: 0.42 - i * 0.06, ticks: 10 });
      }, "Glutstoß");
    }
    sprayOf(dimension, "glow", up(from, 1.1), look, { n: 14, speed: 9, spread: 0.5, size: 0.22, ticks: 9, color: 0xff5a4a, glow: true });
    flatOf(dimension, "wave", up(from, 0.1), 0.5, 3.4, 8, { color: 0xff7a5a });
    fx(dimension, "LAVA", aimed(up(from, 0.6), look, 1.5), 5, 0.5);
    snd(dimension, "FIRECHARGE_USE", from, 1, roll(0.75, 0.1));
    snd(dimension, "BLAZE_SHOOT", from, 0.6, roll(0.9, 0.1));
    wear(2);
    return BLAST.pause;
  },
});

// ------------------------------------------------------------------------------------------- Saphirspeer
export const SHIELD = { holds: 6, lasts: 200, pause: 300, mana: 4 };
/** Spieler -> { left, until, turn } */
const shields = new Map();
export const shieldOf = player => (shields.get(player.id)?.until > system.currentTick ? shields.get(player.id).left : 0);

/** Legt einen Wasserschild um ihn, wenn der Speer nicht ruht. */
export function raise(player) {
  if (!ready(player, "water_shield", SHIELD.pause)) return false;
  const { dimension } = player, turn = {};
  shields.set(player.id, { left: SHIELD.holds, until: system.currentTick + SHIELD.lasts, turn });
  ringOf(dimension, "water", up(player.location, 0.2), 0.95, { n: 18, up: 2.4, ticks: 16, size: 0.26, color: 0x7fd0ff });
  bubble(dimension, player.location, player.getVelocity(), 2.6, 14, 0x9fd8ff);
  snd(dimension, "PLAYER_SPLASH", player.location, 0.7, 1.4);
  snd(dimension, "AMETHYST_BLOCK_RESONATE", player.location, 0.8, 1.2);
  actionbar(player, "§9", t("message.kingdomsatwar.sapphire_spear.shield", SHIELD.holds / 2));
  later(SHIELD.lasts, () => {
    if (shields.get(player.id)?.turn !== turn) return;
    shields.delete(player.id);
    if (player.isValid) fx(player.dimension, "SPLASH", body(player, 0.3), 10, 0.4, 0.1);          // die Zeit ist um: Er rinnt herab
  }, "Wasserschild");
  return true;
}
gearItem("sapphire_spear", {
  hit({ player, target, dimension }) {
    if (mana(player) < maxMana(player)) addMana(player, SHIELD.mana);
    fx(dimension, "SPLASH", body(target, 0.6), 8, 0.25, 0.1);
    burstOf(dimension, "glow", body(target, 0.6), { n: 5, radius: 0.2, speed: 2, size: 0.18, ticks: 8, color: 0x5fa8ff });
  },
  // (seine Pause zeigt kein Schatten am Gegenstand: Der gehört dem Zustechen. Wer die Taste hält, legt den Speer ein und will vom Schild gar nichts wissen)
  use({ player }) {
    if (raise(player)) return void wave(player);
    later(6, () => player.isValid && couched(player) < 0 && miss(player, "rest", Math.ceil(resting(player, "water_shield") / 20)), "Wasserschild ruht");
    return undefined;
  },
});

/** Was auch durch Wasser geht (Gift trägt man schon in sich, ein Zauber kommt von außen). */
const PIERCES = new Set(["void", "selfDestruct", "override", "starve", "wither"]);
const pierces = hit => PIERCES.has(hit.cause) || hit.cause === "magic" && !hit.attacker;
// (nach der Rüstung: Er zählt, was wirklich ankäme)
onDamage("Wasserschild", 164, hit => {
  if (!shields.size) return;
  const own = shields.get(hit.target.id);
  if (!own || own.until <= hit.now || pierces(hit) || hit.amount <= 0 || hit.cancel) return;
  const held = Math.min(own.left, hit.amount), { target } = hit;
  own.left -= held;
  hit.amount -= held;
  if (hit.amount <= 1e-3) hit.cancel = true;
  const broken = own.left <= 1e-3;
  if (broken) shields.delete(target.id);
  soon(() => {
    if (!target.isValid) return;
    const { dimension } = target;
    fx(dimension, "SPLASH", body(target), broken ? 30 : 14, 0.5, 0.25);
    snd(dimension, broken ? "PLAYER_SPLASH_HIGH_SPEED" : "PLAYER_SPLASH", target.location, broken ? 0.9 : 0.6, broken ? 1 : 1.5);
    if (broken) flatOf(dimension, "wave", up(target.location, 0.2), 0.5, 2.2, 8, { color: 0x7fd0ff });
  });
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => void shields.delete(playerId));

// ------------------------------------------------------------------------------------------- Drachenzahnkette
onDamage("Drachenzahn", 14, hit => {
  if (!isPlayer(hit.attacker)) return;
  const more = stat(hit.attacker, "dragon");
  if (more && dragon(hit.target)) hit.amount *= 1 + more;
});
