// Die Auftragstafel beim Gildenherold und das Auftragsbuch im Hauptmenü: dieselben Seiten, nur annehmen und abgeben kann man allein beim
// Herold. Der Herold steht in den Dörfern; antippen genügt.
import { pictured } from "../core/board.js";
import { ask, emit, on } from "../core/bus.js";
import { price } from "../core/coins.js";
import { everyone } from "../core/everyone.js";
import { hubBody, menuEntry } from "../core/hub.js";
import { sound } from "../core/fx.js";
import { tappable } from "../core/tap.js";
import { confirm, list, STATE } from "../core/menu.js";
import { book } from "../core/store.js";
import { join, lines, t, tell } from "../core/text.js";
import { wait } from "../core/time.js";
import { dist, flat } from "../core/vec.js";
import { standNear } from "../core/walk.js";
import { STORY } from "../data/story.js";
import { say } from "../town/people.js";
import { PEOPLED } from "../world/places.js";
import { showBoard } from "./boardview.js";
import * as chains from "./chains.js";
import { aim, toVillage } from "./guide.js";
import * as icons from "./icons.js";
import { ground } from "./ambush.js";
import { minutes, thingName } from "./names.js";
import { middle } from "./places.js";
import { own } from "./state.js";
import { accept, abandon, log, MAX_ACTIVE, progressOf, questName, ready, refresh, template, turnIn, untilTomorrow } from "./quests.js";

const HERALD = "kingdomsatwar:guild_herald";
const REACH = 8;
const ITEM = name => `textures/kaw/item/${name}`;
/** Das Bild eines Auftrags: die Ware oder die Beute. */
const ICONS = STORY.questIcons ?? {};
export const icon = quest => ICONS[template(quest)?.item ?? template(quest)?.target ?? template(quest)?.tag] ?? ITEM("wanted_poster");

/** „Bringe 12 × Eisenbarren“ oder „Erlege 20 Untote“. */
export function questGoal(quest) {
  const { item, tag, target } = template(quest);
  if (target) return t("gui.kingdomsatwar.quests.hunt", quest.amount, t(`quest.kingdomsatwar.target.${target}`));
  return t("gui.kingdomsatwar.quests.collect", quest.amount, tag ? t(`quest.kingdomsatwar.group.${tag === "minecraft:logs" ? "timber" : "wool"}`) : thingName(item));
}
/** Wo es eine Ware der Mod gibt – nach denen von Minecraft muss niemand fragen. */
export const whereabouts = quest => {
  const { item } = template(quest);
  return item?.startsWith("kingdomsatwar:") ? join("§b", t(`kaw.quest.find.${item.slice(14)}`), "§r") : undefined;
};
/** Ein laufender Auftrag, kurz genug für einen Knopf: „12/12 Eisenbarren“. */
function standOf(player, quest) {
  const { item, tag, target } = template(quest);
  return join(`${progressOf(player, quest)}/${quest.amount} `, target ? t(`quest.kingdomsatwar.target.${target}`) : tag ? t(`quest.kingdomsatwar.group.${tag === "minecraft:logs" ? "timber" : "wool"}`) : thingName(item));
}
const rewardLine = ({ coins, xp, reputation, bonus }) => join(coins ? price(coins) : "", xp ? join(coins ? " · " : "", t("gui.kingdomsatwar.quests.reward_xp", xp)) : "",
  reputation ? join(" · ", t("gui.kingdomsatwar.quests.reward_reputation", reputation)) : "", bonus ? join("\n§d", t("gui.kingdomsatwar.quests.reward_bonus", t(`item.${bonus}`)), "§r") : "");
export const near = (player, herald) => herald?.isValid && herald.dimension.id === player.dimension.id && dist(player.location, herald.location) <= REACH;
/** Daraus wird nichts: Der Herold schüttelt den Kopf. */
export function shrug(player, herald) {
  if (herald?.isValid) say({ entity: herald, woman: herald.getProperty("kingdomsatwar:look") === 2 }, "no", 0.6);
  return tell(player, "§7", t("kaw.quest.gone"));
}
const back = herald => ({ text: t("kaw.story.back"), run: player => openBoard(player, herald) });

