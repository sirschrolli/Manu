// Klingen, Äxte, Hämmer und Keulen, deren Künste im Hieb selbst liegen (nichts zum Antippen). Zahlen, Klänge und Teilchen wie in den
// Klassen der Java-Mod: Blades, Moonsilver, die Funde aus den Dungeons (dungeon/spoils), die Waffen der Bestien, die Waffenkammer.
import { system } from "@minecraft/server";
import { alive, heal } from "../core/combat.js";
import { stat } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { BREAKS } from "../data/magic.js";
import { isBane } from "../items/shots.js";
import { burstOf, flash, flatOf, ringOf } from "../magic/fx.js";
import { attackOf, body, burn, burning, away, ahead, fireproof, firm, foe, fx, hostile, inHand, inflict, isPlayer, near, night, note, place, ready, roll, short, shove, snd, strike, undead, under, wet } from "./lib.js";
import { whileWorn } from "./armor.js";
import { gearItem } from "./use.js";

const dust = (dimension, at, color, size, count, spread, speed = 0.02) => fx(dimension, "dust", at, count, spread, speed, { color, size });

/** Steht der Angreifer hinter dem Ziel? `cos`: ab welchem Winkel zur Blickrichtung des Ziels (−0,5: mehr als 120 Grad). */
export function behind(player, target, cos) {
  const x = player.location.x - target.location.x, z = player.location.z - target.location.z, long = Math.hypot(x, z);
  if (long < 1e-2) return false;
  const yaw = target.getRotation().y * Math.PI / 180;
  return (-Math.sin(yaw) * x + Math.cos(yaw) * z) / long <= cos;
}

/** Druckwelle um einen Einschlag: Schaden, Stoß nach außen. Gibt zurück, wie viele es traf. */
export function blast(player, center, { damage, radius, push, spare, burnSeconds = 0 }) {
  const { dimension } = player;
  let hit = 0;
  for (const other of near(dimension, center, radius, 1.8, e => e.id !== spare?.id && foe(player, e))) {
    if (!strike(other, damage, player)) continue;
    away(other, center, push, push * 0.5);
    if (burnSeconds) burn(other, burnSeconds);
    hit++;
  }
  return hit;
}

// ------------------------------------------------------------------------------------------- Draconium, Mondsilber
for (const [name, seconds] of [["draconium_sword", 4], ["draconium_axe", 5]]) gearItem(name, {
  hit({ target, dimension }) {
    burn(target, seconds);
    fx(dimension, "FLAME", body(target, 0.6), 8, { x: 0.25, y: 0.35, z: 0.25 }, 0.02);
  },
});

gearItem("moonsilver_blade", {
  bonus: (hit, { target, extra }) => isBane(target) && extra(6),
  hit({ target, dimension }) {
    if (!isBane(target)) return;
    inflict(target, "glowing", 80);
    fx(dimension, "END_ROD", body(target, 0.6), 10, { x: 0.3, y: 0.4, z: 0.3 }, 0.03);
  },
});

// ------------------------------------------------------------------------------------------- Aus den Dungeons
gearItem("crypt_blade", {
  bonus: (hit, { target }) => undead(target) && (hit.amount *= 1.5),
  hit({ player, target, dimension }) {
    if (!ready(player, "crypt_blade", 10)) return;
    heal(player, 1);
    fx(dimension, "SOUL", body(target, 0.6), 3, { x: 0.2, y: 0.3, z: 0.2 }, 0.02);
  },
});

gearItem("tide_dagger", {
  bonus(hit, { player, target, extra }) {
    if (behind(player, target, -0.35)) hit.amount *= 1.75;
    if (wet(player)) extra(3);
  },
  hit({ player, target, dimension }) {
    const at = body(target, 0.6);
    if (wet(player)) {
      fx(dimension, "BUBBLE_POP", at, 8, 0.27, 0.05);
      fx(dimension, "SPLASH", at, 10, 0.3, 0.1);
    }
    if (behind(player, target, -0.35)) {
      fx(dimension, "CRIT", at, 10, 0.27, 0.2);
      snd(dimension, "TRIDENT_HIT", at, 0.8, 1.5);
    }
  },
});

gearItem("venom_fang", {
  bonus: (hit, { target, extra }) => target.getEffect("poison") && extra(2),
  hit({ target, dimension }) {
    inflict(target, "poison", 80);
    dust(dimension, body(target, 0.6), 0x7ac943, 1, 8, 0.27);
    snd(dimension, "SLIME_SQUISH_SMALL", target.location, 0.6, 1.4);
  },
});

