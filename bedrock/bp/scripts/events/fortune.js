// Die Wahrsagerin (wie Tarot, FortuneTellerEntity und CrystalBallBlock der Java-Mod): In ihrem Zelt legt sie einmal am Tag für drei Silbermünzen drei
// Karten verdeckt aus. Wer eine zieht, den begleitet sie bis zum Morgen – sieben Segen, fünf Flüche –, und er behält sie als Andenken. Verletzen lässt sie
// sich nicht: Wer sie schlägt, den trifft ihr Fluch. In die Kristallkugel darf jeder schauen.
//
//   ask("tarot", { player })  ->  die Karte, die er heute gezogen hat („star“), oder nichts
import { ItemStack, world } from "@minecraft/server";
import { TAROT } from "../data/events.js";
import { CLOTH, PAGES } from "../data/windows.js";
import { pose } from "../core/body.js";
import { answer, emit } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { block } from "../core/components.js";
import { canAfford, hand, pay, price } from "../core/coins.js";
import { addLuck, apply, define, level } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { drawn as painted, grid, list, slipped } from "../core/menu.js";
import { mark, preload } from "../core/screen.js";
import { stat } from "../core/stats.js";
import { playerBook } from "../core/store.js";
import { tappable } from "../core/tap.js";
import { actionbar, join, lines, t, tell } from "../core/text.js";
import { guard, later } from "../core/time.js";
import { chance, dist, pick, randInt } from "../core/vec.js";
import { walkTo } from "../core/walk.js";
import { DAY, day, time } from "./clock.js";
import { feat } from "./frame.js";
import { tint } from "./words.js";

export const TELLER = "kingdomsatwar:fortune_teller", PRICE = 27;
const REACH = 8, SHORTEST = 2400, READING = 70, CURSED = 2400, MAGICIAN_XP = 30;
const LOOKS = ["zora", "morgana", "sibylla"], ROMAN = ["I", "II", "III"];
const CURSES = ["hanged_man", "death", "devil", "tower", "moon"];
const cards = new Map(TAROT.map(card => [card.id, card]));
const book = playerBook("kaw:tarot", () => ({ day: -1, card: null }));
answer("tarot", ({ player }) => (book.of(player).day === day() ? book.of(player).card : undefined));

// Pech ist in Bedrock unbekannt: eine eigene Wirkung, die vom Glück abgeht
define("unluck", { harmful: true });
addLuck(player => -level(player, "unluck"));

// ------------------------------------------------------------------------------------------- Sie selbst
/** Wesen -> { client, until: bis wann sie die Karte hochhält, cursed: seit wann sie ruht } (Ticks der Karte zählen in `left`) */
const minds = new Map();
const mind = entity => {
  if (!minds.has(entity.id)) minds.set(entity.id, { left: 0, rest: 0, client: undefined });
  return minds.get(entity.id);
};
const HOME = "kaw:home";
export const nameOf = teller => t(`entity.kingdomsatwar.fortune_teller.${LOOKS[teller.getProperty("kingdomsatwar:look") ?? 0]}`);
const voice = (teller, line, volume = 0.7, pitch = 1) => sound(teller.dimension, `entity.human_female.${line}`, teller.location, { volume, pitch: pitch * (1 + Math.random() * 0.08) });
const holds = (teller, item) => teller.runCommand(`replaceitem entity @s slot.weapon.mainhand 0 ${item ?? "air"}`);

kind(TELLER, {
  every: 10,
  spawn(entity) {
    entity.setProperty("kingdomsatwar:look", randInt(0, LOOKS.length - 1));
    entity.setDynamicProperty(HOME, { ...entity.location });
  },
  tick(entity) {
    const own = mind(entity), near = entity.dimension.getPlayers({ location: entity.location, maxDistance: 16, closest: 1 })[0];
    if (own.rest > 0) own.rest -= 10;
    if (own.left > 0 && (own.left -= 10) <= 0) {
      pose(entity, "reading", false);
      holds(entity);
      own.client = undefined;
    }
    if (!near) return;
    if (own.client?.isValid) entity.lookAt(own.client.getHeadLocation());
    // ein leiser Zauber um sie: Zeichen schweben zu ihren Händen
    const { x, y, z } = entity.location;
    if (chance(own.left > 0 ? 1 : 0.6)) particle(entity.dimension, "enchant", { x, y: y + 1.7, z }, { count: own.left > 0 ? 4 : 1, spread: { x: 0.5, y: 0.3, z: 0.5 }, speed: 0.3 });
    // wer sie fortschiebt: Sie kehrt an ihren Platz zurück
    const home = entity.getDynamicProperty(HOME);
    if (home && dist(home, entity.location) > 1.2) walkTo(entity, home, { reach: 0.5 });
  },
});
tappable(TELLER, (entity, player) => openTarot(player, entity));
world.afterEvents.entityRemove.subscribe(({ removedEntityId, typeId }) => typeId === TELLER && minds.delete(removedEntityId));

