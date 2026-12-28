// Der Drachenkompass (DragonCompassItem): Er kennt die sechs Nester, sucht von sich aus das nächste unbesiegte und zeigt, solange man ihn hält,
// Richtung und Entfernung. Antippen nennt sie ausführlich, geduckt antippen wählt das nächste Nest. In der Leere, im Abgrund und in der
// Schattenwelt kennt er nur ein Ziel. (Eine drehende Nadel gibt es in Bedrock nur beim Kompass von Minecraft – hier zeigt ein Pfeil.)
import { world } from "@minecraft/server";
import { everyone } from "../../core/everyone.js";
import { ask, on } from "../../core/bus.js";
import { sound } from "../../core/fx.js";
import { onUse, stillHeld } from "../../core/press.js";
import { book } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard, soon } from "../../core/time.js";
import { flat, yawTo } from "../../core/vec.js";
import { keys } from "../inputs.js";
import { wrap } from "../wings.js";
import { TYPES } from "./data.js";

export const COMPASS = "kingdomsatwar:dragon_compass";
/** Vom nächsten zum fernsten, so wie die Chronik sie erzählt. */
export const ORDER = ["nature", "water", "earth", "ice", "lightning", "fire"];
const TARGET = "kaw:nest";
const ELSEWHERE = {
  "kingdomsatwar:the_void": { id: "void_throne", key: "item.kingdomsatwar.dragon_compass.throne", color: "§d", pitch: 0.4 },
  "kingdomsatwar:the_abyss": { id: "world_eater_hoard", key: "item.kingdomsatwar.dragon_compass.hoard", color: "§c", pitch: 0.35 },
  "kingdomsatwar:shadow_world": { id: "shadow_citadel", key: "item.kingdomsatwar.dragon_compass.citadel", color: "§5", pitch: 0.5 },
};
const defeated = book("kaw:lairs_defeated", () => ({}));
on("boss_defeated", ({ id }) => {
  const element = /(fire|ice|lightning|nature|earth|water)_dragon_boss$/.exec(id ?? "")?.[1];
  if (!element) return;
  defeated.data[element] = true;
  defeated.touch();
});

const nest = (element, player) => ask("locate", { id: `${element}_dragon_lair`, from: player.location, dimension: "minecraft:overworld" });
const first = player => ORDER.find(e => !defeated.data[e] && nest(e, player)) ?? ORDER.find(e => nest(e, player));
const following = (current, player) => ORDER.map((_, i) => ORDER[(ORDER.indexOf(current) + 1 + i) % ORDER.length]).find(e => nest(e, player)) ?? current;

const ARROWS = ["↑", "↗", "→", "↘", "↓", "↙", "←", "↖"], WINDS = ["n", "ne", "e", "se", "s", "sw", "w", "nw"];
function where(player, at) {
  const far = Math.round(flat(player.location, at));
  if (far < 48) return t("item.kingdomsatwar.dragon_compass.here");
  const yaw = yawTo(player.location, at);
  // (Süden ist null Grad)
  const wind = WINDS[Math.round(((yaw + 180) % 360 + 360) % 360 / 45) % 8];
  return t("item.kingdomsatwar.dragon_compass.distance", Math.round(far / 10) * 10, t(`direction.kingdomsatwar.${wind}`));
}
const arrow = (player, at) => ARROWS[(Math.round(wrap(yawTo(player.location, at) - player.getRotation().y) / 45) + 8) % 8];

/** Was der Kompass in der Hand gerade zeigt: { name, color, at, element } oder nichts. */
function aim(player, slot) {
  const other = ELSEWHERE[player.dimension.id];
  if (other) {
    const at = ask("locate", { id: other.id, from: player.location, dimension: player.dimension.id });
    return at && { name: t(other.key), color: other.color, at };
  }
  let element = slot.getDynamicProperty(TARGET);
  if (!element || defeated.data[element] && !slot.getDynamicProperty("kaw:nest_chosen")) {
    element = first(player);
    if (!element) return undefined;
    slot.setDynamicProperty(TARGET, element);
  }
  const at = nest(element, player);
  return at && { name: t(`lair.kingdomsatwar.${element}.name`), color: TYPES[element].color, at, element };
}

function use(player) {
  const slot = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand");
  if (!slot.hasItem() || slot.typeId !== COMPASS) return;
  let target = aim(player, slot);
  if (!target) return void actionbar(player, "§7", t("item.kingdomsatwar.dragon_compass.no_nests"));
  if (!target.element) sound(player.dimension, "minecraft:item.lodestone_compass.lock", player.location, { pitch: ELSEWHERE[player.dimension.id]?.pitch ?? 1 });
  if (target.element && (player.isSneaking || keys(player).sneak)) {
    const next = following(target.element, player);
    slot.setDynamicProperty(TARGET, next);
    slot.setDynamicProperty("kaw:nest_chosen", true);
    target = aim(player, slot) ?? target;
    sound(player.dimension, "minecraft:item.lodestone_compass.lock", player.location, { pitch: 0.8 + 0.1 * ORDER.indexOf(next) });
  }
  const place = player.dimension.id === "minecraft:overworld" || !target.element ? where(player, target.at) : t("item.kingdomsatwar.dragon_compass.other_dimension");
  actionbar(player, "§6", t("item.kingdomsatwar.dragon_compass.aimed", target.name, place), target.element && defeated.data[target.element] ? t("item.kingdomsatwar.dragon_compass.defeated_suffix") : "");
  shown.set(player.id, 4);
}
/** Spieler -> so viele Takte bleibt die ausführliche Zeile stehen */
const shown = new Map();
// (ein langer Druck zählt einmal, sonst überspränge er geduckt mehrere Nester auf einmal)
onUse(guard("Drachenkompass", ({ source, itemStack }) => {
  if (itemStack.typeId === COMPASS && source.typeId === "minecraft:player" && !stillHeld(source)) soon(() => use(source));
}));

every(10, () => {
  for (const player of everyone()) {
    const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
    if (!slot?.hasItem() || slot.typeId !== COMPASS) continue;
    const left = shown.get(player.id) ?? 0;
    if (left > 0) {
      shown.set(player.id, left - 1);
      continue;
    }
    if (player.dimension.id !== "minecraft:overworld" && !ELSEWHERE[player.dimension.id]) {
      actionbar(player, "§f", ARROWS[Math.floor(Math.random() * 8)]);        // in fremden Welten dreht sie sich ziellos
      continue;
    }
    const target = aim(player, slot);
    if (target) actionbar(player, target.color, arrow(player, target.at), " ", target.name, " §7", t("kaw.begleiter.blocks", Math.round(flat(player.location, target.at) / 10) * 10));
  }
}, "Drachenkompass");
