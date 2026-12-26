// Arachnophobie-Modus: Ist er an, sind alle Spinnen der Welt Mooslinge (wie die Einstellung „Aussehen der Spinnen“ der Java-Mod; dort wählt jeder für sich,
// hier gilt es für alle, die mitspielen). Verhalten und Beute bleiben. Die zweite Gestalt steht in tools/kaw/mosslings.py: Eigene Spinnen tragen die
// Eigenschaft kingdomsatwar:moos, die beiden von Minecraft ein Stück Moosteppich in der zweiten Hand – mehr sieht das Gerät der Spieler von ihnen nicht.
import { system, world } from "@minecraft/server";
import { adminEntry, leads } from "../core/admin.js";
import { everyone } from "../core/everyone.js";
import { all, kind } from "../core/kinds.js";
import { list } from "../core/menu.js";
import { actionbar, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { setting } from "../story/chronicle.js";

const OWN = ["brood_mother", "ice_spider", "spiderling", "web_weaver", "spider_queen", "spider_knight", "star_spiderling", "star_weaver"].map(name => `kingdomsatwar:${name}`);
const GAME = ["minecraft:spider", "minecraft:cave_spider"];
export const SPIDERS = [...OWN, ...GAME];
const MOOS = "kingdomsatwar:moos", KEY = "kaw:mooslinge", MARK = "kaw_moos", CARPET = "minecraft:moss_carpet";

let on;
/** Sind die Spinnen gerade Mooslinge? */
export const mossy = () => (on ??= world.getDynamicProperty(KEY) === true);

/** Gibt einer Spinne die Gestalt, die gerade gilt. */
function dress(spider) {
  if (!spider.isValid) return;
  if (!GAME.includes(spider.typeId)) {
    if (spider.getProperty(MOOS) !== mossy()) spider.setProperty(MOOS, mossy());
  } else if (spider.hasTag(MARK) !== mossy()) {
    spider.runCommand(`replaceitem entity @s slot.weapon.offhand 0 ${mossy() ? "moss_carpet" : "air"}`);
    if (mossy()) spider.addTag(MARK);
    else spider.removeTag(MARK);
  }
}
kind(SPIDERS, { spawn: spider => mossy() && soon(() => dress(spider), "Moosling"), load: dress });

export function setMossy(value) {
  on = value;
  world.setDynamicProperty(KEY, value);
  for (const id of SPIDERS) for (const spider of all(id)) dress(spider);
}
// Den Teppich lässt sie nicht fallen, wenn sie stirbt
world.afterEvents.entitySpawn.subscribe(guard("Moosteppich", ({ entity }) => {
  if (!mossy() || !entity.isValid || entity.typeId !== "minecraft:item" || entity.getComponent("minecraft:item")?.itemStack.typeId !== CARPET) return;
  if (fallen.some(({ at, tick, dimension }) => tick >= system.currentTick - 25 && dimension === entity.dimension.id && Math.abs(at.x - entity.location.x) < 2 && Math.abs(at.z - entity.location.z) < 2)) entity.remove();
}));
let fallen = [];
kind(GAME, {
  die(spider) {
    if (!mossy()) return;
    fallen = fallen.filter(({ tick }) => tick >= system.currentTick - 25);
    fallen.push({ at: { ...spider.location }, tick: system.currentTick, dimension: spider.dimension.id });
  },
});

// ------------------------------------------------------------------------------------------- Der Schalter
/** Wer allein spielt oder die Welt leitet, darf ihn umlegen. */
const may = player => leads(player) || everyone().length < 2;
export const openMossy = player => list(player, {
  title: t("kingdomsatwar.configuration.spiderLook"), body: t(may(player) ? "kaw.helfer.moos.body" : "kaw.helfer.moos.no"),
  cards: true, entries: may(player) ? [false, true].map(value => ({
    text: t(`kingdomsatwar.configuration.spiderLook.${value ? "moosling" : "detailed"}`), icon: value ? "textures/blocks/moss_block" : "textures/items/spider_eye",
    run() {
      setMossy(value);
      actionbar(player, "§a", t(`kaw.helfer.moos.${value ? "on" : "off"}`));
    },
  })) : [],
});
adminEntry({ order: 36, text: t("kingdomsatwar.configuration.spiderLook"), icon: "textures/blocks/moss_block", run: openMossy });
setting({ group: "view", order: 70, text: t("kingdomsatwar.configuration.spiderLook"), icon: "textures/blocks/moss_block", run: openMossy });