gearItem("spore_club", {
  hit({ target, dimension }) {
    if (!alive(target)) return;
    inflict(target, "weakness", 80);
    dust(dimension, body(target, 0.6), 0x9a7a4a, 1.4, 12, 0.3);
    snd(dimension, "MUD_HIT", target.location, 0.7, 0.8);
  },
  // fällt einer, heilen seine Sporen den Träger und alle Spieler um ihn
  kill({ player, target, dimension }) {
    const at = body(target, 0.5);
    dust(dimension, at, 0x8ae07a, 1.6, 30, 0.6, 0.03);
    fx(dimension, "SPORE_BLOSSOM_AIR", at, 20, 0.75, 0.02);
    snd(dimension, "PUFFER_FISH_BLOW_OUT", at, 0.9, 1.3);
    heal(player, 3);
    for (const other of dimension.getPlayers({ location: player.location, maxDistance: 6 })) {
      if (other.id === player.id || !alive(other)) continue;
      heal(other, 2);
      dust(dimension, body(other, 0.6), 0x8ae07a, 1, 8, 0.33);
    }
  },
});

// Der Aufziehschlüssel: drei Treffer spannen die Feder (am Gegenstand gemerkt), der vierte lässt sie los
const WOUND = "kaw:wound";
gearItem("wind_key", {
  bonus: (hit, { stack, extra }) => (stack.getDynamicProperty(WOUND) ?? 0) >= 3 && extra(6),
  hit({ player, target, stack, dimension }) {
    const wound = stack.getDynamicProperty(WOUND) ?? 0;
    if (wound < 3) {
      note(player, WOUND, wound + 1);
      snd(dimension, "CROSSBOW_LOADING_MIDDLE", player.location, 0.6, 1 + wound * 0.25);
      return;
    }
    note(player, WOUND, undefined);
    away(target, player.location, 1.1, 0.35);
    inflict(target, "slowness", 40, 2);
    const at = body(target, 0.6);
    fx(dimension, "CRIT", at, 20, 0.4, 0.3);
    fx(dimension, "ELECTRIC_SPARK", at, 10, 0.3, 0.1);
    snd(dimension, "PISTON_EXTEND", at, 1, 0.8);
    snd(dimension, "CROSSBOW_SHOOT", at, 1, 0.6);
  },
});

// Die Grabsichel fängt Seelen (bis zu fünf, am Gegenstand gemerkt) und lässt sie in alle Feinde ringsum fahren
const SOULS = "kaw:souls", MOST_SOULS = 5;
export const souls = stack => stack?.getDynamicProperty(SOULS) ?? 0;
gearItem("grave_sickle", {
  kill({ player, target, dimension }) {
    const now = souls(inHand(player));
    if (now >= MOST_SOULS || !(hostile(target) || isPlayer(target))) return;
    note(player, SOULS, now + 1);
    const from = body(target, 0.6), to = body(player, 0.6);
    fx(dimension, "SOUL", from, 3, 0.05, 0, { to, ticks: 12 });
    fx(dimension, "SOUL", from, 4, 0.2, 0.01);
    snd(dimension, "SOUL_ESCAPE", player.location, 1.6, 0.8 + 0.1 * now);
    actionbar(player, "§b", t("item.kingdomsatwar.grave_sickle.souls", now + 1, MOST_SOULS));
  },
  use({ player, stack, dimension }) {
    const n = souls(stack);
    if (!n) {
      actionbar(player, "§8", t("item.kingdomsatwar.grave_sickle.souls", 0, MOST_SOULS));
      return undefined;
    }
    note(player, SOULS, undefined);
    for (const other of near(dimension, player.location, 6, 4, e => hostile(e) && foe(player, e))) {
      strike(other, 3 * n, player, "magic");
      fx(dimension, "SOUL_FIRE_FLAME", body(other, 0.5), 8 + 2 * n, { x: 0.3, y: 0.5, z: 0.3 }, 0.02);
    }
    heal(player, n);
    ringOf(dimension, "shadow", { ...player.location, y: player.location.y + 0.4 }, 1.4, { n: 10 * n, grow: 9, up: 2, ticks: 14, color: 0x9ff4ff });
    fx(dimension, "SOUL", body(player, 0.3), 6 + 4 * n, { x: 0.9, y: 0.2, z: 0.9 }, 0.06);
    snd(dimension, "WARDEN_SONIC_BOOM", player.location, 0.5, 1.7);
    snd(dimension, "SOUL_ESCAPE", player.location, 2, 0.6);
    return 40;
  },
});