// ------------------------------------------------------------------------------------------- Die Lesung
/** Wie viele Ticks noch bis zum nächsten Morgen (mindestens zwei Minuten). */
export const untilDawn = () => Math.max(SHORTEST, DAY - time());
/** Warum sie ihm heute keine Karten legt (Schlüssel) – oder nichts. */
const refuses = player => (book.of(player).day === day() ? "again" : canAfford(player, PRICE) ? undefined : "price");

export function openTarot(player, teller) {
  teller.lookAt(player.getHeadLocation());
  const no = refuses(player);
  if (no) {
    actionbar(player, "§d", t(`message.kingdomsatwar.tarot.${no}`, nameOf(teller)));
    voice(teller, "no");
    return undefined;
  }
  voice(teller, "yes");
  const title = t("gui.kingdomsatwar.tarot.title", nameOf(teller)), cost = t("gui.kingdomsatwar.tarot.price", price(PRICE)), choose = t("gui.kingdomsatwar.tarot.choose");
  if (painted(player)) {
    const cells = ROMAN.map((number, slot) => ({ text: number, run() {
      const card = draw(player, teller, undefined, slot);
      return card && spread(player, title, cost, card, slot);
    } }));
    Object.assign(cells, { [CLOTH.price]: { text: cost }, [CLOTH.choose]: { text: choose }, length: CLOTH.count });
    return grid(player, { page: PAGES.tarot, title, cells });
  }
  return list(player, {
    title, body: lines(cost, "", choose),
    cards: true, entries: ROMAN.map(number => ({ text: join("§5§l", number), icon: "textures/kaw/gui/tarot/back_icon", card: "textures/kaw/gui/karten/tarot", bare: true, run: () => draw(player, teller) })),
  });
}

const roman = number => [["X", 10], ["IX", 9], ["V", 5], ["IV", 4], ["I", 1]].reduce(([text, left], [sign, worth]) => [text + sign.repeat(Math.floor(left / worth)), left % worth], ["", number])[0];
/** Etwas heller: So steht der Name der Karte in ihrer Farbe auf dem dunklen Samt. */
const bright = color => [16, 8, 0].reduce((sum, bits) => { const part = color >> bits & 255; return sum | part + (255 - part >> 2) << bits; }, 0);
/** Auf dem Tuch (tools/kaw/tarot_ui.py) liegt sie nun offen, darunter steht, was sie sagt; die beiden anderen dunkeln ab. Ein Klick irgendwohin schließt es, wie in Java. */
function spread(player, title, cost, card, slot) {
  const own = `tarot.kingdomsatwar.${card.id}`, cells = [0, 1, 2].map(i => (i === slot ? { ready: "§c§1", icon: `textures/kaw/gui/tarot/${card.id}` } : { ready: "§c§2" }));
  Object.assign(cells, {
    [CLOTH.glows + slot]: { icon: `textures/kaw/gui/fenster/tarot_schein_${card.id}` }, [CLOTH.price]: { text: cost },
    [CLOTH.name]: { text: join(`${tint(bright(card.color))}§l${roman(card.number)} · `, t(own)) }, [CLOTH.prophecy]: { text: join("§o", t(`${own}.prophecy`)) },
    [CLOTH.effect]: { text: join(card.blessing ? "§e" : "§c", t(`${own}.effect`)) }, [CLOTH.close]: { text: t("gui.kingdomsatwar.tarot.close"), run: () => undefined }, length: CLOTH.count,
  });
  return grid(player, { page: PAGES.tarot, title, cells });
}

/** Er zieht: bezahlen, wenden, wirken lassen, das Andenken geben. Gibt die Karte zurück (nichts, wenn es nicht ging). `card`: nur für Proben; `slot`: Sie liegt offen auf dem Tuch. */
export function draw(player, teller, card, slot) {
  if (!teller.isValid || !alive(player) || dist(teller.location, player.location) > REACH || refuses(player) || !pay(player, PRICE, "tarot")) return undefined;
  let drawn = card ? cards.get(card) : pick(TAROT);
  // Segensglück (Talent): Mitunter legt die Hand den Fluch zurück und zieht noch einmal
  if (!card && !drawn.blessing && chance(stat(player, "redraw"))) drawn = pick(TAROT);
  Object.assign(book.of(player), { day: day(), card: drawn.id });
  book.touch(player);
  hand(player, new ItemStack(`kingdomsatwar:tarot_${drawn.id}`));
  reveal(player, drawn, slot !== undefined);
  const own = mind(teller), { x, y, z } = teller.location;
  Object.assign(own, { left: READING, client: player });
  holds(teller, `kingdomsatwar:tarot_${drawn.id}`);
  pose(teller, "reading", true);
  particle(teller.dimension, "witch", { x, y: y + 1.6, z }, { count: 12, spread: 0.4, speed: 0.02 });
  feat(player, "adventure/tarot");
  feat(player, "adventure/full_deck", drawn.id);
  if (!drawn.blessing) feat(player, "adventure/cursed_card");
  return drawn;
}

