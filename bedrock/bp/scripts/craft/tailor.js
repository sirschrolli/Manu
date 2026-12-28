// Schneidertisch: gibt Kapuze, Wappenrock und Umhang ihre Farbe. Ein Banner ist nur die Vorlage und bleibt; ohne Banner kostet es einen Farbstoff.
// Nach einem Banner gefärbt, tragen Wappenrock und Umhang wie in Java auch ein Wappen. Was auf dem Banner ist, verrät Bedrock keinem Script: Darum sucht man es sich hier aus – ein Zeichen in
// Gold, Silber oder Schwarz, mit oder ohne Bord, oder das ganze Wappen eines Reichs in dessen Farbe (Bilder: tools/kaw/crests.py). Wie die Kleider am Körper aussehen: items/outfit.js.
import { ItemStack, world } from "@minecraft/server";
import { COATS, MARKS, TINTS } from "../data/crests.js";
import { pictured } from "../core/board.js";
import { emit } from "../core/bus.js";
import { sound } from "../core/fx.js";
import { iconOf } from "../core/icons.js";
import { keepLore, loreLines, relore } from "../core/lore.js";
import { list } from "../core/menu.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { CREST, shade } from "../items/outfit.js";
import { pack } from "../items/stack.js";
import { greatRealms, realmsAround, shortName } from "../war/realm/realms.js";
import { consume, countOf, creative, nameOf, plan } from "./bag.js";
import { BANNERS, colorName, dyeItem, DYES, rgb } from "./dyes.js";
import { commas } from "./names.js";
import { pieces } from "./runes.js";
import { station } from "./station.js";
import { showTailor } from "./tailor_board.js";

export const HOOD = "kingdomsatwar:hood";
export const GARMENTS = [HOOD, "kingdomsatwar:tabard", "kingdomsatwar:cloak"];

const WHOLE = Object.keys(COATS), FIRST = MARKS.length * TINTS.length;
/** Die Nummer eines Wappens, wie sie am Gegenstand steht: 1 + Bord + 2 · Stelle in der Liste (erst jedes Zeichen in jeder Farbe, dann die ganzen Wappen der Reiche). */
export const crestNumber = (mark, tint = 0, border = false) => 1 + (border ? 1 : 0) + 2 * (MARKS.includes(mark) ? MARKS.indexOf(mark) * TINTS.length + tint : FIRST + WHOLE.indexOf(mark));
/** … und was eine Nummer zeigt: { mark, tint, border } – beim ganzen Wappen eines Reichs nur { coat }. */
export function crestOf(number) {
  const at = Math.floor((number - 1) / 2), coat = WHOLE[at - FIRST];
  return coat ? { coat } : { mark: MARKS[Math.floor(at / TINTS.length)], tint: at % TINTS.length, border: number % 2 === 0 };
}
/** Wessen ganzes Wappen das ist: Die vier großen Reiche nennt es beim Namen, von den kleinen teilen sich mehrere eines. */
const coatName = coat => (/^r\d+$/.test(coat) ? t("kaw.wappen.realm") : coat === "army" || coat === "robber" ? t(`kaw.wappen.${coat}`) : t(`realm.kingdomsatwar.${coat}.short`));
export function crestLine(number) {
  const { coat, mark, tint, border } = crestOf(number);
  if (coat) return join("§6", t("kaw.wappen.arms", coatName(coat)));
  return join("§6", t("kaw.wappen.arms", t(`kaw.wappen.${mark}`)), " §7(", t(`kaw.wappen.tint.${TINTS[tint]}`), ...(border && mark !== "border" ? [", ", t("kaw.wappen.bordered")] : []), ")");
}
loreLines("Kleidung", 50, stack => {
  if (!GARMENTS.includes(stack.typeId)) return [];
  const color = stack.getDynamicProperty("kaw:color"), arms = !!stack.getDynamicProperty("kaw:arms"), crest = stack.getDynamicProperty(CREST);
  if (!color && !crest) return [join("§7", t("item.kingdomsatwar.garment.plain"))];
  // nach dem Banner eines Reichs gefärbt, halten einen dessen Krieger für einen der Ihren (war/realm/disguise.js) – die Kapuze zählt nicht, und unter einem fremden Zeichen glaubt es niemand
  return [
    ...(color ? [join("§7", t(arms ? "kaw.tailor.arms" : "kaw.tailor.color", colorName(color)))] : []), ...(crest ? [crestLine(crest)] : []),
    ...(arms && stack.typeId !== HOOD && (!crest || crestOf(crest).coat) ? [join("§7", t("item.kingdomsatwar.garment.disguise"))] : []),
  ];
});
keepLore(...GARMENTS);
/** Wessen Farbe das ist: die Reiche ringsum und die vier großen – so weiß man, womit man sich verkleidet. */
export function realmsOf(block) {
  const found = block.dimension.id === "minecraft:overworld" ? [...realmsAround(block.x, block.z), ...greatRealms()] : [], byColor = new Map();
  for (const realm of new Map(found.map(realm => [realm.id, realm])).values()) {
    if (!byColor.has(realm.dye)) byColor.set(realm.dye, []);
    if (byColor.get(realm.dye).length < 3) byColor.get(realm.dye).push(realm);
  }
  return byColor;
}

