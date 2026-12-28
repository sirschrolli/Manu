// Handel gegen Münzen: ein Fenster für alle Händler (Java: economy/citizen/Trading). Preise, Rabatt, Grenze und Pause gelten überall gleich; was
// jemand führt, steht in data/town_trades.js.
//
//   openTrade(player, trader, {
//     kind: "archaeologist", variant: 0,         welche Zeile von TRADERS – oder `offers`: eine eigene Liste aus `offer(zeile)`
//     title, about,                              Name des Händlers und eine Zeile darunter (Rohtexte)
//     who, job, remark,                          im gezeichneten Fenster: nur der Name, rechts oben der Beruf; `remark` steht nur über der Liste (gezeichnet sagt es der Hinweis am Angebot: `hint`)
//     woman: false,                              wessen Stimme man hört; keine menschliche: voices: { open, yes, no } (Klänge)
//     make: async ({ player, trader, offer }) => …      Waren, die erst beim Handel entstehen (`offer.special`: Karten, Rezepte, Söldner): der Stapel,
//                                                `true` (schon erledigt) oder nichts – dann kostet es auch nichts; { no: Text } sagt dazu, warum nicht
//     alike: id => [id, …],                      Kennungen, die er für dieselbe Ware nimmt      free: true      alles umsonst
//     extra: () => [{ text, icon, run }],        Zeilen ganz oben (danach geht das Fenster wieder auf, wenn `run` etwas zurückgibt)
//     stock: (player, offer) => n, take: (player, offer, n) => …       wo die Ware nicht einfach im Inventar liegt (Fische im Beutel)
//     voices: { ambient (auch: open), yes, no },  eigene Stimmen (Vampire, Meervolk); was fehlt, bleibt still
//   })
// `offers` darf auch eine Funktion sein (sie wird vor jedem Fenster gefragt); ein Angebot darf `name` und `icon` selbst nennen.
//
// Der Rabatt kommt vom Ansehen (`ask("reputation")`), vom Feilschen (`stat(player, "haggle")`) und von `answer("trade_discount", ({ player, trader }) =>
// Prozent)`. Nach jedem Handel: `traded { player, trader, kind, offer, times }`, dazu Ansehen und die Strichliste „trade“.
import { ItemStack, world } from "@minecraft/server";
import { OFFERS as OFFER_ROWS } from "../data/boards.js";
import { OFFERS, TRADERS } from "../data/town_trades.js";
import { board, coins, pictured, portrait } from "./board.js";
import { canPose, pose } from "./body.js";
import { ask, emit } from "./bus.js";
import { COINS, canAfford, charge, count, give, hand, pay, price, take, total } from "./coins.js";
import { sound } from "./fx.js";
import { iconOf, nameOf } from "./icons.js";
import { form, list } from "./menu.js";
import { stat } from "./stats.js";
import { actionbar, join, lines, t, tell } from "./text.js";
import { later, report } from "./time.js";
import { dist } from "./vec.js";
import { worldOption } from "./world_options.js";

/** So oft handelt einer, ehe er eine Pause macht, und wie lange sie dauert (Minuten, echte Zeit). */
const limit = worldOption("tradesBeforePause", { order: 20, value: 16, choices: [4, 8, 16, 32, 64, 128, 256, 1000] });
const minutesShut = worldOption("tradePauseMinutes", { order: 30, value: 180, choices: [0, 5, 15, 30, 60, 120, 180, 360, 720, 1440, 10080] });
const pause = () => minutesShut() * 60000;
/** Härte: Kaufen teurer, Verkaufen schlechter, Karten noch einmal doppelt. */
const BUY = 1.5, SELL = 0.7, MAP = 2, REACH = 8, STATE = "kaw:trades";
const RANKS = [[1000, 30], [650, 20], [350, 15], [150, 10], [50, 5]];

