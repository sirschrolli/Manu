// Fenster des Heers: ein Soldat, die Heerschau, der Feldherrentisch, die Söldnertafel.
import { block } from "../../core/components.js";
import { canAfford, count, hand, pay, price, take, total as purse } from "../../core/coins.js";
import { pictured } from "../../core/board.js";
import { menuEntry } from "../../core/hub.js";
import { confirm, drawn, list } from "../../core/menu.js";
import { emit } from "../../core/bus.js";
import { particle, sound } from "../../core/fx.js";
import { nameOf as goodsName } from "../../core/icons.js";
import { actionbar, decimal, join, lines, t, tell } from "../../core/text.js";
import { dist } from "../../core/vec.js";
import { COINS } from "../../core/coins.js";
import { bar as cells } from "../../story/icons.js";
import { fighterOf, fullLife, life, mend, rethink, setShare, stats } from "../fighter.js";
import { townOf } from "../links.js";
import { nutrition } from "../food.js";
import { consume, touch } from "../touch.js";
import { campInfo } from "../camp/camp.js";
import { showMercenaries, showMercenary, showTable } from "./board.js";
import { gearOf, gearStack, handFor } from "./gear.js";
import { march, returnHome, station } from "./garrison.js";
import { bodyOfMan, dismiss, dress, embody, levelOf, nameOf, note, order, recruit, salute, status, troops } from "./men.js";
import { mercenariesAt } from "./mercenaries.js";
import { extras, openBaton, tapped, BATON } from "./orders.js";
import { feed, missing, supply } from "./provisions.js";
import { armyLimit, armySize, manOf, menOf, room, save } from "./roster.js";
import { needsSteed, provideSteed } from "./steed.js";
import { bandage, hearts } from "./surgeon.js";
import { BANDAGE, CAMP, FOLLOW, HOLD, LIFE_PER_COIN, MAX_RANK, MAX_RATIONS, PATROL, PROMOTIONS, SOLDIERS, TABLE, TYPES, TYPE_IDS, faceFor, healCost, hirePrice, promotions, rankCost, rankName, typeName } from "./types.js";
import { MAX_LEVEL, minLevel, progress, total } from "./veterancy.js";

const K = "textures/kaw/item/", V = "textures/items/";
export const typeIcon = { swordsman: `${V}iron_sword`, archer: `${V}bow_standby`, knight: `${K}steel_sword`, captain: `${K}gemstone_crown`, spearman: `${V}spear/iron_spear`, crossbowman: `${V}crossbow_standby`,
  shieldbearer: `${K}tower_shield_icon`, man_at_arms: `${V}mace`, lancer: `${K}knight_lance`, engineer: `${V}iron_axe`, field_surgeon: `${K}bandage` };
const creative = player => player.getGameMode() === "Creative";
const good = (player, key, ...args) => actionbar(player, "§a", t(key, ...args));
const bad = (player, key, ...args) => actionbar(player, "§c", t(key, ...args));

/** Ein Balken aus zehn Kästchen: red = Leben, gold = Erfahrung. */
const bar = (part, color) => `${cells(part, 10, color)}§r`;

