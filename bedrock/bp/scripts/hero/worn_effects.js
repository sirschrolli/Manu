// Was manche Teile über ihre Werte hinaus können (SpoilsEvents, MeteorGear und WornAccessories der Java-Mod). Fallenfinder-Amulett und Talisman der
// Wahrheit gehören zu den Dungeons – die fragen mit `ask("worn", { player }, [])` nach.
import { system, world } from "@minecraft/server";
import { alive, heal, health, hurt } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { apply } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { stat } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { facing, norm, sub } from "../core/vec.js";
import { WORN } from "../data/accessories.js";
import { dress, mirrorWriting, WEAPON, weaponOf } from "../dungeon/mirror/image.js";
import { roll } from "./crowns.js";
import { fling, foes, is, isBoss, isPlayer } from "./foes.js";
import { body, burst, cloud, dust, ripple, sound } from "./light.js";
import { natural } from "./plants.js";
import { weaponDamage } from "./powers.js";
import { ready, rest } from "./rest.js";
import { pieces, refreshWorn, silent, wears } from "./worn.js";

const now = () => system.currentTick;

// ------------------------------------------------------------------------------------------------ Schaden
onDamage("Zubehör: Schutz", 117, hit => {
  if (!isPlayer(hit.target)) return;
  // Ring der Totenwache: Untote treffen ein Drittel schwächer;  Frostherz: er erfriert nie
  if (hit.attacker && is(hit.attacker, "U") && wears(hit.target, "deathwatch_ring")) hit.amount *= WORN.DEATHWATCH_FACTOR;
  if (hit.cause === "freezing" && wears(hit.target, "frost_heart")) hit.cancel = true;
});

afterDamage("Zubehör", hit => {
  const { target: player, attacker, melee, amount, quiet } = hit;
  if (!isPlayer(player) || !alive(player) || amount <= 0 || quiet) return;
  const mine = pieces(player);
  if (!mine.length) return;
  const life = health(player).currentValue, other = attacker && attacker.id !== player.id && alive(attacker) ? attacker : undefined;
  if (life <= WORN.SCARAB_THRESHOLD && wears(player, "scarab_amulet")) rebirth(player);
  if (life < WORN.AMULET_THRESHOLD && wears(player, "meteor_amulet")) starShield(player);
  if (!other) return;
  if (!isPlayer(other) && wears(player, "mirror_ring")) mirrorAlly(player);
  if (melee && wears(player, "forge_heart") && !other.getComponent("minecraft:fire_immune")) {
    other.setOnFire(WORN.RETALIATE_TICKS / 20, true);
    cloud(player.dimension, "flame", body(other, 0.5), 10, 0.3, 0.03);
  }
  if (melee && wears(player, "frost_heart")) {
    apply(other, "slowness", WORN.RETALIATE_TICKS, 2);
    cloud(player.dimension, "snowflake", body(other), 12, 0.3, 0.02);
  }
  if (wears(player, "pocket_watch")) stopTime(player);
});

