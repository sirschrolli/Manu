// Das Fenster des Schneidertischs wie in Java (client/tailoring/TailorTableScreen): links Kleidungsstück und Banner, in der Mitte das Tuch mit seinem Wappen, rechts das fertige Stück. Daneben
// steht, was Java dem Banner ansieht und Bedrock keinem Script verrät: Man sucht sich das Zeichen dort aus. Gemalt in tools/kaw/boards_craft.py; gefärbt und bestickt wird in tailor.js.
import { ART, board } from "../core/board.js";
import { iconOf } from "../core/icons.js";
import { join, lines, t } from "../core/text.js";
import { COATS, MARKS, TINTS } from "../data/crests.js";
import { CREST } from "../items/outfit.js";
import { shortName } from "../war/realm/realms.js";
import { creative, nameOf } from "./bag.js";
import { colorName, dyeItem, DYES } from "./dyes.js";
import { belongings, place, satchel } from "./satchel.js";
import { bannerColors, coatsCarried, crestLine, crestNumber, crestOf, fashion, GARMENTS, HOOD, LOST, realmsOf } from "./tailor.js";

/** So nennt Minecraft seine Banner. */
const BANNER = { light_gray: "silver", light_blue: "lightBlue" };
const bannerName = color => t(`item.banner.${BANNER[color] ?? color}.name`), kindOf = stack => stack.typeId.slice(14);
/** Das Bild eines Kleidungsstücks in dieser Farbe (ohne Angabe: ungefärbt). */
const garment = (stack, color = stack.getDynamicProperty("kaw:color")) => `textures/kaw/item/${kindOf(stack)}_${DYES[color] === undefined ? "icon" : color}`;
/** Was in der Mitte auf dem Tuch zu sehen ist: Zeichen und Bord. */
function pictures(crest) {
  if (!crest) return {};
  const { coat, mark, tint, border } = crestOf(crest);
  return coat ? { zeichen: { icon: `${ART}tuch/ganz_${coat}` } } : { zeichen: { icon: `${ART}tuch/${mark}_${TINTS[tint]}` }, ...(border && mark !== "border" ? { bord: { icon: `${ART}tuch/border_${TINTS[tint]}` } } : {}) };
}
const about = stack => lines(nameOf(stack.typeId), ...(stack.getDynamicProperty("kaw:color") ? [join("§7", colorName(stack.getDynamicProperty("kaw:color")))] : []), ...(stack.getDynamicProperty(CREST) ? [crestLine(stack.getDynamicProperty(CREST))] : []));

/** `state`: piece – der Platz des Kleidungsstücks, from – die Vorlage ({ kind: "banner" | "coat" | "dye", color, coat }), mark, tint, border – das gewählte Zeichen, arms – das ganze Wappen eines
 *  Reichs ringsum, note – was eben geschah. */