/** Die Tafel (mit Herold) oder das Auftragsbuch (ohne). */
export function openBoard(player, herald) {
  const mine = herald ? refresh(player) : log(player);
  if (pictured(player)) return showBoard(player, herald);
  const chain = chains.chainOf(player), step = chains.stepOf(player);
  const entries = [];
  if (herald) {
    entries.push({ header: t("gui.kingdomsatwar.quests.offers") });
    for (const quest of mine.offers) entries.push({ text: questName(quest), info: questGoal(quest), icon: icon(quest), run: p => openOffer(p, herald, quest) });
    if (!mine.offers.length) entries.push({ text: join("§7", t("gui.kingdomsatwar.quests.no_offers")) });
  }
  entries.push({ header: t("gui.kingdomsatwar.quests.active", mine.active.length, MAX_ACTIVE) });
  for (const quest of mine.active) entries.push({ text: join(ready(player, quest) ? `${icons.CHECK} ` : "", questName(quest)), info: standOf(player, quest), icon: icon(quest), run: p => openQuest(p, herald, quest) });
  if (!mine.active.length) entries.push({ text: join("§7", t(herald ? "kaw.quest.none.here" : "kaw.quest.none")) });
  entries.push({ header: t("gui.kingdomsatwar.chains.title") });
  for (const entry of chains.CHAINS) {
    const state = chains.stateOf(player, entry);
    const info = state === "active" ? t("gui.kingdomsatwar.chains.chapter_of", chains.log(player).chapter + 1, entry.steps.length) : state === "locked" ? t("gui.kingdomsatwar.chains.locked", [0, 0, 30, 80][entry.tier])
      : state === "done" ? t("gui.kingdomsatwar.chains.done") : t("gui.kingdomsatwar.chains.chapters", entry.steps.length);
    entries.push({ text: chains.chainName(entry), info, icon: STATE[state], run: p => openChain(p, herald, entry) });
  }
  const body = [];
  if (herald) body.push(join("§7", t("gui.kingdomsatwar.quests.fresh", minutes(untilTomorrow())), "§r"));
  else body.push(join("§7", t("kaw.quest.where"), "§r"));
  body.push(join("§8", t("gui.kingdomsatwar.quests.done", mine.done), " · ", t("gui.kingdomsatwar.chains.finished", chains.log(player).done.length, chains.CHAINS.length), "§r"));
  if (chain) body.push("", join("§6", chains.stepName(chain, step), "§r"), chains.goalOf(player, chain, step));
  if (!herald && player.dimension.id === "minecraft:overworld") entries.unshift({ text: t("kaw.quest.way"), icon: ITEM("map_village"), run: toVillage });
  return list(player, { title: herald ? t("gui.kingdomsatwar.quests.title") : t("kaw.quest.book"), body: lines(...body), entries });
}

function openOffer(player, herald, quest) {
  const full = log(player).active.length >= MAX_ACTIVE;
  return list(player, {
    title: questName(quest), picture: icon(quest),
    body: lines(questGoal(quest), whereabouts(quest), "", join("§7", t("gui.kingdomsatwar.quests.tier", template(quest).tier), "§r"), join("§6", t("gui.kingdomsatwar.quests.reward"), "§r"), rewardLine(quest), ...(full ? ["", join("§c", t("gui.kingdomsatwar.quests.full"), "§r")] : [])),
    entries: [
      !full && { text: t("gui.kingdomsatwar.quests.accept"), icon: ITEM("silver_coin"), run: p => {
        if (!near(p, herald) || !accept(p, quest)) return shrug(p, herald);
        return openBoard(p, herald);
      } },
      back(herald),
    ],
  });
}

function openQuest(player, herald, quest) {
  const can = ready(player, quest);
  return list(player, {
    title: questName(quest), picture: icon(quest),
    body: lines(questGoal(quest), whereabouts(quest), join("§e", t("gui.kingdomsatwar.quests.count", progressOf(player, quest), quest.amount), "§r"), "", join("§6", t("gui.kingdomsatwar.quests.reward"), "§r"), rewardLine(quest), "",
      join("§7", t(can ? (herald ? "kaw.quest.ready.here" : "kaw.quest.ready") : "gui.kingdomsatwar.quests.not_ready"), "§r")),
    entries: [
      can && herald && { text: t("gui.kingdomsatwar.quests.turn_in"), icon: ITEM("gold_coin"), run: p => {
        if (!near(p, herald) || !turnIn(p, quest)) return shrug(p, herald);
        return openBoard(p, herald);
      } },
      { text: t("gui.kingdomsatwar.quests.abandon"), run: async p => {
        if (await confirm(p, { title: questName(quest), body: t("kaw.quest.abandon.sure"), yes: t("gui.kingdomsatwar.quests.abandon"), no: t("kaw.story.back") })) abandon(p, quest);
        return openBoard(p, herald);
      } },
      back(herald),
    ],
  });
}