/** Skarabäus-Amulett: Unter zwei Herzen rollt der Skarabäus die Sonne neu herauf – dann ruht er zwei Minuten. */
export function rebirth(player) {
  if (!ready(player, "scarab")) return false;
  rest(player, "scarab", WORN.SCARAB_PAUSE);
  player.addEffect("regeneration", WORN.SCARAB_REGENERATION, { amplifier: 1 });
  player.addEffect("absorption", WORN.SCARAB_ABSORPTION, { amplifier: 0 });
  const { dimension, location: at } = player;
  cloud(dimension, "falling_dust", body(player, 0.6), 30, { x: 0.6, y: 0.5, z: 0.6 }, 0, { block: "minecraft:sand" });
  cloud(dimension, "wax_on", body(player), 16, { x: 0.5, y: 0.7, z: 0.5 }, 0.4);
  cloud(dimension, "end_rod", body(player, 0.5), 8, { x: 0.3, y: 0.6, z: 0.3 }, 0.05);
  sound(dimension, "block.beacon.power_select", at, { volume: 0.9, pitch: 1.5 });
  sound(dimension, "block.sand.break", at, { volume: 1, pitch: 0.7 });
  actionbar(player, "§6", t("message.kingdomsatwar.scarab_amulet.rebirth"));
  return true;
}
/** Meteoramulett: Unter vier Herzen legt sich ein Sternenschild um ihn – dann ruht es drei Minuten. */
export function starShield(player) {
  if (!ready(player, "star_shield")) return false;
  rest(player, "star_shield", WORN.AMULET_PAUSE);
  player.addEffect("absorption", WORN.AMULET_TICKS, { amplifier: WORN.AMULET_AMPLIFIER });
  const { dimension, location: at } = player;
  cloud(dimension, "end_rod", body(player), 24, { x: 0.6, y: 0.7, z: 0.6 }, 0.06);
  cloud(dimension, "firework", body(player, 0.5), 14, 0.4, 0.12);
  cloud(dimension, "small_flame", body(player, 0.3), 10, 0.5, 0.02);
  sound(dimension, "block.amethyst_block.resonate", at, { volume: 1, pitch: 0.8 });
  sound(dimension, "item.firecharge.use", at, { volume: 0.5, pitch: 1.4 });
  actionbar(player, "§6", t("message.kingdomsatwar.meteor_amulet.shield"));
  return true;
}
/** Taschenuhr: Um den Träger bleibt zwei Sekunden die Zeit stehen – Feinde werden fast reglos, Bosse nur langsam. */
export function stopTime(player) {
  if (!ready(player, "watch")) return false;
  rest(player, "watch", WORN.WATCH_PAUSE);
  const { dimension, location: at } = player;
  for (const foe of foes(player, at, WORN.WATCH_RADIUS, now())) {
    apply(foe, "slowness", WORN.WATCH_TICKS, isBoss(foe) ? 1 : 4);
    dust(dimension, body(foe), WORN.WATCH_GOLD, 10, { x: 0.3, y: 0.5, z: 0.3 });
  }
  ripple(dimension, at, WORN.WATCH_GOLD, WORN.WATCH_RADIUS, 0.8);
  cloud(dimension, "end_rod", body(player), 8, 0.4, 0.02);
  sound(dimension, "entity.hour_warden.time_stop", at, { volume: 0.8, pitch: 1.4 });
  actionbar(player, "§6", t("message.kingdomsatwar.pocket_watch.stop"));
  return true;
}