/** Eine Zeile der Tabelle als Angebot: { give, pay, get, earn, special } – `give`/`get`: [Kennung, Anzahl, Besonderes]. */
export const offer = ([given, coins, got, earned, special]) => ({ give: given ?? undefined, pay: coins, get: got ?? undefined, earn: earned, special });
export const offersOf = (kind, variant = 0) => {
  const rows = TRADERS[kind] ?? [];
  return (rows[variant % rows.length] ?? []).map(i => offer(OFFERS[i]));
};

// ------------------------------------------------------------------------------------------------ Preise
export function discount(player, trader) {
  const points = ask("reputation", { player }, 0);
  return (RANKS.find(([from]) => points >= from)?.[1] ?? 0) + Math.floor(stat(player, "haggle") * 100 + 1e-6) + ask("trade_discount", { player, trader }, 0);
}
export const buyPrice = (base, percent, map = false) => (base <= 0 ? 0 : Math.max(1, Math.round((base * BUY * (map ? MAP : 1) * (100 - percent)) / 100)));
export const sellPrice = (base, percent) => (base <= 0 ? 0 : Math.max(1, Math.round((base * SELL * (100 + Math.floor(percent / 2))) / 100)));
const priced = (found, percent, free) => ({ ...found, pay: free ? 0 : buyPrice(found.pay, percent, found.special?.endsWith("_map")), earn: sellPrice(found.earn, percent) });

// ------------------------------------------------------------------------------------------------ Pause
export function shop(trader) {
  let state = { n: 0, until: 0 };
  try {
    state = JSON.parse(trader.getDynamicProperty(STATE) ?? "null") ?? state;
  } catch { /* neu anfangen */ }
  if (state.until && Date.now() >= state.until) state = { n: 0, until: 0 };
  // (setzt jemand die Grenze herab, macht er nach dem nächsten Handel zu)
  return { left: state.until ? 0 : Math.max(1, limit() - state.n), wait: state.until ? state.until - Date.now() : 0, n: state.n };
}
function record(trader, times) {
  const n = shop(trader).n + times, full = n >= limit();
  trader.setDynamicProperty(STATE, JSON.stringify({ n, until: full ? Date.now() + pause() : 0 }));
  return full;
}
const span = ms => {
  const minutes = Math.max(1, Math.ceil(ms / 60000)), hours = Math.floor(minutes / 60);
  return hours ? join(t("gui.kingdomsatwar.trade.hours", hours), minutes % 60 ? join(" ", t("gui.kingdomsatwar.trade.minutes", minutes % 60)) : "") : t("gui.kingdomsatwar.trade.minutes", minutes);
};

// ------------------------------------------------------------------------------------------------ Waren
const CURSES = { binding_curse: "binding", vanishing_curse: "vanishing" };
/** Der Stapel zu einem Eintrag der Tabelle; Besonderes, das nur ein Thema kennt, liefert `answer("trade_goods", ({ id, amount, more }) => Stapel)`. */
export function goods([id, amount, more]) {
  const own = more && ask("trade_goods", { id, amount, more });
  if (own) return own;
  if (more?.l) {
    const table = world.getLootTableManager().getLootTable(`kingdomsatwar/trade/${more.l}`);
    const stack = table && world.getLootTableManager().generateLootFromTable(table)?.[0];
    if (!stack) return void report("Handel", `keine Beutetabelle ${more.l}`);
    stack.amount = Math.min(amount, stack.maxAmount);
    return stack;
  }
  const stack = new ItemStack(id, 1);
  stack.amount = Math.min(amount, stack.maxAmount);
  for (const [name, level] of Object.entries(more?.e ?? {})) {
    try {
      stack.getComponent("minecraft:enchantable")?.addEnchantment({ type: CURSES[name] ?? name, level });
    } catch (error) {
      report("Handel", `${id} ${name}: ${error}`);
    }
  }
  if (more?.c !== undefined && stack.hasComponent("minecraft:dyeable")) {
    stack.getComponent("minecraft:dyeable").color = { red: ((more.c >> 16) & 255) / 255, green: ((more.c >> 8) & 255) / 255, blue: (more.c & 255) / 255 };
  }
  return stack;
}
/** Besonderes benennt, wer es kennt: `answer("trade_label", ({ id, more }) => Text)` (Verzauberungen, Tränke, Rezepte). */
export const label = ([id, , more]) => (more && ask("trade_label", { id, more })) ?? (more?.n ? t(more.n) : nameOf(more?.l && !id.startsWith("kingdomsatwar:") ? goods([id, 1, more])?.localizationKey ?? id : id));
export const picture = ([id, , more]) => (id === "minecraft:filled_map" ? "textures/items/map_filled" : iconOf(more?.i ? `minecraft:${more.i}` : id));

