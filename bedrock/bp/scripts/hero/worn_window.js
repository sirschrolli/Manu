// Das Zubehör als einfache Listen (das gezeichnete Fenster: worn_view.js) – elf Plätze, was alles zusammen bringt, anlegen aus dem Gepäck, tauschen, ablegen –
// und was über ein Teil zu sagen ist: Bild, Name, Beschreibung, Herkunft, Werte.
import { list } from "../core/menu.js";
import { itemName, join, lines, t } from "../core/text.js";
import { ACCESSORIES, GARMENTS, SLOTS, STAT_KINDS } from "../data/accessories.js";
import { decimal } from "./format.js";
import { openHero } from "./menu_window.js";
import { equip, kindAt, kindOf, pieces, placesOf, silent, unequip, worn } from "./worn.js";

const ICONS = "textures/kaw/gui/hero/";
export const PLACES = Object.keys(SLOTS).flatMap(placesOf);
/** Farben der Seltenheiten. */
const TONES = { common: "§f", uncommon: "§e", rare: "§b", epic: "§d" };
const short = id => id.replace("kingdomsatwar:", "");
/** (Kleidung hat als Gegenstand zwei Schichten – für Fenster gibt es ein fertiges Bild.) */
export const pieceIcon = id => `textures/kaw/item/${short(id)}${SLOTS[short(id)] ? "_icon" : ""}`;
export const pieceName = (id, style = "") => join(TONES[ACCESSORIES[short(id)]?.rarity ?? "common"], style, itemName(id));

/** Hier heißt es „+1 Herz“, aber „+2 Herzen“. */
const ONE = new Set(["max_health", "block_reach", "safe_fall"]);
/** Ein Wert als Zeile: grün, was hilft, rot, was schadet. */
export function statLine(stat, value) {
  const { format, low } = STAT_KINDS[stat], tone = (value > 0) !== !!low ? "§a" : "§c", key = `accessory.kingdomsatwar.stat.${stat}`;
  if (format === "flag") return join(tone, t(key));
  const shown = format.startsWith("percent") ? value * 100 : stat === "max_health" ? value / 2 : value;
  return join(tone, t(ONE.has(stat) && Math.abs(shown) === 1 ? `${key}.one` : key, join(shown > 0 && !format.endsWith("plain") ? "+" : "", decimal(shown))));
}

/** Woher ein Teil stammt (selbst gefertigt: nichts). */
function origin(name) {
  const { origin: from, world } = ACCESSORIES[name] ?? {};
  if (!from || from === "crafted") return [];
  const key = "accessory.kingdomsatwar";
  return [join("§5", from === "boss" ? t(`${key}.boss.${name}`) : from === "found" ? t(`${key}.found`, t(`${key}.world.${world}`)) : t(`${key}.${from}`))];
}

/** Alles über ein Teil: Beschreibung, Herkunft, Werte. */
export function describe(id) {
  const name = short(id), own = ACCESSORIES[name];
  const text = Array.from({ length: own?.lore ?? GARMENTS[name] ?? 0 }, (_, i) => join(i ? "§b" : "§7", t(`lore.kingdomsatwar.${name}.${i + 1}`)));
  return [...text, ...origin(name), ...Object.entries(own?.stats ?? {}).map(([stat, value]) => statLine(stat, value))];
}

/** Plätze im Inventar mit passenden Teilen: [{ slot, id }]; `kind` grenzt auf eine Art ein. */
export function inBag(player, kind) {
  const bag = player.getComponent("minecraft:inventory").container, out = [];
  for (let slot = 0; slot < bag.size; slot++) {
    const id = bag.getItem(slot)?.typeId, its = kindOf(id);
    if (its && (!kind || its === kind)) out.push({ slot, id, kind: its });
  }
  return out;
}

const back = (text, run) => ({ text: join("§8", text), icon: `${ICONS}lock`, run });
export const kindName = kind => t(`accessory.kingdomsatwar.slot.${kind}`);
/** Knöpfe zum Anlegen, was im Gepäck liegt. */
const choices = (player, found, place, after) => found.map(({ slot, id, kind }) => ({
  text: pieceName(id), info: join("§8", kindName(kind)), icon: pieceIcon(id), run: () => openPiece(player, id, [{ text: join("§2§l", t("kaw.hero.worn.wear")), icon: pieceIcon(id),
    run: () => (equip(player, slot, place), after()) }], after),
}));