// ------------------------------------------------------------------------------------------------ Ring der Spiegelbilder
/** Spiegelbild -> { image, player, damage, until } – Laufen, Zielen und Zuschlagen kann es selbst (bp/entities/held.patch.json). */
const images = new Map();
const EVENTS = { [WEAPON.BOW]: "kaw:ally_bow", [WEAPON.CROSSBOW]: "kaw:ally_bow", [WEAPON.TRIDENT]: "kaw:ally_trident" };
/** Pfeile und Dreizack treffen mindestens so hart (Bogen und Armbrust haben keinen Hiebschaden). */
const SHOT = 6;
/** Manchmal springt dem Getroffenen sein Spiegelbild zur Seite und kämpft fünfzehn Sekunden lang für ihn. */
export function mirrorAlly(player) {
  if (!ready(player, "mirror") || !roll(player, WORN.MIRROR_RING_CHANCE)) return undefined;
  rest(player, "mirror", WORN.MIRROR_RING_PAUSE);
  const { dimension, location: at } = player, side = facing(player.getRotation().y + 90), held = player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
  const spot = [1.3, -1.3].map(d => ({ x: at.x + side.x * d, y: at.y, z: at.z + side.z * d })).find(p => dimension.getBlock(p)?.isAir && dimension.getBlock({ ...p, y: p.y + 1 })?.isAir) ?? at;
  const kind = weaponOf(held), image = dimension.spawnEntity("kingdomsatwar:mirror_image", spot, { spawnEvent: EVENTS[kind] ?? "kaw:ally" });
  image.setDynamicProperty("kaw:owner", player.id);
  image.nameTag = mirrorWriting(player.name);
  dress(image, player, held);
  images.set(image.id, { image, player, damage: Math.max(weaponDamage(held), kind === WEAPON.MELEE ? 1 : SHOT), until: now() + WORN.MIRROR_ALLY_TICKS });
  cloud(dimension, "block", body(image, 0.5), 24, { x: 0.3, y: 0.6, z: 0.3 }, 0.05, { block: "minecraft:glass" });
  cloud(dimension, "end_rod", body(image, 0.5), 10, { x: 0.3, y: 0.6, z: 0.3 }, 0.03);
  sound(dimension, "block.amethyst_block.resonate", spot, { volume: 1.2, pitch: 1.2 });
  actionbar(player, "§d", t("message.kingdomsatwar.mirror_ring.ally"));
  return image;
}
onDamage("Spiegelbilder", 60, hit => {
  if (!images.size) return;
  const own = hit.attacker && images.get(hit.attacker.id);
  if (own) hit.amount = own.damage;
  if (images.has(hit.target.id) && isPlayer(hit.attacker)) hit.cancel = true;              // Spieler gehen ihm nichts an
});
function fade({ image }) {
  images.delete(image.id);
  if (!image.isValid) return;
  cloud(image.dimension, "block", body(image, 0.5), 30, { x: 0.3, y: 0.7, z: 0.3 }, 0.08, { block: "minecraft:glass" });
  sound(image.dimension, "entity.mirror_image.death", image.location, { volume: 0.7, pitch: 1.4 });
  image.remove();
}
every(10, () => {
  for (const own of images.values()) if (!own.image.isValid || !own.player.isValid || now() > own.until) fade(own);
}, "Spiegelbilder");
// Nach dem Neuladen kennt ein Spiegelbild niemand mehr
world.afterEvents.entityLoad.subscribe(({ entity }) => {
  if (entity.isValid && entity.typeId === "kingdomsatwar:mirror_image" && entity.getDynamicProperty("kaw:owner") && !images.has(entity.id)) entity.remove();
});

// ------------------------------------------------------------------------------------------------ Was nicht wirkt
/** Skarabäus: keine Blindheit;  Weberin: kein Gift;  Myzel: keine Übelkeit. (Was ein Boss wirkt, wirkt in Java trotzdem – das meldet Bedrock nicht.) */
const PROOF = { blindness: "scarab_amulet", poison: "weaver_ring", fatal_poison: "weaver_ring", nausea: "mycel_amulet" };
world.beforeEvents.effectAdd.subscribe(event => {
  const piece = PROOF[event.effectType.replace("minecraft:", "").toLowerCase()];
  if (piece && isPlayer(event.entity) && wears(event.entity, piece)) event.cancel = true;
});