/** Die Karte wendet sich – auf dem Tuch (`laid`), sonst groß im Bild –, dann wirkt sie. */
function reveal(player, card, laid) {
  const { dimension } = player, name = t(`tarot.kingdomsatwar.${card.id}`);
  if (!laid) mark(player, "kaw:evT", "back");
  preload(player, `textures/kaw/gui/tarot/${card.id}`);
  sound(dimension, "BOOK_PAGE_TURN", player.location, { volume: 0.8, pitch: 0.9 });
  later(14, () => {
    if (!player.isValid) return;
    const at = player.location;
    if (card.effect) apply(player, card.effect, untilDawn(), 0, { quiet: true });
    else {
      player.addExperience(MAGICIAN_XP);
      emit("xp_given", { player, amount: MAGICIAN_XP });
    }
    if (!laid) {
      mark(player, "kaw:evT", card.id);
      actionbar(player, card.blessing ? "§6" : "§c", "§l", name, "§r", card.blessing ? "§6" : "§c", " – ", t(`tarot.kingdomsatwar.${card.id}.effect`));
      tell(player, card.blessing ? "§6" : "§c", name, "§7§o – ", t(`tarot.kingdomsatwar.${card.id}.prophecy`));
    }
    if (card.blessing) {
      sound(dimension, "AMETHYST_BLOCK_CHIME", at, { volume: 1.6, pitch: 1.2 });
      sound(dimension, "PLAYER_LEVELUP", at, { volume: 0.35, pitch: 1.4 });
    } else sound(dimension, "ELDER_GUARDIAN_CURSE", at, { volume: 0.35, pitch: 1.3 });
    particle(dimension, "enchant", { ...at, y: at.y + 1.2 }, { count: 30, spread: { x: 0.5, y: 0.6, z: 0.5 }, speed: 0.6 });
  }, "Tarot");
  if (!laid) later(100, () => player.isValid && mark(player, "kaw:evT", "aus"), "Tarot");
}

// ------------------------------------------------------------------------------------------- Ihr Fluch
/** Wer sie schlägt: eine der fünf dunklen Karten, zwei Minuten lang. */
export function curse(teller, player) {
  const own = mind(teller);
  if (own.rest > 0 || player.getGameMode() === "Creative" || !alive(player)) return undefined;
  own.rest = 40;
  const card = cards.get(pick(CURSES)), at = player.location;
  apply(player, card.effect, CURSED, 0, { quiet: true });
  actionbar(player, "§5", t("message.kingdomsatwar.tarot.curse", nameOf(teller), t(`tarot.kingdomsatwar.${card.id}`)));
  teller.lookAt(player.getHeadLocation());
  voice(teller, "no", 0.9, 0.85);
  sound(player.dimension, "ELDER_GUARDIAN_CURSE", at, { volume: 0.3, pitch: 1.4 });
  particle(player.dimension, "witch", { ...at, y: at.y + 1 }, { count: 20, spread: { x: 0.4, y: 0.6, z: 0.4 }, speed: 0.05 });
  return card;
}
const struck = guard("Wahrsagerin", (target, source) => target?.isValid && target.typeId === TELLER && source?.isValid && source.typeId === "minecraft:player" && curse(target, source));
// (nicht für den zweiten Klick auf ihre Karten, der sie trifft, weil das Fenster schon zu ist: town/slip.js)
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity, hitEntity }) => hitEntity?.isValid && hitEntity.typeId === TELLER && !slipped(damagingEntity) && struck(hitEntity, damagingEntity));
world.afterEvents.projectileHitEntity.subscribe(event => struck(event.getEntityHit()?.entity, event.source));

// ------------------------------------------------------------------------------------------- Die Kristallkugel
const VISIONS = 10;
block("kingdomsatwar:crystal_ball", {
  /** Hineinschauen: ein Bild aus dem Nebel. */
  onPlayerInteract({ player, block: ball, dimension }) {
    if (!player) return;
    const at = ball.center();
    actionbar(player, "§d§o", t(`message.kingdomsatwar.crystal_ball.${randInt(0, VISIONS - 1)}`));
    sound(dimension, "AMETHYST_BLOCK_RESONATE", at, { volume: 1, pitch: 0.8 + Math.random() * 0.4 });
    particle(dimension, "witch", { ...at, y: at.y + 0.05 }, { count: 10, spread: 0.18, speed: 0.02 });
  },
  /** Im Glas wirbelt der Nebel, hin und wieder klingt die Kugel leise. */
  onTick({ block: ball, dimension }) {
    const at = ball.center();
    if (!dimension.getPlayers({ location: at, maxDistance: 16, closest: 1 }).length) return;
    particle(dimension, chance(0.75) ? "enchant" : "witch", { ...at, y: at.y + 0.05 }, { count: 1, spread: 0.2, speed: 0.1 });
    if (chance(0.12)) sound(dimension, "AMETHYST_BLOCK_CHIME", at, { volume: 0.5, pitch: 0.6 + Math.random() * 0.5 });
  },
});