// ------------------------------------------------------------------------------------------------ Fenster
const voice = (trader, { woman, voices }, word) => {
  const id = voices ? voices[word] ?? (word === "ambient" ? voices.open : undefined) : `entity.human_${woman ? "female" : "male"}.${word}`;
  if (id) sound(trader.dimension, id, trader.location, { volume: 0.6, pitch: 0.94 + Math.random() * 0.12 });
};

/** Wer die Haltungen dafür hat (Umbrer, Meerjungfrauen), hält seine Ware hin, solange das Fenster offen ist, und schüttelt zwei Sekunden lang den Kopf, wenn nichts daraus wird. */
export const present = (trader, on) => void (trader.isValid && canPose(trader, "show") && pose(trader, "show", on));
export function refuse(trader) {
  if (!trader.isValid || !canPose(trader, "sulk")) return;
  pose(trader, "sulk", true);
  later(40, () => trader.isValid && pose(trader, "sulk", false), "Kopfschütteln");
}

/** Öffnet das Handelsfenster; es kommt nach jedem Handel wieder, bis der Spieler es schließt. */
export async function openTrade(player, trader, options) {
  voice(trader, options, "ambient");
  present(trader, true);
  if (shop(trader).wait) refuse(trader);
  try {
    return await windows(player, trader, options);
  } finally {
    present(trader, false);
  }
}
async function windows(player, trader, options) {
  const { kind, variant = 0, title, about = options.remark } = options, state = { at: 0, note: options.about && { good: true, text: options.about } };
  for (;;) {
    if (!player.isValid || !trader.isValid) return;
    const offers = typeof options.offers === "function" ? options.offers() : options.offers ?? offersOf(kind, variant);
    const { left, wait } = shop(trader), free = options.free ?? ask("trade_free", { player, trader }, false), percent = free ? 0 : discount(player, trader);
    if (pictured(player)) {
      if (!await stall(player, trader, options, { offers, left, wait, free, percent }, state)) return;
      continue;
    }
    const head = [...(about ? [join("§7", about)] : [])];
    if (wait) head.push(join("§c", t("gui.kingdomsatwar.trade.closed")), join("§7", t("gui.kingdomsatwar.trade.opens_in", span(wait))));
    else {
      head.push(join("§7", t("gui.kingdomsatwar.trade.left", left)), join("§8", t("gui.kingdomsatwar.trade.pause_hint", span(pause()))));
      if (free) head.push(join("§6", t("gui.kingdomsatwar.trade.free")));
      else if (percent) head.push(join("§2", t("gui.kingdomsatwar.trade.discount", percent)));
      head.push(join("§7", t("kaw.trade.purse"), " ", price(total(player))));
    }
    const rows = wait ? [] : offers.flatMap(found => row(player, trader, options, priced(found, percent, free), left));
    const again = await list(player, { title, body: lines(...head), entries: [...(options.extra?.() ?? []), ...rows, { text: t("kaw.trade.bye"), run: () => false }] });
    if (!again) return;
  }
}

const alike = (options, id) => options.alike?.(id) ?? [id];
const stock = (player, options, found) => options.stock?.(player, found) ?? alike(options, found.give[0]).reduce((sum, other) => sum + count(player, other), 0);
/** Worum es bei einem Angebot geht: die Ware, wie sie heißt, wie viel es ist, und was sie besonders macht (Verzauberungen). */
function wareOf(found) {
  const thing = found.give ?? found.get, [, amount, more] = thing, magic = !found.name && more && ask("trade_magic", { more });
  const name = found.name ?? (magic ? nameOf(thing[0]) : label(thing));
  return { thing, amount, name, what: amount > 1 ? join(`${amount} × `, name) : name, under: magic || found.note, icon: found.icon ?? picture(thing) };
}
/** So oft geht es auf einmal: so viel, wie er dafür hat, und nicht mehr, als der Händler bis zur Pause noch mitmacht. */
const most = (player, options, found, left) => (found.special ? 1
  : Math.min(left, found.give ? Math.floor(stock(player, options, found) / found.give[1]) : found.pay ? Math.floor(total(player) / found.pay) : left));