function openChain(player, herald, chain) {
  const state = chains.stateOf(player, chain), mine = chains.log(player);
  const step = state === "active" ? chain.steps[mine.chapter] : undefined, enough = step && (step.kind !== "bring" || chains.progressOf(player, step) >= step.amount);
  const chapters = chain.steps.map((entry, i) => {
    const past = state === "done" || (step && i < mine.chapter);
    const text = past || entry === step ? chains.stepName(chain, entry) : t("gui.kingdomsatwar.chains.future");
    return join(past ? `${icons.CHECK} §a` : entry === step ? `${icons.HERE} §e` : `${icons.OPEN} §7`, `${i + 1}. `, text, "§r");
  });
  const body = [t(`quest.kingdomsatwar.chain.${chain.id}.intro`), "", ...chapters];
  let way;
  if (step) {
    const where = chains.whereOf(player);
    body.push("", chains.stepText(player, chain, step), "", join("§e", chains.goalOf(player, chain, step), step.amount > 1 ? ` (${chains.progressOf(player, step)}/${step.amount})` : "", "§r"));
    if (mine.target && own.of(player).guide) way = { text: t("kaw.quest.point"), icon: ITEM("dragon_compass_icon"), run: p => (aim(p, null), openChain(p, herald, chain)) };
    if (mine.target) body.push(join("§d", where ? t("gui.kingdomsatwar.chains.where", where) : t("chronicle.kingdomsatwar.where.unknown"), "§r"));
    else if (step.kind === "slay") body.push(join("§d", t("gui.kingdomsatwar.chains.where_unknown"), "§r"));
    if (!chains.atHerald(step)) body.push(join("§7", t("gui.kingdomsatwar.chains.outside"), "§r"));
    else if (herald) body.push(join(enough ? "§a" : "§7", t(enough ? "gui.kingdomsatwar.chains.report_here" : "gui.kingdomsatwar.chains.missing"), "§r"));
  }
  if (state === "open" && !herald) body.push("", join("§e", t("kaw.quest.chain.begin"), "§r"));
  if (state === "locked") body.push("", join("§c", t("gui.kingdomsatwar.chains.locked", [0, 0, 30, 80][chain.tier]), "§r"));
  if (state === "busy") body.push("", join("§c", t("gui.kingdomsatwar.chains.busy"), "§r"));
  if (state !== "done") body.push("", join("§6", t("gui.kingdomsatwar.chains.reward"), "§r"), rewardLine({ ...chain, bonus: undefined }), ...(chain.bonus ? [join("§d", t("gui.kingdomsatwar.chains.reward_bonus"), "§r")] : []),
    join("§7", t("gui.kingdomsatwar.chains.reward_chapters"), "§r"));
  return list(player, {
    title: chains.chainName(chain),
    body: lines(...body),
    entries: [
      state === "open" && herald && { text: t("gui.kingdomsatwar.chains.start"), icon: ITEM("wanted_poster"), run: p => void (near(p, herald) && chains.start(p, chain) || shrug(p, herald)) },
      step && chains.atHerald(step) && herald && enough && { text: t("gui.kingdomsatwar.chains.turn_in"), icon: ITEM("gold_coin"), run: p => void (near(p, herald) && chains.turnIn(p) || shrug(p, herald)) },
      way,
      state === "active" && { text: t("gui.kingdomsatwar.chains.abandon"), run: async p => {
        if (await confirm(p, { title: chains.chainName(chain), body: t("kaw.quest.abandon.sure"), yes: t("gui.kingdomsatwar.chains.abandon"), no: t("kaw.story.back") })) chains.abandon(p);
        return openBoard(p, herald);
      } },
      back(herald),
    ],
  });
}

// (core/tap.js weiß, wer getippt hat: Steht ein Freund näher am Herold, geht nicht bei ihm das Fenster auf)
tappable(HERALD, (herald, player) => {
  if (ask("shunned", { player })) return tell(player, "§7", t("message.kingdomsatwar.herald.vampire", herald.nameTag || t(`entity.${HERALD}.name`)));
  sound(herald.dimension, "BOOK_PAGE_TURN", herald.location, { volume: 0.8 });
  return openBoard(player, herald);
});
// Neben den Kacheln des Hauptmenüs: was er gerade zu erledigen hat
hubBody(player => {
  const { active } = log(player);
  return active.length ? [join("§6", t("gui.kingdomsatwar.quests.active", active.length, MAX_ACTIVE)), ...active.map(quest => join(ready(player, quest) ? "§a" : "§7", standOf(player, quest)))] : [];
}, { order: 30, tiles: true });
menuEntry({ order: 5, text: t("kaw.quest.book"), icon: ITEM("wanted_poster"), run: player => openBoard(player) });