// ------------------------------------------------------------------------------------------------ Ein Soldat
/** Neben vielen Knöpfen bleibt dem Text nur eine schmale Spalte (core/menu.js `pageFor`): Dann stehen die Balken unter ihren Worten statt davor. */
const slim = (player, entries) => drawn(player) && entries.filter(Boolean).length > 3;
/** Wer er ist und wie es ihm geht, als Zeilen. */
export function portrait(f, narrow = false) {
  const gauge = (share, color, words) => (narrow ? [words, bar(share, color)] : [join(bar(share, color), " ", words)]);
  const { me } = f, level = levelOf(me), s = stats(f), out = [
    join("§6", rankName(me.r), "§r · ", t("soldier.kingdomsatwar.level", level), " · §7", t(`soldier.kingdomsatwar.${me.t}.role`)),
    ...gauge(life(f) / fullLife(f), "red", t("kaw.war.life", Math.ceil(life(f)), Math.ceil(fullLife(f)))),
    ...(level >= MAX_LEVEL ? [join("§e", t("gui.kingdomsatwar.soldier.experience.max", me.x), "§r")] : gauge(progress(me.x), "gold", t("gui.kingdomsatwar.soldier.experience", me.x - total(level), total(level + 1) - total(level)))),
    join("§7", t("kaw.war.values", decimal(s.attack, 1), decimal(s.armor, 1)), "§r"),
  ];
  if (me.n) {
    out.push(join(me.hu ? "§c" : "§7", me.hu ? t("gui.kingdomsatwar.recruitment.rations.hungry") : t("gui.kingdomsatwar.recruitment.rations", me.ra), "§r · ", t(`message.kingdomsatwar.soldier_mode.${me.m}`),
      t(`gui.kingdomsatwar.recruitment.${me.ca ? "on_campaign" : townOf(me.o) ? "in_garrison" : "no_garrison"}`)));
  }
  if (me.w || me.s) out.push(join("§7", t("kaw.war.carries", ...[me.w, me.s].filter(Boolean).map(g => (g.name ? g.name : goodsName(g.id))).flatMap((n, i) => (i ? [", ", n] : [n])).slice(0, 1)), "§r"));
  return out;
}

export function openSoldier(player, f, back) {
  const { me } = f;
  const command = (mode, key) => ({
    text: t(`kaw.war.order.${key}`), icon: { follow: `${V}leather_boots`, hold: `${K}tower_shield_icon`, patrol: `${V}compass_item` }[key],
    run: () => {
      if (!f.entity.isValid) return;
      if (mode === FOLLOW) me.ca = true;
      order(f, mode);
      delete me.y;
      salute(f);
      actionbar(player, "§6", t(`message.kingdomsatwar.soldier_order.${mode}`, nameOf(me)));
    },
  });
  const orders = [
    me.m !== FOLLOW && command(FOLLOW, "follow"), me.m !== HOLD && command(HOLD, "hold"), me.m !== PATROL && command(PATROL, "patrol"),
    me.ca && townOf(player.id) && { text: t("kaw.war.order.home"), icon: `${V}bed_red`, run: () => station(f) },
    (me.w || me.s) && !me.lent && { text: t("kaw.war.order.gear"), icon: `${V}iron_sword`, run: () => giveBack(player, f) },
    ...soldierExtras.map(fn => fn(player, f)),
    !me.lent && { text: join("§4", t("kaw.war.order.dismiss")), icon: "textures/blocks/barrier", run: () => letGo(player, f) },
  ];
  return list(player, {
    title: nameOf(me), body: lines(...portrait(f, slim(player, orders)), "", join("§o§7", t(`soldier.kingdomsatwar.${me.t}.description`), "§r")),
    entries: [...orders, back && { text: t("kaw.war.back"), run: back }],
  });
}
/** Weitere Knöpfe im Fenster eines Soldaten (verleihen …): `fn(player, soldat)` gibt einen Eintrag oder nichts. */
export const soldierExtras = [];

