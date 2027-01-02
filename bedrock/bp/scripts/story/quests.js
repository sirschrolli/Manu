// Aufträge der Gilde (wie `Quests` in Java): jeden Tag drei Angebote, höchstens drei zugleich – etwas bringen oder etwas jagen, dann zurück
// zum Gildenherold. Hier stehen die Regeln; das Fenster ist board.js, die langen Questreihen sind chains.js.
import { ItemStack, world } from "@minecraft/server";
import { answer, ask, emit, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { count as countItem, give as giveCoins, hand, take as takeItem } from "../core/coins.js";
import { everyone } from "../core/everyone.js";
import { playerBook } from "../core/store.js";
import { actionbar, t, tell } from "../core/text.js";
import { pick, randInt } from "../core/vec.js";
import { STORY } from "../data/story.js";
import { isMonster } from "../mobs/foes.js";

export const MAX_ACTIVE = 3;
export const DAY = 24000;
const DATA = STORY.quests ?? {};
/** Vorlagen: { id, tier, item, tag, target, min, max } */
export const TEMPLATES = (DATA.templates ?? []).map(([id, tier, item, tag, target, min, max]) => ({ id, tier, item, tag, target, min, max }));
const byId = new Map(TEMPLATES.map(template => [template.id, template]));
export const template = quest => byId.get(quest.id);
/** Stufe -> ab welcher Heldenstufe */
export const LEVELS = [0, 0, 30, 80];

const book = playerBook("kaw:quests", () => ({ v: 1, day: -1, offers: [], active: [], done: 0 }));
export const log = player => book.of(player);
export const save = player => book.touch(player);
/** Sofort: Beim Abgeben wechseln Waren und Münzen im selben Augenblick den Besitzer – sonst gäbe es nach einem Absturz den Lohn zweimal (core/store.js). */
const saveNow = player => book.now(player);

export const heroLevel = player => ask("hero_level", { player }, 0);
export const today = () => Math.floor(gameTime() / DAY);
/** Ticks bis zu neuen Angeboten. */
export const untilTomorrow = () => DAY - (gameTime() % DAY);

/** Welche Stufen die drei Angebote haben: anfangs nur die erste, später die höheren. */
export const tiers = level => (level >= LEVELS[3] ? [2, 3, 3] : level >= LEVELS[2] ? [1, 2, 2] : [1, 1, 1]);

/** Würfelt Menge und Lohn (wer mehr bringen muss, bekommt mehr); Münzen immer in ganzen Silberstücken. */
export function roll(chosen) {
  const { tier, min, max } = chosen, amount = randInt(min, max);
  const scale = 0.85 + 0.3 * (max === min ? 0.5 : (amount - min) / (max - min));
  const quest = { id: chosen.id, amount, progress: 0, coins: Math.max(9, Math.round(DATA.coins[tier] * scale * (0.9 + 0.2 * Math.random()) / 9) * 9), xp: Math.round(DATA.xp[tier] * scale),
    reputation: DATA.reputation[tier] };
  if (Math.random() < DATA.bonus[tier] && STORY.jewels?.length) quest.bonus = pick(STORY.jewels);
  return quest;
}

/** Ist ein neuer Tag, gibt es neue Angebote: verschiedene Vorlagen, keine, die der Spieler gerade schon hat. */
export function refresh(player) {
  const mine = log(player);
  if (mine.day === today()) return mine;
  const taken = new Set(mine.active.map(quest => quest.id));
  mine.offers = [];
  for (const tier of tiers(heroLevel(player))) {
    const open = TEMPLATES.filter(entry => entry.tier === tier && !taken.has(entry.id));
    if (!open.length) continue;
    const chosen = pick(open);
    taken.add(chosen.id);
    mine.offers.push(roll(chosen));
  }
  mine.day = today();
  save(player);
  return mine;
}

const page = (player, pitch = 1.1) => player.playSound("item.book.page_turn", { pitch });

export function accept(player, quest) {
  const mine = log(player);
  const index = mine.offers.indexOf(quest);
  if (index < 0 || mine.active.length >= MAX_ACTIVE) return false;
  mine.offers.splice(index, 1);
  mine.active.push(quest);
  save(player);
  page(player);
  emit("quest_accepted", { player, quest });       // die Gruppe kann mitmachen
  return true;
}

/** Hat der Spieler Platz für den Auftrag eines Freundes – und denselben nicht schon? */
export const canTake = (player, quest) => !!template(quest) && log(player).active.length < MAX_ACTIVE && !log(player).active.some(own => own.id === quest.id);
/** Beim Auftrag eines Freundes mitmachen: derselbe Auftrag, von vorn gezählt. */
export function take(player, quest) {
  if (!canTake(player, quest)) return false;
  log(player).active.push({ ...quest, progress: 0 });
  save(player);
  page(player);
  return true;
}

export function abandon(player, quest) {
  const mine = log(player);
  const index = mine.active.indexOf(quest);
  if (index < 0) return false;
  mine.active.splice(index, 1);
  save(player);
  return true;
}

// ------------------------------------------------------------------------------------------------------------------ Bringen
function* slots(player) {
  const { container } = player.getComponent("minecraft:inventory");
  for (let i = 0; i < container.size; i++) {
    const slot = container.getSlot(i);
    if (slot.hasItem()) yield slot;
  }
}
/** Wie viele der verlangten Waren er bei sich hat (ein Gegenstand oder alles mit einem Merkmal). */
export function have(player, { item, tag }) {
  if (item) return countItem(player, item);
  let n = 0;
  for (const slot of slots(player)) if (slot.hasTag(tag)) n += slot.amount;
  return n;
}
export function hand_over(player, { item, tag }, amount) {
  if (item) return takeItem(player, item, amount);
  let rest = amount;
  for (const slot of slots(player)) {
    if (rest <= 0) break;
    if (!slot.hasTag(tag)) continue;
    const some = Math.min(rest, slot.amount);
    if (some === slot.amount) slot.setItem(undefined);
    else slot.amount -= some;
    rest -= some;
  }
  return amount - rest;
}

/** Lässt er sich abgeben? */
export const ready = (player, quest) => (template(quest).target ? quest.progress >= quest.amount : have(player, template(quest)) >= quest.amount);
export const progressOf = (player, quest) => Math.min(quest.amount, template(quest).target ? quest.progress : have(player, template(quest)));

/** Lohn auszahlen: Münzen, Heldenerfahrung, Ansehen, vielleicht ein Schmuckstück. */
export function reward(player, { coins = 0, xp = 0, reputation = 0, bonus }) {
  if (coins) giveCoins(player, coins, "quest");
  if (xp) emit("hero_xp", { player, amount: xp, reason: "quest" });
  if (reputation) emit("reputation", { player, amount: reputation, reason: "quest" });
  if (bonus) hand(player, new ItemStack(bonus));
}

export function turnIn(player, quest) {
  const mine = log(player);
  const index = mine.active.indexOf(quest);
  if (index < 0 || !ready(player, quest)) return false;
  if (!template(quest).target) hand_over(player, template(quest), quest.amount);
  mine.active.splice(index, 1);
  mine.done++;
  saveNow(player);
  reward(player, quest);
  player.playSound("random.levelup", { volume: 0.7, pitch: 1.3 });
  tell(player, "§6", t("quest.kingdomsatwar.completed", questName(quest)));
  emit("feat", { player, id: "kingdoms/quest" });
  if (mine.done >= 10) emit("feat", { player, id: "kingdoms/quests_10" });
  emit("quest_done", { player, id: quest.id });
  return true;
}
export const questName = quest => t(`quest.kingdomsatwar.${quest.id}`);

// ------------------------------------------------------------------------------------------------------------------ Jagd
const family = (entity, name) => !!entity.getComponent("minecraft:type_family")?.hasTypeFamily(name);
/** Zählt dieses Wesen für diese Beute („Untote“, „Monster im Nether“ …)? */
export function matches(target, victim) {
  if (target === "undead") return family(victim, "undead");
  if (target === "miniboss") return (DATA.minibosses ?? []).includes(victim.typeId);
  const [world] = DATA.targets?.[target] ?? [];
  return !!world && victim.dimension.id === world && isMonster(victim);
}

/** Ein Wesen ist erlegt: Jagdaufträge, zu denen es passt, zählen eins weiter. */
export function hunted(player, victim) {
  const mine = log(player);
  let changed = false;
  for (const quest of mine.active) {
    const { target } = template(quest) ?? {};
    if (!target || quest.progress >= quest.amount || !matches(target, victim)) continue;
    quest.progress++;
    changed = true;
    if (quest.progress >= quest.amount) {
      actionbar(player, "§6", t("quest.kingdomsatwar.hunted", questName(quest)));
      player.playSound("note.bell", { volume: 0.8, pitch: 1.4 });
    } else actionbar(player, "§e", t("quest.kingdomsatwar.progress", questName(quest), quest.progress, quest.amount));
  }
  if (changed) save(player);
}

/** Wer an einer Jagd teilhat: der Jäger und seine Gefährten in der Nähe. */
export const hunters = (player, victim) => [player, ...everyone().filter(other => other.id !== player.id && other.dimension.id === player.dimension.id
  && ask("friends", { player, other }) && Math.hypot(other.location.x - victim.location.x, other.location.y - victim.location.y, other.location.z - victim.location.z) <= 64)];
// (der Sieg über einen Boss wird für jeden Mitstreiter einzeln gemeldet: Er zählt für jeden einmal, nicht für seine Freunde noch einmal)
on("enemy_killed", ({ player, entity, boss }) => (boss ? [player] : hunters(player, entity)).forEach(hunter => hunted(hunter, entity)));
/** Wer sonst noch teilhat, wenn mehrere kämpften: jeder von ihnen und seine Gefährten in der Nähe – ohne die, denen es der letzte Schlag schon anrechnet. */
export function sharers(players, victim, killer) {
  const done = new Set(killer?.isValid && killer.typeId === "minecraft:player" ? hunters(killer, victim).map(hunter => hunter.id) : []);
  return players.flatMap(player => hunters(player, victim)).filter(hunter => !done.has(hunter.id) && done.add(hunter.id));
}
// (seit 1.1.2 zählt es jedem, der selbst mitgekämpft hat, auch wenn eine Wache den letzten Schlag setzt)
on("enemy_fought", ({ players, entity, killer }) => sharers(players, entity, killer).forEach(hunter => hunted(hunter, entity)));

answer("meter", ({ player, id }) => (id === "quests" ? log(player).done : undefined));

/** Nur für Proben. */
export function resetQuests(player) {
  Object.assign(log(player), { day: -1, offers: [], active: [], done: 0 });
  save(player);
}