gearItem("ember_hammer", {
  hit({ player, target, dimension, falling }) {
    burn(target, 4);
    fx(dimension, "FLAME", body(target, 0.5), 6, 0.28, 0.02);
    if (!falling) return;
    // der Sprungschlag schickt eine Glutwelle über den Boden
    const at = { ...target.location };
    for (const other of near(dimension, at, 3.5, 1.5, e => e.id !== target.id && hostile(e) && foe(player, e))) {
      strike(other, 5, player);
      burn(other, 3);
      away(other, at, 0.8, 0.35);
    }
    for (const r of [1.2, 2.3, 3.5]) ringOf(dimension, "flame", { ...at, y: at.y + 0.1 }, r, { n: 9 * r, up: 0.6, ticks: 14, size: 0.26 });
    flatOf(dimension, "wave", at, 0.4, 3.7, 12, { color: 0xff7a2a });
    fx(dimension, "LAVA", { ...at, y: at.y + 0.1 }, 10, { x: 1.8, y: 0, z: 1.8 });
    fx(dimension, "BLOCK", { ...at, y: at.y + 0.1 }, 30, { x: 1.2, y: 0.1, z: 1.2 }, 0.15, { block: "minecraft:magma" });
    snd(dimension, "MACE_SMASH_GROUND_HEAVY", at, 1, 0.8);
    snd(dimension, "FIRECHARGE_USE", at, 0.8, 0.7);
  },
});

// Das Sichelschwert: Sein Bogen trifft auch, wer neben dem Ziel steht – mit halber Kraft
gearItem("khopesh", {
  hit({ player, target, stack, dimension, full, power }) {
    if (!full) return;
    const ids = near(dimension, target.location, 1.4, 1, e => e.id !== target.id && foe(player, e));
    for (const other of ids) {
      if (Math.hypot(other.location.x - player.location.x, other.location.z - player.location.z) > 3.5) continue;
      strike(other, power(other, 1 + attackOf(player, stack) * (0.5 + stat(player, "sweep"))), player);
      const dir = ahead(player), loose = 1 - firm(other);
      shove(other, dir.x * 0.4 * loose, 0.1 * loose, dir.z * 0.4 * loose);
    }
    const dir = ahead(player);
    fx(dimension, "SWEEP_ATTACK", { x: player.location.x + dir.x, y: player.location.y + 0.9, z: player.location.z + dir.z });
    snd(dimension, "PLAYER_ATTACK_SWEEP", player.location, 0.8, 1.1);
  },
});

// ------------------------------------------------------------------------------------------- Aus den Klauen der Bestien
gearItem("claw_blade", {
  bonus: (hit, { player, extra }) => night(player.dimension) && extra(2),
  hit: ({ target, dimension }) => fx(dimension, "CRIT", body(target, 0.6), 6, 0.27, 0.15),
  kill({ player, dimension }) {
    inflict(player, "speed", 160);
    inflict(player, "strength", 160);
    fx(dimension, "ANGRY_VILLAGER", { ...player.location, y: player.location.y + 1.95 });
  },
});

gearItem("ember_fang_blade", {
  bonus: (hit, { target, extra }) => burning(target) && !fireproof(target) && extra(4),
  hit({ target, dimension }) {
    burn(target, 5);
    fx(dimension, "FLAME", body(target, 0.6), 10, 0.28, 0.03);
    fx(dimension, "LAVA", body(target, 0.6), 2, 0.2);
  },
});

gearItem("bog_club", {
  hit({ target, dimension }) {
    if (Math.random() >= 0.35 || !alive(target)) return;
    inflict(target, "slowness", 30, 4);
    fx(dimension, "BLOCK", body(target, 0.2), 16, { x: 0.35, y: 0.2, z: 0.35 }, 0.05, { block: "minecraft:mangrove_roots" });
    fx(dimension, "BLOCK", body(target, 0.1), 10, { x: 0.3, y: 0.1, z: 0.3 }, 0.05, { block: "minecraft:mud" });
    snd(dimension, "kingdomsatwar:entity.mire_shambler.grasp", target.location, 0.8, roll(1.1, 0.2));
  },
  // im Regen und im Wasser wächst das Holz nach
  held(player, stack, slot) {
    if (system.currentTick % 100 >= 10 || !wet(player)) return;
    const life = stack.getComponent("minecraft:durability");
    if (!life?.damage) return;
    life.damage -= 1;
    player.getComponent("minecraft:equippable").setEquipment(slot, stack);
  },
});