/** Dient er noch? Ist er gefallen (oder gefangen), während ein Fenster offen stand, liegt sein Rüstzeug längst am Boden, und ausbilden lässt er sich auch nicht mehr. */
const serves = ({ me }) => manOf(me.n) === me;
function giveBack(player, f) {
  if (!serves(f)) return;
  for (const key of ["w", "s"]) {
    const stack = f.me[key] && gearStack(f.me[key]);
    if (stack) hand(player, stack);
    delete f.me[key];
  }
  save();
  f.fresh = false;
  if (f.entity.isValid) dress(f);
  sound(player.dimension, "armor.equip_iron", player.location, { volume: 0.8 });
}
/** Wer einen Mann entlassen will: `fn(player, soldat)` gibt wahr zurück, wenn er stattdessen nur heimkehrt (ein Geliehener zu seinem Herrn, loans.js). */
export const partings = [];
/** Aus dem Dienst entlassen. In Java ist er mit dem Klick fort; hier fragt es einmal nach – so ein Klick kostete sonst eine Legende. */
async function letGo(player, f) {
  const { me } = f, gone = () => actionbar(player, "§7", t("message.kingdomsatwar.command.dismissed", nameOf(me)));
  if (partings.some(fn => fn(player, f))) return gone();
  if (!await confirm(player, { title: nameOf(me), body: t("kaw.war.order.dismiss.ask", nameOf(me)), yes: t("kaw.war.order.dismiss"), no: t("kaw.war.back") })) return undefined;
  if (!serves(f)) return undefined;
  if (me.w || me.s) giveBack(player, f);
  gone();
  return dismiss(me);
}
/** Mit leerer Hand angesprochen, nimmt er den nächsten Befehl: folgen, Stellung halten, hier Streife gehen. */
function nextOrder(player, f) {
  const { me } = f, mode = (me.m + 1) % 3;
  if (mode === FOLLOW) me.ca = true;
  order(f, mode);
  delete me.y;
  salute(f);
  actionbar(player, "§6", t(`message.kingdomsatwar.soldier_order.${mode}`, nameOf(me)));
}
/** Ein Söldner ohne Herrn nennt seinen Sold; wer ihn mit einer Münze in der Hand anspricht, hat ihn angeheuert (bezahlt wird aus dem ganzen Gepäck, mit Wechselgeld). */
function offerService(player, f, id) {
  const { me } = f, result = COINS.some(coin => coin.item === id) ? hire(player, f) : undefined;
  if (result && result !== "not_enough") return report(player, result);
  return actionbar(player, t("message.kingdomsatwar.soldier_price", nameOf(me), price(hirePrice(me.t, me.r, levelOf(me)))));
}

// Bedient wird er wie in Java: leere Hand – der nächste Befehl, geduckt – wie es ihm geht; Waffe, Schild, Essen, Verband – das bekommt er; der Kommandostab – wie es ihm geht,
// geduckt – entlassen. Sein Fenster (alle Befehle auf einmal, seine Waffen zurück) steht in der Heerschau, am Feldherrentisch und geduckt mit irgendetwas anderem in der Hand.
touch(SOLDIERS, ({ entity, player, item, sneaking }) => {
  const f = fighterOf(entity) ?? rethink(entity), id = item?.typeId;
  if (!f) return undefined;
  const { me } = f;
  tapped(player);
  if (f.side.guard && !me.hall) {
    if (me.guard && me.guard !== "-") actionbar(player, "§6", t("message.kingdomsatwar.soldier.village_guard", nameOf(me), me.guard));
    salute(f);
    return undefined;
  }
  if (me.hall) return offerService(player, f, id);
  if (me.o !== player.id) return void actionbar(player, "§7", status(f));
  if (id === BATON) return sneaking ? letGo(player, f) : void actionbar(player, status(f));
  if (id === "kingdomsatwar:bandage") {
    if (life(f) >= fullLife(f) - 0.5) return void actionbar(player, "§7", t("camp.kingdomsatwar.bandage.unhurt", nameOf(me)));
    consume(player);
    return bandage(f, BANDAGE);
  }
  const food = id ? nutrition(id) : 0;
  if (food && (me.hu || life(f) < fullLife(f) - 0.5)) {
    if (me.hu) feed(me);
    mend(f, Math.max(2, food * 1.5));
    consume(player);
    hearts(f);
    sound(entity.dimension, "random.eat", entity.location, { volume: 0.8 });
    return undefined;
  }
  // ein Namensschild: So heißt er von nun an, auch in der Stammrolle
  if (id === "minecraft:name_tag" && item.nameTag?.trim()) {
    me.name = item.nameTag.replace(/§./g, "").trim().slice(0, 24);
    dress(f);
    save();
    consume(player);
    return salute(f);
  }
  const slot = id && handFor(me.t, item);
  if (slot) return equip(player, f, item, slot);
  if (!item) return sneaking ? void actionbar(player, status(f)) : nextOrder(player, f);
  return sneaking ? openSoldier(player, f) : undefined;
});
function equip(player, f, item, slot) {
  const { me } = f;
  if (me.lent) return void actionbar(player, "§7", t("group.kingdomsatwar.troops.keeps_gear", nameOf(me)));
  const old = me[slot] && gearStack(me[slot]);
  me[slot] = gearOf(item);
  consume(player);
  if (creative(player) === false && old) hand(player, old);
  f.fresh = false;
  dress(f);
  save();
  sound(player.dimension, "armor.equip_iron", f.entity.location, { volume: 0.8 });
  salute(f);
  actionbar(player, t("message.kingdomsatwar.soldier_equipped", nameOf(me), item.nameTag ?? { translate: item.localizationKey }));
}