/** Färbt ein Kleidungsstück; `banner`: nach der Vorlage eines Banners (wer die Farben eines Reichs trägt, soll es daran erkennen können). */
export function dye(stack, color, banner = false) {
  const cloth = stack.getComponent("minecraft:dyeable");
  if (cloth) cloth.color = rgb(color);
  stack.setDynamicProperty("kaw:color", color);
  if (banner || stack.getDynamicProperty("kaw:arms")) stack.setDynamicProperty("kaw:arms", banner || undefined);
  return relore(stack);
}

/** Die Farben der Banner, die er dabeihat. */
export const bannerColors = player => (countOf(player, stack => stack.typeId === "minecraft:banner")
  ? BANNERS.filter((_, data) => player.runCommand(`testfor @s[hasitem={item=minecraft:banner,data=${data}}]`).successCount > 0) : []);

/** Die Banner mit dem ganzen Wappen eines Reichs, die er dabeihat (war/realm/banners.js): Farbe ihres Tuchs -> [Wappen]. Sie sagen selbst, was darauf ist. */
export function coatsCarried(player) {
  const found = new Map();
  for (const slot of pieces(player, stack => /^kingdomsatwar:\w+_banner$/.test(stack.typeId))) {
    const name = slot.typeId.slice(14, -7), field = Object.hasOwn(COATS, name) ? COATS[name] : undefined, same = found.get(field) ?? [];
    if (field && !same.includes(name)) found.set(field, [...same, name]);
  }
  return found;
}

/** Mit Maus oder Controller das Fenster aus Java, sonst Listen: erst das Stück, dann die Farbe, dann das Wappen. */
function open(player, block) {
  if (pictured(player)) return showTailor(player, block);
  const found = pieces(player, stack => GARMENTS.includes(stack.typeId));
  return list(player, {
    title: t("container.kingdomsatwar.tailor_table"), body: t(found.length ? "kaw.tailor.which" : "kaw.tailor.none"),
    entries: found.map(slot => ({ text: nameOf(slot.typeId), icon: iconOf(slot.typeId), run: () => choose(player, block, slot) })),
  });
}

function choose(player, block, slot) {
  const plain = new Set(bannerColors(player)), whole = coatsCarried(player), banners = new Set([...plain, ...whole.keys()]), dyes = Object.keys(DYES).filter(color => creative(player) || countOf(player, stack => stack.typeId === dyeItem(color)));
  const colors = Object.keys(DYES).filter(color => banners.has(color) || dyes.includes(color)), realms = slot.typeId === HOOD ? new Map() : realmsOf(block);
  return list(player, {
    title: nameOf(slot.typeId), body: lines(t(colors.length ? "kaw.tailor.choose" : "kaw.tailor.no_color"), "", join("§7", t("kaw.tailor.how"))),
    entries: [
      ...colors.map(color => ({
        text: colorName(color), icon: iconOf(dyeItem(color)), info: join(t(banners.has(color) ? "kaw.tailor.banner" : "kaw.tailor.dye"), ...(realms.has(color) ? [" · ", t("kaw.tailor.realm", commas(realms.get(color).map(shortName)))] : [])),
        run: () => {
          // Ein Banner mit dem Wappen eines Reichs: Das kommt gleich mit darauf, wie in Java. Sonst sucht er es sich aus
          const banner = banners.has(color), arms = whole.get(color) ?? [], sure = arms.length === 1 && !plain.has(color);
          const { ok, text } = fashion(player, block, slot, color, banner, sure ? crestNumber(arms[0]) : 0);
          actionbar(player, ok ? "§a" : "§c", text);
          return ok && banner && !sure && slot.typeId !== HOOD ? chooseCrest(player, block, slot, color, realms.get(color) ?? [], arms) : undefined;
        },
      })),
      { text: t("kaw.menu.back"), run: () => open(player, block) },
    ],
  });
}
/** Färbt das Stück in diesem Fach: { ok, text }. Ein Banner ist nur die Vorlage und gibt sein Wappen mit (`crest`, 0: keins; eine Kapuze trägt nie eines). Ein Farbstoff wird verbraucht und lässt
 *  ein Wappen, wie es ist. */
