// Kleine Dinge mit großer Wirkung: Seelenklang, Manuels Würfel, Gezeitenhorn, Vermessungsstab und die Schlüssel zu anderen Welten (Feenstaub,
// Herz der Schatten, Rissschlüssel). Was andere Themen dazu wissen – wo das Atoll liegt, wie ein Tor aufgeht –, fragen wir über core/bus.js.
import { ask, emit } from "../core/bus.js";
import { apply } from "../core/effects.js";
import { keepLore, loreLines, reloreAt } from "../core/lore.js";
import { stillHeld } from "../core/press.js";
import { actionbar, join, t } from "../core/text.js";
import { flatOf, ringOf } from "../magic/fx.js";
import { consume, creative, foe, fx, gear, hostile, inHand, near, snd } from "./lib.js";
import { markEntity } from "./reveal.js";
import { gearItem } from "./use.js";

const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });

// ------------------------------------------------------------------------------------------- Seelenklang
gearItem("soul_chime", {
  use({ player, dimension }) {
    const at = { ...player.location };
    snd(dimension, "BELL_BLOCK", at, 1.2, 0.75);
    snd(dimension, "BELL_RESONATE", at, 0.8, 0.9);
    for (const other of near(dimension, at, 16, 16, e => hostile(e) && foe(player, e))) {
      apply(other, "glowing", 200, 0);
      markEntity(player, other, 200, { color: 0x6fe8ff });
    }
    ringOf(dimension, "flame", up(at, 0.2), 1.2, { n: 40, grow: 8, ticks: 26, size: 0.26, color: 0x6fe8ff });
    flatOf(dimension, "wave", at, 1, 16, 30, { color: 0x3fc8e0, alpha: 0.5 });
    // im Dungeon leuchten auch die Fallen auf
    emit("reveal_traps", { player, ticks: 200, radius: 16 });
    return 600;
  },
});

// ------------------------------------------------------------------------------------------- Manuels Würfel
/** So heißen die Zustände in den Texten des Spiels. */
const NAMES = { strength: "damageBoost", resistance: "resistance", regeneration: "regeneration", speed: "moveSpeed", absorption: "absorption", haste: "digSpeed", jump_boost: "jump", night_vision: "nightVision" };
const GOOD = [["strength", 900, 0], ["resistance", 900, 0], ["regeneration", 300, 0], ["speed", 900, 1], ["absorption", 900, 0]];
const FAIR = [["speed", 1200, 0], ["haste", 1200, 0], ["jump_boost", 1200, 0], ["night_vision", 2400, 0]];
const any = list => list[Math.floor(Math.random() * list.length)];
export function throwDie(player, n = 1 + Math.floor(Math.random() * 20)) {
  const { dimension } = player, at = { ...player.location }, chest = up(at, 1.4);
  for (let k = 0; k < 3; k++) snd(dimension, "BONE_BLOCK_HIT", at, 0.8, 1.4 + k * 0.15);
  snd(dimension, "NOTE_BLOCK_BELL", at, 1, 0.5 + n * 0.05);
  let outcome, color = "§f";
  if (n <= 1) {
    apply(player, "slowness", 200, 0);
    apply(player, "weakness", 200, 0);
    snd(dimension, "VILLAGER_NO", at, 1, 0.8);
    fx(dimension, "SMOKE", chest, 20, { x: 0.3, y: 0.5, z: 0.3 }, 0.02);
    [outcome, color] = [t("message.kingdomsatwar.master_die.fumble"), "§7"];
  } else if (n >= 20) {
    apply(player, "strength", 600, 1);
    apply(player, "resistance", 600, 0);
    apply(player, "regeneration", 200, 1);
    snd(dimension, "PLAYER_LEVELUP", at, 1, 0.8);
    fx(dimension, "dust", chest, 50, { x: 0.5, y: 0.8, z: 0.5 }, 0.05, { color: 0xffd35a, size: 1.2 });
    fx(dimension, "TOTEM_OF_UNDYING", chest, 30, { x: 0.4, y: 0.6, z: 0.4 }, 0.3);
    [outcome, color] = [t("message.kingdomsatwar.master_die.crit"), "§6"];
  } else {
    const good = n >= 10, [effect, ticks, amplifier] = any(good ? GOOD : FAIR);
    apply(player, effect, ticks, amplifier);
    fx(dimension, "dust", chest, good ? 30 : 16, { x: 0.4, y: 0.6, z: 0.4 }, 0.03, { color: 0xb07cff, size: 1.2 });
    [outcome, color] = [t(`potion.${NAMES[effect]}`), good ? "§d" : "§b"];
  }
  actionbar(player, t("message.kingdomsatwar.master_die.roll", `${color}§l${n}§r`, outcome));
  return n;
}
gearItem("master_die", {
  use({ player }) {
    throwDie(player);
    return 6000;
  },
});