// ------------------------------------------------------------------------------------------------ Feldherrentisch
export const atTable = (player, at) => player.dimension.getBlock(at)?.typeId === "kingdomsatwar:recruitment_table" && dist(player.location, { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }) <= TABLE + 1;
const ORDER = (a, b) => TYPE_IDS.indexOf(a.me.t) - TYPE_IDS.indexOf(b.me.t) || b.me.r - a.me.r || b.me.x - a.me.x || a.me.name.localeCompare(b.me.name) || a.me.n - b.me.n;
export const camp = (player, at) => troops(player.id, player.dimension, at, CAMP).sort(ORDER);
const ailing = f => !!f.entity.getComponent("minecraft:onfire") || ["poison", "wither", "weakness", "slowness", "fatal_poison"].some(id => f.entity.getEffect(id));
export const costOf = (f, surgeon) => healCost({ missing: fullLife(f) - life(f), ailing: ailing(f), steed: needsSteed(f) }, surgeon);
export const surgeonIn = men => men.some(f => f.me.t === "field_surgeon");
const report = (player, result) => (["healed", "trained", "promoted", "supplied", "marched", "returned", "hired"].includes(result) ? good : bad)(player, `message.kingdomsatwar.recruit.${result}`);

export function healAll(player, at) {
  const men = camp(player, at), wounded = men.filter(f => costOf(f) > 0), surgeon = surgeonIn(men);
  if (!wounded.length) return "nothing_to_heal";
  if (!pay(player, wounded.reduce((sum, f) => sum + costOf(f, surgeon), 0), "heal")) return "not_enough";
  for (const f of wounded) {
    setShare(f, 1);
    for (const id of ["poison", "wither", "weakness", "slowness", "fatal_poison", "blindness", "hunger", "mining_fatigue", "nausea"]) if (f.entity.getEffect(id)) f.entity.removeEffect(id);
    f.entity.extinguishFire(true);
    if (needsSteed(f)) provideSteed(f);
    particle(f.entity.dimension, "heart", { ...f.entity.location, y: f.entity.location.y + 1.4 }, { count: 6, spread: 0.4 });
    sound(f.entity.dimension, "armor.equip_leather", f.entity.location, { volume: 0.8, pitch: 1.1 });
    salute(f);
    note(f);
  }
  sound(player.dimension, "random.levelup", at, { volume: 0.4, pitch: 1.6 });
  return "healed";
}
export const affordable = (player, cost) => creative(player) || canAfford(player, cost.coins) && cost.items.every(([id, n]) => count(player, id) >= n);
function settle(player, cost) {
  if (creative(player)) return;
  pay(player, cost.coins, "training");
  for (const [id, n] of cost.items) take(player, id, n);
}
export function rankUp(player, f) {
  const { me } = f, cost = rankCost(me.t, me.r);
  if (!f.entity.isValid || !serves(f)) return "not_here";
  if (!cost) return "max_rank";
  if (levelOf(me) < minLevel(me.r + 1)) return "needs_level";
  if (!affordable(player, cost)) return "not_enough";
  settle(player, cost);
  me.r++;
  f.fresh = false;
  setShare(f, 1);
  dress(f);
  note(f);
  celebrate(player, f);
  return "trained";
}
/** Bildet ihn zu einer anderen Art aus: Name, Rang, Erfahrung und Herr bleiben; Waffen vom Spieler gehen zurück. */
export function promote(player, f, type) {
  const { me } = f, cost = PROMOTIONS[me.t]?.[type];
  if (!f.entity.isValid || !serves(f)) return "not_here";
  // (ein Geliehener bleibt, was er ist – und sein Rüstzeug, das hier zurückginge, gehört seinem eigentlichen Herrn)
  if (!cost || me.lent) return "max_rank";
  if (!affordable(player, cost)) return "not_enough";
  settle(player, cost);
  if (me.w || me.s) giveBack(player, f);
  const { entity } = f, at = entity.location, dimension = entity.dimension, yaw = entity.getRotation().y;
  note(f);
  f.dead = true;
  entity.remove();
  me.f = faceFor(me.t, me.f, type);
  me.t = type;
  if (TYPES[type].mounted) me.sw = true;
  const fresh = embody(me, dimension, at, yaw);
  setShare(fresh, me.h);
  celebrate(player, fresh);
  emit("recruited", { player, entity: fresh.entity, id: type, promoted: true });
  return "promoted";
}
function celebrate(player, f) {
  const p = f.entity.location, { dimension } = f.entity;
  particle(dimension, "happy_villager", { ...p, y: p.y + 1 }, { count: 16, spread: { x: 0.4, y: 0.7, z: 0.4 } });
  particle(dimension, "enchant", { ...p, y: p.y + 1.6 }, { count: 24, spread: 0.4, speed: 0.4 });
  sound(dimension, "random.levelup", p, { volume: 0.7, pitch: 1.2 });
  sound(dimension, "armor.equip_netherite", p, { volume: 1 });
  salute(f);
  actionbar(player, "§6", t("message.kingdomsatwar.soldier_trained", nameOf(f.me)));
}