/** Das Fenster, wie es in Java aussieht (gemalt in tools/kaw/boards.py): links je Zeile, was man gibt und was man dafür bekommt, ein Klick ist ein Handel, das „×“ dahinter fragt, wie oft;
 *  rechts Börse, Geduld des Händlers und Ansehen. Gibt zurück, ob es noch einmal aufgehen soll. */
function stall(player, trader, options, { offers, left, wait, free, percent }, state) {
  const pages = Math.max(1, Math.ceil(offers.length / OFFER_ROWS)), at = Math.min(state.at, pages - 1), slots = {}, quick = ["davor", "danach"];
  const again = more => Object.assign(state, { at, note: undefined, ...more });
  offers.slice(at * OFFER_ROWS, (at + 1) * OFFER_ROWS).forEach((raw, i) => {
    const found = priced(raw, percent, free), { amount, name, what, under, icon } = wareOf(found), have = found.give && stock(player, options, found);
    const able = !found.lack && (found.give ? have >= amount : canAfford(player, found.pay)), red = able ? "" : "§4", sell = found.give && { text: join(red, what), icon };
    const act = many => async () => again({ note: await deal(player, trader, options, found, left, { many, inside: true }) });
    Object.assign(slots, {
      [`gibt${i}`]: sell || { text: "" }, [`zahlt${i}`]: !sell && (found.pay ? coins(found.pay, red) : join("§2", t("gui.kingdomsatwar.town.free"))),
      [`nimmt${i}`]: !sell && { text: what, icon }, [`bringt${i}`]: sell && coins(found.earn),
      [`tausch${i}`]: { run: wait ? undefined : act(false), text: lines(join("§6", name), under && join("§7", under), found.hint, sell && join("§7", t("kaw.trade.have", have)),
        !able && join("§c", found.lack ?? t(`gui.kingdomsatwar.trade.missing_${sell ? "items" : "coins"}`))) },
      [`viel${i}`]: !wait && most(player, options, found, left) > 1 && { text: t("kaw.trade.times"), run: act(true) },
    });
    quick.push(`tausch${i}`);
  });
  const more = (options.extra?.() ?? []).slice(0, 2).map(({ text, run }, i) => [`mehr${i}`, { text, run }]);
  return board(player, "handel", {
    title: options.who ?? options.title, quick, again: () => openTrade(player, trader, options),
    slots: {
      kopfbild: { text: "", icon: portrait(trader) }, beruf: options.job, meldung: state.note && { text: state.note.text, look: state.note.good ? 0 : 4 }, ...slots, ...Object.fromEntries(more),
      zu: wait > 0 && lines(join("§l§4", t("gui.kingdomsatwar.trade.closed"), "§r"), "", t("gui.kingdomsatwar.trade.opens_in", span(wait))),
      ...(pages > 1 ? { davor: at > 0 && { run: () => again({ at: at - 1 }) }, blatt: `${at + 1} / ${pages}`, danach: at < pages - 1 && { run: () => again({ at: at + 1 }) } } : {}),
      boerse: join("§l", t("gui.kingdomsatwar.town.purse")), ...Object.fromEntries(COINS.map(({ item }, i) => [`geld${2 - i}`, `§r${count(player, item)}`])),
      rest: t("gui.kingdomsatwar.trade.left", left), rest_balken: { bar: ["kupfer", left / limit()] }, pause: join("§o", t("gui.kingdomsatwar.trade.pause_hint", span(pause()))),
      ansehen: join("§l", ask("standing", { player }, "")), frei: free && t("gui.kingdomsatwar.trade.free"), rabatt: !free && t("gui.kingdomsatwar.trade.discount", percent),
    },
  });
}