// ------------------------------------------------------------------------------------------- Gezeitenhorn
const WINDS = ["south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"];
const HEART = "minecraft:heart_of_the_sea";
/** Sein Herz des Meeres. In Java liegt es in der anderen Hand; Bedrock lässt es dort nicht hinein, darum zählt das ganze Gepäck. */
function heartOf(player) {
  const bag = player.getComponent("minecraft:inventory").container;
  for (let i = 0; i < bag.size; i++) if (bag.getItem(i)?.typeId === HEART) return bag.getSlot(i);
  return undefined;
}
gearItem("tide_horn", {
  use({ player, dimension }) {
    snd(dimension, "minecraft:item.goat_horn.sound.3", player.location, 3, 0.55);
    snd(dimension, "CONDUIT_AMBIENT_SHORT", player.location, 1.5, 0.6);
    fx(dimension, "NAUTILUS", up(player.location, 1.5), 20, 0.8, 0.3);
    const from = player.location, find = id => ask("locate", { id, from, dimension: dimension.id });
    const maw = find("kraken_maw"), goal = maw ?? find("sunken_atoll"), boss = maw ? "kraken" : "reef_colossus";
    if (!goal) return void actionbar(player, t("item.kingdomsatwar.tide_horn.none")) ?? 60;
    const dx = goal.x + 0.5 - from.x, dz = goal.z + 0.5 - from.z, far = Math.hypot(dx, dz);
    // Am Ort selbst ruft es den Besiegten zurück – für ein Herz des Meeres
    if (far < (maw ? 40 : 20) && ask("defeated_here", { id: boss, at: goal, dimension }, false)) {
      const heart = heartOf(player);
      if (!heart) actionbar(player, t("item.kingdomsatwar.tide_horn.offering"));
      else if (ask("recall_boss", { player, id: boss, at: goal, dimension }, false)) {
        if (!creative(player)) heart.amount > 1 ? (heart.amount -= 1) : heart.setItem(undefined);
        actionbar(player, "§b", t(`item.kingdomsatwar.tide_horn.${maw ? "kraken_recalled" : "recalled"}`));
      }
      return 60;
    }
    const wind = WINDS[((Math.round((Math.atan2(-dx, dz) * 180 / Math.PI) / 45) % 8) + 8) % 8];
    actionbar(player, "§b", t("item.kingdomsatwar.tide_horn.direction", t(`direction.kingdomsatwar.${wind}`), Math.round(far)));
    return 60;
  },
});

// ------------------------------------------------------------------------------------------- Schlüssel zu anderen Welten
/** Gegenstand -> Pause danach, wird er verbraucht, was er sagt, wenn dort nichts aufgeht. Das Tor selbst öffnet die Welt (`use_gate`). */
const KEYS = { fae_dust: { spent: true, none: "item.kingdomsatwar.fae_dust.no_frame" }, shadow_heart: { rest: 100 }, rift_key: { rest: 120 } };
for (const [name, { spent, none, rest }] of Object.entries(KEYS)) {
  gearItem(name, {
    on({ player }, { block, face }) {
      if (!ask("use_gate", { player, key: name, block, face }, false)) {
        if (none && /moonstone/.test(block.typeId)) actionbar(player, t(none));
        return undefined;
      }
      if (spent && inHand(player)?.typeId === `kingdomsatwar:${name}`) consume(player);          // (hält er inzwischen etwas anderes, bleibt es ihm)
      return rest;
    },
  });
}