const costText = (player, cost) => join(price(cost.coins), ...cost.items.flatMap(([id, n]) => [" + ", creative(player) || count(player, id) >= n ? "" : "§c", `${n}× `, goodsName(id), "§r"]));

export function openTable(player, at) {
  if (!atTable(player, at)) return undefined;
  if (pictured(player)) return showTable(player, at);
  const men = camp(player, at), surgeon = surgeonIn(men), wounded = men.filter(f => costOf(f) > 0), coins = wounded.reduce((sum, f) => sum + costOf(f, surgeon), 0), rations = missing(men.map(f => f.me)),
    home = men.filter(f => !f.me.ca).length, away = men.length - home, info = campInfo(player.dimension, at);
  const again = result => {
    report(player, result);
    return openTable(player, at);
  };
  const head = [join("§6", t("gui.kingdomsatwar.recruitment.army", armySize(player.id), armyLimit(player.id)), "§r   ", t("gui.kingdomsatwar.recruitment.purse", price(purse(player))))];
  if (info.tents) head.push(join("§7", t("gui.kingdomsatwar.recruitment.camp.tents", info.tents), "§r"));
  if (info.meals >= 0) head.push(join("§7", t("gui.kingdomsatwar.recruitment.camp.kitchen", info.meals), "§r"));
  if (surgeon) head.push(join("§7", t("gui.kingdomsatwar.recruitment.camp.surgeon", men.filter(f => f.me.t === "field_surgeon").length), "§r"));
  if (!men.length) head.push("", t("gui.kingdomsatwar.recruitment.no_soldiers", CAMP), join("§7", t("gui.kingdomsatwar.recruitment.villages_hint"), "§r"));
  // was die Knöpfe tun (in Java steht es daran, wenn man mit der Maus darüberfährt)
  const told = [wounded.length && t("gui.kingdomsatwar.recruitment.heal.hint", CAMP, LIFE_PER_COIN), rations && t("gui.kingdomsatwar.recruitment.provisions.hint", MAX_RATIONS), home && t("gui.kingdomsatwar.recruitment.march.hint"),
    away && t(`gui.kingdomsatwar.recruitment.return.${townOf(player.id) ? "hint" : "no_town"}`)];
  head.push(...told.filter(Boolean).flatMap(tip => ["", join("§7", tip, "§r")]));
  return list(player, {
    title: t("gui.kingdomsatwar.recruitment.title"), body: lines(...head),
    entries: [
      wounded.length && { text: t("gui.kingdomsatwar.recruitment.heal"), info: join(t("kaw.war.table.wounded", wounded.length), " – ", price(coins)), icon: `${V}apple_golden`, run: () => again(healAll(player, at)) },
      rations && { text: t("gui.kingdomsatwar.recruitment.provisions"), info: t("gui.kingdomsatwar.recruitment.provisions.cost", rations), icon: `${V}bread`, run: () => again(supply(player, camp(player, at), at)) },
      home && { text: t("gui.kingdomsatwar.recruitment.march.count", home), icon: `${V}iron_sword`, run: () => again(march(camp(player, at))) },
      away && townOf(player.id) && { text: t("gui.kingdomsatwar.recruitment.return.count", away), icon: `${V}bed_red`, run: () => again(returnHome(player, camp(player, at))) },
      men.length && { header: t("kaw.war.table.camp", men.length) },
      ...men.map(f => ({ text: nameOf(f.me), info: join(bar(life(f) / fullLife(f), "red"), ` ${levelOf(f.me)}`, f.me.hu ? " §4!" : "", ready(f) ? " §2▲" : ""), icon: typeIcon[f.me.t], run: () => openTraining(player, at, f) })),
    ],
  });
}
export const ready = f => f.me.r < MAX_RANK && levelOf(f.me) >= minLevel(f.me.r + 1);

