// Der Altar des Schöpfers: Ein Schöpferfunke gehört hinein, dann genügt eine Berührung. Der Altar erwacht, ein goldener Kreis glüht um ihn, und nach fünf
// Sekunden hebt eine Säule aus Licht alle darin (samt ihren Soldaten) in die Schöpfung. Unterliegen sie, ruht der Funke weiter im Altar; siegen sie,
// verglüht er. Wer später an den Altar tritt, folgt den anderen. (CreatorAltarBlockEntity)
import { EquipmentSlot, GameMode, ItemStack } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { hand } from "../../core/coins.js";
import { actionbar, t, tell } from "../../core/text.js";
import { every, report } from "../../core/time.js";
import { fightAt, fighter, fx, joinArena } from "../core/index.js";
import { flash } from "./common.js";
import { lair, noted, phaseOf, rouseLair, setPhase, spot } from "./lairs.js";
import { GOLD, HEX, HOLY, WHITE } from "./schrolli_licht.js";

const ID = "kingdomsatwar:schrolli", SPARK = "kingdomsatwar:creator_spark", CHARGE = 100, CALL = 16;
const say = (player, color, name) => actionbar(player, color, t(`block.kingdomsatwar.creator_altar.${name}`));
const sound = (core, name, volume, pitch) => fx.sound(core.dimension, `kingdomsatwar:block.creator_altar.${name}`, spot(core, [0, 1, 0]), volume, pitch);
const sparks = (core, n) => fx.burst(core.dimension, "star", spot(core, [0, 1.3, 0]), { n, radius: 0.5, speed: 4, lift: 1, color: HEX[GOLD], ticks: 22 });

/** Altäre, die gerade erwachen: Kennung -> { core, player, left } */
const waking = new Map();
every(2, () => {
  for (const [id, w] of waking) {
    const { core } = w, c = spot(core, [0, 1.3, 0]);
    if (!core.isValid) {
      waking.delete(id);
      continue;
    }
    w.left -= 2;
    fx.burst(core.dimension, "glow", c, { n: 6, radius: 4 + (CHARGE - w.left) * 0.06, speed: -7, drag: 0, size: 0.26, ticks: 14, color: HEX[WHITE] });
    if (w.left % 20 === 0) sound(core, "hum", 2, 0.8 + (CHARGE - w.left) / 200);
    if (w.left > 0) continue;
    waking.delete(id);
    flash(core.dimension, c, HEX[WHITE], 6);
    rouseLair(core, w.player).catch(error => report("Altar des Schöpfers", error));
  }
}, "Altar des Schöpfers");

function touch(core, player) {
  const own = noted(core), id = own.id, gear = player.getComponent("minecraft:equippable"), stack = gear.getEquipment(EquipmentSlot.Mainhand), free = player.getGameMode() === GameMode.Creative;
  const fight = fightAt(id);
  if (fight) return fighter(player) ? void joinArena(fight, player) : say(player, "§6", "awake");
  if (waking.has(id)) return say(player, "§6", "coming");
  if (phaseOf(core) === 1) return say(player, "§6", "awake");
  if (!own.spark) {
    if (stack?.typeId !== SPARK) return say(player, "§e", "hint");
    // der Reihe nach: Erst wenn der Weltenfresser gefallen ist, will der Schöpfer sehen, wer seine Welten rettet
    if (!ask("may_fight", { player, id: ID }, true)) return undefined;
    if (!free) {
      if (stack.amount > 1) stack.amount--;
      gear.setEquipment(EquipmentSlot.Mainhand, stack.amount > 1 ? stack : undefined);
    }
    own.spark = true;
    setPhase(core, 0);
    flash(core.dimension, spot(core, [0, 1.3, 0]), HEX[GOLD], 4);
    sparks(core, 36);
    sound(core, "hum", 1.5, 1.2);
    return say(player, "§6", "armed");
  }
  if (player.isSneaking) {
    own.spark = false;
    setPhase(core, 0);
    hand(player, new ItemStack(SPARK));
    return say(player, "§e", "taken");
  }
  if (!fighter(player)) return say(player, "§7", "creative");
  if (!ask("may_fight", { player, id: ID }, true)) return undefined;
  const c = spot(core), { dimension } = core;
  waking.set(id, { core, player, left: CHARGE });
  fx.pillar(dimension, c, 1.2, 60, CHARGE, HEX[HOLY]);
  fx.circle(dimension, c, CALL, CHARGE, { color: HEX[GOLD], sprite: "star" });
  sound(core, "awaken", 4, 1);
  for (const p of dimension.getPlayers({ location: c, maxDistance: 48 })) tell(p, "§6", t("block.kingdomsatwar.creator_altar.calling"));
  return undefined;
}

lair("creator_altar", {
  boss: "schrolli", home: [0, 1, 0], join: [3.5, -4, 5], color: HEX[GOLD], touch,
  show: (own, phase) => (phase === 1 ? "awake" : own.spark ? "armed" : "empty"),
  /** Der Kampf ist vorbei: Nur nach einem Sieg verglüht der Funke. */
  over: (own, won) => won && (own.spark = false),
  arena: { world: "creation", stage: "0", center: [0, 0, 0], yaw: 0, loot: { ahead: 2, up: 0.5 } },
});
