// Die Ausgrabungen der alten Königreiche: der Archäologe an seinem Feldtisch und die Tontafeln, die man lesen kann. Was in der Erde steckt, wissen die
// Blöcke selbst (verdächtiger Kies und Sand mit ihren Beutetabellen `archaeology/…`); den Pinsel hat Minecraft.
import { world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { item } from "../core/components.js";
import { sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { list } from "../core/menu.js";
import { playerBook } from "../core/store.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { openTrade } from "../core/trade.js";
import { dist, pick } from "../core/vec.js";
import { talk } from "../craft/talk.js";
import { happened } from "../progress/engine.js";
import { titled } from "../town/people.js";
import { chart } from "./maps.js";

const MOD = "kingdomsatwar:", ARCHAEOLOGIST = `${MOD}archaeologist`, HOME = "kaw:home", NAME = "kaw:name";
/** So weit darf er von seinem Tisch weg, ehe er wieder dort steht (geschoben, gestoßen, in die Grube gefallen). */
const STRAY = 7;
const MEN = ["Hans", "Konrad", "Heinrich", "Ulrich", "Friedrich", "Albrecht", "Gottfried", "Wilhelm", "Otto", "Dietrich", "Bernhard", "Leopold", "Matthis", "Jakob", "Lorenz", "Veit", "Kaspar",
  "Balthasar", "Ruprecht", "Eberhard", "Gerhard", "Arnold", "Wolfram", "Hartmann", "Benedikt", "Florian", "Martin", "Nikolaus"];
const WOMEN = ["Agnes", "Gertrud", "Mechthild", "Adelheid", "Hildegard", "Kunigunde", "Elisabeth", "Margarete", "Katharina", "Barbara", "Irmgard", "Walburga", "Ursula", "Anna", "Clara", "Sophia",
  "Brigitte", "Gisela", "Hedwig", "Liesel", "Marthe", "Veronika", "Odilia", "Wiltrud"];

// ------------------------------------------------------------------------------------------------ Der Archäologe
const isWoman = entity => entity.getProperty("kingdomsatwar:look") === 2;
/** Gibt ihm Namen und Platz, wenn er noch keinen hat: „Archäologe Hans“. (Bis Fassung 1.0.4 stand über ihm nur „Hans“: So heißt er weiter.) */
function settle(entity, home) {
  if (home || !entity.getDynamicProperty(HOME)) entity.setDynamicProperty(HOME, home ?? { ...entity.location });
  if (entity.getDynamicProperty(NAME)) return;
  const woman = isWoman(entity), name = entity.nameTag.replace(/§./g, "") || pick(woman ? WOMEN : MEN);
  entity.setDynamicProperty(NAME, name);
  titled(entity, "archaeologist", woman, name, "§6");
}
on("person_placed", ({ entity, details }) => {
  if (entity.typeId === ARCHAEOLOGIST) settle(entity, details.home && { x: details.home.x + 0.5, y: details.home.y, z: details.home.z + 0.5 });
});
kind(ARCHAEOLOGIST, {
  every: 40,
  spawn: entity => soon(() => entity.isValid && settle(entity)),
  tick(entity) {
    const home = entity.getDynamicProperty(HOME);
    if (!entity.getDynamicProperty(NAME)) settle(entity);
    if (home && dist(entity.location, home) > STRAY) entity.teleport(home);
  },
});

/** Er kauft jede Tontafel, gleich welche. */
const TABLETS = ["", "_1", "_2", "_3", "_4", "_5", "_6"].map(n => `${MOD}clay_tablet${n}`);
talk(ARCHAEOLOGIST, (entity, player) => openTrade(player, entity, {
  kind: "archaeologist", woman: isWoman(entity),
  title: t(`entity.kingdomsatwar.archaeologist.titled${isWoman(entity) ? "_female" : ""}`, entity.getDynamicProperty(NAME) ?? "?"),
  who: entity.getDynamicProperty(NAME), job: t(`villager.kingdomsatwar.profession.archaeologist${isWoman(entity) ? ".female" : ""}`), remark: t("kaw.dig.greeting"),
  alike: id => (id === TABLETS[0] ? TABLETS : [id]),
  make: async () => (player.dimension.id === "minecraft:overworld" && await chart("dig_site", { from: entity.location }) || { no: t("kaw.dig.no_other") }),
}));

// ------------------------------------------------------------------------------------------------ Die sechs Tontafeln
/** Welche Tafeln jemand schon gelesen hat. */
const known = playerBook("kaw:tablets", () => []);
export const tabletsOf = player => known.of(player);

/** Zeigt eine Tafel; die schon gelesenen sind darunter, in der Reihenfolge der Geschichte. */
export function readTablet(player, n) {
  const mine = known.of(player), fresh = !mine.includes(n);
  if (fresh) {
    mine.push(n);
    mine.sort((a, b) => a - b);
    known.touch(player);
  }
  sound(player.dimension, "minecraft:block.stone.hit", player.location, { volume: 0.5, pitch: 0.7 });
  const text = [1, 2, 3].map(line => join("§6§o", t(`lore.kingdomsatwar.clay_tablet.${n}.${line}`)));
  const end = mine.length === 6 ? ["", join("§a", t("kaw.dig.tablets.all"))] : ["", join("§8", t("kaw.dig.tablets.count", mine.length))];
  return list(player, {
    title: t(`item.kingdomsatwar.clay_tablet.${n}`), body: lines(join("§7", t("lore.kingdomsatwar.clay_tablet.number", n, 6)), "", ...text, ...end), picture: "textures/kaw/item/clay_tablet",
    entries: [...mine.filter(other => other !== n).map(other => ({ text: t(`item.kingdomsatwar.clay_tablet.${other}`), icon: "textures/kaw/item/clay_tablet", run: () => readTablet(player, other) })),
      { text: t("kaw.dig.tablets.away"), run: () => undefined }],
  });
}
item("kingdomsatwar:tablet", {
  onUse({ source: player, itemStack }) {
    const n = Number(/_(\d)$/.exec(itemStack?.typeId ?? "")?.[1]);
    soon(() => (n ? readTablet(player, n) : actionbar(player, "§7", t("kaw.dig.tablets.blank"))));
  },
});
// Die Fortschritte kennen nur „Tontafel“, nicht welche
world.afterEvents.playerInventoryItemChange.subscribe(guard("Tontafel", ({ player, itemStack }) => {
  if (itemStack && itemStack.typeId !== TABLETS[0] && TABLETS.includes(itemStack.typeId)) happened(player, "h", TABLETS[0]);
}));