export function showTailor(player, block, state = {}) {
  const again = (more = {}) => showTailor(player, block, { ...state, note: undefined, ...more }), have = new Map();
  for (const { stack } of belongings(player, stack => /^minecraft:\w+_dye$/.test(stack.typeId))) have.set(stack.typeId.slice(10, -4), (have.get(stack.typeId.slice(10, -4)) ?? 0) + stack.amount);
  if (creative(player)) for (const color of Object.keys(DYES)) if (!have.has(color)) have.set(color, 1);
  const garments = belongings(player, stack => GARMENTS.includes(stack.typeId)), piece = garments.find(({ key }) => key === state.piece), hood = piece?.stack.typeId === HOOD;
  const templates = [
    ...bannerColors(player).map(color => ({ kind: "banner", color, icon: `${ART}tuch/banner_${color}`, tip: bannerName(color) })),
    ...[...coatsCarried(player)].flatMap(([color, coats]) => coats.map(coat => ({ kind: "coat", color, coat, icon: `textures/kaw/gui/arms/${coat}`, tip: crestLine(crestNumber(coat)) }))),
    ...[...have].filter(([color]) => DYES[color] !== undefined).map(([color, n]) => ({ kind: "dye", color, n, icon: iconOf(dyeItem(color)), tip: nameOf(dyeItem(color)) })),
  ];
  const from = state.from && templates.find(({ kind, color, coat }) => kind === state.from.kind && color === state.from.color && coat === state.from.coat), color = from?.color;
  // das Zeichen: vom Banner eines Reichs das ganze Wappen, sonst das gewählte
  const near = from?.kind === "banner" ? (realmsOf(block).get(color) ?? []).filter(realm => COATS[realm.design] === color) : [], arms = near.some(({ design }) => design === state.arms) ? state.arms : undefined;
  const lost = i => !!LOST[TINTS[i]]?.includes(color), tint = lost(state.tint ?? 0) ? TINTS.findIndex((_, i) => !lost(i)) : state.tint ?? 0;
  // (ein Farbstoff ändert nur die Farbe: Was darauf ist, bleibt)
  const kept = piece?.stack.getDynamicProperty(CREST) ?? 0, crest = !from || from.kind === "dye" ? kept : hood ? 0 : from.kind === "coat" ? crestNumber(from.coat) : arms ? crestNumber(arms)
    : state.mark ? crestNumber(state.mark, tint, !!state.border && state.mark !== "border") : 0;
  const slot = {
    ...place("kleid", piece ? { icon: garment(piece.stack), tip: about(piece.stack), run: () => again({ piece: undefined }) } : { tip: t("kaw.tailor.slot.garment") }),
    ...place("banner", from ? { icon: from.icon, n: from.n, tip: from.tip, run: () => again({ from: undefined }) } : { tip: t("kaw.tailor.slot.banner") }),
  };
  const now = piece?.stack.getDynamicProperty("kaw:color");
  if (piece || from) Object.assign(slot, { tuch: { icon: `${ART}tuch/${color ?? (DYES[now] === undefined ? `roh_${kindOf(piece.stack)}` : now)}` }, ...pictures(crest) });
  if (piece && from) {
    const banner = from.kind !== "dye";
    Object.assign(slot, place("ergebnis", {
      icon: garment(piece.stack, color), tip: lines(nameOf(piece.stack.typeId), join("§7", t(banner ? "kaw.tailor.arms" : "kaw.tailor.color", colorName(color))), ...(crest ? [crestLine(crest)] : []), banner ? undefined : join("§7", t("kaw.tailor.dye"))),
      run: () => {
        const { ok, text } = fashion(player, block, piece.slot, color, banner, crest);
        return again({ piece: ok ? undefined : state.piece, note: { text, look: ok ? 0 : 4 } });
      },
    }));
  }
  const goods = [
    ...garments.filter(one => one !== piece).map(({ key, stack }) => ({ icon: garment(stack), tip: about(stack), run: () => again({ piece: key }) })),
    ...templates.filter(one => one !== from).map(({ kind, color: own, coat, icon, n, tip }) => ({ icon, n, tip, run: () => again({ from: { kind, color: own, coat }, arms: undefined }) })),
  ];
  Object.assign(slot, from?.kind === "banner" && !hood ? choice(state, again, { near, arms, tint, lost })
    : { wappenhinweis: t(`kaw.wappen.hint${hood ? ".hood" : from?.kind === "coat" ? ".coat" : from?.kind === "dye" ? ".dye" : ""}`) });
  return board(player, "schneider", { title: t("container.kingdomsatwar.tailor_table"), again: () => showTailor(player, block), quick: goods.map((_, i) => `tasche${i}_tipp`), slots: { ...slot, ...satchel(goods), meldung: state.note } });
}

/** Die Tafel daneben: Zeichen und Teilungen, ihre Farbe, mit oder ohne Bord, und die ganzen Wappen der Reiche ringsum, deren Tuch diese Farbe hat. */
function choice(state, again, { near, arms, tint, lost }) {
  const mark = arms ? undefined : state.mark, slot = {}, tile = (name, icon, text, chosen, run) => void (slot[name] = { icon, text, look: chosen ? 3 : 0, run: chosen ? undefined : run });
  for (const one of MARKS) tile(`wappen_${one}`, `textures/kaw/gui/crest/${one}`, t(`kaw.wappen.${one}`), one === mark, () => again({ mark: one, arms: undefined }));
  if (mark) {
    TINTS.forEach((one, i) => tile(`farbe_${one}`, `${ART}tuch/farbe_${one}`, t(`kaw.wappen.tint.${one}`), i === tint, lost(i) ? undefined : () => again({ tint: i })));
    if (mark !== "border") tile("mitbord", `${ART}tuch/bord_${state.border ? "ja" : "nein"}`, t(state.border ? "kaw.wappen.bordered" : "kaw.wappen.unbordered"), false, () => again({ border: !state.border }));
  }
  tile("ohne", `${ART}zeichen_weg`, t("kaw.wappen.none"), !mark && !arms, () => again({ mark: undefined, arms: undefined }));
  if (near.length) slot.reichewort = t("kaw.wappen.realms");
  near.forEach((realm, i) => tile(`reich${i}`, `textures/kaw/gui/arms/${realm.design}`, t("kaw.wappen.of", shortName(realm)), realm.design === arms, () => again({ arms: realm.design })));
  return slot;
}