/** Ein Teil ansehen, darunter, was man damit tun kann. */
const openPiece = (player, id, actions, after) => list(player, { title: itemName(id), body: lines(...describe(id), ""), picture: pieceIcon(id), entries: [...actions, back(t("kaw.hero.back"), after)] });

/** Was alles zusammen bringt, Zeile für Zeile. */
export function sums(player) {
  const own = worn(player), sum = {}, out = [];
  for (const name of pieces(player)) for (const [stat, value] of Object.entries(ACCESSORIES[name]?.stats ?? {})) sum[stat] = (sum[stat] ?? 0) + value;
  if (silent(player)) out.push(join("§c", t("kaw.hero.worn.silent")));
  const values = Object.entries(STAT_KINDS).filter(([stat]) => Math.abs(sum[stat] ?? 0) > 1e-6).map(([stat]) => statLine(stat, sum[stat]));
  if (values.length) out.push(join("§f", t("gui.kingdomsatwar.accessories.effects"), ":"), ...values);
  const twice = Object.values(own).map(piece => piece.id).some((id, i, all) => all.indexOf(id) !== i);
  out.push(join(twice ? "§e" : "§7", t(`gui.kingdomsatwar.accessories.${twice ? "twice" : "once"}`)));
  return lines(...out);
}

export function openWorn(player, home = openHero) {
  const own = worn(player), found = inBag(player);
  const body = Object.keys(own).length ? sums(player) : join("§7", t("kaw.hero.worn.none"));
  const entries = [];
  if (found.length) entries.push({ text: join("§2§l", t("kaw.hero.worn.from_bag")), info: join("§8", t("kaw.hero.worn.from_bag.n", found.length)), icon: pieceIcon(found[0].id), run: () => openBag(player, home) }, { divider: true });
  for (const place of PLACES) {
    const kind = kindAt(place), piece = own[place];
    entries.push(piece
      ? { text: pieceName(piece.id), info: join("§8", kindName(kind)), icon: pieceIcon(piece.id), run: () => openPlace(player, place, home) }
      : { text: join("§8", kindName(kind)), info: join("§8", t("kaw.hero.worn.empty")), icon: `${ICONS}slot/${kind}`, run: () => openPlace(player, place, home) });
  }
  entries.push(back(t("kaw.hero.back"), home));
  return list(player, { title: t("gui.kingdomsatwar.accessories.title"), body: lines(body, ""), entries });
}

const openBag = (player, home) => list(player, {
  title: t("kaw.hero.worn.from_bag"), entries: [...choices(player, inBag(player), undefined, () => openWorn(player, home)), back(t("kaw.hero.back"), () => openWorn(player, home))],
});

/** Ein Platz: das Teil darauf ablegen oder tauschen – oder eines auswählen, wenn er frei ist. */
function openPlace(player, place, home) {
  const kind = kindAt(place), piece = worn(player)[place], found = inBag(player, kind), again = () => openWorn(player, home);
  if (piece) {
    return openPiece(player, piece.id, [
      ...(kind === "back" ? packActions.map(action => action(player)) : []),
      { text: join("§l", t("kaw.hero.worn.take_off")), icon: `${ICONS}slot/${kind}`, run: () => (unequip(player, place), again()) },
      ...(found.length ? [{ divider: true }, { header: t("kaw.hero.worn.swap") }, ...choices(player, found, place, again)] : []),
    ], again);
  }
  return list(player, { title: kindName(kind), body: join("§7", t(found.length ? "kaw.hero.worn.choose" : "kaw.hero.worn.nothing")), entries: [...choices(player, found, place, again), back(t("kaw.hero.back"), again)] });
}
/** Was der Rucksack hier dazulegt (backpack.js): player => Eintrag. */
export const packActions = [];
export const packAction = fn => void packActions.push(fn);