export function fashion(player, block, slot, color, banner, crest = 0) {
  if (!slot.hasItem() || !GARMENTS.includes(slot.typeId)) return { ok: false, text: t("kaw.tailor.none") };
  if (!banner && !creative(player)) {
    const takes = plan(player, [{ items: [dyeItem(color)], count: 1 }]);
    if (!takes) return { ok: false, text: t("kaw.tailor.no_color") };
    consume(player, takes);
  }
  const stack = dye(slot.getItem(), color, banner);
  if (banner) stack.setDynamicProperty(CREST, stack.typeId !== HOOD && crest || undefined);
  slot.setItem(relore(stack));
  sound(block.dimension, "block.loom.use", block.center());
  emit("tailored", { player, id: stack.typeId, color, banner });
  return { ok: true, text: t("kaw.tailor.done", nameOf(stack.typeId), colorName(color)) };
}

// ------------------------------------------------------------------------------------------- Das Wappen
/** Metall auf Farbe: Ein goldenes Zeichen auf gelbem Tuch sähe niemand. */
export const LOST = { gold: ["yellow"], silver: ["white"], black: ["black"] };
/** Stickt es auf (0: nimmt es ab). */
function embroider(player, block, slot, crest) {
  if (!slot.hasItem() || !GARMENTS.includes(slot.typeId)) return;
  const stack = slot.getItem();
  stack.setDynamicProperty(CREST, crest || undefined);
  slot.setItem(relore(stack));
  sound(block.dimension, "block.loom.use", block.center(), { pitch: 1.1 });
  actionbar(player, crest ? crestLine(crest) : join("§7", t("kaw.wappen.none")));
}
/** `realms`: die Reiche dieser Farbe ringsum; `carried`: die Wappen auf seinen Bannern. */
function chooseCrest(player, block, slot, color, realms, carried) {
  const names = new Map(carried.map(coat => [coat, t("kaw.wappen.carried")]));
  for (const realm of realms) if (COATS[realm.design] === color) names.set(realm.design, t("kaw.wappen.of", shortName(realm)));
  return list(player, {
    icons: true, title: t("kaw.wappen.title"), body: t("kaw.wappen.which", nameOf(slot.typeId)),
    entries: [
      { text: t("kaw.wappen.none"), icon: iconOf(slot.typeId), run: () => embroider(player, block, slot, 0) },
      ...[...names].map(([coat, text]) => ({ text, icon: `textures/kaw/gui/arms/${coat}`, run: () => embroider(player, block, slot, crestNumber(coat)) })),
      ...MARKS.map(mark => ({ text: t(`kaw.wappen.${mark}`), icon: `textures/kaw/gui/crest/${mark}`, run: () => chooseTint(player, block, slot, color, realms, carried, mark) })),
      { text: t("kaw.menu.back"), run: () => choose(player, block, slot) },
    ],
  });
}
function chooseTint(player, block, slot, color, realms, carried, mark) {
  const ways = TINTS.flatMap((tint, i) => (LOST[tint].includes(color) ? [] : (mark === "border" ? [false] : [true, false]).map(border => ({
    text: join(t(`kaw.wappen.tint.${tint}`), ...(border ? [" ", t("kaw.wappen.bordered")] : [])), icon: iconOf(TINT_ICONS[tint]), run: () => embroider(player, block, slot, crestNumber(mark, i, border)),
  }))));
  return list(player, {
    title: t(`kaw.wappen.${mark}`), body: t("kaw.wappen.tint"),
    entries: [...ways, { text: t("kaw.menu.back"), run: () => chooseCrest(player, block, slot, color, realms, carried) }],
  });
}
const TINT_ICONS = { gold: "minecraft:gold_ingot", silver: "minecraft:iron_ingot", black: "minecraft:black_dye" };
station("tailor_table", { use: ({ player, block }) => soon(() => open(player, block), "Schneider") });

// ------------------------------------------------------------------------------------------- Werkbank und Kessel
// Auch in der Werkbank färbt man Kleidung mit einem Farbstoff (Java: hood_dyed, tabard_dyed, cloak_dyed). Ein Rezept kann in Bedrock aber weder eine Farbe vergeben
// noch behalten, was an dem Stück hing: Heraus kommt ein Zwischenstück („Roter Umhang“, tools/kaw/tourney.py), und sobald es im Gepäck liegt, wird daraus das
// gefärbte Kleidungsstück – mit allem, was das hineingelegte an sich hatte.
const HALF = new RegExp(`^(${GARMENTS.join("|")})_(${Object.keys(DYES).join("|")})$`), KEPT = 9;
/** Spieler-Kennung -> { out: Kleider, die sein Gepäck verließen und nicht zurückkamen (das jüngste zuletzt), made: Arten, die er eben färbte,
 *  used: was in seinen Zwischenstücken steckt } */