// ------------------------------------------------------------------------------------------- Waffenkammer
gearItem("nightsteel_dagger", {
  bonus: (hit, { player, target }) => behind(player, target, -0.5) && (hit.amount *= 2),
  hit({ player, target, dimension }) {
    if (!behind(player, target, -0.5)) return;
    const at = body(target);
    fx(dimension, "ENCHANTED_HIT", at, 14, 0.27, 0.25);
    fx(dimension, "WITCH", { ...at, y: at.y + 0.2 }, 6, 0.2, 0.02);
    snd(dimension, "PLAYER_ATTACK_CRIT", at, 1, 1.6);
  },
});

// Durchbohrt: bis zu zwei Gegner hinter dem Ziel, im schmalen Kegel, mit 60 Prozent
gearItem("steel_halberd", {
  hit({ player, target, stack, dimension, full }) {
    if (!full) return;
    const from = player.getHeadLocation(), look = player.getViewDirection();
    const others = near(dimension, from, 5.5, 4, e => e.id !== target.id && foe(player, e)).map(other => {
      const c = body(other), to = { x: c.x - from.x, y: c.y - from.y, z: c.z - from.z }, d = Math.hypot(to.x, to.y, to.z);
      return { other, c, d, cos: (to.x * look.x + to.y * look.y + to.z * look.z) / (d || 1) };
    }).filter(({ d, cos }) => d >= 0.5 && d <= 5.5 && cos >= Math.cos(22 * Math.PI / 180)).sort((a, b) => a.d - b.d).slice(0, 2);
    let last = body(target);
    for (const { other, c } of others) {
      strike(other, attackOf(player, stack) * 0.6, player);
      const loose = 1 - firm(other);
      shove(other, look.x * 0.35 * loose, 0.1 * loose, look.z * 0.35 * loose);
      fx(dimension, "CRIT", { x: (last.x + c.x) / 2, y: (last.y + c.y) / 2, z: (last.z + c.z) / 2 }, 12, { x: 0.35, y: 0.1, z: 0.35 }, 0.05);
      last = c;
    }
    if (others.length) snd(dimension, "TRIDENT_HIT", player.location, 0.8, 1.3);
  },
});

// Spaltet alles im Halbkreis vor dem Träger
gearItem("abyssite_greatsword", {
  hit({ player, target, stack, dimension, full }) {
    if (!full) return;
    const dir = ahead(player), from = player.location;
    let hit = 0;
    for (const other of near(dimension, from, 3.5, 2, e => e.id !== target.id && foe(player, e))) {
      const x = other.location.x - from.x, z = other.location.z - from.z, long = Math.hypot(x, z);
      if (long > 0.2 && (x * dir.x + z * dir.z) / long < Math.cos(70 * Math.PI / 180)) continue;
      if (!strike(other, attackOf(player, stack) * 0.75, player)) continue;
      const loose = 1 - firm(other);
      away(other, from, 0.5 * loose, 0.2 * loose, dir);
      hit++;
    }
    const yaw = Math.atan2(dir.z, dir.x) * 180 / Math.PI, at = { x: from.x, y: from.y + 1, z: from.z };
    ringOf(dimension, "glow", at, 2.6, { n: 30, a0: yaw - 70, span: 140, color: 0xb060ff, ticks: 8, size: 0.3, height: 0.25 });
    for (const a of [-50, 0, 50]) {
      const angle = (yaw + a) * Math.PI / 180;
      fx(dimension, "SWEEP_ATTACK", { x: from.x + Math.cos(angle) * 2.4, y: from.y + 1, z: from.z + Math.sin(angle) * 2.4 });
    }
    snd(dimension, "PLAYER_ATTACK_SWEEP", from, 1, 0.6);
    if (hit) snd(dimension, "AMETHYST_BLOCK_RESONATE", from, 0.8, 0.5);
  },
});

// ------------------------------------------------------------------------------------------- Meteoreisen
gearItem("meteor_blade", {
  hit({ player, target, dimension, falling }) {
    if (!falling) return;
    const at = { ...target.location };
    blast(player, at, { damage: 4, radius: 2.5, push: 0.7, spare: target });
    meteorMark(dimension, at, false);
  },
});
/** Was man von einem Einschlag sieht und hört: groß bei der Klinge, klein bei den Bolzen. */
export function meteorMark(dimension, at, small) {
  const radius = small ? 2 : 2.5, floor = { ...at, y: at.y + 0.15 };
  fx(dimension, small ? "SMALL_FLAME" : "EXPLOSION", { ...at, y: at.y + 0.3 }, small ? 12 : 1, small ? 0.22 : 0, small ? 0.04 : 0);
  ringOf(dimension, "flame", floor, radius, { n: small ? 16 : 40, up: 0.4, ticks: 12, size: 0.24 });
  ringOf(dimension, "smoke", floor, radius, { n: small ? 10 : 22, up: 0.8, ticks: 20, size: 0.4 });
  const block = under(dimension, at);
  if (block && !block.isAir) fx(dimension, "BLOCK", floor, small ? 14 : 40, { x: radius * 0.45, y: 0.05, z: radius * 0.45 }, 0.2, { block });
  fx(dimension, "LAVA", { ...at, y: at.y + 0.3 }, small ? 2 : 6, { x: 0.4, y: 0.1, z: 0.4 });
  snd(dimension, "GENERIC_EXPLODE", at, small ? 0.35 : 0.6, small ? 1.7 : 1.4);
}