/** Ausbilden: der nächste Rang und die anderen Arten. */
export function openTraining(player, at, f) {
  if (!f.entity.isValid || !atTable(player, at)) return openTable(player, at);
  const { me } = f, cost = rankCost(me.t, me.r), next = me.r + 1, back = () => openTable(player, at);
  const done = (result, who = f) => {
    report(player, result);
    const body = who.entity.isValid ? who : bodyOfMan(me);
    return body ? openTraining(player, at, body) : openTable(player, at);
  };
  const about = [];
  if (!cost) about.push(join("§6", t("gui.kingdomsatwar.recruitment.max_rank"), "§r"));
  else if (!ready(f)) {
    about.push(join("§7", t("gui.kingdomsatwar.recruitment.rank_up.needs", rankName(next), minLevel(next), Math.max(0, total(minLevel(next)) - me.x)), "§r"),
      "", join("§8", t("gui.kingdomsatwar.soldier.experience.hint"), "§r"));
  }
  else {
    about.push(join("§a", t("gui.kingdomsatwar.recruitment.rank_up.hint", rankName(next)), "§r"));
    if (next >= 3) about.push(join("§6", t(`gui.kingdomsatwar.recruitment.rank_up.perk.${next}`), "§r"));
  }
  const ways = [
    cost && ready(f) && { text: join(t("gui.kingdomsatwar.recruitment.rank_up"), " → ", rankName(next)), info: costText(player, cost), icon: `${K}gold_coin`, run: () => done(rankUp(player, f)) },
    ...(me.lent ? [] : promotions(me.t)).map(type => ({
      text: t("kaw.war.train", typeName(type)), info: costText(player, PROMOTIONS[me.t][type]), icon: typeIcon[type],
      run: async () => {
        const yes = await confirm(player, {
          title: t("kaw.war.train", typeName(type)), yes: t("gui.kingdomsatwar.recruitment.promote"), no: t("kaw.war.back"),
          body: lines(join("§6", t(`soldier.kingdomsatwar.${type}.role`), "§r"), t(`soldier.kingdomsatwar.${type}.description`), "", t("gui.kingdomsatwar.recruitment.promote.hint", typeName(type)), costText(player, PROMOTIONS[me.t][type])),
        });
        return yes ? done(promote(player, f, type)) : openTraining(player, at, f);
      },
    })),
    { text: t("kaw.war.order.more"), icon: `${K}command_baton`, run: () => openSoldier(player, f, back) },
  ];
  return list(player, {
    title: nameOf(me), picture: typeIcon[me.t], body: lines(...portrait(f, slim(player, ways)), "", ...about),
    entries: [...ways, { text: t("kaw.war.back"), run: back }],
  });
}
block("kingdomsatwar:recruitment_table", { onPlayerInteract: ({ player, block: b }) => void (player && openTable(player, b.location)) });

