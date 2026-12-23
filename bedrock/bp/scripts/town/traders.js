// Wer handelt und was geschieht, wenn man jemanden antippt: Der Laden geht auf; geduckt erzählt ein Dorfbewohner, was man sich so erzählt. Wer gerade
// schläft, hungert oder im Aufstand ist, sagt das.
import { world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { kind } from "../core/kinds.js";
import { bodyOf } from "../core/mind.js";
import { actionbar, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { DISHES } from "../data/recipes_kitchen.js";
import { WORLDS, knows } from "../craft/kitchen.js";
import { CITIZEN, status, tooHungry } from "./citizens.js";
import { gesture, welcome } from "./people.js";
import { talk } from "./rumors.js";
import { openTrade, traderOf } from "./trade.js";
import { JOBS, folkName, jobName } from "./types.js";
import { VILLAGER } from "./villagers.js";

const NAMING = ["minecraft:name_tag", "minecraft:lead"];
/** Mit einem Namensschild, einer Leine oder einem Ei in der Hand will man nicht reden. */
const busy = event => NAMING.includes(event?.beforeItemStack?.typeId) || !!event?.beforeItemStack?.typeId.endsWith("_spawn_egg");

/** Rezeptkarten zu kaufen: jedes Gericht der Welt `home`, das man auf dieser Welt noch nicht kann, und von jeder Welt in `away` das erste unbekannte. */
export function recipes(home, away, price, farPrice) {
  const shown = new Set(), out = [], card = (dish, cost) => [null, cost, ["kingdomsatwar:recipe_card", 1, { dish: dish.id }], 0, `recipe:${dish.id}`];
  for (const dish of DISHES) {
    if (knows(dish.id)) continue;
    if (dish.world === home) out.push(card(dish, price));
    else if (away.includes(dish.world) && !shown.has(dish.world)) shown.add(dish.world), out.push(card(dish, farPrice));
  }
  return out;
}
const REALMS = WORLDS.filter(world => world !== "overworld" && world !== "legend");

// ------------------------------------------------------------------------------------------------ Bürger
traderOf(CITIZEN, entity => {
  const body = bodyOf(entity), me = body?.me;
  if (!me || !JOBS[me.job].trader) return undefined;
  return {
    key: `citizen/${me.job}`, name: me.name, sort: jobName(me.job), woman: body.woman, offers: me.job === "innkeeper" ? recipes("overworld", REALMS, 30, 70) : [],
    free: player => body.town.crowned && body.town.owner === player.id,
  };
});
kind(CITIZEN, {
  interact(entity, player, event) {
    const body = bodyOf(entity);
    if (!body?.me || busy(event)) return;
    const { me } = body, say = (color, key) => actionbar(player, color, t(`message.kingdomsatwar.citizen.${key}`, me.name));
    if (body.resting === 1) say("§7", "sleeping");
    else if (me.rebel) say(me.rebel === 2 ? "§7" : "§c", me.rebel === 2 ? "yielded" : "rebel");
    else if (tooHungry(me)) say("§c", "hungry");
    else if (JOBS[me.job].trader) openTrade(player, entity);
    else {
      welcome(body, player, 60);
      actionbar(player, "§6", status(body));
    }
  },
});

// ------------------------------------------------------------------------------------------------ Dorfbewohner
/** Ein Angebot anderer Themen ({ item, amount, price, sell }) in unserer Schreibweise. */
const plain = ({ item, amount, price, sell }) => (sell ? [[item, amount], 0, null, price] : [null, price, [item, amount], 0]);
traderOf(VILLAGER, entity => {
  const body = bodyOf(entity), job = body?.folk.job;
  if (!job || job === "peasant") return undefined;
  const { woman, vampire } = body, night = vampire ? ask("vampire_offers", { profession: job }, []).map(plain) : [];
  const feast = !vampire && (job === "baker" || job === "innkeeper") && ask("festival");
  return {
    key: vampire && job === "innkeeper" ? "none" : `villager/${job}`, name: entity.nameTag, sort: t(`villager.kingdomsatwar.profession.${job}${woman ? ".female" : ""}`), woman,
    offers: [...night, ...(feast ? [plain(feast.treat)] : [])], voices: vampire ? { open: "kaw.entity.vampire.ambient", yes: "kaw.entity.vampire.ambient", no: "kaw.entity.vampire.hurt" } : undefined,
    // das Dorf gehört einem Reich: Händlerreiche geben Nachlass, im Krieg wird es teurer (war/ antwortet)
    discount: player => ask("village_discount", { player, entity }, 0),
    entries: () => [{ text: t("kaw.town.trade.gossip"), icon: "textures/ui/chat_send", run: player => talk(player, body) }],
  };
});
kind(VILLAGER, {
  interact(entity, player, event) {
    const body = bodyOf(entity);
    if (!body || busy(event)) return;
    if (body.resting === 1) return void actionbar(player, "§7", t("message.kingdomsatwar.villager.sleeping", entity.nameTag || "?"));
    if (player.isSneaking || body.folk.job === "peasant") talk(player, body);
    else openTrade(player, entity);
  },
});

// ------------------------------------------------------------------------------------------------ Der fahrende Händler
// Er kommt mit seinen Lamas wie eh und je, aber er nimmt Münzen: Sein Fenster von Minecraft geht nicht auf, dafür unseres.
const PEDDLER = "minecraft:wandering_trader";
/** Ein Name; am Namen erkennt sein Bild, ob er ein Mann oder eine Frau ist (tools/kaw/faces.py). */
function introduce(entity) {
  if (entity.nameTag) return;
  const look = Math.floor(Math.random() * 3);
  entity.nameTag = folkName(look, Math.floor(Math.random() * 1000));
  entity.setDynamicProperty("kaw:look", look);
}
traderOf(PEDDLER, entity => {
  introduce(entity);
  const woman = entity.getDynamicProperty("kaw:look") === 2;
  return { key: "wanderer", name: entity.nameTag, sort: t(`villager.kingdomsatwar.profession.traveler${woman ? ".female" : ""}`), woman };
});
kind(PEDDLER, { spawn: introduce, load: introduce });
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Fahrender Händler", event => {
  const { target, player, itemStack } = event;
  if (event.cancel || target.typeId !== PEDDLER || NAMING.includes(itemStack?.typeId)) return;
  event.cancel = true;
  soon(() => {
    if (!target.isValid || !player.isValid) return;
    gesture(target, "wave");
    openTrade(player, target);
  }, "Fahrender Händler");
}));