// ------------------------------------------------------------------------------------------------ Zeit
/** Spieler -> höchster Punkt, seit er den Boden verließ (nur mit dem Meteorring) */
const heights = new Map();
/** Wessen Schmuck gerade schweigt */
const muted = new Set();
/** Meteorring: Wer aus vier Blöcken oder höher landet, schlägt ein wie ein Meteorit. Gibt zurück, wie viele getroffen wurden. */
export function impact(player) {
  const { dimension, location: at } = player;
  let n = 0;
  for (const foe of foes(player, at, WORN.RING_RADIUS + 0.3, now())) {
    if (!hurt(foe, WORN.RING_DAMAGE, player, undefined, { quiet: true })) continue;
    const away = norm({ ...sub(foe.location, at), y: 0 });
    later(1, () => fling(foe, away, 0.7, 0.35), "Meteorring");
    n++;
  }
  ripple(dimension, at, WORN.STAR_GOLD, WORN.RING_RADIUS + 0.5, 0.5);
  burst(dimension, { ...at, y: at.y + 0.3 }, 0xFF9A3C, 16, 1);
  cloud(dimension, "flame", { ...at, y: at.y + 0.2 }, 16, { x: 1, y: 0.1, z: 1 }, 0.04);
  cloud(dimension, "large_smoke", { ...at, y: at.y + 0.2 }, 6, { x: 0.8, y: 0.1, z: 0.8 }, 0.01);
  sound(dimension, "entity.generic.explode", at, { volume: 0.6, pitch: 1.4 });
  return n;
}
function falling(player) {
  if (!wears(player, "meteor_ring")) return void heights.delete(player.id);
  const { y } = player.location;
  if (!player.isOnGround && !player.isInWater && !player.isFlying && !player.isGliding) return void heights.set(player.id, Math.max(heights.get(player.id) ?? y, y));
  const top = heights.get(player.id);
  heights.delete(player.id);
  if (player.isOnGround && top !== undefined && top - y >= WORN.RING_HEIGHT) impact(player);
}
/** Ring der Weberin: Spinnennetze halten ihn nicht auf – er gleitet hindurch. */
function web(player) {
  if (!wears(player, "weaver_ring") || player.dimension.getBlock(player.location)?.typeId !== "minecraft:web" && player.dimension.getBlock(player.getHeadLocation())?.typeId !== "minecraft:web") return;
  const move = player.inputInfo.getMovementVector(), ahead = facing(player.getRotation().y), side = facing(player.getRotation().y - 90);
  if (Math.hypot(move.x, move.y) < 0.2) return;
  player.applyImpulse({ x: (ahead.x * move.y + side.x * move.x) * 0.35, y: player.isJumping ? 0.25 : 0, z: (ahead.z * move.y + side.z * move.x) * 0.35 });
}
const land = guard("Meteorring", falling), slip = guard("Ring der Weberin", web);
/** Was zu jeder Zeit wirkt; alle anderen Teile kosten hier nichts. */
const TICKING = ["meteor_ring", "weaver_ring", "abyss_pearl", "mycel_amulet"];
let turn = 0;
every(2, () => {
  turn++;
  for (const player of everyone()) {
    const mine = pieces(player);
    if (!mine.length) continue;
    if (turn % 20 === 0) {
      // ein Fluch kann allen Schmuck verstummen lassen und ihn wieder sprechen lassen
      const quiet = !!silent(player);
      if (quiet !== muted.has(player.id)) {
        if (quiet) muted.add(player.id);
        else muted.delete(player.id);
        refreshWorn(player);
      }
    }
    if (!TICKING.some(name => mine.includes(name)) && !stat(player, "revive") || !alive(player)) continue;
    if (mine.includes("meteor_ring")) land(player);
    if (mine.includes("weaver_ring")) slip(player);
    if (turn % 5) continue;
    if (mine.includes("abyss_pearl") && player.isInWater && !silent(player)) player.addEffect("conduit_power", 60, { showParticles: false });
    const hurtNow = turn % 20 === 0 && health(player).currentValue < health(player).effectiveMax - 0.01;
    // Myzelamulett: auf Erde, Moos, Myzel oder Gras alle zwei Sekunden ein halbes Herz;  Herzamulett: alle acht ein ganzes
    if (hurtNow && player.isOnGround && wears(player, "mycel_amulet") && natural(player.getBlockStandingOn())) heal(player, WORN.MYCEL_HEAL);
    if (hurtNow && turn % (WORN.REGENERATION_TICKS / 2) === 0 && stat(player, "revive") > 0) heal(player, WORN.REGENERATION_AMOUNT, { plain: true });
  }
}, "Zubehör");
world.afterEvents.playerLeave.subscribe(event => [heights, muted].forEach(all => all.delete(event.playerId)));