// ------------------------------------------------------------------------------------------------ Söldner
/** Ein Söldner, der auf einen Herrn wartet: wer er ist, was er kostet, anheuern. */
export function openMercenary(player, f, back) {
  if (pictured(player)) return showMercenary(player, f);
  const { me } = f, cost = hirePrice(me.t, me.r, levelOf(me));
  return list(player, {
    title: nameOf(me), body: lines(...portrait(f), "", join("§o§7", t(`soldier.kingdomsatwar.${me.t}.description`), "§r"), "", join(t("gui.kingdomsatwar.mercenaries.wage"), " ", price(cost)), join("§7", t("gui.kingdomsatwar.recruitment.purse", price(purse(player))), "§r")),
    entries: [
      { text: t("gui.kingdomsatwar.mercenaries.hire"), info: price(cost), icon: `${K}silver_coin`, run: () => (report(player, hire(player, f)), undefined) },
      { text: t("kaw.war.back"), run: back ?? (() => undefined) },
    ],
  });
}
export function hire(player, f) {
  if (!f.entity.isValid || !f.me.hall) return "not_here";
  if (dist(player.location, f.entity.location) > 18) return "too_far";
  if (!room(player.id)) return "army_full";
  if (!pay(player, hirePrice(f.me.t, f.me.r, levelOf(f.me)), "hire")) return "not_enough";
  recruit(player, f);
  return "hired";
}
export function openBoard(player, at) {
  if (pictured(player)) return showMercenaries(player, at);
  const men = mercenariesAt(player.dimension, at), village = men.find(f => f.me.guardName)?.me.guardName;
  return list(player, {
    title: village ? t("gui.kingdomsatwar.mercenaries.title.village", village) : t("gui.kingdomsatwar.mercenaries.title"),
    body: lines(t("gui.kingdomsatwar.recruitment.army", armySize(player.id), armyLimit(player.id)), join("§7", men.length ? t("gui.kingdomsatwar.mercenaries.hint") : t("gui.kingdomsatwar.mercenaries.none"), "§r")), cards: true,
    entries: men.map(f => ({ text: nameOf(f.me), info: join(t(`soldier.kingdomsatwar.${f.me.t}.role`), drawn(player) ? "\n" : " – ", price(hirePrice(f.me.t, f.me.r, levelOf(f.me)))), icon: typeIcon[f.me.t], run: () => openMercenary(player, f, () => openBoard(player, at)) })),
  });
}
block("kingdomsatwar:mercenary_board", { onPlayerInteract: ({ player, block: b }) => void (player && openBoard(player, b.location)) });

// ------------------------------------------------------------------------------------------------ Heerschau
/** Alle eigenen Soldaten, auch die fernen. */
export function openArmy(player, back) {
  const men = menOf(player.id).sort((a, b) => TYPE_IDS.indexOf(a.t) - TYPE_IDS.indexOf(b.t) || b.r - a.r || b.x - a.x);
  return list(player, {
    title: t("kaw.war.army"), body: lines(t("gui.kingdomsatwar.recruitment.army", armySize(player.id), armyLimit(player.id)), men.length ? join("§7", t("kaw.war.army.hint"), "§r") : join("§7", t("gui.kingdomsatwar.recruitment.villages_hint"), "§r")),
    entries: [
      men.length && { text: t("kaw.war.army.command"), icon: `${K}command_baton`, run: () => openBaton(player) },
      ...men.map(me => {
        const f = bodyOfMan(me);
        return {
          text: nameOf(me), icon: typeIcon[me.t],
          info: f ? join(bar(life(f) / fullLife(f), "red"), " ", t(`message.kingdomsatwar.soldier_mode.${me.m}`)) : join("§7", t(me.ca ? "kaw.war.army.away" : "kaw.war.army.garrison")),
          run: () => (f ? openSoldier(player, f, () => openArmy(player, back)) : (tell(player, "§7", t(me.ca ? "kaw.war.army.away.hint" : "kaw.war.army.garrison.hint", nameOf(me))), undefined)),
        };
      }),
      back && { text: t("kaw.war.back"), run: back },
    ],
  });
}
extras.push({ text: t("kaw.war.army"), icon: `${V}book_writable`, run: player => openArmy(player, () => openBaton(player)) });
menuEntry({
  order: 40, text: t("kaw.war.army"), icon: `${K}command_baton`, show: player => menOf(player.id).length > 0, faint: () => true, run: player => openArmy(player),
  tile: player => lines(t("kaw.war.army.tile"), `§7${armySize(player.id)}/${armyLimit(player.id)}`), pale: lines(join("§8", t("kaw.war.army.tile")), join("§8", t("kaw.war.army.none"))),
});