function row(player, trader, options, found, left) {
  // ein Knopf hat Platz für zwei Zeilen: Verzauberungen stehen darunter
  const selling = !!found.give, { amount, what, under, icon } = wareOf(found);
  let info;
  if (selling) {
    const have = stock(player, options, found);
    info = join(have >= amount ? "§2" : "§8", price(found.earn), "§8 · ", t("kaw.trade.have", have));
  } else info = charge(found.pay, canAfford(player, found.pay) ? undefined : "§4");             // rot: dafür reicht der Beutel nicht
  return [{ text: selling ? join(t("kaw.trade.sell"), " ", what) : what, info, icon, run: () => deal(player, trader, options, found, left).then(() => true) }, under && { text: join("§7", under) }];
}

/** Warum es nicht geht – oder nichts, wenn es geht. */
function refusal(player, trader, options, found, times) {
  if (!trader.isValid || dist(player.location, trader.location) > REACH) return "too_far";
  if (shop(trader).wait) return "closed";
  if (found.give && stock(player, options, found) < found.give[1] * times) return "missing_items";
  return canAfford(player, found.pay * times) ? undefined : "missing_coins";
}

/** Ein Handel. `many`: fragt vorher, wie oft; `inside`: Warum nichts daraus wurde, soll im Fenster stehen (dann kommt es als { good, text } zurück, sonst steht es über der Schnellleiste). */
async function deal(player, trader, options, found, left, { many = true, inside = false } = {}) {
  let times = 1;
  // mehr davon auf einmal: ein Schieber, statt oft zu tippen
  const max = many ? most(player, options, found, left) : 1;
  if (max > 1) {
    const thing = found.give ?? found.get;
    const answer = await form(player, { title: found.name ?? label(thing), fields: [{ type: "slider", label: join(t("kaw.trade.times"), " (", thing[1] > 1 ? `${thing[1]} × ` : "", price(found.give ? found.earn : found.pay), ")"), min: 1, max, value: 1 }], submit: t(found.give ? "kaw.trade.sell.do" : "kaw.trade.buy.do") });
    if (!answer) return undefined;
    // (inzwischen kann ein anderer bei ihm gehandelt haben: Mehr, als er bis zur Pause noch gibt, gibt er auch hier nicht)
    times = Math.min(Math.round(answer[0]), shop(trader).left);
  }
  const refused = text => {
    voice(trader, options, "no");
    refuse(trader);
    if (inside) return text && { good: false, text };
    return text && void actionbar(player, "§c", text);
  };
  let no = refusal(player, trader, options, found, times), made;
  if (!no && found.special) {
    made = await options.make?.({ player, trader, offer: found });
    if (!made || made.no) return refused(made?.no);
    no = refusal(player, trader, options, found, times);
  }
  if (no) return refused(t(`message.kingdomsatwar.trade.${no}`));
  if (found.give) {
    let rest = found.give[1] * times;
    if (options.take && options.stock?.(player, found) !== undefined) options.take(player, found, rest);
    else for (const id of alike(options, found.give[0])) rest -= rest > 0 ? take(player, id, rest) : 0;
  }
  pay(player, found.pay * times, "trade");
  if (made instanceof ItemStack) hand(player, made);
  else if (!made && found.get) for (let i = 0; i < times; i++) hand(player, goods(found.get));
  give(player, found.earn * times, "trade");
  const closing = record(trader, times);
  voice(trader, options, "yes");
  sound(trader.dimension, "minecraft:block.chain.hit", player.location, { volume: 0.5, pitch: 1.7 });
  emit("reputation", { player, amount: times, reason: "trade" });
  emit("feat", { player, id: "trade", amount: times });
  emit("traded", { player, trader, kind: options.kind, offer: found, times });
  if (closing && minutesShut()) tell(player, "§6", t("message.kingdomsatwar.trade.closing", options.title, minutesShut()));
}