const benches = new Map();
const bench = player => benches.get(player.id) ?? benches.set(player.id, { out: [], made: [], used: [] }).get(player.id);
world.afterEvents.playerLeave.subscribe(({ playerId }) => benches.delete(playerId));
/** Nimmt das jüngste heraus, das passt. */
function take(from, fits) {
  const i = from.findLastIndex(fits);
  return i < 0 ? undefined : from.splice(i, 1)[0];
}
const keep = (to, piece) => void (to.push(piece) > KEPT && to.shift());
const spot = player => ({ ...player.location, look: player.getRotation().y });
/** In einem Fach liegt etwas anderes. Was zurückkommt, steckt nicht mehr in der Werkbank; ist es dasselbe Stück, nur verändert, ging auch keines fort. */
export function moved(player, was, now) {
  const { out } = bench(player), back = GARMENTS.includes(now?.typeId) && take(out, ({ stack }) => JSON.stringify(pack(stack)) === JSON.stringify(pack(now)));
  if (GARMENTS.includes(was?.typeId) && (back || was.typeId !== now?.typeId)) keep(out, { stack: was, ...spot(player) });
}
/** Rechnet ab, wenn alles gemeldet ist, was zu einem Handgriff gehört (in welcher Reihenfolge das Spiel es meldet, ist offen). */
export function settle(player) {
  const { out, made, used } = bench(player), { container } = player.getComponent("minecraft:inventory"), here = spot(player);
  for (const id of made.splice(0)) {
    const piece = take(out, ({ stack }) => stack.typeId === id);
    if (piece) keep(used, piece);
  }
  for (let slot = 0; slot < container.size; slot++) {
    const [, id, color] = HALF.exec(container.getItem(slot)?.typeId ?? "") ?? [];
    if (!id) continue;
    // Bliebe das Werken ungemeldet, gälte das letzte Stück, das er am selben Fleck herausnahm: Sobald er sich rührt, ist jedes Fenster zu
    const piece = take(used, ({ stack }) => stack.typeId === id) ?? take(out, own => own.stack.typeId === id && dist(own, here) < 0.05 && Math.abs(own.look - here.look) < 1);
    container.setItem(slot, dye(piece?.stack ?? new ItemStack(id), color));
  }
}
const settleSoon = player => soon(() => player.isValid && settle(player), "Kleidung aus der Werkbank");
/** Er hat gefärbt: Das Stück, das er zuletzt hineinlegte, steckt jetzt im Zwischenstück. */
export function dyed(player, made) {
  const [, id] = HALF.exec(made?.typeId ?? "") ?? [];
  if (id) bench(player).made.push(id), settleSoon(player);
}
world.afterEvents.playerCraftRecipe.subscribe(guard("Kleidung aus der Werkbank", ({ player, itemStack }) => player.isValid && dyed(player, itemStack)));
world.afterEvents.playerInventoryItemChange.subscribe(guard("Kleidung aus der Werkbank", ({ player, itemStack: now, beforeItemStack: was }) => {
  const half = HALF.test(now?.typeId ?? "");
  if (!half && !GARMENTS.includes(was?.typeId) && !GARMENTS.includes(now?.typeId) || !player.isValid) return;
  moved(player, was, now);
  if (half) settleSoon(player);
}));

/** Im Kessel färbt (und wäscht) das Spiel selbst. Danach steht die Farbe, die man sieht, auch in der Zeile; das Wappen eines Banners ist mit der alten fort. */
export function soaked(stack) {
  const color = Object.keys(DYES)[shade(stack) - 2];
  if (color === stack.getDynamicProperty("kaw:color")) return undefined;
  stack.setDynamicProperty("kaw:color", color);
  stack.setDynamicProperty("kaw:arms", undefined);
  return relore(stack);
}
world.afterEvents.playerInteractWithBlock.subscribe(guard("Kleidung im Kessel", ({ player, block, itemStack, beforeItemStack }) => {
  if (block.typeId !== "minecraft:cauldron" || !GARMENTS.includes(beforeItemStack?.typeId ?? itemStack?.typeId)) return;
  soon(() => {
    const hand = player.isValid && player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), stack = hand && hand.hasItem() && hand.getItem();
    const changed = stack && GARMENTS.includes(stack.typeId) && soaked(stack);
    if (changed) hand.setItem(changed);
  }, "Kleidung im Kessel");
}));