// In jedem Dorf steht ein Herold: Jeder unserer Dorfpläne bringt ihn mit (world/places.js). Fehlt er trotzdem einmal, kommt einer nach, solange jemand im Dorf ist – aber erst, wenn alle
// eingezogen sind und rings um seinen Platz das Land geladen ist. Vorher sieht ihn das Spiel vielleicht nur noch nicht, und dann stünden zwei da.
const seen = book("kaw:heralds", () => ({ villages: [] }));
/** So weit reicht ein Dorf; so weit entfernt er sich von seinem Platz (town/keepers.js: `stray`); so viele Sekunden muss er fehlen (was im Land steht, lädt einen Augenblick nach ihm) */
const VILLAGE = 96, STRAY = 16, SURE = 8;
const searching = new Set();
/** Ist das Land dort geladen, und lebt es auch? */
const runs = (dimension, at) => {
  try {
    return !!dimension.getBlock(at)?.typeId;
  } catch {
    return false;
  }
};
on("place_entered", async data => {
  const { player: { dimension }, id, place } = data, center = middle(data);
  if (!/village_(clay|nordic|stilt|timber)$/.test(id) || !center) return;
  const key = `${Math.round(center.x / 32)},${Math.round(center.z / 32)}`;
  const folk = place?.people?.().find(one => one.id === HERALD), home = folk ?? { x: center.x + 3, y: center.y, z: center.z + 3 };
  const loaded = () => [[0, 0], [STRAY, STRAY], [-STRAY, STRAY], [STRAY, -STRAY], [-STRAY, -STRAY]].every(([dx, dz]) => runs(dimension, { x: home.x + dx, y: home.y, z: home.z + dz }));
  if (seen.data.villages.includes(key)) {
    // (hier kam schon einmal einer nach)
    for (let i = 0; i < 30 && !loaded(); i++) await wait(20);
    return void (loaded() && thin(dimension, home, place));
  }
  if (searching.has(key)) return;
  searching.add(key);
  try {
    for (let missing = 0; ;) {
      await wait(20);
      if (!everyone().some(one => one.dimension.id === dimension.id && flat(one.location, center) <= VILLAGE)) return;
      if (dimension.getEntities({ type: HERALD, location: home, maxDistance: VILLAGE }).length) return;
      missing = (place?.entry?.s ?? PEOPLED) === PEOPLED && loaded() ? missing + 1 : 0;
      if (missing >= SURE && appoint(dimension, home, folk, place)) break;
    }
    seen.data.villages.push(key);
    seen.touch();
  } finally {
    searching.delete(key);
  }
});
/** Bis 1.0.10 konnte ein Dorf zwei bekommen: Dann bleibt der, der näher an seinem Platz steht. */
function thin(dimension, home, place) {
  const own = dimension.getEntities({ type: HERALD, location: home, maxDistance: VILLAGE }).filter(one => [undefined, place?.id].includes(one.getDynamicProperty("kaw:place")));
  for (const extra of own.sort((a, b) => flat(a.location, home) - flat(b.location, home)).slice(1)) extra.remove();
}
/** Stellt einen Herold auf, wie es das Dorf selbst tut: mit Gesicht, Namen und Platz. Falsch, wenn das Land dort doch noch nicht mitläuft. */
function appoint(dimension, home, folk, place) {
  const at = standNear(dimension, home, { to: 6, up: 8, down: 8 }) ?? ground(dimension, home.x, home.z) ?? home;
  let herald;
  try {
    herald = dimension.spawnEntity(HERALD, at, { initialPersistence: true });
  } catch (error) {
    if (/nloaded/.test(String(error))) return false;
    throw error;
  }
  if (!folk) return true;
  herald.setDynamicProperty("kaw:place", place.id);
  emit("person_placed", { entity: herald, place, occasion: folk.occasion, details: { ...folk.details, home: { x: Math.floor(at.x), y: Math.floor(at.y), z: Math.floor(at.z) } }, high: folk.high });
  return true;
}