// ------------------------------------------------------------------------------------------- Bannhammer
/** Wo ein Wesen in der letzten Sekunde stand (alle fünf Ticks, vier Orte) – nur solange jemand den Bannhammer hält. */
const trails = new Map();
whileWorn("Bannhammer", 5, own => own.main === "bannhammer", player => {
  if (trails.size > 512) trails.clear();
  const round = { location: player.location, maxDistance: 12 }, { dimension } = player;
  for (const entity of [...dimension.getEntities({ ...round, families: ["mob"] }), ...dimension.getPlayers(round)]) {
    if (entity.id === player.id) continue;
    const trail = trails.get(entity.id) ?? [];
    trail.push({ ...entity.location });
    if (trail.length > 4) trail.shift();
    trails.set(entity.id, trail);
  }
}, () => trails.clear());

const HITS = "kaw:n_bannhammer";
gearItem("bannhammer", {
  hit({ player, target, dimension, power }) {
    const hits = ((player.getDynamicProperty(HITS) ?? 0) + 1) % 15;
    player.setDynamicProperty(HITS, hits);
    fx(dimension, "kingdomsatwar:glitch_pixel", body(target, 0.6), 10, 0.33, 0.08);
    const n = hits || 15;
    if (n % 5 === 0) ban(player, target, power);
    else if (n % 3 === 0) jolt(target, dimension);
  },
});
/** Ruckler: Das Ziel hängt fest und springt dorthin zurück, wo es vor einer Sekunde stand – auch ein Boss und ein anderer Spieler, wenn dort Platz ist. */
function jolt(target, dimension) {
  inflict(target, "slowness", 20, 4);
  const back = trails.get(target.id)?.[0];
  if (back && Math.hypot(back.x - target.location.x, back.y - target.location.y, back.z - target.location.z) < 8) {
    fx(dimension, "kingdomsatwar:glitch_pixel", body(target), 16, { x: 0.3, y: 0.5, z: 0.3 }, 0.05);
    place(target, back);
    target.clearVelocity();
  }
  fx(dimension, "kingdomsatwar:glitch_pixel", body(target), 16, { x: 0.3, y: 0.5, z: 0.3 }, 0.05);
  snd(dimension, "kingdomsatwar:item.bannhammer.jolt", target.location);
}
/** Bann: ein Knall aus Pixeln, der alles ringsum in die Luft wirft. */
function ban(player, target, power) {
  const { dimension } = player, at = { ...target.location };
  fx(dimension, "kingdomsatwar:glitch_pixel", { ...at, y: at.y + 0.6 }, 60, { x: 1.4, y: 0.4, z: 1.4 }, 0.2);
  flatOf(dimension, "wave", at, 0.4, 3.7, 9, { color: 0xf800f8 });
  flash(dimension, { ...at, y: at.y + 0.8 }, 0xf800f8);
  burstOf(dimension, "pixel", { ...at, y: at.y + 0.8 }, { n: 24, radius: 0.6, speed: 6, size: 0.22, ticks: 14, color: 0xf800f8, glow: true });
  snd(dimension, "kingdomsatwar:item.bannhammer.ban", at, 1.6, 1);
  actionbar(player, "§d", t("item.kingdomsatwar.bannhammer.ban"));
  for (const other of near(dimension, at, 3.5, 2, e => foe(player, e))) {
    strike(other, power(other, 10), player, "magic");
    shove(other, 0, 0.7, 0);
  }
}

// ------------------------------------------------------------------------------------------- Schilde zerschlagen
/** Labrys, Doppelaxt, Trollkeule, Morgenstern, Bannhammer, Sichelschwert: Ein geblockter Hieb legt den Schild lahm. */
export function breakShield(target, stack) {
  const ticks = BREAKS[short(stack?.typeId)];
  if (!ticks || !isPlayer(target)) return;
  target.startItemCooldown("shield", ticks);
  snd(target.dimension, "SHIELD_BREAK", target.location, 0.8, roll(0.8, 0.4));
}