// ------------------------------------------------------------------------------------------- Vermessungsstab
const FIRST = "kaw:first", SECOND = "kaw:second", WIDE = 320, HIGH = 128, FAR = 96;
const say = (player, color, key, ...args) => actionbar(player, color, t(`message.kingdomsatwar.architect.${key}`, ...args));
/** Eine gemerkte Ecke: { dimension, x, y, z } */
const corner = (stack, key) => {
  const text = stack.getDynamicProperty(key);
  if (!text) return undefined;
  const [dimension, x, y, z] = text.split("|");
  return { dimension, x: Number(x), y: Number(y), z: Number(z) };
};
/** In der Beschreibung steht wie in Java, was er schon vermessen hat. */
const ROD = "kingdomsatwar:surveyors_rod";
loreLines("Vermessungsstab", 20, stack => {
  const a = stack.typeId === ROD && corner(stack, FIRST), b = a && corner(stack, SECOND);
  return a ? [join("§6", b ? t("item.kingdomsatwar.surveyors_rod.area", ...["x", "y", "z"].map(k => Math.abs(a[k] - b[k]) + 1)) : t("item.kingdomsatwar.surveyors_rod.one"))] : [];
});
keepLore(ROD);
function note(player, key, at) {
  const slot = gear(player).getEquipmentSlot("Mainhand");
  slot.setDynamicProperty(key, at && `${at.dimension}|${at.x}|${at.y}|${at.z}`);
  reloreAt(slot);
}
function plan(player, stack) {
  const a = corner(stack, FIRST), b = corner(stack, SECOND), here = player.dimension.id, { location: at, dimension } = player;
  if (!a) return void say(player, "§7", "how");
  if (!b || a.dimension !== here || b.dimension !== here) {
    note(player, FIRST);
    note(player, SECOND);
    snd(dimension, "BOOK_PAGE_TURN", at, 0.6, 0.7);
    return void say(player, "§7", "cleared");
  }
  const min = { x: Math.min(a.x, b.x), y: Math.min(a.y, b.y), z: Math.min(a.z, b.z) }, max = { x: Math.max(a.x, b.x), y: Math.max(a.y, b.y), z: Math.max(a.z, b.z) };
  if (Math.hypot((min.x + max.x + 1) / 2 - at.x, (min.z + max.z + 1) / 2 - at.z) > FAR) return void say(player, "§c", "too_far");
  snd(dimension, "BOOK_PAGE_TURN", at, 0.8, 1);
  emit("survey", { player, dimension, min, max });          // der Baumeister der Siedlung zeichnet daraus den Plan
}
gearItem("surveyors_rod", {
  // (wer die Taste länger hält, löschte sonst mit dem zweiten Mal, was er eben gewählt hat, oder bestellte den Plan zweimal)
  use: ({ player, stack, sneaking }) => void (sneaking && !stillHeld(player) && plan(player, stack)),
  on({ player, stack, sneaking, dimension }, { block }) {
    if (sneaking) return void plan(player, stack);
    const at = { dimension: dimension.id, ...block.location }, a = corner(stack, FIRST), b = corner(stack, SECOND), { x, y, z } = block.location;
    if (!a || b || a.dimension !== at.dimension) {
      note(player, FIRST, at);
      note(player, SECOND);
      say(player, "§a", "first");
      snd(dimension, "UI_CARTOGRAPHY_TABLE_TAKE_RESULT", at, 0.6, 1.6);
    } else {
      const size = [Math.abs(a.x - x) + 1, Math.abs(a.y - y) + 1, Math.abs(a.z - z) + 1];
      if (Math.max(size[0], size[2]) > WIDE || size[1] > HIGH) {
        say(player, "§c", "too_large", WIDE, HIGH);
        snd(dimension, "VILLAGER_NO", at, 0.5, 1.4);
        return undefined;
      }
      note(player, SECOND, at);
      say(player, "§b", "second", ...size);
      snd(dimension, "UI_CARTOGRAPHY_TABLE_TAKE_RESULT", at, 0.6, 1.25);
    }
    fx(dimension, "WAX_ON", { x: x + 0.5, y: y + 1.05, z: z + 0.5 }, 8, { x: 0.4, y: 0.1, z: 0.4 }, 0.1);
    return undefined;
  },
});
